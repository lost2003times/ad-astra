package com.adastra.app.ui

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.geometry.Offset

import androidx.compose.ui.draw.drawWithContent

import androidx.compose.ui.draw.shadow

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
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.floor
import kotlinx.coroutines.launch
import androidx.compose.ui.input.nestedscroll.nestedScroll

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
        androidx.compose.runtime.CompositionLocalProvider(LocalTabPager provides state) {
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
}

/** The tab pager, for content inside a page that scrolls sideways itself. */
val LocalTabPager = androidx.compose.runtime.staticCompositionLocalOf<PagerState?> { null }

/**
 * For sideways-scrolling content inside a tab (put it before `horizontalScroll`): once the content
 * has scrolled as far as it goes, the rest of the swipe moves the tabs, and letting go settles on a page.
 */
@Composable
fun Modifier.handOffToPager(): Modifier {
    val pager = LocalTabPager.current ?: return this
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val conn = remember(pager) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            private fun moving() = abs(pager.currentPageOffsetFraction) > 0.001f
            private fun feed(dx: Float): Float = -pager.dispatchRawDelta(-dx)

            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource) =
                // While the tabs are part-way turned, they take the swipe first (so turning back works).
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && moving())
                    androidx.compose.ui.geometry.Offset(feed(available.x), 0f)
                else androidx.compose.ui.geometry.Offset.Zero

            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ) = if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.x != 0f)
                androidx.compose.ui.geometry.Offset(feed(available.x), 0f)
            else androidx.compose.ui.geometry.Offset.Zero

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (!moving()) return androidx.compose.ui.unit.Velocity.Zero
                val pos = pager.currentPage + pager.currentPageOffsetFraction
                val target = when {
                    available.x < -500f -> kotlin.math.ceil(pos)
                    available.x > 500f -> floor(pos)
                    else -> kotlin.math.round(pos)
                }.toInt().coerceIn(0, pager.pageCount - 1)
                scope.launch { pager.animateScrollToPage(target, animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f)) }
                return available
            }
        }
    }
    return this.nestedScroll(conn)
}

/**
 * The tab bar. The highlight follows the pages as you swipe and stretches between tabs: its
 * leading edge runs ahead and its trailing edge catches up, like a drop of ink.
 */
@Composable
fun StretchTabBar(state: PagerState, items: List<Pair<String, ImageVector>>, onSelect: (Int) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val shape = RoundedCornerShape(32.dp)
    Column(Modifier.navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(68.dp)
                .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .glass(shape).background(Astra.Bg.copy(alpha = 0.40f))
                // A thin rim of light along the top edge, like the lip of a glass.
                .drawWithContent {
                    drawContent()
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent)),
                        Offset(size.width * 0.12f, 1.dp.toPx()), Offset(size.width * 0.88f, 1.dp.toPx()), 1.dp.toPx(),
                    )
                },
        ) {
            val slot = maxWidth / items.size
            val pos = state.currentPage + state.currentPageOffsetFraction
            val base = floor(pos)
            val f = pos - base
            // Easing per edge gives the stretch.
            val left = base + f * f
            val right = base + 1f + (2 * f - f * f)
            val pad = 4.dp
            val lens = RoundedCornerShape(24.dp)
            // The active tab sits in a lens of brighter glass that stretches as you swipe.
            Box(
                Modifier
                    .offset(x = slot * left + pad, y = 6.dp)
                    .width(slot * (right - left) - pad * 2)
                    .height(56.dp)
                    .clip(lens)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f))))
                    .border(1.dp, GlassEdge, lens),
            )
            // Under it, a small amber light.
            Box(
                Modifier
                    .offset(x = slot * ((left + right) / 2f) - 9.dp, y = 58.dp)
                    .size(18.dp, 3.dp)
                    .shadow(6.dp, CircleShape, ambientColor = Astra.Signal, spotColor = Astra.Signal)
                    .clip(CircleShape)
                    .background(Astra.Signal),
            )
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, (label, icon) ->
                    val near = 1f - abs(pos - i).coerceIn(0f, 1f)
                    val tint = androidx.compose.ui.graphics.lerp(Astra.Muted, Astra.Text, near)
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(remember { MutableInteractionSource() }, indication = null) {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                onSelect(i)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.height(12.dp))
                        Icon(
                            icon, label, tint = tint,
                            modifier = Modifier.size(23.dp).graphicsLayer { val s = 1f + 0.1f * near; scaleX = s; scaleY = s },
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(label, color = tint, fontSize = 11.sp, maxLines = 1, fontWeight = if (near > 0.5f) FontWeight.Medium else FontWeight.Normal)
                    }
                }
            }
        }
    }
}
