package de.koenidv.spheres.ui.screens

import de.koenidv.spheres.domain.DEFAULT_RHYTHMS
import de.koenidv.spheres.i18n.strings
import de.koenidv.spheres.platform.isWebPlatform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import de.koenidv.spheres.data.SpheresStore
import de.koenidv.spheres.domain.INTERVALS
import de.koenidv.spheres.platform.isAppleSignInSupported
import de.koenidv.spheres.ui.components.ButtonSize
import de.koenidv.spheres.ui.components.ButtonVariant
import de.koenidv.spheres.ui.components.PixelAvatar
import de.koenidv.spheres.ui.components.PixelButton
import de.koenidv.spheres.ui.components.RING_ME
import de.koenidv.spheres.ui.components.RadarTag
import de.koenidv.spheres.ui.components.arcOffset
import de.koenidv.spheres.ui.components.drawPixelCircle
import de.koenidv.spheres.ui.components.layoutRings
import de.koenidv.spheres.ui.theme.DangerText
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.PixelFontFamily
import de.koenidv.spheres.ui.theme.SansFontFamily
import de.koenidv.spheres.ui.theme.parseHexColor
import de.koenidv.spheres.ui.theme.tintColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

private const val STEP = 4f

private data class BandPathData(
    val strokeColor: Color,
    val fillColor: Color,
    val strokePath: Path,
    val fillPath: Path
)

private fun buildArcPaths(wDp: Float, arcTopDp: Float, hDp: Float, density: Float): Pair<Path, Path> {
    val strokePath = Path()
    val fillPath = Path()
    val cx = floor(wDp / 2f)
    val radius = 1.7f * wDp
    val b0 = floor(-cx / STEP).toInt()
    val b1 = ceil((wDp - cx) / STEP).toInt()

    var lastY = -1f
    for (b in b0 until b1) {
        val x0 = max(0f, cx + b * STEP) * density
        val x1 = min(wDp, cx + (b + 1) * STEP) * density
        if (x1 <= x0) continue
        val y = (arcTopDp + arcOffset(radius, cx, cx + b * STEP + 1f)) * density
        if (lastY < 0f) {
            strokePath.moveTo(x0, y)
            fillPath.moveTo(x0, y)
        } else if (y != lastY) {
            strokePath.lineTo(x0, y)
            fillPath.lineTo(x0, y)
        }
        strokePath.lineTo(x1, y)
        fillPath.lineTo(x1, y)
        lastY = y
    }
    fillPath.lineTo(wDp * density, (hDp + 100f) * density)
    fillPath.lineTo(0f, (hDp + 100f) * density)
    fillPath.close()

    return Pair(strokePath, fillPath)
}

// Google's official "G" mark (48x48 viewport), as required by Google's sign-in branding guidelines
private val AppleLogo: ImageVector = ImageVector.Builder(
    name = "AppleLogo",
    defaultWidth = 18.dp,
    defaultHeight = 18.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).addPath(
    pathData = addPathNodes("M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701z"),
    fill = SolidColor(Color.Black)
).build()

private val GoogleLogo: ImageVector = ImageVector.Builder(
    name = "GoogleLogo",
    defaultWidth = 18.dp,
    defaultHeight = 18.dp,
    viewportWidth = 48f,
    viewportHeight = 48f
).apply {
    addPath(
        pathData = addPathNodes("M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"),
        fill = SolidColor(Color(0xFFEA4335))
    )
    addPath(
        pathData = addPathNodes("M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"),
        fill = SolidColor(Color(0xFF4285F4))
    )
    addPath(
        pathData = addPathNodes("M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"),
        fill = SolidColor(Color(0xFFFBBC05))
    )
    addPath(
        pathData = addPathNodes("M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"),
        fill = SolidColor(Color(0xFF34A853))
    )
}.build()

private data class PeekItem(
    val name: String,
    val bandIndex: Int,
    val leftPercent: Float,
    val topPercent: Float
)

private val PEEKS = listOf(
    PeekItem("Mira", 0, 0.30f, 0.16f),
    PeekItem("Jan", 0, 0.58f, 0.14f),
    PeekItem("Theo", 1, 0.20f, 0.44f),
    PeekItem("Sofia", 1, 0.68f, 0.42f),
    PeekItem("Yuki", 2, 0.12f, 0.74f),
    PeekItem("Leila", 2, 0.46f, 0.68f),
    PeekItem("Noah", 2, 0.76f, 0.75f)
)

private enum class SignInProvider { GOOGLE, APPLE }

