package com.example.scheduler

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import java.util.concurrent.TimeUnit

class ScheduledPostWorker(
  appContext: Context,
  params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    val title = inputData.getString(KEY_TITLE) ?: "Scheduled GTA Post Ready"
    val platforms = inputData.getString(KEY_PLATFORMS) ?: "Shorts · TikTok · Reels"
    val postId = inputData.getString(KEY_POST_ID) ?: "post"

    ensureNotificationChannel(applicationContext)

    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
          applicationContext,
          Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    ) {
      return Result.success()
    }

    val openIntent =
      Intent(applicationContext, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("open_tab", "scheduler")
        putExtra("post_id", postId)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        applicationContext,
        postId.hashCode(),
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(applicationContext, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("Drop Ready: $title")
        .setContentText("Tap to publish on $platforms")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    NotificationManagerCompat.from(applicationContext).notify(postId.hashCode(), notification)
    return Result.success()
  }

  companion object {
    const val CHANNEL_ID = "vice_studio_scheduler"
    const val KEY_POST_ID = "post_id"
    const val KEY_TITLE = "title"
    const val KEY_PLATFORMS = "platforms"

    fun ensureNotificationChannel(context: Context) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel =
          NotificationChannel(
              CHANNEL_ID,
              context.getString(R.string.notification_channel_name),
              NotificationManager.IMPORTANCE_HIGH,
            )
            .apply {
              description = context.getString(R.string.notification_channel_desc)
            }
        manager.createNotificationChannel(channel)
      }
    }

    fun scheduleReminder(
      context: Context,
      postId: String,
      title: String,
      platformsSummary: String,
      scheduledAtMillis: Long,
    ) {
      ensureNotificationChannel(context)
      val delayMs = (scheduledAtMillis - System.currentTimeMillis()).coerceAtLeast(5_000L)
      val data =
        Data.Builder()
          .putString(KEY_POST_ID, postId)
          .putString(KEY_TITLE, title)
          .putString(KEY_PLATFORMS, platformsSummary)
          .build()
      val request =
        OneTimeWorkRequestBuilder<ScheduledPostWorker>()
          .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
          .setInputData(data)
          .build()
      WorkManager.getInstance(context)
        .enqueueUniqueWork("post_reminder_$postId", ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelReminder(context: Context, postId: String) {
      WorkManager.getInstance(context).cancelUniqueWork("post_reminder_$postId")
    }
  }
}
