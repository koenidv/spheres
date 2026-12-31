package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.domain.allInteractionTypes
import de.koenidv.spheres.domain.OTHER_TYPE
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.ListGap
import de.koenidv.spheres.ui.components.SectionTitle
import de.koenidv.spheres.ui.components.bleed
import de.koenidv.spheres.ui.components.BackHeader
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.koenidv.spheres.data.LogMode
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.Entry
import de.koenidv.spheres.domain.EntryKind
import de.koenidv.spheres.domain.EntryOrigin
import de.koenidv.spheres.domain.historySection
import de.koenidv.spheres.domain.origin
import de.koenidv.spheres.domain.type
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.EmptyState
import de.koenidv.spheres.ui.components.EntryRow
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.StatusBarFade
import de.koenidv.spheres.ui.components.rememberLiveNow

/** What to show. [key] is what survives rotating the screen. */
private class HistoryFilter(val key: String, val label: String, val matches: (Entry) -> Boolean)

private const val ALL_FILTER = "ALL"

private fun trailingFilters() = listOf(
    HistoryFilter("NOTE", strings.notes) { it.kind.isNote },
    HistoryFilter("DETECTED", strings.detected) { it.origin == EntryOrigin.CALL_DETECTION },
    HistoryFilter("ASSISTANT", strings.byAssistant) { it.origin == EntryOrigin.ASSISTANT },
)

/** Everything that was logged, with everyone, newest first. */
@Composable
fun HistoryScreen(onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by SpheresStore.state.collectAsState()
    var picked by rememberSaveable { mutableStateOf(ALL_FILTER) }
    val now = rememberLiveNow()

    val people = remember(state.people) { state.people.associateBy { it.id } }
    val all = remember(state.entries, people) {
        state.entries.filter { it.personId in people }.sortedByDescending { it.at }
    }
    // Only offers what there is something of
    val types = allInteractionTypes
    val filters = remember(all, types, strings) {
        // "Other" says nothing on its own
        val own = types.filter { it != OTHER_TYPE }.map { t ->
            val several = when {
                t.id == EntryKind.CALL.value && t.label == strings.call -> strings.calls
                t.id == EntryKind.MESSAGE.value && t.label == strings.chat -> strings.chats
                else -> t.label
            }
            HistoryFilter("type:${t.id}", several) { it.type?.id == t.id }
        }
        listOf(HistoryFilter(ALL_FILTER, strings.all) { true }) + (own + trailingFilters()).filter { f -> all.any(f.matches) }
    }
    val filter = filters.firstOrNull { it.key == picked } ?: filters.first()
    val sections = remember(all, filter, now) { all.filter(filter.matches).groupBy { historySection(it.at, now) } }

    val list = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize().background(Color.White)) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + LocalBottomChromeInset.current + 16.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            item(key = "title") {
                // The list has margins of its own
                BackHeader(strings.interactions, onBack = { onNavigate("..") }, modifier = Modifier.bleed(16.dp))
            }
            if (all.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = IconName.CLOCK,
                        title = strings.nothingYet,
                        text = strings.historyHint,
                        action = {
                            PixelButton(
                                text = strings.logInteraction,
                                icon = IconName.CHAT,
                                onClick = { SpheresStore.openSheet(SheetState.PickPerson(LogMode.INTERACTION)) }
                            )
                        }
                    )
                }
            } else {
                item(key = "filters") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filters.forEach { f -> Chip(label = f.label, selected = f == filter, onClick = { picked = f.key }) }
                    }
                }
            }
            sections.forEach { (title, entries) ->
                item(key = "section $title") {
                    SectionTitle(title)
                }
                items(entries, key = { it.id }) { entry ->
                    EntryRow(entry, people[entry.personId]) { onNavigate("/people/${entry.personId}") }
                }
            }
        }
        StatusBarFade(scrolled = { if (list.firstVisibleItemIndex > 0) Int.MAX_VALUE else list.firstVisibleItemScrollOffset })
    }
}
