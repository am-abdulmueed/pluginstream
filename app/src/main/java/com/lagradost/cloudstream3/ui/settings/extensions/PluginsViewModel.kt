package com.lagradost.cloudstream3.ui.settings.extensions

import android.app.Activity
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.PROVIDER_STATUS_DOWN
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.amap
import com.lagradost.cloudstream3.mvvm.launchSafe
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.PluginManager.getPluginPath
import com.lagradost.cloudstream3.plugins.PluginWrapper
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.utils.txt
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.main
import com.lagradost.cloudstream3.utils.Coroutines.runOnMainThread
import com.lagradost.cloudstream3.utils.Levenshtein
import java.io.File
import java.util.Collections

/**
 * The boolean signifies if the plugin list should be scrolled to the top, used for searching.
 * */
typealias PluginViewDataUpdate = Pair<Boolean, List<PluginViewData>>

class PluginsViewModel : ViewModel() {

    /** plugins is an unaltered list of plugins */
    private var plugins: List<PluginViewData> = emptyList()
        set(value) {
            // Also set all the plugin languages for easier filtering
            value.map { pluginViewData ->
                val language = pluginViewData.pluginWrapper.plugin.language?.lowercase()
                pluginLanguages.add(
                    when {
                        language.isNullOrBlank() -> "none"
                        else -> language.lowercase()
                    }
                )
                // not sorting as most likely this is a language tag instead of name
            }
            field = value
        }
    var pluginLanguages = mutableSetOf<String>() // set to avoid duplicates

    /** filteredPlugins is a subset of plugins following the current search query and tv type selection */
    private var _filteredPlugins = MutableLiveData<PluginViewDataUpdate>()
    var filteredPlugins: LiveData<PluginViewDataUpdate> = _filteredPlugins

    val tvTypes = mutableListOf<String>()
    var selectedLanguages = listOf<String>()
    private var currentQuery: String? = null

    private val downloadingPlugins = Collections.synchronizedSet(mutableSetOf<String>())

    fun setDownloading(pluginUrl: String, isDownloading: Boolean) {
        if (isDownloading) downloadingPlugins.add(pluginUrl)
        else downloadingPlugins.remove(pluginUrl)
        updateFilteredPlugins()
    }

    /** Tracks the download failed state of a plugin so the retry/error icon can be shown. */
    private fun markPluginFailed(pluginUrl: String, failed: Boolean) {
        if (failed) currentFailedPlugins.add(pluginUrl)
        else currentFailedPlugins.remove(pluginUrl)
        _failedPlugins.postValue(currentFailedPlugins.toSet())
        updateFilteredPlugins()
    }

