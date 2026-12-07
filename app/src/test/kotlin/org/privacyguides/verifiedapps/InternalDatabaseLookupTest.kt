// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.InternalDatabaseStatus
import org.privacyguides.verifiedapps.data.VerificationInfo
import org.privacyguides.verifiedapps.github.AppInstallSource

class InternalDatabaseLookupTest {

    private val fingerprint = "AA:BB:CC"
    private val entry = InternalDatabaseVerificationInfo(
        "com.example.app",
        listOf(Hashes(listOf(Source.GITHUB), listOf(fingerprint), false)),
    )
    private val byPackage = mapOf(entry.packageName to entry)

    private fun verification(packageName: String, fingerprints: List<String>, installSource: String? = null) =
        VerificationInfo(packageName, Hashes(listOf(Source.NONE), fingerprints, false), installSource)

    @Test
    fun notFound_whenPackageAbsent() {
        val result = internalDatabaseInfoFor(
            verification("com.other", listOf(fingerprint), AppInstallSource.APP_SOURCE_F_DROID),
            byPackage,
        )
        assertEquals(InternalDatabaseStatus.NOT_FOUND, result.internalDatabaseStatus)
        // The verify screen shows the install source for apps that are not in the database too.
        assertEquals(AppInstallSource.APP_SOURCE_F_DROID, result.installSource)
    }

    @Test
    fun match_whenFingerprintsEqual() {
        val result = internalDatabaseInfoFor(verification("com.example.app", listOf(fingerprint)), byPackage)
        assertEquals(InternalDatabaseStatus.MATCH, result.internalDatabaseStatus)
        assertEquals(listOf(Source.GITHUB), result.sources)
    }

    @Test
    fun noMatchOtherSource_whenFingerprintDiffersAndInstallSourceUnknown() {
        val result = internalDatabaseInfoFor(verification("com.example.app", listOf("DD:EE:FF")), byPackage)
        assertEquals(InternalDatabaseStatus.NOMATCH_OTHER_SOURCE, result.internalDatabaseStatus)
    }

    private val twoEntries = InternalDatabaseVerificationInfo(
        "com.example.two",
        listOf(
            Hashes(listOf(Source.GITHUB), listOf(fingerprint), false),
            Hashes(listOf(Source.GOOGLE_PLAY_STORE, Source.FDROID), listOf("11:22:33"), false),
        ),
    )

    private fun statusFor(
        fingerprint: String,
        installSource: String?,
        info: InternalDatabaseVerificationInfo = entry,
    ) =
        internalDatabaseInfoFor(
            verification(info.packageName, listOf(fingerprint), installSource),
            mapOf(info.packageName to info),
        ).internalDatabaseStatus

    @Test
    fun match_whenInstallSourceUnknown() {
        assertEquals(InternalDatabaseStatus.MATCH, statusFor(fingerprint, null))
        assertEquals(InternalDatabaseStatus.MATCH, statusFor(fingerprint, AppInstallSource.APP_SOURCE_OTHER))
    }

    @Test
    fun match_whenMatchingEntryIsFromInstallSource() {
        assertEquals(InternalDatabaseStatus.MATCH, statusFor(fingerprint, AppInstallSource.APP_SOURCE_DEV_WEBSITE))
        assertEquals(InternalDatabaseStatus.MATCH, statusFor(fingerprint, AppInstallSource.APP_SOURCE_OBTAINIUM))
    }

    @Test
    fun match_whenMatchingEntryIsVerifiedDomain() {
        val verifiedDomain = InternalDatabaseVerificationInfo(
            "com.example.domain",
            listOf(
                Hashes(listOf(Source.GOOGLE_PLAY_STORE, Source.HTTPS_VERIFIED_DOMAIN), listOf(fingerprint), false),
            ),
        )
        assertEquals(
            InternalDatabaseStatus.MATCH,
            statusFor(fingerprint, AppInstallSource.APP_SOURCE_F_DROID, verifiedDomain),
        )
    }

    @Test
    fun matchOtherSource_whenMatchingEntryIsNotFromInstallSource() {
        assertEquals(
            InternalDatabaseStatus.MATCH_OTHER_SOURCE,
            statusFor(fingerprint, AppInstallSource.APP_SOURCE_GOOGLE_PLAY),
        )
    }

    @Test
    fun noMatch_whenEntryFromInstallSourceDiffers() {
        assertEquals(InternalDatabaseStatus.NOMATCH, statusFor("DD:EE:FF", AppInstallSource.APP_SOURCE_GITHUB))
    }

    @Test
    fun noMatchOtherSource_whenNoEntryIsFromInstallSource() {
        assertEquals(
            InternalDatabaseStatus.NOMATCH_OTHER_SOURCE,
            statusFor("DD:EE:FF", AppInstallSource.APP_SOURCE_GOOGLE_PLAY),
        )
    }

