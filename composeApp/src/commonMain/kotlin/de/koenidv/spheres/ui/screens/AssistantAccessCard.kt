package de.koenidv.spheres.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.components.Card
import de.koenidv.spheres.ui.components.CardLabel
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.SansFontFamily

/** Lets the user give their own AI assistant access to their data over MCP. */
@Composable
fun AssistantAccessCard() {
    val state by SpheresStore.state.collectAsState()
    LaunchedEffect(Unit) { SpheresStore.refreshAssistantAccess() }

    val access = state.assistantAccess
    val connected = access?.connected == true

    Card {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = "MCP Server", icon = IconName.CHAT)
            Text(
                text = "Allow AI assistants to connect to Spheres, look things up and log check-ins for you",
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 24.sp, color = Ink)
            )
            val status = when {
                !state.isUnlimited -> "Part of Spheres Unlimited"
                connected -> access?.lastUsedAt?.let { "Access is on · last used ${relativeDays(it)}" }
                    ?: "Access is on · not used yet"
                else -> null
            }
            if (status != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = status,
                    style = TextStyle(fontFamily = SansFontFamily(), fontSize = 13.sp, color = Muted)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            PixelButton(
                text = if (connected) "Show connection" else "Connect assistant",
                variant = ButtonVariant.SECONDARY,
                fullWidth = true,
                onClick = { SpheresStore.openSheet(SheetState.Assistant) }
            )
        }
    }
}
