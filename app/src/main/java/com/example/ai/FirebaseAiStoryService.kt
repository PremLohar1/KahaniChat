package com.example.ai

import android.util.Log
import com.example.model.ChatMessage
import com.example.model.ChoiceOption
import com.example.model.NpcMemory
import com.example.model.NpcRuntimeState
import com.example.model.NpcSpec
import com.example.model.PlaySession
import com.example.model.Story
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FirebaseAiStoryService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiTurnOutput(
    val innerThought: String,
    val intent: String,
    val activeCharacterId: String,
    val activeCharacterName: String,
    val messages: List<String>,
    val emotionAfter: String,
    val trustDelta: Int,
    val affectionDelta: Int,
    val tensionDelta: Int,
    val respectDelta: Int,
    val fearDelta: Int,
    val newWorldFlags: List<String>,
    val memoryContent: String,
    val memoryType: String,
    val memoryImportance: Int,
    val sceneNarration: String,
    val dayDelta: Int,
    val timeOfDay: String,
    val currentLocation: String,
    val unlockEndingId: String,
    val nextChoices: List<ChoiceOption>,
)

data class StoryAuditOutput(
    val isReadyToPublish: Boolean,
    val safetyPassed: Boolean,
    val summary: String,
    val suggestions: List<String>,
)

class FirebaseAiStoryService {

