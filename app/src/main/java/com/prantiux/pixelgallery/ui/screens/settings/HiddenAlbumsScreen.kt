package com.prantiux.pixelgallery.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.data.SettingsDataStore
import com.prantiux.pixelgallery.ui.components.ExpressiveSubHeader
import com.prantiux.pixelgallery.ui.components.PremiumEmptyState
import com.prantiux.pixelgallery.ui.utils.rememberExpressiveFlingBehavior
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.theme.ExpressiveListShape
import com.prantiux.pixelgallery.ui.theme.ListItemPosition
import com.prantiux.pixelgallery.viewmodel.MediaViewModel
import kotlinx.coroutines.launch

@Composable
fun HiddenAlbumsScreen(
    viewModel: MediaViewModel,
    settingsDataStore: SettingsDataStore,
    onNavigateToAlbum: (String) -> Unit = {},
    onBackClick: () -> Unit
) {
    val allAlbums by viewModel.allAlbumsFlow.collectAsState()
    val hiddenAlbumIds by settingsDataStore.hiddenAlbumsFlow.collectAsState(initial = emptySet())
    val exitingIds by viewModel.pendingVisibilityExitIds.collectAsState()

    val hiddenAlbums = remember(allAlbums, hiddenAlbumIds) {
        allAlbums.filter { it.id in hiddenAlbumIds }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        AnimatedContent(
            targetState = hiddenAlbums.isEmpty(),
            transitionSpec = {
                (fadeIn(animationSpec = tween(280)) + scaleIn(initialScale = 0.96f, animationSpec = tween(280)))
                    .togetherWith(fadeOut(animationSpec = tween(180)))
            },
            label = "hidden_albums_content"
        ) { isEmpty ->
            if (isEmpty) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PremiumEmptyState(
                        icon = FontIcons.VisibilityOff,
                        title = stringResource(R.string.no_hidden_albums),
                        subtitle = stringResource(R.string.no_hidden_albums_subtitle),
                        variant = com.prantiux.pixelgallery.ui.components.EmptyStateVariant.HIDDEN_ALBUMS,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 72.dp)
                    )
                }
            } else {
                LazyColumn(
                    flingBehavior = rememberExpressiveFlingBehavior(),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 72.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp,
                        bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(hiddenAlbums, key = { _, album -> album.id }) { index, album ->
                        val position = when {
                            hiddenAlbums.size == 1 -> ListItemPosition.SINGLE
                            index == 0 -> ListItemPosition.TOP
                            index == hiddenAlbums.lastIndex -> ListItemPosition.BOTTOM
                            else -> ListItemPosition.MIDDLE
                        }
                        AnimatedVisibility(
                            visible = album.id !in exitingIds,
                            exit = fadeOut(tween(220)) +
                                scaleOut(targetScale = 0.92f, animationSpec = tween(220)) +
                                shrinkVertically(tween(240), shrinkTowards = Alignment.Top),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                        ) {
                            Surface(
                                onClick = {
                                    if (album.id !in exitingIds) {
                                        onNavigateToAlbum(album.id)
                                    }
                                },
                                shape = ExpressiveListShape(position),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        if (album.coverUri != null) {
                                            val thumbContext = androidx.compose.ui.platform.LocalContext.current
                                            val thumbRequest = remember(album.coverUri, thumbContext) {
                                                coil.request.ImageRequest.Builder(thumbContext)
                                                    .data(album.coverUri)
                                                    .size(160)
                                                    .crossfade(150)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = thumbRequest,
                                                contentDescription = album.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                FontIcon(
                                                    unicode = FontIcons.Folder,
                                                    contentDescription = null,
                                                    size = 24.sp,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = album.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = pluralStringResource(R.plurals.item_count, album.itemCount, album.itemCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            viewModel.setAlbumHidden(
                                                albumId = album.id,
                                                hidden = false,
                                                albumName = album.name,
                                                animateCardExit = true
                                            )
                                        },
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        Text(
                                            text = stringResource(R.string.unhide_album),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ExpressiveSubHeader(
            title = stringResource(R.string.hidden_albums),
            subtitle = "Tap an album to view, or Unhide to restore",
            onNavigateBack = onBackClick,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
