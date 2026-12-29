package com.betapix.pluginstream.ui.ads

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * A small Markdown renderer for the ad message. It covers what the ad configs
 * use: `#`-headers, `-`/`*` bullets, numbered lists, `**bold**`, `*italic*`,
 * `~~strike~~`, inline code and `[text](url)` links. Links become tappable
 * spans, which `Text` opens through the platform URI handler.
 */
private val INLINE = Regex(
    "\\*\\*(.+?)\\*\\*" +      // 1 bold
        "|__(.+?)__" +          // 2 bold (underscore)
        "|~~(.+?)~~" +          // 3 strikethrough
        "|`([^`]+?)`" +         // 4 inline code
        "|\\*(.+?)\\*" +        // 5 italic
        "|_(.+?)_" +            // 6 italic (underscore)
        "|\\[(.+?)]\\((.+?)\\)", // 7 link text, 8 url
)

private val NUMBERED = Regex("^\\d+\\.\\s")

internal fun renderMarkdown(markdown: String): AnnotatedString = buildAnnotatedString {
    val lines = markdown.replace("\r\n", "\n").split('\n')
    lines.forEachIndexed { index, raw ->
        if (index > 0) append('\n')
        val trimmed = raw.trimStart()
        when {
            trimmed.startsWith("#### ") -> appendBlock(trimmed.removePrefix("#### "), 15)
            trimmed.startsWith("### ") -> appendBlock(trimmed.removePrefix("### "), 17)
            trimmed.startsWith("## ") -> appendBlock(trimmed.removePrefix("## "), 19)
            trimmed.startsWith("# ") -> appendBlock(trimmed.removePrefix("# "), 22)
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                append("•  ")
                appendInline(trimmed.drop(2))
            }
            NUMBERED.containsMatchIn(trimmed) -> {
                val dot = trimmed.indexOf(". ")
                append(trimmed.substring(0, dot + 2))
                appendInline(trimmed.substring(dot + 2))
            }
            else -> appendInline(raw.trimEnd())
        }
    }
}

private fun AnnotatedString.Builder.appendBlock(text: String, sizeSp: Int) {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = sizeSp.sp)) {
        appendInline(text)
    }
}

private fun AnnotatedString.Builder.appendInline(text: String) {
    var last = 0
    for (match in INLINE.findAll(text)) {
        if (match.range.first > last) append(text.substring(last, match.range.first))
        val g = match.groupValues
        when {
            g[1].isNotEmpty() || g[2].isNotEmpty() ->
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(g[1].ifEmpty { g[2] }) }
            g[3].isNotEmpty() ->
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g[3]) }
            g[4].isNotEmpty() ->
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(g[4]) }
            g[5].isNotEmpty() || g[6].isNotEmpty() ->
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[5].ifEmpty { g[6] }) }
            g[7].isNotEmpty() ->
                withLink(LinkAnnotation.Url(g[8])) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(g[7]) }
                }
        }
        last = match.range.last + 1
    }
    if (last < text.length) append(text.substring(last))
}
