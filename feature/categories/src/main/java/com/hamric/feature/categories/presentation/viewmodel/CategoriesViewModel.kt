package com.hamric.feature.categories.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamric.core.utility.Logger
import com.hamric.feature.categories.domain.usecase.ObserveCategoriesUseCase
import com.hamric.feature.categories.domain.usecase.SyncCategoriesPreviewsUseCase
import com.hamric.feature.categories.presentation.state.CategoriesUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val observeCategoriesUseCase: ObserveCategoriesUseCase,
    private val syncCategoryPreviewsUseCase: SyncCategoriesPreviewsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoriesUiState(isLoading = true))
    val uiState: StateFlow<CategoriesUiState> = _uiState.asStateFlow()

    init {
        observeCachedCategories()
        syncPreviews(forceRefresh = false)
    }

    private fun observeCachedCategories() {
        viewModelScope.launch {
            observeCategoriesUseCase()
                .catch { throwable ->
                    Logger.e("CategoriesViewModel", "Error observing categories")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = throwable.message ?: "Failed to read cached categories"
                        )
                    }
                }
                .collect { categories ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = state.isLoading && categories.isEmpty(),
                            categories = categories,
                            error = null
                        )
                    }
                }
        }
    }

    fun syncPreviews(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = it.categories.isEmpty(),
                    isRefreshing = forceRefresh && it.categories.isNotEmpty(),
                    error = null
                )
            }

            syncCategoryPreviewsUseCase(forceRefresh = forceRefresh)
                .onFailure { exception ->
                    Logger.e("CategoriesViewModel", "syncPreviews failed")
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            error = if (state.categories.isEmpty()) {
                                exception.message ?: "Failed to load categories"
                            } else {
                                null
                            }
                        )
                    }
                }
                .onSuccess {
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                }
        }
    }

    fun retry() {
        syncPreviews(forceRefresh = true)
    }
}