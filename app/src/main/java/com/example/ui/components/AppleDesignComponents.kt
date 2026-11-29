package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.theme.rememberReduceAnimations
import com.example.ui.theme.rememberReduceTransparency
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Shared press-scale micro-interaction (0.97f on press) powered purely by GPU transform.
 */
fun Modifier.applePressScale(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val reduceMotion = rememberReduceAnimations()
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed && !reduceMotion) KinetixTokens.Motion.PRESS_SCALE else 1f,
        animationSpec = KinetixTokens.Motion.pressSpring(reduceMotion),
        label = "applePressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

enum class GlassVariant {
    Neutral,
    AccentTinted
}

/**
 * Apple Liquid Glass floating surface:
 * Strictly reserved for floating chrome (tab bar, sticky headers, bottom sheets,
 * active-workout control bar, floating mini-player) — maximum 3 active glass layers on screen.
 * Automatically degrades to solid #1C1C1E @ 92% when Reduce Transparency, Reduce Motion,
 * or Android Battery Saver is active.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = KinetixTokens.Radius.GlassFloatingShape,
    variant: GlassVariant = GlassVariant.Neutral,
    shadowElevation: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val reduceTransparency = rememberReduceTransparency()
    val containerColor = if (reduceTransparency) {
        KinetixTokens.Colors.GlassFallback
    } else {
        KinetixTokens.Colors.GlassTintBase
    }
    val sheenColor = when {
        reduceTransparency -> Color.Transparent
        variant == GlassVariant.AccentTinted -> KinetixTokens.Colors.GlassFillAccent
        else -> KinetixTokens.Colors.GlassFill
    }
    val borderColor = if (reduceTransparency) {
        KinetixTokens.Colors.Separator
    } else {
        KinetixTokens.Colors.GlassBorder
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        shadowElevation = if (reduceTransparency) 0.dp else shadowElevation,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier
                .background(sheenColor)
                .drawWithContent {
                    drawContent()
                    if (!reduceTransparency) {
                        val hPad = size.width * 0.08f
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    KinetixTokens.Colors.GlassSpecular,
                                    Color.Transparent
                                ),
                                startX = hPad,
                                endX = size.width - hPad
                            ),
                            start = Offset(hPad, 1.dp.toPx()),
                            end = Offset(size.width - hPad, 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                },
            content = content
        )
    }
}

/**
 * Apple Fitness-inspired flat elevated card:
 * #1C1C1E surface, 18dp corners, 1dp #38383A separator hairline, zero glow or gradient blobs.
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    containerColor: Color = KinetixTokens.Colors.Surface,
    borderColor: Color = KinetixTokens.Colors.Separator,
    contentPadding: Dp = KinetixTokens.Spacing.CardPadding,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .applePressScale(interactionSource = interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            ),
        shape = KinetixTokens.Radius.CardShape,
        color = containerColor,
        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * iOS-style SegmentedControl with spring-animated sliding thumb and haptic feedback.
 */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "segment"
) {
    if (options.isEmpty()) return
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = KinetixTokens.Colors.Surface2,
        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp)
        ) {
            val count = options.size.coerceAtLeast(1)
            val segWidth = maxWidth / count
            val segWidthPx = with(LocalDensity.current) { segWidth.toPx() }
            val thumbOffsetPx by animateFloatAsState(
                targetValue = selectedIndex * segWidthPx,
                animationSpec = KinetixTokens.Motion.standardSpring(reduceMotion),
                label = "segmentThumb"
            )

            Box(
                modifier = Modifier
                    .width(segWidth)
                    .height(38.dp)
                    .graphicsLayer { translationX = thumbOffsetPx }
                    .clip(RoundedCornerShape(13.dp))
                    .background(KinetixTokens.Colors.Surface3)
            )

            Row(modifier = Modifier.fillMaxWidth()) {
                options.forEach { option ->
                    val isSelected = option == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!isSelected) {
                                    view.performKinetixHaptic(
                                        hapticsEnabled,
                                        HapticFeedbackConstants.CLOCK_TICK
                                    )
                                    onSelect(option)
                                }
                            }
                            .testTag("${tagPrefix}_${labelFor(option)}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) KinetixTokens.Colors.TextPrimary else KinetixTokens.Colors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * iOS Settings-style inset grouped container card with 1dp #38383A dividers.
 */
@Composable
fun AppleGroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!header.isNullOrBlank()) {
            Text(
                text = header.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = KinetixTokens.Colors.TextSecondary,
                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = KinetixTokens.Radius.CardShape,
            color = KinetixTokens.Colors.Surface,
            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
        if (!footer.isNullOrBlank()) {
            Text(
                text = footer,
                style = MaterialTheme.typography.labelMedium,
                color = KinetixTokens.Colors.TextSecondary,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp, end = 12.dp)
            )
        }
    }
}

