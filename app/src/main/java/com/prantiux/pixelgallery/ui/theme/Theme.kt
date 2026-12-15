@file:OptIn(ExperimentalMaterial3Api::class)

package com.prantiux.pixelgallery.ui.theme

import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

val LocalPixelGalleryDarkTheme = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = ExpressivePrimaryDark,
    onPrimary = ExpressiveOnPrimaryDark,
    primaryContainer = ExpressivePrimaryContainerDark,
    onPrimaryContainer = ExpressiveOnPrimaryContainerDark,
    secondary = ExpressiveSecondaryDark,
    onSecondary = ExpressiveOnSecondaryDark,
    secondaryContainer = ExpressiveSecondaryContainerDark,
    onSecondaryContainer = ExpressiveOnSecondaryContainerDark,
    tertiary = ExpressiveTertiaryDark,
    onTertiary = ExpressiveOnTertiaryDark,
    tertiaryContainer = ExpressiveTertiaryContainerDark,
    onTertiaryContainer = ExpressiveOnTertiaryContainerDark,
    error = ExpressiveErrorDark,
    onError = ExpressiveOnErrorDark,
    errorContainer = ExpressiveErrorContainerDark,
    onErrorContainer = ExpressiveOnErrorContainerDark,
    background = ExpressiveBackgroundDark,
    onBackground = ExpressiveOnBackgroundDark,
    surface = ExpressiveSurfaceDark,
    onSurface = ExpressiveOnSurfaceDark,
    surfaceVariant = ExpressiveSurfaceVariantDark,
    onSurfaceVariant = ExpressiveOnSurfaceVariantDark,
    surfaceTint = ExpressiveSurfaceTintDark,
    inverseSurface = ExpressiveInverseSurfaceDark,
    inverseOnSurface = ExpressiveInverseOnSurfaceDark,
    inversePrimary = ExpressiveInversePrimaryDark,
    outline = ExpressiveOutlineDark,
    outlineVariant = ExpressiveOutlineVariantDark,
    scrim = ExpressiveScrimDark,
    surfaceContainerLowest = ExpressiveSurfaceContainerLowestDark,
    surfaceContainerLow = ExpressiveSurfaceContainerLowDark,
    surfaceContainer = ExpressiveSurfaceContainerDark,
    surfaceContainerHigh = ExpressiveSurfaceContainerHighDark,
    surfaceContainerHighest = ExpressiveSurfaceContainerHighestDark
)

private val LightColorScheme = lightColorScheme(
    primary = ExpressivePrimaryLight,
    onPrimary = ExpressiveOnPrimaryLight,
    primaryContainer = ExpressivePrimaryContainerLight,
    onPrimaryContainer = ExpressiveOnPrimaryContainerLight,
    secondary = ExpressiveSecondaryLight,
    onSecondary = ExpressiveOnSecondaryLight,
    secondaryContainer = ExpressiveSecondaryContainerLight,
    onSecondaryContainer = ExpressiveOnSecondaryContainerLight,
    tertiary = ExpressiveTertiaryLight,
    onTertiary = ExpressiveOnTertiaryLight,
    tertiaryContainer = ExpressiveTertiaryContainerLight,
    onTertiaryContainer = ExpressiveOnTertiaryContainerLight,
    error = ExpressiveErrorLight,
    onError = ExpressiveOnErrorLight,
    errorContainer = ExpressiveErrorContainerLight,
    onErrorContainer = ExpressiveOnErrorContainerLight,
    background = ExpressiveBackgroundLight,
    onBackground = ExpressiveOnBackgroundLight,
    surface = ExpressiveSurfaceLight,
    onSurface = ExpressiveOnSurfaceLight,
    surfaceVariant = ExpressiveSurfaceVariantLight,
    onSurfaceVariant = ExpressiveOnSurfaceVariantLight,
    surfaceTint = ExpressiveSurfaceTintLight,
    inverseSurface = ExpressiveInverseSurfaceLight,
    inverseOnSurface = ExpressiveInverseOnSurfaceLight,
    inversePrimary = ExpressiveInversePrimaryLight,
    outline = ExpressiveOutlineLight,
    outlineVariant = ExpressiveOutlineVariantLight,
    scrim = ExpressiveScrimLight,
    surfaceContainerLowest = ExpressiveSurfaceContainerLowestLight,
    surfaceContainerLow = ExpressiveSurfaceContainerLowLight,
    surfaceContainer = ExpressiveSurfaceContainerLight,
    surfaceContainerHigh = ExpressiveSurfaceContainerHighLight,
    surfaceContainerHighest = ExpressiveSurfaceContainerHighestLight
)

