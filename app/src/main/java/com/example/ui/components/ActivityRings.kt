package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.LocalRingColors
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.theme.rememberReduceAnimations
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class ActivityRingMetric(val label: String) {
    CALORIES("Calories"),
    PROTEIN("Protein"),
    STEPS("Steps"),
    WATER("Water")
}

@Immutable
data class HeroMetricSpec(
    val metric: ActivityRingMetric,
    val label: String,
    val progress: Float,
    val displayNumber: Int,
    val unitLabel: String,
    val goalSummary: String,
    val color: Color,
    val icon: ImageVector
)

/**
 * Draws a single Activity Ring arc with:
 * - 18% track opacity
 * - Subtle 12% lighter start tint -> base color sweep gradient along the arc
 * - Beyond 100% wrap-over arc with a soft dark shadow crescent directly under the end cap (depth only, no glow)
 */
private fun DrawScope.drawActivityRingArc(
    center: Offset,
    radius: Float,
    strokePx: Float,
    baseColor: Color,
    trackColor: Color,
    progress: Float,
    useAccentGradient: Boolean,
    showZeroCapDot: Boolean = false
) {
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2f, radius * 2f)
    val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round)

    drawArc(
        color = trackColor,
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = strokeStyle
    )

    val clamped = progress.coerceIn(0f, 2f)
    val startTint = if (useAccentGradient) lerp(baseColor, Color.White, 0.12f) else baseColor
    if (clamped <= 0f) {
        if (showZeroCapDot) {
            drawCircle(
                color = startTint,
                radius = strokePx / 2f,
                center = Offset(center.x, center.y - radius)
            )
        }
        return
    }
    // Rotate canvas -90f so sweepGradient angle 0 aligns with 12 o'clock and progresses clockwise
    val arcBrush = Brush.sweepGradient(
        0.0f to startTint,
        0.75f to baseColor,
        1.0f to baseColor,
        center = center
    )

    if (clamped <= 1f) {
        val sweep = (clamped * 360f).coerceAtLeast(2f)
        rotate(degrees = -90f, pivot = center) {
            drawArc(
                brush = arcBrush,
                startAngle = 0f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = strokeStyle
            )
        }
    } else {
        // Base full lap
        drawArc(
            color = baseColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = strokeStyle
        )

        // Second-lap wrap-over arc with soft dark end-cap shadow for depth
        val overSweep = ((clamped - 1f).coerceIn(0.01f, 1f) * 360f)
        val endRad = ((-90f + overSweep) * PI / 180.0)
        val capCenter = Offset(
            x = center.x + radius * cos(endRad).toFloat(),
            y = center.y + radius * sin(endRad).toFloat()
        )
        // Offset shadow slightly ahead of end cap along clockwise tangent
        val shadowOffset = Offset(
            x = capCenter.x + (strokePx * 0.18f) * (-sin(endRad)).toFloat(),
            y = capCenter.y + (strokePx * 0.18f) * (cos(endRad)).toFloat()
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.45f),
                    Color.Black.copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = shadowOffset,
                radius = strokePx * 0.78f
            ),
            radius = strokePx * 0.78f,
            center = shadowOffset
        )

        rotate(degrees = -90f, pivot = center) {
            drawArc(
                brush = arcBrush,
                startAngle = 0f,
                sweepAngle = overSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = strokeStyle
            )
        }
    }
}

private fun DrawScope.drawStartCapIcon(
    painter: VectorPainter,
    center: Offset,
    radius: Float,
    iconSizePx: Float
) {
    translate(
        left = center.x - iconSizePx / 2f,
        top = center.y - radius - iconSizePx / 2f
    ) {
        with(painter) {
            draw(
                size = Size(iconSizePx, iconSizePx),
                colorFilter = ColorFilter.tint(Color.White)
            )
        }
    }
}

/**
 * Single Activity Ring with staggered spring load, 18% track, subtle 12% lighter gradient,
 * wrap-over depth shadow beyond 100%, and 150ms fade under Reduce Motion.
 */
