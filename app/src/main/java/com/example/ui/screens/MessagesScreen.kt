package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Conversation
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatRelativeTime
import com.example.ui.components.AvatarWithStoryRing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    currentUserId: String,
    myProfile: UserProfile?,
    profilesState: UiState<List<UserProfile>>,
    conversationsState: UiState<List<Conversation>>,
    onBack: () -> Unit,
    onOpenChat: (targetUserId: String) -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var showNewChatSheet by remember { mutableStateOf(false) }

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val profileById = remember(allProfiles, myProfile, currentUserId) {
        buildMap {
            allProfiles.forEach { put(it.userId, it) }
            if (myProfile != null) put(currentUserId, myProfile)
        }
    }
    val otherCreators = remember(allProfiles, currentUserId, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allProfiles
            .filter { it.userId != currentUserId }
            .filter {
                q.isEmpty() ||
                    it.username.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q)
            }
    }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val filteredConversations = remember(conversations, profileById, currentUserId, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) conversations
        else conversations.filter { conv ->
            val peerId = conv.participantIds.firstOrNull { it != currentUserId } ?: currentUserId
            val peer = profileById[peerId]
            val title = if (peerId == currentUserId) "personal notes" else (peer?.displayName ?: "").lowercase()
            val handle = (peer?.username ?: "").lowercase()
            title.contains(q) || handle.contains(q) || conv.lastMessageText.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = myProfile?.username?.ifBlank { "Messages" } ?: "Messages",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Direct messages",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("messages_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { showNewChatSheet = true },
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "New message"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                item(key = "chat_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search messages or creators...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("chat_search_input")
                    )
                }

                when (conversationsState) {
                    is UiState.Loading -> {
                        item(key = "conversations_loading") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp)
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item(key = "conversations_error") {
                            Text(
                                text = conversationsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (filteredConversations.isNotEmpty()) {
                            item(key = "inbox_header") {
                                Text(
                                    text = "Conversations",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                            items(filteredConversations, key = { it.id }) { conv ->
                                val peerId = conv.participantIds.firstOrNull { it != currentUserId } ?: currentUserId
                                val peer = profileById[peerId]
                                val isSelf = peerId == currentUserId
                                val isUnread = !conv.readBy.contains(currentUserId)
                                val preview = if (conv.lastMessageSenderId == currentUserId) {
                                    "You: ${conv.lastMessageText}"
                                } else {
                                    conv.lastMessageText
                                }

                                ConversationRow(
                                    title = if (isSelf) "Personal Notes" else (peer?.displayName?.ifBlank { peer.username } ?: "Creator"),
                                    subtitle = preview.ifBlank { "Tap to chat" },
                                    timestamp = formatRelativeTime(conv.updatedAt ?: conv.createdAt),
                                    avatarKey = peer?.avatarKey ?: "preset_sunset",
                                    avatarUrl = peer?.avatarUrl.orEmpty(),
                                    isUnread = isUnread,
                                    isSelfChat = isSelf,
                                    onClick = { onOpenChat(peerId) },
                                    modifier = Modifier.testTag("conversation_row_${conv.id}")
                                )
                            }
                        } else if (searchQuery.isBlank()) {
                            item(key = "empty_inbox") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 28.dp, vertical = 24.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.size(60.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "No conversations yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Send a message to any Lumigram creator below or jot photo ideas in Personal Notes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // People / Start a chat section
                item(key = "start_chat_header") {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "Start a conversation",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
                    )
                }

                if (searchQuery.isBlank() || "personal notes".contains(searchQuery.trim().lowercase())) {
                    item(key = "self_notes_row") {
                        CreatorChatRow(
                            title = "Personal Notes",
                            handle = "@${myProfile?.username?.ifBlank { "you" } ?: "you"} · Saved ideas & drafts",
                            avatarKey = myProfile?.avatarKey ?: "preset_sunset",
                            avatarUrl = myProfile?.avatarUrl.orEmpty(),
                            isSelfChat = true,
                            onClick = { onOpenChat(currentUserId) },
                            modifier = Modifier.testTag("start_chat_self")
                        )
                    }
                }

                items(otherCreators, key = { "creator_${it.userId}" }) { creator ->
                    CreatorChatRow(
                        title = creator.displayName.ifBlank { creator.username },
                        handle = "@${creator.username}",
                        avatarKey = creator.avatarKey,
                        avatarUrl = creator.avatarUrl,
                        isSelfChat = false,
                        onClick = { onOpenChat(creator.userId) },
                        modifier = Modifier.testTag("start_chat_${creator.userId}")
                    )
                }
            }
        }
    }

    if (showNewChatSheet) {
        ModalBottomSheet(onDismissRequest = { showNewChatSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "New message",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                CreatorChatRow(
                    title = "Personal Notes",
                    handle = "Private chat with yourself",
                    avatarKey = myProfile?.avatarKey ?: "preset_sunset",
                    avatarUrl = myProfile?.avatarUrl.orEmpty(),
                    isSelfChat = true,
                    onClick = {
                        showNewChatSheet = false
                        onOpenChat(currentUserId)
                    }
                )
                val creatorsList = allProfiles.filter { it.userId != currentUserId }
                if (creatorsList.isEmpty()) {
                    Text(
                        text = "Other Lumigram creators will appear here as they join.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                } else {
                    creatorsList.forEach { creator ->
                        CreatorChatRow(
                            title = creator.displayName.ifBlank { creator.username },
                            handle = "@${creator.username}",
                            avatarKey = creator.avatarKey,
                            avatarUrl = creator.avatarUrl,
                            isSelfChat = false,
                            onClick = {
                                showNewChatSheet = false
                                onOpenChat(creator.userId)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    title: String,
    subtitle: String,
    timestamp: String,
    avatarKey: String,
    avatarUrl: String,
    isUnread: Boolean,
    isSelfChat: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (isSelfChat) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = "Personal Notes",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        } else {
            AvatarWithStoryRing(
                avatarKey = avatarKey,
                avatarUrl = avatarUrl,
                contentDescription = title,
                size = 54.dp,
                showRing = isUnread
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isUnread) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatorChatRow(
    title: String,
    handle: String,
    avatarKey: String,
    avatarUrl: String,
    isSelfChat: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (isSelfChat) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkBorder,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        } else {
            AvatarWithStoryRing(
                avatarKey = avatarKey,
                avatarUrl = avatarUrl,
                contentDescription = title,
                size = 46.dp,
                showRing = false
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = handle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        ) {
            Text(
                text = "Message",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}
