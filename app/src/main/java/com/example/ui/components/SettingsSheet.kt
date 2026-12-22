package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HomeTofyPreferences
import com.example.model.HomeTofySection
import com.example.model.ThemeMode
import com.example.model.WebThemePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    preferences: HomeTofyPreferences,
    syncedPalette: WebThemePalette?,
    hasNotificationPermission: Boolean,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onStartSectionChange: (HomeTofySection) -> Unit,
    onSyncWebColorsChange: (Boolean) -> Unit,
    onAutoHideHeaderChange: (Boolean) -> Unit,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    onNotificationSoundChange: (Boolean) -> Unit,
    onNotificationVibrationChange: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onTestNotification: () -> Unit,
    onOpenInviteQr: () -> Unit,
    onKeepScreenAwakeChange: (Boolean) -> Unit,
    onDesktopModeChange: (Boolean) -> Unit,
    onCompactHeaderChange: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onRequestResetSession: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(id = R.string.cd_close),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
            ) {
                val inviteDesc = if (preferences.inviteUsername.isNotBlank()) {
                    HomeTofySection.formatDisplayPath(
                        HomeTofySection.buildInviteUrl(preferences.inviteUsername),
                    )
                } else {
                    stringResource(id = R.string.settings_invite_desc)
                }
                SettingsActionRow(
                    icon = Icons.Rounded.QrCode2,
                    title = stringResource(id = R.string.settings_invite_title),
                    description = inviteDesc,
                    tint = accent,
                    onClick = onOpenInviteQr,
                    testTag = "settings_invite_qr_row",
                )
            }

            SectionHeader(stringResource(id = R.string.settings_theme_sync_section))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(id = R.string.settings_sync_colors_title),
                        description = stringResource(id = R.string.settings_sync_colors_desc),
                        checked = preferences.syncWebColors,
                        accent = accent,
                        onCheckedChange = onSyncWebColorsChange,
                        testTag = "switch_sync_web_colors",
                    )
                    if (syncedPalette != null && preferences.syncWebColors) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(id = R.string.settings_color_detected_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PaletteSwatch(Color(syncedPalette.backgroundArgb))
                                PaletteSwatch(Color(syncedPalette.surfaceArgb))
                                PaletteSwatch(Color(syncedPalette.accentArgb))
                                Text(
                                    text = String.format(
                                        "#%06X",
                                        0xFFFFFF and Color(syncedPalette.accentArgb).toArgb(),
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.VerticalAlignTop,
                        title = stringResource(id = R.string.settings_auto_hide_title),
                        description = stringResource(id = R.string.settings_auto_hide_desc),
                        checked = preferences.autoHideHeader,
                        accent = accent,
                        onCheckedChange = onAutoHideHeaderChange,
                        testTag = "switch_auto_hide_header",
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(stringResource(id = R.string.settings_notifications_section))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    if (!hasNotificationPermission) {
                        SettingsActionRow(
                            icon = Icons.Rounded.NotificationsOff,
                            title = stringResource(id = R.string.settings_notifications_permission_title),
                            description = stringResource(id = R.string.settings_notifications_permission_desc),
                            tint = accent,
                            onClick = onRequestNotificationPermission,
                            testTag = "action_request_notification_permission",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    SettingsSwitchRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = stringResource(id = R.string.settings_notifications_enabled_title),
                        description = stringResource(id = R.string.settings_notifications_enabled_desc),
                        checked = preferences.notificationsEnabled,
                        accent = accent,
                        onCheckedChange = onNotificationsEnabledChange,
                        testTag = "switch_notifications_enabled",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.VolumeUp,
                        title = stringResource(id = R.string.settings_notifications_sound_title),
                        description = stringResource(id = R.string.settings_notifications_sound_desc),
                        checked = preferences.notificationSoundEnabled,
                        accent = accent,
                        onCheckedChange = onNotificationSoundChange,
                        testTag = "switch_notifications_sound",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Vibration,
                        title = stringResource(id = R.string.settings_notifications_vibrate_title),
                        description = stringResource(id = R.string.settings_notifications_vibrate_desc),
                        checked = preferences.notificationVibrationEnabled,
                        accent = accent,
                        onCheckedChange = onNotificationVibrationChange,
                        testTag = "switch_notifications_vibrate",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = stringResource(id = R.string.settings_notifications_test_title),
                        description = stringResource(id = R.string.settings_notifications_test_desc),
                        tint = accent,
                        onClick = onTestNotification,
                        testTag = "action_test_notification",
                    )
                }
            }
            Text(
                text = stringResource(id = R.string.settings_notifications_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
            )

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(stringResource(id = R.string.settings_appearance))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val modes = listOf(
                    ThemeMode.DARK to R.string.settings_theme_dark,
                    ThemeMode.LIGHT to R.string.settings_theme_light,
                    ThemeMode.SYSTEM to R.string.settings_theme_system,
                )
                modes.forEach { (mode, labelRes) ->
                    val selected = preferences.themeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onThemeModeChange(mode) },
                        label = {
                            Text(
                                text = stringResource(id = labelRes),
                                maxLines = 1,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.2f),
                            selectedLabelColor = accent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_chip_${mode.id}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(stringResource(id = R.string.settings_start_section))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HomeTofySection.entries.forEach { section ->
                    val selected = preferences.startSection == section
                    FilterChip(
                        selected = selected,
                        onClick = { onStartSectionChange(section) },
                        label = {
                            Text(
                                text = stringResource(id = section.labelRes),
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.2f),
                            selectedLabelColor = accent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_section_chip_${section.id}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(stringResource(id = R.string.settings_playback_section))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Lightbulb,
                        title = stringResource(id = R.string.settings_keep_awake_title),
                        description = stringResource(id = R.string.settings_keep_awake_desc),
                        checked = preferences.keepScreenAwake,
                        accent = accent,
                        onCheckedChange = onKeepScreenAwakeChange,
                        testTag = "switch_keep_awake",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.DesktopWindows,
                        title = stringResource(id = R.string.settings_desktop_title),
                        description = stringResource(id = R.string.settings_desktop_desc),
                        checked = preferences.desktopMode,
                        accent = accent,
                        onCheckedChange = onDesktopModeChange,
                        testTag = "switch_desktop_mode",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitchRow(
                        icon = Icons.Rounded.ViewAgenda,
                        title = stringResource(id = R.string.settings_compact_bar_title),
                        description = stringResource(id = R.string.settings_compact_bar_desc),
                        checked = preferences.compactHeader,
                        accent = accent,
                        onCheckedChange = onCompactHeaderChange,
                        testTag = "switch_compact_header",
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SectionHeader(stringResource(id = R.string.settings_storage_section))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    SettingsActionRow(
                        icon = Icons.Rounded.CleaningServices,
                        title = stringResource(id = R.string.settings_clear_cache_title),
                        description = stringResource(id = R.string.settings_clear_cache_desc),
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = onClearCache,
                        testTag = "action_clear_cache",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(
                        icon = Icons.Rounded.Logout,
                        title = stringResource(id = R.string.settings_sign_out_title),
                        description = stringResource(id = R.string.settings_sign_out_desc),
                        tint = MaterialTheme.colorScheme.error,
                        onClick = onRequestResetSession,
                        testTag = "action_reset_session",
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(id = R.string.settings_footer_info),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PaletteSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

@Composable
fun ResetCookiesConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(id = R.string.dialog_reset_title)) },
        text = { Text(stringResource(id = R.string.dialog_reset_message)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_reset_cookies_button"),
            ) {
                Text(
                    text = stringResource(id = R.string.dialog_confirm_reset),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_reset_cookies_button"),
            ) {
                Text(stringResource(id = R.string.dialog_cancel))
            }
        },
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = accent,
            ),
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
