package com.folio.reader

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.folio.reader.ui.navigation.FolioNavHost
import com.folio.reader.ui.state.FolioViewModel
import com.folio.reader.ui.theme.CuratedReadingThemes
import com.folio.reader.ui.theme.FolioTheme
import com.folio.reader.ui.theme.PaperDaylightPalette
import com.folio.reader.ui.theme.rememberBundledReaderTypefaces

class MainActivity : ComponentActivity() {

    private val folioViewModel: FolioViewModel by viewModels {
        val app = application as FolioApplication
        FolioViewModel.Factory(app.appContainer.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Briefly hold splash while initial preferences/seed readiness loads,
        // capped strictly at 900ms so startup can never block indefinitely.
        val startedAtMs = SystemClock.elapsedRealtime()
        splashScreen.setKeepOnScreenCondition {
            val elapsed = SystemClock.elapsedRealtime() - startedAtMs
            elapsed < MAX_SPLASH_HOLD_MS && folioViewModel.uiState.value.isVaultLoading
        }

        // Smooth alpha + subtle scale-out transition revealing the Vault canvas
        splashScreen.setOnExitAnimationListener { splashProvider ->
            val splashView = splashProvider.view
            val fadeOut = ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f)
            val scaleX = ObjectAnimator.ofFloat(splashView, View.SCALE_X, 1f, 1.05f)
            val scaleY = ObjectAnimator.ofFloat(splashView, View.SCALE_Y, 1f, 1.05f)
            AnimatorSet().apply {
                duration = SPLASH_EXIT_DURATION_MS
                interpolator = DecelerateInterpolator(1.6f)
                playTogether(fadeOut, scaleX, scaleY)
                addListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            splashProvider.remove()
                        }
                    },
                )
                start()
            }
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )

        setContent {
            val uiState by folioViewModel.uiState.collectAsStateWithLifecycle()
            val themeId = uiState.appState.typographyPreferences.themeId
            val readingPalette = CuratedReadingThemes.find { it.id == themeId.key }
                ?: PaperDaylightPalette

            DisposableEffect(readingPalette.isDark) {
                val barStyle = if (readingPalette.isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        AndroidColor.TRANSPARENT,
                        AndroidColor.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                onDispose {}
            }

            val bundledTypefaces = rememberBundledReaderTypefaces()

            FolioTheme(
                darkTheme = readingPalette.isDark,
                dynamicColor = false,
                readingTheme = readingPalette,
                typefaceProviders = bundledTypefaces,
            ) {
                FolioNavHost(viewModel = folioViewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        folioViewModel.flushPendingScroll()
    }

    override fun onStop() {
        super.onStop()
        folioViewModel.flushPendingScroll()
    }

    companion object {
        private const val MAX_SPLASH_HOLD_MS = 900L
        private const val SPLASH_EXIT_DURATION_MS = 260L
    }
}
