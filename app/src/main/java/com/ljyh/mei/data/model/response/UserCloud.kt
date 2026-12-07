package com.ljyh.mei.data.model.response

import com.ljyh.mei.data.model.domain.MediaMetadata
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 网易云「我的云盘」列表响应。
 *
 * 真实返回（/weapi/v1/cloud/get）：
 * {
 *   "code": 200,
 *   "count": 123,
 *   "hasMore": true,
 *   "data": [
 *     {
 *       "privateCloud": {
 *         "id": 6311708,          // 云盘资源 id
 *         "songId": 123456,       // 真实曲库 id（可播放）
 *         "songName": "歌名",
 *         "artist": "歌手",
 *         "album": "专辑",
 *         "cover": 12345,         // 封面 pic id
 *         "bitrate": 320000,
 *         "fileSize": 12345678,
 *         "addTime": 1700000000000,
 *         "lyricId": 0,
 *         "simpleSong": { "id":..., "name":..., "ar":[...], "al":{...}, "dt":... }
 *       }
 *     }
 *   ]
 * }
 *
 * 注意：data 是数组，不是对象；每首歌包在 privateCloud 里；不同账号/歌曲字段差异很大，
 * 因此所有字段一律可空 + 默认值，配合全局 ignoreUnknownKeys，任何返回都不会把页面打崩。
 */
@Serializable
data class UserCloud(
    @SerialName("code") val code: Int = 0,
    @SerialName("hasMore") val hasMore: Boolean = false,
    @SerialName("count") val count: Int = 0,
    /** 顶层就是歌曲数组（旧模型误写成对象，导致 $.data 解析失败） */
    @SerialName("data") val data: List<CloudEntry> = emptyList(),
) {
    /** data 数组里的每一项，歌曲包在 privateCloud 中；也兼容平铺在顶层的情况。 */
    @Serializable
    data class CloudEntry(
        @SerialName("privateCloud") val privateCloud: CloudSong? = null,
        // 平铺兜底：某些版本/账号直接在顶层给歌曲字段
        @SerialName("id") val id: Long = 0L,
        @SerialName("songId") val songId: Long = 0L,
        @SerialName("songName") val songName: String? = null,
        @SerialName("name") val name: String? = null,
        @SerialName("artist") val artist: String? = null,
        @SerialName("album") val album: String? = null,
        @SerialName("cover") val cover: Long = 0L,
        @SerialName("dt") val dt: Long = 0L,
        @SerialName("bitrate") val bitrate: Int = 0,
        @SerialName("fileSize") val fileSize: Long = 0L,
        @SerialName("addTime") val addTime: Long = 0L,
        @SerialName("uploadTime") val uploadTime: Long = 0L,
        @SerialName("simpleSong") val simpleSong: CloudNestedSong? = null,
    )

    /** privateCloud 内容：云盘资源 + 可选的简单歌曲对象。 */
    @Serializable
    data class CloudSong(
        /** 云盘资源 id（网易云返回里的 id 字段），不能当播放 id */
        @SerialName("id") val id: Long = 0L,
        /** 真实曲库歌曲 id —— 播放必须用这个 */
        @SerialName("songId") val songId: Long = 0L,
        @SerialName("songName") val songName: String? = null,
        @SerialName("name") val name: String? = null,
        @SerialName("artist") val artist: String? = null,
        @SerialName("album") val album: String? = null,
        /** 封面 pic id，需要走 getResourceLink 拼 url */
        @SerialName("cover") val cover: Long = 0L,
        @SerialName("coverId") val coverId: String? = null,
        @SerialName("dt") val dt: Long = 0L,
        @SerialName("bitrate") val bitrate: Int = 0,
        @SerialName("fileSize") val fileSize: Long = 0L,
        @SerialName("addTime") val addTime: Long = 0L,
        @SerialName("lyricId") val lyricId: Long = 0L,
        @SerialName("simpleSong") val simpleSong: CloudNestedSong? = null,
    )

    /** 匹配到曲库时才有的完整歌曲对象。字段几乎都可能为 null，全部可空容错。 */
    @Serializable
    data class CloudNestedSong(
        @SerialName("id") val id: Long? = null,
        @SerialName("name") val name: String? = null,
        @SerialName("dt") val dt: Long? = null,
        // 网易云对部分歌曲返回 ar:null / alia:null，声明成非空 List 会直接把解析打崩。
        @SerialName("ar") val artists: List<CloudArtist?>? = null,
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
 * 播放用的 id：优先真实曲库 songId（含嵌套 simpleSong.id），没有就用云盘资源 id。
 * <=0 时过滤掉，不塞进播放队列。
 */
internal fun UserCloud.CloudSong.playableId(): Long? {
    val nestedId = simpleSong?.id ?: 0L
    return songId.takeIf { it > 0 }
        ?: nestedId.takeIf { it > 0 }
        ?: id.takeIf { it > 0 }
}

/** 平铺兜底项转播放 id */
internal fun UserCloud.CloudEntry.playableId(): Long? {
    val pc = privateCloud
    return when {
        pc != null -> pc.playableId()
        else -> songId.takeIf { it > 0 }
            ?: simpleSong?.id?.takeIf { it > 0 }
            ?: id.takeIf { it > 0 }
    }
}

/** 转 Mei 统一歌曲模型：优先用嵌套 song（字段最全），否则退回平铺字段。 */
internal fun UserCloud.CloudEntry.toMediaMetadata(getResourceLink: (String) -> String): MediaMetadata? {
    val pc = privateCloud
    val nested = pc?.simpleSong ?: simpleSong
    val mediaId = playableId() ?: return null
    val title = nested?.name?.takeIf { it.isNotBlank() }
        ?: pc?.songName?.takeIf { it.isNotBlank() }
        ?: pc?.name?.takeIf { it.isNotBlank() }
        ?: songName?.takeIf { it.isNotBlank() }
        ?: name?.takeIf { it.isNotBlank() }
        ?: return null
    val nestedArtists = nested?.artists.orEmpty().mapNotNull { artist ->
        artist?.let { MediaMetadata.Artist(it.id, it.name.orEmpty()) }
    }
    val artists = if (nestedArtists.isNotEmpty()) {
        nestedArtists
    } else {
        val artistName = pc?.artist?.takeIf { it.isNotBlank() }
            ?: artist?.takeIf { it.isNotBlank() }
            ?: "未知歌手"
        listOf(MediaMetadata.Artist(0L, artistName))
    }
    val coverUrl = nested?.album?.picUrl?.takeIf { it.isNotBlank() }
        ?: nested?.album?.picId?.takeIf { it > 0 }?.let { getResourceLink(it.toString()) }
        ?: pc?.cover?.takeIf { it > 0 }?.let { getResourceLink(it.toString()) }
        ?: cover.takeIf { it > 0 }?.let { getResourceLink(it.toString()) }
        ?: ""
    val duration = nested?.dt?.takeIf { it > 0 }
        ?: pc?.dt?.takeIf { it > 0 }
        ?: dt
    val albumId = nested?.album?.id ?: 0L
    val albumTitle = nested?.album?.name?.takeIf { it.isNotBlank() }
        ?: pc?.album?.takeIf { it.isNotBlank() }
        ?: album.orEmpty()
    return MediaMetadata(
        id = mediaId,
        title = title,
        coverUrl = coverUrl,
        artists = artists,
        duration = duration,
        album = MediaMetadata.Album(albumId, albumTitle),
    )
}
