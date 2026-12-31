package com.libertymp3.player.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.libertymp3.player.R
import com.libertymp3.player.data.UpdateError
import com.libertymp3.player.data.UpdateInstaller
import com.libertymp3.player.ui.UpdatePhase
import com.libertymp3.player.ui.UpdateUiState
import java.io.File
import java.util.Locale

/**
 * Global dialog for the in-app GitHub updater. Shows check / download / install states.
 * Installation itself is delegated to Android's package installer through [UpdateInstaller].
 */
@Composable
fun UpdateDialogHost(
    state: UpdateUiState,
    currentVersion: String,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetry: () -> Unit,
    onPermissionRequired: () -> Unit,
    onPermissionGranted: () -> Unit,
    onInstallerLaunchFailed: () -> Unit,
) {
    if (!state.dialogVisible) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val available = state.available
    val phase = state.phase
    val apkPath = state.apkPath

    // Returning from the "install unknown apps" settings screen: continue installation
    // automatically when the permission was granted.
    DisposableEffect(lifecycleOwner, phase, apkPath != null) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                phase == UpdatePhase.NEEDS_PERMISSION &&
                UpdateInstaller.canInstallFromUnknownSources(context)
            ) {
                onPermissionGranted()
                val path = apkPath
                if (path == null) {
                    onInstallerLaunchFailed()
                } else if (!UpdateInstaller.openInstaller(context, File(path))) {
                    onInstallerLaunchFailed()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun tryInstall() {
        val path = apkPath
        if (path == null) {
            onInstallerLaunchFailed()
            return
        }
        if (!UpdateInstaller.canInstallFromUnknownSources(context)) {
            onPermissionRequired()
            if (!UpdateInstaller.openInstallPermissionSettings(context)) {
                onInstallerLaunchFailed()
            }
            return
        }
        if (!UpdateInstaller.openInstaller(context, File(path))) {
            onInstallerLaunchFailed()
        }
    }

    fun openPermissionSettings() {
        if (!UpdateInstaller.openInstallPermissionSettings(context)) {
            onInstallerLaunchFailed()
        }
    }

    fun openReleasePage() {
        available?.releaseUrl?.let { UpdateInstaller.openUrl(context, it) }
    }

    val icon: ImageVector = when (phase) {
        UpdatePhase.UP_TO_DATE -> Icons.Rounded.CheckCircle
        UpdatePhase.ERROR, UpdatePhase.NEEDS_PERMISSION -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.SystemUpdate
    }
    val titleRes: Int = when (phase) {
        UpdatePhase.CHECKING -> R.string.update_checking_title
        UpdatePhase.UP_TO_DATE -> R.string.update_latest_title
        UpdatePhase.DOWNLOADING -> R.string.update_available_title
        UpdatePhase.AVAILABLE -> R.string.update_available_title
        UpdatePhase.READY -> R.string.update_ready_title
        UpdatePhase.NEEDS_PERMISSION -> R.string.update_permission_title
        UpdatePhase.ERROR -> R.string.update_error_title
        UpdatePhase.IDLE -> R.string.update_available_title
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = stringResource(titleRes),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                when (phase) {
                    UpdatePhase.CHECKING -> {
                        Text(
                            text = stringResource(R.string.update_checking_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    UpdatePhase.UP_TO_DATE -> {
                        Text(
                            text = stringResource(R.string.update_latest_text, currentVersion),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    UpdatePhase.AVAILABLE -> {
                        val version = available?.versionName ?: ""
                        Text(
                            text = stringResource(
                                R.string.update_available_text,
                                currentVersion,
                                version,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (available?.releaseUrl != null) {
                            TextButton(
                                onClick = { openReleasePage() },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.update_release_page))
                            }
                        }
                    }

                    UpdatePhase.DOWNLOADING -> {
                        val percent = (state.progressPercent ?: 0).coerceIn(0, 100)
                        Text(
                            text = stringResource(R.string.update_downloading, percent),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { percent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                        )
                        if (state.totalBytes > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.update_downloading_size,
                                    formatMegabytes(state.downloadedBytes),
                                    formatMegabytes(state.totalBytes),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    UpdatePhase.READY -> {
                        Text(
                            text = stringResource(
                                R.string.update_ready_text,
                                available?.versionName ?: "",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    UpdatePhase.NEEDS_PERMISSION -> {
                        Text(
                            text = stringResource(R.string.update_permission_text),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    UpdatePhase.ERROR -> {
                        Text(
                            text = stringResource(errorMessageRes(state.error)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.error == UpdateError.NO_APK && available?.releaseUrl != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = available.releaseUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    UpdatePhase.IDLE -> Unit
                }
            }
        },
        confirmButton = {
            when (phase) {
                UpdatePhase.AVAILABLE -> {
                    if (available?.apkUrl != null) {
                        Button(onClick = onDownload) {
                            Text(stringResource(R.string.update_download))
                        }
                    } else if (available?.releaseUrl != null) {
                        Button(onClick = { openReleasePage() }) {
                            Text(stringResource(R.string.update_release_page))
                        }
                    } else {
                        Button(onClick = onDismiss) {
                            Text(stringResource(R.string.update_close))
                        }
                    }
                }

                UpdatePhase.READY -> {
                    Button(onClick = { tryInstall() }) {
                        Text(stringResource(R.string.update_install))
                    }
                }

                UpdatePhase.NEEDS_PERMISSION -> {
                    Button(onClick = { openPermissionSettings() }) {
                        Text(stringResource(R.string.update_open_settings))
                    }
                }

                UpdatePhase.UP_TO_DATE -> {
                    Button(onClick = onDismiss) {
                        Text(stringResource(R.string.update_ok))
                    }
                }

                UpdatePhase.ERROR -> {
                    if (state.error == UpdateError.NO_APK) {
                        if (available?.releaseUrl != null) {
                            Button(onClick = { openReleasePage() }) {
                                Text(stringResource(R.string.update_release_page))
                            }
                        } else {
                            Button(onClick = onDismiss) {
                                Text(stringResource(R.string.update_close))
                            }
                        }
                    } else {
                        Button(onClick = onRetry) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }

                else -> Unit
            }
        },
        dismissButton = {
            when (phase) {
                UpdatePhase.AVAILABLE, UpdatePhase.READY, UpdatePhase.NEEDS_PERMISSION -> {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.update_later))
                    }
                }

                UpdatePhase.CHECKING -> {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.update_cancel))
                    }
                }

                UpdatePhase.DOWNLOADING -> {
                    TextButton(onClick = onCancelDownload) {
                        Text(stringResource(R.string.update_cancel))
                    }
                }

                UpdatePhase.ERROR -> {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.update_close))
                    }
                }

                else -> Unit
            }
        },
    )
}

private fun errorMessageRes(error: UpdateError?): Int = when (error) {
    UpdateError.CHECKSUM_MISMATCH, UpdateError.SIGNATURE_MISMATCH -> R.string.update_error_verify
    UpdateError.DOWNLOAD -> R.string.update_error_download
    UpdateError.NO_APK -> R.string.update_error_no_apk
    UpdateError.INSTALL -> R.string.update_error_install
    UpdateError.NETWORK, UpdateError.NO_RELEASE, UpdateError.UNKNOWN, null -> R.string.update_error_check
}

private fun formatMegabytes(bytes: Long): String =
    String.format(Locale.getDefault(), "%.1f", bytes / (1024.0 * 1024.0))
