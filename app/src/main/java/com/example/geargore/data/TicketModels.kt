package com.example.geargore.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class TicketCategory(val label: String) {
    COMPUTER("Компьютер"),
    NETWORK("Сеть"),
    PROJECTOR("Проектор"),
    PERIPHERALS("Периферия"),
    FURNITURE("Мебель"),
    OTHER("Другое")
}

enum class TicketPriority(val label: String) {
    NORMAL("Обычный"),
    HIGH("Высокий")
}

enum class TicketStatus(val label: String) {
    DRAFT("Черновик"),
    NEW("Новая"),
    IN_PROGRESS("В работе"),
    DONE("Выполнена")
}

@Entity(tableName = "tickets")
data class TicketEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val description: String = "",
    val category: String = TicketCategory.COMPUTER.name,
    val cabinet: String = "",
    val priority: String = TicketPriority.NORMAL.name,
    val status: String = TicketStatus.DRAFT.name,
    val photoPath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun categoryEnum(): TicketCategory =
        runCatching { TicketCategory.valueOf(category) }.getOrDefault(TicketCategory.OTHER)

    fun priorityEnum(): TicketPriority =
        runCatching { TicketPriority.valueOf(priority) }.getOrDefault(TicketPriority.NORMAL)

    fun statusEnum(): TicketStatus =
        runCatching { TicketStatus.valueOf(status) }.getOrDefault(TicketStatus.DRAFT)

    fun canEditOrDelete(): Boolean = statusEnum() == TicketStatus.DRAFT

    fun nextStatus(): TicketStatus? = when (statusEnum()) {
        TicketStatus.DRAFT -> TicketStatus.NEW
        TicketStatus.NEW -> TicketStatus.IN_PROGRESS
        TicketStatus.IN_PROGRESS -> TicketStatus.DONE
        TicketStatus.DONE -> null
    }
}

object TicketValidator {
    const val MAX_TITLE_LENGTH = 80
    const val MAX_CABINET_LENGTH = 20
    const val MAX_DESCRIPTION_LENGTH = 500
    const val MAX_PHOTO_LABEL_LENGTH = 40

    fun sanitizeInput(raw: String, maxLength: Int, allowNewLines: Boolean = false): String {
        val sb = StringBuilder(minOf(raw.length, maxLength))
        var i = 0
        while (i < raw.length && sb.length < maxLength) {
            val ch = raw[i]
            if (Character.isHighSurrogate(ch)) {
                i += if (i + 1 < raw.length && Character.isLowSurrogate(raw[i + 1])) 2 else 1
                continue
            }
            if (Character.isLowSurrogate(ch)) {
                i++
                continue
            }
            val type = Character.getType(ch)
            val isAllowed = when {
                ch == '\n' -> allowNewLines
                ch == '\r' || ch == '\t' -> false
                ch == '\uFFFD' || ch == '\uFEFF' -> false
                Character.isISOControl(ch) -> false
                type == Character.FORMAT.toInt() ||
                        type == Character.PRIVATE_USE.toInt() ||
                        type == Character.UNASSIGNED.toInt() ||
                        type == Character.SURROGATE.toInt() -> false
                else -> true
            }
            if (isAllowed) {
                sb.append(ch)
            }
            i++
        }
        return sb.toString()
    }

    fun validateForSubmit(
        title: String,
        description: String,
        cabinet: String,
        priority: TicketPriority,
        photoPath: String?
    ): String? {
        val cleanTitle = sanitizeInput(title, MAX_TITLE_LENGTH + 1, allowNewLines = false).trim()
        val cleanCabinet = sanitizeInput(cabinet, MAX_CABINET_LENGTH + 1, allowNewLines = false).trim()
        val cleanDescription = sanitizeInput(description, MAX_DESCRIPTION_LENGTH + 1, allowNewLines = true).trim()

        if (cleanTitle.isBlank()) return "Укажите название заявки"
        if (cleanTitle.length > MAX_TITLE_LENGTH) {
            return "Название не должно превышать $MAX_TITLE_LENGTH символов"
        }
        if (cleanCabinet.isBlank()) return "Укажите номер кабинета"
        if (cleanCabinet.length > MAX_CABINET_LENGTH) {
            return "Номер кабинета не должен превышать $MAX_CABINET_LENGTH символов"
        }
        if (cleanDescription.isBlank()) return "Добавьте описание неисправности"
        if (cleanDescription.length > MAX_DESCRIPTION_LENGTH) {
            return "Описание не должно превышать $MAX_DESCRIPTION_LENGTH символов"
        }
        if (priority == TicketPriority.HIGH && photoPath.isNullOrBlank()) {
            return "Для высокого приоритета фотография обязательна"
        }
        return null
    }
}