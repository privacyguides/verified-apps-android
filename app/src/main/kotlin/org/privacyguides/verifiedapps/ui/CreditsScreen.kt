// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.privacyguides.verifiedapps.R

private const val ISC_LICENSE_TERMS =
        "Permission to use, copy, modify, and/or distribute this software for any purpose with or " +
        "without fee is hereby granted, provided that the above copyright notice and this permission " +
        "notice appear in all copies.\n" +
        "\n" +
        "THE SOFTWARE IS PROVIDED \"AS IS\" AND THE AUTHOR DISCLAIMS ALL WARRANTIES WITH REGARD TO THIS " +
        "SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL " +
        "THE AUTHOR BE LIABLE FOR ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY " +
        "DAMAGES WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN ACTION OF " +
        "CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF OR IN CONNECTION WITH THE USE " +
        "OR PERFORMANCE OF THIS SOFTWARE.\n"

private fun iscLicense(copyrightNotice: String): String =
    "\nISC License\n\n$copyrightNotice\n\n$ISC_LICENSE_TERMS"

private val ISC_LICENSE_SOUPSURPR =
    iscLicense("Copyright (c) 2024-2025 soupslurpr")

private val ISC_LICENSE_SOUPSURPR_ROUNDSALMON =
    iscLicense(
        "Copyright (c) 2024-2025 soupslurpr\nCopyright (c) 2026 RoundSalmon4",
    )

/** [notice] is shown above the text of [licenseAsset], a file from the repository's LICENSES folder. */
private data class CreditEntry(
    val name: String,
    val packageName: String,
    val notice: String = "",
    val licenseAsset: String? = null,
)

private val creditEntries = listOf(
    CreditEntry(
        name = "Verified Apps (Privacy Guides)",
        packageName = "Crowdsourced Android app signature data",
        notice = "\nCopyright (c) 2026 Privacy Guides & contributors\n\n",
        licenseAsset = "CC-BY-4.0.txt",
    ),
    CreditEntry(
        name = "AppVerifier",
        packageName = "dev.soupslurpr.appverifier",
        notice = ISC_LICENSE_SOUPSURPR,
    ),
    CreditEntry(
        name = "AppVerifierBG",
        packageName = "com.roundsalmon4.appverifier",
        notice = ISC_LICENSE_SOUPSURPR_ROUNDSALMON,
    ),
    CreditEntry(
        name = "Core Ktx",
        packageName = "androidx.core:core-ktx",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Kotlin Coroutines Android",
        packageName = "org.jetbrains.kotlinx:kotlinx-coroutines-android",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Activity Compose",
        packageName = "androidx.activity:activity-compose",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Compose Navigation",
        packageName = "androidx.navigation:navigation-compose",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Lifecycle ViewModel Compose",
        packageName = "androidx.lifecycle:lifecycle-viewmodel-compose",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Lifecycle Runtime Compose",
        packageName = "androidx.lifecycle:lifecycle-runtime-compose",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Android Preferences DataStore",
        packageName = "androidx.datastore:datastore-preferences",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Accompanist DrawablePainter",
        packageName = "com.google.accompanist:accompanist-drawablepainter",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Jetpack Compose BOM",
        packageName = "androidx.compose:compose-bom",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Compose Material3 Components",
        packageName = "androidx.compose.material3:material3",
        licenseAsset = "Apache-2.0.txt",
    ),
    CreditEntry(
        name = "Material Symbols",
        packageName = "androidx.compose.material:material-icons-extended",
        licenseAsset = "Apache-2.0.txt",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditsScreen(onNavigateUp: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.credits)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(modifier = Modifier.padding(innerPadding)) {
            items(creditEntries, key = { it.name }) { entry ->
                var expanded by rememberSaveable(entry.name) { mutableStateOf(false) }
                ListItem(
                    modifier = Modifier.clickable(
                        onClickLabel = stringResource(R.string.credits_view_license, entry.name),
                        role = Role.DropdownList,
                        onClick = { expanded = !expanded },
                    ),
                    headlineContent = { Text(text = entry.name) },
                    supportingContent = { Text(text = entry.packageName) },
                    trailingContent = {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Filled.KeyboardArrowDown
                            } else {
                                Icons.AutoMirrored.Filled.KeyboardArrowRight
                            },
                            contentDescription = if (expanded) {
                                stringResource(R.string.credits_collapse_license, entry.name)
                            } else {
                                stringResource(R.string.credits_expand_license, entry.name)
                            },
                        )
                    },
                )
                if (expanded) {
                    val context = LocalContext.current
                    Text(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        text = remember(entry) {
                            entry.notice + entry.licenseAsset
                                ?.let { context.assets.open(it).bufferedReader().use { reader -> reader.readText() } }
                                .orEmpty()
                        },
                    )
                }
        }
        item {
                Spacer(Modifier.padding(WindowInsets.navigationBars.asPaddingValues()))
            }
        }
    }
}