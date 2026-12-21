package com.lagradost.cloudstream3

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.IdRes
import androidx.annotation.MainThread
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.get
import androidx.core.view.isGone
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.marginStart
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.Session
import com.google.android.gms.cast.framework.SessionManager
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.google.common.collect.Comparators.min
import com.jaredrummler.android.colorpicker.ColorPickerDialogListener
import io.noties.markwon.Markwon
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.linkify.LinkifyPlugin
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import com.lagradost.cloudstream3.APIHolder.allProviders
import com.lagradost.cloudstream3.APIHolder.apis
import com.lagradost.cloudstream3.APIHolder.initAll
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.removeKey
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.CommonActivity.loadThemes
import com.lagradost.cloudstream3.CommonActivity.onColorSelectedEvent
import com.lagradost.cloudstream3.CommonActivity.onDialogDismissedEvent
import com.lagradost.cloudstream3.CommonActivity.onUserLeaveHint
import com.lagradost.cloudstream3.CommonActivity.screenHeight
import com.lagradost.cloudstream3.CommonActivity.setActivityInstance
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.CommonActivity.updateLocale
import com.lagradost.cloudstream3.CommonActivity.updateTheme
import com.lagradost.cloudstream3.actions.temp.fcast.FcastManager
import com.lagradost.cloudstream3.databinding.ActivityMainBinding
import com.lagradost.cloudstream3.databinding.ActivityMainTvBinding
import com.lagradost.cloudstream3.databinding.BottomResultviewPreviewBinding
import com.lagradost.cloudstream3.mvvm.Resource
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.mvvm.observe
import com.lagradost.cloudstream3.mvvm.observeNullable
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.cloudstream3.network.initClient
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.PluginManager.___DO_NOT_CALL_FROM_A_PLUGIN_loadAllOnlinePlugins
import com.lagradost.cloudstream3.plugins.PluginManager.loadSinglePlugin
import com.lagradost.cloudstream3.receivers.VideoDownloadRestartReceiver
import com.lagradost.cloudstream3.services.SubscriptionWorkManager
import com.lagradost.cloudstream3.syncproviders.AccountManager
import com.lagradost.cloudstream3.syncproviders.AccountManager.Companion.APP_STRING
import com.lagradost.cloudstream3.syncproviders.AccountManager.Companion.APP_STRING_PLAYER
import com.lagradost.cloudstream3.syncproviders.AccountManager.Companion.APP_STRING_REPO
import com.lagradost.cloudstream3.syncproviders.AccountManager.Companion.APP_STRING_RESUME_WATCHING
import com.lagradost.cloudstream3.syncproviders.AccountManager.Companion.APP_STRING_SEARCH
import com.lagradost.cloudstream3.syncproviders.AccountManager.Companion.APP_STRING_SHARE
import com.lagradost.cloudstream3.syncproviders.AccountManager.Companion.localListApi
import com.lagradost.cloudstream3.syncproviders.SyncAPI
import androidx.appcompat.widget.TooltipCompat
import com.lagradost.cloudstream3.ui.APIRepository
import com.lagradost.cloudstream3.ui.SyncWatchType
import com.lagradost.cloudstream3.ui.WatchType
import com.lagradost.cloudstream3.ui.account.AccountHelper.showAccountSelectLinear
import com.lagradost.cloudstream3.ui.download.DOWNLOAD_NAVIGATE_TO
import com.lagradost.cloudstream3.ui.home.HomeViewModel
import com.lagradost.cloudstream3.ui.library.LibraryViewModel
import com.lagradost.cloudstream3.ui.player.BasicLink
import com.lagradost.cloudstream3.ui.player.GeneratorPlayer
import com.lagradost.cloudstream3.ui.player.LinkGenerator
import com.lagradost.cloudstream3.ui.result.LinearListLayout
import com.lagradost.cloudstream3.ui.result.ResultViewModel2
import com.lagradost.cloudstream3.ui.result.START_ACTION_RESUME_LATEST
import com.lagradost.cloudstream3.ui.result.SyncViewModel
import com.lagradost.cloudstream3.ui.search.SearchFragment
import com.lagradost.cloudstream3.ui.search.SearchResultBuilder
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLandscape
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.ui.settings.Globals.updateTv
import com.lagradost.cloudstream3.ui.settings.SettingsGeneral
import com.lagradost.cloudstream3.ui.settings.StarUsDialog
import com.lagradost.cloudstream3.ui.setup.HAS_DONE_SETUP_KEY
import com.lagradost.cloudstream3.ui.setup.SetupFragmentExtensions
import com.lagradost.cloudstream3.ui.splash.SplashOverlay
import com.lagradost.cloudstream3.utils.ApkInstaller
import com.lagradost.cloudstream3.utils.AppContextUtils.getApiDubstatusSettings
import com.lagradost.cloudstream3.utils.AppContextUtils.html
import com.lagradost.cloudstream3.utils.AppContextUtils.isCastApiAvailable
import com.lagradost.cloudstream3.utils.AppContextUtils.isLtr
import com.lagradost.cloudstream3.utils.AppContextUtils.isNetworkAvailable
import com.lagradost.cloudstream3.utils.AppContextUtils.isRtl
import com.lagradost.cloudstream3.utils.AppContextUtils.loadCache
import com.lagradost.cloudstream3.utils.AppContextUtils.loadRepository
import com.lagradost.cloudstream3.utils.AppContextUtils.loadResult
import com.lagradost.cloudstream3.utils.AppContextUtils.loadSearchResult
import com.lagradost.cloudstream3.utils.AppContextUtils.setDefaultFocus
import com.lagradost.cloudstream3.utils.AppContextUtils.updateHasTrailers
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.attachBackPressedCallback
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.detachBackPressedCallback
import com.lagradost.cloudstream3.utils.BackupUtils.backup
import com.lagradost.cloudstream3.utils.BackupUtils.setUpBackup
import com.lagradost.cloudstream3.utils.BiometricAuthenticator.BiometricCallback
import com.lagradost.cloudstream3.utils.BiometricAuthenticator.biometricPrompt
import com.lagradost.cloudstream3.utils.BiometricAuthenticator.deviceHasPasswordPinLock
import com.lagradost.cloudstream3.utils.BiometricAuthenticator.isAuthEnabled
import com.lagradost.cloudstream3.utils.BiometricAuthenticator.promptInfo
import com.lagradost.cloudstream3.utils.BiometricAuthenticator.startBiometricAuthentication
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.main
import com.lagradost.cloudstream3.utils.DataStore.getKey
import com.lagradost.cloudstream3.utils.DataStore.setKey
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.DataStoreHelper.accounts
import com.lagradost.cloudstream3.utils.DataStoreHelper.migrateResumeWatching
import com.lagradost.cloudstream3.utils.Event
import com.lagradost.cloudstream3.utils.ImageLoader.loadImage
import com.lagradost.cloudstream3.utils.InAppUpdater.runAutoUpdate
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showBottomDialog
import com.lagradost.cloudstream3.utils.SnackbarHelper.showSnackbar
import com.lagradost.cloudstream3.utils.TvChannelUtils
import com.lagradost.cloudstream3.utils.UIHelper.changeStatusBarState
import com.lagradost.cloudstream3.utils.UIHelper.checkWrite
import com.lagradost.cloudstream3.utils.UIHelper.clipboardHelper
import com.lagradost.cloudstream3.utils.UIHelper.dismissSafe
import com.lagradost.cloudstream3.utils.UIHelper.enableEdgeToEdgeCompat
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding
import com.lagradost.cloudstream3.utils.UIHelper.getResourceColor
import com.lagradost.cloudstream3.utils.UIHelper.hideKeyboard
import com.lagradost.cloudstream3.utils.UIHelper.navigate
import com.lagradost.cloudstream3.utils.UIHelper.requestRW
import com.lagradost.cloudstream3.utils.UIHelper.setNavigationBarColorCompat
import com.lagradost.cloudstream3.utils.UIHelper.showProgress
import com.lagradost.cloudstream3.utils.UIHelper.toPx
import com.lagradost.cloudstream3.utils.USER_PROVIDER_API
import com.lagradost.cloudstream3.utils.USER_SELECTED_HOMEPAGE_API
import com.lagradost.cloudstream3.utils.downloader.DownloadQueueManager
import com.lagradost.cloudstream3.ui.dialog.sendEmailIntent
import com.lagradost.cloudstream3.utils.AppDiagnostics
import com.lagradost.cloudstream3.utils.setText
import com.lagradost.cloudstream3.utils.setTextHtml
import com.lagradost.cloudstream3.utils.txt
import com.lagradost.safefile.SafeFile
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.lang.ref.WeakReference
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.Charset
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.reflect.full.createInstance
import kotlin.system.exitProcess

import androidx.constraintlayout.widget.ConstraintLayout
import com.lagradost.cloudstream3.utils.UIHelper.toPx
import com.lagradost.cloudstream3.utils.UIHelper.navigate
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.AppContextUtils.setDefaultFocus
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.main
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding
import com.lagradost.cloudstream3.utils.UIHelper.getResourceColor
import com.lagradost.cloudstream3.utils.UIHelper.hideKeyboard
import com.lagradost.cloudstream3.utils.UIHelper.setNavigationBarColorCompat
import kotlin.system.exitProcess
import kotlinx.coroutines.delay

class MainActivity : AppCompatActivity(), ColorPickerDialogListener, BiometricCallback {
    companion object {
        var activityResultLauncher: ActivityResultLauncher<Intent>? = null

        const val TAG = "MAINACT"
        const val ANIMATED_OUTLINE: Boolean = false
        var lastError: String? = null

        /** Once per cold start: a recreation or a return from the background must not replay the intro. */
        private var splashConsumed = false

        /** True while the launch overlay is on screen, so startup dialogs wait until it is gone. */
        private var splashVisible = false

        /** Update lastError variable based on error file, to check if app crashed.
         * Can be called multiple times without changing the lastError variable changing.
         **/
        fun setLastError(context: Context) {
            if (lastError != null) return

            val errorFile = context.filesDir.resolve("last_error")
            if (errorFile.exists() && errorFile.isFile) {
                lastError = errorFile.readText(Charset.defaultCharset())
                errorFile.delete()
            } else {
                lastError = null
            }
        }

        private const val FILE_DELETE_KEY = "FILES_TO_DELETE_KEY"
        const val API_NAME_EXTRA_KEY = "API_NAME_EXTRA_KEY"

        private var isAdShownInSession = false
        const val LAST_DIALOG_AD_SHOW_TIME = "last_dialog_ad_show_time"
        const val DIALOG_AD_VIEWS_TODAY = "dialog_ad_views_today"
        const val DIALOG_AD_LAST_VIEW_DATE = "dialog_ad_last_view_date"

        const val INSTAGRAM_ALREADY_FOLLOWED = "INSTAGRAM_ALREADY_FOLLOWED"
        const val LAST_INSTAGRAM_DIALOG_SHOW_TIME = "LAST_INSTAGRAM_DIALOG_SHOW_TIME"
        const val TELEGRAM_ALREADY_JOINED = "TELEGRAM_ALREADY_JOINED"
        const val LAST_TELEGRAM_DIALOG_SHOW_TIME = "LAST_TELEGRAM_DIALOG_SHOW_TIME"

        // "Star Us on GitHub" prompt state
        const val STAR_US_DONE = "STAR_US_DONE"
        const val STAR_US_LAUNCH_COUNT = "STAR_US_LAUNCH_COUNT"
        const val STAR_US_LAST_SHOWN_LAUNCH = "STAR_US_LAST_SHOWN_LAUNCH"
        const val STAR_US_LAST_SHOWN_TIME = "STAR_US_LAST_SHOWN_TIME"
        private const val STAR_US_MIN_LAUNCHES = 10
        private const val STAR_US_MIN_DAYS = 3L

        /**
         * Transient files to delete on application exit.
         * Deletes files on onDestroy().
         */
        private var filesToDelete: Set<String>
            // This needs to be persistent because the application may exit without calling onDestroy.
            get() = getKey<Set<String>>(FILE_DELETE_KEY) ?: setOf()
            private set(value) = setKey(FILE_DELETE_KEY, value)

        /**
         * Add file to delete on Exit.
         */
        fun deleteFileOnExit(file: File) {
            filesToDelete = filesToDelete + file.path
        }

        /**
         * Setting this will automatically enter the query in the search
         * next time the search fragment is opened.
         * This variable will clear itself after one use. Null does nothing.
         *
         * This is a very bad solution but I was unable to find a better one.
         **/
        var nextSearchQuery: String? = null

        /**
         * Fires every time a new batch of plugins have been loaded, no guarantee about how often this is run and on which thread
         * Boolean signifies if stuff should be force reloaded (true if force reload, false if reload when necessary).
         *
         * The force reloading are used for plugin development to instantly reload the page on deployWithAdb
         * */
        val afterPluginsLoadedEvent = Event<Boolean>()
        val mainPluginsLoadedEvent =
            Event<Boolean>() // homepage api, used to speed up time to load for homepage
        val afterRepositoryLoadedEvent = Event<Boolean>()

        // kinda shitty solution, but cant com main->home otherwise for popups
        val bookmarksUpdatedEvent = Event<Boolean>()

        /**
         * Used by DataStoreHelper to fully reload home when switching accounts
         */
        val reloadHomeEvent = Event<Boolean>()

        /**
         * Used by DataStoreHelper to fully reload library when switching accounts
         */
        val reloadLibraryEvent = Event<Boolean>()

        /**
         * Used by DataStoreHelper to fully reload Navigation Rail header picture
         */
        val reloadAccountEvent = Event<Boolean>()

        /**
         * @return true if the str has launched an app task (be it successful or not)
         * @param isWebview does not handle providers and opening download page if true. Can still add repos and login.
         * */
        fun handleAppIntentUrl(
            activity: FragmentActivity?,
            str: String?,
            isWebview: Boolean,
            extraArgs: Bundle? = null
        ): Boolean =
            with(activity) {
                // TODO MUCH BETTER HANDLING

                // Invalid URIs can crash
                fun safeURI(uri: String) = safe { URI(uri) }

                if (str != null && this != null) {
                    if (str.startsWith("https://cs.repo")) {
                        val realUrl = "https://" + str.substringAfter("?")
                        println("Repository url: $realUrl")
                        loadRepository(realUrl)
                        return true
                    } else if (str.contains(APP_STRING)) {
                        for (api in AccountManager.allApis) {
                            if (api.isValidRedirectUrl(str)) {
                                ioSafe {
                                    Log.i(TAG, "handleAppIntent $str")
                                    try {
                                        val isSuccessful = api.login(str)
                                        if (isSuccessful) {
                                            Log.i(TAG, "authenticated ${api.name}")
                                        } else {
                                            Log.i(TAG, "failed to authenticate ${api.name}")
                                        }
                                        showToast(
                                            if (isSuccessful) {
                                                txt(R.string.authenticated_user, api.name)
                                            } else {
                                                txt(R.string.authenticated_user_fail, api.name)
                                            }
                                        )
                                    } catch (t: Throwable) {
                                        logError(t)
                                        showToast(
                                            txt(R.string.authenticated_user_fail, api.name)
                                        )
                                    }
                                }
                                return true
                            }
                        }
                        // This specific intent is used for the gradle deployWithAdb
                        // https://github.com/recloudstream/gradle/blob/master/src/main/kotlin/com/lagradost/cloudstream3/gradle/tasks/DeployWithAdbTask.kt#L46
                        if (str == "$APP_STRING:") {
                            ioSafe {
                                PluginManager.___DO_NOT_CALL_FROM_A_PLUGIN_hotReloadAllLocalPlugins(
                                    activity
                                )
                            }
                        }
                    } else if (safeURI(str)?.scheme == APP_STRING_REPO) {
                        val url = str.replaceFirst(APP_STRING_REPO, "https")
                        loadRepository(url)
                        return true
                    } else if (safeURI(str)?.scheme == APP_STRING_SEARCH) {
                        val query = str.substringAfter("$APP_STRING_SEARCH://")
                        nextSearchQuery =
                            try {
                                URLDecoder.decode(query, "UTF-8")
                            } catch (t: Throwable) {
                                logError(t)
                                query
                            }
                        // Use both navigation views to support both layouts.
                        // It might be better to use the QuickSearch.
                        activity?.findViewById<BottomNavigationView>(R.id.nav_view)?.selectedItemId =
                            R.id.navigation_search
                        activity?.findViewById<NavigationRailView>(R.id.nav_rail_view)?.selectedItemId =
                            R.id.navigation_search
                    } else if (safeURI(str)?.scheme == APP_STRING_PLAYER) {
                        val uri = str.toUri()
                        val name = uri.getQueryParameter("name")
                        val url = URLDecoder.decode(uri.authority, "UTF-8")

                        navigate(
                            R.id.global_to_navigation_player,
                            GeneratorPlayer.newInstance(
                                LinkGenerator(
                                    listOf(BasicLink(url, name)),
                                    extract = true,
                                    id = url.hashCode()
                                ), 0
                            )
                        )
                    } else if (safeURI(str)?.scheme == APP_STRING_RESUME_WATCHING) {
                        val id =
                            str.substringAfter("$APP_STRING_RESUME_WATCHING://").toIntOrNull()
                                ?: return false
                        ioSafe {
                            val resumeWatchingCard =
                                LibraryViewModel.getResumeWatching()?.firstOrNull { it.id == id }
                                    ?: return@ioSafe
                            activity.loadSearchResult(
                                resumeWatchingCard,
                                START_ACTION_RESUME_LATEST
                            )
                        }
                    } else if (str.startsWith(APP_STRING_SHARE)) {
                        try {
                            val data = str.substringAfter("$APP_STRING_SHARE:")
                            val parts = data.split("?", limit = 2)
                            loadResult(
                                String(base64DecodeArray(parts[1]), Charsets.UTF_8),
                                String(base64DecodeArray(parts[0]), Charsets.UTF_8),
                                ""
                            )
                            return true
                        } catch (e: Exception) {
                            showToast("Invalid Uri", Toast.LENGTH_SHORT)
                            return false
                        }
                    } else if (!isWebview) {
                        if (str.startsWith(DOWNLOAD_NAVIGATE_TO)) {
                            this.navigate(R.id.navigation_downloads)
                            return true
                        } else {
                            val apiName = extraArgs?.getString(API_NAME_EXTRA_KEY)
                                ?.takeIf { it.isNotBlank() }
                            // if provided, try to match the api name instead of the api url
                            // this is in order to also support providers that use JSON dataUrls
                            // for example
                            if (apiName != null) {
                                loadResult(str, apiName, "")
                                return true
                            }

                            val matchedApi = apis.filter { str.startsWith(it.mainUrl) }.firstOrNull()
                            if (matchedApi != null) {
                                loadResult(str, matchedApi.name, "")
                                return true
                            }
                        }
                    }
                }
                return false
            }


        fun centerView(view: View?) {
            if (view == null) return
            try {
                Log.v(TAG, "centerView: $view")
                val r = Rect(0, 0, 0, 0)
                view.getDrawingRect(r)
                val x = r.centerX()
                val y = r.centerY()
                val dx = r.width() / 2 //screenWidth / 2
                val dy = screenHeight / 2
                val r2 = Rect(x - dx, y - dy, x + dx, y + dy)
                view.requestRectangleOnScreen(r2, false)
                // TvFocus.current =TvFocus.current.copy(y=y.toFloat())
            } catch (_: Throwable) {
            }
        }
    }


