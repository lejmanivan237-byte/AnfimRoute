package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.home.wellColor

internal enum class MainTab(@DrawableRes val iconRes: Int, @StringRes val labelRes: Int) {
    Home(R.drawable.ic_nav_home_24dp, R.string.anfim_tab_home),
    Servers(R.drawable.ic_nav_servers_24dp, R.string.anfim_tab_servers),
    Settings(R.drawable.ic_settings_24dp, R.string.title_settings),
}

private val NAV_HEIGHT = 66.dp
private val NAV_MARGIN = 10.dp

/** Room the floating bar takes above the system navigation bar. */
internal val NavBarSpace = NAV_HEIGHT + NAV_MARGIN * 2

/** Floating pill with the three sections; the highlight slides to the selected one. */
@Composable
internal fun FloatingNavBar(selected: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = NAV_MARGIN)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .height(NAV_HEIGHT)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f))
            .border(BorderStroke(1.dp, ink.copy(alpha = 0.09f)), CircleShape)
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
                    .background(ink.copy(alpha = 0.1f))
            )
            Row(Modifier.fillMaxSize()) {
                MainTab.entries.forEach { tab ->
                    val active = tab == selected
                    val tint = if (active) ink else MaterialTheme.colorScheme.onSurfaceVariant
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
                            painterResource(tab.iconRes),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(23.dp),
                        )
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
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
