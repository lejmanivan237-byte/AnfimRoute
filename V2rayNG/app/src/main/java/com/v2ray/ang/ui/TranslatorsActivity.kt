package com.v2ray.ang.ui

import android.os.Bundle
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.dto.TranslatorsParser
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.home.AnfimIcons
import com.v2ray.ang.ui.mobile.settings.SectionHeader
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SettingsPage
import com.v2ray.ang.ui.mobile.settings.SettingsRow
import com.v2ray.ang.util.Utils

class TranslatorsActivity : BaseComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    @Composable
    override fun ScreenContent() {
        TranslatorsScreen(onBackClick = { finish() })
    }
}

@Composable
fun TranslatorsScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val credits = remember {
        TranslatorsParser.parse(Utils.readTextFromAssets(context, "translators.json"))
    }

    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    SettingsPage(
        title = stringResource(R.string.title_translators),
        backLabel = stringResource(R.string.title_about),
        onBack = onBackClick,
        bottomPadding = PaddingValues(bottom = navigationBottom + 16.dp)
    ) {
        credits.forEach { credit ->
            SectionHeader(credit.language)
            SettingsGroup(
                credit.contributors.map { contributor ->
                    val row: @Composable () -> Unit = {
                        val link = contributor.url
                        SettingsRow(
                            title = contributor.displayName ?: contributor.name,
                            onClick = if (link != null) {
                                { Utils.openUri(context, link) }
                            } else {
                                null
                            },
                            chevron = false,
                            trailingPath = if (link != null) AnfimIcons.EXTERNAL else null
                        )
                    }
                    row
                }
            )
        }
    }
}
