package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.domain.EntryKind
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxWithConstraints
import de.koenidv.spheres.data.AppState
import de.koenidv.spheres.domain.Customization
import de.koenidv.spheres.ui.components.PanelClipShape
import de.koenidv.spheres.ui.components.pixelClickable
import de.koenidv.spheres.ui.components.iconNamed
import de.koenidv.spheres.ui.components.Universe
import de.koenidv.spheres.ui.theme.strongOnTint
import de.koenidv.spheres.ui.theme.QuarterlyBlue
import de.koenidv.spheres.ui.theme.HalfYearlyGreen
import de.koenidv.spheres.ui.theme.Coral
import de.koenidv.spheres.ui.theme.Amber
import de.koenidv.spheres.ui.components.DeleteDialog
import de.koenidv.spheres.ui.components.withPrice
import de.koenidv.spheres.ui.components.PixelAlert
import de.koenidv.spheres.ui.components.PixelSwitch
import de.koenidv.spheres.ui.components.DeleteButton
import de.koenidv.spheres.ui.components.PixelDropdownItem
import de.koenidv.spheres.ui.components.PixelDropdown
import de.koenidv.spheres.ui.components.PixelTextButton
import de.koenidv.spheres.ui.components.BackHeader
import de.koenidv.spheres.ui.components.RowChevron
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.components.StatusBarFade
import de.koenidv.spheres.ui.components.pixelFill
import de.koenidv.spheres.domain.systemTimeZone
import androidx.compose.foundation.background
import de.koenidv.spheres.ui.components.LocalBottomChromeInset
import de.koenidv.spheres.ShortcutHelp
import de.koenidv.spheres.platform.isWebPlatform
import de.koenidv.spheres.ui.components.LocalWindowClass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.PaywallReason
import de.koenidv.spheres.data.SheetState
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.FREE_CONNECTIONS_LIMIT
import de.koenidv.spheres.domain.FREE_SPHERES_LIMIT
import de.koenidv.spheres.domain.INTERVALS
import de.koenidv.spheres.domain.UNTRACKED_COLOR
import de.koenidv.spheres.platform.currentTimeMillis
import de.koenidv.spheres.platform.PlatformNotifications
import de.koenidv.spheres.platform.PlatformPhoneIntegration
import de.koenidv.spheres.platform.shareJsonFile
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.components.Card
import de.koenidv.spheres.ui.components.CardLabel
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PixelIconButton
import de.koenidv.spheres.ui.components.PixelAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PixelPanel
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.components.ScreenHeader
import de.koenidv.spheres.ui.components.SpherePill
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.MonthlyPurple
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.WeeklyPink
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.tintColor
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.toLocalDateTime

/** How much of the free limit is used, with a pixel for each one. */
@Composable
private fun UsageBar(label: String, count: Int, limit: Int, color: Color) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Color.White.copy(alpha = 0.75f)))
            Text("$count of $limit", style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (count >= limit) color else Color.White))
        }
        Row(modifier = Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (i in 0 until limit) Box(Modifier.weight(1f).fillMaxHeight().background(if (i < count) color else Color.White.copy(alpha = 0.16f)))
        }
    }
}

/** Where the stars are, from 0 to 1 across the sky. */
private val Stars = listOf(
    0.93f to 0.05f, 0.70f to 0.04f, 0.86f to 0.10f, 0.97f to 0.17f, 0.42f to 0.03f, 0.78f to 0.09f, 0.985f to 0.36f, 0.02f to 0.33f, 0.98f to 0.60f,
    0.025f to 0.66f, 0.10f to 0.92f, 0.22f to 0.96f, 0.80f to 0.89f, 0.93f to 0.95f, 0.70f to 0.97f, 0.03f to 0.84f
)
private val StarColors = listOf(Color.White, WeeklyPink, Color.White, MonthlyPurple, QuarterlyBlue, Color.White, HalfYearlyGreen, Amber)
private val Night = Color(0xFF17122B)
private val UntrackedGrey = Color(0xFF8A8A8A)

