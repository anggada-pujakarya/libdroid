package com.anggada.libdroid.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.Topic
import com.anggada.libdroid.ui.theme.LibDroidColors

/** Material icon used by the offline illustration for each category tag. */
fun iconForTag(tag: String): ImageVector = when (tag.lowercase()) {
    "privacy", "security" -> Icons.Filled.Lock
    "foldables", "large screen", "multitasking" -> Icons.Filled.Phone
    "ui", "personalization" -> Icons.Filled.Star
    "performance", "platform", "developer" -> Icons.Filled.Build
    "beta" -> Icons.Filled.Warning
    "connectivity", "audio" -> Icons.Filled.Share
    "ai" -> Icons.Filled.Face
    "accessibility", "wellbeing" -> Icons.Filled.Favorite
    "location" -> Icons.Filled.LocationOn
    "media", "camera", "gaming" -> Icons.Filled.PlayArrow
    "notifications" -> Icons.Filled.Notifications
    "system" -> Icons.Filled.Settings
    "productivity" -> Icons.Filled.CheckCircle
    "milestone" -> Icons.Filled.ThumbUp
    else -> Icons.Filled.Info
}

/**
 * Topic artwork: an original Android-themed vector scene is always drawn first,
 * and the remote photo (if any) is layered on top with Coil. If the photo is
 * missing, offline or broken, the illustration simply stays visible.
 */
@Composable
fun TopicArt(
    tag: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    iconSize: Dp = 44.dp,
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(listOf(LibDroidColors.Navy, LibDroidColors.DarkSurface, LibDroidColors.SlateNavy))
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                color = LibDroidColors.Green.copy(alpha = 0.16f),
                radius = h * 0.75f,
                center = Offset(w * 0.92f, h * 0.05f),
            )
            drawCircle(
                color = LibDroidColors.LightBlue.copy(alpha = 0.10f),
                radius = h * 0.55f,
                center = Offset(w * 0.06f, h * 1.02f),
            )
            for (i in 1..3) {
                drawCircle(
                    color = LibDroidColors.Green.copy(alpha = 0.22f),
                    radius = h * 0.16f * i,
                    center = Offset(w / 2f, h / 2f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(iconSize + 24.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(LibDroidColors.Green),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconForTag(tag),
                contentDescription = null,
                tint = LibDroidColors.Navy,
                modifier = Modifier.size(iconSize),
            )
        }
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun TagPill(tag: String, modifier: Modifier = Modifier, onGreen: Boolean = true) {
    val bg = if (tag.equals("beta", ignoreCase = true)) LibDroidColors.Chartreuse else LibDroidColors.LightBlue
    Text(
        text = tag,
        color = LibDroidColors.Navy,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (onGreen) bg else LibDroidColors.Green)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun TopicCard(
    topic: Topic,
    language: AppLanguage,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = LibDroidColors.Green,
            contentColor = LibDroidColors.Navy,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp, pressedElevation = 6.dp),
        border = if (selected) BorderStroke(3.dp, LibDroidColors.Chartreuse) else null,
    ) {
        TopicArt(
            tag = topic.tag,
            imageUrl = topic.imageUrl,
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
            iconSize = 34.dp,
        )
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TagPill(topic.tag)
            }
            Text(
                text = topic.headline.get(language),
                style = MaterialTheme.typography.titleMedium,
                color = LibDroidColors.Navy,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = topic.summary.get(language),
                style = MaterialTheme.typography.bodyMedium,
                color = LibDroidColors.SlateNavy,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MetaBadge(label: String, value: String, modifier: Modifier = Modifier, dark: Boolean = false) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (dark) LibDroidColors.DarkSurface else LibDroidColors.LightBlue)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label.isNotBlank()) {
            Text(
                text = "$label ",
                style = MaterialTheme.typography.labelSmall,
                color = if (dark) LibDroidColors.LightBlue else LibDroidColors.SlateNavy,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (dark) LibDroidColors.White else LibDroidColors.Navy,
        )
    }
}
