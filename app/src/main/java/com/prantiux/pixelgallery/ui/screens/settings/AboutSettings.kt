package com.prantiux.pixelgallery.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.prantiux.pixelgallery.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prantiux.pixelgallery.ui.icons.FontIcon
import com.prantiux.pixelgallery.ui.icons.FontIcons

@Composable
fun AboutSettings(
    autoCheckUpdates: Boolean,
    onAutoCheckUpdatesChange: (Boolean) -> Unit,
    isCheckingForUpdate: Boolean,
    isLoadingChangelog: Boolean,
    availableUpdateTag: String?,
    onCheckForUpdate: () -> Unit,
    onViewChangelog: () -> Unit
) {
    val context = LocalContext.current
    
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CategoryHeader(stringResource(R.string.about), topPadding = 0.dp)

        AppInfoCard(
            versionName = versionName,
            shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                com.prantiux.pixelgallery.ui.theme.ListItemPosition.TOP
            )
        )

        DeveloperCard(
            name = "Prantiux",
            onRepoClick = {
                openExternalUrl(context, "https://github.com/himaanshuuyadav/Pixel-Gallery")
            },
            onProfileClick = {
                openExternalUrl(context, "https://github.com/himaanshuuyadav")
            },
            onChatClick = {
                openExternalUrl(context, "https://github.com/himaanshuuyadav/Pixel-Gallery/issues")
            },
            shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
            )
        )

        AboutActionCard(
            title = stringResource(R.string.check_for_updates),
            subtitle = when {
                isCheckingForUpdate -> stringResource(R.string.checking_for_updates)
                availableUpdateTag != null -> stringResource(
                    R.string.update_available_subtitle,
                    availableUpdateTag
                )
                else -> stringResource(R.string.check_for_updates_subtitle)
            },
            iconUnicode = FontIcons.Refresh,
            shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                com.prantiux.pixelgallery.ui.theme.ListItemPosition.MIDDLE
            ),
            onClick = {
                if (!isCheckingForUpdate) {
                    onCheckForUpdate()
                }
            }
        )

        GroupedSettingToggle(
            title = stringResource(R.string.check_updates_on_start),
            subtitle = stringResource(R.string.check_updates_on_start_subtitle),
            iconUnicode = FontIcons.AutoFixHigh,
            checked = autoCheckUpdates,
            onCheckedChange = onAutoCheckUpdatesChange,
            position = SettingPosition.MIDDLE
        )

        AboutActionCard(
            title = stringResource(R.string.view_changelog),
            subtitle = if (isLoadingChangelog) {
                stringResource(R.string.checking_for_updates)
            } else {
                stringResource(R.string.view_changelog_subtitle)
            },
            iconUnicode = FontIcons.History,
            shape = com.prantiux.pixelgallery.ui.theme.ExpressiveListShape(
                com.prantiux.pixelgallery.ui.theme.ListItemPosition.BOTTOM
            ),
            onClick = {
                if (!isLoadingChangelog) {
                    onViewChangelog()
                }
            }
        )
    }
}

@Composable
fun AppInfoCard(
    versionName: String,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "App Logo",
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pixel Gallery",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = "v$versionName",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun DeveloperCard(
    name: String,
    onRepoClick: () -> Unit,
    onProfileClick: () -> Unit,
    onChatClick: () -> Unit,
    shape: Shape
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                FontIcon(
                    unicode = FontIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    size = 20.sp
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Text(
                text = "Created by $name",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuickLinkButton(
                    iconUnicode = FontIcons.Code,
                    contentDescription = "Source repository",
                    shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                    onClick = onRepoClick
                )
                QuickLinkButton(
                    iconRes = R.drawable.ic_developer_profile,
                    contentDescription = "Developer profile",
                    shape = RoundedCornerShape(6.dp),
                    onClick = onProfileClick
                )
                QuickLinkButton(
                    iconUnicode = FontIcons.Chat,
                    contentDescription = "Feedback and issues",
                    shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp, topStart = 6.dp, bottomStart = 6.dp),
                    onClick = onChatClick
                )
            }
        }
    }
}

@Composable
fun AboutActionCard(
    title: String,
    subtitle: String = "",
    iconUnicode: String,
    shape: Shape,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        val isPressed by interactionSource.collectIsPressedAsState()
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FontIcon(
                unicode = iconUnicode,
                contentDescription = null,
                size = 24.sp,
                tint = MaterialTheme.colorScheme.primary,
                filled = isPressed
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FontIcon(
                unicode = FontIcons.KeyboardArrowRight,
                contentDescription = null,
                size = 24.sp,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickLinkButton(
    iconUnicode: String? = null,
    @androidx.annotation.DrawableRes iconRes: Int? = null,
    contentDescription: String? = null,
    shape: Shape,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "quickLinkScale"
    )

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        interactionSource = interactionSource,
        modifier = Modifier
            .size(width = 48.dp, height = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (iconRes != null) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            } else if (iconUnicode != null) {
                FontIcon(
                    unicode = iconUnicode,
                    contentDescription = contentDescription,
                    size = 18.sp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun openExternalUrl(context: android.content.Context, url: String) {
    com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = true
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
        Toast.makeText(context, "No browser app found to open link", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        com.prantiux.pixelgallery.data.AppLockCoordinator.suppressNextBackgroundLock = false
        Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
    }
}
