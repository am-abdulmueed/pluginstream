package com.betapix.pluginstream.ui.crash

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.betapix.pluginstream.R
import com.betapix.pluginstream.crash.CrashRecorder

/** Where the crash report is addressed when the user taps Share. */
private const val CRASH_EMAIL = "am.abdulmueed3@gmail.com"

/**
 * The one crash report surface: next-start dialog and the Settings row.
 * Copy keeps the text on the device; Share opens an email to the maintainer.
 */
@Composable
fun CrashReportDialog(
    text: String,
    onDismiss: () -> Unit,
    allowShare: Boolean,
    allowDelete: Boolean,
    onDeleted: () -> Unit = {},
) {
    val context = LocalContext.current

    fun copy() {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
            ?.setPrimaryClip(ClipData.newPlainText("KodaStream crash", text))
        Toast.makeText(context, R.string.crash_copied, Toast.LENGTH_SHORT).show()
    }

    fun share() {
        val subject = context.getString(R.string.crash_share_subject)
        // ACTION_SEND carries the subject and body into Gmail (and every other
        // mail app). ACTION_SENDTO + mailto: ignored EXTRA_SUBJECT/EXTRA_TEXT on
        // most clients, which is why the subject and the log never arrived.
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(CRASH_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(send, subject))
        } catch (t: ActivityNotFoundException) {
            // No share target at all; keep the report on the clipboard instead.
            copy()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.crash_dialog_title)) },
        text = {
            Column {
                if (allowShare) {
                    Text(
                        text = stringResource(R.string.crash_dialog_body),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.crash_dismiss))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = ::copy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.crash_copy))
                }
                if (allowShare) {
                    TextButton(onClick = ::share, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.crash_share))
                    }
                }
                if (allowDelete) {
                    TextButton(
                        onClick = {
                            CrashRecorder.deleteReports(context)
                            Toast.makeText(context, R.string.crash_deleted, Toast.LENGTH_SHORT)
                                .show()
                            onDeleted()
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.crash_delete))
                    }
                }
            }
        },
    )
}
