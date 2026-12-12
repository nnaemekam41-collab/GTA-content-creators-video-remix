package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ContentCategory
import com.example.model.IntelItem
import com.example.model.SavedGuide
import com.example.scheduler.SocialShareHelper
import com.example.ui.theme.ViceAmber
import com.example.ui.theme.ViceCyan
import com.example.ui.theme.ViceMagenta
import com.example.ui.theme.ViceMint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntelScreen(
  intelItems: List<IntelItem>,
  isLoading: Boolean,
  selectedCategory: ContentCategory?,
  searchQuery: String,
  savedGuides: List<SavedGuide>,
  onCategorySelected: (ContentCategory?) -> Unit,
  onSearchChanged: (String) -> Unit,
  onRefresh: () -> Unit,
  onToggleBookmark: (IntelItem, SavedGuide?) -> Unit,
  onRemixItem: (IntelItem) -> Unit,
) {
  val context = LocalContext.current
  var activeDetailItem by remember { mutableStateOf<IntelItem?>(null) }

  val filteredItems =
    remember(intelItems, selectedCategory, searchQuery) {
      intelItems.filter { item ->
        val matchesCat = selectedCategory == null || item.category == selectedCategory
        val q = searchQuery.trim()
        val matchesQuery =
          q.isEmpty() ||
            item.title.contains(q, ignoreCase = true) ||
            item.summary.contains(q, ignoreCase = true) ||
            item.sourceName.contains(q, ignoreCase = true)
        matchesCat && matchesQuery
      }
    }

  val savedByKey = remember(savedGuides) { savedGuides.associateBy { it.guideKey } }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      IntelHeroHeader(
        liveCount = intelItems.count { it.isLiveFeed },
        isLoading = isLoading,
        onRefresh = onRefresh,
      )
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChanged,
        placeholder = { Text("Search leaks, heists, weekly 2x, YouTube...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchChanged("") }) {
              Icon(Icons.Rounded.Close, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("intel_search_input"),
      )
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = selectedCategory == null,
            onClick = { onCategorySelected(null) },
            label = { Text("All Intel") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                selectedLabelColor = MaterialTheme.colorScheme.primary,
              ),
          )
        }
        items(
          listOf(
            ContentCategory.UPDATE,
            ContentCategory.LEAK,
            ContentCategory.STRATEGY,
            ContentCategory.YOUTUBE,
          )
        ) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { onCategorySelected(if (selectedCategory == cat) null else cat) },
            label = { Text(cat.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = categoryColor(cat).copy(alpha = 0.22f),
                selectedLabelColor = categoryColor(cat),
              ),
          )
        }
      }
    }

    if (isLoading) {
      item {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
          color = ViceCyan,
        )
      }
    }

    if (filteredItems.isEmpty() && !isLoading) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("No matching GTA intel found", style = MaterialTheme.typography.titleMedium)
            Text(
              "Try clearing filters or refresh the live YouTube & update wire.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filteredItems, key = { it.guideKey }) { item ->
        val savedEntry = savedByKey[item.guideKey]
        IntelCard(
          item = item,
          isSaved = savedEntry != null,
          onOpenDetail = { activeDetailItem = item },
          onBookmarkClick = { onToggleBookmark(item, savedEntry) },
          onWatchYouTube = {
            item.videoUrl?.let { url -> SocialShareHelper.openExternalUrl(context, url) }
          },
          onRemixClick = { onRemixItem(item) },
        )
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }

  activeDetailItem?.let { detail ->
    val savedEntry = savedByKey[detail.guideKey]
    ModalBottomSheet(
      onDismissRequest = { activeDetailItem = null },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CategoryBadge(detail.category)
          Text(
            detail.sourceName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(detail.title, style = MaterialTheme.typography.headlineSmall)
        Text(
          detail.summary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(16.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              "TACTICAL BREAKDOWN & REMIX PLAYBOOK",
              style = MaterialTheme.typography.labelMedium,
              color = ViceCyan,
            )
            detail.fullNotes.forEach { line ->
              Text(line, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { onToggleBookmark(detail, savedEntry) },
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(
              if (savedEntry != null) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
              contentDescription = null,
            )
            Spacer(Modifier.width(6.dp))
            Text(if (savedEntry != null) "Saved" else "Save Guide")
          }
          Button(
            onClick = {
              activeDetailItem = null
              onRemixItem(detail)
            },
            modifier = Modifier.weight(1.2f).height(48.dp),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.MovieFilter, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Remix in Studio")
          }
        }
      }
    }
  }
}