    private var isFloatingMenuVisible = false

    private fun updateMoreIconToShow(isShowing: Boolean) {
        binding?.apply {
            val moreMenuItem = navView.menu.findItem(R.id.navigation_more)
            val moreRailItem = navRailView.menu.findItem(R.id.navigation_more)
            
            if (isShowing) {
                // Show X icon
                moreMenuItem?.setIcon(R.drawable.ic_close_x)
                moreRailItem?.setIcon(R.drawable.ic_close_x)
            } else {
                // Show hamburger icon
                moreMenuItem?.setIcon(R.drawable.ic_more_menu)
                moreRailItem?.setIcon(R.drawable.ic_more_menu)
            }
        }
    }

    private fun updateFloatingMenuPosition() {
        val floatingContainer = binding?.moreMenuLayout?.floatingMenuContainer ?: return
        val params = floatingContainer.layoutParams as? ConstraintLayout.LayoutParams ?: return
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        if (isLandscape) {
            floatingContainer.orientation = LinearLayout.HORIZONTAL
            params.bottomToTop = ConstraintLayout.LayoutParams.UNSET
            params.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            params.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
            params.startToStart = ConstraintLayout.LayoutParams.UNSET
            
            // Landscape: Right side, horizontal layout
            params.marginEnd = 80.toPx
            params.bottomMargin = 16.toPx
            params.horizontalBias = 1.0f

            // Adjust children margins for horizontal layout
            for (i in 0 until floatingContainer.childCount) {
                val child = floatingContainer.getChildAt(i)
                (child.layoutParams as? LinearLayout.LayoutParams)?.apply {
                    setMargins(12.toPx, 0, 0, 0)
                }
            }
        } else {
            floatingContainer.orientation = LinearLayout.VERTICAL
            params.bottomToTop = R.id.nav_view_container
            params.bottomToBottom = ConstraintLayout.LayoutParams.UNSET
            params.endToEnd = R.id.nav_view_container
            params.startToStart = R.id.nav_view_container
            
            // Portrait: Bottom bar center-right, vertical layout
            params.marginEnd = 0
            params.bottomMargin = 4.toPx
            params.horizontalBias = 0.91f

            // Adjust children margins for vertical layout
            for (i in 0 until floatingContainer.childCount) {
                val child = floatingContainer.getChildAt(i)
                (child.layoutParams as? LinearLayout.LayoutParams)?.apply {
                    setMargins(0, 0, 0, 12.toPx)
                }
            }
        }
        floatingContainer.layoutParams = params
    }

    private fun showFloatingMenu() {
        val menuBinding = binding?.moreMenuLayout ?: return
        val floatingContainer = menuBinding.floatingMenuContainer
        val fabLibrary = menuBinding.fabLibrary
        val fabDownloads = menuBinding.fabDownloads
        val fabSettings = menuBinding.fabSettings

        updateFloatingMenuPosition()
        floatingContainer.visibility = View.VISIBLE
        isFloatingMenuVisible = true
        updateMoreIconToShow(isShowing = true)

        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val fabs = if (isLandscape) {
            listOf(fabDownloads, fabLibrary, fabSettings)
        } else {
            listOf(fabSettings, fabLibrary, fabDownloads)
        }

        fabs.forEachIndexed { index, fab ->
            fab.apply {
                alpha = 0f
                if (isLandscape) {
                    translationX = 100f
                    translationY = 0f
                } else {
                    translationX = 0f
                    translationY = 100f
                }
                animate()
                    .translationY(0f)
                    .translationX(0f)
                    .alpha(1f)
                    .setStartDelay(index * 50L)
                    .setDuration(200)
                    .start()
            }
        }
    }

    private fun hideFloatingMenu() {
        val menuBinding = binding?.moreMenuLayout ?: return
        val floatingContainer = menuBinding.floatingMenuContainer
        val fabLibrary = menuBinding.fabLibrary
        val fabDownloads = menuBinding.fabDownloads
        val fabSettings = menuBinding.fabSettings

        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val fabs = if (isLandscape) {
            listOf(fabSettings, fabLibrary, fabDownloads)
        } else {
            listOf(fabDownloads, fabLibrary, fabSettings)
        }

        fabs.forEachIndexed { index, fab ->
            fab.apply {
                animate()
                    .translationY(if (isLandscape) 0f else 100f)
                    .translationX(if (isLandscape) 100f else 0f)
                    .alpha(0f)
                    .setStartDelay(index * 30L)
                    .setDuration(150)
                    .withEndAction {
                        if (index == fabs.size - 1) {
                            floatingContainer.visibility = View.GONE
                            isFloatingMenuVisible = false
                            updateMoreIconToShow(isShowing = false)
                        }
                    }
                    .start()
            }
        }
    }

    private fun toggleFloatingMenu() {
        if (isFloatingMenuVisible) {
            hideFloatingMenu()
        } else {
            showFloatingMenu()
        }
    }

    var lastPopup: SearchResponse? = null
    var lastPopupJob: Job? = null
    fun loadPopup(result: SearchResponse, load: Boolean = true) {
        lastPopup = result
        val syncName = syncViewModel.syncName(result.apiName)

        // based on apiName we decide on if it is a local list or not, this is because
        // we want to show a bit of extra UI to sync apis
        if (result is SyncAPI.LibraryItem && syncName != null) {
            isLocalList = false
            syncViewModel.setSync(syncName, result.syncId)
            syncViewModel.updateMetaAndUser()
        } else {
            isLocalList = true
            syncViewModel.clear()
        }

        lastPopupJob?.cancel()
        lastPopupJob = if (load) {
            viewModel.load(
                this, result.url, result.apiName, false, if (getApiDubstatusSettings()
                        .contains(DubStatus.Dubbed)
                ) DubStatus.Dubbed else DubStatus.Subbed, null
            )
        } else {
            viewModel.loadSmall(result)
        }
    }

    override fun onColorSelected(dialogId: Int, color: Int) {
        onColorSelectedEvent.invoke(Pair(dialogId, color))
    }

    override fun onDialogDismissed(dialogId: Int) {
        onDialogDismissedEvent.invoke(dialogId)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateLocale() // android fucks me by chaining lang when rotating the phone
        updateTheme(this) // Update if system theme

        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navHostFragment.navController.currentDestination?.let { updateNavBar(it) }
    }

    private fun updateNavBar(destination: NavDestination) {
        this.hideKeyboard()

        // Fucks up anime info layout since that has its own layout
        binding?.castMiniControllerHolder?.isVisible =
            !listOf(
                R.id.navigation_results_phone,
                R.id.navigation_results_tv,
                R.id.navigation_player
            ).contains(destination.id)

        val isNavVisible = listOf(
            R.id.navigation_home,
            R.id.navigation_search,
            R.id.navigation_library,
            R.id.navigation_downloads,
            R.id.navigation_settings,
            R.id.navigation_game,
            R.id.navigation_more,
            R.id.navigation_download_child,
            R.id.navigation_download_queue,
            R.id.navigation_subtitles,
            R.id.navigation_chrome_subtitles,
            R.id.navigation_settings_player,
            R.id.navigation_settings_updates,
            R.id.navigation_settings_ui,
            R.id.navigation_settings_account,
            R.id.navigation_settings_providers,
            R.id.navigation_settings_general,
            R.id.navigation_settings_extensions,
            R.id.navigation_settings_plugins,
            R.id.navigation_test_providers,
        ).contains(destination.id)


        /*val dontPush = listOf(
            R.id.navigation_home,
            R.id.navigation_search,
            R.id.navigation_results_phone,
            R.id.navigation_results_tv,
            R.id.navigation_player,
            R.id.navigation_quick_search,
        ).contains(destination.id)

        binding?.navHostFragment?.apply {
            val params = layoutParams as ConstraintLayout.LayoutParams
            val push =
                if (!dontPush && isLayout(TV or EMULATOR)) resources.getDimensionPixelSize(R.dimen.navbar_width) else 0

            if (!this.isLtr()) {
                params.setMargins(
                    params.leftMargin,
                    params.topMargin,
                    push,
                    params.bottomMargin
                )
            } else {
                params.setMargins(
                    push,
                    params.topMargin,
                    params.rightMargin,
                    params.bottomMargin
                )
            }

            layoutParams = params
        }*/

        binding?.apply {
            navRailView.isVisible = isNavVisible && isLandscape()
            navView.isVisible = isNavVisible && !isLandscape()
            navViewContainer.isVisible = isNavVisible && !isLandscape()
            
            navHostFragment.apply {
                val marginPx = resources.getDimensionPixelSize(R.dimen.nav_rail_view_width)
                layoutParams =
                    (navHostFragment.layoutParams as ViewGroup.MarginLayoutParams).apply {
                        marginStart =
                            if (isNavVisible && isLandscape() && isLayout(TV or EMULATOR)) marginPx else 0
                    }
            }

            /**
             * We need to make sure if we return to a sub-fragment,
             * the correct navigation item is selected so that it does not
             * highlight the wrong one in UI.
             */
            when (destination.id) {
                in listOf(
                    R.id.navigation_downloads,
                    R.id.navigation_download_child,
                    R.id.navigation_download_queue
                ) -> {
                    navRailView.menu.findItem(R.id.navigation_downloads)?.isChecked = true
                    navView.menu.findItem(R.id.navigation_downloads)?.isChecked = true
                    // If we are on phone, Downloads is in More
                    if (navRailView.menu.findItem(R.id.navigation_downloads) == null) {
                        navRailView.menu.findItem(R.id.navigation_more)?.isChecked = true
                        navView.menu.findItem(R.id.navigation_more)?.isChecked = true
                    }
                }

                in listOf(
                    R.id.navigation_library
                ) -> {
                    navRailView.menu.findItem(R.id.navigation_library)?.isChecked = true
                    navView.menu.findItem(R.id.navigation_library)?.isChecked = true
                    // If we are on phone, Library is in More
                    if (navRailView.menu.findItem(R.id.navigation_library) == null) {
                        navRailView.menu.findItem(R.id.navigation_more)?.isChecked = true
                        navView.menu.findItem(R.id.navigation_more)?.isChecked = true
                    }
                }

                in listOf(
                    R.id.navigation_game,
                    R.id.navigation_game_player,
                    R.id.navigation_saved_games
                ) -> {
                    navRailView.menu.findItem(R.id.navigation_game)?.isChecked = true
                    navView.menu.findItem(R.id.navigation_game)?.isChecked = true
                }

                in listOf(
                    R.id.navigation_more
                ) -> {
                    navRailView.menu.findItem(R.id.navigation_more)?.isChecked = true
                    navView.menu.findItem(R.id.navigation_more)?.isChecked = true
                }

                in listOf(
                    R.id.navigation_settings,
                    R.id.navigation_subtitles,
                    R.id.navigation_chrome_subtitles,
                    R.id.navigation_settings_player,
                    R.id.navigation_settings_updates,
                    R.id.navigation_settings_ui,
                    R.id.navigation_settings_account,
                    R.id.navigation_settings_providers,
                    R.id.navigation_settings_general,
                    R.id.navigation_settings_extensions,
                    R.id.navigation_settings_plugins,
                    R.id.navigation_test_providers
                ) -> {
                    navRailView.menu.findItem(R.id.navigation_settings)?.isChecked = true
                    navView.menu.findItem(R.id.navigation_settings)?.isChecked = true
                    // If we are on phone, Settings is in More
                    if (navRailView.menu.findItem(R.id.navigation_settings) == null) {
                        navRailView.menu.findItem(R.id.navigation_more)?.isChecked = true
                        navView.menu.findItem(R.id.navigation_more)?.isChecked = true
                    }
                }
            }
            updateFloatingMenuSelection(destination.id)
        }
    }

