package com.lagradost.cloudstream3.ui.settings.extensions

import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SearchView
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.view.marginBottom
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.lagradost.cloudstream3.BuildConfig
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.databinding.AddRepoInputBinding
import com.lagradost.cloudstream3.databinding.FragmentExtensionsBinding
import com.lagradost.cloudstream3.mvvm.observe
import com.lagradost.cloudstream3.mvvm.observeNullable
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.result.FOCUS_SELF
import com.lagradost.cloudstream3.ui.result.setLinearListLayout
import com.lagradost.cloudstream3.ui.setRecycledViewPool
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.setSystemBarsPadding
import com.lagradost.cloudstream3.utils.AppContextUtils.addRepositoryDialog
import com.lagradost.cloudstream3.utils.UIHelper.toPx
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.main
import com.fasterxml.jackson.annotation.JsonProperty
import com.lagradost.cloudstream3.plugins.MasterRepo
import com.lagradost.cloudstream3.utils.AppUtils.tryParseJson
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showBottomDialogInstant
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showConfirmDialog
import com.lagradost.cloudstream3.utils.UIHelper.dismissSafe
import com.lagradost.cloudstream3.utils.UIHelper.hideProgress
import com.lagradost.cloudstream3.utils.UIHelper.navigateSafe
import com.lagradost.cloudstream3.utils.UIHelper.showProgress
import com.lagradost.cloudstream3.utils.setText

