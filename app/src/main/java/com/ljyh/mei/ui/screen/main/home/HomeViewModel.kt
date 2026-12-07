package com.ljyh.mei.ui.screen.main.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ljyh.mei.data.model.eapi.HomePageResourceShow
import com.ljyh.mei.data.model.domain.toMediaItem
import com.ljyh.mei.data.network.Resource
import com.ljyh.mei.data.repository.HomeRepository
import com.ljyh.mei.di.repository.ColorRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: HomeRepository,
    private val playlists: com.ljyh.mei.data.repository.PlaylistRepository,
    private val podcasts: com.ljyh.mei.data.repository.PodcastRepository,
    private val colorRepository: ColorRepository
) : ViewModel() {

    private val feed = HomeFeedController(repository, viewModelScope)
    val homePageResourceShow = feed.content
    val loadingMore = feed.loadingMore
    val loadMoreError = feed.loadMoreError
    val refreshing = feed.refreshing
    val refreshError = feed.refreshError
    val hasMore = feed.hasMore

    fun homePageResourceShow(refresh: Boolean = false) = feed.load(refresh)
    fun homePageResourceShow(refresh: Boolean = false, userId: String) = feed.load(refresh, userId)
    fun loadMore() = feed.loadMore()

    val preparingPlaylistId = MutableStateFlow<String?>(null)

    suspend fun preparePlaylistQueue(id: String): Resource<com.ljyh.mei.playback.queue.ListQueue> {
        if (preparingPlaylistId.value != null) return Resource.Loading
        preparingPlaylistId.value = id
        return try {
            when (val detail = playlists.getPlaylistDetail(id)) {
                is Resource.Success -> {
                    val playlist = detail.data
                    val ids = playlist.trackIds.ifEmpty { playlist.tracks.map { it.id } }.distinct()
                    if (ids.isEmpty()) Resource.Error("歌单暂无可播放歌曲")
                    else {
                        val known = playlist.tracks.associate { it.id.toString() to it.toMediaItem() }
                        Resource.Success(com.ljyh.mei.playback.queue.ListQueue(
                            id = "playlist_$id", title = playlist.name,
                            source = com.ljyh.mei.playback.queue.QueueSource(com.ljyh.mei.playback.queue.QueueSource.Type.PLAYLIST, id, playlist.name),
                            items = ids.map { it.toString() to known[it.toString()] },
                        ))
                    }
                }
                is Resource.Error -> Resource.Error("暂时无法加载歌单，请稍后重试")
                else -> Resource.Loading
            }
        } finally { preparingPlaylistId.value = null }
    }

    private val playlistNames = mutableMapOf<String, String>()
    fun cachedMemoryPlaylistName(id: String): String? = playlistNames[id]

    suspend fun memoryPlaylistName(id: String): String? {
        playlistNames[id]?.let { return it }
        val response = playlists.getPlaylistName(id)
        return (response as? Resource.Success)?.data?.also { playlistNames[id] = it }
    }

    suspend fun artistAlbumId(type: String, id: String): Resource<String> =
        com.ljyh.mei.data.network.safeApiCall {
            requireNotNull(com.ljyh.mei.data.model.eapi.resolveHomeArtistAlbum(type, id) { songId ->
                playlists.getSongDetails(listOf(songId)).firstOrNull()?.album?.id
            }) { "暂时无法获取所属专辑" }
        }

    /**
     * 「最近常听 / 最近访问」里卡片的 resourceType 不固定：服务端可能给空串、数字码或没见过的名字。
     * 类型认不出来时不能按 id 硬猜（电台 id 进歌单页会直接报错），这里依次探明：
     * 电台本身 → 单集节目反查电台 → 歌单 → 都打不开就明说。
     */
    suspend fun resolveCardTarget(id: String): HomeCardTarget {
        val numeric = id.toLongOrNull() ?: return HomeCardTarget.Unavailable
        val asRadio = podcasts.programs(radioId = numeric, limit = 1)
        if (asRadio is Resource.Success &&
            (asRadio.data.programs.isNotEmpty() || asRadio.data.count > 0)
        ) return HomeCardTarget.Radio(numeric)
        podcasts.radioIdForProgram(numeric)?.let { return HomeCardTarget.Radio(it) }
        return if (playlists.getPlaylistDetail(id) is Resource.Success) HomeCardTarget.Playlist(id)
        else HomeCardTarget.Unavailable
    }

    /** Returns immediately when a card re-enters composition, avoiding its fallback-color flash. */
    fun getCachedColor(url: String) = colorRepository.getFromMemory(url)

    suspend fun colorFromLoadedArtwork(url: String, image: coil3.Image) =
        colorRepository.getColorFromLoadedArtwork(url, image)





}

/** 首页卡片点下去要去的目标。 */
sealed interface HomeCardTarget {
    data class Radio(val radioId: Long) : HomeCardTarget
    data class Playlist(val id: String) : HomeCardTarget
    data object Unavailable : HomeCardTarget
}
