// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.privacyguides.verifiedapps.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight

/** The Material 3 type scale with heavier headlines, large titles and emphasized styles. */
val Typography = Typography().run {
    copy(
        displayLargeEmphasized = displayLargeEmphasized.copy(fontWeight = FontWeight.Medium),
        displayMediumEmphasized = displayMediumEmphasized.copy(fontWeight = FontWeight.Medium),
        displaySmallEmphasized = displaySmallEmphasized.copy(fontWeight = FontWeight.Medium),
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.SemiBold),
        headlineLargeEmphasized = headlineLargeEmphasized.copy(fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineMediumEmphasized = headlineMediumEmphasized.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        headlineSmallEmphasized = headlineSmallEmphasized.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleLargeEmphasized = titleLargeEmphasized.copy(fontWeight = FontWeight.Bold),
        titleMediumEmphasized = titleMediumEmphasized.copy(fontWeight = FontWeight.SemiBold),
        titleSmallEmphasized = titleSmallEmphasized.copy(fontWeight = FontWeight.SemiBold),
        bodyLargeEmphasized = bodyLargeEmphasized.copy(fontWeight = FontWeight.Medium),
        bodyMediumEmphasized = bodyMediumEmphasized.copy(fontWeight = FontWeight.Medium),
        bodySmallEmphasized = bodySmallEmphasized.copy(fontWeight = FontWeight.Medium),
        labelLargeEmphasized = labelLargeEmphasized.copy(fontWeight = FontWeight.Bold),
        labelMediumEmphasized = labelMediumEmphasized.copy(fontWeight = FontWeight.Bold),
        labelSmallEmphasized = labelSmallEmphasized.copy(fontWeight = FontWeight.Bold),
    )
}
