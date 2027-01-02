package com.ljyh.mei.ui.motion

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** 由 MeiAppPageHost 在开启「封面连贯过渡」时提供；不在导航页面内时为 null。 */
internal val LocalMeiSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** 每个导航目的地各自暴露自己的 AnimatedVisibilityScope，供 sharedElement 绑定生命周期。 */
internal val LocalMeiDestinationVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** 当前是否允许封面连贯过渡（设置开关 + 未开启系统减弱动态效果）。 */
internal val LocalMeiCoverTransitionEnabled = staticCompositionLocalOf { false }

/** 由宿主按「动画速度」计算一次，避免每张卡片各自订阅 DataStore。 */
internal val LocalMeiCoverDurationMillis = staticCompositionLocalOf { 360 }

internal fun playlistCoverSharedKey(id: Long): String = "playlist-cover:$id"

internal fun playlistCoverSharedKey(id: String?): String? =
    id?.trim()?.toLongOrNull()?.let(::playlistCoverSharedKey)

/** 系统「移除动画」/开发者选项里把动画时长缩放设为 0 时，与 md3music 一致降级为不飞行。 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * 共享元素封面：列表卡片与详情封面使用同一个 key 时，导航转场期间封面会从列表位置
 * 连贯飞行到详情位置。未开启开关、不在导航目的地内或 key 为空时原样返回。
 */
@Composable
internal fun Modifier.meiSharedCover(
    key: String?,
    clipShape: Shape = RoundedCornerShape(16.dp),
): Modifier {
    if (key.isNullOrBlank() || !LocalMeiCoverTransitionEnabled.current) return this
    val sharedScope = LocalMeiSharedTransitionScope.current ?: return this
    val visibilityScope = LocalMeiDestinationVisibilityScope.current ?: return this
    // 封面飞行跟随「动画速度」：快速 240ms / 标准 360ms / 舒缓 480ms，避免快速模式下封面慢半拍。
    val durationMillis = LocalMeiCoverDurationMillis.current
    val boundsTransform = remember(durationMillis) {
        BoundsTransform { _, _ -> tween<Rect>(durationMillis = durationMillis, easing = FastOutSlowInEasing) }
    }
    return with(sharedScope) {
        this@meiSharedCover.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibilityScope,
            boundsTransform = boundsTransform,
            clipInOverlayDuringTransition = OverlayClip(clipShape),
        )
    }
}
