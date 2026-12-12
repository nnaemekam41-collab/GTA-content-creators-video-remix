package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.CaptionRemovalMode
import com.example.model.VideoEditConfig
import com.example.model.WatermarkMode
import com.example.model.WatermarkPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class VideoRemixExporter(private val context: Context) {

  private var activeTransformer: Transformer? = null

  suspend fun exportRemix(
    config: VideoEditConfig,
    onProgress: (Int) -> Unit,
  ): File {
    val sourceUriString = config.sourceUri ?: throw IllegalArgumentException("Select a video clip first.")
    val outDir = File(context.filesDir, "exported_videos").apply { mkdirs() }
    val outFile =
      File(
        outDir,
        "vice_remix_${config.aspectRatio.name.lowercase()}_${System.currentTimeMillis()}.mp4",
      )

    return withContext(Dispatchers.Main) {
      suspendCancellableCoroutine { cont ->
        val mainHandler = Handler(Looper.getMainLooper())
        val listener =
          object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
              activeTransformer = null
              onProgress(100)
              if (cont.isActive) {
                cont.resume(outFile)
              }
            }

            override fun onError(
              composition: Composition,
              exportResult: ExportResult,
              exportException: ExportException,
            ) {
              activeTransformer = null
              if (cont.isActive) {
                cont.resumeWithException(exportException)
              }
            }
          }

        val transformer = Transformer.Builder(context).addListener(listener).build()
        activeTransformer = transformer

        val composition = buildComposition(config)
        transformer.start(composition, outFile.absolutePath)

        val progressHolder = ProgressHolder()
        val poller =
          object : Runnable {
            override fun run() {
              if (!cont.isActive || activeTransformer == null) return
              val state = transformer.getProgress(progressHolder)
              if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                onProgress(progressHolder.progress.coerceIn(0, 99))
              }
              if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                mainHandler.postDelayed(this, 250L)
              }
            }
          }
        mainHandler.post(poller)

        cont.invokeOnCancellation {
          mainHandler.removeCallbacks(poller)
          transformer.cancel()
          activeTransformer = null
        }
      }
    }
  }

  private fun buildComposition(config: VideoEditConfig): Composition {
    val uri = Uri.parse(config.sourceUri!!)
    val startMs = config.trimStartMs.coerceAtLeast(0L)
    val endMs = config.trimEndMs.coerceAtLeast(startMs + 500L)

    val mediaItem =
      MediaItem.Builder()
        .setUri(uri)
        .setClippingConfiguration(
          MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
        )
        .build()

    val videoEffects = mutableListOf<Effect>()

    // 1. Caption & burned-in watermark removal via precision crop
    if (config.captionMode == CaptionRemovalMode.REMOVE_CROP) {
      videoEffects.add(Crop(-0.90f, 0.90f, -0.74f, 0.86f))
    }

    // 2. Target platform aspect ratio & resolution formatting
    val layoutMode =
      if (config.fillCropFrame) {
        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
      } else {
        Presentation.LAYOUT_SCALE_TO_FIT
      }
    videoEffects.add(
      Presentation.createForWidthAndHeight(
        config.aspectRatio.width,
        config.aspectRatio.height,
        layoutMode,
      )
    )

    // 3. Overlays: Caption mask bar, Hook banner, and/or Custom Creator Watermark
    val overlays = mutableListOf<TextureOverlay>()
    if (
      config.captionMode == CaptionRemovalMode.REMOVE_BLUR_MASK ||
        config.captionMode == CaptionRemovalMode.CUSTOM_HOOK
    ) {
      val maskBmp = createMaskBarBitmap(config.aspectRatio.width, (config.aspectRatio.height * config.captionMaskHeightPercent).toInt().coerceAtLeast(80))
      val ndcY = 1f - (config.captionMaskYPercent.coerceIn(0.1f, 0.92f) * 2f)
      val maskSettings =
        StaticOverlaySettings.Builder()
          .setBackgroundFrameAnchor(0f, ndcY)
          .setOverlayFrameAnchor(0f, 0f)
          .build()
      overlays.add(BitmapOverlay.createStaticBitmapOverlay(maskBmp, maskSettings))
    }

    if (config.captionMode == CaptionRemovalMode.CUSTOM_HOOK && config.hookOverlayText.isNotBlank()) {
      val hookBmp = createHookBannerBitmap(config.hookOverlayText.take(48))
      val hookSettings =
        StaticOverlaySettings.Builder()
          .setBackgroundFrameAnchor(0f, 0.72f)
          .setOverlayFrameAnchor(0f, 0f)
          .build()
      overlays.add(BitmapOverlay.createStaticBitmapOverlay(hookBmp, hookSettings))
    }

    if (config.watermarkMode != WatermarkMode.REMOVED) {
      val badgeText =
        if (config.watermarkMode == WatermarkMode.CORNER_BADGE) {
          "VICE STUDIO"
        } else {
          config.watermarkHandle.ifBlank { "@ViceCreator" }
        }
      val wmBmp = createWatermarkBitmap(badgeText)
      val pos = config.watermarkPosition
      val wmSettings =
        StaticOverlaySettings.Builder()
          .setBackgroundFrameAnchor(pos.xNdc, pos.yNdc)
          .setOverlayFrameAnchor(0f, 0f)
          .setAlphaScale(config.watermarkOpacity.coerceIn(0.2f, 1f))
          .build()
      overlays.add(BitmapOverlay.createStaticBitmapOverlay(wmBmp, wmSettings))
    }

    if (overlays.isNotEmpty()) {
      videoEffects.add(OverlayEffect(overlays))
    }

    // 4. Original audio volume / speed processors
    val videoAudioProcessors = mutableListOf<AudioProcessor>()
    if (kotlin.math.abs(config.playbackSpeed - 1.0f) > 0.05f) {
      val sonic = SonicAudioProcessor().apply { setSpeed(config.playbackSpeed) }
      videoAudioProcessors.add(sonic)
    }

    val removeOriginalAudio = config.muteOriginalAudio || config.originalAudioPercent <= 2
    if (!removeOriginalAudio && config.originalAudioPercent < 100) {
      videoAudioProcessors.add(createGainProcessor(config.originalAudioPercent / 100f))
    }

    val editedVideoItem =
      EditedMediaItem.Builder(mediaItem)
        .setRemoveAudio(removeOriginalAudio)
        .setEffects(Effects(videoAudioProcessors, videoEffects))
        .build()

    val sequences = mutableListOf<EditedMediaItemSequence>()
    val videoSequence = EditedMediaItemSequence(listOf(editedVideoItem))
    sequences.add(videoSequence)

    // 5. Voiceover Remix Audio Sequence
    val voiceoverUriStr = config.voiceoverUri
    if (!voiceoverUriStr.isNullOrBlank()) {
      val voGain = (config.voiceoverMixPercent / 100f).coerceIn(0.05f, 1.5f)
      val voProcessors = listOf(createGainProcessor(voGain))
      val voItem =
        EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(voiceoverUriStr)))
          .setRemoveVideo(true)
          .setEffects(Effects(voProcessors, emptyList()))
          .build()
      val voSequence = EditedMediaItemSequence(listOf(voItem))
      sequences.add(voSequence)
    }

    return Composition.Builder(sequences).build()
  }

  private fun createGainProcessor(gain: Float): AudioProcessor {
    val processor = ChannelMixingAudioProcessor()
    processor.putChannelMixingMatrix(ChannelMixingMatrix(1, 2, floatArrayOf(gain, gain)))
    processor.putChannelMixingMatrix(ChannelMixingMatrix(2, 2, floatArrayOf(gain, 0f, 0f, gain)))
    return processor
  }

  private fun createMaskBarBitmap(width: Int, height: Int): Bitmap {
    val bmp = Bitmap.createBitmap(width.coerceAtLeast(64), height.coerceAtLeast(48), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(235, 12, 14, 24)
    }
    canvas.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), paint)
    val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(120, 255, 46, 147)
      strokeWidth = 3f
    }
    canvas.drawLine(0f, 2f, bmp.width.toFloat(), 2f, accent)
    return bmp
  }

  private fun createHookBannerBitmap(text: String): Bitmap {
    val bmp = Bitmap.createBitmap(860, 128, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(235, 255, 46, 147)
    }
    canvas.drawRoundRect(RectF(8f, 8f, 852f, 120f), 28f, 28f, bgPaint)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 38f
      isFakeBoldText = true
      textAlign = Paint.Align.CENTER
    }
    canvas.drawText(text, 430f, 76f, textPaint)
    return bmp
  }

  private fun createWatermarkBitmap(handle: String): Bitmap {
    val bmp = Bitmap.createBitmap(420, 84, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(175, 11, 13, 20)
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(210, 0, 229, 255)
      style = Paint.Style.STROKE
      strokeWidth = 3f
    }
    val rect = RectF(4f, 4f, 416f, 80f)
    canvas.drawRoundRect(rect, 38f, 38f, pillPaint)
    canvas.drawRoundRect(rect, 38f, 38f, strokePaint)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 30f
      isFakeBoldText = true
      textAlign = Paint.Align.CENTER
    }
    canvas.drawText(handle, 210f, 52f, textPaint)
    return bmp
  }

  suspend fun saveExportToGallery(file: File): Uri? = withContext(Dispatchers.IO) {
    if (!file.exists()) return@withContext null
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null
    val values =
      ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ViceStudio")
        put(MediaStore.Video.Media.IS_PENDING, 1)
      }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
    resolver.openOutputStream(uri)?.use { out ->
      file.inputStream().use { input -> input.copyTo(out) }
    }
    values.clear()
    values.put(MediaStore.Video.Media.IS_PENDING, 0)
    resolver.update(uri, values, null, null)
    uri
  }
}
