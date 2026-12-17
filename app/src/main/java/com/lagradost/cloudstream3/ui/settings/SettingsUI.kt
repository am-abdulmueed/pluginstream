package com.lagradost.cloudstream3.ui.settings

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import androidx.preference.SeekBarPreference
import com.lagradost.cloudstream3.CloudStreamApp.Companion.getActivity
import com.lagradost.cloudstream3.MainActivity
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.SearchQuality
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.ui.BasePreferenceFragmentCompat
import com.lagradost.cloudstream3.ui.clear
import com.lagradost.cloudstream3.ui.home.HomeChildItemAdapter
import com.lagradost.cloudstream3.ui.home.ParentItemAdapter
import com.lagradost.cloudstream3.ui.search.SearchAdapter
import com.lagradost.cloudstream3.ui.search.SearchResultBuilder
import com.lagradost.cloudstream3.ui.settings.Globals.EMULATOR
import com.lagradost.cloudstream3.ui.settings.Globals.PHONE
import com.lagradost.cloudstream3.ui.settings.Globals.updateTv
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.getPref
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.hideOn
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.setPaddingBottom
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.setToolBarScrollFlags
import com.lagradost.cloudstream3.ui.settings.SettingsFragment.Companion.setUpToolbar
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showBottomDialog
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showDialog
import com.lagradost.cloudstream3.utils.SingleSelectionHelper.showMultiDialog
import com.lagradost.cloudstream3.utils.UIHelper.hideKeyboard
import com.lagradost.cloudstream3.utils.UIHelper.toPx

class SettingsUI : BasePreferenceFragmentCompat() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setUpToolbar(R.string.category_ui)
        setPaddingBottom()
        setToolBarScrollFlags()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        hideKeyboard()
        setPreferencesFromResource(R.xml.settings_ui, rootKey)
        val settingsManager = PreferenceManager.getDefaultSharedPreferences(requireContext())

        getPref(R.string.app_icon_key)?.apply {
            summary = getString(AppIcons.optionFor(AppIcons.selected(requireContext())).label)
            setOnPreferenceClickListener {
                val context = requireContext()
                activity?.showAppIconPickerDialog(
                    selectedId = AppIcons.selected(context),
                    title = getString(R.string.app_icon_settings),
                ) { selectedOption ->
                    AppIcons.apply(context, selectedOption.id)
                    summary = getString(selectedOption.label)
                }
                true
            }
        }

        (getPref(R.string.overscan_key)?.hideOn(PHONE or EMULATOR) as? SeekBarPreference)?.setOnPreferenceChangeListener { pref, newValue ->
            val padding = (newValue as? Int)?.toPx ?: return@setOnPreferenceChangeListener true
            (pref.context.getActivity() as? MainActivity)?.binding?.homeRoot?.setPadding(padding, padding, padding, padding)
            return@setOnPreferenceChangeListener true
        }

        getPref(R.string.bottom_title_key)?.setOnPreferenceChangeListener { _, _ ->
            HomeChildItemAdapter.sharedPool.clear()
            ParentItemAdapter.sharedPool.clear()
            SearchAdapter.sharedPool.clear()
            true
        }

        getPref(R.string.poster_size_key)?.setOnPreferenceChangeListener { _, newValue ->
            HomeChildItemAdapter.sharedPool.clear()
            ParentItemAdapter.sharedPool.clear()
            SearchAdapter.sharedPool.clear()
            context?.let { HomeChildItemAdapter.updatePosterSize(it, newValue as? Int) }
            true
        }

        getPref(R.string.poster_ui_key)?.setOnPreferenceClickListener {
            val prefNames = resources.getStringArray(R.array.poster_ui_options)
            val keys = resources.getStringArray(R.array.poster_ui_options_values)
            val prefValues = keys.map {
                settingsManager.getBoolean(it, true)
            }.mapIndexedNotNull { index, b ->
                if (b) {
                    index
                } else null
            }

            activity?.showMultiDialog(
                prefNames.toList(),
                prefValues,
                getString(R.string.poster_ui_settings),
                {}
            ) { list ->
                settingsManager.edit {
                    for ((i, key) in keys.withIndex()) {
                        putBoolean(key, list.contains(i))
                    }
                }
                SearchResultBuilder.updateCache(it.context)
            }

            return@setOnPreferenceClickListener true
        }

