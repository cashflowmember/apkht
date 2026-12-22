package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.DiscoveredWebLink
import com.example.model.HomeTofySection
import com.example.model.TabWebState
import com.example.model.WebThemePalette
import com.example.notifications.HomeTofyNotificationHelper
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.HomeTofyBottomBar
import com.example.ui.components.HomeTofyErrorOverlay
import com.example.ui.components.HomeTofyLoadingOverlay
import com.example.ui.components.HomeTofyNavigationRail
import com.example.ui.components.HomeTofyTopBar
import com.example.ui.components.InviteQrSheet
import com.example.ui.components.InviteUsernamePromptDialog
import com.example.ui.components.ResetCookiesConfirmDialog
import com.example.ui.components.SettingsSheet
import com.example.ui.qr.QrInviteGenerator
import com.example.ui.webview.HomeTofyWebCallbacks
import com.example.ui.webview.HomeTofyWebViewHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeTofyApp(
    viewModel: HomeTofyViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val hostView = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val notificationHelper = remember(context) {
        HomeTofyNotificationHelper(context.applicationContext)
    }
    val unreadBaselines = remember { mutableStateMapOf<HomeTofySection, Int>() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val effectiveGranted = granted && notificationHelper.hasNotificationPermission()
        viewModel.updateNotificationPermission(effectiveGranted)
        if (effectiveGranted) {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.toast_notifications_on))
            }
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationHelper.hasNotificationPermission()
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!notificationHelper.hasNotificationPermission()) {
            openAppNotificationSettings(context)
        } else {
            viewModel.updateNotificationPermission(true)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.updateNotificationPermission(notificationHelper.hasNotificationPermission())
    }

    // Use un-animated settled target color so WebView is NOT re-colored on every animation frame
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val fallbackDark = when (uiState.preferences.themeMode) {
        com.example.model.ThemeMode.DARK -> true
        com.example.model.ThemeMode.LIGHT -> false
        com.example.model.ThemeMode.SYSTEM -> systemDark
    }
    val targetWebBgArgb = uiState.activeSyncedPalette?.backgroundArgb
        ?: if (fallbackDark) {
            android.graphics.Color.parseColor("#0D0E12")
        } else {
            android.graphics.Color.parseColor("#F6F7F9")
        }

    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        pendingFileCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        pendingFileCallback = null
    }
    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        pendingFileCallback?.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
        pendingFileCallback = null
    }

    val webHolder = remember(context) {
        HomeTofyWebViewHolder(
            context = context,
            callbacks = object : HomeTofyWebCallbacks {
                override fun onTabStateUpdate(
                    section: HomeTofySection,
                    transform: (TabWebState) -> TabWebState,
                ) {
                    viewModel.updateTabState(section, transform)
                }

                override fun onWebThemeDetected(
                    section: HomeTofySection,
                    palette: WebThemePalette,
                ) {
                    viewModel.onWebThemeDetected(section, palette)
                }

                override fun onWebLinksDetected(links: List<DiscoveredWebLink>) {
                    viewModel.onWebLinksDetected(links)
                }

                override fun onInviteUsernameDetected(username: String) {
                    viewModel.onDetectedInviteUsername(username)
                }

                override fun onScrollDirectionChanged(hideChrome: Boolean) {
                    viewModel.setHeaderHiddenByScroll(hideChrome)
                }

                override fun onSectionLinkDetected(section: HomeTofySection, url: String) {
                    viewModel.selectSection(section)
                }

                override fun onExternalUrlRequested(url: String) {
                    openExternalUrl(context, url) {
                        scope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.toast_no_app))
                        }
                    }
                }

                override fun onShowCustomView(
                    view: View,
                    callback: WebChromeClient.CustomViewCallback,
                ) {
                    viewModel.setFullscreenVideo(FullscreenVideoState(view, callback))
                }

                override fun onHideCustomView() {
                    viewModel.setFullscreenVideo(null)
                }

                override fun onShowFileChooser(
                    callback: ValueCallback<Array<Uri>>,
                    params: WebChromeClient.FileChooserParams?,
                ): Boolean {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = callback
                    val mimeTypes = params?.acceptTypes
                        ?.flatMap { it.split(",") }
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?.takeIf { it.isNotEmpty() }
                        ?.toTypedArray()
                        ?: arrayOf("*/*")
                    val allowMultiple = params?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
                    return try {
                        if (allowMultiple) {
                            multiFileLauncher.launch(mimeTypes)
                        } else {
                            singleFileLauncher.launch(mimeTypes)
                        }
                        true
                    } catch (_: ActivityNotFoundException) {
                        pendingFileCallback?.onReceiveValue(null)
                        pendingFileCallback = null
                        false
                    }
                }

                override fun onWebNotificationReceived(title: String, body: String, url: String) {
                    val prefs = viewModel.uiState.value.preferences
                    if (!prefs.notificationsEnabled) return
                    notificationHelper.showNotification(
                        title = title,
                        body = body,
                        targetUrl = url,
                        soundEnabled = prefs.notificationSoundEnabled,
                        vibrationEnabled = prefs.notificationVibrationEnabled,
                    )
                }

                override fun onUnreadCountDetected(section: HomeTofySection, count: Int, url: String) {
                    val prev = unreadBaselines[section]
                    unreadBaselines[section] = count
                    val maxUnread = unreadBaselines.values.maxOrNull() ?: 0
                    viewModel.updateUnreadNotificationCount(maxUnread)

                    if (prev != null && count > prev) {
                        val prefs = viewModel.uiState.value.preferences
                        if (prefs.notificationsEnabled) {
                            val delta = count - prev
                            val body = if (delta == 1) {
                                context.getString(R.string.notification_unread_body_one)
                            } else {
                                context.getString(R.string.notification_unread_body_many, delta)
                            }
                            notificationHelper.showNotification(
                                title = context.getString(R.string.notification_unread_title),
                                body = body,
                                targetUrl = url,
                                soundEnabled = prefs.notificationSoundEnabled,
                                vibrationEnabled = prefs.notificationVibrationEnabled,
                            )
                        }
                    }
                }

                override fun isNotificationPermissionGranted(): Boolean =
                    viewModel.uiState.value.preferences.notificationsEnabled &&
                        notificationHelper.hasNotificationPermission()

                override fun onWebRequestsNotificationPermission() {
                    requestNotificationPermission()
                }

                override fun onRendererRecovered() {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.toast_renderer_recovered),
                        )
                    }
                }
            },
        )
    }

    LaunchedEffect(targetWebBgArgb) {
        webHolder.applyBackgroundColor(targetWebBgArgb)
    }

    DisposableEffect(lifecycleOwner, webHolder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.updateNotificationPermission(notificationHelper.hasNotificationPermission())
                    webHolder.onHostResume()
                }
                Lifecycle.Event.ON_PAUSE -> webHolder.onHostPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            webHolder.destroyAll()
        }
    }

    LaunchedEffect(uiState.preferences.desktopMode) {
        webHolder.setDesktopMode(
            enabled = uiState.preferences.desktopMode,
            reload = uiState.preferencesLoaded,
        )
    }

    LaunchedEffect(uiState.pendingDeepLinkUrl, uiState.activeSection) {
        val url = uiState.pendingDeepLinkUrl ?: return@LaunchedEffect
        webHolder.loadUrl(uiState.activeSection, url)
        viewModel.consumePendingDeepLink()
    }

    val shouldKeepAwake = uiState.preferences.keepScreenAwake &&
        (uiState.activeSection == HomeTofySection.LIVE ||
            uiState.activeSection == HomeTofySection.WATCH ||
            uiState.fullscreenVideo != null)
    DisposableEffect(activity, shouldKeepAwake) {
        if (shouldKeepAwake) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val fullscreenVideo = uiState.fullscreenVideo
    DisposableEffect(activity, fullscreenVideo) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, hostView)
            if (fullscreenVideo != null) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null && fullscreenVideo != null) {
                WindowCompat.getInsetsController(window, hostView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val activeWebView = webHolder.getActive()
    val shouldHandleBack = fullscreenVideo != null ||
        uiState.activeTabState.canGoBack ||
        uiState.activeSection != HomeTofySection.HOME

    BackHandler(enabled = shouldHandleBack) {
        when {
            fullscreenVideo != null -> {
                fullscreenVideo.callback.onCustomViewHidden()
                viewModel.setFullscreenVideo(null)
            }
            activeWebView?.canGoBack() == true -> {
                activeWebView.goBack()
            }
            uiState.activeSection != HomeTofySection.HOME -> {
                viewModel.selectSection(HomeTofySection.HOME)
                webHolder.navigateToSection(HomeTofySection.HOME)
            }
        }
    }

    val onSelectTab: (HomeTofySection) -> Unit = { section ->
        if (section == uiState.activeSection) {
            viewModel.setHeaderHiddenByScroll(false)
            webHolder.reloadSectionHome(section)
        } else {
            viewModel.selectSection(section)
            webHolder.navigateToSection(section, section.baseUrl)
        }
    }

    val showPermissionBanner = uiState.preferencesLoaded &&
        uiState.preferences.notificationsEnabled &&
        !uiState.hasNotificationPermission &&
        !uiState.notificationBannerDismissed &&
        fullscreenVideo == null

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState)
                },
                bottomBar = {
                    if (!useNavigationRail && fullscreenVideo == null) {
                        HomeTofyBottomBar(
                            activeSection = uiState.activeSection,
                            onSelectSection = onSelectTab,
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding(),
                ) {
                    if (useNavigationRail && fullscreenVideo == null) {
                        HomeTofyNavigationRail(
                            activeSection = uiState.activeSection,
                            onSelectSection = onSelectTab,
                            onOpenBookmarks = { viewModel.setBookmarksSheetVisible(true) },
                            onOpenInviteQr = { viewModel.setInviteQrSheetVisible(true) },
                            onOpenSettings = { viewModel.setSettingsSheetVisible(true) },
                            modifier = Modifier.fillMaxHeight(),
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        HomeTofyTopBar(
                            activeSection = uiState.activeSection,
                            tabState = uiState.activeTabState,
                            isBookmarked = uiState.isCurrentPageBookmarked,
                            compactHeader = uiState.preferences.compactHeader,
                            desktopMode = uiState.preferences.desktopMode,
                            syncWebColors = uiState.preferences.syncWebColors,
                            hiddenByScroll = uiState.isHeaderHiddenByScroll,
                            unreadNotificationCount = uiState.unreadNotificationCount,
                            onBackClick = { webHolder.getActive()?.goBack() },
                            onForwardClick = { webHolder.getActive()?.goForward() },
                            onRefreshClick = {
                                val tab = uiState.activeSection
                                viewModel.updateTabState(tab) {
                                    it.copy(errorMessage = null, errorCode = null, isLoading = true)
                                }
                                webHolder.reloadOrRetry(uiState.activeTabState.currentUrl)
                            },
                            onToggleBookmark = {
                                viewModel.toggleCurrentBookmark { added ->
                                    scope.launch {
                                        val msg = if (added) {
                                            R.string.toast_bookmark_added
                                        } else {
                                            R.string.toast_bookmark_removed
                                        }
                                        snackbarHostState.showSnackbar(context.getString(msg))
                                    }
                                }
                            },
                            onOpenBookmarks = { viewModel.setBookmarksSheetVisible(true) },
                            onOpenInviteQr = { viewModel.setInviteQrSheetVisible(true) },
                            onShareClick = {
                                shareUrl(
                                    context = context,
                                    title = uiState.activeTabState.pageTitle.ifBlank { "HomeTofy" },
                                    url = uiState.activeTabState.currentUrl,
                                )
                            },
                            onCopyLinkClick = {
                                copyToClipboard(context, uiState.activeTabState.currentUrl)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.toast_link_copied),
                                    )
                                }
                            },
                            onOpenInBrowserClick = {
                                openExternalUrl(context, uiState.activeTabState.currentUrl) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.toast_no_app),
                                        )
                                    }
                                }
                            },
                            onToggleDesktopMode = {
                                val next = !uiState.preferences.desktopMode
                                viewModel.setDesktopMode(next)
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(
                                            if (next) R.string.toast_desktop_on else R.string.toast_desktop_off,
                                        ),
                                    )
                                }
                            },
                            onToggleSyncColors = {
                                val next = !uiState.preferences.syncWebColors
                                viewModel.setSyncWebColors(next)
                                if (next) webHolder.refreshThemeExtraction()
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(
                                            if (next) R.string.toast_sync_on else R.string.toast_sync_off,
                                        ),
                                    )
                                }
                            },
                            onOpenSettings = { viewModel.setSettingsSheetVisible(true) },
                        )

                        if (showPermissionBanner) {
                            NotificationPermissionBanner(
                                onEnableClick = requestNotificationPermission,
                                onDismissClick = { viewModel.dismissNotificationBanner() },
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            // Single shared WebView container prevents competing Skia GPU mailboxes
                            if (uiState.preferencesLoaded) {
                                AndroidView(
                                    factory = { ctx ->
                                        FrameLayout(ctx).apply {
                                            webHolder.attachContainer(
                                                container = this,
                                                section = uiState.activeSection,
                                                initialUrl = uiState.activeTabState.currentUrl,
                                                bgArgb = targetWebBgArgb,
                                            )
                                        }
                                    },
                                    update = { _ ->
                                        // Avoid re-parenting or mutating WebView on unrelated recompositions.
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            val currentState = uiState.activeTabState
                            androidx.compose.animation.AnimatedVisibility(
                                visible = !currentState.hasLoadedOnce && currentState.errorMessage == null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                            ) {
                                HomeTofyLoadingOverlay(
                                    section = uiState.activeSection,
                                    progress = currentState.progress,
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = currentState.errorMessage != null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                            ) {
                                HomeTofyErrorOverlay(
                                    errorCode = currentState.errorCode,
                                    onRetry = {
                                        val tab = uiState.activeSection
                                        viewModel.updateTabState(tab) {
                                            it.copy(errorMessage = null, errorCode = null, isLoading = true)
                                        }
                                        webHolder.reloadOrRetry(currentState.currentUrl)
                                    },
                                    onOpenInBrowser = {
                                        openExternalUrl(context, currentState.currentUrl) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.toast_no_app),
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (fullscreenVideo != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            val v = fullscreenVideo.view
                            (v.parent as? ViewGroup)?.removeView(v)
                            addView(
                                v,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (uiState.showBookmarksSheet) {
            BookmarksSheet(
                bookmarks = uiState.preferences.bookmarks,
                discoveredLinks = uiState.discoveredLinks,
                activeSection = uiState.activeSection,
                isCurrentPageBookmarked = uiState.isCurrentPageBookmarked,
                onDismiss = { viewModel.setBookmarksSheetVisible(false) },
                onToggleCurrentBookmark = {
                    viewModel.toggleCurrentBookmark { added ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(
                                    if (added) R.string.toast_bookmark_added else R.string.toast_bookmark_removed,
                                ),
                            )
                        }
                    }
                },
                onOpenInviteQr = {
                    viewModel.setBookmarksSheetVisible(false)
                    viewModel.setInviteQrSheetVisible(true)
                },
                onOpenUrl = { url -> viewModel.openBookmarkOrUrl(url) },
                onDeleteBookmark = { url ->
                    viewModel.removeBookmark(url) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.toast_bookmark_removed),
                            )
                        }
                    }
                },
            )
        }

        if (uiState.showInviteQrSheet) {
            val qrBg = MaterialTheme.colorScheme.background.toArgb()
            val qrSurface = MaterialTheme.colorScheme.surfaceContainerHigh.toArgb()
            val qrAccent = MaterialTheme.colorScheme.primary.toArgb()
            val qrText = MaterialTheme.colorScheme.onSurface.toArgb()
            val qrCta = stringResource(id = R.string.qr_card_cta)

            InviteQrSheet(
                currentPageUrl = uiState.activeTabState.currentUrl,
                inviteUsername = uiState.preferences.inviteUsername,
                suggestedUsername = uiState.detectedInviteUsernameSuggestion,
                onInviteUsernameChange = { viewModel.setInviteUsername(it) },
                onDismiss = { viewModel.setInviteQrSheetVisible(false) },
                onCopyLink = { url ->
                    copyToClipboard(context, url)
                    scope.launch {
                        snackbarHostState.showSnackbar(context.getString(R.string.toast_link_copied))
                    }
                },
                onShareLink = { url ->
                    shareUrl(
                        context = context,
                        title = context.getString(R.string.app_name),
                        url = url,
                        inviteMessage = context.getString(R.string.qr_share_message, url),
                    )
                },
                onShareQrImage = { url ->
                    scope.launch {
                        val shared = withContext(Dispatchers.IO) {
                            QrInviteGenerator.shareInviteCardImage(
                                context = context,
                                url = url,
                                ctaText = qrCta,
                                bgArgb = qrBg,
                                surfaceArgb = qrSurface,
                                accentArgb = qrAccent,
                                textArgb = qrText,
                            )
                        }
                        if (!shared) {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.qr_error_sharing),
                            )
                        }
                    }
                },
            )
        }

        if (uiState.showSettingsSheet) {
            SettingsSheet(
                preferences = uiState.preferences,
                syncedPalette = uiState.activeSyncedPalette,
                hasNotificationPermission = uiState.hasNotificationPermission,
                onDismiss = { viewModel.setSettingsSheetVisible(false) },
                onThemeModeChange = { viewModel.setThemeMode(it) },
                onStartSectionChange = { viewModel.setStartSection(it) },
                onSyncWebColorsChange = { enabled ->
                    viewModel.setSyncWebColors(enabled)
                    if (enabled) webHolder.refreshThemeExtraction()
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(
                                if (enabled) R.string.toast_sync_on else R.string.toast_sync_off,
                            ),
                        )
                    }
                },
                onAutoHideHeaderChange = { viewModel.setAutoHideHeader(it) },
                onNotificationsEnabledChange = { enabled ->
                    viewModel.setNotificationsEnabled(enabled)
                    if (enabled && !notificationHelper.hasNotificationPermission()) {
                        requestNotificationPermission()
                    } else {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(
                                    if (enabled) R.string.toast_notifications_on else R.string.toast_notifications_off,
                                ),
                            )
                        }
                    }
                },
                onNotificationSoundChange = { viewModel.setNotificationSoundEnabled(it) },
                onNotificationVibrationChange = { viewModel.setNotificationVibrationEnabled(it) },
                onRequestNotificationPermission = requestNotificationPermission,
                onOpenInviteQr = {
                    viewModel.setSettingsSheetVisible(false)
                    viewModel.setInviteQrSheetVisible(true)
                },
                onTestNotification = {
                    if (!notificationHelper.hasNotificationPermission()) {
                        requestNotificationPermission()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.toast_notification_permission_needed),
                            )
                        }
                    } else {
                        val prefs = uiState.preferences
                        val sent = notificationHelper.showNotification(
                            title = context.getString(R.string.notification_test_title),
                            body = context.getString(R.string.notification_test_body),
                            targetUrl = uiState.activeTabState.currentUrl,
                            soundEnabled = prefs.notificationSoundEnabled,
                            vibrationEnabled = prefs.notificationVibrationEnabled,
                            skipDedupe = true,
                        )
                        if (sent) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.toast_notification_test_sent),
                                )
                            }
                        }
                    }
                },
                onKeepScreenAwakeChange = { viewModel.setKeepScreenAwake(it) },
                onDesktopModeChange = { enabled ->
                    viewModel.setDesktopMode(enabled)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(
                                if (enabled) R.string.toast_desktop_on else R.string.toast_desktop_off,
                            ),
                        )
                    }
                },
                onCompactHeaderChange = { viewModel.setCompactHeader(it) },
                onClearCache = {
                    webHolder.clearCache()
                    viewModel.setSettingsSheetVisible(false)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.toast_cache_cleared),
                        )
                    }
                },
                onRequestResetSession = {
                    viewModel.setSettingsSheetVisible(false)
                    viewModel.setResetCookiesDialogVisible(true)
                },
            )
        }

        if (uiState.showResetCookiesDialog) {
            ResetCookiesConfirmDialog(
                onDismiss = { viewModel.setResetCookiesDialogVisible(false) },
                onConfirm = {
                    viewModel.setResetCookiesDialogVisible(false)
                    unreadBaselines.clear()
                    viewModel.updateUnreadNotificationCount(0)
                    webHolder.clearCookiesAndReset(uiState.activeSection)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.toast_session_reset),
                        )
                    }
                },
            )
        }

        val canShowPromptDialog = uiState.showInviteUsernamePrompt &&
            uiState.fullscreenVideo == null &&
            !uiState.showInviteQrSheet &&
            !uiState.showSettingsSheet &&
            !uiState.showBookmarksSheet &&
            !uiState.showResetCookiesDialog &&
            (uiState.activeTabState.hasLoadedOnce || uiState.activeTabState.errorMessage != null)

        if (canShowPromptDialog) {
            InviteUsernamePromptDialog(
                suggestedUsername = uiState.detectedInviteUsernameSuggestion,
                onSave = { username ->
                    viewModel.saveInviteUsernameFromPrompt(username)
                    val displayUrl = HomeTofySection.formatDisplayPath(
                        HomeTofySection.buildInviteUrl(username),
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.toast_invite_username_saved, displayUrl),
                        )
                    }
                },
                onDismiss = { viewModel.dismissInviteUsernamePrompt() },
            )
        }
    }
}

@Composable
private fun NotificationPermissionBanner(
    onEnableClick: () -> Unit,
    onDismissClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notification_permission_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.notification_banner_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(id = R.string.notification_banner_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = onEnableClick,
                modifier = Modifier.testTag("enable_notifications_banner_button"),
            ) {
                Text(
                    text = stringResource(id = R.string.notification_banner_action),
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
            }
            IconButton(
                onClick = onDismissClick,
                modifier = Modifier.testTag("dismiss_notifications_banner_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.cd_close),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
    runCatching { context.startActivity(intent) }
}

private fun shareUrl(
    context: Context,
    title: String,
    url: String,
    inviteMessage: String? = null,
) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, inviteMessage ?: "$title\n$url")
    }
    val chooser = Intent.createChooser(
        sendIntent,
        context.getString(R.string.share_chooser_title),
    )
    runCatching { context.startActivity(chooser) }
}

private fun copyToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("HomeTofy URL", url))
}

private fun openExternalUrl(context: Context, url: String, onError: () -> Unit) {
    try {
        val intent = if (url.startsWith("intent://")) {
            Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        context.startActivity(intent)
    } catch (_: Exception) {
        onError()
    }
}
