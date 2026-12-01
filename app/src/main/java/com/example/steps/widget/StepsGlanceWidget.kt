package com.example.steps.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.water.widget.LogWaterWidgetAction
import com.example.water.widget.WaterWidgetDataLoader
import com.example.water.widget.WaterWidgetSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

class StepsGlanceWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val (initialSnapshot, initialWaterSnapshot) = withContext(Dispatchers.IO) {
            StepsWidgetDataLoader.loadSnapshot(appContext) to WaterWidgetDataLoader.loadSnapshot(appContext)
        }

        provideContent {
            val revision = currentState<Preferences>()[KEY_REVISION] ?: 0L
            val todayEpoch = remember(revision) { LocalDate.now().toEpochDay() }

            var latestSnapshot by remember { mutableStateOf(initialSnapshot) }
            val snapshot by produceState(
                initialValue = latestSnapshot,
                key1 = todayEpoch,
                key2 = revision
            ) {
                StepsWidgetDataLoader.observeSnapshot(appContext, todayEpoch).collect { fresh ->
                    latestSnapshot = fresh
                    value = fresh
                }
            }

            var latestWaterSnapshot by remember { mutableStateOf(initialWaterSnapshot) }
            val waterSnapshot by produceState(
                initialValue = latestWaterSnapshot,
                key1 = todayEpoch,
                key2 = revision
            ) {
                WaterWidgetDataLoader.observeSnapshot(appContext, todayEpoch).collect { fresh ->
                    latestWaterSnapshot = fresh
                    value = fresh
                }
            }

            val density = remember {
                min(appContext.resources.displayMetrics.density, 2.5f).coerceAtLeast(1.5f)
            }
            val ringPx = remember(density) { (84f * density).roundToInt().coerceIn(96, 220) }
            val ringBitmap = remember(snapshot.progress, snapshot.ringColor, ringPx) {
                StepsWidgetRingRenderer.renderRingBitmap(
                    progress = snapshot.progress,
                    baseColorArgb = snapshot.ringColor.base.toArgb(),
                    sizePx = ringPx
                )
            }
            val waterRingBitmap = remember(waterSnapshot.progress, waterSnapshot.ringColor, ringPx) {
                StepsWidgetRingRenderer.renderRingBitmap(
                    progress = waterSnapshot.progress,
                    baseColorArgb = waterSnapshot.ringColor.base.toArgb(),
                    sizePx = ringPx
                )
            }

            GlanceTheme {
                StepsWidgetRoot(
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    waterSnapshot = waterSnapshot,
                    waterRingBitmap = waterRingBitmap
                )
            }
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        val fallback = RemoteViews(context.packageName, R.layout.steps_widget_initial)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    companion object {
        val KEY_REVISION = longPreferencesKey("widget_revision")

        private val CardSurface = Color(0xFF1C1C1E)
        private val ControlSurface = Color(0xFF2C2C2E)
        private val SeparatorColor = Color(0xFF38383A)
        private val TextPrimary = Color(0xFFFFFFFF)
        private val TextSecondary = Color(0xFF98989D)
        private val TextMuted = Color(0xFFD1D1D6)
    }

    @Composable
    private fun StepsWidgetRoot(
        snapshot: StepsWidgetSnapshot,
        ringBitmap: Bitmap,
        waterSnapshot: WaterWidgetSnapshot,
        waterRingBitmap: Bitmap
    ) {
        val size = LocalSize.current
        val w = size.width
        val h = size.height
        val cornerDp = (min(w.value, h.value) * 0.20f).coerceIn(16f, 26f).dp

        val containerModifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(CardSurface)
            .let { mod ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    mod.cornerRadius(android.R.dimen.system_app_widget_background_radius)
                } else {
                    mod.cornerRadius(cornerDp)
                }
            }
            .clickable(actionStartActivity<MainActivity>())

        val isMicroRingsOnly =
            (w < 175.dp && h < 115.dp) ||
                (w < 115.dp && h < 150.dp) ||
                (h < 78.dp && w < 220.dp)

        when {
            isMicroRingsOnly -> {
                MicroDualRingsLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    waterSnapshot = waterSnapshot,
                    waterRingBitmap = waterRingBitmap,
                    modifier = containerModifier
                )
            }
            h < 130.dp -> {
                WideStripStepsLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    waterSnapshot = waterSnapshot,
                    waterRingBitmap = waterRingBitmap,
                    modifier = containerModifier
                )
            }
            w < 175.dp -> {
                TallColumnStepsLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    waterSnapshot = waterSnapshot,
                    waterRingBitmap = waterRingBitmap,
                    modifier = containerModifier
                )
            }
            h < 175.dp -> {
                MediumGridStepsLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    waterSnapshot = waterSnapshot,
                    waterRingBitmap = waterRingBitmap,
                    modifier = containerModifier
                )
            }
            else -> {
                LargeStepsLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    waterSnapshot = waterSnapshot,
                    waterRingBitmap = waterRingBitmap,
                    modifier = containerModifier
                )
            }
        }
    }

    /**
     * Smallest possible molded state (1x1 or micro strip): displays just both activity rings cleanly.
     */
    @Composable
    private fun MicroDualRingsLayout(
        width: Dp,
        height: Dp,
        snapshot: StepsWidgetSnapshot,
        ringBitmap: Bitmap,
        waterSnapshot: WaterWidgetSnapshot,
        waterRingBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val minDim = min(width.value, height.value)
        val pad = (minDim * 0.10f).coerceIn(5f, 12f).dp
        val gap = (minDim * 0.08f).coerceIn(4f, 10f).dp
        val horizontal = width >= height * 0.85f

        val ringSize = if (horizontal) {
            min((width.value - pad.value * 2f - gap.value) / 2f, height.value - pad.value * 2f)
                .coerceIn(22f, 96f).dp
        } else {
            min(width.value - pad.value * 2f, (height.value - pad.value * 2f - gap.value) / 2f)
                .coerceIn(22f, 96f).dp
        }
        val iconSize = (ringSize.value * 0.36f).coerceIn(10f, 24f).dp

        if (horizontal) {
            Row(
                modifier = modifier.padding(pad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StepRingBadge(
                    ringBitmap = ringBitmap,
                    ringColor = snapshot.ringColor.base,
                    ringSize = ringSize,
                    iconSize = iconSize
                )
                Spacer(GlanceModifier.width(gap))
                WaterRingBadge(
                    ringBitmap = waterRingBitmap,
                    ringColor = waterSnapshot.ringColor.base,
                    ringSize = ringSize,
                    iconSize = iconSize
                )
            }
        } else {
            Column(
                modifier = modifier.padding(pad),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StepRingBadge(
                    ringBitmap = ringBitmap,
                    ringColor = snapshot.ringColor.base,
                    ringSize = ringSize,
                    iconSize = iconSize
                )
                Spacer(GlanceModifier.height(gap))
                WaterRingBadge(
                    ringBitmap = waterRingBitmap,
                    ringColor = waterSnapshot.ringColor.base,
                    ringSize = ringSize,
                    iconSize = iconSize
                )
            }
        }
    }

    /**
     * Wide short strips (2x1 wide, 3x1, 4x1, 5x1): Steps & Water arranged side-by-side cleanly.
     */
    @Composable
    private fun WideStripStepsLayout(
        width: Dp,
        height: Dp,
        snapshot: StepsWidgetSnapshot,
        ringBitmap: Bitmap,
        waterSnapshot: WaterWidgetSnapshot,
        waterRingBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val padH = (width.value * 0.045f).coerceIn(10f, 16f).dp
        val padV = (height.value * 0.11f).coerceIn(6f, 12f).dp
        val ringSize = (height - padV * 2).coerceIn(32.dp, 64.dp)
        val ringColor = snapshot.ringColor.base
        val waterColor = waterSnapshot.ringColor.base
        val formattedSteps = formatInteger(snapshot.stepsToday)
        val formattedWater = "${WaterWidgetSnapshot.formatInt(waterSnapshot.consumedMl)} ml"
        val showPercentInRing = ringSize >= 50.dp
        val showDetail = height >= 94.dp && width >= 250.dp
        val showWaterQuickAdd = width >= 285.dp
        val metricFont = if (width >= 240.dp) {
            (height.value * 0.21f).coerceIn(15f, 22f).sp
        } else {
            (height.value * 0.18f).coerceIn(13f, 17f).sp
        }

        Row(
            modifier = modifier.padding(horizontal = padH, vertical = padV),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showPercentInRing) {
                    StepRingWithPercent(
                        ringBitmap = ringBitmap,
                        ringColor = ringColor,
                        percent = snapshot.percentComplete,
                        ringSize = ringSize
                    )
                } else {
                    StepRingBadge(
                        ringBitmap = ringBitmap,
                        ringColor = ringColor,
                        ringSize = ringSize,
                        iconSize = (ringSize.value * 0.36f).dp
                    )
                }
                Spacer(GlanceModifier.width(8.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (snapshot.hasActivityPermission) "STEPS" else "ENABLE",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = formattedSteps,
                        style = TextStyle(
                            color = ColorProvider(TextPrimary),
                            fontSize = metricFont,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    if (showDetail) {
                        Text(
                            text = "/ ${formatInteger(snapshot.stepGoal.toLong())}",
                            style = TextStyle(
                                color = ColorProvider(TextMuted),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(GlanceModifier.width(8.dp))
            Box(
                modifier = GlanceModifier
                    .width(1.dp)
                    .height(ringSize * 0.85f)
                    .background(SeparatorColor)
            ) {}
            Spacer(GlanceModifier.width(8.dp))

            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showPercentInRing) {
                    WaterRingWithPercent(
                        ringBitmap = waterRingBitmap,
                        ringColor = waterColor,
                        percent = waterSnapshot.percentComplete,
                        ringSize = ringSize
                    )
                } else {
                    WaterRingBadge(
                        ringBitmap = waterRingBitmap,
                        ringColor = waterColor,
                        ringSize = ringSize,
                        iconSize = (ringSize.value * 0.36f).dp
                    )
                }
                Spacer(GlanceModifier.width(8.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "WATER",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = formattedWater,
                        style = TextStyle(
                            color = ColorProvider(TextPrimary),
                            fontSize = (metricFont.value - 1f).coerceAtLeast(13f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    if (showDetail) {
                        val rem = if (waterSnapshot.remainingMl == 0) {
                            "Goal hit"
                        } else {
                            "${WaterWidgetSnapshot.formatInt(waterSnapshot.remainingMl)} left"
                        }
                        Text(
                            text = rem,
                            style = TextStyle(
                                color = ColorProvider(waterColor),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
                if (showWaterQuickAdd) {
                    Spacer(GlanceModifier.width(6.dp))
                    WaterQuickAddChip(
                        label = "+250",
                        amountMl = 250,
                        ringColor = waterColor,
                        modifier = GlanceModifier.width(44.dp).height(28.dp)
                    )
                }
            }
        }
    }

    /**
     * Tall narrow columns (1x2, 1x3, 1x4): Steps stacked above Water cleanly.
     */
    @Composable
    private fun TallColumnStepsLayout(
        width: Dp,
        height: Dp,
        snapshot: StepsWidgetSnapshot,
        ringBitmap: Bitmap,
        waterSnapshot: WaterWidgetSnapshot,
        waterRingBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val pad = (width.value * 0.09f).coerceIn(8f, 14f).dp
        val ringColor = snapshot.ringColor.base
        val waterColor = waterSnapshot.ringColor.base
        val ringSize = min((width.value - pad.value * 2f) * 0.58f, (height.value - pad.value * 2f) * 0.27f)
            .coerceIn(34f, 66f).dp
        val showPercent = ringSize >= 48.dp
        val showGoals = height >= 205.dp
        val showQuickAdd = height >= 185.dp
        val valueFont = (width.value * 0.145f).coerceIn(15f, 22f).sp

        Column(
            modifier = modifier.padding(pad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (showPercent) {
                    StepRingWithPercent(
                        ringBitmap = ringBitmap,
                        ringColor = ringColor,
                        percent = snapshot.percentComplete,
                        ringSize = ringSize
                    )
                } else {
                    StepRingBadge(
                        ringBitmap = ringBitmap,
                        ringColor = ringColor,
                        ringSize = ringSize,
                        iconSize = (ringSize.value * 0.36f).dp
                    )
                }
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = formatInteger(snapshot.stepsToday),
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = valueFont,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                if (showGoals) {
                    Text(
                        text = "/ ${formatInteger(snapshot.stepGoal.toLong())}",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }

            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SeparatorColor)
            ) {}

            Column(
                modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (showPercent) {
                    WaterRingWithPercent(
                        ringBitmap = waterRingBitmap,
                        ringColor = waterColor,
                        percent = waterSnapshot.percentComplete,
                        ringSize = ringSize
                    )
                } else {
                    WaterRingBadge(
                        ringBitmap = waterRingBitmap,
                        ringColor = waterColor,
                        ringSize = ringSize,
                        iconSize = (ringSize.value * 0.36f).dp
                    )
                }
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = "${WaterWidgetSnapshot.formatInt(waterSnapshot.consumedMl)} ml",
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = (valueFont.value - 1f).coerceAtLeast(14f).sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                if (showGoals) {
                    val status = if (waterSnapshot.remainingMl == 0) {
                        "Goal hit!"
                    } else {
                        "${WaterWidgetSnapshot.formatInt(waterSnapshot.remainingMl)} left"
                    }
                    Text(
                        text = status,
                        style = TextStyle(
                            color = ColorProvider(waterColor),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                if (showQuickAdd) {
                    Spacer(GlanceModifier.height(4.dp))
                    WaterQuickAddChip(
                        label = "+250 ml",
                        amountMl = 250,
                        ringColor = waterColor,
                        modifier = GlanceModifier.fillMaxWidth().height(26.dp)
                    )
                }
            }
        }
    }

    /**
     * Compact-to-medium box (e.g. 2x2, 3x2): two tidy horizontal rows inside the grid.
     */
    @Composable
    private fun MediumGridStepsLayout(
        width: Dp,
        height: Dp,
        snapshot: StepsWidgetSnapshot,
        ringBitmap: Bitmap,
        waterSnapshot: WaterWidgetSnapshot,
        waterRingBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val pad = 12.dp
        val ringColor = snapshot.ringColor.base
        val waterColor = waterSnapshot.ringColor.base
        val ringSize = ((height.value - 32f) * 0.42f).coerceIn(36f, 50f).dp
        val showMultiWater = width >= 295.dp
        val showGoalText = width >= 230.dp
        val stepsFont = if (width >= 220.dp) 20.sp else 17.sp
        val waterFont = if (width >= 220.dp) 18.sp else 15.sp

        Column(
            modifier = modifier.padding(pad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepRingBadge(
                    ringBitmap = ringBitmap,
                    ringColor = ringColor,
                    ringSize = ringSize,
                    iconSize = (ringSize.value * 0.35f).dp
                )
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (snapshot.hasActivityPermission) "STEPS · ${snapshot.percentComplete}%" else "TAP TO ENABLE",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formatInteger(snapshot.stepsToday),
                            style = TextStyle(
                                color = ColorProvider(TextPrimary),
                                fontSize = stepsFont,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (showGoalText) {
                            Spacer(GlanceModifier.width(4.dp))
                            Text(
                                text = "/ ${formatInteger(snapshot.stepGoal.toLong())}",
                                style = TextStyle(
                                    color = ColorProvider(TextSecondary),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = GlanceModifier.padding(bottom = 2.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
                RefreshIconPill(size = 24.dp, iconSize = 13.dp)
            }

            Spacer(GlanceModifier.height(4.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SeparatorColor)
            ) {}
            Spacer(GlanceModifier.height(4.dp))

            Row(
                modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WaterRingBadge(
                    ringBitmap = waterRingBitmap,
                    ringColor = waterColor,
                    ringSize = ringSize,
                    iconSize = (ringSize.value * 0.35f).dp
                )
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "WATER · ${waterSnapshot.percentComplete}%",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${WaterWidgetSnapshot.formatInt(waterSnapshot.consumedMl)} ml",
                            style = TextStyle(
                                color = ColorProvider(TextPrimary),
                                fontSize = waterFont,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        if (showGoalText) {
                            Spacer(GlanceModifier.width(4.dp))
                            Text(
                                text = "/ ${WaterWidgetSnapshot.formatInt(waterSnapshot.targetMl)}",
                                style = TextStyle(
                                    color = ColorProvider(TextSecondary),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = GlanceModifier.padding(bottom = 2.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
                if (showMultiWater) {
                    WaterQuickAddChip(
                        label = "+150",
                        amountMl = 150,
                        ringColor = waterColor,
                        modifier = GlanceModifier.width(42.dp).height(28.dp)
                    )
                    Spacer(GlanceModifier.width(4.dp))
                    WaterQuickAddChip(
                        label = "+250",
                        amountMl = 250,
                        ringColor = waterColor,
                        modifier = GlanceModifier.width(42.dp).height(28.dp)
                    )
                } else {
                    WaterQuickAddChip(
                        label = "+250",
                        amountMl = 250,
                        ringColor = waterColor,
                        modifier = GlanceModifier.width(42.dp).height(28.dp)
                    )
                }
            }
        }
    }

    /**
     * Large & extra-large dynamic layout (3x2+, 3x3, 4x2, 4x3, 4x4, 5x3): scales proportionally.
     */
    @Composable
    private fun LargeStepsLayout(
        width: Dp,
        height: Dp,
        snapshot: StepsWidgetSnapshot,
        ringBitmap: Bitmap,
        waterSnapshot: WaterWidgetSnapshot,
        waterRingBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val ringColor = snapshot.ringColor.base
        val waterColor = waterSnapshot.ringColor.base
        val formattedSteps = formatInteger(snapshot.stepsToday)
        val formattedGoal = formatInteger(snapshot.stepGoal.toLong())
        val kmText = String.format(Locale.getDefault(), "%.1f km", snapshot.distanceKm)
        val stepStatusText = when {
            !snapshot.hasActivityPermission -> "Tap to enable"
            snapshot.remainingSteps == 0L -> "Goal hit!"
            else -> "${formatInteger(snapshot.remainingSteps)} left"
        }

        val waterDrank = "${WaterWidgetSnapshot.formatInt(waterSnapshot.consumedMl)} ml"
        val waterGoal = "/ ${WaterWidgetSnapshot.formatInt(waterSnapshot.targetMl)} ml"
        val waterStatus = if (waterSnapshot.remainingMl == 0) {
            "Goal hit!"
        } else {
            "${WaterWidgetSnapshot.formatInt(waterSnapshot.remainingMl)} ml left"
        }

        val pad = (min(width.value, height.value) * 0.065f).coerceIn(12f, 18f).dp
        val ringSize = min(width.value * 0.24f, height.value * 0.28f).coerceIn(48f, 80f).dp
        val stepsFontSize = (height.value * 0.12f).coerceIn(20f, 30f).sp
        val waterFontSize = (height.value * 0.095f).coerceIn(17f, 24f).sp
        val pillHeight = (height.value * 0.135f).coerceIn(28f, 38f).dp
        val chipsBesideRing = width >= 245.dp
        val wideEnoughForMl = width >= 295.dp
        val showEncouragementBar = height >= 255.dp

        Column(
            modifier = modifier.padding(pad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepRingWithPercent(
                    ringBitmap = ringBitmap,
                    ringColor = ringColor,
                    percent = snapshot.percentComplete,
                    ringSize = ringSize
                )

                Spacer(GlanceModifier.width(12.dp))

                Column(modifier = GlanceModifier.defaultWeight()) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STEPS",
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.width(5.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(6.dp)
                                .cornerRadius(3.dp)
                                .background(ringColor)
                        ) {}
                        Spacer(GlanceModifier.width(4.dp))
                        Text(
                            text = snapshot.updatedLabel,
                            style = TextStyle(
                                color = ColorProvider(ringColor),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.defaultWeight())
                        RefreshIconPill(size = 26.dp, iconSize = 14.dp)
                    }

                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formattedSteps,
                            style = TextStyle(
                                color = ColorProvider(TextPrimary),
                                fontSize = stepsFontSize,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.width(5.dp))
                        Text(
                            text = "/ $formattedGoal",
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = GlanceModifier.padding(bottom = 4.dp),
                            maxLines = 1
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$kmText · ${snapshot.activeKcal} kcal",
                            style = TextStyle(
                                color = ColorProvider(TextMuted),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.width(5.dp))
                        Text(
                            text = "· $stepStatusText",
                            style = TextStyle(
                                color = ColorProvider(ringColor),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(GlanceModifier.height(10.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SeparatorColor)
            ) {}
            Spacer(GlanceModifier.height(10.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WaterRingWithPercent(
                    ringBitmap = waterRingBitmap,
                    ringColor = waterColor,
                    percent = waterSnapshot.percentComplete,
                    ringSize = ringSize
                )

                Spacer(GlanceModifier.width(12.dp))

                Column(modifier = GlanceModifier.defaultWeight()) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WATER",
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.defaultWeight())
                        Text(
                            text = waterStatus,
                            style = TextStyle(
                                color = ColorProvider(waterColor),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = waterDrank,
                            style = TextStyle(
                                color = ColorProvider(TextPrimary),
                                fontSize = waterFontSize,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.width(4.dp))
                        Text(
                            text = waterGoal,
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = GlanceModifier.padding(bottom = 2.dp),
                            maxLines = 1
                        )
                    }

                    if (chipsBesideRing) {
                        Spacer(GlanceModifier.height(6.dp))
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(150, 250, 500).forEachIndexed { idx, amount ->
                                if (idx > 0) Spacer(GlanceModifier.width(6.dp))
                                WaterQuickAddChip(
                                    label = if (wideEnoughForMl) "+$amount ml" else "+$amount",
                                    amountMl = amount,
                                    ringColor = waterColor,
                                    modifier = GlanceModifier.defaultWeight().height(pillHeight)
                                )
                            }
                        }
                    }
                }
            }

            if (!chipsBesideRing) {
                Spacer(GlanceModifier.height(8.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(150, 250, 500).forEachIndexed { idx, amount ->
                        if (idx > 0) Spacer(GlanceModifier.width(6.dp))
                        WaterQuickAddChip(
                            label = "+$amount ml",
                            amountMl = amount,
                            ringColor = waterColor,
                            modifier = GlanceModifier.defaultWeight().height(pillHeight)
                        )
                    }
                }
            }

            if (showEncouragementBar) {
                Spacer(GlanceModifier.height(10.dp))
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(12.dp)
                        .background(ControlSurface)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_water),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(ColorProvider(waterColor)),
                        modifier = GlanceModifier.size(14.dp)
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        text = waterSnapshot.encouragementMessage(),
                        style = TextStyle(
                            color = ColorProvider(TextPrimary),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }

    @Composable
    private fun StepRingBadge(
        ringBitmap: Bitmap,
        ringColor: Color,
        ringSize: Dp,
        iconSize: Dp
    ) {
        Box(
            modifier = GlanceModifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(ringBitmap),
                contentDescription = "Steps progress ring",
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.fillMaxSize()
            )
            Image(
                provider = ImageProvider(R.drawable.ic_widget_walk),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ColorProvider(ringColor)),
                modifier = GlanceModifier.size(iconSize)
            )
        }
    }

    @Composable
    private fun WaterRingBadge(
        ringBitmap: Bitmap,
        ringColor: Color,
        ringSize: Dp,
        iconSize: Dp
    ) {
        Box(
            modifier = GlanceModifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(ringBitmap),
                contentDescription = "Water intake ring",
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.fillMaxSize()
            )
            Image(
                provider = ImageProvider(R.drawable.ic_widget_water),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ColorProvider(ringColor)),
                modifier = GlanceModifier.size(iconSize)
            )
        }
    }

    @Composable
    private fun StepRingWithPercent(
        ringBitmap: Bitmap,
        ringColor: Color,
        percent: Int,
        ringSize: Dp
    ) {
        val iconDp = (ringSize.value * 0.25f).coerceIn(11f, 18f).dp
        val pctSp = (ringSize.value * 0.17f).coerceIn(9f, 13f).sp
        Box(
            modifier = GlanceModifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(ringBitmap),
                contentDescription = "Steps progress $percent percent",
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.fillMaxSize()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_walk),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(ColorProvider(ringColor)),
                    modifier = GlanceModifier.size(iconDp)
                )
                Text(
                    text = "$percent%",
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = pctSp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    private fun WaterRingWithPercent(
        ringBitmap: Bitmap,
        ringColor: Color,
        percent: Int,
        ringSize: Dp
    ) {
        val iconDp = (ringSize.value * 0.24f).coerceIn(11f, 18f).dp
        val pctSp = (ringSize.value * 0.17f).coerceIn(9f, 13f).sp
        Box(
            modifier = GlanceModifier.size(ringSize),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(ringBitmap),
                contentDescription = "Hydration progress $percent percent",
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.fillMaxSize()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_water),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(ColorProvider(ringColor)),
                    modifier = GlanceModifier.size(iconDp)
                )
                Text(
                    text = "$percent%",
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = pctSp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    private fun WaterQuickAddChip(
        label: String,
        amountMl: Int,
        ringColor: Color,
        modifier: GlanceModifier = GlanceModifier
    ) {
        Box(
            modifier = modifier
                .cornerRadius(10.dp)
                .background(ControlSurface)
                .clickable(
                    actionRunCallback<LogWaterWidgetAction>(
                        actionParametersOf(LogWaterWidgetAction.AMOUNT_ML_KEY to amountMl)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TextStyle(
                    color = ColorProvider(ringColor),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }

    @Composable
    private fun RefreshIconPill(
        size: Dp,
        iconSize: Dp
    ) {
        Box(
            modifier = GlanceModifier
                .size(size)
                .cornerRadius(size / 2)
                .background(ControlSurface)
                .clickable(actionRunCallback<RefreshStepsAction>()),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = "Sync live steps",
                colorFilter = ColorFilter.tint(ColorProvider(TextMuted)),
                modifier = GlanceModifier.size(iconSize)
            )
        }
    }

    private fun formatInteger(value: Long): String =
        NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)
}
