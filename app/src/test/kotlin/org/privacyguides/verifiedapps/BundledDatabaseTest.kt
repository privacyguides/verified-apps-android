// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: MIT

package org.privacyguides.verifiedapps

import org.junit.Assert.assertEquals
import org.junit.Test

class BundledDatabaseTest {

    private val sha256Fingerprint = Regex("([0-9A-F]{2}:){31}[0-9A-F]{2}")

    @Test
    fun everyEntryIsWellFormed() {
        val problems = internalVerificationInfoDatabase.flatMap { info ->
            info.hashesList.flatMap { entry ->
                entry.hashes.filterNot { sha256Fingerprint.matches(it) }.map { "${info.packageName}: bad fingerprint $it" } +
                    listOfNotNull(
                        "${info.packageName}: lists Source.NONE".takeIf { Source.NONE in entry.sources },
                        "${info.packageName}: no fingerprints".takeIf { entry.hashes.isEmpty() },
                    )
            }
        }
        assertEquals(emptyList<String>(), problems)
    }
}
