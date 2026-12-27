package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AvatarPhoto
import com.example.data.LumigramPhoto
import com.example.data.Post
import com.example.data.Story
import com.example.data.UserProfile
import com.example.data.formatCount
import com.example.data.formatRelativeTime
import com.example.ui.theme.LocalLumigramExtras
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AvatarWithStoryRing(
    avatarKey: String,
    avatarUrl: String,
    contentDescription: String,
    size: Dp = 40.dp,
    showRing: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extras = LocalLumigramExtras.current
    val ringWidth = if (size >= 60.dp) 2.5.dp else 2.dp
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showRing) {
                    Modifier
                        .clip(CircleShape)
                        .background(extras.storyRingBrush)
                        .padding(ringWidth)
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(if (showRing) 2.dp else 0.dp)
            .clip(CircleShape)
    ) {
        AvatarPhoto(
            avatarKey = avatarKey,
            avatarUrl = avatarUrl,
            contentDescription = contentDescription
        )
    }
}

@Composable
fun StoriesRail(
    profile: UserProfile?,
    stories: List<Story>,
    onAddStoryClick: () -> Unit,
    onStoryClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalLumigramExtras.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Your Story / Add button
        item(key = "add_story") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable(onClick = onAddStoryClick)
                    .testTag("add_story_button")
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    AvatarWithStoryRing(
                        avatarKey = profile?.avatarKey ?: "preset_sunset",
                        avatarUrl = profile?.avatarUrl.orEmpty(),
                        contentDescription = "Add your story",
                        size = 66.dp,
                        showRing = false,
                        modifier = Modifier.border(
                            1.5.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            CircleShape
                        )
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .size(22.dp)
                            .offset(x = (-1).dp, y = (-1).dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create story",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your story",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        itemsIndexed(stories, key = { _, story -> story.id }) { index, story ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable { onStoryClick(index) }
                    .testTag("story_item_$index")
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(extras.storyRingBrush)
                        .padding(2.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(2.dp)
                        .clip(CircleShape)
                ) {
                    LumigramPhoto(
                        mediaType = story.mediaType,
                        mediaRef = story.mediaRef,
                        contentDescription = "${story.authorUsername}'s story",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = story.authorUsername,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PostCard(
    post: Post,
    isOwner: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    onLikeToggle: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onSaveToggle: () -> Unit,
    onCommentClick: () -> Unit,
    onFollowToggle: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMessageAuthor: (() -> Unit)? = null,
    onShareToChat: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalLumigramExtras.current
    val scope = rememberCoroutineScope()

    var showMenu by remember { mutableStateOf(false) }
    var showHeartOverlay by remember { mutableStateOf(false) }
    val heartScale = remember { Animatable(0f) }
    val likeButtonScale = remember { Animatable(1f) }

    LaunchedEffect(isLiked) {
        if (isLiked) {
            likeButtonScale.animateTo(1.25f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            likeButtonScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy))
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Header row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            AvatarWithStoryRing(
                avatarKey = post.authorAvatarKey,
                avatarUrl = post.authorAvatarUrl,
                contentDescription = "${post.authorUsername} avatar",
                size = 40.dp,
                showRing = true
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = post.authorUsername,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (post.featured) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Featured",
                            tint = extras.verifiedColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (post.location.isNotBlank()) {
                    Text(
                        text = post.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isOwner) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isFollowing) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onFollowToggle)
                        .padding(horizontal = 2.dp)
                ) {
                    Text(
                        text = if (isFollowing) "Following" else "Follow",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isFollowing) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("post_menu_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "Post options",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isSaved) "Remove bookmark" else "Save post") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            showMenu = false
                            onSaveToggle()
                        }
                    )
                    if (onShareToChat != null) {
                        DropdownMenuItem(
                            text = { Text("Send in chat") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null)
                            },
                            onClick = {
                                showMenu = false
                                onShareToChat()
                            }
                        )
                    }
                    if (!isOwner && onMessageAuthor != null) {
                        DropdownMenuItem(
                            text = { Text("Message @${post.authorUsername}") },
                            leadingIcon = {
                                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                            },
                            onClick = {
                                showMenu = false
                                onMessageAuthor()
                            }
                        )
                    }
                    if (isOwner) {
                        DropdownMenuItem(
                            text = { Text("Edit post") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Edit, contentDescription = null)
                            },
                            onClick = {
                                showMenu = false
                                onEditClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete post", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showMenu = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }
        }

        // Photo with double-tap heart burst
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .pointerInput(post.id) {
                    detectTapGestures(
                        onDoubleTap = {
                            onDoubleTapLike()
                            scope.launch {
                                showHeartOverlay = true
                                heartScale.snapTo(0.2f)
                                heartScale.animateTo(
                                    1.15f,
                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                )
                                heartScale.animateTo(1f, spring())
                                delay(420L)
                                showHeartOverlay = false
                            }
                        }
                    )
                }
        ) {
            LumigramPhoto(
                mediaType = post.mediaType,
                mediaRef = post.mediaRef,
                filterName = post.filterName,
                contentDescription = post.caption.ifBlank { "Photo by ${post.authorUsername}" },
                modifier = Modifier.fillMaxSize()
            )

            if (post.filterName != "Original") {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Text(
                        text = post.filterName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (showHeartOverlay) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier
                        .size(104.dp)
                        .scale(heartScale.value)
                        .align(Alignment.Center)
                )
            }
        }

        // Action row (48dp touch targets preserved by IconButton)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onLikeToggle,
                modifier = Modifier.testTag("like_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) extras.likeColor else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(26.dp)
                        .scale(likeButtonScale.value)
                )
            }
            IconButton(
                onClick = onCommentClick,
                modifier = Modifier.testTag("comment_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Comments",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = {
                    val shareText = buildString {
                        append("@${post.authorUsername} on Lumigram")
                        if (post.location.isNotBlank()) append(" · ${post.location}")
                        if (post.caption.isNotBlank()) append("\n\n${post.caption}")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share post"))
                },
                modifier = Modifier.testTag("share_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Share post",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = onSaveToggle,
                modifier = Modifier.testTag("save_button_${post.id}")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (isSaved) "Unsave" else "Save",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(25.dp)
                )
            }
        }

        // Likes, Caption, Comments link, Timestamp
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = when (post.likesCount) {
                    0L -> "Be the first to like this"
                    1L -> "1 like"
                    else -> "${formatCount(post.likesCount)} likes"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (post.caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                val primaryColor = MaterialTheme.colorScheme.primary
                val onSurface = MaterialTheme.colorScheme.onSurface
                val styledCaption = remember(post.authorUsername, post.caption, primaryColor, onSurface) {
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = onSurface)) {
                            append(post.authorUsername)
                            append(" ")
                        }
                        val words = post.caption.split(" ")
                        words.forEachIndexed { idx, word ->
                            if (word.startsWith("#") || word.startsWith("@")) {
                                withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Medium)) {
                                    append(word)
                                }
                            } else {
                                withStyle(SpanStyle(color = onSurface)) {
                                    append(word)
                                }
                            }
                            if (idx < words.lastIndex) append(" ")
                        }
                    }
                }
                Text(
                    text = styledCaption,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                )
            }

            if (post.commentsCount > 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (post.commentsCount == 1L) "View 1 comment"
                    else "View all ${formatCount(post.commentsCount)} comments",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable(onClick = onCommentClick)
                        .padding(vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatRelativeTime(post.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    }
}
