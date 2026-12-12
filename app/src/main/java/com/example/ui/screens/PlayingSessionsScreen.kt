package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PlaySession
import com.example.model.Story
import com.example.model.UiState
import com.example.ui.components.GenreBadge
import com.example.ui.components.StoryCoverArt
import com.example.ui.theme.KahaaniTheme
import com.google.firebase.Timestamp

@Composable
fun PlayingSessionsScreen(
    sessionsState: UiState<List<PlaySession>>,
    stories: List<Story>,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onExploreDiscover: () -> Unit,
) {
    var filter by remember { mutableStateOf("All") } // All, Active, Completed
    var query by remember { mutableStateOf("") }
    val storiesById = remember(stories) { stories.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Chats",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Organized by active stories and completed endings",
                    style = MaterialTheme.typography.bodySmall,
                    color = KahaaniTheme.colors.mutedText,
                )
            }
        }

        when (sessionsState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(sessionsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val allSessions = sessionsState.data
                if (allSessions.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = KahaaniTheme.colors.crimsonAccent,
                                )
                                Text("No chats started yet", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Pick a story from Home to start chatting with the characters.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = KahaaniTheme.colors.mutedText,
                                )
                                Button(
                                    onClick = onExploreDiscover,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = KahaaniTheme.colors.crimsonAccent),
                                ) {
                                    Text("Browse Stories")
                                }
                            }
                        }
                    }
                } else {
                    // Search + Filter Pills
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text("Filter chats by title or character...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Filter chats") },
                                trailingIcon = {
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { query = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear filter")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = KahaaniTheme.colors.inputPillBg,
                                    unfocusedContainerColor = KahaaniTheme.colors.inputPillBg,
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            val activeCount = allSessions.count { it.status != "completed" }
                            val completedCount = allSessions.count { it.status == "completed" }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChatFilterPill(
                                    label = "All (${allSessions.size})",
                                    selected = filter == "All",
                                    onClick = { filter = "All" },
                                )
                                ChatFilterPill(
                                    label = "Active ($activeCount)",
                                    selected = filter == "Active",
                                    onClick = { filter = "Active" },
                                )
                                ChatFilterPill(
                                    label = "Completed ($completedCount)",
                                    selected = filter == "Completed",
                                    onClick = { filter = "Completed" },
                                )
                            }
                        }
                    }

                    val matching = allSessions.filter { sess ->
                        val q = query.trim().lowercase()
                        val matchesQuery = q.isBlank() ||
                            sess.storyTitle.lowercase().contains(q) ||
                            sess.protagonistName.lowercase().contains(q) ||
                            sess.lastSnippet.lowercase().contains(q)
                        val matchesFilter = when (filter) {
                            "Active" -> sess.status != "completed"
                            "Completed" -> sess.status == "completed"
                            else -> true
                        }
                        matchesQuery && matchesFilter
                    }

                    val activeSessions = matching.filter { it.status != "completed" }
                    val completedSessions = matching.filter { it.status == "completed" }

                    if (matching.isEmpty()) {
                        item {
                            Text(
                                text = "No matching chats found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KahaaniTheme.colors.mutedText,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    } else {
                        if (activeSessions.isNotEmpty()) {
                            item {
                                Text(
                                    text = "IN PROGRESS • ${activeSessions.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    color = KahaaniTheme.colors.mutedText,
                                )
                            }
                            items(activeSessions, key = { it.id }) { session ->
                                val story = storiesById[session.storyId]
                                OrganizedChatCard(
                                    session = session,
                                    coverKey = story?.coverKey ?: "cover_malhotra_house",
                                    coverUri = story?.coverUri,
                                    onOpen = { onOpenSession(session.id) },
                                    onDelete = { onDeleteSession(session.id) },
                                )
                            }
                        }

                        if (completedSessions.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "COMPLETED • ${completedSessions.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    color = KahaaniTheme.colors.trustColor,
                                )
                            }
                            items(completedSessions, key = { it.id }) { session ->
                                val story = storiesById[session.storyId]
                                OrganizedChatCard(
                                    session = session,
                                    coverKey = story?.coverKey ?: "cover_malhotra_house",
                                    coverUri = story?.coverUri,
                                    onOpen = { onOpenSession(session.id) },
                                    onDelete = { onDeleteSession(session.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) KahaaniTheme.colors.crimsonAccent else KahaaniTheme.colors.inputPillBg,
        border = if (!selected) BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)) else null,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) Color.White else KahaaniTheme.colors.mutedText,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun OrganizedChatCard(
    session: PlaySession,
    coverKey: String,
    coverUri: String?,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val isCompleted = session.status == "completed"
    val cleanSnippet = remember(session.lastSnippet) {
        session.lastSnippet.replace("*", "").replace(Regex("\\s+"), " ").trim()
    }
    val timeLabel = remember(session.lastPlayedAt, session.startedAt) {
        formatRelativeTimestamp(session.lastPlayedAt ?: session.startedAt)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag("session_card_${session.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StoryCoverArt(
                    coverKey = coverKey,
                    coverUri = coverUri,
                    genre = session.storyGenre,
                    contentDescription = session.storyTitle,
                    modifier = Modifier
                        .size(width = 64.dp, height = 82.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GenreBadge(text = session.storyGenre)
                            if (isCompleted) {
                                Surface(
                                    shape = CircleShape,
                                    color = KahaaniTheme.colors.trustColor.copy(alpha = 0.16f),
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = KahaaniTheme.colors.trustColor,
                                        modifier = Modifier.padding(4.dp).size(14.dp),
                                    )
                                }
                            }
                        }
                        if (timeLabel.isNotBlank()) {
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = KahaaniTheme.colors.mutedText,
                            )
                        }
                    }

                    Text(
                        text = session.storyTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = if (!session.unlockedEndingTitle.isNullOrBlank()) {
                            "Ending: ${session.unlockedEndingTitle}"
                        } else {
                            cleanSnippet.ifBlank { "Ready to play" }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!session.unlockedEndingTitle.isNullOrBlank()) KahaaniTheme.colors.goldCoin else KahaaniTheme.colors.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete chat",
                        tint = KahaaniTheme.colors.mutedText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val timePart = session.timeOfDay.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                    Text(
                        text = "${session.protagonistName} • Day ${session.currentDay}$timePart • ${session.turnCount} turns",
                        style = MaterialTheme.typography.labelSmall,
                        color = KahaaniTheme.colors.mutedText,
                    )
                    if (isCompleted) {
                        LinearProgressIndicator(
                            progress = { 1f },
                            color = KahaaniTheme.colors.trustColor,
                            trackColor = KahaaniTheme.colors.inputPillBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50)),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = KahaaniTheme.colors.crimsonAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpen),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isCompleted) "Revisit" else "Resume",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

private fun formatRelativeTimestamp(ts: Timestamp?): String {
    if (ts == null) return ""
    val diffMs = System.currentTimeMillis() - ts.toDate().time
    if (diffMs < 60_000L) return "Just now"
    val mins = diffMs / 60_000L
    if (mins < 60L) return "${mins}m ago"
    val hours = mins / 60L
    if (hours < 24L) return "${hours}h ago"
    val days = hours / 24L
    return "${days}d ago"
}
