package com.ljyh.mei.ui.screen.setting

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.ljyh.mei.constants.CoverTransitionEnabledKey
import com.ljyh.mei.constants.PageTransitionSpeed
import com.ljyh.mei.constants.PageTransitionSpeedKey
import com.ljyh.mei.constants.PageTransitionStyle
import com.ljyh.mei.constants.PageTransitionStyleKey
import com.ljyh.mei.constants.PredictiveBackStyle
import com.ljyh.mei.constants.PredictiveBackStyleKey
import com.ljyh.mei.constants.TabletAnimationStyle
import com.ljyh.mei.constants.TabletAnimationStyleKey
import com.ljyh.mei.ui.screen.setting.component.EnumListPreference
import com.ljyh.mei.ui.screen.setting.component.PreferenceSection
import com.ljyh.mei.ui.screen.setting.component.SwitchPreference
import com.ljyh.mei.utils.preferences.rememberEnumPreference
import com.ljyh.mei.utils.preferences.rememberPreference

@Composable
internal fun AnimationSettingsScreen() {
    val (tabletAnimStyle, onTabletAnimStyleChange) = rememberEnumPreference(
        key = TabletAnimationStyleKey,
        defaultValue = TabletAnimationStyle.FLIP_3D
    )

    val (pageTransitionStyle, onPageTransitionStyleChange) = rememberEnumPreference(
        PageTransitionStyleKey, PageTransitionStyle.Slide,
    )
    val (pageTransitionSpeed, onPageTransitionSpeedChange) = rememberEnumPreference(
        PageTransitionSpeedKey, PageTransitionSpeed.Standard,
    )
    val (coverTransition, onCoverTransitionChange) = rememberPreference(
        CoverTransitionEnabledKey, true,
    )
    val (predictiveBackStyle, onPredictiveBackStyleChange) = rememberEnumPreference(
        PredictiveBackStyleKey, PredictiveBackStyle.Slide,
    )
    AppearanceSettingsPage("动画与动效") {
        PreferenceSection("页面动画") {
            // 与页面切换同属导航转场：放在这里而不是外观总页，避免和「切换样式」拆散。
            SwitchPreference(
                title = { Text("封面连贯过渡") },
                description = "歌单封面从列表卡片连贯飞到详情页，时长跟随动画速度",
                icon = { Icon(Icons.Rounded.PhotoLibrary, null) },
                checked = coverTransition,
                onCheckedChange = onCoverTransitionChange,
            )
            EnumListPreference(
                title = { Text("切换样式") },
                titleText = "切换样式",
                icon = { Icon(Icons.Rounded.SwapHoriz, null) },
                selectedValue = pageTransitionStyle,
                onValueSelected = onPageTransitionStyleChange,
                valueText = { it.label },
            )
            EnumListPreference(
                title = { Text("动画速度") },
                titleText = "动画速度",
                icon = { Icon(Icons.Rounded.Speed, null) },
                selectedValue = pageTransitionSpeed,
                onValueSelected = onPageTransitionSpeedChange,
                valueText = { it.label },
                isEnabled = pageTransitionStyle != PageTransitionStyle.None,
            )
            EnumListPreference(
                title = { Text("预测性返回") },
                titleText = "预测性返回",
                icon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) },
                selectedValue = predictiveBackStyle,
                onValueSelected = onPredictiveBackStyleChange,
                valueText = { it.label },
            )
        }
        PreferenceSection("播放器") {
            EnumListPreference(
                title = { Text("播放器面板切换动画") },
                titleText = "播放器面板切换动画",
                icon = { Icon(Icons.Rounded.SwapHoriz, null) },
                selectedValue = tabletAnimStyle,
                onValueSelected = onTabletAnimStyleChange,
                valueText = { it.label }
            )
        }
    }
}
