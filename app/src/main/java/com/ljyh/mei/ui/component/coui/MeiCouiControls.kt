package com.ljyh.mei.ui.component.coui

import androidx.compose.material3.RadioButton as MaterialRadioButton
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.itos.coui.radiobutton.RadioButton as CouiRadioButton
import com.itos.coui.slider.Slider as CouiSlider
import com.itos.coui.switch.Switch as CouiSwitch
import com.ljyh.mei.constants.AppearanceMode
import com.ljyh.mei.ui.theme.LocalMeiAppearanceMode

/**
 * 控件分发层：ColorOS 凝光模式下使用 COUI-Kit 的原生 ColorOS 控件，液态玻璃模式保持 Material3。
 * 参数形状与 Material3 对齐，调用点只需换函数名与 import。
 */

@Composable
private fun isColorOS() = LocalMeiAppearanceMode.current == AppearanceMode.ColorOS

@Composable
fun MeiSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors? = null,
) {
    if (isColorOS()) {
        CouiSwitch(
            modifier = modifier,
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    } else {
        MaterialSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors ?: SwitchDefaults.colors(),
        )
    }
}

@Composable
fun MeiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors? = null,
) {
    if (isColorOS()) {
        CouiSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = { onValueChangeFinished?.invoke() },
        )
    } else {
        MaterialSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors ?: SliderDefaults.colors(),
        )
    }
}

@Composable
fun MeiRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (isColorOS()) {
        CouiRadioButton(
            modifier = modifier,
            selected = selected,
            enabled = enabled,
        )
    } else {
        MaterialRadioButton(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
    }
}