/** What Unlimited is about, under a sky full of stars. */
@Composable
private fun UnlimitedPanel(state: AppState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pixelFill(PanelClipShape, Night)
            .drawBehind {
                Stars.forEachIndexed { i, (x, y) ->
                    val star = (if (i % 3 == 0) 4.dp else 2.dp).toPx()
                    drawRect(StarColors[i % StarColors.size].copy(alpha = 0.8f), Offset(x * (size.width - star * 3), y * size.height), Size(star, star))
                }
            }
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelIcon(name = IconName.SPARKLE, size = 24.dp, tint = Amber)
                Text("Spheres Unlimited", style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 22.sp, lineHeight = 28.sp, color = Color.White))
            }
            Text(
                text = "Room for everyone who matters, and an app that's all yours. Pay once, keep it forever.",
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Color.White.copy(alpha = 0.8f))
            )
        }
        UsageBar("People", state.people.size, FREE_CONNECTIONS_LIMIT, WeeklyPink)
        UsageBar("Spheres", state.spheres.size, FREE_SPHERES_LIMIT, QuarterlyBlue)
        Column {
            PixelButton(
                text = if (state.isPurchasing) "Processing…" else withPrice(if (isWebPlatform) "Get Unlimited" else "Unlock forever", state.unlimitedPrice),
                variant = ButtonVariant.SECONDARY,
                size = ButtonSize.LG,
                fullWidth = true,
                enabled = !state.isPurchasing,
                onClick = { SpheresStore.openSheet(SheetState.Paywall(reason = PaywallReason.Settings)) }
            )
            PixelTextButton(
                if (isWebPlatform) "I already have it" else "Restore purchase",
                modifier = Modifier.fillMaxWidth(),
                color = Color.White.copy(alpha = 0.75f),
                enabled = !state.isPurchasing,
                onClick = { SpheresStore.restorePurchases() }
            )
        }
    }
}

/** Leads to [CustomizeScreen], with a look at what's in there. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomizeCard(custom: Customization, unlocked: Boolean, onOpen: () -> Unit) {
    Card(color = MonthlyPurple, onClick = onOpen) {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = "Make it yours", icon = IconName.SLIDERS, color = MonthlyPurple, right = { RowChevron() })
            Text(
                text = "What's on a person's page, your rhythms, and the ways you're in touch." + if (unlocked) "" else " Comes with Unlimited.",
                style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Ink.copy(alpha = 0.7f))
            )
            val looks = custom.blocks.filter { it.kind != null }.map { it.icon to it.color } + custom.interactionTypes.map { it.icon to it.color }
            FlowRow(
                modifier = Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxLines = 1
            ) {
                for ((icon, color) in looks) LookIcon(iconNamed(icon), parseHexColor(color), size = 36.dp)
            }
        }
    }
}

/** A big number with what it counts. */
@Composable
private fun Stat(count: Int, one: String, many: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.pixelClickable(PxClipShape, tintColor(color, 18), onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$count", style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, color = strongOnTint(color)))
        Text(if (count == 1) one else many, maxLines = 1, style = TextStyle(fontFamily = SansFontFamily(), fontSize = 13.sp, lineHeight = 18.sp, color = Ink.copy(alpha = 0.7f)))
    }
}

/** Rows that belong together. */
@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card {
        Column(modifier = Modifier.fillMaxWidth()) {
            CardLabel(title = title)
            content()
        }
    }
}

@Composable
private fun SettingRow(
    icon: IconName,
    color: Color,
    title: String,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {},
    onClick: () -> Unit
) = LookRow(icon, color, title, subtitle, fill = tintColor(color, 22), trailing = trailing, onClick = onClick)

