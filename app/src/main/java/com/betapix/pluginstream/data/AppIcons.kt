package com.betapix.pluginstream.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.betapix.pluginstream.R

/** The launcher icons the Appearance setting can switch between. */
object AppIcons {
    data class Option(
        val id: String,
        @DrawableRes val previewRes: Int,
        /** The activity-alias in the manifest that carries this icon. */
        val alias: String,
        /** A raster layer drawn behind [previewRes] when it only holds the foreground. */
        @DrawableRes val previewBackground: Int? = null,
        /** A solid colour drawn behind [previewRes] when its background is a <shape> layer. */
        val previewColor: Int? = null,
    )

    const val DEFAULT = "default"

    /** The icon a fresh install (or a removed choice) falls back to. */
    const val DEFAULT_ID = DEFAULT

    // Preview art must be a raster (webp/png): painterResource cannot render a
    // <shape> or <adaptive-icon> XML, so a non-raster preview would crash the
    // picker. The 5/6 launcher icons also live as mipmap-anydpi <adaptive-icon>
    // XMLs, which shadow the mipmap PNGs, so the preview borrows the raster
    // foreground drawable and draws the missing background as a solid colour.
    val options = listOf(
        Option(
            id = DEFAULT,
            previewRes = R.mipmap.ic_launcher_foreground,
            alias = ".LauncherDefault",
            previewBackground = R.mipmap.ic_launcher_background,
        ),
        Option(
            id = "5",
            previewRes = R.drawable.ic_launcher_fg_5,
            alias = ".LauncherIcon5",
            previewColor = 0xFF000000.toInt(),
        ),
        Option(
            id = "6",
            previewRes = R.drawable.ic_launcher_fg_6,
            alias = ".LauncherIcon6",
            previewColor = 0xFFFFFFFF.toInt(),
        ),
    )

    /**
     * Keeps the enabled alias in sync with the saved icon. Also fills in the
     * default on a fresh install and after an update, so the launcher and the
     * picker can never disagree.
     */
    fun applyStored(context: Context) {
        val saved = AppPrefs.appIcon(context)
        val id = resolve(saved)
        if (id != saved) AppPrefs.setAppIcon(context, id)
        apply(context, id)
    }

    /** A saved id whose icon was removed maps to the default icon. */
    internal fun resolve(saved: String?): String =
        saved?.takeIf { id -> options.any { it.id == id } } ?: DEFAULT_ID

    /**
     * Enables the chosen alias before disabling the others, so the launcher
     * never sees a moment with no entry and drops the shortcut. DONT_KILL_APP
     * keeps the running screen alive; some launchers refresh on their next
     * draw, not instantly.
     */
    fun apply(context: Context, id: String) {
        val chosen = options.firstOrNull { it.id == id } ?: return
        setEnabled(context, chosen.alias, true)
        options.forEach { option ->
            if (option.id != id) setEnabled(context, option.alias, false)
        }
    }

    private fun setEnabled(context: Context, alias: String, enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, context.packageName + alias),
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }
}
