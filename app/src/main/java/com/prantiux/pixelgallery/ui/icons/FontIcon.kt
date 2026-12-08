package com.prantiux.pixelgallery.ui.icons

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private val AutoMirroredGlyphs = setOf(
    FontIcons.ArrowBack,
    FontIcons.KeyboardArrowRight,
    FontIcons.ChevronRight
)

/**
 * Reusable Font Icon Composable
 * 
 * Renders a Google Material Symbols Rounded icon using the font file.
 * 
 * @param unicode The unicode character for the icon (e.g., "\ue5d2" for "close")
 * @param contentDescription Accessibility description for screen readers
 * @param modifier Modifier to apply to the icon
 * @param size Size of the icon in sp (default: 24.sp)
 * @param tint Color to tint the icon (default: LocalContentColor)
 * @param filled Whether to use filled variant (default: false)
 * @param autoMirror Whether to flip horizontally in RTL layouts (defaults to true for directional glyphs)
 * @param allowFontScaling Whether to scale with the system font scale (default: false to protect fixed icon chrome)
 */
@Composable
fun FontIcon(
    unicode: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: TextUnit = 24.sp,
    tint: Color = LocalContentColor.current,
    filled: Boolean = false,
    autoMirror: Boolean = unicode in AutoMirroredGlyphs,
    allowFontScaling: Boolean = false
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val effectiveSize = if (!allowFontScaling && size.isSp && density.fontScale > 0f) {
        (size.value / density.fontScale).sp
    } else {
        size
    }
    val shouldMirror = autoMirror && layoutDirection == LayoutDirection.Rtl

    // To match standard Icon behavior, we center the text inside a Box
    // of a fixed size, and strip out intrinsic font padding.
    Box(
        modifier = modifier
            .graphicsLayer {
                if (shouldMirror) {
                    scaleX = -1f
                }
            }
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        this.contentDescription = contentDescription
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = unicode,
            fontFamily = if (filled) MaterialSymbolsRoundedFilled else MaterialSymbolsRounded,
            fontSize = effectiveSize,
            color = tint,
            style = LocalTextStyle.current.merge(
                TextStyle(
                    lineHeight = effectiveSize,
                    letterSpacing = 0.sp,
                    platformStyle = PlatformTextStyle(
                        includeFontPadding = false
                    ),
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both
                    )
                )
            )
        )
    }
}

