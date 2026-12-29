package com.betapix.pluginstream.ui.ads

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import com.betapix.pluginstream.R
import com.betapix.pluginstream.data.DialogAd
import com.betapix.pluginstream.data.badgeColors
import com.betapix.pluginstream.ui.components.RemoteImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val AdCardColor = Color(0xFF1A1A1A)
private val AdCardContent = Color(0xFFEDEDED)
private val AdSubtle = Color.White.copy(alpha = 0.08f)
private val AdStroke = Color.White.copy(alpha = 0.12f)

/**
 * The ad popup, ported from the main app's `dialog_ad.xml`: dark premium card
 * with the badge and the countdown SKIP pill on the top row, title, a swipeable
 * image carousel with dots, the markdown message, a full-width call to action
 * and a full-width share row. Dismissing stays blocked until the countdown ends.
 */
@Composable
fun AdDialog(ad: DialogAd, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = maxHeight),
            shape = RoundedCornerShape(24.dp),
            color = AdCardColor,
            contentColor = AdCardContent,
            border = BorderStroke(1.dp, AdStroke),
        ) {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()

            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
            ) {
                var secondsLeft by remember(ad.autoCloseSeconds) {
                    mutableStateOf(ad.autoCloseSeconds)
                }
                LaunchedEffect(ad.autoCloseSeconds) {
                    while (secondsLeft > 0) {
                        delay(1000)
                        secondsLeft -= 1
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (ad.badge.isNotBlank()) BadgeChip(ad.badge) else Spacer(Modifier.width(1.dp))
                    SkipPill(secondsLeft = secondsLeft, onSkip = onDismiss)
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = ad.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))
                val pagerState = rememberPagerState { ad.images.size }
                var fullscreen by remember { mutableStateOf<String?>(null) }

                HorizontalPager(state = pagerState) { page ->
                    val url = ad.images[page]
                    RemoteImage(
                        url = url,
                        headers = null,
                        contentScale = ContentScale.Fit,
                        contentDescription = ad.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { fullscreen = url },
                    )
                }

                if (ad.images.size > 1 && ad.showIndicator) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        repeat(ad.images.size) { i ->
                            val active = i == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (active) 12.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) AdCardContent
                                        else AdCardContent.copy(alpha = 0.35f)
                                    ),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = renderMarkdown(ad.message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AdCardContent.copy(alpha = 0.8f),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        openLink(context, ad.clickUrl)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Text(ad.buttonText, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Spacer(Modifier.height(12.dp))
                val currentUrl = ad.images.getOrNull(pagerState.currentPage)
                ShareRow(onShare = {
                    scope.launch { shareAd(context, ad, currentUrl) }
                })

                fullscreen?.let { url ->
                    FullscreenImageDialog(url = url, onClose = { fullscreen = null })
                }
            }
        }
    }
}

/** The rounded SKIP pill on the top row; disabled with a countdown until ready. */
@Composable
private fun SkipPill(secondsLeft: Int, onSkip: () -> Unit) {
    TextButton(
        onClick = onSkip,
        enabled = secondsLeft == 0,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, AdStroke),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val label = if (secondsLeft > 0) {
            stringResource(R.string.ad_skip_countdown, secondsLeft)
        } else {
            stringResource(R.string.ad_skip)
        }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

/** Full-width share row: icon plus label, matching the main app's share card. */
@Composable
private fun ShareRow(onShare: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AdSubtle)
            .border(1.dp, AdStroke, RoundedCornerShape(16.dp))
            .clickable { onShare() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = stringResource(R.string.ad_share),
            tint = AdCardContent,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.ad_share),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = AdCardContent,
        )
    }
}

@Composable
private fun BadgeChip(text: String) {
    val colors = remember(text) { badgeColors(text) }
    val brush = remember(colors) { Brush.horizontalGradient(colors.gradient.map { Color(it) }) }
    Text(
        text = text,
        color = if (colors.darkText) Color.Black else Color.White,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(brush)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Fullscreen preview with pinch-to-zoom, opened by tapping a carousel image. */
@Composable
private fun FullscreenImageDialog(url: String, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        var scale by remember { mutableStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            RemoteImage(
                url = url,
                headers = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            offset += pan
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.ad_close),
                    tint = Color.White,
                )
            }
        }
    }
}

private fun buildShareText(ad: DialogAd): String = buildString {
    append("🚀 *PluginStream Special Offer!*\n\n")
    if (ad.badge.isNotBlank()) append("[${ad.badge}] ")
    appendLine("*${ad.title}*")
    appendLine()
    appendLine(ad.message)
    appendLine()
    appendLine("🔗 *Check it out here:* ${ad.clickUrl}")
    appendLine()
    appendLine("🌐 *Download PluginStream:* https://pluginstream.pages.dev")
    appendLine("🛡 *Official Community:* https://t.me/pluginstreamofficial")
}

private fun openLink(context: Context, url: String) {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
}

/** Shares the current carousel image with text, falling back to text only. */
private suspend fun shareAd(context: Context, ad: DialogAd, imageUrl: String?) {
    val text = buildShareText(ad)
    val uri = imageUrl?.let { runCatching { saveImageForShare(context, it) }.getOrNull() }
    withContext(Dispatchers.Main) {
        val intent = if (uri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, ad.title)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, ad.title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(intent, context.getString(R.string.ad_share_chooser))
            )
        }
    }
}

/** Downloads the image through Coil, writes it to the cache and exposes it via FileProvider. */
private suspend fun saveImageForShare(context: Context, url: String): android.net.Uri? =
    withContext(Dispatchers.IO) {
        val request = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .build()
        val drawable = Coil.imageLoader(context).execute(request).drawable
            ?: return@withContext null
        val bitmap: Bitmap = drawable.toBitmap()
        val dir = File(context.cacheDir, "ad_images").apply { mkdirs() }
        val file = File(dir, "ad_share_image.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
