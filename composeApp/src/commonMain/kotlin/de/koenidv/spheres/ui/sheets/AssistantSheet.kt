package de.koenidv.spheres.ui.sheets

import de.koenidv.spheres.i18n.Strings
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.ui.components.handCursor
import de.koenidv.spheres.ui.components.PixelDropdownItem
import de.koenidv.spheres.ui.components.PixelDropdown
import de.koenidv.spheres.ui.components.PixelTextButton
import de.koenidv.spheres.ui.components.SheetForm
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
internal enum class AssistantTarget(val label: String, private val actionText: Strings.() -> String, private val hintText: Strings.() -> String) {
    OPENCLAW(
        "OpenClaw",
        { copyOpenClaw },
        { openClawHint }
    ),
    CLAUDE(
        "Claude",
        { openClaude },
        { claudeHint }
    ),
    CLAUDE_CODE(
        "Claude Code",
        { copyClaudeCode },
        { claudeCodeHint }
    ),
    CODEX(
        "ChatGPT Codex",
        { copyCodex },
        { codexHint }
    );

    val action: String get() = strings.actionText()
    val hint: String get() = strings.hintText()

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

    SheetForm {
        when {
            access == null -> {
                BodyText(if (busy) strings.justASecond else strings.assistantOffline)
                if (!busy) {
                    PixelButton(text = strings.tryAgain, variant = ButtonVariant.SECONDARY, fullWidth = true, onClick = onRetry)
                }
            }

            pending != null -> {
                val replace = pending == PendingChange.REPLACE
                BodyText(
                    if (replace) {
                        strings.newKeyText
                    } else {
                        strings.disconnectText
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelButton(
                        text = if (replace) strings.getANewKey else strings.disconnect,
                        variant = if (replace) ButtonVariant.PRIMARY else ButtonVariant.DANGER,
                        size = ButtonSize.LG,
                        fullWidth = true,
                        onClick = {
                            pending = null
                            if (replace) onCreate() else onRevoke()
                        }
                    )
                    PixelTextButton(strings.cancel, onClick = { pending = null })
                }
            }

            !unlocked -> {
                BodyText(
                    if (access.connected) {
                        strings.assistantOnBreak
                    } else {
                        strings.assistantNeedsUnlimited
                    }
                )
                PixelButton(text = strings.seeUnlimited, icon = IconName.SPARKLE, size = ButtonSize.LG, fullWidth = true, onClick = onUnlock)
                if (access.connected) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PixelTextButton(strings.disconnect, color = DangerText, enabled = !busy, onClick = { pending = PendingChange.TURN_OFF })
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
                        strings.keyNotHere
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    PixelTextButton(strings.newKey, enabled = !busy, onClick = { pending = PendingChange.REPLACE })
                    PixelTextButton(strings.disconnect, color = DangerText, enabled = !busy, onClick = { pending = PendingChange.TURN_OFF })
                }
            }
        }
    }
}

@Composable
private fun Introduction(busy: Boolean, onCreate: () -> Unit) {
    PixelPanel(color = MonthlyPurple, raised = true) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            InfoRow(IconName.SEARCH, MonthlyPurple, strings.canRead, strings.canReadText)
            InfoRow(IconName.EDIT, WeeklyPink, strings.canChange, strings.canChangeText)
            InfoRow(IconName.CHAT, Amber, strings.sharesWithAi, strings.sharesWithAiText)
        }
    }
    PixelButton(
        text = if (busy) strings.connecting else strings.connectAssistant,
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
            text = if (used != null) strings.assistantLastUsed(relativeDays(used)) else strings.waitingForAssistant,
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
                text = if (setupCopied) strings.copied else target.action,
                icon = if (setupCopied) IconName.CHECK else null,
                modifier = Modifier.weight(1f),
                onClick = {
                    val command = target.setupCommand(token)
                    if (command != null) copySetup(command) else openExternalUrl(CLAUDE_CONNECTORS_URL)
                }
            )
            Box {
                PixelButton(
                    modifier = Modifier.width(56.dp).semantics { contentDescription = strings.chooseAssistant },
                    onClick = { choosing = true }
                ) {
                    PixelIcon(
                        name = IconName.CHEVRON_RIGHT,
                        size = 16.dp,
                        tint = Color.White,
                        modifier = Modifier.rotate(90f)
                    )
                }
                PixelDropdown(open = choosing, onDismiss = { choosing = false }) {
                    AssistantTarget.entries.forEach { option ->
                        PixelDropdownItem(option.label, selected = option == target) {
                            target = option
                            choosing = false
                        }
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
        CopyField(label = strings.address, value = MCP_SERVER_URL)
        CopyField(
            label = strings.secretKey,
            value = token,
            shown = "${token.take(4)}••••••••${token.takeLast(4)}",
            hint = strings.secretKeyHint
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
                .handCursor().clickable(onClickLabel = strings.copyNamed(label)) { copy(value) }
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
                text = if (copied) strings.copied else strings.copy,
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
private fun BodyText(text: String) {
    Text(
        text = text,
        style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted)
    )
}
