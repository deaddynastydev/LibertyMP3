package com.libertymp3.player.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.google.gson.Gson
import com.libertymp3.player.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.security.MessageDigest

/**
 * Blocking GitHub release check and verified APK download. Every method performs network
 * and file IO and is meant to be called from Dispatchers.IO.
 */
class UpdateRepository(
    private val apiClient: OkHttpClient,
    private val downloadClient: OkHttpClient,
    gson: Gson,
    appContext: Context,
    private val apiUrl: String = BuildConfig.GITHUB_API_URL,
    private val currentVersion: String = BuildConfig.VERSION_NAME
) {

    private val appContext: Context = appContext.applicationContext

    /**
     * Checks GitHub for the latest release. A missing APK asset does not fail the check;
     * the download step reports [UpdateError.NO_APK] instead.
     */
    fun checkLatest(): UpdateCheckResult {
        val request = Request.Builder()
            .url("$apiUrl/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
            .header("User-Agent", userAgent())
            .build()
        return try {
            apiClient.newCall(request).execute().use { response ->
                if (response.code == HTTP_NOT_FOUND) {
                    return UpdateCheckResult.Failure(UpdateError.NO_RELEASE)
                }
                if (!response.isSuccessful) {
                    return UpdateCheckResult.Failure(UpdateError.NETWORK)
                }
                val body = response.body?.string()
                    ?: return UpdateCheckResult.Failure(UpdateError.NETWORK)
                val info = parseLatestRelease(body)
                    ?: return UpdateCheckResult.Failure(UpdateError.NO_RELEASE)
                if (!isNewerVersion(info.versionName, currentVersion)) {
                    return UpdateCheckResult.UpToDate(info.versionName)
                }
                UpdateCheckResult.Available(info)
            }
        } catch (e: IOException) {
            UpdateCheckResult.Failure(UpdateError.NETWORK)
        } catch (e: Exception) {
            UpdateCheckResult.Failure(UpdateError.UNKNOWN)
        }
    }

    /**
     * Downloads the release APK into files/updates and verifies SHA-256 (release digest or
     * .sha256 asset) plus the signing certificate against the installed app. Blocking.
     */
    fun downloadApk(
        info: UpdateReleaseInfo,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ): UpdateDownloadResult {
        val url = info.apkUrl ?: return UpdateDownloadResult.Failure(UpdateError.NO_APK)
        if (Thread.currentThread().isInterrupted) {
            return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
        }

        val updatesDir = File(appContext.filesDir, UPDATES_DIR_NAME)
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
        }
        val fileName = targetFileName(info)
        val finalFile = File(updatesDir, fileName)
        val partFile = File(updatesDir, "$fileName.part")
        partFile.delete()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent())
            .build()
        val response = try {
            downloadClient.newCall(request).execute()
        } catch (e: IOException) {
            partFile.delete()
            return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
        }

        response.use { responseBody ->
            if (!responseBody.isSuccessful) {
                return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
            }
            val body = responseBody.body
                ?: return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
            val contentLength = body.contentLength()
            val totalBytes = if (contentLength > 0) contentLength else info.apkSize
            if (contentLength > MAX_DOWNLOAD_BYTES ||
                (contentLength <= 0 && info.apkSize > MAX_DOWNLOAD_BYTES)
            ) {
                return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
            }
            try {
                body.byteStream().use { input ->
                    partFile.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER_SIZE_BYTES)
                        var downloaded = 0L
                        var lastReported = 0L
                        var lastPercent = -1
                        while (true) {
                            if (Thread.currentThread().isInterrupted) {
                                throw InterruptedIOException("update download interrupted")
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            if (downloaded > MAX_DOWNLOAD_BYTES) {
                                throw IOException("update download exceeds size limit")
                            }
                            output.write(buffer, 0, read)
                            val percent = if (totalBytes > 0) {
                                ((downloaded * 100) / totalBytes).toInt()
                            } else {
                                -1
                            }
                            val reportNow = downloaded - lastReported >= PROGRESS_STEP_BYTES ||
                                (totalBytes > 0 && percent != lastPercent)
                            if (reportNow) {
                                onProgress(downloaded, totalBytes)
                                lastReported = downloaded
                                lastPercent = percent
                            }
                        }
                    }
                }
            } catch (e: InterruptedIOException) {
                partFile.delete()
                return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
            } catch (e: IOException) {
                partFile.delete()
                return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
            }
        }

        if (Thread.currentThread().isInterrupted) {
            partFile.delete()
            return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
        }

        val expectedSha256 = info.expectedSha256
            ?: info.checksumUrl?.let { checksumUrl ->
                fetchChecksumText(checksumUrl)?.let { text -> parseSha256Text(text, info.apkName) }
            }
        if (expectedSha256 != null) {
            val actualSha256 = fileSha256Hex(partFile)
            if (actualSha256 == null || !actualSha256.equals(expectedSha256, ignoreCase = true)) {
                partFile.delete()
                return UpdateDownloadResult.Failure(UpdateError.CHECKSUM_MISMATCH)
            }
        }

        if (!verifyApkSignature(partFile)) {
            partFile.delete()
            return UpdateDownloadResult.Failure(UpdateError.SIGNATURE_MISMATCH)
        }

        if (Thread.currentThread().isInterrupted) {
            partFile.delete()
            return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
        }

        if (finalFile.exists()) finalFile.delete()
        if (!partFile.renameTo(finalFile)) {
            partFile.delete()
            return UpdateDownloadResult.Failure(UpdateError.DOWNLOAD)
        }

        cleanupOldUpdates(keep = finalFile)
        return UpdateDownloadResult.Success(finalFile)
    }

    /** Deletes leftover files in the updates directory, optionally keeping [keep]. */
    fun cleanupOldUpdates(keep: File? = null) {
        val updatesDir = File(appContext.filesDir, UPDATES_DIR_NAME)
        val children = updatesDir.listFiles() ?: return
        for (child in children) {
            if (keep != null && child.absolutePath == keep.absolutePath) continue
            child.deleteRecursively()
        }
    }

    private fun userAgent(): String = "LibertyMP3/$currentVersion (Android)"

    /** Sanitized file name: <safe apkName> or LibertyMP3-<version>.apk. */
    private fun targetFileName(info: UpdateReleaseInfo): String {
        val fallback = "$DEFAULT_APK_PREFIX-${info.versionName}.apk"
        val raw = info.apkName?.trim().orEmpty().ifEmpty { fallback }
        val sanitized = buildString {
            for (c in raw) {
                append(if (c.isLetterOrDigit() || c == '.' || c == '-' || c == '_') c else '_')
            }
        }
        val cleaned = sanitized.trimStart('.').ifEmpty { fallback }
        return if (cleaned.endsWith(APK_SUFFIX, ignoreCase = true)) cleaned else "$cleaned$APK_SUFFIX"
    }

    /** Fetches a small checksum file, truncated to [MAX_CHECKSUM_TEXT_BYTES]; null on error. */
    private fun fetchChecksumText(url: String): String? = try {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent())
            .build()
        apiClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val body = response.body ?: return@use null
            val source = body.source()
            source.request(MAX_CHECKSUM_TEXT_BYTES + 1)
            val readable = minOf(source.buffer.size, MAX_CHECKSUM_TEXT_BYTES)
            source.buffer.readUtf8(readable)
        }
    } catch (e: IOException) {
        null
    } catch (e: Exception) {
        null
    }

    /** Verifies the downloaded APK is signed with the same certificate as the installed app. */
    private fun verifyApkSignature(apkFile: File): Boolean = try {
        val packageManager = appContext.packageManager
        val flags = signingFlags()
        val archiveInfo = packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: return false
        val archiveHashes = certificateSha256s(archiveInfo, flags)
        if (archiveHashes.isEmpty()) return false
        val installedInfo = packageManager.getPackageInfo(appContext.packageName, flags)
            ?: return false
        val installedHashes = certificateSha256s(installedInfo, flags)
        if (installedHashes.isEmpty()) return false
        archiveHashes.any { it in installedHashes }
    } catch (e: Exception) {
        false
    }

    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun certificateSha256s(info: PackageInfo, flags: Int): Set<String> {
        val signatures = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            (flags and PackageManager.GET_SIGNING_CERTIFICATES) != 0
        ) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()
        return signatures.mapTo(mutableSetOf()) { signature -> sha256Hex(signature.toByteArray()) }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun fileSha256Hex(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE_BYTES)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
    } catch (e: IOException) {
        null
    } catch (e: Exception) {
        null
    }

    private companion object {
        private const val UPDATES_DIR_NAME = "updates"
        private const val BUFFER_SIZE_BYTES = 8 * 1024
        private const val PROGRESS_STEP_BYTES = 64L * 1024
        private const val MAX_DOWNLOAD_BYTES = 200L * 1024 * 1024
        private const val MAX_CHECKSUM_TEXT_BYTES = 64L * 1024
        private const val DEFAULT_APK_PREFIX = "LibertyMP3"
        private const val GITHUB_API_VERSION = "2022-11-28"
        private const val HTTP_NOT_FOUND = 404
    }
}
