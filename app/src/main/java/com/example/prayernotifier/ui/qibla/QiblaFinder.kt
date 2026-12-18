package com.example.prayernotifier.ui.qibla

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.prayernotifier.R
import com.example.prayernotifier.data.qibla.CardinalDirection
import com.example.prayernotifier.data.qibla.Qibla
import com.example.prayernotifier.ui.components.EyebrowLabel
import com.example.prayernotifier.ui.theme.WonderAccent1
import com.example.prayernotifier.ui.theme.WonderAccent2
import com.example.prayernotifier.ui.theme.WonderCorners
import com.example.prayernotifier.ui.theme.WonderGreyMedium
import com.example.prayernotifier.ui.theme.WonderGreyStrong
import com.example.prayernotifier.ui.theme.WonderOffWhite
import com.example.prayernotifier.ui.theme.WonderSpacing
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Live compass state: a true-north heading, its accuracy, sensor presence. */
data class CompassState(
    val headingDegrees: Float? = null,
    val accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
    val sensorAvailable: Boolean = false,
)

/**
 * Magnetic declination at a place (true north − magnetic north), from
 * Android's geomagnetic model for the current date.
 */
@Composable
private fun rememberDeclinationDegrees(latitude: Double, longitude: Double): Float =
    remember(latitude, longitude) {
        GeomagneticField(
            latitude.toFloat(), longitude.toFloat(), 0f, System.currentTimeMillis()
        ).declination
    }

/**
 * The phone's heading from the rotation-vector sensor (the system fuses
 * accelerometer, gyroscope and magnetometer — smoother and tilt-proof
 * compared with reading the magnetometer alone), corrected to true north
 * by [declinationDegrees]. Falls back to accelerometer + magnetometer
 * fusion where no rotation vector exists.
 *
 * Registered only while [active], delivered on the main thread, and
 * unregistered on dispose. Headings are smoothed along the shortest arc
 * so the dial never spins through 360°/0°.
 */
@Composable
fun rememberCompassHeading(active: Boolean, declinationDegrees: Float): CompassState {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val rotationSensor = remember(sensorManager) {
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    }
    val accelerometerSensor = remember(sensorManager) {
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val magnetometerSensor = remember(sensorManager) {
        sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    }
    val available = rotationSensor != null ||
        (accelerometerSensor != null && magnetometerSensor != null)

    var heading by remember { mutableStateOf<Float?>(null) }
    var accuracy by remember {
        mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
    }
    val handler = remember { Handler(Looper.getMainLooper()) }
    val windowManager = remember(context) {
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    DisposableEffect(active, declinationDegrees, rotationSensor, accelerometerSensor, magnetometerSensor) {
        if (!active || !available) return@DisposableEffect onDispose { }

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val accelerometerReading = FloatArray(3)
        val magnetometerReading = FloatArray(3)
        var hasAccelerometer = false
        var hasMagnetometer = false

        fun screenRotation(): Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: Surface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay.rotation
            }

        fun publishAzimuthRadians(azimuthRadians: Float) {
            val magneticHeading = Math.toDegrees(azimuthRadians.toDouble())
            val trueHeading = Qibla.normalizeDegrees(magneticHeading + declinationDegrees)
            heading = Qibla.smoothHeading(heading?.toDouble(), trueHeading).toFloat()
        }

        fun publishFromMatrix() {
            // Map device axes onto screen axes for the current rotation, so
            // the azimuth is the heading of the top edge of the screen even
            // on devices whose natural orientation is landscape.
            val (xAxis, yAxis) = when (screenRotation()) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(rotationMatrix, xAxis, yAxis, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, orientationAngles)
            publishAzimuthRadians(orientationAngles[0])
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        publishFromMatrix()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        event.values.copyInto(accelerometerReading)
                        hasAccelerometer = true
                        if (hasMagnetometer &&
                            SensorManager.getRotationMatrix(
                                rotationMatrix, null, accelerometerReading, magnetometerReading
                            )
                        ) {
                            publishFromMatrix()
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        event.values.copyInto(magnetometerReading)
                        hasMagnetometer = true
                        if (hasAccelerometer &&
                            SensorManager.getRotationMatrix(
                                rotationMatrix, null, accelerometerReading, magnetometerReading
                            )
                        ) {
                            publishFromMatrix()
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracyValue: Int) {
                accuracy = accuracyValue
            }
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI, handler)
        } else {
            accelerometerSensor?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI, handler)
            }
            magnetometerSensor?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI, handler)
            }
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    return CompassState(headingDegrees = heading, accuracy = accuracy, sensorAvailable = available)
}

