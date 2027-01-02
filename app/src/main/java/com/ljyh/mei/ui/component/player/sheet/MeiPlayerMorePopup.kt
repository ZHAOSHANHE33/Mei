package com.ljyh.mei.ui.component.player.sheet

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.ljyh.mei.ui.component.glass.LocalMeiInsideCouiSampled
import com.ljyh.mei.ui.component.glass.MeiCoverTint
import com.ljyh.mei.ui.component.glass.MeiGlassSurface
import com.ljyh.mei.ui.component.glass.normalizeCoverAccent
import com.ljyh.mei.ui.theme.SquircleShape
import kotlin.math.roundToInt

/**
 * 锚定在播放页「更多」按钮附近的悬浮玻璃菜单（对齐 RawS-Music / 图3）：
 * 不从屏幕底部起整片弹层，而是在按钮右下角位置弹出圆角毛玻璃面板，
 * 顶部三快捷按钮 + 分组操作列表，配色随当前封面主色变化。
 */
@Composable
fun MeiPlayerMorePopup(
    anchor: IntRect,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }.roundToInt()
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }.roundToInt()
    val marginPx = with(density) { 16.dp.toPx() }.roundToInt()
    val gapPx = with(density) { 12.dp.toPx() }.roundToInt()
    val popupWidthDp = minOf(360.dp, config.screenWidthDp.dp - 32.dp)
    val popupHeightDp = minOf(560.dp, config.screenHeightDp.dp - 160.dp)
    val popupWidth = with(density) { popupWidthDp.toPx() }.roundToInt()
    val popupHeight = with(density) { popupHeightDp.toPx() }.roundToInt()

    val provider = object : PopupPositionProvider {
        override fun calculatePosition(
            anchorBounds: IntRect,
            windowSize: IntSize,
            layoutDirection: LayoutDirection,
            popupContentSize: IntSize,
        ): IntOffset {
            val width = popupContentSize.width.coerceIn(1, (windowSize.width - marginPx * 2).coerceAtLeast(1))
            val height = popupContentSize.height.coerceIn(1, (windowSize.height - marginPx * 2).coerceAtLeast(1))
            // 右下角按钮触发时，面板右边缘略超出按钮，向上展开，避免盖住底部控制栏。
            val desiredRight = anchor.right + gapPx
            val x = (desiredRight - width).coerceIn(marginPx, (windowSize.width - width - marginPx).coerceAtLeast(marginPx))
            val desiredBottom = anchor.top - gapPx
            val y = (desiredBottom - height).coerceIn(marginPx, (windowSize.height - height - marginPx).coerceAtLeast(marginPx))
            return IntOffset(x, y)
        }
    }
    Popup(
        onDismissRequest = onDismiss,
        popupPositionProvider = provider,
        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        CompositionLocalProvider(LocalMeiInsideCouiSampled provides false) {
            MeiGlassSurface(
                modifier = Modifier.width(popupWidthDp).height(popupHeightDp),
                shape = SquircleShape(28.dp),
                // 固定深色磨砂 + 压暗的封面色相：浅色封面下白字也能清晰可读，
                // 高不透明度避免背后的封面文字/歌词穿透出来。
                couiDarkOverride = true,
                couiTintOverride = anchoredPopupTint(),
                couiAlpha = 0.96f,
            ) {
                // 图3 的悬浮菜单在深色彩色玻璃上是白色前景，局部覆盖颜色角色而不影响外部页面。
                val scheme = MaterialTheme.colorScheme
                MaterialTheme(
                    colorScheme = scheme.copy(
                        onSurface = Color.White,
                        onSurfaceVariant = Color.White.copy(alpha = 0.86f),
                        surface = Color.Transparent,
                        surfaceVariant = Color.Transparent,
                        surfaceContainer = Color.Transparent,
                        surfaceContainerLowest = Color.Transparent,
                        surfaceContainerLow = Color.Transparent,
                        surfaceContainerHigh = Color.White.copy(alpha = 0.14f),
                        surfaceContainerHighest = Color.White.copy(alpha = 0.18f),
                        outlineVariant = Color.White.copy(alpha = 0.22f),
                    ),
                ) {
                    CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun anchoredPopupTint(): Color {
    val colors = MaterialTheme.colorScheme
    val seed = normalizeCoverAccent(MeiCoverTint.seed, dark = true) ?: colors.primary
    // 保留封面色相但压暗到深色磨砂，确保白色文字在任意浅色封面上都有足够对比度。
    return lerp(seed, Color.Black, 0.62f)
}
