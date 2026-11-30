package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.lineColor
import com.v2ray.ang.ui.mobile.home.subColor
import com.v2ray.ang.ui.mobile.home.tintColor
import com.v2ray.ang.ui.mobile.home.wellColor

internal enum class MainTab(val iconPath: String, @StringRes val labelRes: Int) {
    Home(AnfimIcons.HOME, R.string.anfim_tab_home),
    Servers(AnfimIcons.SERVER, R.string.anfim_tab_servers),
    Settings(AnfimIcons.GEAR, R.string.title_settings),
}

private val NAV_HEIGHT = 66.dp
private val NAV_MARGIN = 10.dp

/** Room the floating bar takes above the system navigation bar. */
internal val NavBarSpace = NAV_HEIGHT + NAV_MARGIN * 2

/** Floating pill with the three sections; the highlight slides to the selected one. */
@Composable
internal fun FloatingNavBar(selected: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = NAV_MARGIN)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .height(NAV_HEIGHT)
            .shadow(14.dp, CircleShape)
            .clip(CircleShape)
            // Without a backdrop blur the bar stays nearly opaque so rows behind it do not read through.
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
            .border(BorderStroke(1.dp, lineColor()), CircleShape)
            .padding(5.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val itemWidth = maxWidth / MainTab.entries.size
            val offset by animateDpAsState(
                targetValue = itemWidth * selected.ordinal,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = 380f),
                label = "pill",
            )
            Box(
                Modifier
                    .offset(x = offset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(tintColor())
                    .border(BorderStroke(1.dp, lineColor()), CircleShape)
            )
            Row(Modifier.fillMaxSize()) {
                MainTab.entries.forEach { tab ->
                    val active = tab == selected
                    val tint = if (active) accent else subColor()
                    val lift by animateDpAsState(if (active) (-1).dp else 0.dp, label = "lift")
                    val scale by animateFloatAsState(if (active) 1.04f else 1f, label = "scale")
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .selectable(selected = active, role = Role.Tab) { onSelect(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            AnfimIcons.get(tab.iconPath, if (active) 2.3f else 1.8f),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier
                                .offset(y = lift)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .size(23.dp),
                        )
                        Text(
                            text = stringResource(tab.labelRes),
                            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The settings tab: every section that used to live in the side drawer. */
@Composable
internal fun SettingsHub(
    onAddSubscription: () -> Unit,
    onNavigate: (MainDestination) -> Unit,
    bottomPadding: PaddingValues,
) {
    AnfimBackground(connected = false) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.title_settings),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 14.dp, bottom = 16.dp),
                )
                HubGroup {
                    HubRow(R.drawable.ic_add_24dp, R.string.anfim_add_subscription, onAddSubscription)
                }
                Spacer(Modifier.height(16.dp))
                HubGroup {
                    primaryDrawerItems.forEach { item ->
                        HubRow(item.iconRes, item.labelRes) { onNavigate(item) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                HubGroup {
                    drawerItems.drop(primaryDrawerItems.size).forEach { item ->
                        HubRow(item.iconRes, item.labelRes) { onNavigate(item) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HubGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .anfimCard()
    ) { content() }
}

@Composable
private fun HubRow(@DrawableRes iconRes: Int, @StringRes labelRes: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(wellColor()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
