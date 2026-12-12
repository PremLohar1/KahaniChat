package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ChoiceOption
import com.example.model.NpcMemory
import com.example.model.NpcRuntimeState
import com.example.model.NpcSpec
import com.example.model.PlaySession
import com.example.model.Story
import com.example.model.UiState
import com.example.ui.components.NpcAvatarBadge
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.StoryCoverArt
import com.example.ui.theme.KahaaniTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatPlayerScreen(
    sessionState: UiState<PlaySession?>,
    story: Story?,
    messages: List<ChatMessage>,
    memories: List<NpcMemory>,
    isGenerating: Boolean,
    typingNpcName: String?,
    turnError: String?,
    distressAlertVisible: Boolean,
    showRelationshipHints: Boolean,
    playingMessageId: String?,
    loadingAudioMessageId: String?,
    customSuggestions: List<ChoiceOption>?,
    isLoadingSuggestions: Boolean,
    onBack: () -> Unit,
    onSendTurn: (text: String, choiceId: String) -> Unit,
    onContinueScene: () -> Unit,
    onRetryTurn: () -> Unit,
    onDismissError: () -> Unit,
    onDismissDistress: () -> Unit,
    onToggleHints: (Boolean) -> Unit,
    onReplay: () -> Unit,
    onReport: (reason: String, details: String) -> Unit,
    onToggleListen: (ChatMessage) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onRefreshSuggestions: () -> Unit,
) {
    var inputText by remember { mutableStateOf("") }
    var isThoughtMode by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(false) }
    var selectedNpcForSheet by remember { mutableStateOf<NpcSpec?>(null) }
    var showCastSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showTopOverflow by remember { mutableStateOf(false) }
    var speechError by remember { mutableStateOf<String?>(null) }

    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val session = (sessionState as? UiState.Success)?.data

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    LaunchedEffect(messages.size, isGenerating, typingNpcName) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        } else if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    if (distressAlertVisible) {
        AlertDialog(
            onDismissRequest = onDismissDistress,
            title = { Text(stringResource(R.string.helpline_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.helpline_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(onClick = onDismissDistress) {
                    Text("I Understand")
                }
            },
        )
    }

    if (showReportDialog && session != null) {
        ReportContentDialog(
            title = session.storyTitle,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReport(reason, details)
            },
        )
    }

    if ((showCastSheet || selectedNpcForSheet != null) && story != null && session != null) {
        ModalBottomSheet(
            onDismissRequest = {
                showCastSheet = false
                selectedNpcForSheet = null
            },
        ) {
            CharacterSheetContent(
                story = story,
                session = session,
                memories = memories,
                focusedNpc = selectedNpcForSheet ?: story.npcs.firstOrNull(),
                showHints = showRelationshipHints,
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.padding(start = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(KahaaniTheme.colors.actionChipBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.clickable { showCastSheet = true },
                    ) {
                        StoryCoverArt(
                            coverKey = story?.coverKey ?: "cover_romance_chai",
                            coverUri = story?.coverUri,
                            genre = story?.genre ?: session?.storyGenre.orEmpty(),
                            contentDescription = session?.storyTitle ?: "Story cover",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape),
                        )
                        Column {
                            Text(
                                text = session?.storyTitle ?: "Loading...",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val dayPrefix = if (session != null) {
                                val tod = session.timeOfDay.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                                "Day ${session.currentDay}$tod · "
                            } else ""
                            Text(
                                text = "$dayPrefix${story?.genre ?: session?.storyGenre ?: "Story"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = KahaaniTheme.colors.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCastSheet = true },
                        modifier = Modifier.testTag("chat_cast_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(KahaaniTheme.colors.actionChipBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "Character profiles & memory",
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showTopOverflow = true },
                            modifier = Modifier.testTag("chat_more_menu"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(KahaaniTheme.colors.actionChipBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showTopOverflow,
                            onDismissRequest = { showTopOverflow = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (showRelationshipHints) "Hide Relationship Hints" else "Show Relationship Hints") },
                                onClick = {
                                    showTopOverflow = false
                                    onToggleHints(!showRelationshipHints)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Replay Story") },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    showTopOverflow = false
                                    onReplay()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Report Story") },
                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                onClick = {
                                    showTopOverflow = false
                                    showReportDialog = true
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (session != null && session.status != "completed") {
                val activeSuggestions = customSuggestions ?: session.currentChoices
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val activeError = turnError ?: speechError
                    if (!activeError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = activeError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                if (turnError != null) {
                                    TextButton(onClick = onRetryTurn) { Text("Retry") }
                                }
                                TextButton(onClick = {
                                    speechError = null
                                    onDismissError()
                                }) { Text("Hide") }
                            }
                        }
                    }

                    // Bulb Suggestions Tray (Revealed on tapping the bulb icon)
                    AnimatedVisibility(visible = showSuggestions) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = KahaaniTheme.colors.npcBubble,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("suggestions_tray"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = KahaaniTheme.colors.goldCoin,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Reply Suggestions",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    TextButton(
                                        onClick = onRefreshSuggestions,
                                        enabled = !isLoadingSuggestions && !isGenerating,
                                    ) {
                                        if (isLoadingSuggestions) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(6.dp))
                                        } else {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text("Fresh Ideas", style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                if (activeSuggestions.isEmpty()) {
                                    Text(
                                        text = if (isLoadingSuggestions) "Generating Hinglish ideas..." else "Tap Fresh Ideas for reply suggestions.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KahaaniTheme.colors.mutedText,
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        activeSuggestions.forEach { choice ->
                                            AssistChip(
                                                onClick = {
                                                    showSuggestions = false
                                                    onSendTurn(choice.label, choice.id)
                                                },
                                                enabled = !isGenerating,
                                                label = {
                                                    Text(
                                                        text = choice.label,
                                                        style = MaterialTheme.typography.bodySmall,
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = "Edit suggestion before sending",
                                                        modifier = Modifier
                                                            .size(15.dp)
                                                            .clickable {
                                                                inputText = choice.label
                                                                showSuggestions = false
                                                            },
                                                    )
                                                },
                                                colors = AssistChipDefaults.assistChipColors(
                                                    containerColor = KahaaniTheme.colors.inputPillBg,
                                                    labelColor = KahaaniTheme.colors.npcBubbleText,
                                                ),
                                                modifier = Modifier.testTag("choice_chip_${choice.id}"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Photo-Matched Auto-Expanding Bottom Input Pill + Circular Mic/Send Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = KahaaniTheme.colors.inputPillBg,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp, max = 152.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable { isThoughtMode = !isThoughtMode }
                                        .padding(end = 6.dp)
                                        .testTag("say_think_toggle"),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isThoughtMode) {
                                            KahaaniTheme.colors.userThoughtBubble
                                        } else {
                                            KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.16f)
                                        },
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isThoughtMode) {
                                                KahaaniTheme.colors.userThoughtBorder
                                            } else {
                                                KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.45f)
                                            },
                                        ),
                                        modifier = Modifier
                                            .padding(bottom = 8.dp)
                                            .height(32.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 11.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = if (isThoughtMode) "Think" else "Say",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontStyle = if (isThoughtMode) FontStyle.Italic else FontStyle.Normal,
                                                    fontWeight = if (isThoughtMode) FontWeight.Medium else FontWeight.SemiBold,
                                                ),
                                                color = if (isThoughtMode) {
                                                    KahaaniTheme.colors.fadedThoughtText
                                                } else {
                                                    KahaaniTheme.colors.crimsonAccent
                                                },
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = if (isThoughtMode) {
                                                "Type what you think..."
                                            } else {
                                                stringResource(R.string.reply_placeholder)
                                            },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontStyle = if (isThoughtMode) FontStyle.Italic else FontStyle.Normal,
                                            ),
                                            color = KahaaniTheme.colors.mutedText,
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { inputText = it.take(1500) },
                                        enabled = !isGenerating,
                                        maxLines = 5,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = if (isThoughtMode) {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            fontStyle = if (isThoughtMode) FontStyle.Italic else FontStyle.Normal,
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("chat_input"),
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val nextOpen = !showSuggestions
                                        showSuggestions = nextOpen
                                        if (nextOpen && (customSuggestions ?: session.currentChoices).isEmpty()) {
                                            onRefreshSuggestions()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("suggestions_bulb_button"),
                                ) {
                                    Icon(
                                        imageVector = if (showSuggestions) Icons.Rounded.Lightbulb else Icons.Outlined.Lightbulb,
                                        contentDescription = "Reveal reply suggestions",
                                        tint = if (showSuggestions) KahaaniTheme.colors.goldCoin else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = when {
                                inputText.isBlank() -> KahaaniTheme.colors.inputPillBg
                                isThoughtMode -> KahaaniTheme.colors.userThoughtBubble
                                else -> KahaaniTheme.colors.userBubble
                            },
                            border = if (inputText.isNotBlank() && isThoughtMode) {
                                BorderStroke(1.dp, KahaaniTheme.colors.userThoughtBorder)
                            } else {
                                null
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    if (inputText.isNotBlank()) {
                                        val rawMsg = inputText.trim()
                                        val msg = if (isThoughtMode && !(rawMsg.startsWith("*") && rawMsg.endsWith("*"))) {
                                            "*${rawMsg.trim('*').trim()}*"
                                        } else {
                                            rawMsg
                                        }
                                        inputText = ""
                                        showSuggestions = false
                                        onSendTurn(msg, "free_text")
                                    } else {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your reply...")
                                        }
                                        runCatching { speechLauncher.launch(intent) }
                                            .onFailure {
                                                speechError = "Voice input isn't supported on this device."
                                            }
                                    }
                                },
                                enabled = !isGenerating,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag(if (inputText.isNotBlank()) "send_message_button" else "voice_input_button"),
                            ) {
                                if (inputText.isNotBlank()) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send reply",
                                        tint = Color.White,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Voice reply",
                                        tint = if (isGenerating) KahaaniTheme.colors.mutedText else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            when (sessionState) {
                is UiState.Loading -> CircularProgressIndicator()
                is UiState.Error -> Text(sessionState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    if (session == null) {
                        Text("Session not found.", color = KahaaniTheme.colors.mutedText)
                    } else {
                        val lastNpcMessageId = remember(messages) {
                            messages.lastOrNull { it.senderType == "npc" }?.id
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 700.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (story != null && showRelationshipHints) {
                                item {
                                    RelationshipHintStrip(
                                        story = story,
                                        npcStates = session.npcStates,
                                        onNpcTap = { selectedNpcForSheet = it },
                                    )
                                }
                            }

                            itemsIndexed(messages, key = { idx, it -> it.id.ifBlank { "local_${idx}_${it.turnNo}" } }) { _, msg ->
                                val msgKey = msg.id.ifBlank { "${msg.turnNo}_${msg.text.hashCode()}" }
                                val isPlaying = playingMessageId == msgKey
                                val isLoadingAudio = loadingAudioMessageId == msgKey

                                when (msg.senderType) {
                                    "narrator", "system" -> NarrationBubble(
                                        title = msg.characterName,
                                        text = msg.text,
                                        isPlaying = isPlaying,
                                        isLoadingAudio = isLoadingAudio,
                                        onListen = { onToggleListen(msg) },
                                        onDelete = { onDeleteMessage(msg) },
                                        onCopy = { clipboardManager.setText(AnnotatedString(msg.text)) },
                                    )
                                    "user" -> UserChatBubble(
                                        text = msg.text,
                                        isPlaying = isPlaying,
                                        isLoadingAudio = isLoadingAudio,
                                        onListen = { onToggleListen(msg) },
                                        onDelete = { onDeleteMessage(msg) },
                                        onCopy = { clipboardManager.setText(AnnotatedString(msg.text)) },
                                    )
                                    else -> NpcChatBubble(
                                        message = msg,
                                        isLatestNpc = msg.id == lastNpcMessageId && !isGenerating && session.status != "completed",
                                        isPlaying = isPlaying,
                                        isLoadingAudio = isLoadingAudio,
                                        onListen = { onToggleListen(msg) },
                                        onContinueScene = onContinueScene,
                                        onDelete = { onDeleteMessage(msg) },
                                        onCopy = { clipboardManager.setText(AnnotatedString(msg.text)) },
                                        onReport = { showReportDialog = true },
                                    )
                                }
                            }

                            if (isGenerating || !typingNpcName.isNullOrBlank()) {
                                item {
                                    TypingIndicatorBubble()
                                }
                            }

                            if (session.status == "completed") {
                                item {
                                    val endingObj = story?.endings?.firstOrNull { it.id == session.unlockedEndingId }
                                    EndingSummaryCard(
                                        title = session.unlockedEndingTitle ?: endingObj?.title ?: "Kahani Complete",
                                        body = endingObj?.text ?: "You reached the finale of ${session.storyTitle}.",
                                        onReplay = onReplay,
                                        onExit = onBack,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Formats story text so thoughts/actions/narration enclosed in `*...*` appear slightly faded and italicized,
 * while actual spoken dialogue remains crisp, normal, and full contrast.
 */
@Composable
private fun formatStoryAnnotatedString(
    raw: String,
    dialogueColor: Color,
    thoughtColor: Color,
    defaultThoughtMode: Boolean = false,
): AnnotatedString {
    return remember(raw, dialogueColor, thoughtColor, defaultThoughtMode) {
        buildAnnotatedString {
            val regex = Regex("\\*([^*]+)\\*")
            val speakerRegex = Regex("(?m)^([A-Za-z][A-Za-z .]{1,28}:)")

            fun appendStyledPlain(segment: String) {
                if (defaultThoughtMode) {
                    withStyle(SpanStyle(color = thoughtColor, fontStyle = FontStyle.Italic)) {
                        append(segment)
                    }
                    return
                }
                var segIndex = 0
                for (sp in speakerRegex.findAll(segment)) {
                    if (sp.range.first > segIndex) {
                        withStyle(SpanStyle(color = dialogueColor, fontStyle = FontStyle.Normal)) {
                            append(segment.substring(segIndex, sp.range.first))
                        }
                    }
                    withStyle(
                        SpanStyle(
                            color = dialogueColor,
                            fontWeight = FontWeight.SemiBold,
                            fontStyle = FontStyle.Normal,
                        )
                    ) {
                        append(sp.value)
                    }
                    segIndex = sp.range.last + 1
                }
                if (segIndex < segment.length) {
                    withStyle(SpanStyle(color = dialogueColor, fontStyle = FontStyle.Normal)) {
                        append(segment.substring(segIndex))
                    }
                }
            }

            var lastIndex = 0
            for (match in regex.findAll(raw)) {
                if (match.range.first > lastIndex) {
                    appendStyledPlain(raw.substring(lastIndex, match.range.first))
                }
                withStyle(
                    SpanStyle(
                        color = thoughtColor,
                        fontStyle = FontStyle.Italic,
                    )
                ) {
                    append("*${match.groupValues[1]}*")
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < raw.length) {
                appendStyledPlain(raw.substring(lastIndex))
            }
        }
    }
}

@Composable
private fun RelationshipHintStrip(
    story: Story,
    npcStates: Map<String, NpcRuntimeState>,
    onNpcTap: (NpcSpec) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        story.npcs.take(3).forEach { npc ->
            val st = npcStates[npc.id] ?: NpcRuntimeState()
            Surface(
                shape = RoundedCornerShape(50),
                color = KahaaniTheme.colors.npcBubble,
                modifier = Modifier.clickable { onNpcTap(npc) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(npc.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text("T:${st.trust}", style = MaterialTheme.typography.labelSmall, color = KahaaniTheme.colors.trustColor)
                    Text("A:${st.affection}", style = MaterialTheme.typography.labelSmall, color = KahaaniTheme.colors.affectionColor)
                }
            }
        }
    }
}

@Composable
private fun NarrationBubble(
    title: String,
    text: String,
    isPlaying: Boolean,
    isLoadingAudio: Boolean,
    onListen: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val formatted = formatStoryAnnotatedString(
        raw = text,
        dialogueColor = KahaaniTheme.colors.npcBubbleText,
        thoughtColor = KahaaniTheme.colors.fadedThoughtText,
        defaultThoughtMode = true,
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = KahaaniTheme.colors.npcBubble,
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clickable { menuOpen = true },
        ) {
            Text(
                text = formatted,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 23.sp,
                ),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        MessageActionRow(
            isPlaying = isPlaying,
            isLoadingAudio = isLoadingAudio,
            showContinue = false,
            menuOpen = menuOpen,
            onToggleMenu = { menuOpen = it },
            onListen = onListen,
            onContinueScene = {},
            onDelete = onDelete,
            onCopy = onCopy,
            onReport = null,
        )
    }
}

@Composable
private fun NpcChatBubble(
    message: ChatMessage,
    isLatestNpc: Boolean,
    isPlaying: Boolean,
    isLoadingAudio: Boolean,
    onListen: () -> Unit,
    onContinueScene: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onReport: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val formatted = formatStoryAnnotatedString(
        raw = message.text,
        dialogueColor = KahaaniTheme.colors.npcBubbleText,
        thoughtColor = KahaaniTheme.colors.fadedThoughtText,
        defaultThoughtMode = false,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = KahaaniTheme.colors.npcBubble,
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clickable { menuOpen = true },
        ) {
            Text(
                text = formatted,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.5.sp,
                    lineHeight = 23.sp,
                ),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        MessageActionRow(
            isPlaying = isPlaying,
            isLoadingAudio = isLoadingAudio,
            showContinue = isLatestNpc,
            menuOpen = menuOpen,
            onToggleMenu = { menuOpen = it },
            onListen = onListen,
            onContinueScene = onContinueScene,
            onDelete = onDelete,
            onCopy = onCopy,
            onReport = onReport,
        )
    }
}

@Composable
private fun MessageActionRow(
    isPlaying: Boolean,
    isLoadingAudio: Boolean,
    showContinue: Boolean,
    menuOpen: Boolean,
    onToggleMenu: (Boolean) -> Unit,
    onListen: () -> Unit,
    onContinueScene: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onReport: (() -> Unit)?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Listen button (Smooth natural woman's voice)
        Surface(
            shape = CircleShape,
            color = if (isPlaying) KahaaniTheme.colors.crimsonAccent else KahaaniTheme.colors.actionChipBg,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(onClick = onListen)
                .testTag("listen_message_button"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isLoadingAudio) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isPlaying) "Stop listening" else "Listen to message",
                        tint = if (isPlaying) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (showContinue) {
            Surface(
                shape = CircleShape,
                color = KahaaniTheme.colors.actionChipBg,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onContinueScene)
                    .testTag("continue_scene_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Continue story",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Box {
            Surface(
                shape = CircleShape,
                color = KahaaniTheme.colors.actionChipBg,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { onToggleMenu(true) }
                    .testTag("message_more_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Message options",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { onToggleMenu(false) },
            ) {
                DropdownMenuItem(
                    text = { Text(if (isPlaying) "Stop Audio" else "Listen") },
                    leadingIcon = {
                        Icon(
                            if (isPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        onToggleMenu(false)
                        onListen()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Copy") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                    onClick = {
                        onToggleMenu(false)
                        onCopy()
                    },
                )
                if (onReport != null) {
                    DropdownMenuItem(
                        text = { Text("Report") },
                        leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                        onClick = {
                            onToggleMenu(false)
                            onReport()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = {
                        onToggleMenu(false)
                        onDelete()
                    },
                )
            }
        }
    }
}

private fun isPureThoughtMessage(raw: String): Boolean {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("*") || !trimmed.endsWith("*") || trimmed.length < 3) return false
    val outsideThoughts = Regex("\\*[^*]+\\*").replace(trimmed, "").trim()
    return outsideThoughts.isEmpty()
}

@Composable
private fun UserChatBubble(
    text: String,
    isPlaying: Boolean,
    isLoadingAudio: Boolean,
    onListen: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val isPureThought = remember(text) { isPureThoughtMessage(text) }
    val formatted = formatStoryAnnotatedString(
        raw = text,
        dialogueColor = if (isPureThought) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f) else KahaaniTheme.colors.userBubbleText,
        thoughtColor = if (isPureThought) KahaaniTheme.colors.fadedThoughtText else KahaaniTheme.colors.userBubbleText.copy(alpha = 0.72f),
        defaultThoughtMode = isPureThought,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Box {
            Surface(
                modifier = Modifier
                    .widthIn(max = 295.dp)
                    .clickable { menuOpen = true },
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp),
                color = if (isPureThought) KahaaniTheme.colors.userThoughtBubble else KahaaniTheme.colors.userBubble,
                border = if (isPureThought) BorderStroke(1.dp, KahaaniTheme.colors.userThoughtBorder) else null,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (isPureThought) {
                        Text(
                            text = "Thought",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontStyle = FontStyle.Italic,
                                letterSpacing = 0.4.sp,
                            ),
                            color = KahaaniTheme.colors.fadedThoughtText,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Sent",
                            tint = if (isPureThought) {
                                KahaaniTheme.colors.fadedThoughtText.copy(alpha = 0.7f)
                            } else {
                                Color.White.copy(alpha = 0.78f)
                            },
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            when {
                                isLoadingAudio -> "Preparing Voice..."
                                isPlaying -> "Stop Audio"
                                else -> "Listen"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (isPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onListen()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Copy") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onCopy()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble() {
    val transition = rememberInfiniteTransition(label = "three_dots_typing")
    val dot1 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 0), RepeatMode.Reverse),
        label = "dot1",
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 150), RepeatMode.Reverse),
        label = "dot2",
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 300), RepeatMode.Reverse),
        label = "dot3",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("typing_dots_indicator"),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = KahaaniTheme.colors.npcBubble,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(dot1, dot2, dot3).forEach { alpha ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(alpha)
                            .clip(CircleShape)
                            .background(KahaaniTheme.colors.mutedText),
                    )
                }
            }
        }
    }
}

@Composable
private fun EndingSummaryCard(
    title: String,
    body: String,
    onReplay: () -> Unit,
    onExit: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("ENDING UNLOCKED", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(body, style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onReplay, modifier = Modifier.weight(1f)) {
                    Text("Replay Choices")
                }
                OutlinedButton(onClick = onExit, modifier = Modifier.weight(1f)) {
                    Text("Back to Home")
                }
            }
        }
    }
}

@Composable
private fun CharacterSheetContent(
    story: Story,
    session: PlaySession,
    memories: List<NpcMemory>,
    focusedNpc: NpcSpec?,
    showHints: Boolean,
) {
    var activeNpc by remember(focusedNpc?.id) { mutableStateOf(focusedNpc ?: story.npcs.firstOrNull()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Character Profiles & Memory", style = MaterialTheme.typography.headlineSmall)
        val locationText = session.currentLocation.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        val todText = session.timeOfDay.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        Text(
            text = "Day ${session.currentDay}$todText$locationText",
            style = MaterialTheme.typography.bodySmall,
            color = KahaaniTheme.colors.mutedText,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            story.npcs.forEach { npc ->
                val selected = activeNpc?.id == npc.id
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { activeNpc = npc },
                ) {
                    Text(
                        text = npc.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        val npc = activeNpc
        if (npc != null) {
            val state = session.npcStates[npc.id] ?: NpcRuntimeState()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NpcAvatarBadge(name = npc.name, size = 48.dp, isPrimary = true, npcId = npc.id)
                Column {
                    Text("${npc.name} (${npc.nickname})", style = MaterialTheme.typography.titleLarge)
                    Text("${npc.role} • Mood: ${state.mood}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            Text(npc.backstory, style = MaterialTheme.typography.bodyMedium)

            if (showHints) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MeterRow("Trust", state.trust, KahaaniTheme.colors.trustColor)
                    MeterRow("Affection", state.affection, KahaaniTheme.colors.affectionColor)
                    MeterRow("Tension", state.tension, KahaaniTheme.colors.tensionColor)
                    MeterRow("Respect", state.respect, KahaaniTheme.colors.respectColor)
                }
            }

            val npcMemories = memories.filter { it.characterId == npc.id }.sortedByDescending { it.turnNo }
            Text("What ${npc.name} Remembers (${npcMemories.size})", style = MaterialTheme.typography.titleMedium)
            if (npcMemories.isEmpty()) {
                Text(
                    "No key memories formed yet—keep chatting!",
                    style = MaterialTheme.typography.bodySmall,
                    color = KahaaniTheme.colors.mutedText,
                )
            } else {
                npcMemories.take(6).forEach { mem ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "${mem.memoryType.uppercase()} • Turn ${mem.turnNo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(mem.content, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun MeterRow(label: String, value: Long, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("$value/100", style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { (value.toFloat() / 100f).coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
        )
    }
}
