package com.libertymp3.player.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Helpers to launch Android's package installer and the "install unknown apps" flow.
 * All functions swallow launch errors and report success as a Boolean.
 */
object UpdateInstaller {

    /** Whether this app may install APKs (user granted "install unknown apps"). API 26+. */
    fun canInstallFromUnknownSources(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /** Opens the system settings page for granting "install unknown apps". */
    fun openInstallPermissionSettings(context: Context): Boolean = try {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    /** Launches the package installer for [apkFile] shared through the app FileProvider. */
    fun openInstaller(context: Context, apkFile: File): Boolean = try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = ClipData.newRawUri("apk", uri)
        }
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: Exception) {
        false
    }

    /** Opens an http(s) URL in the browser; false when nothing can handle it. */
    fun openUrl(context: Context, url: String): Boolean = try {
        val uri = Uri.parse(url)
        if (uri.scheme == "http" || uri.scheme == "https") {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } else {
            false
        }
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: Exception) {
        false
    }
}
