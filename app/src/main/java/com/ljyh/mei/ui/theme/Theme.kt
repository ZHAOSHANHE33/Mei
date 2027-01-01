package com.ljyh.mei.ui.theme

import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.pow
import androidx.compose.ui.unit.sp
import com.ljyh.mei.constants.AppearanceMode
import com.materialkolor.DynamicMaterialTheme

internal val LocalMeiDarkTheme = compositionLocalOf { false }

/** 当前全局外观模式；由 MeiApp 在根部提供。 */
val LocalMeiAppearanceMode = staticCompositionLocalOf { AppearanceMode.LiquidGlass }

/**
 * 连续曲率圆角（squircle）：直边区段保持直线，角区用超椭圆 |x/r|^n + |y/r|^n = 1 的弧段过渡。
 * [smoothing] 越大曲线越「方」（0.55 对应 n≈3.9，接近 ColorOS/iOS 连续圆角的手感）。
 */
class SquircleShape(
    private val cornerRadius: Dp,
    private val smoothing: Float = 0.55f,
) : CornerBasedShape(
    topStart = CornerSize(cornerRadius),
    topEnd = CornerSize(cornerRadius),
    bottomEnd = CornerSize(cornerRadius),
    bottomStart = CornerSize(cornerRadius),
) {
    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        if (topStart <= 0f && topEnd <= 0f && bottomEnd <= 0f && bottomStart <= 0f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val n = 2f + smoothing.coerceIn(0f, 1f) * 3.5f
        val path = Path().apply {
            moveTo(topStart, 0f)
            lineTo(size.width - topEnd, 0f)
            drawCorner(this, Offset(size.width, 0f), Offset(-1f, 0f), Offset(0f, 1f), topEnd, n)
            lineTo(size.width, size.height - bottomEnd)
            drawCorner(this, Offset(size.width, size.height), Offset(0f, -1f), Offset(-1f, 0f), bottomEnd, n)
            lineTo(bottomStart, size.height)
            drawCorner(this, Offset(0f, size.height), Offset(1f, 0f), Offset(0f, -1f), bottomStart, n)
            lineTo(0f, topStart)
            drawCorner(this, Offset(0f, 0f), Offset(0f, 1f), Offset(1f, 0f), topStart, n)
            close()
        }
        return Outline.Generic(path)
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape {
        // 四角仍为同尺寸时保持 squircle；外部传入不同角尺寸时回退圆角保证类型兼容。
        val a = topStart as? SquircleCornerSize
        if (a != null && topEnd is SquircleCornerSize && bottomEnd is SquircleCornerSize &&
            bottomStart is SquircleCornerSize
        ) {
            return SquircleShape(a.dp, smoothing)
        }
        return RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)
    }

    /** 从进入侧（[inDir] 方向距角点 [radius]）过渡到离开侧（[outDir] 方向距角点 [radius]）。 */
    private fun drawCorner(
        path: Path,
        corner: Offset,
        inDir: Offset,
        outDir: Offset,
        radius: Float,
        n: Float,
    ) {
        val segments = 16
        for (i in 1..segments) {
            val t = i.toFloat() / segments
            val alongOut = radius * t
            val alongIn = radius * pow(1f - pow(t, n), 1f / n)
            path.lineTo(
                corner.x + inDir.x * alongIn + outDir.x * alongOut,
                corner.y + inDir.y * alongIn + outDir.y * alongOut,
            )
        }
    }
}

/** 标记类：记住构造 squircle 时用的 Dp 半径，copy 时还原。 */
private class SquircleCornerSize(val dp: Dp) : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float = dp.value * density.density
}

/** ColorOS 凝光模式的全局形状：与液态玻璃同半径，但换成连续曲率。 */
private val MeiColorOSShapes = Shapes(
    extraSmall = SquircleShape(8.dp),
    small = SquircleShape(12.dp),
    medium = SquircleShape(18.dp),
    large = SquircleShape(24.dp),
    extraLarge = SquircleShape(32.dp),
)

private fun meiShapes(mode: AppearanceMode): Shapes =
    if (mode == AppearanceMode.ColorOS) MeiColorOSShapes else MeiShapes