class ExtensionsFragment : BaseFragment<FragmentExtensionsBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentExtensionsBinding::inflate)
) {

    private val extensionViewModel: ExtensionsViewModel by activityViewModels()
    private val pluginViewModel: PluginsViewModel by activityViewModels()

    private fun View.setLayoutWidth(weight: Int) {
        val param = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.MATCH_PARENT,
            weight.toFloat()
        )
        this.layoutParams = param
    }

    override fun onResume() {
        super.onResume()
        extensionViewModel.loadStats()
        extensionViewModel.loadRepositories()
        val repos = (extensionViewModel.repositories.value ?: emptyArray()).toList()
        pluginViewModel.updatePluginList(context, repos)
    }

    override fun fixLayout(view: View) {
        setSystemBarsPadding()
    }

    override fun onBindingCreated(binding: FragmentExtensionsBinding) {
        PluginsViewModel.downloadingRepos.observe(viewLifecycleOwner) {
            binding.repoRecyclerView.adapter?.notifyDataSetChanged()
        }
        PluginsViewModel.downloadedRepos.observe(viewLifecycleOwner) {
            binding.repoRecyclerView.adapter?.notifyDataSetChanged()
        }

        // Load initial data
        extensionViewModel.loadStats()
        extensionViewModel.loadRepositories()
        
        // Also load plugins initially
        val initialRepos = (extensionViewModel.repositories.value ?: emptyArray()).toList()
        pluginViewModel.updatePluginList(binding.root.context, initialRepos)

        binding.repoRecyclerView.apply {
            setLinearListLayout(
                isHorizontal = false,
                nextUp = R.id.settings_toolbar,
                nextDown = R.id.plugin_storage_appbar,
                nextRight = FOCUS_SELF,
                nextLeft = R.id.nav_rail_view
            )

            if (!isLayout(TV))
                binding.addRepoButton.let { button ->
                    button.post {
                        setPadding(
                            paddingLeft,
                            paddingTop,
                            paddingRight,
                            button.measuredHeight + button.marginBottom + 40.toPx
                        )
                    }
                }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                    val dy = scrollY - oldScrollY
                    if (dy > 0) { // check for scroll down
                        binding.addRepoButton.shrink() // hide
                    } else if (dy < -5) {
                        binding.addRepoButton.extend() // show
                    }
                }
            }
            adapter = RepoAdapter(false, { repo ->
                findNavController().navigateSafe(
                    R.id.navigation_settings_extensions_to_navigation_settings_plugins,
                    PluginsFragment.newInstance(repo)
                )
            }, { repo ->
                // Prompt user before deleting repo
                main {
                    val uiContext = context ?: binding.root.context
                    activity?.showConfirmDialog(
                        title = uiContext.getString(R.string.delete_repository),
                        message = uiContext.getString(R.string.delete_repository_plugins),
                        positiveText = uiContext.getString(R.string.delete),
                        negativeText = uiContext.getString(R.string.cancel),
                    ) {
                        ioSafe {
                            RepositoryManager.removeRepository(
                                uiContext.applicationContext,
                                repo
                            )
                            extensionViewModel.loadStats()
                            extensionViewModel.loadRepositories()
                        }
                    }
                }
            })
        }

        observe(extensionViewModel.repositories) { repos ->
            binding.repoRecyclerView.isVisible = repos.isNotEmpty()
            binding.blankRepoScreen.isVisible = repos.isEmpty()
            (binding.repoRecyclerView.adapter as? RepoAdapter)?.submitList(repos.toList())
            pluginViewModel.updatePluginList(binding.root.context, repos.toList())
        }

        // Also load plugins on resume to ensure they're always visible
        binding.pluginStorageAppbar.post {
            val repos = (extensionViewModel.repositories.value ?: emptyArray()).toList()
            if (repos.isNotEmpty()) {
                pluginViewModel.updatePluginList(binding.root.context, repos)
            }
        }

        observeNullable(extensionViewModel.pluginStats) { value ->
            binding.apply {
                if (value == null) {
                    pluginStorageAppbar.isVisible = false
                    return@observeNullable
                }

                pluginStorageAppbar.isVisible = true
                if (value.total == 0) {
                    pluginDownload.setLayoutWidth(1)
                    pluginDisabled.setLayoutWidth(0)
                    pluginNotDownloaded.setLayoutWidth(0)
                } else {
                    pluginDownload.setLayoutWidth(value.downloaded)
                    pluginDisabled.setLayoutWidth(value.disabled)
                    pluginNotDownloaded.setLayoutWidth(value.notDownloaded)
                }
                pluginNotDownloadedTxt.setText(value.notDownloadedText)
                pluginDisabledTxt.setText(value.disabledText)
                pluginDownloadTxt.setText(value.downloadedText)
            }
        }

        // Set click listener on both the appbar and the inner clickable area to ensure it works on all devices
        val navigateToPlugins = { _: View ->
            findNavController().navigateSafe(
                R.id.navigation_settings_extensions_to_navigation_settings_plugins,
                PluginsFragment.newLocalInstance(
                    getString(R.string.extensions)
                )
            )
        }
        binding.pluginStorageAppbar.setOnClickListener(navigateToPlugins)
        binding.storageInfoClickable.setOnClickListener(navigateToPlugins)

        binding.pluginRecyclerView.apply {
            setLinearListLayout(
                isHorizontal = false,
                nextDown = FOCUS_SELF,
                nextRight = FOCUS_SELF,
            )
            setRecycledViewPool(PluginAdapter.sharedPool)
            adapter =
                PluginAdapter(true) {
                    val urls = extensionViewModel.repositories.value?.toList() ?: emptyList()
                    pluginViewModel.handlePluginAction(activity, urls, it, false)
                }
        }

        observe(pluginViewModel.filteredPlugins) { (scrollToTop, list) ->
            (binding.pluginRecyclerView.adapter as? PluginAdapter)?.submitList(list)
            if (scrollToTop) {
                binding.pluginRecyclerView.scrollToPosition(0)
            }
        }

        binding.settingsToolbar.apply {
            val searchItem = menu?.findItem(R.id.search_button)
            val searchView = searchItem?.actionView as? SearchView

            setOnMenuItemClickListener { menuItem ->
                when (menuItem?.itemId) {
                    R.id.overflow_menu -> {
                        showExtensionsMenu()
                        true
                    }
                    else -> false
                }
            }

            searchItem?.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
                override fun onMenuItemActionCollapse(p0: MenuItem): Boolean {
                    binding.pluginRecyclerView.isVisible = false
                    binding.repoRecyclerView.isVisible = true
                    return true

                }

                override fun onMenuItemActionExpand(p0: MenuItem): Boolean {
                    binding.pluginRecyclerView.isVisible = true
                    binding.repoRecyclerView.isVisible = false
                    return true
                }
            })

            // Don't go back if active query
            setNavigationOnClickListener {
                if (searchView?.isIconified == false) {
                    searchView.isIconified = true
                } else {
                    dispatchBackPressed()
                }
            }

            searchView?.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(query: String?): Boolean {
                    pluginViewModel.search(query)
                    return true
                }

                override fun onQueryTextChange(newText: String?): Boolean {
                    pluginViewModel.search(newText)
                    return true
                }
            })
        }


        val isTv = isLayout(TV)
        binding.apply {
            addRepoButton.isGone = isTv
            addRepoButtonImageviewHolder.isVisible = isTv

            // Band-aid for Fire TV
            pluginStorageAppbar.isFocusable = false // The parent shouldn't be focusable, only children
            storageInfoClickable.isFocusable = isTv
            storageInfoClickable.isFocusableInTouchMode = isTv
            addRepoButtonImageview.isFocusable = isTv
            addRepoButtonImageview.isFocusableInTouchMode = isTv

            addRepoButton.setOnClickListener { showAddRepositoryDialog() }
            addRepoButtonImageview.setOnClickListener { showAddRepositoryDialog() }
        }
    }

    /**
     * Shows the toolbar actions in a modern bottom sheet instead of the system overflow popup.
     */
    private fun showExtensionsMenu() {
        val act = activity ?: return

        val items = mutableListOf(
            getString(R.string.add_repository),
            getString(R.string.category_provider_test),
            getString(R.string.installed_plugins),
            getString(R.string.update_plugins_manually),
        )
        // "Delete all repositories" is DEBUG-only, same as Cloudstream
        if (BuildConfig.DEBUG) {
            items.add(getString(R.string.delete_all_repositories))
        }

        act.showBottomDialogInstant(
            items = items,
            name = "",
            dismissCallback = {},
        ) { index ->
            when (index) {
                0 -> showAddRepositoryDialog()
                1 -> findNavController().navigateSafe(R.id.navigation_test_providers)
                2 -> findNavController().navigateSafe(
                    R.id.navigation_settings_extensions_to_navigation_settings_plugins,
                    PluginsFragment.newLocalInstance(getString(R.string.extensions))
                )
                3 -> {
                    val repos = (extensionViewModel.repositories.value ?: emptyArray()).toList().ifEmpty {
                        RepositoryManager.getRepositories().toList()
                    }
                    PluginsViewModel.downloadAllFromAllRepositories(
                        activity,
                        repos,
                        pluginViewModel,
                        extensionViewModel
                    )
                }
                4 -> {
                    val appContext = context?.applicationContext
                        ?: binding?.root?.context?.applicationContext
                    if (appContext != null) {
                        ioSafe {
                            (extensionViewModel.repositories.value ?: emptyArray()).toList().forEach { repo ->
                                RepositoryManager.removeRepository(appContext, repo)
                            }
                            extensionViewModel.loadStats()
                            extensionViewModel.loadRepositories()
                        }
                    }
                }
            }
        }
    }

    /**
     * Shows the "Add a Repository" dialog. A loading indicator bar + button progress is shown
     * while the repository is fetched/validated, and is always reset on failure.
     */
    private fun showAddRepositoryDialog() {
        val ctx = context ?: return
        val binding = AddRepoInputBinding.inflate(LayoutInflater.from(ctx), null, false)
        val builder =
            AlertDialog.Builder(ctx, R.style.AlertDialogCustom)
                .setView(binding.root)

        val dialog = builder.create()
        dialog.show()
        (activity?.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip?.getItemAt(
            0
        )?.text?.toString()?.let { copiedText ->
            if (copiedText.contains(RepoAdapter.SHAREABLE_REPO_SEPARATOR)) {
                // text is of format <repository name> : <repository url>
                val (name, url) = copiedText.split(
                    RepoAdapter.SHAREABLE_REPO_SEPARATOR,
                    limit = 2
                )
                binding.repoUrlInput.setText(url.trim())
                binding.repoNameInput.setText(name.trim())
            } else {
                binding.repoUrlInput.setText(copiedText)
            }
        }

        binding.applyBtt.setOnClickListener secondListener@{
            val name = binding.repoNameInput.text?.toString()
            val urlInput = binding.repoUrlInput.text?.toString()?.trim()

            // "pluginstream" shortcut (case-insensitive, works for repo url aur name dono jagah type kar sakte hain)
            val shortcutInput = (urlInput ?: "") + " " + (name ?: "")
            if (shortcutInput.contains("pluginstream", ignoreCase = true)) {
                val ctx2 = context ?: return@secondListener
                dialog.dismissSafe(activity)

                AlertDialog.Builder(ctx2, R.style.AlertDialogCustom)
                    .setTitle("PluginStream")
                    .setMessage(R.string.download_all_plugins_from_repo)
                    .setPositiveButton(R.string.add_repository) { dialogInterface, _ ->
                        dialogInterface.dismiss()
                        ioSafe {
                            // 1. Pluginstream repos fetch - local asset se
                            val pluginstreamJson = try {
                                ctx2.assets.open("pluginstream.json").bufferedReader().use { it.readText() }
                            } catch (_: Exception) { null }

                            val masterRepoRepos = pluginstreamJson?.let { json ->
                                tryParseJson<MasterRepo>(json)?.repositories?.map { entry ->
                                    RepositoryData(null, entry.name, entry.url)
                                }
                            } ?: emptyList()

                            if (masterRepoRepos.isEmpty()) {
                                showToast(R.string.no_repository_found_error, Toast.LENGTH_LONG)
                                return@ioSafe
                            }

                            // 2. Har repo ko add karo (autodownload band)
                            masterRepoRepos.forEach { repo ->
                                RepositoryManager.addRepository(repo)
                            }

                            // 3. UI refresh karo taaki repos dikh jaayein list mein
                            main {
                                showToast(
                                    "${masterRepoRepos.size} repositories added",
                                    Toast.LENGTH_SHORT
                                )
                                extensionViewModel.loadStats()
                                extensionViewModel.loadRepositories()
                            }
                        }
                    }
                    .setNegativeButton(R.string.dismiss, null)
                    .show()

                return@secondListener
            }

            if (urlInput.isNullOrEmpty()) {
                showToast(R.string.error_invalid_url, Toast.LENGTH_SHORT)
                return@secondListener
            }

            // Show the loading indicator bar + button progress while fetching/validating
            binding.repoLoadingBar.isVisible = true
            binding.applyBtt.showProgress()
            ioSafe {
                try {
                    val url = RepositoryManager.parseRepoUrl(urlInput)
                    if (url.isNullOrBlank()) {
                        showToast(R.string.error_invalid_data, Toast.LENGTH_SHORT)
                        return@ioSafe
                    }
                    val repository = RepositoryManager.parseRepository(url)

                    // Exit if wrong repository
                    if (repository == null) {
                        showToast(R.string.no_repository_found_error, Toast.LENGTH_LONG)
                        return@ioSafe
                    }

                    val fixedName = if (!name.isNullOrBlank()) name
                    else repository.name
                    val newRepo = RepositoryData(repository.iconUrl, fixedName, url)
                    RepositoryManager.addRepository(newRepo)
                    extensionViewModel.loadStats()
                    extensionViewModel.loadRepositories()

                    // Highlight + scroll to the newly added repository card.
                    // Must run on the main thread: it touches the RecyclerView.
                    main { highlightRepository(newRepo.url) }

                    dialog.dismissSafe(activity) // Only dismiss if the repo was added

                    val plugins = RepositoryManager.getRepoPlugins(newRepo)
                    if (plugins.isNullOrEmpty()) {
                        showToast(R.string.no_plugins_found_error, Toast.LENGTH_LONG)
                        return@ioSafe
                    }

                    this@ExtensionsFragment.activity?.addRepositoryDialog(
                        newRepo
                    )
                } finally {
                    // Always reset loading state, also when the repository load fails.
                    // Reset on the main thread: these are direct UI calls.
                    main {
                        binding.repoLoadingBar.isVisible = false
                        binding.applyBtt.hideProgress()
                    }
                }
            }
        }
        binding.cancelBtt.setOnClickListener {
            dialog.dismissSafe(activity)
        }
    }

    /**
     * Scrolls to and plays the highlight animation on a newly added repository card.
     */
    private fun highlightRepository(url: String) {
        val recycler = binding?.repoRecyclerView ?: return
        val adapter = recycler.adapter as? RepoAdapter ?: return
        val index = (extensionViewModel.repositories.value?.toList() ?: emptyList())
            .indexOfFirst { it.url == url }
        adapter.highlightedUrl = url
        if (index >= 0) {
            recycler.scrollToPosition(index)
            adapter.notifyItemChanged(index)
        }
    }
}
