package com.example.remedialucp2_039.viewmodel

// BookViewModel.kt
@HiltViewModel
class BookViewModel @Inject constructor(
    private val repository: BookRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookUiState())
    val uiState = _uiState.asStateFlow()

    // Menangani penghapusan dengan pilihan dinamis
    fun performCategoryDeletion(categoryId: Long, deleteBooks: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            repository.deleteCategorySafely(categoryId, deleteBooks, "ADMIN_001")
                .onSuccess {
                    // Trigger UI Sukses
                }
                .onFailure { error ->
                    // Trigger UI Error (Tampilkan pesan Rollback)
                }

            _uiState.update { it.copy(isLoading = false) }
        }
    }
}