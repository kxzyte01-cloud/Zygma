package com.projectmediapro.app.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projectmediapro.app.R
import com.projectmediapro.core.model.AutoEditEngine
import com.projectmediapro.core.model.AutoEditOptions
import com.projectmediapro.core.model.AutoEditPreviewSummary
import com.projectmediapro.core.model.AutoEditVibe
import com.projectmediapro.core.model.Project
import com.projectmediapro.core.model.TimelineSanitizer
import com.projectmediapro.core.model.textClips
import com.projectmediapro.core.model.videoClips
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoEditSheet(
    project: Project,
    onApply: (AutoEditOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    var options by remember(project.id) { mutableStateOf(AutoEditOptions()) }
    val initialPreview = remember(project.id) {
        val vidClips = project.videoClips()
        val dur = TimelineSanitizer.latestClipEndMs(project.tracks)
        AutoEditPreviewSummary(
            clipCountBefore = vidClips.size,
            clipCountAfter = vidClips.size,
            durationBeforeMs = dur,
            durationAfterMs = dur,
            transitionsApplied = 0,
            beatMarkersUsed = 0,
            styledTextClips = 0,
            willChange = false,
        )
    }
    val preview by produceState(
        initialValue = initialPreview,
        key1 = project,
        key2 = options,
    ) {
        value = withContext(Dispatchers.Default) {
            AutoEditEngine.preview(project, options)
        }
    }
    val hasBeats = project.beatMarkers.isNotEmpty()
    val hasText = project.textClips().isNotEmpty()

    Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.editor_auto_edit_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.editor_auto_edit_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Vibe preset selector row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (vibe in AutoEditVibe.entries) {
                    FilterChip(
                        selected = options.vibe == vibe,
                        onClick = {
                            options = options.copy(
                                vibe = vibe,
                                trimLongClips = vibe.trimLongClipsByDefault,
                            )
                        },
                        label = {
                            Text(
                                text = vibe.displayName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        colors = studioSheetChipColors(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            // Selected vibe summary + live deterministic preview metrics
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = options.vibe.subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    val summaryLine = if (preview.clipCountBefore == 0) {
                        stringResource(R.string.editor_auto_edit_empty_hint)
                    } else {
                        buildString {
                            append("${preview.clipCountBefore} → ${preview.clipCountAfter} clips")
                            append(" · ")
                            append("${formatShortSec(preview.durationBeforeMs)} → ${formatShortSec(preview.durationAfterMs)}")
                            if (preview.transitionsApplied > 0) {
                                append(" · ${preview.transitionsApplied} transitions")
                            }
                            if (preview.beatMarkersUsed > 0) {
                                append(" · ${preview.beatMarkersUsed} beats")
                            }
                            if (preview.styledTextClips > 0) {
                                append(" · ${preview.styledTextClips} text FX")
                            }
                        }
                    }
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            AutoEditToggleRow(
                label = stringResource(R.string.editor_auto_edit_sync_beats),
                detail = if (hasBeats) {
                    "${project.beatMarkers.size} beat markers detected"
                } else {
                    stringResource(R.string.editor_auto_edit_no_beats_hint)
                },
                checked = options.syncToBeats && hasBeats,
                enabled = hasBeats,
                onCheckedChange = { options = options.copy(syncToBeats = it) },
            )
            if (options.vibe.targetClipMs > 0L) {
                AutoEditToggleRow(
                    label = stringResource(R.string.editor_auto_edit_smart_pacing),
                    detail = "Trim long clips to ~${formatShortSec(options.vibe.targetClipMs)}",
                    checked = options.trimLongClips,
                    enabled = true,
                    onCheckedChange = { options = options.copy(trimLongClips = it) },
                )
            }
            AutoEditToggleRow(
                label = stringResource(R.string.editor_auto_edit_transitions),
                detail = "Alternating ${options.vibe.displayName.lowercase(Locale.US)} seams",
                checked = options.applyTransitions,
                enabled = true,
                onCheckedChange = { options = options.copy(applyTransitions = it) },
            )
            AutoEditToggleRow(
                label = stringResource(R.string.editor_auto_edit_color_look),
                detail = "Apply ${options.vibe.filter.name.lowercase(Locale.US).replace('_', ' ')} grade",
                checked = options.applyColorLook,
                enabled = true,
                onCheckedChange = { options = options.copy(applyColorLook = it) },
            )
            AutoEditToggleRow(
                label = stringResource(R.string.editor_auto_edit_audio_polish),
                detail = "Smooth intro/outro audio fades",
                checked = options.applyAudioPolish,
                enabled = true,
                onCheckedChange = { options = options.copy(applyAudioPolish = it) },
            )
            if (hasText) {
                AutoEditToggleRow(
                    label = stringResource(R.string.editor_auto_edit_caption_motion),
                    detail = "Animate unstyled text clips",
                    checked = options.autoStyleCaptions,
                    enabled = true,
                    onCheckedChange = { options = options.copy(autoStyleCaptions = it) },
                )
            }

            Spacer(modifier = Modifier.padding(top = 2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.editor_auto_edit_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { onApply(options) },
                    enabled = preview.clipCountBefore > 0 && preview.willChange,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.editor_auto_edit_apply), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AutoEditToggleRow(
    label: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

private fun formatShortSec(ms: Long): String {
    val sec = (ms.coerceAtLeast(0L) / 1000.0)
    return String.format(Locale.US, "%.1fs", sec)
}
