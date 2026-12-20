package com.example.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

sealed class MessageSegment {
    data class Text(val content: String) : MessageSegment()
    data class Code(val language: String, val code: String) : MessageSegment()
}

object MarkdownCodeParser {
    private val fenceRegex = Regex("""```([a-zA-Z0-9_+#-]*)\r?\n?([\s\S]*?)```""")

    fun parse(raw: String): List<MessageSegment> {
        if (raw.isEmpty()) return emptyList()
        val segments = mutableListOf<MessageSegment>()
        var cursor = 0

        fenceRegex.findAll(raw).forEach { match ->
            if (match.range.first > cursor) {
                val prose = raw.substring(cursor, match.range.first).trim('\n')
                if (prose.isNotBlank()) {
                    segments.add(MessageSegment.Text(prose))
                }
            }
            val lang = match.groupValues[1].trim().ifBlank { "code" }
            val code = match.groupValues[2].trimEnd('\n')
            segments.add(MessageSegment.Code(lang, code))
            cursor = match.range.last + 1
        }

        // Handle unclosed fenced code block gracefully while streaming
        if (cursor < raw.length) {
            val tail = raw.substring(cursor)
            val openIdx = tail.indexOf("```")
            if (openIdx >= 0) {
                val before = tail.substring(0, openIdx).trim('\n')
                if (before.isNotBlank()) {
                    segments.add(MessageSegment.Text(before))
                }
                val rest = tail.substring(openIdx + 3)
                val firstNewline = rest.indexOf('\n')
                if (firstNewline >= 0) {
                    val lang = rest.substring(0, firstNewline).trim().ifBlank { "code" }
                    val code = rest.substring(firstNewline + 1)
                    segments.add(MessageSegment.Code(lang, code))
                } else {
                    segments.add(MessageSegment.Code(rest.trim().ifBlank { "code" }, ""))
                }
            } else if (tail.isNotBlank()) {
                segments.add(MessageSegment.Text(tail.trim('\n')))
            }
        }
        return segments
    }

