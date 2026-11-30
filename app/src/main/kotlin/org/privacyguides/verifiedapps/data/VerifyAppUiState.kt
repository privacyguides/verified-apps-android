// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps.data

import android.graphics.drawable.Drawable
import org.privacyguides.verifiedapps.Source

data class VerifyAppUiState(
    val name: String = "",
    val packageName: String = "",
    /** Empty by default, so a screen restored without its app leaves instead of showing a verdict. */
    val hashes: Hashes = Hashes(emptyList(), emptyList(), false),
    val icon: Drawable? = null,
    val apkFailedToParse: Boolean = false,
    val isSystemApp: Boolean = false,
    /** An APK file's result cannot go stale; an installed app's can. */
    val isApkFile: Boolean = false,
    /** Null for a database app that is not installed, and while an APK loads. */
    val internalDatabaseInfo: InternalDatabaseInfo? = InternalDatabaseInfo(
        InternalDatabaseStatus.NOT_FOUND,
        listOf(Source.NONE),
    ),
    /** The installed app that sent this APK, with its own result from when the APK arrived. Null when unknown. */
    val sender: VerifyAppUiState? = null,
)

data class InternalDatabaseInfo(
    val internalDatabaseStatus: InternalDatabaseStatus,
    val sources: List<Source>,
    val installSource: String? = null,
)

enum class InternalDatabaseStatus {
    NOT_FOUND,
    MATCH,
    /** Matches an entry, but none from the source the app was installed from. */
    MATCH_OTHER_SOURCE,
    NOMATCH,
    /** Matches no entry, and no entry is from the source the app was installed from. */
    NOMATCH_OTHER_SOURCE,
    /** Not in the database, and signed with the Android SDK debug certificate. */
    DEBUG_SIGNED,
    /** Matches an entry, and signed with the Android SDK debug certificate. */
    DEBUG_IN_THE_WILD,
    /** Matches no entry, but an entry's history is part of the app's: the app rotated to a newer key. */
    KEY_NEWER,
    /** Matches no entry, but the app's history is part of an entry's: the app still has an older key. */
    KEY_OLDER,
}

data class Hashes(
    val sources: List<Source>,
    val hashes: List<String>,
    val hasMultipleSigners: Boolean,
    /** Issue reference ("GH-123", "CB-45") of each of [sources], in order; empty when the entry lists none. */
    val issues: List<String> = emptyList(),
) {
    /**
     * Whether [other] describes the same signing configuration as this entry.
     * Fingerprint lists are compared as sets so order does not matter (e.g. certificate history).
     * [hasMultipleSigners] is not compared: the database does not record it.
     */
    fun matchesSigningFingerprints(other: Hashes): Boolean = hashes.toSet() == other.hashes.toSet()

    /** Whether this single-signer history is a proper, non-empty part of [other]'s, as after a key rotation. */
    fun isProperSubsetOf(other: Hashes): Boolean {
        if (hasMultipleSigners || other.hasMultipleSigners) {
            return false
        }
        val mine = hashes.toSet()
        val theirs = other.hashes.toSet()
        return mine.isNotEmpty() && mine != theirs && theirs.containsAll(mine)
    }
}

data class VerificationInfo(
    val packageName: String,
    val hashes: Hashes,
    /** An `AppInstallSource.APP_SOURCE_*` value, null when unknown. */
    val installSource: String? = null,
    val debugSigned: Boolean = false,
)
