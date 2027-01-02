package com.betapix.pluginstream.ui.extensions

import com.betapix.pluginstream.data.AppPrefs
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Switch
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.betapix.pluginstream.BuildConfig
import com.betapix.pluginstream.R
import com.betapix.pluginstream.data.AppEvents
import com.betapix.pluginstream.engine.Engine
import com.betapix.pluginstream.engine.ExtensionDiagnostics
import com.betapix.pluginstream.engine.ExtensionLogLevel
import com.betapix.pluginstream.engine.asLine
import com.betapix.pluginstream.engine.extensionLogText
import com.betapix.pluginstream.ui.components.EmptyBox
import com.betapix.pluginstream.ui.components.ErrorBox
import com.betapix.pluginstream.ui.components.RemoteImage
import com.betapix.pluginstream.ui.components.loadedPluginSettings
import com.betapix.pluginstream.ui.components.openExtensionSettings
import com.lagradost.cloudstream3.CommonActivity
import com.lagradost.cloudstream3.plugins.InstalledPlugin
import com.lagradost.cloudstream3.plugins.PluginManager
import com.lagradost.cloudstream3.plugins.RepositoryData
import com.lagradost.cloudstream3.plugins.RepositoryManager
import com.lagradost.cloudstream3.plugins.SitePlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BrowseState {
    data object Idle : BrowseState
    data object Loading : BrowseState
    data object Failed : BrowseState
    data class Ready(val plugins: List<SitePlugin>) : BrowseState
}

class ExtensionsViewModel(application: Application) : AndroidViewModel(application) {
    private val _repositories = MutableStateFlow<List<RepositoryData>>(emptyList())
    val repositories: StateFlow<List<RepositoryData>> = _repositories.asStateFlow()

    private val _installed = MutableStateFlow<List<InstalledPlugin>>(emptyList())
    val installed: StateFlow<List<InstalledPlugin>> = _installed.asStateFlow()

    private val _selectedRepo = MutableStateFlow<String?>(null)
    val selectedRepo: StateFlow<String?> = _selectedRepo.asStateFlow()

    private val _browse = MutableStateFlow<BrowseState>(BrowseState.Idle)
    val browse: StateFlow<BrowseState> = _browse.asStateFlow()

    /** Plugins being installed right now, as "repoUrl|internalName". */
    private val _busy = MutableStateFlow<Set<String>>(emptySet())
    val busy: StateFlow<Set<String>> = _busy.asStateFlow()

    private val _updating = MutableStateFlow(false)
    val updating: StateFlow<Boolean> = _updating.asStateFlow()

    private var browseJob: Job? = null

    init {
        viewModelScope.launch {
            PluginManager.revision.collect { reload() }
        }
    }

    private fun reload() {
        val context = getApplication<Application>()
        val repos = PluginManager.getRepositories(context)
        _repositories.value = repos
        _installed.value = PluginManager.getInstalled(context)
        ExtensionDiagnostics.info(
            "Reloaded: ${repos.size} repository(ies), ${_installed.value.size} installed extension(s)",
        )

        val selected = _selectedRepo.value
        if (selected == null || repos.none { it.url == selected }) {
            selectRepo(repos.firstOrNull()?.url)
        }
    }

    private fun toast(resId: Int, vararg args: Any) {
        CommonActivity.showToast(getApplication<Application>().getString(resId, *args))
    }

    fun key(repo: RepositoryData, plugin: SitePlugin) = repo.url + "|" + plugin.internalName

    fun selectRepo(url: String?) {
        if (url != null && url == _selectedRepo.value && _browse.value is BrowseState.Ready) return
        _selectedRepo.value = url
        browseJob?.cancel()
        val repo = _repositories.value.firstOrNull { it.url == url }
        if (repo == null) {
            _browse.value = BrowseState.Idle
            return
        }
        browseJob = viewModelScope.launch {
            _browse.value = BrowseState.Loading
            ExtensionDiagnostics.info("Fetching repository list: ${repo.name}")
            val plugins = RepositoryManager.getRepoPlugins(repo)
            _browse.value = if (plugins == null) BrowseState.Failed else BrowseState.Ready(plugins)
            if (plugins == null) {
                ExtensionDiagnostics.error("Repository list failed: ${repo.name} (${repo.url})")
            } else {
                ExtensionDiagnostics.info("Repository ${repo.name}: ${plugins.size} extension(s) listed")
            }
        }
    }