@Composable
fun SettingsScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by SpheresStore.state.collectAsState()
    val user = state.user
    val scope = rememberCoroutineScope()
    var deleteConfirm by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    var notificationsGranted by remember {
        mutableStateOf(PlatformNotifications.isGranted())
    }
    val notificationsSupported = remember {
        PlatformNotifications.isSupported()
    }
    val phoneSupported = remember {
        PlatformPhoneIntegration.isSupported()
    }

    var phoneDisclosure by remember { mutableStateOf(false) }
    if (phoneDisclosure) {
        PhoneIntegrationDisclosureDialog(
            onCancel = { phoneDisclosure = false },
            onAccept = {
                phoneDisclosure = false
                scope.launch {
                    val granted = PlatformPhoneIntegration.requestPermission()
                    if (granted) {
                        SpheresStore.setPhoneIntegrationEnabled(true)
                    } else {
                        SpheresStore.showToast("No problem, calls won't be counted")
                    }
                }
            }
        )
    }

    if (deleteConfirm) {
        DeleteDialog(
            title = "Delete account?",
            text = "Your account and all your people, notes and photos will be gone for good. This can't be undone.",
            confirmLabel = "Delete everything",
            onCancel = { deleteConfirm = false },
            onConfirm = {
                deleteConfirm = false
                deleting = true
                scope.launch {
                    try {
                        SpheresStore.deleteAccount()
                    } catch (e: Exception) {
                        val msg = e.message
                        if (msg == null || !msg.contains("cancel", ignoreCase = true)) {
                            deleteError = msg ?: "Could not delete account"
                        }
                    } finally {
                        deleting = false
                    }
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        val pageScroll = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(pageScroll)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = LocalBottomChromeInset.current)
        ) {
            // The bar on the side leads here on bigger screens
            if (LocalWindowClass.current.isCompact) BackHeader("Settings", onBack = { onNavigate("..") })
            else ScreenHeader(title = "Settings")

            val shownPeople = remember(state.people, state.entries) {
                val lastSeen = state.entries.groupBy { it.personId }.mapValues { (_, entries) -> entries.maxOf { it.at } }
                state.people.sortedByDescending { lastSeen[it.id] ?: 0L }
            }
            Universe(
                name = user?.name ?: "You",
                avatar = state.profile.avatar,
                people = shownPeople,
                onOpen = { onNavigate("/people/${it.id}") },
                onEditSelf = { SpheresStore.openSheet(SheetState.MyFace) }
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(user?.name ?: "You", textAlign = TextAlign.Center, style = TextStyle(fontFamily = PixelFontFamily(), fontSize = 26.sp, lineHeight = 32.sp, color = Ink))
                if (!user?.email.isNullOrBlank()) Text(user?.email.orEmpty(), style = TextStyle(fontFamily = SansFontFamily(), fontSize = 14.sp, lineHeight = 20.sp, color = Muted))
                if (state.paywallEnabled && state.isUnlimited) Row(
                    modifier = Modifier.padding(top = 10.dp).pixelFill(PxClipShape, Night).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelIcon(name = IconName.SPARKLE, size = 16.dp, tint = Amber)
                    Text("Unlimited, forever", style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White))
                }
            }

            val yours: @Composable ColumnScope.() -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat(state.people.size, "person", "people", WeeklyPink, Modifier.weight(1f)) { onNavigate("/") }
                    Stat(state.spheres.size, "sphere", "spheres", MonthlyPurple, Modifier.weight(1f)) { onNavigate("/spheres") }
                    Stat(state.entries.count { it.kind != EntryKind.NOTE }, "interaction", "interactions", QuarterlyBlue, Modifier.weight(1f)) { onNavigate("/history") }
                }
                if (state.paywallEnabled && !state.isUnlimited) UnlimitedPanel(state)
                CustomizeCard(state.customization, unlocked = state.isUnlimited, onOpen = { onNavigate("/settings/customize") })
            }

            fun toggleReminders() {
                if (notificationsGranted) {
                    SpheresStore.showToast("You can turn these off in your phone's settings.")
                    return
                }
                scope.launch {
                    val granted = PlatformNotifications.requestPermission()
                    notificationsGranted = granted
                    if (granted) {
                        haptic(Haptic.TOGGLE_ON)
                        SpheresStore.syncReminders()
                    }
                    SpheresStore.showToast(if (granted) "Reminders are on!" else "No problem, no reminders then")
                }
            }
            fun toggleCalls() {
                if (!state.phoneIntegrationEnabled) {
                    phoneDisclosure = true
                    return
                }
                haptic(Haptic.TOGGLE_OFF)
                SpheresStore.setPhoneIntegrationEnabled(false)
            }

            val app: @Composable ColumnScope.() -> Unit = {
                SettingsGroup("Staying in touch") {
                    if (notificationsSupported) SettingRow(
                        icon = IconName.BELL,
                        color = Amber,
                        title = "Reminders",
                        subtitle = "Around 9 in the morning, for people and birthdays",
                        trailing = { PixelSwitch(on = notificationsGranted, label = "Reminders", onChange = { toggleReminders() }) },
                        onClick = { toggleReminders() }
                    )
                    if (phoneSupported) SettingRow(
                        icon = IconName.PHONE,
                        color = QuarterlyBlue,
                        title = "Phone calls",
                        subtitle = "Count long calls with people linked to a contact",
                        trailing = { PixelSwitch(on = state.phoneIntegrationEnabled, label = "Phone calls", onChange = { toggleCalls() }) },
                        onClick = { toggleCalls() }
                    )
                    AssistantRow()
                }
                SettingsGroup("Your account") {
                    SettingRow(IconName.DOWNLOAD, HalfYearlyGreen, "Download my data", "Everything in one file") {
                        val date = Instant.fromEpochMilliseconds(currentTimeMillis()).toLocalDateTime(systemTimeZone()).date
                        shareJsonFile("spheres-$date.json", SpheresStore.exportData())
                    }
                    if (isWebPlatform) SettingRow(IconName.STAR, WeeklyPink, "Keyboard shortcuts", "Get around faster") { ShortcutHelp.open.value = true }
                    SettingRow(IconName.LOGOUT, UntrackedGrey, "Sign out") { SpheresStore.signOut() }
                    // Can't be undone, so this one asks first
                    SettingRow(IconName.TRASH, Coral, if (deleting) "Deleting account…" else "Delete account", deleteError) {
                        if (!deleting) {
                            deleteError = null
                            deleteConfirm = true
                        }
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                if (maxWidth >= 728.dp) Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp), content = yours)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp), content = app)
                } else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    yours()
                    app()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                PixelIcon(name = IconName.RADAR, size = 16.dp, tint = Muted)
                Text("Spheres by Florian", style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 14.sp, color = Muted))
            }
        }
        StatusBarFade(scrolled = { pageScroll.value })
    }
}

