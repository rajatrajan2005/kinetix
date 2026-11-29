package com.example.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.theme.rememberReduceAnimations
import com.example.ui.theme.rememberReduceTransparency
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Immutable
data class AppleContextMenuItem(
    val label: String,
    val icon: ImageVector,
    val isDestructive: Boolean = false,
    val testTag: String? = null,
    val onClick: () -> Unit
)

@Immutable
data class AppleContextMenuGroup(
    val items: List<AppleContextMenuItem>
)

/**
 * Apple iOS-style circular ellipsis button:
 * - 32dp visible circle (#2C2C2E, borderless), 44dp+ hit target
 * - Outlined ellipsis icon 20dp (#8E8E93 idle, #FFFFFF pressed)
 * - 0.94f spring press scale + haptic tick
 */
@Composable
fun AppleEllipsisTrigger(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "More options",
    onBoundsChanged: ((Rect) -> Unit)? = null
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by sourcePressed(interactionSource)

    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) KinetixTokens.Motion.TRIGGER_PRESS_SCALE else 1f,
        animationSpec = KinetixTokens.Motion.pressSpring(reduceMotion),
        label = "ellipsisPressScale"
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .onGloballyPositioned { coords ->
                onBoundsChanged?.invoke(coords.boundsInWindow())
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                }
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(CircleShape)
                .background(KinetixTokens.Colors.Surface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MoreHoriz,
                contentDescription = null,
                tint = if (pressed) KinetixTokens.Colors.TextPrimary else KinetixTokens.Colors.EllipsisIdle,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun sourcePressed(interactionSource: MutableInteractionSource) =
    interactionSource.collectIsPressedAsState()

/**
 * Apple iOS-style floating Context Menu rendered in a window Popup:
 * - Translucent glass fill rgba(44,44,46,0.80) (solid Surface2 under Reduce Transparency)
 * - 16dp corner radius, 1dp top edge highlight rgba(255,255,255,0.12), 16dp shadow
 * - 44dp min row height, 20dp leading icon, 17sp label, 1dp #38383A separators
 * - Grouped sections with thicker divider band, destructive red (#FF453A) bottom group
 * - Anchored near trigger corner, auto-flips above when near bottom edge, never overflows
 * - Spring scale 0.85 -> 1f + fade on open (~220ms), 120ms close, 150ms fade in Reduce Motion
 */
@Composable
fun AppleContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchorBoundsInWindow: Rect?,
    groups: List<AppleContextMenuGroup>,
    modifier: Modifier = Modifier
) {
    val nonEmptyGroups = remember(groups) { groups.filter { it.items.isNotEmpty() } }
    if (nonEmptyGroups.isEmpty()) return

    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val reduceMotion = rememberReduceAnimations()
    val reduceTransparency = rememberReduceTransparency()

    var keepMounted by remember { mutableStateOf(expanded) }
    var animateToOpen by remember { mutableStateOf(expanded) }

    LaunchedEffect(expanded) {
        if (expanded) {
            keepMounted = true
            animateToOpen = true
            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
        } else if (keepMounted) {
            animateToOpen = false
            delay(
                if (reduceMotion) KinetixTokens.Motion.REDUCE_MOTION_FADE_MS.toLong()
                else KinetixTokens.Motion.CONTEXT_MENU_CLOSE_MS.toLong()
            )
            keepMounted = false
        }
    }

    if (!keepMounted) return

    val openProgress by animateFloatAsState(
        targetValue = if (animateToOpen) 1f else 0f,
        animationSpec = if (animateToOpen) {
            KinetixTokens.Motion.contextMenuOpenSpring(reduceMotion)
        } else {
            tween(
                durationMillis = if (reduceMotion) {
                    KinetixTokens.Motion.REDUCE_MOTION_FADE_MS
                } else {
                    KinetixTokens.Motion.CONTEXT_MENU_CLOSE_MS
                }
            )
        },
        label = "contextMenuOpen"
    )

    val menuSurfaceColor = if (reduceTransparency) {
        KinetixTokens.Colors.Surface2
    } else {
        KinetixTokens.Colors.ContextMenuGlass
    }

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset.Zero,
        onDismissRequest = { if (expanded) onDismissRequest() },
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            clippingEnabled = false
        )
    ) {
        val density = LocalDensity.current
        var popupOriginInWindow by remember { mutableStateOf(Offset.Zero) }
        var measuredMenuHeightPx by remember { mutableIntStateOf(0) }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    popupOriginInWindow = coords.positionInWindow()
                }
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }
            val containerHeightPx = with(density) { maxHeight.toPx() }
            val marginPx = with(density) { 12.dp.toPx() }
            val gapPx = with(density) { 6.dp.toPx() }
            val menuWidthDp = minOf(238.dp, maxWidth - 24.dp)
            val menuWidthPx = with(density) { menuWidthDp.toPx() }

            val totalItemCount = nonEmptyGroups.sumOf { it.items.size }
            val groupGapsCount = (nonEmptyGroups.size - 1).coerceAtLeast(0)
            val estimatedHeightPx = with(density) {
                (totalItemCount * 44.dp.toPx()) + (groupGapsCount * 6.dp.toPx())
            }
            val effectiveHeightPx = if (measuredMenuHeightPx > 0) measuredMenuHeightPx.toFloat() else estimatedHeightPx

            val localAnchor = anchorBoundsInWindow?.translate(-popupOriginInWindow.x, -popupOriginInWindow.y)
            val anchorRightX = localAnchor?.right ?: (containerWidthPx - marginPx)
            val anchorTopY = localAnchor?.top ?: (containerHeightPx * 0.25f)
            val anchorBottomY = localAnchor?.bottom ?: (containerHeightPx * 0.25f)

            val menuX = (anchorRightX - menuWidthPx)
                .coerceIn(marginPx, (containerWidthPx - menuWidthPx - marginPx).coerceAtLeast(marginPx))

            val fitsBelow = anchorBottomY + gapPx + effectiveHeightPx <= containerHeightPx - marginPx
            val menuY = if (fitsBelow) {
                anchorBottomY + gapPx
            } else {
                (anchorTopY - gapPx - effectiveHeightPx).coerceAtLeast(marginPx)
            }

            val menuScale = if (reduceMotion) 1f else 0.85f + (0.15f * openProgress)
            val menuAlpha = openProgress.coerceIn(0f, 1f)
            val origin = TransformOrigin(
                pivotFractionX = 1f,
                pivotFractionY = if (fitsBelow) 0f else 1f
            )

            // Dimmed background scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = menuAlpha }
                    .background(KinetixTokens.Colors.ContextMenuScrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (expanded) onDismissRequest()
                    }
            )

            Surface(
                modifier = Modifier
                    .offset { IntOffset(menuX.roundToInt(), menuY.roundToInt()) }
                    .width(menuWidthDp)
                    .onSizeChanged { measuredMenuHeightPx = it.height }
                    .graphicsLayer {
                        scaleX = menuScale
                        scaleY = menuScale
                        alpha = menuAlpha
                        transformOrigin = origin
                    }
                    .testTag("apple_context_menu"),
                shape = KinetixTokens.Radius.ContextMenuShape,
                color = menuSurfaceColor,
                shadowElevation = if (reduceTransparency) 4.dp else 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            drawContent()
                            drawLine(
                                color = KinetixTokens.Colors.ContextMenuHighlight,
                                start = Offset(12.dp.toPx(), 0.5.dp.toPx()),
                                end = Offset(size.width - 12.dp.toPx(), 0.5.dp.toPx()),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                ) {
                    nonEmptyGroups.forEachIndexed { groupIdx, group ->
                        if (groupIdx > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .background(Color.Black.copy(alpha = 0.24f))
                            )
                        }
                        group.items.forEachIndexed { itemIdx, item ->
                            if (itemIdx > 0) {
                                HorizontalDivider(
                                    thickness = KinetixTokens.Spacing.SeparatorWidth,
                                    color = KinetixTokens.Colors.Separator
                                )
                            }
                            AppleContextMenuRow(
                                item = item,
                                onSelect = {
                                    view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                                    onDismissRequest()
                                    item.onClick()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleContextMenuRow(
    item: AppleContextMenuItem,
    onSelect: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val tint = if (item.isDestructive) KinetixTokens.Colors.Destructive else KinetixTokens.Colors.TextPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(if (pressed) KinetixTokens.Colors.ContextMenuPressed else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onSelect
            )
            .padding(horizontal = 16.dp)
            .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 17.sp,
                fontWeight = if (item.isDestructive) FontWeight.Medium else FontWeight.Normal
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
