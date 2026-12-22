package com.example.ui.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.DiscoveredWebLink
import com.example.model.HomeTofySection
import com.example.model.TabWebState
import com.example.model.WebThemePalette
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"

private const val MAX_AUTO_RENDERER_RECOVERIES = 2

/**
 * Read-only script that inspects the live computed colors and top-level navigation links
 * of hometofy.com so the native Android app chrome adapts seamlessly to the real website.
 */
private const val EXTRACT_THEME_AND_LINKS_JS = """
(function() {
  try {
    function isTransparent(c) {
      if (!c) return true;
      var s = c.trim().toLowerCase();
      if (s === 'transparent' || s === 'none' || s === 'initial' || s === 'inherit') return true;
      var m = s.match(/rgba?\(\s*[\d.]+\s*,\s*[\d.]+\s*,\s*[\d.]+(?:\s*,\s*([\d.]+))?\s*\)/);
      if (m && m[1] !== undefined && parseFloat(m[1]) < 0.15) return true;
      return false;
    }

    function parseRgb(c) {
      if (!c) return null;
      var s = c.trim();
      var hex = s.match(/^#([0-9a-f]{3}|[0-9a-f]{6})$/i);
      if (hex) {
        var h = hex[1];
        if (h.length === 3) h = h[0]+h[0]+h[1]+h[1]+h[2]+h[2];
        return [parseInt(h.substr(0,2),16), parseInt(h.substr(2,2),16), parseInt(h.substr(4,2),16)];
      }
      var m = s.match(/rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)/i);
      if (m) {
        var a = m[4] !== undefined ? parseFloat(m[4]) : 1;
        if (a < 0.18) return null;
        return [Math.round(parseFloat(m[1])), Math.round(parseFloat(m[2])), Math.round(parseFloat(m[3]))];
      }
      return null;
    }

    function saturation(rgb) {
      if (!rgb) return 0;
      var r = rgb[0]/255, g = rgb[1]/255, b = rgb[2]/255;
      var mx = Math.max(r, g, b), mn = Math.min(r, g, b);
      if (mx === mn) return 0;
      var d = mx - mn;
      var l = (mx + mn) / 2;
      return l > 0.5 ? d / (2 - mx - mn) : d / (mx + mn);
    }

    function luminance(rgb) {
      if (!rgb) return 0.1;
      return (0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]) / 255;
    }

    function effectiveBg(el) {
      var cur = el;
      while (cur && cur.nodeType === 1) {
        var bg = getComputedStyle(cur).backgroundColor;
        if (!isTransparent(bg)) return bg;
        cur = cur.parentElement;
      }
      return '';
    }

    var metaThemeEl = document.querySelector('meta[name="theme-color"]');
    var metaTheme = metaThemeEl ? metaThemeEl.getAttribute('content') : '';

    var bodyStyle = getComputedStyle(document.body);
    var htmlStyle = getComputedStyle(document.documentElement);
    var bg = effectiveBg(document.body) || effectiveBg(document.documentElement) || metaTheme || '';
    var text = bodyStyle.color || '';

    var headerEl = document.querySelector('header, nav[role="navigation"], [class*="navbar"], [class*="header"], nav');
    var surface = headerEl ? effectiveBg(headerEl) : '';
    if (!surface) {
      var cardEl = document.querySelector('main section, article, aside, [class*="card"], [class*="sidebar"]');
      surface = cardEl ? effectiveBg(cardEl) : '';
    }
    if (!surface) surface = bg;

    var varNames = [
      '--primary', '--brand', '--accent', '--color-primary', '--color-accent',
      '--color-brand', '--theme-primary', '--main-color', '--highlight', '--ring',
      '--hometofy-primary', '--tofy-primary', '--btn-primary'
    ];
    var accent = '';
    var bestSat = 0;

    function considerAccent(raw) {
      if (!raw || raw.indexOf('gradient') !== -1) return;
      var rgb = parseRgb(raw);
      if (!rgb) return;
      var sat = saturation(rgb);
      var lum = luminance(rgb);
      if (sat > 0.28 && lum > 0.14 && lum < 0.88 && sat > bestSat) {
        bestSat = sat;
        accent = 'rgb(' + rgb[0] + ',' + rgb[1] + ',' + rgb[2] + ')';
      }
    }

    for (var i = 0; i < varNames.length; i++) {
      var val = htmlStyle.getPropertyValue(varNames[i]).trim();
      if (val && !/^\d+\s+\d+%?\s+\d+%?/.test(val)) {
        considerAccent(val);
      }
    }
    if (metaTheme) considerAccent(metaTheme);

    var candidates = document.querySelectorAll(
      'button, a[class*="btn"], a[class*="active"], [aria-current="page"], [class*="badge"], [class*="live"], [class*="primary"], [class*="accent"], header a, nav a'
    );
    var limit = Math.min(candidates.length, 48);
    for (var j = 0; j < limit; j++) {
      var cs = getComputedStyle(candidates[j]);
      considerAccent(cs.backgroundColor);
      considerAccent(cs.color);
      considerAccent(cs.borderTopColor);
    }

    var seen = {};
    var links = [];
    var navAnchors = document.querySelectorAll('header a[href], nav a[href], aside a[href]');
    for (var k = 0; k < navAnchors.length && links.length < 8; k++) {
      var a = navAnchors[k];
      var href = a.href || '';
      if (!href || (href.indexOf('https://hometofy.com') !== 0 && href.indexOf('https://www.hometofy.com') !== 0)) continue;
      var cleanHref = href.replace(/#.*$/, '').replace(/\/+$/, '');
      if (cleanHref === 'https://hometofy.com' ||
          cleanHref === 'https://www.hometofy.com' ||
          cleanHref === 'https://hometofy.com/live' ||
          cleanHref === 'https://hometofy.com/watch' ||
          cleanHref === 'https://hometofy.com/social') continue;
      if (seen[cleanHref]) continue;
      var label = (a.innerText || a.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim();
      if (label.length < 2 || label.length > 26) continue;
      seen[cleanHref] = true;
      links.push({ title: label, url: href });
    }

    var detectedUsername = '';
    var userAnchors = document.querySelectorAll('a[href*="/invite/"], header a[href], nav a[href], aside a[href]');
    for (var u = 0; u < userAnchors.length && !detectedUsername; u++) {
      var uhref = userAnchors[u].href || '';
      if (!uhref || (uhref.indexOf('https://hometofy.com') !== 0 && uhref.indexOf('https://www.hometofy.com') !== 0)) continue;
      var mInv = uhref.match(/\/invite\/([^/?#]{2,64})/);
      if (mInv) { detectedUsername = mInv[1]; break; }
      var mAt = uhref.match(/\/@([^/?#]{2,64})/);
      if (mAt) { detectedUsername = mAt[1]; break; }
      var mProf = uhref.match(/\/(?:profile|perfil|u|user|usuario)\/([^/?#]{2,64})/);
      if (mProf && !/^(me|settings|edit|ajustes|config)$/i.test(mProf[1])) {
        detectedUsername = mProf[1];
        break;
      }
    }

    return JSON.stringify({
      bg: bg,
      surface: surface,
      accent: accent,
      text: text,
      themeColor: metaTheme,
      links: links,
      detectedUsername: detectedUsername
    });
  } catch (e) {
    return '';
  }
})();
"""

