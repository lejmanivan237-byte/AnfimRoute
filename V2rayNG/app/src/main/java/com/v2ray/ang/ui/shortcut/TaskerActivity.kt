package com.v2ray.ang.ui.shortcut

import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.verticalScrollbar
import com.v2ray.ang.ui.mobile.home.AnfimBackground
import com.v2ray.ang.ui.mobile.home.anfimCard
import com.v2ray.ang.ui.mobile.server.EditorHeader
import com.v2ray.ang.ui.mobile.settings.ChoiceRow
import com.v2ray.ang.ui.mobile.settings.SettingsGroup
import com.v2ray.ang.ui.mobile.settings.SwitchRow
import com.v2ray.ang.vm.TaskerViewModel

data class TaskerItem(
    val label: String,
    val guid: String,
)

class TaskerActivity : BaseComponentActivity() {

    private val viewModel: TaskerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.loadTaskerConfig(intent)
    }

    @Composable
    override fun ScreenContent() {
        TaskerScreen(
            viewModel = viewModel,
            onBackClick = { finish() },
            onSave = { confirmFinish() }
        )
    }

    private fun confirmFinish() {
        val resultIntent = viewModel.buildResultIntent() ?: return
        setResult(RESULT_OK, resultIntent)
        finish()
    }
}

@Composable
fun TaskerScreen(
    viewModel: TaskerViewModel,
    onBackClick: () -> Unit,
    onSave: () -> Unit
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val switchState by viewModel.switchState.collectAsStateWithLifecycle()
    val selectedPosition by viewModel.selectedPosition.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val navigationBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    AnfimBackground(connected = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 16.dp, end = 16.dp, bottom = navigationBottom + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxSize()
            ) {
                EditorHeader(
                    title = "Tasker",
                    onBack = onBackClick,
                    onDelete = null,
                    onSave = onSave,
                    backLabel = stringResource(R.string.action_cancel)
                )
                SettingsGroup(
                    {
                        SwitchRow(
                            title = stringResource(R.string.tasker_start_service),
                            checked = switchState,
                            onChange = { viewModel.setSwitchState(it) }
                        )
                    }
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .anfimCard()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScrollbar(listState)
                    ) {
                        itemsIndexed(items, key = { _, item -> item.guid }) { index, item ->
                            ChoiceRow(
                                title = item.label,
                                subtitle = null,
                                iconPath = null,
                                chosen = selectedPosition == index,
                                onClick = { viewModel.setSelectedPosition(index) }
                            )
                        }
                    }
                }
            }
        }
    }
}
