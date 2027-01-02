package com.ljyh.mei.ui.component.player.applemusic

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import com.ljyh.mei.constants.DefaultPodcastTextSize
import com.ljyh.mei.constants.PlayerTitleFontSizeKey
import com.ljyh.mei.constants.PodcastTextSizeKey
import com.ljyh.mei.playback.queue.QueueSource
import com.ljyh.mei.playback.queue.queueSource
import com.ljyh.mei.ui.component.player.controls.PlayerControlButton
import com.ljyh.mei.ui.local.LocalPlayerConnection
import com.ljyh.mei.utils.preferences.rememberPreference
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ljyh.mei.ui.component.player.rememberPlayerDisplayTitle

@Composable
fun Title(
    title: String,
    subTitle: String,
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onMoreClick: () -> Unit,
    onTitleClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.headlineSmall,
    subTitleStyle: TextStyle = MaterialTheme.typography.titleMedium,
    needShadow: Boolean = true,
    titleColor: Color = Color.White,
    subTitleColor: Color = Color.White.copy(alpha = 0.7f),
    iconColor: Color = Color.White,
    /** 歌词态专用：在喜欢/更多左侧挂一个「封面」胶囊，点它回大封面。 */
    showCoverAction: Boolean = false,
    onCoverAction: () -> Unit = {},
    /**
     * 胶囊在根节点里的位置。播放器根节点上挂着一层「旁听」手势，把它上报出去，
     * 即使胶囊本身被子树里的图层吃掉点击，也能从根节点按坐标兜底。
     */
    onCoverActionBounds: (Rect) -> Unit = {},
    /** 「更多」按钮在窗口中的位置，供悬浮玻璃菜单锚定弹出。 */
    onMoreBounds: (Rect) -> Unit = {},
) {
    val shadowStyle = if (needShadow) Shadow(
        color = Color.Black.copy(alpha = 0.5f),
        offset = Offset(2f, 2f),
        blurRadius = 8f
    ) else null

    // 播客标题普遍很长（评书会带集数序号），单独用更小的字号，并把长标题改成滚动显示。
    val isPodcastTrack = LocalPlayerConnection.current
        ?.player?.currentMediaItem?.queueSource?.type == QueueSource.Type.PODCAST
    val globalTitleSize = rememberPreference(PlayerTitleFontSizeKey, 0).value
    val podcastTitleSize = rememberPreference(PodcastTextSizeKey, DefaultPodcastTextSize).value
    val resolvedTitleSize = when {
        isPodcastTrack -> podcastTitleSize.sp
        globalTitleSize > 0 -> globalTitleSize.sp
        else -> titleStyle.fontSize
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically, // 垂直居中
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. 文字区域：使用 weight(1f) 占据剩余空间
        // 点击区只挂在文字本身（原来整列都可点，右侧一大片空白也会跳到专辑/歌手页，误触率高）。
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = rememberPlayerDisplayTitle(title),
                style = titleStyle.copy(
                    fontSize = resolvedTitleSize,
                    shadow = shadowStyle,
                    fontWeight = FontWeight.Bold
                ),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee().clickable(onClick = onTitleClick),
            )
            Text(
                text = subTitle,
                style = subTitleStyle.copy(
                    shadow = shadowStyle,
                ),
                color = subTitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee().clickable(onClick = onTitleClick),
            )
        }

        // 2. 按钮区域
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 歌词态才出现的「封面」胶囊：显式按钮，不依赖封面/小封面上的手势。
            if (showCoverAction) {
                // 触控盒撑到 40dp，视觉胶囊仍是小圆角；之前只有 24dp 高，
                // 手指按到边就落空，看着像「点了没反应」。
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .onGloballyPositioned { onCoverActionBounds(it.boundsInRoot()) }
                        .clickable(onClick = onCoverAction),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(iconColor.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "封面",
                            color = iconColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            PlayerControlButton(
                onClick = onLikeClick,
                foreground = iconColor,
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (isLiked) "取消喜欢" else "喜欢",
                    tint = iconColor,
                    modifier = Modifier.size(20.dp),
                )
            }

            PlayerControlButton(
                onClick = onMoreClick,
                modifier = Modifier.onGloballyPositioned { onMoreBounds(it.boundsInWindow()) },
                foreground = iconColor,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "更多",
                    tint = iconColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