/**
 * Bridges HomeTofy web notifications (window.Notification, ServiceWorker showNotification,
 * page title counters, and unread bell badges) to native Android NotificationManager.
 */
private const val INSTALL_NOTIFICATION_BRIDGE_JS = """
(function() {
  try {
    if (!window.HomeTofyAndroid) return;
    if (window.__htNotifInstalled) return;
    window.__htNotifInstalled = true;

    var host = (location.hostname || '').toLowerCase();
    if (host !== 'hometofy.com' && !host.endsWith('.hometofy.com')) return;

    function NativeNotification(title, options) {
      options = options || {};
      var body = options.body ? String(options.body) : '';
      var targetUrl = (options.data && options.data.url) ? String(options.data.url) : location.href;
      this.title = String(title || 'HomeTofy');
      this.body = body;
      this.tag = options.tag || '';
      this.onclick = null;
      this.onclose = null;
      try {
        window.HomeTofyAndroid.postNotification(this.title, body, targetUrl);
      } catch (e) {}
    }

    NativeNotification.permission = (function() {
      try {
        return window.HomeTofyAndroid.isNotificationPermissionGranted() ? 'granted' : 'default';
      } catch (e) {
        return 'default';
      }
    })();

    NativeNotification.requestPermission = function(cb) {
      var res = 'default';
      try {
        res = window.HomeTofyAndroid.requestNotificationPermission() ? 'granted' : 'default';
        NativeNotification.permission = res;
      } catch (e) {}
      if (typeof cb === 'function') cb(res);
      return Promise.resolve(res);
    };

    NativeNotification.prototype.close = function() {
      if (typeof this.onclose === 'function') this.onclose();
    };

    try {
      window.Notification = NativeNotification;
    } catch (e) {}

    if (typeof ServiceWorkerRegistration !== 'undefined' && ServiceWorkerRegistration.prototype) {
      var origShow = ServiceWorkerRegistration.prototype.showNotification;
      ServiceWorkerRegistration.prototype.showNotification = function(title, options) {
        options = options || {};
        try {
          var body = options.body ? String(options.body) : '';
          var url = (options.data && options.data.url) ? String(options.data.url) : location.href;
          window.HomeTofyAndroid.postNotification(String(title || 'HomeTofy'), body, url);
        } catch (e) {}
        if (typeof origShow === 'function') {
          try { return origShow.apply(this, arguments); } catch (e) {}
        }
        return Promise.resolve();
      };
    }

    var lastUnread = -1;
    function readUnreadCount() {
      var count = 0;
      var titleMatch = (document.title || '').match(/^[\(\[]\s*(\d+)\s*[\)\]]/);
      if (titleMatch) {
        count = Math.max(count, parseInt(titleMatch[1], 10) || 0);
      }
      var selectors = [
        '[aria-label*="notif" i]',
        '[title*="notif" i]',
        '[href*="notif" i]',
        '[class*="notif" i]',
        '[data-testid*="notif" i]',
        '[class*="unread" i]',
        '[class*="badge" i]'
      ];
      var nodes = document.querySelectorAll(selectors.join(','));
      var limit = Math.min(nodes.length, 40);
      for (var i = 0; i < limit; i++) {
        var el = nodes[i];
        if (!el || !el.innerText) continue;
        var inChrome = el.closest('header, nav, [role="navigation"]') !== null ||
          /notif|unread/i.test((el.className || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.getAttribute('href') || ''));
        if (!inChrome) continue;
        var txt = el.innerText.replace(/\s+/g, ' ').trim();
        var m = txt.match(/^(\d{1,3})\+?$/);
        if (m) {
          var val = parseInt(m[1], 10);
          if (val > 0 && val <= 999) {
            count = Math.max(count, val);
          }
        }
      }
      if (count !== lastUnread) {
        lastUnread = count;
        try {
          window.HomeTofyAndroid.onUnreadCountChanged(count, location.href);
        } catch (e) {}
      }
    }

    setTimeout(readUnreadCount, 1200);
    setInterval(readUnreadCount, 10000);

    var titleEl = document.querySelector('title');
    if (titleEl) {
      var titleObserver = new MutationObserver(function() {
        readUnreadCount();
      });
      titleObserver.observe(titleEl, { childList: true, characterData: true, subtree: true });
    }
  } catch (e) {}
})();
"""

