package com.prantiux.pixelgallery.ui.screens.edit.editor.components.markup

import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons

import android.graphics.Color.HSVToColor
import android.graphics.Color.colorToHSV
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.domain.model.editor.DrawMode
import com.prantiux.pixelgallery.domain.model.editor.DrawType
import com.prantiux.pixelgallery.domain.model.editor.MarkupItems
import com.prantiux.pixelgallery.domain.model.editor.PathProperties
import com.prantiux.pixelgallery.domain.model.editor.TextAnnotation
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.adjustment.SelectableItem
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.SupportiveLayout
import com.prantiux.pixelgallery.ui.screens.edit.editor.components.core.SupportiveLazyLayout
import com.prantiux.pixelgallery.ui.screens.edit.editor.util.horizontalFadingEdge

private val presetColors = listOf(
    Color(0xFF1A1A1A),
    Color.Red,
    Color(0xFFFF6D00),
    Color.Yellow,
    Color(0xFF00C853),
    Color(0xFF00BFA5),
    Color(0xFF2962FF),
    Color(0xFF6200EA),
    Color.Magenta,
    Color(0xFFFF80AB),
    Color(0xFF8D6E63),
    Color(0xFF78909C),
    Color.White
)

@Composable
fun MarkupSelector(
    drawMode: DrawMode,
    setDrawMode: (DrawMode) -> Unit,
    drawType: DrawType,
    setDrawType: (DrawType) -> Unit,
    isSupportingPanel: Boolean,
    currentPathProperty: PathProperties,
    setCurrentPathProperty: (PathProperties) -> Unit,
    onRequestTextInput: () -> Unit = {},
    textAnnotations: List<TextAnnotation> = emptyList(),
    onTextAnnotationsChange: (List<TextAnnotation>) -> Unit = {},
    selectedTextIndex: Int = -1,
) {
    if (isSupportingPanel) {
        MarkupSelectorTablet(
            drawMode = drawMode,
            setDrawMode = setDrawMode,
            drawType = drawType,
            setDrawType = setDrawType,
            currentPathProperty = currentPathProperty,
            setCurrentPathProperty = setCurrentPathProperty,
            onRequestTextInput = onRequestTextInput
        )
    } else {
        MarkupSelectorPhone(
            drawMode = drawMode,
            setDrawMode = setDrawMode,
            drawType = drawType,
            setDrawType = setDrawType,
            currentPathProperty = currentPathProperty,
            setCurrentPathProperty = setCurrentPathProperty,
            onRequestTextInput = onRequestTextInput,
            textAnnotations = textAnnotations,
            onTextAnnotationsChange = onTextAnnotationsChange,
            selectedTextIndex = selectedTextIndex
        )
    }
}

