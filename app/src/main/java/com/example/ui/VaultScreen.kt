package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ContentCategory
import com.example.model.RemixPreset
import com.example.model.SavedGuide
import com.example.scheduler.SocialShareHelper
import com.example.ui.theme.ViceCyan
import com.example.ui.theme.ViceMagenta

@Composable
fun VaultScreen(
  userDisplayName: String,
  userEmail: String,
  savedGuidesState: UiState<List<SavedGuide>>,
  presetsState: UiState<List<RemixPreset>>,
  onApplyPreset: (RemixPreset) -> Unit,
  onDeletePreset: (String) -> Unit,
  onDeleteGuide: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column {
        Text("Creator Vault", style = MaterialTheme.typography.headlineMedium)
        Text(
          "Cloud-synced presets, bookmarked GTA guides & creator account",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = RoundedCornerShape(20.dp),
        modifier =
          Modifier.fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .background(ViceMagenta.copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                userDisplayName.take(1).uppercase().ifBlank { "V" },
                style = MaterialTheme.typography.titleLarge,
                color = ViceMagenta,
              )
            }
            Column {
              Text(userDisplayName.ifBlank { "Vice Creator" }, style = MaterialTheme.typography.titleMedium)
              Text(
                userEmail.ifBlank { "Google Account Synced" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.height(44.dp).testTag("sign_out_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Sign Out")
          }
        }
      }
    }

    item {
      Text("Saved Remix Presets", style = MaterialTheme.typography.titleLarge)
    }

    when (presetsState) {
      is UiState.Loading -> {
        item { CircularProgressIndicator() }
      }
      is UiState.Error -> {
        item { Text(presetsState.message, color = MaterialTheme.colorScheme.error) }
      }
      is UiState.Success -> {
        if (presetsState.data.isEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              shape = RoundedCornerShape(16.dp),
            ) {
              Text(
                "No presets saved yet. Configure ratios, caption masking, and voiceover mix in Studio and tap Bookmark.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(presetsState.data, key = { it.id }) { preset ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(preset.name, style = MaterialTheme.typography.titleMedium)
                  Text(
                    "${preset.aspectRatio} · ${preset.captionMode} · VO ${preset.voiceoverMixPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = ViceCyan,
                  )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Button(
                    onClick = { onApplyPreset(preset) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(40.dp),
                  ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply")
                  }
                  IconButton(onClick = { onDeletePreset(preset.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset")
                  }
                }
              }
            }
          }
        }
      }
    }

    item {
      Text("Saved GTA Guides & Leaks", style = MaterialTheme.typography.titleLarge)
    }

    when (savedGuidesState) {
      is UiState.Loading -> {
        item { CircularProgressIndicator() }
      }
      is UiState.Error -> {
        item { Text(savedGuidesState.message, color = MaterialTheme.colorScheme.error) }
      }
      is UiState.Success -> {
        if (savedGuidesState.data.isEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              shape = RoundedCornerShape(16.dp),
            ) {
              Text(
                "Bookmark GTA updates, leaks, or strategy guides in the Intel tab to keep them synced here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(savedGuidesState.data, key = { it.id }) { guide ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  CategoryBadge(ContentCategory.safeValueOf(guide.category))
                  IconButton(onClick = { onDeleteGuide(guide.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove saved guide")
                  }
                }
                Text(guide.title, style = MaterialTheme.typography.titleMedium)
                Text(
                  guide.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!guide.videoUrl.isNullOrBlank()) {
                  OutlinedButton(
                    onClick = { SocialShareHelper.openExternalUrl(context, guide.videoUrl) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(40.dp),
                  ) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open YouTube")
                  }
                }
              }
            }
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}
