package com.ljyh.mei.ui.component.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.effect.CouiFloatingMaterial
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiFloatingShadow
import com.itos.coui.effect.CouiGlassPanelDefaults
import com.itos.coui.effect.couiGlassPanel
import com.itos.coui.shape.CouiShape
import com.ljyh.mei.constants.AppearanceMode
import com.ljyh.mei.constants.BottomBarCoverTintEnabledKey
import com.ljyh.mei.constants.CouiGlassTier
import com.ljyh.mei.constants.CouiGlassTierKey
import com.ljyh.mei.ui.theme.LocalMeiAppearanceMode
import com.ljyh.mei.ui.theme.SquircleShape
import com.ljyh.mei.utils.preferences.rememberEnumPreference
import com.ljyh.mei.utils.preferences.rememberPreference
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

/** 按 md3music 的凝光档位调校材质与投影：默认「中」= 一层浅投影 + 淡光晕，不压重底栏。 */
@Composable
private fun meiCouiGlassMaterial(
    dark: Boolean,
    tier: CouiGlassTier,
    tint: Color,
): Pair<CouiFloatingMaterial, CouiFloatingShadow> {
    val density = LocalDensity.current.density
    val baseMaterial = CouiGlassPanelDefaults.material(dark = dark, themeTint = tint)
    val baseShadow = CouiGlassPanelDefaults.shadow(dark, density, contourGlowEnabled = true)
    return when (tier) {
        CouiGlassTier.Low -> baseMaterial.copy(
            firstColor = Color(if (dark) 0x99222222 else 0xF0EEEEEE),
            secondColor = Color(if (dark) 0x55000000 else 0x12424242),
            edgeAlpha = if (dark) 0.45f else 0.10f,
            innerGlowAlpha = 0.05f,
            edgeWidthDp = 2f,
        ) to baseShadow.copy(
            elevation = 0f,
            color = Color.Transparent,
            causticColor = Color.White.copy(alpha = 0.06f),
        )
        CouiGlassTier.Medium -> baseMaterial.copy(
            firstColor = Color(if (dark) 0xA6363636 else 0xEDE3E3E3),
            secondColor = Color(if (dark) 0x660D0D0D else 0x1C5A5A5A),
            edgeAlpha = if (dark) 0.55f else 0.14f,
            innerGlowAlpha = 0.08f,
            edgeWidthDp = 2.5f,
            blurRadius = 100f,
        ) to baseShadow.copy(
            elevation = baseShadow.elevation * 0.55f,
            color = baseShadow.color.copy(alpha = baseShadow.color.alpha * 0.55f),
            causticColor = baseShadow.causticColor.copy(alpha = 0.16f),
        )
        CouiGlassTier.High -> baseMaterial to baseShadow
        CouiGlassTier.Max -> baseMaterial.copy(
            firstColor = Color(if (dark) 0xB8484848 else 0xD2B8B8B8),
            secondColor = Color(if (dark) 0xC0121212 else 0x44707070),
            edgeAlpha = if (dark) 0.9f else 0.28f,
            innerGlowAlpha = 0.2f,
        ) to baseShadow.copy(
            elevation = baseShadow.elevation * 1.35f,
            color = Color(if (dark) 0x90000000 else 0x38000000),
            causticColor = Color.White.copy(alpha = 0.32f),
        )
    }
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
    /** 凝光模式专用的染色覆盖（如更多操作面板随封面取色），不传则走底栏默认规则。 */
    couiTintOverride: Color? = null,
    /** 与 [couiTintOverride] 搭配的封面色罩层：画在玻璃材质之上、前景内容之下，让封面主色清晰可辨。 */
    couiTintWash: Color? = null,
    /** 凝光面板整体透明度，<1 时能让背后的真实画面透出一点，贴近毛玻璃观感。 */
    couiAlpha: Float = 1f,
    /** 局部覆盖凝光材质的明暗基调（播放页悬浮菜单固定深色磨砂以保证白字可读）。 */
    couiDarkOverride: Boolean? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalMeiGlassAppearance.current.normalized()
    val dark = couiDarkOverride ?: (colors.surface.luminance() < 0.5f)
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
        // 凝光材质染色：默认「底栏随封面点缀」关闭，改用淡化后的主题色，
        // 让底栏/迷你播放器接近 md3music 中档位的清透观感；开启点缀时才用净化后的封面主色。
        val tier by rememberEnumPreference(CouiGlassTierKey, CouiGlassTier.Medium)
        val coverTintEnabled by rememberPreference(BottomBarCoverTintEnabledKey, false)
        val couiTint = couiTintOverride ?: run {
            val tintSeed = if (coverTintEnabled) {
                normalizeCoverAccent(MeiCoverTint.seed, dark) ?: colors.primary
            } else colors.primary
            lerp(tintSeed, Color.White, if (dark) 0.55f else 0.82f)
        }
        val (couiMaterial, couiShadow) = meiCouiGlassMaterial(dark, tier, couiTint)
        Box(
            modifier = modifier.couiGlassPanel(
                backdrop = couiBackdrop!!,
                renderer = couiRenderer!!,
                dark = dark,
                shape = couiShape,
                material = couiMaterial,
                shadow = couiShadow,
                alpha = couiAlpha,
            ),
        ) {
            // 封面染色罩层：COUI 材质自带的 themeTint 只有固定 30% 强度，深色背景上色相很弱；
            // 这里叠一层压暗后的封面色渐变，让面板明显随封面变色，同时白字保持可读。
            val tintWash = couiTintWash
            if (tintWash != null) {
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            listOf(
                                tintWash.copy(alpha = tintWash.alpha * 0.84f),
                                tintWash,
                            ),
                        ),
                    ),
                )
            }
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