@Composable
private fun MarkupSelectorPhone(
    drawMode: DrawMode,
    setDrawMode: (DrawMode) -> Unit,
    drawType: DrawType,
    setDrawType: (DrawType) -> Unit,
    currentPathProperty: PathProperties,
    setCurrentPathProperty: (PathProperties) -> Unit,
    onRequestTextInput: () -> Unit = {},
    textAnnotations: List<TextAnnotation> = emptyList(),
    onTextAnnotationsChange: (List<TextAnnotation>) -> Unit = {},
    selectedTextIndex: Int = -1,
) {
    var showSizeSelector by remember { mutableStateOf(false) }
    var showCustomColorSelector by remember { mutableStateOf(false) }

    val latestPathProperty by rememberUpdatedState(currentPathProperty)
    val latestTextAnnotations by rememberUpdatedState(textAnnotations)
    val latestSelectedTextIndex by rememberUpdatedState(selectedTextIndex)
    val latestIsText by rememberUpdatedState(drawMode == DrawMode.Text)
    val latestSetPathProperty by rememberUpdatedState(setCurrentPathProperty)
    val latestOnTextAnnotationsChange by rememberUpdatedState(onTextAnnotationsChange)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(visible = showSizeSelector && drawMode != DrawMode.Text && drawMode != DrawMode.Touch) {
            MarkupSizeSelector(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                currentPathProperty = currentPathProperty,
                setCurrentPathProperty = setCurrentPathProperty,
                isSupportingPanel = false
            )
        }

        AnimatedVisibility(visible = showCustomColorSelector && (drawMode == DrawMode.Draw || (drawMode == DrawMode.Text && selectedTextIndex in textAnnotations.indices))) {
            val activeColor = if (drawMode == DrawMode.Text && selectedTextIndex in textAnnotations.indices) {
                textAnnotations[selectedTextIndex].color
            } else {
                currentPathProperty.color
            }
            MarkupColorSelector(
                modifier = Modifier.padding(horizontal = 16.dp),
                currentPathProperty = currentPathProperty.copy(color = activeColor),
                setCurrentPathProperty = { updatedProp ->
                    if (drawMode == DrawMode.Text && selectedTextIndex in textAnnotations.indices) {
                        val updatedList = textAnnotations.toMutableList()
                        updatedList[selectedTextIndex] = updatedList[selectedTextIndex].copy(color = updatedProp.color)
                        onTextAnnotationsChange(updatedList)
                    } else {
                        setCurrentPathProperty(updatedProp)
                    }
                },
                isSupportingPanel = false
            )
        }

        // Tool type tabs (Pen / Highlighter / Marker / Text / Eraser / Pan)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .horizontalFadingEdge(0.06f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.Center
        ) {
            val isPen = drawMode == DrawMode.Draw && drawType == DrawType.Stylus
            val isHighlighter = drawMode == DrawMode.Draw && drawType == DrawType.Highlighter
            val isMarker = drawMode == DrawMode.Draw && drawType == DrawType.Marker
            val isText = drawMode == DrawMode.Text
            val isEraser = drawMode == DrawMode.Erase
            val isPan = drawMode == DrawMode.Touch

            @Composable
            fun toolTab(label: String, selected: Boolean, onClick: () -> Unit) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 14.sp
                    ),
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            toolTab(stringResource(R.string.editor_pen), isPen) {
                setDrawMode(DrawMode.Draw)
                setDrawType(DrawType.Stylus)
            }
            toolTab(stringResource(R.string.editor_highlighter), isHighlighter) {
                setDrawMode(DrawMode.Draw)
                setDrawType(DrawType.Highlighter)
            }
            toolTab(MarkupItems.Marker.translatedName, isMarker) {
                setDrawMode(DrawMode.Draw)
                setDrawType(DrawType.Marker)
            }
            toolTab(stringResource(R.string.editor_text), isText) {
                showSizeSelector = false
                setDrawMode(DrawMode.Text)
                if (textAnnotations.isEmpty()) {
                    onRequestTextInput()
                }
            }
            toolTab(stringResource(R.string.editor_eraser), isEraser) {
                showCustomColorSelector = false
                setDrawMode(DrawMode.Erase)
            }
            toolTab(MarkupItems.Pan.translatedName, isPan) {
                showSizeSelector = false
                showCustomColorSelector = false
                setDrawMode(DrawMode.Touch)
            }
        }

        val isText = drawMode == DrawMode.Text
        val textColorsEnabled = !isText || selectedTextIndex in textAnnotations.indices

        val toolIcon = when {
            drawMode == DrawMode.Draw && drawType == DrawType.Stylus -> MarkupItems.Stylus.icon
            drawMode == DrawMode.Draw && drawType == DrawType.Highlighter -> MarkupItems.Highlighter.icon
            drawMode == DrawMode.Draw && drawType == DrawType.Marker -> MarkupItems.Marker.icon
            isText -> FontIcons.TextFields
            drawMode == DrawMode.Erase -> MarkupItems.Eraser.icon
            drawMode == DrawMode.Touch -> MarkupItems.Pan.icon
            else -> FontIcons.Edit
        }

        val effectiveColor = if (isText && selectedTextIndex in textAnnotations.indices) {
            textAnnotations[selectedTextIndex].color
        } else {
            currentPathProperty.color.copy(alpha = 1f)
        }

        // Color & tool options row in pill-shaped container
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
                    shape = CircleShape
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stroke size toggle (active for brush & eraser tools)
            val canResizeStroke = drawMode == DrawMode.Draw || drawMode == DrawMode.Erase
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (canResizeStroke) Modifier.clickable {
                            showSizeSelector = !showSizeSelector
                            if (showSizeSelector) showCustomColorSelector = false
                        } else Modifier
                    )
                    .background(
                        if (showSizeSelector && canResizeStroke) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else Color.Transparent
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                FontIcon(
                    unicode = toolIcon,
                    contentDescription = if (canResizeStroke) "Toggle stroke size" else null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (textColorsEnabled) 1f else 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (drawMode == DrawMode.Touch) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Drag to pan or pinch to zoom",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
            } else if (isText && !textColorsEnabled) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.editor_add_or_select_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        textAlign = TextAlign.Center
                    )
                }
            } else if (drawMode == DrawMode.Erase) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 32.dp)
                        .clip(CircleShape)
                        .clickable { showSizeSelector = !showSizeSelector },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Eraser size: ${currentPathProperty.strokeWidth.toInt()} px",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalFadingEdge(0.06f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(4.dp))
                    presetColors.forEach { color ->
                        val isSelected = effectiveColor == color ||
                            (color == Color(0xFF1A1A1A) && effectiveColor == Color.Black)

                        var isPressed by remember { mutableStateOf(false) }
                        val scale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (isPressed) 0.85f else 1f,
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessLow
                            ),
                            label = "colorScale"
                        )

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .then(
                                    if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .padding(4.dp)
                                .background(color = color, shape = CircleShape)
                                .clip(CircleShape)
                                .pointerInput(color) {
                                    detectTapGestures(
                                        onPress = {
                                            isPressed = true
                                            try { awaitRelease() } finally { isPressed = false }
                                        },
                                        onTap = {
                                            if (latestIsText && latestSelectedTextIndex in latestTextAnnotations.indices) {
                                                val updated = latestTextAnnotations.toMutableList()
                                                updated[latestSelectedTextIndex] = updated[latestSelectedTextIndex].copy(color = color)
                                                latestOnTextAnnotationsChange(updated)
                                            } else {
                                                val preservedAlpha = latestPathProperty.color.alpha
                                                latestSetPathProperty(latestPathProperty.copy(color = color.copy(alpha = preservedAlpha)))
                                            }
                                        }
                                    )
                                }
                        )
                    }
                    // Custom HSV color mixer toggle
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (showCustomColorSelector) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                            )
                            .clickable {
                                showCustomColorSelector = !showCustomColorSelector
                                if (showCustomColorSelector) showSizeSelector = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        FontIcon(
                            unicode = FontIcons.Palette,
                            contentDescription = "Custom color",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
        }
    }
}

