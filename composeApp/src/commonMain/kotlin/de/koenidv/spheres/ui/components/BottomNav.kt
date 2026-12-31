package de.koenidv.spheres.ui.components

import androidx.compose.material3.Text
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.defaultMinSize
import de.koenidv.spheres.i18n.Strings
import de.koenidv.spheres.i18n.strings
import kotlin.math.max
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import de.koenidv.spheres.ui.theme.SansFontFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.ui.theme.Coral
import de.koenidv.spheres.ui.theme.Ink
import de.koenidv.spheres.ui.theme.Line

enum class BottomNavTab(private val text: Strings.() -> String, val icon: IconName) {
    RADAR({ radar }, IconName.RADAR),
    DUE({ due }, IconName.BELL),
    SPHERES({ spheres }, IconName.USERS),
    MAP({ map }, IconName.MAP);

    val label: String get() = strings.text()
}

@Composable
fun BottomNav(
    selectedTab: BottomNavTab?,
    onTabSelect: (BottomNavTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    overdueCount: Int = 0,
    onTabReselect: ((BottomNavTab) -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.White),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Line)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.Top
            ) {
                NavTabItem(
                    tab = BottomNavTab.RADAR,
                    selected = selectedTab == BottomNavTab.RADAR,
                    onClick = {
                        if (selectedTab == BottomNavTab.RADAR) onTabReselect?.invoke(BottomNavTab.RADAR)
                        else onTabSelect(BottomNavTab.RADAR)
                    },
                    modifier = Modifier.weight(1f)
                )

                NavTabItem(
                    tab = BottomNavTab.DUE,
                    selected = selectedTab == BottomNavTab.DUE,
                    badgeCount = overdueCount,
                    onClick = {
                        if (selectedTab == BottomNavTab.DUE) onTabReselect?.invoke(BottomNavTab.DUE)
                        else onTabSelect(BottomNavTab.DUE)
                    },
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier.width(72.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val addInteraction = remember { MutableInteractionSource() }
                    val isAddPressed by addInteraction.collectIsPressedAsState()

                    PixelShell(
                        modifier = Modifier
                            .offset(y = (-20).dp)
                            .size(56.dp)
                            .handCursor().clickable(
                                interactionSource = addInteraction,
                                indication = null,
                                onClick = onAddClick
                            ),
                        fill = Ink,
                        shadow = Color(0xFF8A8A8A),
                        lift = 4.dp,
                        isPressed = isAddPressed
                    ) {
                        PixelIcon(name = IconName.PLUS, size = 28.dp, tint = Color.White)
                    }
                }

                NavTabItem(
                    tab = BottomNavTab.SPHERES,
                    selected = selectedTab == BottomNavTab.SPHERES,
                    onClick = {
                        if (selectedTab == BottomNavTab.SPHERES) onTabReselect?.invoke(BottomNavTab.SPHERES)
                        else onTabSelect(BottomNavTab.SPHERES)
                    },
                    modifier = Modifier.weight(1f)
                )

                NavTabItem(
                    tab = BottomNavTab.MAP,
                    selected = selectedTab == BottomNavTab.MAP,
                    onClick = {
                        if (selectedTab == BottomNavTab.MAP) onTabReselect?.invoke(BottomNavTab.MAP)
                        else onTabSelect(BottomNavTab.MAP)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun NavTabItem(
    tab: BottomNavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0
) {
    val color = if (selected) Ink else Color(0xFF9A9A9A)

    Column(
        modifier = modifier
            .hoverHighlight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(top = 12.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            PixelIcon(name = tab.icon, size = 24.dp, tint = color)
            if (badgeCount > 0) CountBadge(badgeCount, Modifier.offset(x = 14.dp, y = (-6).dp))
        }
        FitText(
            text = tab.label,
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                    lineHeight = 14.sp,
                color = color
            ),
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

// Finer steps than usual: at this size, normal ones would leave a cross instead of a box
private val BadgeShape = SteppedPolygonShape(steps = 1, stepDp = 2.dp)

/** How many people are waiting. */
@Composable
internal fun CountBadge(count: Int, modifier: Modifier = Modifier, large: Boolean = false) {
    val size = if (large) 24.dp else 16.dp
    Box(
        modifier = modifier
            .defaultMinSize(size, size)
            .pixelFill(BadgeShape, Coral)
            .padding(horizontal = if (large) 7.dp else 4.dp)
            .clearAndSetSemantics { contentDescription = strings.waiting(count) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = TextStyle(
                fontFamily = SansFontFamily(),
                fontWeight = FontWeight.SemiBold,
                fontSize = if (large) 13.sp else 10.sp,
                lineHeight = if (large) 16.sp else 12.sp,
                color = Color.White
            )
        )
    }
}
