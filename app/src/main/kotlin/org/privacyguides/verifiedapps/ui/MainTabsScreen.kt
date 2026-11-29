// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps.ui

import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.preferences.PreferencesViewModel

/** The main tabs, in pager and bottom bar order. */
enum class BottomNavPage {
    About,
    AppList,
    OpenApk,
    Settings,
}

@Composable
fun MainTabsScreen(
    pagerState: PagerState,
    searchQuery: String,
    sortOrdinal: Int,
    onSortOrdinalChange: (Int) -> Unit,
    statusFilterMask: Int,
    onStatusFilterMaskChange: (Int) -> Unit,
    onAppListItemClick: (
        name: String,
        packageName: String,
        hashes: Hashes,
        icon: Drawable?,
        internalDatabaseInfo: InternalDatabaseInfo?,
        isSystemApp: Boolean,
    ) -> Unit,
    onQueryChange: (query: String) -> Unit,
    onSearch: (query: String) -> Unit,
    onSearchActiveChange: (active: Boolean) -> Unit,
    showSystemApps: Boolean,
    appListViewModel: AppListViewModel,
    onOpenApkFile: () -> Unit,
    preferencesViewModel: PreferencesViewModel,
    onOpenAppListClicked: () -> Unit,
    onLicenseIconButtonClicked: () -> Unit,
    onPrivacyPolicyIconButtonClicked: () -> Unit,
    onCreditsIconButtonClicked: () -> Unit,
) {
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1,
    ) { page ->
        when (BottomNavPage.entries[page]) {
            BottomNavPage.About -> AboutScreen(
                onOpenAppListClicked = onOpenAppListClicked,
                onLicenseIconButtonClicked = onLicenseIconButtonClicked,
                onPrivacyPolicyIconButtonClicked = onPrivacyPolicyIconButtonClicked,
                onCreditsIconButtonClicked = onCreditsIconButtonClicked,
            )
            BottomNavPage.AppList -> AppListScreen(
                searchQuery = searchQuery,
                sortOrdinal = sortOrdinal,
                onSortOrdinalChange = onSortOrdinalChange,
                statusFilterMask = statusFilterMask,
                onStatusFilterMaskChange = onStatusFilterMaskChange,
                onClickAppItem = onAppListItemClick,
                onQueryChange = onQueryChange,
                onSearch = onSearch,
                onSearchActiveChange = onSearchActiveChange,
                showSystemApps = showSystemApps,
                appListViewModel = appListViewModel,
            )
            BottomNavPage.OpenApk -> OpenApkScreen(onOpenApkFile = onOpenApkFile)
            BottomNavPage.Settings -> SettingsScreen(preferencesViewModel = preferencesViewModel)
        }
    }
}
