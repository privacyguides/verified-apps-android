// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.viewmodel.compose.viewModel
import org.privacyguides.verifiedapps.data.VerifyAppUiState
import org.privacyguides.verifiedapps.preferences.PreferencesViewModel
import org.privacyguides.verifiedapps.ui.VerifyAppViewModel
import org.privacyguides.verifiedapps.ui.theme.AppVerifierTheme

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "preferences")

class MainActivity : ComponentActivity() {
    /** The last intent delivered while this activity runs; null in a new or recreated activity. */
    private var latestIntent by mutableStateOf<Intent?>(null)
    private val verifyAppViewModel: VerifyAppViewModel by viewModels()

    private fun loadApk(uri: Uri?, sender: String?) {
        uri ?: return
        verifyAppViewModel.setApkVerificationInfoAndInternalDatabaseStatusFromUri(
            contentResolver,
            uri,
            packageManager,
            sender,
        )
    }

    /** The package that sent the current intent, as the system recorded it. Only right while it is delivered. */
    private fun senderPackage(): String? {
        // getReferrer() prefers these extras, which any sender can set.
        intent.removeExtra(Intent.EXTRA_REFERRER)
        intent.removeExtra(Intent.EXTRA_REFERRER_NAME)
        return referrer?.takeIf { it.scheme == "android-app" }?.host
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        loadApk(intent.apkUri(), senderPackage())
        latestIntent = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        when {
            savedInstanceState == null -> loadApk(intent.apkUri(), senderPackage())
            // Process death: the launch intent may be an older APK, so reload the one on screen, if any.
            // A rotation keeps the view model, and with it the loaded state.
            verifyAppViewModel.uiState.value == VerifyAppUiState() ->
                loadApk(verifyAppViewModel.shownApkUri, verifyAppViewModel.shownApkSender)
        }

        setContent {
            val preferencesViewModel: PreferencesViewModel = viewModel(
                factory = PreferencesViewModel.PreferencesViewModelFactory(dataStore)
            )

            val preferencesLoaded by preferencesViewModel.preferencesLoaded.collectAsState()

            AppVerifierTheme(
                preferencesViewModel = preferencesViewModel
            ) {
                if (!preferencesLoaded) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    AppVerifierApp(
                        modifier = Modifier,
                        verifyAppViewModel = verifyAppViewModel,
                        preferencesViewModel = preferencesViewModel,
                        incomingIntent = intent,
                        newIntent = latestIntent,
                    )
                }
            }
        }
    }
}
