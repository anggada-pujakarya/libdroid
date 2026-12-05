package com.anggada.libdroid.ui.section

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.anggada.libdroid.data.model.AndroidVersion
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.Topic
import com.anggada.libdroid.ui.L10n
import com.anggada.libdroid.ui.UiState
import com.anggada.libdroid.ui.components.MetaBadge
import com.anggada.libdroid.ui.components.TopicCard
import com.anggada.libdroid.ui.theme.LibDroidColors

/** Historical Library: grouped by era (newest era first), each version followed by its topic cards. */
@Composable
fun OlderVersionsList(
    state: UiState,
    l10n: L10n,
    eraFilter: String?,
    onEraFilter: (String?) -> Unit,
    selectedTopicId: String?,
    onSelectTopic: (String) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val language = state.language
    val eras = state.snapshot.eras.sortedByDescending { it.order }
    val versions = state.snapshot.versions.filter { it.section == "older" }
    val topicsByVersion = state.snapshot.topics.groupBy { it.versionId }
    val visibleEras = if (eraFilter == null) eras else eras.filter { it.id == eraFilter }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "era-filter") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "all") {
                    FilterChipPill(l10n.allEras, selected = eraFilter == null) { onEraFilter(null) }
                }
                items(eras, key = { it.id }) { era ->
                    FilterChipPill(
                        label = era.name.get(language),
                        selected = eraFilter == era.id,
                    ) { onEraFilter(if (eraFilter == era.id) null else era.id) }
                }
            }
        }
        visibleEras.forEach { era ->
            val eraVersions = versions.filter { it.era == era.id }.sortedByDescending { it.order }
            if (eraVersions.isNotEmpty()) {
                item(key = "era-${era.id}") {
                    Text(
                        text = "${era.name.get(language)}  ·  ${era.range}",
                        style = MaterialTheme.typography.titleSmall,
                        color = LibDroidColors.Green,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LibDroidColors.Navy)
                            .padding(vertical = 8.dp),
                    )
                }
                eraVersions.forEach { version ->
                    item(key = "ver-${version.id}") {
                        VersionHeader(version = version, l10n = l10n, language = language)
                    }
                    val topics = topicsByVersion[version.id].orEmpty().sortedBy { it.order }
                    items(topics, key = { "topic-${it.id}" }) { topic ->
                        TopicCard(
                            topic = topic,
                            language = language,
                            selected = topic.id == selectedTopicId,
                            onClick = { onSelectTopic(topic.id) },
                        )
                    }
                }
            }
        }
    }
}

/** Current Version: radar banner, then Android 17 → QPR2 / Dec update → Android 18 Beta. */
@Composable
fun CurrentVersionList(
    state: UiState,
    l10n: L10n,
    selectedTopicId: String?,
    onSelectTopic: (String) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val language = state.language
    val versions = state.snapshot.versions.filter { it.section == "current" }.sortedBy { it.order }
    val topicsByVersion = state.snapshot.topics.groupBy { it.versionId }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.snapshot.radar?.let { radar ->
            item(key = "radar") { RadarBanner(radar = radar, l10n = l10n, language = language) }
        }
        versions.forEach { version ->
            item(key = "ver-${version.id}") {
                VersionHeader(version = version, l10n = l10n, language = language)
            }
            val topics: List<Topic> = topicsByVersion[version.id].orEmpty().sortedBy { it.order }
            items(topics, key = { "topic-${it.id}" }) { topic ->
                TopicCard(
                    topic = topic,
                    language = language,
                    selected = topic.id == selectedTopicId,
                    onClick = { onSelectTopic(topic.id) },
                )
            }
        }
    }
}

/** Version heading with metadata badges: number, codename, API, release date, support status. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VersionHeader(
    version: AndroidVersion,
    l10n: L10n,
    language: AppLanguage,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LibDroidColors.DarkSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Android ${version.number}",
                style = MaterialTheme.typography.titleLarge,
                color = LibDroidColors.White,
                modifier = Modifier.weight(1f),
            )
            SupportPill(status = version.support, label = l10n.support(version.support))
        }
        if (version.tagline.get(language).isNotBlank()) {
            Text(
                text = version.tagline.get(language),
                style = MaterialTheme.typography.bodyMedium,
                color = LibDroidColors.LightBlue,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MetaBadge(label = "", value = version.codename)
            MetaBadge(label = l10n.api, value = version.apiLevel)
            MetaBadge(label = l10n.released, value = version.releaseDate)
        }
        if (version.supportNote.get(language).isNotBlank()) {
            Text(
                text = version.supportNote.get(language),
                style = MaterialTheme.typography.bodySmall,
                color = LibDroidColors.LightBlue.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun SupportPill(status: String, label: String) {
    val (bg, fg) = when (status) {
        "current", "supported" -> LibDroidColors.Green to LibDroidColors.Navy
        "beta" -> LibDroidColors.Chartreuse to LibDroidColors.Navy
        "security" -> LibDroidColors.LightBlue to LibDroidColors.Navy
        else -> LibDroidColors.SlateNavy to LibDroidColors.White
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) LibDroidColors.Navy else LibDroidColors.White,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) LibDroidColors.LightBlue else LibDroidColors.DarkSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
