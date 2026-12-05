package com.anggada.libdroid.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.ReadingLevel
import com.anggada.libdroid.ui.L10n
import com.anggada.libdroid.ui.theme.LibDroidColors

/** Original LibDroid mark: a green tile holding three "library" book spines. */
@Composable
fun LibDroidMark(modifier: Modifier = Modifier, size: Dp = 34.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = LibDroidColors.Green,
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
        )
        val spineW = w * 0.14f
        val gap = w * 0.06f
        val baseY = h * 0.78f
        val startX = w * 0.22f
        val heights = listOf(0.50f, 0.58f, 0.44f)
        heights.forEachIndexed { index, fraction ->
            val left = startX + index * (spineW + gap)
            val top = baseY - h * fraction
            drawRoundRect(
                color = LibDroidColors.Navy,
                topLeft = Offset(left, top),
                size = Size(spineW, h * fraction),
                cornerRadius = CornerRadius(spineW * 0.3f, spineW * 0.3f),
            )
        }
        // Leaning fourth book for character.
        drawRoundRect(
            color = LibDroidColors.SlateNavy,
            topLeft = Offset(startX + 3 * (spineW + gap) - gap * 0.4f, baseY - h * 0.36f),
            size = Size(spineW * 0.9f, h * 0.36f),
            cornerRadius = CornerRadius(spineW * 0.3f, spineW * 0.3f),
        )
        drawRect(
            color = LibDroidColors.Navy,
            topLeft = Offset(w * 0.16f, baseY),
            size = Size(w * 0.68f, h * 0.05f),
        )
    }
}

@Composable
fun LibDroidWordmark(modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        LibDroidMark()
        Text(
            text = "Lib",
            style = MaterialTheme.typography.titleLarge,
            color = LibDroidColors.White,
            modifier = Modifier.padding(start = 10.dp),
        )
        Text(
            text = "Droid",
            style = MaterialTheme.typography.titleLarge,
            color = LibDroidColors.Green,
        )
    }
}

/** Flag pill: 🇮🇩 ID / 🇬🇧 EN with an animated active segment. */
@Composable
fun LanguageToggle(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(LibDroidColors.DarkSurface)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LanguageSegment("🇮🇩 ID", selected = language == AppLanguage.ID) {
            onLanguageChange(AppLanguage.ID)
        }
        LanguageSegment("🇬🇧 EN", selected = language == AppLanguage.EN) {
            onLanguageChange(AppLanguage.EN)
        }
    }
}

@Composable
private fun LanguageSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (selected) LibDroidColors.Green else LibDroidColors.DarkSurface,
        label = "langBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) LibDroidColors.Navy else LibDroidColors.White,
        label = "langFg",
    )
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
    }
}

/** Normies / Enthusiast / Developer selector. */
@Composable
fun ReadingLevelSelector(
    level: ReadingLevel,
    l10n: L10n,
    onLevelChange: (ReadingLevel) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(LibDroidColors.DarkSurface)
            .padding(3.dp)
            .semantics { contentDescription = l10n.readingAs },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReadingLevel.entries.forEach { option ->
            LevelSegment(
                label = l10n.level(option),
                selected = option == level,
                fillWidth = fillWidth,
                onClick = { onLevelChange(option) },
            )
        }
    }
}

@Composable
private fun RowScope.LevelSegment(
    label: String,
    selected: Boolean,
    fillWidth: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) LibDroidColors.LightBlue else LibDroidColors.DarkSurface,
        label = "levelBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) LibDroidColors.Navy else LibDroidColors.White,
        label = "levelFg",
    )
    val base = if (fillWidth) Modifier.weight(1f) else Modifier
    Box(
        modifier = base
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
