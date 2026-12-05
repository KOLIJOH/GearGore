package com.example.geargore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.geargore.data.TicketCategory
import com.example.geargore.data.TicketEntity
import com.example.geargore.data.TicketPriority
import com.example.geargore.data.TicketStatus
import com.example.geargore.extra17.Section17TopActions
import com.example.geargore.viewmodel.TicketViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GearGoreLogo(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .size(38.dp)
            .rotate(8f),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primary
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "GG",
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                fontSize = 17.sp,
                letterSpacing = (-1).sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketListScreen(
    viewModel: TicketViewModel,
    isDark: Boolean,
    onToggleDark: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onCreateNew: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GearGoreLogo()
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "GearGore",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Журнал заявок",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (state.searchQuery.isNotEmpty() ||
                        state.categoryFilter != "ALL" ||
                        state.priorityFilter != "ALL" ||
                        state.statusFilter != "ALL"
                    ) {
                        TextButton(onClick = { viewModel.resetFilters() }) {
                            Text("Сброс")
                        }
                    }
                    Section17TopActions(
                        isDark = isDark,
                        onToggleDark = onToggleDark,
                        onExportUri = { uri -> viewModel.exportToExcel(uri) }
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateNew) {
                Icon(Icons.Default.Add, contentDescription = "Создать заявку")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Поиск по названию или кабинету...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Очистить")
                        }
                    }
                },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.statusFilter == "ALL",
                    onClick = { viewModel.updateFilters(state.categoryFilter, state.priorityFilter, "ALL") },
                    label = { Text("Все статусы") }
                )
                TicketStatus.entries.forEach { st ->
                    FilterChip(
                        selected = state.statusFilter == st.name,
                        onClick = { viewModel.updateFilters(state.categoryFilter, state.priorityFilter, st.name) },
                        label = { Text(st.label) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.priorityFilter == TicketPriority.HIGH.name,
                    onClick = {
                        val nextPrio = if (state.priorityFilter == TicketPriority.HIGH.name) "ALL" else TicketPriority.HIGH.name
                        viewModel.updateFilters(state.categoryFilter, nextPrio, state.statusFilter)
                    },
                    label = { Text("Высокий приоритет") }
                )
                TicketCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = state.categoryFilter == cat.name,
                        onClick = {
                            val nextCat = if (state.categoryFilter == cat.name) "ALL" else cat.name
                            viewModel.updateFilters(nextCat, state.priorityFilter, state.statusFilter)
                        },
                        label = { Text(cat.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.errorMessage != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = state.errorMessage ?: "Ошибка загрузки",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                state.tickets.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Заявок пока нет",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Нажмите «+», чтобы создать новую заявку или черновик",
                                style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.tickets, key = { it.id }) { ticket ->
                            TicketCard(
                                ticket = ticket,
                                onClick = { onOpenDetail(ticket.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun TicketCard(
    ticket: TicketEntity,
    onClick: () -> Unit
) {
    val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(ticket.createdAt))
    val isHigh = ticket.priorityEnum() == TicketPriority.HIGH
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ticket.title.ifBlank { "(Без названия)" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .background(
                            color = when (ticket.statusEnum()) {
                                TicketStatus.DRAFT -> MaterialTheme.colorScheme.surfaceVariant
                                TicketStatus.NEW -> MaterialTheme.colorScheme.primaryContainer
                                TicketStatus.IN_PROGRESS -> MaterialTheme.colorScheme.tertiaryContainer
                                TicketStatus.DONE -> MaterialTheme.colorScheme.secondaryContainer
                            },
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = ticket.statusEnum().label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = onClick,
                    label = { Text("Каб. ${ticket.cabinet.ifBlank { "—" }}") }
                )
                AssistChip(
                    onClick = onClick,
                    label = { Text(ticket.categoryEnum().label) }
                )
                if (isHigh) {
                    AssistChip(
                        onClick = onClick,
                        label = {
                            Text(
                                text = "Высокий",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Создано: $dateStr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}