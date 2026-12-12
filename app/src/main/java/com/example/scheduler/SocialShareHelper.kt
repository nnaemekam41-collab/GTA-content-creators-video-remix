package com.example.scheduler

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.SocialPlatform
import java.io.File

object SocialShareHelper {

  fun copyCaptionToClipboard(context: Context, title: String, caption: String, hashtags: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val combined = buildString {
      if (title.isNotBlank()) appendLine(title.trim())
      if (caption.isNotBlank()) appendLine(caption.trim())
      if (hashtags.isNotBlank()) append(hashtags.trim())
    }.trim()
    clipboard.setPrimaryClip(ClipData.newPlainText("Vice Studio Caption", combined))
  }

  fun shareVideoToPlatform(
    context: Context,
    videoUriOrPath: String?,
    title: String,
    caption: String,
    hashtags: String,
    targetPlatform: SocialPlatform?,
  ): Boolean {
    copyCaptionToClipboard(context, title, caption, hashtags)
    val fullText = listOf(title.trim(), caption.trim(), hashtags.trim())
      .filter { it.isNotBlank() }
      .joinToString("\n\n")

    val shareUri = resolveShareableUri(context, videoUriOrPath)
    val baseIntent =
      if (shareUri != null) {
        Intent(Intent.ACTION_SEND).apply {
          type = "video/mp4"
          putExtra(Intent.EXTRA_STREAM, shareUri)
          putExtra(Intent.EXTRA_TEXT, fullText)
          putExtra(Intent.EXTRA_SUBJECT, title)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      } else {
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, fullText)
          putExtra(Intent.EXTRA_SUBJECT, title)
        }
      }

    if (targetPlatform != null && isPackageInstalled(context, targetPlatform.packageName)) {
      baseIntent.setPackage(targetPlatform.packageName)
    }

    return try {
      val chooser =
        if (baseIntent.`package` != null) {
          baseIntent
        } else {
          Intent.createChooser(baseIntent, "Post to ${targetPlatform?.displayName ?: "Social Media"}")
        }
      chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(chooser)
      true
    } catch (_: Exception) {
      try {
        baseIntent.setPackage(null)
        val fallback = Intent.createChooser(baseIntent, "Share Remix").apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(fallback)
        true
      } catch (_: Exception) {
        false
      }
    }
  }

  fun openExternalUrl(context: Context, url: String): Boolean {
    return try {
      val intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun resolveShareableUri(context: Context, uriOrPath: String?): Uri? {
    if (uriOrPath.isNullOrBlank()) return null
    return if (uriOrPath.startsWith("content://")) {
      Uri.parse(uriOrPath)
    } else {
      val cleanPath = uriOrPath.removePrefix("file://")
      val file = File(cleanPath)
      if (file.exists()) {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      } else {
        null
      }
    }
  }

  fun isPackageInstalled(context: Context, packageName: String): Boolean {
    return try {
      context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
      true
    } catch (_: NoSuchMethodError) {
      @Suppress("DEPRECATION")
      try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
      } catch (_: Exception) {
        false
      }
    } catch (_: Exception) {
      false
    }
  }
}
