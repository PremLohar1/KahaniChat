package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.model.PlaySession
import com.example.model.Story
import com.example.ui.components.GenreBadge
import com.example.ui.components.NpcAvatarBadge
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.StoryCoverArt
import com.example.ui.theme.KahaaniTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryDetailScreen(
    story: Story,
    existingSession: PlaySession?,
    isLiked: Boolean,
    isBookmarked: Boolean,
    isFollowingCreator: Boolean,
    userRating: Int,
    onBack: () -> Unit,
    onPlayNew: (protagonistName: String) -> Unit,
    onResumeExisting: (sessionId: String) -> Unit,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleFollow: () -> Unit,
    onRate: (Int) -> Unit,
    onReport: (reason: String, details: String) -> Unit,
) {
    var protagonistName by remember(story.id) {
        mutableStateOf(existingSession?.protagonistName ?: story.protagonist.defaultName)
    }
    var showReportDialog by remember { mutableStateOf(false) }
    var selectedGalleryPhoto by remember { mutableStateOf<String?>(null) }

    if (selectedGalleryPhoto != null) {
        Dialog(onDismissRequest = { selectedGalleryPhoto = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                ) {
                    AsyncImage(
                        model = selectedGalleryPhoto,
                        contentDescription = "Story photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    IconButton(
                        onClick = { selectedGalleryPhoto = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close photo", tint = Color.White)
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        ReportContentDialog(
            title = story.title,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReport(reason, details)
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Story Preview") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Rounded.Flag, contentDescription = "Report story")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                ) {
                    StoryCoverArt(
                        coverKey = story.coverKey,
                        coverUri = story.coverUri,
                        genre = story.genre,
                        contentDescription = story.title,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GenreBadge(text = story.genre)
                            GenreBadge(text = story.hinglishLevel)
                            GenreBadge(text = story.contentRating)
                        }
                        Text(
                            text = story.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Created by ${story.creatorName}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${story.npcs.size} Characters • Open-ended Chat • ${story.mood}",
                            style = MaterialTheme.typography.bodySmall,
                            color = KahaaniTheme.colors.mutedText,
                        )
                    }
                    FilledTonalButton(onClick = onToggleFollow) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isFollowingCreator) "Following" else "Follow")
                    }
                }
            }

            item {
                Text(story.synopsis, style = MaterialTheme.typography.bodyLarge)
            }

            if (story.galleryUris.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Story Photos (${story.galleryUris.size})", style = MaterialTheme.typography.titleLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(story.galleryUris) { photoUri ->
                                AsyncImage(
                                    model = photoUri,
                                    contentDescription = "Story photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 128.dp, height = 160.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { selectedGalleryPhoto = photoUri },
                                )
                            }
                        }
                    }
                }
            }

            // Protagonist name customizer
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Your Lead Character", style = MaterialTheme.typography.titleMedium)
                        Text(
                            story.protagonist.background,
                            style = MaterialTheme.typography.bodySmall,
                            color = KahaaniTheme.colors.mutedText,
                        )
                        OutlinedTextField(
                            value = protagonistName,
                            onValueChange = { protagonistName = it.take(36) },
                            label = { Text("Lead Character Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Play / Resume Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (existingSession != null) {
                        Button(
                            onClick = { onResumeExisting(existingSession.id) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("resume_story_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Resume Chat (Day ${existingSession.currentDay})")
                        }
                        OutlinedButton(
                            onClick = { onPlayNew(protagonistName) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("play_story_button"),
                        ) {
                            Text("Start Fresh Playthrough")
                        }
                    } else {
                        Button(
                            onClick = { onPlayNew(protagonistName) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("play_story_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start Story Chat")
                        }
                    }
                }
            }

            // Like & Star Rating Bar
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(onClick = onToggleLike) {
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Like story",
                                tint = if (isLiked) KahaaniTheme.colors.affectionColor else MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isLiked) "Liked" else "Like")
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            for (star in 1..5) {
                                IconButton(
                                    onClick = { onRate(star) },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = if (star <= userRating) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = "Rate $star stars",
                                        tint = if (star <= userRating) MaterialTheme.colorScheme.primary else KahaaniTheme.colors.mutedText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Cast Preview
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Characters You'll Meet", style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(story.npcs, key = { it.id }) { npc ->
                            Card(
                                modifier = Modifier.width(230.dp),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NpcAvatarBadge(name = npc.name, isPrimary = true, npcId = npc.id)
                                        Column {
                                            Text(npc.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                npc.role,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    Text(
                                        npc.speakingStyle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KahaaniTheme.colors.mutedText,
                                    )
                                    npc.sampleLines.firstOrNull()?.let { quote ->
                                        Text(
                                            "\"$quote\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Opening Scene Preview
            if (story.openingScene.isNotBlank() || story.openingMessage.isNotBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Opening Scene", style = MaterialTheme.typography.titleLarge)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (story.openingScene.isNotBlank()) {
                                    Text(story.openingScene, style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    text = "The story and each new day unfold 100% based on how you chat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KahaaniTheme.colors.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
