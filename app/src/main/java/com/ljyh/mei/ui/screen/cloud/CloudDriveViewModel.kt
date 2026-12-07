package com.ljyh.mei.ui.screen.cloud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ljyh.mei.data.model.domain.MediaMetadata
import com.ljyh.mei.data.network.Resource
import com.ljyh.mei.data.repository.CloudDriveRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CloudDriveViewModel @Inject constructor(
    private val repository: CloudDriveRepository,
) : ViewModel() {

    data class CloudUiState(
        val songs: List<MediaMetadata> = emptyList(),
        val loading: Boolean = false,
        val loadingMore: Boolean = false,
        val hasMore: Boolean = false,
        val error: String? = null,
        val total: Int = 0,
    )

    private val _uiState = MutableStateFlow(CloudUiState())
    val uiState: StateFlow<CloudUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = CloudUiState(loading = true)
            when (val result = repository.loadPage(0)) {
                is Resource.Success -> _uiState.value = CloudUiState(
                    songs = result.data.songs,
                    hasMore = result.data.hasMore,
                    total = result.data.total,
                )
                is Resource.Error -> _uiState.value = CloudUiState(error = result.message)
                Resource.Loading -> Unit
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.loading || state.loadingMore) return
        viewModelScope.launch {
            _uiState.value = state.copy(loadingMore = true)
            when (val result = repository.loadPage(state.songs.size)) {
                is Resource.Success -> _uiState.value = _uiState.value.copy(
                    songs = state.songs + result.data.songs,
                    hasMore = result.data.hasMore,
                    total = result.data.total,
                    loadingMore = false,
                )
                is Resource.Error -> _uiState.value = _uiState.value.copy(
                    error = result.message,
                    loadingMore = false,
                )
                Resource.Loading -> Unit
            }
        }
    }
}
