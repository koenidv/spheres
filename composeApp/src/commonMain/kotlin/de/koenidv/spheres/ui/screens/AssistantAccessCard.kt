package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.ui.theme.tintColor
import de.koenidv.spheres.ui.theme.MonthlyPurple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.ui.components.IconName

/** Lets the user give their own AI assistant access to their data over MCP. */
@Composable
internal fun AssistantRow() {
    val state by SpheresStore.state.collectAsState()
    LaunchedEffect(Unit) { SpheresStore.refreshAssistantAccess() }
    val access = state.assistantAccess
    LookRow(
        icon = IconName.CHAT,
        color = MonthlyPurple,
        title = "AI assistant",
        subtitle = when {
            !state.isUnlimited -> "It can look things up and log for you. Comes with Unlimited."
            access?.connected == true -> access.lastUsedAt?.let { "Connected · last used ${relativeDays(it)}" } ?: "Connected · waiting for its first visit"
            else -> "Let it look things up and log interactions for you"
        },
        fill = tintColor(MonthlyPurple, 22)
    ) { SpheresStore.openSheet(SheetState.Assistant) }
}
