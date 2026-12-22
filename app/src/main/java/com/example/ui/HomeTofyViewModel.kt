package com.example.ui

import android.app.Application
import android.view.View
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HomeTofyPreferences
import com.example.data.HomeTofyPreferencesRepository
import com.example.model.BookmarkItem
import com.example.model.DiscoveredWebLink
import com.example.model.HomeTofySection
import com.example.model.TabWebState
import com.example.model.ThemeMode
import com.example.model.WebThemePalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FullscreenVideoState(
    val view: View,
    val callback: WebChromeClient.CustomViewCallback,
)

data class HomeTofyUiState(
    val activeSection: HomeTofySection = HomeTofySection.HOME,
    val tabStates: Map<HomeTofySection, TabWebState> = HomeTofySection.entries.associateWith {
        TabWebState(section = it)
    },
    val initializedSections: Set<HomeTofySection> = setOf(HomeTofySection.HOME),
    val discoveredLinks: List<DiscoveredWebLink> = emptyList(),
    val preferences: HomeTofyPreferences = HomeTofyPreferences(),
    val preferencesLoaded: Boolean = false,
    val isHeaderHiddenByScroll: Boolean = false,
    val unreadNotificationCount: Int = 0,
    val hasNotificationPermission: Boolean = false,
    val notificationBannerDismissed: Boolean = false,
    val showBookmarksSheet: Boolean = false,
    val showInviteQrSheet: Boolean = false,
    val showInviteUsernamePrompt: Boolean = false,
    val detectedInviteUsernameSuggestion: String = "",
    val showSettingsSheet: Boolean = false,
    val showResetCookiesDialog: Boolean = false,
    val fullscreenVideo: FullscreenVideoState? = null,
    val pendingDeepLinkUrl: String? = null,
) {
    val activeTabState: TabWebState
        get() = tabStates[activeSection] ?: TabWebState(section = activeSection)

    /** Returns the live extracted palette from hometofy.com when color sync is enabled. */
    val activeSyncedPalette: WebThemePalette?
        get() = if (preferences.syncWebColors) {
            activeTabState.webPalette ?: preferences.cachedWebPalette
        } else {
            null
        }

    val isCurrentPageBookmarked: Boolean
        get() {
            val normalized = activeTabState.currentUrl.trimEnd('/')
            return preferences.bookmarks.any { it.url.trimEnd('/') == normalized }
        }
}

class HomeTofyViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = HomeTofyPreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(HomeTofyUiState())
    val uiState: StateFlow<HomeTofyUiState> = _uiState.asStateFlow()

    private var appliedInitialStartTab = false
    private var lastPersistedPalette: WebThemePalette? = null

    init {
        viewModelScope.launch {
            val initialPrefs = preferencesRepository.preferencesFlow.first()
            lastPersistedPalette = initialPrefs.cachedWebPalette
            _uiState.update { current ->
                val startSection = if (!appliedInitialStartTab && current.pendingDeepLinkUrl == null) {
                    appliedInitialStartTab = true
                    initialPrefs.startSection
                } else {
                    current.activeSection
                }
                val shouldPromptForUsername = initialPrefs.inviteUsername.isBlank() &&
                    !initialPrefs.inviteUsernamePromptDismissed
                current.copy(
                    preferences = initialPrefs,
                    preferencesLoaded = true,
                    activeSection = startSection,
                    initializedSections = setOf(startSection),
                    showInviteUsernamePrompt = shouldPromptForUsername,
                )
            }

            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs, preferencesLoaded = true) }
            }
        }
    }

    fun selectSection(section: HomeTofySection) {
        _uiState.update { current ->
            current.copy(
                activeSection = section,
                initializedSections = current.initializedSections + section,
                isHeaderHiddenByScroll = false,
            )
        }
    }

    fun handleIncomingDeepLink(url: String?) {
        if (url.isNullOrBlank()) return
        if (!HomeTofySection.isHomeTofyHost(url)) return
        val targetSection = HomeTofySection.resolveForUrl(url) ?: HomeTofySection.HOME
        appliedInitialStartTab = true
        _uiState.update { current ->
            val updatedTab = (current.tabStates[targetSection] ?: TabWebState(targetSection)).copy(
                currentUrl = url,
                errorMessage = null,
                errorCode = null,
                isLoading = true,
            )
            current.copy(
                activeSection = targetSection,
                initializedSections = current.initializedSections + targetSection,
                tabStates = current.tabStates + (targetSection to updatedTab),
                pendingDeepLinkUrl = url,
                isHeaderHiddenByScroll = false,
            )
        }
    }

    fun consumePendingDeepLink() {
        _uiState.update { it.copy(pendingDeepLinkUrl = null) }
    }

    fun openBookmarkOrUrl(url: String) {
        val targetSection = HomeTofySection.resolveForUrl(url) ?: _uiState.value.activeSection
        _uiState.update { current ->
            val updatedTab = (current.tabStates[targetSection] ?: TabWebState(targetSection)).copy(
                currentUrl = url,
                errorMessage = null,
                errorCode = null,
                isLoading = true,
            )
            current.copy(
                activeSection = targetSection,
                initializedSections = current.initializedSections + targetSection,
                tabStates = current.tabStates + (targetSection to updatedTab),
                showBookmarksSheet = false,
                pendingDeepLinkUrl = url,
                isHeaderHiddenByScroll = false,
            )
        }
    }

    fun updateTabState(section: HomeTofySection, transform: (TabWebState) -> TabWebState) {
        _uiState.update { current ->
            val existing = current.tabStates[section] ?: TabWebState(section)
            current.copy(tabStates = current.tabStates + (section to transform(existing)))
        }
    }

    fun onWebThemeDetected(section: HomeTofySection, palette: WebThemePalette) {
        _uiState.update { current ->
            val existing = current.tabStates[section] ?: TabWebState(section)
            if (existing.webPalette == palette) return@update current
            current.copy(
                tabStates = current.tabStates + (section to existing.copy(webPalette = palette)),
            )
        }
        if (lastPersistedPalette != palette) {
            lastPersistedPalette = palette
            viewModelScope.launch {
                preferencesRepository.saveCachedWebPalette(palette)
            }
        }
    }

    fun onWebLinksDetected(links: List<DiscoveredWebLink>) {
        _uiState.update { current ->
            val merged = (current.discoveredLinks + links)
                .distinctBy { it.url.trimEnd('/') }
                .take(10)
            current.copy(discoveredLinks = merged)
        }
    }

    fun setHeaderHiddenByScroll(hidden: Boolean) {
        if (!_uiState.value.preferences.autoHideHeader) {
            if (_uiState.value.isHeaderHiddenByScroll) {
                _uiState.update { it.copy(isHeaderHiddenByScroll = false) }
            }
            return
        }
        if (_uiState.value.isHeaderHiddenByScroll != hidden) {
            _uiState.update { it.copy(isHeaderHiddenByScroll = hidden) }
        }
    }

    fun setFullscreenVideo(state: FullscreenVideoState?) {
        _uiState.update { it.copy(fullscreenVideo = state) }
    }

    fun setBookmarksSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showBookmarksSheet = visible) }
    }

    fun setInviteQrSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showInviteQrSheet = visible) }
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = visible) }
    }

    fun setResetCookiesDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showResetCookiesDialog = visible) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setStartSection(section: HomeTofySection) {
        viewModelScope.launch { preferencesRepository.setStartSection(section) }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setKeepScreenAwake(enabled) }
    }

    fun setDesktopMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDesktopMode(enabled) }
    }

    fun setCompactHeader(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCompactHeader(enabled) }
    }

    fun setSyncWebColors(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSyncWebColors(enabled) }
    }

    fun setAutoHideHeader(enabled: Boolean) {
        if (!enabled) {
            _uiState.update { it.copy(isHeaderHiddenByScroll = false) }
        }
        viewModelScope.launch { preferencesRepository.setAutoHideHeader(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationsEnabled(enabled) }
    }

    fun setNotificationSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationSoundEnabled(enabled) }
    }

    fun setNotificationVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationVibrationEnabled(enabled) }
    }

    fun setInviteUsername(username: String) {
        viewModelScope.launch { preferencesRepository.setInviteUsername(username) }
    }

    fun saveInviteUsernameFromPrompt(username: String) {
        val exact = HomeTofySection.sanitizeInviteUsername(username)
        if (exact.isEmpty()) return
        _uiState.update { it.copy(showInviteUsernamePrompt = false) }
        viewModelScope.launch { preferencesRepository.setInviteUsername(exact) }
    }

    fun dismissInviteUsernamePrompt() {
        _uiState.update { it.copy(showInviteUsernamePrompt = false) }
        viewModelScope.launch { preferencesRepository.setInviteUsernamePromptDismissed(true) }
    }

    fun onDetectedInviteUsername(username: String) {
        val exact = HomeTofySection.sanitizeInviteUsername(username)
        if (exact.length < 2) return
        _uiState.update { current ->
            if (current.preferences.inviteUsername.isNotBlank()) return@update current
            if (current.detectedInviteUsernameSuggestion == exact) return@update current
            current.copy(detectedInviteUsernameSuggestion = exact)
        }
    }

    fun updateNotificationPermission(granted: Boolean) {
        _uiState.update { it.copy(hasNotificationPermission = granted) }
    }

    fun dismissNotificationBanner() {
        _uiState.update { it.copy(notificationBannerDismissed = true) }
    }

    fun updateUnreadNotificationCount(count: Int) {
        _uiState.update { it.copy(unreadNotificationCount = count.coerceAtLeast(0)) }
    }

    fun toggleCurrentBookmark(onResult: (Boolean) -> Unit) {
        val state = _uiState.value
        val activeTab = state.activeTabState
        val title = activeTab.pageTitle.ifBlank {
            HomeTofySection.formatDisplayPath(activeTab.currentUrl)
        }
        val item = BookmarkItem(
            url = activeTab.currentUrl,
            title = title,
            sectionId = state.activeSection.id,
        )
        viewModelScope.launch {
            val added = preferencesRepository.toggleBookmark(item)
            onResult(added)
        }
    }

    fun removeBookmark(url: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            preferencesRepository.removeBookmark(url)
            onComplete()
        }
    }
}
