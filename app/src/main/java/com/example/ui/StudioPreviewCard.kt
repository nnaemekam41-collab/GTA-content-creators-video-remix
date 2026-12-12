package com.example.ui

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.model.CaptionRemovalMode
import com.example.model.VideoEditConfig
import com.example.model.WatermarkMode
import com.example.model.WatermarkPosition
import com.example.ui.theme.ViceCyan
import com.example.ui.theme.ViceMagenta

@OptIn(UnstableApi::class)
@Composable
fun StudioPreviewStage(
  config: VideoEditConfig,
  isGeneratingDemo: Boolean,
  onUploadVideoClick: () -> Unit,
  onLoadDemoClick: () -> Unit,
  onAutoRemixClick: () -> Unit,
) {
  val context = LocalContext.current
  var isPlaying by remember { mutableStateOf(false) }

  val exoPlayer =
    remember(context) {
      ExoPlayer.Builder(context).build().apply {
        repeatMode = Player.REPEAT_MODE_ALL
      }
    }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
          isPlaying = playing
        }
      }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  LaunchedEffect(config.sourceUri, config.trimStartMs, config.trimEndMs, config.playbackSpeed, config.muteOriginalAudio) {
    val uriStr = config.sourceUri
    if (uriStr.isNullOrBlank()) {
      exoPlayer.stop()
      exoPlayer.clearMediaItems()
    } else {
      val item =
        MediaItem.Builder()
          .setUri(Uri.parse(uriStr))
          .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
              .setStartPositionMs(config.trimStartMs.coerceAtLeast(0L))
              .setEndPositionMs(config.trimEndMs.coerceAtLeast(config.trimStartMs + 500L))
              .build()
          )
          .build()
      exoPlayer.setMediaItem(item)
      exoPlayer.setPlaybackSpeed(config.playbackSpeed)
      exoPlayer.volume = if (config.muteOriginalAudio) 0f else (config.originalAudioPercent / 100f)
      exoPlayer.prepare()
      exoPlayer.playWhenReady = true
    }
  }

  LaunchedEffect(config.muteOriginalAudio, config.originalAudioPercent, config.playbackSpeed) {
    exoPlayer.volume = if (config.muteOriginalAudio) 0f else (config.originalAudioPercent / 100f)
    exoPlayer.setPlaybackSpeed(config.playbackSpeed)
  }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
        .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = config.sourceTitle,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
        )
        Text(
          text = "${config.aspectRatio.label} · ${config.aspectRatio.resolutionLabel} · ${config.aspectRatio.platformsHint}",
          style = MaterialTheme.typography.labelMedium,
          color = ViceCyan,
        )
      }
      if (!config.sourceUri.isNullOrBlank()) {
        OutlinedButton(
          onClick = onAutoRemixClick,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(40.dp).testTag("auto_remix_button"),
        ) {
          Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Auto-Remix", style = MaterialTheme.typography.labelLarge)
        }
      }
    }

    // Preview Frame Container
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxWidth()
          .height(290.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(Color(0xFF07080D)),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_remix_stage),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = 0.25f,
        modifier = Modifier.fillMaxSize(),
      )

      if (config.sourceUri.isNullOrBlank()) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(20.dp),
        ) {
          Icon(
            Icons.Rounded.Videocam,
            contentDescription = null,
            tint = ViceCyan,
            modifier = Modifier.size(42.dp),
          )
          Text(
            "Upload a GTA gameplay or Shorts clip to remix",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
          )
          Text(
            "Strip burned-in captions or watermarks, swap voiceover, and export in 9:16, 4:5, 1:1, or 16:9.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = onUploadVideoClick,
              modifier = Modifier.height(48.dp).testTag("upload_video_empty_button"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Rounded.UploadFile, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Upload Video")
            }
            OutlinedButton(
              onClick = onLoadDemoClick,
              enabled = !isGeneratingDemo,
              modifier = Modifier.height(48.dp).testTag("demo_clip_button"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Text(if (isGeneratingDemo) "Creating..." else "Demo GTA Clip")
            }
          }
        }
      } else {
        // Aspect-ratio constrained video canvas
        val frameModifier =
          if (config.aspectRatio.floatRatio < 1f) {
            Modifier.fillMaxHeight().aspectRatio(config.aspectRatio.floatRatio)
          } else {
            Modifier.fillMaxWidth(0.94f).aspectRatio(config.aspectRatio.floatRatio)
          }

        Box(
          modifier =
            frameModifier
              .clip(RoundedCornerShape(12.dp))
              .background(Color.Black)
              .border(1.5.dp, ViceCyan.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
        ) {
          AndroidView(
            factory = { ctx ->
              PlayerView(ctx).apply {
                player = exoPlayer
                useController = false
                resizeMode =
                  if (config.fillCropFrame) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                  } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                  }
                layoutParams =
                  FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                  )
              }
            },
            update = { view ->
              view.resizeMode =
                if (config.fillCropFrame) {
                  AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                  AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize(),
          )

          // Live preview of Clean Crop border indicator
          if (config.captionMode == CaptionRemovalMode.REMOVE_CROP) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .fillMaxHeight(0.14f)
                  .align(Alignment.BottomCenter)
                  .background(Color(0xBB0A0C12)),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                "CAPTION ZONE CROPPED ON EXPORT",
                style = MaterialTheme.typography.labelSmall,
                color = ViceCyan,
              )
            }
          }

          // Live preview of Mask Cover bar
          if (
            config.captionMode == CaptionRemovalMode.REMOVE_BLUR_MASK ||
              config.captionMode == CaptionRemovalMode.CUSTOM_HOOK
          ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
              val maskHeight = maxHeight * config.captionMaskHeightPercent.coerceIn(0.08f, 0.35f)
              val topOffset = (maxHeight - maskHeight) * config.captionMaskYPercent.coerceIn(0.05f, 0.95f)
              Box(
                modifier =
                  Modifier.padding(top = topOffset)
                    .fillMaxWidth()
                    .height(maskHeight)
                    .background(Color(0xE80C0E18))
                    .border(0.8.dp, ViceMagenta.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  "CAPTIONS MASKED",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.7f),
                )
              }
            }
          }

          // Live Hook Banner preview
          if (config.captionMode == CaptionRemovalMode.CUSTOM_HOOK && config.hookOverlayText.isNotBlank()) {
            Surface(
              color = ViceMagenta.copy(alpha = 0.92f),
              shape = RoundedCornerShape(8.dp),
              modifier =
                Modifier.align(Alignment.TopCenter)
                  .padding(top = 14.dp, start = 10.dp, end = 10.dp),
            ) {
              Text(
                text = config.hookOverlayText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          // Live Custom Watermark preview
          if (config.watermarkMode != WatermarkMode.REMOVED) {
            val alignment =
              when (config.watermarkPosition) {
                WatermarkPosition.TOP_LEFT -> Alignment.TopStart
                WatermarkPosition.TOP_RIGHT -> Alignment.TopEnd
                WatermarkPosition.BOTTOM_LEFT -> Alignment.BottomStart
                WatermarkPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
                WatermarkPosition.CENTER -> Alignment.Center
              }
            val label =
              if (config.watermarkMode == WatermarkMode.CORNER_BADGE) "VICE STUDIO"
              else config.watermarkHandle.ifBlank { "@ViceCreator" }
            Surface(
              color = Color(0xB30B0D14),
              shape = RoundedCornerShape(50),
              modifier =
                Modifier.align(alignment)
                  .padding(10.dp)
                  .border(1.dp, ViceCyan.copy(alpha = 0.8f), RoundedCornerShape(50)),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = config.watermarkOpacity),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          // Safe-zone UI guides
          if (config.showSafeZones) {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .padding(start = 8.dp, end = 34.dp, top = 26.dp, bottom = 36.dp)
                  .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            )
          }

          // Play/Pause button
          IconButton(
            onClick = {
              if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
            },
            modifier =
              Modifier.align(Alignment.Center)
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(0x880A0C12)),
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause preview" else "Play preview",
              tint = Color.White,
            )
          }
        }
      }
    }

    if (!config.sourceUri.isNullOrBlank()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onUploadVideoClick,
          modifier = Modifier.weight(1f).height(48.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Replace Video")
        }
        Button(
          onClick = onLoadDemoClick,
          enabled = !isGeneratingDemo,
          modifier = Modifier.weight(1f).height(48.dp),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
          Text(if (isGeneratingDemo) "Loading..." else "Demo Clip")
        }
      }
    }
  }
}
