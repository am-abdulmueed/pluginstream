package com.betapix.pluginstream.util

import android.content.res.Configuration
import android.content.res.Resources
import android.util.DisplayMetrics
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/** The upstream brand that must never be shown in this app's UI. */
private const val UPSTREAM = "cloudstream"

/** Length of the "cloud" part that becomes "plugin"; the "stream" tail is kept as is. */
private const val UPSTREAM_PREFIX_LENGTH = 5

/**
 * Replaces every occurrence of "cloudstream" with "pluginstream", keeping the
 * casing of the original match: "CloudStream" -> "PluginStream",
 * "cloudstream" -> "pluginstream", "CLOUDSTREAM" -> "PLUGINSTREAM" and
 * "cloudStream" -> "pluginStream". The shared "stream" tail is left untouched.
 */
fun String.pluginstreamBranded(): String {
    var index = indexOf(UPSTREAM, 0, ignoreCase = true)
    if (index < 0) return this
    val out = StringBuilder(length + 8)
    var copied = 0
    while (index >= 0) {
        out.append(this, copied, index)
        out.append(brandPrefix(substring(index, index + UPSTREAM_PREFIX_LENGTH)))
        // Only the "cloud" prefix is consumed; the shared "stream" tail is copied
        // from the original string so its casing stays exact.
        copied = index + UPSTREAM_PREFIX_LENGTH
        index = indexOf(UPSTREAM, copied, ignoreCase = true)
    }
    out.append(this, copied, length)
    return out.toString()
}

/** "cloud" keeps its shape: CLOUD -> PLUGIN, Cloud -> Plugin, cloud -> plugin. */
private fun brandPrefix(prefix: String): String = when {
    prefix.none { it.isLowerCase() } -> "PLUGIN"
    prefix.first().isUpperCase() -> "Plugin"
    else -> "plugin"
}

/**
 * A [Resources] view that brands every string it hands out, so the whole UI
 * (Compose `stringResource`, XML `@string`, dialogs and toasts) never shows the
 * upstream name. Everything else is inherited from the wrapped resources, which
 * share the same [AssetManager], so ids and values resolve identically.
 */
class BrandResources(
    base: Resources,
) : Resources(base.assets, base.displayMetrics, base.configuration) {

    // WeakReference avoids a strong value->key reference inside the WeakHashMap cache.
    // Set in init because Resources() invokes updateConfiguration during super().
    private var baseRef: WeakReference<Resources>? = null

    init {
        baseRef = WeakReference(base)
    }

    @Suppress("DEPRECATION")
    override fun updateConfiguration(config: Configuration?, metrics: DisplayMetrics?) {
        super.updateConfiguration(config, metrics)
        baseRef?.get()?.updateConfiguration(config, metrics)
    }

    override fun getText(id: Int): CharSequence {
        val value = super.getText(id)
        return if (value is String) value.pluginstreamBranded() else value
    }

    override fun getString(id: Int): String = super.getString(id).pluginstreamBranded()

    override fun getString(id: Int, vararg formatArgs: Any?): String =
        super.getString(id, *formatArgs).pluginstreamBranded()

    companion object {
        // getResources() is called constantly, so a branded view is built once per
        // underlying Resources and reused until its configuration changes.
        private val cache = WeakHashMap<Resources, Resources>()

        /** Returns a cached branded view of [base] so repeated calls stay cheap. */
        fun of(base: Resources): Resources {
            if (base is BrandResources) return base
            synchronized(cache) {
                val cached = cache[base]
                if (cached != null && cached.configuration == base.configuration) return cached
                return BrandResources(base)
                    .also { cache[base] = it }
            }
        }
    }
}
