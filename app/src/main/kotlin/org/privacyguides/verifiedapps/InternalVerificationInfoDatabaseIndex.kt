// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps

import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.data.InternalDatabaseStatus
import org.privacyguides.verifiedapps.data.VerificationInfo
import org.privacyguides.verifiedapps.github.AppInstallSource

/**
 * Package-name index over [internalVerificationInfoDatabase] for O(1) lookups.
 *
 * It lives in this file because `.github/scripts/generate_internal_db.py` regenerates
 * InternalVerificationInfoDatabase.kt wholesale. If a package appears twice, which should not
 * happen, the first entry wins.
 */
internal val internalVerificationInfoDatabaseByPackage: Map<String, InternalDatabaseVerificationInfo> by lazy {
    buildMap {
        for (info in internalVerificationInfoDatabase) {
            putIfAbsent(info.packageName, info)
        }
    }
}

/**
 * Resolve a parsed app's [VerificationInfo] to its status against the bundled database.
 *
 * No Android dependencies so the security-critical match logic can be unit tested directly.
 * Matching is strict set-equality of fingerprints, so it can only ever produce a false mismatch,
 * never a false verification.
 */
internal fun internalDatabaseInfoFor(
    verificationInfo: VerificationInfo,
    byPackage: Map<String, InternalDatabaseVerificationInfo> = internalVerificationInfoDatabaseByPackage,
): InternalDatabaseInfo {
    val matchedInfo = byPackage[verificationInfo.packageName]
        ?: return InternalDatabaseInfo(
            // Anyone can name a key like the debug key, so it must never hide a database mismatch.
            if (verificationInfo.debugSigned) InternalDatabaseStatus.DEBUG_SIGNED else InternalDatabaseStatus.NOT_FOUND,
            listOf(Source.NONE),
            verificationInfo.installSource,
        )

    val (matching, other) = matchedInfo.hashesList.partition {
        it.matchesSigningFingerprints(verificationInfo.hashes)
    }
    val otherSources = other.flatMap { it.sources }.distinct()
    val installSources = AppInstallSource.databaseSources(verificationInfo.installSource)
    if (matching.isEmpty()) {
        val appHashes = verificationInfo.hashes
        val status = when {
            other.any { appHashes.isProperSubsetOf(it) } -> InternalDatabaseStatus.KEY_OLDER
            other.any { it.isProperSubsetOf(appHashes) } -> InternalDatabaseStatus.KEY_NEWER
            otherSources.any { it in installSources } -> InternalDatabaseStatus.NOMATCH
            else -> InternalDatabaseStatus.NOMATCH_OTHER_SOURCE
        }
        return InternalDatabaseInfo(status, listOf(Source.NONE), verificationInfo.installSource)
    }
    val sources = matching.flatMap { it.sources }.distinct()
    val status = if (verificationInfo.debugSigned) {
        // The entry records what is distributed, so the debug key is in use outside development.
        InternalDatabaseStatus.DEBUG_IN_THE_WILD
    } else if (installSources.isEmpty() ||
        sources.any {
            it in installSources || it == Source.HTTPS_VERIFIED_DOMAIN || it == Source.DNS_VERIFIED_DOMAIN
        }
    ) {
        InternalDatabaseStatus.MATCH
    } else {
        InternalDatabaseStatus.MATCH_OTHER_SOURCE
    }
    return InternalDatabaseInfo(status, sources, verificationInfo.installSource)
}

/** Link to the submission issue a database `Hashes.issues` reference ("GH-123", "CB-45") names, or null. */
internal fun submissionIssueUrl(issue: String): String? {
    val match = Regex("(GH|CB)-([0-9]+)").matchEntire(issue) ?: return null
    val (tracker, number) = match.destructured
    return when (tracker) {
        "GH" -> "https://github.com/privacyguides/verified-apps/issues/$number"
        else -> "https://codeberg.org/privacyguides/verified-apps/issues/$number"
    }
}