/** Stable reading surfaces; artwork and interactive roles retain the dynamic accent. */
internal fun meiColorScheme(accent: ColorScheme, dark: Boolean): ColorScheme {
    val ink = if (dark) Color(0xFFF1F3F7) else Color(0xFF20242C)
    fun neutral(light: Long, night: Long) = lerp(
        Color(if (dark) night else light), accent.primary, if (dark) 0.025f else 0.018f,
    )
    val background = neutral(0xFFF4F6F9, 0xFF101218)
    val low = neutral(0xFFFFFFFF, 0xFF191D25)
    val high = neutral(0xFFFFFFFF, 0xFF272D38)
    return accent.copy(
        background = background,
        onBackground = ink,
        surface = background,
        onSurface = ink,
        surfaceDim = neutral(0xFFE5E8EE, 0xFF0D1015),
        surfaceBright = high,
        surfaceContainerLowest = neutral(0xFFFFFFFF, 0xFF0D1015),
        surfaceContainerLow = low,
        surfaceContainer = neutral(0xFFF9FAFC, 0xFF20252F),
        surfaceContainerHigh = high,
        surfaceContainerHighest = neutral(0xFFE9EDF3, 0xFF303744),
        surfaceVariant = neutral(0xFFE9EDF3, 0xFF303744),
        onSurfaceVariant = if (dark) Color(0xFFADB7C7) else Color(0xFF5B6473),
        outline = if (dark) Color(0xFF8994A5) else Color(0xFF737D8D),
        outlineVariant = if (dark) Color(0xFF39414F) else Color(0xFFDCE2EB),
        surfaceTint = Color.Transparent,
        secondaryContainer = lerp(low, accent.primary, if (dark) 0.20f else 0.10f),
        onSecondaryContainer = ink,
        inverseSurface = if (dark) Color(0xFFE9EDF3) else Color(0xFF282E39),
        inverseOnSurface = if (dark) Color(0xFF20242C) else Color(0xFFF1F3F7),
    )
}

val MeiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private fun text(size: Int, height: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontSize = size.sp, lineHeight = height.sp, fontWeight = weight, letterSpacing = 0.sp,
)

private val MeiTypography = Typography(
    displayLarge = text(52, 60, FontWeight.Bold),
    displayMedium = text(42, 50, FontWeight.Bold),
    displaySmall = text(34, 42, FontWeight.Bold),
    headlineLarge = text(30, 38, FontWeight.Bold),
    headlineMedium = text(26, 34, FontWeight.Bold),
    headlineSmall = text(22, 30, FontWeight.SemiBold),
    titleLarge = text(20, 28, FontWeight.SemiBold),
    titleMedium = text(16, 24, FontWeight.SemiBold),
    titleSmall = text(14, 20, FontWeight.SemiBold),
    bodyLarge = text(16, 24),
    bodyMedium = text(14, 21),
    bodySmall = text(12, 18),
    labelLarge = text(14, 20, FontWeight.SemiBold),
    labelMedium = text(12, 18, FontWeight.Medium),
    labelSmall = text(11, 16, FontWeight.Medium),
)

@Composable
fun MusicTheme(
    seedColor: Color,
    isDark: Boolean = isSystemInDarkTheme(),
    appearanceMode: AppearanceMode = AppearanceMode.LiquidGlass,
    content: @Composable () -> Unit,
) {
    DynamicMaterialTheme(
        seedColor = seedColor,
        isDark = isDark,
        animate = true,
        animationSpec = tween(400),
        typography = MeiTypography,
        shapes = meiShapes(appearanceMode),
    ) {
        MusicThemeContent(isDark = isDark, appearanceMode = appearanceMode, content = content)
    }
}

@Composable
private fun MusicThemeContent(
    isDark: Boolean,
    appearanceMode: AppearanceMode,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = meiColorScheme(MaterialTheme.colorScheme, isDark),
        shapes = meiShapes(appearanceMode),
        typography = MeiTypography,
    ) {
        CompositionLocalProvider(
            LocalMeiDarkTheme provides isDark,
            LocalMeiAppearanceMode provides appearanceMode,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            content = content,
        )
    }
}
