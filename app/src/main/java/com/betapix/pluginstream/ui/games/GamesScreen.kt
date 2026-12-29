package com.betapix.pluginstream.ui.games

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.betapix.pluginstream.R
import com.betapix.pluginstream.ui.components.EmptyBox
import com.betapix.pluginstream.ui.components.RemoteImage
import com.betapix.pluginstream.ui.components.SearchEmptyState
import com.betapix.pluginstream.ui.components.SearchField
import com.betapix.pluginstream.ui.components.SkeletonBox
import com.betapix.pluginstream.ui.components.SkeletonPulseProvider
import com.betapix.pluginstream.ui.components.bouncySpring
import java.text.NumberFormat

/** Small enough for two tiles per line on a phone, more as the width grows. */
private val GameTileMinWidth = 140.dp
private const val GameTileRatio = 16f / 9f

/** The featured carousel: a fixed card width so the next one peeks in. */
private val FeaturedCardWidth = 260.dp
private const val FeaturedCount = 12

/** How many genres the chip row offers before it turns into a wall. */
private const val GenreCount = 16

/**
 * The games store. Its catalog ships inside the app, so the cover art and the
 * genre shelf paint from assets with no request; only a game's own page needs
 * the network, and that lives in [GamePlayerActivity]. Everything above the
 * grid (search, genres, featured) scrolls with it as full-span grid items, so
 * the header is the only chrome that stays put.
 */
@Composable
fun GamesScreen(
    contentPadding: PaddingValues,
    onPlay: (Game) -> Unit,
) {
    val viewModel: GamesViewModel = viewModel()
    val games by viewModel.games.collectAsState()
    val saved by viewModel.saved.collectAsState()
    val loading by viewModel.loading.collectAsState()

    var query by rememberSaveable { mutableStateOf("") }
    var savedOnly by rememberSaveable { mutableStateOf(false) }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }

    val genres = remember(games) { topGenres(games, GenreCount) }
    val featured = remember(games) {
        games.filter { !it.posterUrl.isNullOrBlank() }.take(FeaturedCount)
    }
    val visible = remember(games, query, saved, savedOnly, genre) {
        filterGames(games, query, saved, savedOnly, genre)
    }
    // The carousel is a browse teaser; it steps aside once a filter is active.
    val showFeatured = featured.isNotEmpty() && query.isBlank() && !savedOnly && genre == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
    ) {
        GamesHeader(
            total = games.size,
            savedOnly = savedOnly,
            onToggleSaved = { savedOnly = !savedOnly },
        )

        when {
            loading -> GamesLoading(contentPadding)

            games.isEmpty() -> EmptyBox(
                title = stringResource(R.string.games_empty_title),
                hint = stringResource(R.string.games_empty_hint),
                modifier = Modifier.weight(1f),
            )

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = GameTileMinWidth),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "search") {
                    SearchField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = stringResource(R.string.games_search_hint),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                if (genres.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "genres") {
                        GenreRow(
                            genres = genres,
                            selected = genre,
                            onSelect = { picked -> genre = if (genre == picked) null else picked },
                        )
                    }
                }

                if (showFeatured) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "featured") {
                        FeaturedRow(games = featured, onPlay = onPlay)
                    }
                }

                if (visible.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                        SearchEmptyState(
                            title = stringResource(
                                if (savedOnly) R.string.games_saved_empty_title else R.string.search_no_results,
                            ),
                            hint = stringResource(
                                if (savedOnly) R.string.games_saved_empty_hint else R.string.search_no_results_hint,
                            ),
                        )
                    }
                } else {
                    gridItems(visible, key = { it.key }) { game ->
                        GameCard(
                            game = game,
                            saved = game.key in saved,
                            onClick = { onPlay(game) },
                            onToggleSave = { viewModel.toggleSaved(game) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(),
                        )
                    }
                }
            }
        }
    }
}

/** Title, tagline, the catalog size and the saved-shelf toggle. */
@Composable
private fun GamesHeader(
    total: Int,
    savedOnly: Boolean,
    onToggleSaved: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.games_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.games_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (total > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = stringResource(
                        R.string.games_count,
                        NumberFormat.getIntegerInstance().format(total),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        FilledTonalIconButton(onClick = onToggleSaved) {
            Icon(
                imageVector = if (savedOnly) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = stringResource(
                    if (savedOnly) R.string.games_show_all else R.string.games_show_saved,
                ),
                tint = if (savedOnly) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            )
        }
    }
}

/** A horizontally scrolled shelf of genres; "All" clears the filter. */
@Composable
private fun GenreRow(
    genres: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "__all__") {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.games_filter_all)) },
            )
        }
        items(genres, key = { it }) { genre ->
            FilterChip(
                selected = selected == genre,
                onClick = { onSelect(genre) },
                label = { Text(genreLabel(genre)) },
            )
        }
    }
}

/** Wide art cards that carry the title over a scrim, the store's front window. */
@Composable
private fun FeaturedRow(
    games: List<Game>,
    onPlay: (Game) -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.games_featured),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(games, key = { it.key }) { game ->
                FeaturedCard(game = game, onClick = { onPlay(game) })
            }
        }
    }
}

@Composable
private fun FeaturedCard(game: Game, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(FeaturedCardWidth)
            .aspectRatio(GameTileRatio)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
    ) {
        RemoteImage(
            url = game.posterUrl,
            headers = null,
            contentDescription = game.title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = game.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameCard(
    game: Game,
    saved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = bouncySpring(),
        label = "gamePress",
    )
    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClickLabel = stringResource(
                    if (saved) R.string.games_unsave else R.string.games_save,
                ),
                onLongClick = onToggleSave,
            ),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
    ) {
        Column {
            Box {
                RemoteImage(
                    url = game.posterUrl,
                    headers = null,
                    contentDescription = game.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(GameTileRatio),
                )
                if (saved) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
            Text(
                text = game.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            )
        }
    }
}

/** The grid at its real geometry while the asset is parsed. */
@Composable
private fun GamesLoading(contentPadding: PaddingValues) {
    SkeletonPulseProvider {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = GameTileMinWidth),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(8) {
                Column {
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(GameTileRatio),
                    )
                    Spacer(Modifier.height(10.dp))
                    SkeletonBox(
                        modifier = Modifier
                            .width(120.dp)
                            .height(14.dp),
                    )
                }
            }
        }
    }
}
