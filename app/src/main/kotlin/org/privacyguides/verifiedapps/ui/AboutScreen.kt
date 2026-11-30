// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package org.privacyguides.verifiedapps.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.privacyguides.verifiedapps.R

private class AboutRow(
    @param:StringRes val name: Int,
    @param:StringRes val description: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun AboutScreen(
    onOpenAppListClicked: () -> Unit,
    onLicenseIconButtonClicked: () -> Unit,
    onPrivacyPolicyIconButtonClicked: () -> Unit,
    onCreditsIconButtonClicked: () -> Unit,
) {
    val context = LocalContext.current
    val pgCardBackground = Color(0xFFFFD06F)
    val pgCardContent = Color(0xFF28323F)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .statusBarsPadding()
                .padding(top = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val debugBuild = booleanResource(R.bool.debug_build)
            val bannerContentColor = if (debugBuild) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = if (debugBuild) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        modifier = Modifier.size(120.dp),
                    )
                    Text(
                        text = stringResource(R.string.app_header),
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                        color = bannerContentColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.startup_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = bannerContentColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = onOpenAppListClicked,
                        colors = if (debugBuild) {
                            ButtonDefaults.buttonColors(
                                containerColor = bannerContentColor,
                                contentColor = MaterialTheme.colorScheme.errorContainer,
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(R.string.open_app_list),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            Card(
                onClick = {
                    openExternalLink(context, "https://www.privacyguides.org")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = pgCardBackground,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_privacy_guides),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.visit_privacy_guides_setting_name),
                            style = MaterialTheme.typography.bodyLarge,
                            color = pgCardContent,
                        )
                        Text(
                            text = stringResource(R.string.visit_privacy_guides_setting_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = pgCardContent,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = pgCardContent,
                    )
                }
            }
            val playBuild = booleanResource(R.bool.play_build)
            listOfNotNull(
                AboutRow(
                    R.string.donation_setting_name,
                    R.string.donation_setting_description,
                    Icons.AutoMirrored.Filled.ExitToApp,
                    { openExternalLink(context, "https://www.privacyguides.org/donate") },
                ),
                AboutRow(
                    R.string.database_setting_name,
                    R.string.database_setting_description,
                    Icons.AutoMirrored.Filled.ExitToApp,
                    { openExternalLink(context, "https://github.com/privacyguides/verified-apps") },
                ),
                // Play policy: no pointing users at another update channel.
                AboutRow(
                    R.string.fdroid_repo_setting_name,
                    R.string.fdroid_repo_setting_description,
                    Icons.AutoMirrored.Filled.ExitToApp,
                    {
                        openExternalLink(
                            context,
                            "https://fdroid.link/#https://103.17.154.77/fdroid/privacyguides/fdroid/repo?fingerprint=14E81B3EB0D5682C6E822D2840E89685B2419E9188FC643C072433DCFA5C69B7",
                        )
                    },
                ).takeUnless { playBuild },
                AboutRow(
                    R.string.view_source_code_setting_name,
                    R.string.view_source_code_setting_description,
                    Icons.AutoMirrored.Filled.ExitToApp,
                    { openExternalLink(context, "https://github.com/privacyguides/verified-apps-android") },
                ),
                AboutRow(
                    R.string.license_setting_name,
                    R.string.license_setting_description,
                    Icons.Filled.Info,
                    onLicenseIconButtonClicked,
                ),
                AboutRow(
                    R.string.privacy_policy_setting_name,
                    R.string.privacy_policy_setting_description,
                    Icons.Filled.Info,
                    onPrivacyPolicyIconButtonClicked,
                ),
                AboutRow(
                    R.string.credits_setting_name,
                    R.string.credits_setting_description,
                    Icons.Filled.Info,
                    onCreditsIconButtonClicked,
                ),
            ).forEach { row ->
                ListItem(
                    modifier = Modifier.clickable(onClick = row.onClick),
                    headlineContent = { Text(stringResource(row.name)) },
                    supportingContent = { Text(stringResource(row.description)) },
                    trailingContent = {
                        Icon(row.icon, contentDescription = null)
                    },
                )
            }
        }
    }
}

// LocalUriHandler.openUri wraps a missing-browser ActivityNotFoundException in
// IllegalArgumentException and crashes the screen; launch the intent directly
// so we can catch it and toast instead, matching openSubmissionUri.
private fun openExternalLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(
            context,
            context.getString(R.string.link_no_browser),
            Toast.LENGTH_LONG,
        ).show()
    }
}