    private fun updateFloatingMenuSelection(destinationId: Int) {
        val menuBinding = binding?.moreMenuLayout ?: return

        val primaryColor = getResourceColor(R.attr.colorPrimary)
        val backgroundColor = getResourceColor(R.attr.primaryBlackBackground)
        val textColor = getResourceColor(R.attr.textColor)

        val isLibrary = destinationId == R.id.navigation_library
        val isDownloads =
            destinationId == R.id.navigation_downloads || destinationId == R.id.navigation_download_child || destinationId == R.id.navigation_download_queue
        val isSettings = listOf(
            R.id.navigation_settings,
            R.id.navigation_subtitles,
            R.id.navigation_chrome_subtitles,
            R.id.navigation_settings_player,
            R.id.navigation_settings_updates,
            R.id.navigation_settings_ui,
            R.id.navigation_settings_account,
            R.id.navigation_settings_providers,
            R.id.navigation_settings_general,
            R.id.navigation_settings_extensions,
            R.id.navigation_settings_plugins,
            R.id.navigation_test_providers
        ).contains(destinationId)

        menuBinding.fabLibrary.apply {
            backgroundTintList =
                ColorStateList.valueOf(if (isLibrary) primaryColor else backgroundColor)
            imageTintList = ColorStateList.valueOf(if (isLibrary) primaryColor else textColor)
        }
        menuBinding.fabDownloads.apply {
            backgroundTintList =
                ColorStateList.valueOf(if (isDownloads) primaryColor else backgroundColor)
            imageTintList = ColorStateList.valueOf(if (isDownloads) primaryColor else textColor)
        }
        menuBinding.fabSettings.apply {
            backgroundTintList =
                ColorStateList.valueOf(if (isSettings) primaryColor else backgroundColor)
            imageTintList = ColorStateList.valueOf(if (isSettings) primaryColor else textColor)
        }
    }

    //private var mCastSession: CastSession? = null
    var mSessionManager: SessionManager? = null
    private val mSessionManagerListener: SessionManagerListener<Session> by lazy { SessionManagerListenerImpl() }

    private inner class SessionManagerListenerImpl : SessionManagerListener<Session> {
        override fun onSessionStarting(session: Session) {
        }

        override fun onSessionStarted(session: Session, sessionId: String) {
            invalidateOptionsMenu()
        }

        override fun onSessionStartFailed(session: Session, i: Int) {
        }

        override fun onSessionEnding(session: Session) {
        }

        override fun onSessionResumed(session: Session, wasSuspended: Boolean) {
            invalidateOptionsMenu()
        }

        override fun onSessionResumeFailed(session: Session, i: Int) {
        }

        override fun onSessionSuspended(session: Session, i: Int) {
        }

        override fun onSessionEnded(session: Session, error: Int) {
        }

        override fun onSessionResuming(session: Session, s: String) {
        }
    }

    override fun onResume() {
        super.onResume()
        afterPluginsLoadedEvent += ::onAllPluginsLoaded
        setActivityInstance(this)
        try {
            if (isCastApiAvailable()) {
                mSessionManager?.addSessionManagerListener(mSessionManagerListener)
            }
        } catch (e: Exception) {
            logError(e)
        }
    }

    override fun onPause() {
        super.onPause()

        // Start any delayed updates
        if (ApkInstaller.delayedInstaller?.startInstallation() == true) {
            Toast.makeText(this, R.string.update_started, Toast.LENGTH_LONG).show()
        }
        try {
            if (isCastApiAvailable()) {
                mSessionManager?.removeSessionManagerListener(mSessionManagerListener)
                //mCastSession = null
            }
        } catch (e: Exception) {
            logError(e)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        CommonActivity.dispatchKeyEvent(this, event) ?: super.dispatchKeyEvent(event)

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean =
        CommonActivity.onKeyDown(this, keyCode, event) ?: super.onKeyDown(keyCode, event)


    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        onUserLeaveHint(this)
    }

    @SuppressLint("ApplySharedPref") // commit since the op needs to be synchronous
    private fun showChangelogDialog() {
        val markwon = io.noties.markwon.Markwon.builder(this)
            .usePlugin(io.noties.markwon.linkify.LinkifyPlugin.create())
            .build()

        val changelog = try {
            val jsonString = assets.open("changelogs.json").bufferedReader().use { it.readText() }
            val changelogs = com.lagradost.cloudstream3.utils.AppUtils.parseJson<List<ChangelogItem>>(jsonString)
            // Find matching version or use first one
            val currentChangelog = changelogs.find { it.version == BuildConfig.VERSION_NAME } ?: changelogs.firstOrNull()
            
            if (currentChangelog != null) {
                currentChangelog.markdown
            } else {
                getDefaultChangelog()
            }
        } catch (e: Exception) {
            getDefaultChangelog()
        }

        // Theme adaptive and stylish BottomSheetDialog
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this, R.style.AppBottomSheetDialogTheme)
        val dialogView = layoutInflater.inflate(R.layout.dialog_changelog, null)
        dialog.setContentView(dialogView)

        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<android.view.View>(com.google.android.material.R.id.design_bottom_sheet)
            if (bottomSheet != null) {
                val behavior = com.google.android.material.bottomsheet.BottomSheetBehavior.from(bottomSheet)
                behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
            }
        }

        // X button removed from layout (commented in dialog_changelog.xml)
        // val closeButton = dialogView.findViewById<android.widget.ImageView>(R.id.closeButton)
        val changelogTextView = dialogView.findViewById<android.widget.TextView>(R.id.changelogTextView)

        markwon.setMarkdown(changelogTextView, changelog)

        // closeButton?.setOnClickListener {
        //     dialog.dismiss()
        // }