    @Test
    fun noMatch_whenOnlyOtherEntryIsFromInstallSource() {
        assertEquals(
            InternalDatabaseStatus.NOMATCH,
            statusFor("DD:EE:FF", AppInstallSource.APP_SOURCE_F_DROID, twoEntries),
        )
    }

    @Test
    fun debugSigned_neverHidesAMismatch() {
        for ((packageName, fingerprints, status) in listOf(
            Triple("com.other", listOf(fingerprint), InternalDatabaseStatus.DEBUG_SIGNED),
            Triple(entry.packageName, listOf(fingerprint), InternalDatabaseStatus.DEBUG_IN_THE_WILD),
            Triple(entry.packageName, listOf("DD:EE:FF"), InternalDatabaseStatus.NOMATCH),
        )) {
            val result = internalDatabaseInfoFor(
                verification(packageName, fingerprints, AppInstallSource.APP_SOURCE_GITHUB).copy(debugSigned = true),
                byPackage,
            )
            assertEquals(status, result.internalDatabaseStatus)
            assertEquals(AppInstallSource.APP_SOURCE_GITHUB, result.installSource)
        }
    }

    private val rotated = InternalDatabaseVerificationInfo(
        "com.example.rotated",
        listOf(Hashes(listOf(Source.GITHUB), listOf("E2:F3", "E3:91"), false)),
    )

    private fun rotationStatus(
        fingerprints: List<String>,
        info: InternalDatabaseVerificationInfo = rotated,
        hasMultipleSigners: Boolean = false,
    ) = internalDatabaseInfoFor(
        // Every entry here is from GitHub, so without rotation the status would be NOMATCH.
        VerificationInfo(
            info.packageName,
            Hashes(listOf(Source.NONE), fingerprints, hasMultipleSigners),
            AppInstallSource.APP_SOURCE_GITHUB,
        ),
        mapOf(info.packageName to info),
    ).internalDatabaseStatus

    @Test
    fun keyNewer_whenEntryIsPartOfAppHistory() {
        val older = rotated.copy(hashesList = listOf(Hashes(listOf(Source.GITHUB), listOf("E2:F3"), false)))
        assertEquals(InternalDatabaseStatus.KEY_NEWER, rotationStatus(listOf("E2:F3", "E3:91"), older))
    }

    @Test
    fun keyOlder_whenAppHistoryIsPartOfEntry() {
        assertEquals(InternalDatabaseStatus.KEY_OLDER, rotationStatus(listOf("E2:F3")))
    }

    @Test
    fun exactMatch_beatsRotation() {
        val both = rotated.copy(
            hashesList = rotated.hashesList + Hashes(listOf(Source.GITHUB), listOf("E2:F3"), false),
        )
        assertEquals(InternalDatabaseStatus.MATCH, rotationStatus(listOf("E2:F3"), both))
    }

    @Test
    fun keyOlder_beatsKeyNewer() {
        // The app's history contains the first entry and is contained in the second.
        val both = rotated.copy(
            hashesList = listOf(
                Hashes(listOf(Source.GITHUB), listOf("E2:F3"), false),
                Hashes(listOf(Source.GITHUB), listOf("E2:F3", "AA:00", "E3:91"), false),
            ),
        )
        assertEquals(InternalDatabaseStatus.KEY_OLDER, rotationStatus(listOf("E2:F3", "AA:00"), both))
    }

    @Test
    fun noRotation_whenEitherSideHasMultipleSigners() {
        assertEquals(
            InternalDatabaseStatus.NOMATCH,
            rotationStatus(listOf("E2:F3"), hasMultipleSigners = true),
        )
        val multiEntry = rotated.copy(hashesList = listOf(Hashes(listOf(Source.GITHUB), listOf("E2:F3", "E3:91"), true)))
        assertEquals(InternalDatabaseStatus.NOMATCH, rotationStatus(listOf("E2:F3"), multiEntry))
    }

    @Test
    fun unrelatedFingerprint_isStillMismatch() {
        assertEquals(InternalDatabaseStatus.NOMATCH, rotationStatus(listOf("DD:EE:FF")))
    }

    @Test
    fun submissionIssueUrl_resolvesTrackers() {
        assertEquals(
            "https://github.com/privacyguides/verified-apps/issues/123",
            submissionIssueUrl("GH-123"),
        )
        assertEquals(
            "https://codeberg.org/privacyguides/verified-apps/issues/45",
            submissionIssueUrl("CB-45"),
        )
    }

    @Test
    fun submissionIssueUrl_rejectsAnythingElse() {
        for (issue in listOf("", "GH-", "GL-1", "gh-1", "GH-12a", "GH-1/../x", "GH--1", " GH-1")) {
            assertNull(issue, submissionIssueUrl(issue))
        }
    }
}
