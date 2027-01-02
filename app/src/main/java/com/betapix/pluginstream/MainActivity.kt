package com.betapix.pluginstream

import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.betapix.pluginstream.crash.CrashRecorder
import com.betapix.pluginstream.data.AppEvents
import com.betapix.pluginstream.data.AppPrefs
import com.betapix.pluginstream.data.DownloadStore
import com.betapix.pluginstream.downloads.DownloadMigration
import com.betapix.pluginstream.downloads.DownloadService
import com.betapix.pluginstream.engine.AppBootstrap
import com.betapix.pluginstream.push.Push
import com.betapix.pluginstream.ui.AppRoot
import com.betapix.pluginstream.ui.ads.AdDialog
import com.betapix.pluginstream.ui.ads.AdViewModel
import com.betapix.pluginstream.ui.components.NotificationPrompt
import com.betapix.pluginstream.ui.crash.CrashReportDialog
import com.betapix.pluginstream.ui.setup.SetupWizard
import com.betapix.pluginstream.ui.splash.SplashOverlay
import com.betapix.pluginstream.ui.theme.KodaStreamTheme
import com.betapix.pluginstream.ui.theme.ThemeMode
import com.betapix.pluginstream.ui.theme.ThemeViewModel
import com.betapix.pluginstream.ui.update.UpdateDialog
import com.betapix.pluginstream.ui.update.UpdateViewModel
import com.betapix.pluginstream.util.BrandResources
import com.lagradost.cloudstream3.CommonActivity

/**
 * AppCompatActivity rather than ComponentActivity on purpose: extensions
 * written for CloudStream sometimes cast the current activity to AppCompatActivity.
 */
class MainActivity : AppCompatActivity() {

    /**
     * Compose's `stringResource` and AppCompat dialogs read strings through this,
     * so rebranding here covers every screen hosted by this activity.
     */
    override fun getResources(): Resources = BrandResources.of(super.getResources())

    override fun onCreate(savedInstanceState: Bundle?) {
        // The window theme and AppCompat dialogs follow the in-app mode, not
        // the system one. Must happen before super.onCreate.
        ThemeViewModel.applyNightMode(this)
        super.onCreate(savedInstanceState)
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val barStyle = if (night) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        CommonActivity.setActivityInstance(this)
        installImageLoader()
        AppBootstrap.start(this)
        Push.sync(this)
        handleIntent(intent)

        // One-time: older downloads move into their title folders.
        lifecycleScope.launch(Dispatchers.IO) { DownloadMigration.run(this@MainActivity) }

        // Interrupted and queued downloads resume where they left off.
        if (DownloadStore.current(this).any {
                it.state == DownloadStore.STATE_QUEUED || it.state == DownloadStore.STATE_DOWNLOADING
            }
        ) {
            DownloadService.ensure(this)
        }

        // Once per cold start: a recreation or a return from the background
        // must not replay the intro. Also skipped when the user removed
        // system animations or turned the intro off in settings.
        val showSplashOnce = savedInstanceState == null &&
            !splashConsumed &&
            AppPrefs.splashEnabled(this) &&
            ValueAnimator.areAnimatorsEnabled()
        if (showSplashOnce) splashConsumed = true

        setContent {
            val themeViewModel: ThemeViewModel = viewModel()
            // Activity-scoped: once per process, and survives recreation.
            val updateViewModel: UpdateViewModel = viewModel()
            // The online ad, loaded once per process; shown only after setup.
            val adViewModel: AdViewModel = viewModel()
            var setupDone by remember { mutableStateOf(AppPrefs.setupDone(this@MainActivity)) }
            var showSplash by remember { mutableStateOf(showSplashOnce) }
            val hideStatusBar by AppPrefs.hideStatusBar.collectAsState(
                initial = AppPrefs.hideStatusBar(this@MainActivity)
            )
            LaunchedEffect(hideStatusBar) { applyStatusBarVisibility(hideStatusBar == true) }
            val update = updateViewModel.update
            val dark = when (themeViewModel.mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            KodaStreamTheme(
                darkTheme = dark,
                colorPalette = themeViewModel.palette,
                amoledDark = themeViewModel.amoled,
                paletteStyle = themeViewModel.style,
            ) {
                val crashReport = remember { CrashRecorder.takePendingReport(this@MainActivity) }
                var showCrash by remember { mutableStateOf(crashReport != null) }
                if (crashReport != null && showCrash) {
                    CrashReportDialog(
                        text = crashReport,
                        onDismiss = { showCrash = false },
                        allowShare = true,
                        allowDelete = false,
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    if (setupDone) {
                        AppRoot(themeViewModel)
                        // The splash owns the screen; the update prompt waits.
                        if (!showSplash) update?.let { available ->
                            UpdateDialog(
                                update = available,
                                currentVersion = BuildConfig.VERSION_NAME,
                                onUpdate = {
                                    if (openLink(available.url)) {
                                        updateViewModel.dismiss()
                                    } else {
                                        CommonActivity.showToast(R.string.update_link_failed)
                                    }
                                },
                                onLater = updateViewModel::dismiss,
                                onDontShowAgain = updateViewModel::skip,
                            )
                        }
                        // One-time opt-in; the update dialog, when present, goes first.
                        if (!showSplash && update == null) {
                            NotificationPrompt()
                        }
                        // The online ad waits for the splash and the update prompt.
                        if (!showSplash && update == null) {
                            adViewModel.ad?.let { available ->
                                AdDialog(ad = available, onDismiss = adViewModel::dismiss)
                            }
                        }
                    } else {
                        SetupWizard(themeViewModel) { language ->
                            AppPrefs.setSetupDone(this@MainActivity, true)
                            AppPrefs.setAppLanguage(this@MainActivity, language)
                            AppPrefs.applyAppLanguage(this@MainActivity)
                            setupDone = true
                        }
                    }
                    if (showSplash) {
                        SplashOverlay(onDone = { showSplash = false })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        CommonActivity.setActivityInstance(this)
        // The player and reader hide the system bars in their own windows;
        // this window keeps its own state, so re-apply it on every return.
        applyStatusBarVisibility(AppPrefs.hideStatusBar(this))
    }

    private fun applyStatusBarVisibility(hidden: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (hidden) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun handleIntent(intent: Intent?) {
        val link = intent?.data?.toString() ?: return
        if (link.startsWith("cloudstreamrepo://") || link.startsWith("pluginstreamrepo://") ||
            link.startsWith("https://cs.repo")
        ) {
            AppEvents.pendingRepoUrl.value = link
        }
    }

    /** Opens an https link in the browser; false when nothing can handle it. */
    private fun openLink(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        return runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.isSuccess
    }

    /**
     * One image loader for the whole process. Provider posters rarely send
     * useful cache headers, so they are cached by URL instead of being
     * re-fetched on every shelf; the crossfade lives here so individual
     * requests stay identical and Coil can skip it on memory-cache hits.
     */
    private fun installImageLoader() {
        if (imageLoaderInstalled) return
        imageLoaderInstalled = true
        Coil.setImageLoader(
            ImageLoader.Builder(applicationContext)
                .memoryCache {
                    MemoryCache.Builder(applicationContext)
                        .maxSizePercent(0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("image_cache"))
                        .maxSizeBytes(256L * 1024 * 1024)
                        .build()
                }
                .respectCacheHeaders(false)
                .crossfade(150)
                .build()
        )
    }

    private companion object {
        var imageLoaderInstalled = false

        /** True once the intro has played in this process; not persisted. */
        var splashConsumed = false
    }
}
