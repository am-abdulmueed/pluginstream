package com.betapix.pluginstream.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.betapix.pluginstream.BuildConfig
import com.betapix.pluginstream.R
import com.betapix.pluginstream.crash.CrashRecorder
import com.betapix.pluginstream.ui.crash.CrashReportDialog

private const val GITHUB_URL = "https://github.com/am-abdulmueed/pluginstream"
private const val PROFILE_AVATAR_URL = "https://github.com/am-abdulmueed.png"
private const val PROFILE_URL = "https://github.com/am-abdulmueed"
private const val WEBSITE_URL = "https://am-abdulmueed.github.io"
private const val INSTAGRAM_URL = "https://instagram.com/am.abdulmueed.me"
private const val TELEGRAM_URL = "https://t.me/pluginstreamofficial"

@Composable
internal fun AboutSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    fun openLink(url: String) {
        try {
            uriHandler.openUri(url)
        } catch (_: Exception) {
            Toast.makeText(context, R.string.update_link_failed, Toast.LENGTH_SHORT).show()
        }
    }

    var hasCrashReport by remember { mutableStateOf(CrashRecorder.hasReport(context)) }
    var crashText by remember { mutableStateOf<String?>(null) }

    SettingsPageScaffold(
        title = stringResource(R.string.settings_about),
        onBack = onBack,
    ) {
        item(key = "avatar") {
            ProfileAvatar(onClick = { openLink(PROFILE_URL) })
        }

        item(key = "about") {
            SettingsGroup(null) {
                val count = if (hasCrashReport) 8 else 7
                InfoRow(
                    index = 0,
                    count = count,
                    icon = Icons.Rounded.Info,
                    title = stringResource(R.string.app_name),
                    supporting = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                )
                AboutFooterRow()
                NavigationRow(
                    index = 2,
                    count = count,
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.settings_github_title),
                    supporting = stringResource(R.string.settings_github_summary),
                    onClick = { openLink(GITHUB_URL) },
                )
                NavigationRow(
                    index = 3,
                    count = count,
                    icon = Icons.Rounded.Star,
                    title = stringResource(R.string.settings_star_title),
                    supporting = stringResource(R.string.settings_star_summary),
                    onClick = { openLink(GITHUB_URL) },
                )
                NavigationRow(
                    index = 4,
                    count = count,
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.settings_website_title),
                    supporting = stringResource(R.string.settings_website_summary),
                    onClick = { openLink(WEBSITE_URL) },
                )
                NavigationRow(
                    index = 5,
                    count = count,
                    icon = ImageVector.vectorResource(R.drawable.ic_instagram),
                    title = stringResource(R.string.settings_instagram_title),
                    supporting = stringResource(R.string.settings_instagram_summary),
                    onClick = { openLink(INSTAGRAM_URL) },
                )
                NavigationRow(
                    index = 6,
                    count = count,
                    icon = Icons.AutoMirrored.Rounded.Send,
                    title = stringResource(R.string.settings_telegram_title),
                    supporting = stringResource(R.string.settings_telegram_summary),
                    onClick = { openLink(TELEGRAM_URL) },
                )
                if (hasCrashReport) {
                    NavigationRow(
                        index = 7,
                        count = count,
                        icon = Icons.Rounded.BugReport,
                        title = stringResource(R.string.settings_last_crash_title),
                        supporting = stringResource(R.string.settings_last_crash_summary),
                        onClick = {
                            val report = CrashRecorder.readReport(context)
                            if (report != null) crashText = report else hasCrashReport = false
                        },
                    )
                }
            }
        }
    }

    crashText?.let { text ->
        CrashReportDialog(
            text = text,
            onDismiss = { crashText = null },
            allowShare = false,
            allowDelete = true,
            onDeleted = { hasCrashReport = false },
        )
    }
}

@Composable
private fun AboutFooterRow() {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.about_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.about_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.about_nuvio),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Centered profile picture above the version card; taps open GitHub. */
@Composable
private fun ProfileAvatar(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.size(96.dp),
        ) {
            SubcomposeAsyncImage(
                model = PROFILE_AVATAR_URL,
                contentDescription = stringResource(R.string.settings_github_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                        )
                    }
                },
            )
        }
    }
}
