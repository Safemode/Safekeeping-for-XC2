package com.safemode.safekeepingforxc2

import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safemode.safekeepingforxc2.data.reference.ThemePreference
import com.safemode.safekeepingforxc2.ui.AppScaffold
import com.safemode.safekeepingforxc2.ui.ThemeViewModel
import com.safemode.safekeepingforxc2.ui.theme.SafekeepingForXC2Theme

class MainActivity : ComponentActivity() {

    private val themeViewModel: ThemeViewModel by viewModels { ThemeViewModel.Factory }

    /** Set once the saved theme has been composed, which is what the first frame waits for. */
    private var themeApplied = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        holdFirstFrameUntilThemeApplied()

        setContent {
            val loaded by themeViewModel.theme.collectAsStateWithLifecycle()
            val preference = loaded ?: ThemePreference.DEFAULT
            if (loaded != null) SideEffect { themeApplied = true }

            val darkTheme = when (preference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK, ThemePreference.MIDNIGHT -> true
            }
            // The system bar icons follow the app's theme rather than the device's, or a light
            // theme on a dark-mode phone would have white icons on a white bar.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme }
                )
                onDispose {}
            }

            SafekeepingForXC2Theme(themePreference = preference) { AppScaffold() }
        }
    }

    /**
     * Keeps the launch window up until the saved theme is in, so a Dark or Midnight install on a
     * light phone doesn't flash a light frame. Gives up after [THEME_WAIT_MS].
     */
    private fun holdFirstFrameUntilThemeApplied() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            private var firstAttempt = 0L

            override fun onPreDraw(): Boolean {
                val now = SystemClock.uptimeMillis()
                if (firstAttempt == 0L) firstAttempt = now
                val ready = themeApplied || now - firstAttempt > THEME_WAIT_MS
                if (ready) content.viewTreeObserver.removeOnPreDrawListener(this)
                return ready
            }
        })
    }

    private companion object {
        /** The platform's own scrims for three-button navigation. */
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

        const val THEME_WAIT_MS = 500L
    }
}
