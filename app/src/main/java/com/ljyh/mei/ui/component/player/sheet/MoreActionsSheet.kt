package com.ljyh.mei.ui.component.player.sheet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ljyh.mei.constants.AppearanceMode
import com.ljyh.mei.constants.MoreActionOrderKey
import com.ljyh.mei.ui.component.glass.LocalMeiCouiBackdrop
import com.ljyh.mei.ui.component.glass.LocalMeiInsideCouiSampled
import com.ljyh.mei.ui.component.glass.MeiGlassSurface
import com.ljyh.mei.ui.component.player.controls.rememberSleepTimerStatus
import com.ljyh.mei.ui.component.sheet.MeiAdaptiveSheet
import com.ljyh.mei.ui.component.sheet.meiSheetContentHeight
import com.ljyh.mei.ui.component.sheet.rememberMeiAdaptiveSheetState
import com.ljyh.mei.ui.local.LocalPlayerConnection
import com.ljyh.mei.ui.model.MoreAction
import com.ljyh.mei.ui.theme.LocalMeiAppearanceMode
import com.ljyh.mei.ui.theme.SquircleShape
import com.ljyh.mei.utils.preferences.rememberPreference
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreActionsSheet(
    onDismissRequest: () -> Unit,
    onActionClick: (MoreAction) -> Unit,
    embedded: Boolean = false,
    editingState: MutableState<Boolean>? = null,
    showLyrics: Boolean = false,
) {
    val playerConnection = LocalPlayerConnection.current
    val currentSong = playerConnection?.mediaMetadata?.collectAsState()?.value
    val sleepTimerStatus = playerConnection?.let {
        rememberSleepTimerStatus(it.service.sleepTimer)
    }
    val (savedOrder, saveOrder) = rememberPreference(MoreActionOrderKey, defaultValue = "")
    var actions by remember(savedOrder) { mutableStateOf(MoreAction.orderedBy(savedOrder)) }
    val availableActions = MoreAction.entries.filter { it != MoreAction.LYRICS || showLyrics }
    val visibleActions = actions.filter { it in availableActions }
    val draft = remember { mutableStateListOf<MoreAction>() }
    val activeEditingState = editingState ?: remember { mutableStateOf(false) }
    var editing by activeEditingState
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        draft.moveAction(from.index, to.index)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    val sheetState = rememberMeiAdaptiveSheetState()
    val closeSheet: () -> Unit = if (embedded) onDismissRequest else sheetState::hide
    LaunchedEffect(editing) { if (!editing) draft.clear() }

    fun leaveEdit() {
        editing = false
        draft.clear()
    }

    val couiGlass = LocalMeiAppearanceMode.current == AppearanceMode.ColorOS &&
        LocalMeiCouiBackdrop.current != null
    // 顶部三快捷按钮对齐 md3music / ColorOS 原生更多操作：添加到歌单、下载、分享。
    val quickActions = listOf(
        MoreAction.ADD_TO_PLAYLIST, MoreAction.DOWNLOAD, MoreAction.SHARE,
    ).filter { it in availableActions && it.playerAction?.isAvailable(currentSong) != false }
    val sheetBody: @Composable () -> Unit = {
        BackHandler(enabled = editing) { leaveEdit() }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(meiSheetContentHeight(.52f, 440.dp)),
        ) {
            if (!editing) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    quickActions.forEach { action ->
                        Column(
                            modifier = Modifier.weight(1f).clickable { onActionClick(action) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                action.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (editing) {
                    IconButton(onClick = ::leaveEdit) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "取消调整顺序")
                    }
                }
                Text(
                    text = if (editing) "调整顺序" else "更多操作",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (!editing && sleepTimerStatus != null) {
                    TextButton(onClick = { onActionClick(MoreAction.SLEEP_TIMER) }) {
                        Text(
                            text = "定时 $sleepTimerStatus",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                }
                if (editing) {
                    TextButton(onClick = {
                        val newOrder = draft.toList()
                        actions = newOrder
                        saveOrder(newOrder.joinToString(",") { it.id })
                        leaveEdit()
                    }) { Text("完成") }
                } else {
                    IconButton(onClick = {
                        draft.clear()
                        draft.addAll(visibleActions)
                        editing = true
                    }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "调整操作顺序")
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                if (editing) {
                    itemsIndexed(draft, key = { _, action -> action.id }) { index, action ->
                        ReorderableItem(reorderState, key = action.id) { isDragging ->
                            Surface(
                                color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                                shadowElevation = if (isDragging) 4.dp else 0.dp,
                            ) {
                                ListItem(
                                    headlineContent = { Text(action.label) },
                                    leadingContent = { Icon(action.icon, contentDescription = null) },
                                    trailingContent = {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .longPressDraggableHandle(
                                                    onDragStarted = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                                    },
                                                    onDragStopped = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                                    },
                                                )
                                                .semantics(mergeDescendants = true) {
                                                    contentDescription = "调整${action.label}顺序"
                                                    customActions = buildList {
                                                        if (index > 0) add(CustomAccessibilityAction("上移") {
                                                            draft.moveAction(index, index - 1)
                                                            true
                                                        })
                                                        if (index < draft.lastIndex) add(CustomAccessibilityAction("下移") {
                                                            draft.moveAction(index, index + 1)
                                                            true
                                                        })
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.DragHandle, contentDescription = null)
                                        }
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                            }
                        }
                    }
                } else {
                    items(visibleActions.filter { it !in quickActions && it.playerAction?.isAvailable(currentSong) != false },
                        key = MoreAction::id) { action ->
                        MoreActionRow(action) { onActionClick(action) }
                    }
                }
            }

            if (editing) {
                TextButton(
                    onClick = {
                        draft.clear()
                        draft.addAll(availableActions)
                    },
                    modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                ) { Text("恢复默认") }
            }
        }
    }
    val sheetContent: @Composable () -> Unit = {
        // Dialog 是独立窗口，解除采样树标记后即可使用 COUI 凝光玻璃面板。
        CompositionLocalProvider(LocalMeiInsideCouiSampled provides false) {
            if (couiGlass) {
                MeiGlassSurface(modifier = Modifier.fillMaxWidth(), shape = SquircleShape(28.dp)) {
                    sheetBody()
                }
            } else sheetBody()
        }
    }
    if (embedded) {
        sheetContent()
    } else {
        MeiAdaptiveSheet(
            onDismissRequest = onDismissRequest,
            state = sheetState,
            containerColor = if (couiGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
            dismissEnabled = !editing,
            onDismissBlocked = ::leaveEdit,
        ) {
            sheetContent()
        }
    }
}

@Composable
private fun MoreActionRow(action: MoreAction, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(action.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        },
        leadingContent = {
            Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

private fun MutableList<MoreAction>.moveAction(from: Int, to: Int) {
    if (from == to || from !in indices || to !in indices) return
    add(to, removeAt(from))
}
