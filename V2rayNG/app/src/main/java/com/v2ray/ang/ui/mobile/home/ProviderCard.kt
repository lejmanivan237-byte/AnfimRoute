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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlin.math.roundToInt

/** One subscription: traffic and expiry, the provider's message and links and a few servers. */
@Composable
internal fun ProviderCard(
    subscription: HomeSubscription,
    selectedGuid: String?,
    busyText: String?,
    testing: Boolean,
    liveDelays: Map<String, Long>,
    onAction: (MainAction) -> Unit,
    onShowAll: () -> Unit,
    onServerMenu: (guid: String) -> Unit,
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
            modifier = Modifier
                .heightIn(min = 60.dp)
                .padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(InnerShape)
                    .clickable(onClickLabel = toggleLabel) { collapsed = !collapsed }
                    .padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AnfimIcons.get(AnfimIcons.CHEVRON_DOWN),
                    contentDescription = null,
                    tint = subColor(),
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(arrow),
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = subscription.name,
                        style = TextStyle(fontSize = 16.6.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val summary = if (collapsed) subscription.usage?.let { usageSummary(it) } else null
                    Text(
                        text = busyText ?: summary ?: pluralStringResource(
                            R.plurals.anfim_server_count, subscription.serverCount, subscription.serverCount
                        ),
                        style = META_STYLE,
                        color = subColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (subscription.canUpdate) {
                CardAction(AnfimIcons.REFRESH, R.string.anfim_update_sub) {
                    onAction(MainAction.UpdateGroupSubscription(subscription.id))
                }
            }
            // The same button stops a running test; a long list of dead servers takes minutes.
            if (testing) {
                CardAction(AnfimIcons.CLOSE, R.string.anfim_stop_test) {
                    onAction(MainAction.CancelTesting)
                }
            } else {
                CardAction(AnfimIcons.GAUGE, R.string.anfim_test_sub) {
                    onAction(MainAction.TestGroup(subscription.id))
                }
            }
            CardAction(AnfimIcons.MORE, R.string.anfim_sub_settings, stroke = 3f) {
                onAction(MainAction.EditSubscription(subscription.id))
            }
        }
        AnimatedVisibility(
            visible = !collapsed,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(300)) + fadeOut(tween(150)),
        ) {
            Column {
                subscription.usage?.let { usage ->
                    Usage(usage)
                    usage.announce?.let { Announcement(subscription.id, it) }
                    ProviderLinks(usage, onOpenLink)
                }
                subscription.preview.forEachIndexed { index, server ->
                    val selected = server.guid == selectedGuid
                    val previousSelected = subscription.preview.getOrNull(index - 1)?.guid == selectedGuid
                    // The outline of the selected row replaces the lines on both of its sides.
                    if (index == 0) {
                        if (!selected) RowLine(inset = false)
                    } else if (!selected && !previousSelected) {
                        RowLine(inset = true)
                    }
                    ServerRow(
                        server = server.withLiveDelay(liveDelays),
                        selected = selected,
                        testing = testing && server.guid !in liveDelays,
                        onClick = { onAction(MainAction.SelectServer(server.guid)) },
                        onMenu = { onServerMenu(server.guid) },
                    )
                }
                if (subscription.serverCount > 0) {
                    RowLine(inset = false)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = onShowAll),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.anfim_all_servers, subscription.serverCount),
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            AnfimIcons.get(AnfimIcons.CHEVRON_RIGHT),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardAction(path: String, labelRes: Int, stroke: Float = 1.8f, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(wellColor()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AnfimIcons.get(path, stroke),
                contentDescription = stringResource(labelRes),
                tint = subColor(),
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun usageSummary(info: SubscriptionUsageInfo): String =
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
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Row(Modifier.weight(1f)) {
                Text(
                    text = info.used.toTrafficString(),
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.alignByBaseline(),
                    maxLines = 1,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (info.total > 0L) stringResource(R.string.anfim_of_total, info.total.toTrafficString())
                    else stringResource(R.string.anfim_no_limit),
                    style = META_STYLE,
                    color = subColor(),
                    modifier = Modifier.alignByBaseline(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (days != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (days == 0) stringResource(R.string.anfim_expired)
                    else pluralStringResource(R.plurals.anfim_days_left, days, days),
                    style = META_STYLE,
                    color = if (days == 0) MaterialTheme.colorScheme.error else subColor(),
                    modifier = Modifier.align(Alignment.Bottom),
                    maxLines = 1,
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
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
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

/** The provider's message, two lines until tapped. */
@Composable
private fun Announcement(subscriptionId: String, text: String) {
    var expanded by rememberSaveable(subscriptionId, text) { mutableStateOf(false) }
    val toggleLabel = stringResource(if (expanded) R.string.anfim_collapse else R.string.anfim_expand)
    Row(
        modifier = Modifier
            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
            .fillMaxWidth()
            .clip(InnerShape)
            .background(wellColor())
            .clickable(onClickLabel = toggleLabel) { expanded = !expanded }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            AnfimIcons.get(AnfimIcons.WARNING),
            contentDescription = null,
            tint = delayColor(HomeLogic.SLOW_DELAY_MILLIS),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = TextStyle(fontSize = 13.4.sp, lineHeight = 19.sp),
            color = subColor(),
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProviderLinks(usage: SubscriptionUsageInfo, onOpenLink: (String) -> Unit) {
    val support = usage.supportUrl
    val site = usage.webPageUrl
    if (support == null && site == null) return
    Row(
        modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (support != null) {
            LinkButton(AnfimIcons.HELP, R.string.anfim_support, Modifier.weight(1f)) { onOpenLink(support) }
        }
        if (site != null) {
            LinkButton(AnfimIcons.GLOBE, R.string.anfim_site, Modifier.weight(1f)) { onOpenLink(site) }
        }
    }
}

@Composable
private fun LinkButton(path: String, labelRes: Int, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(InnerShape)
            .background(wellColor())
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            AnfimIcons.get(path),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(labelRes),
            style = TextStyle(fontSize = 14.4.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
