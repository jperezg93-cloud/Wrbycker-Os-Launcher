package com.wrbycker.os.domain

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

object RichTextParser {
    private val boldRegex = Regex("\\*\\*(.+?)\\*\\*")

    /**
     * Converts lightweight markdown (**bold**, * / - bullets, ### headers) into real Compose
     * AnnotatedString so raw markdown tokens are never displayed in UI.
     */
    fun toAnnotatedString(rawText: String): AnnotatedString = buildAnnotatedString {
        val lines = rawText.replace("\r\n", "\n").split("\n")
        lines.forEachIndexed { idx, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isNotEmpty()) {
                when {
                    trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                        val heading = trimmed.trimStart('#').trim()
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            appendInlineFormatted(heading)
                        }
                    }
                    trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
                        append("• ")
                        appendInlineFormatted(trimmed.drop(2).trim())
                    }
                    else -> appendInlineFormatted(trimmed)
                }
            }
            if (idx < lines.lastIndex) append("\n")
        }
    }

    private fun AnnotatedString.Builder.appendInlineFormatted(text: String) {
        var cursor = 0
        boldRegex.findAll(text).forEach { match ->
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first).replace("*", ""))
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(match.groupValues[1])
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor).replace("*", ""))
        }
    }
}
