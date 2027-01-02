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
 * 连续曲率圆角（squircle）：直边区段保持直线，角区用曲率渐变曲线过渡（两端曲率为 0，与直边连续）。
 * [smoothing] 越大曲线越「方」（0.55 对应 m≈3.9，接近 ColorOS/iOS 连续圆角的手感）。
 *
 * 半径支持两种规格：固定 [Dp]（对应 RoundedCornerShape(dp)），或百分比（对应 CircleShape /
 * RoundedCornerShape(50) 的胶囊形态，半径 = 短边一半）。
 */
class SquircleShape private constructor(
    private val radiusSpec: SquircleRadius,
    private val smoothing: Float,
) : CornerBasedShape(
    topStart = SquircleCornerSize(radiusSpec),
    topEnd = SquircleCornerSize(radiusSpec),
    bottomEnd = SquircleCornerSize(radiusSpec),
    bottomStart = SquircleCornerSize(radiusSpec),
) {
    /** 凝光模式的圆角半径规格。 */
    sealed interface SquircleRadius {
        data class Fixed(val value: Dp) : SquircleRadius
        data class Percent(val percent: Int) : SquircleRadius
    }

    constructor(cornerRadius: Dp, smoothing: Float = 0.55f) : this(SquircleRadius.Fixed(cornerRadius), smoothing)

    /** 胶囊/圆形的连续曲率版本：[percent] 通常为 50（短边一半）。 */
    constructor(percentRadius: Int) : this(SquircleRadius.Percent(percentRadius), 0.55f)

    /** 供 COUI CouiShape 转换使用：固定半径直接给出；百分比规格返回超大半径（由消费方钳制为胶囊）。 */
    val cornerRadiusDp: Dp
        get() = when (val spec = radiusSpec) {
            is SquircleRadius.Fixed -> spec.value
            is SquircleRadius.Percent -> 1000.dp
        }

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        // 与 RoundedCornerShape 一致：圆角半径不超过短边的一半，
        // 否则小尺寸面板（如 24dp 圆角落在 40dp 高的胶囊上）角落曲线会画歪。
        val maxRadius = minOf(size.width, size.height).coerceAtLeast(0f) / 2f
        val ts = topStart.coerceIn(0f, maxRadius)
        val te = topEnd.coerceIn(0f, maxRadius)
        val be = bottomEnd.coerceIn(0f, maxRadius)
        val bs = bottomStart.coerceIn(0f, maxRadius)
        if (ts <= 0f && te <= 0f && be <= 0f && bs <= 0f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val m = 2f + smoothing.coerceIn(0f, 1f) * 3.5f
        val path = Path().apply {
            moveTo(ts, 0f)
            lineTo(size.width - te, 0f)
            drawCorner(this, Offset(size.width, 0f), Offset(-1f, 0f), Offset(0f, 1f), te, m)
            lineTo(size.width, size.height - be)
            drawCorner(this, Offset(size.width, size.height), Offset(0f, -1f), Offset(-1f, 0f), be, m)
            lineTo(bs, size.height)
            drawCorner(this, Offset(0f, size.height), Offset(1f, 0f), Offset(0f, -1f), bs, m)
            lineTo(0f, ts)
            drawCorner(this, Offset(0f, 0f), Offset(0f, 1f), Offset(1f, 0f), ts, m)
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
        // 四角仍为同规格时保持 squircle；外部传入不同角尺寸时回退圆角保证类型兼容。
        val a = topStart as? SquircleCornerSize
        if (a != null && topEnd is SquircleCornerSize && bottomEnd is SquircleCornerSize &&
            bottomStart is SquircleCornerSize
        ) {
            return SquircleShape(a.spec, smoothing)
        }
        return RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)
    }

    /**
     * 从进入侧切点（[inDir] 方向距角点 [radius]）过渡到离开侧切点（[outDir] 方向距角点 [radius]）。
     *
     * 归一化曲线 v = 1 - (1 - u^m)^(1/m)（u 为沿进入边的行程比例，v 为沿离开边的抬升比例）：
     * - m = 2 时退化为正圆弧；
     * - m > 2 时两端曲率为 0（与直边曲率连续），转向集中在角区中段——即连续曲率圆角。
     * 注意不能直接用超椭圆弧段 |x/r|^n+|y/r|^n=1：它在切点处垂直于边缘，会产生尖刺缺口。
     */
    private fun drawCorner(
        path: Path,
        corner: Offset,
        inDir: Offset,
        outDir: Offset,
        radius: Float,
        m: Float,
    ) {
        val segments = 24
        for (i in 0..segments) {
            val t = i.toFloat() / segments
            val alongIn = radius * (1f - t)
            val alongOut = radius * (1f - (1f - t.pow(m)).pow(1f / m))
            path.lineTo(
                corner.x + inDir.x * alongIn + outDir.x * alongOut,
                corner.y + inDir.y * alongIn + outDir.y * alongOut,
            )
        }
    }
}

/** 标记类：记住构造 squircle 时用的半径规格，copy 时还原。 */
private class SquircleCornerSize(val spec: SquircleShape.SquircleRadius) : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float = when (spec) {
        is SquircleShape.SquircleRadius.Fixed -> spec.value.value * density.density
        is SquircleShape.SquircleRadius.Percent ->
            minOf(shapeSize.width, shapeSize.height) * (spec.percent / 100f)
    }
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