private fun paletteDarkColorScheme(palette: AppColorPalette): ColorScheme {
    return when (palette) {
        AppColorPalette.PIXEL_COBALT -> DarkColorScheme
        AppColorPalette.EMERALD_SAGE -> DarkColorScheme.copy(
            primary = Color(0xFF88D7B2),
            onPrimary = Color(0xFF003824),
            primaryContainer = Color(0xFF085238),
            onPrimaryContainer = Color(0xFFC5F2DA),
            secondary = Color(0xFFB3CCC0),
            onSecondary = Color(0xFF1F352C),
            secondaryContainer = Color(0xFF354B42),
            onSecondaryContainer = Color(0xFFCFE8DC),
            tertiary = Color(0xFFA3CDDF),
            onTertiary = Color(0xFF033544),
            tertiaryContainer = Color(0xFF214C5B),
            onTertiaryContainer = Color(0xFFBFE9FC),
            surfaceTint = Color(0xFF88D7B2),
            inversePrimary = Color(0xFF1B6D4E)
        )
        AppColorPalette.WARM_AMBER -> DarkColorScheme.copy(
            primary = Color(0xFFFFB77B),
            onPrimary = Color(0xFF502400),
            primaryContainer = Color(0xFF753B00),
            onPrimaryContainer = Color(0xFFFFDCC2),
            secondary = Color(0xFFE3C0A6),
            onSecondary = Color(0xFF412C1A),
            secondaryContainer = Color(0xFF5A422F),
            onSecondaryContainer = Color(0xFFFFDCC2),
            tertiary = Color(0xFFC8CA92),
            onTertiary = Color(0xFF30330A),
            tertiaryContainer = Color(0xFF47491F),
            onTertiaryContainer = Color(0xFFE4E6AC),
            surfaceTint = Color(0xFFFFB77B),
            inversePrimary = Color(0xFF9A5000)
        )
        AppColorPalette.ROSEWOOD -> DarkColorScheme.copy(
            primary = Color(0xFFFFB1C6),
            onPrimary = Color(0xFF630A2E),
            primaryContainer = Color(0xFF801E42),
            onPrimaryContainer = Color(0xFFFFD9E2),
            secondary = Color(0xFFE3BDC7),
            onSecondary = Color(0xFF422931),
            secondaryContainer = Color(0xFF5B3F48),
            onSecondaryContainer = Color(0xFFFFD9E2),
            tertiary = Color(0xFFEFBD94),
            onTertiary = Color(0xFF48290C),
            tertiaryContainer = Color(0xFF613F20),
            onTertiaryContainer = Color(0xFFFFDCC2),
            surfaceTint = Color(0xFFFFB1C6),
            inversePrimary = Color(0xFFA0375A)
        )
        AppColorPalette.MIDNIGHT_INDIGO -> DarkColorScheme.copy(
            primary = Color(0xFFBAC2FF),
            onPrimary = Color(0xFF1B2586),
            primaryContainer = Color(0xFF343E9D),
            onPrimaryContainer = Color(0xFFE0E2FF),
            secondary = Color(0xFFC3C5DC),
            onSecondary = Color(0xFF2C2F41),
            secondaryContainer = Color(0xFF434659),
            onSecondaryContainer = Color(0xFFE0E1F9),
            tertiary = Color(0xFFE4B9D9),
            onTertiary = Color(0xFF44263F),
            tertiaryContainer = Color(0xFF5D3C56),
            onTertiaryContainer = Color(0xFFFFD7F4),
            surfaceTint = Color(0xFFBAC2FF),
            inversePrimary = Color(0xFF4C57B8)
        )
        AppColorPalette.MONOCHROME -> DarkColorScheme.copy(
            primary = Color(0xFFD6D8DE),
            onPrimary = Color(0xFF1F2125),
            primaryContainer = Color(0xFF34363C),
            onPrimaryContainer = Color(0xFFECEDF1),
            secondary = Color(0xFFBFC1C7),
            onSecondary = Color(0xFF282A2F),
            secondaryContainer = Color(0xFF3D4046),
            onSecondaryContainer = Color(0xFFE1E2E8),
            tertiary = Color(0xFFCFD2DA),
            onTertiary = Color(0xFF24262C),
            tertiaryContainer = Color(0xFF3A3D45),
            onTertiaryContainer = Color(0xFFEAECEF),
            surfaceTint = Color(0xFFD6D8DE),
            inversePrimary = Color(0xFF3E4147)
        )
    }
}

