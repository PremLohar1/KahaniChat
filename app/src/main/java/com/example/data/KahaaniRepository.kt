package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ChatMessage
import com.example.model.ChoiceOption
import com.example.model.EndingSpec
import com.example.model.NpcMemory
import com.example.model.NpcRuntimeState
import com.example.model.NpcSpec
import com.example.model.PlaySession
import com.example.model.ProtagonistSpec
import com.example.model.RelationshipSpec
import com.example.model.Story
import com.example.model.UserFollow
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class KahaaniRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        run {
            val dbId = runCatching {
                context.applicationContext.getString(R.string.firestore_database_id)
            }.getOrDefault("")
            if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else FirebaseFirestore.getInstance()
        }
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- USER PROFILE ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { handleStreamError(it, OperationType.GET, path, uid) }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        avatarUrl: String?,
        ageConfirmed: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Reader" },
                    avatarUrl = avatarUrl,
                    ageConfirmed16Plus = ageConfirmed,
                    preferredTheme = "dark",
                    hinglishStyle = "hinglish",
                    showRelationshipHints = true,
                )
                docRef.set(profile.toCreateMap()).await()
            } else if (ageConfirmed && snap.getBoolean("ageConfirmed16Plus") != true) {
                docRef.update(
                    mapOf(
                        "ageConfirmed16Plus" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        displayName: String? = null,
        preferredTheme: String? = null,
        hinglishStyle: String? = null,
        showRelationshipHints: Boolean? = null,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
        return try {
            val updates = buildMap<String, Any> {
                if (!displayName.isNullOrBlank()) put("displayName", displayName.trim().take(50))
                if (preferredTheme in listOf("system", "light", "dark")) put("preferredTheme", preferredTheme!!)
                if (hinglishStyle in listOf("hinglish", "hindi_devanagari", "english")) put("hinglishStyle", hinglishStyle!!)
                if (showRelationshipHints != null) put("showRelationshipHints", showRelationshipHints)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- STORIES (DISCOVER & CREATOR) ---
    fun observePublishedStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        val path = "stories"
        emitAll(
            db.collection("stories")
                .whereEqualTo("status", "published")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toStorySafe() }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeMyStories(userId: String): Flow<List<Story>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "stories"
        emitAll(
            db.collection("stories")
                .whereEqualTo("creatorId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toStorySafe() }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    suspend fun getStoryById(storyId: String): Story? {
        StarterStories.byId(storyId)?.let { return it }
        val uid = auth.currentUser?.uid ?: return null
        val docRef = db.collection("stories").document(storyId)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) snap.toStorySafe() else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(e, OperationType.GET, docRef.path)
            }
            null
        }
    }

    suspend fun saveStory(story: Story, publish: Boolean): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val targetStatus = if (publish) "published" else "draft"
        val storyId = story.id.ifBlank { "story_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        val docRef = db.collection("stories").document(storyId)
        return try {
            val creatorName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: story.creatorName.ifBlank { "Kahaani Creator" }
            val existing = if (story.id.isNotBlank()) docRef.get().await().exists() else false
            if (existing) {
                docRef.update(story.toUpdateMap(targetStatus)).await()
            } else {
                docRef.set(story.toCreateMap(uid, creatorName, targetStatus)).await()
            }
            Result.success(storyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("stories").document(storyId)
        return try {
            require(storyId.isNotBlank()) { "Story ID required" }
            val snap = docRef.get().await()
            if (snap.exists() && snap.getString("creatorId") == uid) {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementPlayCount(story: Story): Result<Unit> {
        if (story.starterOriginal || story.id.startsWith("starter_")) return Result.success(Unit)
        val docRef = db.collection("stories").document(story.id)
        return try {
            docRef.update(
                mapOf(
                    "playCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- SOCIAL: BOOKMARKS, LIKES, RATINGS, FOLLOWS ---
    fun observeBookmarkIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeLikeIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/likes"
        emitAll(
            db.collection("users").document(uid).collection("likes")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeRatings(userId: String): Flow<Map<String, Int>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/ratings"
        emitAll(
            db.collection("users").document(uid).collection("ratings")
                .snapshots()
                .map { snap ->
                    snap.documents.associate { doc ->
                        doc.id to ((doc.getLong("rating") ?: 0L).toInt())
                    }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeFollows(userId: String): Flow<List<UserFollow>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/follows"
        emitAll(
            db.collection("users").document(uid).collection("follows")
                .snapshots()
                .map { snap -> snap.toObjects(UserFollow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    suspend fun toggleBookmark(storyId: String, currentlyBookmarked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid).collection("bookmarks").document(storyId)
        return try {
            if (currentlyBookmarked) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "storyId" to storyId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(story: Story, currentlyLiked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val likeRef = db.collection("users").document(uid).collection("likes").document(story.id)
        return try {
            if (currentlyLiked) {
                likeRef.delete().await()
                if (!story.starterOriginal && story.likeCount > 0) {
                    db.collection("stories").document(story.id).update(
                        mapOf(
                            "likeCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "storyId" to story.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                if (!story.starterOriginal) {
                    db.collection("stories").document(story.id).update(
                        mapOf(
                            "likeCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likeRef.path)
            Result.failure(e)
        }
    }

    suspend fun rateStory(story: Story, previousRating: Int?, newRating: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val clamped = newRating.coerceIn(1, 5)
        val ratingRef = db.collection("users").document(uid).collection("ratings").document(story.id)
        return try {
            if (previousRating == null || previousRating == 0) {
                ratingRef.set(
                    mapOf(
                        "userId" to uid,
                        "storyId" to story.id,
                        "rating" to clamped.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                if (!story.starterOriginal) {
                    db.collection("stories").document(story.id).update(
                        mapOf(
                            "ratingSum" to FieldValue.increment(clamped.toLong()),
                            "ratingCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else {
                ratingRef.update(mapOf("rating" to clamped.toLong())).await()
                if (!story.starterOriginal) {
                    val delta = (clamped - previousRating).toLong()
                    db.collection("stories").document(story.id).update(
                        mapOf(
                            "ratingSum" to FieldValue.increment(delta),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ratingRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(creatorId: String, creatorName: String, currentlyFollowing: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val followRef = db.collection("users").document(uid).collection("follows").document(creatorId)
        return try {
            if (currentlyFollowing) {
                followRef.delete().await()
            } else {
                followRef.set(
                    mapOf(
                        "userId" to uid,
                        "creatorId" to creatorId,
                        "creatorName" to creatorName.take(60).ifBlank { "Creator" },
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, followRef.path)
            Result.failure(e)
        }
    }

    // --- PLAY SESSIONS, MESSAGES, MEMORIES ---
    fun observeSessions(userId: String): Flow<List<PlaySession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions"
        emitAll(
            db.collection("users").document(uid).collection("sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { it.toPlaySessionSafe() }
                        .sortedByDescending { it.lastPlayedAt ?: it.startedAt ?: Timestamp(0, 0) }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeSession(userId: String, sessionId: String): Flow<PlaySession?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions/$sessionId"
        emitAll(
            db.collection("users").document(uid).collection("sessions").document(sessionId)
                .snapshots()
                .map { snap -> if (snap.exists()) snap.toPlaySessionSafe() else null }
                .catch { handleStreamError(it, OperationType.GET, path, uid) }
        )
    }

    fun observeMessages(userId: String, sessionId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions/$sessionId/messages"
        emitAll(
            db.collection("users").document(uid).collection("sessions").document(sessionId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeMemories(userId: String, sessionId: String): Flow<List<NpcMemory>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions/$sessionId/memories"
        emitAll(
            db.collection("users").document(uid).collection("sessions").document(sessionId)
                .collection("memories")
                .snapshots()
                .map { snap -> snap.toObjects(NpcMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createOrResetSession(
        story: Story,
        protagonistName: String,
        existingSessionId: String? = null,
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sessionId = existingSessionId?.takeIf { it.isNotBlank() }
            ?: "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)

        return try {
            if (existingSessionId != null) {
                val oldMessages = sessionRef.collection("messages").get().await()
                oldMessages.documents.forEach { it.reference.delete().await() }
                val oldMemories = sessionRef.collection("memories").get().await()
                oldMemories.documents.forEach { it.reference.delete().await() }
                sessionRef.delete().await()
            }

            val initialLocation = story.openingScene.take(120).ifBlank { "Opening Scene" }
            val initialTimeOfDay = inferTimeOfDay(story.openingScene)
            val npcStates = story.npcs.associate { npc ->
                val rel = story.relationships.firstOrNull { it.characterB == npc.id }
                npc.id to NpcRuntimeState(
                    mood = "curious",
                    currentGoal = npc.goals.take(160),
                    location = initialLocation.take(90),
                    trust = rel?.initialTrust ?: 50L,
                    affection = rel?.initialAffection ?: 50L,
                    fear = 10L,
                    respect = rel?.initialRespect ?: 50L,
                    tension = rel?.initialTension ?: 25L,
                )
            }
            val initialChoices = StarterStories.initialChoicesFor(story)
            val openingNpc = story.npcs.firstOrNull { it.id == story.openingNpcId } ?: story.npcs.firstOrNull()
            val rawOpener = story.openingMessage.trim()
            val openerWithSpeaker = when {
                rawOpener.isNotBlank() -> rawOpener
                openingNpc != null -> {
                    val line = openingNpc.sampleLines.firstOrNull() ?: "Hey, kahan hai tu?"
                    "${openingNpc.name}: \"$line\""
                }
                else -> "Haan, batao kya scene hai?"
            }
            val unifiedOpeningText = openerWithSpeaker
                .take(1950)
                .ifBlank { story.hook.ifBlank { "Kahani shuru hoti hai..." } }

            val session = PlaySession(
                userId = uid,
                storyId = story.id,
                storyTitle = story.title,
                storyGenre = story.genre,
                protagonistName = protagonistName.trim().ifBlank { story.protagonist.defaultName.ifBlank { "Prem" } }.take(40),
                currentDay = 1L,
                timeOfDay = initialTimeOfDay,
                currentLocation = initialLocation,
                turnCount = 0L,
                status = "active",
                lastSnippet = unifiedOpeningText.take(300),
                worldFlags = emptyList(),
                npcStates = npcStates,
                currentChoices = initialChoices,
            )
            sessionRef.set(session.toCreateMap()).await()

            val npcMsg = ChatMessage(
                userId = uid,
                senderType = "npc",
                characterId = openingNpc?.id ?: "narrator",
                characterName = openingNpc?.name ?: story.title,
                text = unifiedOpeningText,
                emotionTag = "curious",
                choiceId = "",
                turnNo = 0L,
            )
            sessionRef.collection("messages").document("msg_0_npc").set(npcMsg.toCreateMap()).await()

            incrementPlayCount(story)
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sessionRef.path)
            Result.failure(e)
        }
    }

    suspend fun appendUserMessage(
        sessionId: String,
        text: String,
        choiceId: String,
        turnNo: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgId = "msg_${turnNo}_u_${System.currentTimeMillis()}"
        val msgRef = db.collection("users").document(uid)
            .collection("sessions").document(sessionId)
            .collection("messages").document(msgId)
        return try {
            val msg = ChatMessage(
                userId = uid,
                senderType = "user",
                characterId = "protagonist",
                characterName = "You",
                text = text.trim().take(2000),
                emotionTag = "",
                choiceId = choiceId.take(128),
                turnNo = turnNo,
            )
            msgRef.set(msg.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(sessionId: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (messageId.isBlank()) return Result.failure(IllegalArgumentException("Message ID required"))
        val msgRef = db.collection("users").document(uid)
            .collection("sessions").document(sessionId)
            .collection("messages").document(messageId)
        return try {
            msgRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun commitTurnOutcome(
        sessionId: String,
        turnNo: Long,
        newDay: Long,
        newTimeOfDay: String,
        newLocation: String,
        newStatus: String,
        unlockedEndingId: String?,
        unlockedEndingTitle: String?,
        lastSnippet: String,
        worldFlags: List<String>,
        npcStates: Map<String, NpcRuntimeState>,
        nextChoices: List<ChoiceOption>,
        narrationText: String?,
        sceneHeader: String?,
        npcBubbles: List<ChatMessage>,
        newMemories: List<NpcMemory>,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
        return try {
            if (!narrationText.isNullOrBlank()) {
                val narrId = "msg_${turnNo}_narr_${System.currentTimeMillis()}"
                val narrMsg = ChatMessage(
                    userId = uid,
                    senderType = "narrator",
                    characterId = "narrator",
                    characterName = sceneHeader ?: "Scene Update",
                    text = narrationText.take(2000),
                    emotionTag = "scene",
                    choiceId = "",
                    turnNo = turnNo,
                )
                sessionRef.collection("messages").document(narrId).set(narrMsg.toCreateMap()).await()
            }

            npcBubbles.forEachIndexed { index, bubble ->
                val msgId = "msg_${turnNo}_n_${index}_${System.currentTimeMillis() + index}"
                sessionRef.collection("messages").document(msgId)
                    .set(bubble.copy(userId = uid, turnNo = turnNo).toCreateMap()).await()
            }

            newMemories.forEachIndexed { index, mem ->
                val memId = "mem_${turnNo}_${index}_${System.currentTimeMillis() + index}"
                sessionRef.collection("memories").document(memId)
                    .set(mem.copy(userId = uid, turnNo = turnNo).toCreateMap()).await()
            }

            val updatePayload = buildMap<String, Any> {
                put("currentDay", newDay.coerceIn(1L, 3650L))
                put("timeOfDay", newTimeOfDay.take(40).ifBlank { "Night" })
                put("currentLocation", newLocation.take(120))
                put("turnCount", turnNo)
                put("status", newStatus.takeIf { it in listOf("active", "completed") } ?: "active")
                if (!unlockedEndingId.isNullOrBlank()) put("unlockedEndingId", unlockedEndingId.take(128))
                if (!unlockedEndingTitle.isNullOrBlank()) put("unlockedEndingTitle", unlockedEndingTitle.take(120))
                put("lastSnippet", lastSnippet.take(300))
                put("worldFlags", worldFlags.take(60))
                put("npcStates", npcStates.mapValues { (_, v) -> v.toMap() })
                put("currentChoices", nextChoices.take(6).map { it.toMap() })
                put("lastPlayedAt", FieldValue.serverTimestamp())
            }
            sessionRef.update(updatePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sessionRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sessionRef = db.collection("users").document(uid).collection("sessions").document(sessionId)
        return try {
            sessionRef.collection("messages").get().await().documents.forEach { it.reference.delete().await() }
            sessionRef.collection("memories").get().await().documents.forEach { it.reference.delete().await() }
            sessionRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, sessionRef.path)
            Result.failure(e)
        }
    }

    // --- MODERATION REPORTS & DELETE MY DATA ---
    suspend fun submitReport(
        targetType: String,
        storyId: String,
        storyTitle: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val reportRef = db.collection("reports").document(reportId)
        return try {
            reportRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to (targetType.takeIf { it in listOf("story", "message") } ?: "story"),
                    "storyId" to storyId.take(128).ifBlank { "unknown" },
                    "storyTitle" to storyTitle.take(120).ifBlank { "Untitled" },
                    "reason" to reason.take(120).ifBlank { "Inappropriate content" },
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, reportRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)
        return try {
            val sessions = userRef.collection("sessions").get().await()
            for (sess in sessions.documents) {
                sess.reference.collection("messages").get().await().documents.forEach { it.reference.delete().await() }
                sess.reference.collection("memories").get().await().documents.forEach { it.reference.delete().await() }
                sess.reference.delete().await()
            }
            userRef.collection("bookmarks").get().await().documents.forEach { it.reference.delete().await() }
            userRef.collection("likes").get().await().documents.forEach { it.reference.delete().await() }
            userRef.collection("ratings").get().await().documents.forEach { it.reference.delete().await() }
            userRef.collection("follows").get().await().documents.forEach { it.reference.delete().await() }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userRef.path)
            Result.failure(e)
        }
    }
}

private fun inferTimeOfDay(sceneText: String): String {
    val lower = sceneText.lowercase()
    return when {
        "morning" in lower || "subah" in lower || "am" in lower && !("1:" in lower || "11:" in lower || "12:" in lower) -> "Morning"
        "afternoon" in lower || "dopahar" in lower -> "Afternoon"
        "evening" in lower || "shaam" in lower -> "Evening"
        else -> "Night"
    }
}

// --- SAFE SNAPSHOT DESERIALIZERS (ZERO ClassCastException RISK) ---
@Suppress("UNCHECKED_CAST")
private fun DocumentSnapshot.toStorySafe(): Story? {
    val data = data ?: return null
    val legacyFirstChap = (data["chapters"] as? List<*>)?.firstOrNull() as? Map<String, Any?>
    val openingScene = (data["openingScene"] as? String)?.takeIf { it.isNotBlank() }
        ?: (legacyFirstChap?.get("sceneSetting") as? String).orEmpty()
    val openingNpcId = (data["openingNpcId"] as? String)?.takeIf { it.isNotBlank() }
        ?: (legacyFirstChap?.get("openingNpcId") as? String).orEmpty()
    val openingMessage = (data["openingMessage"] as? String)?.takeIf { it.isNotBlank() }
        ?: (legacyFirstChap?.get("openingMessage") as? String).orEmpty()

    return Story(
        id = id,
        creatorId = (data["creatorId"] as? String).orEmpty(),
        creatorName = (data["creatorName"] as? String).orEmpty(),
        title = (data["title"] as? String).orEmpty(),
        hook = (data["hook"] as? String).orEmpty(),
        synopsis = (data["synopsis"] as? String).orEmpty(),
        genre = (data["genre"] as? String).orEmpty().ifBlank { "Drama" },
        mood = (data["mood"] as? String).orEmpty().ifBlank { "Dramatic" },
        tags = (data["tags"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
        contentRating = (data["contentRating"] as? String).orEmpty().ifBlank { "16+" },
        hinglishLevel = (data["hinglishLevel"] as? String).orEmpty().ifBlank { "Natural Hinglish" },
        coverKey = (data["coverKey"] as? String).orEmpty().ifBlank { "cover_romance_chai" },
        coverUri = data["coverUri"] as? String,
        galleryUris = (data["galleryUris"] as? List<*>)?.mapNotNull { it as? String }?.filter { it.isNotBlank() }.orEmpty(),
        status = (data["status"] as? String).orEmpty().ifBlank { "draft" },
        playCount = (data["playCount"] as? Number)?.toLong() ?: 0L,
        likeCount = (data["likeCount"] as? Number)?.toLong() ?: 0L,
        ratingSum = (data["ratingSum"] as? Number)?.toLong() ?: 0L,
        ratingCount = (data["ratingCount"] as? Number)?.toLong() ?: 0L,
        protagonist = ProtagonistSpec.fromMap(data["protagonist"] as? Map<String, Any?>),
        npcs = (data["npcs"] as? List<*>)?.mapNotNull { NpcSpec.fromMap(it as? Map<String, Any?>) }.orEmpty(),
        relationships = (data["relationships"] as? List<*>)?.mapNotNull { RelationshipSpec.fromMap(it as? Map<String, Any?>) }.orEmpty(),
        openingScene = openingScene,
        openingNpcId = openingNpcId,
        openingMessage = openingMessage,
        endings = (data["endings"] as? List<*>)?.mapNotNull { EndingSpec.fromMap(it as? Map<String, Any?>) }.orEmpty(),
        starterOriginal = false,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    )
}

@Suppress("UNCHECKED_CAST")
private fun DocumentSnapshot.toPlaySessionSafe(): PlaySession? {
    val data = data ?: return null
    val rawNpcStates = data["npcStates"] as? Map<String, Any?> ?: emptyMap()
    val parsedNpcStates = rawNpcStates.mapValues { (_, v) ->
        NpcRuntimeState.fromMap(v as? Map<String, Any?>)
    }
    val rawChoices = data["currentChoices"] as? List<*> ?: emptyList<Any?>()
    val parsedChoices = rawChoices.mapNotNull { ChoiceOption.fromMap(it as? Map<String, Any?>) }

    return PlaySession(
        id = id,
        userId = (data["userId"] as? String).orEmpty(),
        storyId = (data["storyId"] as? String).orEmpty(),
        storyTitle = (data["storyTitle"] as? String).orEmpty(),
        storyGenre = (data["storyGenre"] as? String).orEmpty(),
        protagonistName = (data["protagonistName"] as? String).orEmpty().ifBlank { "Prem" },
        currentDay = ((data["currentDay"] as? Number)?.toLong() ?: 1L).coerceAtLeast(1L),
        timeOfDay = (data["timeOfDay"] as? String).orEmpty().ifBlank { "Night" },
        currentLocation = (data["currentLocation"] as? String).orEmpty(),
        turnCount = (data["turnCount"] as? Number)?.toLong() ?: 0L,
        status = (data["status"] as? String).orEmpty().ifBlank { "active" },
        unlockedEndingId = data["unlockedEndingId"] as? String,
        unlockedEndingTitle = data["unlockedEndingTitle"] as? String,
        lastSnippet = (data["lastSnippet"] as? String).orEmpty(),
        worldFlags = (data["worldFlags"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
        npcStates = parsedNpcStates,
        currentChoices = parsedChoices,
        startedAt = getTimestamp("startedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        lastPlayedAt = getTimestamp("lastPlayedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
    )
}