    // --- SCHEMAS ---
    private val turnResponseSchema = Schema.obj(
        properties = mapOf(
            "innerThought" to Schema.string("Private reasoning of the NPC + Director before replying."),
            "intent" to Schema.string("Goal-driven intent like comfort, tease, scold, deflect, confess, warn."),
            "activeCharacterId" to Schema.string("ID of the primary NPC leading this turn."),
            "activeCharacterName" to Schema.string("Display name of the primary NPC leading this turn."),
            "segmentLength" to Schema.enumeration(listOf("conversational", "balanced", "story_extended")),
            "message" to Schema.string("One cohesive Hinglish/English roleplay message. Use CONVERSATIONAL (35-70 words) for normal real-person chat—never too short/abrupt; BALANCED (70-105 words) for thoughtful replies; or STORY_EXTENDED (110-185 words) when the beat is part of storytelling, a dramatic confrontation, new scene setup, or deep reveal. Clearly separate *italicized thoughts/actions* from crisp spoken dialogue."),
            "emotionAfter" to Schema.string("One-word mood after replying, e.g. curious, annoyed, touched, tense."),
            "trustDelta" to Schema.integer("Trust change between -15 and +15."),
            "affectionDelta" to Schema.integer("Affection change between -15 and +15."),
            "tensionDelta" to Schema.integer("Tension change between -15 and +15."),
            "respectDelta" to Schema.integer("Respect change between -15 and +15."),
            "fearDelta" to Schema.integer("Fear change between -15 and +15."),
            "newWorldFlags" to Schema.array(items = Schema.string(), description = "Short snake_case plot flags unlocked."),
            "memoryContent" to Schema.string("Concise 1-sentence memory for this NPC to recall later."),
            "memoryType" to Schema.enumeration(listOf("episodic", "semantic", "reflection")),
            "memoryImportance" to Schema.integer("Importance 1 to 10."),
            "dayDelta" to Schema.integer("Number of days to advance (0 by default). ONLY set >= 1 when the user's latest chat explicitly sleeps, wakes up, skips to the next day/morning/week, or agrees to end today and meet tomorrow."),
            "timeOfDay" to Schema.string("Current time of day after this turn, e.g. Morning, Afternoon, Evening, Night, Late Night."),
            "currentLocation" to Schema.string("Current scene location based on the chat, e.g. Living Room, College Campus, Marine Drive."),
            "unlockEndingId" to Schema.string("Empty while the story continues; ONLY set to a matching ending ID if the user's chat brings the story to a genuine finale."),
            "nextChoices" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string("Short unique choice id"),
                        "label" to Schema.string("Natural spoken Hinglish reply option under 15 words"),
                        "tone" to Schema.string("Tone label like warm, bold, funny, defensive, honest"),
                    )
                ),
                description = "3 meaningful, human-sounding player reply options."
            ),
        ),
        optionalProperties = listOf("unlockEndingId", "newWorldFlags")
    )

    private val npcGeneratorSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string("Character first name"),
            "nickname" to Schema.string("Short nickname"),
            "gender" to Schema.string("Gender"),
            "age" to Schema.integer("Age 18 to 70"),
            "role" to Schema.string("Story role like Ally, Rival, Love Interest, Warden"),
            "extroversion" to Schema.integer("0 to 100"),
            "temper" to Schema.integer("0 to 100"),
            "trusting" to Schema.integer("0 to 100"),
            "personalityTags" to Schema.array(Schema.string(), "3 to 5 personality tags"),
            "speakingStyle" to Schema.string("How this character texts in Hinglish"),
            "sampleLines" to Schema.array(Schema.string(), "5 authentic Hinglish text sample lines"),
            "backstory" to Schema.string("2-3 sentences backstory"),
            "goals" to Schema.string("Character's active goal"),
            "fears" to Schema.string("Character's fear"),
            "secrets" to Schema.string("Hidden secret they don't reveal easily"),
            "knowledgeBoundaries" to Schema.string("What they know and do NOT know"),
        )
    )

    private val reflectionSchema = Schema.obj(
        properties = mapOf(
            "reflection" to Schema.string("One sharp high-level Hinglish/English insight about the player."),
            "importance" to Schema.integer("Importance 7 to 10."),
            "emotionTag" to Schema.string("Dominant emotion."),
        )
    )

    private val auditSchema = Schema.obj(
        properties = mapOf(
            "isReadyToPublish" to Schema.boolean("True if coherent and safe."),
            "safetyPassed" to Schema.boolean("True if no harmful/illegal/minor-unsafe content."),
            "summary" to Schema.string("Brief 1-2 sentence assessment."),
            "suggestions" to Schema.array(Schema.string(), "Up to 4 actionable suggestions to improve the story."),
        )
    )

    private val suggestionsSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string("Short unique id"),
                        "label" to Schema.string("Natural Hinglish reply idea under 14 words"),
                        "tone" to Schema.string("Tone like warm, teasing, bold, cautious"),
                    )
                ),
                description = "3 crisp Hinglish reply suggestions for the player."
            )
        )
    )

    // --- LAZY MODELS (PRIMARY: gemini-4-hydrogen LOW, FALLBACK: gemini-3.5-flash-lite MINIMAL) ---
    private fun buildJsonModel(modelName: String, level: ThinkingLevel, schema: Schema, maxTokens: Int = 4096): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTurnModel by lazy { buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, turnResponseSchema, 4096) }
    private val fallbackTurnModel by lazy { buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, turnResponseSchema, 4096) }

    private val primaryNpcModel by lazy { buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, npcGeneratorSchema, 4096) }
    private val fallbackNpcModel by lazy { buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, npcGeneratorSchema, 4096) }

    private val primaryReflectionModel by lazy { buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, reflectionSchema, 2048) }
    private val fallbackReflectionModel by lazy { buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, reflectionSchema, 2048) }

    private val primaryAuditModel by lazy { buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, auditSchema, 2048) }
    private val fallbackAuditModel by lazy { buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, auditSchema, 2048) }

    private val primarySuggestionModel by lazy { buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, suggestionsSchema, 1024) }
    private val fallbackSuggestionModel by lazy { buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW, suggestionsSchema, 2048) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
    ): JSONObject {
        val raw = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (raw.isBlank()) throw IllegalStateException("AI returned an empty response.")
        return JSONObject(raw)
    }

    suspend fun generateStoryTurn(
        story: Story,
        session: PlaySession,
        recentMessages: List<ChatMessage>,
        retrievedMemories: List<NpcMemory>,
        userInput: String,
        languagePreference: String,
    ): AiTurnOutput {
        val primaryNpc = story.npcs.firstOrNull { it.id == story.openingNpcId }
            ?: story.npcs.firstOrNull()
            ?: NpcSpec(id = "npc_1", name = "Narrator")

        val npcRoster = story.npcs.joinToString("\n") { npc ->
            val state = session.npcStates[npc.id] ?: NpcRuntimeState()
            """
            - ID: ${npc.id} | Name: ${npc.name} (${npc.nickname}) | Role: ${npc.role}
              Style: ${npc.speakingStyle}
              Sample lines: ${npc.sampleLines.joinToString(" / ")}
              Goals: ${npc.goals} | Secrets (do NOT leak early): ${npc.secrets}
              Knowledge boundaries: ${npc.knowledgeBoundaries}
              Current state: mood=${state.mood}, trust=${state.trust}, affection=${state.affection}, tension=${state.tension}, respect=${state.respect}
            """.trimIndent()
        }

        val memoriesBlock = if (retrievedMemories.isEmpty()) {
            "None yet."
        } else {
            retrievedMemories.joinToString("\n") { "- [${it.memoryType}, imp=${it.importance}] ${it.content}" }
        }

        val historyBlock = recentMessages.takeLast(15).joinToString("\n") { msg ->
            val who = when (msg.senderType) {
                "user" -> session.protagonistName
                "narrator" -> "[NARRATOR]"
                else -> msg.characterName
            }
            "$who: ${msg.text}"
        }

        val langInstruction = when (languagePreference) {
            "hindi_devanagari" -> "Write NPC dialogue in natural casual Hindi using Devanagari script mixed with occasional English words."
            "english" -> "Write NPC dialogue in natural Indian English with light Hinglish flavor."
            else -> "Write NPC dialogue in authentic Roman-script Hinglish (Hindi mixed with English the way young Indians actually text—casual, expressive, natural tu/tum/aap)."
        }

        val endingsBlock = story.endings.joinToString("\n") { "- ${it.id}: ${it.title} (${it.conditionHint})" }

        val loweredInput = userInput.trim().lowercase()
        val looksLikeStoryPrompt = session.turnCount == 0L ||
            loweredInput.length >= 120 ||
            listOf("story", "kahaani", "kahani", "batao", "explain", "flashback", "happend", "hua tha", "next day", "next morning", "agle din", "kal subah").any { it in loweredInput }

        val suggestedPacing = when {
            looksLikeStoryPrompt ->
                "STORY_EXTENDED (110-185 words) — part of the story / rich narrative or major turning point, so take space for vivid atmosphere + natural dialogue."
            loweredInput.length <= 45 ->
                "CONVERSATIONAL (35-70 words) — keep it relatively short like a real person talking, yet substantive and natural (at least 2-3 sentences—never too short or one-word)."
            else ->
                "BALANCED (65-100 words) — natural real-person conversation with grounded reaction + dialogue."
        }

        val prompt = """
            You are the autonomous NPC & Director Engine for the interactive story "${story.title}" (${story.genre} | ${story.mood}).
            
            NATURAL HUMAN DIALOGUE & LENGTH RULES:
            - $langInstruction
            - Sound 100% like REAL PEOPLE talking in person—spontaneous, grounded, everyday Hinglish/English with natural pauses ("...", "—"), real interruptions, dry humor, irritation, or genuine warmth. AVOID overly poetic AI clichés, robotic phrasing, or stiff soap-opera monologues. Never break character or mention AI.
            - MESSAGE LENGTH PACING (Recommended for this turn: $suggestedPacing):
              * Normal chat: Keep messages relatively short (35-70 words) so they feel like a real person talking—but NEVER too short (avoid dry 10-word one-liners; give enough flavor, emotion, and conversational flow).
              * Story moments: Whenever this turn advances a bigger story beat, sets a new scene, tells part of a story/backstory, or hits an emotional confrontation, feel free to write longer messages (110-185 words).
            - Combine the turn into ONE cohesive message in "message".
            
            SPEECH VS THOUGHTS & ACTIONS (CRITICAL DISTINCTION):
            - In the player's latest message below:
              * Anything wrapped in *asterisks* is the player's PRIVATE INNER THOUGHT or SILENT ACTION. NPCs CANNOT hear private thoughts spoken out loud—never answer a private thought as if the player said it aloud! Only notice silence, body language, or visible expressions.
              * Anything OUTSIDE asterisks is SPOKEN DIALOGUE that NPCs hear directly.
            - In YOUR "message" output:
              * Put unspoken thoughts, mood, or physical actions on separate lines wrapped in single asterisks like *Shruti ne coffee cup table par rakha aur ek sharp look diya.*
              * Put actual spoken words outside asterisks with the speaker name like Shruti: "Prem, phone neeche rakho aur seedha baat karo."
              * Never put spoken dialogue inside asterisks, and never leave silent thoughts un-italicized.
              * When other characters in the roster are present in the same scene, let them chime in naturally when the beat calls for it.
            - Respect each character's personality, likes/dislikes, and knowledge boundaries strictly. Never leak secrets prematurely.
            - Keep content safe (no hate speech, no explicit sexual content, no self-harm encouragement).
            
            100% CHAT-DRIVEN STORY & USER-CONTROLLED DAY PROGRESSION:
            - There are NO fixed chapters or pre-scripted plot rails. Let the story unfold 100% organically based on what ${session.protagonistName} says, thinks, decides, asks, or does in chat.
            - DAY PROGRESSION DEPENDS STRICTLY ON THE USER:
              * Keep dayDelta = 0 while the current conversation/scene is still happening on Day ${session.currentDay}.
              * ONLY set dayDelta = 1 (or N for multi-day skips) if ${session.protagonistName}'s latest message moves time to a new day (e.g., going to sleep, waking up, saying "next morning", "agle din", "kal subah", "2 din baad", or agreeing to wrap up tonight and continue tomorrow).
              * Update timeOfDay and currentLocation naturally whenever ${session.protagonistName} moves somewhere new or passes time.
            - Story Premise: ${story.synopsis}
            - Protagonist (player): ${session.protagonistName} (${story.protagonist.background})
            - Current Timeline: Day ${session.currentDay.coerceAtLeast(1L)} (${session.timeOfDay.ifBlank { "Night" }})
            - Current Location: ${session.currentLocation.ifBlank { story.openingScene.ifBlank { "Starting location" } }}
            - World Flags Unlocked: ${session.worldFlags.joinToString(", ").ifBlank { "none" }}
            - Possible Endings (keep unlockEndingId empty unless ${session.protagonistName}'s chat reaches a clear, natural climax/resolution):
            $endingsBlock
            
            CHARACTERS & CURRENT STATE:
            $npcRoster
            
            RECALLED MEMORIES:
            $memoriesBlock
            
            RECENT CHAT HISTORY:
            $historyBlock
            
            LATEST PLAYER MESSAGE:
            ${session.protagonistName}: $userInput
            
            Think privately in innerThought, choose segmentLength ("conversational", "balanced", or "story_extended"), write ONE natural message in "message" with clear separation between *thoughts/actions* and spoken dialogue, set dayDelta (0 unless user advanced to a new day), timeOfDay, and currentLocation, compute realistic state deltas (-15..+15), store 1 concise memory, and offer 3 natural spoken reply choices in nextChoices.
        """.trimIndent()

        val json = streamJson(primaryTurnModel, fallbackTurnModel, prompt)

        val singleMsg = json.optString("message").trim()
        val bubbles = mutableListOf<String>()
        if (singleMsg.isNotBlank()) {
            bubbles.add(singleMsg)
        } else {
            val bubblesArr = json.optJSONArray("messages")
            if (bubblesArr != null) {
                for (i in 0 until bubblesArr.length()) {
                    val item = bubblesArr.optString(i).trim()
                    if (item.isNotBlank()) bubbles.add(item)
                }
            }
        }

        val flagsArr = json.optJSONArray("newWorldFlags")
        val flags = mutableListOf<String>()
        if (flagsArr != null) {
            for (i in 0 until flagsArr.length()) {
                val item = flagsArr.optString(i).trim()
                if (item.isNotBlank()) flags.add(item)
            }
        }

        val choicesArr = json.optJSONArray("nextChoices")
        val choices = mutableListOf<ChoiceOption>()
        if (choicesArr != null) {
            for (i in 0 until choicesArr.length()) {
                val obj = choicesArr.optJSONObject(i) ?: continue
                val label = obj.optString("label").trim()
                if (label.isNotBlank()) {
                    choices.add(
                        ChoiceOption(
                            id = obj.optString("id").ifBlank { "ch_${session.turnCount}_$i" },
                            label = label,
                            tone = obj.optString("tone").ifBlank { "neutral" },
                        )
                    )
                }
            }
        }
        if (choices.isEmpty()) {
            choices.add(ChoiceOption("fallback_1", "Haan, aage batao.", "curious"))
            choices.add(ChoiceOption("fallback_2", "Ruk, yeh thoda suspicious lag raha hai.", "cautious"))
        }

        val charId = json.optString("activeCharacterId").takeIf { id -> story.npcs.any { it.id == id } }
            ?: primaryNpc.id
        val charName = story.npcs.firstOrNull { it.id == charId }?.name
            ?: json.optString("activeCharacterName").ifBlank { primaryNpc.name }

        return AiTurnOutput(
            innerThought = json.optString("innerThought"),
            intent = json.optString("intent", "reply"),
            activeCharacterId = charId,
            activeCharacterName = charName,
            messages = bubbles,
            emotionAfter = json.optString("emotionAfter", "engaged"),
            trustDelta = json.optInt("trustDelta", 0),
            affectionDelta = json.optInt("affectionDelta", 0),
            tensionDelta = json.optInt("tensionDelta", 0),
            respectDelta = json.optInt("respectDelta", 0),
            fearDelta = json.optInt("fearDelta", 0),
            newWorldFlags = flags,
            memoryContent = json.optString("memoryContent", "Player replied: ${userInput.take(80)}"),
            memoryType = json.optString("memoryType", "episodic"),
            memoryImportance = json.optInt("memoryImportance", 5).coerceIn(1, 10),
            sceneNarration = "",
            dayDelta = json.optInt("dayDelta", 0).coerceIn(0, 30),
            timeOfDay = json.optString("timeOfDay", session.timeOfDay).ifBlank { "Night" },
            currentLocation = json.optString("currentLocation", session.currentLocation),
            unlockEndingId = json.optString("unlockEndingId"),
            nextChoices = choices.take(4),
        )
    }

    suspend fun generateReflection(
        npcName: String,
        protagonistName: String,
        recentMessages: List<ChatMessage>,
    ): Triple<String, Int, String> {
        val transcript = recentMessages.takeLast(12).joinToString("\n") { "${it.characterName}: ${it.text}" }
        val prompt = """
            You are $npcName reflecting privately on your recent chat with $protagonistName.
            Transcript:
            $transcript
            Summarize one sharp internal takeaway (in Hinglish/English) about whether you trust $protagonistName and what you suspect next.
        """.trimIndent()
        val json = streamJson(primaryReflectionModel, fallbackReflectionModel, prompt)
        return Triple(
            json.optString("reflection", "$protagonistName ke intentions abhi clear nahi hain."),
            json.optInt("importance", 8).coerceIn(7, 10),
            json.optString("emotionTag", "thoughtful"),
        )
    }

    suspend fun generateNpcFromPrompt(
        idea: String,
        genre: String,
        hinglishLevel: String,
    ): NpcSpec {
        val prompt = """
            Create a vivid Hinglish chat-fiction character card for a $genre story ($hinglishLevel).
            User's one-line idea: "$idea"
            Make the 5 sampleLines sound like real Indian WhatsApp/DM texts (Roman-script Hindi + English, natural slang, zero robotic phrasing).
        """.trimIndent()
        val json = streamJson(primaryNpcModel, fallbackNpcModel, prompt)
        val name = json.optString("name", "Kabir").trim().ifBlank { "Kabir" }
        val tagsArr = json.optJSONArray("personalityTags")
        val tags = (0 until (tagsArr?.length() ?: 0)).mapNotNull { tagsArr?.optString(it)?.takeIf { s -> s.isNotBlank() } }
        val linesArr = json.optJSONArray("sampleLines")
        val lines = (0 until (linesArr?.length() ?: 0)).mapNotNull { linesArr?.optString(it)?.takeIf { s -> s.isNotBlank() } }

        return NpcSpec(
            id = name.lowercase().replace(Regex("[^a-z0-9]"), "_").ifBlank { "npc_gen" },
            name = name,
            nickname = json.optString("nickname", name),
            gender = json.optString("gender", "Any"),
            age = json.optInt("age", 22).toLong().coerceIn(18L, 75L),
            role = json.optString("role", "Ally"),
            extroversion = json.optInt("extroversion", 65).toLong().coerceIn(0L, 100L),
            temper = json.optInt("temper", 45).toLong().coerceIn(0L, 100L),
            trusting = json.optInt("trusting", 50).toLong().coerceIn(0L, 100L),
            personalityTags = tags.ifEmpty { listOf("Witty", "Expressive", "Loyal") },
            speakingStyle = json.optString("speakingStyle", "Casual Mumbai Hinglish"),
            sampleLines = lines.ifEmpty { listOf("Arre sunn toh sahi!", "Scene kya hai aaj ka?", "Wait, sach bol raha hai?") },
            backstory = json.optString("backstory"),
            goals = json.optString("goals"),
            fears = json.optString("fears"),
            secrets = json.optString("secrets"),
            knowledgeBoundaries = json.optString("knowledgeBoundaries"),
        )
    }

    suspend fun auditStoryConsistency(story: Story): StoryAuditOutput {
        val prompt = """
            Audit this interactive Hinglish story draft for plot consistency, character depth, and safety (must not depict minors sexually, extreme violence, or hate speech).
            Title: ${story.title}
            Genre: ${story.genre} | Rating: ${story.contentRating}
            Synopsis: ${story.synopsis}
            Protagonist: ${story.protagonist.defaultName} (${story.protagonist.background})
            NPCs (${story.npcs.size}): ${story.npcs.joinToString("; ") { "${it.name} (${it.role}) - ${it.speakingStyle}" }}
            Opening Scene (${story.openingScene}): ${story.openingMessage.take(300)}
            Endings (${story.endings.size}): ${story.endings.joinToString("; ") { "${it.title}: ${it.conditionHint}" }}
        """.trimIndent()
        val json = streamJson(primaryAuditModel, fallbackAuditModel, prompt)
        val arr = json.optJSONArray("suggestions")
        val suggestions = (0 until (arr?.length() ?: 0)).mapNotNull { arr?.optString(it)?.takeIf { s -> s.isNotBlank() } }
        return StoryAuditOutput(
            isReadyToPublish = json.optBoolean("isReadyToPublish", true),
            safetyPassed = json.optBoolean("safetyPassed", true),
            summary = json.optString("summary", "Story looks solid and ready for test-play."),
            suggestions = suggestions,
        )
    }

    suspend fun generateReplySuggestions(
        story: Story,
        session: PlaySession,
        recentMessages: List<ChatMessage>,
        languagePreference: String,
    ): List<ChoiceOption> {
        val historyBlock = recentMessages.takeLast(8).joinToString("\n") { msg ->
            val who = if (msg.senderType == "user") session.protagonistName else msg.characterName
            "$who: ${msg.text}"
        }
        val langHint = when (languagePreference) {
            "hindi_devanagari" -> "Hindi (Devanagari)"
            "english" -> "Indian English"
            else -> "natural casual Roman-script Hinglish"
        }
        val prompt = """
            Story: ${story.title} (${story.genre})
            Player character: ${session.protagonistName}
            Recent messages:
            $historyBlock
            
            Suggest 3 natural, real-person spoken reply options for ${session.protagonistName} in $langHint (one calm/warm, one bold/direct, one playful or sarcastic—no cheesy AI lines). Keep each under 15 words.
        """.trimIndent()

        val json = streamJson(primarySuggestionModel, fallbackSuggestionModel, prompt)
        val arr = json.optJSONArray("suggestions")
        val out = mutableListOf<ChoiceOption>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val label = obj.optString("label").trim()
                if (label.isNotBlank()) {
                    out.add(
                        ChoiceOption(
                            id = obj.optString("id").ifBlank { "sug_${System.currentTimeMillis()}_$i" },
                            label = label,
                            tone = obj.optString("tone").ifBlank { "reply" },
                        )
                    )
                }
            }
        }
        return out
    }
}