    companion object {
        private val repositoryCache: MutableMap<String, List<PluginWrapper>> = mutableMapOf()
        const val TAG = "PLG"

        val currentDownloadingRepos = Collections.synchronizedSet(mutableSetOf<String>())
        private val _downloadingRepos = MutableLiveData<Set<String>>(emptySet())
        val downloadingRepos: LiveData<Set<String>> = _downloadingRepos

        val currentDownloadedRepos = Collections.synchronizedSet(mutableSetOf<String>())
        private val _downloadedRepos = MutableLiveData<Set<String>>(emptySet())
        val downloadedRepos: LiveData<Set<String>> = _downloadedRepos

        /** Plugins whose last download attempt failed, used to show the retry/error icon. */
        val currentFailedPlugins = Collections.synchronizedSet(mutableSetOf<String>())
        private val _failedPlugins = MutableLiveData<Set<String>>(emptySet())
        val failedPlugins: LiveData<Set<String>> = _failedPlugins

        private fun isDownloaded(
            context: Context,
            pluginName: String,
            repositoryUrl: String
        ): Boolean {
            return getPluginPath(context, pluginName, repositoryUrl).exists()
        }

        private suspend fun getPlugins(
            repository: RepositoryData,
            canUseCache: Boolean = true
        ): List<PluginWrapper> {
            Log.i(TAG, "getPlugins = $repository")
            if (canUseCache && repositoryCache.containsKey(repository.url)) {
                repositoryCache[repository.url]?.let {
                    return it
                }
            }
            return RepositoryManager.getRepoPlugins(repository)
                ?.also { repositoryCache[repository.url] = it } ?: emptyList()
        }

        /**
         * @param viewModel optional, updates the plugins livedata for that viewModel if included
         * */
        fun downloadAll(activity: Activity?, repository: RepositoryData, viewModel: PluginsViewModel?) =
            ioSafe {
                if (activity == null) return@ioSafe
                currentDownloadingRepos.add(repository.url)
                _downloadingRepos.postValue(currentDownloadingRepos.toSet())
                viewModel?.updateFilteredPlugins()
                val plugins = getPlugins(repository)

                plugins.filter { pluginWrapper ->
                    !isDownloaded(
                        activity,
                        pluginWrapper.plugin.internalName,
                        repository.url
                    )
                }.also { list ->
                    if (list.isEmpty() && plugins.isNotEmpty()) {
                        currentDownloadedRepos.add(repository.url)
                        _downloadedRepos.postValue(currentDownloadedRepos.toSet())
                        viewModel?.updateFilteredPlugins()
                    }
                    main {
                        showToast(
                            when {
                                // No plugins at all
                                plugins.isEmpty() -> txt(
                                    R.string.no_plugins_found_error,
                                )
                                // All plugins downloaded
                                list.isEmpty() -> txt(
                                    R.string.batch_download_nothing_to_download_format,
                                    txt(R.string.plugin)
                                )

                                else -> txt(
                                    R.string.batch_download_start_format,
                                    list.size,
                                    txt(if (list.size == 1) R.string.plugin_singular else R.string.plugin)
                                )
                            },
                            Toast.LENGTH_SHORT
                        )
                    }
                }.amap { (_, repo, metadata) ->
                    viewModel?.setDownloading(metadata.url, true)
                    val res = PluginManager.downloadPlugin(
                        activity,
                        metadata.url,
                        metadata.fileHash,
                        metadata.internalName,
                        repo.url,
                        metadata.status != PROVIDER_STATUS_DOWN
                    )
                    viewModel?.setDownloading(metadata.url, false)
                    res
                }.main { list ->
                    if (list.any { it }) {
                        showToast(
                            txt(
                                R.string.batch_download_finish_format,
                                list.count { it },
                                txt(if (list.size == 1) R.string.plugin_singular else R.string.plugin)
                            ),
                            Toast.LENGTH_SHORT
                        )
                        viewModel?.updatePluginListPrivate(activity, listOf(repository))
                    } else if (list.isNotEmpty()) {
                        showToast(R.string.download_failed, Toast.LENGTH_SHORT)
                    }
                    currentDownloadingRepos.remove(repository.url)
                    _downloadingRepos.postValue(currentDownloadingRepos.toSet())
                    currentDownloadedRepos.add(repository.url)
                    _downloadedRepos.postValue(currentDownloadedRepos.toSet())
                    viewModel?.updateFilteredPlugins()
                }
            }

        /**
         * Download all plugins from multiple repositories
         */
        fun downloadAllFromAllRepositories(
            activity: Activity?,
            repositories: List<RepositoryData>,
            viewModel: PluginsViewModel?,
            extensionViewModel: ExtensionsViewModel? = null
        ) = ioSafe {
            if (activity == null) return@ioSafe
            if (repositories.isEmpty()) {
                main {
                    showToast(R.string.no_plugins_found_error, Toast.LENGTH_SHORT)
                }
                return@ioSafe
            }

            repositories.forEach { currentDownloadingRepos.add(it.url) }
            _downloadingRepos.postValue(currentDownloadingRepos.toSet())
            viewModel?.updateFilteredPlugins()

            val allPlugins = repositories.flatMap { repo ->
                getPlugins(repo)
            }

            val notDownloaded = allPlugins.filter { pluginWrapper ->
                !isDownloaded(
                    activity,
                    pluginWrapper.plugin.internalName,
                    pluginWrapper.repositoryData.url
                )
            }

            main {
                showToast(
                    when {
                        allPlugins.isEmpty() -> txt(R.string.no_plugins_found_error)
                        notDownloaded.isEmpty() -> txt(
                            R.string.batch_download_nothing_to_download_format,
                            txt(R.string.plugin)
                        )
                        else -> txt(
                            R.string.batch_download_start_format,
                            notDownloaded.size,
                            txt(if (notDownloaded.size == 1) R.string.plugin_singular else R.string.plugin)
                        )
                    },
                    Toast.LENGTH_SHORT
                )
            }

            if (notDownloaded.isEmpty()) {
                repositories.forEach { repo ->
                    currentDownloadingRepos.remove(repo.url)
                    currentDownloadedRepos.add(repo.url)
                }
                _downloadingRepos.postValue(currentDownloadingRepos.toSet())
                _downloadedRepos.postValue(currentDownloadedRepos.toSet())
                viewModel?.updateFilteredPlugins()
                return@ioSafe
            }

            val results = notDownloaded.amap { (_, repo, metadata) ->
                viewModel?.setDownloading(metadata.url, true)
                val res = PluginManager.downloadPlugin(
                    activity,
                    metadata.url,
                    metadata.fileHash,
                    metadata.internalName,
                    repo.url,
                    metadata.status != PROVIDER_STATUS_DOWN
                )
                viewModel?.setDownloading(metadata.url, false)
                res
            }

            main {
                if (results.any { it }) {
                    showToast(
                        txt(
                            R.string.batch_download_finish_format,
                            results.count { it },
                            txt(if (results.size == 1) R.string.plugin_singular else R.string.plugin)
                        ),
                        Toast.LENGTH_SHORT
                    )
                    viewModel?.updatePluginListPrivate(activity, repositories)
                    extensionViewModel?.loadStats()
                    extensionViewModel?.loadRepositories()
                } else if (results.isNotEmpty()) {
                    showToast(R.string.download_failed, Toast.LENGTH_SHORT)
                }
                repositories.forEach { repo ->
                    currentDownloadingRepos.remove(repo.url)
                    currentDownloadedRepos.add(repo.url)
                }
                _downloadingRepos.postValue(currentDownloadingRepos.toSet())
                _downloadedRepos.postValue(currentDownloadedRepos.toSet())
                viewModel?.updateFilteredPlugins()
            }
        }

        /**
         * Delete all downloaded plugins
         */
        fun deleteAllDownloadedPlugins(
            activity: Activity?,
            viewModel: PluginsViewModel?,
            extensionViewModel: ExtensionsViewModel? = null
        ) = ioSafe {
            if (activity == null) return@ioSafe
            val downloadedPlugins = (PluginManager.getPluginsOnline() + PluginManager.getPluginsLocal())
                .distinctBy { it.filePath }

            if (downloadedPlugins.isEmpty()) {
                main {
                    showToast(R.string.no_plugins_found_error, Toast.LENGTH_SHORT)
                }
                return@ioSafe
            }

            var deletedCount = 0
            downloadedPlugins.forEach { plugin ->
                val file = File(plugin.filePath)
                if (file.exists() && PluginManager.deletePlugin(file)) {
                    deletedCount++
                }
            }

            currentDownloadedRepos.clear()
            _downloadedRepos.postValue(emptySet())
            currentFailedPlugins.clear()
            _failedPlugins.postValue(emptySet())

            main {
                showToast(
                    txt(
                        R.string.batch_delete_finish_format,
                        deletedCount,
                        txt(if (deletedCount == 1) R.string.plugin_singular else R.string.plugin)
                    ),
                    Toast.LENGTH_SHORT
                )
                val repos = (extensionViewModel?.repositories?.value ?: emptyArray()).toList().ifEmpty {
                    RepositoryManager.getRepositories().toList()
                }
                viewModel?.updatePluginListPrivate(activity, repos)
                extensionViewModel?.loadStats()
                extensionViewModel?.loadRepositories()
            }
        }

        /**
         * Delete all downloaded plugins belonging to a single repository.
         * Mirrors [deleteAllDownloadedPlugins] but scoped to one repository,
         * matching Cloudstream's "delete_sweep" action in the per-repository screen.
         */
        fun deletePluginsInRepository(
            activity: Activity?,
            repository: RepositoryData,
            viewModel: PluginsViewModel?,
            extensionViewModel: ExtensionsViewModel? = null
        ) = ioSafe {
            if (activity == null) return@ioSafe
            val plugins = getPlugins(repository)

            var deletedCount = 0
            plugins.forEach { pluginWrapper ->
                val file = getPluginPath(
                    activity,
                    pluginWrapper.plugin.internalName,
                    repository.url
                )
                if (file.exists() && PluginManager.deletePlugin(file)) {
                    deletedCount++
                }
            }

            if (deletedCount == 0) {
                main {
                    showToast(R.string.no_plugins_found_error, Toast.LENGTH_SHORT)
                }
                return@ioSafe
            }

            // Clear failure state for the swept plugins so the list stays in sync
            plugins.forEach { currentFailedPlugins.remove(it.plugin.url) }
            _failedPlugins.postValue(currentFailedPlugins.toSet())
            currentDownloadedRepos.remove(repository.url)
            _downloadedRepos.postValue(currentDownloadedRepos.toSet())

            main {
                showToast(
                    txt(
                        R.string.batch_delete_finish_format,
                        deletedCount,
                        txt(if (deletedCount == 1) R.string.plugin_singular else R.string.plugin)
                    ),
                    Toast.LENGTH_SHORT
                )
                viewModel?.updatePluginListPrivate(activity, listOf(repository))
                extensionViewModel?.loadStats()
                extensionViewModel?.loadRepositories()
            }
        }
    }

