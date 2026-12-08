package com.prantiux.pixelgallery.ui.screens.edit.editor.components.effects

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import com.prantiux.pixelgallery.domain.model.editor.Adjustment
import com.prantiux.pixelgallery.domain.model.editor.EffectTool
import com.prantiux.pixelgallery.ui.screens.edit.editor.adjustments.varfilter.VariableFilterTypes
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.adjustment.SelectableItem
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.SupportiveLazyLayout
import com.prantiux.pixelgallery.ui.screens.edit.editor.utils.isApplied

@Composable
fun EffectsSection(
    modifier: Modifier = Modifier,
    appliedAdjustments: List<Adjustment> = emptyList(),
    isSupportingPanel: Boolean,
    onItemClick: (EffectTool) -> Unit = {},
    onLongItemClick: (EffectTool) -> Unit = {}
) {
    val tools = remember { EffectTool.entries.toList() }

    val padding = remember(isSupportingPanel) {
        if (isSupportingPanel) PaddingValues(0.dp) else PaddingValues(horizontal = 12.dp)
    }

    SupportiveLazyLayout(
        modifier = modifier
            .animateContentSize()
            .fillMaxWidth()
            .then(
                if (isSupportingPanel) Modifier
                    .clipToBounds()
                    .clip(RoundedCornerShape(16.dp))
                else Modifier
            ),
        contentPadding = padding,
        isSupportingPanel = isSupportingPanel
    ) {
        items(
            items = tools,
            key = { it.name }
        ) { tool ->
            val filterType = tool.toVariableFilterType()
            SelectableItem(
                icon = tool.icon,
                title = tool.translatedName,
                selected = appliedAdjustments.isApplied(filterType),
                horizontal = isSupportingPanel,
                onItemClick = { onItemClick(tool) },
                onLongItemClick = { onLongItemClick(tool) }
            )
        }
    }
}

fun EffectTool.toVariableFilterType(): VariableFilterTypes = when (this) {
    EffectTool.Pop -> VariableFilterTypes.Pop
    EffectTool.Sharpen -> VariableFilterTypes.Sharpen
    EffectTool.Denoise -> VariableFilterTypes.Denoise
    EffectTool.Posterize -> VariableFilterTypes.Posterize
    EffectTool.Edges -> VariableFilterTypes.Edges
    EffectTool.Borders -> VariableFilterTypes.Borders
}