@Composable
private fun PhoneIntegrationDisclosureDialog(onCancel: () -> Unit, onAccept: () -> Unit) {
    PixelAlert("Count your calls?", onDismiss = onCancel) {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (
                text in listOf(
                    "When you talk to someone for a while, Spheres can add an interaction for you. It needs notification access for that. " +
                        "Android will open those settings next, and you turn on Spheres there.",
                    "What Spheres reads: only the notification your phone, WhatsApp, " +
                        "Telegram or other calling apps show during a call. From it, Spheres uses the caller's " +
                        "name or number, plus when the call started and how long it lasted.",
                    "What Spheres never does: read your other notifications or messages, " +
                        "listen to calls, or look at your call history. Call details stay on your device and are " +
                        "only used to add an interaction for someone you already have in Spheres.",
                    "Only calls over 10 minutes count. You can turn this off here, or any " +
                        "time in Android's notification access settings.",
                )
            ) {
                Text(text = text, style = TextStyle(fontFamily = SansFontFamily(), fontSize = 15.sp, lineHeight = 22.sp, color = Muted))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        PixelButton(text = "Continue", size = ButtonSize.LG, fullWidth = true, onClick = onAccept)
        PixelTextButton("Not now", modifier = Modifier.fillMaxWidth(), onClick = onCancel)
    }
}
