package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ai.StoryAuditOutput
import com.example.model.EndingSpec
import com.example.model.NpcSpec
import com.example.model.Story
import com.example.model.UiState
import com.example.ui.components.GenreBadge
import com.example.ui.components.NpcAvatarBadge
import com.example.ui.components.StoryCoverArt
import com.example.ui.theme.KahaaniTheme

@Composable
fun CreatorStudioScreen(
    myStoriesState: UiState<List<Story>>,
    draft: Story,
    isSaving: Boolean,
    isGeneratingNpc: Boolean,
    isAuditing: Boolean,
    auditResult: StoryAuditOutput?,
    errorMessage: String?,
    onUpdateDraft: ((Story) -> Story) -> Unit,
    onEditExisting: (Story) -> Unit,
    onNewDraft: () -> Unit,
    onGenerateNpc: (String) -> Unit,
    onRunAudit: () -> Unit,
    onSaveDraft: () -> Unit,
    onPublish: () -> Unit,
    onTestPlay: (Story) -> Unit,
    onDeleteStory: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Add Story, 1 = My Stories
    var wizardStep by remember { mutableIntStateOf(0) } // 0=Basics, 1=Lead, 2=Cast, 3=Plot
    val context = LocalContext.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onUpdateDraft { it.copy(coverUri = uri.toString()) }
        }
    }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val newStrings = uris.map { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                uri.toString()
            }
            onUpdateDraft { st ->
                val merged = (st.galleryUris + newStrings).distinct().take(10)
                st.copy(
                    coverUri = st.coverUri ?: merged.firstOrNull(),
                    galleryUris = merged,
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Header + Sleek Segmented Mode Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (selectedTab == 0) "Create Story" else "My Stories",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (selectedTab == 0) "Craft interactive Hinglish characters & scenes" else "Edit, test-play, or manage your drafts",
                        style = MaterialTheme.typography.bodySmall,
                        color = KahaaniTheme.colors.mutedText,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = KahaaniTheme.colors.inputPillBg,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SegmentedModeButton(
                        label = "Add Story",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("creator_wizard_tab"),
                    )
                    SegmentedModeButton(
                        label = "My Stories",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("creator_my_stories_tab"),
                    )
                }
            }
        }

        if (selectedTab == 1) {
            MyStoriesTab(
                myStoriesState = myStoriesState,
                onNewDraft = {
                    onNewDraft()
                    wizardStep = 0
                    selectedTab = 0
                },
                onEdit = { story ->
                    onEditExisting(story)
                    wizardStep = 0
                    selectedTab = 0
                },
                onTestPlay = onTestPlay,
                onDelete = onDeleteStory,
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    CreatorStepIndicator(
                        currentStep = wizardStep,
                        onSelectStep = { wizardStep = it },
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                when (wizardStep) {
                    0 -> item {
                        BasicsWizardStep(
                            draft = draft,
                            onUpdateDraft = onUpdateDraft,
                            onPickCover = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onPickGalleryPhotos = {
                                multiPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClearCoverPhoto = {
                                onUpdateDraft { it.copy(coverUri = null) }
                            },
                            onNext = { wizardStep = 1 },
                        )
                    }
                    1 -> item {
                        LeadWizardStep(
                            draft = draft,
                            onUpdateDraft = onUpdateDraft,
                            onBack = { wizardStep = 0 },
                            onNext = { wizardStep = 2 },
                        )
                    }
                    2 -> item {
                        NpcsWizardStep(
                            draft = draft,
                            isGeneratingNpc = isGeneratingNpc,
                            onUpdateDraft = onUpdateDraft,
                            onGenerateNpc = onGenerateNpc,
                            onBack = { wizardStep = 1 },
                            onNext = { wizardStep = 3 },
                        )
                    }
                    3 -> item {
                        PlotAndPublishStep(
                            draft = draft,
                            isSaving = isSaving,
                            isAuditing = isAuditing,
                            auditResult = auditResult,
                            onUpdateDraft = onUpdateDraft,
                            onRunAudit = onRunAudit,
                            onSaveDraft = onSaveDraft,
                            onTestPlay = { onTestPlay(draft) },
                            onPublish = onPublish,
                            onBack = { wizardStep = 2 },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) KahaaniTheme.colors.crimsonAccent else Color.Transparent,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else KahaaniTheme.colors.mutedText,
            )
        }
    }
}

@Composable
private fun CreatorStepIndicator(
    currentStep: Int,
    onSelectStep: (Int) -> Unit,
) {
    val steps = listOf("Basics", "Lead", "Cast", "Opening")
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            steps.forEachIndexed { idx, label ->
                val isCurrent = idx == currentStep
                val isCompleted = idx < currentStep
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isCurrent -> KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.18f)
                        isCompleted -> KahaaniTheme.colors.trustColor.copy(alpha = 0.14f)
                        else -> Color.Transparent
                    },
                    border = if (isCurrent) BorderStroke(1.dp, KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.55f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectStep(idx) }
                        .testTag("creator_step_$idx"),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCurrent -> KahaaniTheme.colors.crimsonAccent
                                        isCompleted -> KahaaniTheme.colors.trustColor
                                        else -> KahaaniTheme.colors.inputPillBg
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isCurrent || isCompleted) Color.White else KahaaniTheme.colors.mutedText,
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isCurrent) Color.White else KahaaniTheme.colors.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun creatorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = KahaaniTheme.colors.inputPillBg.copy(alpha = 0.6f),
    unfocusedContainerColor = KahaaniTheme.colors.inputPillBg.copy(alpha = 0.4f),
    focusedBorderColor = KahaaniTheme.colors.crimsonAccent,
    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BasicsWizardStep(
    draft: Story,
    onUpdateDraft: ((Story) -> Story) -> Unit,
    onPickCover: () -> Unit,
    onPickGalleryPhotos: () -> Unit,
    onClearCoverPhoto: () -> Unit,
    onNext: () -> Unit,
) {
    val genres = listOf("Drama", "Romance", "Thriller", "College Comedy")

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Cover Art Card (clean custom photo picker, no café/train/hostel presets)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            ) {
                StoryCoverArt(
                    coverKey = draft.coverKey,
                    coverUri = draft.coverUri,
                    genre = draft.genre,
                    contentDescription = "Story cover preview",
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    GenreBadge(text = draft.genre)
                    Text(
                        text = draft.title.ifBlank { "Untitled Story" },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!draft.coverUri.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                        ) {
                            IconButton(
                                onClick = onClearCoverPhoto,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove custom cover",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onPickCover),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Cover Photo",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Story Photos Gallery (Multiple Photos)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Story Photos (${draft.galleryUris.size}/10)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Include multiple character or scene photos",
                            style = MaterialTheme.typography.bodySmall,
                            color = KahaaniTheme.colors.mutedText,
                        )
                    }
                    FilledTonalButton(
                        onClick = onPickGalleryPhotos,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("add_multiple_photos_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Photos")
                    }
                }

                if (draft.galleryUris.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(draft.galleryUris) { uri ->
                            val isCover = draft.coverUri == uri
                            Box(
                                modifier = Modifier
                                    .size(width = 96.dp, height = 112.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onUpdateDraft { it.copy(coverUri = uri) }
                                    },
                            ) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Story gallery photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.6f))
                                            )
                                        )
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(24.dp)
                                        .clickable {
                                            onUpdateDraft { st ->
                                                val remaining = st.galleryUris.filterNot { it == uri }
                                                st.copy(
                                                    galleryUris = remaining,
                                                    coverUri = if (st.coverUri == uri) remaining.firstOrNull() else st.coverUri,
                                                )
                                            }
                                        },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isCover) KahaaniTheme.colors.crimsonAccent else Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(6.dp),
                                ) {
                                    Text(
                                        text = if (isCover) "Cover" else "Set Cover",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Story Details", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { v -> onUpdateDraft { it.copy(title = v.take(100)) } },
                    label = { Text("Story Title") },
                    placeholder = { Text("e.g. Malhotra Mansion: Midnight Rules") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("creator_title_input"),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = draft.hook,
                    onValueChange = { v -> onUpdateDraft { it.copy(hook = v.take(240)) } },
                    label = { Text("One-line Hook") },
                    placeholder = { Text("Short catchy Hinglish tagline for readers") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("creator_hook_input"),
                    maxLines = 2,
                )
                OutlinedTextField(
                    value = draft.synopsis,
                    onValueChange = { v -> onUpdateDraft { it.copy(synopsis = v.take(1500)) } },
                    label = { Text("Synopsis & Setup") },
                    placeholder = { Text("Who are the characters, what just happened, and what is at stake?") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("creator_synopsis_input"),
                    minLines = 3,
                    maxLines = 5,
                )

                Text("Genre", style = MaterialTheme.typography.labelLarge, color = KahaaniTheme.colors.mutedText)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    genres.forEach { g ->
                        FilterChip(
                            selected = draft.genre == g,
                            onClick = { onUpdateDraft { it.copy(genre = g) } },
                            label = { Text(g) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.22f),
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }

                Text("Audience Rating", style = MaterialTheme.typography.labelLarge, color = KahaaniTheme.colors.mutedText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("16+", "18+").forEach { rating ->
                        FilterChip(
                            selected = draft.contentRating == rating,
                            onClick = { onUpdateDraft { it.copy(contentRating = rating) } },
                            label = { Text(rating) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.22f),
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
            }
        }

        Button(
            onClick = onNext,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text("Continue to Lead Role", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LeadWizardStep(
    draft: Story,
    onUpdateDraft: ((Story) -> Story) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    NpcAvatarBadge(
                        name = draft.protagonist.defaultName.ifBlank { "Prem" },
                        size = 48.dp,
                        isPrimary = true,
                        npcId = if (draft.protagonist.defaultName.equals("Prem", ignoreCase = true)) "prem" else "",
                    )
                    Column {
                        Text("Your Lead Character", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Default role players step into when starting",
                            style = MaterialTheme.typography.bodySmall,
                            color = KahaaniTheme.colors.mutedText,
                        )
                    }
                }

                OutlinedTextField(
                    value = draft.protagonist.defaultName,
                    onValueChange = { v -> onUpdateDraft { it.copy(protagonist = it.protagonist.copy(defaultName = v.take(40))) } },
                    label = { Text("Default Lead Name") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.protagonist.background,
                    onValueChange = { v -> onUpdateDraft { it.copy(protagonist = it.protagonist.copy(background = v.take(400))) } },
                    label = { Text("Personality, Role & Starting Situation") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
                OutlinedTextField(
                    value = draft.hinglishLevel,
                    onValueChange = { v -> onUpdateDraft { it.copy(hinglishLevel = v.take(40)) } },
                    label = { Text("Dialogue Tone (e.g. Natural Hinglish)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(50.dp),
            ) { Text("Back") }
            Button(
                onClick = onNext,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
                modifier = Modifier.weight(1f).height(50.dp),
            ) { Text("Next: Cast", fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun NpcsWizardStep(
    draft: Story,
    isGeneratingNpc: Boolean,
    onUpdateDraft: ((Story) -> Story) -> Unit,
    onGenerateNpc: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    var npcIdea by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // AI Character Builder Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = KahaaniTheme.colors.goldCoin)
                    Text("Instant Character Builder", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                Text(
                    "Describe a character in one line and generate their Hinglish voice, goals, and secrets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = KahaaniTheme.colors.mutedText,
                )
                OutlinedTextField(
                    value = npcIdea,
                    onValueChange = { npcIdea = it },
                    placeholder = { Text("e.g. strict Bollywood mom trying to discipline her spoiled son") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("ai_npc_idea_input"),
                )
                Button(
                    onClick = {
                        onGenerateNpc(npcIdea)
                        npcIdea = ""
                    },
                    enabled = !isGeneratingNpc && npcIdea.trim().length >= 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_generate_npc_button"),
                ) {
                    if (isGeneratingNpc) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Building Character...")
                    } else {
                        Text("Generate Character Card", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Text(
            text = "Story Cast (${draft.npcs.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )

        draft.npcs.forEachIndexed { idx, npc ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NpcAvatarBadge(name = npc.name, size = 38.dp, isPrimary = true, npcId = npc.id)
                            Text(
                                text = npc.name.ifBlank { "Character ${idx + 1}" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        if (draft.npcs.size > 1) {
                            IconButton(
                                onClick = {
                                    onUpdateDraft { st -> st.copy(npcs = st.npcs.filterIndexed { i, _ -> i != idx }) }
                                }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove character", tint = KahaaniTheme.colors.mutedText)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = npc.name,
                        onValueChange = { v ->
                            onUpdateDraft { st ->
                                val list = st.npcs.toMutableList()
                                list[idx] = npc.copy(name = v.take(60))
                                st.copy(npcs = list)
                            }
                        },
                        label = { Text("Name") },
                        shape = RoundedCornerShape(14.dp),
                        colors = creatorFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = npc.role,
                        onValueChange = { v ->
                            onUpdateDraft { st ->
                                val list = st.npcs.toMutableList()
                                list[idx] = npc.copy(role = v.take(40))
                                st.copy(npcs = list)
                            }
                        },
                        label = { Text("Role (Mother, Rival, Best Friend...)") },
                        shape = RoundedCornerShape(14.dp),
                        colors = creatorFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = npc.speakingStyle,
                        onValueChange = { v ->
                            onUpdateDraft { st ->
                                val list = st.npcs.toMutableList()
                                list[idx] = npc.copy(speakingStyle = v.take(280))
                                st.copy(npcs = list)
                            }
                        },
                        label = { Text("How They Talk (Voice & Tone)") },
                        shape = RoundedCornerShape(14.dp),
                        colors = creatorFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = npc.secrets,
                        onValueChange = { v ->
                            onUpdateDraft { st ->
                                val list = st.npcs.toMutableList()
                                list[idx] = npc.copy(secrets = v.take(350))
                                st.copy(npcs = list)
                            }
                        },
                        label = { Text("Hidden Secret / Motivation") },
                        shape = RoundedCornerShape(14.dp),
                        colors = creatorFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Talkativeness: ${npc.extroversion}% • Strictness / Temper: ${npc.temper}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = KahaaniTheme.colors.mutedText,
                    )
                    Slider(
                        value = npc.extroversion.toFloat(),
                        onValueChange = { v ->
                            onUpdateDraft { st ->
                                val list = st.npcs.toMutableList()
                                list[idx] = npc.copy(extroversion = v.toLong())
                                st.copy(npcs = list)
                            }
                        },
                        valueRange = 0f..100f,
                    )
                }
            }
        }

        OutlinedButton(
            onClick = {
                val n = draft.npcs.size + 1
                onUpdateDraft { st ->
                    st.copy(
                        npcs = st.npcs + NpcSpec(
                            id = "npc_$n",
                            name = "Character $n",
                            role = "Ally",
                            speakingStyle = "Natural casual Hinglish",
                            sampleLines = listOf("Arre sunn!", "Kya scene hai?"),
                        )
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Add Another Character")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(50.dp),
            ) { Text("Back") }
            Button(
                onClick = onNext,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
                modifier = Modifier.weight(1f).height(50.dp),
            ) { Text("Next: Opening & Publish", fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun PlotAndPublishStep(
    draft: Story,
    isSaving: Boolean,
    isAuditing: Boolean,
    auditResult: StoryAuditOutput?,
    onUpdateDraft: ((Story) -> Story) -> Unit,
    onRunAudit: () -> Unit,
    onSaveDraft: () -> Unit,
    onTestPlay: () -> Unit,
    onPublish: () -> Unit,
    onBack: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Opening Scene & First Message",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "No fixed chapters—the story and day progression unfold 100% from the player's chats.",
                    style = MaterialTheme.typography.bodySmall,
                    color = KahaaniTheme.colors.mutedText,
                )
                OutlinedTextField(
                    value = draft.openingScene,
                    onValueChange = { v -> onUpdateDraft { it.copy(openingScene = v.take(240)) } },
                    label = { Text("Opening Location & Time (e.g. Balcony, 11:30 PM)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (draft.npcs.isNotEmpty()) {
                    Text(
                        text = "Who Speaks First?",
                        style = MaterialTheme.typography.labelLarge,
                        color = KahaaniTheme.colors.mutedText,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(draft.npcs, key = { it.id }) { npc ->
                            val selected = draft.openingNpcId == npc.id ||
                                (draft.openingNpcId.isBlank() && npc.id == draft.npcs.first().id)
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateDraft { it.copy(openingNpcId = npc.id) } },
                                label = { Text(npc.name.ifBlank { npc.id }) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KahaaniTheme.colors.crimsonAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = draft.openingMessage,
                    onValueChange = { v -> onUpdateDraft { it.copy(openingMessage = v.take(1500)) } },
                    label = { Text("Opening Message (*action* + spoken dialogue)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = creatorFieldColors(),
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Endings (${draft.endings.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                draft.endings.firstOrNull()?.let { end ->
                    OutlinedTextField(
                        value = end.title,
                        onValueChange = { v ->
                            onUpdateDraft { st ->
                                val list = st.endings.toMutableList()
                                list[0] = end.copy(title = v.take(100))
                                st.copy(endings = list)
                            }
                        },
                        label = { Text("Primary Ending Title") },
                        shape = RoundedCornerShape(14.dp),
                        colors = creatorFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = end.text,
                        onValueChange = { v ->
                            onUpdateDraft { st ->
                                val list = st.endings.toMutableList()
                                list[0] = end.copy(text = v.take(600))
                                st.copy(endings = list)
                            }
                        },
                        label = { Text("Ending Epilogue") },
                        shape = RoundedCornerShape(14.dp),
                        colors = creatorFieldColors(),
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                TextButton(
                    onClick = {
                        val n = draft.endings.size + 1
                        onUpdateDraft { st ->
                            st.copy(
                                endings = st.endings + EndingSpec(
                                    id = "ending_$n",
                                    title = "Alternate Ending $n",
                                    conditionHint = "Different trust/tension path",
                                    text = "Kahani ek naye mod par khatam hui.",
                                )
                            )
                        }
                    },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Alternate Ending")
                }
            }
        }

        FilledTonalButton(
            onClick = onRunAudit,
            enabled = !isAuditing,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_audit_button"),
        ) {
            if (isAuditing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Checking Plot & Safety...")
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = KahaaniTheme.colors.goldCoin)
                Spacer(Modifier.width(8.dp))
                Text("Run Story Quality & Safety Check")
            }
        }

        if (auditResult != null) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (auditResult.safetyPassed) KahaaniTheme.colors.trustColor.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Text(
                            if (auditResult.isReadyToPublish && auditResult.safetyPassed) "Ready to Publish" else "Needs Polish",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Text(auditResult.summary, style = MaterialTheme.typography.bodySmall)
                    auditResult.suggestions.forEach { tip ->
                        Text("• $tip", style = MaterialTheme.typography.bodySmall, color = KahaaniTheme.colors.mutedText)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onSaveDraft,
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("save_draft_button"),
            ) {
                Text("Save Draft")
            }
            FilledTonalButton(
                onClick = onTestPlay,
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("test_play_button"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Test-Play")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(0.35f).height(52.dp),
            ) { Text("Back") }
            Button(
                onClick = onPublish,
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
                modifier = Modifier.weight(0.65f).height(52.dp).testTag("publish_story_button"),
            ) {
                Icon(Icons.Rounded.Publish, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Publish Story", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MyStoriesTab(
    myStoriesState: UiState<List<Story>>,
    onNewDraft: () -> Unit,
    onEdit: (Story) -> Unit,
    onTestPlay: (Story) -> Unit,
    onDelete: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(
                onClick = onNewDraft,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Start New Story", fontWeight = FontWeight.SemiBold)
            }
        }
        when (myStoriesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(myStoriesState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val stories = myStoriesState.data
                if (stories.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("No authored stories yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Switch to Add Story to craft your own Hinglish characters, test-play them live, and publish.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KahaaniTheme.colors.mutedText,
                                )
                            }
                        }
                    }
                } else {
                    items(stories, key = { it.id }) { story ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GenreBadge(text = "${story.status.uppercase()} • ${story.genre}")
                                    IconButton(onClick = { onDelete(story.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete story")
                                    }
                                }
                                Text(story.title, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Plays: ${story.playCount} • Likes: ${story.likeCount} • ${story.npcs.size} Cast",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KahaaniTheme.colors.mutedText,
                                    fontWeight = FontWeight.Medium,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { onEdit(story) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                    Button(
                                        onClick = { onTestPlay(story) },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Test-Play")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
