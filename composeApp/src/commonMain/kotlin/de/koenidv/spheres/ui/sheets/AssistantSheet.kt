package de.koenidv.spheres.ui.sheets

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.heightIn
import de.koenidv.spheres.ui.components.pixelFill
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.AssistantAccess
import de.koenidv.spheres.data.MCP_SERVER_URL
import de.koenidv.spheres.data.PaywallReason
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.relativeDays
import de.koenidv.spheres.platform.openExternalUrl
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.components.Field
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelPanel
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.parseHexColor
import kotlinx.coroutines.delay

private val ConnectedGreen = parseHexColor("#3fbf9f")

/** The assistants the app can walk the user through. The ChatGPT app is missing because it only accepts OAuth. */
internal enum class AssistantTarget(val label: String, val action: String, val hint: String) {
    OPENCLAW(
        "OpenClaw",
        "Copy OpenClaw setup",
        "Paste it into the terminal where OpenClaw runs, then restart its gateway."
    ),
    CLAUDE(
        "Claude",
        "Open Claude connectors",
        "Add a custom connector there with the server address below. As sign-in method, pick API key, " +
            "sent as Authorization: Bearer, and paste the access token."
    ),
    CLAUDE_CODE(
        "Claude Code",
        "Copy Claude Code setup",
        "Paste it into a terminal, then start a new Claude Code session."
    ),
    CODEX(
        "ChatGPT Codex",
        "Copy Codex setup",
        "Paste it into a terminal, then start a new Codex session. The ChatGPT app can't connect to Spheres yet."
    );

    /** Terminal command that sets this assistant up, or null when it's done in its own settings. Safe to run again. */
    fun setupCommand(token: String): String? = when (this) {
        OPENCLAW -> {
            val config = """{"url":"$MCP_SERVER_URL","transport":"streamable-http",""" +
                """"headers":{"Authorization":"Bearer ${'$'}{SPHERES_MCP_TOKEN}"}}"""
            // The leading newline protects a last line that doesn't end in one; the latest value wins
            "printf '\\nSPHERES_MCP_TOKEN=$token\\n' >> ~/.openclaw/.env && openclaw mcp set spheres '$config'"
        }
        CLAUDE -> null
        CLAUDE_CODE ->
            "claude mcp remove --scope user spheres >/dev/null 2>&1; " +
                "claude mcp add --scope user --transport http spheres $MCP_SERVER_URL " +
                "--header 'Authorization: Bearer $token'"
        CODEX ->
            "codex mcp remove spheres >/dev/null 2>&1; " +
                "printf '\\n[mcp_servers.spheres]\\nurl = \"$MCP_SERVER_URL\"\\n" +
                "http_headers = { Authorization = \"Bearer $token\" }\\n' >> ~/.codex/config.toml"
    }
}

private const val CLAUDE_CONNECTORS_URL = "https://claude.ai/customize/connectors"

@Composable
fun AssistantSheet() {
    val state by SpheresStore.state.collectAsState()
    LaunchedEffect(Unit) { SpheresStore.refreshAssistantAccess() }

    AssistantSheetContent(
        access = state.assistantAccess,
        token = state.assistantToken,
        busy = state.assistantBusy,
        unlocked = state.isUnlimited,
        onRetry = { SpheresStore.refreshAssistantAccess() },
        onCreate = { SpheresStore.createAssistantToken() },
        onRevoke = { SpheresStore.revokeAssistantToken() },
        onUnlock = {
            SpheresStore.openSheet(SheetState.Paywall(PaywallReason.Assistant, returnTo = SheetState.Assistant))
        },
    )
}

private enum class PendingChange { REPLACE, TURN_OFF }

@Composable
fun AssistantSheetContent(
    access: AssistantAccess?,
    token: String?,
    busy: Boolean,
    unlocked: Boolean,
    onRetry: () -> Unit,
    onCreate: () -> Unit,
    onRevoke: () -> Unit,
    onUnlock: () -> Unit,
) {
    var pending by remember { mutableStateOf<PendingChange?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when {
            access == null -> {
                BodyText(if (busy) "Checking the connection…" else "Couldn't check the connection.")
                if (!busy) {
                    PixelButton(text = "Try again", variant = ButtonVariant.SECONDARY, fullWidth = true, onClick = onRetry)
                }
            }

            pending != null -> {
                val replace = pending == PendingChange.REPLACE
                BodyText(
                    if (replace) {
                        "Your assistant is disconnected until you set it up again with the new token."
                    } else {
                        "Your assistant is disconnected right away. Everything it added stays."
                    }
                )
                PixelButton(
                    text = if (replace) "Create new token" else "Turn off access",
                    variant = if (replace) ButtonVariant.PRIMARY else ButtonVariant.DANGER,
                    fullWidth = true,
                    onClick = {
                        pending = null
                        if (replace) onCreate() else onRevoke()
                    }
                )
                PixelButton(
                    text = "Cancel",
                    variant = ButtonVariant.SECONDARY,
                    fullWidth = true,
                    onClick = { pending = null }
                )
            }

            !unlocked -> {
                BodyText(
                    if (access.connected) {
                        "Your assistant is paused. Connecting one is part of Spheres Unlimited."
                    } else {
                        "Connecting an assistant is part of Spheres Unlimited."
                    }
                )
                PixelButton(text = "See Spheres Unlimited", icon = IconName.SPARKLE, fullWidth = true, onClick = onUnlock)
                if (access.connected) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextAction("Turn off access", DangerText, enabled = !busy) { pending = PendingChange.TURN_OFF }
                    }
                }
            }

            !access.connected -> Introduction(busy = busy, onCreate = onCreate)

            else -> {
                StatusLine(access)
                if (token != null) {
                    ConnectionDetails(token)
                } else {
                    BodyText(
                        "The access token isn't saved on this device. To see it here, create a new one. " +
                            "That replaces the current token."
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextAction("New token", Ink, enabled = !busy) { pending = PendingChange.REPLACE }
                    TextAction("Turn off access", DangerText, enabled = !busy) { pending = PendingChange.TURN_OFF }
                }
            }
        }
    }
}