    fun refreshBrowse() {
        val url = _selectedRepo.value
        _browse.value = BrowseState.Idle
        _selectedRepo.value = null
        selectRepo(url)
    }

    fun addRepository(input: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val url = RepositoryManager.parseRepoUrl(input)
            if (url == null) {
                ExtensionDiagnostics.warn("Repository add rejected (invalid address): $input")
                toast(R.string.repo_invalid)
                onResult(false)
                return@launch
            }
            val parsed = RepositoryManager.parseRepository(url)
            if (parsed == null) {
                ExtensionDiagnostics.error("Repository unreadable: $url")
                toast(R.string.repo_unreadable)
                onResult(false)
                return@launch
            }
            PluginManager.addRepository(context, RepositoryData(parsed.name, url, parsed.iconUrl))
            ExtensionDiagnostics.info("Repository added: ${parsed.name} ($url)")
            _selectedRepo.value = null
            selectRepo(url)
            toast(R.string.repo_added, parsed.name)
            onResult(true)
        }
    }

    fun removeRepository(repo: RepositoryData) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { PluginManager.removeRepository(getApplication<Application>(), repo) }
        }
    }

    fun install(repo: RepositoryData, plugin: SitePlugin) {
        val key = key(repo, plugin)
        if (key in _busy.value) return
        _busy.update { it + key }
        viewModelScope.launch {
            ExtensionDiagnostics.info("Installing ${plugin.name} from ${repo.name}")
            // Loading a dex file is slow, so it stays off the main thread.
            val error = withContext(Dispatchers.IO) {
                PluginManager.install(getApplication<Application>(), repo, plugin)
            }
            _busy.update { it - key }
            if (error == null) {
                ExtensionDiagnostics.info("Installed ${plugin.name}")
                toast(R.string.installed_ok, plugin.name)
            } else {
                ExtensionDiagnostics.error("Install failed: ${plugin.name} — $error")
                toast(R.string.install_failed, error)
            }
        }
    }

    /** Installs every not-yet-installed (or outdated) plugin of [repo] in one go. */
    fun installAll(repo: RepositoryData, plugins: List<SitePlugin>) {
        val targets = plugins.filter { plugin ->
            val local = _installed.value.firstOrNull {
                it.repoUrl == repo.url && it.internalName == plugin.internalName
            }
            (local == null || local.version < plugin.version) && key(repo, plugin) !in _busy.value
        }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            ExtensionDiagnostics.info("Install all: ${targets.size} extension(s) from ${repo.name}")
            var done = 0
            var failed = 0
            targets.forEach { plugin ->
                val itemKey = key(repo, plugin)
                _busy.update { it + itemKey }
                val error = withContext(Dispatchers.IO) {
                    PluginManager.install(getApplication<Application>(), repo, plugin)
                }
                _busy.update { it - itemKey }
                if (error == null) {
                    done++
                    ExtensionDiagnostics.info("Installed ${plugin.name}")
                } else {
                    failed++
                    ExtensionDiagnostics.error("Install failed: ${plugin.name} — $error")
                }
            }
            ExtensionDiagnostics.info("Install all finished: $done installed, $failed failed")
            toast(R.string.install_all_done, done, failed)
        }
    }

    fun uninstall(plugin: InstalledPlugin) {
        viewModelScope.launch {
            ExtensionDiagnostics.info("Uninstalling ${plugin.name}")
            withContext(Dispatchers.IO) { PluginManager.uninstall(getApplication<Application>(), plugin) }
            ExtensionDiagnostics.info("Uninstalled ${plugin.name}")
        }
    }

    fun updateAll() {
        if (_updating.value) return
        _updating.value = true
        viewModelScope.launch {
            ExtensionDiagnostics.info("Checking repositories for updates")
            val count = withContext(Dispatchers.IO) { PluginManager.updateAll(getApplication<Application>()) }
            _updating.value = false
            ExtensionDiagnostics.info("Update finished: $count extension(s) updated")
            toast(if (count > 0) R.string.updated_n else R.string.nothing_to_update, count)
        }
    }
}

