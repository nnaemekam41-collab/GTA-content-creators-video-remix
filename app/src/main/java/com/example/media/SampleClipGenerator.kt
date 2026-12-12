package com.example.media

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object SampleClipGenerator {

  /**
   * Generates a real 6-second 720x1280 MP4 clip in app cache featuring Vice-inspired
   * telemetry graphics plus a simulated bottom caption bar and corner watermark so
   * creators can test trimming, aspect ratios, caption removal, watermark overlay,
   * and voiceover remixing immediately without external files.
   */
  suspend fun ensureSampleClip(context: Context): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "sample_clips").apply { mkdirs() }
    val outFile = File(dir, "gta_vice_demo_clip.mp4")
    if (outFile.exists() && outFile.length() > 10_000L) {
      return@withContext outFile
    }

    val width = 720
    val height = 1280
    val fps = 24
    val totalFrames = fps * 6
    val bitRate = 2_400_000

    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
      setInteger(
        MediaFormat.KEY_COLOR_FORMAT,
        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
      )
      setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
      setInteger(MediaFormat.KEY_FRAME_RATE, fps)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }

    val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
    val inputSurface = encoder.createInputSurface()
    encoder.start()

    val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    val bufferInfo = MediaCodec.BufferInfo()
    var trackIndex = -1
    var muxerStarted = false

    fun drainEncoder(endOfStream: Boolean) {
      if (endOfStream) {
        encoder.signalEndOfInputStream()
      }
      while (true) {
        val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000)
        when {
          outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
            if (!endOfStream) break
          }
          outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
            val newFormat = encoder.outputFormat
            trackIndex = muxer.addTrack(newFormat)
            muxer.start()
            muxerStarted = true
          }
          outputIndex >= 0 -> {
            val encodedData = encoder.getOutputBuffer(outputIndex)
            if (encodedData != null && bufferInfo.size != 0 && muxerStarted) {
              encodedData.position(bufferInfo.offset)
              encodedData.limit(bufferInfo.offset + bufferInfo.size)
              muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
            }
            encoder.releaseOutputBuffer(outputIndex, false)
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              break
            }
          }
        }
      }
    }

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(45, 0, 229, 255)
      strokeWidth = 2f
    }
    val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(18, 22, 34)
    }
    val neonMagenta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(255, 46, 147)
      style = Paint.Style.FILL
    }
    val neonCyan = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(0, 229, 255)
      style = Paint.Style.STROKE
      strokeWidth = 5f
    }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 44f
      isFakeBoldText = true
      textAlign = Paint.Align.CENTER
    }
    val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(255, 195, 40)
      textSize = 30f
      isFakeBoldText = true
      textAlign = Paint.Align.CENTER
    }
    val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(200, 255, 255, 255)
      textSize = 26f
      isFakeBoldText = true
    }
    val captionBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(215, 10, 12, 18)
    }

    try {
      for (frame in 0 until totalFrames) {
        val progress = frame.toFloat() / totalFrames.toFloat()
        val canvas: Canvas = inputSurface.lockCanvas(null)
        try {
          bgPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            Color.rgb(16, 12, 38),
            Color.rgb(65, 14, 56),
            Shader.TileMode.CLAMP,
          )
          canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

          // Sunset orb
          neonMagenta.alpha = 210
          canvas.drawCircle(width / 2f, 440f, 175f, neonMagenta)

          // Horizon road & moving perspective grid
          canvas.drawRect(0f, 560f, width.toFloat(), height.toFloat(), roadPaint)
          val scroll = (frame * 18) % 90
          for (y in 560..height step 90) {
            val yy = (y + scroll).toFloat()
            canvas.drawLine(0f, yy, width.toFloat(), yy, gridPaint)
          }
          for (i in -4..4) {
            canvas.drawLine(
              width / 2f + i * 35f,
              560f,
              width / 2f + i * 190f,
              height.toFloat(),
              gridPaint,
            )
          }

          // Animated sports coupe silhouette / HUD box
          val carY = 760f + kotlin.math.sin(progress * 12f) * 14f
          val carRect = RectF(180f, carY, 540f, carY + 110f)
          canvas.drawRoundRect(carRect, 28f, 28f, neonCyan)
          canvas.drawText("LEONIDA COASTAL RUN", width / 2f, 220f, textPaint)
          canvas.drawText("CLIP #01 · DEMO GAMEPLAY", width / 2f, 270f, subTextPaint)

          // Simulated corner watermark to test removal/replacement
          canvas.drawText("@SourceClipTV", 36f, 92f, watermarkPaint)

          // Simulated burned-in caption bar at bottom to test Clean Crop / Mask Cover
          canvas.drawRoundRect(RectF(56f, 995f, width - 56f, 1110f), 20f, 20f, captionBarPaint)
          canvas.drawText("OLD BURNED-IN CAPTION BAR", width / 2f, 1065f, textPaint)
        } finally {
          inputSurface.unlockCanvasAndPost(canvas)
        }
        drainEncoder(false)
      }
      drainEncoder(true)
    } finally {
      try {
        encoder.stop()
      } catch (_: Exception) {
      }
      encoder.release()
      inputSurface.release()
      try {
        if (muxerStarted) muxer.stop()
      } catch (_: Exception) {
      }
      muxer.release()
    }

    outFile
  }
}
