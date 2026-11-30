// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps.ui

import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.data.InternalDatabaseStatus

enum class AppListTab {
    User,
    System,
}

data class AppListEntry(
    val name: String,
    val packageName: String,
    val hashes: Hashes,
    /** Null for a database package that is not installed. */
    val internalDatabaseInfo: InternalDatabaseInfo?,
)

enum class AppListSort {
    NAME_ASC,
    NAME_DESC,
    PACKAGE_ASC,
    STATUS,
}

enum class AppListFilter {
    VERIFIED,
    NOT_IN_DATABASE,
    MISMATCH,
    NOT_INSTALLED,
}

fun defaultStatusFilterMask(): Int =
    AppListFilter.entries.fold(0) { mask, filter -> mask or statusFilterBit(filter) } and
        statusFilterBit(AppListFilter.NOT_INSTALLED).inv()

fun statusFilterBit(filter: AppListFilter): Int = 1 shl filter.ordinal

fun isStatusFilterSelected(mask: Int, filter: AppListFilter): Boolean =
    (mask and statusFilterBit(filter)) != 0

fun toggleStatusFilter(mask: Int, filter: AppListFilter): Int {
    val bit = statusFilterBit(filter)
    return if ((mask and bit) != 0) {
        mask and bit.inv()
    } else {
        mask or bit
    }
}

fun AppListEntry.matchesSearch(query: String): Boolean {
    if (query.isBlank()) return true
    return name.contains(query, ignoreCase = true) ||
        packageName.contains(query, ignoreCase = true)
}

fun AppListEntry.matchesStatusFilter(filter: AppListFilter): Boolean {
    val status = internalDatabaseInfo?.internalDatabaseStatus ?: return filter == AppListFilter.NOT_INSTALLED
    return when (filter) {
        AppListFilter.VERIFIED ->
            status == InternalDatabaseStatus.MATCH || status == InternalDatabaseStatus.MATCH_OTHER_SOURCE
        AppListFilter.NOT_IN_DATABASE -> status == InternalDatabaseStatus.NOT_FOUND
        AppListFilter.MISMATCH ->
            status == InternalDatabaseStatus.NOMATCH ||
                status == InternalDatabaseStatus.NOMATCH_OTHER_SOURCE ||
                status == InternalDatabaseStatus.DEBUG_SIGNED ||
                status == InternalDatabaseStatus.DEBUG_IN_THE_WILD ||
                status == InternalDatabaseStatus.KEY_NEWER ||
                status == InternalDatabaseStatus.KEY_OLDER
        AppListFilter.NOT_INSTALLED -> false
    }
}

fun AppListEntry.matchesStatusFilters(mask: Int): Boolean =
    AppListFilter.entries.any { filter ->
        isStatusFilterSelected(mask, filter) && matchesStatusFilter(filter)
    }

fun compareAppListEntries(a: AppListEntry, b: AppListEntry, sort: AppListSort): Int = when (sort) {
    AppListSort.NAME_ASC -> a.name.compareTo(b.name, ignoreCase = true)
    AppListSort.NAME_DESC -> b.name.compareTo(a.name, ignoreCase = true)
    AppListSort.PACKAGE_ASC -> a.packageName.compareTo(b.packageName, ignoreCase = true)
    AppListSort.STATUS -> {
        val order = compareValues(
            statusSortOrder(a.internalDatabaseInfo?.internalDatabaseStatus),
            statusSortOrder(b.internalDatabaseInfo?.internalDatabaseStatus),
        )
        if (order != 0) order else a.name.compareTo(b.name, ignoreCase = true)
    }
}

private fun statusSortOrder(status: InternalDatabaseStatus?): Int = when (status) {
    InternalDatabaseStatus.MATCH -> 0
    InternalDatabaseStatus.MATCH_OTHER_SOURCE -> 1
    InternalDatabaseStatus.NOT_FOUND -> 2
    InternalDatabaseStatus.KEY_NEWER -> 3
    InternalDatabaseStatus.NOMATCH_OTHER_SOURCE -> 4
    InternalDatabaseStatus.KEY_OLDER -> 5
    InternalDatabaseStatus.DEBUG_IN_THE_WILD -> 6
    InternalDatabaseStatus.DEBUG_SIGNED -> 7
    InternalDatabaseStatus.NOMATCH -> 8
    null -> 9
}
