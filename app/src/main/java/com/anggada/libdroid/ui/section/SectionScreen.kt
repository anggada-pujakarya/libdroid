package com.anggada.libdroid.ui.section

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import com.anggada.libdroid.ui.L10n
import com.anggada.libdroid.ui.Section
import com.anggada.libdroid.ui.UiState
import com.anggada.libdroid.ui.detail.DetailPlaceholder
import com.anggada.libdroid.ui.detail.TopicDetail
import kotlinx.coroutines.launch

/**
 * List-detail section built on Material 3 Adaptive's ListDetailPaneScaffold.
 *
 * - Folded cover screen (compact width): one pane; tapping a card navigates to a
 *   full-screen detail, Back returns to the list.
 * - Unfolded main screen (expanded width): list on the left (~42%), detail on the
 *   right (~58%). If the hinge is *separating* (half-opened "book" posture), the
 *   list is sized to end before the hinge so no content sits on the crease.
 *
 * The selected topic lives in the ViewModel (SavedStateHandle), so fold/unfold
 * never loses it; the navigator is re-synced from that state.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun SectionScreen(
    section: Section,
    state: UiState,
    l10n: L10n,
    selectedTopicId: String?,
    eraFilter: String?,
    onSelectTopic: (String?) -> Unit,
    onEraFilter: (String?) -> Unit,
    listState: LazyListState,
    foldingFeature: FoldingFeature?,
    modifier: Modifier = Modifier,
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()
    val singlePane = navigator.scaffoldDirective.maxHorizontalPartitions == 1

    // Keep the scaffold in step with the saved selection (after fold/unfold or process restore).
    LaunchedEffect(selectedTopicId, singlePane) {
        if (selectedTopicId != null &&
            navigator.currentDestination?.pane != ListDetailPaneScaffoldRole.Detail
        ) {
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, selectedTopicId)
        }
    }

    val closeDetail: () -> Unit = {
        onSelectTopic(null)
        scope.launch { navigator.navigateBack() }
    }

    // Single pane: system Back closes the detail first. Two panes: Back falls through to Home.
    BackHandler(enabled = singlePane && selectedTopicId != null) { closeDetail() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val hinge = foldingFeature
        val separatingVerticalHinge = hinge != null &&
            hinge.isSeparating &&
            hinge.orientation == FoldingFeature.Orientation.VERTICAL
        val preferredListWidth: Dp = if (separatingVerticalHinge && hinge != null) {
            with(density) { hinge.bounds.left.toDp() } - 12.dp
        } else {
            maxWidth * 0.42f
        }
        val listPaneWidth: Dp = preferredListWidth.coerceAtLeast(300.dp)

        ListDetailPaneScaffold(
            directive = navigator.scaffoldDirective,
            value = navigator.scaffoldValue,
            listPane = {
                AnimatedPane(modifier = Modifier.preferredWidth(listPaneWidth)) {
                    if (section == Section.CURRENT) {
                        CurrentVersionList(
                            state = state,
                            l10n = l10n,
                            selectedTopicId = selectedTopicId,
                            onSelectTopic = { id -> onSelectTopic(id) },
                            listState = listState,
                        )
                    } else {
                        OlderVersionsList(
                            state = state,
                            l10n = l10n,
                            eraFilter = eraFilter,
                            onEraFilter = onEraFilter,
                            selectedTopicId = selectedTopicId,
                            onSelectTopic = { id -> onSelectTopic(id) },
                            listState = listState,
                        )
                    }
                }
            },
            detailPane = {
                AnimatedPane {
                    val topic = state.snapshot.topics.firstOrNull { it.id == selectedTopicId }
                    if (topic == null) {
                        DetailPlaceholder(l10n = l10n)
                    } else {
                        TopicDetail(
                            topic = topic,
                            version = state.snapshot.versions.firstOrNull { it.id == topic.versionId },
                            language = state.language,
                            level = state.level,
                            l10n = l10n,
                            showBack = singlePane,
                            onBack = closeDetail,
                        )
                    }
                }
            },
        )
    }
}
