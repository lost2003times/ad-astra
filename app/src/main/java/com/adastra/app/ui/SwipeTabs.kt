package com.adastra.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.floor

/**
 * Pages you swipe between. Each page fades and drifts as it goes, following the finger the whole way
 * (it moves at a fraction of the finger's speed, so the next page seems to rise out from under it).
 */
@Composable
fun SwipePages(state: PagerState, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) {
    HorizontalPager(
        state = state,
        modifier = modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
        flingBehavior = PagerDefaults.flingBehavior(
            state,
            snapAnimationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
        ),
    ) { page ->
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val off = (state.currentPage - page) + state.currentPageOffsetFraction
                val a = abs(off).coerceIn(0f, 1f)
                // Cancel most of the pager's own slide: the page only drifts 22% of the way.
                // A page at rest beside the current one stays off-screen, so it can't catch touches.
                translationX = if (a >= 0.999f) 0f else off * size.width * 0.78f
                alpha = 1f - a * a * (3 - 2 * a)            // smoothstep fade
                val s = 1f - 0.05f * a
                scaleX = s; scaleY = s
            },
        ) { content(page) }
    }
}

/**
 * The tab bar. The highlight follows the pages as you swipe and stretches between tabs: its
 * leading edge runs ahead and its trailing edge catches up, like a drop of ink.
 */
@Composable
fun StretchTabBar(state: PagerState, items: List<Pair<String, ImageVector>>, onSelect: (Int) -> Unit) {
    Column(Modifier.background(Astra.Bg)) {
        HorizontalDivider(color = Astra.Line)
        BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding().height(72.dp)) {
            val slot = maxWidth / items.size
            val pos = state.currentPage + state.currentPageOffsetFraction
            val base = floor(pos)
            val f = pos - base
            // Easing per edge gives the stretch.
            val left = base + f * f
            val right = base + 1f + (2 * f - f * f)
            val pad = 10.dp
            val pill = Modifier
                .offset(x = slot * left + pad, y = 10.dp)
                .width(slot * (right - left) - pad * 2)
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Astra.Surface)
            Box(pill)
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, (label, icon) ->
                    val near = 1f - abs(pos - i).coerceIn(0f, 1f)
                    val tint = androidx.compose.ui.graphics.lerp(Astra.Muted, Astra.Text, near)
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(i) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.height(13.dp))
                        Icon(
                            icon, label, tint = tint,
                            modifier = Modifier.size(24.dp).graphicsLayer { val s = 1f + 0.08f * near; scaleX = s; scaleY = s },
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(label, color = tint, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
