package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class LumigramRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: (error as? Exception)
            if (root != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(root, op, path)
            }
            throw error
        }

    // --- OBSERVERS (100% aligned with firestore.rules filters) ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("profiles").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(OperationType.GET, "profiles/$userId", uid)
        )
    }

    fun observeAllProfiles(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("profiles")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .logFirestoreErrors(OperationType.LIST, "profiles", uid)
        )
    }

    fun observePrivateAccount(userId: String): Flow<PrivateAccount?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId).collection("private").document("account")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(OperationType.GET, "users/$userId/private/account", uid)
        )
    }

    fun observePosts(): Flow<List<Post>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "posts", uid)
        )
    }

    fun observeStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "stories", uid)
        )
    }

    fun observeComments(postId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("posts").document(postId).collection("comments")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "posts/$postId/comments", uid)
        )
    }

    fun observeLikedPostIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId).collection("likedPosts")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/likedPosts", uid)
        )
    }

    fun observeSavedPostIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId).collection("saved")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/saved", uid)
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId).collection("following")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/following", uid)
        )
    }

    fun observeNotifications(userId: String): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "users/$userId/notifications", uid)
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "conversations", uid)
        )
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "conversations/$conversationId/messages", uid)
        )
    }

    fun conversationIdFor(uidA: String, uidB: String): String =
        if (uidA == uidB) uidA else listOf(uidA, uidB).sorted().joinToString("_")

    private fun participantsFor(uidA: String, uidB: String): List<String> =
        if (uidA == uidB) listOf(uidA) else listOf(uidA, uidB).sorted()

    // --- BOOTSTRAP & STARTER CONTENT ---

    suspend fun ensureAccountReady(): Result<Unit> {
        var path = "profiles"
        return try {
            val user = auth.currentUser ?: error("User not signed in")
            val uid = user.uid
            val profileRef = db.collection("profiles").document(uid)
            val accountRef = db.collection("users").document(uid).collection("private").document("account")

            path = profileRef.path
            val profileSnap = profileRef.get().await()
            val sanitizedHandle = buildHandle(user.displayName, user.email, uid)
            val cleanDisplay = (user.displayName ?: sanitizedHandle).take(60).ifBlank { "Creator" }
            val avatarUrl = user.photoUrl?.toString()?.takeIf { it.startsWith("https://") && it.length <= 500 }

            if (!profileSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "username" to sanitizedHandle,
                    "displayName" to cleanDisplay,
                    "bio" to "Visual storyteller sharing daily moments.",
                    "avatarKey" to "preset_sunset",
                    "avatarUrl" to avatarUrl,
                    "visibility" to "public",
                    "postsCount" to 0L,
                    "followersCount" to 12L,
                    "followingCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                profileRef.set(payload).await()
            }

            path = accountRef.path
            val accountSnap = accountRef.get().await()
            var needsSeed = false
            if (!accountSnap.exists()) {
                val accountPayload = mapOf(
                    "userId" to uid,
                    "email" to user.email?.take(160),
                    "darkMode" to "system",
                    "notificationsEnabled" to true,
                    "seededStarterFeed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                accountRef.set(accountPayload).await()
                needsSeed = true
            } else if (accountSnap.getBoolean("seededStarterFeed") != true) {
                needsSeed = true
            }

            if (needsSeed) {
                seedStarterContent(uid, sanitizedHandle, cleanDisplay, avatarUrl)
                accountRef.update(
                    mapOf(
                        "seededStarterFeed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterContent(
        uid: String,
        handle: String,
        displayName: String,
        avatarUrl: String?
    ) {
        val batch = db.batch()
        val starters = listOf(
            Triple("preset_sunset", "Amalfi Coast", "Golden hour along the limestone cliffs. Nothing beats salt air and amber skies. #travel #goldenhour #coast"),
            Triple("preset_coffee", "Milan, Italy", "Slow Sunday pour-over and warm pastry shadows before the city wakes up. #coffee #morning #minimal"),
            Triple("preset_city", "Gion, Kyoto", "Lantern glow reflecting across wet cobblestones after an evening drizzle. #kyoto #street #twilight"),
            Triple("preset_studio", "Kew Conservatory", "Quiet afternoon beneath curved white glass and endless terracotta greens. #architecture #botanical #film")
        )
        starters.forEachIndexed { index, (mediaKey, location, caption) ->
            val postRef = db.collection("posts").document("starter_${uid.take(8)}_$index")
            val filter = when (index) {
                0 -> "Sunset"
                1 -> "Warm"
                2 -> "Film"
                else -> "Original"
            }
            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to handle,
                "authorDisplayName" to displayName,
                "authorAvatarKey" to "preset_sunset",
                "authorAvatarUrl" to avatarUrl,
                "mediaType" to "preset",
                "mediaRef" to mediaKey,
                "caption" to caption,
                "location" to location,
                "filterName" to filter,
                "tags" to extractHashtags(caption),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "visibility" to "public",
                "featured" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(postRef, payload)

            val storyRef = db.collection("stories").document("story_${uid.take(8)}_$index")
            val storyPayload = mapOf(
                "authorId" to uid,
                "authorUsername" to when (index) {
                    0 -> handle
                    1 -> "cafe.journal"
                    2 -> "kyoto.film"
                    else -> "glasshouse"
                },
                "authorAvatarKey" to mediaKey,
                "authorAvatarUrl" to if (index == 0) avatarUrl else null,
                "mediaType" to "preset",
                "mediaRef" to mediaKey,
                "caption" to location,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(storyRef, storyPayload)
        }
        batch.update(
            db.collection("profiles").document(uid),
            mapOf(
                "postsCount" to FieldValue.increment(starters.size.toLong()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    private fun buildHandle(displayName: String?, email: String?, uid: String): String {
        val raw = displayName?.lowercase()?.replace(Regex("[^a-z0-9._]"), "")
            ?.takeIf { it.length >= 3 }
            ?: email?.substringBefore("@")?.lowercase()?.replace(Regex("[^a-z0-9._]"), "")
                ?.takeIf { it.length >= 3 }
            ?: "creator_${uid.take(5).lowercase()}"
        return raw.take(30)
    }

    // --- PROFILE & SETTINGS MUTATIONS ---

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarKey: String
    ): Result<Unit> {
        var path = "profiles"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9._]"), "").take(30)
            val cleanBio = bio.trim().take(200)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            require(cleanUser.length >= 3) { "Username must be at least 3 characters." }

            val ref = db.collection("profiles").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "displayName" to cleanName,
                    "username" to cleanUser,
                    "bio" to cleanBio,
                    "avatarKey" to avatarKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThemeMode(mode: String): Result<Unit> {
        var path = "users/private/account"
        return try {
            val uid = requireUserId()
            val safeMode = if (mode in listOf("system", "light", "dark")) mode else "system"
            val ref = db.collection("users").document(uid).collection("private").document("account")
            path = ref.path
            ref.update(
                mapOf(
                    "darkMode" to safeMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- POSTS MUTATIONS ---

    suspend fun createPost(
        profile: UserProfile,
        mediaType: String,
        mediaRef: String,
        caption: String,
        location: String,
        filterName: String
    ): Result<String> {
        var path = "posts"
        return try {
            val uid = requireUserId()
            val safeMediaType = if (mediaType in listOf("preset", "local", "url")) mediaType else "preset"
            val safeMediaRef = mediaRef.trim().take(600)
            require(safeMediaRef.isNotEmpty()) { "Please select a photo first." }
            val safeCaption = caption.trim().take(1000)
            val safeLocation = location.trim().take(80)
            val safeFilter = filterName.trim().take(30).ifBlank { "Original" }

            val postRef = db.collection("posts").document()
            path = postRef.path
            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to profile.username.ifBlank { "creator" }.take(30),
                "authorDisplayName" to profile.displayName.ifBlank { "Creator" }.take(60),
                "authorAvatarKey" to profile.avatarKey.ifBlank { "preset_sunset" },
                "authorAvatarUrl" to profile.avatarUrl.takeIf { it.startsWith("https://") && it.length <= 500 },
                "mediaType" to safeMediaType,
                "mediaRef" to safeMediaRef,
                "caption" to safeCaption,
                "location" to safeLocation.ifEmpty { null },
                "filterName" to safeFilter,
                "tags" to extractHashtags(safeCaption),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "visibility" to "public",
                "featured" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(postRef, payload)
            batch.update(
                db.collection("profiles").document(uid),
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        profile: UserProfile,
        mediaType: String,
        mediaRef: String,
        caption: String
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val safeMediaRef = mediaRef.trim().take(600)
            require(safeMediaRef.isNotEmpty()) { "Please select a photo for your story." }
            val ref = db.collection("stories").document()
            path = ref.path
            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to profile.username.ifBlank { "creator" }.take(30),
                "authorAvatarKey" to profile.avatarKey.ifBlank { "preset_sunset" },
                "authorAvatarUrl" to profile.avatarUrl.takeIf { it.startsWith("https://") && it.length <= 500 },
                "mediaType" to if (mediaType in listOf("preset", "local", "url")) mediaType else "preset",
                "mediaRef" to safeMediaRef,
                "caption" to caption.trim().take(200).ifEmpty { null },
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePost(
        postId: String,
        caption: String,
        location: String,
        filterName: String
    ): Result<Unit> {
        var path = "posts/$postId"
        return try {
            requireUserId()
            val cleanCaption = caption.trim().take(1000)
            val cleanLocation = location.trim().take(80)
            val ref = db.collection("posts").document(postId)
            path = ref.path
            ref.update(
                mapOf(
                    "caption" to cleanCaption,
                    "location" to cleanLocation,
                    "filterName" to filterName.take(30).ifBlank { "Original" },
                    "tags" to extractHashtags(cleanCaption),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        var path = "posts/$postId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("posts").document(postId)
            val profileRef = db.collection("profiles").document(uid)
            val currentPostsCount = profileRef.get().await().getLong("postsCount") ?: 0L
            path = ref.path
            val batch = db.batch()
            batch.delete(ref)
            if (currentPostsCount > 0L) {
                batch.update(
                    profileRef,
                    mapOf(
                        "postsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- INTERACTIONS (LIKE, SAVE, FOLLOW, COMMENT, NOTIFICATIONS) ---

    suspend fun toggleLike(
        post: Post,
        currentlyLiked: Boolean,
        actorProfile: UserProfile
    ): Result<Unit> {
        val path = "posts/${post.id}"
        return try {
            val uid = requireUserId()
            val likeRef = db.collection("users").document(uid).collection("likedPosts").document(post.id)
            val postRef = db.collection("posts").document(post.id)
            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
                if (post.likesCount > 0L) {
                    batch.update(
                        postRef,
                        mapOf(
                            "likesCount" to FieldValue.increment(-1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifRef = db.collection("users").document(post.authorId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to post.authorId,
                        "actorId" to uid,
                        "actorUsername" to actorProfile.username.ifBlank { "you" }.take(30),
                        "actorAvatarKey" to actorProfile.avatarKey.ifBlank { "preset_sunset" },
                        "type" to "like",
                        "postId" to post.id,
                        "previewText" to "liked your photo",
                        "seen" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSave(postId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/saved/$postId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("saved").document(postId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetProfile: UserProfile,
        currentlyFollowing: Boolean,
        actorProfile: UserProfile
    ): Result<Unit> {
        val path = "profiles/${targetProfile.id}"
        return try {
            val uid = requireUserId()
            if (uid == targetProfile.userId) return Result.success(Unit)
            val followRef = db.collection("users").document(uid)
                .collection("following").document(targetProfile.userId)
            val targetRef = db.collection("profiles").document(targetProfile.userId)
            val myRef = db.collection("profiles").document(uid)
            val batch = db.batch()
            if (currentlyFollowing) {
                batch.delete(followRef)
                if (targetProfile.followersCount > 0L) {
                    batch.update(targetRef, mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
                }
                if (actorProfile.followingCount > 0L) {
                    batch.update(myRef, mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
                }
            } else {
                batch.set(
                    followRef,
                    mapOf(
                        "userId" to uid,
                        "targetUserId" to targetProfile.userId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(targetRef, mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
                batch.update(myRef, mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
                val notifRef = db.collection("users").document(targetProfile.userId)
                    .collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to targetProfile.userId,
                        "actorId" to uid,
                        "actorUsername" to actorProfile.username.ifBlank { "creator" }.take(30),
                        "actorAvatarKey" to actorProfile.avatarKey.ifBlank { "preset_sunset" },
                        "type" to "follow",
                        "previewText" to "started following you",
                        "seen" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(post: Post, text: String, actorProfile: UserProfile): Result<Unit> {
        val path = "posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(500)
            require(clean.isNotEmpty()) { "Comment cannot be empty." }
            val commentRef = db.collection("posts").document(post.id).collection("comments").document()
            val postRef = db.collection("posts").document(post.id)
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorUsername" to actorProfile.username.ifBlank { "creator" }.take(30),
                    "authorAvatarKey" to actorProfile.avatarKey.ifBlank { "preset_sunset" },
                    "authorAvatarUrl" to actorProfile.avatarUrl.takeIf { it.startsWith("https://") && it.length <= 500 },
                    "text" to clean,
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(post.authorId)
                .collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "userId" to post.authorId,
                    "actorId" to uid,
                    "actorUsername" to actorProfile.username.ifBlank { "creator" }.take(30),
                    "actorAvatarKey" to actorProfile.avatarKey.ifBlank { "preset_sunset" },
                    "type" to "comment",
                    "postId" to post.id,
                    "previewText" to clean.take(120),
                    "seen" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(postId: String, commentId: String, currentCount: Long): Result<Unit> {
        val path = "posts/$postId/comments/$commentId"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("posts").document(postId).collection("comments").document(commentId))
            if (currentCount > 0L) {
                batch.update(
                    db.collection("posts").document(postId),
                    mapOf(
                        "commentsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsSeen(items: List<NotificationItem>): Result<Unit> {
        var path = "users/notifications"
        return try {
            val uid = requireUserId()
            val unseen = items.filter { !it.seen }
            if (unseen.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unseen.take(200).forEach { notif ->
                val ref = db.collection("users").document(uid).collection("notifications").document(notif.id)
                path = ref.path
                batch.update(ref, mapOf("seen" to true, "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DIRECT MESSAGES ---

    suspend fun sendMessage(
        targetUserId: String,
        text: String,
        actorProfile: UserProfile,
        sharedPostId: String? = null
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val cleanTarget = targetUserId.trim()
            require(cleanTarget.isNotEmpty() && cleanTarget.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invalid recipient."
            }
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val cleanSharedPostId = sharedPostId?.trim()
                ?.takeIf { it.isNotEmpty() && it.length <= 128 && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }

            val convId = conversationIdFor(uid, cleanTarget)
            val participants = participantsFor(uid, cleanTarget)
            val convRef = db.collection("conversations").document(convId)
            path = convRef.path

            val convExists = db.collection("conversations")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
                .documents
                .any { it.id == convId }

            val msgRef = convRef.collection("messages").document()
            val batch = db.batch()
            if (!convExists) {
                batch.set(
                    convRef,
                    mapOf(
                        "participantIds" to participants,
                        "lastMessageText" to cleanText,
                        "lastMessageSenderId" to uid,
                        "readBy" to listOf(uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to cleanText,
                        "lastMessageSenderId" to uid,
                        "readBy" to listOf(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val msgPayload = mapOf(
                "conversationId" to convId,
                "senderId" to uid,
                "senderUsername" to actorProfile.username.ifBlank { "creator" }.take(30),
                "participantIds" to participants,
                "text" to cleanText,
                "sharedPostId" to cleanSharedPostId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            path = msgRef.path
            batch.set(msgRef, msgPayload)

            batch.commit().await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversation: Conversation): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            if (conversation.id.isBlank() || conversation.readBy.contains(uid)) {
                return Result.success(Unit)
            }
            val updatedReaders = (conversation.readBy + uid)
                .distinct()
                .filter { it in conversation.participantIds }
                .take(2)
            db.collection("conversations").document(conversation.id)
                .update(
                    mapOf(
                        "readBy" to updatedReaders,
                        "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
