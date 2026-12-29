package com.shipalarm.app

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shipalarm.app.ui.AlarmPanel

class MainActivity : ComponentActivity() {
    private val viewModel: AlarmViewModel by viewModels {
        val assets = applicationContext.assets
        viewModelFactory {
            initializer {
                AlarmViewModel(Sound.entries.associateWith { sound ->
                    LoopPlayer(WavFile.parse(assets.open(sound.asset).use { it.readBytes() }))
                })
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(transparent),
            navigationBarStyle = SystemBarStyle.dark(transparent),
        )
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            // The screen timing out would otherwise silence a switched-on sound,
            // or release a button latched by an accessibility service.
            val view = LocalView.current
            SideEffect {
                view.keepScreenOn =
                    viewModel.switchedOn.isNotEmpty() || viewModel.held.isNotEmpty()
            }
            AlarmPanel(
                switchedOn = viewModel.switchedOn,
                held = viewModel.held,
                onSwitch = viewModel::setSwitch,
                onHold = viewModel::setHeld,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setVisible(true)
    }

    override fun onStop() {
        // Rotating restarts the activity but should not interrupt the sound.
        if (!isChangingConfigurations) viewModel.setVisible(false)
        super.onStop()
    }
}
