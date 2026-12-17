package com.prantiux.pixelgallery.ui.screens.edit.editor.components.adjustment

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.prantiux.pixelgallery.domain.model.editor.Adjustment
import com.prantiux.pixelgallery.domain.model.editor.VariableFilter
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.VariableFilterTypes
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.HorizontalScrubber
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.VerticalScrubber
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.icons.MaterialSymbolsRounded
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun AdjustScrubber(
    adjustment: VariableFilterTypes,
    appliedAdjustments: List<Adjustment> = emptyList(),
    modifier: Modifier = Modifier,
    displayValue: (Float) -> String = { (it * 100f).roundToInt().toString() },
    onAdjustmentPreview: (Adjustment) -> Unit = {},
    onAdjustmentChange: (Adjustment) -> Unit = {},
    onCancel: () -> Unit = {},
    onDone: (Adjustment) -> Unit = {},
    isSupportingPanel: Boolean,
) {
    val defaultAdjustment = remember(adjustment, appliedAdjustments) {
        (appliedAdjustments.findLast { it.name.equals(adjustment.name, ignoreCase = true) } as VariableFilter?)
            ?: adjustment.createDefaultFilter()
    }
    var currentAdjustment by remember(defaultAdjustment) {
        mutableStateOf(defaultAdjustment)
    }
    var currentValue by remember(defaultAdjustment) {
        mutableFloatStateOf(currentAdjustment.value)
    }
    val isRotate = adjustment == VariableFilterTypes.Rotate
    val isSharpness = adjustment == VariableFilterTypes.Sharpen
    val toScrubberValue: (Float) -> Float = { raw ->
        when {
            isRotate -> raw
            isSharpness -> ((raw - defaultAdjustment.minValue) / (defaultAdjustment.maxValue - defaultAdjustment.minValue)) * 100f
            else -> raw * 100f
        }
    }
    val fromScrubberValue: (Float) -> Float = { scrubbed ->
        when {
            isRotate -> scrubbed
            isSharpness -> defaultAdjustment.minValue + (scrubbed / 100f) * (defaultAdjustment.maxValue - defaultAdjustment.minValue)
            else -> scrubbed / 100f
        }
    }
    val scrubberMin = toScrubberValue(defaultAdjustment.minValue)
    val scrubberMax = toScrubberValue(defaultAdjustment.maxValue)
    val scrubberDefault = toScrubberValue(defaultAdjustment.defaultValue)
    val handleCancel = {
        val applied = appliedAdjustments.findLast {
            it.name.equals(adjustment.name, ignoreCase = true)
        } as VariableFilter?
        
        if (applied != null) {
            onAdjustmentPreview(applied)
        } else {
            onAdjustmentPreview(adjustment.createDefaultFilter())
        }
        onCancel()
    }
    
    BackHandler {
        handleCancel()
    }

    val isChanged = currentValue != defaultAdjustment.defaultValue
    val wasAlreadyApplied = remember(adjustment, appliedAdjustments) {
        appliedAdjustments.any { it.name.equals(adjustment.name, ignoreCase = true) }
    }
    val canConfirm = isChanged || wasAlreadyApplied

    if (isSupportingPanel) {
        Column(
            modifier = modifier.fillMaxWidth(0.5f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VerticalScrubber(
                minValue = scrubberMin,
                maxValue = scrubberMax,
                defaultValue = scrubberDefault,
                allowNegative = defaultAdjustment.minValue < 0f,
                currentValue = toScrubberValue(currentValue),
                displayValue = { scrubbed ->
                    if (isSharpness) "${scrubbed.roundToInt()}" else displayValue(fromScrubberValue(scrubbed))
                },
                onValueChanged = { _, newValue ->
                    val resolved = fromScrubberValue(newValue)
                    currentValue = resolved
                    currentAdjustment = adjustment.createFilter(resolved)
                    onAdjustmentPreview(currentAdjustment)
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, start = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { handleCancel() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(width = 56.dp, height = 44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = FontIcons.Close,
                            fontFamily = MaterialSymbolsRounded,
                            fontSize = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = adjustment.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    onClick = { onDone(currentAdjustment) },
                    enabled = canConfirm,
                    shape = CircleShape,
                    color = if (canConfirm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(width = 56.dp, height = 44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = FontIcons.Done,
                            fontFamily = MaterialSymbolsRounded,
                            fontSize = 22.sp,
                            color = if (canConfirm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    } else {
        Column(modifier = modifier) {
            HorizontalScrubber(
                modifier = Modifier,
                sharedTransitionKey = adjustment.name,
                icon = adjustment.icon,
                minValue = scrubberMin,
                maxValue = scrubberMax,
                defaultValue = scrubberDefault,
                allowNegative = defaultAdjustment.minValue < 0f,
                currentValue = toScrubberValue(currentValue),
                displayValue = { scrubbed ->
                    if (isSharpness) "${scrubbed.roundToInt()}" else displayValue(fromScrubberValue(scrubbed))
                },
                onReset = {
                    val defaultVal = defaultAdjustment.defaultValue
                    currentValue = defaultVal
                    currentAdjustment = adjustment.createFilter(defaultVal)
                    onAdjustmentPreview(currentAdjustment)
                },
                onValueChanged = { _, newValue ->
                    val resolved = fromScrubberValue(newValue)
                    currentValue = resolved
                    currentAdjustment = adjustment.createFilter(resolved)
                    onAdjustmentPreview(currentAdjustment)
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { handleCancel() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(width = 64.dp, height = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = FontIcons.Close,
                            fontFamily = MaterialSymbolsRounded,
                            fontSize = 24.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = adjustment.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    onClick = { onDone(currentAdjustment) },
                    enabled = canConfirm,
                    shape = CircleShape,
                    color = if (canConfirm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(width = 64.dp, height = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = FontIcons.Done,
                            fontFamily = MaterialSymbolsRounded,
                            fontSize = 24.sp,
                            color = if (canConfirm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    }
}
