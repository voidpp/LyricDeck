package com.voidpp.lyricdeck

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voidpp.lyricdeck.media.WorkoutNotificationListener
import com.voidpp.lyricdeck.ui.MainScreen
import com.voidpp.lyricdeck.ui.theme.LyricDeckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        setContent {
            LyricDeckTheme {
                val viewModel: MainViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsState()

                var hasPermission by remember { mutableStateOf(isNotificationServiceEnabled()) }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            val newPermission = isNotificationServiceEnabled()
                            if (newPermission && !hasPermission) {
                                viewModel.restartTracking()
                            }
                            hasPermission = newPermission
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                MainScreen(
                    uiState = uiState,
                    hasPermission = hasPermission,
                    onPlayPause = viewModel::playPause,
                    onNext = viewModel::next,
                    onPrev = viewModel::prev,
                    onRequestPermission = { openNotificationSettings() },
                )
            }
        }
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        val target = ComponentName(this, WorkoutNotificationListener::class.java)
        return flat.split(":").any { name ->
            runCatching { ComponentName.unflattenFromString(name) == target }.getOrDefault(false)
        }
    }

    private fun openNotificationSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}
