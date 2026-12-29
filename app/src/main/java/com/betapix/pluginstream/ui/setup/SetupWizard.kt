package com.betapix.pluginstream.ui.setup

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.betapix.pluginstream.R
import com.betapix.pluginstream.data.AppPrefs
import com.betapix.pluginstream.data.DownloadLocations
import com.betapix.pluginstream.ui.components.bouncySpring
import com.betapix.pluginstream.ui.theme.APP_PALETTES
import com.betapix.pluginstream.ui.theme.DYNAMIC_PALETTE_ID
import com.betapix.pluginstream.ui.theme.ThemeViewModel

/**
 * The three first-run choices: language, accent color, download folder. The
 * color is saved as it is picked (ThemeViewModel); language and the "done"
 * flag are committed by [onFinish], which lets MainActivity swap to the app.
 */
@Composable
fun SetupWizard(
    themeViewModel: ThemeViewModel,
    onFinish: (languageTag: String) -> Unit,
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var language by rememberSaveable { mutableStateOf(AppPrefs.appLanguage(context)) }
    var downloadLocation by remember { mutableStateOf(DownloadLocations.readableLocation(context)) }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (DownloadLocations.adoptTree(context, uri)) {
            downloadLocation = DownloadLocations.readableLocation(context)
        } else {
            Toast.makeText(context, R.string.download_folder_invalid, Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        // The wizard keeps a readable column on tablets but never grows past the
        // phone width, so every step stays one glance wide.
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(32.dp))
            SetupHeader()

            Spacer(Modifier.height(28.dp))
            StepProgress(current = step, total = 3)

            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.setup_step_format, step + 1, 3),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(stepTitles[step]),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(stepSummaries[step]),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(20.dp))
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    (
                        slideInHorizontally(tween(300)) { width -> if (forward) width / 4 else -width / 4 } +
                            fadeIn(tween(300))
                        ) togetherWith (
                        slideOutHorizontally(tween(300)) { width -> if (forward) -width / 4 else width / 4 } +
                            fadeOut(tween(200))
                        )
                },
                contentAlignment = Alignment.TopStart,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "setupStep",
            ) { current ->
                when (current) {
                    0 -> LanguageStep(language) { language = it }
                    1 -> ColorStep(themeViewModel)
                    else -> FolderStep(
                        location = downloadLocation,
                        isCustom = AppPrefs.downloadTreeUri(context) != null,
                        onPick = { pickFolder.launch(null) },
                        onReset = {
                            AppPrefs.setDownloadTreeUri(context, null)
                            downloadLocation = DownloadLocations.readableLocation(context)
                        },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(visible = step > 0) {
                    TextButton(
                        onClick = { step-- },
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Text(stringResource(R.string.back))
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { if (step < 2) step++ else onFinish(language) },
                    shape = MaterialTheme.shapes.large,
                ) {
                    Text(stringResource(if (step < 2) R.string.setup_next else R.string.setup_start))
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = if (step < 2) {
                            Icons.AutoMirrored.Rounded.ArrowForward
                        } else {
                            Icons.Rounded.Check
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private val stepTitles = intArrayOf(
    R.string.setup_language_title,
    R.string.setup_color_title,
    R.string.setup_folder_title,
)

private val stepSummaries = intArrayOf(
    R.string.setup_language_summary,
    R.string.setup_color_summary,
    R.string.setup_folder_summary,
)

@Composable
private fun SetupHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                // Foreground is the full 108dp adaptive layer; scale 1.5x shows the 72dp visible window
                modifier = Modifier.size(56.dp).scale(1.5f),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = "PluginStream",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.setup_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A rounded progress rail: every visited step fills in the theme's primary. */
@Composable
private fun StepProgress(current: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(total) { index ->
            val active = index <= current
            val color by animateColorAsState(
                targetValue = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                animationSpec = tween(300),
                label = "stepProgress",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun LanguageStep(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LanguageOption(
            label = stringResource(R.string.setup_language_system),
            selected = selected == AppPrefs.LANGUAGE_SYSTEM,
            onClick = { onSelect(AppPrefs.LANGUAGE_SYSTEM) },
        )
        LanguageOption(
            label = stringResource(R.string.setup_language_english),
            selected = selected == "en",
            onClick = { onSelect("en") },
        )
        LanguageOption(
            label = stringResource(R.string.setup_language_arabic),
            selected = selected == "ar",
            onClick = { onSelect("ar") },
        )
    }
}

/**
 * A full-width rounded card. The chosen language takes the theme's primary,
 * exactly like a selected settings row; the others stay on a neutral surface.
 */
@Composable
private fun LanguageOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.large
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = bouncySpring(),
        label = "languageContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = bouncySpring(),
        label = "languageContent",
    )
    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            AnimatedVisibility(visible = selected) {
                Icon(Icons.Rounded.Check, contentDescription = null)
            }
        }
    }
}

@Composable
private fun ColorStep(themeViewModel: ThemeViewModel) {
    val selectedName = APP_PALETTES.firstOrNull { it.id == themeViewModel.palette }?.name
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                FilterChip(
                    selected = themeViewModel.palette == DYNAMIC_PALETTE_ID,
                    onClick = { themeViewModel.updatePalette(DYNAMIC_PALETTE_ID) },
                    label = { Text(stringResource(R.string.palette_wallpaper)) },
                )
            }
            items(APP_PALETTES) { palette ->
                PaletteSwatch(
                    primary = palette.seedPrimary,
                    tertiary = palette.seedTertiary,
                    selected = themeViewModel.palette == palette.id,
                    onClick = { themeViewModel.updatePalette(palette.id) },
                )
            }
        }
        Text(
            text = selectedName ?: stringResource(R.string.palette_wallpaper),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A gradient circle that pops when picked and carries the theme's check. */
@Composable
private fun PaletteSwatch(
    primary: Color,
    tertiary: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.86f,
        animationSpec = bouncySpring(),
        label = "paletteScale",
    )
    Box(
        modifier = Modifier
            .size(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(primary, tertiary)))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun FolderStep(
    location: String,
    isCustom: Boolean,
    onPick: () -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            modifier = Modifier.padding(10.dp).size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.download_location),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = location,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPick,
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Text(stringResource(R.string.download_location_change))
                    }
                    if (isCustom) {
                        TextButton(
                            onClick = onReset,
                            shape = MaterialTheme.shapes.large,
                        ) {
                            Text(stringResource(R.string.download_location_reset))
                        }
                    }
                }
            }
        }
        Text(
            text = stringResource(R.string.setup_folder_note),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
