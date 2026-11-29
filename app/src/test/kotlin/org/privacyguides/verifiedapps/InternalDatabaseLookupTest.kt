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
        val result = internalDatabaseInfoFor(verification("com.other", listOf(fingerprint)), byPackage)
        assertEquals(InternalDatabaseStatus.NOT_FOUND, result.internalDatabaseStatus)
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

    @Test
    fun match_reportsOtherEntrySources() {
        val result = internalDatabaseInfoFor(
            verification("com.example.two", listOf(fingerprint)),
            mapOf(twoEntries.packageName to twoEntries),
        )
        assertEquals(InternalDatabaseStatus.MATCH, result.internalDatabaseStatus)
        assertEquals(listOf(Source.GITHUB), result.sources)
        assertEquals(listOf(Source.GOOGLE_PLAY_STORE, Source.FDROID), result.otherSources)
    }

    @Test
    fun noMatch_reportsAllEntrySources() {
        val result = internalDatabaseInfoFor(
            verification("com.example.two", listOf("DD:EE:FF")),
            mapOf(twoEntries.packageName to twoEntries),
        )
        assertEquals(InternalDatabaseStatus.NOMATCH_OTHER_SOURCE, result.internalDatabaseStatus)
        assertEquals(listOf(Source.GITHUB, Source.GOOGLE_PLAY_STORE, Source.FDROID), result.otherSources)
    }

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
