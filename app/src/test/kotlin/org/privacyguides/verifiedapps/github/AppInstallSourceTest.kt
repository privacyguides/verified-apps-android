// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.github

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
        assertEquals(AppInstallSource.APP_SOURCE_DEV_WEBSITE, AppInstallSource.mapInstaller("dev.imranr.obtainium"))
        assertEquals(
            AppInstallSource.APP_SOURCE_DEV_WEBSITE,
            AppInstallSource.mapInstaller("dev.imranr.obtainium.fdroid"),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_DEV_WEBSITE,
            AppInstallSource.mapInstaller("com.google.android.packageinstaller"),
        )
        assertEquals(
            AppInstallSource.APP_SOURCE_DEV_WEBSITE,
            AppInstallSource.mapInstaller("com.android.packageinstaller"),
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
}
