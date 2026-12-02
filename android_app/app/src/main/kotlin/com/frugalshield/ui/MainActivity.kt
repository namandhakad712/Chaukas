package com.frugalshield.ui

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  MainActivity — Compose navigation shell
 * ─────────────────────────────────────────────────────────────────────────────
 *  Screen graph:
 *    onboarding (first run) ─┐
 *                             ├─► home ──► scan (test a message)
 *    home (returning) ───────┘      └────► settings ──► about
 *
 *  Language: in-app picker persists a BCP-47 tag; AppCompat delegates use it
 *  for per-app locales (works down to minSdk 29 via AppCompatDelegate).
 */

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.frugalshield.design.FrugalShieldTheme
import com.frugalshield.online.KeyStoreHelper

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyStoredLanguage()
        requestAlertPermissionIfNeeded()
        setContent {
            FrugalShieldTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppGraph(firstRun = isFirstRun())
                }
            }
        }
    }

    /**
     * Android 13+ gates ALL notifications (including our scam alerts) behind the
     * POST_NOTIFICATIONS runtime permission. Without it the shield is silent —
     * request once on launch; the user can also re-enable from Home's banner.
     */
    private fun requestAlertPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_POST_NOTIF
            )
        }
    }

    private fun isFirstRun(): Boolean =
        getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getBoolean("onboarding_done", false).not()

    private fun applyStoredLanguage() {
        val tag = KeyStoreHelper.languageTag(this)
        if (tag.isNotBlank()) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(tag)
            )
        }
    }

    private companion object {
        const val REQ_POST_NOTIF = 4001
    }
}

@Composable
fun AppGraph(firstRun: Boolean) {
    val nav = rememberNavController()
    val start = if (firstRun) "onboarding" else "home"

    NavHost(
        navController = nav,
        startDestination = start,
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(360),
            ) + fadeIn(tween(360))
        },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(240)) },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(300),
            ) + fadeOut(tween(300))
        },
    ) {
        composable("onboarding") { OnboardingScreen(onDone = { nav.navigate("home") { popUpTo("onboarding") { inclusive = true } } }) }
        composable("home") { HomeScreen(onSettings = { nav.navigate("settings") }, onScan = { nav.navigate("scan") }) }
        composable("scan") { ScanScreen(onBack = { nav.popBackStack() }) }
        composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }, onAbout = { nav.navigate("about") }) }
        composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
    }
}
