package com.betapix.pluginstream.data

import android.content.Context
import android.util.Log
import com.lagradost.cloudstream3.USER_AGENT
import com.lagradost.cloudstream3.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fetches the online ad config and decides whether the dialog should be shown
 * now. Every failure is silent: a start must never wait on, or complain about,
 * the network. At most one ad per process, like the main app's session flag.
 */
object AdManager {
    private const val TAG = "AdManager"
    private const val ADS_URL = "https://cdn.jsdelivr.net/gh/am-abdulmueed/ads-json@main/ads.json"

    @Volatile
    private var shownThisSession = false

    /** The ad to display, or null when disabled, gated, or unreachable. */
    suspend fun load(context: Context): DialogAd? = withContext(Dispatchers.IO) {
        if (shownThisSession) return@withContext null
        // The setup wizard owns the first launch; no ad before it is finished.
        if (!AppPrefs.setupDone(context)) return@withContext null

        val ad = try {
            fetch()
        } catch (t: Throwable) {
            Log.d(TAG, "no dialog: ${t.message}")
            return@withContext null
        } ?: return@withContext null

        val gate = AdGate(
            lastShowTime = AppPrefs.lastDialogAdShowTime(context),
            viewsToday = AppPrefs.dialogAdViewsToday(context),
            lastViewDate = AppPrefs.dialogAdLastViewDate(context),
        )
        if (!shouldShowAd(ad, gate, today(), System.currentTimeMillis())) {
            Log.d(TAG, "no dialog: gated")
            return@withContext null
        }
        ad
    }

    /** Records the impression; called the moment the dialog becomes visible. */
    fun markShown(context: Context) {
        shownThisSession = true
        val today = today()
        val views = viewsShownToday(
            AdGate(
                lastShowTime = AppPrefs.lastDialogAdShowTime(context),
                viewsToday = AppPrefs.dialogAdViewsToday(context),
                lastViewDate = AppPrefs.dialogAdLastViewDate(context),
            ),
            today,
        )
        AppPrefs.setDialogAdLastViewDate(context, today)
        AppPrefs.setDialogAdShowTime(context, System.currentTimeMillis())
        AppPrefs.setDialogAdViewsToday(context, views + 1)
    }

    private fun fetch(): DialogAd? {
        val request = Request.Builder()
            .url(ADS_URL)
            .header("User-Agent", USER_AGENT)
            .build()
        val response = app.baseClient.newCall(request).execute()
        response.use {
            if (!it.isSuccessful) throw Exception("HTTP ${it.code}")
            val body = it.body?.string() ?: throw Exception("empty response")
            return parseDialogAd(JSONObject(body))
        }
    }

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
}
