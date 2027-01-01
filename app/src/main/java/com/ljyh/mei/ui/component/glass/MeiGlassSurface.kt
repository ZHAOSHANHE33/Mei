package com.ljyh.mei.ui.component.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiGlassPanelDefaults
import com.itos.coui.effect.couiGlassPanel
import com.itos.coui.shape.CouiShape
import com.ljyh.mei.constants.AppearanceMode
import com.ljyh.mei.ui.theme.LocalMeiAppearanceMode
import com.ljyh.mei.ui.theme.SquircleShape
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass

val LocalMeiHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalMeiGlassEnabled = staticCompositionLocalOf { false }

/**
 * COUI 玻璃面板的页面正文采样源。COUI 自带的 LocalCouiBackdrop 是 internal 的，
 * 这里用自己的桥接 local 在根部提供，MeiGlassSurface 显式传给 couiGlassPanel。
 */
val LocalMeiCouiBackdrop = staticCompositionLocalOf<CouiBackdrop?> { null }
/**
 * COUI 规定玻璃面板（backdrop 消费者）不得位于采样源子树内（"该子树不得采样自身"），
 * 违反时厂商 shader 渲染管线直接崩溃。页面内容根节点（MeiAppPages/TabletAppPages）
 * 是 couiBackdrop 的采样源，其内部的玻璃浮层必须标记并回退 Haze/实色；
 * 底栏、迷你播放条、搜索浮层在采样源之外，可安全使用 COUI 凝光。
 */
val LocalMeiInsideCouiSampled = staticCompositionLocalOf { false }
/** Artwork pages may provide a verified foreground independent of the app's theme mode. */
val LocalMeiChromeContentColor = staticCompositionLocalOf<Color?> { null }

@Composable
fun meiGlassContentColor(secondary: Boolean = false): Color =
    LocalMeiChromeContentColor.current ?: LocalMeiGlassAppearance.current.contentColor(
        MaterialTheme.colorScheme, secondary, liveGlass = LocalMeiGlassEnabled.current,
    )

@Composable
fun meiGlassAccentColor(): Color {
    val appearance = LocalMeiGlassAppearance.current
    val colors = MaterialTheme.colorScheme
    val live = LocalMeiGlassEnabled.current
    return remember(appearance, colors, live) { appearance.accentColor(colors, live) }
}

