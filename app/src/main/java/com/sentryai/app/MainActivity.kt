package com.sentryai.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sentryai.app.core.ui.SentryTheme
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.Option
import com.sentryai.app.domain.settings.SettingsRepository
import com.sentryai.app.navigation.SentryNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var repository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Null until the saved choices load, so the welcome does not flash up.
            val saved by repository.settings.collectAsStateWithLifecycle<AppSettings?>(null)
            val settings = saved ?: AppSettings()
            val scope = rememberCoroutineScope()

            LaunchedEffect(settings.lightTheme) {
                val bars = if (settings.lightTheme) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }

            SentryTheme(settings.lightTheme, settings.highContrast, settings.accent, settings.largeText) {
                SentryNavHost()
                if (saved?.welcomed == false) {
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text("Welcome to Sentry") },
                        text = {
                            Text(
                                "Scanner: point the camera to detect objects.\n\n" +
                                    "Teach: give your own items their real names.\n\n" +
                                    "Ask: ask where things are and what happened.",
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                scope.launch { repository.setOption(Option.WELCOMED, true) }
                            }) { Text("Get started") }
                        },
                    )
                }
            }
        }
    }
}
