// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.github

import android.content.pm.PackageManager
import android.net.Uri
import org.privacyguides.verifiedapps.data.Hashes

/**
 * Builds a GitHub "new issue" URL that opens [app-submission.yml] or [app-debug-in-wild.yml] with
 * prefilled form fields.
 *
 * Field IDs match the forms in https://github.com/privacyguides/verified-apps/tree/main/.github/ISSUE_TEMPLATE
 */
object GitHubAppSubmission {

    private const val NEW_ISSUE_URI =
        "https://github.com/privacyguides/verified-apps/issues/new"

    private const val TEMPLATE = "app-submission.yml"
    private const val DEBUG_CERTIFICATE_TEMPLATE = "app-debug-in-wild.yml"

    /** Dropdown option text must match the issue forms exactly. */
    const val VERIFIER_VERIFIED_APPS = "Verified Apps (@privacyguides)"

    fun newIssueUri(
        packageManager: PackageManager,
        packageName: String,
        appLabel: String,
        hashes: Hashes,
        /** The source an APK file was checked against; null for an installed app, whose source is detected here. */
        installSource: String?,
        /** Opens the debug certificate report form instead of the submission form. */
        debugCertificate: Boolean = false,
    ): Uri {
        val verificationInfo = buildVerificationInfo(packageName, hashes)
        val title = buildTitle(appLabel, packageName, debugCertificate)
        val appSource = installSource ?: AppInstallSource.detectAppSource(packageManager, packageName)

        return Uri.parse(NEW_ISSUE_URI).buildUpon()
            .appendQueryParameter("template", if (debugCertificate) DEBUG_CERTIFICATE_TEMPLATE else TEMPLATE)
            .appendQueryParameter("title", title)
            .appendQueryParameter("verificationInfo", verificationInfo)
            .appendQueryParameter("appSource", appSource)
            .appendQueryParameter("verifier", VERIFIER_VERIFIED_APPS)
            .build()
    }

    fun buildVerificationInfo(packageName: String, hashes: Hashes): String =
        "$packageName\n${hashes.hashes.joinToString("\n")}"

    fun buildTitle(appLabel: String, packageName: String, debugCertificate: Boolean = false): String {
        val name = appLabel.trim().ifEmpty { packageName.trim() }
        return "${if (debugCertificate) "[Debug Cert]" else "[New]"}: $name"
    }
}