interface HomeTofyWebCallbacks {
    fun onTabStateUpdate(section: HomeTofySection, transform: (TabWebState) -> TabWebState)
    fun onWebThemeDetected(section: HomeTofySection, palette: WebThemePalette)
    fun onWebLinksDetected(links: List<DiscoveredWebLink>)
    fun onInviteUsernameDetected(username: String)
    fun onScrollDirectionChanged(hideChrome: Boolean)
    fun onSectionLinkDetected(section: HomeTofySection, url: String)
    fun onExternalUrlRequested(url: String)
    fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onHideCustomView()
    fun onShowFileChooser(
        callback: ValueCallback<Array<Uri>>,
        params: WebChromeClient.FileChooserParams?,
    ): Boolean
    fun onWebNotificationReceived(title: String, body: String, url: String)
    fun onUnreadCountDetected(section: HomeTofySection, count: Int, url: String)
    fun isNotificationPermissionGranted(): Boolean
    fun onWebRequestsNotificationPermission()
    fun onRendererRecovered()
}

/**
 * Manages a single active Chromium WebView shared across all HomeTofy sections.
 * Keeping exactly one WebView alive eliminates competing GPU/Skia texture mailboxes
 * and drastically reduces renderer process crashes on Android emulators and low-RAM devices.
 */