@Composable
fun AppleRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        thickness = KinetixTokens.Spacing.SeparatorWidth,
        color = KinetixTokens.Colors.Separator
    )
}

/**
 * iOS-style ListRow for grouped lists, navigation rows, and single-choice selectors.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = KinetixTokens.Colors.TextPrimary,
    leadingBg: Color = KinetixTokens.Colors.Surface2,
    trailingText: String? = null,
    trailingColor: Color = KinetixTokens.Colors.TextSecondary,
    showChevron: Boolean = false,
    selectedCheckmark: Boolean? = null,
    checkmarkTint: Color = KinetixTokens.Colors.Accent,
    onClick: (() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .applePressScale(interactionSource = interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(leadingBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = KinetixTokens.Colors.TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
            }
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(8.dp))
            trailingContent()
        } else {
            if (!trailingText.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = trailingColor
                )
            }
            if (selectedCheckmark == true) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = checkmarkTint,
                    modifier = Modifier.size(20.dp)
                )
            } else if (showChevron) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = KinetixTokens.Colors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * PrimaryButton with spring press scale and single-accent #FA114F styling.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = KinetixTokens.Colors.Accent,
    contentColor: Color = KinetixTokens.Colors.TextPrimary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    strongHaptic: Boolean = false
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = {
            view.performKinetixHaptic(
                hapticsEnabled,
                if (strongHaptic) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
            )
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = KinetixTokens.Radius.ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = KinetixTokens.Colors.Surface2,
            disabledContentColor = KinetixTokens.Colors.TextSecondary
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .height(48.dp)
            .applePressScale(enabled = enabled, interactionSource = interactionSource)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/**
 * Apple-style ModalBottomSheet supporting medium/large detent toggle and blurred/translucent header bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    largeDetent: Boolean = false,
    headerAction: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = largeDetent)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = KinetixTokens.Radius.SheetShape,
        containerColor = KinetixTokens.Colors.Surface,
        contentColor = KinetixTokens.Colors.TextPrimary,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = KinetixTokens.Colors.Surface3,
                width = 38.dp,
                height = 4.dp
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            GlassSurface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinetixTokens.Colors.TextSecondary
                            )
                        }
                    }
                    headerAction?.invoke(this)
                }
            }
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(
                thickness = KinetixTokens.Spacing.SeparatorWidth,
                color = KinetixTokens.Colors.Separator
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                content = content
            )
        }
    }
}

/**
 * Apple-style Stepper supporting:
 * 1) Tactile haptics (respecting global haptics toggle),
 * 2) Long-press continuous auto-repeat on - / +,
 * 3) Optional tap-to-type numeric entry directly on the value readout.
 */
