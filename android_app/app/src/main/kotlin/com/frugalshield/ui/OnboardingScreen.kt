@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.frugalshield.ui

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  Onboarding — three slides, one promise per slide
 * ─────────────────────────────────────────────────────────────────────────────
 *  Choreography: content enters staggered (40ms/item) after the slide settles;
 *  the hero shield scans continuously; the final slide holds the CTA.
 *  "Next" animates the pager; "Skip"/"Get started" both persist onboarding_done.
 */

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frugalshield.design.GradientButton
import com.frugalshield.design.ScanShield
import com.frugalshield.design.shieldExtended
import com.frugalshield.design.staggeredEnter
import com.frugalshield.R
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val ext = shieldExtended()
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    fun finishOnboarding() {
        ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .edit().putBoolean("onboarding_done", true).apply()
        onDone()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(ext.gradientVoid))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(24.dp),
    ) {
        // brand row
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(ext.gradientTrust)),
            )
            Spacer(Modifier.size(10.dp))
            Text("FrugalShield", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { finishOnboarding() }) {
                Text(stringResource(R.string.onb_skip))
            }
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            OnboardingPage(page = page, entered = entered)
        }

        // pager dots
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(3) { i ->
                val active = pager.currentPage == i
                Box(
                    Modifier
                        .padding(horizontal = 5.dp)
                        .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else ext.hairline
                        ),
                )
            }
        }

        GradientButton(
            text = if (pager.currentPage == 2) stringResource(R.string.onb_get_started)
            else stringResource(R.string.onb_next),
            gradient = ext.gradientTrust,
            onClick = {
                if (pager.currentPage == 2) finishOnboarding()
                else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (pager.currentPage == 2) {
            Text(
                stringResource(R.string.perm_notif_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun OnboardingPage(page: Int, entered: Boolean) {
    val titles = listOf(
        R.string.onb_title_1, R.string.onb_title_2, R.string.onb_title_3,
    )
    val bodies = listOf(
        R.string.onb_body_1, R.string.onb_body_2, R.string.onb_body_3,
    )
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScanShield(
            size = if (page == 0) 132.dp else 104.dp,
            scanning = true,
            tint = if (page == 1) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(40.dp))
        StaggerIn(entered, 0) {
            Text(
                stringResource(titles[page]),
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(Modifier.height(16.dp))
        StaggerIn(entered, 1) {
            Text(
                stringResource(bodies[page]),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
internal fun StaggerIn(visible: Boolean, index: Int, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(420, delayMillis = staggeredEnter(index))) +
            slideInVertically(
                initialOffsetY = { it / 6 },
                animationSpec = tween(420, delayMillis = staggeredEnter(index)),
            ),
    ) { content() }
}
