package com.ljyh.mei.ui.component.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ljyh.mei.constants.DebugKey
import com.ljyh.mei.ui.component.coui.MeiDropdownMenu
import com.ljyh.mei.ui.component.coui.MeiMenuAction
import com.ljyh.mei.ui.component.glass.MeiGlassIconButton
import com.ljyh.mei.ui.component.layout.MeiPageLayout
import com.ljyh.mei.utils.preferences.rememberPreference
import com.ljyh.mei.utils.share.MediaShareLink
import com.ljyh.mei.utils.share.shareMediaLink
import com.ljyh.mei.utils.system.setClipboard

internal enum class MeiDetailMoreButtonStyle { Toolbar, Plain, Artwork }

/** Shared entry point for collection search and public link sharing. */
@Composable
internal fun MeiDetailMoreButton(
    shareContent: MediaShareLink?,
    modifier: Modifier = Modifier,
    searchActive: Boolean = false,
    searchLabel: String = "页内搜索",
    onSearchActiveChange: ((Boolean) -> Unit)? = null,
    playlistCoverUrl: String? = null,
    additionalItems: (() -> List<MeiMenuAction>)? = null,
    style: MeiDetailMoreButtonStyle = MeiDetailMoreButtonStyle.Toolbar,
) {
    val context = LocalContext.current
    val debugEnabled by rememberPreference(DebugKey, defaultValue = false)
    var expanded by remember(shareContent?.kind, shareContent?.id, searchActive) { mutableStateOf(false) }
    if (searchActive && onSearchActiveChange != null) {
        MeiDetailMoreIconButton(style, modifier, onClick = { onSearchActiveChange(false) }) {
            Icon(Icons.Rounded.Close, contentDescription = "关闭搜索")
        }
        return
    }
    if (shareContent == null && onSearchActiveChange == null && additionalItems == null) return
    val menuActions = buildList {
        var groupCount = 0
        if (onSearchActiveChange != null) {
            add(MeiMenuAction(searchLabel, Icons.Rounded.Search) {
                onSearchActiveChange(true)
            })
            groupCount++
        }
        if (shareContent != null) {
            add(MeiMenuAction("分享链接", Icons.Rounded.Share, dividerBefore = groupCount > 0) {
                context.shareMediaLink(shareContent)
            })
            groupCount++
            if (shareContent.kind != MediaShareLink.Kind.Playlist) {
                add(MeiMenuAction("复制链接", Icons.Rounded.ContentCopy) {
                    setClipboard(context, shareContent.url, "${shareContent.kind.label}链接")
                })
            } else if (debugEnabled) {
                add(MeiMenuAction("复制歌单 ID", Icons.Rounded.ContentCopy, dividerBefore = true) {
                    setClipboard(context, shareContent.id.toString(), "歌单 ID")
                })
                playlistCoverUrl?.takeIf(String::isNotBlank)?.let { coverUrl ->
                    add(MeiMenuAction("复制歌单封面 URL", Icons.Rounded.ContentCopy) {
                        setClipboard(context, coverUrl, "歌单封面 URL")
                    })
                }
            }
        }
        additionalItems?.let { provider ->
            val extra = provider()
            extra.forEachIndexed { index, action ->
                add(if (index == 0 && groupCount > 0) action.copy(dividerBefore = true) else action)
            }
        }
    }
    Box(modifier) {
        MeiDetailMoreIconButton(style, onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "更多操作")
        }
        MeiDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = menuActions.map { action ->
                action.copy(onClick = { expanded = false; action.onClick() })
            },
            modifier = Modifier.widthIn(min = 184.dp, max = 280.dp),
        )
    }
}

@Composable
private fun MeiDetailMoreIconButton(
    style: MeiDetailMoreButtonStyle,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    when (style) {
        MeiDetailMoreButtonStyle.Toolbar -> MeiGlassIconButton(modifier = modifier, onClick = onClick) { content() }
        MeiDetailMoreButtonStyle.Plain -> IconButton(onClick, modifier, content = content)
        MeiDetailMoreButtonStyle.Artwork -> FilledTonalIconButton(
            onClick = onClick,
            modifier = modifier.size(MeiPageLayout.ToolbarTouchSize),
            content = content,
        )
    }
}