@Composable
fun ExtensionsScreen(
    contentPadding: PaddingValues,
    onBack: (() -> Unit)? = null,
    viewModel: ExtensionsViewModel = viewModel(),
) {
    val repositories by viewModel.repositories.collectAsState()
    val installed by viewModel.installed.collectAsState()
    val selectedRepo by viewModel.selectedRepo.collectAsState()
    val browse by viewModel.browse.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val updating by viewModel.updating.collectAsState()
    val revision by PluginManager.revision.collectAsState()
    val pendingRepo by AppEvents.pendingRepoUrl.collectAsState()
    val context = LocalContext.current

    var tab by rememberSaveable { mutableStateOf(0) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showLog by rememberSaveable { mutableStateOf(false) }
    var dialogText by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var autoUpdate by remember { mutableStateOf(AppPrefs.autoUpdate(context)) }

    // Same as original CloudStream: a copied repo address is filled in for you.
    val openAddDialog = {
        val text = (context.getSystemService(ClipboardManager::class.java))
            ?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.text?.toString()?.trim()
        // Shared repos arrive as "<name> : <url>"; the dialog only needs the url.
        val copied = text?.substringAfterLast(" : ")?.trim()
        if (!copied.isNullOrBlank()) dialogText = copied
        showAddDialog = true
    }

    // A cloudstreamrepo:// or https://cs.repo link lands here with the address filled in.
    LaunchedEffect(pendingRepo) {
        val link = pendingRepo ?: return@LaunchedEffect
        dialogText = link
        showAddDialog = true
        AppEvents.pendingRepoUrl.value = null
    }

    // Pushed from Settings the bar is hidden, so the screen owns the system insets.
    val insets = if (onBack != null) {
        Modifier.statusBarsPadding().navigationBarsPadding()
    } else {
        Modifier
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(insets)
            .padding(top = contentPadding.calculateTopPadding()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
            Text(
                text = stringResource(R.string.nav_extensions),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (updating) {
                LoadingIndicator(Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
            } else if (installed.isNotEmpty()) {
                IconButton(onClick = viewModel::updateAll) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.update_all))
                }
            }
            // Debug builds only: copy the extension tab log to find why an
            // extension never loads here while it does on upstream CloudStream.
            if (BuildConfig.DEBUG) {
                IconButton(onClick = { showLog = true }) {
                    Icon(Icons.Rounded.BugReport, contentDescription = stringResource(R.string.ext_log_title))
                }
            }
            IconButton(onClick = openAddDialog) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_repository))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = autoUpdate,
                    role = Role.Switch,
                    onValueChange = { value ->
                        AppPrefs.setAutoUpdate(context, value)
                        autoUpdate = value
                    },
                )
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.settings_auto_update),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = autoUpdate, onCheckedChange = null)
        }

        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text(stringResource(R.string.tab_installed, installed.size)) },
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text(stringResource(R.string.tab_browse)) },
            )
        }

        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> InstalledTab(
                    installed = installed,
                    revision = revision,
                    bottomPadding = contentPadding.calculateBottomPadding(),
                    onUninstall = viewModel::uninstall,
                    onBrowse = { tab = 1 },
                )

                else -> BrowseTab(
                    repositories = repositories,
                    selectedRepo = selectedRepo,
                    browse = browse,
                    installed = installed,
                    busy = busy,
                    bottomPadding = contentPadding.calculateBottomPadding(),
                    onSelectRepo = viewModel::selectRepo,
                    onRemoveRepo = viewModel::removeRepository,
                    onRetry = viewModel::refreshBrowse,
                    onInstall = viewModel::install,
                    onInstallAll = viewModel::installAll,
                    onAddRepo = openAddDialog,
                    keyOf = viewModel::key,
                )
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.add_repository)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.add_repository_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = dialogText,
                        onValueChange = { dialogText = it },
                        singleLine = true,
                        placeholder = { Text("https://…/repo.json") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = dialogText.isNotBlank() && !adding,
                    onClick = {
                        adding = true
                        viewModel.addRepository(dialogText) { added ->
                            adding = false
                            // A failed address keeps the dialog open so it can be fixed.
                            if (added) {
                                tab = 1
                                showAddDialog = false
                                dialogText = ""
                            }
                        }
                    },
                ) { Text(stringResource(R.string.add)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showLog) {
        ExtensionLogDialog(onDismiss = { showLog = false })
    }
}

