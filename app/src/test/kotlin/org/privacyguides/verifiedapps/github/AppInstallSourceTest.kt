// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.github

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import org.privacyguides.verifiedapps.Source

class AppInstallSourceTest {

    @Test
    fun mapsKnownInstallerPackages() {
        assertEquals(
            AppInstallSource.APP_SOURCE_GOOGLE_PLAY,
            AppInstallSource.mapInstaller("com.android.vending"),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_F_DROID,
            AppInstallSource.mapInstaller("org.fdroid.fdroid"),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_ACCRESCENT,
            AppInstallSource.mapInstaller("app.accrescent.client"),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_TRIPLEBIT_APPS,
            AppInstallSource.mapInstaller("org.triplebit.apps"),
        )
    }

    @Test
    fun mapsBySubstringFallback() {
        assertEquals(
            AppInstallSource.APP_SOURCE_F_DROID,
            AppInstallSource.mapInstaller("org.fdroid.basic.fork"),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_CODEBERG,
            AppInstallSource.mapInstaller("org.codeberg.client"),
        )
    }

    @Test
    fun returnsNullForNullBlankOrUnknown() {
        assertNull(AppInstallSource.mapInstaller(null))
        assertNull(AppInstallSource.mapInstaller("   "))
        assertNull(AppInstallSource.mapInstaller("com.unknown.installer"))
    }

    @Test
    fun exactInstallerEntriesWinOverSubstringFallbacks() {
        assertEquals(AppInstallSource.APP_SOURCE_F_DROID, AppInstallSource.mapInstaller("com.aurora.adroid"))
        assertEquals(AppInstallSource.APP_SOURCE_F_DROID, AppInstallSource.mapInstaller("com.looker.droidify"))
        assertEquals(AppInstallSource.APP_SOURCE_OBTAINIUM, AppInstallSource.mapInstaller("dev.imranr.obtainium"))
        assertEquals(
            AppInstallSource.APP_SOURCE_OBTAINIUM,
            AppInstallSource.mapInstaller("dev.imranr.obtainium.fdroid"),
        )
    }

    @Test
    fun knownAppSourcePrefersInstallerOfRecord() {
        assertEquals(
            AppInstallSource.APP_SOURCE_F_DROID,
            AppInstallSource.knownAppSource(
                "org.fdroid.fdroid",
                "com.android.chrome",
                PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE,
            ),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_ACCRESCENT,
            AppInstallSource.knownAppSource(null, "app.accrescent.client", PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED),
        )
    }

    @Test
    fun knownAppSourceDoesNotGuessUnknownStore() {
        assertNull(
            AppInstallSource.knownAppSource("com.unknown.store", null, PackageInstaller.PACKAGE_SOURCE_STORE),
        )
        assertNull(AppInstallSource.knownAppSource(null, null, PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED))
    }

    @Test
    fun knownAppSourceIgnoresSubstringGuesses() {
        assertEquals(
            AppInstallSource.APP_SOURCE_GOOGLE_PLAY,
            AppInstallSource.mapInstaller("com.example.aurora.installer"),
        )
        assertEquals(AppInstallSource.APP_SOURCE_F_DROID, AppInstallSource.mapInstaller("org.fdroid.basic.fork"))
        assertNull(
            AppInstallSource.knownAppSource(
                "com.example.aurora.installer",
                null,
                PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED,
            ),
        )
        assertNull(
            AppInstallSource.knownAppSource("org.fdroid.basic.fork", null, PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_F_DROID,
            AppInstallSource.knownAppSource(
                "com.machiav3lli.fdroid",
                null,
                PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED,
            ),
        )
    }

    @Test
    fun knownAppSourceCountsSystemInstallerOnlyAsInstallerOfRecord() {
        assertNull(
            AppInstallSource.knownAppSource(
                "com.unknown.store",
                "com.google.android.packageinstaller",
                PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED,
            ),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_DEV_WEBSITE,
            AppInstallSource.knownAppSource(
                "com.google.android.packageinstaller",
                "com.google.android.packageinstaller",
                PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED,
            ),
        )
    }

    @Test
    fun knownAppSourceTreatsFilesAndBrowsersAsDevWebsite() {
        assertEquals(
            AppInstallSource.APP_SOURCE_DEV_WEBSITE,
            AppInstallSource.knownAppSource(null, null, PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_DEV_WEBSITE,
            AppInstallSource.knownAppSource(null, null, PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_DEV_WEBSITE,
            AppInstallSource.knownAppSource(null, "org.mozilla.fenix", PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED),
        )
    }

    @Test
    fun fDroidDatabaseSourcesCoverEveryRepository() {
        val sources = AppInstallSource.databaseSources(AppInstallSource.APP_SOURCE_F_DROID)
        assertTrue(Source.FDROID in sources)
        assertTrue(Source.FDROID_IZZYONDROID in sources)
        assertTrue(Source.APP_FDROID_REPO in sources)
        assertTrue(Source.entries.filter { it.name.startsWith("F_DROID_") }.all { it in sources })
        assertTrue(Source.GOOGLE_PLAY_STORE !in sources)
    }

    @Test
    fun directDownloadDatabaseSources() {
        val expected = setOf(Source.DIRECT_APK_LINK, Source.WEBSITE, Source.GITHUB, Source.GITLAB, Source.CODEBERG)
        assertEquals(expected, AppInstallSource.databaseSources(AppInstallSource.APP_SOURCE_DEV_WEBSITE))
        assertEquals(expected, AppInstallSource.databaseSources(AppInstallSource.APP_SOURCE_GITHUB))
        assertEquals(expected, AppInstallSource.databaseSources(AppInstallSource.APP_SOURCE_OBTAINIUM))
    }

    @Test
    fun unknownInstallSourceHasNoDatabaseSources() {
        assertEquals(emptySet<Source>(), AppInstallSource.databaseSources(null))
        assertEquals(emptySet<Source>(), AppInstallSource.databaseSources(AppInstallSource.APP_SOURCE_OTHER))
    }
}
