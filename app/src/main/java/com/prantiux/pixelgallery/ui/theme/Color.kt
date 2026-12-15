package com.prantiux.pixelgallery.ui.theme

import androidx.compose.ui.graphics.Color

// ===== Material 3 Expressive Gallery Theme - Light (Pixel Cobalt & Neutral Slate) =====

// Primary Colors - Pixel Cobalt Blue
val ExpressivePrimaryLight = Color(0xFF1B6EF3)
val ExpressiveOnPrimaryLight = Color(0xFFFFFFFF)
val ExpressivePrimaryContainerLight = Color(0xFFD3E3FD)
val ExpressiveOnPrimaryContainerLight = Color(0xFF041E49)

// Secondary Colors - Cool Steel Slate
val ExpressiveSecondaryLight = Color(0xFF47607A)
val ExpressiveOnSecondaryLight = Color(0xFFFFFFFF)
val ExpressiveSecondaryContainerLight = Color(0xFFD4E4F6)
val ExpressiveOnSecondaryContainerLight = Color(0xFF0E1D2D)

// Tertiary Colors - Crisp Cyan / Teal accent
val ExpressiveTertiaryLight = Color(0xFF006874)
val ExpressiveOnTertiaryLight = Color(0xFFFFFFFF)
val ExpressiveTertiaryContainerLight = Color(0xFF9EEFFD)
val ExpressiveOnTertiaryContainerLight = Color(0xFF001F24)

// Error Colors
val ExpressiveErrorLight = Color(0xFFBA1A1A)
val ExpressiveOnErrorLight = Color(0xFFFFFFFF)
val ExpressiveErrorContainerLight = Color(0xFFFFDAD6)
val ExpressiveOnErrorContainerLight = Color(0xFF410002)

// Background & Surface - Photo-true clean neutral surfaces
val ExpressiveBackgroundLight = Color(0xFFF8F9FA)
val ExpressiveOnBackgroundLight = Color(0xFF1A1C1E)
val ExpressiveSurfaceLight = Color(0xFFF8F9FA)
val ExpressiveOnSurfaceLight = Color(0xFF1A1C1E)
val ExpressiveSurfaceVariantLight = Color(0xFFE1E3E8)
val ExpressiveOnSurfaceVariantLight = Color(0xFF44474E)
val ExpressiveSurfaceTintLight = Color(0xFF1B6EF3)

// Surface Containers - Crisp neutral elevation hierarchy
val ExpressiveSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val ExpressiveSurfaceContainerLowLight = Color(0xFFF2F4F7)
val ExpressiveSurfaceContainerLight = Color(0xFFECEFF3)
val ExpressiveSurfaceContainerHighLight = Color(0xFFE6E9EE)
val ExpressiveSurfaceContainerHighestLight = Color(0xFFE0E3E9)

// Outline
val ExpressiveOutlineLight = Color(0xFF74777F)
val ExpressiveOutlineVariantLight = Color(0xFFC4C6D0)

// Inverse Colors
val ExpressiveInverseSurfaceLight = Color(0xFF2F3033)
val ExpressiveInverseOnSurfaceLight = Color(0xFFF1F0F4)
val ExpressiveInversePrimaryLight = Color(0xFFA8C7FA)

// Scrim
val ExpressiveScrimLight = Color(0xFF000000)

// ===== Material 3 Expressive Gallery Theme - Dark (Charcoal & Luminous Pixel Blue) =====

// Primary Colors - Luminous Sky Blue for dark mode
val ExpressivePrimaryDark = Color(0xFFA8C7FA)
val ExpressiveOnPrimaryDark = Color(0xFF062E6F)
val ExpressivePrimaryContainerDark = Color(0xFF0842A0)
val ExpressiveOnPrimaryContainerDark = Color(0xFFD3E3FD)

// Secondary Colors - Cool Slate Mist
val ExpressiveSecondaryDark = Color(0xFFB8C8DA)
val ExpressiveOnSecondaryDark = Color(0xFF223240)
val ExpressiveSecondaryContainerDark = Color(0xFF384858)
val ExpressiveOnSecondaryContainerDark = Color(0xFFD4E4F6)

// Tertiary Colors - Luminous Teal
val ExpressiveTertiaryDark = Color(0xFF7CD3E1)
val ExpressiveOnTertiaryDark = Color(0xFF00363D)
val ExpressiveTertiaryContainerDark = Color(0xFF004F58)
val ExpressiveOnTertiaryContainerDark = Color(0xFF9EEFFD)

