package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseAiStoryService
import com.example.audio.VoicePlayerManager
import com.example.data.KahaaniRepository
import com.example.engine.StoryStateEngine
import com.example.model.ChatMessage
import com.example.model.ChoiceOption
import com.example.model.NpcMemory
import com.example.model.PlaySession
import com.example.model.Story
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatPlayerVM"
private const val STOP_TIMEOUT_MS = 5000L

class ChatPlayerViewModel(
    private val repository: KahaaniRepository,
    private val aiService: FirebaseAiStoryService,
    private val voicePlayer: VoicePlayerManager,
    private val currentUserId: String,
    private val sessionId: String,
) : ViewModel() {

    val sessionState: StateFlow<UiState<PlaySession?>> =
        repository.observeSession(currentUserId, sessionId)
            .map<PlaySession?, UiState<PlaySession?>> { UiState.Success(it) }
            .catch { error ->
                val fs = generateSequence(error as Throwable) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fs == null && error is CancellationException) throw error
                emit(UiState.Error((fs ?: error).localizedMessage ?: "Failed to load session."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val messages: StateFlow<List<ChatMessage>> =
        repository.observeMessages(currentUserId, sessionId)
            .catch { error ->
                if (error is CancellationException) {
                    val fs = generateSequence(error as Throwable) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null) throw error
                }
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val memories: StateFlow<List<NpcMemory>> =
        repository.observeMemories(currentUserId, sessionId)
            .catch { error ->
                if (error is CancellationException) {
                    val fs = generateSequence(error as Throwable) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null) throw error
                }
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val playingMessageId: StateFlow<String?> = voicePlayer.playingMessageId
    val loadingAudioMessageId: StateFlow<String?> = voicePlayer.loadingMessageId
    val voiceError: StateFlow<String?> = voicePlayer.voiceError

    private val _story = MutableStateFlow<Story?>(null)
    val story: StateFlow<Story?> = _story.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _typingNpcName = MutableStateFlow<String?>(null)
    val typingNpcName: StateFlow<String?> = _typingNpcName.asStateFlow()

    private val _turnError = MutableStateFlow<String?>(null)
    val turnError: StateFlow<String?> = _turnError.asStateFlow()

    private val _distressAlertVisible = MutableStateFlow(false)
    val distressAlertVisible: StateFlow<Boolean> = _distressAlertVisible.asStateFlow()

    private val _customSuggestions = MutableStateFlow<List<ChoiceOption>?>(null)
    val customSuggestions: StateFlow<List<ChoiceOption>?> = _customSuggestions.asStateFlow()

    private val _isLoadingSuggestions = MutableStateFlow(false)
    val isLoadingSuggestions: StateFlow<Boolean> = _isLoadingSuggestions.asStateFlow()

    private val _lastInputForRetry = MutableStateFlow<Pair<String, String>?>(null)

    init {
        viewModelScope.launch {
            sessionState.collect { state ->
                if (state is UiState.Success && state.data != null && _story.value == null) {
                    _story.value = repository.getStoryById(state.data.storyId)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voicePlayer.stop()
    }

    fun toggleListen(message: ChatMessage) {
        val msgKey = message.id.ifBlank { "${message.turnNo}_${message.text.hashCode()}" }
        voicePlayer.toggleListen(msgKey, message.text)
    }

    fun stopAudio() {
        voicePlayer.stop()
    }

    fun clearVoiceError() {
        voicePlayer.clearError()
    }

    fun deleteMessage(message: ChatMessage) {
        if (message.id.isBlank()) return
        val msgKey = message.id
        if (playingMessageId.value == msgKey || loadingAudioMessageId.value == msgKey) {
            voicePlayer.stop()
        }
        viewModelScope.launch {
            val res = repository.deleteMessage(sessionId, message.id)
            if (res.isFailure) {
                _turnError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete message."
            }
        }
    }

    fun refreshSuggestions(languagePreference: String) {
        val currentSession = (sessionState.value as? UiState.Success)?.data ?: return
        val activeStory = _story.value ?: return
        if (_isLoadingSuggestions.value) return
        viewModelScope.launch {
            _isLoadingSuggestions.value = true
            try {
                val fresh = aiService.generateReplySuggestions(
                    story = activeStory,
                    session = currentSession,
                    recentMessages = messages.value,
                    languagePreference = languagePreference,
                )
                if (fresh.isNotEmpty()) {
                    _customSuggestions.value = fresh
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to refresh suggestions", e)
                _turnError.value = e.localizedMessage ?: "Could not generate fresh suggestions."
            } finally {
                _isLoadingSuggestions.value = false
            }
        }
    }

    fun dismissError() {
        _turnError.value = null
    }

    fun dismissDistressAlert() {
        _distressAlertVisible.value = false
    }

    fun retryLastTurn(languagePreference: String) {
        val last = _lastInputForRetry.value ?: return
        sendTurn(last.first, last.second, languagePreference, skipAppendUser = true)
    }

    fun continueScene(languagePreference: String) {
        sendTurn(
            userText = "*Waits silently and watches their reaction closely.*",
            choiceId = "continue_beat",
            languagePreference = languagePreference,
            skipAppendUser = true,
        )
    }

    fun sendTurn(
        userText: String,
        choiceId: String,
        languagePreference: String,
        skipAppendUser: Boolean = false,
    ) {
        val trimmed = userText.trim()
        if (trimmed.isBlank() || _isGenerating.value) return
        val currentSession = (sessionState.value as? UiState.Success)?.data ?: return
        val activeStory = _story.value ?: return
        if (currentSession.status == "completed") return

        if (StoryStateEngine.detectSevereDistress(trimmed)) {
            _distressAlertVisible.value = true
            return
        }

        _customSuggestions.value = null
        _lastInputForRetry.value = trimmed to choiceId
        _turnError.value = null
        _isGenerating.value = true
        val nextTurnNo = currentSession.turnCount + 1L

        viewModelScope.launch {
            try {
                if (!skipAppendUser) {
                    val appendRes = repository.appendUserMessage(
                        sessionId = sessionId,
                        text = trimmed,
                        choiceId = choiceId,
                        turnNo = nextTurnNo,
                    )
                    if (appendRes.isFailure) {
                        _turnError.value = appendRes.exceptionOrNull()?.localizedMessage ?: "Failed to save message."
                        return@launch
                    }
                }

                val defaultNpc = activeStory.npcs.firstOrNull { it.id == activeStory.openingNpcId }
                    ?: activeStory.npcs.firstOrNull()
                _typingNpcName.value = defaultNpc?.name ?: "Character"

                val recalledMemories = activeStory.npcs.flatMap { npc ->
                    StoryStateEngine.retrieveTopMemories(
                        allMemories = memories.value,
                        characterId = npc.id,
                        currentTurn = nextTurnNo,
                        queryText = trimmed,
                        topK = 5,
                    )
                }

                val aiOutput = aiService.generateStoryTurn(
                    story = activeStory,
                    session = currentSession,
                    recentMessages = messages.value,
                    retrievedMemories = recalledMemories,
                    userInput = trimmed,
                    languagePreference = languagePreference,
                )

                _typingNpcName.value = aiOutput.activeCharacterName

                val validated = StoryStateEngine.validateAndApplyTurn(
                    story = activeStory,
                    session = currentSession,
                    activeCharacterId = aiOutput.activeCharacterId,
                    rawBubbles = aiOutput.messages,
                    emotionAfter = aiOutput.emotionAfter,
                    trustDelta = aiOutput.trustDelta,
                    affectionDelta = aiOutput.affectionDelta,
                    tensionDelta = aiOutput.tensionDelta,
                    respectDelta = aiOutput.respectDelta,
                    fearDelta = aiOutput.fearDelta,
                    newFlags = aiOutput.newWorldFlags,
                    aiDayDelta = aiOutput.dayDelta,
                    aiTimeOfDay = aiOutput.timeOfDay,
                    aiLocation = aiOutput.currentLocation,
                    aiSuggestedEndingId = aiOutput.unlockEndingId.ifBlank { null },
                )

                delay(450L)

                val dayTransitionBlock = if (validated.dayChanged) {
                    val timePart = validated.nextTimeOfDay.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    "*— Day ${validated.nextDay}$timePart —*"
                } else ""

                val unifiedTurnText = listOf(dayTransitionBlock, validated.sanitizedBubbles.joinToString("\n\n"))
                    .filter { it.isNotBlank() }
                    .joinToString("\n\n")
                    .take(1950)
                    .ifBlank { "Hmm... ek second." }

                val npcBubbleMessages = listOf(
                    ChatMessage(
                        userId = currentUserId,
                        senderType = "npc",
                        characterId = aiOutput.activeCharacterId,
                        characterName = aiOutput.activeCharacterName,
                        text = unifiedTurnText,
                        emotionTag = aiOutput.emotionAfter,
                        choiceId = "",
                        turnNo = nextTurnNo,
                    )
                )

                val newMemories = mutableListOf(
                    NpcMemory(
                        userId = currentUserId,
                        characterId = aiOutput.activeCharacterId,
                        memoryType = aiOutput.memoryType,
                        content = aiOutput.memoryContent,
                        importance = aiOutput.memoryImportance.toLong(),
                        emotionTag = aiOutput.emotionAfter,
                        turnNo = nextTurnNo,
                    )
                )

                if (nextTurnNo % 8L == 0L || validated.dayChanged) {
                    try {
                        val (reflText, reflImp, reflEmo) = aiService.generateReflection(
                            npcName = aiOutput.activeCharacterName,
                            protagonistName = currentSession.protagonistName,
                            recentMessages = messages.value + npcBubbleMessages,
                        )
                        newMemories.add(
                            NpcMemory(
                                userId = currentUserId,
                                characterId = aiOutput.activeCharacterId,
                                memoryType = "reflection",
                                content = reflText,
                                importance = reflImp.toLong(),
                                emotionTag = reflEmo,
                                turnNo = nextTurnNo,
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Optional reflection generation skipped", e)
                    }
                }

                val unlockedEnding = validated.unlockedEnding
                val finalStatus = if (unlockedEnding != null) "completed" else "active"
                val finalChoices = if (unlockedEnding != null) emptyList() else aiOutput.nextChoices
                val snippet = "${aiOutput.activeCharacterName}: ${unifiedTurnText.take(240)}"

                val commitRes = repository.commitTurnOutcome(
                    sessionId = sessionId,
                    turnNo = nextTurnNo,
                    newDay = validated.nextDay,
                    newTimeOfDay = validated.nextTimeOfDay,
                    newLocation = validated.nextLocation,
                    newStatus = finalStatus,
                    unlockedEndingId = unlockedEnding?.id,
                    unlockedEndingTitle = unlockedEnding?.title,
                    lastSnippet = snippet,
                    worldFlags = validated.updatedWorldFlags,
                    npcStates = validated.updatedNpcStates,
                    nextChoices = finalChoices,
                    narrationText = null,
                    sceneHeader = null,
                    npcBubbles = npcBubbleMessages,
                    newMemories = newMemories,
                )

                if (commitRes.isFailure) {
                    _turnError.value = commitRes.exceptionOrNull()?.localizedMessage ?: "Failed to save turn outcome."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI turn timed out after fallback", e)
                _turnError.value = "Character reply timed out. Tap Retry to continue."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI turn failed", e)
                _turnError.value = e.localizedMessage ?: "Could not generate character reply."
            } finally {
                _typingNpcName.value = null
                _isGenerating.value = false
            }
        }
    }

    fun replayStory() {
        val currentSession = (sessionState.value as? UiState.Success)?.data ?: return
        val activeStory = _story.value ?: return
        voicePlayer.stop()
        viewModelScope.launch {
            _turnError.value = null
            val res = repository.createOrResetSession(
                story = activeStory,
                protagonistName = currentSession.protagonistName,
                existingSessionId = sessionId,
            )
            if (res.isFailure) {
                _turnError.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to reset story."
            }
        }
    }
}