@Composable
fun Stepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    decrementEnabled: Boolean = true,
    incrementEnabled: Boolean = true,
    accentColor: Color = KinetixTokens.Colors.TextPrimary,
    decrementTestTag: String? = null,
    incrementTestTag: String? = null,
    initialRawValueForTyping: String = "",
    keyboardType: KeyboardType = KeyboardType.Number,
    onDirectValueCommit: ((String) -> Unit)? = null
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    var showTypeDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        shape = KinetixTokens.Radius.NestedShape,
        color = KinetixTokens.Colors.Surface2,
        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = KinetixTokens.Colors.TextSecondary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (onDirectValueCommit != null) {
                            Modifier
                                .clickable { showTypeDialog = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        } else {
                            Modifier
                        }
                    )
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    icon = Icons.Outlined.Remove,
                    contentDescription = "Decrease $label",
                    enabled = decrementEnabled,
                    modifier = if (decrementTestTag != null) Modifier.testTag(decrementTestTag) else Modifier,
                    onStep = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onDecrement()
                    }
                )
                StepperButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = "Increase $label",
                    enabled = incrementEnabled,
                    modifier = if (incrementTestTag != null) Modifier.testTag(incrementTestTag) else Modifier,
                    onStep = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onIncrement()
                    }
                )
            }
        }
    }

    if (showTypeDialog && onDirectValueCommit != null) {
        var draft by remember(showTypeDialog, valueText) {
            mutableStateOf(
                initialRawValueForTyping.ifBlank {
                    valueText.filter { it.isDigit() || it == '.' }
                }
            )
        }
        AlertDialog(
            onDismissRequest = { showTypeDialog = false },
            containerColor = KinetixTokens.Colors.Surface,
            title = {
                Text("Enter $label", color = KinetixTokens.Colors.TextPrimary)
            },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            onDirectValueCommit(draft.trim())
                            showTypeDialog = false
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KinetixTokens.Colors.Accent,
                        unfocusedBorderColor = KinetixTokens.Colors.Separator,
                        focusedTextColor = KinetixTokens.Colors.TextPrimary,
                        unfocusedTextColor = KinetixTokens.Colors.TextPrimary,
                        cursorColor = KinetixTokens.Colors.Accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDirectValueCommit(draft.trim())
                        showTypeDialog = false
                    }
                ) {
                    Text("Apply", color = KinetixTokens.Colors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTypeDialog = false }) {
                    Text("Cancel", color = KinetixTokens.Colors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentStep by rememberUpdatedState(onStep)
    val currentEnabled by rememberUpdatedState(enabled)
    val interactionSource = remember { MutableInteractionSource() }
    var didAutoRepeat by remember { mutableStateOf(false) }

    Surface(
        onClick = {
            if (!didAutoRepeat) {
                currentStep()
            }
            didAutoRepeat = false
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        color = KinetixTokens.Colors.Separator,
        modifier = modifier
            .size(48.dp)
            .applePressScale(enabled = enabled, interactionSource = interactionSource)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    didAutoRepeat = false
                    val releasedEarly = withTimeoutOrNull(320L) {
                        waitForUpOrCancellation()
                    }
                    if (releasedEarly == null) {
                        didAutoRepeat = true
                        while (currentEnabled) {
                            currentStep()
                            val releasedDuringHold = withTimeoutOrNull(85L) {
                                waitForUpOrCancellation()
                            }
                            if (releasedDuringHold != null) break
                        }
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) KinetixTokens.Colors.TextPrimary else KinetixTokens.Colors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Custom iOS-style tactile slider with flat circular white thumb, large live value readout,
 * and discrete haptic ticks — zero shadows or glows.
 */
@Composable
fun AppleCustomSlider(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepSize: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = KinetixTokens.Colors.Accent
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val min = valueRange.start
    val max = valueRange.endInclusive.coerceAtLeast(min + 0.001f)
    val span = max - min
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var lastHapticTick by remember(title) { mutableIntStateOf(((value - min) / stepSize).roundToInt()) }

    val fraction = ((value - min) / span).coerceIn(0f, 1f)

    fun updateFromFraction(rawFraction: Float) {
        val clamped = rawFraction.coerceIn(0f, 1f)
        val rawVal = min + clamped * span
        val stepped = if (stepSize > 0f) {
            min + (((rawVal - min) / stepSize).roundToInt() * stepSize)
        } else {
            rawVal
        }
        val finalVal = stepped.coerceIn(min, max)
        val tick = if (stepSize > 0f) ((finalVal - min) / stepSize).roundToInt() else (clamped * 20).roundToInt()
        if (tick != lastHapticTick) {
            lastHapticTick = tick
            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
        }
        onValueChange(finalVal)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = KinetixTokens.Colors.TextPrimary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(min, max, stepSize) {
                    detectTapGestures { offset ->
                        updateFromFraction(offset.x / trackWidthPx)
                    }
                }
                .pointerInput(min, max, stepSize) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        updateFromFraction(change.position.x / trackWidthPx)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val thumbRadius = 13.dp
            val thumbPx = with(LocalDensity.current) { thumbRadius.toPx() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackH = 4.dp.toPx()
                val usableW = (size.width - thumbPx * 2f).coerceAtLeast(1f)
                val centerY = size.height / 2f
                val thumbX = thumbPx + usableW * fraction

                // Track background
                drawLine(
                    color = KinetixTokens.Colors.Separator,
                    start = Offset(thumbPx, centerY),
                    end = Offset(size.width - thumbPx, centerY),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round
                )
                // Active track
                drawLine(
                    color = accentColor,
                    start = Offset(thumbPx, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round
                )
                // Flat crisp circular white iOS thumb
                drawCircle(
                    color = KinetixTokens.Colors.TextPrimary,
                    radius = thumbPx,
                    center = Offset(thumbX, centerY)
                )
            }
        }
    }
}

/**
 * Compact Apple-style EmptyState: icon + one concise line + optional single action button.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    accentColor: Color = KinetixTokens.Colors.TextSecondary,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(KinetixTokens.Colors.Surface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = KinetixTokens.Colors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Surface(
                onClick = onAction,
                shape = KinetixTokens.Radius.PillShape,
                color = KinetixTokens.Colors.AccentSoft,
                modifier = Modifier.height(36.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = KinetixTokens.Colors.Accent
                    )
                }
            }
        }
    }
}

/**
 * High-contrast pill StatChip for muscle groups and volume statuses.
 */
@Composable
fun StatChip(
    text: String,
    foregroundColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = KinetixTokens.Radius.PillShape,
        color = backgroundColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = foregroundColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Collapsible iOS Large Title header synced cleanly to LazyListState scroll position.
 */
@Composable
fun AppleLargeTitleHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = KinetixTokens.Colors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing
            )
        }
    }
}

/**
 * Compact blurred centered iOS title bar that fades in when the list scrolls past the large title.
 */
@Composable
fun AppleCollapsedNavBar(
    title: String,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val reduceMotion = rememberReduceAnimations()
    val showCollapsed by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 70
        }
    }
    AnimatedVisibility(
        visible = showCollapsed,
        enter = fadeIn(KinetixTokens.Motion.tabFadeTween(reduceMotion)),
        exit = fadeOut(KinetixTokens.Motion.tabFadeTween(reduceMotion)),
        modifier = modifier
    ) {
        GlassSurface(
            shape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = KinetixTokens.Colors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )
                if (trailing != null) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                        content = trailing
                    )
                }
            }
        }
    }
}

