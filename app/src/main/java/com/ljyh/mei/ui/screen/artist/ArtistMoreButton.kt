package com.ljyh.mei.ui.screen.artist

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.runtime.Composable
import com.ljyh.mei.ui.component.coui.MeiMenuAction
import com.ljyh.mei.ui.component.menu.MeiDetailMoreButton
import com.ljyh.mei.ui.component.menu.MeiDetailMoreButtonStyle
import com.ljyh.mei.utils.share.MediaShareLink

@Composable
internal fun ArtistMoreButton(
    state: ArtistDetailUiState,
    actions: ArtistDetailActions,
    inToolbar: Boolean = true,
    additionalItems: (() -> List<MeiMenuAction>)? = null,
    onInfo: (() -> Unit)? = null,
) {
    MeiDetailMoreButton(
        style = if (inToolbar) MeiDetailMoreButtonStyle.Toolbar else MeiDetailMoreButtonStyle.Plain,
        shareContent = state.id.toLongOrNull()?.let { MediaShareLink.artist(it, state.artist?.name.orEmpty()) },
        additionalItems = {
            buildList {
                add(MeiMenuAction("全部歌曲", Icons.AutoMirrored.Rounded.QueueMusic, enabled = state.artist != null) {
                    actions.onBrowseSongs()
                })
                add(MeiMenuAction("全部专辑", Icons.Rounded.Album, enabled = state.artist != null) {
                    actions.onBrowseAlbums()
                })
                if (onInfo != null) {
                    add(MeiMenuAction("歌手简介", enabled = state.artist != null) { onInfo() })
                }
                additionalItems?.let { addAll(it()) }
            }
        },
    )
}
