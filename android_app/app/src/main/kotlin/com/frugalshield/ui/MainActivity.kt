// CHAUKAS — single-activity navigation over the MONUMENT/DITHER screen set.
// Routes mirror the kit registry (design/CHAUKAS-DESIGN-KIT/04-COMPONENTS/):
//   splash/onboarding/language/permissions/brain → home/feed/family/more
//   → verdicts (demo + real entries) → panic (alarm-ramp red on the SAME
//   grounds — DESIGN_SPEC v2 §2.3, no separate panic ground) → life screens.
// Language: in-app picker persists a BCP-47 tag; AppCompat delegates apply it
// per-app (works down to minSdk 29 via AppCompatDelegate).
package com.frugalshield.ui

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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.frugalshield.context.ShieldStore
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.ui.screens.BrainScreen
import com.frugalshield.ui.screens.InboxScreen
import com.frugalshield.ui.screens.FamilyScreen
import com.frugalshield.ui.screens.FeedScreen
import com.frugalshield.ui.screens.HomeScreen
import com.frugalshield.ui.screens.LanguageScreen
import com.frugalshield.ui.screens.NotifsScreen
import com.frugalshield.ui.screens.OnboardingScreen
import com.frugalshield.ui.screens.PanicScreen
import com.frugalshield.ui.screens.PermissionsScreen
import com.frugalshield.ui.screens.PrivacyScreen
import com.frugalshield.ui.screens.SettingsScreen
import com.frugalshield.ui.screens.SplashScreen
import com.frugalshield.ui.screens.TrustedScreen
import com.frugalshield.ui.screens.VerdictDemoScreen
import com.frugalshield.ui.screens.VerdictEntryScreen
import com.frugalshield.ui.screens.WeeklyScreen
import com.frugalshield.ui.theme.DitherTheme

class MainActivity : AppCompatActivity() {
    private var gotoRoute: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gotoRoute = intent?.getStringExtra("goto")  // alert contentIntent → feed
        enableEdgeToEdge()
        ShieldStore.init(this)
        applyStoredLanguage()
        if (savedInstanceState == null) requestAlertPermissionIfNeeded()  // QA 1.2: rotation-safe
        val firstRun = getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getBoolean("onboarding_done", false).not()
        setContent {
            ChaukasGraph(startOnHome = !firstRun, alertRoute = gotoRoute?.takeIf { it in setOf("home", "feed", "family", "more", "weekly") })
        }
    }

    /** Android 13+ gates ALL notifications (incl. scam alerts) behind POST_NOTIFICATIONS. */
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

    private fun applyStoredLanguage() {
        val tag = KeyStoreHelper.languageTag(this)
        if (tag.isNotBlank()) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    private companion object {
        const val REQ_POST_NOTIF = 4001
    }
}

@Composable
fun ChaukasGraph(startOnHome: Boolean, alertRoute: String? = null) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val override = ShieldStore.polarityDark
    val dark = override ?: isSystemInDarkTheme()
    val ctx = androidx.compose.ui.platform.LocalContext.current

    DitherTheme(dark = dark) {
        Surface(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = nav,
                startDestination = when {
                    !startOnHome -> "splash"
                    alertRoute != null -> alertRoute  // alert contentIntent → feed
                    else -> ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                        .getString("session_last_tab", "home") ?: "home"
                },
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
                composable("splash") { SplashScreen { nav.navigate(it) { popUpTo("splash") { inclusive = true } } } }
                composable("onboarding") { OnboardingScreen { nav.navigate(it) } }
                composable("language") { LanguageScreen { nav.navigate(it) } }
                composable("permissions") { PermissionsScreen { nav.navigate(it) } }
                composable("brain") { BrainScreen { nav.navigate(it) } }
                composable("home") { HomeScreen { nav.navigate(it) } }
                composable("feed") { FeedScreen { nav.navigate(it) } }
                composable("inbox") { InboxScreen { nav.navigate(it) } }
                composable("family") { FamilyScreen { nav.navigate(it) } }
                composable("more") { SettingsScreen { nav.navigate(it) } }
                composable("alerts") { NotifsScreen { nav.navigate(it) } }
                composable("weekly") { WeeklyScreen { nav.navigate(it) } }
                composable("trusted") { TrustedScreen { nav.navigate(it) } }
                composable("privacy") { PrivacyScreen { nav.navigate(it) } }
                composable("about") { AboutScreen { nav.navigate(it) } }
                composable("debug") { com.frugalshield.ui.screens.DebugScreen { nav.navigate(it) } }
                composable("verdict/arrest") { VerdictDemoScreen("arrest") { nav.navigate(it) } }
                composable("verdict/upi") { VerdictDemoScreen("upi") { nav.navigate(it) } }
                composable("verdict/otp") { VerdictDemoScreen("otp") { nav.navigate(it) } }
                composable("panic") { PanicScreen { nav.navigate(it) } }
                composable(
                    "entry/{payload}",
                    arguments = listOf(navArgument("payload") { type = NavType.StringType }),
                ) { backStackEntry ->
                    val payload = java.net.URLDecoder.decode(
                        backStackEntry.arguments?.getString("payload").orEmpty(), "UTF-8",
                    )
                    VerdictEntryScreen(payload) { nav.navigate(it) }
                }
            }
        }
        // Honest first-run marker + SESSION persistence: reaching home means
        // the setup flow ran once; afterwards every tab visit is remembered
        // so a cold start lands back where the user was (v2.1.0).
        LaunchedEffect(currentRoute) {
            val prefs = ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            if (currentRoute == "home" && !startOnHome) {
                prefs.edit().putBoolean("onboarding_done", true).apply()
            }
            if (currentRoute in setOf("home", "feed", "family", "more")) {
                prefs.edit().putString("session_last_tab", currentRoute).apply()
            }
        }
    }
}