/**
 * GPU-only opacity pulse shimmer skeleton for network fetches (no blank loading screen).
 */
@Composable
fun ShimmerListPlaceholder(
    rowCount: Int = 3,
    modifier: Modifier = Modifier
) {
    val reduceMotion = rememberReduceAnimations()
    val alpha = if (reduceMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        val anim by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(750, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "shimmerAlpha"
        )
        anim
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(rowCount) {
            Card(contentPadding = 14.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(16.dp)
                        .graphicsLayer { this.alpha = alpha }
                        .clip(RoundedCornerShape(6.dp))
                        .background(KinetixTokens.Colors.Surface2)
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(12.dp)
                        .graphicsLayer { this.alpha = alpha }
                        .clip(RoundedCornerShape(6.dp))
                        .background(KinetixTokens.Colors.Surface2)
                )
            }
        }
    }
}

/**
 * Subtle floating pill toast ("Saved") for instant auto-save confirmation.
 */
@Composable
fun AppleSavedToast(
    visible: Boolean,
    message: String = "Saved",
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        Surface(
            shape = KinetixTokens.Radius.PillShape,
            color = KinetixTokens.Colors.Surface2,
            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = KinetixTokens.Colors.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelLarge,
                    color = KinetixTokens.Colors.TextPrimary
                )
            }
        }
    }
}

/**
 * Proper Title-Case helper for display names (e.g. "rajat" -> "Rajat").
 */
fun formatPossessiveProfileTitle(rawName: String): String {
    val clean = rawName.trim().ifBlank { "Athlete" }
    val capitalized = clean.split(Regex("\\s+")).joinToString(" ") { word ->
        word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
    }
    return if (capitalized.endsWith("s", ignoreCase = true)) {
        "$capitalized' Profile"
    } else {
        "$capitalized's Profile"
    }
}
