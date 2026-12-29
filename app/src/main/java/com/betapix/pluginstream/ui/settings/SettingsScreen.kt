package com.betapix.pluginstream.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.betapix.pluginstream.BuildConfig
import com.betapix.pluginstream.R
import com.betapix.pluginstream.data.AppPrefs
import com.betapix.pluginstream.ui.theme.ThemeViewModel

/**
 * Settings root: an identity card over a grid of category tiles. Every tile
 * opens its own page that holds only its settings; the pages live next to this
 * file. The clusters still decide the tile order.
 */
@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    onOpenCategory: (SettingsCategory) -> Unit,
) {
    CenteredListBox { gutter ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = gutter,
                end = gutter,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "hero") {
                SettingsHero()
            }
            items(settingsCategories(), key = { it.id }) { category ->
                SettingsTile(
                    icon = categoryIcon(category),
                    title = stringResource(categoryTitle(category)),
                    summary = stringResource(categorySummary(category)),
                    onClick = { onOpenCategory(category) },
                )
            }
        }
    }
}

/** The category tiles in display order; manga drops out while its section is off. */
private fun settingsCategories(): List<SettingsCategory> =
    SettingsCategory.clusters.flatten().filter {
        AppPrefs.MANGA_ENABLED || it != SettingsCategory.MANGA
    }

/** The identity card: the app name and version on a two-tone wash. */
@Composable
private fun SettingsHero() {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.tertiaryContainer,
                        ),
                    ),
                )
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

/** One category page; the host route passes the callbacks the manga rows need. */
@Composable
fun SettingsCategoryScreen(
    category: SettingsCategory,
    themeViewModel: ThemeViewModel,
    onBack: () -> Unit,
    onOpenColors: () -> Unit,
    onOpenAppIcon: () -> Unit,
    onOpenMangaExtensions: () -> Unit,
    onOpenMangaStores: () -> Unit,
    onOpenMangaDownloads: () -> Unit,
    onMangaSectionChanged: (Boolean) -> Unit,
) {
    when (category) {
        SettingsCategory.ACCOUNT -> AccountSettingsPage(onBack = onBack)
        SettingsCategory.APPEARANCE -> AppearanceSettingsPage(
            themeViewModel = themeViewModel,
            onOpenColors = onOpenColors,
            onOpenAppIcon = onOpenAppIcon,
            onBack = onBack,
        )
        SettingsCategory.PLAYER -> PlayerSettingsPage(onBack = onBack)
        SettingsCategory.DOWNLOADS -> DownloadsSettingsPage(onBack = onBack)
        SettingsCategory.PRIVACY -> PrivacySettingsPage(onBack = onBack)
        SettingsCategory.STATISTICS -> StatisticsSettingsPage(onBack = onBack)
        SettingsCategory.EXTENSIONS -> ExtensionsSettingsPage(onBack = onBack)
        SettingsCategory.MANGA -> MangaSettingsPage(
            onBack = onBack,
            onOpenMangaExtensions = onOpenMangaExtensions,
            onOpenMangaStores = onOpenMangaStores,
            onOpenMangaDownloads = onOpenMangaDownloads,
            onMangaSectionChanged = onMangaSectionChanged,
        )
        SettingsCategory.ABOUT -> AboutSettingsPage(onBack = onBack)
    }
}

@StringRes
private fun categoryTitle(category: SettingsCategory): Int = when (category) {
    SettingsCategory.ACCOUNT -> R.string.settings_account
    SettingsCategory.APPEARANCE -> R.string.settings_appearance
    SettingsCategory.PLAYER -> R.string.settings_cat_player
    SettingsCategory.DOWNLOADS -> R.string.settings_downloads
    SettingsCategory.PRIVACY -> R.string.settings_privacy_history
    SettingsCategory.STATISTICS -> R.string.settings_cat_statistics
    SettingsCategory.EXTENSIONS -> R.string.nav_extensions
    SettingsCategory.MANGA -> R.string.settings_manga
    SettingsCategory.ABOUT -> R.string.settings_about
}

@StringRes
private fun categorySummary(category: SettingsCategory): Int = when (category) {
    SettingsCategory.ACCOUNT -> R.string.settings_cat_account_summary
    SettingsCategory.APPEARANCE -> R.string.settings_cat_appearance_summary
    SettingsCategory.PLAYER -> R.string.settings_cat_player_summary
    SettingsCategory.DOWNLOADS -> R.string.settings_cat_downloads_summary
    SettingsCategory.PRIVACY -> R.string.settings_cat_privacy_summary
    SettingsCategory.STATISTICS -> R.string.settings_cat_statistics_summary
    SettingsCategory.EXTENSIONS -> R.string.settings_cat_extensions_summary
    SettingsCategory.MANGA -> R.string.settings_cat_manga_summary
    SettingsCategory.ABOUT -> R.string.settings_cat_about_summary
}

private fun categoryIcon(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.ACCOUNT -> Icons.Rounded.Person
    SettingsCategory.APPEARANCE -> Icons.Rounded.Palette
    SettingsCategory.PLAYER -> Icons.Rounded.PlayCircle
    SettingsCategory.DOWNLOADS -> Icons.Rounded.Download
    SettingsCategory.PRIVACY -> Icons.Rounded.History
    SettingsCategory.STATISTICS -> Icons.Rounded.BarChart
    SettingsCategory.EXTENSIONS -> Icons.Rounded.Extension
    SettingsCategory.MANGA -> Icons.Rounded.AutoStories
    SettingsCategory.ABOUT -> Icons.Rounded.Info
}
