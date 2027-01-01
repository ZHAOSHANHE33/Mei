package com.ljyh.mei.ui.screen.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ljyh.mei.data.network.Resource
import com.ljyh.mei.data.repository.AppRelease
import com.ljyh.mei.data.repository.DownloadProgress
import com.ljyh.mei.data.repository.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class UpdateUiState(
    val currentVersion: String = "",
    val checking: Boolean = false,
    /** 有可用的新版本 */
    val release: AppRelease? = null,
    val upToDate: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int = 0,
    /** 下载明细：速度、当前源、已下载字节。慢网下界面要展示这些。 */
    val download: DownloadProgress? = null,
    val downloadedFile: File? = null,
    val error: String? = null,
)

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val repository: UpdateRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(UpdateUiState(currentVersion = repository.currentVersion))
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    /**
     * 查询最新版本。[force] 用于「重新检查」，但仓库层仍限制 30 秒内不重复请求，
     * 防止连点把 GitHub 的每小时 60 次额度耗光。
     */
    fun check(force: Boolean = false) {
        if (_state.value.checking || _state.value.downloading) return
        _state.value = _state.value.copy(checking = true, error = null, upToDate = false)
        viewModelScope.launch {
            when (val result = repository.latestRelease(force)) {
                is Resource.Success -> {
                    val release = result.data
                    val newer = UpdateRepository.isNewer(release.versionName, repository.currentVersion)
                    _state.value = _state.value.copy(
                        checking = false,
                        release = release.takeIf { newer },
                        upToDate = !newer,
                    )
                }

                is Resource.Error -> _state.value = _state.value.copy(
                    checking = false, error = result.message,
                )

                Resource.Loading -> Unit
            }
        }
    }

    /** 进入页面时调用：只有还没查过、也没在下载时才自动查一次（对齐 GhReleaseBoost 的 Idle → check）。 */
    fun checkIfIdle() {
        val s = _state.value
        if (s.checking || s.downloading || s.release != null || s.upToDate ||
            s.error != null || s.downloadedFile != null
        ) return
        check()
    }

    fun download() {
        val release = _state.value.release ?: return
        if (_state.value.downloading) return
        _state.value = _state.value.copy(
            downloading = true, progress = 0, download = null, error = null,
        )
        viewModelScope.launch {
            when (val result = repository.download(release) { detail ->
                // 直接套用回调里的百分比，避免与 progress 两个来源不一致。
                _state.value = _state.value.copy(progress = detail.percent, download = detail)
            }) {
                is Resource.Success -> {
                    val file = result.data
                    _state.value = _state.value.copy(
                        downloading = false, progress = 100, downloadedFile = file,
                    )
                    // 与 GhReleaseBoost 一致：下载完成立刻尝试调起系统安装器；
                    // 未授权「安装未知应用」则直接跳到授权页，回来点「安装更新」即可。
                    if (repository.canInstallPackages()) {
                        if (!repository.installApk(file)) {
                            _state.value = _state.value.copy(
                                error = "无法调起系统安装器，请点击下方「安装更新」重试",
                            )
                        }
                    } else {
                        repository.openInstallPermissionSetting()
                    }
                }

                is Resource.Error -> _state.value = _state.value.copy(
                    downloading = false, error = result.message,
                )

                Resource.Loading -> Unit
            }
        }
    }

    fun canInstallPackages(): Boolean = repository.canInstallPackages()

    fun openInstallPermissionSetting() = repository.openInstallPermissionSetting()

    /** 接口额度用完时的退路：直接在浏览器打开 Releases 页面。 */
    fun openReleasePage() = repository.openReleasePage()

    /** 返回 false 表示系统安装器没起来。 */
    fun install(): Boolean {
        val file = _state.value.downloadedFile ?: return false
        val ok = repository.installApk(file)
        if (!ok) {
            _state.value = _state.value.copy(
                error = "无法调起系统安装器，请确认已允许「安装未知应用」后重试",
            )
        }
        return ok
    }
}
