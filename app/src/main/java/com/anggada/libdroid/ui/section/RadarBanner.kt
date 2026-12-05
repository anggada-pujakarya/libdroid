package com.anggada.libdroid.ui.section

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.Radar
import com.anggada.libdroid.data.model.RadarItem
import com.anggada.libdroid.sync.SyncScheduler
import com.anggada.libdroid.ui.L10n
import com.anggada.libdroid.ui.components.MetaBadge
import com.anggada.libdroid.ui.theme.LibDroidColors
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** "Next Update & Rumor Radar": current stable/patch + predicted windows, clearly labelled by certainty. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadarBanner(radar: Radar, l10n: L10n, language: AppLanguage, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LibDroidColors.DarkSurface)
            .border(BorderStroke(2.dp, LibDroidColors.Green), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "📡 ${l10n.radarTitle}",
            style = MaterialTheme.typography.titleMedium,
            color = LibDroidColors.Green,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MetaBadge(label = l10n.currentStable, value = radar.currentStable.get(language))
            MetaBadge(label = l10n.api, value = radar.apiLevel)
            MetaBadge(label = l10n.latestPatch, value = radar.latestPatch)
        }
        radar.items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = LibDroidColors.SlateNavy)
            RadarRow(item = item, l10n = l10n, language = language)
        }
    }
}

@Composable
private fun RadarRow(item: RadarItem, l10n: L10n, language: AppLanguage) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.title.get(language),
                style = MaterialTheme.typography.titleSmall,
                color = LibDroidColors.White,
                modifier = Modifier.weight(1f),
            )
            StatusPill(status = item.status, label = l10n.status(item.status))
        }
        Text(
            text = item.window.get(language),
            style = MaterialTheme.typography.bodyMedium,
            color = LibDroidColors.Green,
        )
        countdown(item.targetDate, language)?.let { label ->
            Text(label, style = MaterialTheme.typography.labelMedium, color = LibDroidColors.Chartreuse)
        }
        if (item.detail.get(language).isNotBlank()) {
            Text(
                text = item.detail.get(language),
                style = MaterialTheme.typography.bodySmall,
                color = LibDroidColors.LightBlue,
            )
        }
    }
}

@Composable
private fun StatusPill(status: String, label: String) {
    val bg = when (status) {
        "confirmed" -> LibDroidColors.Green
        "rumor" -> LibDroidColors.Chartreuse
        else -> LibDroidColors.LightBlue
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = LibDroidColors.Navy,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** "in 3 days" / "dalam 3 hari", computed on-device against Jakarta's calendar date. */
private fun countdown(targetDate: String?, language: AppLanguage): String? {
    val target = targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val today = LocalDate.now(SyncScheduler.JAKARTA)
    val days = ChronoUnit.DAYS.between(today, target)
    val id = language == AppLanguage.ID
    return when {
        days > 1 -> if (id) "⏳ dalam $days hari" else "⏳ in $days days"
        days == 1L -> if (id) "⏳ besok" else "⏳ tomorrow"
        days == 0L -> if (id) "⏳ hari ini" else "⏳ today"
        else -> if (id) "✓ jendela terlewati — menunggu kabar resmi" else "✓ window passed — awaiting official word"
    }
}
