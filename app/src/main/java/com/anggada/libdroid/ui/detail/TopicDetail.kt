package com.anggada.libdroid.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anggada.libdroid.data.model.AndroidVersion
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.ReadingLevel
import com.anggada.libdroid.data.model.Topic
import com.anggada.libdroid.ui.L10n
import com.anggada.libdroid.ui.components.LibDroidMark
import com.anggada.libdroid.ui.components.MetaBadge
import com.anggada.libdroid.ui.components.TagPill
import com.anggada.libdroid.ui.components.TopicArt
import com.anggada.libdroid.ui.theme.LibDroidColors

/**
 * Expanded topic: Key Pointers, Thorough Explanation (tailored to reading level +
 * language), Key Use-Scenarios and Source Attribution.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicDetail(
    topic: Topic,
    version: AndroidVersion?,
    language: AppLanguage,
    level: ReadingLevel,
    l10n: L10n,
    showBack: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    key(topic.id) {
        val scroll = rememberScrollState()
        val uriHandler = LocalUriHandler.current
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (showBack) {
                TextButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = LibDroidColors.Green,
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(l10n.back, color = LibDroidColors.Green)
                }
            }
            TopicArt(
                tag = topic.tag,
                imageUrl = topic.imageUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(20.dp)),
                iconSize = 56.dp,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TagPill(topic.tag)
                if (version != null) {
                    MetaBadge(label = "", value = "Android ${version.number}", dark = true)
                    MetaBadge(label = l10n.api, value = version.apiLevel, dark = true)
                }
                MetaBadge(label = l10n.readingAs, value = l10n.level(level), dark = true)
            }
            Text(
                text = topic.headline.get(language),
                style = MaterialTheme.typography.headlineSmall,
                color = LibDroidColors.White,
            )
            Text(
                text = topic.summary.get(language),
                style = MaterialTheme.typography.bodyLarge,
                color = LibDroidColors.LightBlue,
            )

            DetailSection(title = "① ${l10n.keyPointers}") {
                topic.pointers.get(language).forEach { pointer -> Bullet(pointer) }
            }
            DetailSection(title = "② ${l10n.thoroughExplanation}") {
                topic.explanation.get(level, language)
                    .split("\n\n")
                    .filter { it.isNotBlank() }
                    .forEach { paragraph ->
                        Text(
                            text = paragraph.trim(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LibDroidColors.Navy,
                        )
                    }
            }
            DetailSection(title = "③ ${l10n.useScenarios}") {
                topic.scenarios.get(language).forEachIndexed { index, scenario ->
                    Numbered(index + 1, scenario)
                }
            }
            DetailSection(title = "④ ${l10n.source}") {
                Text(
                    text = topic.sourceName,
                    style = MaterialTheme.typography.titleSmall,
                    color = LibDroidColors.Navy,
                )
                Text(
                    text = topic.sourceUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = LibDroidColors.SlateNavy,
                )
                Button(
                    onClick = { runCatching { uriHandler.openUri(topic.sourceUrl) } },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LibDroidColors.Navy,
                        contentColor = LibDroidColors.Green,
                    ),
                ) {
                    Text(l10n.openSource)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LibDroidColors.Green)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = LibDroidColors.Navy)
        content()
    }
}

@Composable
private fun Bullet(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 9.dp, end = 10.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(LibDroidColors.Navy),
        )
        Text(text, style = MaterialTheme.typography.bodyLarge, color = LibDroidColors.Navy)
    }
}

@Composable
private fun Numbered(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = LibDroidColors.Green,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(end = 10.dp, top = 2.dp)
                .clip(CircleShape)
                .background(LibDroidColors.Navy)
                .widthIn(min = 24.dp)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyLarge, color = LibDroidColors.Navy)
    }
}

/** Right-pane placeholder on unfolded screens before a topic is chosen. */
@Composable
fun DetailPlaceholder(l10n: L10n, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LibDroidMark(size = 72.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            text = l10n.selectTopic,
            style = MaterialTheme.typography.bodyLarge,
            color = LibDroidColors.LightBlue,
            textAlign = TextAlign.Center,
        )
    }
}
