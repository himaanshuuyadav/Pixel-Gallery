package com.prantiux.pixelgallery.ui.components

import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Reusable scaffold for sub-pages with GRID layout and an Expressive Expressive-Style Header.
 * 
 * Same as SubPageScaffold but uses LazyVerticalGrid instead of LazyColumn.
 * Perfect for image galleries, album views, and grid-based content.
 * 
 * @param title The main title text
 * @param subtitle Optional subtitle text (ignored in ExpressiveSubHeader)
 * @param onNavigateBack Back navigation callback
 * @param actions Optional action icons in the top bar
 * @param columns Number of grid columns (default 3)
 * @param useCustomCollapseColors Ignored in this implementation
 * @param contentPadding Padding for the grid content
 * @param horizontalArrangement Horizontal arrangement (default 2.dp spacing)
 * @param verticalArrangement Vertical arrangement (default 2.dp spacing)
 * @param content The scrollable grid content using LazyVerticalGrid scope
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubPageScaffoldGrid(
    title: String,
    subtitle: String? = null,
    onNavigateBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    columns: Int = 3,
    useCustomCollapseColors: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(start = 2.dp, end = 2.dp, top = 16.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(2.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(2.dp),
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
    gridModifier: Modifier = Modifier,
    content: LazyGridScope.() -> Unit
) {
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
        val density = androidx.compose.ui.platform.LocalDensity.current
        val navBarBottom = with(density) { WindowInsets.navigationBarsIgnoringVisibility.getBottom(density).toDp() }
        val statusBarTop = with(density) { WindowInsets.statusBarsIgnoringVisibility.getTop(density).toDp() }
        LazyVerticalGrid(
            flingBehavior = rememberExpressiveFlingBehavior(),
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier.fillMaxSize().then(gridModifier),
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
                top = 0.dp, // Moved to Spacer for dragToSelect consistency
                bottom = run {
                    val callerBottom = contentPadding.calculateBottomPadding()
                    if (callerBottom >= navBarBottom) callerBottom else (callerBottom + navBarBottom)
                }
            ),
            horizontalArrangement = horizontalArrangement,
            verticalArrangement = verticalArrangement
        ) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(columns) }) {
                Spacer(modifier = Modifier.height(72.dp + statusBarTop + contentPadding.calculateTopPadding()))
            }
            content()
        }

        ExpressiveSubHeader(
            title = title,
            subtitle = subtitle,
            onNavigateBack = onNavigateBack,
            actions = actions,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
