package com.ljyh.mei.ui.screen.comment.component

import com.ljyh.mei.ui.component.glass.MeiTopAppBar
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.ljyh.mei.data.model.api.CommentSortType
import com.ljyh.mei.ui.component.glass.MeiGlassBackButton
import dev.chrisbanes.haze.HazeState
import com.ljyh.mei.ui.component.coui.MeiDropdownMenu
import com.ljyh.mei.ui.component.coui.MeiMenuAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentTopBar(
    total: Int,
    sortType: CommentSortType,
    onSortTypeChange: (CommentSortType) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    MeiTopAppBar(
        hazeState = hazeState,
        centerAligned = true,
        title = {
            Text(
                text = if (total > 0) "评论 ($total)" else "评论",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        navigationIcon = { MeiGlassBackButton(onClick = onBack) },
        actions = {
            Box {
                TextButton(onClick = { expanded = true }) {
                    Text(
                        text = sortType.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                MeiDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    items = CommentSortType.entries.map { type ->
                        MeiMenuAction(
                            label = type.label,
                            selected = sortType == type,
                            onClick = {
                                onSortTypeChange(type)
                                expanded = false
                            },
                        )
                    },
                )
            }
        },
        modifier = modifier
    )
}