/** A bearing like "105° SE". */
@Composable
private fun bearingText(bearingDegrees: Double): String =
    "${bearingDegrees.roundToInt()}° ${cardinalText(Qibla.cardinalDirection(bearingDegrees))}"

@Composable
private fun cardinalText(direction: CardinalDirection): String = stringResource(
    when (direction) {
        CardinalDirection.NORTH -> R.string.qibla_north
        CardinalDirection.NORTHEAST -> R.string.qibla_northeast
        CardinalDirection.EAST -> R.string.qibla_east
        CardinalDirection.SOUTHEAST -> R.string.qibla_southeast
        CardinalDirection.SOUTH -> R.string.qibla_south
        CardinalDirection.SOUTHWEST -> R.string.qibla_southwest
        CardinalDirection.WEST -> R.string.qibla_west
        CardinalDirection.NORTHWEST -> R.string.qibla_northwest
    }
)

private fun formatDistanceKm(distanceKm: Double): String =
    String.format(Locale.US, "%,.0f", distanceKm)

/**
 * The qibla dial. [headingDegrees] is true north corrected heading of the
 * top edge of the phone, or null (drawn north-up, waiting). The cardinal
 * ring turns with the phone; the orange marker stays fixed on the bearing
 * to the Kaaba, so turning the phone until the marker reaches the top
 * caret faces the qibla.
 */
@Composable
fun QiblaDial(
    bearingDegrees: Double,
    headingDegrees: Float?,
    modifier: Modifier = Modifier,
    aligned: Boolean = false,
    showCardinals: Boolean = true,
) {
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    Canvas(modifier) {
        drawQiblaDial(bearingDegrees, headingDegrees?.toDouble() ?: 0.0, aligned, showCardinals, labelPaint)
    }
}

