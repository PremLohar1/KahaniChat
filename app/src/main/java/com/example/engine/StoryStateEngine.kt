package com.example.engine

import com.example.model.EndingSpec
import com.example.model.NpcMemory
import com.example.model.NpcRuntimeState
import com.example.model.PlaySession
import com.example.model.Story
import kotlin.math.max

data class ValidatedTurnResult(
    val nextDay: Long,
    val dayChanged: Boolean,
    val nextTimeOfDay: String,
    val nextLocation: String,
    val unlockedEnding: EndingSpec?,
    val updatedNpcStates: Map<String, NpcRuntimeState>,
    val updatedWorldFlags: List<String>,
    val sanitizedBubbles: List<String>,
)

object StoryStateEngine {

    private val distressPatterns = listOf(
        "kill myself", "end my life", "want to die", "suicide", "mar jaana chahta",
        "khudkushi", "self harm", "cut myself", "jeena nahi", "zindagi khatam",
    )

    private val assistantLeakPatterns = listOf(
        "as an ai", "as a language model", "i am an ai", "main ek ai",
        "cannot assist with", "i'm sorry, i cannot", "openai", "gemini",
    )

    fun detectSevereDistress(userInput: String): Boolean {
        val lower = userInput.lowercase()
        return distressPatterns.any { it in lower }
    }

    /**
     * Per-NPC isolated memory retrieval combining recency, importance (1..10), and token relevance.
     */
    fun retrieveTopMemories(
        allMemories: List<NpcMemory>,
        characterId: String,
        currentTurn: Long,
        queryText: String,
        topK: Int = 6,
    ): List<NpcMemory> {
        val npcMemories = allMemories.filter { it.characterId == characterId }
        if (npcMemories.isEmpty()) return emptyList()

        val queryTokens = queryText.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()

        return npcMemories.sortedByDescending { memory ->
            val age = max(0L, currentTurn - memory.turnNo)
            val recencyScore = 10.0 / (1.0 + age * 0.15)
            val importanceScore = memory.importance.toDouble() * 1.4
            val memTokens = memory.content.lowercase().split(Regex("[^a-z0-9]+")).toSet()
            val overlap = if (queryTokens.isEmpty()) 0 else queryTokens.intersect(memTokens).size
            val relevanceScore = overlap * 3.5 + if (memory.memoryType == "reflection") 2.0 else 0.0
            recencyScore + importanceScore + relevanceScore
        }.take(topK)
    }

    fun validateAndApplyTurn(
        story: Story,
        session: PlaySession,
        activeCharacterId: String,
        rawBubbles: List<String>,
        emotionAfter: String,
        trustDelta: Int,
        affectionDelta: Int,
        tensionDelta: Int,
        respectDelta: Int,
        fearDelta: Int,
        newFlags: List<String>,
        aiDayDelta: Int,
        aiTimeOfDay: String,
        aiLocation: String,
        aiSuggestedEndingId: String?,
    ): ValidatedTurnResult {
        val sanitizedBubbles = sanitizeNpcBubbles(rawBubbles)

        val currentStates = session.npcStates.toMutableMap()
        val existingNpcState = currentStates[activeCharacterId] ?: NpcRuntimeState()

        val boundedTrust = (existingNpcState.trust + trustDelta.coerceIn(-15, 15)).coerceIn(0L, 100L)
        val boundedAffection = (existingNpcState.affection + affectionDelta.coerceIn(-15, 15)).coerceIn(0L, 100L)
        val boundedTension = (existingNpcState.tension + tensionDelta.coerceIn(-15, 15)).coerceIn(0L, 100L)
        val boundedRespect = (existingNpcState.respect + respectDelta.coerceIn(-15, 15)).coerceIn(0L, 100L)
        val boundedFear = (existingNpcState.fear + fearDelta.coerceIn(-15, 15)).coerceIn(0L, 100L)

        val cleanLocation = aiLocation.trim().take(120).ifBlank {
            existingNpcState.location.ifBlank { session.currentLocation }
        }
        val cleanTimeOfDay = aiTimeOfDay.trim().take(40).ifBlank {
            session.timeOfDay.ifBlank { "Night" }
        }

        currentStates[activeCharacterId] = existingNpcState.copy(
            mood = emotionAfter.trim().take(40).ifBlank { existingNpcState.mood },
            location = cleanLocation,
            trust = boundedTrust,
            affection = boundedAffection,
            tension = boundedTension,
            respect = boundedRespect,
            fear = boundedFear,
        )

        val mergedFlags = (session.worldFlags + newFlags.map { it.trim().take(40) }.filter { it.isNotBlank() })
            .distinct()
            .take(60)

        val currentDay = session.currentDay.coerceAtLeast(1L)
        // Day advances ONLY when the user's chat moves time forward to a new day
        val boundedDayDelta = aiDayDelta.coerceIn(0, 30).toLong()
        val nextDay = (currentDay + boundedDayDelta).coerceAtMost(3650L)

        val nextTurn = session.turnCount + 1L
        // Story unfolds 100% from user chat: only unlock an ending when the AI detects a true chat climax
        val unlockedEnding = if (nextTurn >= 4L && !aiSuggestedEndingId.isNullOrBlank()) {
            evaluateEnding(
                story = story,
                primaryNpcState = currentStates.values.firstOrNull() ?: existingNpcState,
                worldFlags = mergedFlags,
                aiSuggestedEndingId = aiSuggestedEndingId,
                forceFinish = true,
            )
        } else {
            null
        }

        return ValidatedTurnResult(
            nextDay = nextDay,
            dayChanged = nextDay > currentDay,
            nextTimeOfDay = cleanTimeOfDay,
            nextLocation = cleanLocation,
            unlockedEnding = unlockedEnding,
            updatedNpcStates = currentStates,
            updatedWorldFlags = mergedFlags,
            sanitizedBubbles = sanitizedBubbles,
        )
    }

    private fun evaluateEnding(
        story: Story,
        primaryNpcState: NpcRuntimeState,
        worldFlags: List<String>,
        aiSuggestedEndingId: String?,
        forceFinish: Boolean,
    ): EndingSpec? {
        if (!forceFinish) return null
        val endings = story.endings
        if (endings.isEmpty()) return null

        // First try matching deterministic conditions
        val matched = endings.firstOrNull { ending ->
            val flagOk = ending.requiredFlag.isBlank() || ending.requiredFlag in worldFlags
            primaryNpcState.trust >= ending.minTrust &&
                primaryNpcState.affection >= ending.minAffection &&
                primaryNpcState.tension <= ending.maxTension &&
                flagOk
        }
        if (matched != null) return matched

        // Next honor AI suggestion if valid
        if (!aiSuggestedEndingId.isNullOrBlank()) {
            endings.firstOrNull { it.id == aiSuggestedEndingId }?.let { return it }
        }

        return endings.lastOrNull()
    }

    fun sanitizeNpcBubbles(rawBubbles: List<String>): List<String> {
        val cleaned = rawBubbles
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filterNot { bubble ->
                val lower = bubble.lowercase()
                assistantLeakPatterns.any { it in lower }
            }
        if (cleaned.isEmpty()) return listOf("Hmm... ek second ruk, sochne de.")
        val unified = cleaned.joinToString("\n\n").take(1900).trim()
        return listOf(unified)
    }
}