@Composable
private fun IntelHeroHeader(
  liveCount: Int,
  isLoading: Boolean,
  onRefresh: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(156.dp)
        .clip(RoundedCornerShape(22.dp))
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_intel_hero),
      contentDescription = "GTA Vice Intel Banner",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.horizontalGradient(
              listOf(Color(0xDC0A0C12), Color(0x880A0C12), Color(0x330A0C12))
            )
          )
    )
    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = ViceMagenta.copy(alpha = 0.28f),
          shape = RoundedCornerShape(6.dp),
        ) {
          Text(
            text = if (liveCount > 0) "LIVE YOUTUBE + INTEL ($liveCount)" else "GTA INTEL WIRE",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
      Text(
        text = "GTA Updates, Leaks & Heist Meta",
        style = MaterialTheme.typography.headlineSmall,
        color = Color.White,
      )
      Text(
        text = "Tap any drop to study routes, watch YouTube, or remix into Shorts & Reels.",
        style = MaterialTheme.typography.bodySmall,
        color = Color(0xFFDCE2F2),
      )
    }
    IconButton(
      onClick = onRefresh,
      enabled = !isLoading,
      modifier =
        Modifier.align(Alignment.TopEnd)
          .padding(10.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(Color(0x990A0C12))
          .testTag("intel_refresh_button"),
    ) {
      Icon(Icons.Rounded.Refresh, contentDescription = "Refresh GTA feed", tint = Color.White)
    }
  }
}

@Composable
private fun IntelCard(
  item: IntelItem,
  isSaved: Boolean,
  onOpenDetail: () -> Unit,
  onBookmarkClick: () -> Unit,
  onWatchYouTube: () -> Unit,
  onRemixClick: () -> Unit,
) {
  Card(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        .clickable { onOpenDetail() },
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = RoundedCornerShape(20.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      if (!item.thumbnailUrl.isNullOrBlank()) {
        Box(modifier = Modifier.fillMaxWidth().height(164.dp)) {
          AsyncImage(
            model = item.thumbnailUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB0A0C12))))
          )
          Surface(
            color = Color(0xCC0A0C12),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
          ) {
            Text(
              text = if (item.isLiveFeed) "YOUTUBE LIVE" else "VIDEO DROP",
              style = MaterialTheme.typography.labelSmall,
              color = ViceCyan,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Icon(
            Icons.Rounded.PlayCircle,
            contentDescription = "YouTube Video",
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.align(Alignment.Center).size(48.dp),
          )
        }
      } else if (item.category == ContentCategory.STRATEGY) {
        Box(modifier = Modifier.fillMaxWidth().height(104.dp)) {
          Image(
            painter = painterResource(id = R.drawable.img_heist_guide),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC121622))))
          )
        }
      }

      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CategoryBadge(item.category)
            Text(
              text = "${item.sourceName} · ${item.publishedLabel}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onBookmarkClick,
            modifier = Modifier.size(36.dp),
          ) {
            Icon(
              imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
              contentDescription = if (isSaved) "Saved" else "Save guide",
              tint = if (isSaved) ViceAmber else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Text(
          text = item.title,
          style = MaterialTheme.typography.titleLarge,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = item.summary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!item.videoUrl.isNullOrBlank()) {
            OutlinedButton(
              onClick = onWatchYouTube,
              modifier = Modifier.weight(1f).height(48.dp),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("YouTube", style = MaterialTheme.typography.labelLarge)
            }
          }
          Button(
            onClick = onRemixClick,
            modifier = Modifier.weight(1.2f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
          ) {
            Icon(Icons.Rounded.MovieFilter, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Remix Clip", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }
  }
}

@Composable
fun CategoryBadge(category: ContentCategory) {
  val color = categoryColor(category)
  Surface(
    color = color.copy(alpha = 0.16f),
    shape = RoundedCornerShape(8.dp),
    modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
  ) {
    Text(
      text = category.name,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

private fun categoryColor(category: ContentCategory): Color =
  when (category) {
    ContentCategory.UPDATE -> ViceCyan
    ContentCategory.LEAK -> ViceMagenta
    ContentCategory.STRATEGY -> ViceMint
    ContentCategory.YOUTUBE -> Color(0xFFFF5252)
    ContentCategory.REMIX -> ViceAmber
  }