@Composable
fun SignInScreen(modifier: Modifier = Modifier) {
    var busyProvider by remember { mutableStateOf<SignInProvider?>(null) }
    val busy = busyProvider != null
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    fun runSignIn(provider: SignInProvider, signIn: suspend () -> Unit) {
        busyProvider = provider
        error = null
        scope.launch {
            try {
                signIn()
            } catch (e: Exception) {
                val msg = e.message
                if (msg != null && !msg.contains("cancel", ignoreCase = true)) {
                    println("Spheres sign-in failed: $msg")
                    // The details only help in the log
                    error = if (msg.contains("not available", ignoreCase = true)) msg else strings.signInFailed
                }
            } finally {
                busyProvider = null
            }
        }
    }

    val actions: @Composable () -> Unit = {
                SignInProviderButton(
                    label = strings.signInGoogle,
                    webLabel = strings.continueGoogle,
                    enabled = !busy,
                    loading = busyProvider == SignInProvider.GOOGLE,
                    onClick = { runSignIn(SignInProvider.GOOGLE) { SpheresStore.signIn() } }
                ) {
                    Image(imageVector = GoogleLogo, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                if (isAppleSignInSupported()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    SignInProviderButton(
                        label = strings.signInApple,
                        webLabel = strings.continueApple,
                        enabled = !busy,
                        loading = busyProvider == SignInProvider.APPLE,
                        onClick = { runSignIn(SignInProvider.APPLE) { SpheresStore.signInWithApple() } }
                    ) {
                        Image(imageVector = AppleLogo, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }

                if (error != null) {
                    Text(
                        text = error!!,
                        style = TextStyle(
                            fontFamily = SansFontFamily(),
                            fontSize = 14.sp,
                            color = DangerText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(Color.White)) {
        if (maxWidth >= 840.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.weight(0.44f).fillMaxSize().padding(horizontal = 72.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "SPHERES",
                        style = TextStyle(fontFamily = PixelFontFamily(), fontWeight = FontWeight.Bold, fontSize = 80.sp, lineHeight = 84.sp, letterSpacing = 6.sp, color = Ink)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.tagline,
                        style = TextStyle(fontFamily = SansFontFamily(), fontSize = 24.sp, lineHeight = 34.sp, color = Ink),
                        modifier = Modifier.widthIn(max = 420.dp)
                    )
                    Spacer(modifier = Modifier.height(40.dp))
                    Column(modifier = Modifier.widthIn(max = 380.dp)) { actions() }
                }
                Box(
                    modifier = Modifier.weight(0.56f).fillMaxSize()
                        .background(tintColor(parseHexColor(INTERVALS[2].color), 20))
                ) {
                    // Like the radar itself, which has no real rings on a phone on its side either
                    if (this@BoxWithConstraints.maxHeight >= 520.dp) SignInRings(Modifier.fillMaxSize())
                    else SignInArcs(Modifier.fillMaxSize(), 64.dp, 16.sp, density)
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 24.dp)) {
                    Text(
                        text = "SPHERES",
                        style = TextStyle(fontFamily = PixelFontFamily(), fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 52.sp, letterSpacing = 3.84.sp, color = Ink)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.tagline,
                        style = TextStyle(fontFamily = SansFontFamily(), fontSize = 18.sp, lineHeight = 28.sp, color = Ink),
                        modifier = Modifier.width(280.dp)
                    )
                }
                SignInArcs(Modifier.fillMaxWidth().weight(1f), 44.dp, 13.sp, density)
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(tintColor(parseHexColor(INTERVALS[2].color), 20))
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                        .navigationBarsPadding()
                ) { actions() }
            }
        }
    }
}

@Composable
private fun SignInArcs(modifier: Modifier, avatarSize: Dp, labelSize: TextUnit, density: Float) {
    BoxWithConstraints(modifier = modifier.clipToBounds()) {
                val wDp = maxWidth.value
                val hDp = maxHeight.value

                val firstThreeIntervals = remember { DEFAULT_RHYTHMS.take(3) }
                val bandPaths = remember(wDp, hDp, density) {
                    if (wDp > 0f && hDp > 0f) {
                        firstThreeIntervals.mapIndexed { i, interval ->
                            val arcTopDp = hDp * (0.06f + i * 0.27f)
                            val color = parseHexColor(interval.color)
                            val (strokePath, fillPath) = buildArcPaths(wDp, arcTopDp, hDp, density)
                            BandPathData(
                                strokeColor = color,
                                fillColor = tintColor(color, 20),
                                strokePath = strokePath,
                                fillPath = fillPath
                            )
                        }
                    } else emptyList()
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (band in bandPaths) {
                        drawPath(path = band.fillPath, color = band.fillColor)
                        drawPath(path = band.strokePath, color = band.strokeColor, style = Stroke(1.dp.toPx()))
                    }
                }

                PEEKS.forEachIndexed { i, p ->
                    val colorHex = firstThreeIntervals[p.bandIndex].color
                    SignInPeek(
                        name = p.name,
                        colorHex = colorHex,
                        order = i,
                        avatarSize = avatarSize,
                        labelSize = labelSize,
                        modifier = Modifier.offset(x = (wDp * p.leftPercent).dp, y = (hDp * p.topPercent).dp)
                    )
                }
    }
}

/** What the radar looks like on a screen this big, with you in the middle. */
@Composable
private fun SignInRings(modifier: Modifier) {
    val rhythms = remember { DEFAULT_RHYTHMS.take(3) }
    BoxWithConstraints(modifier = modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val fontScale = LocalDensity.current.fontScale
        val layout = remember(maxWidth, maxHeight, fontScale, strings) {
            layoutRings(
                width = maxWidth.value,
                height = maxHeight.value,
                counts = rhythms.indices.map { band -> PEEKS.count { it.bandIndex == band } },
                tagWidths = rhythms.map { it.label.length * 7f * fontScale },
                textScale = fontScale
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            // The last ring goes on to the edges
            drawRect(tintColor(parseHexColor(rhythms.last().color), 20))
            val middle = Offset((size.width / 2f).roundToInt().toFloat(), (size.height / 2f).roundToInt().toFloat())
            for (i in rhythms.indices.reversed()) {
                val color = parseHexColor(rhythms[i].color)
                layout.bands[i].outer?.let { drawPixelCircle(middle, it, tintColor(color, 20), color) }
            }
        }
        rhythms.forEachIndexed { band, rhythm ->
            val ring = layout.bands[band]
            ring.tag?.let {
                RadarTag(label = rhythm.label, count = 0, color = parseHexColor(rhythm.color), modifier = Modifier.offset(it.x.dp, it.y.dp))
            }
            PEEKS.withIndex().filter { it.value.bandIndex == band }.zip(ring.spots).forEach { (peek, spot) ->
                SignInPeek(
                    name = peek.value.name,
                    colorHex = rhythm.color,
                    order = peek.index,
                    avatarSize = layout.avatar.dp,
                    labelSize = 16.sp,
                    modifier = Modifier.offset(spot.x.dp, spot.y.dp)
                )
            }
        }
        PixelAvatar(name = "You", colorHex = "#9d7ce7", size = RING_ME.dp)
    }
}

@Composable
private fun SignInPeek(name: String, colorHex: String, order: Int, avatarSize: Dp, labelSize: TextUnit, modifier: Modifier) {
    val animY = remember { Animatable(12f) }
    val animAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay((150 + order * 70).toLong())
        launch {
            animAlpha.animateTo(1f, spring(stiffness = Spring.StiffnessLow))
        }
        launch {
            animY.animateTo(0f, spring(stiffness = 300f, dampingRatio = 0.6f))
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .offset(y = animY.value.dp)
            .alpha(animAlpha.value)
            .padding(horizontal = 4.dp)
    ) {
        PixelAvatar(name = name, colorHex = colorHex, size = avatarSize)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = name,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.Medium,
                fontSize = labelSize,
                color = Ink
            )
        )
    }
}

@Composable
private fun SignInProviderButton(
    label: String,
    webLabel: String,
    enabled: Boolean,
    loading: Boolean = false,
    onClick: () -> Unit,
    logo: @Composable () -> Unit,
) {
    PixelButton(
        onClick = onClick,
        variant = ButtonVariant.PRIMARY,
        size = ButtonSize.LG,
        fullWidth = true,
        enabled = enabled
    ) {
        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                SignInLoadingDots()
                Text(
                    text = if (isWebPlatform) webLabel else strings.signingIn,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.Medium,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color.White, shape = de.koenidv.spheres.ui.components.PxClipShape),
                    contentAlignment = Alignment.Center
                ) {
                    logo()
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = SansFontFamily(),
                        fontWeight = FontWeight.Medium,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun SignInLoadingDots() {
    val colors = listOf(Color(0xFFEB78B0), Color(0xFFE36F73), Color(0xFF9D7CE7))
    val transition = rememberInfiniteTransition()
    val density = LocalDensity.current.density

    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEachIndexed { i, color ->
            val yOffset by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 900
                        delayMillis = i * 150
                        0f at 0 using FastOutSlowInEasing
                        -4f at 450 using FastOutSlowInEasing
                        0f at 900
                    },
                    repeatMode = RepeatMode.Restart
                )
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, (yOffset * density).roundToInt()) }
                    .size(8.dp)
                    .background(color)
            )
        }
    }
}