@Composable
private fun Introduction(busy: Boolean, onCreate: () -> Unit) {
    PixelPanel(color = MonthlyPurple, raised = true) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            InfoRow(IconName.SEARCH, MonthlyPurple, "Reads everything", "People, notes, birthdays, places and history")
            InfoRow(IconName.EDIT, WeeklyPink, "Adds and changes", "Logs check-ins and edits people, spheres and events")
            InfoRow(IconName.CHAT, Amber, "Shares with its AI provider", "Whatever your assistant reads is sent to the AI it uses")
        }
    }
    PixelButton(
        text = if (busy) "Connecting…" else "Connect assistant",
        size = ButtonSize.LG,
        fullWidth = true,
        enabled = !busy,
        onClick = onCreate
    )
}

@Composable
private fun InfoRow(icon: IconName, tint: Color, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(36.dp).pixelFill(PxClipShape, Color.White),
            contentAlignment = Alignment.Center
        ) {
            PixelIcon(name = icon, size = 18.dp, tint = tint)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp, color = Ink)
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Ink.copy(alpha = 0.72f)
                )
            )
        }
    }
}

@Composable
private fun StatusLine(access: AssistantAccess) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val used = access.lastUsedAt
        Box(modifier = Modifier.size(8.dp).background(if (used != null) ConnectedGreen else Amber))
        Text(
            text = if (used != null) "Connected · last used ${relativeDays(used)}" else "Waiting for your assistant",
            style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Ink)
        )
    }
}

@Composable
private fun ConnectionDetails(token: String) {
    var target by remember { mutableStateOf(AssistantTarget.OPENCLAW) }
    var choosing by remember { mutableStateOf(false) }
    val (setupCopied, copySetup) = rememberCopy()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelButton(
                text = if (setupCopied) "Copied" else target.action,
                icon = if (setupCopied) IconName.CHECK else null,
                modifier = Modifier.weight(1f),
                onClick = {
                    val command = target.setupCommand(token)
                    if (command != null) copySetup(command) else openExternalUrl(CLAUDE_CONNECTORS_URL)
                }
            )
            Box {
                PixelButton(
                    modifier = Modifier.width(56.dp).semantics { contentDescription = "Choose another assistant" },
                    onClick = { choosing = true }
                ) {
                    PixelIcon(
                        name = IconName.CHEVRON_RIGHT,
                        size = 16.dp,
                        tint = Color.White,
                        modifier = Modifier.rotate(90f)
                    )
                }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    AssistantTarget.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, color = Ink)
                                )
                            },
                            trailingIcon = if (option == target) {
                                { PixelIcon(name = IconName.CHECK, size = 16.dp, tint = Ink) }
                            } else null,
                            onClick = {
                                target = option
                                choosing = false
                            }
                        )
                    }
                }
            }
        }
        Text(
            text = target.hint,
            style = TextStyle(fontFamily = SansFontFamily(), fontSize = 13.sp, lineHeight = 18.sp, color = Muted)
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CopyField(label = "Server address", value = MCP_SERVER_URL)
        CopyField(
            label = "Access token",
            value = token,
            shown = "${token.take(4)}••••••••${token.takeLast(4)}",
            hint = "Works like a password. Only share it with your assistant."
        )
    }
}

@Composable
private fun CopyField(label: String, value: String, shown: String = value, hint: String? = null) {
    val (copied, copy) = rememberCopy()
    Field(label = label, hint = hint) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(PxClipShape)
                .background(FieldBg)
                .clickable(onClickLabel = "Copy ${label.lowercase()}") { copy(value) }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = shown,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, color = Ink),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (copied) "Copied" else "Copy",
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = if (copied) ConnectedGreen else Muted
                )
            )
        }
    }
}

/** Whether something was just copied, and a function that copies and flips that for a moment. */
@Composable
private fun rememberCopy(): Pair<Boolean, (String) -> Unit> {
    // The replacement, LocalClipboard, has no way to build a text entry from common code
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copies by remember { mutableStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copies) {
        if (copies > 0) {
            copied = true
            delay(2000)
            copied = false
        }
    }
    return Pair(copied) { text ->
        clipboard.setText(AnnotatedString(text))
        copies++
    }
}

@Composable
private fun TextAction(text: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(PxClipShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = color.copy(alpha = if (enabled) 0.85f else 0.4f)
            )
        )
    }
}

@Composable
private fun BodyText(text: String) {
    Text(
        text = text,
        style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted)
    )
}
