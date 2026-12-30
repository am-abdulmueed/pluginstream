package com.betapix.pluginstream.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExtensionLogLevel { INFO, WARNING, ERROR }

data class ExtensionLogEvent(
    val timeMillis: Long = System.currentTimeMillis(),
    val level: ExtensionLogLevel,
    val message: String,
)

fun ExtensionLogEvent.asLine(): String = "${formatExtensionLogTime(timeMillis)} ${level.name} $message"

/**
 * Bounded, in-memory, local-only log of what the extension tab does: repository
 * listing, extension downloads, and each extension's load result (including the
 * "could not be loaded" failures). Nothing leaves the device; the debug viewer
 * copies this text.
 */
object ExtensionDiagnostics {
    const val LIMIT = 500

    private val events = ArrayDeque<ExtensionLogEvent>()

    private val _entries = MutableStateFlow<List<ExtensionLogEvent>>(emptyList())
    val entries: StateFlow<List<ExtensionLogEvent>> = _entries.asStateFlow()

    @Synchronized
    fun info(message: String) = record(ExtensionLogLevel.INFO, message)

    @Synchronized
    fun warn(message: String) = record(ExtensionLogLevel.WARNING, message)

    @Synchronized
    fun error(message: String) = record(ExtensionLogLevel.ERROR, message)

    @Synchronized
    fun clear() {
        events.clear()
        _entries.value = emptyList()
    }

    @Synchronized
    fun snapshot(): List<ExtensionLogEvent> = events.toList()

    private fun record(level: ExtensionLogLevel, message: String) {
        if (events.size >= LIMIT) events.removeFirst()
        events.addLast(ExtensionLogEvent(level = level, message = message))
        _entries.value = events.toList()
    }
}

/** The text behind the debug log viewer's Copy action. */
fun extensionLogText(events: List<ExtensionLogEvent>): String = buildString {
    appendLine("KodaStream extension log (${events.size})")
    if (events.isEmpty()) {
        appendLine("no events")
    } else {
        events.forEach { appendLine(it.asLine()) }
    }
}

private fun formatExtensionLogTime(millis: Long): String =
    SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(millis))
