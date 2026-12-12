package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.PlaySession
import com.example.model.Story
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.GenreBadge
import com.example.ui.components.NpcAvatarBadge
import com.example.ui.components.StoryCoverArt
import com.example.ui.theme.KahaaniTheme
import kotlin.math.absoluteValue

@Composable
fun DiscoverScreen(
    storiesState: UiState<List<Story>>,
    sessionsState: UiState<List<PlaySession>>,
    profile: UserProfile?,
    userAvatarUrl: String?,
    bookmarkIds: Set<String>,
    onStoryClick: (Story) -> Unit,
    onChatNowClick: (Story) -> Unit,
    onResumeSession: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onOpenProfile: () -> Unit,
) {
    val categoryTabs = remember {
        listOf("For you", "New", "By Fans", "Top 50", "Romance", "Thriller", "Comedy", "Drama")
    }
    var selectedTab by remember { mutableStateOf("For you") }

    val allStories = (storiesState as? UiState.Success)?.data.orEmpty()
    val filteredForTab = remember(allStories, selectedTab) {
        when (selectedTab) {
            "For you" -> allStories
            "New" -> allStories.reversed()
            "By Fans" -> allStories.filter { !it.starterOriginal }.ifEmpty { allStories }
            "Top 50" -> allStories.sortedByDescending { it.playCount }
            else -> allStories.filter { it.genre.contains(selectedTab, ignoreCase = true) }
                .ifEmpty { allStories }
        }
    }
    val allSessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val streakPoints = remember(allSessions) {
        allSessions.sumOf { it.turnCount }.coerceAtLeast(1L)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Top Header: Serif Wordmark + Streak Flame Pill + User Avatar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = KahaaniTheme.colors.streakBg,
                        modifier = Modifier.clickable(onClick = onOpenProfile),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Story streak",
                                tint = KahaaniTheme.colors.streakFlame,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = streakPoints.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("header_profile_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        val avatar = profile?.avatarUrl ?: userAvatarUrl
                        if (!avatar.isNullOrBlank()) {
                            AsyncImage(
                                model = avatar,
                                contentDescription = "Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            NpcAvatarBadge(
                                name = profile?.displayName ?: "KC",
                                size = 36.dp,
                                isPrimary = true,
                            )
                        }
                    }
                }
            }
        }

        // Top Horizontal Category Tabs with Crimson Underline
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(categoryTabs) { tab ->
                    val selected = selectedTab == tab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { selectedTab = tab }
                            .padding(vertical = 4.dp)
                            .testTag("category_tab_${tab.lowercase().replace(" ", "_")}"),
                    ) {
                        Text(
                            text = tab,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 16.sp,
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onBackground else KahaaniTheme.colors.mutedText,
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) KahaaniTheme.colors.crimsonAccent
                                    else Color.Transparent
                                )
                        )
                    }
                }
            }
        }

        when (storiesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = storiesState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            is UiState.Success -> {
                val heroStories = filteredForTab.take(5)
                if (heroStories.isNotEmpty()) {
                    item {
                        val pagerState = rememberPagerState(pageCount = { heroStories.size })
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 52.dp),
                            pageSpacing = 12.dp,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxWidth(),
                        ) { page ->
                            val story = heroStories[page]
                            val pageOffset = (
                                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            ).absoluteValue

                            HeroSpotlightCard(
                                story = story,
                                onOpenDetail = { onStoryClick(story) },
                                onChatNow = { onChatNowClick(story) },
                                modifier = Modifier.graphicsLayer {
                                    val scale = lerp(0.92f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = lerp(0.75f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                                },
                            )
                        }
                    }
                }

                // Continue Chat Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.continue_playing),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        if (allSessions.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(allSessions, key = { it.id }) { session ->
                                    val matchingStory = allStories.firstOrNull { it.id == session.storyId }
                                    ContinuePosterCard(
                                        title = session.storyTitle,
                                        coverKey = matchingStory?.coverKey ?: "cover_romance_chai",
                                        coverUri = matchingStory?.coverUri,
                                        genre = session.storyGenre,
                                        onClick = { onResumeSession(session.id) },
                                        modifier = Modifier.testTag("continue_card_${session.id}"),
                                    )
                                }
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(allStories, key = { "quick_${it.id}" }) { story ->
                                    ContinuePosterCard(
                                        title = story.title,
                                        coverKey = story.coverKey,
                                        coverUri = story.coverUri,
                                        genre = story.genre,
                                        onClick = { onChatNowClick(story) },
                                        modifier = Modifier.testTag("quick_story_card_${story.id}"),
                                    )
                                }
                            }
                        }
                    }
                }

                // New Release Row
                item {
                    val newReleases = remember(filteredForTab) { filteredForTab.reversed() }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.hinglish_originals),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(newReleases, key = { "rel_${it.id}" }) { story ->
                                NewReleasePosterCard(
                                    story = story,
                                    isBookmarked = story.id in bookmarkIds,
                                    onClick = { onStoryClick(story) },
                                    onToggleBookmark = { onToggleBookmark(story.id) },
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
private fun HeroSpotlightCard(
    story: Story,
    onOpenDetail: () -> Unit,
    onChatNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF28282E),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(376.dp)
            .clickable(onClick = onOpenDetail)
            .testTag("story_card_${story.id}"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                StoryCoverArt(
                    coverKey = story.coverKey,
                    coverUri = story.coverUri,
                    genre = story.genre,
                    contentDescription = story.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.15f),
                                    Color.Transparent,
                                    Color(0xFF28282E).copy(alpha = 0.85f),
                                    Color(0xFF28282E),
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = story.title.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = story.hook,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF28282E))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = onChatNow,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KahaaniTheme.colors.chatNowPill,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .widthIn(min = 164.dp)
                        .height(44.dp)
                        .testTag("hero_chat_now_${story.id}"),
                ) {
                    Text(
                        text = stringResource(R.string.play_story),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinuePosterCard(
    title: String,
    coverKey: String,
    coverUri: String?,
    genre: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(114.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            StoryCoverArt(
                coverKey = coverKey,
                coverUri = coverUri,
                genre = genre,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.sp,
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewReleasePosterCard(
    story: Story,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(172.dp)
            .clickable(onClick = onClick)
            .testTag("release_card_${story.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .clip(RoundedCornerShape(14.dp)),
        ) {
            StoryCoverArt(
                coverKey = story.coverKey,
                coverUri = story.coverUri,
                genre = story.genre,
                contentDescription = story.title,
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                GenreBadge(text = story.genre)
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) KahaaniTheme.colors.goldCoin else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Text(
                text = story.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            )
        }
        Text(
            text = story.hook,
            style = MaterialTheme.typography.bodySmall,
            color = KahaaniTheme.colors.mutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SearchStoriesScreen(
    storiesState: UiState<List<Story>>,
    searchQuery: String,
    selectedGenre: String,
    bookmarkIds: Set<String>,
    onSearchChange: (String) -> Unit,
    onGenreSelect: (String) -> Unit,
    onStoryClick: (Story) -> Unit,
    onToggleBookmark: (String) -> Unit,
) {
    val genres = listOf("All", "Romance", "Thriller", "College Comedy", "Drama")
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Search Stories",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_stories_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input"),
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(genres) { genre ->
                    FilterChip(
                        selected = selectedGenre == genre,
                        onClick = { onGenreSelect(genre) },
                        label = { Text(genre) },
                    )
                }
            }
        }
        when (storiesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(storiesState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val stories = storiesState.data
                if (stories.isEmpty()) {
                    item {
                        Text(
                            text = "No matching stories found. Try another keyword or genre.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KahaaniTheme.colors.mutedText,
                        )
                    }
                } else {
                    items(stories, key = { it.id }) { story ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onStoryClick(story) }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StoryCoverArt(
                                coverKey = story.coverKey,
                                coverUri = story.coverUri,
                                genre = story.genre,
                                contentDescription = story.title,
                                modifier = Modifier
                                    .size(width = 72.dp, height = 94.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                GenreBadge(text = story.genre)
                                Text(story.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(story.hook, style = MaterialTheme.typography.bodySmall, color = KahaaniTheme.colors.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onToggleBookmark(story.id) }) {
                                Icon(
                                    imageVector = if (story.id in bookmarkIds) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (story.id in bookmarkIds) KahaaniTheme.colors.goldCoin else KahaaniTheme.colors.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
