// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import org.privacyguides.verifiedapps.R
import org.privacyguides.verifiedapps.Source
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.data.InternalDatabaseStatus
import org.privacyguides.verifiedapps.ui.theme.TealDarkPrimary
import org.privacyguides.verifiedapps.ui.theme.TealPrimary
import org.privacyguides.verifiedapps.ui.theme.WarningOrange
import org.privacyguides.verifiedapps.ui.theme.WarningOrangeDark
import org.privacyguides.verifiedapps.ui.theme.WarningYellow
import org.privacyguides.verifiedapps.ui.theme.WarningYellowDark

@StringRes
fun InternalDatabaseStatus.labelRes(): Int = when (this) {
    InternalDatabaseStatus.MATCH -> R.string.app_list_status_verified
    InternalDatabaseStatus.MATCH_OTHER_SOURCE -> R.string.app_list_status_verified_other_source
    InternalDatabaseStatus.NOMATCH -> R.string.app_list_status_mismatch
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> R.string.app_list_status_source_not_in_database
    InternalDatabaseStatus.NOT_FOUND -> R.string.app_list_status_unknown
    InternalDatabaseStatus.DEBUG_SIGNED -> R.string.app_list_status_debug_signed
    InternalDatabaseStatus.DEBUG_IN_THE_WILD -> R.string.app_list_status_debug_in_the_wild
    InternalDatabaseStatus.KEY_NEWER -> R.string.app_list_status_key_newer
    InternalDatabaseStatus.KEY_OLDER -> R.string.app_list_status_key_older
}

/** Explanation shown under an uncommon status on the verify screen, null for the self-explanatory ones. */
@StringRes
fun InternalDatabaseStatus.explanationRes(): Int? = when (this) {
    InternalDatabaseStatus.MATCH,
    InternalDatabaseStatus.MATCH_OTHER_SOURCE,
    InternalDatabaseStatus.NOT_FOUND,
    -> null
    InternalDatabaseStatus.DEBUG_SIGNED -> R.string.status_explanation_debug_signed
    InternalDatabaseStatus.DEBUG_IN_THE_WILD -> R.string.status_explanation_debug_in_the_wild
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> R.string.status_explanation_nomatch_other_source
    InternalDatabaseStatus.KEY_NEWER -> R.string.status_explanation_key_newer
    InternalDatabaseStatus.KEY_OLDER -> R.string.status_explanation_key_older
    InternalDatabaseStatus.NOMATCH -> R.string.status_explanation_nomatch
}

@Composable
fun InternalDatabaseStatus.statusIcon(): ImageVector = when (this) {
    InternalDatabaseStatus.MATCH -> Icons.Default.CheckCircle
    InternalDatabaseStatus.MATCH_OTHER_SOURCE -> Icons.Default.Info
    InternalDatabaseStatus.NOMATCH -> Icons.Default.Report
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> Icons.Default.Warning
    InternalDatabaseStatus.NOT_FOUND -> Icons.AutoMirrored.Filled.HelpOutline
    InternalDatabaseStatus.DEBUG_SIGNED,
    InternalDatabaseStatus.DEBUG_IN_THE_WILD,
    -> ImageVector.vectorResource(R.drawable.ic_settings_alert)
    InternalDatabaseStatus.KEY_NEWER -> Icons.Default.Update
    InternalDatabaseStatus.KEY_OLDER -> Icons.Default.History
}

@Composable
fun InternalDatabaseInfo.statusIcon(): ImageVector =
    if (internalDatabaseStatus == InternalDatabaseStatus.MATCH &&
        (Source.HTTPS_VERIFIED_DOMAIN in sources || Source.DNS_VERIFIED_DOMAIN in sources)
    ) {
        Icons.Default.Verified
    } else {
        internalDatabaseStatus.statusIcon()
    }

@Composable
fun InternalDatabaseStatus.contentColor(): Color = when (this) {
    InternalDatabaseStatus.MATCH,
    InternalDatabaseStatus.MATCH_OTHER_SOURCE,
    -> if (isSystemInDarkTheme()) TealDarkPrimary else TealPrimary
    InternalDatabaseStatus.NOMATCH,
    InternalDatabaseStatus.DEBUG_SIGNED,
    -> MaterialTheme.colorScheme.error
    InternalDatabaseStatus.KEY_NEWER -> if (isSystemInDarkTheme()) WarningYellowDark else WarningYellow
    InternalDatabaseStatus.NOT_FOUND -> MaterialTheme.colorScheme.outline
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE,
    InternalDatabaseStatus.KEY_OLDER,
    InternalDatabaseStatus.DEBUG_IN_THE_WILD,
    -> if (isSystemInDarkTheme()) WarningOrangeDark else WarningOrange
}
