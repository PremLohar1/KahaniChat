package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KahaaniRepository
import com.example.data.StarterStories
import com.example.model.PlaySession
import com.example.model.Story
import com.example.model.UiState
import com.example.model.UserFollow
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "KahaaniVM"
private const val STOP_TIMEOUT_MS = 5000L

class KahaaniViewModel(
    private val repository: KahaaniRepository,
    val currentUserId: String,
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(defaultErrorMsg: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, defaultErrorMsg, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: defaultErrorMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("Failed to load profile.")

    val discoverStories: StateFlow<UiState<List<Story>>> =
        repository.observePublishedStories()
            .map { community -> (StarterStories.all + community).distinctBy { it.id } }
            .toUiState("Failed to load stories.")

    val myStories: StateFlow<UiState<List<Story>>> =
        repository.observeMyStories(currentUserId)
            .toUiState("Failed to load your stories.")

    val sessions: StateFlow<UiState<List<PlaySession>>> =
        repository.observeSessions(currentUserId)
            .toUiState("Failed to load play sessions.")

    val bookmarkIds: StateFlow<Set<String>> =
        repository.observeBookmarkIds(currentUserId)
            .catch { error ->
                if (error is CancellationException) {
                    val fs = generateSequence(error as Throwable) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null) throw error
                }
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val likeIds: StateFlow<Set<String>> =
        repository.observeLikeIds(currentUserId)
            .catch { error ->
                if (error is CancellationException) {
                    val fs = generateSequence(error as Throwable) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null) throw error
                }
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val userRatings: StateFlow<Map<String, Int>> =
        repository.observeRatings(currentUserId)
            .catch { error ->
                if (error is CancellationException) {
                    val fs = generateSequence(error as Throwable) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null) throw error
                }
                emit(emptyMap())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val follows: StateFlow<List<UserFollow>> =
        repository.observeFollows(currentUserId)
            .catch { error ->
                if (error is CancellationException) {
                    val fs = generateSequence(error as Throwable) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fs == null) throw error
                }
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGenre = MutableStateFlow("All")
    val selectedGenre: StateFlow<String> = _selectedGenre.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val filteredStories: StateFlow<UiState<List<Story>>> = combine(
        discoverStories,
        _searchQuery,
        _selectedGenre,
    ) { state, query, genre ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.data.filter { story ->
                    val genreMatch = genre == "All" || story.genre.equals(genre, ignoreCase = true)
                    val queryMatch = q.isBlank() ||
                        story.title.lowercase().contains(q) ||
                        story.hook.lowercase().contains(q) ||
                        story.genre.lowercase().contains(q) ||
                        story.tags.any { it.lowercase().contains(q) }
                    genreMatch && queryMatch
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedGenre(genre: String) {
        _selectedGenre.value = genre
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun ensureProfile(displayName: String, avatarUrl: String?, ageConfirmed: Boolean) {
        viewModelScope.launch {
            val res = repository.ensureUserProfile(displayName, avatarUrl, ageConfirmed)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to initialize user profile."
            }
        }
    }

    fun updatePreferences(
        displayName: String? = null,
        preferredTheme: String? = null,
        hinglishStyle: String? = null,
        showRelationshipHints: Boolean? = null,
    ) {
        viewModelScope.launch {
            val res = repository.updateUserPreferences(
                displayName = displayName,
                preferredTheme = preferredTheme,
                hinglishStyle = hinglishStyle,
                showRelationshipHints = showRelationshipHints,
            )
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save preference."
            }
        }
    }

    fun toggleBookmark(storyId: String) {
        viewModelScope.launch {
            val currently = storyId in bookmarkIds.value
            val res = repository.toggleBookmark(storyId, currently)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update bookmark."
            }
        }
    }

    fun toggleLike(story: Story) {
        viewModelScope.launch {
            val currently = story.id in likeIds.value
            val res = repository.toggleLike(story, currently)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update like."
            }
        }
    }

    fun rateStory(story: Story, rating: Int) {
        viewModelScope.launch {
            val prev = userRatings.value[story.id]
            val res = repository.rateStory(story, prev, rating)
            _statusBanner.value = if (res.isSuccess) {
                "Rated ${rating}/5 stars!"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to submit rating."
            }
        }
    }

    fun toggleFollow(creatorId: String, creatorName: String) {
        viewModelScope.launch {
            val currently = follows.value.any { it.creatorId == creatorId }
            val res = repository.toggleFollow(creatorId, creatorName, currently)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update follow."
            }
        }
    }

    fun startNewSession(
        story: Story,
        protagonistName: String,
        onSessionCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.createOrResetSession(story, protagonistName)
            res.onSuccess { sessionId ->
                onSessionCreated(sessionId)
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not start story session."
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            val res = repository.deleteSession(sessionId)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete session."
            }
        }
    }

    fun submitReport(
        targetType: String,
        storyId: String,
        storyTitle: String,
        reason: String,
        details: String,
    ) {
        viewModelScope.launch {
            val res = repository.submitReport(targetType, storyId, storyTitle, reason, details)
            _statusBanner.value = if (res.isSuccess) {
                "Report submitted. Thank you for keeping KahaaniChat safe."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to submit report."
            }
        }
    }

    fun deleteAllUserData(onComplete: () -> Unit) {
        viewModelScope.launch {
            val res = repository.deleteAllUserData()
            if (res.isSuccess) {
                onComplete()
            } else {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete data."
            }
        }
    }
}
