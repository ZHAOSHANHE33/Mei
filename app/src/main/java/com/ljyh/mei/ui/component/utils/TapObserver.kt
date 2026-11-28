package com.ljyh.mei.ui.component.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize

/**
 * 「旁听式」点击识别：在 [PointerEventPass.Initial] 阶段读取指针事件。
 *
 * 与 [androidx.compose.foundation.gestures.detectTapGestures] / `Modifier.clickable` 不同，
 * 这条链路有两个关键差别：
 * 1. Initial 阶段是父 → 子传递，事件还没被子节点消费，所以即使封面被原生 TextureView
 *    （动态封面）盖住、或子树里挂了 detectTapGestures，父节点依然能拿到这次点击；
 * 2. 本组件只读不消费，因此不会破坏子树里的滚动、拖拽、长按等已有手势。
 *
 * 长按按 `uptimeMillis` 差值判定，避免同一次长按被同时当成点击。
 */
@Composable
fun rememberTapObserver(
    onTap: (Offset, IntSize) -> Unit,
    onLongPress: ((Offset, IntSize) -> Unit)? = null,
): Modifier {
    val tapState = rememberUpdatedState(onTap)
    val longPressState = rememberUpdatedState(onLongPress)
    val viewConfiguration = LocalViewConfiguration.current
    val touchSlop = viewConfiguration.touchSlop
    val longPressMillis = viewConfiguration.longPressTimeoutMillis
    return Modifier.pointerInput(touchSlop, longPressMillis) {
        while (true) {
            val observed = awaitPointerEventScope {
                awaitTapOrLongPress(touchSlop, longPressMillis)
            } ?: continue
            if (observed.longPress) {
                longPressState.value?.invoke(observed.position, size)
            } else {
                tapState.value(observed.position, size)
            }
        }
    }
}

private class ObservedTap(val position: Offset, val longPress: Boolean)

private suspend fun AwaitPointerEventScope.awaitTapOrLongPress(
    touchSlop: Float,
    longPressMillis: Long,
): ObservedTap? {
    var pending: PointerInputChange? = null
    while (pending == null) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        // 多指（缩放 / 双指滑动）不当作点击。
        if (event.changes.count { it.pressed } > 1) continue
        pending = event.changes.firstOrNull { it.changedToDown() }
    }
    val down = pending ?: return null
    val pointerId = down.id
    val start = down.position
    val downTime = down.uptimeMillis
    var moved = false
    var up: PointerInputChange? = null
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
        if ((change.position - start).getDistance() > touchSlop) moved = true
        if (!change.pressed && change.previousPressed) {
            up = change
            break
        }
    }
    val end = up ?: return null
    if (moved) return null
    return ObservedTap(end.position, end.uptimeMillis - downTime >= longPressMillis)
}
