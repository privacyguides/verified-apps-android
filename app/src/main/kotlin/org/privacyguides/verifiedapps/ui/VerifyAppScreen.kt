// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package org.privacyguides.verifiedapps.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Parcelable
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import kotlinx.coroutines.launch
import org.privacyguides.verifiedapps.R
import org.privacyguides.verifiedapps.Source
import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.data.InternalDatabaseStatus
import org.privacyguides.verifiedapps.data.VerifyAppUiState
import org.privacyguides.verifiedapps.codeberg.CodebergAppSubmission
import org.privacyguides.verifiedapps.github.AppInstallSource
import org.privacyguides.verifiedapps.github.GitHubAppSubmission
import org.privacyguides.verifiedapps.internalVerificationInfoDatabaseByPackage
import org.privacyguides.verifiedapps.submissionIssueUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyAppScreen(
    onNavigateUp: () -> Unit,
    icon: Drawable?,
    name: String,
    packageName: String,
    hashes: Hashes,
    onLaunchedEffectHashEmpty: () -> Unit,
    /** Null for a database app that is not installed (there is nothing to verify), and while an APK loads. */
    internalDatabaseInfo: InternalDatabaseInfo?,
    apkFailedToParse: Boolean,
    showHasMultipleSigners: Boolean,
    showSharingTools: Boolean,
    alwaysShowGitHubSubmit: Boolean,
    showCodebergSubmit: Boolean,
    isSystemApp: Boolean,
    isApkFile: Boolean,
    /** The app that sent this APK, if another app did. */
    sender: VerifyAppUiState? = null,
    onSenderClick: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val verticalScroll = rememberScrollState()
    var pendingGitHubSubmissionUri by remember { mutableStateOf<Uri?>(null) }
    LaunchedEffect(Unit) {
        if (internalDatabaseInfo != null && hashes.hashes.isEmpty()) {
            onLaunchedEffectHashEmpty()
        }
    }

    val databaseStatus = internalDatabaseInfo?.internalDatabaseStatus

    pendingGitHubSubmissionUri?.let { issueUri ->
        AlertDialog(
            onDismissRequest = { pendingGitHubSubmissionUri = null },
            title = { Text(stringResource(R.string.github_app_submission_warning_title)) },
            text = { Text(stringResource(R.string.github_app_submission_warning_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingGitHubSubmissionUri = null
                        openSubmissionUri(context, issueUri, R.string.github_submission_no_browser)
                    },
                ) {
                    Text(stringResource(R.string.github_app_submission_warning_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingGitHubSubmissionUri = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.verify_app)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .verticalScroll(verticalScroll),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
        if (apkFailedToParse) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        stringResource(R.string.apk_failed_to_parse_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        stringResource(R.string.apk_failed_to_parse_message),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        } else if (packageName.isEmpty()) {
            // An APK is still loading, or the screen is about to leave.
            CircularProgressIndicator()
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (icon != null) {
                        Image(
                            rememberDrawablePainter(drawable = icon),
                            contentDescription = null,
                            modifier = Modifier.size(96.dp),
                        )
                    }
                    Text(text = name, style = MaterialTheme.typography.headlineSmallEmphasized)
                    // A not-installed app is named by its package name and has no fingerprints of its own.
                    if (internalDatabaseInfo != null) {
                        Text(
                            text = packageName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = hashes.hashes.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = stringResource(
                                R.string.detected_install_source,
                                when (val installSource = internalDatabaseInfo.installSource) {
                                    null -> stringResource(R.string.install_source_unknown)
                                    AppInstallSource.APP_SOURCE_DEV_WEBSITE ->
                                        stringResource(R.string.install_source_direct_download)
                                    else -> installSource
                                },
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (showHasMultipleSigners && internalDatabaseInfo != null) {
                        Text(
                            text = stringResource(
                                R.string.has_multiple_signers_debug,
                                hashes.hasMultipleSigners,
                            ),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // A debug key says nothing about who built the app, so it is reported, not submitted.
            val reportsDebugCertificate = databaseStatus == InternalDatabaseStatus.DEBUG_SIGNED ||
                databaseStatus == InternalDatabaseStatus.DEBUG_IN_THE_WILD
            val showGitHubSubmit = when {
                databaseStatus == null -> false
                reportsDebugCertificate || alwaysShowGitHubSubmit -> true
                databaseStatus in listOf(
                    InternalDatabaseStatus.NOMATCH,
                    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE,
                    InternalDatabaseStatus.KEY_NEWER,
                    InternalDatabaseStatus.KEY_OLDER,
                ) -> true
                else -> !isSystemApp && databaseStatus == InternalDatabaseStatus.NOT_FOUND
            }
            if (internalDatabaseInfo != null && databaseStatus != null) Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = internalDatabaseInfo.statusIcon(),
                            contentDescription = stringResource(databaseStatus.labelRes()),
                            tint = databaseStatus.contentColor(),
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.verify_internal_database_status),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(databaseStatus.labelRes()),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                color = databaseStatus.contentColor(),
                            )
                        }
                    }
                    databaseStatus.explanationRes()?.let {
                        Text(
                            text = stringResource(it),
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (showGitHubSubmit) {
                        when (databaseStatus) {
                            InternalDatabaseStatus.NOT_FOUND -> R.string.not_found_submit_message
                            InternalDatabaseStatus.DEBUG_SIGNED -> R.string.debug_signed_report_message
                            else -> null
                        }?.let {
                            Text(
                                text = stringResource(it),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val issueUri = GitHubAppSubmission.newIssueUri(
                                    packageManager = context.packageManager,
                                    packageName = packageName,
                                    appLabel = name,
                                    hashes = hashes,
                                    installSource = internalDatabaseInfo?.installSource?.takeIf { isApkFile },
                                    debugCertificate = reportsDebugCertificate,
                                )
                                if (isGitHubAppInstalled(context.packageManager)) {
                                    pendingGitHubSubmissionUri = issueUri
                                } else {
                                    openSubmissionUri(context, issueUri, R.string.github_submission_no_browser)
                                }
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (reportsDebugCertificate) {
                                        R.string.report_on_github
                                    } else {
                                        R.string.submit_on_github
                                    },
                                ),
                            )
                        }
                        // The Codeberg button opens the submission form, which is not for debug certificates.
                        if (showCodebergSubmit && !reportsDebugCertificate) {
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val verificationData = GitHubAppSubmission.buildVerificationInfo(packageName, hashes)
                                    coroutineScope.launch {
                                        copyVerificationInfoToClipboard(
                                            context = context,
                                            clipboard = clipboard,
                                            verificationData = verificationData,
                                        )
                                    }
                                    val issueUri = CodebergAppSubmission.newIssueUri(
                                        packageName = packageName,
                                        appLabel = name,
                                        hashes = hashes,
                                    )
                                    openSubmissionUri(context, issueUri, R.string.codeberg_submission_no_browser)
                                },
                            ) {
                                Text(stringResource(R.string.submit_to_codeberg))
                            }
                        }
                    }
                }
            }

            val senderInfo = sender?.internalDatabaseInfo
            if (sender != null && senderInfo != null) {
                val senderStatus = senderInfo.internalDatabaseStatus
                Card(
                    onClick = onSenderClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            Icon(
                                imageVector = senderInfo.statusIcon(),
                                // The supporting text states the status.
                                contentDescription = null,
                                tint = senderStatus.contentColor(),
                            )
                        },
                        headlineContent = { Text(stringResource(R.string.shared_from, sender.name)) },
                        supportingContent = {
                            Text(
                                text = if (senderStatus == InternalDatabaseStatus.MATCH) {
                                    stringResource(R.string.sender_status_verified, sender.name)
                                } else {
                                    stringResource(
                                        R.string.sender_status_other,
                                        sender.name,
                                        stringResource(senderStatus.labelRes()),
                                    )
                                },
                                color = senderStatus.contentColor(),
                            )
                        },
                        trailingContent = {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        },
                    )
                }
            }

            internalVerificationInfoDatabaseByPackage[packageName]?.hashesList
                ?.sortedByDescending { it.matchesSigningFingerprints(hashes) }
                ?.forEach { entry ->
                    val entryMatches = internalDatabaseInfo != null && entry.matchesSigningFingerprints(hashes)
                    val entryPartlyMatches = internalDatabaseInfo != null &&
                        (entry.isProperSubsetOf(hashes) || hashes.isProperSubsetOf(entry))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (internalDatabaseInfo != null) Text(
                                text = stringResource(
                                    if (entryMatches) {
                                        R.string.database_entry_matches
                                    } else if (entryPartlyMatches) {
                                        R.string.database_entry_partial_match
                                    } else {
                                        R.string.database_entry_does_not_match
                                    },
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (entryMatches) {
                                    InternalDatabaseStatus.MATCH.contentColor()
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = entry.hashes.joinToString("\n"),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                            entry.sources.indices
                                .groupBy { entry.issues.getOrElse(it) { "" } }
                                .forEach { (issue, indices) ->
                                    Column {
                                        indices.map { entry.sources[it] }.distinct().forEach { source ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = source.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                )
                                                // A badge on a non-matching entry would read as a verification.
                                                if (entryMatches &&
                                                    (
                                                        source == Source.HTTPS_VERIFIED_DOMAIN ||
                                                            source == Source.DNS_VERIFIED_DOMAIN
                                                        )
                                                ) {
                                                    Spacer(Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.Verified,
                                                        contentDescription = null,
                                                        tint = InternalDatabaseStatus.MATCH.contentColor(),
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    submissionIssueUrl(issue)?.let { url ->
                                        OutlinedButton(
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                openSubmissionUri(context, url.toUri(), R.string.link_no_browser)
                                            },
                                        ) {
                                            Text(
                                                stringResource(
                                                    if (issue.startsWith("GH-")) {
                                                        R.string.submission_on_github
                                                    } else {
                                                        R.string.submission_on_codeberg
                                                    },
                                                ),
                                            )
                                        }
                                    }
                                }
                        }
                    }
                }

            if (showSharingTools && internalDatabaseInfo != null) {
                val verificationData = GitHubAppSubmission.buildVerificationInfo(packageName, hashes)
                val mimeType = "text/plain"
                val clipLabel = stringResource(R.string.verification_info_clip_label)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, verificationData)
                                type = mimeType
                            }
                            val shareIntent = Intent.createChooser(sendIntent, null)
                            context.startActivity(shareIntent)
                        },
                    ) {
                        Text(stringResource(R.string.share_verification_info))
                    }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            coroutineScope.launch {
                                val clip = ClipData.newPlainText(clipLabel, verificationData)
                                clipboard.setClipEntry(ClipEntry(clip))
                            }
                        },
                    ) {
                        Text(stringResource(R.string.copy_verification_info))
                    }
                }
            }
        }

            Spacer(Modifier.padding(WindowInsets.navigationBars.asPaddingValues()))
        }
    }
}

