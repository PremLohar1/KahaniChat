package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarUrl: String? = null,
    val ageConfirmed16Plus: Boolean = false,
    val preferredTheme: String = "dark",
    val hinglishStyle: String = "hinglish",
    val showRelationshipHints: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("displayName", displayName.take(50).ifBlank { "Reader" })
        if (!avatarUrl.isNullOrBlank()) put("avatarUrl", avatarUrl.take(500))
        put("ageConfirmed16Plus", ageConfirmed16Plus)
        put("preferredTheme", preferredTheme.takeIf { it in listOf("system", "light", "dark") } ?: "system")
        put("hinglishStyle", hinglishStyle.takeIf { it in listOf("hinglish", "hindi_devanagari", "english") } ?: "hinglish")
        put("showRelationshipHints", showRelationshipHints)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ProtagonistSpec(
    val defaultName: String = "Prem",
    val gender: String = "Any",
    val age: Long = 18L,
    val background: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "defaultName" to defaultName.take(40).ifBlank { "Prem" },
        "gender" to gender.take(30).ifBlank { "Any" },
        "age" to age.coerceIn(16L, 99L),
        "background" to background.take(400),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): ProtagonistSpec {
            if (map == null) return ProtagonistSpec()
            return ProtagonistSpec(
                defaultName = (map["defaultName"] as? String).orEmpty().ifBlank { "Prem" },
                gender = (map["gender"] as? String).orEmpty().ifBlank { "Any" },
                age = (map["age"] as? Number)?.toLong() ?: 18L,
                background = (map["background"] as? String).orEmpty(),
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class NpcSpec(
    val id: String = "",
    val name: String = "",
    val nickname: String = "",
    val gender: String = "",
    val age: Long = 22L,
    val role: String = "Ally",
    val extroversion: Long = 60L,
    val temper: Long = 40L,
    val trusting: Long = 50L,
    val personalityTags: List<String> = emptyList(),
    val speakingStyle: String = "",
    val sampleLines: List<String> = emptyList(),
    val backstory: String = "",
    val goals: String = "",
    val fears: String = "",
    val secrets: String = "",
    val likes: String = "",
    val dislikes: String = "",
    val knowledgeBoundaries: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.ifBlank { name.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "npc_1" } },
        "name" to name.take(60),
        "nickname" to nickname.take(40),
        "gender" to gender.take(30),
        "age" to age.coerceIn(16L, 99L),
        "role" to role.take(40),
        "extroversion" to extroversion.coerceIn(0L, 100L),
        "temper" to temper.coerceIn(0L, 100L),
        "trusting" to trusting.coerceIn(0L, 100L),
        "personalityTags" to personalityTags.take(8),
        "speakingStyle" to speakingStyle.take(300),
        "sampleLines" to sampleLines.take(8),
        "backstory" to backstory.take(600),
        "goals" to goals.take(300),
        "fears" to fears.take(300),
        "secrets" to secrets.take(400),
        "likes" to likes.take(200),
        "dislikes" to dislikes.take(200),
        "knowledgeBoundaries" to knowledgeBoundaries.take(400),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): NpcSpec {
            if (map == null) return NpcSpec()
            @Suppress("UNCHECKED_CAST")
            return NpcSpec(
                id = (map["id"] as? String).orEmpty(),
                name = (map["name"] as? String).orEmpty(),
                nickname = (map["nickname"] as? String).orEmpty(),
                gender = (map["gender"] as? String).orEmpty(),
                age = (map["age"] as? Number)?.toLong() ?: 22L,
                role = (map["role"] as? String).orEmpty().ifBlank { "Ally" },
                extroversion = (map["extroversion"] as? Number)?.toLong() ?: 60L,
                temper = (map["temper"] as? Number)?.toLong() ?: 40L,
                trusting = (map["trusting"] as? Number)?.toLong() ?: 50L,
                personalityTags = (map["personalityTags"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                speakingStyle = (map["speakingStyle"] as? String).orEmpty(),
                sampleLines = (map["sampleLines"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                backstory = (map["backstory"] as? String).orEmpty(),
                goals = (map["goals"] as? String).orEmpty(),
                fears = (map["fears"] as? String).orEmpty(),
                secrets = (map["secrets"] as? String).orEmpty(),
                likes = (map["likes"] as? String).orEmpty(),
                dislikes = (map["dislikes"] as? String).orEmpty(),
                knowledgeBoundaries = (map["knowledgeBoundaries"] as? String).orEmpty(),
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class RelationshipSpec(
    val characterA: String = "protagonist",
    val characterB: String = "",
    val type: String = "friend",
    val description: String = "",
    val initialTrust: Long = 50L,
    val initialAffection: Long = 50L,
    val initialTension: Long = 20L,
    val initialRespect: Long = 50L,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "characterA" to characterA.take(60),
        "characterB" to characterB.take(60),
        "type" to type.take(40),
        "description" to description.take(300),
        "initialTrust" to initialTrust.coerceIn(0L, 100L),
        "initialAffection" to initialAffection.coerceIn(0L, 100L),
        "initialTension" to initialTension.coerceIn(0L, 100L),
        "initialRespect" to initialRespect.coerceIn(0L, 100L),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): RelationshipSpec {
            if (map == null) return RelationshipSpec()
            return RelationshipSpec(
                characterA = (map["characterA"] as? String).orEmpty().ifBlank { "protagonist" },
                characterB = (map["characterB"] as? String).orEmpty(),
                type = (map["type"] as? String).orEmpty().ifBlank { "friend" },
                description = (map["description"] as? String).orEmpty(),
                initialTrust = (map["initialTrust"] as? Number)?.toLong() ?: 50L,
                initialAffection = (map["initialAffection"] as? Number)?.toLong() ?: 50L,
                initialTension = (map["initialTension"] as? Number)?.toLong() ?: 20L,
                initialRespect = (map["initialRespect"] as? Number)?.toLong() ?: 50L,
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class EndingSpec(
    val id: String = "",
    val title: String = "",
    val conditionHint: String = "",
    val minTrust: Long = 0L,
    val minAffection: Long = 0L,
    val maxTension: Long = 100L,
    val requiredFlag: String = "",
    val text: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.ifBlank { "ending_1" },
        "title" to title.take(100),
        "conditionHint" to conditionHint.take(240),
        "minTrust" to minTrust.coerceIn(0L, 100L),
        "minAffection" to minAffection.coerceIn(0L, 100L),
        "maxTension" to maxTension.coerceIn(0L, 100L),
        "requiredFlag" to requiredFlag.take(80),
        "text" to text.take(800),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): EndingSpec {
            if (map == null) return EndingSpec()
            return EndingSpec(
                id = (map["id"] as? String).orEmpty(),
                title = (map["title"] as? String).orEmpty(),
                conditionHint = (map["conditionHint"] as? String).orEmpty(),
                minTrust = (map["minTrust"] as? Number)?.toLong() ?: 0L,
                minAffection = (map["minAffection"] as? Number)?.toLong() ?: 0L,
                maxTension = (map["maxTension"] as? Number)?.toLong() ?: 100L,
                requiredFlag = (map["requiredFlag"] as? String).orEmpty(),
                text = (map["text"] as? String).orEmpty(),
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val title: String = "",
    val hook: String = "",
    val synopsis: String = "",
    val genre: String = "Drama",
    val mood: String = "Intense",
    val tags: List<String> = emptyList(),
    val contentRating: String = "16+",
    val hinglishLevel: String = "Natural Hinglish",
    val coverKey: String = "cover_romance_chai",
    val coverUri: String? = null,
    val galleryUris: List<String> = emptyList(),
    val status: String = "draft",
    val playCount: Long = 0L,
    val likeCount: Long = 0L,
    val ratingSum: Long = 0L,
    val ratingCount: Long = 0L,
    val protagonist: ProtagonistSpec = ProtagonistSpec(),
    val npcs: List<NpcSpec> = emptyList(),
    val relationships: List<RelationshipSpec> = emptyList(),
    val openingScene: String = "",
    val openingNpcId: String = "",
    val openingMessage: String = "",
    val endings: List<EndingSpec> = emptyList(),
    val starterOriginal: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val averageRating: Double
        get() = if (ratingCount <= 0L) 0.0 else ratingSum.toDouble() / ratingCount.toDouble()

    fun toCreateMap(uid: String, creatorDisplayName: String, targetStatus: String): Map<String, Any> = buildMap {
        put("creatorId", uid)
        put("creatorName", creatorDisplayName.take(60).ifBlank { "Kahaani Creator" })
        put("title", title.trim().take(100))
        put("hook", hook.trim().take(240))
        put("synopsis", synopsis.trim().take(2000))
        put("genre", genre.trim().take(40).ifBlank { "Drama" })
        put("mood", mood.trim().take(40).ifBlank { "Dramatic" })
        put("tags", tags.map { it.trim().take(24) }.filter { it.isNotBlank() }.take(10))
        put("contentRating", contentRating.takeIf { it in listOf("16+", "18+") } ?: "16+")
        put("hinglishLevel", hinglishLevel.take(40).ifBlank { "Natural Hinglish" })
        put("coverKey", coverKey.take(80).ifBlank { "cover_romance_chai" })
        if (!coverUri.isNullOrBlank()) put("coverUri", coverUri.take(500))
        val cleanGallery = galleryUris.map { it.trim().take(500) }.filter { it.isNotBlank() }.distinct().take(10)
        if (cleanGallery.isNotEmpty()) put("galleryUris", cleanGallery)
        put("status", targetStatus.takeIf { it in listOf("draft", "published") } ?: "draft")
        put("playCount", 0L)
        put("likeCount", 0L)
        put("ratingSum", 0L)
        put("ratingCount", 0L)
        put("protagonist", protagonist.toMap())
        put("npcs", npcs.take(10).map { it.toMap() })
        put("relationships", relationships.take(25).map { it.toMap() })
        put("openingScene", openingScene.trim().take(300))
        put("openingNpcId", openingNpcId.trim().take(60))
        put("openingMessage", openingMessage.trim().take(2000))
        put("endings", endings.take(10).map { it.toMap() })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(targetStatus: String): Map<String, Any> = buildMap {
        put("title", title.trim().take(100))
        put("hook", hook.trim().take(240))
        put("synopsis", synopsis.trim().take(2000))
        put("genre", genre.trim().take(40).ifBlank { "Drama" })
        put("mood", mood.trim().take(40).ifBlank { "Dramatic" })
        put("tags", tags.map { it.trim().take(24) }.filter { it.isNotBlank() }.take(10))
        put("contentRating", contentRating.takeIf { it in listOf("16+", "18+") } ?: "16+")
        put("hinglishLevel", hinglishLevel.take(40).ifBlank { "Natural Hinglish" })
        put("coverKey", coverKey.take(80).ifBlank { "cover_romance_chai" })
        if (!coverUri.isNullOrBlank()) put("coverUri", coverUri.take(500))
        put("galleryUris", galleryUris.map { it.trim().take(500) }.filter { it.isNotBlank() }.distinct().take(10))
        put("status", targetStatus.takeIf { it in listOf("draft", "published") } ?: "draft")
        put("protagonist", protagonist.toMap())
        put("npcs", npcs.take(10).map { it.toMap() })
        put("relationships", relationships.take(25).map { it.toMap() })
        put("openingScene", openingScene.trim().take(300))
        put("openingNpcId", openingNpcId.trim().take(60))
        put("openingMessage", openingMessage.trim().take(2000))
        put("endings", endings.take(10).map { it.toMap() })
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class NpcRuntimeState(
    val mood: String = "curious",
    val currentGoal: String = "",
    val location: String = "",
    val trust: Long = 50L,
    val affection: Long = 50L,
    val fear: Long = 10L,
    val respect: Long = 50L,
    val tension: Long = 20L,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "mood" to mood.take(40),
        "currentGoal" to currentGoal.take(200),
        "location" to location.take(100),
        "trust" to trust.coerceIn(0L, 100L),
        "affection" to affection.coerceIn(0L, 100L),
        "fear" to fear.coerceIn(0L, 100L),
        "respect" to respect.coerceIn(0L, 100L),
        "tension" to tension.coerceIn(0L, 100L),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): NpcRuntimeState {
            if (map == null) return NpcRuntimeState()
            return NpcRuntimeState(
                mood = (map["mood"] as? String).orEmpty().ifBlank { "curious" },
                currentGoal = (map["currentGoal"] as? String).orEmpty(),
                location = (map["location"] as? String).orEmpty(),
                trust = (map["trust"] as? Number)?.toLong() ?: 50L,
                affection = (map["affection"] as? Number)?.toLong() ?: 50L,
                fear = (map["fear"] as? Number)?.toLong() ?: 10L,
                respect = (map["respect"] as? Number)?.toLong() ?: 50L,
                tension = (map["tension"] as? Number)?.toLong() ?: 20L,
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChoiceOption(
    val id: String = "",
    val label: String = "",
    val tone: String = "neutral",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.take(60),
        "label" to label.take(140),
        "tone" to tone.take(30),
    )

    companion object {
        fun fromMap(map: Map<String, Any?>?): ChoiceOption {
            if (map == null) return ChoiceOption()
            return ChoiceOption(
                id = (map["id"] as? String).orEmpty(),
                label = (map["label"] as? String).orEmpty(),
                tone = (map["tone"] as? String).orEmpty().ifBlank { "neutral" },
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PlaySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storyId: String = "",
    val storyTitle: String = "",
    val storyGenre: String = "",
    val protagonistName: String = "Prem",
    val currentDay: Long = 1L,
    val timeOfDay: String = "Night",
    val currentLocation: String = "",
    val turnCount: Long = 0L,
    val status: String = "active",
    val unlockedEndingId: String? = null,
    val unlockedEndingTitle: String? = null,
    val lastSnippet: String = "",
    val worldFlags: List<String> = emptyList(),
    val npcStates: Map<String, NpcRuntimeState> = emptyMap(),
    val currentChoices: List<ChoiceOption> = emptyList(),
    val startedAt: Timestamp? = null,
    val lastPlayedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("storyId", storyId)
        put("storyTitle", storyTitle.take(120))
        put("storyGenre", storyGenre.take(40))
        put("protagonistName", protagonistName.take(40).ifBlank { "Prem" })
        put("currentDay", currentDay.coerceIn(1L, 3650L))
        put("timeOfDay", timeOfDay.take(40).ifBlank { "Night" })
        put("currentLocation", currentLocation.take(120))
        put("turnCount", turnCount.coerceAtLeast(0L))
        put("status", status.takeIf { it in listOf("active", "completed") } ?: "active")
        if (!unlockedEndingId.isNullOrBlank()) put("unlockedEndingId", unlockedEndingId.take(128))
        if (!unlockedEndingTitle.isNullOrBlank()) put("unlockedEndingTitle", unlockedEndingTitle.take(120))
        put("lastSnippet", lastSnippet.take(300))
        put("worldFlags", worldFlags.take(60))
        put("npcStates", npcStates.mapValues { (_, v) -> v.toMap() })
        put("currentChoices", currentChoices.take(6).map { it.toMap() })
        put("startedAt", FieldValue.serverTimestamp())
        put("lastPlayedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderType: String = "npc",
    val characterId: String = "",
    val characterName: String = "",
    val text: String = "",
    val emotionTag: String = "",
    val choiceId: String = "",
    val turnNo: Long = 0L,
    val createdAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "senderType" to (senderType.takeIf { it in listOf("user", "npc", "narrator", "system") } ?: "npc"),
        "characterId" to characterId.take(128),
        "characterName" to characterName.take(60),
        "text" to text.take(2000).ifBlank { "..." },
        "emotionTag" to emotionTag.take(40),
        "choiceId" to choiceId.take(128),
        "turnNo" to turnNo.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class NpcMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val characterId: String = "",
    val memoryType: String = "episodic",
    val content: String = "",
    val importance: Long = 5L,
    val emotionTag: String = "neutral",
    val turnNo: Long = 0L,
    val createdAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "characterId" to characterId.take(128),
        "memoryType" to (memoryType.takeIf { it in listOf("episodic", "semantic", "reflection") } ?: "episodic"),
        "content" to content.take(500).ifBlank { "Interaction occurred." },
        "importance" to importance.coerceIn(1L, 10L),
        "emotionTag" to emotionTag.take(40),
        "turnNo" to turnNo.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class UserFollow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val createdAt: Timestamp? = null,
)
