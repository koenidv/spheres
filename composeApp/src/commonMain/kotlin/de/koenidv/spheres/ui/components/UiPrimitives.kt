package de.koenidv.spheres.ui.components

import de.koenidv.spheres.ui.theme.labelColors
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import de.koenidv.spheres.domain.systemTimeZone
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import de.koenidv.spheres.platform.currentTimeMillis
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.domain.Quality
import de.koenidv.spheres.domain.formatDay
import kotlinx.datetime.Instant
import kotlinx.datetime.toLocalDateTime
import de.koenidv.spheres.ui.theme.CardBg
import de.koenidv.spheres.ui.theme.DangerFill
import de.koenidv.spheres.ui.theme.DangerShadow
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.FieldBg
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Muted
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.tintColor

enum class ButtonVariant {
    PRIMARY, SECONDARY, GHOST, DANGER
}

enum class ButtonSize {
    SM, MD, LG
}

enum class PanelTone {
    TINT, WHITE
}



@Composable
fun PixelShell(
    modifier: Modifier = Modifier,
    fill: Color? = null,
    shadow: Color? = null,
    lift: Dp = 0.dp,
    isPressed: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val currentLift = if (isPressed) lift / 2f else lift
    val faceOffset = if (isPressed) lift / 2f else 0.dp

    Box(
        modifier = modifier,
        propagateMinConstraints = true
    ) {
        if (lift > 0.dp && shadow != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = currentLift)
                    .pixelFill(PxClipShape, shadow)
            )
        }
        Box(
            modifier = Modifier
                .padding(bottom = lift)
                .offset(y = faceOffset)
                .pixelFill(PxClipShape, fill ?: if (isPressed) Color.Black.copy(alpha = 0.06f) else Color.Transparent),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
fun PixelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.PRIMARY,
    size: ButtonSize = ButtonSize.MD,
    icon: IconName? = null,
    fullWidth: Boolean = false,
    enabled: Boolean = true,
    text: String? = null,
    content: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val fill = when (variant) {
        ButtonVariant.PRIMARY -> Ink
        ButtonVariant.SECONDARY -> FieldBg
        ButtonVariant.GHOST -> null
        ButtonVariant.DANGER -> DangerFill
    }
    val shadow = when (variant) {
        ButtonVariant.PRIMARY -> Color(0xFF8A8A8A)
        ButtonVariant.SECONDARY -> Color(0xFFD9D9D9)
        ButtonVariant.GHOST -> null
        ButtonVariant.DANGER -> DangerShadow
    }
    val textColor = when (variant) {
        ButtonVariant.PRIMARY -> Color.White
        ButtonVariant.SECONDARY -> Ink
        ButtonVariant.GHOST -> Ink
        ButtonVariant.DANGER -> DangerText
    }
    val height = when (size) {
        ButtonSize.SM -> 36.dp
        ButtonSize.MD -> 48.dp
        ButtonSize.LG -> 56.dp
    }
    val fontSize = when (size) {
        ButtonSize.SM -> 14.sp
        ButtonSize.MD -> 16.sp
        ButtonSize.LG -> 17.sp
    }
    val iconSize = if (size == ButtonSize.SM) 16.dp else 20.dp
    val hPad = when (size) {
        ButtonSize.SM -> 12.dp
        ButtonSize.MD -> 20.dp
        ButtonSize.LG -> 24.dp
    }
    val gap = if (size == ButtonSize.SM) 6.dp else 8.dp
    val lift = if (variant == ButtonVariant.GHOST) 0.dp else 4.dp

    val buttonMod = modifier
        .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
        .heightIn(min = height)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )

    PixelShell(
        modifier = buttonMod,
        fill = fill,
        shadow = shadow,
        lift = lift,
        isPressed = isPressed && enabled
    ) {
        CompositionLocalProvider(LocalContentColor provides textColor) {
            Row(
                modifier = Modifier.padding(horizontal = hPad, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                if (icon != null) {
                    PixelIcon(name = icon, size = iconSize, tint = textColor)
                }
                if (text != null) {
                    FitText(
                        text = text,
                        style = TextStyle(
                            fontFamily = SansFontFamily(),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = fontSize,
                            color = textColor
                        )
                    )
                }
                content?.invoke()
            }
        }
    }
}

