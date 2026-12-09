@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.prantiux.pixelgallery.ui.components

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.prantiux.pixelgallery.R
import com.prantiux.pixelgallery.data.update.ApkDownloadProgress
import com.prantiux.pixelgallery.data.update.GitHubAsset
import com.prantiux.pixelgallery.data.update.GitHubRelease
import com.prantiux.pixelgallery.data.update.GitHubUpdateManager
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons
import com.prantiux.pixelgallery.ui.theme.ExpressiveListShape
import com.prantiux.pixelgallery.ui.theme.ListItemPosition
import com.prantiux.pixelgallery.ui.utils.bounceClick
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

sealed class UpdateCheckSheetState {
    data object Checking : UpdateCheckSheetState()
    data class UpdateAvailable(val release: GitHubRelease) : UpdateCheckSheetState()
    data class UpToDate(val currentVersion: String) : UpdateCheckSheetState()
    data object NoReleasesYet : UpdateCheckSheetState()
    data class Error(val message: String) : UpdateCheckSheetState()
}

private sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(val progress: ApkDownloadProgress) : UpdateDownloadState()
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState()
    data class NeedsPermission(val apkFile: File) : UpdateDownloadState()
    data class Failed(val message: String) : UpdateDownloadState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateCheckBottomSheet(
    state: UpdateCheckSheetState,
    currentVersion: String,
    onRetry: () -> Unit,
    onViewChangelog: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var lockSheetDismiss by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = {
            if (!lockSheetDismiss) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        AnimatedContent(
            targetState = state,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            transitionSpec = {
                (fadeIn(animationSpec = tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)))
                    .togetherWith(fadeOut(animationSpec = tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)))
                    .using(SizeTransform(clip = false))
            },
            label = "update_check_sheet_transition"
        ) { target ->
            when (target) {
                is UpdateCheckSheetState.Checking -> {
                    lockSheetDismiss = false
                    CheckingStatusContent(onCancel = onDismiss)
                }
                is UpdateCheckSheetState.UpdateAvailable -> {
                    UpdateAvailableSheetContent(
                        release = target.release,
                        currentVersion = currentVersion,
                        onBusyChanged = { busy -> lockSheetDismiss = busy },
                        onDismiss = onDismiss
                    )
                }
                is UpdateCheckSheetState.UpToDate -> {
                    lockSheetDismiss = false
                    UpToDateStatusContent(
                        currentVersion = target.currentVersion,
                        onViewChangelog = onViewChangelog,
                        onDismiss = onDismiss
                    )
                }
                is UpdateCheckSheetState.NoReleasesYet -> {
                    lockSheetDismiss = false
                    NoReleasesYetStatusContent(onDismiss = onDismiss)
                }
                is UpdateCheckSheetState.Error -> {
                    lockSheetDismiss = false
                    ErrorStatusContent(
                        errorMessage = target.message,
                        onRetry = onRetry,
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateBottomSheet(
    release: GitHubRelease,
    currentVersion: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isBusy by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isBusy) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            UpdateAvailableSheetContent(
                release = release,
                currentVersion = currentVersion,
                onBusyChanged = { busy -> isBusy = busy },
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun CheckingStatusContent(
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ExpressiveLoadingIndicator(size = 64.dp)

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.update_checking_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.update_checking_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        FilledTonalButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .bounceClick(),
            shape = RoundedCornerShape(25.dp)
        ) {
            Text(
                text = stringResource(R.string.cancel),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun UpToDateStatusContent(
    currentVersion: String,
    onViewChangelog: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val cleanVersion = currentVersion.removePrefix("v").removePrefix("V")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 6.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedStatusBadge(
            shape = MaterialShapes.Cookie7Sided.toShape(),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconUnicode = FontIcons.CheckCircle,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            slowRotate = true
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.update_up_to_date_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        VersionPillChip(
            text = "v$cleanVersion",
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            contentColor = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.update_up_to_date_subtitle, cleanVersion),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (onViewChangelog != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onViewChangelog()
                    },
                    modifier = Modifier
                        .weight(0.45f)
                        .height(52.dp)
                        .bounceClick(),
                    shape = RoundedCornerShape(
                        topStart = 26.dp,
                        bottomStart = 26.dp,
                        topEnd = 10.dp,
                        bottomEnd = 10.dp
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.view_changelog),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.55f)
                        .height(52.dp)
                        .bounceClick(),
                    shape = RoundedCornerShape(
                        topStart = 10.dp,
                        bottomStart = 10.dp,
                        topEnd = 26.dp,
                        bottomEnd = 26.dp
                    )
                ) {
                    Text(
                        text = stringResource(R.string.update_done),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(26.dp)
            ) {
                Text(
                    text = stringResource(R.string.update_done),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun NoReleasesYetStatusContent(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 6.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedStatusBadge(
            shape = MaterialShapes.SoftBurst.toShape(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconUnicode = FontIcons.AutoFixHigh,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            slowRotate = true
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.update_no_releases_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        VersionPillChip(
            text = "${GitHubUpdateManager.REPO_OWNER}/${GitHubUpdateManager.REPO_NAME}",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.update_no_releases_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = {
                    GitHubUpdateManager.openUrl(context, GitHubUpdateManager.RELEASES_HTML_URL)
                    onDismiss()
                },
                modifier = Modifier
                    .weight(0.45f)
                    .height(52.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(
                    topStart = 26.dp,
                    bottomStart = 26.dp,
                    topEnd = 10.dp,
                    bottomEnd = 10.dp
                ),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.update_open_github),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(0.55f)
                    .height(52.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(
                    topStart = 10.dp,
                    bottomStart = 10.dp,
                    topEnd = 26.dp,
                    bottomEnd = 26.dp
                )
            ) {
                Text(
                    text = stringResource(R.string.update_done),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ErrorStatusContent(
    errorMessage: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 6.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedStatusBadge(
            shape = MaterialShapes.Cookie6Sided.toShape(),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            iconUnicode = FontIcons.Refresh,
            iconTint = MaterialTheme.colorScheme.onErrorContainer,
            slowRotate = false
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.update_error_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = errorMessage.ifBlank { stringResource(R.string.update_error_subtitle) },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(0.4f)
                    .height(52.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(
                    topStart = 26.dp,
                    bottomStart = 26.dp,
                    topEnd = 10.dp,
                    bottomEnd = 10.dp
                )
            ) {
                Text(
                    text = stringResource(R.string.close),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = onRetry,
                modifier = Modifier
                    .weight(0.6f)
                    .height(52.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(
                    topStart = 10.dp,
                    bottomStart = 10.dp,
                    topEnd = 26.dp,
                    bottomEnd = 26.dp
                )
            ) {
                FontIcon(
                    unicode = FontIcons.Refresh,
                    contentDescription = null,
                    size = 18.sp,
                    tint = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.update_retry),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AnimatedStatusBadge(
    shape: Shape,
    containerColor: Color,
    iconUnicode: String,
    iconTint: Color,
    slowRotate: Boolean
) {
    val enterScale = remember { Animatable(0.65f) }
    LaunchedEffect(shape) {
        enterScale.snapTo(0.65f)
        enterScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    val spinModifier = if (slowRotate) {
        val infiniteTransition = rememberInfiniteTransition(label = "status_badge_spin")
        val spin by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "status_spin"
        )
        Modifier.rotate(spin)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .size(72.dp)
            .scale(enterScale.value),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .then(spinModifier)
                .clip(shape)
                .background(containerColor)
        )
        FontIcon(
            unicode = iconUnicode,
            contentDescription = null,
            size = 32.sp,
            tint = iconTint
        )
    }
}

@Composable
private fun UpdateAvailableSheetContent(
    release: GitHubRelease,
    currentVersion: String,
    onBusyChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val updateManager = remember(context) { GitHubUpdateManager(context) }
    val apkAsset = remember(release) { GitHubUpdateManager.pickApkAsset(release.assets) }

    var downloadState by remember(release.tagName) {
        mutableStateOf<UpdateDownloadState>(UpdateDownloadState.Idle)
    }

    LaunchedEffect(downloadState) {
        onBusyChanged(downloadState is UpdateDownloadState.Downloading)
    }

    // Re-check install unknown sources permission when user returns from system Settings.
    DisposableEffect(lifecycleOwner, downloadState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val state = downloadState
                if (state is UpdateDownloadState.NeedsPermission &&
                    GitHubUpdateManager.canRequestPackageInstalls(context)
                ) {
                    downloadState = UpdateDownloadState.ReadyToInstall(state.apkFile)
                    GitHubUpdateManager.installApk(context, state.apkFile)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "update_badge")
    val slowSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "badge_spin"
    )
    val badgeScale by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_breath"
    )

    val launchDownload: () -> Unit = {
        val asset = apkAsset
        if (asset == null) {
            GitHubUpdateManager.openUrl(context, release.htmlUrl)
            onDismiss()
        } else {
            scope.launch {
                downloadState = UpdateDownloadState.Downloading(
                    ApkDownloadProgress(0L, asset.size, 0f)
                )
                val downloaded = updateManager.downloadApk(asset) { progress ->
                    downloadState = UpdateDownloadState.Downloading(progress)
                }
                if (downloaded == null) {
                    downloadState = UpdateDownloadState.Failed(
                        context.getString(R.string.update_download_failed)
                    )
                } else if (GitHubUpdateManager.canRequestPackageInstalls(context)) {
                    downloadState = UpdateDownloadState.ReadyToInstall(downloaded)
                    GitHubUpdateManager.installApk(context, downloaded)
                } else {
                    downloadState = UpdateDownloadState.NeedsPermission(downloaded)
                    Toast.makeText(
                        context,
                        context.getString(R.string.update_permission_required_toast),
                        Toast.LENGTH_LONG
                    ).show()
                    GitHubUpdateManager.openInstallUnknownAppsSettings(context)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp)
    ) {
        // Hero Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .scale(badgeScale),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .rotate(slowSpin)
                        .clip(MaterialShapes.Cookie6Sided.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer)
                )
                FontIcon(
                    unicode = FontIcons.AutoFixHigh,
                    contentDescription = null,
                    size = 26.sp,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_available_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VersionPillChip(
                        text = "${currentVersion.removePrefix("v")} -> ${release.tagName}",
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                    if (apkAsset != null && apkAsset.size > 0L) {
                        VersionPillChip(
                            text = formatAssetSize(apkAsset.size),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (release.prerelease) {
                        VersionPillChip(
                            text = "Pre-release",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        // Release title if distinct from tag
        val cleanTitle = release.name.trim()
        if (cleanTitle.isNotEmpty() && !cleanTitle.equals(release.tagName, ignoreCase = true)) {
            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }

        // Scrollable Markdown release notes
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 100.dp, max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ReleaseMarkdownBody(
                markdown = release.body,
                onOpenUrl = { url -> GitHubUpdateManager.openUrl(context, url) }
            )
        }

        // Live APK Download / Permission Status Card
        AnimatedVisibility(
            visible = downloadState !is UpdateDownloadState.Idle,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.padding(top = 14.dp)) {
                DownloadStatusBanner(
                    state = downloadState,
                    apkAsset = apkAsset
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Asymmetric Split Pill Action Buttons (40% Later / 60% Primary action)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isDownloading = downloadState is UpdateDownloadState.Downloading
            FilledTonalButton(
                onClick = onDismiss,
                enabled = !isDownloading,
                modifier = Modifier
                    .weight(0.4f)
                    .height(52.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(
                    topStart = 26.dp,
                    bottomStart = 26.dp,
                    topEnd = 10.dp,
                    bottomEnd = 10.dp
                ),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.update_later),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val primaryLabel = when (downloadState) {
                is UpdateDownloadState.Downloading -> stringResource(R.string.update_downloading)
                is UpdateDownloadState.NeedsPermission -> stringResource(R.string.update_allow_install)
                is UpdateDownloadState.ReadyToInstall -> stringResource(R.string.update_install_now)
                is UpdateDownloadState.Failed -> stringResource(R.string.update_open_release)
                is UpdateDownloadState.Idle -> {
                    if (apkAsset != null) {
                        stringResource(R.string.update_download_install)
                    } else {
                        stringResource(R.string.update_open_release)
                    }
                }
            }

            Button(
                onClick = {
                    when (val current = downloadState) {
                        is UpdateDownloadState.Downloading -> Unit
                        is UpdateDownloadState.NeedsPermission -> {
                            GitHubUpdateManager.openInstallUnknownAppsSettings(context)
                        }
                        is UpdateDownloadState.ReadyToInstall -> {
                            val launched = GitHubUpdateManager.installApk(context, current.apkFile)
                            if (!launched) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.update_install_failed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        is UpdateDownloadState.Failed -> {
                            GitHubUpdateManager.openUrl(context, release.htmlUrl)
                            onDismiss()
                        }
                        is UpdateDownloadState.Idle -> {
                            launchDownload()
                        }
                    }
                },
                enabled = !isDownloading,
                modifier = Modifier
                    .weight(0.6f)
                    .height(52.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(
                    topStart = 10.dp,
                    bottomStart = 10.dp,
                    topEnd = 26.dp,
                    bottomEnd = 26.dp
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp)
            ) {
                if (apkAsset != null && downloadState is UpdateDownloadState.Idle) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_update_download),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogBottomSheet(
    releases: List<GitHubRelease>,
    currentVersion: String,
    onDismiss: () -> Unit,
    onOpenUpdateSheet: ((GitHubRelease) -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaterialShapes.Cookie6Sided.toShape())
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    FontIcon(
                        unicode = FontIcons.History,
                        contentDescription = null,
                        size = 24.sp,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.view_changelog),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    VersionPillChip(
                        text = "Installed v${currentVersion.removePrefix("v")}",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (releases.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ExpressiveListShape(ListItemPosition.SINGLE),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = stringResource(R.string.no_releases_available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(releases, key = { idx, item -> "${item.tagName}_$idx" }) { index, release ->
                        val isLatest = index == 0
                        val isCurrent = release.tagName.removePrefix("v")
                            .equals(currentVersion.removePrefix("v"), ignoreCase = true)
                        val isNewer = GitHubUpdateManager.isNewerVersion(release.tagName, currentVersion)

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        VersionPillChip(
                                            text = release.tagName,
                                            containerColor = if (isLatest) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            contentColor = if (isLatest) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        if (isCurrent) {
                                            VersionPillChip(
                                                text = stringResource(R.string.update_installed_badge),
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        } else if (isNewer && isLatest && onOpenUpdateSheet != null) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier.clickable {
                                                    onDismiss()
                                                    onOpenUpdateSheet(release)
                                                }
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.update_action_short),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    val shortDate = release.publishedAt?.take(10).orEmpty()
                                    if (shortDate.isNotEmpty()) {
                                        Text(
                                            text = shortDate,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                ReleaseMarkdownBody(
                                    markdown = release.body,
                                    onOpenUrl = { url -> GitHubUpdateManager.openUrl(context, url) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .bounceClick(),
                shape = RoundedCornerShape(25.dp)
            ) {
                Text(
                    text = stringResource(R.string.close),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DownloadStatusBanner(
    state: UpdateDownloadState,
    apkAsset: GitHubAsset?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = when (state) {
            is UpdateDownloadState.Failed -> MaterialTheme.colorScheme.errorContainer
            is UpdateDownloadState.NeedsPermission -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state) {
                is UpdateDownloadState.Downloading -> {
                    val smoothFraction by animateFloatAsState(
                        targetValue = state.progress.fraction.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 120),
                        label = "apk_download_fraction"
                    )
                    val percent = (smoothFraction * 100).toInt().coerceIn(0, 100)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.update_downloading_asset, apkAsset?.name ?: "APK"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (state.progress.totalBytes > 0L) {
                                Text(
                                    text = "${formatAssetSize(state.progress.bytesDownloaded)} / ${formatAssetSize(state.progress.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (state.progress.totalBytes > 0L) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "$percent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    if (state.progress.totalBytes > 0L) {
                        LinearWavyProgressIndicator(
                            progress = { smoothFraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                is UpdateDownloadState.ReadyToInstall -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FontIcon(
                            unicode = FontIcons.CheckCircle,
                            contentDescription = null,
                            size = 20.sp,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.update_ready_to_install),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                is UpdateDownloadState.NeedsPermission -> {
                    Text(
                        text = stringResource(R.string.update_permission_required_toast),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                is UpdateDownloadState.Failed -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                UpdateDownloadState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun VersionPillChip(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

// ---------------------------------------------------------------------------
// Lightweight Expressive Markdown Renderer (Headings, Bullets, Images, Links)
// ---------------------------------------------------------------------------

private sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class Bullet(val indent: Int, val text: String) : MarkdownBlock()
    data class Quote(val text: String) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
    data class ImageBanner(val alt: String, val url: String) : MarkdownBlock()
}

private fun parseReleaseMarkdown(raw: String): List<MarkdownBlock> {
    if (raw.isBlank()) return emptyList()
    val blocks = mutableListOf<MarkdownBlock>()
    val imageRegex = Regex("""!\[([^\]]*)]\((https?://[^)\s]+)\)""")

    raw.replace("\r\n", "\n")
        .lineSequence()
        .forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed == "---" || trimmed == "***") return@forEach

            val imgMatch = imageRegex.matchEntire(trimmed)
            if (imgMatch != null) {
                blocks += MarkdownBlock.ImageBanner(
                    alt = imgMatch.groupValues[1],
                    url = imgMatch.groupValues[2]
                )
                return@forEach
            }

            when {
                trimmed.startsWith("### ") -> blocks += MarkdownBlock.Heading(3, trimmed.drop(4).trim())
                trimmed.startsWith("## ") -> blocks += MarkdownBlock.Heading(2, trimmed.drop(3).trim())
                trimmed.startsWith("# ") -> blocks += MarkdownBlock.Heading(1, trimmed.drop(2).trim())
                trimmed.startsWith("> ") -> blocks += MarkdownBlock.Quote(trimmed.drop(2).trim())
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val leadingSpaces = rawLine.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                    blocks += MarkdownBlock.Bullet(
                        indent = (leadingSpaces / 2).coerceIn(0, 2),
                        text = trimmed.drop(2).trim()
                    )
                }
                else -> blocks += MarkdownBlock.Paragraph(trimmed)
            }
        }
    return blocks
}

@Composable
private fun ReleaseMarkdownBody(
    markdown: String,
    onOpenUrl: (String) -> Unit
) {
    val blocks = remember(markdown) { parseReleaseMarkdown(markdown) }
    if (blocks.isEmpty()) {
        Text(
            text = stringResource(R.string.release_notes_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val sections = remember(blocks) { groupMarkdownSections(blocks) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sections.forEach { section ->
            if (section.heading != null) {
                Text(
                    text = section.heading.text,
                    style = when (section.heading.level) {
                        1 -> MaterialTheme.typography.titleMedium
                        2 -> MaterialTheme.typography.titleSmall
                        else -> MaterialTheme.typography.labelLarge
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, start = 4.dp)
                )
            }

            if (section.items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    section.items.forEachIndexed { idx, block ->
                        val pos = when {
                            section.items.size == 1 -> ListItemPosition.SINGLE
                            idx == 0 -> ListItemPosition.TOP
                            idx == section.items.lastIndex -> ListItemPosition.BOTTOM
                            else -> ListItemPosition.MIDDLE
                        }
                        MarkdownBlockCard(
                            block = block,
                            position = pos,
                            onOpenUrl = onOpenUrl
                        )
                    }
                }
            }
        }
    }
}

private data class MarkdownSection(
    val heading: MarkdownBlock.Heading? = null,
    val items: MutableList<MarkdownBlock> = mutableListOf()
)

private fun groupMarkdownSections(blocks: List<MarkdownBlock>): List<MarkdownSection> {
    val sections = mutableListOf<MarkdownSection>()
    var current = MarkdownSection()
    blocks.forEach { block ->
        if (block is MarkdownBlock.Heading) {
            if (current.heading != null || current.items.isNotEmpty()) {
                sections += current
            }
            current = MarkdownSection(heading = block)
        } else {
            current.items += block
        }
    }
    if (current.heading != null || current.items.isNotEmpty()) {
        sections += current
    }
    return sections
}

@Composable
private fun MarkdownBlockCard(
    block: MarkdownBlock,
    position: ListItemPosition,
    onOpenUrl: (String) -> Unit
) {
    val shape = ExpressiveListShape(position)
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest

    when (block) {
        is MarkdownBlock.ImageBanner -> {
            var accentBorder by remember(block.url) { mutableStateOf<Color?>(null) }
            val context = LocalContext.current
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (accentBorder != null) {
                            Modifier.border(1.5.dp, accentBorder!!.copy(alpha = 0.5f), shape)
                        } else {
                            Modifier
                        }
                    ),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(block.url)
                        .allowHardware(false)
                        .crossfade(true)
                        .build(),
                    contentDescription = block.alt.ifEmpty { null },
                    contentScale = ContentScale.FillWidth,
                    onSuccess = { success ->
                        val bitmap = success.result.drawable.toBitmap()
                        val swatch = extractDominantAccent(bitmap)
                        if (swatch != null) accentBorder = swatch
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(shape)
                )
            }
        }

        is MarkdownBlock.Bullet -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = (14 + block.indent * 14).dp,
                            end = 14.dp,
                            top = 10.dp,
                            bottom = 10.dp
                        ),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = buildFormattedMarkdownText(
                            text = block.text,
                            linkColor = linkColor,
                            codeBackground = codeBg,
                            onOpenUrl = onOpenUrl
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        is MarkdownBlock.Quote -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ) {
                Text(
                    text = buildFormattedMarkdownText(
                        text = block.text,
                        linkColor = linkColor,
                        codeBackground = codeBg,
                        onOpenUrl = onOpenUrl
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        is MarkdownBlock.Paragraph -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Text(
                    text = buildFormattedMarkdownText(
                        text = block.text,
                        linkColor = linkColor,
                        codeBackground = codeBg,
                        onOpenUrl = onOpenUrl
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        is MarkdownBlock.Heading -> Unit
    }
}

private fun extractDominantAccent(bitmap: Bitmap): Color? {
    return try {
        val palette = Palette.from(bitmap).generate()
        val rgb = palette.getVibrantColor(0).takeIf { it != 0 }
            ?: palette.getDominantColor(0).takeIf { it != 0 }
        rgb?.let { Color(it) }
    } catch (_: Exception) {
        null
    }
}

private val inlineMarkdownRegex = Regex(
    """(\[([^\]]+)]\((https?://[^)\s]+)\)|`([^`]+)`|\*\*([^*]+)\*\*|\*([^*]+)\*|(https?://[^\s)]+))"""
)

private fun buildFormattedMarkdownText(
    text: String,
    linkColor: Color,
    codeBackground: Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in inlineMarkdownRegex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val linkText = match.groups[2]?.value
        val linkUrl = match.groups[3]?.value
        val codeText = match.groups[4]?.value
        val boldText = match.groups[5]?.value
        val italicText = match.groups[6]?.value
        val bareUrl = match.groups[7]?.value

        when {
            linkText != null && linkUrl != null -> {
                withLink(
                    LinkAnnotation.Clickable(
                        tag = linkUrl,
                        styles = TextLinkStyles(
                            SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    ) { onOpenUrl(linkUrl) }
                ) {
                    append(linkText)
                }
            }
            codeText != null -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBackground,
                        fontSize = 13.sp
                    )
                ) {
                    append(" $codeText ")
                }
            }
            boldText != null -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(boldText)
                }
            }
            italicText != null -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(italicText)
                }
            }
            bareUrl != null -> {
                withLink(
                    LinkAnnotation.Clickable(
                        tag = bareUrl,
                        styles = TextLinkStyles(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline
                            )
                        )
                    ) { onOpenUrl(bareUrl) }
                ) {
                    append(bareUrl)
                }
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private fun formatAssetSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        val kb = bytes / 1024.0
        String.format(Locale.US, "%.0f KB", kb)
    }
}
