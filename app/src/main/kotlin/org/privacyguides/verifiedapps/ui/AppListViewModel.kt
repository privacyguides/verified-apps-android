// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps.ui

import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.VerificationInfo
import org.privacyguides.verifiedapps.github.AppInstallSource
import org.privacyguides.verifiedapps.internalDatabaseInfoFor
import org.privacyguides.verifiedapps.internalVerificationInfoDatabaseByPackage

data class AppListUiState(
    val userEntries: List<AppListEntry> = emptyList(),
    val systemEntries: List<AppListEntry> = emptyList(),
    /** Database packages that are not installed, as user-list entries. */
    val notInstalledEntries: List<AppListEntry> = emptyList(),
    val isLoadingUser: Boolean = false,
    val isLoadingSystem: Boolean = false,
    val isRefreshing: Boolean = false,
)

class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val packageManager: PackageManager = application.packageManager
    private val selfPackageName = application.packageName

    private val _uiState = MutableStateFlow(AppListUiState())
    val uiState: StateFlow<AppListUiState> = _uiState.asStateFlow()

    private var userLoadStarted = false
    private var systemLoadStarted = false

    fun ensureUserEntriesLoaded() {
        if (userLoadStarted) return
        userLoadStarted = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingUser = true) }
            val installed = withContext(Dispatchers.Default) { queryInstalledPackages() }
            val entries = withContext(Dispatchers.Default) {
                buildAppListEntries(
                    packages = installed.user,
                    packageManager = packageManager,
                    selfPackageName = selfPackageName,
                )
            }
            val notInstalled = withContext(Dispatchers.Default) {
                notInstalledEntries(installed)
            }
            _uiState.update {
                it.copy(userEntries = entries, notInstalledEntries = notInstalled, isLoadingUser = false)
            }
        }
    }

    fun ensureSystemEntriesLoaded() {
        if (systemLoadStarted) return
        systemLoadStarted = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSystem = true) }
            val entries = withContext(Dispatchers.Default) {
                buildAppListEntries(
                    packages = queryInstalledPackages().system,
                    packageManager = packageManager,
                    selfPackageName = selfPackageName,
                )
            }
            _uiState.update { it.copy(systemEntries = entries, isLoadingSystem = false) }
        }
    }

    /**
     * Re-reads the set of installed packages and rebuilds the list entries. This lets newly
     * installed (or removed) apps show up without restarting the app. The user list is refreshed
     * once its first load has started; the system list only when it is being shown.
     */
    fun refresh(showSystemApps: Boolean) {
        // A list that was never shown loads fresh, with its normal loading indicator, when it is.
        if (!userLoadStarted || _uiState.value.isRefreshing) return
        // A shown system list is refreshed here, so its one-shot loader must not run as well.
        if (showSystemApps) systemLoadStarted = true
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val installed = withContext(Dispatchers.Default) { queryInstalledPackages() }
            val userEntries = withContext(Dispatchers.Default) {
                buildAppListEntries(
                    packages = installed.user,
                    packageManager = packageManager,
                    selfPackageName = selfPackageName,
                )
            }
            val systemEntries = if (showSystemApps) {
                withContext(Dispatchers.Default) {
                    buildAppListEntries(
                        packages = installed.system,
                        packageManager = packageManager,
                        selfPackageName = selfPackageName,
                    )
                }
            } else {
                null
            }
            val notInstalled = withContext(Dispatchers.Default) {
                notInstalledEntries(installed)
            }
            _uiState.update { state ->
                state.copy(
                    userEntries = userEntries,
                    systemEntries = systemEntries ?: state.systemEntries,
                    notInstalledEntries = notInstalled,
                    isRefreshing = false,
                )
            }
        }
    }

    private fun queryInstalledPackages(): InstalledPackages {
        val systemPackageNames = packageManager.getInstalledPackages(PackageManager.MATCH_SYSTEM_ONLY)
            .mapTo(HashSet()) { it.packageName }
        val allPackages = packageManager.getInstalledPackages(PackageManager.GET_SIGNING_CERTIFICATES)
        return InstalledPackages(
            user = allPackages.filter { it.packageName !in systemPackageNames },
            system = allPackages.filter { it.packageName in systemPackageNames },
        )
    }

    private fun notInstalledEntries(installed: InstalledPackages): List<AppListEntry> {
        val installedNames = (installed.user + installed.system).mapTo(HashSet()) { it.packageName }
        return internalVerificationInfoDatabaseByPackage.keys
            .filter { it !in installedNames && it != selfPackageName }
            .map { AppListEntry(it, it, Hashes(emptyList(), emptyList(), false), internalDatabaseInfo = null) }
    }

    private data class InstalledPackages(
        val user: List<PackageInfo>,
        val system: List<PackageInfo>,
    )
}

internal fun buildAppListEntries(
    packages: List<PackageInfo>,
    packageManager: PackageManager,
    selfPackageName: String,
): List<AppListEntry> = packages.mapNotNull { packageInfo ->
    if (packageInfo.packageName == selfPackageName) return@mapNotNull null

    val applicationInfo = packageInfo.applicationInfo ?: return@mapNotNull null
    // Android should always return signing info when asked; one odd package must not crash the scan.
    if (packageInfo.signingInfo == null) return@mapNotNull null
    val name = packageManager.getApplicationLabel(applicationInfo).toString()
    val hashes = packageInfo.signingHashes()
    val verificationInfo = VerificationInfo(
        packageInfo.packageName,
        hashes,
        AppInstallSource.detectKnownAppSource(packageManager, packageInfo.packageName),
        packageInfo.isDebugSigned(),
    )

    AppListEntry(
        name = name,
        packageName = packageInfo.packageName,
        hashes = hashes,
        internalDatabaseInfo = internalDatabaseInfoFor(verificationInfo),
    )
}
