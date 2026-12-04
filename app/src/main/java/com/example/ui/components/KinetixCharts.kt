package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.MuscleWeeklyVolume
import com.example.domain.model.VolumeStatus
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.rememberReduceAnimations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class PieSliceData(
    val label: String,
    val value: Float,
    val valueText: String,
    val color: Color
)

/**
 * Clean Apple-style interactive Donut chart for Macros & Volume breakdown.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractivePieChart(
    slices: List<PieSliceData>,
    emptyMessage: String,
    modifier: Modifier = Modifier,
    chartSize: Dp = 176.dp
) {
    val reduceMotion = rememberReduceAnimations()
    val validSlices = remember(slices) { slices.filter { it.value > 0f } }
    if (validSlices.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.DonutLarge,
            message = emptyMessage
        )
        return
    }

    var selectedIdx by remember(validSlices) { mutableIntStateOf(0) }
    val safeSelectedIdx = selectedIdx.coerceIn(0, validSlices.lastIndex)
    val total = remember(validSlices) { validSlices.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(1f) }
    val selectedSlice = validSlices[safeSelectedIdx]
    val selectedPct = ((selectedSlice.value / total) * 100f).roundToInt()

    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { loaded = true }
    val animReveal by animateFloatAsState(
        targetValue = if (loaded || reduceMotion) 1f else 0f,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "donutReveal"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(chartSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(validSlices, total) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val outerR = min(cx, cy)
                            if (dist in (outerR * 0.25f)..(outerR * 1.05f)) {
                                val angleDeg = ((atan2(dy, dx) * 180.0 / PI) + 90.0 + 360.0) % 360.0
                                var accum = 0.0
                                validSlices.forEachIndexed { idx, s ->
                                    val sweep = (s.value / total) * 360.0
                                    if (angleDeg >= accum && angleDeg <= accum + sweep) {
                                        selectedIdx = idx
                                        return@detectTapGestures
                                    }
                                    accum += sweep
                                }
                            }
                        }
                    }
            ) {
                val baseStroke = 24.dp.toPx()
                val selectedExtra = 5.dp.toPx()
                val radius = (size.minDimension / 2f) - baseStroke / 2f - 6.dp.toPx()
                val topLeft = Offset(size.width / 2f - radius, size.height / 2f - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                var startAngle = -90f
                validSlices.forEachIndexed { idx, slice ->
                    val sweep = (slice.value / total) * 360f * animReveal
                    val gap = if (validSlices.size > 1) 3.5f else 0f
                    val drawSweep = (sweep - gap).coerceAtLeast(1f)
                    val isSel = idx == safeSelectedIdx
                    drawArc(
                        color = if (isSel) slice.color else slice.color.copy(alpha = 0.65f),
                        startAngle = startAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSel) baseStroke + selectedExtra else baseStroke,
                            cap = StrokeCap.Butt
                        )
                    )
                    startAngle += (slice.value / total) * 360f * animReveal
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "$selectedPct%",
                    style = MaterialTheme.typography.headlineMedium,
                    color = selectedSlice.color
                )
                Text(
                    text = selectedSlice.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = KinetixTokens.Colors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = selectedSlice.valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = KinetixTokens.Colors.TextSecondary,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            validSlices.forEachIndexed { idx, slice ->
                val selected = idx == safeSelectedIdx
                Surface(
                    shape = KinetixTokens.Radius.PillShape,
                    color = if (selected) KinetixTokens.Colors.AccentSoft else KinetixTokens.Colors.Surface2,
                    border = BorderStroke(
                        KinetixTokens.Spacing.SeparatorWidth,
                        if (selected) KinetixTokens.Colors.Accent else KinetixTokens.Colors.Separator
                    ),
                    modifier = Modifier.clickable { selectedIdx = idx }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(slice.color)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${slice.label} · ${slice.valueText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) KinetixTokens.Colors.TextPrimary else KinetixTokens.Colors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Immutable
data class BarEntry(
    val label: String,
    val value: Float,
    val valueText: String
)

/**
 * Animated Steps Trend Bar Chart with dashed goal reference and tap inspection.
 * Zero extra colors — uses Move Red for goal-met bars and monochrome white/gray otherwise.
 */