/*        getPref(R.string.app_layout_key)?.setOnPreferenceClickListener {
            val prefNames = resources.getStringArray(R.array.app_layout)
            val prefValues = resources.getIntArray(R.array.app_layout_values)

            val currentLayout =
                settingsManager.getInt(getString(R.string.app_layout_key), -1)

            activity?.showBottomDialog(
                items = prefNames.toList(),
                selectedIndex = prefValues.indexOf(currentLayout),
                name = getString(R.string.app_layout),
                showApply = true,
                dismissCallback = {},
                callback = {
                    try {
                        settingsManager.edit {
                            putInt(getString(R.string.app_layout_key), prefValues[it])
                        }
                        context?.updateTv()
                        activity?.recreate()
                    } catch (e: Exception) {
                        logError(e)
                    }
                }
            )
            return@setOnPreferenceClickListener true
        }*/

        getPref(R.string.app_theme_key)?.setOnPreferenceClickListener {
            val prefNames = resources.getStringArray(R.array.themes_names).toMutableList()
            val prefValues = resources.getStringArray(R.array.themes_names_values).toMutableList()
            val removeIncompatible = { text: String ->
                val toRemove = prefValues
                    .mapIndexed { idx, s -> if (s.startsWith(text)) idx else null }
                    .filterNotNull()
                var offset = 0
                toRemove.forEach { idx ->
                    prefNames.removeAt(idx - offset)
                    prefValues.removeAt(idx - offset)
                    offset += 1
                }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) { // remove monet on android 11 and less
                removeIncompatible("Monet")
            }

            val currentLayout =
                settingsManager.getString(getString(R.string.app_theme_key), prefValues.first())

            val themeIcons = prefValues.map { createThemePreviewSwatch(requireContext(), it) }

            activity?.showBottomDialog(
                items = prefNames.toList(),
                selectedIndex = prefValues.indexOf(currentLayout),
                name = getString(R.string.app_theme_settings),
                showApply = true,
                dismissCallback = {},
                itemIcons = themeIcons,
                itemLayout = R.layout.sort_bottom_single_choice_icon,
                callback = {
                    try {
                        settingsManager.edit {
                            putString(getString(R.string.app_theme_key), prefValues[it])
                        }
                        activity?.recreate()
                    } catch (e: Exception) {
                        logError(e)
                    }
                }
            )
            return@setOnPreferenceClickListener true
        }
        getPref(R.string.system_light_theme_key)?.setOnPreferenceClickListener {
            val prefNames = resources.getStringArray(R.array.system_light_theme_names).toList()
            val prefValues = resources.getStringArray(R.array.system_light_theme_values).toList()
            val currentLight = settingsManager.getString(
                getString(R.string.system_light_theme_key),
                prefValues.first() // default: Almond
            )

            activity?.showDialog(
                prefNames,
                prefValues.indexOf(currentLight).coerceAtLeast(0),
                getString(R.string.system_light_theme_title),
                true,
                {}
            ) { selectedIndex ->
                try {
                    settingsManager.edit {
                        putString(getString(R.string.system_light_theme_key), prefValues[selectedIndex])
                    }
                    activity?.recreate()
                } catch (e: Exception) {
                    logError(e)
                }
            }
            return@setOnPreferenceClickListener true
        }
        getPref(R.string.pref_filter_search_quality_key)?.setOnPreferenceClickListener {
            val names = enumValues<SearchQuality>().sorted().map { it.name }
            val currentList = settingsManager.getStringSet(
                getString(R.string.pref_filter_search_quality_key),
                setOf()
            )?.map {
                it.toInt()
            } ?: listOf()

            activity?.showMultiDialog(
                names,
                currentList,
                getString(R.string.pref_filter_search_quality),
                {}
            ) { selectedList ->
                settingsManager.edit {
                    putStringSet(
                        getString(R.string.pref_filter_search_quality_key),
                        selectedList.map { it.toString() }.toMutableSet()
                    )
                }
            }

            return@setOnPreferenceClickListener true
        }

        getPref(R.string.tv_layout_clock_key)?.hideOn(PHONE or EMULATOR)
        getPref(R.string.confirm_exit_key)?.setOnPreferenceClickListener {
            val prefNames = resources.getStringArray(R.array.confirm_exit)
            val prefValues = resources.getIntArray(R.array.confirm_exit_values)
            val confirmExit = settingsManager.getInt(getString(R.string.confirm_exit_key), -1)

            activity?.showBottomDialog(
                items = prefNames.toList(),
                selectedIndex = prefValues.indexOf(confirmExit),
                name = getString(R.string.confirm_before_exiting_title),
                showApply = true,
                dismissCallback = {},
                callback = { selectedOption ->
                    settingsManager.edit {
                        putInt(getString(R.string.confirm_exit_key), prefValues[selectedOption])
                    }
                }
            )
            return@setOnPreferenceClickListener true
        }
    }

    /** Builds a small dual-color circle previewing a theme: outer = background/surface, inner dot = baked primary accent. */
    private fun createThemePreviewSwatch(context: Context, themeKey: String): Drawable {
        val density = context.resources.displayMetrics.density
        val sizePx = (24 * density).toInt()
        val strokePx = (1.5f * density).toInt().coerceAtLeast(1)
        val insetPx = (sizePx * 0.30f).toInt()

        val (bgColor, accentColor, strokeColor) = when (themeKey) {
            "Amoled" -> Triple(Color.parseColor("#000000"), Color.parseColor("#B39DDB"), Color.parseColor("#2A2830"))
            "Dark" -> Triple(Color.parseColor("#121212"), Color.parseColor("#B39DDB"), Color.parseColor("#4E444B"))
            "GlassDark" -> Triple(Color.parseColor("#0B0B12"), Color.parseColor("#A78BFA"), Color.parseColor("#2E2E45"))
            "HighContrast" -> Triple(Color.parseColor("#000000"), Color.parseColor("#FFD600"), Color.parseColor("#666666"))
            "Terminal" -> Triple(Color.parseColor("#050A06"), Color.parseColor("#39FF14"), Color.parseColor("#1B4323"))
            "Monochrome" -> Triple(Color.parseColor("#101010"), Color.parseColor("#E5E5E5"), Color.parseColor("#3A3A3A"))
            "Nord" -> Triple(Color.parseColor("#2E3440"), Color.parseColor("#88C0D0"), Color.parseColor("#4C566A"))
            "TokyoNight" -> Triple(Color.parseColor("#1A1B26"), Color.parseColor("#7AA2F7"), Color.parseColor("#3B4261"))
            "Sepia" -> Triple(Color.parseColor("#F4ECD8"), Color.parseColor("#8C6B3F"), Color.parseColor("#D6C8AA"))
            "Almond" -> Triple(Color.parseColor("#F2E9D8"), Color.parseColor("#8A623D"), Color.parseColor("#A08D73"))
            "Light" -> Triple(Color.parseColor("#FFFFFF"), Color.parseColor("#2563EB"), Color.parseColor("#DEE2E6"))
            "Monet" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Triple(
                    androidx.core.content.ContextCompat.getColor(context, android.R.color.system_neutral1_800),
                    androidx.core.content.ContextCompat.getColor(context, android.R.color.system_accent1_200),
                    androidx.core.content.ContextCompat.getColor(context, android.R.color.system_neutral1_500)
                )
            } else {
                Triple(Color.parseColor("#121212"), Color.parseColor("#B39DDB"), Color.parseColor("#4E444B"))
            }
            "System" -> Triple(Color.parseColor("#121212"), Color.parseColor("#F2E9D8"), Color.parseColor("#6E6878"))
            else -> Triple(Color.parseColor("#000000"), Color.parseColor("#B39DDB"), Color.parseColor("#2A2830"))
        }

        val outerCircle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            setStroke(strokePx, strokeColor)
        }
        val innerDot = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accentColor)
        }

        return LayerDrawable(arrayOf(outerCircle, innerDot)).apply {
            setLayerInset(1, insetPx, insetPx, insetPx, insetPx)
            setBounds(0, 0, sizePx, sizePx)
        }
    }
}