package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CaptionRemovalMode
import com.example.model.ContentCategory
import com.example.model.IntelItem
import com.example.model.PostStatus
import com.example.model.RemixPreset
import com.example.model.SavedGuide
import com.example.model.ScheduledPost
import com.example.model.SocialPlatform
import com.example.model.VideoAspectRatio
import com.example.model.WatermarkMode
import com.example.model.WatermarkPosition
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ViceFirestoreRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun observeSavedGuides(userId: String): Flow<List<SavedGuide>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/saved_guides"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("saved_guides")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SavedGuide::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeRemixPresets(userId: String): Flow<List<RemixPreset>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/remix_presets"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("remix_presets")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            RemixPreset::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeScheduledPosts(userId: String): Flow<List<ScheduledPost>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/scheduled_posts"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("scheduled_posts")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ScheduledPost::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun saveGuide(item: IntelItem): Result<Unit> {
    val safeDocId = item.guideKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_guides/$safeDocId"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("saved_guides").document(safeDocId)
      path = docRef.path
      val payload =
        mapOf(
          "userId" to uid,
          "guideKey" to item.guideKey.take(120),
          "title" to item.title.take(160).ifBlank { "GTA Intel" },
          "category" to item.category.name,
          "sourceName" to item.sourceName.take(80).ifBlank { "Vice Studio" },
          "summary" to item.summary.take(500),
          "videoUrl" to item.videoUrl?.take(300),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteSavedGuide(guideId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_guides/$guideId"
    return try {
      val uid = requireUserId()
      require(guideId.isNotBlank())
      val docRef = db.collection("users").document(uid).collection("saved_guides").document(guideId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveRemixPreset(
    name: String,
    platform: SocialPlatform,
    aspectRatio: VideoAspectRatio,
    captionMode: CaptionRemovalMode,
    watermarkMode: WatermarkMode,
    watermarkHandle: String,
    watermarkPosition: WatermarkPosition,
    voiceoverMixPercent: Int,
    originalAudioPercent: Int,
  ): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/remix_presets"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("remix_presets").document()
      path = docRef.path
      val payload =
        mapOf(
          "userId" to uid,
          "name" to name.trim().take(80).ifBlank { "Creator Preset" },
          "platform" to platform.name,
          "aspectRatio" to aspectRatio.name,
          "captionMode" to captionMode.name,
          "watermarkMode" to watermarkMode.name,
          "watermarkHandle" to watermarkHandle.trim().take(40),
          "watermarkPosition" to watermarkPosition.name,
          "voiceoverMixPercent" to voiceoverMixPercent.coerceIn(0, 100),
          "originalAudioPercent" to originalAudioPercent.coerceIn(0, 100),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteRemixPreset(presetId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/remix_presets/$presetId"
    return try {
      val uid = requireUserId()
      require(presetId.isNotBlank())
      val docRef = db.collection("users").document(uid).collection("remix_presets").document(presetId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createScheduledPost(
    title: String,
    caption: String,
    hashtags: String,
    platforms: List<SocialPlatform>,
    aspectRatio: VideoAspectRatio,
    scheduledAtMillis: Long,
    status: PostStatus,
    hasVoiceoverRemix: Boolean,
    captionsRemoved: Boolean,
    watermarkHandle: String,
    localVideoUri: String?,
  ): Result<String> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scheduled_posts"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("scheduled_posts").document()
      path = docRef.path
      val validPlatforms =
        platforms.ifEmpty { listOf(SocialPlatform.YOUTUBE_SHORTS) }.take(5).map { it.name }
      val payload =
        mapOf(
          "userId" to uid,
          "title" to title.trim().take(120).ifBlank { "GTA Remix Drop" },
          "caption" to caption.trim().take(600),
          "hashtags" to hashtags.trim().take(300),
          "platforms" to validPlatforms,
          "aspectRatio" to aspectRatio.name,
          "scheduledAtMillis" to scheduledAtMillis.coerceAtLeast(1L),
          "status" to status.name,
          "hasVoiceoverRemix" to hasVoiceoverRemix,
          "captionsRemoved" to captionsRemoved,
          "watermarkHandle" to watermarkHandle.trim().take(40),
          "localVideoUri" to localVideoUri?.take(500),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateScheduledPostStatus(postId: String, status: PostStatus): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scheduled_posts/$postId"
    return try {
      val uid = requireUserId()
      require(postId.isNotBlank())
      val docRef = db.collection("users").document(uid).collection("scheduled_posts").document(postId)
      path = docRef.path
      docRef
        .update(
          mapOf(
            "status" to status.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteScheduledPost(postId: String): Result<Unit> {
    var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scheduled_posts/$postId"
    return try {
      val uid = requireUserId()
      require(postId.isNotBlank())
      val docRef = db.collection("users").document(uid).collection("scheduled_posts").document(postId)
      path = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }
}
