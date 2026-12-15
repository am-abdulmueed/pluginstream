package com.lagradost.cloudstream3.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.R

object AppIcons {
    data class Option(
        val id: String,
        val label: Int,
        val alias: String,
    )

    private val preferenceKey: Int = R.string.app_icon_key

    val options = listOf(
        Option(DEFAULT_ID, R.string.app_icon_default, "com.lagradost.cloudstream3.LauncherDefault"),
        Option("1", R.string.app_icon_alternative_1, "com.lagradost.cloudstream3.LauncherIcon1"),
        Option("2", R.string.app_icon_alternative_2, "com.lagradost.cloudstream3.LauncherIcon2"),
        Option("3", R.string.app_icon_alternative_3, "com.lagradost.cloudstream3.LauncherIcon3"),
    )

    fun selected(context: Context): String {
        val saved = PreferenceManager.getDefaultSharedPreferences(context)
            .getString(context.getString(preferenceKey), null)
        return options.firstOrNull { it.id == saved }?.id ?: DEFAULT_ID
    }

    fun optionFor(id: String): Option =
        options.firstOrNull { it.id == id } ?: options.first()

    fun applyStored(context: Context) {
        apply(context, selected(context))
    }

    fun apply(context: Context, id: String) {
        val selected = requireNotNull(options.firstOrNull { it.id == id }) {
            "Unknown launcher icon id: $id"
        }
        val packageManager = context.packageManager
        setEnabled(context, packageManager, selected.alias, true)
        options
            .filterNot { it.id == selected.id }
            .forEach { option -> setEnabled(context, packageManager, option.alias, false) }

        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putString(context.getString(preferenceKey), selected.id)
        }
    }

    private fun setEnabled(
        context: Context,
        packageManager: PackageManager,
        alias: String,
        enabled: Boolean,
    ) {
        packageManager.setComponentEnabledSetting(
            ComponentName(context.packageName, alias),
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }

    private const val DEFAULT_ID = "pluginstream"
}
