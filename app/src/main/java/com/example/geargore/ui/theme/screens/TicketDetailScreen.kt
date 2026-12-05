package com.example.geargore.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.geargore.data.TicketEntity
import com.example.geargore.viewmodel.TicketViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketDetailScreen(
    ticketId: String,
    viewModel: TicketViewModel,
    onBack: () -> Unit,
    onEditDraft: (String) -> Unit
) {
    var ticket by remember { mutableStateOf< TicketEntity? >(null) }
    var isLoading by remember { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isFullScreenPhoto by remember { mutableStateOf(false) }

    LaunchedEffect(ticketId) {
        isLoading = true
        ticket = viewModel.getTicketById(ticketId)
        isLoading = false
    }

    if (showDeleteDialog && ticket != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить черновик?") },
            text = { Text("Запись и прикреплённое фото будут удалены без возможности восстановления.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteDraft(ticket!!.id) {
                            onBack()
                        }
                    }
                ) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    val currentPhotoPath = ticket?.photoPath
    if (isFullScreenPhoto && !currentPhotoPath.isNullOrBlank()) {
        val fullFile = File(currentPhotoPath)
        if (fullFile.exists()) {
            Dialog(
                onDismissRequest = { isFullScreenPhoto = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                var zoomScale by remember { mutableFloatStateOf(1f) }
                var rotationAngle by remember { mutableFloatStateOf(0f) }
                var panOffset by remember { mutableStateOf(Offset.Zero) }
                var boxSize by remember { mutableStateOf(IntSize.Zero) }

                fun clampPan(offset: Offset, scale: Float, size: IntSize): Offset {
                    if (scale <= 1f || size.width <= 0 || size.height <= 0) return Offset.Zero
                    val maxX = (size.width * (scale - 1f)) / 2f
                    val maxY = (size.height * (scale - 1f)) / 2f
                    return Offset(
                        x = offset.x.coerceIn(-maxX, maxX),
                        y = offset.y.coerceIn(-maxY, maxY)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .onSizeChanged { boxSize = it }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (zoomScale > 1.05f || rotationAngle != 0f || panOffset != Offset.Zero) {
                                        zoomScale = 1f
                                        rotationAngle = 0f
                                        panOffset = Offset.Zero
                                    } else {
                                        zoomScale = 2.5f
                                    }
                                }
                            )
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.count { it.pressed }
                                        if (pressed >= 2) {
                                            val zoom = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            val rot = event.calculateRotation()
                                            val nextScale = (zoomScale * zoom).coerceIn(0.65f, 5f)
                                            zoomScale = nextScale
                                            rotationAngle += rot
                                            panOffset = if (nextScale <= 1f) {
                                                Offset.Zero
                                            } else {
                                                clampPan(panOffset + pan, nextScale, boxSize)
                                            }
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        } else if (pressed == 1 && zoomScale > 1.02f) {
                                            val pan = event.calculatePan()
                                            panOffset = clampPan(panOffset + pan, zoomScale, boxSize)
                                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                                        }
                                    } while (event.changes.any { it.pressed })

                                    if (zoomScale < 1f) {
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    } else {
                                        panOffset = clampPan(panOffset, zoomScale, boxSize)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = fullFile,
                            contentDescription = "Полноэкранное фото",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    rotationZ = rotationAngle
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                },
                            contentScale = ContentScale.Fit
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { isFullScreenPhoto = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Закрыть",
                                tint = Color.White
                            )
                        }
                        FilledTonalButton(
                            onClick = { viewModel.savePhotoToGallery(currentPhotoPath) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Скачать"
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Сохранить в галерею")
                        }
                    }
                }
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Карточка заявки") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            ticket == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Заявка не найдена", color = MaterialTheme.colorScheme.error)
                }
            }
            else -> {
                val item = ticket!!
                val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    .format(Date(item.createdAt))
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = item.title.ifBlank { "(Черновик без названия)" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DetailRow("Статус", item.statusEnum().label)
                            DetailRow("Кабинет", item.cabinet.ifBlank { "Не указан" })
                            DetailRow("Категория", item.categoryEnum().label)
                            DetailRow("Приоритет", item.priorityEnum().label)
                            DetailRow("Дата создания", dateStr)
                        }
                    }
                    Text(
                        text = "Описание неисправности",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = item.description.ifBlank { "Описание не заполнено" },
                        style = MaterialTheme.typography.bodyLarge
                    )
                    if (!item.photoPath.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Прикреплённое фото (нажмите для увеличения)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val photoFile = File(item.photoPath)
                        if (photoFile.exists() && photoFile.canRead()) {
                            AsyncImage(
                                model = photoFile,
                                contentDescription = "Фото поломки",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { isFullScreenPhoto = true },
                                contentScale = ContentScale.Crop
                            )
                            OutlinedButton(
                                onClick = { viewModel.savePhotoToGallery(item.photoPath) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Скачать фото в галерею")
                            }
                        } else {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Файл фотографии не найден или был удалён с устройства.",
                                    modifier = Modifier.padding(12.dp),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (item.canEditOrDelete()) {
                        Button(
                            onClick = { onEditDraft(item.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Редактировать и отправить черновик")
                        }
                        Button(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Удалить черновик")
                        }
                    } else {
                        val nextSt = item.nextStatus()
                        if (nextSt != null) {
                            Button(
                                onClick = {
                                    viewModel.advanceStatus(item.id)
                                    ticket = item.copy(status = nextSt.name)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Перевести в статус «${nextSt.label}»")
                            }
                        } else {
                            Text(
                                text = "Заявка полностью выполнена. Редактирование и удаление заблокированы.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}