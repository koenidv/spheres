package de.koenidv.spheres.ui.sheets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.computeSchedule
import de.koenidv.spheres.domain.firstName
import de.koenidv.spheres.domain.formatDay
import de.koenidv.spheres.domain.intervalInfo
import de.koenidv.spheres.platform.Haptic
import de.koenidv.spheres.platform.PlatformNotifications
import de.koenidv.spheres.platform.haptic
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.IconName
import de.koenidv.spheres.ui.components.PanelClipShape
import de.koenidv.spheres.ui.components.PersonAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.PixelIcon
import de.koenidv.spheres.ui.components.PxClipShape
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.labelColors
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.tintColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Asks for reminders before the system does, with the notification that would come next. The system's own question only
 * comes after a yes, as it can't be repeated.
 */
@Composable
fun RemindersSheet() {
    val state = remember { SpheresStore.state.value }
    val newest = remember { state.people.maxByOrNull { it.createdAt } } ?: return
    val next = remember { computeSchedule(state.people, state.entries).firstOrNull() }
    // Birthdays only have the person in their id
    val person = remember {
        val id = next?.personId ?: next?.id?.split(":")?.getOrNull(1)
        state.people.firstOrNull { it.id == id } ?: newest
    }
    val accent = parseHexColor(intervalInfo(person.intervalDays).color)
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    val textRoom = 90.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Scene(accent, height = 200.dp + textRoom) {
            PersonAvatar(person = person, colorHex = intervalInfo(person.intervalDays).color, size = 92.dp)
            NotificationPreview(
                title = next?.title ?: "Time to catch up with ${firstName(person.name)}",
                body = next?.body ?: "A quick message or call will make their day.",
                accent = accent,
                modifier = Modifier.align(Alignment.TopCenter).padding(12.dp).widthIn(max = 400.dp)
            )
        }
        Text(
            text = "Never lose touch",
            style = TextStyle(
                fontFamily = PixelFontFamily(),
                fontSize = 24.sp,
                lineHeight = 30.sp,
                color = Ink,
                textAlign = TextAlign.Center
            ),
            modifier = Modifier.padding(top = 14.dp).semantics { heading() }
        )
        Text(
            text = "We'll nudge you when it's time to catch up or someone has their birthday.",
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = Muted,
                textAlign = TextAlign.Center
            ),
            modifier = Modifier.padding(top = 4.dp).widthIn(max = 400.dp)
        )
        Spacer(Modifier.height(20.dp))
        PixelButton(
            text = "Remind me",
            icon = IconName.BELL,
            size = ButtonSize.LG,
            fullWidth = true,
            enabled = !asking,
            onClick = {
                asking = true
                scope.launch {
                    val granted = PlatformNotifications.requestPermission()
                    asking = false
                    SpheresStore.closeSheet()
                    if (granted) {
                        haptic(Haptic.SUCCESS)
                        SpheresStore.syncReminders()
                    }
                    SpheresStore.showToast(
                        when {
                            !granted -> "No reminders then. You can allow them in your phone's settings."
                            next == null -> "Reminders are on!"
                            else -> "Reminders are on! The first one comes ${formatDay(next.at)}."
                        }
                    )
                }
            }
        )
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .heightIn(min = 44.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !asking,
                    role = Role.Button
                ) {
                    SpheresStore.closeSheet()
                    SpheresStore.showToast("You can turn on reminders in the settings")
                }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Not now",
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Ink.copy(alpha = 0.6f)
                )
            )
        }
    }
}

/** The next notification as it will look, dropping in with its bell ringing. */
@Composable
private fun NotificationPreview(title: String, body: String, accent: Color, modifier: Modifier) {
    val drop = remember { Animatable(1f) }
    val ring = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(450)
        launch {
            delay(180)
            ring.snapTo(22f)
            ring.animateTo(0f, spring(dampingRatio = 0.18f, stiffness = 320f))
        }
        drop.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 260f))
    }
    Box(modifier.fillMaxWidth().graphicsLayer { translationY = -drop.value * (size.height + 24.dp.toPx()) }) {
        Box(Modifier.matchParentSize().offset(y = 4.dp).clip(PanelClipShape).background(Ink.copy(alpha = 0.12f)))
        Row(
            modifier = Modifier.fillMaxWidth().clip(PanelClipShape).background(Color.White).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(PxClipShape).background(tintColor(accent, 24)),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(
                    name = IconName.BELL,
                    size = 24.dp,
                    tint = labelColors(accent).fill,
                    modifier = Modifier.graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        rotationZ = ring.value
                    }
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    maxLines = if (LocalDensity.current.fontScale > 1.2f) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Ink
                    )
                )
                Text(
                    text = body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = Ink.copy(alpha = 0.75f)
                    )
                )
            }
        }
    }
}
