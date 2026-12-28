package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberEmerald
import com.example.ui.theme.CyberTextPrimary
import com.example.ui.theme.CyberVoid

@Composable
fun CyberGridBackground(
    modifier: Modifier = Modifier,
    accentGlow: Color = CyberCyan,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CyberVoid)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Ambient top-right glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentGlow.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                    radius = size.maxDimension * 0.5f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.08f),
                radius = size.maxDimension * 0.5f
            )
            // Ambient bottom-left emerald glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(CyberEmerald.copy(alpha = 0.05f), Color.Transparent),
                    center = Offset(size.width * 0.1f, size.height * 0.82f),
                    radius = size.maxDimension * 0.45f
                ),
                center = Offset(size.width * 0.1f, size.height * 0.82f),
                radius = size.maxDimension * 0.45f
            )
            // Subtle precision dot grid
            val step = 34.dp.toPx()
            val dotColor = Color(0xFF1F3352).copy(alpha = 0.42f)
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = 1.dp.toPx(),
                        center = Offset(x, y)
                    )
                    x += step
                }
                y += step
            }
        }
        content()
    }
}

@Composable
fun CyberGlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color = CyberCyan,
    containerColor: Color = CyberCard.copy(alpha = 0.88f),
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderColor = if (highlighted) accentColor.copy(alpha = 0.55f) else CyberBorder
    val shape = RoundedCornerShape(cornerRadius)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = if (highlighted) 4.dp else 1.dp
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = if (highlighted) 4.dp else 1.dp
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun CyberStatusPill(
    label: String,
    accent: Color = CyberEmerald,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun CyberShieldGauge(
    score: Int,
    sizeDp: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100) / 100f),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "shield_score"
    )
    val gaugeColor = when {
        score >= 80 -> CyberEmerald
        score >= 55 -> CyberCyan
        else -> MaterialTheme.colorScheme.tertiary
    }

    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 9.dp.toPx()
            val inset = strokeWidth / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Track ring
            drawArc(
                color = Color(0xFF1A2942),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            // Soft outer glow arc
            drawArc(
                color = gaugeColor.copy(alpha = 0.22f),
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth + 6.dp.toPx(), cap = StrokeCap.Round)
            )
            // Main sweep arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(CyberCyan, CyberEmerald, CyberCyan)
                ),
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score%",
                style = MaterialTheme.typography.headlineMedium,
                color = CyberTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "SCHUTZ",
                style = MaterialTheme.typography.labelSmall,
                color = gaugeColor
            )
        }
    }
}

@Composable
fun SafetyFingerprintMatrix(
    fingerprint: String,
    accent: Color = CyberEmerald,
    modifier: Modifier = Modifier
) {
    val seedBytes = fingerprint.toByteArray()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF060C15))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(152.dp)) {
            val cols = 9
            val cell = size.width / cols
            val gap = 2.dp.toPx()
            for (row in 0 until cols) {
                for (col in 0 until (cols + 1) / 2) {
                    val idx = (row * 5 + col * 7) % seedBytes.size.coerceAtLeast(1)
                    val value = if (seedBytes.isNotEmpty()) seedBytes[idx].toInt() and 0xFF else 0
                    val filled = ((value + row * 13 + col * 19) % 3) != 0
                    if (filled) {
                        val color = if (value % 4 == 0) CyberCyan else accent
                        val alpha = if (value % 2 == 0) 0.95f else 0.55f
                        drawRect(
                            color = color.copy(alpha = alpha),
                            topLeft = Offset(col * cell + gap, row * cell + gap),
                            size = Size(cell - gap * 2, cell - gap * 2)
                        )
                        val mirrorCol = cols - 1 - col
                        if (mirrorCol != col) {
                            drawRect(
                                color = color.copy(alpha = alpha),
                                topLeft = Offset(mirrorCol * cell + gap, row * cell + gap),
                                size = Size(cell - gap * 2, cell - gap * 2)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CyberLocalImage(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier
    )
}

@Composable
fun AppIconBadge(
    iconKey: String,
    accentHex: Long,
    sizeDp: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val accent = Color(accentHex)
    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.08f))
                )
            )
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = cyberIconForKey(iconKey),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(sizeDp * 0.52f)
        )
    }
}

fun cyberIconForKey(key: String): ImageVector = when (key) {
    "shield" -> Icons.Rounded.Shield
    "vpn" -> Icons.Rounded.VpnKey
    "visibility_off" -> Icons.Rounded.VisibilityOff
    "mic_off" -> Icons.Rounded.MicOff
    "cam_off" -> Icons.Rounded.VideocamOff
    "hub" -> Icons.Rounded.Hub
    "public" -> Icons.Rounded.Public
    "key" -> Icons.Rounded.Key
    "mail" -> Icons.Rounded.Mail
    "map" -> Icons.Rounded.Map
    "vpn_lock" -> Icons.Rounded.VpnLock
    "terminal" -> Icons.Rounded.Terminal
    "radar" -> Icons.Rounded.Radar
    "description" -> Icons.Rounded.Description
    "camera" -> Icons.Rounded.CameraAlt
    "music" -> Icons.Rounded.MusicNote
    "note" -> Icons.Rounded.EditNote
    "forum" -> Icons.Rounded.Forum
    "code" -> Icons.Rounded.Code
    "sync" -> Icons.Rounded.Sync
    "calendar" -> Icons.Rounded.DateRange
    "qr" -> Icons.Rounded.QrCodeScanner
    "book" -> Icons.Rounded.MenuBook
    "cell_tower" -> Icons.Rounded.CellTower
    "phone" -> Icons.Rounded.Phone
    "usb" -> Icons.Rounded.Usb
    "bluetooth" -> Icons.Rounded.Bluetooth
    "lock" -> Icons.Rounded.Lock
    "ai" -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.Shield
}
