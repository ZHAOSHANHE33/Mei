package com.ljyh.mei.data.repository

import com.ljyh.mei.data.model.domain.MediaMetadata
import com.ljyh.mei.data.model.response.toMediaMetadata
import com.ljyh.mei.data.network.Resource
import com.ljyh.mei.data.network.api.ApiService
import com.ljyh.mei.data.network.safeApiCall
import com.ljyh.mei.utils.netease.NeteaseUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** 我的云盘：分页拉取 + 转成 Mei 统一歌曲模型。 */
@Singleton
class CloudDriveRepository @Inject constructor(
    private val apiService: ApiService,
) {
    companion object {
        const val PAGE_SIZE = 100
    }

    data class CloudPage(
        val songs: List<MediaMetadata>,
        val total: Int,
        val hasMore: Boolean,
    )

    suspend fun loadPage(offset: Int): Resource<CloudPage> = withContext(Dispatchers.IO) {
        safeApiCall {
            val response = apiService.getCloudSongs(limit = PAGE_SIZE, offset = offset)
            if (response.code != 200) error("云盘请求失败 (${response.code})")
            // data 顶层就是数组；count/hasMore 也在顶层
            val songs = response.data.mapNotNull { entry ->
                entry.toMediaMetadata { id -> NeteaseUtils.getResourceLink(id) }
            }
            CloudPage(
                songs = songs,
                total = response.count.takeIf { it > 0 } ?: songs.size,
                hasMore = response.hasMore && songs.isNotEmpty(),
            )
        }
    }
}