private suspend fun copyVerificationInfoToClipboard(
    context: android.content.Context,
    clipboard: Clipboard,
    verificationData: String,
) {
    val clip = ClipData.newPlainText(
        context.getString(R.string.verification_info_clip_label),
        verificationData,
    )
    clipboard.setClipEntry(ClipEntry(clip))
    Toast.makeText(
        context,
        context.getString(R.string.verification_info_copied_toast),
        Toast.LENGTH_SHORT,
    ).show()
}

private fun openSubmissionUri(
    context: Context,
    issueUri: Uri,
    @StringRes noBrowserMessageRes: Int,
) {
    val intent = browserOnlyIntent(context, issueUri)
    if (intent == null) {
        Toast.makeText(
            context,
            context.getString(noBrowserMessageRes),
            Toast.LENGTH_LONG,
        ).show()
        return
    }

    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(
            context,
            context.getString(noBrowserMessageRes),
            Toast.LENGTH_LONG,
        ).show()
    }
}

private fun browserOnlyIntent(context: Context, uri: Uri): Intent? {
    val packageManager = context.packageManager
    val browserProbeIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.example.com")).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    val browserPackages = packageManager.queryIntentActivities(
        browserProbeIntent,
        PackageManager.MATCH_DEFAULT_ONLY,
    ).map { it.activityInfo.packageName }
        .distinct()

    val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }

    val defaultBrowserPackage = packageManager.resolveActivity(
        browserProbeIntent,
        PackageManager.MATCH_DEFAULT_ONLY,
    )?.activityInfo?.packageName
        ?.takeIf { it in browserPackages }

    if (defaultBrowserPackage != null) {
        return Intent(viewIntent).setPackage(defaultBrowserPackage)
    }

    val browserIntents = browserPackages.map { packageName ->
        Intent(viewIntent).setPackage(packageName)
    }
    return when (browserIntents.size) {
        0 -> null
        1 -> browserIntents.single()
        else -> Intent.createChooser(browserIntents.first(), null).apply {
            putExtra(Intent.EXTRA_INITIAL_INTENTS, browserIntents.drop(1).toTypedArray<Parcelable>())
        }
    }
}

private fun isGitHubAppInstalled(packageManager: PackageManager): Boolean =
    try {
        packageManager.getPackageInfo(
            "com.github.android",
            0,
        )
        true
    } catch (_: NameNotFoundException) {
        false
    }
