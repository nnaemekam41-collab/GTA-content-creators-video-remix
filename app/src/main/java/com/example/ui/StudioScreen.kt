package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.media.VoiceoverPersona
import com.example.model.CaptionRemovalMode
import com.example.model.SocialPlatform
import com.example.model.VideoAspectRatio
import com.example.model.VideoEditConfig
import com.example.model.WatermarkMode
import com.example.model.WatermarkPosition
import com.example.scheduler.SocialShareHelper
import com.example.ui.theme.ViceCyan
import com.example.ui.theme.ViceMagenta
import com.example.ui.theme.ViceMint

@Composable
fun StudioScreen(
  config: VideoEditConfig,
  isGeneratingDemo: Boolean,
  isRecordingVoiceover: Boolean,
  recordingDurationMs: Long,
  recordingAmplitude: Float,
  isSynthesizingVoiceover: Boolean,
  exportState: ExportProgressState,
  onUploadVideoUri: (android.net.Uri) -> Unit,
  onLoadDemoClip: () -> Unit,
  onUpdateConfig: ((VideoEditConfig) -> VideoEditConfig) -> Unit,
  onApplyAutoRemix: () -> Unit,
  onStartRecording: () -> Unit,
  onStopRecording: () -> Unit,
  onAttachAudioUri: (android.net.Uri) -> Unit,
  onSynthesizeVoiceover: (String, VoiceoverPersona) -> Unit,
  onClearVoiceover: () -> Unit,
  onExportVideo: () -> Unit,
  onSendToScheduler: () -> Unit,
  onSavePreset: (String, SocialPlatform) -> Unit,
  onNotifyMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  var activeToolTab by remember { mutableIntStateOf(0) }
  var voiceoverScript by remember(config.hookOverlayText) {
    mutableStateOf(
      if (config.hookOverlayText.isNotBlank()) {
        "${config.hookOverlayText}. Watch this clean route to stack easy GTA cash right now!"
      } else {
        "Here is the fastest solo GTA Online money breakdown without wasting time."
      }
    )
  }
  var selectedPersona by remember { mutableStateOf(VoiceoverPersona.HYPE_CREATOR) }
  var showPresetDialog by remember { mutableStateOf(false) }
  var presetNameInput by remember { mutableStateOf("My Shorts Remix") }
  var presetPlatform by remember { mutableStateOf(SocialPlatform.YOUTUBE_SHORTS) }

  val videoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onUploadVideoUri(uri)
    }

  val documentVideoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onUploadVideoUri(uri)
    }

  val audioPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onAttachAudioUri(uri)
    }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onStartRecording()
      } else {
        onNotifyMessage("Microphone permission is needed to record voiceover.")
      }
    }

  val launchVideoUpload = {
    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Remix Studio", style = MaterialTheme.typography.headlineMedium)
          Text(
            "Upload, remove captions/watermarks, remix voiceover & reframe",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = { documentVideoPicker.launch(arrayOf("video/*")) },
            modifier = Modifier.testTag("upload_from_files_button"),
          ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = "Upload from Files", tint = ViceCyan)
          }
          IconButton(
            onClick = { showPresetDialog = true },
            modifier = Modifier.testTag("save_preset_button"),
          ) {
            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save remix preset", tint = ViceMagenta)
          }
        }
      }
    }

    item {
      StudioPreviewStage(
        config = config,
        isGeneratingDemo = isGeneratingDemo,
        onUploadVideoClick = launchVideoUpload,
        onLoadDemoClick = onLoadDemoClip,
        onAutoRemixClick = onApplyAutoRemix,
      )
    }

    item {
      val toolTabs = listOf("Ratios", "Captions & WM", "Voiceover", "Trim")
      TabRow(
        selectedTabIndex = activeToolTab,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)),
      ) {
        toolTabs.forEachIndexed { idx, label ->
          Tab(
            selected = activeToolTab == idx,
            onClick = { activeToolTab = idx },
            text = {
              Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
              )
            },
          )
        }
      }
    }

    when (activeToolTab) {
      0 -> {
        item {
          SectionCard(title = "All Platform Video Ratios", icon = Icons.Rounded.AspectRatio) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(VideoAspectRatio.entries) { ratio ->
                val selected = config.aspectRatio == ratio
                Column(
                  modifier =
                    Modifier.width(138.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .background(
                        if (selected) ViceMagenta.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surface
                      )
                      .border(
                        1.5.dp,
                        if (selected) ViceMagenta else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(14.dp),
                      )
                      .clickable { onUpdateConfig { it.copy(aspectRatio = ratio) } }
                      .padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    ratio.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (selected) ViceMagenta else MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    ratio.resolutionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = ViceCyan,
                  )
                  Text(
                    ratio.platformsHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
            Spacer(Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1f)) {
                Text("Auto-Fill Crop Frame", style = MaterialTheme.typography.titleSmall)
                Text(
                  "Crop edges to fill full Shorts/Reels screen cleanly",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = config.fillCropFrame,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(fillCropFrame = checked) } },
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1f)) {
                Text("Show Social Safe-Zones", style = MaterialTheme.typography.titleSmall)
                Text(
                  "Overlay TikTok / Reels UI button margins on preview",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = config.showSafeZones,
                onCheckedChange = { checked -> onUpdateConfig { it.copy(showSafeZones = checked) } },
              )
            }
          }
        }
      }

      1 -> {
        item {
          SectionCard(title = "Captions Removed", icon = Icons.Rounded.SubtitlesOff) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              CaptionRemovalMode.entries.forEach { mode ->
                val selected = config.captionMode == mode
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .background(
                        if (selected) ViceCyan.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surface
                      )
                      .border(
                        1.dp,
                        if (selected) ViceCyan else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(12.dp),
                      )
                      .clickable { onUpdateConfig { it.copy(captionMode = mode) } }
                      .padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(Modifier.weight(1f)) {
                    Text(mode.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                      mode.subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (selected) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ViceCyan)
                  }
                }
              }
              if (
                config.captionMode == CaptionRemovalMode.REMOVE_BLUR_MASK ||
                  config.captionMode == CaptionRemovalMode.CUSTOM_HOOK
              ) {
                Text(
                  "Mask Vertical Position (${(config.captionMaskYPercent * 100).toInt()}%)",
                  style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                  value = config.captionMaskYPercent,
                  onValueChange = { y -> onUpdateConfig { it.copy(captionMaskYPercent = y) } },
                  valueRange = 0.1f..0.92f,
                )
                Text(
                  "Mask Band Height (${(config.captionMaskHeightPercent * 100).toInt()}%)",
                  style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                  value = config.captionMaskHeightPercent,
                  onValueChange = { h -> onUpdateConfig { it.copy(captionMaskHeightPercent = h) } },
                  valueRange = 0.08f..0.32f,
                )
              }
              if (config.captionMode == CaptionRemovalMode.CUSTOM_HOOK) {
                OutlinedTextField(
                  value = config.hookOverlayText,
                  onValueChange = { txt -> onUpdateConfig { it.copy(hookOverlayText = txt.take(48)) } },
                  label = { Text("Top Hook Text") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
        }
        item {
          SectionCard(title = "Watermark Tool", icon = Icons.Rounded.BrandingWatermark) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(WatermarkMode.entries) { mode ->
                FilterChip(
                  selected = config.watermarkMode == mode,
                  onClick = { onUpdateConfig { it.copy(watermarkMode = mode) } },
                  label = { Text(mode.label) },
                )
              }
            }
            if (config.watermarkMode == WatermarkMode.CUSTOM_HANDLE) {
              OutlinedTextField(
                value = config.watermarkHandle,
                onValueChange = { h -> onUpdateConfig { it.copy(watermarkHandle = h.take(40)) } },
                label = { Text("Your Creator @Handle") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            if (config.watermarkMode != WatermarkMode.REMOVED) {
              Text("Watermark Position", style = MaterialTheme.typography.labelMedium)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WatermarkPosition.entries) { pos ->
                  FilterChip(
                    selected = config.watermarkPosition == pos,
                    onClick = { onUpdateConfig { it.copy(watermarkPosition = pos) } },
                    label = { Text(pos.label) },
                  )
                }
              }
              Text(
                "Watermark Opacity (${(config.watermarkOpacity * 100).toInt()}%)",
                style = MaterialTheme.typography.labelMedium,
              )
              Slider(
                value = config.watermarkOpacity,
                onValueChange = { op -> onUpdateConfig { it.copy(watermarkOpacity = op) } },
                valueRange = 0.25f..1f,
              )
            }
          }
        }
      }

      2 -> {
        item {
          SectionCard(title = "Voiceover Remix Studio", icon = Icons.Rounded.GraphicEq) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(MaterialTheme.colorScheme.surface)
                  .padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1f)) {
                Text("Active Voiceover Track", style = MaterialTheme.typography.labelMedium, color = ViceCyan)
                Text(config.voiceoverLabel, style = MaterialTheme.typography.titleSmall)
              }
              if (!config.voiceoverUri.isNullOrBlank()) {
                IconButton(onClick = onClearVoiceover) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear voiceover")
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = {
                  if (isRecordingVoiceover) {
                    onStopRecording()
                  } else {
                    val granted =
                      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) {
                      onStartRecording()
                    } else {
                      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                  }
                },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = if (isRecordingVoiceover) MaterialTheme.colorScheme.error else ViceMagenta
                  ),
                modifier = Modifier.weight(1f).height(48.dp).testTag("record_voiceover_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  if (isRecordingVoiceover) Icons.Rounded.Stop else Icons.Rounded.Mic,
                  contentDescription = null,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  if (isRecordingVoiceover) "Stop (${recordingDurationMs / 1000}s)" else "Record Mic"
                )
              }

              OutlinedButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Upload Audio")
              }
            }

            if (isRecordingVoiceover) {
              LinearProgressIndicator(
                progress = { recordingAmplitude.coerceIn(0.05f, 1f) },
                color = ViceMagenta,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
              )
            }

            // On-device multi-voice TTS narrator generator for instant different voiceover
            Text(
              "OR GENERATE DIFFERENT VOICEOVER STYLE",
              style = MaterialTheme.typography.labelMedium,
              color = ViceCyan,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(VoiceoverPersona.entries) { persona ->
                FilterChip(
                  selected = selectedPersona == persona,
                  onClick = { selectedPersona = persona },
                  label = { Text(persona.label) },
                )
              }
            }
            OutlinedTextField(
              value = voiceoverScript,
              onValueChange = { voiceoverScript = it.take(320) },
              label = { Text("Voiceover Script") },
              minLines = 2,
              maxLines = 3,
              modifier = Modifier.fillMaxWidth(),
            )
            Button(
              onClick = { onSynthesizeVoiceover(voiceoverScript, selectedPersona) },
              enabled = !isSynthesizingVoiceover,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_voiceover_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text(
                if (isSynthesizingVoiceover) "Synthesizing Voiceover..." else "Generate ${selectedPersona.label} Voiceover"
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Mute Original Video Audio", style = MaterialTheme.typography.titleSmall)
              Switch(
                checked = config.muteOriginalAudio,
                onCheckedChange = { m -> onUpdateConfig { it.copy(muteOriginalAudio = m) } },
              )
            }

            if (!config.muteOriginalAudio) {
              Text(
                "Original Game Audio (${config.originalAudioPercent}%)",
                style = MaterialTheme.typography.labelMedium,
              )
              Slider(
                value = config.originalAudioPercent.toFloat(),
                onValueChange = { v -> onUpdateConfig { it.copy(originalAudioPercent = v.toInt()) } },
                valueRange = 0f..100f,
              )
            }

            Text(
              "Voiceover Volume (${config.voiceoverMixPercent}%)",
              style = MaterialTheme.typography.labelMedium,
            )
            Slider(
              value = config.voiceoverMixPercent.toFloat(),
              onValueChange = { v -> onUpdateConfig { it.copy(voiceoverMixPercent = v.toInt()) } },
              valueRange = 10f..100f,
            )
          }
        }
      }

      else -> {
        item {
          SectionCard(title = "Trim & Pacing", icon = Icons.Rounded.ContentCut) {
            val maxDur = config.durationMs.coerceAtLeast(1500L).toFloat()
            val startVal = config.trimStartMs.toFloat().coerceIn(0f, maxDur - 500f)
            val endVal = config.trimEndMs.toFloat().coerceIn(startVal + 500f, maxDur)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                "Start: ${formatSec(startVal.toLong())}",
                style = MaterialTheme.typography.labelMedium,
                color = ViceCyan,
              )
              Text(
                "End: ${formatSec(endVal.toLong())}",
                style = MaterialTheme.typography.labelMedium,
                color = ViceMagenta,
              )
            }

            RangeSlider(
              value = startVal..endVal,
              onValueChange = { range ->
                val s = range.start.toLong()
                val e = range.endInclusive.toLong().coerceAtLeast(s + 500L)
                onUpdateConfig { it.copy(trimStartMs = s, trimEndMs = e) }
              },
              valueRange = 0f..maxDur,
            )

            Text("Playback Speed (${config.playbackSpeed}x)", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
                FilterChip(
                  selected = kotlin.math.abs(config.playbackSpeed - speed) < 0.05f,
                  onClick = { onUpdateConfig { it.copy(playbackSpeed = speed) } },
                  label = { Text("${speed}x") },
                )
              }
            }
          }
        }
      }
    }

    // Export Action Card
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = RoundedCornerShape(20.dp),
        modifier =
          Modifier.fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Export & Multi-Platform Push", style = MaterialTheme.typography.titleMedium)
            Text(
              config.aspectRatio.label,
              style = MaterialTheme.typography.labelMedium,
              color = ViceCyan,
            )
          }

          if (exportState.isExporting) {
            LinearProgressIndicator(
              progress = { (exportState.progressPercent / 100f).coerceIn(0f, 1f) },
              color = ViceMagenta,
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            )
            Text(
              "Rendering MP4 remix... ${exportState.progressPercent}%",
              style = MaterialTheme.typography.labelMedium,
              color = ViceCyan,
            )
          }

          exportState.errorMessage?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          }

          if (exportState.exportedFilePath != null) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(ViceMint.copy(alpha = 0.14f))
                  .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ViceMint)
              Text(
                if (exportState.gallerySaved) "Saved to Movies/ViceStudio & ready to post!"
                else "MP4 rendered & ready to post!",
                style = MaterialTheme.typography.bodySmall,
                color = ViceMint,
              )
            }
          }

          Button(
            onClick = onExportVideo,
            enabled = !exportState.isExporting && !config.sourceUri.isNullOrBlank(),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_mp4_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.MovieCreation, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (exportState.isExporting) "Rendering Remix..." else "Render & Export MP4")
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = {
                val path = exportState.exportedFilePath ?: config.sourceUri
                SocialShareHelper.shareVideoToPlatform(
                  context = context,
                  videoUriOrPath = path,
                  title = config.hookOverlayText,
                  caption = "Remixed in Vice Studio",
                  hashtags = "#GTA #GTAShorts #Reels",
                  targetPlatform = null,
                )
              },
              enabled = !config.sourceUri.isNullOrBlank(),
              modifier = Modifier.weight(1f).height(48.dp),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Share")
            }
            Button(
              onClick = onSendToScheduler,
              enabled = !config.sourceUri.isNullOrBlank(),
              colors = ButtonDefaults.buttonColors(containerColor = ViceCyan, contentColor = Color(0xFF0A0C12)),
              modifier = Modifier.weight(1.2f).height(48.dp).testTag("send_to_scheduler_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Rounded.ScheduleSend, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Schedule / Post")
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }

  if (showPresetDialog) {
    AlertDialog(
      onDismissRequest = { showPresetDialog = false },
      title = { Text("Save Remix Preset") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = presetNameInput,
            onValueChange = { presetNameInput = it.take(80) },
            label = { Text("Preset Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Text("Target Platform", style = MaterialTheme.typography.labelMedium)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SocialPlatform.entries) { plat ->
              FilterChip(
                selected = presetPlatform == plat,
                onClick = { presetPlatform = plat },
                label = { Text(plat.shortTag) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onSavePreset(presetNameInput, presetPlatform)
            showPresetDialog = false
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showPresetDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SectionCard(
  title: String,
  icon: ImageVector,
  content: @Composable () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(icon, contentDescription = null, tint = ViceCyan, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
      }
      content()
    }
  }
}

private fun formatSec(ms: Long): String {
  val totalTenths = (ms / 100L).coerceAtLeast(0L)
  val secs = totalTenths / 10
  val tenths = totalTenths % 10
  return String.format("%02d.%ds", secs, tenths)
}