    /**
     * @param isLocal defines if the plugin data is from local data instead of repo
     * Will only allow removal of plugins. Used for the local file management.
     * */
    fun handlePluginAction(
        activity: Activity?,
        repositoryUrls: List<RepositoryData>,
        pluginWrapper: PluginWrapper,
        isLocal: Boolean
    ) = ioSafe {
        Log.i(TAG, "handlePluginAction = ${repositoryUrls}, $pluginWrapper, $isLocal")

        if (activity == null) return@ioSafe
        val (_, repositoryData, metadata) = pluginWrapper

        val file = if (isLocal) File(pluginWrapper.plugin.url) else getPluginPath(
            activity,
            pluginWrapper.plugin.internalName,
            pluginWrapper.repositoryData.url
        )
        val isDownloadAction = !file.exists()

        val (success, message) = if (!isDownloadAction) {
            PluginManager.deletePlugin(file) to R.string.plugin_deleted
        } else {
            setDownloading(metadata.url, true)
            markPluginFailed(metadata.url, false) // clear previous failure on (re)download
            try {
                val isEnabled = pluginWrapper.plugin.status != PROVIDER_STATUS_DOWN
                val message = if (isEnabled) R.string.plugin_loaded else R.string.plugin_downloaded
                PluginManager.downloadPlugin(
                    activity,
                    metadata.url,
                    metadata.fileHash,
                    metadata.internalName,
                    repositoryData.url,
                    isEnabled
                ) to message
            } finally {
                setDownloading(metadata.url, false)
            }
        }

        // Remember failed downloads so the retry/error icon stays in sync
        if (isDownloadAction) {
            markPluginFailed(metadata.url, !success)
        } else if (success) {
            markPluginFailed(metadata.url, false)
        }

        runOnMainThread {
            if (success)
                showToast(message, Toast.LENGTH_SHORT)
            else
                showToast(R.string.error, Toast.LENGTH_SHORT)
        }

        if (success)
            if (isLocal)
                updatePluginListLocal()
            else
                updatePluginListPrivate(activity, repositoryUrls)
    }

