package com.example.geargore.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.geargore.data.AppDatabase
import com.example.geargore.data.FilterPreferences
import com.example.geargore.data.SettingsStorage
import com.example.geargore.data.TicketCategory
import com.example.geargore.data.TicketEntity
import com.example.geargore.data.TicketPriority
import com.example.geargore.data.TicketRepository
import com.example.geargore.data.TicketStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TicketListUiState(
    val tickets: List<TicketEntity> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val categoryFilter: String = "ALL",
    val priorityFilter: String = "ALL",
    val statusFilter: String = "ALL"
)

class TicketViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = TicketRepository(db.ticketDao(), application)
    private val settingsStorage = SettingsStorage(application)

    private val _searchQuery = MutableStateFlow("")
    private val _storageError = MutableStateFlow<String?>(null)
    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val darkThemePreference: StateFlow<Boolean?> = settingsStorage.darkThemeFlow
        .catch { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val uiState: StateFlow<TicketListUiState> = combine(
        repository.observeTickets()
            .catch { e ->
                _storageError.value = "Ошибка чтения базы данных: ${e.message}"
                emit(emptyList())
            },
        _searchQuery,
        settingsStorage.filterPreferencesFlow
            .catch { emit(FilterPreferences()) },
        _storageError
    ) { allTickets, query, prefs, storageErr ->
        val filtered = repository.filterTickets(
            tickets = allTickets,
            query = query,
            categoryFilter = prefs.categoryFilter,
            priorityFilter = prefs.priorityFilter,
            statusFilter = prefs.statusFilter
        )
        TicketListUiState(
            tickets = filtered,
            isLoading = false,
            errorMessage = storageErr,
            searchQuery = query,
            categoryFilter = prefs.categoryFilter,
            priorityFilter = prefs.priorityFilter,
            statusFilter = prefs.statusFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TicketListUiState(isLoading = true)
    )

    init {
        viewModelScope.launch {
            runCatching { repository.seedDemoIfEmpty() }
                .onFailure { _storageError.value = "Ошибка инициализации данных: ${it.message}" }
        }
    }

    fun toggleDarkTheme(currentDark: Boolean) {
        viewModelScope.launch {
            settingsStorage.setDarkTheme(!currentDark)
        }
    }

    fun exportToExcel(uri: Uri) {
        viewModelScope.launch {
            repository.exportTicketsToExcel(uri)
                .onSuccess { count ->
                    _actionMessage.value = "Экспортировано заявок: $count"
                }
                .onFailure { e ->
                    _actionMessage.value = "Ошибка экспорта: ${e.message}"
                }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun updateFilters(category: String, priority: String, status: String) {
        viewModelScope.launch {
            settingsStorage.saveFilters(category, priority, status)
        }
    }

    fun resetFilters() {
        updateFilters("ALL", "ALL", "ALL")
        _searchQuery.value = ""
    }

    suspend fun getTicketById(id: String): TicketEntity? = repository.getTicketById(id)

    fun saveDraft(
        existingId: String?,
        title: String,
        description: String,
        category: TicketCategory,
        cabinet: String,
        priority: TicketPriority,
        photoPath: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val existing = existingId?.let { repository.getTicketById(it) }
            val entity = TicketEntity(
                id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                title = title.trim(),
                description = description.trim(),
                category = category.name,
                cabinet = cabinet.trim(),
                priority = priority.name,
                status = existing?.status ?: TicketStatus.DRAFT.name,
                photoPath = photoPath,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            repository.saveDraft(entity)
                .onSuccess {
                    _actionMessage.value = "Черновик сохранён"
                    onSuccess()
                }
                .onFailure { e ->
                    _actionMessage.value = e.message ?: "Не удалось сохранить черновик"
                }
        }
    }

    fun submitTicket(
        existingId: String?,
        title: String,
        description: String,
        category: TicketCategory,
        cabinet: String,
        priority: TicketPriority,
        photoPath: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val existing = existingId?.let { repository.getTicketById(it) }
            val entity = TicketEntity(
                id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                title = title.trim(),
                description = description.trim(),
                category = category.name,
                cabinet = cabinet.trim(),
                priority = priority.name,
                status = existing?.status ?: TicketStatus.DRAFT.name,
                photoPath = photoPath,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            repository.submitTicket(entity)
                .onSuccess {
                    _actionMessage.value = "Заявка создана и переведена в «Новая»"
                    onSuccess()
                }
                .onFailure { e ->
                    _actionMessage.value = e.message ?: "Ошибка валидации заявки"
                }
        }
    }

    fun advanceStatus(ticketId: String, onUpdated: () -> Unit = {}) {
        viewModelScope.launch {
            repository.advanceStatus(ticketId)
                .onSuccess { next ->
                    _actionMessage.value = "Статус изменён: ${next.label}"
                    onUpdated()
                }
                .onFailure { e ->
                    _actionMessage.value = e.message ?: "Не удалось сменить статус"
                }
        }
    }

    fun deleteDraft(ticketId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteDraft(ticketId)
                .onSuccess {
                    _actionMessage.value = "Черновик удалён"
                    onDeleted()
                }
                .onFailure { e ->
                    _actionMessage.value = e.message ?: "Ошибка при удалении"
                }
        }
    }

    fun importPhoto(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            repository.copyPhotoToInternalStorage(uri)
                .onSuccess { path -> onResult(path) }
                .onFailure { e ->
                    _actionMessage.value = e.message ?: "Не удалось загрузить фото"
                    onResult(null)
                }
        }
    }

    fun saveEditedBitmap(bitmap: Bitmap, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            repository.saveRenderedBitmap(bitmap)
                .onSuccess { newPath ->
                    _actionMessage.value = "Изменения фото применены"
                    onResult(newPath)
                }
                .onFailure { e ->
                    _actionMessage.value = e.message ?: "Ошибка сохранения фото"
                    onResult(null)
                }
        }
    }

    fun savePhotoToGallery(sourcePath: String) {
        viewModelScope.launch {
            repository.exportPhotoToGallery(sourcePath)
                .onSuccess { _actionMessage.value = "Фото сохранено в Галерею (Pictures/GearGore)" }
                .onFailure { e -> _actionMessage.value = e.message ?: "Не удалось сохранить фото" }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }
}