        dialog.show()
    }

    private data class ChangelogItem(
        val version: String,
        val markdown: String
    )

    private fun getDefaultChangelog(): String {
        return """
            # PluginStream Max v${BuildConfig.VERSION_NAME}
            
            ### 🚀 What's New
            - **Settings Migration**: Migrated all settings from PluginStream.
            - **Developer Profile**: Added a beautiful new developer profile.
            - **FAQ Section**: Integrated a comprehensive FAQ section.
            - **Legal & Privacy**: Added detailed privacy policy and terms of service.
            - **System Compatibility**: New tool to check if your device is ready for PluginStream.
            - **App Info & Cache**: Quick access to app settings and cache management.
            - **Markdown Support**: Changelogs and legal texts now support rich formatting.
            
            ### 🛠 Fixes & Improvements
            - Improved stability on Android TV.
            - Faster extension loading.
            - Fixed various UI bugs in the settings screen.
            - Optimized performance for low-end devices.
            
            *Thanks for using PluginStream!*
        """.trimIndent()
    }

    private fun showConfirmExitDialog(settingsManager: SharedPreferences) {
        val confirmBeforeExit = settingsManager.getInt(getString(R.string.confirm_exit_key), -1)

        if (confirmBeforeExit == 1 || (confirmBeforeExit == -1 && isLayout(PHONE))) {
            // finish() causes a bug on some TVs where player
            // may keep playing after closing the app.
            if (isLayout(TV)) exitProcess(0) else finish()
            return
        }

        val dialogView = layoutInflater.inflate(R.layout.confirm_exit_dialog, null)
        val dontShowAgainCheck: CheckBox = dialogView.findViewById(R.id.checkboxDontShowAgain)
        val builder: AlertDialog.Builder = AlertDialog.Builder(this)
        builder.setView(dialogView)
            .setTitle(R.string.confirm_exit_dialog)
            .setNegativeButton(R.string.no) { _, _ -> /*NO-OP*/ }
            .setPositiveButton(R.string.yes) { _, _ ->
                if (dontShowAgainCheck.isChecked) {
                    settingsManager.edit(commit = true) {
                        putInt(getString(R.string.confirm_exit_key), 1)
                    }
                }
                // finish() causes a bug on some TVs where player
                // may keep playing after closing the app.
                if (isLayout(TV)) exitProcess(0) else finish()
            }

        builder.show().setDefaultFocus()
    }

    override fun onDestroy() {
        filesToDelete.forEach { path ->
            val result = File(path).deleteRecursively()
            if (result) {
                Log.d(TAG, "Deleted temporary file: $path")
            } else {
                Log.d(TAG, "Failed to delete temporary file: $path")
            }
        }
        filesToDelete = setOf()

        // Download service restart broadcast (important)
        try {
            val broadcastIntent = Intent("restart_service")
            broadcastIntent.setClass(this, VideoDownloadRestartReceiver::class.java)
            sendBroadcast(broadcastIntent)
        } catch (e: Exception) {
            logError(e)
        }

        afterPluginsLoadedEvent -= ::onAllPluginsLoaded
        detachBackPressedCallback("MainActivityDefault")
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        handleAppIntent(intent)
        super.onNewIntent(intent)
    }

    private fun handleAppIntent(intent: Intent?) {
        if (intent == null) return
        val str = intent.dataString
        loadCache()

        handleAppIntentUrl(this, str, false, intent.extras)
    }

    private fun NavDestination.matchDestination(@IdRes destId: Int): Boolean =
        hierarchy.any { it.id == destId }

    private var lastNavTime = 0L
    private fun onNavDestinationSelected(item: MenuItem, navController: NavController): Boolean {
        val currentTime = System.currentTimeMillis()
        // safeDebounce: Check if a previous tap happened within the last 100ms
        if (currentTime - lastNavTime < 100) return false
        lastNavTime = currentTime

        val destinationId = item.itemId

        if (isFloatingMenuVisible) {
            hideFloatingMenu()
        }

        // Check if we are already at the selected destination
        if (navController.currentDestination?.id == destinationId) {
            // If on TV, we might want to refresh or scroll to top, but for now just return true to indicate it's handled
            return true
        }

        // Make all nav buttons focus on this specific view when nextFocusRightId
        val targetView = when (destinationId) {
            // Please note that if R.id.navigation_home is readded, then it will only take affect when
            // navigation to home for the second time as onNavDestinationSelected will not get called
            // when first loading up the app

            // R.id.navigation_home -> R.id.home_preview_change_api
            R.id.navigation_search -> R.id.main_search
            R.id.navigation_library -> R.id.main_search
            R.id.navigation_downloads -> R.id.download_appbar
            R.id.navigation_settings -> R.id.settings_toolbar
            else -> null
        }
        if (targetView != null && isLayout(TV or EMULATOR)) {
            val fromView = binding?.navRailView
            if (fromView != null) {
                fromView.nextFocusRightId = targetView

                for (focusView in arrayOf(
                    R.id.navigation_downloads,
                    R.id.navigation_home,
                    R.id.navigation_search,
                    R.id.navigation_library,
                    R.id.navigation_settings,
                )) {
                    fromView.findViewById<View?>(focusView)?.nextFocusRightId = targetView
                }
            }
        }

        val builder = NavOptions.Builder().setLaunchSingleTop(true).setRestoreState(true)
            .setEnterAnim(R.anim.enter_anim)
            .setExitAnim(R.anim.exit_anim)
            .setPopEnterAnim(R.anim.pop_enter)
            .setPopExitAnim(R.anim.pop_exit)
        if (item.order and Menu.CATEGORY_SECONDARY == 0) {
            builder.setPopUpTo(
                navController.graph.findStartDestination().id,
                inclusive = false,
                saveState = true
            )
        }
        return try {
            navController.navigate(destinationId, null, builder.build())
            updateNavIconTint(binding?.navRailView)
            updateNavIconTint(binding?.navView)
            true
        } catch (e: Exception) {
            Log.e("NavigationError", "Failed to navigate: ${e.message}")
            false
        }
    }

    private fun updateNavIconTint(view: View?) {
        val navView = view as? com.google.android.material.navigation.NavigationBarView ?: return
        val navIconColor = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_checked)
            ),
            intArrayOf(
                getResourceColor(R.attr.textColor).let { if (it == 0) getResourceColor(android.R.attr.textColorPrimary) else it },
                getResourceColor(R.attr.textColor, 0.6f).let { if (it == 0) getResourceColor(android.R.attr.textColorSecondary, 0.6f) else it }
            )
        )
        navView.apply {
            itemIconTintList = null // Clear global tint
            val menu = menu
            for (i in 0 until menu.size()) {
                val item = menu.getItem(i)
                val itemView = findViewById<View>(item.itemId)

                // All icons follow theme and standard behavior
                item.iconTintList = navIconColor
                itemView?.let { v ->
                    val iconView = v.findViewById<ImageView>(com.google.android.material.R.id.navigation_bar_item_icon_view)
                    val indicator = v.findViewById<View>(com.google.android.material.R.id.navigation_bar_item_active_indicator_view)

                    // Theme adaptive colors
                    val context = v.context
                    val typedValue = android.util.TypedValue()
                    context.theme.resolveAttribute(R.attr.textColor, typedValue, true)
                    val textColor = typedValue.data
                    context.theme.resolveAttribute(R.attr.colorPrimary, typedValue, true)
                    val primaryColor = typedValue.data

                    // Reset animations/scaling for all icons
                    iconView?.scaleX = 1.0f
                    iconView?.scaleY = 1.0f
                    v.translationY = 0f

                    if (item.isChecked) {
                        indicator?.visibility = if (isLayout(TV or EMULATOR)) View.VISIBLE else View.GONE
                        indicator?.alpha = 1f
                        iconView?.setColorFilter(primaryColor)
                    } else {
                        // Only hide indicator if it's not checked
                        indicator?.alpha = 0f
                        indicator?.visibility = View.GONE
                        iconView?.setColorFilter(textColor)
                    }
                }
            }
        }
    }

    private val pluginsLock = Mutex()
    private fun onAllPluginsLoaded(success: Boolean = false) {
        ioSafe {
            pluginsLock.withLock {
                allProviders.withLock {
                    // Load cloned sites after plugins have been loaded since clones depend on plugins.
                    try {
                        getKey<Array<SettingsGeneral.CustomSite>>(USER_PROVIDER_API)?.let { list ->
                            list.forEach { custom ->
                                allProviders.firstOrNull {
                                    it::class.simpleName == custom.parentClassName
                                }?.let {
                                    allProviders.add(
                                        it::class.createInstance().apply {
                                            name = custom.name
                                            lang = custom.lang
                                            mainUrl = custom.url.trimEnd('/')
                                            canBeOverridden = false
                                        }
                                    )
                                }
                            }
                        }
                        // it.hashCode() is not enough to make sure they are distinct
                        apis = allProviders.distinctBy {
                            it.lang + it.name + it.mainUrl + it::class.qualifiedName
                        }
                        APIHolder.apiMap = null
                    } catch (e: Exception) {
                        logError(e)
                    }
                }
            }
        }
    }

    lateinit var viewModel: ResultViewModel2
    lateinit var syncViewModel: SyncViewModel
    private var libraryViewModel: LibraryViewModel? = null

    /** kinda dirty, however it signals that we should use the watch status as sync or not*/
    var isLocalList: Boolean = false
    override fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? {

        viewModel = ViewModelProvider(this)[ResultViewModel2::class.java]
        syncViewModel = ViewModelProvider(this)[SyncViewModel::class.java]

        return super.onCreateView(name, context, attrs)
    }

    private fun hidePreviewPopupDialog() {
        bottomPreviewPopup.dismissSafe(this)
        lastPopupJob?.cancel()
        lastPopupJob = null
        bottomPreviewPopup = null
        bottomPreviewBinding = null
    }

    private var bottomPreviewPopup: Dialog? = null
    private var bottomPreviewBinding: BottomResultviewPreviewBinding? = null
    private fun showPreviewPopupDialog(): BottomResultviewPreviewBinding {
        val ret = (bottomPreviewBinding ?: run {

            val builder: Dialog
            val layout: Int

            if (isLayout(PHONE)) {
                builder =
                    BottomSheetDialog(this)
                layout = R.layout.bottom_resultview_preview
            } else {
                builder =
                    Dialog(this, R.style.DialogHalfFullscreen)
                layout = R.layout.bottom_resultview_preview_tv
                // No way to do this in styles :(
                builder.window?.setGravity(Gravity.CENTER_VERTICAL or Gravity.END)
            }

            val root = layoutInflater.inflate(layout, null, false)
            val binding = BottomResultviewPreviewBinding.bind(root)

            bottomPreviewBinding = binding
            builder.setContentView(root)
            builder.setOnDismissListener {
                bottomPreviewPopup = null
                bottomPreviewBinding = null
                viewModel.clear()
            }
            builder.setCanceledOnTouchOutside(true)
            builder.show()
            bottomPreviewPopup = builder
            binding
        })

        return ret
    }

    var binding: ActivityMainBinding? = null

    object TvFocus {
        data class FocusTarget(
            val width: Int,
            val height: Int,
            val x: Float,
            val y: Float,
        ) {
            companion object {
                fun lerp(a: FocusTarget, b: FocusTarget, lerp: Float): FocusTarget {
                    val ilerp = 1 - lerp
                    return FocusTarget(
                        width = (a.width * ilerp + b.width * lerp).toInt(),
                        height = (a.height * ilerp + b.height * lerp).toInt(),
                        x = a.x * ilerp + b.x * lerp,
                        y = a.y * ilerp + b.y * lerp
                    )
                }
            }
        }

        var last: FocusTarget = FocusTarget(0, 0, 0.0f, 0.0f)
        var current: FocusTarget = FocusTarget(0, 0, 0.0f, 0.0f)

        var focusOutline: WeakReference<View> = WeakReference(null)
        var lastFocus: WeakReference<View> = WeakReference(null)
        private val layoutListener: View.OnLayoutChangeListener =
            View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                // shitty fix for layouts
                lastFocus.get()?.apply {
                    updateFocusView(
                        this, same = true
                    )
                    postDelayed({
                        updateFocusView(
                            lastFocus.get(), same = false
                        )
                    }, 300)
                }
            }
        private val attachListener: View.OnAttachStateChangeListener =
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    updateFocusView(v)
                }

                override fun onViewDetachedFromWindow(v: View) {
                    // removes the focus view but not the listener as updateFocusView(null) will remove the listener
                    focusOutline.get()?.isVisible = false
                }
            }
        /*private val scrollListener = object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                current = current.copy(x = current.x + dx, y = current.y + dy)
                setTargetPosition(current)
            }
        }*/

        private fun setTargetPosition(target: FocusTarget) {
            focusOutline.get()?.apply {
                layoutParams = layoutParams?.apply {
                    width = target.width
                    height = target.height
                }

                translationX = target.x
                translationY = target.y
                bringToFront()
            }
        }

        private var animator: ValueAnimator? = null

        /** if this is enabled it will keep the focus unmoving
         *  during listview move */
        private const val NO_MOVE_LIST: Boolean = false

        /** If this is enabled then it will try to move the
         * listview focus to the left instead of center */
        private const val LEFTMOST_MOVE_LIST: Boolean = true

        private val reflectedScroll by lazy {
            try {
                RecyclerView::class.java.declaredMethods.firstOrNull {
                    it.name == "scrollStep"
                }?.also { it.isAccessible = true }
            } catch (t: Throwable) {
                null
            }
        }

        @MainThread
        fun updateFocusView(newFocus: View?, same: Boolean = false) {
            val focusOutline = focusOutline.get() ?: return
            val lastView = lastFocus.get()
            val exactlyTheSame = lastView == newFocus && newFocus != null
            if (!exactlyTheSame) {
                lastView?.removeOnLayoutChangeListener(layoutListener)
                lastView?.removeOnAttachStateChangeListener(attachListener)
                (lastView?.parent as? RecyclerView)?.apply {
                    removeOnLayoutChangeListener(layoutListener)
                    //removeOnScrollListener(scrollListener)
                }
            }

            val wasGone = focusOutline.isGone

            val visible =
                newFocus != null && newFocus.measuredHeight > 0 && newFocus.measuredWidth > 0 && newFocus.isShown && newFocus.tag != "tv_no_focus_tag"
            focusOutline.isVisible = visible

            if (newFocus != null) {
                lastFocus = WeakReference(newFocus)
                val parent = newFocus.parent
                var targetDx = 0
                if (parent is RecyclerView) {
                    val layoutManager = parent.layoutManager
                    if (layoutManager is LinearListLayout && layoutManager.orientation == LinearLayoutManager.HORIZONTAL) {
                        val dx =
                            LinearSnapHelper().calculateDistanceToFinalSnap(layoutManager, newFocus)
                                ?.get(0)

                        if (dx != null) {
                            val rdx = if (LEFTMOST_MOVE_LIST) {
                                // this makes the item the leftmost in ltr, instead of center
                                val diff =
                                    ((layoutManager.width - layoutManager.paddingStart - newFocus.measuredWidth) / 2) - newFocus.marginStart
                                dx + if (parent.isRtl()) {
                                    -diff
                                } else {
                                    diff
                                }
                            } else {
                                if (dx > 0) dx else 0
                            }

                            if (!NO_MOVE_LIST) {
                                parent.smoothScrollBy(rdx, 0)
                            } else {
                                val smoothScroll = reflectedScroll
                                if (smoothScroll == null) {
                                    parent.smoothScrollBy(rdx, 0)
                                } else {
                                    try {
                                        // this is very fucked but because it is a protected method to
                                        // be able to compute the scroll I use reflection, scroll, then
                                        // scroll back, then smooth scroll and set the no move
                                        val out = IntArray(2)
                                        smoothScroll.invoke(parent, rdx, 0, out)
                                        val scrolledX = out[0]
                                        if (abs(scrolledX) <= 0) { // newFocus.measuredWidth*2
                                            smoothScroll.invoke(parent, -rdx, 0, out)
                                            parent.smoothScrollBy(scrolledX, 0)
                                            if (NO_MOVE_LIST) targetDx = scrolledX
                                        }
                                    } catch (t: Throwable) {
                                        parent.smoothScrollBy(rdx, 0)
                                    }
                                }
                            }
                        }
                    }
                }

                val out = IntArray(2)
                newFocus.getLocationInWindow(out)
                val (screenX, screenY) = out
                var (x, y) = screenX.toFloat() to screenY.toFloat()
                val (currentX, currentY) = focusOutline.translationX to focusOutline.translationY

                if (!newFocus.isLtr()) {
                    x = x - focusOutline.rootView.width + newFocus.measuredWidth
                }
                x -= targetDx

                // out of bounds = 0,0
                if (screenX == 0 && screenY == 0) {
                    focusOutline.isVisible = false
                }
                if (!exactlyTheSame) {
                    (newFocus.parent as? RecyclerView)?.apply {
                        addOnLayoutChangeListener(layoutListener)
                        //addOnScrollListener(scrollListener)
                    }
                    newFocus.addOnLayoutChangeListener(layoutListener)
                    newFocus.addOnAttachStateChangeListener(attachListener)
                }
                val start = FocusTarget(
                    x = currentX,
                    y = currentY,
                    width = focusOutline.measuredWidth,
                    height = focusOutline.measuredHeight
                )
                val end = FocusTarget(
                    x = x,
                    y = y,
                    width = newFocus.measuredWidth,
                    height = newFocus.measuredHeight
                )

                // if they are the same within then snap, aka scrolling
                val deltaMinX = min(end.width / 2, 60.toPx)
                val deltaMinY = min(end.height / 2, 60.toPx)
                if (start.width == end.width && start.height == end.height && (start.x - end.x).absoluteValue < deltaMinX && (start.y - end.y).absoluteValue < deltaMinY) {
                    animator?.cancel()
                    last = start
                    current = end
                    setTargetPosition(end)
                    return
                }

                // if running then "reuse"
                if (animator?.isRunning == true) {
                    current = end
                    return
                } else {
                    animator?.cancel()
                }


                last = start
                current = end

                // if previously gone, then tp
                if (wasGone) {
                    setTargetPosition(current)
                    return
                }

                // animate between a and b
                animator = ValueAnimator.ofFloat(0.0f, 1.0f).apply {
                    startDelay = 0
                    duration = 200
                    addUpdateListener { animation ->
                        val animatedValue = animation.animatedValue as Float
                        val target = FocusTarget.lerp(last, current, minOf(animatedValue, 1.0f))
                        setTargetPosition(target)
                    }
                    start()
                }

                // post check
                if (!same) {
                    newFocus.postDelayed({
                        updateFocusView(lastFocus.get(), same = true)
                    }, 200)
                }

                /*

                the following is working, but somewhat bad code code

                if (!wasGone) {
                    (focusOutline.parent as? ViewGroup)?.let {
                        TransitionManager.endTransitions(it)
                        TransitionManager.beginDelayedTransition(
                            it,
                            TransitionSet().addTransition(ChangeBounds())
                                .addTransition(ChangeTransform())
                                .setDuration(100)
                        )
                    }
                }

                focusOutline.layoutParams = focusOutline.layoutParams?.apply {
                    width = newFocus.measuredWidth
                    height = newFocus.measuredHeight
                }
                focusOutline.translationX = x.toFloat()
                focusOutline.translationY = y.toFloat()*/
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        app.initClient(this, ignoreSSL = false)
        @OptIn(UnsafeSSL::class)
        insecureApp.initClient(this, ignoreSSL = true)

        val settingsManager = PreferenceManager.getDefaultSharedPreferences(this)

        setLastError(this)

        val settingsForProvider = SettingsJson()
        settingsForProvider.enableAdult =
            settingsManager.getBoolean(getString(R.string.enable_nsfw_on_providers_key), false)

        MainAPI.settingsForProvider = settingsForProvider

        loadThemes(this)
        enableEdgeToEdgeCompat()
        setNavigationBarColorCompat(R.attr.primaryGrayBackground)
        updateLocale()
        super.onCreate(savedInstanceState)

        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        updateTv()

        binding = try {
            if (isLayout(TV or EMULATOR)) {
                val newLocalBinding = ActivityMainTvBinding.inflate(layoutInflater, null, false)
                setContentView(newLocalBinding.root)

                if (isLayout(TV) && ANIMATED_OUTLINE) {
                    TvFocus.focusOutline = WeakReference(newLocalBinding.focusOutline)
                    newLocalBinding.root.viewTreeObserver.addOnScrollChangedListener {
                        TvFocus.updateFocusView(TvFocus.lastFocus.get(), same = true)
                    }
                    newLocalBinding.root.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
                        TvFocus.updateFocusView(newFocus)
                    }
                } else {
                    newLocalBinding.focusOutline.isVisible = false
                }

                if (isLayout(TV)) {
                    // Put here any button you don't want focusing it to center the view
                    val exceptionButtons = listOf(
                        //R.id.home_preview_play_btt,
                        R.id.home_preview_info_btt,
                        R.id.home_preview_hidden_next_focus,
                        R.id.home_preview_hidden_prev_focus,
                        R.id.result_play_movie_button,
                        R.id.result_play_series_button,
                        R.id.result_resume_series_button,
                        R.id.result_play_trailer_button,
                        R.id.result_bookmark_Button,
                        R.id.result_favorite_Button,
                        R.id.result_subscribe_Button,
                        R.id.result_search_Button,
                        R.id.result_episodes_show_button,
                    )

                    newLocalBinding.root.viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
                        if (exceptionButtons.contains(newFocus?.id)) return@addOnGlobalFocusChangeListener
                        centerView(newFocus)
                    }
                }

                ActivityMainBinding.bind(newLocalBinding.root) // this may crash
            } else {
                val newLocalBinding = ActivityMainBinding.inflate(layoutInflater, null, false)
                setContentView(newLocalBinding.root)
                newLocalBinding
            }
        } catch (t: Throwable) {
            showToast(txt(R.string.unable_to_inflate, t.message ?: ""), Toast.LENGTH_LONG)
            null
        }

        // Count cold-start launches, used to schedule the "Star Us on GitHub" prompt.
        if (savedInstanceState == null) {
            setKey(STAR_US_LAUNCH_COUNT, (getKey<Int>(STAR_US_LAUNCH_COUNT) ?: 0) + 1)
        }

        // One-time launch animation, drawn over the freshly inflated UI.
        // Skipped when Android is told to remove UI animations in developer options.
        if (savedInstanceState == null && !splashConsumed &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled())
        ) {
            splashConsumed = true
            splashVisible = true
            // Startup dialogs (Instagram/Telegram follow) must not appear on top of
            // the intro, so they are (re)triggered once the overlay finishes.
            SplashOverlay.show(this) {
                splashVisible = false
                showInstagramFollowDialog()
                // Run the update check only now that the intro is gone and home is visible.
                maybeRunAutoUpdate()
            }
        }

        binding?.apply {
            // Apply insets to the container for floating bottom nav
            ViewCompat.setOnApplyWindowInsetsListener(navViewContainer) { view, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())

                // Set the container margins based on system bars for modern floating look
                // This removes the "extra space" below the card while keeping it floating above the system bars
                view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                    // Margin should be system bar height + our desired floating margin (12dp)
                    // If system bar height is 0 (gesture nav), it will still have 12dp margin
                    bottomMargin = insets.bottom + 12.toPx
                    leftMargin = insets.left + 24.toPx
                    rightMargin = insets.right + 24.toPx
                }

                WindowInsetsCompat.CONSUMED
            }

            fixSystemBarsPadding(
                navRailView,
                widthResId = R.dimen.nav_rail_view_width,
                padRight = false,
                padTop = false
            )
        }

        // overscan
        val padding = settingsManager.getInt(getString(R.string.overscan_key), 0).toPx
        binding?.homeRoot?.setPadding(padding, padding, padding, padding)

        changeStatusBarState(isLayout(EMULATOR))

        /** Biometric stuff for users without accounts **/
        val noAccounts = settingsManager.getBoolean(
            getString(R.string.skip_startup_account_select_key),
            false
        ) || accounts.count() <= 1

        if (isLayout(PHONE) && isAuthEnabled(this) && noAccounts) {
            if (deviceHasPasswordPinLock(this)) {
                startBiometricAuthentication(this, R.string.biometric_authentication_title, false)

                promptInfo?.let { prompt ->
                    biometricPrompt?.authenticate(prompt)
                }

                // hide background while authenticating, Sorry moms & dads 🙏
                binding?.navHostFragment?.isInvisible = true
            }
        }

        if (PluginManager.checkSafeModeFile()) {
            safe {
                showToast(R.string.safe_mode_file, Toast.LENGTH_LONG)
            }
        } else if (lastError != null) {
            val dialogView = layoutInflater.inflate(R.layout.crash_initial_dialog, null)
            val builder: AlertDialog.Builder = AlertDialog.Builder(this)
            builder.setView(dialogView)
            val dialog = builder.create()

            dialogView.findViewById<View>(R.id.crash_btn_ok).setOnClickListener {
                dialog.dismiss()
            }
            dialogView.findViewById<View>(R.id.crash_btn_report).setOnClickListener {
                lastError?.let {
                    val subject = "⚠️ Crash Report - CloudStream v${BuildConfig.VERSION_NAME}"
                    val body = "${AppDiagnostics.getDeviceInfo()}\n---\nLatest Logs:\n$it"
                    sendEmailIntent(this@MainActivity, subject, body) {
                        Toast.makeText(this@MainActivity, "No email client found", Toast.LENGTH_SHORT).show()
                    }
                }
                dialog.dismiss()
            }
            dialogView.findViewById<View>(R.id.crash_btn_info).setOnClickListener {
                val tbBuilder: AlertDialog.Builder = AlertDialog.Builder(this@MainActivity)
                tbBuilder.setTitle(R.string.safe_mode_title)
                tbBuilder.setMessage(lastError)
                tbBuilder.setNeutralButton(R.string.sort_copy) { _, _ ->
                    lastError?.let {
                        clipboardHelper(txt(R.string.safe_mode_title), it)
                    }
                }
                tbBuilder.setPositiveButton("Report Crash") { _, _ ->
                    lastError?.let {
                        val subject = "⚠️ Crash Report - CloudStream v${BuildConfig.VERSION_NAME}"
                        val body = "${AppDiagnostics.getDeviceInfo()}\n---\nLatest Logs:\n$it"
                        sendEmailIntent(this@MainActivity, subject, body) {
                            Toast.makeText(this@MainActivity, "No email client found", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                tbBuilder.show()
                dialog.dismiss()
            }

            dialog.show()
        }

        // Defer ALL heavy non-critical work until after the first draw.
        // This dramatically improves perceived startup time.
        binding?.homeRoot?.post {
            // Queue + Cast (needed after UI is laid out)
            DownloadQueueManager.init(this)

            try {
                if (isCastApiAvailable()) {
                    CastContext.getSharedInstance(this) { it.run() }
                        .addOnSuccessListener { mSessionManager = it.sessionManager }
                }
            } catch (t: Throwable) {
                logError(t)
            }

            // Dialog Ad - network fetch + OkHttp build
            showDialogAd()

            // Version backup / oat deletion / changelog
            safe {
                val appVer = BuildConfig.VERSION_NAME
                val lastAppAutoBackup: String = getKey<String>("VERSION_NAME") ?: ""
                if (appVer != lastAppAutoBackup) {
                    setKey("VERSION_NAME", BuildConfig.VERSION_NAME)
                    if (lastAppAutoBackup.isNotEmpty()) {
                        safe { backup(this@MainActivity) }
                        safe { PluginManager.deleteAllOatFiles(this@MainActivity) }
                        main { showChangelogDialog() }
                    }
                }
            }

            // jsdelivr proxy connectivity check
            if (this@MainActivity.getKey<Boolean>(getString(R.string.jsdelivr_proxy_key)) == null && isNetworkAvailable()) {
                ioSafe {
                    val enabled = !checkGithubConnectivity()
                    this@MainActivity.setKey(getString(R.string.jsdelivr_proxy_key), enabled)
                    if (enabled) {
                        main {
                            showSnackbar(
                                this@MainActivity,
                                R.string.jsdelivr_enabled,
                                Snackbar.LENGTH_LONG,
                                R.string.revert
                            ) { setKey(getString(R.string.jsdelivr_proxy_key), false) }
                        }
                    }
                }
            }

            ioSafe { SafeFile.check(this@MainActivity) }

            // Plugin loading - heaviest block, absolutely must run after first draw
            if (!PluginManager.checkSafeModeFile() && lastError == null) {
                ioSafe {
                    DataStoreHelper.currentHomePage?.let { homeApi ->
                        mainPluginsLoadedEvent.invoke(loadSinglePlugin(this@MainActivity, homeApi))
                    } ?: run {
                        mainPluginsLoadedEvent.invoke(false)
                    }

                    ioSafe {
                        if (settingsManager.getBoolean(
                                getString(R.string.auto_update_plugins_key),
                                true
                            )
                        ) {
                            PluginManager.___DO_NOT_CALL_FROM_A_PLUGIN_updateAllOnlinePluginsAndLoadThem(
                                this@MainActivity
                            )
                        } else {
                            ___DO_NOT_CALL_FROM_A_PLUGIN_loadAllOnlinePlugins(this@MainActivity)
                        }

                        val autoDownloadPlugin = AutoDownloadMode.getEnum(
                            settingsManager.getInt(
                                getString(R.string.auto_download_plugins_key),
                                0
                            )
                        ) ?: AutoDownloadMode.Disable
                        if (autoDownloadPlugin != AutoDownloadMode.Disable) {
                            PluginManager.___DO_NOT_CALL_FROM_A_PLUGIN_downloadNotExistingPluginsAndLoad(
                                this@MainActivity,
                                autoDownloadPlugin
                            )
                        }
                    }

                    ioSafe {
                        PluginManager.___DO_NOT_CALL_FROM_A_PLUGIN_loadAllLocalPlugins(
                            this@MainActivity,
                            false
                        )
                    }
                }
            }
        }


        fun setUserData(status: Resource<SyncAPI.AbstractSyncStatus>?) {
            if (isLocalList) return
            bottomPreviewBinding?.apply {
                when (status) {
                    is Resource.Success -> {
                        resultviewPreviewBookmark.isEnabled = true
                        resultviewPreviewBookmark.setText(status.value.status.stringRes)
                        resultviewPreviewBookmark.setIconResource(status.value.status.iconRes)
                    }

                    is Resource.Failure -> {
                        resultviewPreviewBookmark.isEnabled = false
                        resultviewPreviewBookmark.setIconResource(R.drawable.ic_baseline_bookmark_border_24)
                        resultviewPreviewBookmark.text = status.errorString
                    }

                    else -> {
                        resultviewPreviewBookmark.isEnabled = false
                        resultviewPreviewBookmark.showProgress()
                        //resultviewPreviewBookmark.setIconResource(R.drawable.ic_baseline_bookmark_border_24)
                        //resultviewPreviewBookmark.setText(R.string.loading)
                    }
                }
            }
        }

        fun setWatchStatus(state: WatchType?) {
            if (!isLocalList || state == null) return

            bottomPreviewBinding?.resultviewPreviewBookmark?.apply {
                setIconResource(state.iconRes)
                setText(state.stringRes)
            }
        }

        fun setSubscribeStatus(state: Boolean?) {
            bottomPreviewBinding?.resultviewPreviewSubscribe?.apply {
                if (state != null) {
                    val drawable = if (state) {
                        R.drawable.ic_baseline_notifications_active_24
                    } else {
                        R.drawable.baseline_notifications_none_24
                    }
                    setImageResource(drawable)
                }
                isVisible = state != null

                setOnClickListener {
                    viewModel.toggleSubscriptionStatus(context) { newStatus: Boolean? ->
                        if (newStatus == null) return@toggleSubscriptionStatus

                        val message = if (newStatus) {
                            // Kinda icky to have this here, but it works.
                            SubscriptionWorkManager.enqueuePeriodicWork(context)
                            R.string.subscription_new
                        } else {
                            R.string.subscription_deleted
                        }

                        val name = (viewModel.page.value as? Resource.Success)?.value?.title
                            ?: txt(R.string.no_data).asStringNull(context) ?: ""
                        showToast(txt(message, name), Toast.LENGTH_SHORT)
                    }
                }
            }
        }

        observe(viewModel.watchStatus, ::setWatchStatus)
        observe(syncViewModel.userData, ::setUserData)
        observeNullable(viewModel.subscribeStatus, ::setSubscribeStatus)

        observeNullable(viewModel.page) { resource ->
            if (resource == null) {
                hidePreviewPopupDialog()
                return@observeNullable
            }
            when (resource) {
                is Resource.Failure -> {
                    showToast(R.string.error)
                    viewModel.clear()
                    hidePreviewPopupDialog()
                }

                is Resource.Loading -> {
                    showPreviewPopupDialog().apply {
                        resultviewPreviewLoading.isVisible = true
                        resultviewPreviewResult.isVisible = false
                        resultviewPreviewLoadingShimmer.startShimmer()
                    }
                }

                is Resource.Success -> {
                    val d = resource.value
                    showPreviewPopupDialog().apply {
                        resultviewPreviewLoading.isVisible = false
                        resultviewPreviewResult.isVisible = true
                        resultviewPreviewLoadingShimmer.stopShimmer()

                        resultviewPreviewTitle.text = d.title

                        resultviewPreviewMetaType.setText(d.typeText)
                        resultviewPreviewMetaYear.setText(d.yearText)
                        resultviewPreviewMetaDuration.setText(d.durationText)
                        resultviewPreviewMetaRating.setText(d.ratingText)

                        resultviewPreviewDescription.setTextHtml(d.plotText)
                        if (isLayout(PHONE)) {
                            resultviewPreviewPoster.loadImage(
                                d.posterImage ?: d.posterBackgroundImage,
                                headers = d.posterHeaders
                            )
                        } else {
                            resultviewPreviewPoster.loadImage(
                                d.posterBackgroundImage ?: d.posterImage,
                                headers = d.posterHeaders
                            )
                        }

                        setUserData(syncViewModel.userData.value)
                        setWatchStatus(viewModel.watchStatus.value)
                        setSubscribeStatus(viewModel.subscribeStatus.value)

                        resultviewPreviewBookmark.setOnClickListener {
                            //viewModel.updateWatchStatus(WatchType.PLANTOWATCH)
                            if (isLocalList) {
                                val value = viewModel.watchStatus.value ?: WatchType.NONE

                                this@MainActivity.showBottomDialog(
                                    WatchType.entries.map { getString(it.stringRes) }.toList(),
                                    value.ordinal,
                                    this@MainActivity.getString(R.string.action_add_to_bookmarks),
                                    showApply = false,
                                    {}) {
                                    viewModel.updateWatchStatus(
                                        WatchType.entries[it],
                                        this@MainActivity
                                    )
                                }
                            } else {
                                val value =
                                    (syncViewModel.userData.value as? Resource.Success)?.value?.status
                                        ?: SyncWatchType.NONE

                                this@MainActivity.showBottomDialog(
                                    SyncWatchType.entries.map { getString(it.stringRes) }.toList(),
                                    value.ordinal,
                                    this@MainActivity.getString(R.string.action_add_to_bookmarks),
                                    showApply = false,
                                    {}) {
                                    syncViewModel.setStatus(SyncWatchType.entries[it].internalId)
                                    syncViewModel.publishUserData()
                                }
                            }
                        }

                        observeNullable(viewModel.favoriteStatus) observeFavoriteStatus@{ isFavorite ->
                            resultviewPreviewFavorite.isVisible = isFavorite != null
                            if (isFavorite == null) return@observeFavoriteStatus

                            val drawable = if (isFavorite) {
                                R.drawable.ic_baseline_favorite_24
                            } else {
                                R.drawable.ic_baseline_favorite_border_24
                            }

                            resultviewPreviewFavorite.setImageResource(drawable)
                        }

                        resultviewPreviewFavorite.setOnClickListener {
                            viewModel.toggleFavoriteStatus(this@MainActivity) { newStatus: Boolean? ->
                                if (newStatus == null) return@toggleFavoriteStatus

                                val message = if (newStatus) {
                                    R.string.favorite_added
                                } else {
                                    R.string.favorite_removed
                                }

                                val name = (viewModel.page.value as? Resource.Success)?.value?.title
                                    ?: txt(R.string.no_data).asStringNull(this@MainActivity) ?: ""
                                showToast(txt(message, name), Toast.LENGTH_SHORT)
                            }
                        }

                        if (isLayout(PHONE)) // dont want this clickable on tv layout
                            resultviewPreviewDescription.setOnClickListener { view ->
                                view.context?.let { ctx ->
                                    val builder: AlertDialog.Builder =
                                        AlertDialog.Builder(ctx, R.style.AlertDialogCustom)
                                    builder.setMessage(d.plotText.asString(ctx).html())
                                        .setTitle(d.plotHeaderText.asString(ctx))
                                        .show()
                                }
                            }

                        resultviewPreviewMoreInfo.setOnClickListener {
                            viewModel.clear()
                            hidePreviewPopupDialog()
                            lastPopup?.let {
                                loadSearchResult(it)
                            }
                        }
                    }
                }
            }
        }

//        ioSafe {
//            val plugins =
//                RepositoryParser.getRepoPlugins("https://raw.githubusercontent.com/recloudstream/TestPlugin/master/repo.json")
//                    ?: emptyList()
//            plugins.map {
//                println("Load plugin: ${it.name} ${it.url}")
//                RepositoryParser.loadSiteTemp(applicationContext, it.url, it.name)
//            }
//        }

        // init accounts
        ioSafe {
            // we need to run this after we init all apis, otherwise currentSyncApi will fuck itself
            this@MainActivity.runOnUiThread {
                // Change library icon with logo of current api in sync
                libraryViewModel =
                    ViewModelProvider(this@MainActivity)[LibraryViewModel::class.java]
                libraryViewModel?.currentApiName?.observe(this@MainActivity) {
                    val syncAPI = libraryViewModel?.currentSyncApi
                    Log.i("SYNC_API", "${syncAPI?.name}, ${syncAPI?.idPrefix}")
                    val icon = if (syncAPI?.idPrefix == localListApi.idPrefix) {
                        R.drawable.library_icon_selector
                    } else {
                        syncAPI?.icon ?: R.drawable.library_icon_selector
                    }

                    binding?.apply {
                        navRailView.menu.findItem(R.id.navigation_library)?.setIcon(icon)
                        navView.menu.findItem(R.id.navigation_library)?.setIcon(icon)
                    }
                }
            }
        }

        SearchResultBuilder.updateCache(this)

        ioSafe {
            initAll()
            // No duplicates (which can happen by registerMainAPI)
            apis = allProviders.distinctBy { it }
        }

        //  val navView: BottomNavigationView = findViewById(R.id.nav_view)
        setUpBackup()

        CommonActivity.init(this)
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController

        navController.addOnDestinationChangedListener { _: NavController, navDestination: NavDestination, bundle: Bundle? ->
            // Intercept search and add a query
            updateNavBar(navDestination)
            
            val isTv = isLayout(TV or EMULATOR)
            if (!isTv) {
                // hideFloatingMenu if nav is not visible
                // updateNavBar already handles navViewContainer visibility
                val hideBottomNavDestinations = setOf(
                    R.id.navigation_player,
                    R.id.navigation_setup_media,
                    R.id.navigation_setup_layout,
                    R.id.navigation_setup_extensions,
                    R.id.navigation_setup_language,
                    R.id.navigation_setup_provider_languages,
                    R.id.navigation_game_player,
                    R.id.navigation_results_phone,
                    R.id.navigation_results_tv
                )
                if (hideBottomNavDestinations.contains(navDestination.id)) {
                    hideFloatingMenu()
                }
            } else {
                // TV Rail handling if needed
                val hideRailDestinations = setOf(
                    R.id.navigation_player,
                    R.id.navigation_game_player,
                    R.id.navigation_results_tv
                )
                binding?.navRailView?.isVisible = !hideRailDestinations.contains(navDestination.id)
            }

            if (navDestination.matchDestination(R.id.navigation_search) && !nextSearchQuery.isNullOrBlank()) {
                bundle?.apply {
                    this.putString(SearchFragment.SEARCH_QUERY, nextSearchQuery)
                }
            }

            if (navDestination.matchDestination(R.id.navigation_home)) {
                attachBackPressedCallback("MainActivity") {
                    showConfirmExitDialog(settingsManager)
                }
                showInstagramFollowDialog()
            } else detachBackPressedCallback("MainActivity")
        }

        //val navController = findNavController(R.id.nav_host_fragment)

        /*navOptions = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setEnterAnim(R.anim.nav_enter_anim)
            .setExitAnim(R.anim.nav_exit_anim)
            .setPopEnterAnim(R.anim.nav_pop_enter)
            .setPopExitAnim(R.anim.nav_pop_exit)
            .setPopUpTo(navController.graph.startDestination, false)
            .build()*/

        val rippleColor = ColorStateList.valueOf(getResourceColor(R.attr.colorPrimary, 0.1f))

        binding?.navView?.apply {
            itemRippleColor = rippleColor
            itemActiveIndicatorColor = rippleColor
            setupWithNavController(navController)
            updateNavIconTint(this)

            menu.findItem(R.id.navigation_more)?.setOnMenuItemClickListener {
                toggleFloatingMenu()
                true
            }

            setOnItemSelectedListener { item ->
                onNavDestinationSelected(
                    item,
                    navController
                )
            }
        }

        binding?.navRailView?.apply {
            if (isLayout(PHONE)) {
                itemRippleColor = rippleColor
                itemActiveIndicatorColor = rippleColor
            } else {
                val rippleColorText = ColorStateList.valueOf(getResourceColor(R.attr.textColor, 1.0f))
                val rippleColorTransparent =
                    ColorStateList.valueOf(getResourceColor(R.attr.textColor, 0.2f))
                itemSpacing = 12.toPx
                itemRippleColor = rippleColorTransparent
                itemActiveIndicatorColor = rippleColorText
            }

            setupWithNavController(navController)
            updateNavIconTint(this)

            menu.findItem(R.id.navigation_more)?.setOnMenuItemClickListener {
                toggleFloatingMenu()
                true
            }

            setOnItemSelectedListener { item ->
                onNavDestinationSelected(
                    item,
                    navController
                )
            }

            for (id in arrayOf(
                R.id.navigation_home,
                R.id.navigation_search,
                R.id.navigation_library,
                R.id.navigation_downloads,
                R.id.navigation_settings
            )) {
                val v = findViewById<View>(id)
                v?.nextFocusRightId = R.id.nav_host_fragment
            }

            fun noFocus(view: View) {
                view.tag = view.context.getString(R.string.tv_no_focus_tag)
                (view as? ViewGroup)?.let { vg ->
                    for (i in 0 until vg.childCount) {
                        vg.getChildAt(i)?.let { noFocus(it) }
                    }
                }
            }
            //noFocus(this)

            val navProfileRoot = findViewById<LinearLayout>(R.id.nav_footer_root)

            if (isLayout(TV or EMULATOR)) {
                val navProfilePic = findViewById<ImageView>(R.id.nav_footer_profile_pic)
                val navProfileCard = findViewById<CardView>(R.id.nav_footer_profile_card)

                navProfileCard?.setOnClickListener {
                    showAccountSelectLinear()
                }

                val homeViewModel =
                    ViewModelProvider(this@MainActivity)[HomeViewModel::class.java]

                observe(homeViewModel.currentAccount) { currentAccount ->
                    if (currentAccount != null) {
                        navProfilePic?.loadImage(
                            currentAccount.image
                        )
                        navProfileRoot.isVisible = true
                    } else {
                        navProfileRoot.isGone = true
                    }
                }
            } else {
                navProfileRoot.isGone = true
            }
        }

        // Setup Floating Menu FABs (Phone/Tablet)
        val navOptions = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.enter_anim)
            .setExitAnim(R.anim.exit_anim)
            .setPopEnterAnim(R.anim.pop_enter)
            .setPopExitAnim(R.anim.pop_exit)
            .setPopUpTo(navController.graph.findStartDestination().id, inclusive = false, saveState = true)
            .build()

        findViewById<View?>(R.id.fabLibrary)?.apply {
            TooltipCompat.setTooltipText(this, context.getString(R.string.library))
            setOnClickListener {
                if (navController.currentDestination?.id != R.id.navigation_library) {
                    hideFloatingMenu()
                    navController.navigate(R.id.navigation_library, null, navOptions)
                }
            }
        }
        findViewById<View?>(R.id.fabDownloads)?.apply {
            TooltipCompat.setTooltipText(this, context.getString(R.string.title_downloads))
            setOnClickListener {
                if (navController.currentDestination?.id != R.id.navigation_downloads) {
                    hideFloatingMenu()
                    navController.navigate(R.id.navigation_downloads, null, navOptions)
                }
            }
        }
        findViewById<View?>(R.id.fabSettings)?.apply {
            TooltipCompat.setTooltipText(this, context.getString(R.string.title_settings))
            setOnClickListener {
                if (navController.currentDestination?.id != R.id.navigation_settings) {
                    hideFloatingMenu()
                    navController.navigate(R.id.navigation_settings, null, navOptions)
                }
            }
        }

        val rail = binding?.navRailView
        if (rail != null) {
            binding?.navRailView?.labelVisibilityMode =
                NavigationRailView.LABEL_VISIBILITY_UNLABELED
            //val focus = mutableSetOf<Int>()

            var prevId: Int? = null
            var prevView: View? = null

            // The genius engineers at google did not actually 
            // write a nextFocus for the navrail
            rail.findViewById<View?>(R.id.navigation_settings)?.nextFocusDownId =
                R.id.nav_footer_profile_card
            
            val navIds = if (isLayout(TV or EMULATOR)) arrayOf(
                R.id.navigation_home,
                R.id.navigation_search,
                R.id.navigation_downloads,
                R.id.navigation_library,
                R.id.navigation_settings,
            ) else arrayOf(
                R.id.navigation_home,
                R.id.navigation_search,
                R.id.navigation_game,
                R.id.navigation_more,
            )

            for (id in navIds) {
                val view = rail.findViewById<View?>(id) ?: continue
                prevId?.let { view.nextFocusUpId = it }
                prevView?.nextFocusDownId = id

                view.isFocusable = true
                view.isClickable = true
                if (isLayout(TV or EMULATOR)) {
                    view.setOnClickListener {
                        rail.menu.findItem(id)?.let { item ->
                            onNavDestinationSelected(item, navController)
                            item.isChecked = true
                        }
                    }
                    view.setOnKeyListener { _, keyCode, event ->
                        if (event.action == KeyEvent.ACTION_DOWN &&
                            (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
                        ) {
                            rail.menu.findItem(id)?.let { item ->
                                onNavDestinationSelected(item, navController)
                                item.isChecked = true
                            }
                            return@setOnKeyListener true
                        }
                        false
                    }
                }

                prevView = view
                prevId = id

                // Uncomment for focus expand
                /*if (!isLayout(TV)) {
                    view.onFocusChangeListener = null
                } else {
                    view.onFocusChangeListener =
                        View.OnFocusChangeListener { v, hasFocus ->
                            if (hasFocus) {
                                focus += id
                                binding?.navRailView?.labelVisibilityMode =
                                    NavigationRailView.LABEL_VISIBILITY_LABELED
                                binding?.navRailView?.expand()
                            } else {
                                focus -= id
                                v.post {
                                    if (focus.isEmpty()) {
                                        binding?.navRailView?.labelVisibilityMode =
                                            NavigationRailView.LABEL_VISIBILITY_UNLABELED
                                        binding?.navRailView?.collapse()
                                    }
                                }
                            }
                        }
                }*/
            }
        }

        // Navigation button long click functionality to scroll to top
        for (view in listOf(binding?.navView, binding?.navRailView)) {
            view?.findViewById<View?>(R.id.navigation_home)?.setOnLongClickListener {
                val recycler = binding?.root?.findViewById<RecyclerView?>(R.id.home_master_recycler)
                recycler?.smoothScrollToPosition(0)
                return@setOnLongClickListener recycler != null
            }

            view?.findViewById<View?>(R.id.navigation_library)?.setOnLongClickListener {
                val viewPager = binding?.root?.findViewById<ViewPager2?>(R.id.viewpager)
                    ?: return@setOnLongClickListener false
                try {
                    val recycler = viewPager.getChildAt(0) as? RecyclerView
                        ?: return@setOnLongClickListener false
                    for (i in 0 until recycler.childCount) {
                        val child = recycler.getChildAt(i)
                        child?.findViewById<RecyclerView?>(R.id.page_recyclerview)
                            ?.smoothScrollToPosition(0)
                    }
                } catch (_: IndexOutOfBoundsException) {
                } catch (t: Throwable) {
                    logError(t)
                }
                return@setOnLongClickListener true
            }

            view?.findViewById<View?>(R.id.navigation_search)?.setOnLongClickListener {
                for (recyclerId in arrayOf(
                    R.id.search_master_recycler,
                    R.id.search_autofit_results,
                    R.id.search_history_recycler
                )) {
                    val recycler = binding?.root?.findViewById<RecyclerView?>(recyclerId)
                        ?: return@setOnLongClickListener false
                    recycler.smoothScrollToPosition(0)
                }
                return@setOnLongClickListener true
            }

            view?.findViewById<View?>(R.id.navigation_downloads)?.setOnLongClickListener {
                val recycler: RecyclerView? = binding?.root?.findViewById(R.id.download_list)
                    ?: binding?.root?.findViewById(R.id.download_child_list)
                recycler?.smoothScrollToPosition(0)
                return@setOnLongClickListener recycler != null
            }
        }

        loadCache()
        updateHasTrailers()
        /*nav_view.setOnNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_home -> {
                    navController.navigate(R.id.navigation_home, null, navOptions)
                }
                R.id.navigation_search -> {
                    navController.navigate(R.id.navigation_search, null, navOptions)
                }
                R.id.navigation_downloads -> {
                    navController.navigate(R.id.navigation_downloads, null, navOptions)
                }
                R.id.navigation_settings -> {
                    navController.navigate(R.id.navigation_settings, null, navOptions)
                }
            }
            true
        }*/


        if (!checkWrite()) {
            requestRW()
            if (checkWrite()) return
        }
        //CastButtonFactory.setUpMediaRouteButton(this, media_route_button)

        // THIS IS CURRENTLY REMOVED BECAUSE HIGHER VERS OF ANDROID NEEDS A NOTIFICATION
        //if (!VideoDownloadManager.isMyServiceRunning(this, VideoDownloadKeepAliveService::class.java)) {
        //    val mYourService = VideoDownloadKeepAliveService()
        //    val mServiceIntent = Intent(this, mYourService::class.java).putExtra(START_VALUE_KEY, RESTART_ALL_DOWNLOADS_AND_QUEUE)
        //    this.startService(mServiceIntent)
        //}
//settingsManager.getBoolean("disable_automatic_data_downloads", true) &&

        // TODO RETURN TO TRUE
        /*
        if (isUsingMobileData()) {
            Toast.makeText(this, "Downloads not resumed on mobile data", Toast.LENGTH_LONG).show()
        } else {
            val keys = getKeys(VideoDownloadManager.KEY_RESUME_PACKAGES)
            val resumePkg = keys.mapNotNull { k -> getKey<VideoDownloadManager.DownloadResumePackage>(k) }

            // To remove a bug where this is permanent
            removeKeys(VideoDownloadManager.KEY_RESUME_PACKAGES)

            for (pkg in resumePkg) { // ADD ALL CURRENT DOWNLOADS
                VideoDownloadManager.downloadFromResume(this, pkg, false)
            }

            // ADD QUEUE
            // array needed because List gets cast exception to linkedList for some unknown reason
            val resumeQueue =
                getKey<Array<VideoDownloadManager.DownloadQueueResumePackage>>(VideoDownloadManager.KEY_RESUME_QUEUE_PACKAGES)

            resumeQueue?.sortedBy { it.index }?.forEach {
                VideoDownloadManager.downloadFromResume(this, it.pkg)
            }
        }*/


        /*
        val castContext = CastContext.getSharedInstance(applicationContext)
         fun buildMediaQueueItem(video: String): MediaQueueItem {
           // val movieMetadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_PHOTO)
            //movieMetadata.putString(MediaMetadata.KEY_TITLE, "CloudStream")
            val mediaInfo = MediaInfo.Builder(video.toUri().toString())
                .setStreamType(MediaInfo.STREAM_TYPE_NONE)
                .setContentType(MimeTypes.IMAGE_JPEG)
               // .setMetadata(movieMetadata).build()
                .build()
            return MediaQueueItem.Builder(mediaInfo).build()
        }*/
        /*
        castContext.addCastStateListener { state ->
            if (state == CastState.CONNECTED) {
                println("TESTING")
                val isCasting = castContext?.sessionManager?.currentCastSession?.remoteMediaClient?.currentItem != null
                if(!isCasting) {
                    val castPlayer = CastPlayer(castContext)
                    println("LOAD ITEM")

                    castPlayer.loadItem(buildMediaQueueItem("https://cdn.discordapp.com/attachments/551382684560261121/730169809408622702/ChromecastLogo6.png"),0)
                }
            }
        }*/
        /*thread {
            createISO()
        }*/

        if (BuildConfig.DEBUG) {
            var providersAndroidManifestString = "Current androidmanifest should be:\n"
            allProviders.withLock {
                for (api in allProviders) {
                    providersAndroidManifestString += "<data android:scheme=\"https\" android:host=\"${
                        api.mainUrl.removePrefix(
                            "https://"
                        )
                    }\" android:pathPrefix=\"/\"/>\n"
                }
            }
            println(providersAndroidManifestString)
        }

        handleAppIntent(intent)

        // The automatic update dialog must never appear on top of the launch overlay.
        // While the overlay is visible the check is re-triggered from SplashOverlay's onDone.
        maybeRunAutoUpdate()

        FcastManager().init(this, false)

        APIRepository.dubStatusActive = getApiDubstatusSettings()

        try {
            // this ensures that no unnecessary space is taken
            loadCache()
            File(filesDir, "exoplayer").deleteRecursively() // old cache
            deleteFileOnExit(File(cacheDir, "exoplayer"))   // current cache
        } catch (e: Exception) {
            logError(e)
        }
        println("Loaded everything")

        ioSafe {
            migrateResumeWatching()
        }

        main {
            val channelId =
                TvChannelUtils.getChannelId(this@MainActivity, getString(R.string.app_name))
            if (channelId == null) {
                Log.d("TvChannel", "Channel not found, creating")
                TvChannelUtils.createTvChannel(this@MainActivity)
            } else {
                Log.d("TvChannel", "Channel ID: $channelId")
            }
        }

        getKey<String>(USER_SELECTED_HOMEPAGE_API)?.let { homepage ->
            DataStoreHelper.currentHomePage = homepage
            removeKey(USER_SELECTED_HOMEPAGE_API)
        }

        try {
            if (getKey<Boolean>(HAS_DONE_SETUP_KEY, false) != true) {
                navController.navigate(R.id.navigation_setup_language)
            }
        } catch (e: Exception) {
            logError(e)
        }

//        Used to check current focus for TV
//        main {
//            while (true) {
//                delay(5000)
//                println("Current focus: $currentFocus")
//                showToast(this, currentFocus.toString(), Toast.LENGTH_LONG)
//            }
//        }

        attachBackPressedCallback("MainActivityDefault") {
            if (isFloatingMenuVisible) {
                hideFloatingMenu()
                return@attachBackPressedCallback
            }
            setNavigationBarColorCompat(R.attr.primaryGrayBackground)
            updateLocale()
            runDefault()
        }
    }

    /** Biometric stuff **/
    override fun onAuthenticationSuccess() {
        // make background (nav host fragment) visible again
        binding?.navHostFragment?.isInvisible = false
    }

    override fun onAuthenticationError() {
        finish()
    }

    suspend fun checkGithubConnectivity(): Boolean {
        return try {
            app.get(
                "https://raw.githubusercontent.com/recloudstream/.github/master/connectivitycheck",
                timeout = 5
            ).text.trim() == "ok"
        } catch (t: Throwable) {
            false
        }
    }

    /**
     * Runs the automatic update check, but never while the launch overlay is on screen so the
     * update dialog cannot pop up on top of the splash. When the overlay is visible the check is
     * re-triggered from [SplashOverlay]'s onDone callback, so the dialog only appears once the
     * user is on the home screen.
     */
    private fun maybeRunAutoUpdate() {
        if (SplashOverlay.isShowing(this)) return
        ioSafe { runAutoUpdate() }
    }

    private fun showInstagramFollowDialog() {
        // Never show on top of the launch overlay; it is re-triggered when the overlay ends.
        if (splashVisible) return

        val alreadyFollowed = getKey(INSTAGRAM_ALREADY_FOLLOWED, false) ?: false
        val lastShowTime = getKey<Long>(LAST_INSTAGRAM_DIALOG_SHOW_TIME) ?: 0L
        val hasDoneSetup = getKey(HAS_DONE_SETUP_KEY, false) ?: false
        val currentTime = System.currentTimeMillis()

        // Show only if setup is done and not already followed
        if (!hasDoneSetup || alreadyFollowed) {
            showTelegramFollowDialog()
            return
        }

        // Show only if it's a new day (at least 24 hours passed) or first time (lastShowTime == 0)
        val oneDayMillis = 24 * 60 * 60 * 1000
        if (lastShowTime != 0L && currentTime - lastShowTime < oneDayMillis) {
            showTelegramFollowDialog()
            return
        }

        val dialog = Dialog(this, R.style.DialogHalfFullscreen)
        val dialogView = layoutInflater.inflate(R.layout.instagram_follow_dialog, null)
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val followButton = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.follow_button)

        val alreadyFollowedCheckbox = dialogView.findViewById<CheckBox>(R.id.already_followed_checkbox)

        fun openUrl(url: String?) {
            if (url.isNullOrBlank()) return
            try {
                val intent = Intent(Intent.ACTION_VIEW, url.trim().removeSurrounding("`").toUri())
                startActivity(intent)
            } catch (e: Exception) {
                logError(e)
            }
        }

        var instagramUrl = "https://instagram.com/am.abdulmueed.me"
        CommonActivity.getSocialLinks { json ->
            val handles = json?.optJSONArray("social_handles")
            if (handles != null) {
                for (i in 0 until handles.length()) {
                    val handle = handles.getJSONObject(i)
                    if (handle.optString("platform").lowercase() == "instagram") {
                        instagramUrl = handle.optString("url")
                        break
                    }
                }
            }
        }

        dialog.setOnDismissListener {
            showTelegramFollowDialog()
        }

        // Only show checkbox if it's NOT the first time (lastShowTime != 0)
        if (lastShowTime != 0L) {
            alreadyFollowedCheckbox.isVisible = true
        }

        alreadyFollowedCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                followButton.text = "DISMISS"
            } else {
                followButton.text = "FOLLOW NOW"
            }
        }

        followButton.setOnClickListener {
            if (alreadyFollowedCheckbox.isChecked) {
                setKey(INSTAGRAM_ALREADY_FOLLOWED, true)
                dialog.dismiss()
            } else {
                // Open Instagram URL
                openUrl(instagramUrl)
                dialog.dismiss()
            }
        }

        // Update last show time
        setKey(LAST_INSTAGRAM_DIALOG_SHOW_TIME, currentTime)

        dialog.show()
    }

    private fun showTelegramFollowDialog() {
        val alreadyJoined = getKey(TELEGRAM_ALREADY_JOINED, false) ?: false
        val lastShowTime = getKey<Long>(LAST_TELEGRAM_DIALOG_SHOW_TIME) ?: 0L
        val hasDoneSetup = getKey(HAS_DONE_SETUP_KEY, false) ?: false
        val currentTime = System.currentTimeMillis()

        // Show only if setup is done and not already joined
        if (!hasDoneSetup || alreadyJoined) {
            maybeShowStarUsDialog()
            return
        }

        // Show only if it's a new day (at least 24 hours passed) or first time (lastShowTime == 0)
        val oneDayMillis = 24 * 60 * 60 * 1000
        if (lastShowTime != 0L && currentTime - lastShowTime < oneDayMillis) {
            maybeShowStarUsDialog()
            return
        }

        val dialog = Dialog(this, R.style.DialogHalfFullscreen)
        val dialogView = layoutInflater.inflate(R.layout.telegram_follow_dialog, null)
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val joinButton = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.join_button)

        val alreadyJoinedCheckbox = dialogView.findViewById<CheckBox>(R.id.already_joined_checkbox)

        fun openUrl(url: String?) {
            if (url.isNullOrBlank()) return
            try {
                val intent = Intent(Intent.ACTION_VIEW, url.trim().removeSurrounding("`").toUri())
                startActivity(intent)
            } catch (e: Exception) {
                logError(e)
            }
        }

        var telegramUrl = "https://t.me/cloudstreamofficial"
        CommonActivity.getSocialLinks { json ->
            val handles = json?.optJSONArray("social_handles")
            if (handles != null) {
                for (i in 0 until handles.length()) {
                    val handle = handles.getJSONObject(i)
                    if (handle.optString("platform").lowercase() == "telegram") {
                        telegramUrl = handle.optString("url")
                        break
                    }
                }
            }
        }

        // Only show checkbox if it's NOT the first time (lastShowTime != 0)
        if (lastShowTime != 0L) {
            alreadyJoinedCheckbox.isVisible = true
        }

        alreadyJoinedCheckbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                joinButton.text = "DISMISS"
            } else {
                joinButton.text = "JOIN NOW"
            }
        }

        joinButton.setOnClickListener {
            if (alreadyJoinedCheckbox.isChecked) {
                setKey(TELEGRAM_ALREADY_JOINED, true)
                dialog.dismiss()
            } else {
                // Open Telegram URL
                openUrl(telegramUrl)
                dialog.dismiss()
            }
        }

        dialog.setOnDismissListener {
            maybeShowStarUsDialog()
        }

        // Update last show time
        setKey(LAST_TELEGRAM_DIALOG_SHOW_TIME, currentTime)

        dialog.show()
    }

    /**
     * Shows the "Star Us on GitHub" prompt on the first launch and then again after a cooldown
     * (at least [STAR_US_MIN_LAUNCHES] launches and [STAR_US_MIN_DAYS] days since it was last shown).
     */
    private fun maybeShowStarUsDialog() {
        // Never show on top of the launch overlay.
        if (splashVisible) return
        // Only ask once setup is done and stop asking after the user starred.
        if (getKey(STAR_US_DONE, false) == true) return
        if (getKey(HAS_DONE_SETUP_KEY, false) != true) return

        val launchCount = getKey<Int>(STAR_US_LAUNCH_COUNT) ?: 0
        val lastShownLaunch = getKey<Int>(STAR_US_LAST_SHOWN_LAUNCH) ?: 0
        val lastShownTime = getKey<Long>(STAR_US_LAST_SHOWN_TIME) ?: 0L
        val currentTime = System.currentTimeMillis()

        val isFirstTime = lastShownTime == 0L
        if (!isFirstTime) {
            val enoughLaunches = launchCount - lastShownLaunch >= STAR_US_MIN_LAUNCHES
            val enoughDays =
                (currentTime - lastShownTime) / (24 * 60 * 60 * 1000L) >= STAR_US_MIN_DAYS
            if (!(enoughLaunches && enoughDays)) return
        }

        // Record before showing so a crash cannot cause a repeated prompt loop.
        setKey(STAR_US_LAST_SHOWN_LAUNCH, launchCount)
        setKey(STAR_US_LAST_SHOWN_TIME, currentTime)

        StarUsDialog.show(this) {
            setKey(STAR_US_DONE, true)
        }
    }

    private fun showDialogAd() {
        if (isAdShownInSession) return
        val currentTime = System.currentTimeMillis()
        val hasDoneSetup = getKey(HAS_DONE_SETUP_KEY, false) ?: false

        if (!hasDoneSetup) return

        ioSafe {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .build()

                val request = Request.Builder()
                    .url("https://cdn.jsdelivr.net/gh/am-abdulmueed/ads-json@main/ads.json")
                    .get()
                    .build()

                val response = client.newCall(request).execute()

                val jsonString = response.use {
                    if (!it.isSuccessful) throw Exception("Failed to fetch ads config")
                    it.body?.string() ?: throw Exception("Empty response")
                }

                val jsonObject = JSONObject(jsonString)
                val dialogAd = jsonObject.getJSONObject("dialog_ad")

                val enabled = dialogAd.optBoolean("enabled", true)
                if (!enabled) return@ioSafe

                // All values must come from online JSON - no hardcoded fallbacks
                val badge = dialogAd.optString("badge", "")
                val title = dialogAd.optString("title", "")
                val message = dialogAd.optString("message", "")
                val buttonText = dialogAd.optString("button_text", "")
                
                val imageList = mutableListOf<String>()
                val imagesArray = dialogAd.optJSONArray("images")
                if (imagesArray != null) {
                    for (i in 0 until imagesArray.length()) {
                        imageList.add(imagesArray.getString(i))
                    }
                } else {
                    val singleImage = dialogAd.optString("image_url", "")
                    if (singleImage.isNotEmpty()) imageList.add(singleImage)
                }
                
                val showIndicator = dialogAd.optBoolean("show_indicator", true)
                val clickUrl = dialogAd.optString("click_url", "")
                val showAfterSeconds = dialogAd.optInt("show_after_seconds", 0)
                val autoCloseSeconds = dialogAd.optInt("auto_close_seconds", 0)
                val startDate = dialogAd.optString("start_date", "")
                val endDate = dialogAd.optString("end_date", "")
                
                val maxDailyViewsRaw = dialogAd.opt("max_daily_views")
                val isNoLimit = maxDailyViewsRaw?.toString()?.lowercase()?.trim() == "no limit"
                val maxDailyViews = if (isNoLimit) Int.MAX_VALUE else dialogAd.optInt("max_daily_views", 0)
                
                val intervalHours = dialogAd.optInt("interval_hours", 0)

                // Pre-load images in background
                imageList.forEach { url ->
                    val imageView = ImageView(this@MainActivity)
                    main {
                        imageView.loadImage(url)
                    }
                }

                // Validate required fields - if any essential field is empty, don't show dialog
                if (title.isEmpty() || message.isEmpty() || buttonText.isEmpty() || 
                    imageList.isEmpty() || clickUrl.isEmpty() || 
                    showAfterSeconds <= 0 || autoCloseSeconds <= 0) {
                    return@ioSafe
                }

                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val today = sdf.format(Date())
                val startDateObj = sdf.parse(startDate)
                val endDateObj = sdf.parse(endDate)
                val todayObj = sdf.parse(today)

                if (startDateObj != null && endDateObj != null && todayObj != null) {
                    if (todayObj.before(startDateObj) || todayObj.after(endDateObj)) return@ioSafe
                }

                val lastViewDate = getKey<String>(DIALOG_AD_LAST_VIEW_DATE)
                var viewsToday = getKey<Int>(DIALOG_AD_VIEWS_TODAY) ?: 0

                if (lastViewDate != today) {
                    viewsToday = 0
                    setKey(DIALOG_AD_LAST_VIEW_DATE, today)
                }

                if (viewsToday >= maxDailyViews) return@ioSafe

                val lastShowTime = getKey<Long>(LAST_DIALOG_AD_SHOW_TIME) ?: 0L
                val intervalMillis = intervalHours * 60 * 60 * 1000L

                if (lastShowTime != 0L && currentTime - lastShowTime < intervalMillis) return@ioSafe

                val handler = Handler(Looper.getMainLooper())

                handler.postDelayed({
                    if (isAdShownInSession) return@postDelayed
                    isAdShownInSession = true
                    val dialog = Dialog(this@MainActivity, R.style.DialogHalfFullscreen)
                    val dialogView = layoutInflater.inflate(R.layout.dialog_ad, null)
                    dialog.setContentView(dialogView)
                    
                    dialog.window?.apply {
                        setBackgroundDrawableResource(android.R.color.transparent)
                        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        setGravity(Gravity.CENTER)
                        
                        // Ensure dialog doesn't exceed screen height and is responsive
                        val displayMetrics = resources.displayMetrics
                        val maxHeight = (displayMetrics.heightPixels * 0.85).toInt()
                        val card = dialogView.findViewById<MaterialCardView>(R.id.dialog_card)
                        card.updateLayoutParams {
                            height = ViewGroup.LayoutParams.WRAP_CONTENT
                        }
                    }
                    dialog.setCancelable(false)

                    val adViewPager = dialogView.findViewById<ViewPager2>(R.id.ad_viewpager)
                    val adIndicator = dialogView.findViewById<TabLayout>(R.id.ad_indicator)
                    val adBadge = dialogView.findViewById<TextView>(R.id.ad_badge)
                    val adTitle = dialogView.findViewById<TextView>(R.id.ad_title)
                    val adMessage = dialogView.findViewById<TextView>(R.id.ad_message)
                    val adButton = dialogView.findViewById<MaterialButton>(R.id.ad_button)
                    val adShareButton = dialogView.findViewById<View>(R.id.ad_share_button)
                    val adDebugButton = dialogView.findViewById<MaterialButton>(R.id.ad_debug_button)
                    val skipButton = dialogView.findViewById<MaterialButton>(R.id.skip_button)
                    val debugLogPanel = dialogView.findViewById<LinearLayout>(R.id.debug_log_panel)
                    val debugLogText = dialogView.findViewById<TextView>(R.id.debug_log_text)
                    val copyAdDebugLog = dialogView.findViewById<ImageView>(R.id.copy_ad_debug_log)

                    val adLogEntries = mutableListOf<String>()
                    fun addAdLog(message: String) {
                        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                        adLogEntries.add("[$timestamp] $message")
                        debugLogText.text = adLogEntries.joinToString("\n")
                    }

                    if (BuildConfig.DEBUG) {
                        adDebugButton.visibility = View.VISIBLE
                        adDebugButton.setOnClickListener {
                            debugLogPanel.visibility = if (debugLogPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                            adDebugButton.text = if (debugLogPanel.visibility == View.VISIBLE) "Hide Debug Logs" else "Show Debug Logs"
                        }
                        
                        copyAdDebugLog.setOnClickListener {
                            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Ad Debug Logs", adLogEntries.joinToString("\n"))
                            clipboard.setPrimaryClip(clip)
                            showToast("Logs copied!", Toast.LENGTH_SHORT)
                        }

                        addAdLog("Ad Dialog Initialized")
                        addAdLog("Found ${imageList.size} images")
                    }

                    if (badge.isNotEmpty()) {
                        adBadge.text = badge
                        adBadge.isVisible = true
                        
                        when (badge.lowercase()) {
                            "sponsored" -> {
                                adBadge.setBackgroundResource(R.drawable.badge_bg_blue)
                                adBadge.setTextColor(Color.WHITE)
                            }
                            "promotion" -> {
                                adBadge.setBackgroundResource(R.drawable.badge_bg_green)
                                adBadge.setTextColor(Color.WHITE)
                            }
                            "hot offer", "hot" -> {
                                adBadge.setBackgroundResource(R.drawable.badge_bg_orange)
                                adBadge.setTextColor(Color.WHITE)
                            }
                            "exclusive" -> {
                                adBadge.setBackgroundResource(R.drawable.badge_bg_purple)
                                adBadge.setTextColor(Color.WHITE)
                            }
                            "announcement", "new feature", "update" -> {
                                adBadge.setBackgroundResource(R.drawable.badge_bg_announcement)
                                adBadge.setTextColor(Color.WHITE)
                            }
                            "premium", "vip" -> {
                                adBadge.setBackgroundResource(R.drawable.badge_bg_gold)
                                adBadge.setTextColor(Color.BLACK)
                            }
                            else -> {
                                adBadge.setBackgroundResource(R.drawable.badge_bg_red)
                                adBadge.setTextColor(Color.WHITE)
                            }
                        }
                    } else {
                        adBadge.isGone = true
                    }
                    adTitle.text = title
                    
                    // Apply markdown rendering to message with Linkify and Strikethrough support
                    val markwon = Markwon.builder(this@MainActivity)
                        .usePlugin(LinkifyPlugin.create())
                        .usePlugin(StrikethroughPlugin.create())
                        .build()
                    adMessage.text = markwon.toMarkdown(message)
                    adMessage.movementMethod = android.text.method.LinkMovementMethod.getInstance()
                    
                    adButton.text = buttonText

                    // Timer for skip button
                    skipButton.isEnabled = false
                    val countDownTimer = object : CountDownTimer(autoCloseSeconds * 1000L, 1000L) {
                        override fun onTick(millisUntilFinished: Long) {
                            val secondsRemaining = (millisUntilFinished / 1000L).toInt()
                            skipButton.text = "SKIP (${secondsRemaining}s)"
                        }

                        override fun onFinish() {
                            skipButton.text = "SKIP"
                            skipButton.isEnabled = true
                        }
                    }
                    countDownTimer.start()

                    val carouselAdapter = AdCarouselAdapter(imageList, onImageLog = { log ->
                        if (BuildConfig.DEBUG) {
                            addAdLog(log)
                        }
                    }) { currentImageUrl ->
                        try {
                            val fullScreenDialog = Dialog(this@MainActivity, R.style.DialogFullscreen)
                            val fullScreenView = layoutInflater.inflate(R.layout.dialog_fullscreen_image, null)
                            fullScreenDialog.setContentView(fullScreenView)
                            
                            // Adjust for status bar padding dynamically
                            val closeFull = fullScreenView.findViewById<ImageView>(R.id.close_fullscreen)
                            ViewCompat.setOnApplyWindowInsetsListener(fullScreenView) { v, insets ->
                                val statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                                closeFull.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                                    topMargin = statusBarHeight + 16.toPx
                                }
                                insets
                            }
                            
                            val fullImage = fullScreenView.findViewById<ImageView>(R.id.fullscreen_image)
                            val fullProgress = fullScreenView.findViewById<ProgressBar>(R.id.fullscreen_progress)
                            
                            fullProgress.visibility = View.VISIBLE
                            fullImage.loadImage(currentImageUrl, builder = {
                                listener(
                                    onStart = { fullProgress.visibility = View.VISIBLE },
                                    onSuccess = { _, _ -> fullProgress.visibility = View.GONE },
                                    onError = { _, _ -> fullProgress.visibility = View.GONE }
                                )
                            })
                            
                            // Add Smooth Zoom Functionality
                            var scaleFactor = 1.0f
                            val detector = android.view.ScaleGestureDetector(this@MainActivity, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                override fun onScale(d: android.view.ScaleGestureDetector): Boolean {
                                    scaleFactor *= d.scaleFactor
                                    scaleFactor = scaleFactor.coerceIn(1.0f, 5.0f)
                                    fullImage.scaleX = scaleFactor
                                    fullImage.scaleY = scaleFactor
                                    return true
                                }
                            })
                            
                            fullScreenView.setOnTouchListener { _, event ->
                                detector.onTouchEvent(event)
                                true
                            }
                            
                            closeFull.setOnClickListener {
                                fullScreenDialog.dismiss()
                            }
                            
                            fullScreenDialog.show()
                        } catch (e: Exception) {
                            logError(e)
                        }
                    }

                    adViewPager.adapter = carouselAdapter
                    
                    // Add clear gap between images in the carousel
                    if (imageList.size > 1) {
                        val marginPx = (20 * resources.displayMetrics.density).toInt()
                        adViewPager.setPageTransformer(androidx.viewpager2.widget.MarginPageTransformer(marginPx))
                        adViewPager.offscreenPageLimit = 1
                    }

                    if (imageList.size > 1 && showIndicator) {
                        adIndicator.isVisible = true
                        TabLayoutMediator(adIndicator, adViewPager) { _, _ -> }.attach()
                    } else {
                        adIndicator.isGone = true
                    }

                    adButton.setOnClickListener {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, clickUrl.toUri())
                            startActivity(intent)
                        } catch (e: Exception) {
                            logError(e)
                        }
                        dialog.dismiss()
                    }

                    adShareButton.setOnClickListener {
                        try {
                            val shareMessage = buildString {
                                append("🚀 *PluginStream Special Offer!*\n\n")
                                if (badge.isNotEmpty()) append("[$badge] ")
                                appendLine("*$title*")
                                appendLine()
                                appendLine(message)
                                appendLine()
                                appendLine("🔗 *Check it out here:* $clickUrl")
                                appendLine()
                                appendLine("🌐 *Download PluginStream:* https://pluginstream.pages.dev")
                                appendLine("🛡 *Official Community:* https://t.me/pluginstreamofficial")
                            }

                            // Get current image from ViewPager
                            val currentPos = adViewPager.currentItem
                            val recyclerView = adViewPager.getChildAt(0) as? RecyclerView
                            val viewHolder = recyclerView?.findViewHolderForAdapterPosition(currentPos) as? AdCarouselAdapter.ViewHolder
                            val bitmap = viewHolder?.imageView?.drawable?.toBitmap()

                            if (bitmap != null) {
                                val cachePath = File(cacheDir, "images")
                                cachePath.mkdirs()
                                val imageFile = File(cachePath, "ad_share_image.png")
                                val stream = FileOutputStream(imageFile)
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                                stream.close()

                                val contentUri = FileProvider.getUriForFile(this@MainActivity, "$packageName.provider", imageFile)

                                if (contentUri != null) {
                                     val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                         type = "image/*"
                                         putExtra(Intent.EXTRA_STREAM, contentUri)
                                         putExtra(Intent.EXTRA_SUBJECT, title)
                                         putExtra(Intent.EXTRA_TEXT, shareMessage)
                                         addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                     }
                                     startActivity(Intent.createChooser(shareIntent, "Share Ad"))
                                 }
                            } else {
                                // Fallback to text only if image is not loaded
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, title)
                                    putExtra(Intent.EXTRA_TEXT, shareMessage)
                                }
                                startActivity(Intent.createChooser(shareIntent, "Share Ad"))
                            }
                        } catch (e: Exception) {
                            logError(e)
                        }
                    }

                    skipButton.setOnClickListener {
                        dialog.dismiss()
                    }

                    setKey(LAST_DIALOG_AD_SHOW_TIME, currentTime)
                    viewsToday++
                    setKey(DIALOG_AD_VIEWS_TODAY, viewsToday)

                    dialog.show()
                }, (showAfterSeconds * 1000L))

            } catch (e: Exception) {
                logError(e)
            }
        }
    }

    private inner class AdCarouselAdapter(
        private val images: List<String>,
        private val onImageLog: ((String) -> Unit)? = null,
        private val onImageClick: (String) -> Unit
    ) : RecyclerView.Adapter<AdCarouselAdapter.ViewHolder>() {

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val imageView: com.google.android.material.imageview.ShapeableImageView = view.findViewById(R.id.ad_carousel_image)
            val progressBar: ProgressBar = view.findViewById(R.id.ad_image_progress)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = layoutInflater.inflate(R.layout.item_ad_image, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val url = images[position]
            
            holder.progressBar.visibility = View.VISIBLE
            holder.imageView.loadImage(url, builder = {
                listener(
                    onStart = { 
                        holder.progressBar.visibility = View.VISIBLE 
                        onImageLog?.invoke("Loading Image ${position + 1}: $url")
                    },
                    onSuccess = { _, _ -> 
                        holder.progressBar.visibility = View.GONE 
                        onImageLog?.invoke("Successfully Loaded Image ${position + 1}")
                    },
                    onError = { _, _ -> 
                        holder.progressBar.visibility = View.GONE 
                        onImageLog?.invoke("Failed to Load Image ${position + 1}: $url")
                    }
                )
            })
            
            holder.imageView.setOnClickListener { onImageClick(url) }
        }

        override fun getItemCount(): Int = images.size
    }

}
