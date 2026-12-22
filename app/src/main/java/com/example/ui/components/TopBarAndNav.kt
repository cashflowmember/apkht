package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.HomeTofySection
import com.example.model.TabWebState

fun sectionIcon(section: HomeTofySection, selected: Boolean): ImageVector = when (section) {
    HomeTofySection.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    HomeTofySection.LIVE -> if (selected) Icons.Rounded.Sensors else Icons.Outlined.Sensors
    HomeTofySection.WATCH -> if (selected) Icons.Rounded.PlayCircle else Icons.Outlined.PlayCircle
    HomeTofySection.SOCIAL -> if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum
}

@Composable
fun HomeTofyTopBar(
    activeSection: HomeTofySection,
    tabState: TabWebState,
    isBookmarked: Boolean,
    compactHeader: Boolean,
    desktopMode: Boolean,
    syncWebColors: Boolean,
    hiddenByScroll: Boolean,
    unreadNotificationCount: Int,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenInviteQr: () -> Unit,
    onShareClick: () -> Unit,
    onCopyLinkClick: () -> Unit,
    onOpenInBrowserClick: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onToggleSyncColors: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primary,
        animationSpec = spring(),
        label = "topbar_accent",
    )
    var menuExpanded by remember { mutableStateOf(false) }

    val spinTransition = rememberInfiniteTransition(label = "refresh_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin_angle",
    )

    val displayPath = remember(tabState.currentUrl) {
        HomeTofySection.formatDisplayPath(tabState.currentUrl)
    }

    // Status bar always blends seamlessly with the real HomeTofy web surface
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            AnimatedVisibility(
                visible = !hiddenByScroll,
                enter = expandVertically(animationSpec = tween(180)) + fadeIn(tween(150)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(120)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactHeader) 48.dp else 56.dp)
                        .padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Tapping brand header opens HomeTofy Hub quick switcher
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenBookmarks)
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                            .testTag("header_hub_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            contentAlignment = Alignment.BottomEnd,
                            modifier = Modifier.size(if (compactHeader) 28.dp else 32.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hometofy_favicon),
                                contentDescription = stringResource(id = R.string.cd_brand_logo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(if (compactHeader) 28.dp else 32.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            if (activeSection == HomeTofySection.LIVE) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(1.5.dp)
                                        .clip(CircleShape)
                                        .background(accent),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(verticalArrangement = Arrangement.Center) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (activeSection == HomeTofySection.HOME) {
                                        stringResource(id = R.string.app_name)
                                    } else {
                                        "HomeTofy · ${stringResource(id = activeSection.labelRes)}"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (unreadNotificationCount > 0) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(accent)
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                            .testTag("unread_count_badge"),
                                    ) {
                                        Text(
                                            text = if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                }
                            }
                            if (!compactHeader) {
                                Text(
                                    text = displayPath,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = tabState.canGoBack,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("top_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(id = R.string.cd_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = tabState.canGoForward,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        IconButton(
                            onClick = onForwardClick,
                            modifier = Modifier.testTag("top_forward_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(id = R.string.cd_forward),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("bookmark_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(
                                id = if (isBookmarked) R.string.cd_bookmark_remove else R.string.cd_bookmark_add,
                            ),
                            tint = if (isBookmarked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onRefreshClick,
                        modifier = Modifier.testTag("refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(id = R.string.cd_refresh),
                            tint = if (tabState.isLoading) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(if (tabState.isLoading) spinAngle else 0f),
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("more_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(id = R.string.cd_more_options),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(21.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.menu_invite_qr)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.QrCode2,
                                        contentDescription = null,
                                        tint = accent,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenInviteQr()
                                },
                                modifier = Modifier.testTag("menu_invite_qr_item"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.menu_bookmarks)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Bookmarks, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenBookmarks()
                                },
                                modifier = Modifier.testTag("menu_bookmarks_item"),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (syncWebColors) {
                                            "${stringResource(id = R.string.menu_sync_colors)} ✓"
                                        } else {
                                            stringResource(id = R.string.menu_sync_colors)
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Palette,
                                        contentDescription = null,
                                        tint = if (syncWebColors) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleSyncColors()
                                },
                                modifier = Modifier.testTag("menu_sync_colors_item"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.menu_share)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onShareClick()
                                },
                                modifier = Modifier.testTag("menu_share_item"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.menu_copy_link)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCopyLinkClick()
                                },
                                modifier = Modifier.testTag("menu_copy_link_item"),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.menu_open_browser)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenInBrowserClick()
                                },
                                modifier = Modifier.testTag("menu_open_browser_item"),
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (desktopMode) {
                                            "${stringResource(id = R.string.menu_desktop_mode)} ✓"
                                        } else {
                                            stringResource(id = R.string.menu_desktop_mode)
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DesktopWindows,
                                        contentDescription = null,
                                        tint = if (desktopMode) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleDesktopMode()
                                },
                                modifier = Modifier.testTag("menu_desktop_item"),
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.menu_settings)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Settings, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenSettings()
                                },
                                modifier = Modifier.testTag("menu_settings_item"),
                            )
                        }
                    }
                }
            }

            // Ultra-thin hairline divider & progress bar matching web palette
            val animatedProgress by animateFloatAsState(
                targetValue = if (tabState.isLoading) (tabState.progress.coerceIn(5, 100) / 100f) else 0f,
                animationSpec = tween(durationMillis = 160),
                label = "progress_fraction",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (tabState.isLoading) 2.5.dp else 1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            ) {
                if (tabState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(2.5.dp)
                            .background(accent),
                    )
                }
            }
        }
    }
}

@Composable
fun HomeTofyBottomBar(
    activeSection: HomeTofySection,
    onSelectSection: (HomeTofySection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        NavigationBar(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            HomeTofySection.entries.forEach { section ->
                val selected = section == activeSection
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectSection(section) },
                    icon = {
                        Icon(
                            imageVector = sectionIcon(section, selected),
                            contentDescription = stringResource(id = section.labelRes),
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(id = section.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = accent,
                        selectedTextColor = accent,
                        indicatorColor = accent.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("nav_tab_${section.id}"),
                )
            }
        }
    }
}

@Composable
fun HomeTofyNavigationRail(
    activeSection: HomeTofySection,
    onSelectSection: (HomeTofySection) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenInviteQr: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(modifier = modifier) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            header = {
                Image(
                    painter = painterResource(id = R.drawable.img_hometofy_favicon),
                    contentDescription = stringResource(id = R.string.cd_brand_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 12.dp)
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            },
        ) {
            HomeTofySection.entries.forEach { section ->
                val selected = section == activeSection
                NavigationRailItem(
                    selected = selected,
                    onClick = { onSelectSection(section) },
                    icon = {
                        Icon(
                            imageVector = sectionIcon(section, selected),
                            contentDescription = stringResource(id = section.labelRes),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(id = section.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = accent,
                        selectedTextColor = accent,
                        indicatorColor = accent.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("rail_tab_${section.id}"),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = onOpenInviteQr,
                modifier = Modifier.testTag("rail_invite_qr_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = stringResource(id = R.string.cd_invite_qr),
                    tint = accent,
                )
            }
            IconButton(
                onClick = onOpenBookmarks,
                modifier = Modifier.testTag("rail_bookmarks_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bookmarks,
                    contentDescription = stringResource(id = R.string.cd_bookmarks),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .testTag("rail_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(id = R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}
