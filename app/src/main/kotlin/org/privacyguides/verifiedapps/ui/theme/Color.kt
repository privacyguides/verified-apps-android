// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.ui.theme

import androidx.compose.ui.graphics.Color

// Brand-aligned teal palette (static fallback when dynamic color is off)
val TealPrimary = Color(0xFF0D7C77)
val TealOnPrimary = Color(0xFFFFFFFF)
val TealPrimaryContainer = Color(0xFFA8F0E8)
val TealOnPrimaryContainer = Color(0xFF00201E)

val TealDarkPrimary = Color(0xFF8AD9D0)
val TealDarkOnPrimary = Color(0xFF003734)
val TealDarkPrimaryContainer = Color(0xFF00504B)
val TealDarkOnPrimaryContainer = Color(0xFFA8F0E8)

val SurfaceContainerLight = Color(0xFFF0F4F3)
val SurfaceContainerDark = Color(0xFF1A211F)

/** Used when building static [androidx.compose.material3.ColorScheme] (e.g. error). */
val MismatchRed = Color(0xFFC62828)

// Material 3 has no warning role. The light-theme shade keeps 3:1 contrast on light surfaces.
val WarningYellow = Color(0xFFB58100)
val WarningYellowDark = Color(0xFFFFC107)
val WarningOrange = Color(0xFFC25E00)
val WarningOrangeDark = Color(0xFFFF9800)