@Composable
fun PixelIconButton(
    icon: IconName,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = Ink
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    PixelShell(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        lift = 0.dp,
        isPressed = isPressed
    ) {
        PixelIcon(name = icon, size = 24.dp, tint = tint)
    }
}

@Composable
fun Chip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    color: Color = Ink,
    icon: IconName? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isNeutral = color == Ink
    val fill = if (selected) color else if (isNeutral) FieldBg else tintColor(color, 22)
    val shadow = if (isNeutral) {
        if (selected) Color(0xFF8A8A8A) else Color(0xFFD9D9D9)
    } else {
        tintColor(color, 45)
    }
    val textColor = if (selected && isNeutral) Color.White else if (selected) Ink else Ink.copy(alpha = 0.7f)

    PixelShell(
        modifier = modifier
            .heightIn(min = 32.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        fill = fill,
        shadow = shadow,
        lift = 2.dp,
        isPressed = isPressed
    ) {
        CompositionLocalProvider(LocalContentColor provides textColor) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) {
                    PixelIcon(name = icon, size = 14.dp, tint = textColor)
                }
                FitText(
                    text = label,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = textColor
                    )
                )
            }
        }
    }
}

@Composable
fun Field(
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String? = null,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label.uppercase(),
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    letterSpacing = 0.6.sp,
                    color = Muted
                ),
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        content()
        if (hint != null) {
            Text(
                text = hint,
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontSize = 13.sp,
                    color = Muted
                ),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

fun Modifier.autoFocus(enabled: Boolean = true, delayMs: Long = 100L): Modifier = composed {
    if (!enabled) return@composed this
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // A screen that a back gesture merely previews must not grab focus or open the IME
    val active = LocalScreenActive.current
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        if (delayMs > 0L) delay(delayMs)
        focusRequester.requestFocus()
        keyboard?.show()
    }
    this.focusRequester(focusRequester)
}

/**
 * For fields without a save button: calls [save] once the field loses focus or goes away, so an edit isn't
 * lost when leaving the screen while still typing.
 */
@Composable
fun Modifier.saveOnLeave(save: () -> Unit): Modifier {
    val currentSave by rememberUpdatedState(save)
    // 0: not focused yet, 1: editing, 2: saved
    val step = remember { intArrayOf(0) }
    DisposableEffect(Unit) {
        onDispose { if (step[0] == 1) currentSave() }
    }
    return onFocusChanged {
        if (it.isFocused) {
            step[0] = 1
        } else if (step[0] == 1) {
            step[0] = 2
            currentSave()
        }
    }
}

@Composable
fun rememberLiveNow(intervalMs: Long = 60_000L): Long {
    var now by remember { mutableLongStateOf(currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(intervalMs) {
        while (true) {
            delay(intervalMs)
            now = currentTimeMillis()
        }
    }

    return now
}

@Composable
fun DatePickerField(
    dateMillis: Long,
    onDateSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val openPicker = rememberDatePicker(
        initialDateMillis = dateMillis,
        onDateSelected = onDateSelected
    )
    val year = Instant.fromEpochMilliseconds(dateMillis)
        .toLocalDateTime(systemTimeZone()).year

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pixelClickable(PxClipShape, FieldBg) { openPicker() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${formatDay(dateMillis)} $year",
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontSize = 16.sp,
                color = Ink
            )
        )
        PixelIcon(
            name = IconName.CALENDAR,
            size = 18.dp,
            tint = Ink.copy(alpha = 0.55f)
        )
    }
}