/** Debug-only viewer over [ExtensionDiagnostics]; copy the text to report. */
@Composable
private fun ExtensionLogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val entries by ExtensionDiagnostics.entries.collectAsState()
    var level by rememberSaveable { mutableStateOf<String?>(null) }
    var focusUnloaded by rememberSaveable { mutableStateOf(false) }

    val shown = remember(entries, level, focusUnloaded) {
        entries.filter { event ->
            (level == null || event.level.name == level) &&
                (!focusUnloaded || event.message.contains(LOG_UNLOADED_FOCUS, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ext_log_title)) },
        text = {
            Column {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = level == null && !focusUnloaded,
                            onClick = { level = null; focusUnloaded = false },
                            label = { Text(stringResource(R.string.ext_log_filter_all)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = level == ExtensionLogLevel.INFO.name,
                            onClick = { level = ExtensionLogLevel.INFO.name; focusUnloaded = false },
                            label = { Text(stringResource(R.string.ext_log_filter_info)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = level == ExtensionLogLevel.WARNING.name,
                            onClick = { level = ExtensionLogLevel.WARNING.name; focusUnloaded = false },
                            label = { Text(stringResource(R.string.ext_log_filter_warning)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = level == ExtensionLogLevel.ERROR.name,
                            onClick = { level = ExtensionLogLevel.ERROR.name; focusUnloaded = false },
                            label = { Text(stringResource(R.string.ext_log_filter_error)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = focusUnloaded,
                            onClick = { focusUnloaded = !focusUnloaded; level = null },
                            label = { Text(stringResource(R.string.ext_log_focus_unloaded)) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (shown.isEmpty()) {
                    Text(
                        text = stringResource(R.string.ext_log_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(shown) { event ->
                            Text(
                                text = event.asLine(),
                                style = MaterialTheme.typography.labelSmall,
                                color = when (event.level) {
                                    ExtensionLogLevel.ERROR -> MaterialTheme.colorScheme.error
                                    ExtensionLogLevel.WARNING -> MaterialTheme.colorScheme.tertiary
                                    ExtensionLogLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.crash_dismiss)) }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                            ?.setPrimaryClip(ClipData.newPlainText("KodaStream extension log", extensionLogText(shown)))
                        Toast.makeText(context, R.string.ext_log_copied, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.ext_log_copy)) }
                TextButton(
                    onClick = { ExtensionDiagnostics.clear() },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.ext_log_clear)) }
            }
        },
    )
}

/** The substring the "could not be loaded" focus filter matches. */
private const val LOG_UNLOADED_FOCUS = "could not be loaded"

@Composable
private fun InstalledTab(
    installed: List<InstalledPlugin>,
    revision: Int,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onUninstall: (InstalledPlugin) -> Unit,
    onBrowse: () -> Unit,
) {
    if (installed.isEmpty()) {
        EmptyBox(
            title = stringResource(R.string.no_extensions_title),
            hint = stringResource(R.string.no_extensions_hint),
        ) {
            Button(onClick = onBrowse) { Text(stringResource(R.string.tab_browse)) }
        }
        return
    }
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding + 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(installed, key = { it.filePath }) { plugin ->
            // Recomputed whenever the loaded set changes.
            val providerNames = remember(revision, plugin.filePath) {
                Engine.providers().filter { it.sourcePlugin == plugin.filePath }.joinToString(", ") { it.name }
            }
            val loaded = remember(revision, plugin.filePath) { PluginManager.isLoaded(plugin.filePath) }
            val settings = remember(revision, plugin.filePath) { loadedPluginSettings(plugin.filePath) }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PluginIcon(plugin.iconUrl)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = plugin.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "v${plugin.version}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!loaded) {
                            Text(
                                text = stringResource(R.string.plugin_not_loaded),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else if (providerNames.isNotBlank()) {
                            Text(
                                text = providerNames,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (settings != null) {
                        IconButton(onClick = { context.openExtensionSettings(settings) }) {
                            Icon(
                                Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.extension_settings),
                            )
                        }
                    }
                    IconButton(onClick = { onUninstall(plugin) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.uninstall))
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseTab(
    repositories: List<RepositoryData>,
    selectedRepo: String?,
    browse: BrowseState,
    installed: List<InstalledPlugin>,
    busy: Set<String>,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onSelectRepo: (String?) -> Unit,
    onRemoveRepo: (RepositoryData) -> Unit,
    onRetry: () -> Unit,
    onInstall: (RepositoryData, SitePlugin) -> Unit,
    onInstallAll: (RepositoryData, List<SitePlugin>) -> Unit,
    onAddRepo: () -> Unit,
    keyOf: (RepositoryData, SitePlugin) -> String,
) {
    if (repositories.isEmpty()) {
        EmptyBox(
            title = stringResource(R.string.no_repos_title),
            hint = stringResource(R.string.no_repos_hint),
        ) {
            Button(onClick = onAddRepo) { Text(stringResource(R.string.add_repository)) }
        }
        return
    }

    val repo = repositories.firstOrNull { it.url == selectedRepo }
    var filter by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(repositories) { r ->
                FilterChip(
                    selected = r.url == selectedRepo,
                    onClick = { onSelectRepo(r.url) },
                    label = { Text(r.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
        }

        if (repo != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.filter_extensions)) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onRemoveRepo(repo) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.remove_repository))
                }
            }
        }

        Box(Modifier.weight(1f)) {
            when (browse) {
                BrowseState.Idle -> Unit

                BrowseState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(44.dp))
                }

                BrowseState.Failed -> ErrorBox(
                    message = stringResource(R.string.repo_load_failed),
                    onRetry = onRetry,
                )

                is BrowseState.Ready -> {
                    val shown = remember(browse, filter) {
                        browse.plugins.filter { filter.isBlank() || it.name.contains(filter, ignoreCase = true) }
                    }
                    if (repo != null) {
                        Column(Modifier.fillMaxSize()) {
                            // Debug builds only: one tap installs every missing or
                            // outdated plugin of this repo.
                            if (BuildConfig.DEBUG) {
                                val installable = remember(browse, installed, busy) {
                                    browse.plugins.count { plugin ->
                                        val local = installed.firstOrNull {
                                            it.repoUrl == repo.url && it.internalName == plugin.internalName
                                        }
                                        (local == null || local.version < plugin.version) &&
                                            keyOf(repo, plugin) !in busy
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 4.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    FilledTonalButton(
                                        onClick = { onInstallAll(repo, browse.plugins) },
                                        enabled = installable > 0,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.install_all_n, installable))
                                    }
                                }
                            }
                            if (shown.isEmpty()) {
                                EmptyBox(title = stringResource(R.string.nothing_found), hint = null)
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 16.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(shown) { plugin ->
                                        val local = installed.firstOrNull {
                                            it.repoUrl == repo.url && it.internalName == plugin.internalName
                                        }
                                        PluginCard(
                                            plugin = plugin,
                                            installedVersion = local?.version,
                                            busy = keyOf(repo, plugin) in busy,
                                            onInstall = { onInstall(repo, plugin) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginCard(
    plugin: SitePlugin,
    installedVersion: Int?,
    busy: Boolean,
    onInstall: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PluginIcon(plugin.iconUrl)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = plugin.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val details = listOfNotNull(
                    "v${plugin.version}",
                    plugin.language?.takeIf { it.isNotBlank() },
                    plugin.tvTypes?.takeIf { it.isNotEmpty() }?.joinToString(", "),
                ).joinToString("  •  ")
                Text(
                    text = details,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                plugin.description?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (plugin.status == 0) {
                    Text(
                        text = stringResource(R.string.plugin_down),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            when {
                busy -> LoadingIndicator(Modifier.size(32.dp))

                installedVersion == null -> FilledTonalButton(onClick = onInstall) {
                    Text(stringResource(R.string.install))
                }

                installedVersion < plugin.version -> Button(onClick = onInstall) {
                    Text(stringResource(R.string.update))
                }

                else -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.installed),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun PluginIcon(iconUrl: String?) {
    // Repositories write "%size%" where the app is meant to put the size it wants.
    val url = iconUrl?.replace("%size%", "128")
    RemoteImage(
        url = url,
        headers = null,
        modifier = Modifier
            .size(44.dp)
            .clip(MaterialTheme.shapes.small),
    )
}
