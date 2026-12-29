package io.github.tnewman.shipalarm.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** The [AlarmPanel] wired to its view model and the activity's lifecycle. */
@Composable
fun AlarmScreen(viewModel: AlarmViewModel = viewModel(factory = AlarmViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    LifecycleStartEffect(viewModel) {
        viewModel.onShown()
        onStopOrDispose {
            viewModel.onHidden(rotating = activity?.isChangingConfigurations == true)
        }
    }

    AlarmPanel(
        switchedOn = state.switchedOn,
        held = state.held,
        sounding = state.sounding,
        onSwitch = viewModel::setSwitch,
        onHold = viewModel::setHeld,
        // The screen timing out would otherwise silence a switched-on sound,
        // or release a button latched by an accessibility service.
        modifier = if (state.isActive) Modifier.keepScreenOn() else Modifier,
    )
}
