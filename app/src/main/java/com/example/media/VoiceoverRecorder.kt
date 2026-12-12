package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class VoiceoverRecorder(private val context: Context) {
  private var recorder: MediaRecorder? = null
  private var outputFile: File? = null
  private var startTimeMs: Long = 0L

  fun startRecording(): File {
    stopRecording()
    val dir = File(context.cacheDir, "voiceovers").apply { mkdirs() }
    val file = File(dir, "vo_${System.currentTimeMillis()}.m4a")
    val mediaRecorder =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION")
        MediaRecorder()
      }

    mediaRecorder.apply {
      setAudioSource(MediaRecorder.AudioSource.MIC)
      setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      setAudioEncodingBitRate(128_000)
      setAudioSamplingRate(44_100)
      setOutputFile(file.absolutePath)
      prepare()
      start()
    }
    recorder = mediaRecorder
    outputFile = file
    startTimeMs = System.currentTimeMillis()
    return file
  }

  fun currentDurationMs(): Long =
    if (recorder != null) System.currentTimeMillis() - startTimeMs else 0L

  fun currentNormalizedAmplitude(): Float {
    return try {
      val amp = recorder?.maxAmplitude ?: 0
      (amp / 32767f).coerceIn(0f, 1f)
    } catch (_: Exception) {
      0f
    }
  }

  fun stopRecording(): File? {
    val file = outputFile
    try {
      recorder?.apply {
        stop()
        release()
      }
    } catch (_: Exception) {
      try {
        recorder?.release()
      } catch (_: Exception) {
      }
    }
    recorder = null
    return if (file != null && file.exists() && file.length() > 0L) file else null
  }

  fun release() {
    stopRecording()
  }
}
