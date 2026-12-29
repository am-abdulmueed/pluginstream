package com.betapix.pluginstream.ui.ads

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.betapix.pluginstream.data.AdManager
import com.betapix.pluginstream.data.DialogAd
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Loads the online ad once per process and holds the one to show. The dialog
 * appears [DialogAd.showAfterSeconds] after a config is accepted, matching the
 * main app's delayed popup.
 */
class AdViewModel(application: Application) : AndroidViewModel(application) {
    var ad by mutableStateOf<DialogAd?>(null)
        private set

    init {
        viewModelScope.launch {
            val loaded = AdManager.load(getApplication()) ?: return@launch
            delay(loaded.showAfterSeconds * 1000L)
            AdManager.markShown(getApplication())
            ad = loaded
        }
    }

    fun dismiss() {
        ad = null
    }
}
