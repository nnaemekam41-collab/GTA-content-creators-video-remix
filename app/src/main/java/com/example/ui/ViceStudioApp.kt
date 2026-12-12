package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.ScheduleSend
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.GtaIntelRepository
import com.example.data.ViceFirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun ViceStudioApp(
  initialTab: StudioTab? = null,
  auth: FirebaseAuth = Firebase.auth,
) {
  val currentUser by
    auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    key(user.uid) {
      AuthenticatedStudioShell(
        currentUser = user,
        initialTab = initialTab,
      )
    }
  }
}

private data class NavDestination(
  val tab: StudioTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
)

@Composable
private fun AuthenticatedStudioShell(
  currentUser: FirebaseUser,
  initialTab: StudioTab?,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val snackbarHostState = remember { SnackbarHostState() }

  val viewModel: StudioViewModel =
    viewModel(
      key = currentUser.uid,
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            StudioViewModel(
              firestoreRepo = ViceFirestoreRepository(db),
              intelRepo = GtaIntelRepository(),
              appContext = app,
              currentUserId = currentUser.uid,
            )
          }
        },
    )

  LaunchedEffect(initialTab) {
    if (initialTab != null) {
      viewModel.selectTab(initialTab)
    }
  }

  val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
  val intelItems by viewModel.intelItems.collectAsStateWithLifecycle()
  val intelLoading by viewModel.intelLoading.collectAsStateWithLifecycle()
  val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val editConfig by viewModel.editConfig.collectAsStateWithLifecycle()
  val isGeneratingDemo by viewModel.isGeneratingSample.collectAsStateWithLifecycle()
  val isRecordingVo by viewModel.isRecordingVoiceover.collectAsStateWithLifecycle()
  val recordingDurationMs by viewModel.recordingDurationMs.collectAsStateWithLifecycle()
  val recordingAmplitude by viewModel.recordingAmplitude.collectAsStateWithLifecycle()
  val isSynthesizingVo by viewModel.isSynthesizingVoiceover.collectAsStateWithLifecycle()
  val exportState by viewModel.exportState.collectAsStateWithLifecycle()
  val schedulerDraft by viewModel.schedulerDraft.collectAsStateWithLifecycle()
  val savedGuidesState by viewModel.savedGuidesState.collectAsStateWithLifecycle()
  val presetsState by viewModel.remixPresetsState.collectAsStateWithLifecycle()
  val postsState by viewModel.scheduledPostsState.collectAsStateWithLifecycle()
  val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

  LaunchedEffect(bannerMessage) {
    val msg = bannerMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearBanner()
    }
  }

  // Ensure Android Back from secondary tabs returns to Intel home tab cleanly
  BackHandler(enabled = activeTab != StudioTab.INTEL) {
    viewModel.selectTab(StudioTab.INTEL)
  }

  val destinations = remember {
    listOf(
      NavDestination(StudioTab.INTEL, R.string.tab_intel, Icons.Rounded.Newspaper, Icons.Outlined.Newspaper, "nav_intel"),
      NavDestination(StudioTab.STUDIO, R.string.tab_studio, Icons.Rounded.MovieFilter, Icons.Outlined.MovieFilter, "nav_studio"),
      NavDestination(StudioTab.SCHEDULER, R.string.tab_scheduler, Icons.Rounded.ScheduleSend, Icons.Outlined.ScheduleSend, "nav_scheduler"),
      NavDestination(StudioTab.VAULT, R.string.tab_vault, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_vault"),
    )
  }

  val savedGuides = (savedGuidesState as? UiState.Success)?.data ?: emptyList()

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.statusBars,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            destinations.forEach { dest ->
              val selected = activeTab == dest.tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag(dest.tag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding),
      ) {
        if (useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
          ) {
            destinations.forEach { dest ->
              val selected = activeTab == dest.tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag(dest.tag),
              )
            }
          }
        }

        Box(modifier = Modifier.fillMaxSize()) {
          when (activeTab) {
            StudioTab.INTEL ->
              IntelScreen(
                intelItems = intelItems,
                isLoading = intelLoading,
                selectedCategory = selectedCategory,
                searchQuery = searchQuery,
                savedGuides = savedGuides,
                onCategorySelected = viewModel::setCategoryFilter,
                onSearchChanged = viewModel::setSearchQuery,
                onRefresh = viewModel::refreshIntelFeed,
                onToggleBookmark = viewModel::toggleBookmark,
                onRemixItem = viewModel::sendIntelToStudio,
              )

            StudioTab.STUDIO ->
              StudioScreen(
                config = editConfig,
                isGeneratingDemo = isGeneratingDemo,
                isRecordingVoiceover = isRecordingVo,
                recordingDurationMs = recordingDurationMs,
                recordingAmplitude = recordingAmplitude,
                isSynthesizingVoiceover = isSynthesizingVo,
                exportState = exportState,
                onUploadVideoUri = viewModel::loadUploadedVideoUri,
                onLoadDemoClip = viewModel::loadDemoClip,
                onUpdateConfig = viewModel::updateEditConfig,
                onApplyAutoRemix = viewModel::applyAutoRemixDefaults,
                onStartRecording = viewModel::startMicRecording,
                onStopRecording = viewModel::stopMicRecording,
                onAttachAudioUri = viewModel::attachAudioFileUri,
                onSynthesizeVoiceover = viewModel::generateNarratorVoiceover,
                onClearVoiceover = viewModel::clearVoiceover,
                onExportVideo = { viewModel.exportRemixedVideo(saveToGallery = true) },
                onSendToScheduler = viewModel::sendExportToScheduler,
                onSavePreset = viewModel::saveCurrentPreset,
                onNotifyMessage = viewModel::showMessage,
              )

            StudioTab.SCHEDULER ->
              SchedulerScreen(
                draft = schedulerDraft,
                postsState = postsState,
                onUpdateDraft = viewModel::updateSchedulerDraft,
                onSchedulePost = viewModel::schedulePost,
                onPublishNow = viewModel::publishDraftNow,
                onShareExistingPost = viewModel::shareExistingScheduledPost,
                onDeletePost = viewModel::deleteScheduledPost,
              )

            StudioTab.VAULT ->
              VaultScreen(
                userDisplayName = currentUser.displayName.orEmpty(),
                userEmail = currentUser.email.orEmpty(),
                savedGuidesState = savedGuidesState,
                presetsState = presetsState,
                onApplyPreset = viewModel::applyRemixPreset,
                onDeletePreset = viewModel::deleteRemixPreset,
                onDeleteGuide = viewModel::deleteSavedGuide,
                onSignOut = {
                  signOutUser(credentialManager = credentialManager, scope = scope)
                },
              )
          }
        }
      }
    }
  }
}
