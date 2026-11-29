// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.privacyguides.verifiedapps.R
import org.privacyguides.verifiedapps.Source
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.data.InternalDatabaseStatus
import org.privacyguides.verifiedapps.ui.theme.WarningYellow
import org.privacyguides.verifiedapps.ui.theme.WarningYellowDark

@StringRes
fun InternalDatabaseStatus.labelRes(): Int = when (this) {
    InternalDatabaseStatus.MATCH -> R.string.app_list_status_verified
    InternalDatabaseStatus.MATCH_OTHER_SOURCE -> R.string.app_list_status_verified_other_source
    InternalDatabaseStatus.NOMATCH -> R.string.app_list_status_mismatch
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> R.string.app_list_status_source_not_in_database
    InternalDatabaseStatus.NOT_FOUND -> R.string.app_list_status_unknown
}

@StringRes
fun InternalDatabaseStatus.infoRes(): Int = when (this) {
    InternalDatabaseStatus.NOT_FOUND -> R.string.internal_database_status_not_found_info
    InternalDatabaseStatus.MATCH -> R.string.internal_database_status_match_info
    InternalDatabaseStatus.MATCH_OTHER_SOURCE -> R.string.internal_database_status_match_other_source_info
    InternalDatabaseStatus.NOMATCH -> R.string.internal_database_status_nomatch_info
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> R.string.internal_database_status_nomatch_other_source_info
}

fun InternalDatabaseStatus.statusIcon(): ImageVector = when (this) {
    InternalDatabaseStatus.MATCH -> Icons.Default.CheckCircle
    InternalDatabaseStatus.MATCH_OTHER_SOURCE -> Icons.Default.Info
    InternalDatabaseStatus.NOMATCH -> Icons.Default.Report
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> Icons.Default.Warning
    InternalDatabaseStatus.NOT_FOUND -> Icons.AutoMirrored.Filled.HelpOutline
}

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
    -> MaterialTheme.colorScheme.primary
    InternalDatabaseStatus.NOMATCH -> MaterialTheme.colorScheme.error
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> if (isSystemInDarkTheme()) WarningYellowDark else WarningYellow
    InternalDatabaseStatus.NOT_FOUND -> MaterialTheme.colorScheme.outline
}