    private suspend fun updatePluginListPrivate(context: Context, repositories: List<RepositoryData>) {
        val isAdult = PreferenceManager.getDefaultSharedPreferences(context)
            .getStringSet(context.getString(R.string.prefer_media_type_key), emptySet())
            ?.contains(TvType.NSFW.ordinal.toString()) == true

        val plugins = repositories.flatMap { repositoryUrl ->
            getPlugins(repositoryUrl)
        }
        val list = plugins.filter {
            // Show all non-nsfw plugins or all if nsfw is enabled
            it.plugin.tvTypes?.contains(TvType.NSFW.name) != true || isAdult
        }.map { plugin ->
            PluginViewData(
                plugin,
                isDownloaded(context, plugin.plugin.internalName, plugin.repositoryData.url),
                downloadingPlugins.contains(plugin.plugin.url) || currentDownloadingRepos.contains(plugin.repositoryData.url),
                currentFailedPlugins.contains(plugin.plugin.url)
            )
        }

        this.plugins = list
        _filteredPlugins.postValue(
            false to list.filterTvTypes().filterLang().sortByQuery(currentQuery)
        )
    }

    // Perhaps can be optimized?
    private fun List<PluginViewData>.filterTvTypes(): List<PluginViewData> {
        if (tvTypes.isEmpty()) return this
        return this.filter {
            (it.pluginWrapper.plugin.tvTypes?.any { type -> tvTypes.contains(type) } == true) ||
                    (tvTypes.contains(TvType.Others.name) && (it.pluginWrapper.plugin.tvTypes
                        ?: emptyList()).isEmpty())
        }
    }

