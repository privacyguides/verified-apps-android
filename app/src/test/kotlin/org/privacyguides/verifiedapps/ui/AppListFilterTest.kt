// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.privacyguides.verifiedapps.Source
import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.data.InternalDatabaseStatus

class AppListFilterTest {

    @Test
    fun defaultMask_selectsEveryFilterButNotInstalled() {
        val mask = defaultStatusFilterMask()
        AppListFilter.entries.forEach { filter ->
            assertEquals(filter != AppListFilter.NOT_INSTALLED, isStatusFilterSelected(mask, filter))
        }
    }

    @Test
    fun toggle_clearsThenRestoresSingleFilter() {
        val mask = defaultStatusFilterMask()

        val cleared = toggleStatusFilter(mask, AppListFilter.MISMATCH)
        assertFalse(isStatusFilterSelected(cleared, AppListFilter.MISMATCH))
        // Other filters are untouched.
        assertTrue(isStatusFilterSelected(cleared, AppListFilter.VERIFIED))
        assertTrue(isStatusFilterSelected(cleared, AppListFilter.NOT_IN_DATABASE))

        val restored = toggleStatusFilter(cleared, AppListFilter.MISMATCH)
        assertEquals(mask, restored)
    }

    @Test
    fun filterBits_areDistinct() {
        val bits = AppListFilter.entries.map { statusFilterBit(it) }
        assertEquals(bits.size, bits.toSet().size)
    }

    @Test
    fun notInstalledFilter_matchesExactlyNotInstalledEntries() {
        val hashes = Hashes(emptyList(), emptyList(), false)
        val notInstalled = AppListEntry("a", "a", hashes, internalDatabaseInfo = null)
        val installed = AppListEntry(
            "b",
            "b",
            hashes,
            InternalDatabaseInfo(InternalDatabaseStatus.NOT_FOUND, listOf(Source.NONE)),
        )
        AppListFilter.entries.forEach { filter ->
            assertEquals(filter == AppListFilter.NOT_INSTALLED, notInstalled.matchesStatusFilter(filter))
        }
        assertFalse(installed.matchesStatusFilter(AppListFilter.NOT_INSTALLED))
        assertTrue(compareAppListEntries(installed, notInstalled, AppListSort.STATUS) < 0)
    }
}
