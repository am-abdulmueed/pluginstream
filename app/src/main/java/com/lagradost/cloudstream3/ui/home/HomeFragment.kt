package com.lagradost.cloudstream3.ui.home

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import androidx.core.net.toUri
import androidx.core.view.isGone
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.activityViewModels
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.RecyclerView
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getActivity
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.lagradost.api.Log
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.APIHolder.apis
import com.lagradost.cloudstream3.APIHolder.getApiFromNameNull
import com.lagradost.cloudstream3.AllLanguagesName
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.databinding.FragmentHomeBinding
import com.lagradost.cloudstream3.databinding.HomeEpisodesExpandedBinding
import com.lagradost.cloudstream3.databinding.HomeSelectMainpageBinding
import com.lagradost.cloudstream3.databinding.TvtypesChipsBinding
import com.lagradost.cloudstream3.mvvm.Resource
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.mvvm.observe
import com.lagradost.cloudstream3.mvvm.observeNullable
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.ui.APIRepository.Companion.noneApi
import com.lagradost.cloudstream3.ui.APIRepository.Companion.randomApi
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.account.AccountHelper.showAccountSelectLinear
import com.lagradost.cloudstream3.ui.account.AccountViewModel
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_LOAD
import com.lagradost.cloudstream3.ui.search.SEARCH_ACTION_PLAY_FILE
import com.lagradost.cloudstream3.ui.search.SearchAdapter
import com.lagradost.cloudstream3.ui.search.SearchHelper.handleSearchClickCallback
import com.lagradost.cloudstream3.ui.setRecycledViewPool
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLandscape
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.utils.AppContextUtils.filterProviderByPreferredMedia
import com.lagradost.cloudstream3.utils.AppContextUtils.getApiProviderLangSettings
import com.lagradost.cloudstream3.utils.AppContextUtils.isNetworkAvailable
import com.lagradost.cloudstream3.utils.AppContextUtils.isRecyclerScrollable
import com.lagradost.cloudstream3.utils.AppContextUtils.loadSearchResult
import com.lagradost.cloudstream3.utils.AppContextUtils.openBrowser
import com.lagradost.cloudstream3.utils.AppContextUtils.ownHide
import com.lagradost.cloudstream3.utils.AppContextUtils.ownShow
import com.lagradost.cloudstream3.utils.AppContextUtils.setDefaultFocus
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.attachBackPressedCallback
import com.lagradost.cloudstream3.utils.BackPressedCallbackHelper.detachBackPressedCallback
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.DataStoreHelper
import com.lagradost.cloudstream3.utils.EmptyEvent
import com.lagradost.cloudstream3.utils.SubtitleHelper.getFlagFromIso
import com.lagradost.cloudstream3.utils.TvChannelUtils
import com.lagradost.cloudstream3.utils.UiText
import com.lagradost.cloudstream3.utils.txt
import com.lagradost.cloudstream3.utils.UIHelper.dismissSafe
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding
import com.lagradost.cloudstream3.utils.UIHelper.getSpanCount
import com.lagradost.cloudstream3.utils.UIHelper.navigate
import com.lagradost.cloudstream3.utils.UIHelper.popupMenuNoIconsAndNoStringRes
import com.lagradost.cloudstream3.utils.UIHelper.toPx

private const val TAG = "HomeFragment"

