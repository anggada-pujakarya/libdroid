package com.anggada.libdroid.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anggada.libdroid.ui.L10n
import com.anggada.libdroid.ui.Section
import com.anggada.libdroid.ui.UiState
import com.anggada.libdroid.ui.theme.LibDroidColors

/**
 * Two hero cards. Folded cover screen: stacked, each taking half the height so both
 * fit without scrolling. Unfolded / wide: side by side with richer previews.
 */
@Composable
fun HomeScreen(
    state: UiState,
    l10n: L10n,
    isExpanded: Boolean,
    onOpen: (Section) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = state.snapshot
    val older = snapshot.versions.filter { it.section == "older" }
    val current = snapshot.versions.filter { it.section == "current" }
    val olderTopics = snapshot.topics.count { t -> older.any { it.id == t.versionId } }
    val currentTopics = snapshot.topics.count { t -> current.any { it.id == t.versionId } }

    val olderPreview = snapshot.eras.sortedBy { it.order }.map { "${it.name.get(state.language)} · ${it.range}" }
    val currentPreview = buildList {
        snapshot.radar?.let { add("${l10n.currentStable}: ${it.currentStable.get(state.language)}") }
        snapshot.radar?.items?.forEach { add("${it.title.get(state.language)} — ${it.window.get(state.language)}") }
    }

    val olderCard: @Composable (Modifier) -> Unit = { m ->
        HeroCard(
            title = l10n.olderTitle,
            subtitle = l10n.olderSubtitle,
            stats = "${older.size} ${l10n.versionsCount} · $olderTopics ${l10n.topicsCount}",
            preview = if (isExpanded) olderPreview else emptyList(),
            cta = l10n.openSection,
            art = { HistoryArt(Modifier.fillMaxSize()) },
            onClick = { onOpen(Section.OLDER) },
            modifier = m,
        )
    }
    val currentCard: @Composable (Modifier) -> Unit = { m ->
        HeroCard(
            title = l10n.currentTitle,
            subtitle = l10n.currentSubtitle,
            stats = "${current.size} ${l10n.versionsCount} · $currentTopics ${l10n.topicsCount}",
            preview = if (isExpanded) currentPreview else emptyList(),
            cta = l10n.openSection,
            art = { RadarArt(Modifier.fillMaxSize()) },
            onClick = { onOpen(Section.CURRENT) },
            modifier = m,
        )
    }

    if (isExpanded) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            olderCard(Modifier.weight(1f).fillMaxHeight())
            currentCard(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            olderCard(Modifier.weight(1f).fillMaxWidth())
            currentCard(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun HeroCard(
    title: String,
    subtitle: String,
    stats: String,
    preview: List<String>,
    cta: String,
    art: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = LibDroidColors.Green,
            contentColor = LibDroidColors.Navy,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp, pressedElevation = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 0.dp)
                .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(LibDroidColors.Navy),
        ) {
            art()
        }
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = LibDroidColors.Navy)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LibDroidColors.SlateNavy,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            preview.take(4).forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = LibDroidColors.Navy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stats,
                    style = MaterialTheme.typography.labelLarge,
                    color = LibDroidColors.SlateNavy,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(LibDroidColors.Navy)
                        .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(cta, style = MaterialTheme.typography.labelLarge, color = LibDroidColors.Green)
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = LibDroidColors.Green,
                    )
                }
            }
        }
    }
}

/** Timeline of version "bookmarks" — original artwork for the Historical Library card. */
@Composable
private fun HistoryArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineY = h * 0.62f
        drawLine(
            color = LibDroidColors.Green.copy(alpha = 0.5f),
            start = Offset(w * 0.06f, lineY),
            end = Offset(w * 0.94f, lineY),
            strokeWidth = 4.dp.toPx(),
        )
        val count = 9
        for (i in 0 until count) {
            val x = w * 0.08f + i * (w * 0.84f / (count - 1))
            val barH = h * (0.18f + 0.05f * ((i * 7) % 5))
            drawRoundRect(
                color = if (i == count - 1) LibDroidColors.Green else LibDroidColors.LightBlue.copy(alpha = 0.35f + i * 0.06f),
                topLeft = Offset(x - w * 0.025f, lineY - barH - 10.dp.toPx()),
                size = Size(w * 0.05f, barH),
                cornerRadius = CornerRadius(6.dp.toPx()),
            )
            drawCircle(
                color = LibDroidColors.Green,
                radius = 6.dp.toPx(),
                center = Offset(x, lineY),
            )
        }
    }
}

/** Concentric radar sweep — original artwork for the Current Version card. */
@Composable
private fun RadarArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.95f)
        val maxR = minOf(w * 0.55f, h * 0.9f)
        for (i in 1..4) {
            drawCircle(
                color = LibDroidColors.Green.copy(alpha = 0.18f + i * 0.08f),
                radius = maxR * i / 4f,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        drawArc(
            color = LibDroidColors.Green.copy(alpha = 0.35f),
            startAngle = 215f,
            sweepAngle = 45f,
            useCenter = true,
            topLeft = Offset(center.x - maxR, center.y - maxR),
            size = Size(maxR * 2, maxR * 2),
        )
        val blips = listOf(0.30f to 0.55f, 0.62f to 0.35f, 0.75f to 0.62f)
        blips.forEachIndexed { index, (fx, fy) ->
            drawCircle(
                color = if (index == 0) LibDroidColors.Chartreuse else LibDroidColors.Green,
                radius = 7.dp.toPx(),
                center = Offset(w * fx, h * fy),
            )
        }
    }
}
