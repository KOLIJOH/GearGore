package com.example.geargore.extra17

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Section17TopActions(
    isDark: Boolean,
    onToggleDark: () -> Unit,
    onExportUri: (Uri) -> Unit
) {
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportUri(uri)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { exportLauncher.launch("GearGore_${System.currentTimeMillis() % 100000}.xlsx") }) {
            MinimalExportIcon()
        }
        IconButton(onClick = onToggleDark) {
            MinimalThemeIcon(isDark = isDark)
        }
    }
}

@Composable
private fun MinimalThemeIcon(isDark: Boolean) {
    val tint = LocalContentColor.current
    Canvas(modifier = Modifier.size(20.dp)) {
        val sw = 1.8.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        if (isDark) {
            val r = size.minDimension * 0.22f
            drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = Stroke(width = sw))
            val innerRay = size.minDimension * 0.34f
            val outerRay = size.minDimension * 0.44f
            for (i in 0 until 8) {
                val angle = (i * PI / 4.0).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(cx + innerRay * cos(angle), cy + innerRay * sin(angle)),
                    end = Offset(cx + outerRay * cos(angle), cy + outerRay * sin(angle)),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
            }
        } else {
            val path = Path().apply {
                moveTo(cx + size.width * 0.06f, cy - size.height * 0.36f)
                cubicTo(
                    cx - size.width * 0.24f, cy - size.height * 0.34f,
                    cx - size.width * 0.38f, cy - size.height * 0.08f,
                    cx - size.width * 0.34f, cy + size.height * 0.16f
                )
                cubicTo(
                    cx - size.width * 0.28f, cy + size.height * 0.38f,
                    cx - size.width * 0.02f, cy + size.height * 0.44f,
                    cx + size.width * 0.22f, cy + size.height * 0.32f
                )
                cubicTo(
                    cx + size.width * 0.02f, cy + size.height * 0.30f,
                    cx - size.width * 0.12f, cy + size.height * 0.12f,
                    cx - size.width * 0.08f, cy - size.height * 0.10f
                )
                cubicTo(
                    cx - size.width * 0.06f, cy - size.height * 0.22f,
                    cx, cy - size.height * 0.30f,
                    cx + size.width * 0.06f, cy - size.height * 0.36f
                )
                close()
            }
            drawPath(path = path, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun MinimalExportIcon() {
    val tint = LocalContentColor.current
    Canvas(modifier = Modifier.size(20.dp)) {
        val sw = 1.8.dp.toPx()
        val cx = size.width / 2f
        val topY = size.height * 0.16f
        val tipY = size.height * 0.62f
        val wing = size.width * 0.16f

        drawLine(
            color = tint,
            start = Offset(cx, topY),
            end = Offset(cx, tipY),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(cx - wing, tipY - wing),
            end = Offset(cx, tipY),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(cx + wing, tipY - wing),
            end = Offset(cx, tipY),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )

        val trayTop = size.height * 0.56f
        val trayBottom = size.height * 0.84f
        val leftX = size.width * 0.18f
        val rightX = size.width * 0.82f
        val trayPath = Path().apply {
            moveTo(leftX, trayTop)
            lineTo(leftX, trayBottom)
            lineTo(rightX, trayBottom)
            lineTo(rightX, trayTop)
        }
        drawPath(
            path = trayPath,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}