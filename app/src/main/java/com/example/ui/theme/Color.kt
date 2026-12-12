package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light Palette - Warm Ivory Paper (Optional user override)
val SaffronPrimaryLight = Color(0xFFC42736)
val OnSaffronPrimaryLight = Color(0xFFFFFFFF)
val SaffronContainerLight = Color(0xFFFFDAD9)
val OnSaffronContainerLight = Color(0xFF40000A)

val PlumSecondaryLight = Color(0xFF5B3A69)
val OnPlumSecondaryLight = Color(0xFFFFFFFF)
val PlumContainerLight = Color(0xFFF3DBFF)
val OnPlumContainerLight = Color(0xFF280B36)

val TealTertiaryLight = Color(0xFF1A6B60)
val OnTealTertiaryLight = Color(0xFFFFFFFF)
val TealContainerLight = Color(0xFFA7F2E4)
val OnTealContainerLight = Color(0xFF00201C)

val IvoryBackground = Color(0xFFFFFBF5)
val IvorySurface = Color(0xFFFFFDF9)
val IvorySurfaceVariant = Color(0xFFF4ECE1)
val InkOnSurfaceLight = Color(0xFF1F1A17)
val InkMutedLight = Color(0xFF6B5E54)
val OutlineLight = Color(0xFFDDD0C4)

// Dark Palette - Photo-Matched Obsidian, Crimson & Slate
val ObsidianPrimaryDark = Color(0xFFE12D39)
val OnObsidianPrimaryDark = Color(0xFFFFFFFF)
val ObsidianContainerDark = Color(0xFF8E2430)
val OnObsidianContainerDark = Color(0xFFFFE5E7)

val PlumSecondaryDark = Color(0xFFF5B82E)
val OnPlumSecondaryDark = Color(0xFF2A1C00)
val PlumContainerDark = Color(0xFF3A2F1B)
val OnPlumContainerDark = Color(0xFFFFE39C)

val TealTertiaryDark = Color(0xFF6ED8C8)
val OnTealTertiaryDark = Color(0xFF003730)
val TealContainerDark = Color(0xFF005046)
val OnTealContainerDark = Color(0xFFA7F2E4)

val ObsidianBackground = Color(0xFF0E0E10)
val ObsidianSurface = Color(0xFF16161A)
val ObsidianSurfaceVariant = Color(0xFF22242B)
val WhiteOnSurfaceDark = Color(0xFFF5F6FA)
val SlateMutedDark = Color(0xFF969AA6)
val OutlineDark = Color(0xFF2E313B)

// Semantic Relationship & Chat Colors
val TrustGreen = Color(0xFF2E9E6B)
val AffectionRose = Color(0xFFE5486D)
val TensionAmber = Color(0xFFE58B26)
val RespectBlue = Color(0xFF3E7BFA)
val ErrorCrimson = Color(0xFFEF4444)

@Immutable
data class KahaaniExtendedColors(
    val npcBubble: Color,
    val npcBubbleText: Color,
    val fadedThoughtText: Color,
    val userBubble: Color,
    val userBubbleText: Color,
    val userThoughtBubble: Color,
    val userThoughtBorder: Color,
    val narrationCard: Color,
    val narrationText: Color,
    val trustColor: Color,
    val affectionColor: Color,
    val tensionColor: Color,
    val respectColor: Color,
    val subtleSurface: Color,
    val mutedText: Color,
    val crimsonAccent: Color,
    val floatingNavBg: Color,
    val inputPillBg: Color,
    val actionChipBg: Color,
    val streakBg: Color,
    val streakFlame: Color,
    val goldCoin: Color,
    val chatNowPill: Color,
)

val LightExtendedColors = KahaaniExtendedColors(
    npcBubble = Color(0xFFF2ECE6),
    npcBubbleText = Color(0xFF1E1A18),
    fadedThoughtText = Color(0xFF7B736C),
    userBubble = Color(0xFF9E2735),
    userBubbleText = Color(0xFFFFFFFF),
    userThoughtBubble = Color(0xFFEAE2DE),
    userThoughtBorder = Color(0xFFC4B6B0),
    narrationCard = Color(0xFFEBE4DC),
    narrationText = Color(0xFF5D544D),
    trustColor = TrustGreen,
    affectionColor = AffectionRose,
    tensionColor = TensionAmber,
    respectColor = RespectBlue,
    subtleSurface = Color(0xFFF8F2EA),
    mutedText = InkMutedLight,
    crimsonAccent = Color(0xFFD62839),
    floatingNavBg = Color(0xFF202024),
    inputPillBg = Color(0xFFEDE6DE),
    actionChipBg = Color(0xFFE4DDD4),
    streakBg = Color(0xFFEDE4DC),
    streakFlame = Color(0xFFFF7A26),
    goldCoin = Color(0xFFE9A81E),
    chatNowPill = Color(0xFF3B3B42),
)

val DarkExtendedColors = KahaaniExtendedColors(
    npcBubble = Color(0xFF1E2128),
    npcBubbleText = Color(0xFFF5F6FA),
    fadedThoughtText = Color(0xFF838998),
    userBubble = Color(0xFF8E2430),
    userBubbleText = Color(0xFFFFFFFF),
    userThoughtBubble = Color(0xFF25232D),
    userThoughtBorder = Color(0xFF423E52),
    narrationCard = Color(0xFF17191F),
    narrationText = Color(0xFF9BA1AF),
    trustColor = Color(0xFF53C991),
    affectionColor = Color(0xFFFF7595),
    tensionColor = Color(0xFFFFB24D),
    respectColor = Color(0xFF709EFF),
    subtleSurface = Color(0xFF18191F),
    mutedText = SlateMutedDark,
    crimsonAccent = Color(0xFFE12D39),
    floatingNavBg = Color(0xFF1E1E22),
    inputPillBg = Color(0xFF23252C),
    actionChipBg = Color(0xFF24262E),
    streakBg = Color(0xFF242022),
    streakFlame = Color(0xFFFF8833),
    goldCoin = Color(0xFFF5B82E),
    chatNowPill = Color(0xFF47484F),
)
