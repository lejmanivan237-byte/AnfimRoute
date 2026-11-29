package com.v2ray.ang.ui.mobile.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlin.math.roundToInt

/** The selected server as a route from this phone; tapping it opens the server list. */
@Composable
internal fun RouteCard(server: HomeServer?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCard()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RouteNode { SmallIcon(R.drawable.ic_phone_24dp) }
        Box(
            Modifier
                .width(18.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline)
        )
        RouteNode {
            if (server == null || server.flag.isEmpty()) SmallIcon(R.drawable.ic_nav_servers_24dp)
            else Text(server.flag, style = MaterialTheme.typography.titleMedium)
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = server?.name ?: stringResource(R.string.anfim_no_server),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (server != null) {
                Text(
                    text = server.protocol,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (server != null) DelayText(server.delayMillis)
    }
}

@Composable
private fun RouteNode(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(wellColor()),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun SmallIcon(iconRes: Int) {
    Icon(
        painterResource(iconRes),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun DelayText(delayMillis: Long) {
    if (delayMillis == 0L) return
    Text(
        text = if (delayMillis < 0L) "—" else stringResource(R.string.server_test_delay_value, delayMillis),
        style = MaterialTheme.typography.labelLarge,
        color = delayColor(delayMillis),
        maxLines = 1,
    )
}

/** One subscription: traffic and expiry, the provider's links and a few of its servers. */
@Composable
internal fun ProviderCard(
    subscription: HomeSubscription,
    selectedGuid: String?,
    busyText: String?,
    onAction: (MainAction) -> Unit,
    onShowAll: () -> Unit,
    onOpenLink: (String) -> Unit,
) {
    var collapsed by rememberSaveable(subscription.id) { mutableStateOf(false) }
    val arrow by animateFloatAsState(if (collapsed) -90f else 0f, tween(300), label = "arrow")
    val toggleLabel = stringResource(if (collapsed) R.string.anfim_expand else R.string.anfim_collapse)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .anfimCard()
            .animateContentSize(tween(300))
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(InnerShape)
                    .clickable(onClickLabel = toggleLabel) { collapsed = !collapsed }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.ic_expand_more_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(arrow),
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = subscription.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val summary = if (collapsed) subscription.usage?.let { usageText(it) } else null
                    Text(
                        text = busyText ?: summary ?: pluralStringResource(
                            R.plurals.anfim_server_count, subscription.serverCount, subscription.serverCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (subscription.canUpdate) {
                CardAction(R.drawable.ic_refresh_24dp, R.string.anfim_update_sub) {
                    onAction(MainAction.UpdateGroupSubscription(subscription.id))
                }
            }
            CardAction(R.drawable.ic_stopwatch_24dp, R.string.anfim_test_sub) {
                onAction(MainAction.TestGroup(subscription.id))
            }
            CardAction(R.drawable.ic_more_vert_24dp, R.string.anfim_sub_settings) {
                onAction(MainAction.EditSubscription(subscription.id))
            }
        }
        AnimatedVisibility(
            visible = !collapsed,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(300)) + fadeOut(tween(150)),
        ) {
            Column(Modifier.padding(bottom = 8.dp)) {
                subscription.usage?.let { Usage(it) }
                ProviderLinks(subscription.usage, onOpenLink)
                subscription.preview.forEach { server ->
                    PreviewRow(server, selected = server.guid == selectedGuid) {
                        onAction(MainAction.SelectServer(server.guid))
                    }
                }
                if (subscription.serverCount > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable(onClick = onShowAll),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.anfim_all_servers, subscription.serverCount),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardAction(iconRes: Int, labelRes: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
        Icon(
            painterResource(iconRes),
            contentDescription = stringResource(labelRes),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun usageText(info: SubscriptionUsageInfo): String =
    if (info.total > 0L) {
        stringResource(R.string.anfim_usage, info.used.toTrafficString(), info.total.toTrafficString())
    } else {
        stringResource(R.string.anfim_used_unlimited, info.used.toTrafficString())
    }

@Composable
private fun Usage(info: SubscriptionUsageInfo) {
    val fraction = HomeLogic.usedFraction(info)
    val days = HomeLogic.daysLeft(info.expire, System.currentTimeMillis() / 1000)
    // Panels that send only a title or links report no traffic and no date.
    if (info.used == 0L && info.total == 0L && days == null) return
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = usageText(info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (days != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (days == 0) stringResource(R.string.anfim_expired)
                    else pluralStringResource(R.plurals.anfim_days_left, days, days),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (days == 0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (fraction != null) {
            val shown by animateFloatAsState(fraction, tween(700), label = "usage")
            val label = stringResource(R.string.anfim_usage_percent, (fraction * 100).roundToInt())
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(wellColor())
                    .semantics { contentDescription = label }
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(shown)
                        .clip(CircleShape)
                        .background(
                            if (fraction > 0.9f) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                )
            }
        }
    }
}

@Composable
private fun ProviderLinks(usage: SubscriptionUsageInfo?, onOpenLink: (String) -> Unit) {
    val support = usage?.supportUrl
    val site = usage?.webPageUrl
    if (support == null && site == null) return
    Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (support != null) {
            LinkButton(R.drawable.ic_feedback_24dp, R.string.anfim_support, Modifier.weight(1f)) { onOpenLink(support) }
        }
        if (site != null) {
            LinkButton(R.drawable.ic_promotion_24dp, R.string.anfim_site, Modifier.weight(1f)) { onOpenLink(site) }
        }
    }
}

@Composable
private fun LinkButton(iconRes: Int, labelRes: Int, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(InnerShape)
            .background(wellColor())
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallIcon(iconRes)
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreviewRow(server: HomeServer, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0f)
            )
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RouteNode {
            if (server.flag.isEmpty()) SmallIcon(R.drawable.ic_nav_servers_24dp)
            else Text(server.flag, style = MaterialTheme.typography.titleMedium)
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = server.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = server.protocol,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DelayText(server.delayMillis)
    }
}
