package com.example.water.widget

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
import com.example.steps.widget.StepsWidgetRingRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToInt

class WaterGlanceWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val initialSnapshot = withContext(Dispatchers.IO) {
            WaterWidgetDataLoader.loadSnapshot(appContext)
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
                WaterWidgetDataLoader.observeSnapshot(appContext, todayEpoch).collect { fresh ->
                    latestSnapshot = fresh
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

            GlanceTheme {
                WaterWidgetRoot(
                    snapshot = snapshot,
                    ringBitmap = ringBitmap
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
        val fallback = RemoteViews(context.packageName, R.layout.water_widget_initial)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    companion object {
        val KEY_REVISION = longPreferencesKey("widget_revision")

        private val CardSurface = Color(0xFF1C1C1E)
        private val ControlSurface = Color(0xFF2C2C2E)
        private val TextPrimary = Color(0xFFFFFFFF)
        private val TextSecondary = Color(0xFF98989D)
        private val TextMuted = Color(0xFFD1D1D6)
    }

    @Composable
    private fun WaterWidgetRoot(
        snapshot: WaterWidgetSnapshot,
        ringBitmap: Bitmap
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

        val isTinyRingOnly =
            (w < 130.dp && h < 115.dp) ||
                (w < 100.dp && h < 145.dp) ||
                (h < 76.dp && w < 145.dp)

        when {
            isTinyRingOnly -> {
                TinyWaterRingLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    modifier = containerModifier
                )
            }
            h < 125.dp -> {
                WideStripWaterLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    modifier = containerModifier
                )
            }
            w < 175.dp -> {
                TallOrCompactWaterLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    modifier = containerModifier
                )
            }
            h < 175.dp -> {
                MediumWaterLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    modifier = containerModifier
                )
            }
            else -> {
                LargeWaterLayout(
                    width = w,
                    height = h,
                    snapshot = snapshot,
                    ringBitmap = ringBitmap,
                    modifier = containerModifier
                )
            }
        }
    }

    @Composable
    private fun TinyWaterRingLayout(
        width: Dp,
        height: Dp,
        snapshot: WaterWidgetSnapshot,
        ringBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val minDim = min(width.value, height.value)
        val pad = (minDim * 0.12f).coerceIn(5f, 12f).dp
        val ringSize = (minDim - pad.value * 2f).coerceIn(28f, 92f).dp
        val ringColor = snapshot.ringColor.base

        Box(
            modifier = modifier.padding(pad),
            contentAlignment = Alignment.Center
        ) {
            if (ringSize >= 56.dp) {
                WaterRingWithPercent(
                    ringBitmap = ringBitmap,
                    ringColor = ringColor,
                    percent = snapshot.percentComplete,
                    ringSize = ringSize
                )
            } else {
                WaterRingBadge(
                    ringBitmap = ringBitmap,
                    ringColor = ringColor,
                    ringSize = ringSize,
                    iconSize = (ringSize.value * 0.36f).coerceIn(11f, 24f).dp
                )
            }
        }
    }

    @Composable
    private fun WideStripWaterLayout(
        width: Dp,
        height: Dp,
        snapshot: WaterWidgetSnapshot,
        ringBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val ringColor = snapshot.ringColor.base
        val drankText = "${WaterWidgetSnapshot.formatInt(snapshot.consumedMl)} ml"
        val goalText = "/ ${WaterWidgetSnapshot.formatInt(snapshot.targetMl)} ml"
        val padH = (width.value * 0.045f).coerceIn(10f, 16f).dp
        val padV = (height.value * 0.11f).coerceIn(6f, 12f).dp
        val ringSize = (height - padV * 2).coerceIn(34.dp, 72.dp)
        val valueFont = (height.value * 0.23f).coerceIn(16f, 24f).sp
        val showThreePills = width >= 275.dp
        val showGoal = width >= 225.dp

        Row(
            modifier = modifier.padding(horizontal = padH, vertical = padV),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (ringSize >= 52.dp) {
                WaterRingWithPercent(
                    ringBitmap = ringBitmap,
                    ringColor = ringColor,
                    percent = snapshot.percentComplete,
                    ringSize = ringSize
                )
            } else {
                WaterRingBadge(
                    ringBitmap = ringBitmap,
                    ringColor = ringColor,
                    ringSize = ringSize,
                    iconSize = (ringSize.value * 0.36f).dp
                )
            }

            Spacer(GlanceModifier.width(10.dp))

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
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = drankText,
                        style = TextStyle(
                            color = ColorProvider(TextPrimary),
                            fontSize = valueFont,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    if (showGoal) {
                        Spacer(GlanceModifier.width(4.dp))
                        Text(
                            text = goalText,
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

            Spacer(GlanceModifier.width(8.dp))

            if (showThreePills) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    listOf(150, 250, 500).forEachIndexed { idx, amount ->
                        if (idx > 0) Spacer(GlanceModifier.width(5.dp))
                        WaterQuickAddPill(
                            label = "+$amount",
                            amountMl = amount,
                            ringColor = ringColor,
                            modifier = GlanceModifier.width(46.dp).height(30.dp)
                        )
                    }
                }
            } else {
                WaterQuickAddPill(
                    label = "+250",
                    amountMl = 250,
                    ringColor = ringColor,
                    modifier = GlanceModifier.width(52.dp).height(30.dp)
                )
            }
        }
    }

    @Composable
    private fun TallOrCompactWaterLayout(
        width: Dp,
        height: Dp,
        snapshot: WaterWidgetSnapshot,
        ringBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val ringColor = snapshot.ringColor.base
        val drankText = "${WaterWidgetSnapshot.formatInt(snapshot.consumedMl)} ml"
        val remainingText = if (snapshot.remainingMl == 0) {
            "Goal hit!"
        } else {
            "${WaterWidgetSnapshot.formatInt(snapshot.remainingMl)} left"
        }
        val pad = (min(width.value, height.value) * 0.09f).coerceIn(8f, 14f).dp
        val ringSize = min((width.value - pad.value * 2f) * 0.56f, (height.value - pad.value * 2f) * 0.36f)
            .coerceIn(36f, 68f).dp
        val showHeaderRow = width >= 115.dp
        val showTripleStack = height >= 210.dp && width >= 130.dp

        Column(
            modifier = modifier.padding(pad),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start
        ) {
            if (showHeaderRow) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WaterRingBadge(
                        ringBitmap = ringBitmap,
                        ringColor = ringColor,
                        ringSize = ringSize,
                        iconSize = (ringSize.value * 0.36f).dp
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Column(horizontalAlignment = Alignment.End) {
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
                            text = "${snapshot.percentComplete}%",
                            style = TextStyle(
                                color = ColorProvider(ringColor),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            } else {
                Box(
                    modifier = GlanceModifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    WaterRingWithPercent(
                        ringBitmap = ringBitmap,
                        ringColor = ringColor,
                        percent = snapshot.percentComplete,
                        ringSize = ringSize
                    )
                }
            }

            Spacer(GlanceModifier.defaultWeight())

            Text(
                text = drankText,
                style = TextStyle(
                    color = ColorProvider(TextPrimary),
                    fontSize = (width.value * 0.145f).coerceIn(16f, 22f).sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = remainingText,
                style = TextStyle(
                    color = ColorProvider(ringColor),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )

            Spacer(GlanceModifier.height(6.dp))

            if (showTripleStack) {
                WaterQuickAddPill(
                    label = "+250 ml",
                    amountMl = 250,
                    ringColor = ringColor,
                    modifier = GlanceModifier.fillMaxWidth().height(30.dp)
                )
                Spacer(GlanceModifier.height(5.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    WaterQuickAddPill(
                        label = "+150",
                        amountMl = 150,
                        ringColor = ringColor,
                        modifier = GlanceModifier.defaultWeight().height(28.dp)
                    )
                    Spacer(GlanceModifier.width(5.dp))
                    WaterQuickAddPill(
                        label = "+500",
                        amountMl = 500,
                        ringColor = ringColor,
                        modifier = GlanceModifier.defaultWeight().height(28.dp)
                    )
                }
            } else {
                WaterQuickAddPill(
                    label = "+250 ml",
                    amountMl = 250,
                    ringColor = ringColor,
                    modifier = GlanceModifier.fillMaxWidth().height(30.dp)
                )
            }
        }
    }

    @Composable
    private fun MediumWaterLayout(
        width: Dp,
        height: Dp,
        snapshot: WaterWidgetSnapshot,
        ringBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val ringColor = snapshot.ringColor.base
        val drankText = "${WaterWidgetSnapshot.formatInt(snapshot.consumedMl)} ml"
        val goalText = "/ ${WaterWidgetSnapshot.formatInt(snapshot.targetMl)} ml"
        val statusText = if (snapshot.remainingMl == 0) {
            "Goal hit!"
        } else {
            "${WaterWidgetSnapshot.formatInt(snapshot.remainingMl)} ml left"
        }
        val ringSize = min(width.value * 0.28f, height.value * 0.56f).coerceIn(54f, 78f).dp
        val padH = (width.value * 0.055f).coerceIn(12f, 18f).dp
        val padV = (height.value * 0.085f).coerceIn(10f, 16f).dp
        val showThreePills = width >= 225.dp
        val showGoal = width >= 210.dp
        val valueFont = if (width >= 210.dp) {
            (height.value * 0.16f).coerceIn(18f, 25f).sp
        } else {
            16.sp
        }

        Row(
            modifier = modifier.padding(horizontal = padH, vertical = padV),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WaterRingWithPercent(
                ringBitmap = ringBitmap,
                ringColor = ringColor,
                percent = snapshot.percentComplete,
                ringSize = ringSize
            )

            Spacer(GlanceModifier.width(12.dp))

            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "WATER",
                        style = TextStyle(
                            color = ColorProvider(TextSecondary),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Text(
                        text = statusText,
                        style = TextStyle(
                            color = ColorProvider(ringColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }

                Spacer(GlanceModifier.height(2.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = drankText,
                        style = TextStyle(
                            color = ColorProvider(TextPrimary),
                            fontSize = valueFont,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    if (showGoal) {
                        Spacer(GlanceModifier.width(4.dp))
                        Text(
                            text = goalText,
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = GlanceModifier.padding(bottom = 3.dp),
                            maxLines = 1
                        )
                    }
                }

                Spacer(GlanceModifier.height(8.dp))

                if (showThreePills) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WaterQuickAddPill(
                            label = "+150",
                            amountMl = 150,
                            ringColor = ringColor,
                            modifier = GlanceModifier.defaultWeight().height(32.dp)
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        WaterQuickAddPill(
                            label = "+250",
                            amountMl = 250,
                            ringColor = ringColor,
                            modifier = GlanceModifier.defaultWeight().height(32.dp)
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        WaterQuickAddPill(
                            label = "+500",
                            amountMl = 500,
                            ringColor = ringColor,
                            modifier = GlanceModifier.defaultWeight().height(32.dp)
                        )
                    }
                } else {
                    WaterQuickAddPill(
                        label = "+250 ml",
                        amountMl = 250,
                        ringColor = ringColor,
                        modifier = GlanceModifier.fillMaxWidth().height(32.dp)
                    )
                }
            }
        }
    }

    @Composable
    private fun LargeWaterLayout(
        width: Dp,
        height: Dp,
        snapshot: WaterWidgetSnapshot,
        ringBitmap: Bitmap,
        modifier: GlanceModifier
    ) {
        val ringColor = snapshot.ringColor.base
        val drankText = "${WaterWidgetSnapshot.formatInt(snapshot.consumedMl)} ml"
        val goalText = "/ ${WaterWidgetSnapshot.formatInt(snapshot.targetMl)} ml"
        val remainingText = if (snapshot.remainingMl == 0) {
            "Goal complete"
        } else {
            "${WaterWidgetSnapshot.formatInt(snapshot.remainingMl)} ml left"
        }
        val nextSip = snapshot.nextSipLabel()
        val pad = (min(width.value, height.value) * 0.065f).coerceIn(12f, 18f).dp
        val ringSize = min(width.value * 0.28f, height.value * 0.34f).coerceIn(60f, 88f).dp
        val valueFont = (height.value * 0.135f).coerceIn(22f, 30f).sp
        val pillHeight = (height.value * 0.155f).coerceIn(32f, 40f).dp
        val wideEnoughForMl = width >= 250.dp

        Column(
            modifier = modifier.padding(pad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WaterRingWithPercent(
                    ringBitmap = ringBitmap,
                    ringColor = ringColor,
                    percent = snapshot.percentComplete,
                    ringSize = ringSize
                )

                Spacer(GlanceModifier.width(14.dp))

                Column(modifier = GlanceModifier.defaultWeight()) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HYDRATION",
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(6.dp)
                                .cornerRadius(3.dp)
                                .background(ringColor)
                        ) {}
                        Spacer(GlanceModifier.defaultWeight())
                        Text(
                            text = remainingText,
                            style = TextStyle(
                                color = ColorProvider(ringColor),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(GlanceModifier.height(2.dp))

                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = drankText,
                            style = TextStyle(
                                color = ColorProvider(TextPrimary),
                                fontSize = valueFont,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            text = goalText,
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = GlanceModifier.padding(bottom = 3.dp),
                            maxLines = 1
                        )
                    }

                    if (nextSip != null) {
                        Spacer(GlanceModifier.height(2.dp))
                        Text(
                            text = nextSip,
                            style = TextStyle(
                                color = ColorProvider(TextMuted),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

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
                    colorFilter = ColorFilter.tint(ColorProvider(ringColor)),
                    modifier = GlanceModifier.size(14.dp)
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = snapshot.encouragementMessage(),
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }

            Spacer(GlanceModifier.height(10.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(150, 250, 500).forEachIndexed { idx, amount ->
                    if (idx > 0) Spacer(GlanceModifier.width(8.dp))
                    WaterQuickAddPill(
                        label = if (wideEnoughForMl) "+$amount ml" else "+$amount",
                        amountMl = amount,
                        ringColor = ringColor,
                        modifier = GlanceModifier.defaultWeight().height(pillHeight)
                    )
                }
            }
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
    private fun WaterRingWithPercent(
        ringBitmap: Bitmap,
        ringColor: Color,
        percent: Int,
        ringSize: Dp
    ) {
        val iconDp = (ringSize.value * 0.24f).coerceIn(11f, 18f).dp
        val pctSp = (ringSize.value * 0.16f).coerceIn(9f, 13f).sp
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
    private fun WaterQuickAddPill(
        label: String,
        amountMl: Int,
        ringColor: Color,
        modifier: GlanceModifier = GlanceModifier
    ) {
        Box(
            modifier = modifier
                .cornerRadius(12.dp)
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
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}
