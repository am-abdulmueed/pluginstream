package com.betapix.pluginstream.ui.games

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State for the games screen: the catalog read from assets on first show, and
 * the saved keys kept in [GamesStore]. Nothing here touches the network - the
 * bundled list is the only source.
 */
class GamesViewModel(application: Application) : AndroidViewModel(application) {
    private val _games = MutableStateFlow<List<Game>>(emptyList())
    val games: StateFlow<List<Game>> = _games.asStateFlow()

    private val _saved = MutableStateFlow<Set<String>>(emptySet())
    val saved: StateFlow<Set<String>> = _saved.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        viewModelScope.launch {
            val context = getApplication<Application>()
            _saved.value = GamesStore.current(context)
            // Parsing ~3000 entries is off the main thread so the screen never stutters.
            _games.value = withContext(Dispatchers.IO) { GamesCatalog.load(context) }
            _loading.value = false
        }
    }

    /** Adds [game] to the saved shelf, or removes it when already saved. */
    fun toggleSaved(game: Game) {
        val context = getApplication<Application>()
        GamesStore.toggle(context, game.key)
        _saved.value = GamesStore.current(context)
    }
}
