package com.example.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.PostStatus
import com.example.model.ScheduledPost
import com.example.model.SocialPlatform
import com.example.ui.theme.ViceAmber
import com.example.ui.theme.ViceCyan
import com.example.ui.theme.ViceMagenta
import com.example.ui.theme.ViceMint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedulerScreen(
  draft: SchedulerDraftState,
  postsState: UiState<List<ScheduledPost>>,
  onUpdateDraft: ((SchedulerDraftState) -> SchedulerDraftState) -> Unit,
  onSchedulePost: () -> Unit,
  onPublishNow: (SocialPlatform?) -> Unit,
  onShareExistingPost: (ScheduledPost, SocialPlatform?) -> Unit,
  onDeletePost: (String) -> Unit,
) {
  val context = LocalContext.current
  var queueFilter by remember { mutableStateOf<PostStatus?>(null) }

  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onSchedulePost()
    }

  val hashtagPacks =
    remember {
      listOf(
        "GTA VI Leaks" to "#GTAVI #GTA6 #ViceCity #GTALeaks #Shorts",
        "GTA Online Meta" to "#GTAOnline #GTAMoney #HeistGuide #GamingReels",
        "Viral Reels" to "#YouTubeShorts #TikTokGaming #IGReels #FBReels #GTA",
      )
    }

  val formatter = remember { SimpleDateFormat("EEE, MMM d · h:mm a", Locale.getDefault()) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column {
        Text("Social Scheduler", style = MaterialTheme.typography.headlineMedium)
        Text(
          "Instant post or schedule reminders for YouTube, TikTok, Instagram & Facebook",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier =
          Modifier.fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text("Target Platforms", style = MaterialTheme.typography.titleSmall, color = ViceCyan)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SocialPlatform.entries.forEach { platform ->
              val selected = platform in draft.selectedPlatforms
              FilterChip(
                selected = selected,
                onClick = {
                  onUpdateDraft { cur ->
                    val next =
                      if (selected && cur.selectedPlatforms.size > 1) {
                        cur.selectedPlatforms - platform
                      } else {
                        cur.selectedPlatforms + platform
                      }
                    cur.copy(selectedPlatforms = next)
                  }
                },
                label = { Text(platform.displayName) },
              )
            }
          }

          OutlinedTextField(
            value = draft.title,
            onValueChange = { t -> onUpdateDraft { it.copy(title = t.take(120)) } },
            label = { Text("Post Title / Hook") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("schedule_title_input"),
          )

          OutlinedTextField(
            value = draft.caption,
            onValueChange = { c -> onUpdateDraft { it.copy(caption = c.take(600)) } },
            label = { Text("Caption") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
          )

          OutlinedTextField(
            value = draft.hashtags,
            onValueChange = { h -> onUpdateDraft { it.copy(hashtags = h.take(300)) } },
            label = { Text("Hashtags") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(hashtagPacks) { (label, tags) ->
              FilterChip(
                selected = draft.hashtags == tags,
                onClick = { onUpdateDraft { it.copy(hashtags = tags) } },
                label = { Text("+ $label") },
              )
            }
          }

          // Date & Time Picker Row
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .clickable {
                  val cal = Calendar.getInstance().apply { timeInMillis = draft.scheduledAtMillis }
                  DatePickerDialog(
                    context,
                    { _, y, m, d ->
                      TimePickerDialog(
                        context,
                        { _, hour, min ->
                          val picked =
                            Calendar.getInstance().apply {
                              set(y, m, d, hour, min, 0)
                            }
                          onUpdateDraft { it.copy(scheduledAtMillis = picked.timeInMillis) }
                        },
                        cal.get(Calendar.HOUR_OF_DAY),
                        cal.get(Calendar.MINUTE),
                        false,
                      ).show()
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH),
                  ).show()
                }
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = ViceCyan)
              Column {
                Text("Scheduled Drop Time", style = MaterialTheme.typography.labelMedium)
                Text(
                  formatter.format(Date(draft.scheduledAtMillis)),
                  style = MaterialTheme.typography.titleSmall,
                )
              }
            }
            Text("Change", style = MaterialTheme.typography.labelLarge, color = ViceMagenta)
          }

          // Quick Time Chips
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
              "15m" to 15 * 60_000L,
              "2h" to 2 * 3_600_000L,
              "24h" to 24 * 3_600_000L,
            ).forEach { (label, offset) ->
              OutlinedButton(
                onClick = {
                  onUpdateDraft { it.copy(scheduledAtMillis = System.currentTimeMillis() + offset) }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(38.dp),
              ) {
                Text("In $label", style = MaterialTheme.typography.labelMedium)
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = {
                if (
                  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                      context,
                      Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                  notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  onSchedulePost()
                }
              },
              modifier = Modifier.weight(1f).height(50.dp).testTag("schedule_post_button"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Rounded.Schedule, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Schedule")
            }

            Button(
              onClick = { onPublishNow(null) },
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = ViceCyan,
                  contentColor = Color(0xFF0A0C12),
                ),
              modifier = Modifier.weight(1f).height(50.dp).testTag("share_now_button"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(Icons.Rounded.Send, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Post Now")
            }
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Release Queue", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(null to "All", PostStatus.SCHEDULED to "Queued", PostStatus.PUBLISHED to "Posted")
            .forEach { (status, label) ->
              FilterChip(
                selected = queueFilter == status,
                onClick = { queueFilter = status },
                label = { Text(label) },
              )
            }
        }
      }
    }

    when (postsState) {
      is UiState.Loading -> {
        item {
          Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Text(
            postsState.message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      }
      is UiState.Success -> {
        val list =
          postsState.data.filter { post ->
            queueFilter == null || post.status == queueFilter?.name
          }
        if (list.isEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              shape = RoundedCornerShape(16.dp),
            ) {
              Text(
                "No scheduled drops yet. Remix a clip or schedule your next GTA drop above.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(18.dp),
              )
            }
          }
        } else {
          items(list, key = { it.id }) { post ->
            ScheduledPostCard(
              post = post,
              formattedDate = formatter.format(Date(post.scheduledAtMillis)),
              onShareNow = { plat -> onShareExistingPost(post, plat) },
              onDelete = { onDeletePost(post.id) },
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun ScheduledPostCard(
  post: ScheduledPost,
  formattedDate: String,
  onShareNow: (SocialPlatform?) -> Unit,
  onDelete: () -> Unit,
) {
  val status = PostStatus.safeValueOf(post.status)
  val statusColor =
    when (status) {
      PostStatus.SCHEDULED -> ViceAmber
      PostStatus.PUBLISHED -> ViceMint
      PostStatus.DRAFT -> ViceCyan
      PostStatus.CANCELLED -> MaterialTheme.colorScheme.error
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = statusColor.copy(alpha = 0.16f),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = status.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            formattedDate,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            Icon(
              Icons.Rounded.DeleteOutline,
              contentDescription = "Delete scheduled post",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Text(post.title, style = MaterialTheme.typography.titleMedium)
      if (post.caption.isNotBlank()) {
        Text(
          post.caption,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
        )
      }

      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(post.platforms) { raw ->
          val plat = SocialPlatform.safeValueOf(raw)
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              plat.shortTag,
              style = MaterialTheme.typography.labelSmall,
              color = ViceCyan,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
        if (post.hasVoiceoverRemix) {
          item {
            Surface(color = ViceMagenta.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = ViceMagenta, modifier = Modifier.size(12.dp))
                Text("VO", style = MaterialTheme.typography.labelSmall, color = ViceMagenta)
              }
            }
          }
        }
        if (post.captionsRemoved) {
          item {
            Surface(color = ViceMint.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Rounded.SubtitlesOff, contentDescription = null, tint = ViceMint, modifier = Modifier.size(12.dp))
                Text("Clean", style = MaterialTheme.typography.labelSmall, color = ViceMint)
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val primaryPlat = post.platforms.firstOrNull()?.let { SocialPlatform.safeValueOf(it) }
        Button(
          onClick = { onShareNow(primaryPlat) },
          modifier = Modifier.weight(1f).height(44.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Post to ${primaryPlat?.shortTag ?: "Social"}")
        }
        OutlinedButton(
          onClick = { onShareNow(null) },
          modifier = Modifier.height(44.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Text("Share Sheet")
        }
      }
    }
  }
}
