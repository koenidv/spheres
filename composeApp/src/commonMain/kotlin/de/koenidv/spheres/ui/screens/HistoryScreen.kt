package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.ui.components.FitText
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.LogMode
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.Entry
import de.koenidv.spheres.domain.EntryKind
import de.koenidv.spheres.domain.EntryOrigin
import de.koenidv.spheres.domain.historySection
import de.koenidv.spheres.domain.origin
import de.koenidv.spheres.ui.components.Chip
import de.koenidv.spheres.ui.components.EmptyState
import de.koenidv.spheres.ui.components.EntryRow
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.StatusBarFade
import de.koenidv.spheres.ui.components.rememberLiveNow
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.PixelFontFamily

private enum class HistoryFilter(val label: String, val matches: (Entry) -> Boolean) {
    ALL("All", { true }),
    MEET("Met up", { it.kind == EntryKind.MEET }),
    CALL("Calls", { it.kind == EntryKind.CALL }),
    MESSAGE("Chats", { it.kind == EntryKind.MESSAGE }),
    NOTE("Notes", { it.kind.isNote }),
    DETECTED("Detected", { it.origin == EntryOrigin.CALL_DETECTION }),
    ASSISTANT("By assistant", { it.origin == EntryOrigin.ASSISTANT }),
}

/** Everything that was logged, with everyone, newest first. */
@Composable
fun HistoryScreen(onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by SpheresStore.state.collectAsState()
    var picked by rememberSaveable { mutableStateOf(HistoryFilter.ALL.name) }
    val now = rememberLiveNow()

    val people = remember(state.people) { state.people.associateBy { it.id } }
    val all = remember(state.entries, people) {
        state.entries.filter { it.personId in people }.sortedByDescending { it.at }
    }
    // Only offers what there is something of
    val filters = remember(all) { HistoryFilter.entries.filter { f -> f == HistoryFilter.ALL || all.any(f.matches) } }
    val filter = filters.firstOrNull { it.name == picked } ?: HistoryFilter.ALL
    val sections = remember(all, filter, now) { all.filter(filter.matches).groupBy { historySection(it.at, now) } }

    val list = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize().background(Color.White)) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp,
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + LocalBottomChromeInset.current + 16.dp,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIconButton(icon = IconName.BACK, onClick = { onNavigate("..") }, size = 40.dp)
                    FitText(
                        text = "Interactions",
                        style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 28.sp, lineHeight = 34.sp, color = Ink)
                    )
                }
            }
            if (all.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = IconName.CLOCK,
                        title = "Nothing here yet",
                        text = "Everything you log shows up here.",
                        action = {
                            PixelButton(
                                text = "Log interaction",
                                icon = IconName.CHAT,
                                onClick = { SpheresStore.openSheet(SheetState.PickPerson(LogMode.INTERACTION)) }
                            )
                        }
                    )
                }
            } else {
                item(key = "filters") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filters.forEach { f -> Chip(label = f.label, selected = f == filter, onClick = { picked = f.name }) }
                    }
                }
            }
            sections.forEach { (title, entries) ->
                item(key = "section $title") {
                    Text(
                        text = title,
                        style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 20.sp, lineHeight = 26.sp, color = Ink),
                        modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
                    )
                }
                items(entries, key = { it.id }) { entry ->
                    EntryRow(entry, people[entry.personId]) { onNavigate("/people/${entry.personId}") }
                }
            }
        }
        StatusBarFade(scrolled = { if (list.firstVisibleItemIndex > 0) Int.MAX_VALUE else list.firstVisibleItemScrollOffset })
    }
}
