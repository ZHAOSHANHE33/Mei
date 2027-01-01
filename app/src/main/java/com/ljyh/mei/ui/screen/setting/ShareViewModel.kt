package com.ljyh.mei.ui.screen.setting

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ljyh.mei.constants.CookieKey
import com.ljyh.mei.constants.UserAvatarUrlKey
import com.ljyh.mei.constants.UserIdKey
import com.ljyh.mei.constants.UserNicknameKey
import com.ljyh.mei.constants.UserPhotoKey
import com.ljyh.mei.data.model.domain.UserAccountSummary
import com.ljyh.mei.data.model.auth.QrLoginStatus
import com.ljyh.mei.data.model.auth.QrLoginUiState
import com.ljyh.mei.data.network.Resource
import com.ljyh.mei.data.repository.ShareRepository
import com.ljyh.mei.data.repository.UserRepository
import com.ljyh.mei.utils.preferences.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltViewModel
class ShareViewModel @Inject constructor(
    private val repository: ShareRepository,
    private val userRepository: UserRepository,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {


    private val _userAccount = MutableStateFlow<Resource<UserAccountSummary>>(Resource.Loading)
    val userAccount: StateFlow<Resource<UserAccountSummary>> = _userAccount

    private val _qrLoginState = MutableStateFlow<QrLoginUiState>(QrLoginUiState.Idle)
    val qrLoginState: StateFlow<QrLoginUiState> = _qrLoginState.asStateFlow()

    private var qrLoginJob: Job? = null

    fun getUserAccount(){
        viewModelScope.launch {
            refreshUserAccount()
        }
    }

    fun saveCookie(cookie: String) {
        viewModelScope.launch {
            val normalized = cookie.trim()
            context.dataStore.edit { preferences ->
                val changed = preferences[CookieKey].orEmpty() != normalized
                if (normalized.isBlank()) preferences.remove(CookieKey)
                else preferences[CookieKey] = normalized
                if (changed) {
                    preferences.remove(UserIdKey)
                    preferences.remove(UserNicknameKey)
                    preferences.remove(UserAvatarUrlKey)
                    preferences.remove(UserPhotoKey)
                }
            }
            if (normalized.isNotBlank()) refreshUserAccount()
            else _userAccount.value = Resource.Loading
        }
    }

    fun ensureQrLoginStarted() {
        if (_qrLoginState.value == QrLoginUiState.Idle) startQrLogin()
    }

    /**
     * 生成账号导出 JSON。未登录（无 cookie）时返回 null。
     * 导出的凭据等价于账号本身，仅在用户主动保存到本地文件时生成。
     */
    suspend fun buildAccountExport(): String? {
        val preferences = context.dataStore.data.first()
        val cookie = preferences[CookieKey]?.takeIf(String::isNotBlank) ?: return null
        val account = JSONObject().apply {
            put("version", 1)
            put("cookie", cookie)
            preferences[UserIdKey]?.takeIf(String::isNotBlank)?.let { put("userId", it) }
            preferences[UserNicknameKey]?.takeIf(String::isNotBlank)?.let { put("nickname", it) }
            preferences[UserAvatarUrlKey]?.takeIf(String::isNotBlank)?.let { put("avatarUrl", it) }
            put("exportedAt", java.time.OffsetDateTime.now().toString())
        }
        return JSONObject().put("meiAccount", account).toString(2)
    }

    /**
     * 从导出 JSON 或纯 MUSIC_U 文本导入账号，未登录状态下也能使用。
     * 写入 cookie 后由 [refreshUserAccount] 自动补全昵称与头像。
     */
    fun importAccountPayload(payload: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val cookie = extractImportCookie(payload)
            if (cookie == null) {
                onResult("未识别到登录凭据：请选择本应用导出的 JSON 文件，或粘贴 MUSIC_U 值")
                return@launch
            }
            context.dataStore.edit { preferences ->
                val changed = preferences[CookieKey].orEmpty() != cookie
                preferences[CookieKey] = cookie
                if (changed) {
                    preferences.remove(UserIdKey)
                    preferences.remove(UserNicknameKey)
                    preferences.remove(UserAvatarUrlKey)
                    preferences.remove(UserPhotoKey)
                }
            }
            refreshUserAccount()
            onResult("账号已导入，正在验证登录状态…")
        }
    }

    /** 从导出 JSON、完整 Cookie 串或纯值中提取 MUSIC_U。 */
    private fun extractImportCookie(payload: String): String? {
        val text = payload.trim()
        if (text.isEmpty()) return null
        runCatching {
            val root = JSONObject(text)
            val account = root.optJSONObject("meiAccount") ?: root
            val cookie = account.optString("cookie").trim()
            if (cookie.isNotBlank()) return cookie
        }
        MusicUCookiePattern.find(text)?.groupValues?.get(1)?.let { return it }
        // 兜底：整段不含空白的长文本视为纯凭据值
        return text.takeIf { it.length >= 16 && !it.contains(' ') }
    }


    fun startQrLogin() {
        qrLoginJob?.cancel()
        _qrLoginState.value = QrLoginUiState.Loading
        qrLoginJob = viewModelScope.launch {
            val keyResult = userRepository.createQrLoginKey()
            if (!currentCoroutineContext().isActive) return@launch
            when (keyResult) {
                is Resource.Error -> {
                    _qrLoginState.value = QrLoginUiState.Error(keyResult.message)
                }

                Resource.Loading -> Unit
                is Resource.Success -> {
                    if (keyResult.data.code != 200) {
                        _qrLoginState.value = QrLoginUiState.Error(
                            keyResult.data.message ?: "获取二维码失败（${keyResult.data.code}）",
                        )
                        return@launch
                    }
                    val unikey = keyResult.data.unikey?.takeIf(String::isNotBlank)
                    if (unikey == null) {
                        _qrLoginState.value = QrLoginUiState.Error("获取二维码失败：响应中缺少登录凭据")
                        return@launch
                    }
                    val loginUrl = buildQrLoginUrl(unikey)
                    _qrLoginState.value = QrLoginUiState.Waiting(loginUrl)
                    pollQrLogin(unikey, loginUrl)
                }
            }
        }
    }

    fun refreshQrLogin() = startQrLogin()

    fun stopQrLogin() {
        qrLoginJob?.cancel()
        qrLoginJob = null
        _qrLoginState.value = QrLoginUiState.Idle
    }

    private suspend fun pollQrLogin(unikey: String, loginUrl: String) {
        var consecutiveNetworkErrors = 0
        val startedAtNanos = System.nanoTime()
        while (currentCoroutineContext().isActive) {
            if (System.nanoTime() - startedAtNanos >= QR_LOGIN_MAX_DURATION_NANOS) {
                _qrLoginState.value = QrLoginUiState.Expired(loginUrl)
                return
            }
            delay(QR_POLL_INTERVAL_MS)
            val result = userRepository.checkQrLogin(unikey)
            if (!currentCoroutineContext().isActive) return
            when (result) {
                is Resource.Error -> {
                    consecutiveNetworkErrors += 1
                    if (consecutiveNetworkErrors >= MAX_CONSECUTIVE_NETWORK_ERRORS) {
                        _qrLoginState.value = QrLoginUiState.Error(result.message, loginUrl)
                        return
                    }
                }

                Resource.Loading -> Unit
                is Resource.Success -> {
                    consecutiveNetworkErrors = 0
                    val check = result.data
                    when (QrLoginStatus.fromCode(check.code)) {
                        QrLoginStatus.Expired -> {
                            _qrLoginState.value = QrLoginUiState.Expired(loginUrl)
                            return
                        }

                        QrLoginStatus.Waiting -> {
                            _qrLoginState.value = QrLoginUiState.Waiting(loginUrl)
                        }

                        QrLoginStatus.Scanned -> {
                            _qrLoginState.value = QrLoginUiState.Scanned(loginUrl, check.nickname)
                        }

                        QrLoginStatus.Success -> {
                            val musicU = check.musicU
                            if (musicU.isNullOrBlank()) {
                                _qrLoginState.value = QrLoginUiState.Error(
                                    message = "Login succeeded but MUSIC_U was missing",
                                    loginUrl = loginUrl,
                                )
                                return
                            }
                            context.dataStore.edit {
                                it[CookieKey] = musicU
                                it.remove(UserIdKey)
                                it.remove(UserNicknameKey)
                                it.remove(UserAvatarUrlKey)
                                it.remove(UserPhotoKey)
                            }
                            _qrLoginState.value = QrLoginUiState.Success(check.nickname)
                            refreshUserAccount()
                            return
                        }

                        QrLoginStatus.Unknown -> {
                            _qrLoginState.value = QrLoginUiState.Error(
                                check.message?.takeIf(String::isNotBlank)
                                    ?: "二维码登录失败（${check.code}），请刷新二维码",
                                loginUrl,
                            )
                            return
                        }
                    }
                }
            }
        }
    }

    private suspend fun refreshUserAccount() {
        val cookie = context.dataStore.data.first()[CookieKey].orEmpty()
        if (cookie.isBlank()) return
        _userAccount.value = Resource.Loading
        val result = userRepository.getUserAccount()
        if (context.dataStore.data.first()[CookieKey] != cookie) return
        _userAccount.value = result
        val account = (result as? Resource.Success)?.data ?: return
        if (account.code != 200) return
        val profile = account.profile ?: return
        val uid = profile.userId.toString()
        context.dataStore.edit { preferences ->
            if (preferences[CookieKey] != cookie) return@edit
            preferences[UserIdKey] = uid
            preferences[UserNicknameKey] = profile.nickname
            preferences[UserAvatarUrlKey] = profile.avatarUrl
        }
    }

    override fun onCleared() {
        qrLoginJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val QR_POLL_INTERVAL_MS = 1_200L
        const val MAX_CONSECUTIVE_NETWORK_ERRORS = 15
        val QR_LOGIN_MAX_DURATION_NANOS = TimeUnit.MINUTES.toNanos(3)

        /** 从任意 Cookie 串中提取 MUSIC_U 值。 */
        val MusicUCookiePattern = Regex("(?:^|[;,\\s])MUSIC_U=([^;,\\s]+)", RegexOption.IGNORE_CASE)

        fun buildQrLoginUrl(unikey: String): String {
            val encodedKey = URLEncoder.encode(unikey, StandardCharsets.UTF_8.toString())
            return "https://music.163.com/login?codekey=$encodedKey"
        }
    }


}