@Composable
fun RingProgress(
    progress: Float,
    color: Color = LocalRingColors.current.calories.base,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    strokeWidth: Dp = 8.dp,
    trackColor: Color = KinetixTokens.Colors.ringTrack(color),
    startAngle: Float = -90f,
    maxSweep: Float = 360f,
    useAccentGradient: Boolean = true,
    staggerIndex: Int = 0,
    startIcon: ImageVector? = null,
    centerContent: @Composable (() -> Unit)? = null
) {
    val reduceMotion = rememberReduceAnimations()
    var hasLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(staggerIndex, reduceMotion) {
        if (!reduceMotion && staggerIndex > 0) {
            delay(staggerIndex * KinetixTokens.Motion.RING_STAGGER_MS)
        }
        hasLoaded = true
    }

    val clampedTarget = progress.coerceIn(0f, 2f)
    val animProgress by animateFloatAsState(
        targetValue = if (hasLoaded || reduceMotion) clampedTarget else 0f,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "ringProgress_$staggerIndex"
    )
    val reduceAlpha by animateFloatAsState(
        targetValue = if (hasLoaded) 1f else 0f,
        animationSpec = tween(durationMillis = KinetixTokens.Motion.REDUCE_MOTION_FADE_MS),
        label = "ringReduceFade"
    )
    val startPainter = startIcon?.let { rememberVectorPainter(it) }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { alpha = if (reduceMotion) reduceAlpha else 1f },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val radius = (this.size.minDimension - strokePx) / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            if (maxSweep >= 359f && startAngle == -90f) {
                drawActivityRingArc(
                    center = center,
                    radius = radius,
                    strokePx = strokePx,
                    baseColor = color,
                    trackColor = trackColor,
                    progress = animProgress,
                    useAccentGradient = useAccentGradient
                )
            } else {
                val inset = strokePx / 2f
                val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = maxSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                val sweep = animProgress.coerceIn(0f, 1f) * maxSweep
                if (sweep > 0.5f) {
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }

            if (startPainter != null) {
                drawStartCapIcon(
                    painter = startPainter,
                    center = center,
                    radius = radius,
                    iconSizePx = (strokePx * 0.62f).coerceIn(10.dp.toPx(), 13.dp.toPx())
                )
            }
        }
        centerContent?.invoke()
    }
}

/**
 * Compact Apple Fitness-style 3-ring concentric hero (Move / Exercise / Stand layout):
 * - Left: 148dp concentric rings (Calories outer, Protein middle, Water inner), 13dp stroke, 5dp gap
 * - Right: Stacked Calories, Protein, and Water & Steps readouts with tap-to-edit goal support
 */
