package com.ljyh.mei.ui.app

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.ljyh.mei.constants.CoverTransitionEnabledKey
import com.ljyh.mei.constants.PageTransitionSpeed
import com.ljyh.mei.constants.PageTransitionSpeedKey
import com.ljyh.mei.ui.component.glass.LocalMeiCouiBackdrop
import com.ljyh.mei.ui.motion.LocalMeiCoverDurationMillis
import com.ljyh.mei.ui.motion.LocalMeiCoverTransitionEnabled
import com.ljyh.mei.ui.motion.LocalMeiSharedTransitionScope
import com.ljyh.mei.ui.motion.PageNavigationMotion
import com.ljyh.mei.ui.motion.rememberReducedMotion
import com.ljyh.mei.ui.screen.navigationBuilder
import com.ljyh.mei.utils.preferences.rememberEnumPreference
import com.ljyh.mei.utils.preferences.rememberPreference

/** Inputs change with the chrome; the movable host retains its own page composition. */
@OptIn(ExperimentalMaterial3Api::class)
internal data class MeiAppPagesSpec(
    val navController: NavHostController,
    val startDestination: String,
    val pageMotion: PageNavigationMotion,
    val scrollBehavior: TopAppBarScrollBehavior,
    val pages: MeiPageContent,
    val modifier: Modifier,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MeiAppPages(
    appState: MeiAppState,
    pageMotion: PageNavigationMotion,
    scrollBehavior: TopAppBarScrollBehavior,
    pages: MeiPageContent,
    modifier: Modifier = Modifier,
) {
    appState.pageHost(MeiAppPagesSpec(appState.navController, appState.startDestination,
        pageMotion, scrollBehavior, pages, modifier))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MeiAppPageHost(spec: MeiAppPagesSpec) = with(spec) {
    val coverTransitionEnabled by rememberPreference(CoverTransitionEnabledKey, true)
    val sharedCoverEnabled = coverTransitionEnabled && !rememberReducedMotion()
    val pageSpeed by rememberEnumPreference(PageTransitionSpeedKey, PageTransitionSpeed.Standard)
    // 快速 240ms / 标准 360ms / 舒缓 480ms，在宿主处计算一次供所有封面共享。
    val coverDurationMillis = when (pageSpeed) {
        PageTransitionSpeed.Fast -> 240
        PageTransitionSpeed.Standard -> 360
        PageTransitionSpeed.Relaxed -> 480
    }
    pages.PageHost(navController, modifier) { hostModifier ->
        // 始终保留共享元素宿主，开关只切换行为，避免切换设置时重建整个 NavHost。
        SharedTransitionLayout(modifier = hostModifier) {
            CompositionLocalProvider(
                LocalMeiSharedTransitionScope provides this,
                LocalMeiCoverTransitionEnabled provides sharedCoverEnabled,
                LocalMeiCoverDurationMillis provides coverDurationMillis,
            ) {
                // COUI Menu 的玻璃材质需要菜单窗口能采样页面背景；把宿主已有的 backdrop
                // 提供给菜单，避免下拉菜单退化成不透明白底。
                ProvideCouiMenuBackdrop(LocalMeiCouiBackdrop.current) {
                    MeiNavHost(spec = spec, modifier = Modifier.fillMaxSize(), sharedCoverEnabled = sharedCoverEnabled)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeiNavHost(spec: MeiAppPagesSpec, modifier: Modifier, sharedCoverEnabled: Boolean) = with(spec) {
    // 切换样式为「无动画」时，仍给共享元素留一个极短的父过渡窗口，
    // 否则封面连贯过渡会因进出场时长为 0 而退化成瞬间落位。
    val noneMotionEnter: EnterTransition = if (sharedCoverEnabled && pageMotion.isNone) fadeIn(tween(1)) else EnterTransition.None
    val noneMotionExit: ExitTransition = if (sharedCoverEnabled && pageMotion.isNone) fadeOut(tween(1)) else ExitTransition.None
    NavHost(
        modifier = modifier,
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            when {
                pages.useImmediateTransition(navController, initialState.destination.route, targetState.destination.route) -> EnterTransition.None
                pageMotion.isNone -> noneMotionEnter
                else -> pageMotion.enter(this)
            }
        },
        exitTransition = {
            when {
                pages.useImmediateTransition(navController, initialState.destination.route, targetState.destination.route) -> ExitTransition.None
                pageMotion.isNone -> noneMotionExit
                else -> pageMotion.exit(this)
            }
        },
        popEnterTransition = {
            when {
                pages.useImmediateTransition(navController, initialState.destination.route, targetState.destination.route) -> EnterTransition.None
                pageMotion.isNone -> noneMotionEnter
                else -> pageMotion.enter(this, isPop = true)
            }
        },
        popExitTransition = {
            when {
                pages.useImmediateTransition(navController, initialState.destination.route, targetState.destination.route) -> ExitTransition.None
                pageMotion.isNone -> noneMotionExit
                else -> pageMotion.exit(this, isPop = true)
            }
        },
        predictivePopEnterTransition = { swipeEdge -> pageMotion.predictiveEnter(this, swipeEdge) },
        predictivePopExitTransition = { swipeEdge -> pageMotion.predictiveExit(this, swipeEdge) },
        builder = { navigationBuilder(navController, scrollBehavior, pages) },
    )
}

/** A single owner for page composition when its chrome container moves across window layouts. */
@Composable
internal fun rememberMeiPageHost(
    renderer: @Composable (MeiAppPagesSpec) -> Unit = { MeiAppPageHost(it) },
): @Composable (MeiAppPagesSpec) -> Unit {
    val current by rememberUpdatedState(renderer)
    return remember { movableContentOf<MeiAppPagesSpec> { current(it) } }
}
