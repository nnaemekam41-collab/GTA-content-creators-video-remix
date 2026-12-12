package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.scheduler.ScheduledPostWorker
import com.example.ui.StudioTab
import com.example.ui.ViceStudioApp
import com.example.ui.theme.ViceStudioTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    ScheduledPostWorker.ensureNotificationChannel(this)
    val initialTab =
      when (intent?.getStringExtra("open_tab")) {
        "scheduler" -> StudioTab.SCHEDULER
        "studio" -> StudioTab.STUDIO
        "vault" -> StudioTab.VAULT
        else -> null
      }
    enableEdgeToEdge()
    setContent {
      ViceStudioTheme {
        ViceStudioApp(initialTab = initialTab)
      }
    }
  }
}
