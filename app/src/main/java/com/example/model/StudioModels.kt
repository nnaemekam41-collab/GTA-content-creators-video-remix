package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ContentCategory(val label: String) {
  UPDATE("Updates"),
  LEAK("Leaks"),
  STRATEGY("Strategy"),
  YOUTUBE("YouTube"),
  REMIX("Remix");

  companion object {
    fun safeValueOf(raw: String?): ContentCategory =
      entries.firstOrNull { it.name == raw } ?: UPDATE
  }
}

enum class SocialPlatform(
  val displayName: String,
  val shortTag: String,
  val packageName: String,
  val defaultRatio: VideoAspectRatio,
) {
  YOUTUBE_SHORTS("YouTube Shorts", "YT Shorts", "com.google.android.youtube", VideoAspectRatio.RATIO_9_16),
  TIKTOK("TikTok", "TikTok", "com.zhiliaoapp.musically", VideoAspectRatio.RATIO_9_16),
  INSTAGRAM_REELS("Instagram Reels", "IG Reels", "com.instagram.android", VideoAspectRatio.RATIO_9_16),
  FACEBOOK_REELS("Facebook Reels", "FB Reels", "com.facebook.katana", VideoAspectRatio.RATIO_9_16),
  YOUTUBE_LONG("YouTube 16:9", "YT Video", "com.google.android.youtube", VideoAspectRatio.RATIO_16_9);

  companion object {
    fun safeValueOf(raw: String?): SocialPlatform =
      entries.firstOrNull { it.name == raw } ?: YOUTUBE_SHORTS
  }
}

enum class VideoAspectRatio(
  val label: String,
  val resolutionLabel: String,
  val width: Int,
  val height: Int,
  val floatRatio: Float,
  val platformsHint: String,
) {
  RATIO_9_16("9:16", "1080×1920", 1080, 1920, 9f / 16f, "Shorts · TikTok · Reels"),
  RATIO_4_5("4:5", "1080×1350", 1080, 1350, 4f / 5f, "IG & FB Feed"),
  RATIO_1_1("1:1", "1080×1080", 1080, 1080, 1f, "Cross-Platform Square"),
  RATIO_16_9("16:9", "1920×1080", 1920, 1080, 16f / 9f, "YouTube Widescreen");

  companion object {
    fun safeValueOf(raw: String?): VideoAspectRatio =
      entries.firstOrNull { it.name == raw } ?: RATIO_9_16
  }
}

enum class CaptionRemovalMode(val label: String, val subtitle: String) {
  REMOVE_CROP("Clean Crop", "Trim burned-in top/bottom caption bars"),
  REMOVE_BLUR_MASK("Mask Cover", "Cover burned-in captions with dark blur bar"),
  KEEP_CLEAN("Off (Original)", "Keep full uncropped video frame"),
  CUSTOM_HOOK("Hook Banner", "Mask bottom captions & add clean top hook");

  companion object {
    fun safeValueOf(raw: String?): CaptionRemovalMode =
      entries.firstOrNull { it.name == raw } ?: REMOVE_BLUR_MASK
  }
}

enum class WatermarkMode(val label: String) {
  REMOVED("Removed (Clean)"),
  CUSTOM_HANDLE("Custom @Handle"),
  CORNER_BADGE("Studio Badge");

  companion object {
    fun safeValueOf(raw: String?): WatermarkMode =
      entries.firstOrNull { it.name == raw } ?: REMOVED
  }
}

enum class WatermarkPosition(val label: String, val xNdc: Float, val yNdc: Float) {
  TOP_LEFT("Top Left", -0.68f, 0.78f),
  TOP_RIGHT("Top Right", 0.68f, 0.78f),
  BOTTOM_LEFT("Bottom Left", -0.68f, -0.78f),
  BOTTOM_RIGHT("Bottom Right", 0.68f, -0.78f),
  CENTER("Center", 0f, 0f);

  companion object {
    fun safeValueOf(raw: String?): WatermarkPosition =
      entries.firstOrNull { it.name == raw } ?: BOTTOM_RIGHT
  }
}

enum class PostStatus(val label: String) {
  SCHEDULED("Scheduled"),
  PUBLISHED("Published"),
  DRAFT("Draft"),
  CANCELLED("Cancelled");

  companion object {
    fun safeValueOf(raw: String?): PostStatus =
      entries.firstOrNull { it.name == raw } ?: SCHEDULED
  }
}

@Keep
@IgnoreExtraProperties
data class SavedGuide(
  @DocumentId val id: String = "",
  val userId: String = "",
  val guideKey: String = "",
  val title: String = "",
  val category: String = ContentCategory.UPDATE.name,
  val sourceName: String = "",
  val summary: String = "",
  val videoUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RemixPreset(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val platform: String = SocialPlatform.YOUTUBE_SHORTS.name,
  val aspectRatio: String = VideoAspectRatio.RATIO_9_16.name,
  val captionMode: String = CaptionRemovalMode.REMOVE_BLUR_MASK.name,
  val watermarkMode: String = WatermarkMode.REMOVED.name,
  val watermarkHandle: String = "",
  val watermarkPosition: String = WatermarkPosition.BOTTOM_RIGHT.name,
  val voiceoverMixPercent: Long = 90L,
  val originalAudioPercent: Long = 25L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ScheduledPost(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val caption: String = "",
  val hashtags: String = "",
  val platforms: List<String> = listOf(SocialPlatform.YOUTUBE_SHORTS.name),
  val aspectRatio: String = VideoAspectRatio.RATIO_9_16.name,
  val scheduledAtMillis: Long = 0L,
  val status: String = PostStatus.SCHEDULED.name,
  val hasVoiceoverRemix: Boolean = false,
  val captionsRemoved: Boolean = true,
  val watermarkHandle: String = "",
  val localVideoUri: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class IntelItem(
  val guideKey: String,
  val title: String,
  val category: ContentCategory,
  val sourceName: String,
  val publishedLabel: String,
  val summary: String,
  val fullNotes: List<String>,
  val suggestedHook: String,
  val suggestedHashtags: String,
  val videoUrl: String? = null,
  val thumbnailUrl: String? = null,
  val isLiveFeed: Boolean = false,
)

data class VideoEditConfig(
  val sourceUri: String? = null,
  val sourceTitle: String = "No clip selected",
  val durationMs: Long = 10_000L,
  val trimStartMs: Long = 0L,
  val trimEndMs: Long = 10_000L,
  val playbackSpeed: Float = 1.0f,
  val aspectRatio: VideoAspectRatio = VideoAspectRatio.RATIO_9_16,
  val fillCropFrame: Boolean = true,
  val showSafeZones: Boolean = true,
  val captionMode: CaptionRemovalMode = CaptionRemovalMode.REMOVE_BLUR_MASK,
  val captionMaskYPercent: Float = 0.78f,
  val captionMaskHeightPercent: Float = 0.16f,
  val watermarkMode: WatermarkMode = WatermarkMode.REMOVED,
  val watermarkHandle: String = "@ViceCreator",
  val watermarkPosition: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
  val watermarkOpacity: Float = 0.85f,
  val hookOverlayText: String = "NEW GTA UPDATE BREAKDOWN",
  val voiceoverUri: String? = null,
  val voiceoverLabel: String = "No voiceover recorded",
  val muteOriginalAudio: Boolean = false,
  val originalAudioPercent: Int = 35,
  val voiceoverMixPercent: Int = 95,
)
