package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.signOut
import com.example.data.Post
import com.example.data.UiState
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.EditPostDialog
import com.example.ui.components.EditProfileDialog
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.PostDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StoryViewerScreen

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    FEED("feed", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_feed"),
    EXPLORE("explore", "Explore", Icons.Rounded.Search, Icons.Outlined.Search, "nav_explore"),
    CREATE("create", "Create", Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_create"),
    ACTIVITY("activity", "Activity", Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder, "nav_activity"),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.PersonOutline, "nav_profile")
}

@Composable
fun LumigramApp(
    viewModel: LumigramViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val accountState by viewModel.privateAccount.collectAsStateWithLifecycle()
    val postsState by viewModel.posts.collectAsStateWithLifecycle()
    val storiesState by viewModel.stories.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val savedPostIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val darkModeSetting = (accountState as? UiState.Success)?.data?.darkMode ?: "system"
    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val allStories = (storiesState as? UiState.Success)?.data.orEmpty()
    val unseenCount = ((notificationsState as? UiState.Success)?.data.orEmpty()).count { !it.seen }

    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var activeStoryIndex by remember { mutableStateOf<Int?>(null) }
    var detailPostId by remember { mutableStateOf<String?>(null) }
    var editingPost by remember { mutableStateOf<Post?>(null) }
    var showEditProfile by remember { mutableStateOf(false) }

    val activeCommentPost = activeCommentPostId?.let { id -> allPosts.firstOrNull { it.id == id } }
    val detailPost = detailPostId?.let { id -> allPosts.firstOrNull { it.id == id } }

    LaunchedEffect(activeCommentPostId) {
        viewModel.selectPostForComments(activeCommentPostId)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppTab.FEED.route

    fun navigateToTab(route: String) {
        detailPostId = null
        navController.navigate(route) {
            popUpTo(AppTab.FEED.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && activeStoryIndex == null) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.statusBarsPadding()
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    AppTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route && detailPost == null
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                TabIcon(tab = tab, selected = selected, unseenCount = unseenCount)
                            },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail && activeStoryIndex == null) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 0.dp
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.route && detailPost == null
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            TabIcon(tab = tab, selected = selected, unseenCount = unseenCount)
                                        },
                                        label = {
                                            Text(tab.label, style = MaterialTheme.typography.labelSmall)
                                        },
                                        alwaysShowLabel = false,
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (detailPost != null) {
                        PostDetailScreen(
                            post = detailPost,
                            currentUserId = viewModel.currentUserId,
                            isLiked = likedPostIds.contains(detailPost.id),
                            isSaved = savedPostIds.contains(detailPost.id),
                            isFollowing = followingIds.contains(detailPost.authorId),
                            onBack = { detailPostId = null },
                            onLikeToggle = { viewModel.toggleLike(detailPost) },
                            onDoubleTapLike = { viewModel.likePostIfNotLiked(detailPost) },
                            onSaveToggle = { viewModel.toggleSave(detailPost.id) },
                            onCommentClick = { activeCommentPostId = detailPost.id },
                            onFollowToggle = { viewModel.toggleFollow(detailPost.authorId) },
                            onEditClick = { editingPost = detailPost },
                            onDeleteClick = {
                                viewModel.deletePost(detailPost.id) { detailPostId = null }
                            }
                        )
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = AppTab.FEED.route,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(AppTab.FEED.route) {
                                FeedScreen(
                                    currentUserId = viewModel.currentUserId,
                                    profile = profile,
                                    postsState = postsState,
                                    storiesState = storiesState,
                                    likedPostIds = likedPostIds,
                                    savedPostIds = savedPostIds,
                                    followingIds = followingIds,
                                    unseenNotificationsCount = unseenCount,
                                    onAddPostClick = { navigateToTab(AppTab.CREATE.route) },
                                    onActivityClick = { navigateToTab(AppTab.ACTIVITY.route) },
                                    onStoryClick = { idx -> activeStoryIndex = idx },
                                    onLikeToggle = viewModel::toggleLike,
                                    onDoubleTapLike = viewModel::likePostIfNotLiked,
                                    onSaveToggle = viewModel::toggleSave,
                                    onCommentClick = { post -> activeCommentPostId = post.id },
                                    onFollowToggle = viewModel::toggleFollow,
                                    onEditPost = { post -> editingPost = post },
                                    onDeletePost = { post -> viewModel.deletePost(post.id) }
                                )
                            }

                            composable(AppTab.EXPLORE.route) {
                                ExploreScreen(
                                    postsState = postsState,
                                    onPostClick = { post -> detailPostId = post.id }
                                )
                            }

                            composable(AppTab.CREATE.route) {
                                CreatePostScreen(
                                    isBusy = isBusy,
                                    onSharePost = { mediaType, mediaRef, caption, location, filter ->
                                        viewModel.createPost(mediaType, mediaRef, caption, location, filter) {
                                            navigateToTab(AppTab.FEED.route)
                                        }
                                    },
                                    onShareStory = { mediaType, mediaRef, caption ->
                                        viewModel.createStory(mediaType, mediaRef, caption) {
                                            navigateToTab(AppTab.FEED.route)
                                        }
                                    }
                                )
                            }

                            composable(AppTab.ACTIVITY.route) {
                                ActivityScreen(
                                    notificationsState = notificationsState,
                                    onMarkAllRead = viewModel::markAllNotificationsSeen,
                                    onNotificationClick = { item ->
                                        if (item.postId.isNotBlank() && allPosts.any { it.id == item.postId }) {
                                            detailPostId = item.postId
                                        }
                                    }
                                )
                            }

                            composable(AppTab.PROFILE.route) {
                                ProfileScreen(
                                    currentUserId = viewModel.currentUserId,
                                    profile = profile,
                                    darkModeSetting = darkModeSetting,
                                    postsState = postsState,
                                    savedPostIds = savedPostIds,
                                    onEditProfileClick = { showEditProfile = true },
                                    onThemeModeChange = viewModel::updateThemeMode,
                                    onSignOutClick = {
                                        signOut(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = onSignedOut
                                        )
                                    },
                                    onPostClick = { post -> detailPostId = post.id }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Story Viewer overlay
        val storyIdx = activeStoryIndex
        if (storyIdx != null && allStories.isNotEmpty()) {
            StoryViewerScreen(
                stories = allStories,
                initialIndex = storyIdx,
                currentUserId = viewModel.currentUserId,
                onDismiss = { activeStoryIndex = null },
                onDeleteStory = { story ->
                    viewModel.deleteStory(story.id) {
                        activeStoryIndex = null
                    }
                }
            )
        }
    }

    // Comments bottom sheet
    if (activeCommentPost != null) {
        CommentsBottomSheet(
            post = activeCommentPost,
            commentsState = commentsState,
            currentUserId = viewModel.currentUserId,
            onDismiss = { activeCommentPostId = null },
            onSubmitComment = { text ->
                viewModel.addComment(activeCommentPost, text)
            },
            onDeleteComment = { commentId ->
                viewModel.deleteComment(activeCommentPost, commentId)
            }
        )
    }

    // Edit profile dialog
    if (showEditProfile && profile != null) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditProfile = false },
            onSave = { displayName, username, bio, avatarKey ->
                viewModel.updateProfile(displayName, username, bio, avatarKey) {
                    showEditProfile = false
                }
            }
        )
    }

    // Edit post dialog
    val postToEdit = editingPost
    if (postToEdit != null) {
        EditPostDialog(
            post = postToEdit,
            onDismiss = { editingPost = null },
            onSave = { caption, location, filter ->
                viewModel.updatePost(postToEdit.id, caption, location, filter) {
                    editingPost = null
                }
            }
        )
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean, unseenCount: Int) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.ACTIVITY && unseenCount > 0) {
        BadgedBox(badge = { Badge { Text(if (unseenCount > 9) "9+" else "$unseenCount") } }) {
            Icon(icon, contentDescription = tab.label, modifier = Modifier.size(25.dp))
        }
    } else {
        Icon(icon, contentDescription = tab.label, modifier = Modifier.size(25.dp))
    }
}
