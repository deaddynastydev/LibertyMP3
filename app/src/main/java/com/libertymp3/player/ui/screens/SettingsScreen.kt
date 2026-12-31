package com.libertymp3.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.libertymp3.player.BuildConfig
import com.libertymp3.player.R
import com.libertymp3.player.data.AppLanguage
import com.libertymp3.player.data.ThemeMode
import com.libertymp3.player.ui.UpdatePhase
import com.libertymp3.player.ui.UpdateUiState
import com.libertymp3.player.ui.theme.LocalHarmoniaStyle
import com.libertymp3.player.ui.theme.rememberHarmoniaStyle

@Composable
fun SettingsScreen(
    currentTheme: ThemeMode,
    currentLanguage: AppLanguage,
    onThemeSelected: (ThemeMode) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onShowDisclaimer: () -> Unit,
    updateState: UpdateUiState,
    onCheckUpdates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
        )
        Spacer(Modifier.height(18.dp))

        SectionHeader(
            title = stringResource(R.string.settings_appearance),
            subtitle = stringResource(R.string.settings_appearance_sub),
        )
        Spacer(Modifier.height(10.dp))
        ThemeMode.entries.chunked(2).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { mode ->
                    ThemeOptionCard(
                        mode = mode,
                        selected = mode == currentTheme,
                        onClick = { onThemeSelected(mode) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        SectionHeader(
            title = stringResource(R.string.settings_language),
            subtitle = stringResource(R.string.settings_language_sub),
        )
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
            tonalElevation = 0.dp,
        ) {
            Column(Modifier.padding(vertical = 4.dp)) {
                AppLanguage.entries.forEachIndexed { index, language ->
                    LanguageRow(
                        language = language,
                        selected = language == currentLanguage,
                        onClick = { onLanguageSelected(language) },
                    )
                    if (index < AppLanguage.entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = colors.outlineVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionHeader(
            title = stringResource(R.string.settings_updates_title),
            subtitle = stringResource(R.string.settings_updates_hint),
        )
        Spacer(Modifier.height(10.dp))
        UpdatesCard(
            currentVersion = BuildConfig.VERSION_NAME,
            updateState = updateState,
            onCheckUpdates = onCheckUpdates,
        )

        Spacer(Modifier.height(22.dp))
        SectionHeader(
            title = stringResource(R.string.settings_about),
            subtitle = null,
        )
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
            contentColor = colors.onSurface,
            border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
            tonalElevation = 0.dp,
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.about_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.about_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            runCatching { uriHandler.openUri("https://archive.org") }
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.about_open_source))
                    }
                    Spacer(Modifier.width(10.dp))
                    TextButton(
                        onClick = {
                            runCatching { uriHandler.openUri(BuildConfig.GITHUB_URL) }
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.about_github))
                    }
                }
                TextButton(
                    onClick = onShowDisclaimer,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_warning_button))
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun UpdatesCard(
    currentVersion: String,
    updateState: UpdateUiState,
    onCheckUpdates: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val style = LocalHarmoniaStyle.current
    val checking = updateState.phase == UpdatePhase.CHECKING && updateState.manual
    val available = updateState.available
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainer.copy(alpha = style.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, style.cardBorder ?: colors.outlineVariant),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.about_version, currentVersion),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (available != null) {
                        Text(
                            text = stringResource(
                                R.string.settings_update_available,
                                available.versionName,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else if (updateState.phase == UpdatePhase.UP_TO_DATE) {
                        Text(
                            text = stringResource(R.string.update_latest_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onCheckUpdates,
                enabled = !checking,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
            ) {
                if (checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = LocalContentColor.current,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (checking) {
                        stringResource(R.string.settings_checking_updates)
                    } else {
                        stringResource(R.string.settings_check_updates)
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String?,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ThemeOptionCard(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = rememberHarmoniaStyle(mode)
    val colors = MaterialTheme.colorScheme
    val currentStyle = LocalHarmoniaStyle.current
    val scheme = preview.scheme
    val previewShape = RoundedCornerShape(22.dp)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = previewShape,
        color = colors.surfaceContainer.copy(alpha = currentStyle.cardAlpha),
        contentColor = colors.onSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) colors.primary else (currentStyle.cardBorder ?: colors.outlineVariant),
        ),
        tonalElevation = 0.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .background(preview.background)
                    .padding(start = 12.dp, end = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Aa",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = preview.headingFont,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onBackground,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PreviewDot(scheme.primary)
                            PreviewDot(scheme.secondary)
                            PreviewDot(scheme.tertiary)
                            PreviewDot(scheme.surface, border = scheme.outlineVariant)
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 11.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(mode.labelRes()),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(mode.descriptionRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PreviewDot(color: Color, border: Color? = null) {
    Box(
        modifier = Modifier
            .size(11.dp)
            .clip(CircleShape)
            .background(color)
            .then(
                if (border != null) {
                    Modifier.border(1.dp, border, CircleShape)
                } else {
                    Modifier
                }
            )
    )
}

@Composable
private fun LanguageRow(
    language: AppLanguage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(language.labelRes()),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            if (language == AppLanguage.SYSTEM) {
                Text(
                    text = stringResource(R.string.language_system_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.DEVICE -> R.string.theme_device
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
    ThemeMode.CREAM -> R.string.theme_cream
    ThemeMode.AZURE -> R.string.theme_azure
    ThemeMode.SPACE -> R.string.theme_space
}

private fun ThemeMode.descriptionRes(): Int = when (this) {
    ThemeMode.DEVICE -> R.string.theme_device_desc
    ThemeMode.LIGHT -> R.string.theme_light_desc
    ThemeMode.DARK -> R.string.theme_dark_desc
    ThemeMode.CREAM -> R.string.theme_cream_desc
    ThemeMode.AZURE -> R.string.theme_azure_desc
    ThemeMode.SPACE -> R.string.theme_space_desc
}

private fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.language_system
    AppLanguage.ENGLISH -> R.string.language_english
    AppLanguage.RUSSIAN -> R.string.language_russian
    AppLanguage.PORTUGUESE -> R.string.language_portuguese
    AppLanguage.CHINESE -> R.string.language_chinese
}
