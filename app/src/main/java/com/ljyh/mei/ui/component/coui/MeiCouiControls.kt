package com.ljyh.mei.ui.component.coui

import androidx.compose.foundation.clickable
import androidx.compose.material3.Checkbox as MaterialCheckbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton as MaterialRadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.itos.coui.checkbox.Checkbox as CouiCheckbox
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu as CouiMenu
import com.itos.coui.radiobutton.RadioButton as CouiRadioButton
import com.itos.coui.segmentbutton.SegmentedControl as CouiSegmentedControl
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

@Composable
fun MeiCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (isColorOS()) {
        // COUI Checkbox 不接收点击回调，交互由外层 clickable 承担（与 ColorOS 原生行为一致）。
        CouiCheckbox(
            modifier = modifier.let { m ->
                if (onCheckedChange != null && enabled) {
                    m.clickable(role = Role.Checkbox) { onCheckedChange(!checked) }
                } else m
            },
            checked = checked,
            enabled = enabled,
        )
    } else {
        MaterialCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
        )
    }
}

/** 单选分段控件：凝光走 COUI SegmentedControl（ColorOS 同款手感），否则渲染 M3 SegmentedButton。 */
@Composable
fun MeiSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (isColorOS()) {
        CouiSegmentedControl(
            modifier = modifier,
            labels = labels,
            selectedIndex = selectedIndex,
            onSelected = onSelected,
            enabled = enabled,
        )
    } else {
        SingleChoiceSegmentedButtonRow(modifier = modifier) {
            labels.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = index == selectedIndex,
                    onClick = { onSelected(index) },
                    enabled = enabled,
                    shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                    label = { Text(label) },
                )
            }
        }
    }
}

/** 数据形菜单项：凝光渲染为 COUI Menu（原生 ColorOS 菜单），液态玻璃渲染为 M3 DropdownMenu。 */
data class MeiMenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val dividerBefore: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun MeiDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<MeiMenuAction>,
    modifier: Modifier = Modifier,
) {
    if (isColorOS()) {
        CouiMenu(
            modifier = modifier,
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            items = items.mapIndexed { index, action ->
                CouiMenuItem(
                    value = index,
                    text = action.label,
                    icon = action.icon,
                    enabled = action.enabled,
                    selected = action.selected,
                    dividerBefore = action.dividerBefore,
                )
            },
            onItemClick = { item -> items[item.value].onClick() },
        )
    } else {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest, modifier = modifier) {
            items.forEach { action ->
                if (action.dividerBefore) HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(action.label) },
                    leadingIcon = action.icon?.let { icon -> { Icon(icon, contentDescription = null) } },
                    enabled = action.enabled,
                    onClick = action.onClick,
                )
            }
        }
    }
}
