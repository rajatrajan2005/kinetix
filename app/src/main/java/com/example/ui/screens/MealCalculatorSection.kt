package com.example.ui.screens

import android.view.HapticFeedbackConstants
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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.domain.calculator.MealBuilderIngredient
import com.example.domain.calculator.MealCalculatorEngine
import com.example.domain.model.MealSlot
import com.example.ui.components.BottomSheet
import com.example.ui.components.Card
import com.example.ui.components.PrimaryButton
import com.example.ui.components.StatChip
import com.example.ui.theme.KinetixTokens
import com.example.ui.theme.LocalHapticsEnabled
import com.example.ui.theme.LocalRingColors
import com.example.ui.theme.performKinetixHaptic
import com.example.ui.viewmodel.MealAiEstimateUiState
import com.example.ui.viewmodel.MealCalculatorUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.mealCalculatorItems(
    calcState: MealCalculatorUiState,
    selectedDayLabel: String,
    isViewingToday: Boolean,
    onDescriptionChange: (String) -> Unit,
    onServingsChange: (Int) -> Unit,
    onEstimateAi: () -> Unit,
    onLoadAiIntoBuilder: () -> Unit,
    onOpenIngredientPicker: () -> Unit,
    onStepIngredient: (String, Int) -> Unit,
    onRemoveIngredient: (String) -> Unit,
    onUpdateFields: (
        mealName: String?,
        mealSlot: MealSlot?,
        kcalText: String?,
        proteinText: String?,
        carbsText: String?,
        fatText: String?
    ) -> Unit,
    onLogCalculatedMeal: () -> Unit,
    onSaveCalculatedMeal: () -> Unit,
    onAddCalculatedToEverydayDiet: () -> Unit,
    onClearCalculator: () -> Unit,
    onDismissStatus: () -> Unit
) {
    if (!calcState.statusMessage.isNullOrBlank()) {
        item(key = "calc_status_banner") {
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
                        text = calcState.statusMessage,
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

    item(key = "calc_ai_estimator_card") {
        val ringColors = LocalRingColors.current
        val isLoading = calcState.aiState is MealAiEstimateUiState.Loading
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            text = "AI Meal Estimator",
                            style = MaterialTheme.typography.titleLarge,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                    }
                    StatChip(
                        text = "Gemini",
                        foregroundColor = KinetixTokens.Colors.Accent,
                        backgroundColor = KinetixTokens.Colors.AccentSoft
                    )
                }

                Text(
                    text = "Describe what you ate in plain words—we'll suggest calories, protein, carbs, fat, and ingredients you can tweak.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KinetixTokens.Colors.TextSecondary
                )

                OutlinedTextField(
                    value = calcState.description,
                    onValueChange = onDescriptionChange,
                    label = { Text("Meal description") },
                    placeholder = { Text("e.g. 2 rotis, 1 bowl toor dal, 3 boiled eggs") },
                    minLines = 2,
                    maxLines = 4,
                    shape = KinetixTokens.Radius.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_description_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Servings",
                        style = MaterialTheme.typography.titleMedium,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onServingsChange((calcState.servings - 1).coerceAtLeast(1)) },
                            enabled = calcState.servings > 1 && !isLoading,
                            shape = KinetixTokens.Radius.ControlShape,
                            color = KinetixTokens.Colors.Surface2,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calc_servings_minus")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = "Decrease servings",
                                    tint = KinetixTokens.Colors.TextPrimary
                                )
                            }
                        }
                        Text(
                            text = "${calcState.servings}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = KinetixTokens.Colors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        Surface(
                            onClick = { onServingsChange((calcState.servings + 1).coerceAtMost(10)) },
                            enabled = calcState.servings < 10 && !isLoading,
                            shape = KinetixTokens.Radius.ControlShape,
                            color = KinetixTokens.Colors.Surface2,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calc_servings_plus")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Increase servings",
                                    tint = KinetixTokens.Colors.TextPrimary
                                )
                            }
                        }
                    }
                }

                PrimaryButton(
                    text = if (isLoading) "Estimating Macros..." else "Estimate Calories & Macros",
                    onClick = onEstimateAi,
                    enabled = !isLoading,
                    icon = Icons.Outlined.AutoAwesome,
                    containerColor = KinetixTokens.Colors.Accent,
                    contentColor = KinetixTokens.Colors.TextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_estimate_meal_btn")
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
                            text = "Analyzing meal portions & macro breakdown...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }
                }

                when (val ai = calcState.aiState) {
                    is MealAiEstimateUiState.Error -> {
                        Surface(
                            shape = KinetixTokens.Radius.NestedShape,
                            color = KinetixTokens.Colors.DestructiveSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = ai.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = KinetixTokens.Colors.Destructive,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    is MealAiEstimateUiState.Success -> {
                        val est = ai.result
                        Surface(
                            shape = KinetixTokens.Radius.NestedShape,
                            color = KinetixTokens.Colors.Surface2,
                            border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = est.mealName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = KinetixTokens.Colors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatChip(
                                        text = "${est.totalKcal} kcal",
                                        foregroundColor = ringColors.calories.base,
                                        backgroundColor = ringColors.calories.track
                                    )
                                }
                                Text(
                                    text = "P ${est.proteinG.roundToInt()}g · C ${est.carbsG.roundToInt()}g · F ${est.fatG.roundToInt()}g",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = KinetixTokens.Colors.Accent
                                )
                                if (est.notes.isNotBlank()) {
                                    Text(
                                        text = est.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KinetixTokens.Colors.TextSecondary
                                    )
                                }
                                if (est.ingredients.isNotEmpty()) {
                                    HorizontalDivider(color = KinetixTokens.Colors.Separator)
                                    est.ingredients.forEach { ing ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${ing.name} (${ing.grams.roundToInt()}g)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = KinetixTokens.Colors.TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "${ing.kcal} kcal · P ${ing.proteinG.roundToInt()}g",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                color = KinetixTokens.Colors.TextSecondary
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onLoadAiIntoBuilder,
                                        shape = KinetixTokens.Radius.ControlShape,
                                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("calc_load_ai_ingredients_btn")
                                    ) {
                                        Text(
                                            text = "Load ${est.ingredients.size} Ingredients into Builder",
                                            color = KinetixTokens.Colors.Accent
                                        )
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

    item(key = "calc_ingredient_builder_card") {
        val summary = calcState.builderSummary
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ingredient Builder",
                            style = MaterialTheme.typography.titleLarge,
                            color = KinetixTokens.Colors.TextPrimary
                        )
                        Text(
                            text = if (calcState.ingredients.isEmpty()) {
                                "Combine foods to auto-sum calories & macros"
                            } else {
                                "${calcState.ingredients.size} items · ${summary.totalKcal} kcal · P ${summary.proteinG.roundToInt()}g"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = KinetixTokens.Colors.TextSecondary
                        )
                    }
                    TextButton(
                        onClick = onOpenIngredientPicker,
                        modifier = Modifier.testTag("calc_add_ingredient_btn")
                    ) {
                        Text("+ Add Food", color = KinetixTokens.Colors.Accent)
                    }
                }

                if (calcState.ingredients.isEmpty()) {
                    OutlinedButton(
                        onClick = onOpenIngredientPicker,
                        shape = KinetixTokens.Radius.ControlShape,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Foods & Portions", color = KinetixTokens.Colors.TextPrimary)
                    }
                } else {
                    calcState.ingredients.forEachIndexed { idx, ing ->
                        IngredientBuilderRow(
                            ingredient = ing,
                            onStepDown = { onStepIngredient(ing.id, -1) },
                            onStepUp = { onStepIngredient(ing.id, +1) },
                            onDelete = { onRemoveIngredient(ing.id) }
                        )
                        if (idx < calcState.ingredients.lastIndex) {
                            HorizontalDivider(color = KinetixTokens.Colors.Separator)
                        }
                    }
                }
            }
        }
    }

    item(key = "calc_totals_actions_card") {
        val pVal = calcState.proteinText.toDoubleOrNull() ?: calcState.builderSummary.proteinG
        val cVal = calcState.carbsText.toDoubleOrNull() ?: calcState.builderSummary.carbsG
        val fVal = calcState.fatText.toDoubleOrNull() ?: calcState.builderSummary.fatG
        val macroKcal = MealCalculatorEngine.computeKcalFromMacros(pVal, cVal, fVal)

        Card {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Suggested Meal Totals",
                        style = MaterialTheme.typography.titleLarge,
                        color = KinetixTokens.Colors.TextPrimary
                    )
                    TextButton(
                        onClick = onClearCalculator,
                        modifier = Modifier.testTag("calc_clear_btn")
                    ) {
                        Text("Clear", color = KinetixTokens.Colors.TextSecondary)
                    }
                }

                OutlinedTextField(
                    value = calcState.mealName,
                    onValueChange = { onUpdateFields(it, null, null, null, null, null) },
                    label = { Text("Meal name") },
                    placeholder = { Text("e.g. Post-Workout Dal Roti Plate") },
                    singleLine = true,
                    shape = KinetixTokens.Radius.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_meal_name_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MealSlot.entries, key = { it.name }) { slot ->
                        FilterChip(
                            selected = calcState.mealSlot == slot,
                            onClick = { onUpdateFields(null, slot, null, null, null, null) },
                            label = { Text(slot.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KinetixTokens.Colors.AccentSoft,
                                selectedLabelColor = KinetixTokens.Colors.Accent
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = calcState.kcalText,
                        onValueChange = { v ->
                            onUpdateFields(null, null, v.filter { it.isDigit() }, null, null, null)
                        },
                        label = { Text("Calories (kcal)") },
                        placeholder = { Text(if (macroKcal > 0) "$macroKcal" else "0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_kcal_input")
                    )
                    OutlinedTextField(
                        value = calcState.proteinText,
                        onValueChange = { v ->
                            onUpdateFields(null, null, null, v.filter { it.isDigit() || it == '.' }, null, null)
                        },
                        label = { Text("Protein (g)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_protein_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = calcState.carbsText,
                        onValueChange = { v ->
                            onUpdateFields(null, null, null, null, v.filter { it.isDigit() || it == '.' }, null)
                        },
                        label = { Text("Carbs (g)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_carbs_input")
                    )
                    OutlinedTextField(
                        value = calcState.fatText,
                        onValueChange = { v ->
                            onUpdateFields(null, null, null, null, null, v.filter { it.isDigit() || it == '.' })
                        },
                        label = { Text("Fat (g)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_fat_input")
                    )
                }

                if (macroKcal > 0) {
                    Text(
                        text = "Macro energy check: ~$macroKcal kcal (4P + 4C + 9F)",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = KinetixTokens.Colors.TextSecondary
                    )
                }

                PrimaryButton(
                    text = if (isViewingToday) "Log Meal to Today" else "Log Meal to $selectedDayLabel",
                    onClick = onLogCalculatedMeal,
                    icon = Icons.Outlined.Restaurant,
                    containerColor = KinetixTokens.Colors.Accent,
                    contentColor = KinetixTokens.Colors.TextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_log_meal_btn")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveCalculatedMeal,
                        shape = KinetixTokens.Radius.ControlShape,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calc_save_meal_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Save Meal",
                            color = KinetixTokens.Colors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onAddCalculatedToEverydayDiet,
                        shape = KinetixTokens.Radius.ControlShape,
                        border = BorderStroke(KinetixTokens.Spacing.SeparatorWidth, KinetixTokens.Colors.Separator),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calc_add_optimizer_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlaylistAdd,
                            contentDescription = null,
                            tint = KinetixTokens.Colors.Accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "+ Everyday Diet",
                            color = KinetixTokens.Colors.Accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IngredientBuilderRow(
    ingredient: MealBuilderIngredient,
    onStepDown: () -> Unit,
    onStepUp: () -> Unit,
    onDelete: () -> Unit
) {
    val view = LocalView.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val qtyLabel = if (ingredient.isDirectTotal) {
        val mult = ingredient.grams / 100.0
        "${String.format("%.1f", mult)}× meal"
    } else {
        "${ingredient.grams.roundToInt()}g"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ingredient.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = KinetixTokens.Colors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$qtyLabel · ${ingredient.kcal} kcal · P ${ingredient.proteinG.roundToInt()}g · C ${ingredient.carbsG.roundToInt()}g · F ${ingredient.fatG.roundToInt()}g",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = KinetixTokens.Colors.TextSecondary
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove ${ingredient.name}",
                    tint = KinetixTokens.Colors.TextSecondary
                )
            }
        }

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
                    .testTag("calc_ing_minus_${ingredient.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = "Decrease ${ingredient.name}",
                        tint = KinetixTokens.Colors.TextPrimary
                    )
                }
            }
            Text(
                text = qtyLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                ),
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
                    .testTag("calc_ing_plus_${ingredient.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Increase ${ingredient.name}",
                        tint = KinetixTokens.Colors.TextPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealCalculatorIngredientPickerSheet(
    foods: List<FoodItemCacheEntity>,
    onPickFood: (FoodItemCacheEntity, Double) -> Unit,
    onDismiss: () -> Unit
) {
    var filterText by remember { mutableStateOf("") }
    var servings by remember { mutableDoubleStateOf(1.0) }

    val filtered = remember(foods, filterText) {
        val q = filterText.trim().lowercase()
        if (q.isBlank()) foods.take(30)
        else foods.filter {
            it.name.lowercase().contains(q) || it.brand.lowercase().contains(q)
        }.take(30)
    }

    BottomSheet(
        title = "Add Ingredient",
        subtitle = "Tap any item to add it to your meal",
        largeDetent = true,
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0.5, 1.0, 1.5, 2.0, 3.0).forEach { mult ->
                    val label = if (mult % 1.0 == 0.0) "${mult.toInt()}× serving" else "${mult}× serving"
                    FilterChip(
                        selected = servings == mult,
                        onClick = { servings = mult },
                        label = { Text(label) },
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
                placeholder = { Text("Search roti, dal, eggs, paneer, rice...") },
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
                            onPickFood(food, servings)
                            onDismiss()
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
                                contentDescription = "Add ${food.name}",
                                tint = KinetixTokens.Colors.Accent
                            )
                        }
                    }
                }
            }
        }
    }
}
