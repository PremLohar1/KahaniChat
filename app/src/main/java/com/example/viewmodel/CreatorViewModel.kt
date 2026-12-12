package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseAiStoryService
import com.example.ai.StoryAuditOutput
import com.example.data.KahaaniRepository
import com.example.model.EndingSpec
import com.example.model.NpcSpec
import com.example.model.ProtagonistSpec
import com.example.model.RelationshipSpec
import com.example.model.Story
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "CreatorVM"

class CreatorViewModel(
    private val repository: KahaaniRepository,
    private val aiService: FirebaseAiStoryService,
    private val currentUserId: String,
) : ViewModel() {

    private val _draft = MutableStateFlow(defaultDraft())
    val draft: StateFlow<Story> = _draft.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isGeneratingNpc = MutableStateFlow(false)
    val isGeneratingNpc: StateFlow<Boolean> = _isGeneratingNpc.asStateFlow()

    private val _isAuditing = MutableStateFlow(false)
    val isAuditing: StateFlow<Boolean> = _isAuditing.asStateFlow()

    private val _auditResult = MutableStateFlow<StoryAuditOutput?>(null)
    val auditResult: StateFlow<StoryAuditOutput?> = _auditResult.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun loadExistingStory(story: Story) {
        _draft.value = story
        _auditResult.value = null
        _errorMessage.value = null
    }

    fun resetNewDraft() {
        _draft.value = defaultDraft()
        _auditResult.value = null
        _errorMessage.value = null
    }

    fun updateDraft(transform: (Story) -> Story) {
        _draft.value = transform(_draft.value)
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun generateNpcFromIdea(idea: String, onNpcAdded: (NpcSpec) -> Unit) {
        if (idea.trim().length < 4 || _isGeneratingNpc.value) return
        viewModelScope.launch {
            _isGeneratingNpc.value = true
            _errorMessage.value = null
            try {
                val current = _draft.value
                val npc = aiService.generateNpcFromPrompt(
                    idea = idea.trim(),
                    genre = current.genre,
                    hinglishLevel = current.hinglishLevel,
                )
                val uniqueId = if (current.npcs.any { it.id == npc.id }) "${npc.id}_${current.npcs.size + 1}" else npc.id
                val finalNpc = npc.copy(id = uniqueId)
                _draft.value = current.copy(
                    npcs = current.npcs + finalNpc,
                    relationships = current.relationships + RelationshipSpec(
                        characterA = "protagonist",
                        characterB = finalNpc.id,
                        type = finalNpc.role.lowercase(),
                        description = "Dynamic relationship",
                        initialTrust = finalNpc.trusting,
                        initialAffection = 50L,
                        initialTension = 30L,
                        initialRespect = 50L,
                    )
                )
                onNpcAdded(finalNpc)
            } catch (e: TimeoutCancellationException) {
                _errorMessage.value = "NPC generation timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI NPC generation failed", e)
                _errorMessage.value = e.localizedMessage ?: "Failed to generate NPC."
            } finally {
                _isGeneratingNpc.value = false
            }
        }
    }

    fun runConsistencyAudit() {
        if (_isAuditing.value) return
        viewModelScope.launch {
            _isAuditing.value = true
            _errorMessage.value = null
            try {
                _auditResult.value = aiService.auditStoryConsistency(_draft.value)
            } catch (e: TimeoutCancellationException) {
                _errorMessage.value = "Consistency audit timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI audit failed", e)
                _errorMessage.value = e.localizedMessage ?: "Failed to run AI consistency check."
            } finally {
                _isAuditing.value = false
            }
        }
    }

    fun validateDraft(story: Story): String? {
        if (story.title.trim().length < 2) return "Story title must be at least 2 characters."
        if (story.hook.trim().length < 2) return "Short hook must be at least 2 characters."
        if (story.synopsis.trim().length < 10) return "Synopsis must be at least 10 characters."
        if (story.npcs.isEmpty()) return "Add at least 1 NPC character."
        if (story.npcs.any { it.name.isBlank() }) return "Every NPC needs a name."
        if (story.openingMessage.trim().length < 5) return "Add an opening message to start the chat."
        if (story.endings.isEmpty()) return "Add at least 1 ending."
        return null
    }

    fun saveStory(publish: Boolean, onSaved: (String) -> Unit) {
        val current = _draft.value
        val validationError = validateDraft(current)
        if (validationError != null) {
            _errorMessage.value = validationError
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            val res = repository.saveStory(current, publish)
            _isSaving.value = false
            res.onSuccess { savedId ->
                _draft.value = current.copy(id = savedId, status = if (publish) "published" else "draft")
                onSaved(savedId)
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to save story."
            }
        }
    }

    fun deleteStory(storyId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteStory(storyId)
            if (res.isSuccess) onDeleted()
            else _errorMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete story."
        }
    }

    private fun defaultDraft(): Story = Story(
        creatorId = currentUserId,
        title = "",
        hook = "",
        synopsis = "",
        genre = "Drama",
        mood = "Dramatic",
        tags = listOf("hinglish", "interactive"),
        contentRating = "16+",
        hinglishLevel = "Natural Hinglish",
        coverKey = "cover_story_default",
        status = "draft",
        protagonist = ProtagonistSpec(
            defaultName = "Prem",
            gender = "Any",
            age = 18L,
            background = "College student caught in an unexpected family or campus dilemma.",
        ),
        npcs = listOf(
            NpcSpec(
                id = "npc_1",
                name = "Rhea",
                nickname = "Rhu",
                gender = "Female",
                age = 21L,
                role = "Best Friend",
                extroversion = 70L,
                temper = 45L,
                trusting = 60L,
                personalityTags = listOf("Witty", "Expressive"),
                speakingStyle = "Natural everyday Hinglish with quick, honest reactions",
                sampleLines = listOf("Oye Prem, kahan gayab ho gaya?", "Sunn na, ek kaam tha.", "Wait, sach bol raha hai?"),
                backstory = "Always the first to show up when drama erupts.",
                goals = "Find out what Prem is hiding.",
                fears = "Being left out.",
                secrets = "Already knows half the truth.",
                knowledgeBoundaries = "Does not know what happened after midnight.",
            )
        ),
        relationships = listOf(
            RelationshipSpec("protagonist", "npc_1", "friend", "Close friends since first year.", 65L, 55L, 25L, 60L)
        ),
        openingScene = "Balcony at 11:30 PM",
        openingNpcId = "npc_1",
        openingMessage = "*Raat ke 11:30 baje phone screen chamakti hai. Ek missed call aur ek urgent text wait kar raha hai.*\n\nRhea: \"Oye Prem, jag raha hai? Urgent scene ho gaya hai, neeche aa jaldi!\"",
        endings = listOf(
            EndingSpec(
                id = "ending_good",
                title = "Sachai Ki Jeet",
                conditionHint = "High Trust (70+)",
                minTrust = 70L,
                minAffection = 50L,
                maxTension = 70L,
                text = "Tumne bharosa rakha aur saath milke raaz solve kar liya.",
            )
        ),
    )
}