@Composable
fun PixelTextInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pixelFill(PxClipShape, FieldBg)
            .padding(horizontal = 16.dp),
        singleLine = singleLine,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = TextStyle(
            fontFamily = SansFontFamily(),
            fontSize = 16.sp,
            color = Ink
        ),
        cursorBrush = SolidColor(Ink),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(
                            fontFamily = SansFontFamily(),
                            fontSize = 16.sp,
                            color = Ink.copy(alpha = 0.35f)
                        )
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
fun PixelTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    minLines: Int = 3,
    maxLines: Int = 6,
    enabled: Boolean = true
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .pixelFill(PxClipShape, FieldBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        textStyle = TextStyle(
            fontFamily = SansFontFamily(),
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = Ink
        ),
        cursorBrush = SolidColor(Ink),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.TopStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(
                            fontFamily = SansFontFamily(),
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            color = Ink.copy(alpha = 0.35f)
                        )
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    color: Color? = null,
    tone: PanelTone = PanelTone.TINT,
    raised: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val edge = color ?: Color(0xFFE6E6E6)
    val baseFill = if (color == null) {
        if (tone == PanelTone.WHITE) Color.White else Color(0xFFFAFAFA)
    } else {
        if (tone == PanelTone.WHITE) Color.White else tintColor(color, 20)
    }
    val fill = if (isHovered && onClick != null) Ink.copy(alpha = 0.04f).compositeOver(baseFill) else baseFill
    val shadow = if (color != null) tintColor(color, 45) else Color(0xFFD9D9D9)

    val press = onClick != null
    val currentLift = if (press && isPressed) 2.dp else 4.dp
    val contentOffset = if (press && isPressed) 2.dp else 0.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (raised) Modifier.padding(bottom = 4.dp) else Modifier)
            .then(
                if (onClick != null) {
                    Modifier
                        .hoverable(interactionSource)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick
                        )
                } else Modifier
            )
    ) {
        if (raised) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = currentLift)
                    .pixelFill(PanelClipShape, shadow)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = contentOffset)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pixelFill(PanelClipShape, edge)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pixelFill(PanelClipInnerShape, fill)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                content = content
            )
        }
    }
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    color: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    PixelPanel(
        modifier = modifier,
        color = color,
        raised = false,
        onClick = onClick,
        content = content
    )
}

@Composable
fun CardLabel(
    title: String,
    modifier: Modifier = Modifier,
    icon: IconName? = null,
    color: Color? = null,
    right: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) {
            PixelIcon(
                name = icon,
                size = 18.dp,
                tint = color ?: Ink.copy(alpha = 0.6f)
            )
        }
        Text(
            text = title.uppercase(),
            style = TextStyle(
                fontFamily = PixelFontFamily(),
                fontSize = 18.sp,
                letterSpacing = 0.5.sp,
                color = Ink.copy(alpha = 0.6f)
            ),
            modifier = Modifier.weight(1f)
        )
        right?.invoke()
    }
}

@Composable
fun SpherePill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = remember(color) { labelColors(color) }
    val pillMod = modifier
        .heightIn(min = 24.dp)
        .then(
            if (onClick != null) Modifier.pixelClickable(PxClipShape, colors.fill, onClick = onClick)
            else Modifier.pixelFill(PxClipShape, colors.fill)
        )
        .padding(horizontal = 8.dp)

    Box(
        modifier = pillMod,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 24.sp,
                color = colors.text
            )
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSubtitleClick: (() -> Unit)? = null,
    right: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title.uppercase(),
                style = TextStyle(
                    fontFamily = PixelFontFamily(),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    letterSpacing = 1.92.sp,
                    color = Ink
                ),
                modifier = Modifier.weight(1f, fill = false)
            )
            right?.invoke()
        }
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = SansFontFamily(),
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    color = Ink
                ),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .then(
                        if (onSubtitleClick != null) {
                            Modifier
                                .pixelClickable(PxClipShape) { onSubtitleClick() }
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

@Composable
fun Strong(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = SansFontFamily(),
            fontWeight = FontWeight.Bold,
            color = Ink
        ),
        modifier = modifier
    )
}

@Composable
fun EmptyState(
    icon: IconName,
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PixelIcon(
            name = icon,
            size = 48.dp,
            tint = Ink.copy(alpha = 0.25f)
        )
        if (title != null) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = PixelFontFamily(),
                    fontSize = 20.sp,
                    color = Ink
                ),
                modifier = Modifier.padding(top = 16.dp)
            )
        }
        Text(
            text = text,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontSize = 15.sp,
                lineHeight = 24.sp,
                color = Muted
            ),
            modifier = Modifier.padding(top = 8.dp)
        )
        if (action != null) {
            Box(modifier = Modifier.padding(top = 20.dp)) {
                action()
            }
        }
    }
}

