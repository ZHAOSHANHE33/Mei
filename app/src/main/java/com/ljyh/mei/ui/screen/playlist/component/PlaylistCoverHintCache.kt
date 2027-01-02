package com.ljyh.mei.ui.screen.playlist.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect

internal data class PlaylistCoverHint(val title: String, val cover: String)

internal class PlaylistCoverHintCache(private val capacity: Int = 64) {
    private val values = object : LinkedHashMap<Long, PlaylistCoverHint>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, PlaylistCoverHint>): Boolean =
            size > capacity
    }

    @Synchronized
    fun get(id: Long): PlaylistCoverHint? = values[id]

    @Synchronized
    fun put(id: Long, hint: PlaylistCoverHint) {
        if (values[id] == hint) return
        values[id] = hint
    }
}

internal val playlistCoverHintCache = PlaylistCoverHintCache()

/**
 * 列表卡片绘制时登记歌单标题与封面。详情页首帧还处于加载状态时先用它占位，
 * 这样封面连贯过渡的共享元素一进场就能拿到真实封面，而不是灰底骨架。
 */
@Composable
internal fun RecordPlaylistCoverHint(id: Long?, title: String, cover: String) {
    if (id == null || cover.isBlank()) return
    SideEffect { playlistCoverHintCache.put(id, PlaylistCoverHint(title, cover)) }
}

@Composable
internal fun RecordPlaylistCoverHint(id: String?, title: String, cover: String) {
    RecordPlaylistCoverHint(id?.trim()?.toLongOrNull(), title, cover)
}
