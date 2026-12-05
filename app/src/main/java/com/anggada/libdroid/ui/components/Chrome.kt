package com.anggada.libdroid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.ReadingLevel
import com.anggada.libdroid.sync.SyncScheduler
import com.anggada.libdroid.ui.L10n
import com.anggada.libdroid.ui.theme.LibDroidColors
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Global top app bar: brand mark, flag language toggle, reading-level selector.
 * Compact (folded cover screen) stacks into two short rows; wider windows use one row.
 */
@Composable
fun LibDroidTopBar(
    l10n: L10n,
    language: AppLanguage,
    level: ReadingLevel,
    isExpanded: Boolean,
    showBack: Boolean,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onLevelChange: (ReadingLevel) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showBack) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = l10n.back,
                        tint = LibDroidColors.Green,
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            LibDroidWordmark()
            Spacer(Modifier.weight(1f))
            if (isExpanded) {
                ReadingLevelSelector(level = level, l10n = l10n, onLevelChange = onLevelChange)
                Spacer(Modifier.width(12.dp))
            }
            LanguageToggle(language = language, onLanguageChange = onLanguageChange)
        }
        if (!isExpanded) {
            Spacer(Modifier.size(8.dp))
            ReadingLevelSelector(
                level = level,
                l10n = l10n,
                onLevelChange = onLevelChange,
                fillWidth = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.size(6.dp))
        HorizontalDivider(color = LibDroidColors.DarkSurface)
    }
}

/** Passive auto-pilot footer. Purely informational: there is no refresh control. */
@Composable
fun SyncFooter(
    l10n: L10n,
    lastSyncEpochMs: Long?,
    lastContentUpdatedWib: String?,
) {
    val locale = if (l10n.language == AppLanguage.ID) Locale.forLanguageTag("id-ID") else Locale.UK
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm", locale)
    val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM", locale)
    val text = if (lastSyncEpochMs != null) {
        val synced = Instant.ofEpochMilli(lastSyncEpochMs).atZone(SyncScheduler.JAKARTA)
        "${l10n.autoSynced} • ${synced.format(timeFmt)} WIB · ${synced.format(dateFmt)}"
    } else {
        val asOf = lastContentUpdatedWib
            ?.let { runCatching { OffsetDateTime.parse(it).format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)) }.getOrNull() }
        buildString {
            append(l10n.offlineSeed)
            if (asOf != null) append(" • ${l10n.dataAsOf} $asOf")
            append(" · ${l10n.nextAutoSync} 07:05 WIB")
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HorizontalDivider(color = LibDroidColors.DarkSurface)
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = LibDroidColors.LightBlue.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
