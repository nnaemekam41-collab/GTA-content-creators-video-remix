package com.example.media

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class VoiceoverPersona(
  val label: String,
  val pitch: Float,
  val speechRate: Float,
) {
  HYPE_CREATOR("Hype Shorts", 1.12f, 1.18f),
  DEEP_NARRATOR("Deep Leak", 0.78f, 0.95f),
  TACTICAL_GUIDE("Tactical Pro", 1.0f, 1.05f),
  FAST_RECAP("Fast Recap", 1.05f, 1.32f),
}

class VoiceoverTtsSynthesizer(private val context: Context) {

  suspend fun synthesizeVoiceover(
    script: String,
    persona: VoiceoverPersona,
  ): File = withContext(Dispatchers.Main) {
    val cleanScript = script.trim().ifBlank { "New GTA update breakdown! Watch until the end for the full route." }
    val dir = File(context.cacheDir, "voiceovers").apply { mkdirs() }
    val outFile = File(dir, "tts_vo_${System.currentTimeMillis()}.wav")

    suspendCancellableCoroutine { cont ->
      var tts: TextToSpeech? = null
      val listener =
        TextToSpeech.OnInitListener { status ->
          val engine = tts
          if (status != TextToSpeech.SUCCESS || engine == null) {
            engine?.shutdown()
            if (cont.isActive) {
              cont.resumeWithException(IllegalStateException("Text-to-Speech engine unavailable on this device."))
            }
            return@OnInitListener
          }

          engine.language = Locale.US
          engine.setPitch(persona.pitch)
          engine.setSpeechRate(persona.speechRate)
          val utteranceId = "vice_vo_${System.currentTimeMillis()}"

          engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(id: String?) {}

              override fun onDone(id: String?) {
                engine.shutdown()
                if (cont.isActive) {
                  if (outFile.exists() && outFile.length() > 0L) {
                    cont.resume(outFile)
                  } else {
                    cont.resumeWithException(IllegalStateException("Voiceover audio file was empty."))
                  }
                }
              }

              @Deprecated("Deprecated in Java")
              override fun onError(id: String?) {
                engine.shutdown()
                if (cont.isActive) {
                  cont.resumeWithException(IllegalStateException("Failed to synthesize voiceover audio."))
                }
              }

              override fun onError(id: String?, errorCode: Int) {
                engine.shutdown()
                if (cont.isActive) {
                  cont.resumeWithException(IllegalStateException("Voiceover synthesis error ($errorCode)."))
                }
              }
            }
          )

          val result = engine.synthesizeToFile(cleanScript, Bundle(), outFile, utteranceId)
          if (result != TextToSpeech.SUCCESS) {
            engine.shutdown()
            if (cont.isActive) {
              cont.resumeWithException(IllegalStateException("Could not start voiceover synthesis."))
            }
          }
        }

      tts = TextToSpeech(context.applicationContext, listener)
      cont.invokeOnCancellation {
        tts?.stop()
        tts?.shutdown()
      }
    }
  }
}
