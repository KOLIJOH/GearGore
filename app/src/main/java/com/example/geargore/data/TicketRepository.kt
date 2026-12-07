package com.example.geargore.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.dhatim.fastexcel.Workbook
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Context.settingsDataStore by preferencesDataStore(name = "geargore_settings")

data class FilterPreferences(
    val categoryFilter: String = "ALL",
    val priorityFilter: String = "ALL",
    val statusFilter: String = "ALL"
)

class SettingsStorage(private val context: Context) {
    private val keyCategory = stringPreferencesKey("filter_category")
    private val keyPriority = stringPreferencesKey("filter_priority")
    private val keyStatus = stringPreferencesKey("filter_status")
    private val keyDarkTheme = booleanPreferencesKey("dark_mode")

    val filterPreferencesFlow: Flow<FilterPreferences> = context.settingsDataStore.data.map { prefs ->
        FilterPreferences(
            categoryFilter = prefs[keyCategory]?.takeIf { it.isNotBlank() } ?: "ALL",
            priorityFilter = prefs[keyPriority]?.takeIf { it.isNotBlank() } ?: "ALL",
            statusFilter = prefs[keyStatus]?.takeIf { it.isNotBlank() } ?: "ALL"
        )
    }

    val darkThemeFlow: Flow<Boolean?> = context.settingsDataStore.data.map { prefs ->
        prefs[keyDarkTheme]
    }

    suspend fun saveFilters(category: String, priority: String, status: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyCategory] = category.ifBlank { "ALL" }
            prefs[keyPriority] = priority.ifBlank { "ALL" }
            prefs[keyStatus] = status.ifBlank { "ALL" }
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[keyDarkTheme] = isDark
        }
    }
}

