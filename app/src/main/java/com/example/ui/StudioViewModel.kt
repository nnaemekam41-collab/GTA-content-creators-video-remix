package com.example.ui

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GtaIntelRepository
import com.example.data.ViceFirestoreRepository
import com.example.media.SampleClipGenerator
import com.example.media.VideoRemixExporter
import com.example.media.VoiceoverPersona
import com.example.media.VoiceoverRecorder
import com.example.media.VoiceoverTtsSynthesizer
import com.example.model.CaptionRemovalMode
import com.example.model.ContentCategory
import com.example.model.IntelItem
import com.example.model.PostStatus
import com.example.model.RemixPreset
import com.example.model.SavedGuide
import com.example.model.ScheduledPost
import com.example.model.SocialPlatform
import com.example.model.VideoAspectRatio
import com.example.model.VideoEditConfig
import com.example.model.WatermarkMode
import com.example.model.WatermarkPosition
import com.example.scheduler.ScheduledPostWorker
import com.example.scheduler.SocialShareHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

enum class StudioTab {
  INTEL,
  STUDIO,
  SCHEDULER,
  VAULT,
}

data class ExportProgressState(
  val isExporting: Boolean = false,
  val progressPercent: Int = 0,
  val exportedFilePath: String? = null,
  val gallerySaved: Boolean = false,
  val errorMessage: String? = null,
)

data class SchedulerDraftState(
  val title: String = "GTA Online Weekly Money Route",
  val caption: String = "Full breakdown with clean voiceover remix. Drop a follow for daily GTA intel!",
  val hashtags: String = "#GTAOnline #GTAVI #GTAShorts #TikTokGaming #Reels",
  val selectedPlatforms: Set<SocialPlatform> =
    setOf(SocialPlatform.YOUTUBE_SHORTS, SocialPlatform.TIKTOK, SocialPlatform.INSTAGRAM_REELS),
  val scheduledAtMillis: Long = System.currentTimeMillis() + 3_600_000L,
  val attachedVideoPath: String? = null,
)

