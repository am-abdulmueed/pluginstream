package com.betapix.pluginstream.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * The main app's (Nexgama/PluginStream) themes, ported verbatim into this
 * Compose app.
 *
 * Unlike the HCT seed palettes in [ColorPalettes], every entry here carries an
 * exact [AppPalette.exactScheme]: the same background, surface, text and accent
 * colors the main app renders from its XML themes. They are fixed presets, so a
 * theme keeps its own light or dark identity whatever the in-app mode is - the
 * resolver skips the tinted-pages and AMOLED passes for them.
 *
 * "System" and "Material You" cannot be fixed colors: the main app derives them
 * from the wallpaint. They are exposed here as [AppPalette.dynamicAlias] entries
 * that resolve to the wallpaper scheme at runtime.
 */
const val NEXGAMA_CATEGORY = "PluginStream"

val NEXGAMA_PALETTES: List<AppPalette> = listOf(
    // Wallpaper-derived - resolved dynamically, no fixed colors.
    aliasPalette("nx_system", "System"),
    aliasPalette("nx_monet", "Material You"),

    exactPalette(
        id = "nx_amoled",
        name = "Amoled",
        scheme = exactScheme(
            background = Color(0xFF000000),
            container = Color(0xFF16161A),
            onSurface = Color(0xFFEAE0E4),
            onSurfaceVariant = Color(0xFF6E6878),
            outline = Color(0xFF2A2830),
            outlineVariant = Color(0x1AFFFFFF),
            primary = Color(0xFFB39DDB),
            onPrimary = Color(0xFF000000),
            secondary = Color(0xFF9575CD),
            tertiary = Color(0xFFD4D0DC),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_dark",
        name = "Dark",
        scheme = exactScheme(
            background = Color(0xFF121212),
            container = Color(0xFF282828),
            onSurface = Color(0xFFEAE0E4),
            onSurfaceVariant = Color(0xFF9A8D95),
            outline = Color(0xFF4E444B),
            outlineVariant = Color(0x1AFFFFFF),
            primary = Color(0xFFB39DDB),
            onPrimary = Color(0xFF000000),
            secondary = Color(0xFF9575CD),
            tertiary = Color(0xFFE7E4EE),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_glassdark",
        name = "Glass Dark",
        scheme = exactScheme(
            background = Color(0xFF0B0B12),
            container = Color(0xFF1D1D2C),
            onSurface = Color(0xFFE8E8F0),
            onSurfaceVariant = Color(0xFF6B6B88),
            outline = Color(0xFF2E2E45),
            outlineVariant = Color(0x1AFFFFFF),
            primary = Color(0xFFA78BFA),
            onPrimary = Color(0xFF1E0A52),
            secondary = Color(0xFF5CD6EE),
            tertiary = Color(0xFFB4B4C8),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_nord",
        name = "Nord",
        scheme = exactScheme(
            background = Color(0xFF2E3440),
            container = Color(0xFF434C5E),
            onSurface = Color(0xFFECEFF4),
            onSurfaceVariant = Color(0xFFD8DEE9),
            outline = Color(0xFF4C566A),
            outlineVariant = Color(0x1AFFFFFF),
            primary = Color(0xFF88C0D0),
            onPrimary = Color(0xFF2E3440),
            secondary = Color(0xFF88C0D0),
            tertiary = Color(0xFF88C0D0),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_tokyo",
        name = "Tokyo Night",
        scheme = exactScheme(
            background = Color(0xFF1A1B26),
            container = Color(0xFF24283B),
            onSurface = Color(0xFFC0CAF5),
            onSurfaceVariant = Color(0xFFA9B1D6),
            outline = Color(0xFF3B4261),
            outlineVariant = Color(0x1AFFFFFF),
            primary = Color(0xFF7AA2F7),
            onPrimary = Color(0xFF1A1B26),
            secondary = Color(0xFF7AA2F7),
            tertiary = Color(0xFF7AA2F7),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_monochrome",
        name = "Monochrome",
        scheme = exactScheme(
            background = Color(0xFF101010),
            container = Color(0xFF242424),
            onSurface = Color(0xFFF5F5F5),
            onSurfaceVariant = Color(0xFFA3A3A3),
            outline = Color(0xFF3A3A3A),
            outlineVariant = Color(0x1AFFFFFF),
            primary = Color(0xFFE5E5E5),
            onPrimary = Color(0xFF101010),
            secondary = Color(0xFFE5E5E5),
            tertiary = Color(0xFFE5E5E5),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_highcontrast",
        name = "High Contrast",
        scheme = exactScheme(
            background = Color(0xFF000000),
            container = Color(0xFF1A1A1A),
            onSurface = Color(0xFFFFFFFF),
            onSurfaceVariant = Color(0xFFD0D0D0),
            outline = Color(0xFF666666),
            outlineVariant = Color(0x33FFFFFF),
            primary = Color(0xFFFFD600),
            onPrimary = Color(0xFF000000),
            secondary = Color(0xFFFFD600),
            tertiary = Color(0xFFFFD600),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_terminal",
        name = "Terminal",
        scheme = exactScheme(
            background = Color(0xFF050A06),
            container = Color(0xFF102014),
            onSurface = Color(0xFF39FF14),
            onSurfaceVariant = Color(0xFF228B22),
            outline = Color(0xFF1B4323),
            outlineVariant = Color(0x2639FF14),
            primary = Color(0xFF39FF14),
            onPrimary = Color(0xFF041407),
            secondary = Color(0xFF4ADE80),
            tertiary = Color(0xFF4ADE80),
            dark = true,
        ),
    ),
    exactPalette(
        id = "nx_almond",
        name = "Almond",
        scheme = exactScheme(
            background = Color(0xFFF2E9D8),
            container = Color(0xFFEADFC9),
            onSurface = Color(0xFF382D20),
            onSurfaceVariant = Color(0xFFA08D73),
            outline = Color(0xFFE2D6C1),
            outlineVariant = Color(0x1F382D20),
            primary = Color(0xFF8A623D),
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF6B4A2D),
            tertiary = Color(0xFF756957),
            dark = false,
        ),
    ),
    exactPalette(
        id = "nx_sepia",
        name = "Sepia",
        scheme = exactScheme(
            background = Color(0xFFF4ECD8),
            container = Color(0xFFE7DBC0),
            onSurface = Color(0xFF3B3228),
            onSurfaceVariant = Color(0xFF6B5D4F),
            outline = Color(0xFFD6C8AA),
            outlineVariant = Color(0x1A3B3228),
            primary = Color(0xFF8C6B3F),
            onPrimary = Color(0xFFF4ECD8),
            secondary = Color(0xFF6E5330),
            tertiary = Color(0xFF8C6B3F),
            dark = false,
        ),
    ),
    exactPalette(
        id = "nx_white",
        name = "Pure White",
        scheme = exactScheme(
            background = Color(0xFFFFFFFF),
            container = Color(0xFFF1F3F5),
            onSurface = Color(0xFF111111),
            onSurfaceVariant = Color(0xFF5F6368),
            outline = Color(0xFFDEE2E6),
            outlineVariant = Color(0x14000000),
            primary = Color(0xFF2563EB),
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF2563EB),
            tertiary = Color(0xFF3C4043),
            dark = false,
        ),
    ),
)

/** Build a fixed [AppPalette] that carries its exact [ColorScheme]. */
private fun exactPalette(id: String, name: String, scheme: ColorScheme): AppPalette =
    AppPalette(
        id = id,
        name = name,
        category = NEXGAMA_CATEGORY,
        seedPrimary = scheme.primary,
        seedSecondary = scheme.secondary,
        seedTertiary = scheme.tertiary,
        exactScheme = scheme,
    )

/** Build a wallpaper-based [AppPalette] resolved dynamically at runtime. */
private fun aliasPalette(id: String, name: String): AppPalette =
    AppPalette(
        id = id,
        name = name,
        category = NEXGAMA_CATEGORY,
        seedPrimary = Color(0xFF7A5CFF),
        seedSecondary = Color(0xFF7A5CFF),
        seedTertiary = Color(0xFF7A5CFF),
        dynamicAlias = true,
    )

/**
 * Assemble an exact Material 3 scheme from the main app theme's literal colors.
 * Container roles reuse the theme's card tone so on-container text keeps the
 * theme's own ink; the elevated surface steps are nudged toward the text color
 * the way the main app's boxes stack.
 */
private fun exactScheme(
    background: Color,
    container: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    outline: Color,
    outlineVariant: Color,
    primary: Color,
    onPrimary: Color,
    secondary: Color,
    tertiary: Color,
    dark: Boolean,
): ColorScheme {
    val containerLow = lerp(background, container, 0.5f)
    val containerHigh = lerp(container, onSurface, if (dark) 0.05f else 0.04f)
    val containerHighest = lerp(container, onSurface, if (dark) 0.10f else 0.08f)
    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = container,
        onPrimaryContainer = onSurface,
        inversePrimary = secondary,
        secondary = secondary,
        onSecondary = contrastInk(secondary),
        secondaryContainer = container,
        onSecondaryContainer = onSurface,
        tertiary = tertiary,
        onTertiary = contrastInk(tertiary),
        tertiaryContainer = container,
        onTertiaryContainer = onSurface,
        background = background,
        onBackground = onSurface,
        surface = background,
        onSurface = onSurface,
        surfaceVariant = container,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = primary,
        inverseSurface = onSurface,
        inverseOnSurface = background,
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceBright = container,
        surfaceDim = background,
        surfaceContainer = container,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = containerHighest,
        surfaceContainerLow = containerLow,
        surfaceContainerLowest = background,
    )
}
