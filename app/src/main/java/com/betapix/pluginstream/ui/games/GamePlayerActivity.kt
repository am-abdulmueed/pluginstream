package com.betapix.pluginstream.ui.games

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.betapix.pluginstream.R
import com.google.android.material.card.MaterialCardView

/**
 * Plays one bundled game in a webview, the port of the main app's game player.
 *
 * The catalog that feeds it ships inside the APK, but a game's own page is
 * online, so this screen is the one place the games feature needs the network.
 * The top bar is a floating, theme-adaptive pill (a rounded MaterialCardView)
 * holding a back button, the title, refresh and a fullscreen toggle, so light
 * and dark both read correctly. When the page cannot load because there is no
 * connection, the bundled `no_internet.json` Lottie plays over it.
 */
class GamePlayerActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_URL = "game_url"
        private const val EXTRA_TITLE = "game_title"

        /** The base URL an inline iframe/HTML payload is resolved against. */
        private const val BASE_URL = "https://games.playtropolis.com"

        fun intent(context: Context, url: String, title: String): Intent =
            Intent(context, GamePlayerActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_TITLE, title)
    }

    private val gameUrl: String by lazy { intent.getStringExtra(EXTRA_URL).orEmpty() }
    private val gameTitle: String by lazy { intent.getStringExtra(EXTRA_TITLE).orEmpty() }
    private val gameHost: String? by lazy { runCatching { Uri.parse(gameUrl).host }.getOrNull() }

    private var webView: WebView? = null
    private var progressBar: ProgressBar? = null
    private var topBar: View? = null
    private var titleView: TextView? = null
    private var offlineView: View? = null
    private var rootView: ViewGroup? = null
    private var fullscreenButton: ImageButton? = null

    private var fullscreen = false
    private var hasMainFrameLoadError = false
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val density get() = resources.displayMetrics.density

    private fun dp(value: Int) = (value * density).toInt()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (gameUrl.isBlank()) {
            finish()
            return
        }

        val background = resolveColor(android.R.attr.colorBackground) ?: Color.BLACK
        val barColor = resolveColor(com.google.android.material.R.attr.colorSurfaceContainerHigh)
            ?: background
        val contentColor = resolveColor(com.google.android.material.R.attr.colorOnSurface)
            ?: contrasting(barColor)
        val iconColor = resolveColor(com.google.android.material.R.attr.colorOnSurfaceVariant)
            ?: contentColor
        val progressColor = resolveColor(com.google.android.material.R.attr.colorPrimary)
            ?: contentColor

        val web = WebView(this).also { webView = it }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
            configureSettings()
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = createWebViewClient()
            webChromeClient = createChromeClient()
        }
        web.setBackgroundColor(background)

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            visibility = View.GONE
            progressTintList = ColorStateList.valueOf(progressColor)
            progressBackgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        }.also { progressBar = it }

        val titleView = TextView(this).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(contentColor)
            text = gameTitle.ifBlank { gameHost.orEmpty() }
        }.also { this.titleView = it }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(6), 0)
            addView(
                iconButton(R.drawable.ic_baseline_arrow_back_24, R.string.back, iconColor) {
                    onBackPressedDispatcher.onBackPressed()
                },
                LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.MATCH_PARENT),
            )
            addView(
                titleView,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginStart = dp(4) },
            )
            addView(
                iconButton(R.drawable.ic_baseline_replay_24, R.string.manga_refresh, iconColor) {
                    webView?.reload()
                },
                LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.MATCH_PARENT),
            )
            addView(
                iconButton(R.drawable.baseline_fullscreen_24, R.string.games_fullscreen, iconColor) {
                    setFullscreen(!fullscreen)
                }.also { fullscreenButton = it },
                LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.MATCH_PARENT),
            )
        }

        // A floating tonal pill rather than a flat strip: rounded, elevated and
        // drawn from the theme, so it reads the same in light and dark.
        val bar = MaterialCardView(this).apply {
            radius = dp(20).toFloat()
            setCardBackgroundColor(barColor)
            cardElevation = dp(6).toFloat()
            strokeWidth = 0
            addView(
                row,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }.also { topBar = it }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                bar,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply {
                    leftMargin = dp(8)
                    rightMargin = dp(8)
                    topMargin = dp(8)
                },
            )
            addView(
                progress,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)).apply {
                    leftMargin = dp(12)
                    rightMargin = dp(12)
                    topMargin = dp(2)
                },
            )
            addView(web)
        }

        val offline = buildOfflineView(background, contentColor)
        val root = FrameLayout(this).apply {
            setBackgroundColor(background)
            addView(
                column,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            addView(
                offline,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }.also { rootView = it }

        // Edge-to-edge is enforced on this target; the listener is what keeps
        // the bar and the page clear of the system bars. Immersive mode hides
        // those bars, which collapses the insets to zero on its own.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(root)

        onBackPressedDispatcher.addCallback(this) {
            when {
                fullscreen -> setFullscreen(false)
                web.canGoBack() -> web.goBack()
                else -> finish()
            }
        }

        loadGame(gameUrl)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun WebView.configureSettings() {
        settings.apply {
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            domStorageEnabled = true
            databaseEnabled = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            setLayoutAlgorithm(WebSettings.LayoutAlgorithm.NORMAL)
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
            defaultTextEncodingName = "UTF-8"
        }
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
    }

    private fun createWebViewClient() = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
        ): Boolean {
            val target = request?.url ?: return false
            val scheme = target.scheme.orEmpty()
            if (scheme == "mailto") {
                return runCatching {
                    startActivity(Intent(Intent.ACTION_SENDTO, target))
                    true
                }.getOrDefault(false)
            }
            // A different host than the game's own is an ad or an outbound
            // link; hand it to the system browser rather than trapping it here.
            if ((scheme == "http" || scheme == "https") && target.host != gameHost) {
                return runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, target))
                    true
                }.getOrDefault(false)
            }
            return false
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            hasMainFrameLoadError = false
            progressBar?.visibility = View.VISIBLE
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            progressBar?.visibility = View.GONE
            if (!hasMainFrameLoadError) showWeb()
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
        ) {
            if (request?.isForMainFrame == true) {
                hasMainFrameLoadError = true
                progressBar?.visibility = View.GONE
                showOffline()
            }
        }

        override fun onReceivedHttpError(
            view: WebView?,
            request: WebResourceRequest?,
            errorResponse: WebResourceResponse?,
        ) {
            if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                hasMainFrameLoadError = true
                progressBar?.visibility = View.GONE
                showOffline()
            }
        }
    }

    private fun createChromeClient() = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progressBar?.progress = newProgress
            progressBar?.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
        }

        override fun onReceivedTitle(view: WebView?, pageTitle: String?) {
            // The catalog's title is the nicer label; only fall back to the
            // page's own when the caller had none.
            if (gameTitle.isBlank() && !pageTitle.isNullOrBlank()) {
                titleView?.text = pageTitle
            }
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String?,
            callback: GeolocationPermissions.Callback?,
        ) {
            callback?.invoke(origin, true, false)
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            request?.grant(request.resources)
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (customView != null || view == null) {
                callback?.onCustomViewHidden()
                return
            }
            customView = view
            customViewCallback = callback
            rootView?.addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            updateTopBarVisibility()
        }

        override fun onHideCustomView() {
            customView?.let { rootView?.removeView(it) }
            customView = null
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            updateTopBarVisibility()
        }
    }

    /** The offline state, painted over the page until it loads again. */
    private fun buildOfflineView(background: Int, contentColor: Int): View {
        val lottie = LottieAnimationView(this).apply {
            setAnimation("no_internet.json")
            repeatCount = LottieDrawable.INFINITE
            playAnimation()
        }
        val title = TextView(this).apply {
            text = getString(R.string.games_offline_title)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(contentColor)
            gravity = Gravity.CENTER
        }
        val hint = TextView(this).apply {
            text = getString(R.string.games_offline_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(withAlpha(contentColor, 0.7f))
            gravity = Gravity.CENTER
        }
        val retry = Button(this).apply {
            text = getString(R.string.retry)
            setOnClickListener {
                if (isNetworkAvailable()) {
                    hasMainFrameLoadError = false
                    progressBar?.visibility = View.VISIBLE
                    loadGame(gameUrl)
                } else {
                    showOffline()
                }
            }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
            setBackgroundColor(background)
            visibility = View.GONE
            addView(
                lottie,
                LinearLayout.LayoutParams(dp(150), dp(150)).apply { bottomMargin = dp(24) },
            )
            addView(
                title,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(12) },
            )
            addView(
                hint,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(32) },
            )
            addView(
                retry,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }.also { offlineView = it }
    }

    private fun iconButton(
        iconRes: Int,
        descriptionRes: Int,
        tint: Int,
        onClick: () -> Unit,
    ) = ImageButton(this).apply {
        setImageResource(iconRes)
        imageTintList = ColorStateList.valueOf(tint)
        contentDescription = getString(descriptionRes)
        val ripple = TypedValue()
        if (theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)) {
            setBackgroundResource(ripple.resourceId)
        } else {
            setBackgroundColor(Color.TRANSPARENT)
        }
        setOnClickListener { onClick() }
    }

    private fun loadGame(url: String) {
        val web = webView ?: return
        when {
            url.startsWith("http://") || url.startsWith("https://") -> web.loadUrl(url)
            url.contains("<iframe") || url.contains("<html") ->
                web.loadDataWithBaseURL(BASE_URL, url, "text/html", "UTF-8", null)
            else -> web.loadUrl(url)
        }
    }

    private fun setFullscreen(on: Boolean) {
        fullscreen = on
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (on) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        fullscreenButton?.setImageResource(
            if (on) R.drawable.ic_baseline_fullscreen_exit_24 else R.drawable.baseline_fullscreen_24,
        )
        updateTopBarVisibility()
        rootView?.let { ViewCompat.requestApplyInsets(it) }
    }

    private fun updateTopBarVisibility() {
        topBar?.visibility = if (fullscreen || customView != null) View.GONE else View.VISIBLE
    }

    private fun showWeb() {
        offlineView?.visibility = View.GONE
        webView?.visibility = View.VISIBLE
    }

    private fun showOffline() {
        webView?.visibility = View.GONE
        offlineView?.visibility = View.VISIBLE
    }

    private fun isNetworkAvailable(): Boolean {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun resolveColor(attr: Int): Int? {
        val value = TypedValue()
        return if (theme.resolveAttribute(attr, value, true)) value.data else null
    }

    private fun contrasting(color: Int): Int =
        if (Color.luminance(color) > 0.5f) Color.BLACK else Color.WHITE

    private fun withAlpha(color: Int, alpha: Float): Int =
        Color.argb((alpha * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    override fun onResume() {
        super.onResume()
        webView?.onResume()
        // Games are easier to play in landscape, and the screen stays awake
        // for the whole session; both are dropped again in onPause.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (hasMainFrameLoadError && isNetworkAvailable()) {
            hasMainFrameLoadError = false
            progressBar?.visibility = View.VISIBLE
            loadGame(gameUrl)
        }
    }

    override fun onPause() {
        super.onPause()
        webView?.onPause()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroy() {
        super.onDestroy()
        webView?.destroy()
        webView = null
    }
}
