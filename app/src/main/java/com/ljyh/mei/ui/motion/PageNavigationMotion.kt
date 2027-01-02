package com.ljyh.mei.ui.motion

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigationevent.NavigationEvent
import com.ljyh.mei.constants.PageTransitionSpeed
import com.ljyh.mei.constants.PageTransitionStyle
import com.ljyh.mei.constants.PredictiveBackStyle
import com.ljyh.mei.ui.component.navigation.isMainDestination

internal data class PageTransitionSpec(val style: PageTransitionStyle, val durationMillis: Int)

/** Peer tabs have no forward/back hierarchy. Detail routes, including collections, do. */
internal fun resolvePageTransition(
    fromRoute: String?,
    toRoute: String?,
    style: PageTransitionStyle,
    speed: PageTransitionSpeed,
): PageTransitionSpec {
    val effectiveStyle = when {
        fromRoute == null || toRoute == null -> PageTransitionStyle.None
        style == PageTransitionStyle.Slide && fromRoute.isMainDestination() && toRoute.isMainDestination() -> PageTransitionStyle.Fade
        else -> style
    }
    val duration = when (effectiveStyle) {
        PageTransitionStyle.Slide -> speed.slideMillis
        PageTransitionStyle.Fade -> speed.fadeMillis
        PageTransitionStyle.None -> 0
    }
    return PageTransitionSpec(effectiveStyle, duration)
}

/** One host-level policy keeps both sides of a navigation transition in sync. */
class PageNavigationMotion(
    private val style: PageTransitionStyle,
    private val speed: PageTransitionSpeed,
    private val predictiveStyle: PredictiveBackStyle = PredictiveBackStyle.Slide,
) {
    val isNone: Boolean get() = style == PageTransitionStyle.None
    /** 跟手进度由 SeekableTransitionState.seekTo 驱动，线性插值让画面 1:1 跟随手指。 */
    private inline fun <reified T> followFinger() =
        tween<T>(durationMillis = 300, easing = LinearEasing)

    private fun spec(scope: AnimatedContentTransitionScope<NavBackStackEntry>) = resolvePageTransition(
        scope.initialState.destination.route, scope.targetState.destination.route, style, speed,
    )

    fun enter(scope: AnimatedContentTransitionScope<NavBackStackEntry>, isPop: Boolean = false): EnterTransition {
        val spec = spec(scope)
        return with(scope) {
            when (spec.style) {
                PageTransitionStyle.None -> EnterTransition.None
                PageTransitionStyle.Fade -> fadeIn(tween(spec.durationMillis))
                PageTransitionStyle.Slide -> slideIntoContainer(
                    towards = if (isPop) AnimatedContentTransitionScope.SlideDirection.End else AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(spec.durationMillis, easing = FastOutSlowInEasing),
                    initialOffset = { if (isPop) it / 4 else it },
                )
            }
        }
    }

    fun exit(scope: AnimatedContentTransitionScope<NavBackStackEntry>, isPop: Boolean = false): ExitTransition {
        val spec = spec(scope)
        return with(scope) {
            when (spec.style) {
                PageTransitionStyle.None -> ExitTransition.None
                PageTransitionStyle.Fade -> fadeOut(tween(spec.durationMillis))
                PageTransitionStyle.Slide -> slideOutOfContainer(
                    towards = if (isPop) AnimatedContentTransitionScope.SlideDirection.End else AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(spec.durationMillis, easing = FastOutSlowInEasing),
                    targetOffset = { if (isPop) it else it / 4 },
                )
            }
        }
    }

    /** 预测性返回：下层页轻微视差 + 缩放淡入，形成层次感。 */
    fun predictiveEnter(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        swipeEdge: Int,
    ): EnterTransition = with(scope) {
        val sign = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1f else 1f
        when (predictiveStyle) {
            PredictiveBackStyle.Off -> enter(scope, isPop = true)
            PredictiveBackStyle.Slide -> slideInHorizontally(
                animationSpec = followFinger<IntOffset>(),
                initialOffsetX = { (sign * it / 20f).toInt() },
            ) + scaleIn(initialScale = 0.94f, animationSpec = followFinger<Float>()) +
                fadeIn(animationSpec = followFinger<Float>())
            PredictiveBackStyle.Classic -> scaleIn(initialScale = 0.96f, animationSpec = followFinger<Float>()) +
                fadeIn(animationSpec = followFinger<Float>())
            PredictiveBackStyle.Zoom -> scaleIn(initialScale = 0.90f, animationSpec = followFinger<Float>()) +
                fadeIn(animationSpec = followFinger<Float>())
        }
    }

    /** 预测性返回：当前页顺着起手边缘向侧边滑出，替换 AndroidX 默认 scaleOut(0.7f) 向中心缩小。 */
    fun predictiveExit(
        scope: AnimatedContentTransitionScope<NavBackStackEntry>,
        swipeEdge: Int,
    ): ExitTransition = with(scope) {
        val sign = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1f else 1f
        when (predictiveStyle) {
            PredictiveBackStyle.Off -> exit(scope, isPop = true)
            PredictiveBackStyle.Slide -> slideOutHorizontally(
                animationSpec = followFinger<IntOffset>(),
                targetOffsetX = { (sign * it * 3f / 4f).toInt() },
            ) + fadeOut(targetAlpha = 0.35f, animationSpec = followFinger<Float>())
            PredictiveBackStyle.Classic -> slideOutHorizontally(
                animationSpec = followFinger<IntOffset>(),
                targetOffsetX = { (sign * it / 8f).toInt() },
            ) + scaleOut(targetScale = 0.94f, animationSpec = followFinger<Float>()) +
                fadeOut(targetAlpha = 0.45f, animationSpec = followFinger<Float>())
            PredictiveBackStyle.Zoom -> scaleOut(targetScale = 0.86f, animationSpec = followFinger<Float>()) +
                fadeOut(targetAlpha = 0.25f, animationSpec = followFinger<Float>())
        }
    }
}