private fun DrawScope.drawQiblaDial(
    bearingDegrees: Double,
    headingDegrees: Double,
    aligned: Boolean,
    showCardinals: Boolean,
    labelPaint: Paint,
) {
    val centerX = center.x
    val centerY = center.y
    val radius = size.minDimension / 2f * if (showCardinals) 0.92f else 0.96f

    // A world direction (clockwise from true north) to a screen point at
    // distance r: the phone's heading rotates the whole ring.
    fun point(worldDegrees: Double, distance: Float): Offset {
        val angle = Math.toRadians(worldDegrees - headingDegrees)
        return Offset(centerX + distance * sin(angle).toFloat(), centerY - distance * cos(angle).toFloat())
    }

    fun from(origin: Offset, worldDegrees: Double, distance: Float): Offset {
        val angle = Math.toRadians(worldDegrees - headingDegrees)
        return Offset(origin.x + distance * sin(angle).toFloat(), origin.y - distance * cos(angle).toFloat())
    }

    // Outer ring; orange once the phone faces the qibla.
    drawCircle(
        color = if (aligned) WonderAccent1 else WonderOffWhite.copy(alpha = 0.35f),
        radius = radius,
        center = center,
        style = Stroke(width = if (aligned) 2.dp.toPx() else 1.dp.toPx()),
    )

    // Degree ticks: long at the cardinals and intercardinals, short between.
    val tickStep = if (showCardinals) 15 else 45
    for (degrees in 0 until 360 step tickStep) {
        val major = degrees % 45 == 0
        drawLine(
            color = WonderOffWhite.copy(alpha = if (major) 0.75f else 0.35f),
            start = point(degrees.toDouble(), radius * if (major) 0.84f else 0.90f),
            end = point(degrees.toDouble(), radius),
            strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx(),
        )
    }

    if (showCardinals) {
        labelPaint.textSize = radius * 0.17f
        val cardinals = listOf(
            Triple(0, "N", WonderAccent1),
            Triple(90, "E", WonderOffWhite),
            Triple(180, "S", WonderOffWhite),
            Triple(270, "W", WonderOffWhite),
        )
        for ((degrees, label, color) in cardinals) {
            val position = point(degrees.toDouble(), radius * 0.70f)
            val metrics = labelPaint.fontMetrics
            labelPaint.color = color.toArgbCompat()
            drawContext.canvas.nativeCanvas.drawText(
                label, position.x, position.y - (metrics.ascent + metrics.descent) / 2, labelPaint
            )
        }

        // Fixed caret at the top: the phone's forward direction.
        val caretWidth = radius * 0.07f
        drawPath(
            Path().apply {
                moveTo(centerX - caretWidth, 0f)
                lineTo(centerX + caretWidth, 0f)
                lineTo(centerX, caretWidth * 1.4f)
                close()
            },
            color = if (aligned) WonderAccent1 else WonderOffWhite.copy(alpha = 0.6f),
        )
    }

    // The qibla marker: a shaft from near the center out to the bearing,
    // with an arrow head. It stays on the bearing while the ring turns.
    val shaftStart = point(bearingDegrees, radius * 0.22f)
    val shaftEnd = point(bearingDegrees, radius * 0.76f)
    drawLine(
        color = WonderAccent1,
        start = shaftStart,
        end = shaftEnd,
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
    )
    val tip = point(bearingDegrees, radius * 0.92f)
    drawPath(
        Path().apply {
            moveTo(tip.x, tip.y)
            val backLeft = from(tip, bearingDegrees + 180 - 28, radius * 0.17f)
            val backRight = from(tip, bearingDegrees + 180 + 28, radius * 0.17f)
            lineTo(backLeft.x, backLeft.y)
            lineTo(backRight.x, backRight.y)
            close()
        },
        color = WonderAccent1,
    )

    // Center dot.
    drawCircle(color = if (aligned) WonderAccent1 else WonderOffWhite, radius = radius * 0.045f, center = center)
}

/** Compose [Color] into the android.graphics color the label paint needs. */
private fun Color.toArgbCompat(): Int = android.graphics.Color.argb(
    (alpha * 255).roundToInt(), (red * 255).roundToInt(), (green * 255).roundToInt(), (blue * 255).roundToInt()
)

/**
 * Home's qibla row: a small north-up dial with the bearing, the cardinal
 * point and the distance to the Kaaba. Tapping opens [QiblaSheetContent].
 */
@Composable
fun QiblaCard(
    bearingDegrees: Double,
    distanceKm: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bearing = bearingText(bearingDegrees)
    val openLabel = stringResource(R.string.qibla_open_finder)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onClick),
        shape = RoundedCornerShape(WonderCorners.card),
        color = WonderGreyStrong,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = WonderSpacing.x24, vertical = WonderSpacing.x16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QiblaDial(
                bearingDegrees = bearingDegrees,
                headingDegrees = 0f,
                modifier = Modifier.size(64.dp),
                showCardinals = false,
            )
            Spacer(Modifier.width(WonderSpacing.x16))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.qibla).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = WonderAccent2,
                )
                Text(
                    text = bearing,
                    style = MaterialTheme.typography.headlineMedium,
                    color = WonderOffWhite,
                )
                Text(
                    text = stringResource(R.string.qibla_distance, formatDistanceKm(distanceKm)),
                    style = MaterialTheme.typography.bodySmall,
                    color = WonderAccent2,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ph_caret_right_light),
                contentDescription = null,
                tint = WonderGreyMedium,
            )
        }
    }
}

