package com.lagradost.cloudstream3.ui.settings

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.mvvm.logError

/**
 * Shared "Star Us on GitHub" dialog, used both from Settings and as an automatic prompt.
 */
object StarUsDialog {
    const val GITHUB_URL = "https://github.com/am-abdulmueed/pluginstream"

    /**
     * @param onStarClicked invoked when the user taps the GitHub button.
     */
    fun show(context: Context, onStarClicked: (() -> Unit)? = null) {
        val dialog = Dialog(context, R.style.AlertDialogCustom)
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_review, null)
        dialog.setContentView(dialogView)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setCancelable(true)

        dialogView.findViewById<ImageView>(R.id.closeButton).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<View>(R.id.githubButton).setOnClickListener {
            onStarClicked?.invoke()
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL)))
            } catch (e: Exception) {
                logError(e)
            }
            dialog.dismiss()
        }

        dialog.show()
    }
}
