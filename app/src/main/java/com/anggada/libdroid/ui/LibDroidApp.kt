package com.anggada.libdroid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import com.anggada.libdroid.ui.components.LibDroidTopBar
import com.anggada.libdroid.ui.components.SyncFooter
import com.anggada.libdroid.ui.home.HomeScreen
import com.anggada.libdroid.ui.section.SectionScreen
import com.anggada.libdroid.ui.theme.LibDroidColors

/** Root composable: global chrome + Home / Older Versions / Current Version. */
@Composable
fun LibDroidApp(
    viewModel: AppViewModel,
    windowSizeClass: WindowSizeClass,
    foldingFeature: FoldingFeature?,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sectionName by viewModel.sectionName.collectAsStateWithLifecycle()
    val selectedTopicId by viewModel.selectedTopicId.collectAsStateWithLifecycle()
    val eraFilter by viewModel.eraFilter.collectAsStateWithLifecycle()

    val section = sectionOf(sectionName)
    val l10n = remember(state.language) { L10n(state.language) }
    // Compact = folded cover screen; Medium/Expanded = unfolded 4:3 main screen.
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    // Hoisted (and saveable) so scroll positions survive fold/unfold and pane changes.
    val olderListState = rememberLazyListState()
    val currentListState = rememberLazyListState()

    // Registered before the section's own handler, so the detail pane's Back wins first.
    BackHandler(enabled = section != Section.HOME) { viewModel.openSection(Section.HOME) }

    Scaffold(
        containerColor = LibDroidColors.Navy,
        contentColor = LibDroidColors.White,
        topBar = {
            LibDroidTopBar(
                l10n = l10n,
                language = state.language,
                level = state.level,
                isExpanded = isExpanded,
                showBack = section != Section.HOME,
                onBack = { viewModel.openSection(Section.HOME) },
                onLanguageChange = viewModel::setLanguage,
                onLevelChange = viewModel::setReadingLevel,
            )
        },
        bottomBar = {
            SyncFooter(
                l10n = l10n,
                lastSyncEpochMs = state.snapshot.lastSyncEpochMs,
                lastContentUpdatedWib = state.snapshot.lastContentUpdatedWib,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            if (!state.isLoaded) {
                LoadingState(l10n)
            } else {
                AnimatedContent(
                    targetState = section,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "section",
                ) { target ->
                    when (target) {
                        Section.HOME -> HomeScreen(
                            state = state,
                            l10n = l10n,
                            isExpanded = isExpanded,
                            onOpen = viewModel::openSection,
                        )
                        Section.OLDER, Section.CURRENT -> SectionScreen(
                            section = target,
                            state = state,
                            l10n = l10n,
                            selectedTopicId = selectedTopicId,
                            eraFilter = eraFilter,
                            onSelectTopic = viewModel::selectTopic,
                            onEraFilter = viewModel::setEraFilter,
                            listState = if (target == Section.CURRENT) currentListState else olderListState,
                            foldingFeature = foldingFeature,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingState(l10n: L10n) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = LibDroidColors.Green)
        Spacer(Modifier.height(12.dp))
        Text(l10n.loading, style = MaterialTheme.typography.bodyMedium, color = LibDroidColors.LightBlue)
    }
}
