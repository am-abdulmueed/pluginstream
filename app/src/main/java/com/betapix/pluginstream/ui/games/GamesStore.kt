package com.betapix.pluginstream.ui.games

import android.content.Context
import com.lagradost.cloudstream3.utils.DataStore.getKey
import com.lagradost.cloudstream3.utils.DataStore.setKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The saved games, stored as a list of game keys under the engine's DataStore
 * so they survive restarts next to everything else. A key is a game's play URL
 * (falling back to its title), the same identity the grid uses.
 */
object GamesStore {
    private const val STORE_KEY = "games_saved_urls"

    private val _saved = MutableStateFlow<Set<String>?>(null)

    /** Null until [current] has read the stored set. */
    val saved: StateFlow<Set<String>?> = _saved.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun current(context: Context): Set<String> {
        _saved.value?.let { return it }
        val stored = context.getKey<List<String>>(STORE_KEY).orEmpty().toSet()
        _saved.value = stored
        return stored
    }

    fun isSaved(context: Context, key: String): Boolean = key in current(context)

    /** Adds or removes [key]; returns true when it is saved afterwards. */
    fun toggle(context: Context, key: String): Boolean {
        val next = current(context).toMutableSet().apply {
            if (!add(key)) remove(key)
        }
        _saved.value = next
        // Publishing is synchronous; only the write leaves the main thread.
        scope.launch { context.setKey(STORE_KEY, next.toList()) }
        return key in next
    }
}