@Composable
fun AppleFitnessRingsHero(
    caloriesConsumed: Int,
    caloriesTarget: Int,
    proteinConsumedG: Int,
    proteinTargetG: Int,
    stepsToday: Int,
    stepsTarget: Int,
    waterConsumedMl: Int,
    waterTargetMl: Int,
    onEditMetricGoal: (ActivityRingMetric) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    val ringColors = LocalRingColors.current

    var stage0 by remember { mutableStateOf(false) }
    var stage1 by remember { mutableStateOf(false) }
    var stage2 by remember { mutableStateOf(false) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            stage0 = true; stage1 = true; stage2 = true
        } else {
            stage0 = true
            delay(KinetixTokens.Motion.RING_STAGGER_MS)
            stage1 = true
            delay(KinetixTokens.Motion.RING_STAGGER_MS)
            stage2 = true
        }
    }

    val caloriesProgress = if (caloriesTarget > 0) caloriesConsumed.toFloat() / caloriesTarget.toFloat() else 0f
    val proteinProgress = if (proteinTargetG > 0) proteinConsumedG.toFloat() / proteinTargetG.toFloat() else 0f
    val waterProgress = if (waterTargetMl > 0) waterConsumedMl.toFloat() / waterTargetMl.toFloat() else 0f

    val p0 by animateFloatAsState(
        targetValue = if (stage0) caloriesProgress.coerceIn(0f, 2f) else 0f,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "heroRing0"
    )
    val p1 by animateFloatAsState(
        targetValue = if (stage1) proteinProgress.coerceIn(0f, 2f) else 0f,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "heroRing1"
    )
    val p2 by animateFloatAsState(
        targetValue = if (stage2) waterProgress.coerceIn(0f, 2f) else 0f,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "heroRing2"
    )
    val reduceAlpha by animateFloatAsState(
        targetValue = if (stage0) 1f else 0f,
        animationSpec = tween(durationMillis = KinetixTokens.Motion.REDUCE_MOTION_FADE_MS),
        label = "heroReduceFade"
    )

    val animatedCalories by animateIntAsState(
        targetValue = caloriesConsumed,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "heroCaloriesValue"
    )
    val animatedProtein by animateIntAsState(
        targetValue = proteinConsumedG,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "heroProteinValue"
    )
    val animatedWater by animateIntAsState(
        targetValue = waterConsumedMl,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "heroWaterValue"
    )
    val animatedSteps by animateIntAsState(
        targetValue = stepsToday,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "heroStepsValue"
    )

    val ringSize = 148.dp
    val strokeDp = 13.dp
    val gapDp = 5.dp
    val density = LocalDensity.current
    val strokePx = with(density) { strokeDp.toPx() }
    val gapPx = with(density) { gapDp.toPx() }
    val ringSizePx = with(density) { ringSize.toPx() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("apple_fitness_rings_hero"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(
            modifier = Modifier
                .size(ringSize)
                .graphicsLayer { alpha = if (reduceMotion) reduceAlpha else 1f }
                .pointerInput(ringSizePx, strokePx, gapPx) {
                    detectTapGestures { tapOffset ->
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val dist = hypot(tapOffset.x - c.x, tapOffset.y - c.y)
                        val outerR = (size.width.coerceAtMost(size.height) / 2f) - strokePx / 2f
                        val radii = listOf(
                            outerR,
                            outerR - strokePx - gapPx,
                            outerR - 2f * (strokePx + gapPx)
                        )
                        val hitRadius = (strokePx + gapPx) / 2f
                        val hitIdx = radii.indexOfFirst { r ->
                            dist in (r - hitRadius)..(r + hitRadius)
                        }
                        val tappedMetric = when (hitIdx) {
                            0 -> ActivityRingMetric.CALORIES
                            1 -> ActivityRingMetric.PROTEIN
                            2 -> ActivityRingMetric.WATER
                            else -> null
                        }
                        if (tappedMetric != null) {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            onEditMetricGoal(tappedMetric)
                        }
                    }
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - strokePx / 2f
            val step = strokePx + gapPx

            val ringData = listOf(
                Triple(outerR, p0, ringColors.calories.base),
                Triple(outerR - step, p1, ringColors.protein.base),
                Triple(outerR - step * 2f, p2, ringColors.water.base)
            )

            ringData.forEach { (radius, progress, baseColor) ->
                drawActivityRingArc(
                    center = center,
                    radius = radius,
                    strokePx = strokePx,
                    baseColor = baseColor,
                    trackColor = KinetixTokens.Colors.ringTrack(baseColor),
                    progress = progress,
                    useAccentGradient = true,
                    showZeroCapDot = true
                )
            }
        }

        Spacer(Modifier.width(20.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // CALORIES
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onEditMetricGoal(ActivityRingMetric.CALORIES)
                    }
                    .testTag("ring_stat_calories")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        tint = ringColors.calories.base,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "CALORIES",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        maxLines = 1
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$animatedCalories",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = ringColors.calories.base,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "/ $caloriesTarget kcal",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            // PROTEIN
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onEditMetricGoal(ActivityRingMetric.PROTEIN)
                    }
                    .testTag("ring_stat_protein")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.FitnessCenter,
                        contentDescription = null,
                        tint = ringColors.protein.base,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "PROTEIN",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        maxLines = 1
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${animatedProtein}g",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = ringColors.protein.base,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "/ ${proteinTargetG}g",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            // WATER & STEPS
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onEditMetricGoal(ActivityRingMetric.WATER)
                    }
                    .testTag("ring_stat_water_steps")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.WaterDrop,
                        contentDescription = null,
                        tint = ringColors.water.base,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "WATER & STEPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        maxLines = 1
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$animatedWater ml",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = ringColors.water.base,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                onEditMetricGoal(ActivityRingMetric.STEPS)
                            }
                            .padding(bottom = 3.dp)
                            .testTag("ring_stat_steps")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                            contentDescription = "Steps goal: $stepsTarget",
                            tint = KinetixTokens.Colors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "$animatedSteps steps",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Equal-size Activity Metric Card (#1C1C1E, 20dp radius) with:
 * - Mini single ring (56dp, stroke 8dp)
 * - Small gray caps label + colored metric icon
 * - Bold white animated count-up value + gray "of goal" line
 * - Tap opens the metric's goal editor bottom sheet
 */
@Composable
fun RingCard(
    label: String,
    value: Int,
    valueFormatter: (Int) -> String,
    goalText: String,
    progress: Float,
    color: Color,
    icon: ImageVector,
    staggerIndex: Int = 0,
    valueColor: Color = color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    val interactionSource = remember { MutableInteractionSource() }

    val animatedValue by animateIntAsState(
        targetValue = value,
        animationSpec = KinetixTokens.Motion.ringSpring(reduceMotion),
        label = "ringCardValue_$label"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .applePressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            )
            .semantics {
                contentDescription = "$label: ${valueFormatter(value)}, $goalText. Tap to edit goal."
            },
        shape = KinetixTokens.Radius.CardShape,
        color = KinetixTokens.Colors.Surface,
        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = KinetixTokens.Colors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RingProgress(
                    progress = progress,
                    color = color,
                    size = 56.dp,
                    strokeWidth = 8.dp,
                    trackColor = KinetixTokens.Colors.ringTrack(color),
                    staggerIndex = staggerIndex
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = valueFormatter(animatedValue),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = valueColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = goalText,
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