class HomeFragment : BaseFragment<FragmentHomeBinding>(
    BindingCreator.Bind(FragmentHomeBinding::bind)
) {
    companion object {
        // Used for configuration changed events to fix any popups that are not attached to a fragment
        val configEvent = EmptyEvent()
        var currentSpan = 1

        private val errorProfilePics = listOf(
            R.drawable.monke_benene,
            R.drawable.monke_burrito,
            R.drawable.monke_coco,
            R.drawable.monke_cookie,
            R.drawable.monke_flusdered,
            R.drawable.monke_funny,
            R.drawable.monke_like,
            R.drawable.monke_party,
            R.drawable.monke_sob,
            R.drawable.monke_drink,
        )

        val errorProfilePic = errorProfilePics.random()

        fun Context.getDisplayName(apiName: String?): String? {
            return when (apiName) {
                noneApi.name -> "Select"
                randomApi.name -> getString(R.string.home_random)
                else -> getDisplayApiName(apiName) ?: apiName
            }
        }

        private val pinKeywords = listOf("castel","castle tv (use vlc)", "castle", "caslte", "netflix", "prime", "hbo", "disney", "hotstar", "hotstart", "jiohotstar", "moviebox", "moveibox", "bilibili")
        private fun isSmartPinned(apiName: String): Boolean {
            return pinKeywords.any { keyword -> apiName.contains(keyword, ignoreCase = true) }
        }

        fun getDisplayApiName(apiName: String?): String? {
            if (apiName == null) return null
            if (apiName == noneApi.name) return "Select"
            
            // Normalize spaces and case for better matching
            val normalizedName = apiName.replace("\\s+".toRegex(), " ").trim()
            
            return normalizedName
                .replace("castle tv (use vlc)", "PluginStream", ignoreCase = true)
                .replace("castel tv (use vlc)", "PluginStream", ignoreCase = true)
                .replace("castle", "PluginStream", ignoreCase = true)
                .replace("castel", "PluginStream", ignoreCase = true)
                .replace("caslte", "PluginStream", ignoreCase = true)
                .replace("cloudstream", "PluginStream", ignoreCase = true)
                .replace("TV (use vlc)", "", ignoreCase = true)
                .replace("TV (usevlc)", "", ignoreCase = true)
                .replace("(use vlc)", "", ignoreCase = true)
                .replace("(usevlc)", "", ignoreCase = true)
                .trim()
                .replace("Bilibili (Requires CS Prerelease)", "Bilibili", ignoreCase = true)
                .replace("Bilibili TV (Requires CS Prerelease)", "Bilibili", ignoreCase = true)
                .replace("BilibiliTV (Requires CS Prerelease)", "Bilibili", ignoreCase = true)
                .replace("BilibiliTV(Requires CS Prerelease)", "Bilibili", ignoreCase = true)
                .replace("Bilibili TV", "Bilibili", ignoreCase = true)
                .replace("BilibiliTV", "Bilibili", ignoreCase = true)
        }

        fun String?.toPluginStream(): String? {
            return getDisplayApiName(this)
        }

        fun UiText?.toPluginStream(): UiText? {
            return when (this) {
                is UiText.DynamicString -> txt(getDisplayApiName(this.value))
                else -> this
            }
        }

        //fun Activity.loadHomepageList(
        //    item: HomePageList,
        //    deleteCallback: (() -> Unit)? = null,
        //) {
        //    loadHomepageList(
        //        expand = HomeViewModel.ExpandableHomepageList(item, 1, false),
        //        deleteCallback = deleteCallback,
        //        expandCallback = null
        //    )
        //}

        // returns a BottomSheetDialog that will be hidden with OwnHidden upon hide, and must be saved to be able call ownShow in onCreateView

        fun Activity.loadHomepageList(
            expand: HomeViewModel.ExpandableHomepageList,
            deleteCallback: (() -> Unit)? = null,
            expandCallback: (suspend (String) -> HomeViewModel.ExpandableHomepageList?)? = null,
            dismissCallback: (() -> Unit),
        ): BottomSheetDialog {
            val context = this
            val bottomSheetDialogBuilder = BottomSheetDialog(context)
            val binding: HomeEpisodesExpandedBinding = HomeEpisodesExpandedBinding.inflate(
                bottomSheetDialogBuilder.layoutInflater,
                null,
                false
            )
            bottomSheetDialogBuilder.setContentView(binding.root)
            //val title = bottomSheetDialogBuilder.findViewById<TextView>(R.id.home_expanded_text)!!

            //title.findViewTreeLifecycleOwner().lifecycle.addObserver()

            val item = expand.list
            binding.homeExpandedText.text = item.name
            // val recycle =
            //    bottomSheetDialogBuilder.findViewById<AutofitRecyclerView>(R.id.home_expanded_recycler)!!
            //val titleHolder =
            //    bottomSheetDialogBuilder.findViewById<FrameLayout>(R.id.home_expanded_drag_down)!!

            // main {
            //(bottomSheetDialogBuilder.ownerActivity as androidx.fragment.app.FragmentActivity?)?.supportFragmentManager?.fragments?.lastOrNull()?.viewLifecycleOwner?.apply {
            //    println("GOT LIFE: lifecycle $this")
            //    this.lifecycle.addObserver(object : DefaultLifecycleObserver {
            //        override fun onResume(owner: LifecycleOwner) {
            //            super.onResume(owner)
            //            println("onResume!!!!")
            //            bottomSheetDialogBuilder?.ownShow()
            //        }

            //        override fun onStop(owner: LifecycleOwner) {
            //            super.onStop(owner)
            //            bottomSheetDialogBuilder?.ownHide()
            //        }
            //    })
            //}
            // }
            //val delete = bottomSheetDialogBuilder.home_expanded_delete
            binding.homeExpandedDelete.isGone = deleteCallback == null
            if (deleteCallback != null) {
                binding.homeExpandedDelete.setOnClickListener {
                    try {
                        val builder: AlertDialog.Builder = AlertDialog.Builder(context)
                        val dialogClickListener =
                            DialogInterface.OnClickListener { _, which ->
                                when (which) {
                                    DialogInterface.BUTTON_POSITIVE -> {
                                        deleteCallback.invoke()
                                        bottomSheetDialogBuilder.dismissSafe(this)
                                    }

                                    DialogInterface.BUTTON_NEGATIVE -> {}
                                }
                            }

                        builder.setTitle(R.string.clear_history)
                            .setMessage(
                                context.getString(R.string.delete_message).format(
                                    item.name
                                )
                            )
                            .setPositiveButton(R.string.delete, dialogClickListener)
                            .setNegativeButton(R.string.cancel, dialogClickListener)
                            .show().setDefaultFocus()
                    } catch (e: Exception) {
                        logError(e)
                        // ye you somehow fucked up formatting did you?
                    }
                }
            }
            binding.homeExpandedDragDown.setOnClickListener {
                bottomSheetDialogBuilder.dismissSafe(this)
            }


            // Span settings
            binding.homeExpandedRecycler.spanCount = context.getSpanCount(item.isHorizontalImages)
            binding.homeExpandedRecycler.setRecycledViewPool(SearchAdapter.sharedPool)
            binding.homeExpandedRecycler.adapter =
                SearchAdapter(binding.homeExpandedRecycler,item.isHorizontalImages) { callback ->
                    handleSearchClickCallback(callback)
                    if (callback.action == SEARCH_ACTION_LOAD || callback.action == SEARCH_ACTION_PLAY_FILE) {
                        bottomSheetDialogBuilder.ownHide() // we hide here because we want to resume it later
                        //bottomSheetDialogBuilder.dismissSafe(this)
                    }
                }.apply {
                    submitList(item.list)
                    hasNext = expand.hasNext
                }

            binding.homeExpandedRecycler.addOnScrollListener(object :
                RecyclerView.OnScrollListener() {
                var expandCount = 0
                val name = expand.list.name

                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    super.onScrollStateChanged(recyclerView, newState)

                    val adapter = recyclerView.adapter
                    if (adapter !is SearchAdapter) return

                    val count = adapter.itemCount
                    val currentHasNext = adapter.hasNext
                    //!recyclerView.canScrollVertically(1)
                    if (!recyclerView.isRecyclerScrollable() && currentHasNext && expandCount != count) {
                        expandCount = count
                        ioSafe {
                            expandCallback?.invoke(name)?.let { newExpand ->
                                (recyclerView.adapter as? SearchAdapter?)?.apply {
                                    hasNext = newExpand.hasNext
                                    submitList(newExpand.list.list)
                                }
                            }
                        }
                    }
                }
            })

            val spanListener = Runnable {
                binding.homeExpandedRecycler.spanCount = context.getSpanCount(item.isHorizontalImages)
                // We want to rebind everything to update the UI, however we also want to avoid
                // any animations ect, this is the easiest way to do this, and the most correct
                @SuppressLint("NotifyDataSetChanged")
                binding.homeExpandedRecycler.adapter?.notifyDataSetChanged()
            }

            configEvent += spanListener

            bottomSheetDialogBuilder.setOnDismissListener {
                dismissCallback.invoke()
                configEvent -= spanListener
            }

            //(recycle.adapter as SearchAdapter).notifyDataSetChanged()

            bottomSheetDialogBuilder.show()
            return bottomSheetDialogBuilder
        }

        private fun getPairList(
            anime: Chip?,
            cartoons: Chip?,
            tvs: Chip?,
            docs: Chip?,
            movies: Chip?,
            asian: Chip?,
            livestream: Chip?,
            torrent: Chip?,
            nsfw: Chip?,
            others: Chip?,
        ): List<Pair<Chip?, List<TvType>>> {
            // This list should be same order as home screen to aid navigation
            return listOf(
                Pair(movies, listOf(TvType.Movie)),
                Pair(tvs, listOf(TvType.TvSeries)),
                Pair(anime, listOf(TvType.Anime, TvType.OVA, TvType.AnimeMovie)),
                Pair(asian, listOf(TvType.AsianDrama)),
                Pair(cartoons, listOf(TvType.Cartoon)),
                Pair(docs, listOf(TvType.Documentary)),
                Pair(livestream, listOf(TvType.Live)),
                Pair(torrent, listOf(TvType.Torrent)),
                Pair(nsfw, listOf(TvType.NSFW)),
                Pair(others, listOf(TvType.Others)),
            )
        }

        private fun getPairList(header: TvtypesChipsBinding) = getPairList(
            header.homeSelectAnime,
            header.homeSelectCartoons,
            header.homeSelectTvSeries,
            header.homeSelectDocumentaries,
            header.homeSelectMovies,
            header.homeSelectAsian,
            header.homeSelectLivestreams,
            header.homeSelectTorrents,
            header.homeSelectNsfw,
            header.homeSelectOthers
        )

        fun validateChips(header: TvtypesChipsBinding?, validTypes: List<TvType>) {
            if (header == null) return
            val pairList = getPairList(header)
            for ((button, types) in pairList) {
                val isValid = validTypes.any { types.contains(it) }
                button?.isVisible = isValid
            }
        }

        fun updateChips(header: TvtypesChipsBinding?, selectedTypes: List<TvType>) {
            if (header == null) return
            val pairList = getPairList(header)
            for ((button, types) in pairList) {
                button?.isChecked =
                    button.isVisible && selectedTypes.any { types.contains(it) }
            }
        }

        fun bindChips(
            header: TvtypesChipsBinding?,
            selectedTypes: List<TvType>,
            validTypes: List<TvType>,
            callback: (List<TvType>) -> Unit
        ) {
            bindChips(header, selectedTypes, validTypes, callback, null, null)
        }

        fun bindChips(
            header: TvtypesChipsBinding?,
            selectedTypes: List<TvType>,
            validTypes: List<TvType>,
            callback: (List<TvType>) -> Unit,
            nextFocusDown: Int?,
            nextFocusUp: Int?
        ) {
            if (header == null) return
            val pairList = getPairList(header)
            for ((button, types) in pairList) {
                val isValid = validTypes.any { types.contains(it) }
                button?.isVisible = isValid
                button?.isChecked = isValid && selectedTypes.any { types.contains(it) }
                button?.isFocusable = true
                if (isLayout(TV)) {
                    button?.isFocusableInTouchMode = true
                }

                if (nextFocusDown != null)
                    button?.nextFocusDownId = nextFocusDown

                if (nextFocusUp != null)
                    button?.nextFocusUpId = nextFocusUp

                button?.setOnCheckedChangeListener { _, _ ->
                    val list = ArrayList<TvType>()
                    for ((sbutton, vvalidTypes) in pairList) {
                        if (sbutton?.isChecked == true)
                            list.addAll(vvalidTypes)
                    }
                    callback(list)
                }
            }
        }

        private var selectHomepageDialog: BottomSheetDialog? = null

        fun Context.selectHomepage(selectedApiName: String?, callback: (String) -> Unit) {
            if (selectHomepageDialog?.isShowing == true) return

            val validAPIs = filterProviderByPreferredMedia().toMutableList()

            validAPIs.add(0, randomApi)
            validAPIs.add(0, noneApi)
            //val builder: AlertDialog.Builder = AlertDialog.Builder(this)
            //builder.setView(R.layout.home_select_mainpage)
            val builder =
                BottomSheetDialog(this)
            selectHomepageDialog = builder

            builder.setOnDismissListener {
                if (selectHomepageDialog == builder) {
                    selectHomepageDialog = null
                }
            }

            val binding: HomeSelectMainpageBinding = HomeSelectMainpageBinding.inflate(
                builder.layoutInflater,
                null,
                false
            )

            builder.setContentView(binding.root)

            builder.behavior.state = BottomSheetBehavior.STATE_EXPANDED

            builder.show()
            builder.let { dialog ->
                val isMultiLang = getApiProviderLangSettings().let { set ->
                    set.size > 1 || set.contains(AllLanguagesName)
                }
                //dialog.window?.setGravity(Gravity.BOTTOM)

                var currentApiName = selectedApiName

                var currentValidApis: MutableList<MainAPI> = mutableListOf()
                val preSelectedTypes = DataStoreHelper.homePreference.toMutableList()

                binding.cancelBtt.setOnClickListener {
                    dialog.dismissSafe()
                }

                binding.applyBtt.setOnClickListener {
                    if (currentApiName != selectedApiName) {
                        currentApiName?.let(callback)
                    }
                    dialog.dismissSafe()
                }

                var pinnedphashset = DataStoreHelper.pinnedProviders.toHashSet()
                var isPinningMode = false
                val tempPinnedProviders = pinnedphashset.toMutableSet()

                val recyclerView = dialog.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.listview1)
                val selfPinBtt = dialog.findViewById<View>(R.id.self_pin_btt)
                selfPinBtt?.visibility = View.GONE
                val donePinBtt = dialog.findViewById<View>(R.id.done_pin_btt)
                val searchBar = dialog.findViewById<EditText>(R.id.search_bar_edit_text)
                
                val providerNames = mutableListOf<String>()
                var currentSearchQuery = ""
                var localUpdateList: (() -> Unit)? = null
                val providerAdapter = object : androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
                    inner class ViewHolder(view: View) : androidx.recyclerview.widget.RecyclerView.ViewHolder(view) {
                        val titleText: TextView = view.findViewById(R.id.text1)
                        val pinIcon: ImageView = view.findViewById(R.id.pinicon)
                        val prefixIcon: ImageView = view.findViewById(R.id.prefix_icon)
                        val settingsIcon: ImageView = view.findViewById(R.id.action_settings)
                        val pinCheckbox: com.google.android.material.checkbox.MaterialCheckBox = view.findViewById(R.id.pin_checkbox)
                    }

                    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): androidx.recyclerview.widget.RecyclerView.ViewHolder {
                        val view = LayoutInflater.from(parent.context)
                            .inflate(R.layout.sort_bottom_single_provider_choice, parent, false)
                        return ViewHolder(view)
                    }

                    override fun onBindViewHolder(holder: androidx.recyclerview.widget.RecyclerView.ViewHolder, position: Int) {
                        val api = currentValidApis[position]
                        val name = providerNames[position]
                        val vh = holder as ViewHolder
                        vh.titleText.text = name

                        // Set prefix icons for Select and Random
                        if (!isPinningMode) {
                            when (position) {
                                0 -> { // Select
                                    vh.prefixIcon.setImageResource(R.drawable.ic_baseline_check_24)
                                    vh.prefixIcon.visibility = View.VISIBLE
                                }
                                1 -> { // Random
                                    vh.prefixIcon.setImageResource(R.drawable.ic_baseline_autorenew_24)
                                    vh.prefixIcon.visibility = View.VISIBLE
                                }
                                else -> {
                                    vh.prefixIcon.visibility = View.GONE
                                }
                            }
                        } else {
                            vh.prefixIcon.visibility = View.GONE
                        }
                        
                        if (isPinningMode) {
                            vh.pinIcon.visibility = View.GONE
                            vh.settingsIcon.visibility = View.GONE
                            vh.pinCheckbox.visibility = View.VISIBLE
                            vh.pinCheckbox.isChecked = tempPinnedProviders.contains(api.name)
                            
                            vh.pinCheckbox.setOnCheckedChangeListener { _, isChecked ->
                                if (isChecked) tempPinnedProviders.add(api.name)
                                else tempPinnedProviders.remove(api.name)
                            }
                            
                            vh.itemView.setOnClickListener {
                                vh.pinCheckbox.toggle()
                            }
                        } else {
                            vh.pinCheckbox.visibility = View.GONE
                            val isPinned = pinnedphashset.contains(api.name) || isSmartPinned(api.name)
                            vh.pinIcon.visibility = if (isPinned) View.VISIBLE else View.GONE
                            vh.pinCheckbox.setOnCheckedChangeListener(null)

                            val pluginInstance = api.sourcePlugin?.let { PluginManager.plugins[it] } as? Plugin
                            val isDownloadedPluginWithSettings = pluginInstance?.openSettings != null && !isLayout(TV)

                            vh.settingsIcon.visibility = if (isDownloadedPluginWithSettings) View.VISIBLE else View.GONE
                            if (isDownloadedPluginWithSettings) {
                                vh.settingsIcon.setOnClickListener {
                                    try {
                                        val ctx = it.context
                                        val activityContext = ctx.getActivity() ?: ctx
                                        val activityDecor = (activityContext as? android.app.Activity)?.window?.decorView

                                        fun getAllWindowRoots(): List<View> {
                                            return try {
                                                val wmgClass = Class.forName("android.view.WindowManagerGlobal")
                                                val getInstance = wmgClass.getMethod("getInstance")
                                                val wmg = getInstance.invoke(null)
                                                val mViewsField = wmgClass.getDeclaredField("mViews")
                                                mViewsField.isAccessible = true
                                                @Suppress("UNCHECKED_CAST")
                                                (mViewsField.get(wmg) as? java.util.ArrayList<View>)?.toList().orEmpty()
                                            } catch (_: Throwable) {
                                                emptyList()
                                            }
                                        }

                                        val rootsBefore = getAllWindowRoots().toHashSet()

                                        fun tryInjectHandleBar() {
                                            try {
                                                val allRoots = getAllWindowRoots()
                                                val decorViews = allRoots.filterIsInstance<ViewGroup>()
                                                val candidate = decorViews.firstOrNull { root ->
                                                    root !== activityDecor &&
                                                        !rootsBefore.contains(root) &&
                                                        root.findViewById<View>(android.R.id.content) != null
                                                } ?: decorViews.firstOrNull { root ->
                                                    root !== activityDecor &&
                                                        root.findViewById<View>(android.R.id.content) != null
                                                }
                                                if (candidate == null) return
                                                val contentFrame = candidate.findViewById<FrameLayout>(android.R.id.content) ?: return
                                                if (contentFrame.findViewWithTag<View>("legal_handle_injected") != null) return
                                                if (contentFrame.childCount == 0) return

                                                val handleWidth = 40.toPx
                                                val handleHeight = 4.toPx
                                                val handleMarginTop = 12.toPx
                                                val cornerRadiusPx = 2.toPx.toFloat()
                                                val dividerColor = try {
                                                    val typedValue = android.util.TypedValue()
                                                    ctx.theme.resolveAttribute(R.attr.dividerColor, typedValue, true)
                                                    typedValue.data
                                                } catch (_: Throwable) { 0x33FFFFFF.toInt() }

                                                val handleBar = View(ctx).apply {
                                                    tag = "legal_handle_injected"
                                                    layoutParams = LinearLayout.LayoutParams(handleWidth, handleHeight).apply {
                                                        gravity = android.view.Gravity.CENTER_HORIZONTAL
                                                        topMargin = handleMarginTop
                                                    }
                                                    background = android.graphics.drawable.GradientDrawable().apply {
                                                        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                                                        setColor(dividerColor)
                                                        this.cornerRadius = cornerRadiusPx
                                                    }
                                                }

                                                val originalContent = contentFrame.getChildAt(0)
                                                val originalLP = originalContent.layoutParams
                                                contentFrame.removeView(originalContent)

                                                val wrapper = LinearLayout(ctx).apply {
                                                    orientation = LinearLayout.VERTICAL
                                                    layoutParams = FrameLayout.LayoutParams(
                                                        originalLP?.width ?: FrameLayout.LayoutParams.MATCH_PARENT,
                                                        originalLP?.height ?: FrameLayout.LayoutParams.MATCH_PARENT
                                                    )
                                                    setPadding(0, 0, 0, 24.toPx)
                                                    addView(handleBar)
                                                    addView(originalContent, LinearLayout.LayoutParams(
                                                        LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                                                    ))
                                                }
                                                contentFrame.addView(wrapper, 0)
                                            } catch (_: Throwable) { }
                                        }

                                        pluginInstance.openSettings?.invoke(activityContext)

                                        val handler = android.os.Handler(android.os.Looper.getMainLooper())
                                        handler.postDelayed({ tryInjectHandleBar() }, 120)
                                        handler.postDelayed({ tryInjectHandleBar() }, 350)
                                        handler.postDelayed({ tryInjectHandleBar() }, 700)
                                    } catch (e: Throwable) {
                                        logError(e)
                                    }
                                }
                            } else {
                                vh.settingsIcon.setOnClickListener(null)
                            }

                            vh.itemView.setOnClickListener {
                                if (currentValidApis.isNotEmpty()) {
                                    currentApiName = currentValidApis[position].name
                                    currentApiName.let(callback)
                                    dialog.dismissSafe()
                                }
                            }
                        }

                        vh.itemView.setOnLongClickListener {
                            if (!isPinningMode && currentValidApis.isNotEmpty() && position > 1) {
                                val pinnedp = DataStoreHelper.pinnedProviders.toMutableList()
                                val thisapi = currentValidApis[position].name
                                if (pinnedp.contains(thisapi)) {
                                    pinnedp.remove(thisapi)
                                } else {
                                    pinnedp.add(thisapi)
                                }
                                DataStoreHelper.pinnedProviders = pinnedp.toTypedArray()
                                // Calling updateList via a side effect since it's defined below
                                localUpdateList?.invoke()
                            }
                            true
                        }
                    }

                    override fun getItemCount(): Int = providerNames.size
                }

                recyclerView?.adapter = providerAdapter

                fun updateList() {
                    DataStoreHelper.homePreference = preSelectedTypes
                    val pinnedp = DataStoreHelper.pinnedProviders.toList()
                    pinnedphashset = pinnedp.toHashSet()
                    if (!isPinningMode) {
                        tempPinnedProviders.clear()
                        tempPinnedProviders.addAll(pinnedphashset)
                    }
                    
                    val sortedApis = validAPIs
                        .filter {
                            val isPinned = pinnedphashset.contains(it.name)

                            // Hide pinned NSFW when NSFW not selected. NSFW is distracting when not chosen.
                            if (isPinned && !preSelectedTypes.contains(TvType.NSFW)) {
                                if (it.supportedTypes.all { type -> type == TvType.NSFW }) return@filter false
                            }

                            it.hasMainPage && (isPinned || it.supportedTypes.any(
                                preSelectedTypes::contains
                            ))
                        }
                        .sortedBy { it.name.lowercase() }

                    val sortedApiMap = LinkedHashMap<String, MainAPI>().apply {
                        sortedApis.forEach { put(it.name, it) }
                    }

                    val pinnedApis = pinnedp.asReversed().mapNotNull { name ->
                        sortedApiMap[name]
                    }

                    val remainingApis = sortedApis.filterNot { pinnedphashset.contains(it.name) }

                    val pluginStreamApis = remainingApis.filter { it.name.contains("castle", ignoreCase = true) || it.name.contains("caslte", ignoreCase = true) || it.name.contains("castel", ignoreCase = true) }
                    val bilibiliApis = remainingApis.filter { it.name.contains("bilibili", ignoreCase = true) }
                    val maxApis = remainingApis.filter { it.name.contains("moviebox", ignoreCase = true) || it.name.contains("moveibox", ignoreCase = true) }
                    val otherSmartPinnedApis = remainingApis.filter { isSmartPinned(it.name) && !pluginStreamApis.contains(it) && !maxApis.contains(it) && !bilibiliApis.contains(it) }
                        .sortedBy { api -> pinKeywords.indexOfFirst { api.name.contains(it, ignoreCase = true) } }
                    val actualRemainingApis = remainingApis.filterNot { isSmartPinned(it.name) || pluginStreamApis.contains(it) || maxApis.contains(it) || bilibiliApis.contains(it) }

                    val filteredPluginStreamApis = pluginStreamApis.filter { it.name.contains(currentSearchQuery, ignoreCase = true) }
                    val filteredOtherSmartPinnedApis = otherSmartPinnedApis.filter { it.name.contains(currentSearchQuery, ignoreCase = true) }
                    val filteredMaxApis = maxApis.filter { it.name.contains(currentSearchQuery, ignoreCase = true) }
                    val filteredBilibiliApis = bilibiliApis.filter { it.name.contains(currentSearchQuery, ignoreCase = true) }
                    val filteredPinnedApis = pinnedApis.filter { it.name.contains(currentSearchQuery, ignoreCase = true) }
                    val filteredActualRemainingApis = actualRemainingApis.filter { it.name.contains(currentSearchQuery, ignoreCase = true) }

                    currentValidApis = mutableListOf<MainAPI>().apply {
                        addAll(validAPIs.take(2))
                        addAll(filteredPluginStreamApis)
                        addAll(filteredOtherSmartPinnedApis)
                        addAll(filteredMaxApis)
                        addAll(filteredBilibiliApis)
                        addAll(filteredPinnedApis)
                        addAll(filteredActualRemainingApis)
                    }

                    providerNames.clear()
                    providerNames.addAll(
                        currentValidApis.map {
                            val displayName = this@selectHomepage.getDisplayName(it.name) ?: it.name
                            if (isMultiLang) "${getFlagFromIso(it.lang)?.plus(" ") ?: ""}$displayName" else displayName
                        }
                    )
                    providerAdapter.notifyDataSetChanged()
                }

                localUpdateList = ::updateList

                searchBar?.addTextChangedListener { text ->
                    currentSearchQuery = text?.toString() ?: ""
                    updateList()
                }

                /* selfPinBtt?.setOnClickListener {
                    isPinningMode = true
                    selfPinBtt.visibility = View.GONE
                    donePinBtt?.visibility = View.VISIBLE
                    providerAdapter.notifyDataSetChanged()
                } */

                donePinBtt?.setOnClickListener {
                    isPinningMode = false
                    donePinBtt.visibility = View.GONE
                    // selfPinBtt?.visibility = View.VISIBLE
                    DataStoreHelper.pinnedProviders = tempPinnedProviders.toTypedArray()
                    updateList()
                }

                bindChips(
                    binding.tvtypesChipsScroll.tvtypesChips,
                    preSelectedTypes,
                    validAPIs.flatMap { it.supportedTypes }.distinct()
                ) { list ->
                    preSelectedTypes.clear()
                    preSelectedTypes.addAll(list)
                    updateList()
                }
                updateList()
            }
        }
    }

    private val homeViewModel: HomeViewModel by activityViewModels()
    private val accountViewModel: AccountViewModel by activityViewModels()

    fun addMovies(cards: List<SearchResponse>) {
        val ctx = context ?: run {
            Log.e(TAG, "Context is null, aborting addMovies")
            return
        }

        try {
            val existingId = TvChannelUtils.getChannelId(ctx, getString(R.string.app_name))
            if (existingId != null) {
                Log.d(TAG, "Channel ID: $existingId")

                val programCards = cards

                TvChannelUtils.addPrograms(
                    context = ctx,
                    channelId = existingId,
                    items = programCards
                )
            } else {
                Log.d(TAG, "Channel does not exist")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error adding movies: $e")
        }
    }

    private fun deleteAll() {
        val ctx = context ?: run {
            Log.e(TAG, "Context is null, aborting deleteAll")
            return
        }

        try {
            val existingId = TvChannelUtils.getChannelId(ctx, getString(R.string.app_name))
            if (existingId != null) {
                Log.d(TAG, "Channel ID: $existingId")
                TvChannelUtils.deleteStoredPrograms(ctx)
            } else {
                Log.d(TAG, "Channel does not exist")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting programs: ${e.message}")
        }
    }

    override fun pickLayout(): Int? =
        if (isLayout(PHONE)) R.layout.fragment_home else R.layout.fragment_home_tv

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        bottomSheetDialog?.ownShow()
        return super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun onDestroyView() {
        (activity as? ComponentActivity)?.detachBackPressedCallback("HomeFragment_BackPress")
        bottomSheetDialog?.ownHide()
        selectHomepageDialog?.dismissSafe(activity)
        selectHomepageDialog = null
        super.onDestroyView()
    }

    private val apiChangeClickListener = View.OnClickListener { view ->
        view.context.selectHomepage(currentApiName) { api ->
            homeViewModel.loadAndCancel(api, forceReload = true, fromUI = true)
        }
        /*val validAPIs = view.context?.filterProviderByPreferredMedia()?.toMutableList() ?: mutableListOf()

        validAPIs.add(0, randomApi)
        validAPIs.add(0, noneApi)
        view.popupMenuNoIconsAndNoStringRes(validAPIs.mapIndexed { index, api -> Pair(index, api.name) }) {
            homeViewModel.loadAndCancel(validAPIs[itemId].name)
        }*/
    }

    private var currentApiName: String? = null
    private var toggleRandomButton = false

    private var bottomSheetDialog: BottomSheetDialog? = null
    private var homeMasterAdapter: HomeParentItemAdapterPreview? = null

    var lastSavedHomepage: String? = null

    fun saveHomepageToTV(page: Map<String, HomeViewModel.ExpandableHomepageList>) {
        // No need to update for phone
        if (isLayout(PHONE)) {
            return
        }
        val (name, data) = page.entries.firstOrNull() ?: return
        // Modifying homepage is an expensive operation, and therefore we avoid it at all cost
        if (name == lastSavedHomepage) {
            return
        }
        Log.i(TAG, "Adding programs $name to TV")
        lastSavedHomepage = name
        ioSafe {
            // empty the channel
            deleteAll()
            // insert the program from first array
            addMovies(data.list.list)
        }
    }

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(
            view,
            padTop = false,
            padBottom = isLandscape(),
            padLeft = isLayout(TV or EMULATOR)
        )

        // Fix grid
        configEvent.invoke()
    }

    @SuppressLint("SetTextI18n")
    override fun onBindingCreated(binding: FragmentHomeBinding) {
        context?.let { HomeChildItemAdapter.updatePosterSize(it) }
        (activity as? ComponentActivity)?.attachBackPressedCallback("HomeFragment_BackPress") {
            handleTvBackPress(this)
        }
        binding.apply {
            //homeChangeApiLoading.setOnClickListener(apiChangeClickListener)
            //homeChangeApiLoading.setOnClickListener(apiChangeClickListener)
            homeApiFab.setOnClickListener(apiChangeClickListener)
            homeApiFab.setOnLongClickListener {
                if (currentApiName == noneApi.name) return@setOnLongClickListener false
                homeViewModel.loadAndCancel(currentApiName, forceReload = true, fromUI = true)
                showToast(R.string.action_reload, Toast.LENGTH_SHORT)
                true
            }
            homeChangeApi.setOnClickListener(apiChangeClickListener)
            homeSwitchAccount.setOnClickListener {
                activity?.showAccountSelectLinear()
            }

            homeMasterAdapter = HomeParentItemAdapterPreview(
                homeViewModel, accountViewModel
            )
            homeMasterRecycler.setRecycledViewPool(ParentItemAdapter.sharedPool)
            homeMasterRecycler.adapter = homeMasterAdapter

            homeApiFab.isVisible = isLayout(PHONE)

            homePreviewReloadProvider.setOnClickListener {
                homeViewModel.loadAndCancel(
                    homeViewModel.apiName.value ?: noneApi.name,
                    forceReload = true,
                    fromUI = true
                )
                showToast(R.string.action_reload, Toast.LENGTH_SHORT)
            }

            homePreviewSearchButton.setOnClickListener { _ ->
                // Open blank screen.
                homeViewModel.queryTextSubmit("")
            }

            homePreviewSettingsButton.setOnClickListener { view ->
                val apiName = homeViewModel.apiName.value
                val plugin = APIHolder.getApiFromNameNull(apiName)
                    ?.sourcePlugin?.let { PluginManager.plugins[it] } as? com.lagradost.cloudstream3.plugins.Plugin
                val openSettings = plugin?.openSettings
                if (openSettings != null) {
                    try {
                        val activityContext = view.context.getActivity() ?: view.context
                        openSettings.invoke(activityContext)
                    } catch (e: Throwable) {
                        logError(e)
                    }
                }
            }

            // Load value for toggling Tv layout real time clock. Hide by default at startup
            // set visibility first, to apply a scroll effect later
            context?.let {
                if (isLayout(TV)) {
                    val settingsManager = PreferenceManager.getDefaultSharedPreferences(it)
                    val toggleClock =
                        settingsManager.getBoolean(
                            getString(R.string.tv_layout_clock_key),
                            false
                        )
                    binding.homeClock.isVisible = toggleClock
                } else {
                    binding.homeClock.isVisible = false
                }
            }

            homeMasterRecycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    if (isLayout(PHONE)) {
                        // Fab is only relevant to Phone
                        if (dy > 0) { //check for scroll down
                            homeApiFab.shrink() // hide
                            homeRandom.shrink()
                        } else if (dy < -5) {
                            if (isLayout(PHONE)) {
                                homeApiFab.extend() // show
                                homeRandom.extend()
                            }
                        }
                    } else {
                        // Header scrolling is only relevant to TV/Emulator

                        val view = recyclerView.findViewHolderForAdapterPosition(0)?.itemView
                        val scrollParent = binding.homeApiHolder

                        if (view == null) {
                            // The first view is not visible, so we can assume we have scrolled past it
                            scrollParent.isVisible = false
                        } else {
                            // A bit weird, but this is a major limitation we are working around here
                            // 1. We cant have a real parent to the recyclerview as android cant layout that without lagging
                            // 2. We cant put the view in the recyclerview, as it should always be shown
                            // 3. We cant mirror the view in the recyclerview as then it causes focus issues when swaping out the mirror view
                            //
                            // This means that if we want to have a parent view to the recyclerview we are out of luck
                            // Instead this uses getLocationInWindow to calculate how much the view should be scrolled
                            // as recyclerView has no scrollY (always 0)
                            //
                            // Then it manually "scrolls" it to the correct position
                            //
                            // Hopefully getLocationInWindow acts correctly on all devices
                            val rect = IntArray(2)
                            view.getLocationInWindow(rect)
                            scrollParent.isVisible = true
                            scrollParent.translationY = rect[1].toFloat() - 60.toPx

                            // Move the TV layout real time clock out of the way too
                            // We check if we have the correct layout and if the clock is enabled
                            if(isLayout(TV) && binding.homeClock.isVisible) {
                                val scrollParent = binding.homeClock

                                val rect = IntArray(2)
                                view.getLocationInWindow(rect)
                                scrollParent.isVisible = true
                                scrollParent.translationY = rect[1].toFloat() - 60.toPx
                            }
                        }
                    }
                    super.onScrolled(recyclerView, dx, dy)
                }
            })

        }

        //Load value for toggling Random button. Hide at startup
        context?.let {
            val settingsManager = PreferenceManager.getDefaultSharedPreferences(it)
            toggleRandomButton =
                settingsManager.getBoolean(
                    getString(R.string.random_button_key),
                    false
                )
            binding.homeRandom.visibility = View.GONE
            binding.homeRandomButtonTv.visibility = View.GONE
        }

        observe(homeViewModel.apiName) { apiName ->
            currentApiName = apiName
            val displayApiName = context?.getDisplayName(apiName) ?: apiName
            binding.apply {
                homeApiFab.text = displayApiName
                homeChangeApi.text = displayApiName
                homePreviewReloadProvider.isGone = (apiName == noneApi.name)
                homePreviewSearchButton.isGone = (apiName == noneApi.name)
            }
        }

        observe(homeViewModel.page) { data ->
            binding.apply {
                if (isLayout(TV or EMULATOR)) {
                    val plugin = APIHolder.getApiFromNameNull(homeViewModel.apiName.value)
                        ?.sourcePlugin?.let { PluginManager.plugins[it] } as? com.lagradost.cloudstream3.plugins.Plugin
                    homePreviewSettingsButton.isGone = plugin?.openSettings == null
                }

                when (data) {
                    is Resource.Success -> {
                        val d = data.value
                        (homeMasterRecycler.adapter as? ParentItemAdapter)?.submitList(d.values.toList())

                        saveHomepageToTV(d)

                        homeLoading.isVisible = false
                        homeLoadingError.isVisible = false
                        homeMasterRecycler.isVisible = true
                        homeLoadingShimmer.stopShimmer()
                        //home_loaded?.isVisible = true
                        if (toggleRandomButton) {
                            val distinct = d.values
                                .flatMap { it.list.list }
                                .distinctBy { it.url }
                            val hasItems = distinct.isNotEmpty()
                            val isPhone = isLayout(PHONE)
                            val randomClickListener = View.OnClickListener {
                                distinct.randomOrNull()?.let { activity.loadSearchResult(it) }
                            }

                            homeRandom.isVisible = isPhone && hasItems
                            homeRandom.setOnClickListener(randomClickListener)
                            homeRandomButtonTv.isVisible = !isPhone && hasItems
                            homeRandomButtonTv.setOnClickListener(randomClickListener)
                        } else {
                            homeRandom.isGone = true
                            homeRandomButtonTv.isGone = true
                        }
                    }

                    is Resource.Failure -> {
                        homeLoadingShimmer.stopShimmer()
                        homeReloadConnectionerror.setOnClickListener {
                            if (context?.isNetworkAvailable() == true) {
                                homeViewModel.loadAndCancel(currentApiName, forceReload = true, fromUI = true)
                            } else {
                                showToast("Still offline...", Toast.LENGTH_SHORT)
                            }
                        }
                        homeReloadConnectionOpenInBrowser.setOnClickListener {
                            val currentApi = currentApiName?.let { getApiFromNameNull(it) }
                                ?: homeViewModel.apiName.value?.let { getApiFromNameNull(it) }
                            val mainUrl = currentApi?.mainUrl
                            if (!mainUrl.isNullOrBlank()) {
                                context?.openBrowser(mainUrl)
                            }
                        }

                        homeLoading.isVisible = false
                        homeLoadingError.isVisible = true
                        homeMasterRecycler.isInvisible = true

                        // Based on https://github.com/recloudstream/cloudstream/pull/1438
                        val hasNoNetworkConnection = context?.isNetworkAvailable() == false
                        val isNetworkError = data.isNetworkError

                        // Show the downloads button if we have any sort of network shenanigans
                        homeReloadConnectionGoToDownloads.isVisible =
                            hasNoNetworkConnection || isNetworkError

                        // Only hide the open in browser button if we know this is not network shenanigans related to cs3
                        homeReloadConnectionOpenInBrowser.isGone = hasNoNetworkConnection

                        resultErrorText.text = if (hasNoNetworkConnection) {
                            getString(R.string.no_internet_connection)
                        } else {
                            data.errorString
                        }

                        homeReloadConnectionGoToDownloads.setOnClickListener {
                            activity.navigate(R.id.navigation_downloads)
                        }

                        (homeMasterRecycler.adapter as? ParentItemAdapter)?.apply {
                            submitList(null)
                            clearState()
                        }
                    }

                    is Resource.Loading -> {
                        val adapter = homeMasterRecycler.adapter as? ParentItemAdapter
                        // Always keep recycler visible if we have a banner header
                        // so that the header shimmer/placeholder can be shown.
                        if (adapter != null && adapter.headers > 0) {
                            homeLoading.isVisible = false
                            homeLoadingError.isVisible = false
                            homeMasterRecycler.isVisible = true
                            homeLoadingShimmer.stopShimmer()
                        } else if (adapter == null || adapter.itemCount == 0) {
                            homeLoadingShimmer.startShimmer()
                            homeLoading.isVisible = true
                            homeLoadingError.isVisible = false
                            homeMasterRecycler.isInvisible = true
                        }
                    }
                }
            }
        }

        observeNullable(homeViewModel.popup) { item ->
            if (item == null) {
                bottomSheetDialog?.dismissSafe()
                bottomSheetDialog = null
                return@observeNullable
            }

            // If dialog already exists, update its content instead of recreating
            if (bottomSheetDialog != null) {
                val (items, _) = item
                val recycle = bottomSheetDialog?.findViewById<RecyclerView>(R.id.home_expanded_recycler)
                (recycle?.adapter as? SearchAdapter)?.apply {
                    hasNext = items.hasNext
                    submitList(items.list.list)
                }
                return@observeNullable
            }

            val (items, delete) = item

            bottomSheetDialog = activity?.loadHomepageList(items, expandCallback = {
                homeViewModel.expandAndReturn(it)
            }, dismissCallback = {
                homeViewModel.popup(null)
                bottomSheetDialog = null
            }, deleteCallback = delete)
        }

        homeViewModel.reloadStored()
        homeViewModel.loadAndCancel(DataStoreHelper.currentHomePage, false)
        //loadHomePage(false)

        // nice profile pic on homepage
        //home_profile_picture_holder?.isVisible = false
        // just in case

        //TODO READD THIS
        /*for (syncApi in OAuth2Apis) {
            val login = SyncAPI2.loginInfo()
            val pic = login?.profilePicture
            if (home_profile_picture?.setImage(
                    pic,
                    errorImageDrawable = errorProfilePic
                ) == true
            ) {
                home_profile_picture_holder?.isVisible = true
                break
            }
        }*/
    }

    private fun handleTvBackPress(helper: BackPressedCallbackHelper.CallbackHelper) {
        // Only apply custom behavior on TV interface
        if (!isLayout(TV)) {
            helper.runDefault()
            return
        }
        val currentFocus = activity?.currentFocus ?: run {
            helper.runDefault()
            return
        }
        // isInsideRecycle is true when focus is inside home_master_recycler
        var parent = currentFocus.parent
        var isInsideRecycler = false
        while (parent != null) {
            if (parent is View && parent.id == R.id.home_master_recycler) {
                isInsideRecycler = true
                break
            }
            parent = parent.parent
        }
        when {
            // Case 1: Focus is within plugin content -> Move to plugin selector
            isInsideRecycler -> {
                binding?.homeMasterRecycler?.scrollToPosition(0)
                // Defer focus request until after scroll ends
                binding?.homeChangeApi?.post {
                    binding?.homeChangeApi?.requestFocus()
                }
            }
            // Case 2: Focus is on plugin selector or nearby buttons -> Move to home navigation
            currentFocus.id == R.id.home_change_api ||
            currentFocus.id == R.id.home_preview_reload_provider ||
            currentFocus.id == R.id.home_preview_search_button -> {
                activity?.findViewById<View>(R.id.navigation_home)?.requestFocus()
            }
            // Case 3: Any other location -> Use default back behavior
            else -> helper.runDefault()
        }
    }
}
