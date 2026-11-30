// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps.ui

import android.app.Application
import android.content.ContentResolver
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import org.privacyguides.verifiedapps.Source
import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.data.VerificationInfo
import org.privacyguides.verifiedapps.data.VerifyAppUiState
import org.privacyguides.verifiedapps.github.AppInstallSource
import org.privacyguides.verifiedapps.internalDatabaseInfoFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.UUID

class VerifyAppViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(VerifyAppUiState())
    val uiState: StateFlow<VerifyAppUiState> = _uiState.asStateFlow()

    private var apkLoad: Job? = null

    /** The APK whose result is on screen, kept across process death so it can be loaded again. */
    val shownApkUri: Uri? get() = savedState[SHOWN_APK_URI]

    /** The package that sent [shownApkUri], kept with it: a recreated activity only knows its first sender. */
    val shownApkSender: String? get() = savedState[SHOWN_APK_SENDER]

    fun setAppVerificationInfo(
        name: String,
        packageName: String,
        hashes: Hashes,
        internalDatabaseInfo: InternalDatabaseInfo?,
        isSystemApp: Boolean = false,
    ) {
        apkLoad?.cancel()
        savedState[SHOWN_APK_URI] = null
        _uiState.update {
            it.copy(
                name = name,
                packageName = packageName,
                hashes = hashes,
                internalDatabaseInfo = internalDatabaseInfo,
                isSystemApp = isSystemApp,
                isApkFile = false,
                // Clear any stale parse failure from a previous verification; this
                // ViewModel is activity-scoped and reused across verifications.
                apkFailedToParse = false,
                sender = null,
            )
        }
    }

    fun setAppIcon(icon: Drawable?) {
        _uiState.update { it.copy(icon = icon) }
    }

    /**
     * Reads the shown package again, as the app list would. False when an installed app is gone;
     * a database app that is still not installed keeps its screen.
     */
    fun refreshInstalledApp(): Boolean {
        val state = _uiState.value
        val application = getApplication<Application>()
        val packageManager = application.packageManager
        val packageInfo = try {
            packageManager.getPackageInfo(state.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (_: PackageManager.NameNotFoundException) {
            return state.internalDatabaseInfo == null
        }
        val entry = buildAppListEntries(listOf(packageInfo), packageManager, application.packageName)
            .singleOrNull() ?: return false
        setAppVerificationInfo(
            entry.name,
            entry.packageName,
            entry.hashes,
            entry.internalDatabaseInfo,
            isSystemApp = state.isSystemApp,
        )
        setAppIcon(AppIconCache.get(packageManager, entry.packageName))
        return true
    }

    fun setApkVerificationInfoAndInternalDatabaseStatusFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        packageManager: PackageManager,
        /** The package that sent the APK, when another app did. */
        senderPackage: String? = null,
    ) {
        apkLoad?.cancel()
        savedState[SHOWN_APK_URI] = uri
        savedState[SHOWN_APK_SENDER] = senderPackage
        // No part of the previous app may show while this one loads.
        _uiState.value = VerifyAppUiState(isApkFile = true, internalDatabaseInfo = null)
        apkLoad = viewModelScope.launch {
            // Written on the main thread, so a newer request's cancel cannot land between the check and the write.
            _uiState.value = try {
                // Copying and parsing an APK (potentially hundreds of MB) must never run on the main thread.
                withContext(Dispatchers.IO) {
                    readApk(contentResolver, uri, packageManager)
                        ?.copy(sender = senderPackage?.let { installedAppState(packageManager, it) })
                }
            } catch (@Suppress("TooGenericExceptionCaught") _: Exception) {
                // The URI comes from another app: a missing grant or its provider can throw anything.
                ensureActive()
                null
            } ?: VerifyAppUiState(apkFailedToParse = true, isApkFile = true, internalDatabaseInfo = null)
        }
    }

    /** An installed app's own result, as its app list entry opens it. Null when it is not installed. */
    private fun installedAppState(packageManager: PackageManager, packageName: String): VerifyAppUiState? {
        val packageInfo = try {
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        val entry = buildAppListEntries(listOf(packageInfo), packageManager, getApplication<Application>().packageName)
            .singleOrNull() ?: return null
        return VerifyAppUiState(
            name = entry.name,
            packageName = entry.packageName,
            hashes = entry.hashes,
            icon = AppIconCache.get(packageManager, entry.packageName),
            isSystemApp = packageManager.isInstalledSystemPackage(entry.packageName),
            internalDatabaseInfo = entry.internalDatabaseInfo,
        )
    }

    /** Null when the APK cannot be read or has no signing info. */
    private fun readApk(
        contentResolver: ContentResolver,
        uri: Uri,
        packageManager: PackageManager,
    ): VerifyAppUiState? {
        // A unique cache file per verification avoids concurrent overwrite/delete races.
        val tempFile = File(
            getApplication<Application>().cacheDir,
            "pending-verification-${UUID.randomUUID()}.apk"
        )
        try {
            val copied = contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
                true
            } ?: false
            if (!copied) return null

            // Android 9 only collects an archive's certificates when GET_SIGNATURES
            // is set; without it signingInfo comes back null there.
            @Suppress("DEPRECATION")
            val packageInfo = packageManager.getPackageArchiveInfo(
                tempFile.path,
                PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
            )
            // No signing info means we cannot produce fingerprints to compare.
            if (packageInfo?.signingInfo == null) return null

            val applicationInfo = packageInfo.applicationInfo ?: ApplicationInfo()
            applicationInfo.sourceDir = tempFile.path
            applicationInfo.publicSourceDir = tempFile.path

            val packageName = packageInfo.packageName
            val hashes = packageInfo.signingHashes()

            return VerifyAppUiState(
                name = packageManager.getApplicationLabel(applicationInfo).toString(),
                packageName = packageName,
                hashes = hashes,
                icon = packageManager.getApplicationIcon(applicationInfo),
                isSystemApp = packageManager.isInstalledSystemPackage(packageName),
                isApkFile = true,
                internalDatabaseInfo = internalDatabaseInfoFor(
                    // An APK file is a direct download wherever it is opened from.
                    VerificationInfo(
                        packageName,
                        hashes,
                        AppInstallSource.APP_SOURCE_DEV_WEBSITE,
                        packageInfo.isDebugSigned(),
                    ),
                ),
            )
        } finally {
            tempFile.delete()
        }
    }
}

