package com.mpx.player.ui.screens.player.components.playbacksheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpx.player.R
import com.mpx.player.domain.settings.AppSettings
import com.mpx.player.domain.settings.VideoPreset
import com.mpx.player.domain.settings.VideoPresets
import com.mpx.player.ui.theme.MpxTheme

/**
 * Video-enhancement presets: the ready-made set, the user's own saved presets,
 * and the actions to apply, save, overwrite and delete them.
 *
 * A preset is nothing but a named copy of the enhancement values, so applying
 * one is an ordinary settings update and saving one writes a single settings
 * string — which the existing settings export/import already carries.
 */
@Composable
internal fun VideoPresetsSection(
    currentSettings: AppSettings,
    onSettingsChanged: (AppSettings) -> Unit,
) {
    val customPresets = remember(currentSettings.videoPresets) {
        VideoPresets.parse(currentSettings.videoPresets)
    }
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetToDelete by remember { mutableStateOf<VideoPreset?>(null) }

    Text(
        text = stringResource(R.string.video_presets_title),
        style = MaterialTheme.typography.labelMedium,
        color = MpxTheme.colors.textSecondary,
    )
    Spacer(Modifier.height(8.dp))

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(horizontal = 1.dp),
    ) {
        items(VideoPresets.builtIn, key = { "builtin_${it.name}" }) { preset ->
            PresetChip(
                preset = preset,
                selected = VideoPresets.matches(currentSettings, preset),
                onClick = { onSettingsChanged(VideoPresets.applyTo(currentSettings, preset)) },
            )
        }
        items(customPresets, key = { "custom_${it.name}" }) { preset ->
            PresetChip(
                preset = preset,
                selected = VideoPresets.matches(currentSettings, preset),
                onClick = { onSettingsChanged(VideoPresets.applyTo(currentSettings, preset)) },
                onDelete = { presetToDelete = preset },
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        onClick = { showSaveDialog = true },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.video_presets_save),
            color = MpxTheme.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.video_presets_save)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(40) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.video_presets_name_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = presetName.isNotBlank(),
                    onClick = {
                        val preset = VideoPresets.fromSettings(currentSettings, presetName)
                        if (preset.name.isNotBlank()) {
                            val merged = VideoPresets.upsert(customPresets, preset)
                            onSettingsChanged(
                                currentSettings.copy(
                                    videoPresets = VideoPresets.serialize(merged),
                                ),
                            )
                        }
                        showSaveDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    presetToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { presetToDelete = null },
            title = { Text(stringResource(R.string.video_presets_delete)) },
            text = { Text(stringResource(R.string.video_presets_delete_confirm, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val remaining = VideoPresets.remove(customPresets, target.name)
                        onSettingsChanged(
                            currentSettings.copy(
                                videoPresets = VideoPresets.serialize(remaining),
                            ),
                        )
                        presetToDelete = null
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { presetToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PresetChip(
    preset: VideoPreset,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val background = if (selected) MpxTheme.colors.primary else MpxTheme.colors.surfaceElevated
    val content = if (selected) MpxTheme.colors.onPrimary else MpxTheme.colors.textPrimary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(
                start = 12.dp,
                end = if (onDelete == null) 12.dp else 6.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = preset.name,
            color = content,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
        if (onDelete != null) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.video_presets_delete),
                tint = content,
                modifier = Modifier
                    .size(16.dp)
                    .clickable(onClick = onDelete),
            )
        }
    }
}
