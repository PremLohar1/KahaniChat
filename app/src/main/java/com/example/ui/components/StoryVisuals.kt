package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R

@DrawableRes
fun coverDrawableForKey(coverKey: String, genre: String): Int {
    return when (coverKey) {
        "cover_malhotra_house" -> R.drawable.img_char_shruti
        "cover_thriller_local" -> R.drawable.img_cover_thriller
        "cover_comedy_hostel" -> R.drawable.img_cover_comedy
        "cover_romance_chai" -> R.drawable.img_cover_romance
        else -> when {
            genre.contains("Thriller", ignoreCase = true) || genre.contains("Mystery", ignoreCase = true) -> R.drawable.img_cover_thriller
            genre.contains("Comedy", ignoreCase = true) -> R.drawable.img_cover_comedy
            genre.contains("Drama", ignoreCase = true) -> R.drawable.img_char_shruti
            else -> R.drawable.img_cover_romance
        }
    }
}

@DrawableRes
fun npcPortraitRes(npcId: String): Int? {
    return when (npcId.trim().lowercase()) {
        "shruti", "shruti_malhotra" -> R.drawable.img_char_shruti
        "rakesh", "rakesh_malhotra" -> R.drawable.img_char_rakesh
        "ayesha", "ayesha_malhotra" -> R.drawable.img_char_ayesha
        "prem", "protagonist" -> R.drawable.img_char_prem
        else -> null
    }
}

@Composable
fun StoryCoverArt(
    coverKey: String,
    coverUri: String?,
    genre: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val fallbackRes = coverDrawableForKey(coverKey, genre)
    Box(modifier = modifier) {
        if (!coverUri.isNullOrBlank()) {
            AsyncImage(
                model = coverUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(fallbackRes),
                error = painterResource(fallbackRes),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(fallbackRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                    )
                )
        )
    }
}

@Composable
fun NpcAvatarBadge(
    name: String,
    size: Dp = 36.dp,
    isPrimary: Boolean = false,
    npcId: String = "",
) {
    val portraitRes = remember(npcId, name) {
        npcPortraitRes(npcId) ?: npcPortraitRes(name.substringBefore(" "))
    }
    if (portraitRes != null) {
        Image(
            painter = painterResource(portraitRes),
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape),
        )
        return
    }

    val initials = name.trim().take(2).uppercase().ifBlank { "AI" }
    val bgColor = if (isPrimary) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val fgColor = if (isPrimary) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fgColor,
        )
    }
}

@Composable
fun GenreBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ReportContentDialog(
    title: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit,
) {
    val reasons = listOf(
        "Inappropriate or explicit content",
        "Harassment or hate speech",
        "AI broke character / harmful output",
        "Copyright or spam issue",
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report $title", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                        )
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(400) },
                    label = { Text("Extra details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details) },
                modifier = Modifier.testTag("confirm_report_button"),
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
