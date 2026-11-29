package com.example.ui.theme

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Curated Apple dark-mode system palette for Activity Rings (all >= 3:1 contrast on #000 and #1C1C1E).
 * Excludes arbitrary free color pickers so neon/off-system shades cannot enter the theme.
 */
enum class AppleRingColor(
    val label: String,
    val base: Color
) {
    RED("Red", Color(0xFFFA114F)),         // 4.2:1 on #1C1C1E (Move red)
    ORANGE("Orange", Color(0xFFFF9F0A)),   // 8.3:1 on #1C1C1E
    YELLOW("Yellow", Color(0xFFFFD60A)),   // 12.5:1 on #1C1C1E
    GREEN("Green", Color(0xFFA6FF00)),     // 13.8:1 on #1C1C1E (Exercise green)
    EMERALD("Apple Green", Color(0xFF30D158)), // 8.5:1 on #1C1C1E
    MINT("Mint", Color(0xFF63E6E2)),       // 11.7:1 on #1C1C1E
    TEAL("Teal", Color(0xFF40C8E0)),       // 8.8:1 on #1C1C1E
    CYAN("Cyan", Color(0xFF1EEAEF)),       // 11.8:1 on #1C1C1E (Stand cyan)
    BLUE("Blue", Color(0xFF0A84FF)),       // 4.7:1 on #1C1C1E
    INDIGO("Indigo", Color(0xFF5E5CE6)),   // 3.4:1 on #1C1C1E
    PURPLE("Purple", Color(0xFFBF5AF2)),   // 4.8:1 on #1C1C1E
    PINK("Pink", Color(0xFFFF375F));       // 4.8:1 on #1C1C1E

    val track: Color get() = trackFor(isLightMode = false)

    fun trackFor(isLightMode: Boolean = false): Color =
        base.copy(alpha = if (isLightMode) 0.25f else 0.20f)

    // 12% lighter tint for the subtle start-of-arc gradient
    val arcStartTint: Color get() = lerp(base, Color.White, 0.12f)
}

@Immutable
data class RingColorConfig(
    val calories: AppleRingColor = AppleRingColor.RED,
    val protein: AppleRingColor = AppleRingColor.GREEN,
    val steps: AppleRingColor = AppleRingColor.EMERALD,
    val water: AppleRingColor = AppleRingColor.CYAN
)

/**
 * Unified Apple Fitness OLED Design Token System for Kinetix (Dark-Only OLED).
 *
 * Brand & Action Accent:
 * - Accent (#FA114F): Move Red remains the sole brand & interactive action color (buttons, tabs, toggles).
 * - Ring Colors: Distinct Apple dark-mode system colors strictly for rings, ring icons, and numeric readouts.
 *
 * Neutral & Surface Justification:
 * - Background (#000000): True OLED black base for zero light bleed and clean figure-ground contrast.
 * - Surface (#1C1C1E): Primary card elevation matching iOS secondarySystemGroupedBackground.
 * - Surface2 (#2C2C2E): Nested controls, text fields, and pressed rows clearly stepped from Surface.
 * - Surface3 (#3A3A3C): Tertiary raised pills, slider wells, and active nested chips.
 * - Separator (#38383A): Crisp 1dp hairline border separating grouped list rows and flat cards.
 * - TextPrimary (#FFFFFF): Primary copy and hero ring values (17.1:1 on Surface, WCAG AAA).
 * - TextSecondary (#98989D): Labels and metadata (~6.2:1 on Surface, ~4.9:1 on Surface2, WCAG AA).
 * - TextTertiary (#7C7C82): Disabled icons and subtle captions (>= 3.2:1 on Surface2, WCAG AA large/icon).
 * - ContextMenuGlass (#CC2C2C2E): rgba(44,44,46,0.80) iOS floating menu backdrop.
 * - GlassFallback (#EB1C1C1E): Solid #1C1C1E at 92% opacity when Reduce Transparency or Battery Saver is on.
 */
object KinetixTokens {

    object Colors {
        // Core Token Palette
        val Background = Color(0xFF000000)         // --bg
        val Surface = Color(0xFF1C1C1E)            // --surface (cards)
        val Surface2 = Color(0xFF2C2C2E)           // --surface-2 (inputs, sheets, triggers, pressed state)
        val Surface3 = Color(0xFF3A3A3C)           // --surface-3 (tertiary raised pills & active controls)
        val Separator = Color(0xFF38383A)          // --separator (1dp dividers & borders)
        val TextPrimary = Color(0xFFFFFFFF)        // --text
        val TextSecondary = Color(0xFF98989D)      // --text-secondary (WCAG AA >= 4.5:1 on Surface/Surface2)
        val TextTertiary = Color(0xFF7C7C82)       // --text-tertiary (WCAG AA >= 3:1 large text & icons)
        val EllipsisIdle = Color(0xFF8E8E93)       // Apple systemGray for circular ellipsis trigger
        val Accent = Color(0xFFFA114F)             // --accent (Apple Fitness "Move" red for actions/tabs)
        val AccentPressed = Color(0xFFD10E42)      // --accent-pressed
        val AccentSoft = Color(0x26FA114F)         // --accent-soft (rgba(250,17,79,0.15))
        val Destructive = Color(0xFFFF453A)        // --destructive
        val DestructiveSoft = Color(0x26FF453A)

        // Apple Fitness Activity Ring Palette Tokens (--ring-calories, --ring-protein, --ring-water)
        val RingCalories = Color(0xFFFA114F)
        val RingCaloriesTrack = RingCalories.copy(alpha = 0.20f)
        val RingProtein = Color(0xFFA6FF00)
        val RingProteinTrack = RingProtein.copy(alpha = 0.20f)
        val RingSteps = Color(0xFF30D158)
        val RingStepsTrack = RingSteps.copy(alpha = 0.20f)
        val RingWater = Color(0xFF1EEAEF)
        val RingWaterTrack = RingWater.copy(alpha = 0.20f)

        fun ringTrack(base: Color, isLightMode: Boolean = false): Color =
            base.copy(alpha = if (isLightMode) 0.25f else 0.20f)

        // Liquid Glass Floating Chrome Tokens (used strictly on <= 3 floating layers)
        val GlassTintBase = Color(0xCC0D0D0F)      // Translucent obsidian backing for legibility
        val GlassFill = Color(0x14FFFFFF)          // rgba(255,255,255,0.08) frosted fill
        val GlassFillAccent = Color(0x2EFA114F)    // rgba(250,17,79,0.18) red-tinted glass variant
        val GlassBorder = Color(0x24FFFFFF)        // rgba(255,255,255,0.14) hairline rim
        val GlassSpecular = Color(0x40FFFFFF)      // rgba(255,255,255,0.25) top inner highlight
        val GlassShadow = Color(0x59000000)        // rgba(0,0,0,0.35) drop shadow under floating chrome
        val GlassFallback = Color(0xEB1C1C1E)      // Solid #1C1C1E @ 92% for Reduce Transparency / Battery Saver

        // iOS Context Menu Glass Tokens
        val ContextMenuGlass = Color(0xCC2C2C2E)   // rgba(44,44,46,0.80)
        val ContextMenuHighlight = Color(0x1FFFFFFF) // rgba(255,255,255,0.12) inset top highlight
        val ContextMenuPressed = Color(0x14FFFFFF) // rgba(255,255,255,0.08) row press tint
        val ContextMenuScrim = Color(0x5C000000)   // subtle dimmed background behind menu

        // Surface & Chrome Aliases
        val CardSurface = Surface
        val NestedSurface = Surface2
        val Hairline = Separator
        val BlurredChrome = GlassTintBase
        val SheetHeaderTint = GlassTintBase

        // Metric Color Mappings
        val Calories = RingCalories
        val Workout = Accent
        val OnWorkout = TextPrimary
        val Hydration = RingWater
        val OnHydration = TextPrimary

        // Macro / Chart Hierarchy
        val Protein = RingProtein
        val Carbs = Color(0xFFD1D1D6)
        val Fat = TextSecondary

        // Status & Volume Chips
        val StatusLowFg = Destructive
        val StatusLowBg = DestructiveSoft
        val StatusInRangeFg = Accent
        val StatusInRangeBg = AccentSoft
        val StatusHighFg = TextPrimary
        val StatusHighBg = Surface2

        // Soft Tinted Containers
        val CaloriesMutedBg = RingCaloriesTrack
        val WorkoutMutedBg = AccentSoft
        val HydrationMutedBg = RingWaterTrack
        val Cycle = Accent
        val CycleMutedBg = AccentSoft
    }

    object Spacing {
        val xs = 4.dp
        val sm = 8.dp
        val md = 12.dp
        val lg = 16.dp
        val xl = 20.dp
        val xxl = 24.dp

        val ScreenHorizontal = 18.dp
        val CardGap = 14.dp
        val CardPadding = 16.dp
        val SeparatorWidth = 1.dp
        val NavBarHeight = 62.dp
        val NavBarMargin = 14.dp
        val NavBarClearance = 96.dp
    }

    object Radius {
        val Card = 20.dp
        val Nested = 16.dp
        val Control = 14.dp
        val ContextMenu = 16.dp
        val GlassFloating = 28.dp
        val Pill = 999.dp

        val CardShape = RoundedCornerShape(Card)
        val NestedShape = RoundedCornerShape(Nested)
        val ControlShape = RoundedCornerShape(Control)
        val ContextMenuShape = RoundedCornerShape(ContextMenu)
        val GlassFloatingShape = RoundedCornerShape(GlassFloating)
        val PillShape = RoundedCornerShape(Pill)
        val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    }

    object Motion {
        const val TAB_TRANSITION_MS = 250
        const val TAB_FADE_MS = 180
        const val REDUCE_MOTION_FADE_MS = 150
        const val CONTEXT_MENU_CLOSE_MS = 120
        const val RING_STAGGER_MS = 80L
        const val PRESS_SCALE = 0.97f
        const val TRIGGER_PRESS_SCALE = 0.94f
        const val DRAG_LIFT_SCALE = 1.03f

        // Apple ease-out curve for crisp GPU-composited fades & pushes
        val EaseOutApple = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

        // Spring calibrated to stiffness = 320, damping ~30 (dampingRatio ≈ 0.84 for m = 1)
        fun <T> standardSpring(reduced: Boolean = false): FiniteAnimationSpec<T> =
            if (reduced) tween(durationMillis = REDUCE_MOTION_FADE_MS, easing = FastOutSlowInEasing)
            else spring(
                dampingRatio = 0.84f,
                stiffness = 320f
            )

        fun <T> ringSpring(reduced: Boolean = false): FiniteAnimationSpec<T> =
            if (reduced) tween(durationMillis = REDUCE_MOTION_FADE_MS, easing = FastOutSlowInEasing)
            else spring(
                dampingRatio = 0.84f,
                stiffness = 320f
            )

        fun <T> pressSpring(reduced: Boolean = false): FiniteAnimationSpec<T> =
            if (reduced) tween(durationMillis = REDUCE_MOTION_FADE_MS, easing = FastOutSlowInEasing)
            else spring(
                dampingRatio = 0.84f,
                stiffness = 480f
            )

        fun <T> contextMenuOpenSpring(reduced: Boolean = false): FiniteAnimationSpec<T> =
            if (reduced) tween(durationMillis = REDUCE_MOTION_FADE_MS, easing = FastOutSlowInEasing)
            else spring(
                dampingRatio = 0.82f,
                stiffness = 420f
            )

        fun intOffsetSpring(reduced: Boolean = false): FiniteAnimationSpec<IntOffset> =
            if (reduced) tween(durationMillis = REDUCE_MOTION_FADE_MS, easing = FastOutSlowInEasing)
            else spring(
                dampingRatio = 0.84f,
                stiffness = 320f
            )

        fun <T> tabFadeTween(reduced: Boolean = false): FiniteAnimationSpec<T> =
            tween(
                durationMillis = if (reduced) REDUCE_MOTION_FADE_MS else TAB_FADE_MS,
                easing = EaseOutApple
            )

        fun <T> screenPushTween(reduced: Boolean = false): FiniteAnimationSpec<T> =
            tween(
                durationMillis = if (reduced) REDUCE_MOTION_FADE_MS else TAB_TRANSITION_MS,
                easing = EaseOutApple
            )
    }
}

val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalReduceMotionOverride = staticCompositionLocalOf { false }
val LocalReduceTransparency = staticCompositionLocalOf { false }
val LocalRingColors = staticCompositionLocalOf { RingColorConfig() }

fun View.performKinetixHaptic(
    enabled: Boolean,
    constant: Int = HapticFeedbackConstants.CLOCK_TICK
) {
    if (enabled) {
        performHapticFeedback(constant)
    }
}

fun isSystemReduceAnimationsEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale <= 0f
    }.getOrDefault(false)
}

fun isSystemLowPowerMode(context: Context): Boolean {
    return runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    }.getOrDefault(false)
}

@Composable
fun rememberReduceAnimations(): Boolean {
    val context = LocalContext.current
    val appOverride = LocalReduceMotionOverride.current
    val systemReduced = remember(context) { isSystemReduceAnimationsEnabled(context) }
    return appOverride || systemReduced
}

@Composable
fun rememberReduceTransparency(): Boolean {
    val context = LocalContext.current
    val userPref = LocalReduceTransparency.current
    val reduceMotion = rememberReduceAnimations()
    val lowPower = remember(context) { isSystemLowPowerMode(context) }
    return userPref || reduceMotion || lowPower
}
