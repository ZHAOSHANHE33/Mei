package com.ljyh.mei.data.model.response

import com.ljyh.mei.data.model.domain.MediaMetadata
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 网易云「我的云盘」列表响应。
 *
 * 云盘接口的字段在不同账号/不同歌曲下差异很大（比如未匹配曲库的私有歌曲
 * 可能没有 song 嵌套对象，只有平铺的 name/artist/album/cover）。
 * 因此这里所有字段一律可空 + 默认值，配合全局 ignoreUnknownKeys，
 * 保证任何返回都不会像 subscribed:null 那样把页面打崩。
 */
@Serializable
data class UserCloud(
    @SerialName("code") val code: Int = 0,
    @SerialName("hasMore") val hasMore: Boolean = false,
    @SerialName("data") val data: CloudData? = null,
) {
    @Serializable
    data class CloudData(
        @SerialName("count") val count: Int = 0,
        @SerialName("songs") val songs: List<CloudSong> = emptyList(),
    )

    @Serializable
    data class CloudSong(
        /** 云盘资源 id（网易云返回里的 id 字段） */
        @SerialName("id") val id: Long = 0L,
        /** 真实曲库歌曲 id —— 播放必须用这个，云盘私有文件可能没有 */
        @SerialName("songId") val songId: Long = 0L,
        @SerialName("name") val name: String? = null,
        @SerialName("artist") val artist: String? = null,
        @SerialName("album") val album: String? = null,
        /** 封面 pic id，需要走 getResourceLink 拼 url */
        @SerialName("cover") val cover: Long = 0L,
        @SerialName("dt") val dt: Long = 0L,
        @SerialName("bitrate") val bitrate: Int = 0,
        @SerialName("fileSize") val fileSize: Long = 0L,
        @SerialName("uploadTime") val uploadTime: Long = 0L,
        /** 匹配到曲库时才有的完整歌曲对象 */
        @SerialName("song") val song: CloudNestedSong? = null,
    )

    @Serializable
    data class CloudNestedSong(
        @SerialName("id") val id: Long = 0L,
        @SerialName("name") val name: String? = null,
        @SerialName("dt") val dt: Long = 0L,
        @SerialName("ar") val artists: List<CloudArtist> = emptyList(),
        @SerialName("al") val album: CloudAlbum? = null,
    )

    @Serializable
    data class CloudArtist(
        @SerialName("id") val id: Long = 0L,
        @SerialName("name") val name: String? = null,
    )

    @Serializable
    data class CloudAlbum(
        @SerialName("id") val id: Long = 0L,
        @SerialName("name") val name: String? = null,
        @SerialName("picId") val picId: Long = 0L,
        @SerialName("picUrl") val picUrl: String? = null,
    )
}

/**
 * 播放用的 id：优先真实曲库 songId，没有就用云盘 id。
 * songId <= 0 时退回 id；两者都无效返回 null，直接过滤掉不塞进队列。
 */
internal fun UserCloud.CloudSong.playableId(): Long? =
    songId.takeIf { it > 0 } ?: id.takeIf { it > 0 }

/** 转 Mei 统一歌曲模型：优先用嵌套 song（字段最全），否则退回平铺字段。 */
internal fun UserCloud.CloudSong.toMediaMetadata(getResourceLink: (String) -> String): MediaMetadata? {
    val mediaId = playableId() ?: return null
    val nested = song
    val title = nested?.name?.takeIf { it.isNotBlank() }
        ?: name?.takeIf { it.isNotBlank() }
        ?: return null
    val artists = if (nested != null && nested.artists.isNotEmpty()) {
        nested.artists.map { MediaMetadata.Artist(it.id, it.name.orEmpty()) }
    } else {
        listOf(MediaMetadata.Artist(0L, artist?.takeIf { it.isNotBlank() } ?: "未知歌手"))
    }
    val coverUrl = nested?.album?.picUrl?.takeIf { it.isNotBlank() }
        ?: nested?.album?.picId?.takeIf { it > 0 }?.let { getResourceLink(it.toString()) }
        ?: cover.takeIf { it > 0 }?.let { getResourceLink(it.toString()) }
        ?: ""
    val duration = nested?.dt?.takeIf { it > 0 } ?: dt
    val albumId = nested?.album?.id ?: 0L
    val albumTitle = nested?.album?.name?.takeIf { it.isNotBlank() } ?: album.orEmpty()
    return MediaMetadata(
        id = mediaId,
        title = title,
        coverUrl = coverUrl,
        artists = artists,
        duration = duration,
        album = MediaMetadata.Album(albumId, albumTitle),
    )
}