class HomeTofyWebViewHolder(
    private val context: Context,
    private val callbacks: HomeTofyWebCallbacks,
) {
    private var activeWebView: WebView? = null
    private var activeSection: HomeTofySection = HomeTofySection.HOME
    private var containerView: ViewGroup? = null
    private var desktopModeEnabled: Boolean = false
    private var baseUserAgent: String = ""
    private var lastAppliedBgArgb: Int = Color.parseColor("#0D0E12")
    private var consecutiveCrashCount: Int = 0
    private var isDestroyed: Boolean = false
    private val sectionLastUrls = mutableMapOf<HomeTofySection, String>()
    private val pendingRunnables = mutableListOf<Runnable>()

    fun attachContainer(container: ViewGroup, section: HomeTofySection, initialUrl: String, bgArgb: Int) {
        if (isDestroyed) return
        containerView = container
        activeSection = section
        lastAppliedBgArgb = bgArgb
        val wv = activeWebView ?: createWebView(initialUrl, bgArgb).also { activeWebView = it }
        if (wv.parent !== container) {
            (wv.parent as? ViewGroup)?.removeView(wv)
            container.removeAllViews()
            container.addView(
                wv,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
    }

    fun getActive(): WebView? = activeWebView

    fun navigateToSection(section: HomeTofySection, targetUrl: String? = null) {
        if (isDestroyed) return
        callbacks.onScrollDirectionChanged(false)
        val wv = activeWebView
        val urlToLoad = targetUrl
            ?: sectionLastUrls[section]
            ?: section.baseUrl

        activeSection = section
        sectionLastUrls[section] = urlToLoad

        if (wv == null) {
            containerView?.let { attachContainer(it, section, urlToLoad, lastAppliedBgArgb) }
            return
        }

        if (wv.url?.trimEnd('/') != urlToLoad.trimEnd('/')) {
            cancelPendingCallbacks(wv)
            wv.loadUrl(urlToLoad)
        }
    }

    fun reloadSectionHome(section: HomeTofySection) {
        if (isDestroyed) return
        callbacks.onScrollDirectionChanged(false)
        activeSection = section
        sectionLastUrls[section] = section.baseUrl
        val wv = activeWebView
        if (wv == null) {
            containerView?.let { attachContainer(it, section, section.baseUrl, lastAppliedBgArgb) }
            return
        }
        cancelPendingCallbacks(wv)
        if (wv.url?.trimEnd('/') != section.baseUrl.trimEnd('/')) {
            wv.loadUrl(section.baseUrl)
        } else {
            wv.scrollTo(0, 0)
            wv.reload()
        }
    }

    fun reloadOrRetry(url: String) {
        if (isDestroyed) return
        val wv = activeWebView
        if (wv == null) {
            consecutiveCrashCount = 0
            containerView?.let { attachContainer(it, activeSection, url, lastAppliedBgArgb) }
            return
        }
        cancelPendingCallbacks(wv)
        if (wv.url.isNullOrBlank()) {
            wv.loadUrl(url)
        } else {
            wv.reload()
        }
    }

    fun loadUrl(section: HomeTofySection, url: String) {
        if (isDestroyed) return
        activeSection = section
        sectionLastUrls[section] = url
        val wv = activeWebView
        if (wv == null) {
            containerView?.let { attachContainer(it, section, url, lastAppliedBgArgb) }
            return
        }
        cancelPendingCallbacks(wv)
        if (wv.url?.trimEnd('/') != url.trimEnd('/')) {
            wv.loadUrl(url)
        } else {
            wv.reload()
        }
    }

    fun applyBackgroundColor(bgArgb: Int) {
        if (bgArgb == lastAppliedBgArgb) return
        lastAppliedBgArgb = bgArgb
        activeWebView?.setBackgroundColor(bgArgb)
    }

    fun refreshThemeExtraction() {
        val wv = activeWebView ?: return
        extractThemeAndLinks(activeSection, wv)
    }

    fun setDesktopMode(enabled: Boolean, reload: Boolean) {
        if (desktopModeEnabled == enabled) return
        desktopModeEnabled = enabled
        activeWebView?.let { webView ->
            applyUserAgent(webView, enabled)
            webView.settings.useWideViewPort = true
            webView.settings.loadWithOverviewMode = true
            if (reload) webView.reload()
        }
    }

    fun clearCache() {
        activeWebView?.clearCache(true)
    }

    fun clearCookiesAndReset(section: HomeTofySection) {
        sectionLastUrls.clear()
        activeSection = section
        val cookieManager = CookieManager.getInstance()
        cookieManager.removeAllCookies {
            cookieManager.flush()
        }
        activeWebView?.let { wv ->
            cancelPendingCallbacks(wv)
            wv.clearHistory()
            wv.clearCache(true)
            wv.clearFormData()
            wv.loadUrl(section.baseUrl)
        }
    }

    fun onHostResume() {
        activeWebView?.onResume()
    }

    fun onHostPause() {
        CookieManager.getInstance().flush()
        activeWebView?.onPause()
    }

    fun destroyAll() {
        isDestroyed = true
        destroyCurrentWebView()
        containerView = null
    }

    private fun destroyCurrentWebView() {
        val wv = activeWebView ?: return
        activeWebView = null
        cancelPendingCallbacks(wv)
        runCatching { wv.removeJavascriptInterface("HomeTofyAndroid") }
        runCatching { wv.stopLoading() }
        runCatching { (wv.parent as? ViewGroup)?.removeView(wv) }
        runCatching { wv.destroy() }
    }

    private fun scheduleOnWebView(webView: WebView, delayMs: Long, action: () -> Unit) {
        val runnable = object : Runnable {
            override fun run() {
                pendingRunnables.remove(this)
                if (!isDestroyed && activeWebView === webView) {
                    action()
                }
            }
        }
        pendingRunnables.add(runnable)
        webView.postDelayed(runnable, delayMs)
    }

    private fun cancelPendingCallbacks(webView: WebView) {
        pendingRunnables.forEach { webView.removeCallbacks(it) }
        pendingRunnables.clear()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(initialUrl: String, bgArgb: Int): WebView {
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            // Keep default layer type so Chromium does not double-allocate offscreen Skia textures
            setLayerType(View.LAYER_TYPE_NONE, null)
            setBackgroundColor(bgArgb)
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
            }

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = true
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                cacheMode = WebSettings.LOAD_DEFAULT
                if (baseUserAgent.isEmpty()) {
                    baseUserAgent = userAgentString.orEmpty()
                }
            }

            applyUserAgent(this, desktopModeEnabled)

            CookieManager.getInstance().let { cookieManager ->
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)
            }

            addJavascriptInterface(
                HomeTofyNotificationJsBridge(this, callbacks) { activeSection },
                "HomeTofyAndroid",
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                var accumDelta = 0
                setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                    val dy = scrollY - oldScrollY
                    if (scrollY <= 48) {
                        accumDelta = 0
                        callbacks.onScrollDirectionChanged(false)
                    } else if (dy > 0) {
                        accumDelta = if (accumDelta < 0) dy else accumDelta + dy
                        if (accumDelta > 110) {
                            callbacks.onScrollDirectionChanged(true)
                            accumDelta = 0
                        }
                    } else if (dy < 0) {
                        accumDelta = if (accumDelta > 0) dy else accumDelta + dy
                        if (accumDelta < -70) {
                            callbacks.onScrollDirectionChanged(false)
                            accumDelta = 0
                        }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    // Always return true to prevent Chromium renderer crash from killing the app.
                    if (isDestroyed) return true
                    val failedUrl = sectionLastUrls[activeSection] ?: activeSection.baseUrl
                    val targetSection = activeSection
                    destroyCurrentWebView()

                    if (consecutiveCrashCount < MAX_AUTO_RENDERER_RECOVERIES) {
                        consecutiveCrashCount += 1
                        val container = containerView
                        if (container != null) {
                            container.post {
                                if (!isDestroyed) {
                                    callbacks.onTabStateUpdate(targetSection) { state ->
                                        state.copy(
                                            currentUrl = failedUrl,
                                            isLoading = true,
                                            hasLoadedOnce = false,
                                            errorMessage = null,
                                            errorCode = null,
                                        )
                                    }
                                    attachContainer(container, targetSection, failedUrl, lastAppliedBgArgb)
                                    callbacks.onRendererRecovered()
                                }
                            }
                        }
                    } else {
                        callbacks.onTabStateUpdate(targetSection) { state ->
                            state.copy(
                                currentUrl = failedUrl,
                                isLoading = false,
                                errorMessage = "Renderer interrupted",
                                errorCode = "RENDERER_CRASH",
                            )
                        }
                    }
                    return true
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val uri = request?.url ?: return false
                    val url = uri.toString()
                    val scheme = uri.scheme?.lowercase().orEmpty()

                    if (scheme != "http" && scheme != "https") {
                        callbacks.onExternalUrlRequested(url)
                        return true
                    }

                    if (HomeTofySection.isHomeTofyHost(url)) {
                        val matchedSection = HomeTofySection.resolveForUrl(url)
                        if (matchedSection != null && matchedSection != activeSection && request.isForMainFrame) {
                            activeSection = matchedSection
                            sectionLastUrls[matchedSection] = url
                            callbacks.onSectionLinkDetected(matchedSection, url)
                        }
                        return false
                    }

                    if (HomeTofySection.isAuthHost(url)) {
                        return false
                    }

                    callbacks.onExternalUrlRequested(url)
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    val safeUrl = url ?: activeSection.baseUrl
                    val section = HomeTofySection.resolveForUrl(safeUrl) ?: activeSection
                    activeSection = section
                    sectionLastUrls[section] = safeUrl
                    callbacks.onScrollDirectionChanged(false)
                    callbacks.onTabStateUpdate(section) { state ->
                        state.copy(
                            currentUrl = safeUrl,
                            isLoading = true,
                            errorMessage = null,
                            errorCode = null,
                            canGoBack = view?.canGoBack() ?: state.canGoBack,
                            canGoForward = view?.canGoForward() ?: state.canGoForward,
                        )
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    consecutiveCrashCount = 0
                    val safeUrl = url ?: activeSection.baseUrl
                    val section = HomeTofySection.resolveForUrl(safeUrl) ?: activeSection
                    activeSection = section
                    sectionLastUrls[section] = safeUrl
                    val pageTitle = view?.title?.trim().orEmpty()
                    CookieManager.getInstance().flush()
                    callbacks.onTabStateUpdate(section) { state ->
                        state.copy(
                            currentUrl = safeUrl,
                            pageTitle = if (pageTitle.startsWith("http")) state.pageTitle else pageTitle,
                            isLoading = false,
                            hasLoadedOnce = true,
                            progress = 100,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false,
                        )
                    }
                    if (view != null && HomeTofySection.isHomeTofyHost(safeUrl)) {
                        view.evaluateJavascript(INSTALL_NOTIFICATION_BRIDGE_JS, null)
                        extractThemeAndLinks(section, view)
                        scheduleOnWebView(view, 900L) {
                            view.evaluateJavascript(INSTALL_NOTIFICATION_BRIDGE_JS, null)
                            extractThemeAndLinks(section, view)
                        }
                    }
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    val safeUrl = url ?: return
                    val section = HomeTofySection.resolveForUrl(safeUrl) ?: activeSection
                    activeSection = section
                    sectionLastUrls[section] = safeUrl
                    callbacks.onTabStateUpdate(section) { state ->
                        state.copy(
                            currentUrl = safeUrl,
                            canGoBack = view?.canGoBack() ?: state.canGoBack,
                            canGoForward = view?.canGoForward() ?: state.canGoForward,
                        )
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame != true) return
                    val description = error?.description?.toString().orEmpty()
                    val code = error?.errorCode?.toString()
                    callbacks.onTabStateUpdate(activeSection) { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = description.ifBlank { "Error de red" },
                            errorCode = code,
                            canGoBack = view?.canGoBack() ?: state.canGoBack,
                            canGoForward = view?.canGoForward() ?: state.canGoForward,
                        )
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    callbacks.onTabStateUpdate(activeSection) { state ->
                        state.copy(
                            progress = newProgress,
                            isLoading = newProgress in 1..99,
                            hasLoadedOnce = state.hasLoadedOnce || newProgress >= 75,
                        )
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    val clean = title?.trim().orEmpty()
                    if (clean.isNotEmpty() && !clean.startsWith("http")) {
                        callbacks.onTabStateUpdate(activeSection) { state ->
                            state.copy(pageTitle = clean)
                        }
                    }
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        callbacks.onShowCustomView(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    callbacks.onHideCustomView()
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                ): Boolean {
                    if (filePathCallback == null) return false
                    return callbacks.onShowFileChooser(filePathCallback, fileChooserParams)
                }
            }

            loadUrl(initialUrl)
        }
        return webView
    }

    private fun extractThemeAndLinks(section: HomeTofySection, webView: WebView) {
        if (isDestroyed || activeWebView !== webView) return
        val currentUrl = webView.url ?: return
        if (!HomeTofySection.isHomeTofyHost(currentUrl)) return
        webView.evaluateJavascript(EXTRACT_THEME_AND_LINKS_JS) { rawResult ->
            if (isDestroyed || activeWebView !== webView) return@evaluateJavascript
            if (rawResult.isNullOrBlank() || rawResult == "null") return@evaluateJavascript
            runCatching {
                val decoded = JSONObject("{\"v\":$rawResult}").optString("v")
                if (decoded.isBlank()) return@runCatching
                val json = JSONObject(decoded)

                val bgArgb = parseCssColor(json.optString("bg"))
                    ?: parseCssColor(json.optString("themeColor"))
                if (bgArgb != null) {
                    val isDark = colorLuminance(bgArgb) < 0.48
                    val surfaceArgb = parseCssColor(json.optString("surface")) ?: bgArgb
                    val textArgb = parseCssColor(json.optString("text"))
                        ?: if (isDark) Color.parseColor("#F3F4F6") else Color.parseColor("#111318")
                    val accentArgb = parseCssColor(json.optString("accent"))
                        ?.takeIf { isVibrantColor(it) }
                        ?: parseCssColor(json.optString("themeColor"))
                            ?.takeIf { isVibrantColor(it) }
                        ?: section.fallbackAccent.let {
                            Color.rgb(
                                (it.red * 255).toInt(),
                                (it.green * 255).toInt(),
                                (it.blue * 255).toInt(),
                            )
                        }

                    val palette = WebThemePalette(
                        backgroundArgb = bgArgb,
                        surfaceArgb = surfaceArgb,
                        accentArgb = accentArgb,
                        textArgb = textArgb,
                        isDark = isDark,
                    )
                    callbacks.onWebThemeDetected(section, palette)
                }

                val linksArray = json.optJSONArray("links")
                if (linksArray != null && linksArray.length() > 0) {
                    val discovered = buildList {
                        for (i in 0 until linksArray.length()) {
                            val obj = linksArray.optJSONObject(i) ?: continue
                            val title = obj.optString("title").trim()
                            val url = obj.optString("url").trim()
                            if (title.isNotEmpty() && HomeTofySection.isHomeTofyHost(url)) {
                                add(DiscoveredWebLink(title = title, url = url))
                            }
                        }
                    }
                    if (discovered.isNotEmpty()) {
                        callbacks.onWebLinksDetected(discovered)
                    }
                }

                val detectedUser = json.optString("detectedUsername").trim()
                if (detectedUser.isNotEmpty()) {
                    callbacks.onInviteUsernameDetected(detectedUser)
                }
            }
        }
    }

    private fun applyUserAgent(webView: WebView, desktop: Boolean) {
        val ua = if (desktop) {
            DESKTOP_USER_AGENT
        } else {
            val cleaned = baseUserAgent.ifBlank { webView.settings.userAgentString.orEmpty() }
            if (cleaned.contains("HomeTofyApp")) cleaned else "$cleaned HomeTofyApp/1.0"
        }
        webView.settings.userAgentString = ua
    }

    private fun parseCssColor(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        if (s.equals("transparent", ignoreCase = true)) return null
        if (s.startsWith("#")) {
            return runCatching {
                val hex = if (s.length == 4) {
                    "#${s[1]}${s[1]}${s[2]}${s[2]}${s[3]}${s[3]}"
                } else {
                    s
                }
                Color.parseColor(hex)
            }.getOrNull()
        }
        val rgbMatch = Regex(
            """rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)""",
            RegexOption.IGNORE_CASE,
        ).find(s) ?: return null
        val alpha = rgbMatch.groupValues.getOrNull(4)?.toFloatOrNull() ?: 1f
        if (alpha < 0.2f) return null
        val r = rgbMatch.groupValues[1].toFloat().toInt().coerceIn(0, 255)
        val g = rgbMatch.groupValues[2].toFloat().toInt().coerceIn(0, 255)
        val b = rgbMatch.groupValues[3].toFloat().toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun colorLuminance(argb: Int): Double {
        val r = Color.red(argb) / 255.0
        val g = Color.green(argb) / 255.0
        val b = Color.blue(argb) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun isVibrantColor(argb: Int): Boolean {
        val r = Color.red(argb) / 255f
        val g = Color.green(argb) / 255f
        val b = Color.blue(argb) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val delta = mx - mn
        if (delta < 0.14f) return false
        val l = (mx + mn) / 2f
        val sat = delta / (1f - abs(2f * l - 1f)).coerceAtLeast(0.01f)
        return sat >= 0.28f && l in 0.16f..0.84f
    }

    private class HomeTofyNotificationJsBridge(
        private val webView: WebView,
        private val callbacks: HomeTofyWebCallbacks,
        private val activeSectionProvider: () -> HomeTofySection,
    ) {
        @JavascriptInterface
        fun postNotification(title: String?, body: String?, url: String?) {
            webView.post {
                val activeUrl = webView.url ?: return@post
                if (!HomeTofySection.isHomeTofyHost(activeUrl)) return@post
                val targetUrl = url?.takeIf { HomeTofySection.isHomeTofyHost(it) } ?: activeUrl
                callbacks.onWebNotificationReceived(
                    title = title.orEmpty(),
                    body = body.orEmpty(),
                    url = targetUrl,
                )
            }
        }

        @JavascriptInterface
        fun onUnreadCountChanged(count: Int, url: String?) {
            webView.post {
                val activeUrl = webView.url ?: return@post
                if (!HomeTofySection.isHomeTofyHost(activeUrl)) return@post
                val targetUrl = url?.takeIf { HomeTofySection.isHomeTofyHost(it) } ?: activeUrl
                callbacks.onUnreadCountDetected(activeSectionProvider(), count.coerceAtLeast(0), targetUrl)
            }
        }

        @JavascriptInterface
        fun isNotificationPermissionGranted(): Boolean =
            callbacks.isNotificationPermissionGranted()

        @JavascriptInterface
        fun requestNotificationPermission(): Boolean {
            val granted = callbacks.isNotificationPermissionGranted()
            if (!granted) {
                webView.post {
                    if (HomeTofySection.isHomeTofyHost(webView.url)) {
                        callbacks.onWebRequestsNotificationPermission()
                    }
                }
            }
            return granted
        }
    }
}