/** Shared chrome: liquid optics when available, otherwise an opaque tonal surface. */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun MeiGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = if (LocalMeiAppearanceMode.current == AppearanceMode.ColorOS) {
        // 凝光模式：连续曲率圆角。Haze 光学目前仅支持 RoundedCornerShape，
        // 因此浮层回退为实色凝光表面（squircle 裁切），与 ColorOS 原生浮层观感一致。
        SquircleShape(24.dp)
    } else {
        RoundedCornerShape(24.dp)
    },
    hazeState: HazeState? = LocalMeiHazeState.current,
    tintColor: Color? = null,
    solidColor: Color? = null,
    shadowElevation: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalMeiGlassAppearance.current.normalized()
    val dark = colors.surface.luminance() < 0.5f
    // 凝光模式下把胶囊/圆形浮层换成连续曲率版本（Haze 光学仅支持 RoundedCornerShape，
    // squircle 浮层自动回退为实色凝光表面，与 ColorOS 原生浮层观感一致）。
    val clipShape = if (LocalMeiAppearanceMode.current == AppearanceMode.ColorOS && shape === CircleShape) {
        SquircleShape(50)
    } else {
        shape
    }
    val roundedShape = clipShape as? RoundedCornerShape
    // ColorOS 凝光 + 玻璃开启：使用 COUI-Kit 原生玻璃面板（CouiBackdrop 采样 + 厂商 shader 材质）。
    val couiBackdrop = LocalMeiCouiBackdrop.current
    val couiRenderer = if (Build.VERSION.SDK_INT >= 34) {
        remember { runCatching { CouiFloatingRenderer.standalone() }.getOrNull() }
    } else {
        null
    }
    val couiLive = LocalMeiAppearanceMode.current == AppearanceMode.ColorOS &&
        couiBackdrop != null && couiRenderer != null &&
        !LocalMeiInsideCouiSampled.current
    android.util.Log.d(
        "MeiGlass",
        "surface path=${if (couiLive) "coui" else "legacy"} mode=${LocalMeiAppearanceMode.current} " +
            "glass=${LocalMeiGlassEnabled.current} backdrop=${couiBackdrop != null} " +
            "renderer=${couiRenderer != null} sdk=${Build.VERSION.SDK_INT}",
    )
    if (couiLive) {
        // COUI 玻璃材质的圆角半径会原样进入厂商 shader。胶囊/圆形浮层的占位半径
        // (1000dp) 会让 shader 归一化产生异常导致崩溃，必须钳制到安全范围。
        // 轮廓由 createOutline 自行钳制到短边一半，圆形浮层仍呈现为全圆，观感不变。
        val couiMaxRadius = 28.dp
        val couiShape = remember(clipShape) {
            val radius = when {
                clipShape === CircleShape -> couiMaxRadius
                clipShape is SquircleShape -> minOf(clipShape.cornerRadiusDp, couiMaxRadius)
                else -> couiMaxRadius
            }
            CouiShape(radius)
        }
        // 凝光材质染色：有封面时用净化后的封面主色做 themeTint，没有封面回落主题主色。
        // 不传 themeTint 时 COUI 默认材质是中性灰（LUMINOSITY 灰层 + 灰 Overlay），
        // 叠在浅色页面上就是一片「灰蒙蒙」，也看不出和液态玻璃的区别。
        val couiTint = normalizeCoverAccent(MeiCoverTint.seed, dark) ?: colors.primary
        val couiMaterial = CouiGlassPanelDefaults.material(dark = dark, themeTint = couiTint)
        Box(
            modifier = modifier.couiGlassPanel(
                backdrop = couiBackdrop!!,
                renderer = couiRenderer!!,
                dark = dark,
                shape = couiShape,
                material = couiMaterial,
            ),
        ) {
            CompositionLocalProvider(LocalContentColor provides meiGlassContentColor()) { content() }
        }
        return
    }
    val opticsAvailable = appearance.usesOptics(LocalMeiGlassEnabled.current && Build.VERSION.SDK_INT >= 33)
    val glassStyle = remember(appearance, roundedShape, dark, opticsAvailable) {
        if (!opticsAvailable) return@remember null
        roundedShape?.let { resolvedShape ->
            // Keep Clear's complete lighting, edge and optical response, rather than drawing
            // a narrow refractive outline over a mostly opaque frosted surface.
            GlassStyle.clear.then {
                shape(resolvedShape)
                tint(Color.Transparent)
                optics {
                    copy(
                        blurRadius = OpticalSizeValue.Fixed(appearance.blur.dp),
                        refractionStrength = appearance.refraction,
                        refractionHeightFraction = 0.35f,
                        refractionDisplacement = 56.dp,
                        refractionProfile = RefractionProfile.Edge(28.dp),
                    )
                }
                specularIntensity(appearance.highlight * if (dark) 0.42f / 0.55f else 1f)
                ambientResponse(if (dark) 0.22f else 0.42f)
                edgeShadow(Color.Black.copy(alpha = if (dark) 0.25f else 0.10f))
                // Compress backdrop extremes before the neutral tint, keeping album imagery
                // visible without letting its contrast compete with the foreground.
                whitePoint(if (dark) -0.22f else 0.20f)
                contrast(-0.12f)
                chromaMultiplier(appearance.saturation * if (dark) 1f else 1.05f)
            }
        }
    }
    val live = opticsAvailable && hazeState != null && glassStyle != null
    val tint = if (live) (tintColor ?: colors.surfaceContainerLow).copy(alpha = appearance.tintOpacity(true))
        else (solidColor ?: colors.surfaceContainer).copy(alpha = 1f)
    Box(modifier = modifier.shadow(if (live) 0.dp else shadowElevation, clipShape, clip = false).clip(clipShape)) {
        if (live) {
            Box(Modifier.matchParentSize().hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = glassStyle,
                performanceMode = HazePerformanceMode.Default,
                expandLayerBounds = true,
            ))
        }
        // Tint and optical effects never filter the foreground glyphs or text.
        Box(Modifier.matchParentSize().background(tint))
        CompositionLocalProvider(LocalContentColor provides meiGlassContentColor()) { content() }
    }
}
