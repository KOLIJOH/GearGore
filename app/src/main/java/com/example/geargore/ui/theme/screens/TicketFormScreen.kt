package com.example.geargore.ui.theme.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.geargore.data.TicketCategory
import com.example.geargore.data.TicketPriority
import com.example.geargore.data.TicketValidator
import com.example.geargore.viewmodel.TicketViewModel
import java.io.File
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class StrokeItem(
    val points: List< Offset >,
    val color: Color,
    val widthRatio: Float,
    val toolType: Int = 0
)

private data class LabelItem(
    val text: String,
    val color: Color,
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.5f
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TicketFormScreen(ticketId: String?, viewModel: TicketViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var cabinet by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(TicketCategory.COMPUTER) }
    var priority by remember { mutableStateOf(TicketPriority.NORMAL) }
    var photoPath by remember { mutableStateOf< String? >(null) }
    var isEditable by remember { mutableStateOf(true) }
    var showPhotoEditor by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf< Uri? >(null) }
    var pendingCameraFile by remember { mutableStateOf< File? >(null) }

    LaunchedEffect(ticketId) {
        if (ticketId != null) {
            viewModel.getTicketById(ticketId)?.let { existing ->
                title = TicketValidator.sanitizeInput(existing.title, TicketValidator.MAX_TITLE_LENGTH, false)
                description = TicketValidator.sanitizeInput(existing.description, TicketValidator.MAX_DESCRIPTION_LENGTH, true)
                cabinet = TicketValidator.sanitizeInput(existing.cabinet, TicketValidator.MAX_CABINET_LENGTH, false)
                category = existing.categoryEnum()
                priority = existing.priorityEnum()
                photoPath = existing.photoPath
                isEditable = existing.canEditOrDelete()
            }
        }
    }

    val mediaChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val camUri = pendingCameraUri
        val camFile = pendingCameraFile
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri = result.data?.data
            val targetUri = when {
                pickedUri != null -> pickedUri
                camFile != null && camFile.exists() && camFile.length() > 0L -> camUri
                else -> null
            }
            if (targetUri != null) {
                viewModel.importPhoto(targetUri) { path ->
                    if (path != null) photoPath = path
                    runCatching { camFile?.delete() }
                }
            } else {
                runCatching { camFile?.delete() }
            }
        } else {
            runCatching { camFile?.delete() }
        }
        pendingCameraUri = null
        pendingCameraFile = null
    }

    fun launchSystemPhotoChooser() {
        runCatching {
            val camDir = File(context.cacheDir, "camera_temp").apply { mkdirs() }
            val tempFile = File(camDir, "cam_${UUID.randomUUID()}.jpg")
            val camUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            pendingCameraFile = tempFile
            pendingCameraUri = camUri

            val galleryIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/jpeg", "image/png", "image/webp"))
            }
            val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, camUri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(galleryIntent, "Выберите фото или камеру").apply {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(cameraIntent))
            }
            mediaChooserLauncher.launch(chooser)
        }
    }

    if (showDeleteDialog && ticketId != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Удалить черновик?") },
            text = { Text("Черновик и фото будут удалены.") },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; viewModel.deleteDraft(ticketId) { onBack() } }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Отмена") } }
        )
    }
    val activePhoto = photoPath
    if (showPhotoEditor && !activePhoto.isNullOrBlank()) {
        TelegramStylePhotoEditor(
            photoPath = activePhoto,
            onDismiss = { showPhotoEditor = false },
            onSaveBitmap = { bmp ->
                viewModel.saveEditedBitmap(bmp) { newPath ->
                    if (newPath != null) photoPath = newPath
                    showPhotoEditor = false
                }
            }
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (ticketId == null) "Новая заявка" else "Редактирование черновика") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } }
            )
        }
    ) { pad ->
        if (!isEditable) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text("Редактировать можно только черновик.", color = MaterialTheme.colorScheme.error)
            }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { raw ->
                    title = TicketValidator.sanitizeInput(raw, TicketValidator.MAX_TITLE_LENGTH, allowNewLines = false)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Название *") },
                supportingText = {
                    Text(
                        text = "${title.length} / ${TicketValidator.MAX_TITLE_LENGTH}",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                singleLine = true
            )
            OutlinedTextField(
                value = cabinet,
                onValueChange = { raw ->
                    cabinet = TicketValidator.sanitizeInput(raw, TicketValidator.MAX_CABINET_LENGTH, allowNewLines = false)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Кабинет *") },
                supportingText = {
                    Text(
                        text = "${cabinet.length} / ${TicketValidator.MAX_CABINET_LENGTH}",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                singleLine = true
            )
            OutlinedTextField(
                value = description,
                onValueChange = { raw ->
                    description = TicketValidator.sanitizeInput(raw, TicketValidator.MAX_DESCRIPTION_LENGTH, allowNewLines = true)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Описание *") },
                supportingText = {
                    Text(
                        text = "${description.length} / ${TicketValidator.MAX_DESCRIPTION_LENGTH}",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                minLines = 3
            )
            Text("Категория *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TicketCategory.entries.forEach { item ->
                    FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item.label) })
                }
            }
            Text("Приоритет *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TicketPriority.entries.forEach { item ->
                    FilterChip(selected = priority == item, onClick = { priority = item }, label = { Text(item.label) })
                }
            }
            if (priority == TicketPriority.HIGH) {
                Text("Для высокого приоритета фото обязательно.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            val file = photoPath?.let { File(it) }
            if (file != null && file.exists()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        AsyncImage(file, null, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Fit)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showPhotoEditor = true }, Modifier.weight(1f)) {
                                Icon(Icons.Default.Edit, null); Spacer(Modifier.width(4.dp)); Text("Редактор")
                            }
                            OutlinedButton(onClick = { photoPath = null }, Modifier.weight(1f)) {
                                Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(4.dp)); Text("Убрать", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { launchSystemPhotoChooser() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Прикрепить фото")
                }
            }
            Button(
                onClick = { viewModel.submitTicket(ticketId, title, description, category, cabinet, priority, photoPath, onBack) },
                Modifier.fillMaxWidth()
            ) { Text("Создать заявку (в статус «Новая»)") }
            OutlinedButton(
                onClick = { viewModel.saveDraft(ticketId, title, description, category, cabinet, priority, photoPath, onBack) },
                Modifier.fillMaxWidth()
            ) { Text("Сохранить как черновик") }
            if (ticketId != null) {
                Button(
                    onClick = { showDeleteDialog = true },
                    Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Icon(Icons.Default.Delete, null); Spacer(Modifier.width(6.dp)); Text("Удалить черновик") }
            }
        }
    }
}
private fun loadOrientedImageDimensions(path: String): Pair< Int, Int > {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, opts)
    val rawW = opts.outWidth.coerceAtLeast(1)
    val rawH = opts.outHeight.coerceAtLeast(1)
    val orientation = runCatching {
        ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    return when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90,
        ExifInterface.ORIENTATION_ROTATE_270,
        ExifInterface.ORIENTATION_TRANSPOSE,
        ExifInterface.ORIENTATION_TRANSVERSE -> Pair(rawH, rawW)
        else -> Pair(rawW, rawH)
    }
}
private fun decodeOrientedBitmap(path: String): Bitmap? {
    val raw = BitmapFactory.decodeFile(path) ?: return null
    val orientation = runCatching {
        ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val exifAngle = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (exifAngle == 0f) return raw
    return Bitmap.createBitmap(
        raw, 0, 0, raw.width, raw.height,
        Matrix().apply { postRotate(exifAngle) }, true
    )
}
private fun calculateDisplayedImageRect(
    containerWidth: Float,
    containerHeight: Float,
    imgWidth: Int,
    imgHeight: Int,
    rotationDeg: Int
): Rect {
    if (containerWidth <= 0f || containerHeight <= 0f || imgWidth <= 0 || imgHeight <= 0) {
        return Rect(0f, 0f, containerWidth.coerceAtLeast(1f), containerHeight.coerceAtLeast(1f))
    }
    val isQuarterTurn = (rotationDeg % 180) != 0
    val effW = if (isQuarterTurn) imgHeight.toFloat() else imgWidth.toFloat()
    val effH = if (isQuarterTurn) imgWidth.toFloat() else imgHeight.toFloat()
    val scale = minOf(containerWidth / effW, containerHeight / effH)
    val drawnW = effW * scale
    val drawnH = effH * scale
    val left = (containerWidth - drawnW) / 2f
    val top = (containerHeight - drawnH) / 2f
    return Rect(left, top, left + drawnW, top + drawnH)
}
@Composable
private fun CropBadgeIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val pad = size.width * 0.18f
        val end = size.width * 0.82f
        val sw = 2.2.dp.toPx()
        drawLine(tint, Offset(pad, pad * 0.3f), Offset(pad, end), sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(pad, end), Offset(size.width * 0.95f, end), sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(pad * 0.3f, pad), Offset(end, pad), sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(end, pad), Offset(end, size.height * 0.95f), sw, cap = StrokeCap.Round)
    }
}
@Composable
private fun TuneSlidersIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val sw = 2.dp.toPx()
        val r = 2.8.dp.toPx()
        val ys = listOf(size.height * 0.25f, size.height * 0.5f, size.height * 0.75f)
        val knobs = listOf(size.width * 0.35f, size.width * 0.7f, size.width * 0.45f)
        ys.forEachIndexed { idx, y ->
            drawLine(tint, Offset(size.width * 0.12f, y), Offset(size.width * 0.88f, y), sw, cap = StrokeCap.Round)
            drawCircle(Color(0xFF1C1C1E), radius = r + 1f, center = Offset(knobs[idx], y))
            drawCircle(tint, radius = r, center = Offset(knobs[idx], y))
        }
    }
}
@Composable
private fun TelegramStylePhotoEditor(
    photoPath: String,
    onDismiss: () -> Unit,
    onSaveBitmap: (Bitmap) -> Unit
) {
    var activeMode by remember { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val imageDimensions = remember(photoPath) {
        loadOrientedImageDimensions(photoPath)
    }
    var imgScale by remember { mutableFloatStateOf(1f) }
    var imgOffset by remember { mutableStateOf(Offset.Zero) }
    var baseRotationDeg by remember { mutableIntStateOf(0) }
    var gestureRotationDeg by remember { mutableFloatStateOf(0f) }
    var cropL by remember { mutableFloatStateOf(0f) }
    var cropT by remember { mutableFloatStateOf(0f) }
    var cropR by remember { mutableFloatStateOf(1f) }
    var cropB by remember { mutableFloatStateOf(1f) }
    var activeCropHandle by remember { mutableIntStateOf(-1) }
    val strokes = remember { mutableStateListOf< StrokeItem >() }
    var currentStrokePoints by remember { mutableStateOf< List< Offset > >(emptyList()) }
    var brushColor by remember { mutableStateOf(Color(0xFFFF3B30)) }
    var brushWidthRatio by remember { mutableFloatStateOf(0.014f) }
    var brushToolType by remember { mutableIntStateOf(0) }
    var drawSubTab by remember { mutableIntStateOf(0) }
    val textItems = remember { mutableStateListOf< LabelItem >() }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }
    var enhanceValue by remember { mutableFloatStateOf(0f) }
    var exposureValue by remember { mutableFloatStateOf(0f) }
    var contrastValue by remember { mutableFloatStateOf(0f) }
    var selectedCurveChannel by remember { mutableIntStateOf(0) }
    var curveGamma by remember { mutableFloatStateOf(0f) }
    var blurMode by remember { mutableIntStateOf(0) }
    var focusCenterX by remember { mutableFloatStateOf(0.5f) }
    var focusCenterY by remember { mutableFloatStateOf(0.5f) }
    var focusRadius by remember { mutableFloatStateOf(0.28f) }
    val totalRotation = baseRotationDeg + gestureRotationDeg
    val imageRect = remember(canvasSize, imageDimensions, baseRotationDeg) {
        calculateDisplayedImageRect(
            canvasSize.width.toFloat(),
            canvasSize.height.toFloat(),
            imageDimensions.first,
            imageDimensions.second,
            baseRotationDeg
        )
    }
    val latestImageRect by rememberUpdatedState(imageRect)
    val latestActiveMode by rememberUpdatedState(activeMode)
    val latestBlurMode by rememberUpdatedState(blurMode)
    fun clampEditorOffset(rawOffset: Offset, scale: Float, rect: Rect): Offset {
        if (scale <= 1f || rect.width <= 0f || rect.height <= 0f) return Offset.Zero
        val maxX = (rect.width * (scale - 1f)) / 2f
        val maxY = (rect.height * (scale - 1f)) / 2f
        return Offset(
            x = rawOffset.x.coerceIn(-maxX, maxX),
            y = rawOffset.y.coerceIn(-maxY, maxY)
        )
    }
    val colorMatrix = remember(enhanceValue, exposureValue, contrastValue, selectedCurveChannel, curveGamma) {
        val c = 1f + contrastValue * 0.55f + enhanceValue * 0.25f
        val expOffset = exposureValue * 75f + enhanceValue * 12f + curveGamma * 60f
        val t = (1f - c) * 128f + expOffset
        val sat = 1f + enhanceValue * 0.45f
        val invSat = 1f - sat
        val rLum = 0.213f * invSat
        val gLum = 0.715f * invSat
        val bLum = 0.072f * invSat
        val rGain = if (selectedCurveChannel == 1) (1f + curveGamma * 0.8f).coerceIn(0.4f, 1.8f) else 1f
        val gGain = if (selectedCurveChannel == 2) (1f + curveGamma * 0.8f).coerceIn(0.4f, 1.8f) else 1f
        val bGain = if (selectedCurveChannel == 3) (1f + curveGamma * 0.8f).coerceIn(0.4f, 1.8f) else 1f
        androidx.compose.ui.graphics.ColorMatrix(
            floatArrayOf(
                (rLum + sat) * c * rGain, gLum * c * rGain, bLum * c * rGain, 0f, t,
                rLum * c * gGain, (gLum + sat) * c * gGain, bLum * c * gGain, 0f, t,
                rLum * c * bGain, gLum * c * bGain, (bLum + sat) * c * bGain, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
    if (showAddTextDialog) {
        AlertDialog(
            onDismissRequest = { showAddTextDialog = false },
            title = { Text("Текст на фото") },
            text = {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { raw ->
                        draftText = TicketValidator.sanitizeInput(raw, TicketValidator.MAX_PHOTO_LABEL_LENGTH, allowNewLines = false)
                    },
                    placeholder = { Text("Введите текст...") },
                    supportingText = {
                        Text(
                            text = "${draftText.length} / ${TicketValidator.MAX_PHOTO_LABEL_LENGTH}",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End
                        )
                    },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val clean = TicketValidator.sanitizeInput(draftText, TicketValidator.MAX_PHOTO_LABEL_LENGTH, false).trim()
                    if (clean.isNotBlank()) {
                        textItems.add(LabelItem(clean, brushColor, 0.5f, 0.5f))
                    }
                    draftText = ""
                    showAddTextDialog = false
                }) { Text("Добавить") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTextDialog = false }) { Text("Отмена") }
            }
        )
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeMode == 1) {
                    IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) {
                        Text("↶", color = if (strokes.isNotEmpty()) Color.White else Color.DarkGray, fontSize = 22.sp)
                    }
                    TextButton(onClick = { strokes.clear(); textItems.clear() }) {
                        Text("Очистить всё", color = Color.White, fontSize = 14.sp)
                    }
                } else {
                    TextButton(onClick = {
                        imgScale = 1f; imgOffset = Offset.Zero
                        baseRotationDeg = 0; gestureRotationDeg = 0f
                        cropL = 0f; cropT = 0f; cropR = 1f; cropB = 1f
                        strokes.clear(); textItems.clear()
                        enhanceValue = 0f; exposureValue = 0f; contrastValue = 0f; curveGamma = 0f
                        blurMode = 0
                    }) {
                        Text("Сброс", color = Color(0xFF8E8E93), fontSize = 13.sp)
                    }
                    IconButton(onClick = { baseRotationDeg = (baseRotationDeg + 90) % 360 }) {
                        Text("↻ 90°", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = imgScale
                            scaleY = imgScale
                            translationX = imgOffset.x
                            translationY = imgOffset.y
                            rotationZ = totalRotation
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = File(photoPath),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.colorMatrix(colorMatrix)
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                val rect = latestImageRect
                                val imgW = rect.width.coerceAtLeast(1f)
                                val imgH = rect.height.coerceAtLeast(1f)
                                val mode = latestActiveMode
                                val bMode = latestBlurMode
                                var isTwoFingerGesture = false
                                var singleFingerStarted = false
                                fun resolveCropHandle(pos: Offset): Int {
                                    val lx = rect.left + cropL * imgW
                                    val ty = rect.top + cropT * imgH
                                    val rx = rect.left + cropR * imgW
                                    val by = rect.top + cropB * imgH
                                    val cornerSlop = 80f
                                    val edgeSlop = 55f
                                    return when {
                                        hypot(pos.x - lx, pos.y - ty) < cornerSlop -> 0
                                        hypot(pos.x - rx, pos.y - ty) < cornerSlop -> 1
                                        hypot(pos.x - lx, pos.y - by) < cornerSlop -> 2
                                        hypot(pos.x - rx, pos.y - by) < cornerSlop -> 3
                                        abs(pos.x - lx) < edgeSlop && pos.y in (ty - edgeSlop)..(by + edgeSlop) -> 5
                                        abs(pos.x - rx) < edgeSlop && pos.y in (ty - edgeSlop)..(by + edgeSlop) -> 6
                                        abs(pos.y - ty) < edgeSlop && pos.x in (lx - edgeSlop)..(rx + edgeSlop) -> 7
                                        abs(pos.y - by) < edgeSlop && pos.x in (lx - edgeSlop)..(rx + edgeSlop) -> 8
                                        pos.x in lx..rx && pos.y in ty..by -> 4
                                        else -> -1
                                    }
                                }
                                fun startSingleFinger(pos: Offset) {
                                    singleFingerStarted = true
                                    when (mode) {
                                        1 -> {
                                            val nx = ((pos.x - rect.left) / imgW).coerceIn(0f, 1f)
                                            val ny = ((pos.y - rect.top) / imgH).coerceIn(0f, 1f)
                                            currentStrokePoints = listOf(Offset(nx, ny))
                                        }
                                        0 -> {
                                            activeCropHandle = resolveCropHandle(pos)
                                        }
                                        3 -> if (bMode != 0) {
                                            focusCenterX = ((pos.x - rect.left) / imgW).coerceIn(0.05f, 0.95f)
                                            focusCenterY = ((pos.y - rect.top) / imgH).coerceIn(0.05f, 0.95f)
                                        }
                                    }
                                }
                                do {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        if (!isTwoFingerGesture) {
                                            isTwoFingerGesture = true
                                            currentStrokePoints = emptyList()
                                            activeCropHandle = -1
                                        }
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val rotChange = event.calculateRotation()
                                        if (mode == 3 && bMode != 0) {
                                            focusRadius = (focusRadius * zoomChange).coerceIn(0.10f, 0.60f)
                                            focusCenterX = (focusCenterX + panChange.x / imgW).coerceIn(0.05f, 0.95f)
                                            focusCenterY = (focusCenterY + panChange.y / imgH).coerceIn(0.05f, 0.95f)
                                        } else {
                                            val nextScale = (imgScale * zoomChange).coerceIn(0.75f, 4.0f)
                                            imgScale = nextScale
                                            gestureRotationDeg = (gestureRotationDeg + rotChange).coerceIn(-180f, 180f)
                                            imgOffset = if (nextScale <= 1f) {
                                                Offset.Zero
                                            } else {
                                                clampEditorOffset(imgOffset + panChange, nextScale, rect)
                                            }
                                        }
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else if (pressedCount == 1 && !isTwoFingerGesture) {
                                        val change = event.changes.first { it.pressed }
                                        if (!singleFingerStarted) {
                                            startSingleFinger(firstDown.position)
                                        }
                                        val delta = change.position - change.previousPosition
                                        val dx = delta.x / imgW
                                        val dy = delta.y / imgH
                                        val minBox = 0.08f
                                        when (mode) {
                                            1 -> {
                                                val nx = ((change.position.x - rect.left) / imgW).coerceIn(0f, 1f)
                                                val ny = ((change.position.y - rect.top) / imgH).coerceIn(0f, 1f)
                                                currentStrokePoints = currentStrokePoints + Offset(nx, ny)
                                            }
                                            0 -> {
                                                when (activeCropHandle) {
                                                    0 -> { cropL = (cropL + dx).coerceIn(0f, cropR - minBox); cropT = (cropT + dy).coerceIn(0f, cropB - minBox) }
                                                    1 -> { cropR = (cropR + dx).coerceIn(cropL + minBox, 1f); cropT = (cropT + dy).coerceIn(0f, cropB - minBox) }
                                                    2 -> { cropL = (cropL + dx).coerceIn(0f, cropR - minBox); cropB = (cropB + dy).coerceIn(cropT + minBox, 1f) }
                                                    3 -> { cropR = (cropR + dx).coerceIn(cropL + minBox, 1f); cropB = (cropB + dy).coerceIn(cropT + minBox, 1f) }
                                                    4 -> {
                                                        val bw = cropR - cropL
                                                        val bh = cropB - cropT
                                                        val nl = (cropL + dx).coerceIn(0f, (1f - bw).coerceAtLeast(0f))
                                                        val nt = (cropT + dy).coerceIn(0f, (1f - bh).coerceAtLeast(0f))
                                                        cropL = nl
                                                        cropR = nl + bw
                                                        cropT = nt
                                                        cropB = nt + bh
                                                    }
                                                    5 -> cropL = (cropL + dx).coerceIn(0f, cropR - minBox)
                                                    6 -> cropR = (cropR + dx).coerceIn(cropL + minBox, 1f)
                                                    7 -> cropT = (cropT + dy).coerceIn(0f, cropB - minBox)
                                                    8 -> cropB = (cropB + dy).coerceIn(cropT + minBox, 1f)
                                                    else -> if (imgScale > 1.02f) {
                                                        imgOffset = clampEditorOffset(imgOffset + delta, imgScale, rect)
                                                    }
                                                }
                                            }
                                            3 -> if (bMode != 0) {
                                                focusCenterX = (focusCenterX + dx).coerceIn(0.05f, 0.95f)
                                                focusCenterY = (focusCenterY + dy).coerceIn(0.05f, 0.95f)
                                            }
                                            else -> if (imgScale > 1.02f) {
                                                imgOffset = clampEditorOffset(imgOffset + delta, imgScale, rect)
                                            }
                                        }
                                        if (change.positionChanged()) change.consume()
                                    }
                                } while (event.changes.any { it.pressed })
                                if (imgScale < 1f) {
                                    imgScale = 1f
                                    imgOffset = Offset.Zero
                                } else {
                                    imgOffset = clampEditorOffset(imgOffset, imgScale, rect)
                                }
                                if (!isTwoFingerGesture && mode == 1 && currentStrokePoints.size > 1) {
                                    strokes.add(StrokeItem(currentStrokePoints, brushColor, brushWidthRatio, brushToolType))
                                }
                                currentStrokePoints = emptyList()
                                activeCropHandle = -1
                            }
                        }
                ) {
                    val imgW = imageRect.width
                    val imgH = imageRect.height
                    val minDim = minOf(imgW, imgH).coerceAtLeast(1f)
                    val allStrokes = if (currentStrokePoints.size > 1) {
                        strokes + StrokeItem(currentStrokePoints, brushColor, brushWidthRatio, brushToolType)
                    } else strokes
                    allStrokes.forEach { st ->
                        val p = Path()
                        st.points.forEachIndexed { idx, pt ->
                            val px = imageRect.left + pt.x * imgW
                            val py = imageRect.top + pt.y * imgH
                            if (idx == 0) p.moveTo(px, py) else p.lineTo(px, py)
                        }
                        val strokeAlpha = if (st.toolType == 2) 0.45f else 1f
                        val widthMult = if (st.toolType == 2) 2.2f else 1f
                        val strokeW = (st.widthRatio * minDim * widthMult).coerceAtLeast(5f)
                        drawPath(
                            path = p,
                            color = st.color.copy(alpha = strokeAlpha),
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        if (st.toolType == 1 && st.points.size >= 2) {
                            val last = st.points.last()
                            val prev = st.points[st.points.size - 2]
                            val ex = imageRect.left + last.x * imgW
                            val ey = imageRect.top + last.y * imgH
                            val sx = imageRect.left + prev.x * imgW
                            val sy = imageRect.top + prev.y * imgH
                            val angle = atan2(ey - sy, ex - sx)
                            val headLen = strokeW * 3.2f
                            val a1 = angle - (PI / 6.0).toFloat()
                            val a2 = angle + (PI / 6.0).toFloat()
                            drawLine(st.color, Offset(ex, ey), Offset(ex - headLen * cos(a1), ey - headLen * sin(a1)), strokeW, cap = StrokeCap.Round)
                            drawLine(st.color, Offset(ex, ey), Offset(ex - headLen * cos(a2), ey - headLen * sin(a2)), strokeW, cap = StrokeCap.Round)
                        }
                    }
                    val isCropped = cropL > 0.005f || cropT > 0.005f || cropR < 0.995f || cropB < 0.995f
                    if ((activeMode == 0 && isCropped) || isCropped) {
                        val lx = imageRect.left + cropL * imgW
                        val ty = imageRect.top + cropT * imgH
                        val rx = imageRect.left + cropR * imgW
                        val by = imageRect.top + cropB * imgH
                        val bw = rx - lx
                        val bh = by - ty
                        val dimAlpha = if (activeMode == 0) 0.25f else 0.70f
                        drawRect(Color.Black.copy(alpha = dimAlpha), Offset.Zero, Size(size.width, ty.coerceAtLeast(0f)))
                        drawRect(Color.Black.copy(alpha = dimAlpha), Offset(0f, by), Size(size.width, (size.height - by).coerceAtLeast(0f)))
                        drawRect(Color.Black.copy(alpha = dimAlpha), Offset(0f, ty), Size(lx.coerceAtLeast(0f), bh.coerceAtLeast(0f)))
                        drawRect(Color.Black.copy(alpha = dimAlpha), Offset(rx, ty), Size((size.width - rx).coerceAtLeast(0f), bh.coerceAtLeast(0f)))
                        if (activeMode == 0) {
                            drawRect(Color.White.copy(alpha = 0.55f), Offset(lx, ty), Size(bw, bh), style = Stroke(1.2f))
                            for (i in 1..2) {
                                drawLine(Color.White.copy(alpha = 0.22f), Offset(lx + bw * i / 3f, ty), Offset(lx + bw * i / 3f, by), 1f)
                                drawLine(Color.White.copy(alpha = 0.22f), Offset(lx, ty + bh * i / 3f), Offset(rx, ty + bh * i / 3f), 1f)
                            }
                            val arm = minOf(26f, bw * 0.22f, bh * 0.22f)
                            val sw = 4f
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, ty), Offset(lx + arm, ty), sw)
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, ty), Offset(lx, ty + arm), sw)
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, ty), Offset(rx - arm, ty), sw)
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, ty), Offset(rx, ty + arm), sw)
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, by), Offset(lx + arm, by), sw)
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, by), Offset(lx, by - arm), sw)
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, by), Offset(rx - arm, by), sw)
                            drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, by), Offset(rx, by - arm), sw)
                        }
                    } else if (activeMode == 0) {
                        val lx = imageRect.left
                        val ty = imageRect.top
                        val rx = imageRect.right
                        val by = imageRect.bottom
                        val arm = 26f
                        val sw = 4f
                        drawRect(Color.White.copy(alpha = 0.45f), Offset(lx, ty), Size(imgW, imgH), style = Stroke(1.2f))
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, ty), Offset(lx + arm, ty), sw)
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, ty), Offset(lx, ty + arm), sw)
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, ty), Offset(rx - arm, ty), sw)
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, ty), Offset(rx, ty + arm), sw)
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, by), Offset(lx + arm, by), sw)
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(lx, by), Offset(lx, by - arm), sw)
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, by), Offset(rx - arm, by), sw)
                        drawLine(Color.White.copy(alpha = 0.85f), Offset(rx, by), Offset(rx, by - arm), sw)
                    }
                    if (blurMode == 1) {
                        val cx = imageRect.left + focusCenterX * imgW
                        val cy = imageRect.top + focusCenterY * imgH
                        val rad = focusRadius * minDim
                        val dash = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                        drawCircle(Color.White.copy(alpha = 0.9f), rad, Offset(cx, cy), style = Stroke(2.5f, pathEffect = dash))
                    } else if (blurMode == 2) {
                        val cy = imageRect.top + focusCenterY * imgH
                        val band = focusRadius * imgH * 0.6f
                        val dash = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                        drawLine(Color.White.copy(alpha = 0.9f), Offset(imageRect.left, cy - band), Offset(imageRect.right, cy - band), 2.5f, pathEffect = dash)
                        drawLine(Color.White.copy(alpha = 0.9f), Offset(imageRect.left, cy + band), Offset(imageRect.right, cy + band), 2.5f, pathEffect = dash)
                    }
                }
                if (activeMode == 1) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 4.dp)
                            .width(24.dp)
                            .height(180.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val delta = -dragAmount.y / 180.dp.toPx()
                                    brushWidthRatio = (brushWidthRatio + delta * 0.03f).coerceIn(0.005f, 0.04f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.35f), CircleShape))
                        val progress = ((brushWidthRatio - 0.005f) / 0.035f).coerceIn(0f, 1f)
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = (-progress * 156).dp)
                                .size(18.dp)
                                .background(Color.White, CircleShape)
                        )
                    }
                }
                textItems.forEachIndexed { index, item ->
                    if (imageRect.width > 0f && imageRect.height > 0f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset {
                                    IntOffset(
                                        (imageRect.left + item.xRatio * imageRect.width).roundToInt() - 60,
                                        (imageRect.top + item.yRatio * imageRect.height).roundToInt() - 30
                                    )
                                }
                                .pointerInput(index, imageRect) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val nx = (item.xRatio + dragAmount.x / imageRect.width).coerceIn(0.05f, 0.95f)
                                        val ny = (item.yRatio + dragAmount.y / imageRect.height).coerceIn(0.05f, 0.95f)
                                        textItems[index] = item.copy(xRatio = nx, yRatio = ny)
                                    }
                                }
                                .pointerInput(index) {
                                    detectTapGestures(onDoubleTap = { textItems.removeAt(index) })
                                }
                                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(item.text, color = item.color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (activeMode) {
                    1 -> {
                        val palette = listOf(Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF3390EC), Color.White, Color.Black)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1C1C1E), RoundedCornerShape(24.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                palette.forEach { c ->
                                    Box(
                                        Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(if (brushColor == c) 2.5.dp else 1.dp, Color.White, CircleShape)
                                            .clickable { brushColor = c }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(0 to "✎", 1 to "↗", 2 to "🖍").forEach { (toolId, icon) ->
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (brushToolType == toolId) Color(0xFF3390EC) else Color(0xFF2C2C2E))
                                            .clickable { brushToolType = toolId },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(icon, color = Color.White, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { activeMode = 0 }) {
                                Icon(Icons.Default.Close, contentDescription = "Назад", tint = Color.White)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                Text(
                                    "РИСУНОК",
                                    color = if (drawSubTab == 0) Color(0xFF3390EC) else Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.clickable { drawSubTab = 0 }
                                )
                                Text(
                                    "ТЕКСТ",
                                    color = if (drawSubTab == 1) Color(0xFF3390EC) else Color.Gray,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.clickable {
                                        drawSubTab = 1
                                        showAddTextDialog = true
                                    }
                                )
                            }
                            IconButton(onClick = { activeMode = 0 }) {
                                Icon(Icons.Default.Check, contentDescription = "Применить", tint = Color.White)
                            }
                        }
                    }
                    2 -> {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelegramTickSlider("Улучшение", enhanceValue, 0f..1f) { enhanceValue = it }
                            TelegramTickSlider("Экспозиция", exposureValue, -1f..1f) { exposureValue = it }
                            TelegramTickSlider("Контраст", contrastValue, -1f..1f) { contrastValue = it }
                        }
                        BottomConfirmBar(
                            activeSubMode = 2,
                            onSelectSubMode = { activeMode = it },
                            onCancel = {
                                enhanceValue = 0f; exposureValue = 0f; contrastValue = 0f
                                activeMode = 0
                            },
                            onDone = { activeMode = 0 }
                        )
                    }
                    3 -> {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(0 to "Откл.", 1 to "Радиальное", 2 to "Линейное").forEach { (m, label) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { blurMode = m }.padding(6.dp)
                                ) {
                                    Text(
                                        when (m) { 0 -> "≡"; 1 -> "◎"; else -> "⊟" },
                                        color = if (blurMode == m) Color(0xFF3390EC) else Color.White,
                                        fontSize = 20.sp
                                    )
                                    Text(
                                        label,
                                        color = if (blurMode == m) Color(0xFF3390EC) else Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        BottomConfirmBar(
                            activeSubMode = 3,
                            onSelectSubMode = { activeMode = it },
                            onCancel = { blurMode = 0; activeMode = 0 },
                            onDone = { activeMode = 0 }
                        )
                    }
                    4 -> {
                        TelegramTickSlider("Уровень", curveGamma, -0.5f..0.5f) { curveGamma = it }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                Triple(0, "Все", Color.White),
                                Triple(1, "Красный", Color(0xFFFF3B30)),
                                Triple(2, "Зелёный", Color(0xFF34C759)),
                                Triple(3, "Синий", Color(0xFF3390EC))
                            ).forEach { (id, label, ringColor) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { selectedCurveChannel = id }.padding(4.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(22.dp)
                                            .border(2.dp, ringColor, CircleShape)
                                            .background(if (selectedCurveChannel == id) ringColor.copy(alpha = 0.35f) else Color.Transparent, CircleShape)
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(label, color = if (selectedCurveChannel == id) ringColor else Color.Gray, fontSize = 11.sp)
                                }
                            }
                        }
                        BottomConfirmBar(
                            activeSubMode = 4,
                            onSelectSubMode = { activeMode = it },
                            onCancel = { curveGamma = 0f; selectedCurveChannel = 0; activeMode = 0 },
                            onDone = { activeMode = 0 }
                        )
                    }
                    else -> {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Отмена", tint = Color.White)
                            }
                            Row(
                                Modifier
                                    .background(Color(0xFF1C1C1E), RoundedCornerShape(28.dp))
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CropBadgeIcon(
                                    tint = Color(0xFF3390EC),
                                    modifier = Modifier.clickable { activeMode = 0 }
                                )
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Рисунок",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp).clickable { activeMode = 1 }
                                )
                                TuneSlidersIcon(
                                    tint = Color.White,
                                    modifier = Modifier.clickable { activeMode = 2 }
                                )
                                Text(
                                    "💧",
                                    fontSize = 18.sp,
                                    modifier = Modifier.clickable {
                                        if (blurMode == 0) blurMode = 1
                                        activeMode = 3
                                    }
                                )
                                Text(
                                    "∿",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { activeMode = 4 }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF3390EC))
                                    .clickable {
                                        val isCropped = cropL > 0.005f || cropT > 0.005f || cropR < 0.995f || cropB < 0.995f
                                        val bmp = renderEditedPhotoBitmap(
                                            photoPath, totalRotation, isCropped, cropL, cropT, cropR, cropB,
                                            imgScale, imgOffset,
                                            colorMatrix.values, strokes.toList(), textItems.toList(),
                                            blurMode, focusCenterX, focusCenterY, focusRadius
                                        )
                                        if (bmp != null) onSaveBitmap(bmp) else onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Check, contentDescription = "Готово", tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun TelegramTickSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange< Float >,
    onValueChange: (Float) -> Unit
) {
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.LightGray, fontSize = 12.sp)
            Text("${(value * 100).roundToInt()}", color = Color(0xFF3390EC), fontSize = 12.sp)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(range) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(range.start + f * (range.endInclusive - range.start))
                    }
                }
        ) {
            val w = size.width
            val cy = size.height / 2f
            val ticks = 25
            for (i in 0..ticks) {
                val tx = w * i / ticks.toFloat()
                val active = (i / ticks.toFloat()) <= fraction
                drawCircle(
                    color = if (active) Color(0xFF3390EC) else Color.DarkGray,
                    radius = if (i % 6 == 0) 3.5f else 2f,
                    center = Offset(tx, cy)
                )
            }
            drawCircle(Color.White, radius = 9f, center = Offset(w * fraction, cy))
        }
    }
}
@Composable
private fun BottomConfirmBar(
    activeSubMode: Int,
    onSelectSubMode: (Int) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onCancel) {
            Text("ОТМЕНА", color = Color(0xFF3390EC), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(
                "☰",
                color = if (activeSubMode == 2) Color(0xFF3390EC) else Color.Gray,
                fontSize = 18.sp,
                modifier = Modifier.clickable { onSelectSubMode(2) }
            )
            Text(
                "💧",
                fontSize = 16.sp,
                modifier = Modifier.clickable { onSelectSubMode(3) }
            )
            Text(
                "∿",
                color = if (activeSubMode == 4) Color(0xFF3390EC) else Color.Gray,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onSelectSubMode(4) }
            )
        }
        TextButton(onClick = onDone) {
            Text("ГОТОВО", color = Color(0xFF3390EC), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
private fun renderEditedPhotoBitmap(
    sourcePath: String,
    rotationDeg: Float,
    useCrop: Boolean,
    cropL: Float,
    cropT: Float,
    cropR: Float,
    cropB: Float,
    imgScale: Float,
    imgOffset: Offset,
    colorMatrixValues: FloatArray,
    strokes: List< StrokeItem >,
    texts: List< LabelItem >,
    blurMode: Int,
    focusCenterX: Float,
    focusCenterY: Float,
    focusRadius: Float
): Bitmap? {
    val raw = decodeOrientedBitmap(sourcePath) ?: return null
    val rotated = if (rotationDeg != 0f) {
        Bitmap.createBitmap(
            raw, 0, 0, raw.width, raw.height,
            Matrix().apply { postRotate(rotationDeg) }, true
        )
    } else raw
    val fullW = rotated.width
    val fullH = rotated.height
    val transformed = Bitmap.createBitmap(fullW, fullH, Bitmap.Config.ARGB_8888)
    val tCanvas = android.graphics.Canvas(transformed)
    val m = Matrix().apply {
        postScale(imgScale, imgScale, fullW / 2f, fullH / 2f)
        postTranslate(imgOffset.x, imgOffset.y)
    }
    tCanvas.drawBitmap(rotated, m, Paint(Paint.ANTI_ALIAS_FLAG))
    val cropX = if (useCrop) (cropL.coerceIn(0f, 0.95f) * fullW).toInt() else 0
    val cropY = if (useCrop) (cropT.coerceIn(0f, 0.95f) * fullH).toInt() else 0
    val finalW = if (useCrop) {
        ((cropR - cropL).coerceIn(0.05f, 1f) * fullW).toInt().coerceAtMost(fullW - cropX).coerceAtLeast(10)
    } else fullW.coerceAtLeast(10)
    val finalH = if (useCrop) {
        ((cropB - cropT).coerceIn(0.05f, 1f) * fullH).toInt().coerceAtMost(fullH - cropY).coerceAtLeast(10)
    } else fullH.coerceAtLeast(10)
    val cropped = if (useCrop) {
        Bitmap.createBitmap(transformed, cropX, cropY, finalW, finalH)
    } else transformed
    val out = Bitmap.createBitmap(finalW, finalH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    canvas.drawBitmap(cropped, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(colorMatrixValues))
    })
    if (blurMode != 0) {
        val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(145, 0, 0, 0)
            maskFilter = BlurMaskFilter(45f, BlurMaskFilter.Blur.NORMAL)
        }
        val path = android.graphics.Path().apply {
            fillType = android.graphics.Path.FillType.EVEN_ODD
            addRect(0f, 0f, finalW.toFloat(), finalH.toFloat(), android.graphics.Path.Direction.CW)
            val fx = focusCenterX * fullW - cropX
            val fy = focusCenterY * fullH - cropY
            if (blurMode == 1) {
                addCircle(fx, fy, focusRadius * minOf(fullW, fullH), android.graphics.Path.Direction.CCW)
            } else {
                val band = focusRadius * fullH * 0.6f
                addRect(0f, fy - band, finalW.toFloat(), fy + band, android.graphics.Path.Direction.CCW)
            }
        }
        canvas.drawPath(path, dimPaint)
    }
    val minFullDim = minOf(fullW, fullH)
    strokes.forEach { st ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = st.color.toArgb()
            alpha = if (st.toolType == 2) 115 else 255
            val widthMult = if (st.toolType == 2) 2.2f else 1f
            strokeWidth = (minFullDim * st.widthRatio * widthMult).coerceAtLeast(5f)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val ap = android.graphics.Path()
        st.points.forEachIndexed { idx, pt ->
            val px = pt.x * fullW - cropX
            val py = pt.y * fullH - cropY
            if (idx == 0) ap.moveTo(px, py) else ap.lineTo(px, py)
        }
        canvas.drawPath(ap, p)
    }
    texts.forEach { item ->
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.color.toArgb()
            textSize = (minFullDim * 0.06f).coerceAtLeast(28f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(6f, 2f, 2f, android.graphics.Color.BLACK)
        }
        val tx = item.xRatio * fullW - cropX
        val ty = item.yRatio * fullH - cropY
        canvas.drawText(item.text, tx, ty, tp)
    }
    return out
}