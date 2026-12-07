// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.github

import android.annotation.SuppressLint
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import org.privacyguides.verifiedapps.Source

/**
 * Maps Android install metadata to [app-submission.yml] `appSource` dropdown values.
 *
 * Detection is best-effort: the installer-of-record can be missing, spoofed, or reported as the
 * system package installer (common for F-Droid). [detectKnownAppSource] trusts exact
 * [INSTALLER_TO_APP_SOURCE] entries, and reports [APP_SOURCE_DEV_WEBSITE] when the system package
 * installer installed the app, a browser started the install, or Android reports a local or
 * downloaded file. [detectAppSource] also
 * guesses from installer name substrings and falls back to [APP_SOURCE_OTHER].
 */
object AppInstallSource {

    const val APP_SOURCE_GOOGLE_PLAY = "Google Play / Aurora Store"
    const val APP_SOURCE_F_DROID = "F-Droid"
    const val APP_SOURCE_ACCRESCENT = "Accrescent"
    const val APP_SOURCE_TRIPLEBIT_APPS = "Triplebit Apps"
    const val APP_SOURCE_OBTAINIUM = "Obtainium"
    const val APP_SOURCE_GITHUB = "GitHub"
    const val APP_SOURCE_GITLAB = "GitLab"
    const val APP_SOURCE_CODEBERG = "Codeberg"
    const val APP_SOURCE_DEV_WEBSITE = "Developer's Website"
    const val APP_SOURCE_OTHER = "Other"

    private val INSTALLER_TO_APP_SOURCE = mapOf(
        // Google Play and Play-related
        "com.android.vending" to APP_SOURCE_GOOGLE_PLAY,
        "com.google.android.feedback" to APP_SOURCE_GOOGLE_PLAY,
        "com.aurora.store" to APP_SOURCE_GOOGLE_PLAY,
        "com.aurora.store.nightly" to APP_SOURCE_GOOGLE_PLAY,
        "org.fdroid.fdroid" to APP_SOURCE_F_DROID,
        "org.fdroid.basic" to APP_SOURCE_F_DROID,
        // F-Droid clients; in the form, Aurora Droid would otherwise hit the "aurora" fallback
        "com.aurora.adroid" to APP_SOURCE_F_DROID,
        "com.looker.droidify" to APP_SOURCE_F_DROID,
        "com.machiav3lli.fdroid" to APP_SOURCE_F_DROID,
        "app.accrescent.client" to APP_SOURCE_ACCRESCENT,
        "org.triplebit.apps" to APP_SOURCE_TRIPLEBIT_APPS,
        // Git hosting / release clients (when they remain installer of record)
        "com.github.android" to APP_SOURCE_GITHUB,
        "com.gitlab.android" to APP_SOURCE_GITLAB,
        // In the form, Obtainium's F-Droid build must not hit the "fdroid" fallback
        "dev.imranr.obtainium" to APP_SOURCE_OBTAINIUM,
        "dev.imranr.obtainium.fdroid" to APP_SOURCE_OBTAINIUM,
    )