    private fun List<PluginViewData>.filterLang(): List<PluginViewData> {
        if (selectedLanguages.isEmpty()) return this // do not filter
        return this.filter {
            if (it.pluginWrapper.plugin.language == null) {
                return@filter selectedLanguages.contains("none")
            }
            selectedLanguages.contains(it.pluginWrapper.plugin.language.lowercase())
        }
    }

    private fun List<PluginViewData>.sortByQuery(query: String?): List<PluginViewData> {
        return if (query.isNullOrBlank()) {
            // Return list to base state if no query
            this.sortedBy { it.pluginWrapper.plugin.name }
        } else {
            this.mapNotNull {
                // Try matching name
                val score = Levenshtein.partialRatio(
                    it.pluginWrapper.plugin.name.lowercase(),
                    query.lowercase()
                ).takeIf { score -> score > 80 } ?:
                // Fallback to description, but limit characters to reduce lag
                it.pluginWrapper.plugin.description?.lowercase()?.take(64)
                    ?.let { description ->
                        Levenshtein.partialRatio(
                            description,
                            query.lowercase()
                        )
                    }?.takeIf { score -> score > 80 } ?: return@mapNotNull null
                it to score
            }.sortedBy {
                -it.second
            }.map { it.first }
        }
    }

    fun updateFilteredPlugins() {
        val updated = plugins.map {
            it.copy(
                isDownloading = downloadingPlugins.contains(it.pluginWrapper.plugin.url) ||
                    currentDownloadingRepos.contains(it.pluginWrapper.repositoryData.url),
                isFailed = currentFailedPlugins.contains(it.pluginWrapper.plugin.url)
            )
        }
        _filteredPlugins.postValue(
            false to updated.filterTvTypes().filterLang().sortByQuery(currentQuery)
        )
    }

    fun clear() {
        currentQuery = null
        _filteredPlugins.postValue(
            false to emptyList()
        )
    }

    fun updatePluginList(context: Context?, repositories: List<RepositoryData>) =
        viewModelScope.launchSafe {
            if (context == null) return@launchSafe
            Log.i(TAG, "updatePluginList = $repositories")
            updatePluginListPrivate(context, repositories)
        }

    fun search(query: String?) {
        currentQuery = query
        _filteredPlugins.postValue(
            true to plugins.filterTvTypes().filterLang().sortByQuery(query)
        )
    }

    /**
     * Update the list but only with the local data. Used for file management.
     * */
    fun updatePluginListLocal() = viewModelScope.launchSafe {
        Log.i(TAG, "updatePluginList = local")

        val downloadedPlugins = (PluginManager.getPluginsOnline() + PluginManager.getPluginsLocal())
            .distinctBy { it.filePath }
            .map {
                PluginViewData(PluginWrapper.getLocalPluginWrapper(it.toSitePlugin()), true)
            }

        plugins = downloadedPlugins
        _filteredPlugins.postValue(
            false to downloadedPlugins.filterTvTypes().filterLang().sortByQuery(currentQuery)
        )
    }
}