class StudioViewModel(
  private val firestoreRepo: ViceFirestoreRepository,
  private val intelRepo: GtaIntelRepository,
  private val appContext: Context,
  private val currentUserId: String,
) : ViewModel() {

  private val exporter = VideoRemixExporter(appContext)
  private val voiceRecorder = VoiceoverRecorder(appContext)
  private val ttsSynthesizer = VoiceoverTtsSynthesizer(appContext)

  private val _activeTab = MutableStateFlow(StudioTab.INTEL)
  val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

  private val _intelItems = MutableStateFlow<List<IntelItem>>(emptyList())
  val intelItems: StateFlow<List<IntelItem>> = _intelItems.asStateFlow()

  private val _intelLoading = MutableStateFlow(true)
  val intelLoading: StateFlow<Boolean> = _intelLoading.asStateFlow()

  private val _selectedCategory = MutableStateFlow<ContentCategory?>(null)
  val selectedCategory: StateFlow<ContentCategory?> = _selectedCategory.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _editConfig = MutableStateFlow(VideoEditConfig())
  val editConfig: StateFlow<VideoEditConfig> = _editConfig.asStateFlow()

  private val _isGeneratingSample = MutableStateFlow(false)
  val isGeneratingSample: StateFlow<Boolean> = _isGeneratingSample.asStateFlow()

  private val _isRecordingVoiceover = MutableStateFlow(false)
  val isRecordingVoiceover: StateFlow<Boolean> = _isRecordingVoiceover.asStateFlow()

  private val _recordingDurationMs = MutableStateFlow(0L)
  val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

  private val _recordingAmplitude = MutableStateFlow(0f)
  val recordingAmplitude: StateFlow<Float> = _recordingAmplitude.asStateFlow()

  private val _isSynthesizingVoiceover = MutableStateFlow(false)
  val isSynthesizingVoiceover: StateFlow<Boolean> = _isSynthesizingVoiceover.asStateFlow()

  private val _exportState = MutableStateFlow(ExportProgressState())
  val exportState: StateFlow<ExportProgressState> = _exportState.asStateFlow()

  private val _schedulerDraft = MutableStateFlow(SchedulerDraftState())
  val schedulerDraft: StateFlow<SchedulerDraftState> = _schedulerDraft.asStateFlow()

  private val _bannerMessage = MutableStateFlow<String?>(null)
  val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

  private var recordingMeterJob: Job? = null

  val savedGuidesState: StateFlow<UiState<List<SavedGuide>>> =
    firestoreRepo
      .observeSavedGuides(currentUserId)
      .map<List<SavedGuide>, UiState<List<SavedGuide>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing saved guides", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load saved guides"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val remixPresetsState: StateFlow<UiState<List<RemixPreset>>> =
    firestoreRepo
      .observeRemixPresets(currentUserId)
      .map<List<RemixPreset>, UiState<List<RemixPreset>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing remix presets", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load remix presets"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  val scheduledPostsState: StateFlow<UiState<List<ScheduledPost>>> =
    firestoreRepo
      .observeScheduledPosts(currentUserId)
      .map<List<ScheduledPost>, UiState<List<ScheduledPost>>> { list ->
        UiState.Success(list.sortedBy { it.scheduledAtMillis })
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing scheduled posts", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to load scheduled posts"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  init {
    refreshIntelFeed()
  }

  fun selectTab(tab: StudioTab) {
    _activeTab.value = tab
  }

  fun clearBanner() {
    _bannerMessage.value = null
  }

  fun showMessage(message: String) {
    _bannerMessage.value = message
  }

  fun setCategoryFilter(category: ContentCategory?) {
    _selectedCategory.value = category
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun refreshIntelFeed() {
    viewModelScope.launch {
      _intelLoading.value = true
      try {
        _intelItems.value = intelRepo.loadIntelFeed()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _bannerMessage.value = "Intel refresh note: ${e.localizedMessage ?: "showing cached guides"}"
      } finally {
        _intelLoading.value = false
      }
    }
  }

  fun toggleBookmark(item: IntelItem, existingSaved: SavedGuide?) {
    viewModelScope.launch {
      val result =
        if (existingSaved != null) {
          firestoreRepo.deleteSavedGuide(existingSaved.id)
        } else {
          firestoreRepo.saveGuide(item)
        }
      result.onSuccess {
        _bannerMessage.value =
          if (existingSaved != null) "Removed from Saved Vault" else "Saved to Cloud Vault"
      }.onFailure { err ->
        _bannerMessage.value = err.localizedMessage ?: "Cloud save failed"
      }
    }
  }

  fun deleteSavedGuide(guideId: String) {
    viewModelScope.launch {
      firestoreRepo.deleteSavedGuide(guideId).onSuccess {
        _bannerMessage.value = "Removed from Saved Vault"
      }.onFailure { err ->
        _bannerMessage.value = err.localizedMessage ?: "Delete failed"
      }
    }
  }

  fun sendIntelToStudio(item: IntelItem) {
    _editConfig.update {
      it.copy(
        hookOverlayText = item.suggestedHook.take(48),
        captionMode = CaptionRemovalMode.REMOVE_BLUR_MASK,
      )
    }
    _schedulerDraft.update {
      it.copy(
        title = item.title.take(100),
        caption = item.summary.take(300),
        hashtags = item.suggestedHashtags,
      )
    }
    _activeTab.value = StudioTab.STUDIO
    _bannerMessage.value = "Loaded hook & hashtags into Studio. Pick or upload your clip!"
  }

  fun loadUploadedVideoUri(uri: Uri) {
    viewModelScope.launch {
      val (title, durationMs) =
        withContext(Dispatchers.IO) {
          val name = queryDisplayName(uri) ?: "Uploaded Gameplay Clip"
          val duration = readDurationMs(uri).coerceAtLeast(1_500L)
          name to duration
        }
      _editConfig.update {
        it.copy(
          sourceUri = uri.toString(),
          sourceTitle = title,
          durationMs = durationMs,
          trimStartMs = 0L,
          trimEndMs = durationMs,
        )
      }
      _exportState.value = ExportProgressState()
      _bannerMessage.value = "Video uploaded: $title"
    }
  }

  fun loadDemoClip() {
    viewModelScope.launch {
      _isGeneratingSample.value = true
      try {
        val file = SampleClipGenerator.ensureSampleClip(appContext)
        val uri = Uri.fromFile(file)
        val duration = withContext(Dispatchers.IO) { readDurationMs(uri).coerceAtLeast(6_000L) }
        _editConfig.update {
          it.copy(
            sourceUri = uri.toString(),
            sourceTitle = "GTA Vice Demo Clip (6s)",
            durationMs = duration,
            trimStartMs = 0L,
            trimEndMs = duration,
          )
        }
        _exportState.value = ExportProgressState()
        _bannerMessage.value = "Demo GTA clip loaded with sample caption bar & watermark to test removal."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _bannerMessage.value = "Failed to generate demo clip: ${e.localizedMessage}"
      } finally {
        _isGeneratingSample.value = false
      }
    }
  }

  fun updateEditConfig(transform: (VideoEditConfig) -> VideoEditConfig) {
    _editConfig.update(transform)
  }

  fun applyAutoRemixDefaults() {
    _editConfig.update {
      it.copy(
        aspectRatio = VideoAspectRatio.RATIO_9_16,
        fillCropFrame = true,
        captionMode = CaptionRemovalMode.REMOVE_BLUR_MASK,
        watermarkMode = WatermarkMode.REMOVED,
        muteOriginalAudio = true,
        originalAudioPercent = 0,
        voiceoverMixPercent = 100,
      )
    }
    _bannerMessage.value = "Auto-Remix profile active: 9:16 + Captions Masked + Watermark Removed + Voiceover Replace"
  }

  fun startMicRecording() {
    try {
      voiceRecorder.startRecording()
      _isRecordingVoiceover.value = true
      _recordingDurationMs.value = 0L
      recordingMeterJob?.cancel()
      recordingMeterJob =
        viewModelScope.launch {
          while (isActive && _isRecordingVoiceover.value) {
            _recordingDurationMs.value = voiceRecorder.currentDurationMs()
            _recordingAmplitude.value = voiceRecorder.currentNormalizedAmplitude()
            delay(80L)
          }
        }
    } catch (e: Exception) {
      _isRecordingVoiceover.value = false
      _bannerMessage.value = "Microphone error: ${e.localizedMessage ?: "unable to start"}"
    }
  }

  fun stopMicRecording() {
    recordingMeterJob?.cancel()
    _isRecordingVoiceover.value = false
    _recordingAmplitude.value = 0f
    val file = voiceRecorder.stopRecording()
    if (file != null) {
      val secs = (_recordingDurationMs.value / 1000f).coerceAtLeast(0.5f)
      _editConfig.update {
        it.copy(
          voiceoverUri = Uri.fromFile(file).toString(),
          voiceoverLabel = "Mic Voiceover (${String.format("%.1fs", secs)})",
        )
      }
      _bannerMessage.value = "Voiceover recorded and attached to remix!"
    } else {
      _bannerMessage.value = "Recording too short or empty."
    }
  }

  fun attachAudioFileUri(uri: Uri) {
    viewModelScope.launch {
      val name = withContext(Dispatchers.IO) { queryDisplayName(uri) ?: "Custom Audio Track" }
      _editConfig.update {
        it.copy(
          voiceoverUri = uri.toString(),
          voiceoverLabel = "Audio: $name",
        )
      }
      _bannerMessage.value = "Voiceover audio attached: $name"
    }
  }

  fun generateNarratorVoiceover(script: String, persona: VoiceoverPersona) {
    viewModelScope.launch {
      _isSynthesizingVoiceover.value = true
      try {
        val file = ttsSynthesizer.synthesizeVoiceover(script, persona)
        _editConfig.update {
          it.copy(
            voiceoverUri = Uri.fromFile(file).toString(),
            voiceoverLabel = "${persona.label} Voiceover",
          )
        }
        _bannerMessage.value = "${persona.label} voiceover synthesized and synced!"
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _bannerMessage.value = e.localizedMessage ?: "Voiceover generation failed"
      } finally {
        _isSynthesizingVoiceover.value = false
      }
    }
  }

  fun clearVoiceover() {
    _editConfig.update {
      it.copy(
        voiceoverUri = null,
        voiceoverLabel = "No voiceover recorded",
      )
    }
  }

  fun exportRemixedVideo(saveToGallery: Boolean = true) {
    val current = _editConfig.value
    if (current.sourceUri.isNullOrBlank()) {
      _bannerMessage.value = "Upload or load a video clip first."
      return
    }
    viewModelScope.launch {
      _exportState.value = ExportProgressState(isExporting = true, progressPercent = 2)
      try {
        val outFile: File =
          exporter.exportRemix(current) { pct ->
            _exportState.update { it.copy(progressPercent = pct) }
          }
        val galleryUri = if (saveToGallery) exporter.saveExportToGallery(outFile) else null
        _exportState.value =
          ExportProgressState(
            isExporting = false,
            progressPercent = 100,
            exportedFilePath = outFile.absolutePath,
            gallerySaved = galleryUri != null,
          )
        _schedulerDraft.update { it.copy(attachedVideoPath = outFile.absolutePath) }
        _bannerMessage.value =
          if (galleryUri != null) {
            "Remixed MP4 exported & saved to Movies/ViceStudio!"
          } else {
            "Remixed MP4 exported and ready to schedule or share!"
          }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Export failed", e)
        _exportState.value =
          ExportProgressState(
            isExporting = false,
            progressPercent = 0,
            errorMessage = e.localizedMessage ?: "Video export failed",
          )
      }
    }
  }

  fun sendExportToScheduler() {
    val exportedPath = _exportState.value.exportedFilePath ?: _editConfig.value.sourceUri
    _schedulerDraft.update { it.copy(attachedVideoPath = exportedPath) }
    _activeTab.value = StudioTab.SCHEDULER
  }

  fun saveCurrentPreset(presetName: String, platform: SocialPlatform) {
    val cfg = _editConfig.value
    viewModelScope.launch {
      firestoreRepo
        .saveRemixPreset(
          name = presetName,
          platform = platform,
          aspectRatio = cfg.aspectRatio,
          captionMode = cfg.captionMode,
          watermarkMode = cfg.watermarkMode,
          watermarkHandle = cfg.watermarkHandle,
          watermarkPosition = cfg.watermarkPosition,
          voiceoverMixPercent = cfg.voiceoverMixPercent,
          originalAudioPercent = if (cfg.muteOriginalAudio) 0 else cfg.originalAudioPercent,
        )
        .onSuccess { _bannerMessage.value = "Remix preset saved to Cloud Vault!" }
        .onFailure { err -> _bannerMessage.value = err.localizedMessage ?: "Preset save failed" }
    }
  }

  fun applyRemixPreset(preset: RemixPreset) {
    _editConfig.update {
      it.copy(
        aspectRatio = VideoAspectRatio.safeValueOf(preset.aspectRatio),
        captionMode = CaptionRemovalMode.safeValueOf(preset.captionMode),
        watermarkMode = WatermarkMode.safeValueOf(preset.watermarkMode),
        watermarkHandle = preset.watermarkHandle,
        watermarkPosition = WatermarkPosition.safeValueOf(preset.watermarkPosition),
        voiceoverMixPercent = preset.voiceoverMixPercent.toInt().coerceIn(0, 100),
        originalAudioPercent = preset.originalAudioPercent.toInt().coerceIn(0, 100),
        muteOriginalAudio = preset.originalAudioPercent <= 0L,
      )
    }
    _activeTab.value = StudioTab.STUDIO
    _bannerMessage.value = "Applied preset: ${preset.name}"
  }

  fun deleteRemixPreset(presetId: String) {
    viewModelScope.launch {
      firestoreRepo.deleteRemixPreset(presetId).onFailure {
        _bannerMessage.value = it.localizedMessage ?: "Delete failed"
      }
    }
  }

  fun updateSchedulerDraft(transform: (SchedulerDraftState) -> SchedulerDraftState) {
    _schedulerDraft.update(transform)
  }

  fun schedulePost() {
    val draft = _schedulerDraft.value
    val cfg = _editConfig.value
    if (draft.title.isBlank()) {
      _bannerMessage.value = "Enter a post title first."
      return
    }
    viewModelScope.launch {
      val platformsList = draft.selectedPlatforms.toList().ifEmpty { listOf(SocialPlatform.YOUTUBE_SHORTS) }
      val result =
        firestoreRepo.createScheduledPost(
          title = draft.title,
          caption = draft.caption,
          hashtags = draft.hashtags,
          platforms = platformsList,
          aspectRatio = cfg.aspectRatio,
          scheduledAtMillis = draft.scheduledAtMillis,
          status = PostStatus.SCHEDULED,
          hasVoiceoverRemix = !cfg.voiceoverUri.isNullOrBlank(),
          captionsRemoved = cfg.captionMode != CaptionRemovalMode.KEEP_CLEAN,
          watermarkHandle = if (cfg.watermarkMode == WatermarkMode.REMOVED) "" else cfg.watermarkHandle,
          localVideoUri = draft.attachedVideoPath ?: cfg.sourceUri,
        )
      result.onSuccess { postId ->
        ScheduledPostWorker.scheduleReminder(
          context = appContext,
          postId = postId,
          title = draft.title,
          platformsSummary = platformsList.joinToString(" · ") { it.shortTag },
          scheduledAtMillis = draft.scheduledAtMillis,
        )
        _bannerMessage.value = "Scheduled! Notification reminder armed & synced to Cloud."
      }.onFailure { err ->
        _bannerMessage.value = err.localizedMessage ?: "Failed to schedule post"
      }
    }
  }

  fun publishDraftNow(targetPlatform: SocialPlatform? = null) {
    val draft = _schedulerDraft.value
    val cfg = _editConfig.value
    val videoPath = draft.attachedVideoPath ?: _exportState.value.exportedFilePath ?: cfg.sourceUri
    val shared =
      SocialShareHelper.shareVideoToPlatform(
        context = appContext,
        videoUriOrPath = videoPath,
        title = draft.title,
        caption = draft.caption,
        hashtags = draft.hashtags,
        targetPlatform = targetPlatform ?: draft.selectedPlatforms.firstOrNull(),
      )
    viewModelScope.launch {
      val platformsList =
        if (targetPlatform != null) listOf(targetPlatform)
        else draft.selectedPlatforms.toList().ifEmpty { listOf(SocialPlatform.YOUTUBE_SHORTS) }
      firestoreRepo.createScheduledPost(
        title = draft.title,
        caption = draft.caption,
        hashtags = draft.hashtags,
        platforms = platformsList,
        aspectRatio = cfg.aspectRatio,
        scheduledAtMillis = System.currentTimeMillis(),
        status = PostStatus.PUBLISHED,
        hasVoiceoverRemix = !cfg.voiceoverUri.isNullOrBlank(),
        captionsRemoved = cfg.captionMode != CaptionRemovalMode.KEEP_CLEAN,
        watermarkHandle = if (cfg.watermarkMode == WatermarkMode.REMOVED) "" else cfg.watermarkHandle,
        localVideoUri = videoPath,
      )
      _bannerMessage.value =
        if (shared) {
          "Caption copied & share sheet opened! Post logged as Published."
        } else {
          "Caption copied to clipboard & post logged."
        }
    }
  }

  fun shareExistingScheduledPost(post: ScheduledPost, targetPlatform: SocialPlatform? = null) {
    val firstPlatform =
      targetPlatform
        ?: post.platforms.firstOrNull()?.let { SocialPlatform.safeValueOf(it) }
    SocialShareHelper.shareVideoToPlatform(
      context = appContext,
      videoUriOrPath = post.localVideoUri,
      title = post.title,
      caption = post.caption,
      hashtags = post.hashtags,
      targetPlatform = firstPlatform,
    )
    if (post.status != PostStatus.PUBLISHED.name) {
      viewModelScope.launch {
        firestoreRepo.updateScheduledPostStatus(post.id, PostStatus.PUBLISHED)
        ScheduledPostWorker.cancelReminder(appContext, post.id)
      }
    }
    _bannerMessage.value = "Caption copied & share dialog launched!"
  }

  fun deleteScheduledPost(postId: String) {
    viewModelScope.launch {
      ScheduledPostWorker.cancelReminder(appContext, postId)
      firestoreRepo.deleteScheduledPost(postId).onFailure {
        _bannerMessage.value = it.localizedMessage ?: "Delete failed"
      }
    }
  }

  private fun queryDisplayName(uri: Uri): String? {
    return try {
      appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else {
          null
        }
      }
    } catch (_: Exception) {
      uri.lastPathSegment
    }
  }

  private fun readDurationMs(uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(appContext, uri)
      val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
      durStr?.toLongOrNull() ?: 10_000L
    } catch (_: Exception) {
      10_000L
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    recordingMeterJob?.cancel()
    voiceRecorder.release()
  }

  private companion object {
    const val TAG = "StudioViewModel"
  }
}
