package com.example.cycloneconnect.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cycloneconnect.data.news.model.CycloneArticle
import com.example.cycloneconnect.data.news.repository.NewsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

data class NewsUiState(
    val articles: List<CycloneArticle> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class NewsViewModel(
    private val repository: NewsRepository = NewsRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewsUiState())
    val uiState: StateFlow<NewsUiState> = _uiState.asStateFlow()


    private var fetchJob: Job? = null

    fun fetchNews(query: String = "cyclone India") {

        fetchJob?.cancel()

        fetchJob = viewModelScope.launch {

            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null
            )

            val result = repository.getCycloneNews(query)

            result.fold(
                onSuccess = { articles ->
                    _uiState.value = NewsUiState(
                        articles = articles,
                        isLoading = false
                    )
                },
                onFailure = { exception ->

                    if (exception is CancellationException) {
                        throw exception
                    }

                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = exception.localizedMessage
                            ?: "Unable to load news. Please try again."
                    )
                }
            )
        }
    }
}