@Composable
fun InteractiveBarChart(
    entries: List<BarEntry>,
    goalValue: Float,
    emptyMessage: String,
    modifier: Modifier = Modifier,
    goalLabel: String? = null,
    highlightColor: Color = KinetixTokens.Colors.Accent
) {
    if (entries.isEmpty()) {
        EmptyState(
            icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
            message = emptyMessage,
            accentColor = KinetixTokens.Colors.TextSecondary
        )
        return
    }

    val reduceMotion = rememberReduceAnimations()
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { loaded = true }
    val animHeightScale by animateFloatAsState(
        targetValue = if (loaded || reduceMotion) 1f else 0f,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "barReveal"
    )

    var selectedIndex by remember(entries) { mutableIntStateOf(entries.lastIndex) }
    val safeIndex = selectedIndex.coerceIn(0, entries.lastIndex)
    val selected = entries[safeIndex]
    val maxValue = remember(entries, goalValue) {
        maxOf(goalValue, entries.maxOf { it.value }, 1f)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${selected.label} · ${selected.valueText}",
                style = MaterialTheme.typography.titleMedium,
                color = KinetixTokens.Colors.TextPrimary
            )
            val rightLabel = goalLabel ?: if (goalValue > 0f) "GOAL ${goalValue.toInt()}" else ""
            if (rightLabel.isNotBlank()) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .pointerInput(entries) {
                    detectTapGestures { offset ->
                        val slotW = size.width / entries.size.coerceAtLeast(1)
                        val tapped = (offset.x / slotW).toInt().coerceIn(0, entries.lastIndex)
                        selectedIndex = tapped
                    }
                }
        ) {
            if (goalValue > 0f) {
                val goalRatio = (goalValue / maxValue).coerceIn(0f, 1f)
                val goalY = size.height * (1f - goalRatio)
                drawLine(
                    color = KinetixTokens.Colors.TextSecondary.copy(alpha = 0.5f),
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
            }

            val slotWidth = size.width / entries.size.coerceAtLeast(1)
            val barWidth = (slotWidth * 0.56f).coerceAtMost(26.dp.toPx())
            entries.forEachIndexed { idx, item ->
                val ratio = (item.value / maxValue).coerceIn(0.06f, 1f) * animHeightScale
                val barHeight = size.height * ratio
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                val isGoalMet = if (goalValue > 0f) item.value >= goalValue else item.value > 0f
                val isSelected = idx == safeIndex
                val baseColor = if (isGoalMet) highlightColor else KinetixTokens.Colors.TextPrimary
                val barColor = if (isSelected) baseColor else baseColor.copy(alpha = 0.45f)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            entries.forEachIndexed { idx, item ->
                val isSel = idx == safeSelectedIndex(safeIndex, entries.size)
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSel) KinetixTokens.Colors.TextPrimary else KinetixTokens.Colors.TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

private fun safeSelectedIndex(idx: Int, size: Int): Int = idx.coerceIn(0, (size - 1).coerceAtLeast(0))

/**
 * Horizontal muscle hard-sets chart with the 10–20 optimal target band highlighted
 * using single Move-Red accent and monochrome gray status chips.
 */
@Composable
fun WeeklyHardSetsChart(
    volumes: List<MuscleWeeklyVolume>,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceAnimations()
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { loaded = true }
    val scaleMax = 24f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        volumes.forEach { vol ->
            val (label, fg, bg) = when (vol.status) {
                VolumeStatus.UNDER -> Triple(
                    "Low",
                    KinetixTokens.Colors.StatusLowFg,
                    KinetixTokens.Colors.StatusLowBg
                )
                VolumeStatus.OPTIMAL -> Triple(
                    "In range",
                    KinetixTokens.Colors.StatusInRangeFg,
                    KinetixTokens.Colors.StatusInRangeBg
                )
                VolumeStatus.EXCESS -> Triple(
                    "High",
                    KinetixTokens.Colors.StatusHighFg,
                    KinetixTokens.Colors.StatusHighBg
                )
            }
            val fillRatio by animateFloatAsState(
                targetValue = if (loaded || reduceMotion) (vol.hardSets / scaleMax).coerceIn(0f, 1f) else 0f,
                animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
                label = "vol_${vol.muscleGroup}"
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = vol.muscleGroup,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${vol.hardSets} sets",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                        StatChip(text = label, foregroundColor = fg, backgroundColor = bg)
                    }
                }
                Spacer(Modifier.height(6.dp))
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(KinetixTokens.Colors.Surface2)
                ) {
                    val bandStart = maxWidth * (10f / scaleMax)
                    val bandWidth = maxWidth * (10f / scaleMax)
                    Box(
                        modifier = Modifier
                            .padding(start = bandStart)
                            .width(bandWidth)
                            .height(8.dp)
                            .background(KinetixTokens.Colors.AccentSoft)
                    )
                    if (vol.hardSets > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fillRatio.coerceAtLeast(0.03f))
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(fg)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Decodes an image stored in app-private filesDir without blocking UI composition.
 */
@Composable
fun LocalPhotoImage(
    filePath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = filePath) {
        value = if (filePath.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(filePath)
                    if (!f.exists()) null else BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        fallback()
    }
}
