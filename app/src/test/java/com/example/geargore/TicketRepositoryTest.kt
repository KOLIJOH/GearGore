package com.example.geargore

import com.example.geargore.data.TicketCategory
import com.example.geargore.data.TicketDao
import com.example.geargore.data.TicketEntity
import com.example.geargore.data.TicketPriority
import com.example.geargore.data.TicketRepository
import com.example.geargore.data.TicketStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeTicketDao : TicketDao {
    private val items = linkedMapOf<String, TicketEntity>()
    private val flow = MutableStateFlow<List<TicketEntity>>(emptyList())

    override fun observeAll(): Flow<List<TicketEntity>> = flow

    override suspend fun getById(id: String): TicketEntity? = items[id]

    override suspend fun upsert(ticket: TicketEntity) {
        items[ticket.id] = ticket
        flow.value = items.values.toList()
    }

    override suspend fun delete(ticket: TicketEntity) {
        items.remove(ticket.id)
        flow.value = items.values.toList()
    }

    override suspend fun count(): Int = items.size
}

class TicketRepositoryTest {
    private lateinit var dao: FakeTicketDao
    private lateinit var repository: TicketRepository

    @Before
    fun setup() {
        dao = FakeTicketDao()
        repository = TicketRepository(dao)
    }

    @Test
    fun `empty draft can be saved without required fields`() = runBlocking {
        val draft = TicketEntity(title = "", description = "", cabinet = "")
        val result = repository.saveDraft(draft)
        assertTrue(result.isSuccess)
        assertEquals(TicketStatus.DRAFT.name, dao.getById(draft.id)?.status)
    }

    @Test
    fun `submit fails when required fields are blank`() = runBlocking {
        val invalid = TicketEntity(title = "Сломан ПК", description = "", cabinet = "101")
        val result = repository.submitTicket(invalid)
        assertTrue(result.isFailure)
    }

    @Test
    fun `high priority ticket requires photo`() = runBlocking {
        val noPhoto = TicketEntity(
            title = "Дымит блок питания",
            description = "Запах гари в кабинете",
            cabinet = "302",
            priority = TicketPriority.HIGH.name,
            photoPath = null
        )
        val failResult = repository.submitTicket(noPhoto)
        assertTrue(failResult.isFailure)

        val withPhoto = noPhoto.copy(photoPath = "/fake/path/photo.jpg")
        val okResult = repository.submitTicket(withPhoto)
        assertTrue(okResult.isSuccess)
        assertEquals(TicketStatus.NEW.name, dao.getById(withPhoto.id)?.status)
    }

    @Test
    fun `only draft can be edited or deleted`() = runBlocking {
        val ticket = TicketEntity(
            title = "Не печатает принтер",
            description = "Зажевало бумагу",
            cabinet = "105"
        )
        repository.submitTicket(ticket)

        val editResult = repository.saveDraft(ticket.copy(title = "Новое имя"))
        val deleteResult = repository.deleteDraft(ticket.id)

        assertTrue(editResult.isFailure)
        assertTrue(deleteResult.isFailure)
    }

    @Test
    fun `status advances strictly forward`() = runBlocking {
        val ticket = TicketEntity(
            title = "Нет сети",
            description = "Порт не горит",
            cabinet = "210"
        )
        repository.submitTicket(ticket)

        assertEquals(TicketStatus.IN_PROGRESS, repository.advanceStatus(ticket.id).getOrNull())
        assertEquals(TicketStatus.DONE, repository.advanceStatus(ticket.id).getOrNull())
        assertTrue(repository.advanceStatus(ticket.id).isFailure)
    }

    @Test
    fun `search and filters work accurately`() {
        val list = listOf(
            TicketEntity(title = "Монитор", cabinet = "301", category = TicketCategory.COMPUTER.name, priority = TicketPriority.HIGH.name, status = TicketStatus.NEW.name),
            TicketEntity(title = "Роутер", cabinet = "102", category = TicketCategory.NETWORK.name, priority = TicketPriority.NORMAL.name, status = TicketStatus.DONE.name)
        )

        val byCabinet = repository.filterTickets(list, query = "301", categoryFilter = "ALL", priorityFilter = "ALL", statusFilter = "ALL")
        assertEquals(1, byCabinet.size)
        assertEquals("Монитор", byCabinet.first().title)

        val byFilter = repository.filterTickets(list, query = "", categoryFilter = TicketCategory.NETWORK.name, priorityFilter = "ALL", statusFilter = "DONE")
        assertEquals(1, byFilter.size)
        assertEquals("Роутер", byFilter.first().title)
    }
}