    fun formatInlineMarkdown(text: String, accentColor: Color, codeBgColor: Color): AnnotatedString {
        return buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                when {
                    text.startsWith("**", i) -> {
                        val end = text.indexOf("**", i + 2)
                        if (end > i + 2) {
                            val startIdx = length
                            append(text.substring(i + 2, end))
                            addStyle(SpanStyle(fontWeight = FontWeight.Bold), startIdx, length)
                            i = end + 2
                        } else {
                            append(text[i])
                            i++
                        }
                    }
                    text[i] == '`' -> {
                        val end = text.indexOf('`', i + 1)
                        if (end > i + 1) {
                            val startIdx = length
                            append(" ${text.substring(i + 1, end)} ")
                            addStyle(
                                SpanStyle(
                                    color = accentColor,
                                    background = codeBgColor,
                                    fontWeight = FontWeight.Medium
                                ),
                                startIdx,
                                length
                            )
                            i = end + 1
                        } else {
                            append(text[i])
                            i++
                        }
                    }
                    else -> {
                        append(text[i])
                        i++
                    }
                }
            }
        }
    }

    fun highlightCode(code: String, language: String): AnnotatedString {
        val lang = language.lowercase()
        val keywordColor = Color(0xFFFF5370)
        val stringColor = Color(0xFFC3E88D)
        val commentColor = Color(0xFF7B6770)
        val numberColor = Color(0xFFF78C6C)
        val functionColor = Color(0xFF82AAFF)
        val typeColor = Color(0xFFFFCB6B)
        val tagColor = Color(0xFFFF5370)
        val attrColor = Color(0xFFFFCB6B)
        val baseColor = Color(0xFFF3E9EC)

        val keywords = when (lang) {
            "python", "py" -> listOf(
                "def", "class", "import", "from", "return", "if", "elif", "else", "for", "while",
                "in", "not", "and", "or", "is", "None", "True", "False", "try", "except", "finally",
                "with", "as", "async", "await", "yield", "lambda", "pass", "break", "continue", "raise"
            )
            "javascript", "js", "typescript", "ts" -> listOf(
                "const", "let", "var", "function", "return", "if", "else", "for", "while", "switch",
                "case", "break", "continue", "class", "extends", "new", "this", "import", "export",
                "from", "default", "async", "await", "try", "catch", "finally", "throw", "null",
                "undefined", "true", "false", "typeof", "of", "in"
            )
            "kotlin", "kt" -> listOf(
                "fun", "val", "var", "class", "data", "object", "interface", "sealed", "enum",
                "override", "private", "public", "internal", "protected", "suspend", "return",
                "if", "else", "when", "for", "while", "in", "is", "as", "null", "true", "false",
                "package", "import", "try", "catch", "finally", "companion", "inline", "reified"
            )
            "css" -> listOf(
                "display", "flex", "grid", "color", "background", "background-color", "padding",
                "margin", "border", "border-radius", "font-size", "font-weight", "width", "height",
                "position", "top", "left", "right", "bottom", "transition", "animation", "transform",
                "box-shadow", "opacity", "z-index", "align-items", "justify-content", "gap"
            )
            else -> listOf(
                "fun", "val", "var", "def", "class", "const", "let", "return", "if", "else",
                "for", "while", "import", "from", "true", "false", "null", "None", "async", "await"
            )
        }

        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = baseColor), 0, code.length)

            if (lang == "html" || lang == "xml") {
                Regex("""</?[a-zA-Z0-9:-]+|/?\s*>""").findAll(code).forEach {
                    addStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
                }
                Regex("""\b[a-zA-Z-]+(?==)""").findAll(code).forEach {
                    addStyle(SpanStyle(color = attrColor), it.range.first, it.range.last + 1)
                }
                Regex("""<!--[\s\S]*?-->""").findAll(code).forEach {
                    addStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
                }
            } else {
                // Types / capitalized identifiers
                Regex("""\b[A-Z][a-zA-Z0-9_]*\b""").findAll(code).forEach {
                    addStyle(SpanStyle(color = typeColor), it.range.first, it.range.last + 1)
                }
                // Function calls
                Regex("""\b[a-zA-Z_][a-zA-Z0-9_]*(?=\s*\()""").findAll(code).forEach {
                    addStyle(SpanStyle(color = functionColor), it.range.first, it.range.last + 1)
                }
                // Keywords
                val kwRegex = Regex("""\b(${keywords.joinToString("|") { Regex.escape(it) }})\b""")
                kwRegex.findAll(code).forEach {
                    addStyle(
                        SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold),
                        it.range.first,
                        it.range.last + 1
                    )
                }
                // Numbers
                Regex("""\b\d+(\.\d+)?\b""").findAll(code).forEach {
                    addStyle(SpanStyle(color = numberColor), it.range.first, it.range.last + 1)
                }
                // CSS hex colors
                if (lang == "css") {
                    Regex("""#[0-9a-fA-F]{3,8}\b""").findAll(code).forEach {
                        addStyle(SpanStyle(color = numberColor, fontWeight = FontWeight.SemiBold), it.range.first, it.range.last + 1)
                    }
                }
                // Annotations (@Composable, @decorator)
                Regex("""@[a-zA-Z_][a-zA-Z0-9_]*""").findAll(code).forEach {
                    addStyle(SpanStyle(color = typeColor, fontStyle = FontStyle.Italic), it.range.first, it.range.last + 1)
                }
            }

            // Strings (apply after keywords so quoted text stays green)
            Regex(""""(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'""").findAll(code).forEach {
                addStyle(SpanStyle(color = stringColor), it.range.first, it.range.last + 1)
            }

            // Comments (apply last so comments stay muted)
            val commentPattern = when (lang) {
                "python", "py" -> """#[^\n]*"""
                "css" -> """/\*[\s\S]*?\*/"""
                else -> """//[^\n]*|/\*[\s\S]*?\*/"""
            }
            if (lang != "html" && lang != "xml") {
                Regex(commentPattern).findAll(code).forEach {
                    addStyle(
                        SpanStyle(color = commentColor, fontStyle = FontStyle.Italic),
                        it.range.first,
                        it.range.last + 1
                    )
                }
            }
        }
    }
}
