package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.Comment
import com.example.data.Conversation
import com.example.data.LumigramRepository
import com.example.data.NotificationItem
import com.example.data.Post
import com.example.data.PrivateAccount
import com.example.data.Story
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class LumigramViewModel(
    private val repository: LumigramRepository,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Unable to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("profile")

    val privateAccount: StateFlow<UiState<PrivateAccount?>> =
        repository.observePrivateAccount(currentUserId).toUiStateFlow("account")

    val profiles: StateFlow<UiState<List<UserProfile>>> =
        repository.observeAllProfiles().toUiStateFlow("creators")

    val posts: StateFlow<UiState<List<Post>>> =
        repository.observePosts().toUiStateFlow("feed")

    val stories: StateFlow<UiState<List<Story>>> =
        repository.observeStories().toUiStateFlow("stories")

    val likedPostIds: StateFlow<Set<String>> =
        repository.observeLikedPostIds(currentUserId)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing likedPostIds", fsErr ?: error)
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val savedPostIds: StateFlow<Set<String>> =
        repository.observeSavedPostIds(currentUserId)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing savedPostIds", fsErr ?: error)
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val followingIds: StateFlow<Set<String>> =
        repository.observeFollowingIds(currentUserId)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing followingIds", fsErr ?: error)
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val notifications: StateFlow<UiState<List<NotificationItem>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("activity")

    val conversations: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toUiStateFlow("messages")

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeMessages(convId, currentUserId)
            }
            .toUiStateFlow("chat")

    private val _activeCommentPostId = MutableStateFlow<String?>(null)
    val commentsState: StateFlow<UiState<List<Comment>>> =
        _activeCommentPostId
            .flatMapLatest { postId ->
                if (postId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeComments(postId)
            }
            .toUiStateFlow("comments")

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureAccountReady().onFailure { error ->
                _messages.tryEmit(error.message ?: "Could not finish setting up your profile.")
            }
        }
    }

    fun selectPostForComments(postId: String?) {
        _activeCommentPostId.value = postId
    }

    fun selectConversationForChat(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun conversationIdFor(targetUserId: String): String =
        repository.conversationIdFor(currentUserId, targetUserId)

    private fun currentActorProfile(): UserProfile {
        val loaded = (myProfile.value as? UiState.Success)?.data
        return loaded ?: UserProfile(
            id = currentUserId,
            userId = currentUserId,
            username = "creator",
            displayName = "Creator",
            avatarKey = "preset_sunset"
        )
    }

    fun toggleLike(post: Post) {
        val liked = likedPostIds.value.contains(post.id)
        viewModelScope.launch {
            repository.toggleLike(post, liked, currentActorProfile()).onFailure {
                _messages.tryEmit(it.message ?: "Could not update like.")
            }
        }
    }

    fun likePostIfNotLiked(post: Post) {
        if (likedPostIds.value.contains(post.id)) return
        viewModelScope.launch {
            repository.toggleLike(post, currentlyLiked = false, currentActorProfile()).onFailure {
                _messages.tryEmit(it.message ?: "Could not like post.")
            }
        }
    }

    fun toggleSave(postId: String) {
        val saved = savedPostIds.value.contains(postId)
        viewModelScope.launch {
            repository.toggleSave(postId, saved).onSuccess {
                _messages.tryEmit(if (saved) "Removed from saved" else "Saved to your collection")
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not update bookmark.")
            }
        }
    }

    fun toggleFollow(targetUserId: String) {
        val list = (profiles.value as? UiState.Success)?.data ?: return
        val target = list.firstOrNull { it.userId == targetUserId } ?: return
        val following = followingIds.value.contains(targetUserId)
        viewModelScope.launch {
            repository.toggleFollow(target, following, currentActorProfile()).onFailure {
                _messages.tryEmit(it.message ?: "Could not update follow status.")
            }
        }
    }

    fun createPost(
        mediaType: String,
        mediaRef: String,
        caption: String,
        location: String,
        filterName: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createPost(
                profile = currentActorProfile(),
                mediaType = mediaType,
                mediaRef = mediaRef,
                caption = caption,
                location = location,
                filterName = filterName
            )
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Shared to your feed")
                onSuccess()
            }.onFailure {
                _messages.tryEmit(it.message ?: "Failed to share post.")
            }
        }
    }

    fun createStory(
        mediaType: String,
        mediaRef: String,
        caption: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createStory(
                profile = currentActorProfile(),
                mediaType = mediaType,
                mediaRef = mediaRef,
                caption = caption
            )
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Added to your story")
                onSuccess()
            }.onFailure {
                _messages.tryEmit(it.message ?: "Failed to post story.")
            }
        }
    }

    fun updatePost(postId: String, caption: String, location: String, filterName: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePost(postId, caption, location, filterName)
                .onSuccess {
                    _messages.tryEmit("Post updated")
                    onDone()
                }
                .onFailure { _messages.tryEmit(it.message ?: "Could not update post.") }
            _isBusy.value = false
        }
    }

    fun deletePost(postId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess {
                    _messages.tryEmit("Post deleted")
                    onDone()
                }
                .onFailure { _messages.tryEmit(it.message ?: "Could not delete post.") }
        }
    }

    fun deleteStory(storyId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess {
                    _messages.tryEmit("Story deleted")
                    onDone()
                }
                .onFailure { _messages.tryEmit(it.message ?: "Could not delete story.") }
        }
    }

    fun addComment(post: Post, text: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.addComment(post, text, currentActorProfile())
                .onSuccess { onSuccess() }
                .onFailure { _messages.tryEmit(it.message ?: "Could not post comment.") }
        }
    }

    fun deleteComment(post: Post, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(post.id, commentId, post.commentsCount)
                .onFailure { _messages.tryEmit(it.message ?: "Could not delete comment.") }
        }
    }

    fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarKey: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(displayName, username, bio, avatarKey)
                .onSuccess {
                    _messages.tryEmit("Profile saved")
                    onDone()
                }
                .onFailure { _messages.tryEmit(it.message ?: "Could not save profile.") }
            _isBusy.value = false
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch {
            repository.updateThemeMode(mode)
                .onFailure { _messages.tryEmit(it.message ?: "Could not change theme.") }
        }
    }

    fun markAllNotificationsSeen() {
        val list = (notifications.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.markAllNotificationsSeen(list)
                .onFailure { _messages.tryEmit(it.message ?: "Could not mark notifications read.") }
        }
    }

    fun sendChatMessage(
        targetUserId: String,
        text: String,
        sharedPostId: String? = null,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                targetUserId = targetUserId,
                text = text,
                actorProfile = currentActorProfile(),
                sharedPostId = sharedPostId
            ).onSuccess { convId ->
                onSuccess(convId)
            }.onFailure {
                _messages.tryEmit(it.message ?: "Could not send message.")
            }
        }
    }

    fun markConversationRead(conversation: Conversation) {
        if (conversation.readBy.contains(currentUserId)) return
        viewModelScope.launch {
            repository.markConversationRead(conversation)
        }
    }

    fun deleteChatMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(conversationId, messageId)
                .onSuccess { _messages.tryEmit("Message deleted") }
                .onFailure { _messages.tryEmit(it.message ?: "Could not delete message.") }
        }
    }

    private companion object {
        const val TAG = "LumigramVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