private const val SHOWN_APK_URI = "shownApkUri"
private const val SHOWN_APK_SENDER = "shownApkSender"

/** Format a digest as upper-case, colon-separated hex (the fingerprint form people compare). */
internal fun ByteArray.toUpperColonHex(): String =
    joinToString(":") { "%02x".format(it) }.uppercase()

/** The app's signing fingerprints, as the database records them. */
internal fun PackageInfo.signingHashes(): Hashes {
    val signingInfo = signingInfo
        ?: throw IllegalStateException("PackageInfo.signingInfo is null for package $packageName")
    val hasMultipleSigners = signingInfo.hasMultipleSigners()

    // For multiple signers, every current signer must be present; otherwise the
    // full single-key rotation history is what identifies the app.
    val signatures = if (hasMultipleSigners) {
        signingInfo.apkContentsSigners
    } else {
        signingInfo.signingCertificateHistory
    }.map { signature ->
        MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).toUpperColonHex()
    }

    return Hashes(listOf(Source.NONE), signatures, hasMultipleSigners)
}

/** Whether a current signer is the Android SDK debug certificate. */
internal fun PackageInfo.isDebugSigned(): Boolean {
    val factory = CertificateFactory.getInstance("X.509")
    return signingInfo?.apkContentsSigners.orEmpty().any { signature ->
        try {
            val certificate = factory.generateCertificate(signature.toByteArray().inputStream()) as X509Certificate
            isDebugCertificateSubject(certificate.subjectX500Principal.name)
        } catch (_: CertificateException) {
            false
        }
    }
}

/**
 * [subject] in RFC 2253 form, as `X500Principal.getName()` returns it. Current Android build tools
 * encode the debug subject country-first; keytool-made debug keystores have it the other way round.
 */
internal fun isDebugCertificateSubject(subject: String): Boolean =
    subject == "C=US,O=Android,CN=Android Debug" || subject == "CN=Android Debug,O=Android,C=US"

private fun PackageManager.isInstalledSystemPackage(packageName: String): Boolean =
    getInstalledPackages(PackageManager.MATCH_SYSTEM_ONLY)
        .any { it.packageName == packageName }
