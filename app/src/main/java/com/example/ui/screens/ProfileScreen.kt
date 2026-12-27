package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LumigramPhoto
import com.example.data.Post
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatCount
import com.example.ui.components.AvatarWithStoryRing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    currentUserId: String,
    profile: UserProfile?,
    darkModeSetting: String,
    postsState: UiState<List<Post>>,
    savedPostIds: Set<String>,
    onEditProfileClick: () -> Unit,
    onThemeModeChange: (String) -> Unit,
    onSignOutClick: () -> Unit,
    onPostClick: (Post) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showThemeMenu by remember { mutableStateOf(false) }

    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val myPosts = remember(allPosts, currentUserId) {
        allPosts.filter { it.authorId == currentUserId }
    }
    val savedPosts = remember(allPosts, savedPostIds) {
        allPosts.filter { savedPostIds.contains(it.id) }
    }
    val displayedPosts = if (selectedTab == 0) myPosts else savedPosts

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = profile?.username?.ifBlank { "profile" } ?: "profile",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = {
                Box {
                    IconButton(
                        onClick = { showThemeMenu = true },
                        modifier = Modifier.testTag("theme_menu_button")
                    ) {
                        Icon(
                            imageVector = when (darkModeSetting) {
                                "dark" -> Icons.Outlined.DarkMode
                                "light" -> Icons.Outlined.LightMode
                                else -> Icons.Outlined.SettingsBrightness
                            },
                            contentDescription = "Appearance theme"
                        )
                    }
                    DropdownMenu(
                        expanded = showThemeMenu,
                        onDismissRequest = { showThemeMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("System default") },
                            leadingIcon = { Icon(Icons.Outlined.SettingsBrightness, null) },
                            onClick = {
                                showThemeMenu = false
                                onThemeModeChange("system")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Light mode") },
                            leadingIcon = { Icon(Icons.Outlined.LightMode, null) },
                            onClick = {
                                showThemeMenu = false
                                onThemeModeChange("light")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Dark mode") },
                            leadingIcon = { Icon(Icons.Outlined.DarkMode, null) },
                            onClick = {
                                showThemeMenu = false
                                onThemeModeChange("dark")
                            }
                        )
                    }
                }
                IconButton(
                    onClick = onSignOutClick,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = "Sign out"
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
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                item(span = { GridItemSpan(3) }, key = "profile_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AvatarWithStoryRing(
                                avatarKey = profile?.avatarKey ?: "preset_sunset",
                                avatarUrl = profile?.avatarUrl.orEmpty(),
                                contentDescription = "Your avatar",
                                size = 84.dp,
                                showRing = true
                            )
                            Row(
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                modifier = Modifier.weight(1f)
                            ) {
                                StatColumn(formatCount(myPosts.size.toLong()), "Posts")
                                StatColumn(formatCount(profile?.followersCount ?: 0L), "Followers")
                                StatColumn(formatCount(profile?.followingCount ?: 0L), "Following")
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = profile?.displayName?.ifBlank { "Creator" } ?: "Creator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!profile?.bio.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = profile?.bio.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onEditProfileClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("edit_profile_button")
                        ) {
                            Text("Edit profile", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                item(span = { GridItemSpan(3) }, key = "profile_tabs") {
                    PrimaryTabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Outlined.GridOn, contentDescription = "Posts") },
                            modifier = Modifier.testTag("profile_tab_posts")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Saved") },
                            modifier = Modifier.testTag("profile_tab_saved")
                        )
                    }
                }

                if (displayedPosts.isEmpty()) {
                    item(span = { GridItemSpan(3) }, key = "empty_tab") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 56.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Outlined.PhotoLibrary
                                else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (selectedTab == 0) "No posts yet" else "No saved posts",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (selectedTab == 0) "Photos you share will appear in your grid."
                                else "Bookmark photos to keep them here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(displayedPosts, key = { "${selectedTab}_${it.id}" }) { post ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clickable { onPostClick(post) }
                                .testTag("profile_grid_item_${post.id}")
                        ) {
                            LumigramPhoto(
                                mediaType = post.mediaType,
                                mediaRef = post.mediaRef,
                                filterName = post.filterName,
                                contentDescription = post.caption.ifBlank { "Post" },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