private fun paletteLightColorScheme(palette: AppColorPalette): ColorScheme {
    return when (palette) {
        AppColorPalette.PIXEL_COBALT -> LightColorScheme
        AppColorPalette.EMERALD_SAGE -> LightColorScheme.copy(
            primary = Color(0xFF1B6D4E),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFC5F2DA),
            onPrimaryContainer = Color(0xFF002114),
            secondary = Color(0xFF4D6359),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFCFE8DC),
            onSecondaryContainer = Color(0xFF0A1F17),
            tertiary = Color(0xFF3C6473),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFBFE9FC),
            onTertiaryContainer = Color(0xFF001F29),
            surfaceTint = Color(0xFF1B6D4E),
            inversePrimary = Color(0xFF88D7B2)
        )
        AppColorPalette.WARM_AMBER -> LightColorScheme.copy(
            primary = Color(0xFF9A5000),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFDCC2),
            onPrimaryContainer = Color(0xFF321600),
            secondary = Color(0xFF735943),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFDCC2),
            onSecondaryContainer = Color(0xFF291807),
            tertiary = Color(0xFF5E6135),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE4E6AC),
            onTertiaryContainer = Color(0xFF1B1D00),
            surfaceTint = Color(0xFF9A5000),
            inversePrimary = Color(0xFFFFB77B)
        )
        AppColorPalette.ROSEWOOD -> LightColorScheme.copy(
            primary = Color(0xFFA0375A),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD9E2),
            onPrimaryContainer = Color(0xFF3E001A),
            secondary = Color(0xFF74565F),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFD9E2),
            onSecondaryContainer = Color(0xFF2B151D),
            tertiary = Color(0xFF7C5635),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFDCC2),
            onTertiaryContainer = Color(0xFF2E1500),
            surfaceTint = Color(0xFFA0375A),
            inversePrimary = Color(0xFFFFB1C6)
        )
        AppColorPalette.MIDNIGHT_INDIGO -> LightColorScheme.copy(
            primary = Color(0xFF4C57B8),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E2FF),
            onPrimaryContainer = Color(0xFF000C62),
            secondary = Color(0xFF5B5D72),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0E1F9),
            onSecondaryContainer = Color(0xFF181A2C),
            tertiary = Color(0xFF77536F),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFD7F4),
            onTertiaryContainer = Color(0xFF2D1129),
            surfaceTint = Color(0xFF4C57B8),
            inversePrimary = Color(0xFFBAC2FF)
        )
        AppColorPalette.MONOCHROME -> LightColorScheme.copy(
            primary = Color(0xFF3E4147),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE4E6EB),
            onPrimaryContainer = Color(0xFF17191C),
            secondary = Color(0xFF595B61),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE1E2E8),
            onSecondaryContainer = Color(0xFF191B1F),
            tertiary = Color(0xFF4F535C),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFEAECEF),
            onTertiaryContainer = Color(0xFF16181E),
            surfaceTint = Color(0xFF3E4147),
            inversePrimary = Color(0xFFD6D8DE)
        )
    }
}

@Composable
fun PixelGalleryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    colorPalette: AppColorPalette = AppColorPalette.PIXEL_COBALT,
    amoledMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var dynamicThemeVersion by remember { mutableIntStateOf(0) }

    // Re-read system Monet tokens on resume / wallpaper color updates (important for Samsung One UI)
    DisposableEffect(context, lifecycleOwner, dynamicColor) {
        if (!dynamicColor) {
            onDispose { }
        } else {
            val lifecycleObserver = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    dynamicThemeVersion++
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            val wallpaperManager = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val colorListener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wallpaperManager != null) {
                WallpaperManager.OnColorsChangedListener { _, _ ->
                    dynamicThemeVersion++
                }
            } else {
                null
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && colorListener != null) {
                runCatching {
                    wallpaperManager?.addOnColorsChangedListener(
                        colorListener,
                        Handler(Looper.getMainLooper())
                    )
                }
            }

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && colorListener != null) {
                    runCatching { wallpaperManager?.removeOnColorsChangedListener(colorListener) }
                }
            }
        }
    }

    // Prioritize dynamic colors from Android 12+ system
    val baseColorScheme = remember(
        darkTheme,
        dynamicColor,
        colorPalette,
        configuration,
        dynamicThemeVersion
    ) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                try {
                    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                } catch (e: Exception) {
                    Log.w("PixelGalleryTheme", "Dynamic color lookup failed, falling back to palette", e)
                    if (darkTheme) paletteDarkColorScheme(colorPalette) else paletteLightColorScheme(colorPalette)
                }
            }
            darkTheme -> paletteDarkColorScheme(colorPalette)
            else -> paletteLightColorScheme(colorPalette)
        }
    }
    
    // Apply AMOLED mode (pure black) if enabled in dark theme
    val colorScheme = if (darkTheme && amoledMode) {
        baseColorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceVariant = Color(0xFF1A1A1A),
            surfaceContainer = Color(0xFF0D0D0D),
            surfaceContainerLow = Color(0xFF050505),
            surfaceContainerLowest = Color.Black,
            surfaceContainerHigh = Color(0xFF1F1F1F),
            surfaceContainerHighest = Color(0xFF2A2A2A)
        )
    } else {
        baseColorScheme
    }
    
    CompositionLocalProvider(LocalPixelGalleryDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