    /** The installer of record for APK files opened by hand; as initiator it says nothing. */
    private val SYSTEM_PACKAGE_INSTALLERS = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
    )

    private val INITIATING_BROWSER_INSTALLERS = setOf(
        "com.android.chrome",
        "com.google.android.apps.chrome",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "com.brave.browser",
        "com.sec.android.app.sbrowser",
    )

    /** The source shown in the submission form: the known source, else a best guess. */
    fun detectAppSource(packageManager: PackageManager, packageName: String): String {
        val (installing, initiating, packageSource) = readInstallInfo(packageManager, packageName)
        return mapInstaller(installing)
            ?: mapInstaller(initiating)
            ?: knownAppSource(installing, initiating, packageSource)
            ?: if (packageSource == PackageInstaller.PACKAGE_SOURCE_STORE) {
                APP_SOURCE_GOOGLE_PLAY
            } else {
                APP_SOURCE_OTHER
            }
    }

    /**
     * The source [packageName] was installed from, or null when unknown. Never guesses, because
     * the result decides the app's status icon in the app list.
     */
    fun detectKnownAppSource(packageManager: PackageManager, packageName: String): String? {
        val (installing, initiating, packageSource) = readInstallInfo(packageManager, packageName)
        return knownAppSource(installing, initiating, packageSource)
    }

    internal fun knownAppSource(installing: String?, initiating: String?, packageSource: Int): String? =
        INSTALLER_TO_APP_SOURCE[installing] ?: INSTALLER_TO_APP_SOURCE[initiating] ?: when {
            installing in SYSTEM_PACKAGE_INSTALLERS ||
                initiating in INITIATING_BROWSER_INSTALLERS ||
                packageSource == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE ||
                packageSource == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE -> APP_SOURCE_DEV_WEBSITE
            else -> null
        }

    /** Installing package, initiating package and package source; all unknown if not installed. */
    @SuppressLint("InlinedApi") // PACKAGE_SOURCE_* are compile-time constants, valid on every API level
    private fun readInstallInfo(
        packageManager: PackageManager,
        packageName: String,
    ): Triple<String?, String?, Int> = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sourceInfo = packageManager.getInstallSourceInfo(packageName)
            Triple(
                sourceInfo.installingPackageName,
                sourceInfo.initiatingPackageName,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    sourceInfo.packageSource
                } else {
                    PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED
                },
            )
        } else {
            @Suppress("DEPRECATION")
            val installer = packageManager.getInstallerPackageName(packageName)
            Triple(installer, null, PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        Triple(null, null, PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED)
    } catch (_: IllegalArgumentException) {
        // getInstallerPackageName throws this instead for a package that is not installed.
        Triple(null, null, PackageInstaller.PACKAGE_SOURCE_UNSPECIFIED)
    }

    /** The database sources an app from [appSource] may be listed under; empty when unknown. */
    fun databaseSources(appSource: String?): Set<Source> = when (appSource) {
        APP_SOURCE_GOOGLE_PLAY -> setOf(Source.GOOGLE_PLAY_STORE)
        // F-Droid clients don't expose which repository an app came from.
        APP_SOURCE_F_DROID -> Source.entries.filterTo(HashSet()) { "F-Droid" in it.displayName }
        APP_SOURCE_ACCRESCENT -> setOf(Source.ACCRESCENT)
        // Matched by name: the generated Source enum gains this entry at the next database sync.
        APP_SOURCE_TRIPLEBIT_APPS -> Source.entries.filterTo(HashSet()) { it.displayName == appSource }
        // Android can't say which site a sideloaded APK came from, nor where Obtainium fetched one.
        APP_SOURCE_OBTAINIUM, APP_SOURCE_GITHUB, APP_SOURCE_GITLAB, APP_SOURCE_CODEBERG, APP_SOURCE_DEV_WEBSITE ->
            setOf(Source.DIRECT_APK_LINK, Source.WEBSITE, Source.GITHUB, Source.GITLAB, Source.CODEBERG)
        else -> emptySet()
    }

    internal fun mapInstaller(installerPackage: String?): String? {
        if (installerPackage.isNullOrBlank()) {
            return null
        }
        INSTALLER_TO_APP_SOURCE[installerPackage]?.let { return it }
        return when {
            installerPackage.contains("fdroid", ignoreCase = true) -> APP_SOURCE_F_DROID
            installerPackage.contains("aurora", ignoreCase = true) -> APP_SOURCE_GOOGLE_PLAY
            installerPackage.contains("accrescent", ignoreCase = true) -> APP_SOURCE_ACCRESCENT
            installerPackage.contains("github", ignoreCase = true) -> APP_SOURCE_GITHUB
            installerPackage.contains("gitlab", ignoreCase = true) -> APP_SOURCE_GITLAB
            installerPackage.contains("codeberg", ignoreCase = true) -> APP_SOURCE_CODEBERG
            else -> null
        }
    }
}
