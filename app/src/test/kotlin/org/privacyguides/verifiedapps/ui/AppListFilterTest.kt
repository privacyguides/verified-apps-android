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

    @Test
    fun keyRotationStatuses_areMismatchesSortedAroundSourceMismatch() {
        val hashes = Hashes(emptyList(), emptyList(), false)
        fun entry(status: InternalDatabaseStatus) =
            AppListEntry("a", "a", hashes, InternalDatabaseInfo(status, listOf(Source.NONE)))
        val ordered = listOf(
            InternalDatabaseStatus.NOT_FOUND,
            InternalDatabaseStatus.KEY_NEWER,
            InternalDatabaseStatus.NOMATCH_OTHER_SOURCE,
            InternalDatabaseStatus.KEY_OLDER,
            InternalDatabaseStatus.DEBUG_IN_THE_WILD,
            InternalDatabaseStatus.DEBUG_SIGNED,
        ).map(::entry)
        assertEquals(ordered, ordered.reversed().sortedWith { a, b -> compareAppListEntries(a, b, AppListSort.STATUS) })
        for (status in listOf(
            InternalDatabaseStatus.KEY_NEWER,
            InternalDatabaseStatus.KEY_OLDER,
            InternalDatabaseStatus.DEBUG_IN_THE_WILD,
            InternalDatabaseStatus.DEBUG_SIGNED,
        )) {
            AppListFilter.entries.forEach { filter ->
                assertEquals(filter == AppListFilter.MISMATCH, entry(status).matchesStatusFilter(filter))
            }
        }
    }
}
