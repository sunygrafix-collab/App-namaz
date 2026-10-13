package com.example.ui.qibla

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calculator.PrayerCalculator
import com.example.data.model.UserSettings
import com.example.sensor.CompassState
import com.example.sensor.QiblaCompassSensor
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.IslamicEmerald
import com.example.ui.theme.IslamicGreenDark
import com.example.ui.theme.SuccessGreen
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun QiblaScreen(settings: UserSettings) {
    val context = LocalContext.current
    val compassSensor = remember { QiblaCompassSensor(context) }
    val compassState by compassSensor.compassState.collectAsState()

    val qiblaBearing = remember(settings.latitude, settings.longitude) {
        PrayerCalculator.calculateQiblaBearing(settings.latitude, settings.longitude).toFloat()
    }

    DisposableEffect(Unit) {
        compassSensor.setTargetQiblaBearing(qiblaBearing)
        compassSensor.start()
        onDispose {
            compassSensor.stop()
        }
    }

    val isAligned = compassState.isAlignedWithQibla
    val needleColor by animateColorAsState(
        targetValue = if (isAligned) SuccessGreen else GoldAccent,
        label = "needle_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Qibla Direction",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "From ${settings.manualCityName} towards Makkah",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Compass Container
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(300.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF142B23),
                            IslamicGreenDark,
                            Color(0xFF06140F)
                        )
                    )
                )
                .border(
                    width = 4.dp,
                    brush = Brush.sweepGradient(listOf(GoldAccent, IslamicEmerald, GoldLight, GoldAccent)),
                    shape = CircleShape
                )
                .testTag("qibla_compass_dial")
        ) {

            // Rotating Dial Dial (Compass Rose)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(-compassState.azimuthDegrees)
            ) {
                val center = Offset(size.width / 2, size.height / 2)
                val radius = size.width / 2 - 20.dp.toPx()

                // Draw tick marks
                for (i in 0 until 360 step 15) {
                    val angleRad = Math.toRadians(i.toDouble() - 90)
                    val isCardinal = i % 90 == 0
                    val tickLen = if (isCardinal) 16.dp.toPx() else 8.dp.toPx()
                    val strokeW = if (isCardinal) 3f else 1.5f

                    val startX = center.x + (radius - tickLen) * cos(angleRad).toFloat()
                    val startY = center.y + (radius - tickLen) * sin(angleRad).toFloat()
                    val endX = center.x + radius * cos(angleRad).toFloat()
                    val endY = center.y + radius * sin(angleRad).toFloat()

                    drawLine(
                        color = if (isCardinal) GoldLight else Color(0x66FFFFFF),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = strokeW
                    )
                }

                // Kaaba marker on the rotating circle
                val qiblaAngleRad = Math.toRadians(qiblaBearing.toDouble() - 90)
                val markerX = center.x + (radius - 28.dp.toPx()) * cos(qiblaAngleRad).toFloat()
                val markerY = center.y + (radius - 28.dp.toPx()) * sin(qiblaAngleRad).toFloat()

                drawCircle(
                    color = GoldAccent,
                    radius = 9.dp.toPx(),
                    center = Offset(markerX, markerY)
                )
                drawCircle(
                    color = Color.Black,
                    radius = 4.dp.toPx(),
                    center = Offset(markerX, markerY)
                )
            }

            // Fixed needle pointing straight up towards top of phone
            Canvas(modifier = Modifier.size(160.dp)) {
                val center = Offset(size.width / 2, size.height / 2)
                val needlePath = Path().apply {
                    moveTo(center.x, 10.dp.toPx())
                    lineTo(center.x - 12.dp.toPx(), center.y)
                    lineTo(center.x, center.y - 6.dp.toPx())
                    lineTo(center.x + 12.dp.toPx(), center.y)
                    close()
                }
                drawPath(path = needlePath, color = needleColor)

                // South needle
                val southPath = Path().apply {
                    moveTo(center.x, size.height - 10.dp.toPx())
                    lineTo(center.x - 10.dp.toPx(), center.y)
                    lineTo(center.x, center.y + 6.dp.toPx())
                    lineTo(center.x + 10.dp.toPx(), center.y)
                    close()
                }
                drawPath(path = southPath, color = Color(0x55FFFFFF))

                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = center)
            }

            // Angle difference badge in the center
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset(y = 54.dp)
            ) {
                Text(
                    text = "${qiblaBearing.roundToInt()}°",
                    color = GoldLight,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Qibla Bearing",
                    color = Color(0xFFA5C5B9),
                    fontSize = 10.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Alignment Status Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isAligned) SuccessGreen.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
            border = if (isAligned) CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(SuccessGreen, GoldAccent))) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isAligned) Icons.Default.CheckCircle else Icons.Default.Explore,
                    contentDescription = null,
                    tint = if (isAligned) SuccessGreen else GoldAccent,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isAligned) "Directly Facing Kaaba (Al-Haram)" else "Rotate phone to match Qibla",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isAligned) "Hold phone flat for most accurate prayer direction" else "Current heading: ${compassState.azimuthDegrees.roundToInt()}°",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Calibration Instructions Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().padding(bottom = 96.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = IslamicEmerald,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Compass Sensor Calibration",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "If compass appears inaccurate, wave your device in a slow figure-8 motion several times away from metal objects or magnetic cases.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}