@Composable
private fun MarkupSelectorTablet(
    drawMode: DrawMode,
    setDrawMode: (DrawMode) -> Unit,
    drawType: DrawType,
    setDrawType: (DrawType) -> Unit,
    currentPathProperty: PathProperties,
    setCurrentPathProperty: (PathProperties) -> Unit,
    onRequestTextInput: () -> Unit = {},
) {
    val padding = remember { PaddingValues(0.dp) }

    SupportiveLayout(
        isSupportingPanel = true
    ) {
        HSVColorBars(
            modifier = Modifier.padding(end = 8.dp),
            enabled = drawMode == DrawMode.Draw,
            currentColor = currentPathProperty.color,
            isSupportingPanel = true,
            onHueChange = { hue ->
                val hsv = FloatArray(3)
                colorToHSV(currentPathProperty.color.toArgb(), hsv)
                hsv[0] = hue
                val newColor = Color(
                    HSVToColor((currentPathProperty.color.alpha * 255).toInt(), hsv)
                )
                setCurrentPathProperty(currentPathProperty.copy(color = newColor))
            },
            onVibrancyChange = { vibrancy ->
                val hsv = FloatArray(3)
                colorToHSV(currentPathProperty.color.toArgb(), hsv)
                hsv[2] = vibrancy
                val newColor = Color(
                    HSVToColor((currentPathProperty.color.alpha * 255).toInt(), hsv)
                )
                setCurrentPathProperty(currentPathProperty.copy(color = newColor))
            },
            onSaturationChange = { saturation ->
                val hsv = FloatArray(3)
                colorToHSV(currentPathProperty.color.toArgb(), hsv)
                hsv[1] = saturation
                val newColor = Color(
                    HSVToColor((currentPathProperty.color.alpha * 255).toInt(), hsv)
                )
                setCurrentPathProperty(currentPathProperty.copy(color = newColor))
            }
        )

        SupportiveLazyLayout(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .clip(RoundedCornerShape(16.dp)),
            isSupportingPanel = true,
            contentPadding = padding
        ) {
            itemsIndexed(
                items = MarkupItems.entries,
                key = { _, it -> it.name }
            ) { index, item ->
                val isSelected = remember(item, drawMode, drawType) {
                    when (item) {
                        MarkupItems.Stylus -> drawMode == DrawMode.Draw && drawType == DrawType.Stylus
                        MarkupItems.Highlighter -> drawMode == DrawMode.Draw && drawType == DrawType.Highlighter
                        MarkupItems.Marker -> drawMode == DrawMode.Draw && drawType == DrawType.Marker
                        MarkupItems.Text -> drawMode == DrawMode.Text
                        MarkupItems.Eraser -> drawMode == DrawMode.Erase
                        MarkupItems.Pan -> drawMode == DrawMode.Touch
                    }
                }
                SelectableItem(
                    icon = item.icon,
                    title = item.translatedName,
                    selected = isSelected,
                    horizontal = true,
                    onItemClick = {
                        when (item) {
                            MarkupItems.Stylus -> {
                                setDrawMode(DrawMode.Draw)
                                setDrawType(DrawType.Stylus)
                            }
                            MarkupItems.Highlighter -> {
                                setDrawMode(DrawMode.Draw)
                                setDrawType(DrawType.Highlighter)
                            }
                            MarkupItems.Marker -> {
                                setDrawMode(DrawMode.Draw)
                                setDrawType(DrawType.Marker)
                            }
                            MarkupItems.Text -> {
                                setDrawMode(DrawMode.Text)
                                onRequestTextInput()
                            }
                            MarkupItems.Eraser -> {
                                setDrawMode(DrawMode.Erase)
                            }
                            MarkupItems.Pan -> {
                                setDrawMode(DrawMode.Touch)
                            }
                        }
                    }
                )
                if (index < MarkupItems.entries.size - 1) {
                    Spacer(modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