/**
 * The full-screen qibla finder (the content of Home's bottom sheet): the
 * live dial for [latitude]/[longitude], the bearing and distance, and
 * turn-left/right guidance until the phone faces the Kaaba.
 */
@Composable
fun QiblaSheetContent(latitude: Double, longitude: Double, locationName: String) {
    val bearing = remember(latitude, longitude) { Qibla.bearingDegrees(latitude, longitude) }
    val distance = remember(latitude, longitude) { Qibla.distanceKm(latitude, longitude) }
    val declination = rememberDeclinationDegrees(latitude, longitude)
    val compass = rememberCompassHeading(active = true, declinationDegrees = declination)
    val heading = compass.headingDegrees
    val delta = heading?.let { Qibla.shortestDeltaDegrees(it.toDouble(), bearing) }
    val aligned = heading != null && Qibla.isAligned(heading.toDouble(), bearing)
    val bearingLabel = bearingText(bearing)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = WonderSpacing.x24)
            .padding(top = WonderSpacing.x8, bottom = WonderSpacing.x32),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EyebrowLabel(text = stringResource(R.string.qibla))
        Spacer(Modifier.height(WonderSpacing.x16))
        QiblaDial(
            bearingDegrees = bearing,
            headingDegrees = heading,
            aligned = aligned,
            modifier = Modifier
                .size(300.dp)
                .semantics { contentDescription = bearingLabel },
        )
        Spacer(Modifier.height(WonderSpacing.x16))
        Text(
            text = bearingLabel,
            style = MaterialTheme.typography.headlineMedium,
            color = WonderOffWhite,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.qibla_distance, formatDistanceKm(distance)),
            style = MaterialTheme.typography.bodySmall,
            color = WonderAccent2,
            textAlign = TextAlign.Center,
        )
        Text(
            text = locationName.ifBlank { stringResource(R.string.current_location) },
            style = MaterialTheme.typography.bodySmall,
            color = WonderAccent2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(WonderSpacing.x8))
        when {
            !compass.sensorAvailable -> Text(
                text = stringResource(R.string.qibla_no_compass),
                style = MaterialTheme.typography.bodyMedium,
                color = WonderAccent2,
                textAlign = TextAlign.Center,
            )
            delta == null -> Text(
                text = stringResource(R.string.qibla_waiting_compass),
                style = MaterialTheme.typography.bodyMedium,
                color = WonderAccent2,
                textAlign = TextAlign.Center,
            )
            aligned -> Text(
                text = stringResource(R.string.qibla_facing),
                style = MaterialTheme.typography.titleMedium,
                color = WonderAccent1,
                textAlign = TextAlign.Center,
            )
            delta > 0 -> Text(
                text = stringResource(R.string.qibla_turn_right, delta.roundToInt().toString()),
                style = MaterialTheme.typography.bodyMedium,
                color = WonderOffWhite,
                textAlign = TextAlign.Center,
            )
            else -> Text(
                text = stringResource(R.string.qibla_turn_left, (-delta).roundToInt().toString()),
                style = MaterialTheme.typography.bodyMedium,
                color = WonderOffWhite,
                textAlign = TextAlign.Center,
            )
        }
        if (compass.sensorAvailable &&
            compass.accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
        ) {
            Spacer(Modifier.height(WonderSpacing.x8))
            Text(
                text = stringResource(R.string.qibla_calibrate_hint),
                style = MaterialTheme.typography.bodySmall,
                color = WonderAccent2,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(WonderSpacing.x8))
        Text(
            text = stringResource(R.string.qibla_hold_flat),
            style = MaterialTheme.typography.bodySmall,
            color = WonderAccent2,
            textAlign = TextAlign.Center,
        )
    }
}
