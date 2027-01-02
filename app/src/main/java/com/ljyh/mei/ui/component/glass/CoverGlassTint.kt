package com.ljyh.mei.ui.component.glass

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.ljyh.mei.utils.image.ArtworkSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * 当前歌曲封面的主色种子（原始取色）。COUI 凝光玻璃读取它做 themeTint 染色；
 * 规范化在渲染处按明暗主题进行（见 [normalizeCoverAccent]）。
 * 灵感参考 md3music 的 COUI 封面点缀：只取主色，净化后再用，避免荧光/脏色。
 */
object MeiCoverTint {
    var seed by mutableStateOf<Color?>(null)
        private set

    internal fun update(color: Color?) {
        if (seed != color) seed = color
    }
}

/**
 * 把封面主色「净化」成适合玻璃染色的强调色；不可用时返回 null（回落主题色）。
 * - 保留色相，饱和度钳到 0.34~0.68，白/灰封面也能有一点气色但不会荧光；
 * - 彩度 < 0.12 的近灰封面丢弃（色相无意义，容易变成莫名其妙的红/绿）；
 * - 亮度按主题钳制：浅色 0.38~0.50（在浅玻璃上可读、不刺眼），深色 0.60~0.76。
 */
fun normalizeCoverAccent(seed: Color?, dark: Boolean): Color? {
    if (seed == null) return null
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    if (hsl[1] < 0.12f) return null
    hsl[1] = hsl[1].coerceIn(0.34f, 0.68f)
    hsl[2] = if (dark) hsl[2].coerceIn(0.60f, 0.76f) else hsl[2].coerceIn(0.38f, 0.50f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * 把净化后的封面强调色压成深色玻璃底色（供深色磨砂面板的染色罩层使用）：
 * 保留色相，饱和度略提，亮度钳到 0.22~0.28 的深色区间，保证叠在玻璃上后白色前景仍有足够对比度。
 */
fun deepCoverTint(accent: Color?): Color? {
    if (accent == null) return null
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.42f, 0.72f)
    hsl[2] = hsl[2].coerceIn(0.22f, 0.28f)
    return Color(ColorUtils.HSLToColor(hsl))
}

/** 按封面 URL 取主色并写入 [MeiCoverTint]；结果按 URL 缓存，切歌才重新取色。 */
@Composable
fun UpdateCoverTint(coverUrl: String?) {
    val context = LocalContext.current
    LaunchedEffect(coverUrl) {
        if (coverUrl.isNullOrBlank()) {
            MeiCoverTint.update(null)
            return@LaunchedEffect
        }
        val cached = coverTintCache[coverUrl]
        val color = cached ?: withContext(Dispatchers.IO) { extractCoverSeed(context, coverUrl) }
        if (color != null) {
            if (cached == null) {
                if (coverTintCache.size > 24) coverTintCache.clear()
                coverTintCache[coverUrl] = color
            }
            MeiCoverTint.update(color)
        } else {
            MeiCoverTint.update(null)
        }
    }
}

private val coverTintCache = ConcurrentHashMap<String, Color>()

private suspend fun extractCoverSeed(context: Context, url: String): Color? = runCatching {
    // 复用应用级单例 ImageLoader（共享内存/磁盘缓存与网络的 User-Agent 拦截器），
    // 避免新建默认 ImageLoader 取不到网络封面导致种子一直为 null。
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(ArtworkSize.Small.pixels)
        .allowHardware(false)
        .build()
    val result = context.imageLoader.execute(request)
    if (result !is SuccessResult) return null
    val bitmap = result.image.toBitmap()
    val palette = Palette.from(bitmap).maximumColorCount(16).generate()
    val swatch = palette.vibrantSwatch ?: palette.dominantSwatch ?: palette.mutedSwatch
    swatch?.let { Color(it.rgb) }
}.getOrNull()