// Error Colors
val ExpressiveErrorDark = Color(0xFFFFB4AB)
val ExpressiveOnErrorDark = Color(0xFF690005)
val ExpressiveErrorContainerDark = Color(0xFF93000A)
val ExpressiveOnErrorContainerDark = Color(0xFFFFDAD6)

// Background & Surface - Photo-true deep charcoal surfaces
val ExpressiveBackgroundDark = Color(0xFF111316)
val ExpressiveOnBackgroundDark = Color(0xFFE3E2E6)
val ExpressiveSurfaceDark = Color(0xFF111316)
val ExpressiveOnSurfaceDark = Color(0xFFE3E2E6)
val ExpressiveSurfaceVariantDark = Color(0xFF44474E)
val ExpressiveOnSurfaceVariantDark = Color(0xFFC4C6D0)
val ExpressiveSurfaceTintDark = Color(0xFFA8C7FA)

// Surface Containers - Deep neutral tonal surfaces
val ExpressiveSurfaceContainerLowestDark = Color(0xFF0C0E11)
val ExpressiveSurfaceContainerLowDark = Color(0xFF191B1F)
val ExpressiveSurfaceContainerDark = Color(0xFF1E2025)
val ExpressiveSurfaceContainerHighDark = Color(0xFF282A30)
val ExpressiveSurfaceContainerHighestDark = Color(0xFF33353C)

// Outline
val ExpressiveOutlineDark = Color(0xFF8E9099)
val ExpressiveOutlineVariantDark = Color(0xFF44474E)

// Inverse Colors
val ExpressiveInverseSurfaceDark = Color(0xFFE3E2E6)
val ExpressiveInverseOnSurfaceDark = Color(0xFF2F3033)
val ExpressiveInversePrimaryDark = Color(0xFF1B6EF3)

// Scrim
val ExpressiveScrimDark = Color(0xFF000000)

enum class AppColorPalette(
    val id: String,
    val displayName: String,
    val lightPrimary: Color,
    val darkPrimary: Color,
    val lightContainer: Color,
    val darkContainer: Color
) {
    PIXEL_COBALT(
        id = "PIXEL_COBALT",
        displayName = "Cobalt",
        lightPrimary = ExpressivePrimaryLight,
        darkPrimary = ExpressivePrimaryDark,
        lightContainer = ExpressivePrimaryContainerLight,
        darkContainer = ExpressivePrimaryContainerDark
    ),
    EMERALD_SAGE(
        id = "EMERALD_SAGE",
        displayName = "Sage",
        lightPrimary = Color(0xFF1B6D4E),
        darkPrimary = Color(0xFF88D7B2),
        lightContainer = Color(0xFFC5F2DA),
        darkContainer = Color(0xFF085238)
    ),
    WARM_AMBER(
        id = "WARM_AMBER",
        displayName = "Amber",
        lightPrimary = Color(0xFF9A5000),
        darkPrimary = Color(0xFFFFB77B),
        lightContainer = Color(0xFFFFDCC2),
        darkContainer = Color(0xFF753B00)
    ),
    ROSEWOOD(
        id = "ROSEWOOD",
        displayName = "Rose",
        lightPrimary = Color(0xFFA0375A),
        darkPrimary = Color(0xFFFFB1C6),
        lightContainer = Color(0xFFFFD9E2),
        darkContainer = Color(0xFF801E42)
    ),
    MIDNIGHT_INDIGO(
        id = "MIDNIGHT_INDIGO",
        displayName = "Indigo",
        lightPrimary = Color(0xFF4C57B8),
        darkPrimary = Color(0xFFBAC2FF),
        lightContainer = Color(0xFFE0E2FF),
        darkContainer = Color(0xFF343E9D)
    ),
    MONOCHROME(
        id = "MONOCHROME",
        displayName = "Mono",
        lightPrimary = Color(0xFF3E4147),
        darkPrimary = Color(0xFFD6D8DE),
        lightContainer = Color(0xFFE4E6EB),
        darkContainer = Color(0xFF34363C)
    );

    companion object {
        fun fromId(id: String?): AppColorPalette =
            entries.firstOrNull { it.id == id } ?: PIXEL_COBALT
    }
}
