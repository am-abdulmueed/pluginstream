package com.betapix.pluginstream.data

import org.json.JSONObject

/**
 * One dialog ad, parsed from the online `ads.json`. Deliberately free of
 * Android and Compose types so the gating decisions below stay unit-testable.
 */
data class DialogAd(
    val enabled: Boolean,
    val badge: String,
    val title: String,
    val message: String,
    val buttonText: String,
    val images: List<String>,
    val showIndicator: Boolean,
    val clickUrl: String,
    val showAfterSeconds: Int,
    val autoCloseSeconds: Int,
    val startDate: String,
    val endDate: String,
    /** [Int.MAX_VALUE] when the config says "no limit". */
    val maxDailyViews: Int,
    val intervalHours: Int,
)

/** The stored impression state the gate compares against. */
internal data class AdGate(
    val lastShowTime: Long,
    val viewsToday: Int,
    val lastViewDate: String?,
)

/** Badge colours as ARGB longs plus whether the label needs dark text. */
internal data class BadgeColors(val gradient: List<Long>, val darkText: Boolean)

private val DATE_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")

/**
 * Reads `dialog_ad` out of the ads config. A missing block, or one without an
 * image, yields null; every other field keeps the JSON default the main app uses.
 */
internal fun parseDialogAd(root: JSONObject): DialogAd? {
    val obj = root.optJSONObject("dialog_ad") ?: return null

    val images = mutableListOf<String>()
    obj.optJSONArray("images")?.let { arr ->
        for (i in 0 until arr.length()) {
            arr.optString(i).takeIf { it.isNotBlank() }?.let(images::add)
        }
    }
    if (images.isEmpty()) {
        obj.optString("image_url").takeIf { it.isNotBlank() }?.let(images::add)
    }

    return DialogAd(
        enabled = obj.optBoolean("enabled", true),
        badge = obj.optString("badge", ""),
        title = obj.optString("title", ""),
        message = obj.optString("message", ""),
        buttonText = obj.optString("button_text", ""),
        images = images,
        showIndicator = obj.optBoolean("show_indicator", true),
        clickUrl = obj.optString("click_url", ""),
        showAfterSeconds = obj.optInt("show_after_seconds", 0),
        autoCloseSeconds = obj.optInt("auto_close_seconds", 0),
        startDate = obj.optString("start_date", ""),
        endDate = obj.optString("end_date", ""),
        maxDailyViews = parseMaxDailyViews(obj.opt("max_daily_views")),
        intervalHours = obj.optInt("interval_hours", 0),
    )
}

/** `"no limit"` becomes [Int.MAX_VALUE]; an absent or invalid value becomes 0. */
internal fun parseMaxDailyViews(raw: Any?): Int =
    if (raw?.toString()?.trim()?.lowercase() == "no limit") Int.MAX_VALUE
    else (raw as? Number)?.toInt() ?: 0

/** Every field the dialog needs to render an actionable ad. */
internal fun DialogAd.hasValidFields(): Boolean =
    enabled &&
        title.isNotBlank() &&
        message.isNotBlank() &&
        buttonText.isNotBlank() &&
        images.isNotEmpty() &&
        clickUrl.isNotBlank() &&
        showAfterSeconds > 0 &&
        autoCloseSeconds > 0

/**
 * The ad shows only between [startDate] and [endDate] (both inclusive, ISO
 * `yyyy-MM-dd`). A blank or malformed bound is ignored, exactly like the main
 * app, so a config without dates is always in window.
 */
internal fun isWithinDateWindow(today: String, startDate: String, endDate: String): Boolean {
    if (!DATE_RE.matches(today)) return true
    val start = startDate.trim()
    val end = endDate.trim()
    if (DATE_RE.matches(start) && today < start) return false
    if (DATE_RE.matches(end) && today > end) return false
    return true
}

/** Impressions counted against today only; a new day starts at zero. */
internal fun viewsShownToday(gate: AdGate, today: String): Int =
    if (gate.lastViewDate == today) gate.viewsToday else 0

/**
 * The full gate: valid fields, inside the date window, under the daily cap and
 * past the interval since the last display.
 */
internal fun shouldShowAd(ad: DialogAd, gate: AdGate, today: String, now: Long): Boolean {
    if (!ad.hasValidFields()) return false
    if (!isWithinDateWindow(today, ad.startDate, ad.endDate)) return false
    if (viewsShownToday(gate, today) >= ad.maxDailyViews) return false
    if (gate.lastShowTime != 0L && now - gate.lastShowTime < ad.intervalHours * 3_600_000L) {
        return false
    }
    return true
}

/** Badge gradient chosen by label text, mirroring the drawables the main app uses. */
internal fun badgeColors(badge: String): BadgeColors = when (badge.trim().lowercase()) {
    "sponsored" -> BadgeColors(listOf(0xFF42A5F5, 0xFF1565C0), darkText = false)
    "promotion" -> BadgeColors(listOf(0xFF66BB6A, 0xFF2E7D32), darkText = false)
    "hot offer", "hot" -> BadgeColors(listOf(0xFFFFA726, 0xFFEF6C00), darkText = false)
    "exclusive" -> BadgeColors(listOf(0xFFAB47BC, 0xFF6A1B9A), darkText = false)
    "announcement", "new feature", "update" ->
        BadgeColors(listOf(0xFF26C6DA, 0xFF00838F), darkText = false)
    "premium", "vip" -> BadgeColors(listOf(0xFFFFD54F, 0xFFF9A825), darkText = true)
    else -> BadgeColors(listOf(0xFFEF5350, 0xFFC62828), darkText = false)
}
