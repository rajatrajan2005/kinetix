package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.SuggestedPlanMeal
import com.example.ai.TailoredMealPlan
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.domain.calculator.DayNutritionSummary
import com.example.domain.calculator.DietOptimizationPlan
import com.example.domain.calculator.DietOptimizerEngine
import com.example.domain.calculator.DietaryPreferenceOverride
import com.example.domain.calculator.MacroSummary
import com.example.domain.calculator.MealCalculatorEngine
import com.example.domain.calculator.OptimizedItemAdjustment
import com.example.domain.calculator.SmartSwapSuggestion
import com.example.domain.model.MacroTargets
import com.example.domain.model.MealSlot
import com.example.ui.components.BottomSheet
import com.example.ui.components.Card
import com.example.ui.components.EmptyState
import com.example.ui.components.PrimaryButton
import com.example.ui.components.StatChip
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.LocalRingColors
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.viewmodel.DietOptimizerUiState
import com.example.ui.viewmodel.MealPlanAiUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.dietOptimizerItems(
    optimizerState: DietOptimizerUiState,
    targets: MacroTargets,
    todayLogsCount: Int,
    onImportTodayOrLatest: () -> Unit,
    onQuickAddYesterday: () -> Unit,
    onOpenImportDayPicker: () -> Unit,
    onOpenAddFoodPicker: () -> Unit,
    onOpenSearchTab: () -> Unit,
    onStepItem: (Long, Int) -> Unit,
    onToggleLock: (Long) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onSelectDietaryPreference: (DietaryPreferenceOverride) -> Unit,
    onRunOptimize: () -> Unit,
    onToggleSwap: (String) -> Unit,
    onRequestApplyToToday: () -> Unit,
    onDismissStatus: () -> Unit,
    onOptimizeFocusChange: (String) -> Unit = {},
    onMealPlanFocusChange: (String) -> Unit = {},
    onGenerateMealPlan: () -> Unit = {},
    onAddAiMealToToday: (SuggestedPlanMeal) -> Unit = {},
    onAddAiMealToDiet: (SuggestedPlanMeal) -> Unit = {},
    onAddFullAiPlanToToday: () -> Unit = {},
    onUseFullAiPlanAsDiet: (Boolean) -> Unit = {}
) {
    if (!optimizerState.statusMessage.isNullOrBlank()) {
        item(key = "opt_status_banner") {
            Surface(
                shape = KinetixTokens.Radius.ControlShape,
                color = KinetixTokens.Colors.Surface2,
                border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = optimizerState.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismissStatus) {
                        Text("OK", color = KinetixTokens.Colors.Accent)
                    }
                }
            }
        }
    }

    if (optimizerState.templateItems.isEmpty()) {
        item(key = "opt_ai_meal_plan_card") {
            AiTailoredMealPlanCard(
                optimizerState = optimizerState,
                targets = targets,
                onFocusChange = onMealPlanFocusChange,
                onGenerate = onGenerateMealPlan,
                onAddMealToToday = onAddAiMealToToday,
                onAddMealToDiet = onAddAiMealToDiet,
                onAddAllToToday = onAddFullAiPlanToToday,
                onUseAsEverydayDiet = { onUseFullAiPlanAsDiet(true) }
            )
        }
        item(key = "opt_empty_state") {
            val hasImportSource = todayLogsCount > 0 || optimizerState.latestImportableEpochDay != null
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EmptyState(
                        icon = Icons.Outlined.AutoAwesome,
                        message = if (hasImportSource) {
                            "Import your logged meals (Today, Yesterday, or recent days) to build your Everyday Diet and tune portions for your goal."
                        } else {
                            "Log your everyday meals first—or pick staples below—to tune portions and hit your macro goal."
                        },
                        accentColor = KinetixTokens.Colors.Accent,
                        actionLabel = if (hasImportSource) {
                            if (todayLogsCount > 0) "Import Today" else "Import Last Day"
                        } else {
                            "Browse Foods"
                        },
                        onAction = {
                            if (hasImportSource) onImportTodayOrLatest() else onOpenSearchTab()
                        }
                    )
                    if (optimizerState.recentLoggedDays.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onOpenImportDayPicker,
                            shape = KinetixTokens.Radius.ControlShape,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("optimizer_import_day_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                tint = KinetixTokens.Colors.Accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (optimizerState.yesterdaySummary != null) {
                                    "Pick Yesterday or Recent Day"
                                } else {
                                    "Pick a Recent Logged Day"
                                },
                                color = KinetixTokens.Colors.TextPrimary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenAddFoodPicker,
                        shape = KinetixTokens.Radius.ControlShape,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("optimizer_add_food_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Add Food to Everyday Diet", color = KinetixTokens.Colors.TextPrimary)
                    }
                }
            }
        }
        return
    }

    item(key = "opt_summary_card") {
        OptimizerMacroSummaryCard(
            baseline = optimizerState.baselineTotals,
            optimized = optimizerState.optimizedTotals,
            targets = targets
        )
    }

    item(key = "opt_dietary_rule_card") {
        DietaryPreferenceCard(
            optimizerState = optimizerState,
            onSelectPreference = onSelectDietaryPreference
        )
    }

    item(key = "opt_baseline_header") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Everyday Diet Template",
                        style = MaterialTheme.typography.titleLarge,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Text(
                        text = "${optimizerState.templateItems.size} staples saved · lock items you don't want changed",
                        style = MaterialTheme.typography.labelMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
                TextButton(
                    onClick = onOpenAddFoodPicker,
                    modifier = Modifier.testTag("optimizer_add_food_btn")
                ) {
                    Text("+ Add", color = KinetixTokens.Colors.Accent)
                }
            }

            if (optimizerState.recentLoggedDays.isNotEmpty() || todayLogsCount > 0) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val yest = optimizerState.yesterdaySummary
                    if (yest != null) {
                        FilterChip(
                            selected = false,
                            onClick = onQuickAddYesterday,
                            label = { Text("+ Yesterday (${yest.itemCount} items)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = KinetixTokens.Colors.Accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("optimizer_add_yesterday_btn")
                        )
                    }
                    if (optimizerState.recentLoggedDays.isNotEmpty()) {
                        FilterChip(
                            selected = false,
                            onClick = onOpenImportDayPicker,
                            label = { Text("Import from Day") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    tint = KinetixTokens.Colors.Accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("optimizer_import_day_btn")
                        )
                    }
                }
            }
        }
    }

    items(optimizerState.templateItems, key = { "opt_item_${it.id}" }) { item ->
        EverydayDietItemCard(
            item = item,
            onStepDown = { onStepItem(item.id, -1) },
            onStepUp = { onStepItem(item.id, +1) },
            onToggleLock = { onToggleLock(item.id) },
            onDelete = { onDeleteItem(item.id) }
        )
    }

    item(key = "opt_focus_input") {
        OutlinedTextField(
            value = optimizerState.optimizeFocusText,
            onValueChange = onOptimizeFocusChange,
            label = { Text("AI optimization preference (optional)") },
            placeholder = { Text("e.g. Keep morning chai, boost dinner protein") },
            singleLine = true,
            shape = KinetixTokens.Radius.ControlShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("optimizer_ai_focus_input")
        )
    }

    item(key = "opt_run_cta") {
        PrimaryButton(
            text = when {
                optimizerState.isOptimizing -> "AI Optimizing Your Diet..."
                optimizerState.optimizationPlan == null -> "Optimize My Diet with AI"
                else -> "Re-Optimize Diet with AI"
            },
            onClick = onRunOptimize,
            enabled = !optimizerState.isOptimizing,
            icon = Icons.Outlined.AutoAwesome,
            containerColor = KinetixTokens.Colors.Accent,
            contentColor = KinetixTokens.Colors.TextPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("optimizer_run_btn")
        )
    }

    if (optimizerState.isOptimizing) {
        item(key = "opt_ai_loading") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = KinetixTokens.Colors.Accent
                )
                Text(
                    text = "AI is tuning portions & smart swaps for ${targets.targetKcal} kcal and ${targets.proteinG}g protein...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
            }
        }
    }

    if (!optimizerState.optimizeError.isNullOrBlank()) {
        item(key = "opt_ai_error") {
            Surface(
                shape = KinetixTokens.Radius.NestedShape,
                color = KinetixTokens.Colors.DestructiveSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("optimizer_ai_error_banner")
            ) {
                Text(
                    text = optimizerState.optimizeError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.Destructive,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }

    val plan = optimizerState.optimizationPlan
    if (plan != null) {
        if (plan.summaryNote.isNotBlank()) {
            item(key = "opt_ai_coach_summary") {
                Card(contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = KinetixTokens.Colors.Accent
                                )
                                Text(
                                    text = "AI Optimization Summary",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                            }
                            StatChip(
                                text = "AI Tuned",
                                foregroundColor = KinetixTokens.Colors.Accent,
                                backgroundColor = KinetixTokens.Colors.AccentSoft
                            )
                        }
                        Text(
                            text = plan.summaryNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }
                }
            }
        }

        item(key = "opt_plan_adjustments_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Stage 1 · Portion Adjustments",
                    style = MaterialTheme.typography.titleLarge,
                    color = KinetixTokens.Colors.TextPrimary
                )
                val changedCount = plan.adjustments.count { it.isChanged }
                StatChip(
                    text = if (changedCount == 0) "Already optimal" else "$changedCount tweaked",
                    foregroundColor = KinetixTokens.Colors.Accent,
                    backgroundColor = KinetixTokens.Colors.AccentSoft
                )
            }
        }

        item(key = "opt_plan_adjustments_card") {
            PortionAdjustmentsCard(plan = plan)
        }

        item(key = "opt_smart_swaps_section") {
            SmartSwapsCard(
                plan = plan,
                acceptedSwapIds = optimizerState.acceptedSwapIds,
                onToggleSwap = onToggleSwap
            )
        }

        item(key = "opt_apply_today_cta") {
            PrimaryButton(
                text = "Apply Optimized Plan to Today",
                onClick = onRequestApplyToToday,
                icon = Icons.Outlined.CheckCircle,
                containerColor = KinetixTokens.Colors.Accent,
                contentColor = KinetixTokens.Colors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("optimizer_apply_today_btn")
            )
        }
    }

    item(key = "opt_ai_meal_plan_card") {
        AiTailoredMealPlanCard(
            optimizerState = optimizerState,
            targets = targets,
            onFocusChange = onMealPlanFocusChange,
            onGenerate = onGenerateMealPlan,
            onAddMealToToday = onAddAiMealToToday,
            onAddMealToDiet = onAddAiMealToDiet,
            onAddAllToToday = onAddFullAiPlanToToday,
            onUseAsEverydayDiet = { onUseFullAiPlanAsDiet(true) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiTailoredMealPlanCard(
    optimizerState: DietOptimizerUiState,
    targets: MacroTargets,
    onFocusChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onAddMealToToday: (SuggestedPlanMeal) -> Unit,
    onAddMealToDiet: (SuggestedPlanMeal) -> Unit,
    onAddAllToToday: () -> Unit,
    onUseAsEverydayDiet: () -> Unit
) {
    val ringColors = LocalRingColors.current
    val isLoading = optimizerState.mealPlanState is MealPlanAiUiState.Loading
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = KinetixTokens.Colors.Accent
                    )
                    Text(
                        text = "AI Meal Plan",
                        style = MaterialTheme.typography.titleLarge,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                }
                StatChip(
                    text = "${optimizerState.activityLevelLabel} · ${optimizerState.nutritionGoalLabel}",
                    foregroundColor = KinetixTokens.Colors.Accent,
                    backgroundColor = KinetixTokens.Colors.AccentSoft
                )
            }

            Text(
                text = "Tailored to ~${targets.targetKcal} kcal (P ${targets.proteinG}g · C ${targets.carbsG}g · F ${targets.fatG}g) · ${optimizerState.effectiveMode.label}",
                style = MaterialTheme.typography.bodySmall,
                color = KinetixTokens.Colors.TextSecondary
            )

            OutlinedTextField(
                value = optimizerState.mealPlanFocusText,
                onValueChange = onFocusChange,
                label = { Text("Preferences (optional)") },
                placeholder = { Text("e.g. Quick high-protein Indian meals, no dairy") },
                singleLine = true,
                shape = KinetixTokens.Radius.ControlShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_meal_plan_focus_input")
            )

            PrimaryButton(
                text = when {
                    isLoading -> "Building Your Meal Plan..."
                    optimizerState.mealPlanState is MealPlanAiUiState.Success -> "Regenerate Tailored Plan"
                    else -> "Generate Tailored Meal Plan"
                },
                onClick = onGenerate,
                enabled = !isLoading,
                icon = Icons.Outlined.AutoAwesome,
                containerColor = KinetixTokens.Colors.Accent,
                contentColor = KinetixTokens.Colors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_generate_meal_plan_btn")
            )

            if (isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = KinetixTokens.Colors.Accent
                    )
                    Text(
                        text = "Crafting personalized meals for your macro targets...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
            }

            when (val aiPlan = optimizerState.mealPlanState) {
                is MealPlanAiUiState.Error -> {
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.DestructiveSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiPlan.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.Destructive,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is MealPlanAiUiState.Success -> {
                    val plan: TailoredMealPlan = aiPlan.plan
                    Surface(
                        shape = KinetixTokens.Radius.NestedShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_meal_plan_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = plan.planTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatChip(
                                    text = "${plan.totalKcal} kcal",
                                    foregroundColor = ringColors.calories.base,
                                    backgroundColor = ringColors.calories.track
                                )
                            }
                            Text(
                                text = "P ${plan.totalProteinG.roundToInt()}g · C ${plan.totalCarbsG.roundToInt()}g · F ${plan.totalFatG.roundToInt()}g",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = KinetixTokens.Colors.Accent
                            )
                            if (plan.rationale.isNotBlank()) {
                                Text(
                                    text = plan.rationale,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KinetixTokens.Colors.TextSecondary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onAddAllToToday,
                                    shape = KinetixTokens.Radius.ControlShape,
                                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("ai_plan_add_all_today_btn")
                                ) {
                                    Text(
                                        text = "Add All to Today",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                }
                                PrimaryButton(
                                    text = "Use as Diet",
                                    onClick = onUseAsEverydayDiet,
                                    icon = Icons.Outlined.PlaylistAdd,
                                    containerColor = KinetixTokens.Colors.Accent,
                                    contentColor = KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_plan_use_as_diet_btn")
                                )
                            }

                            HorizontalDivider(color = KinetixTokens.Colors.Separator)

                            plan.meals.forEachIndexed { idx, meal ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                StatChip(
                                                    text = meal.mealSlot.label,
                                                    foregroundColor = KinetixTokens.Colors.Accent,
                                                    backgroundColor = KinetixTokens.Colors.AccentSoft
                                                )
                                                Text(
                                                    text = meal.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = KinetixTokens.Colors.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "${meal.servingSummary} · ${meal.kcal} kcal · P ${meal.proteinG.roundToInt()}g · C ${meal.carbsG.roundToInt()}g · F ${meal.fatG.roundToInt()}g",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = KinetixTokens.Colors.TextSecondary
                                            )
                                            if (meal.ingredientsNote.isNotBlank()) {
                                                Text(
                                                    text = meal.ingredientsNote,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = KinetixTokens.Colors.TextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onAddMealToToday(meal) },
                                            shape = KinetixTokens.Radius.ControlShape,
                                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .testTag("ai_plan_meal_today_$idx")
                                        ) {
                                            Text("+ Today", color = KinetixTokens.Colors.TextPrimary)
                                        }
                                        OutlinedButton(
                                            onClick = { onAddMealToDiet(meal) },
                                            shape = KinetixTokens.Radius.ControlShape,
                                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .testTag("ai_plan_meal_diet_$idx")
                                        ) {
                                            Text("+ Diet", color = KinetixTokens.Colors.Accent)
                                        }
                                    }
                                }
                                if (idx < plan.meals.lastIndex) {
                                    HorizontalDivider(color = KinetixTokens.Colors.Separator)
                                }
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun OptimizerMacroSummaryCard(
    baseline: MacroSummary,
    optimized: MacroSummary?,
    targets: MacroTargets
) {
    val ringColors = LocalRingColors.current
    val tnumStyle = MaterialTheme.typography.titleMedium.copy(
        fontFeatureSettings = "tnum",
        fontWeight = FontWeight.SemiBold
    )
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (optimized != null) "Before vs. Optimized" else "Everyday Diet vs. Goal",
                    style = MaterialTheme.typography.titleMedium,
                    color = KinetixTokens.Colors.TextPrimary
                )
                StatChip(
                    text = "Goal ${targets.targetKcal} kcal",
                    foregroundColor = ringColors.calories.base,
                    backgroundColor = ringColors.calories.track
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MacroDeltaColumn(
                    label = "Calories",
                    unit = "kcal",
                    baselineVal = baseline.kcal,
                    optimizedVal = optimized?.kcal,
                    targetVal = targets.targetKcal,
                    accentColor = ringColors.calories.base,
                    textStyle = tnumStyle,
                    modifier = Modifier.weight(1f)
                )
                MacroDeltaColumn(
                    label = "Protein",
                    unit = "g",
                    baselineVal = baseline.proteinG.roundToInt(),
                    optimizedVal = optimized?.proteinG?.roundToInt(),
                    targetVal = targets.proteinG,
                    accentColor = ringColors.protein.base,
                    textStyle = tnumStyle,
                    modifier = Modifier.weight(1f)
                )
                MacroDeltaColumn(
                    label = "Carbs",
                    unit = "g",
                    baselineVal = baseline.carbsG.roundToInt(),
                    optimizedVal = optimized?.carbsG?.roundToInt(),
                    targetVal = targets.carbsG,
                    accentColor = KinetixTokens.Colors.Carbs,
                    textStyle = tnumStyle,
                    modifier = Modifier.weight(1f)
                )
                MacroDeltaColumn(
                    label = "Fat",
                    unit = "g",
                    baselineVal = baseline.fatG.roundToInt(),
                    optimizedVal = optimized?.fatG?.roundToInt(),
                    targetVal = targets.fatG,
                    accentColor = KinetixTokens.Colors.Fat,
                    textStyle = tnumStyle,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MacroDeltaColumn(
    label: String,
    unit: String,
    baselineVal: Int,
    optimizedVal: Int?,
    targetVal: Int,
    accentColor: Color,
    textStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = KinetixTokens.Radius.NestedShape,
        color = KinetixTokens.Colors.Surface2,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = KinetixTokens.Colors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (optimizedVal != null) {
                Text(
                    text = "$optimizedVal$unit",
                    style = textStyle,
                    color = accentColor,
                    maxLines = 1
                )
                val diff = optimizedVal - baselineVal
                val sign = if (diff > 0) "+" else ""
                Text(
                    text = if (diff == 0) "was $baselineVal" else "$sign$diff ($baselineVal)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = KinetixTokens.Colors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "$baselineVal$unit",
                    style = textStyle,
                    color = accentColor,
                    maxLines = 1
                )
                val gap = baselineVal - targetVal
                val sign = if (gap > 0) "+" else ""
                Text(
                    text = if (gap == 0) "On target" else "$sign$gap vs $targetVal",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = KinetixTokens.Colors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DietaryPreferenceCard(
    optimizerState: DietOptimizerUiState,
    onSelectPreference: (DietaryPreferenceOverride) -> Unit
) {
    Card(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dietary Rule for Smart Swaps",
                    style = MaterialTheme.typography.titleMedium,
                    color = KinetixTokens.Colors.TextPrimary
                )
                StatChip(
                    text = if (optimizerState.preferenceOverride == DietaryPreferenceOverride.AUTO) {
                        "Detected: ${optimizerState.inferredMode.label}"
                    } else {
                        "Manual: ${optimizerState.effectiveMode.label}"
                    },
                    foregroundColor = KinetixTokens.Colors.Accent,
                    backgroundColor = KinetixTokens.Colors.AccentSoft
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DietaryPreferenceOverride.entries.forEach { pref ->
                    val label = if (pref == DietaryPreferenceOverride.AUTO) {
                        "Auto (${optimizerState.inferredMode.label})"
                    } else {
                        pref.label
                    }
                    FilterChip(
                        selected = optimizerState.preferenceOverride == pref,
                        onClick = { onSelectPreference(pref) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                            selectedLabelColor = KinetixTokens.Colors.Accent
                        ),
                        modifier = Modifier.testTag("optimizer_diet_pref_${pref.name}")
                    )
                }
            }
        }
    }
}

@Composable
private fun EverydayDietItemCard(
    item: EverydayDietItemEntity,
    onStepDown: () -> Unit,
    onStepUp: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val spec = remember(item.foodKey, item.foodName, item.servingLabel, item.servingSizeG, item.grams) {
        DietOptimizerEngine.servingSpecFor(item)
    }
    Card(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.foodName,
                            style = MaterialTheme.typography.titleMedium,
                            color = KinetixTokens.Colors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatChip(
                            text = item.mealSlot,
                            foregroundColor = KinetixTokens.Colors.Accent,
                            backgroundColor = KinetixTokens.Colors.AccentSoft
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${spec.formatQuantityWithGrams(item.grams)} · ${item.kcal} kcal · P ${item.proteinG.roundToInt()}g · C ${item.carbsG.roundToInt()}g · F ${item.fatG.roundToInt()}g",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }
                IconButton(
                    onClick = {
                        view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        onToggleLock()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("optimizer_item_lock_${item.id}")
                ) {
                    Icon(
                        imageVector = if (item.isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                        contentDescription = if (item.isLocked) "Unlock portion" else "Lock portion",
                        tint = if (item.isLocked) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                            onStepDown()
                        },
                        shape = KinetixTokens.Radius.ControlShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("optimizer_item_minus_${item.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Decrease ${item.foodName}",
                                tint = KinetixTokens.Colors.TextPrimary
                            )
                        }
                    }
                    Text(
                        text = spec.formatQuantity(item.grams),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = KinetixTokens.Colors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Surface(
                        onClick = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.KEYBOARD_TAP)
                            onStepUp()
                        },
                        shape = KinetixTokens.Radius.ControlShape,
                        color = KinetixTokens.Colors.Surface2,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("optimizer_item_plus_${item.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Increase ${item.foodName}",
                                tint = KinetixTokens.Colors.TextPrimary
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove ${item.foodName}",
                        tint = KinetixTokens.Colors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PortionAdjustmentsCard(plan: DietOptimizationPlan) {
    val ringColors = LocalRingColors.current
    Card(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            plan.adjustments.forEachIndexed { idx, adj ->
                AdjustmentRow(adj = adj, proteinColor = ringColors.protein.base)
                if (idx < plan.adjustments.lastIndex) {
                    HorizontalDivider(color = KinetixTokens.Colors.Separator)
                }
            }
        }
    }
}

@Composable
private fun AdjustmentRow(
    adj: OptimizedItemAdjustment,
    proteinColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = adj.foodName,
                style = MaterialTheme.typography.titleMedium,
                color = KinetixTokens.Colors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val portionText = when {
                adj.isLocked -> "${adj.originalLabel} (Locked)"
                adj.isChanged -> "${adj.originalLabel} → ${adj.optimizedLabel}"
                else -> "${adj.originalLabel} (Unchanged)"
            }
            Text(
                text = portionText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = if (adj.isChanged) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (adj.isChanged) KinetixTokens.Colors.Accent else KinetixTokens.Colors.TextSecondary
            )
            if (adj.reason.isNotBlank()) {
                Text(
                    text = adj.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = KinetixTokens.Colors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            val kSign = if (adj.kcalDelta > 0) "+" else ""
            Text(
                text = if (adj.kcalDelta == 0) "${adj.optimizedKcal} kcal" else "$kSign${adj.kcalDelta} kcal",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = KinetixTokens.Colors.TextPrimary
            )
            val pDelta = adj.proteinDeltaG.roundToInt()
            val pSign = if (pDelta > 0) "+" else ""
            Text(
                text = if (pDelta == 0) "P ${adj.optimizedProteinG.roundToInt()}g" else "$pSign${pDelta}g P",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (pDelta > 0) proteinColor else KinetixTokens.Colors.TextSecondary
            )
        }
    }
}

@Composable
private fun SmartSwapsCard(
    plan: DietOptimizationPlan,
    acceptedSwapIds: Set<String>,
    onToggleSwap: (String) -> Unit
) {
    val ringColors = LocalRingColors.current
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    Card(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = KinetixTokens.Colors.Accent
                    )
                    Text(
                        text = if (plan.isAiGenerated) "Stage 2 · AI Smart Swaps" else "Stage 2 · Smart Swaps",
                        style = MaterialTheme.typography.titleMedium,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                }
                StatChip(
                    text = plan.effectiveMode.label,
                    foregroundColor = KinetixTokens.Colors.Accent,
                    backgroundColor = KinetixTokens.Colors.AccentSoft
                )
            }

            if (plan.smartSwaps.isEmpty()) {
                Text(
                    text = "Your calorie and protein targets are well covered by portion adjustments alone—no swaps required.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ringColors.protein.base
                )
            } else {
                Text(
                    text = if (plan.isAiGenerated) {
                        "AI recommended these optional swaps & boosters to close any remaining macro gap:"
                    } else {
                        "Portion scaling leaves a macro gap. Toggle swaps below to close it:"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )
                plan.smartSwaps.forEachIndexed { idx, swap ->
                    val checked = swap.id in acceptedSwapIds
                    SmartSwapRow(
                        swap = swap,
                        checked = checked,
                        proteinColor = ringColors.protein.base,
                        onToggle = {
                            view.performKinetixHaptic(hapticsEnabled, HapticFeedbackConstants.CLOCK_TICK)
                            onToggleSwap(swap.id)
                        }
                    )
                    if (idx < plan.smartSwaps.lastIndex) {
                        HorizontalDivider(color = KinetixTokens.Colors.Separator)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartSwapRow(
    swap: SmartSwapSuggestion,
    checked: Boolean,
    proteinColor: Color,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = swap.title,
                style = MaterialTheme.typography.titleMedium,
                color = KinetixTokens.Colors.TextPrimary
            )
            Text(
                text = swap.rationale,
                style = MaterialTheme.typography.bodySmall,
                color = KinetixTokens.Colors.TextSecondary
            )
            val kSign = if (swap.kcalDelta >= 0) "+" else ""
            val pRounded = swap.proteinDeltaG.roundToInt()
            val pSign = if (pRounded >= 0) "+" else ""
            Text(
                text = "$kSign${swap.kcalDelta} kcal · $pSign${pRounded}g protein",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = if (pRounded > 0) proteinColor else KinetixTokens.Colors.Accent
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = KinetixTokens.Colors.TextPrimary,
                checkedTrackColor = KinetixTokens.Colors.Accent
            ),
            modifier = Modifier.testTag("optimizer_swap_switch_${swap.id}")
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptimizerAddFoodBottomSheet(
    foods: List<FoodItemCacheEntity>,
    onAddFood: (FoodItemCacheEntity, Double, MealSlot) -> Unit,
    onDismiss: () -> Unit
) {
    var filterText by remember { mutableStateOf("") }
    var selectedSlot by remember { mutableStateOf(MealSlot.LUNCH) }
    var chosenFood by remember { mutableStateOf<FoodItemCacheEntity?>(null) }

    val filtered = remember(foods, filterText) {
        val q = filterText.trim().lowercase()
        if (q.isBlank()) foods.take(25)
        else foods.filter {
            it.name.lowercase().contains(q) || it.brand.lowercase().contains(q)
        }.take(30)
    }

    BottomSheet(
        title = chosenFood?.name ?: "Add Everyday Food",
        subtitle = if (chosenFood == null) "Pick a staple from cached or custom foods" else "Set your usual daily serving",
        largeDetent = true,
        onDismiss = onDismiss
    ) {
        if (chosenFood == null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MealSlot.entries, key = { it.name }) { slot ->
                        FilterChip(
                            selected = selectedSlot == slot,
                            onClick = { selectedSlot = slot },
                            label = { Text(slot.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                selectedLabelColor = KinetixTokens.Colors.Accent
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = filterText,
                    onValueChange = { filterText = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Search roti, dal, eggs, paneer, whey...") },
                    singleLine = true,
                    shape = KinetixTokens.Radius.ControlShape,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.barcodeOrKey }) { food ->
                        val isTotal = food.barcodeOrKey.startsWith("custom_total_")
                        val suffix = if (isTotal) "/ meal" else "/ 100g"
                        Card(
                            contentPadding = 12.dp,
                            onClick = {
                                if (isTotal) {
                                    onAddFood(food, 100.0, selectedSlot)
                                    onDismiss()
                                } else {
                                    chosenFood = food
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = food.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = KinetixTokens.Colors.TextPrimary
                                    )
                                    Text(
                                        text = "${food.kcalPer100g.toInt()} kcal · P ${food.proteinPer100g.toInt()}g · C ${food.carbsPer100g.toInt()}g · F ${food.fatPer100g.toInt()}g $suffix",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KinetixTokens.Colors.TextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Select ${food.name}",
                                    tint = KinetixTokens.Colors.Accent
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val item = chosenFood!!
            val baseServing = item.servingSizeG.coerceAtLeast(1.0)
            var gramsText by remember(item.barcodeOrKey) { mutableStateOf(baseServing.roundToInt().toString()) }
            val gVal = gramsText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: baseServing
            val ratio = gVal / 100.0

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1.0, 2.0, 3.0, 4.0, 5.0).forEach { mult ->
                        val candG = (baseServing * mult).roundToInt()
                        FilterChip(
                            selected = gramsText.toIntOrNull() == candG,
                            onClick = { gramsText = candG.toString() },
                            label = { Text("${mult.toInt()}× (${candG}g)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                selectedLabelColor = KinetixTokens.Colors.Accent
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { gramsText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Usual daily amount (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${gVal.roundToInt()}g · ${(item.kcalPer100g * ratio).roundToInt()} kcal · P ${(item.proteinPer100g * ratio).roundToInt()}g · C ${(item.carbsPer100g * ratio).roundToInt()}g · F ${(item.fatPer100g * ratio).roundToInt()}g",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.Accent
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { chosenFood = null },
                        shape = KinetixTokens.Radius.ControlShape,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Back", color = KinetixTokens.Colors.TextPrimary)
                    }
                    PrimaryButton(
                        text = "Add to Diet",
                        onClick = {
                            onAddFood(item, gVal, selectedSlot)
                            onDismiss()
                        },
                        containerColor = KinetixTokens.Colors.Accent,
                        contentColor = KinetixTokens.Colors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun ApplyOptimizedDietBottomSheet(
    todayCount: Int,
    onReplaceToday: () -> Unit,
    onAppendToday: () -> Unit,
    onDismiss: () -> Unit
) {
    BottomSheet(
        title = "Apply Optimized Plan",
        subtitle = "Today already has $todayCount logged meals",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Choose whether to replace Today's entries with your optimized plan or append the items.",
                style = MaterialTheme.typography.bodyMedium,
                color = KinetixTokens.Colors.TextSecondary
            )
            PrimaryButton(
                text = "Replace Today's Log",
                onClick = onReplaceToday,
                containerColor = KinetixTokens.Colors.Accent,
                contentColor = KinetixTokens.Colors.TextPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_replace_today_btn")
            )
            OutlinedButton(
                onClick = onAppendToday,
                shape = KinetixTokens.Radius.ControlShape,
                border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_append_today_btn")
            ) {
                Text("Add to Today's Log", color = KinetixTokens.Colors.TextPrimary)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun ImportDayToOptimizerBottomSheet(
    recentDays: List<DayNutritionSummary>,
    todayEpochDay: Long,
    onImportDay: (epochDay: Long, append: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BottomSheet(
        title = "Import Meals by Day",
        subtitle = "Add to your Everyday Diet or replace the template",
        largeDetent = true,
        onDismiss = onDismiss
    ) {
        if (recentDays.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Restaurant,
                message = "No logged days found yet. Log meals or calculate a meal first.",
                accentColor = KinetixTokens.Colors.Accent
            )
            Spacer(Modifier.height(12.dp))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recentDays, key = { it.epochDay }) { day ->
                    val label = MealCalculatorEngine.formatDayLabel(day.epochDay, todayEpochDay)
                    Card(contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$label · ${day.itemCount} meal${if (day.itemCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KinetixTokens.Colors.TextPrimary
                                )
                                StatChip(
                                    text = "${day.totalKcal} kcal · P ${day.totalProteinG.roundToInt()}g",
                                    foregroundColor = KinetixTokens.Colors.Accent,
                                    backgroundColor = KinetixTokens.Colors.AccentSoft
                                )
                            }
                            if (day.previewNames.isNotBlank()) {
                                Text(
                                    text = day.previewNames,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KinetixTokens.Colors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onImportDay(day.epochDay, true)
                                        onDismiss()
                                    },
                                    shape = KinetixTokens.Radius.ControlShape,
                                    border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("optimizer_import_add_${day.epochDay}")
                                ) {
                                    Text("Add", color = KinetixTokens.Colors.TextPrimary)
                                }
                                PrimaryButton(
                                    text = "Replace",
                                    onClick = {
                                        onImportDay(day.epochDay, false)
                                        onDismiss()
                                    },
                                    containerColor = KinetixTokens.Colors.Accent,
                                    contentColor = KinetixTokens.Colors.TextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("optimizer_import_replace_${day.epochDay}")
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