data class ToastMessage(
    val id: String,
    val text: String,
    val undo: (() -> Unit)? = null
)

@Composable
fun ToastHost(
    toast: ToastMessage?,
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeToast by remember { mutableStateOf(toast) }
    if (toast != null) activeToast = toast
    val currentToast = activeToast

    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(tween(150)) + slideInVertically { it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        if (currentToast != null) {
            Row(
                modifier = Modifier
                    .pixelFill(PxClipShape, Ink)
                    .padding(start = 20.dp, end = if (currentToast.undo != null) 8.dp else 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = currentToast.text,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        color = Color.White
                    ),
                    // Wraps in what the undo button leaves over, never the other way round
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 12.dp)
                )
                if (currentToast.undo != null) {
                    Text(
                        text = "UNDO",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            fontFamily = SansFontFamily(),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            letterSpacing = 0.2.sp,
                            color = Color(0xFFF6B4D4)
                        ),
                        modifier = Modifier.clickable {
                            currentToast.undo.invoke()
                            onDismiss()
                        }.padding(horizontal = 12.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

data class SegmentedOption<T>(val value: T, val label: String)

/**
 * Equal segments as long as every label fits. With longer labels or a larger system text size the
 * width is shared out by label length instead, and if that isn't enough all labels shrink together.
 */
@Composable
fun <T> Segmented(
    options: List<SegmentedOption<T>>,
    value: T,
    onChange: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = SansFontFamily(), fontWeight = FontWeight.Medium, fontSize = 14.sp)
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .pixelFill(PxClipShape, FieldBg)
            .padding(4.dp)
    ) {
        val gap = 4.dp
        val labelPad = 6.dp
        val labels = options.map { measurer.measure(it.label, style, softWrap = false, maxLines = 1, density = density).size.width.toFloat() }
        val room = with(density) { (maxWidth - gap * (options.size - 1) - labelPad * 2 * options.size).toPx() }.coerceAtLeast(1f)
        val equal = labels.all { it <= room / options.size }
        // A little spare, as glyph widths don't scale down perfectly evenly
        val scale = if (equal) 1f else (room / labels.sum() * 0.98f).coerceIn(MIN_LABEL_SCALE / density.fontScale.coerceAtLeast(1f), 1f)
        val pad = with(density) { labelPad.toPx() } * 2
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            options.forEachIndexed { i, opt ->
                val on = opt.value == value
                Box(
                    modifier = Modifier
                        .weight(if (equal) 1f else labels[i] * scale + pad)
                        .heightIn(min = 36.dp)
                        .pixelClickable(PxClipShape, if (on) Color(0xFFE2E2E2) else FieldBg) { onChange(opt.value) },
                    contentAlignment = Alignment.Center
                ) {
                    if (on) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .pixelFill(PxClipInShape, Color.White)
                        )
                    }
                    Text(
                        text = opt.label,
                        style = style.copy(fontSize = style.fontSize * scale, color = if (on) Ink else Ink.copy(alpha = 0.55f)),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun QualityPicker(
    value: Quality?,
    onChange: (Quality?) -> Unit,
    modifier: Modifier = Modifier
) {
    val qualities = Quality.entries
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        qualities.forEach { q ->
            val on = value == q
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onChange(if (on) null else q) }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PixelShell(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp),
                    fill = if (on) Ink else FieldBg,
                    shadow = if (on) Color(0xFF8A8A8A) else Color(0xFFD9D9D9),
                    lift = 4.dp,
                    isPressed = isPressed
                ) {
                    Text(
                        text = q.symbol,
                        style = TextStyle(
                            fontFamily = PixelFontFamily(),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                            color = if (on) Color.White else Ink.copy(alpha = 0.7f)
                        )
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = q.label,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (on) Ink else Muted
                    )
                )
            }
        }
    }
}