class TicketRepository(
    private val dao: TicketDao,
    private val appContext: Context? = null
) {
    fun observeTickets(): Flow<List<TicketEntity>> = dao.observeAll()

    suspend fun getTicketById(id: String): TicketEntity? = dao.getById(id)

    private fun sanitizeEntity(ticket: TicketEntity): TicketEntity = ticket.copy(
        title = TicketValidator.sanitizeInput(ticket.title, TicketValidator.MAX_TITLE_LENGTH, allowNewLines = false).trim(),
        cabinet = TicketValidator.sanitizeInput(ticket.cabinet, TicketValidator.MAX_CABINET_LENGTH, allowNewLines = false).trim(),
        description = TicketValidator.sanitizeInput(ticket.description, TicketValidator.MAX_DESCRIPTION_LENGTH, allowNewLines = true).trim()
    )

    suspend fun saveDraft(ticket: TicketEntity): Result<Unit> = runCatching {
        if (ticket.statusEnum() != TicketStatus.DRAFT) {
            error("Редактировать можно только черновик")
        }
        val safeTicket = sanitizeEntity(ticket).copy(status = TicketStatus.DRAFT.name)
        dao.upsert(safeTicket)
    }

    suspend fun submitTicket(ticket: TicketEntity): Result<Unit> = runCatching {
        if (ticket.statusEnum() != TicketStatus.DRAFT) {
            error("Отправить в работу можно только черновик")
        }
        val safeTicket = sanitizeEntity(ticket)
        val validationError = TicketValidator.validateForSubmit(
            title = safeTicket.title,
            description = safeTicket.description,
            cabinet = safeTicket.cabinet,
            priority = safeTicket.priorityEnum(),
            photoPath = safeTicket.photoPath
        )
        if (validationError != null) {
            error(validationError)
        }
        dao.upsert(safeTicket.copy(status = TicketStatus.NEW.name))
    }

    suspend fun advanceStatus(ticketId: String): Result<TicketStatus> = runCatching {
        val current = dao.getById(ticketId) ?: error("Заявка не найдена")
        if (current.statusEnum() == TicketStatus.DRAFT) {
            error("Сначала заполните и отправьте черновик")
        }
        val next = current.nextStatus() ?: error("Заявка уже выполнена")
        dao.upsert(current.copy(status = next.name))
        next
    }

    suspend fun deleteDraft(ticketId: String): Result<Unit> = runCatching {
        val current = dao.getById(ticketId) ?: error("Заявка не найдена")
        if (!current.canEditOrDelete()) {
            error("Удалять можно только черновики")
        }
        current.photoPath?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
        dao.delete(current)
    }

    fun filterTickets(
        tickets: List<TicketEntity>,
        query: String,
        categoryFilter: String,
        priorityFilter: String,
        statusFilter: String
    ): List<TicketEntity> {
        val q = TicketValidator.sanitizeInput(query, TicketValidator.MAX_TITLE_LENGTH, allowNewLines = false)
            .trim()
            .lowercase()
        return tickets.filter { item ->
            val matchesQuery = q.isEmpty() ||
                    item.title.lowercase().contains(q) ||
                    item.cabinet.lowercase().contains(q)
            val matchesCategory = categoryFilter.isBlank() || categoryFilter == "ALL" || item.category == categoryFilter
            val matchesPriority = priorityFilter.isBlank() || priorityFilter == "ALL" || item.priority == priorityFilter
            val matchesStatus = statusFilter.isBlank() || statusFilter == "ALL" || item.status == statusFilter
            matchesQuery && matchesCategory && matchesPriority && matchesStatus
        }
    }

    suspend fun exportTicketsToExcel(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = appContext ?: error("Контекст приложения недоступен")
            val tickets = dao.observeAll().first()
            val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

            ctx.contentResolver.openOutputStream(uri)?.use { out ->
                val wb = Workbook(out, "GearGore", "1.0")
                val ws = wb.newWorksheet("Заявки")

                val headers = listOf("№", "Название", "Кабинет", "Категория", "Приоритет", "Статус", "Дата создания", "Описание")
                headers.forEachIndexed { col, title ->
                    ws.value(0, col, title)
                    ws.style(0, col).bold().fillColor("E0E0E0").set()
                }

                tickets.forEachIndexed { idx, t ->
                    val r = idx + 1
                    ws.value(r, 0, idx + 1)
                    ws.value(r, 1, TicketValidator.sanitizeInput(t.title, TicketValidator.MAX_TITLE_LENGTH, false))
                    ws.value(r, 2, TicketValidator.sanitizeInput(t.cabinet, TicketValidator.MAX_CABINET_LENGTH, false))
                    ws.value(r, 3, t.categoryEnum().label)
                    ws.value(r, 4, t.priorityEnum().label)
                    ws.value(r, 5, t.statusEnum().label)
                    ws.value(r, 6, sdf.format(Date(t.createdAt)))
                    ws.value(r, 7, TicketValidator.sanitizeInput(t.description, TicketValidator.MAX_DESCRIPTION_LENGTH, true))
                }
                wb.finish()
            } ?: error("Ошибка записи файла")
            tickets.size
        }
    }

    suspend fun copyPhotoToInternalStorage(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = appContext ?: error("Контекст приложения недоступен")
            val mimeType = ctx.contentResolver.getType(uri)?.lowercase() ?: ""
            if (mimeType == "image/gif" || (mimeType.isNotEmpty() && mimeType !in setOf("image/jpeg", "image/jpg", "image/png", "image/webp"))) {
                error("Разрешены только статичные фото (JPEG, PNG, WebP). GIF и анимации запрещены.")
            }

            val photosDir = File(ctx.filesDir, "ticket_photos").apply { mkdirs() }
            val destFile = File(photosDir, "photo_${UUID.randomUUID()}.jpg")
            val maxBytes = 15L * 1024L * 1024L

            ctx.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(6)
                val readHeader = input.read(header)
                if (readHeader >= 3 && header[0] == 'G'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'F'.code.toByte()) {
                    error("GIF-анимации не поддерживаются")
                }
                destFile.outputStream().use { output ->
                    if (readHeader > 0) {
                        output.write(header, 0, readHeader)
                    }
                    var totalBytes = readHeader.coerceAtLeast(0).toLong()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count == -1) break
                        totalBytes += count
                        if (totalBytes > maxBytes) {
                            destFile.delete()
                            error("Файл слишком большой (максимум 15 МБ)")
                        }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: error("Не удалось прочитать выбранное изображение")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(destFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outMimeType == "image/gif") {
                destFile.delete()
                error("Файл повреждён или не является статичным изображением")
            }
            destFile.absolutePath
        }
    }
    suspend fun saveRenderedBitmap(bitmap: Bitmap): Result<String> = withContext(Dispatchers.IO) {

        runCatching {
            val ctx = appContext ?: error("Контекст недоступен")
            val photosDir = File(ctx.filesDir, "ticket_photos").apply { mkdirs() }
            val destFile = File(photosDir, "edited_${UUID.randomUUID()}.jpg")
            destFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            destFile.absolutePath
        }
    }
    suspend fun exportPhotoToGallery(sourcePath: String): Result<Unit> = withContext(Dispatchers.IO) {

        runCatching {
            val ctx = appContext ?: error("Контекст недоступен")
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists()) error("Файл фотографии не найден")
            val fileName = "GearGore_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GearGore")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Не удалось создать запись в галерее")
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            } ?: error("Ошибка записи файла в галерею")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        }
    }
    suspend fun seedDemoIfEmpty() {
        if (dao.count() == 0) {
            dao.upsert(
                TicketEntity(
                    title = "Не включается проектор",
                    description = "Лампа мигает красным, нет сигнала по HDMI",
                    category = TicketCategory.PROJECTOR.name,
                    cabinet = "304",
                    priority = TicketPriority.NORMAL.name,
                    status = TicketStatus.NEW.name,
                    createdAt = System.currentTimeMillis() - 3600_000L
                )
            )
            dao.upsert(
                TicketEntity(
                    title = "Обрыв витой пары у стола преподавателя",
                    description = "Сломан коннектор RJ-45, нет интернета на ПК",
                    category = TicketCategory.NETWORK.name,
                    cabinet = "215",
                    priority = TicketPriority.NORMAL.name,
                    status = TicketStatus.IN_PROGRESS.name,
                    createdAt = System.currentTimeMillis() - 7200_000L
                )
            )
        }
    }
}