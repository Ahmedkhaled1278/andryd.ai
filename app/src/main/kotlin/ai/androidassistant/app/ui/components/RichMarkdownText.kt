package ai.androidassistant.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import ai.androidassistant.app.ui.theme.JetBrainsMonoFontFamily

private sealed class MdBlock {
    data class Code(val language: String, val content: String) : MdBlock()
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Bullet(val marker: String, val text: String) : MdBlock()
    data class Paragraph(val text: String) : MdBlock()
}

/**
 * Lightweight, Gemini-style Compose Markdown renderer supporting fenced code blocks with 1-tap copy,
 * headings, bullet/numbered lists, bold, italic, and inline code — gracefully handling unclosed
 * streaming code blocks without flickering.
 */
@Composable
fun RichMarkdownText(
    markdown: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Code -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = block.language.ifBlank { "code" },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                CopyIconButton(
                                    textToCopy = block.content,
                                    clipLabel = "Code",
                                    contentDescription = "نسخ الكود"
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Text(
                                text = block.content,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(14.dp)
                            )
                        }
                    }
                }
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge
                        2 -> MaterialTheme.typography.titleMedium
                        else -> MaterialTheme.typography.titleSmall
                    }
                    Text(
                        text = buildInlineMarkdown(block.text, codeBg, primary),
                        style = style.copy(fontWeight = FontWeight.Bold),
                        color = color
                    )
                }
                is MdBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = primary
                        )
                        Text(
                            text = buildInlineMarkdown(block.text, codeBg, primary),
                            style = MaterialTheme.typography.bodyLarge,
                            color = color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = buildInlineMarkdown(block.text, codeBg, primary),
                        style = MaterialTheme.typography.bodyLarge,
                        color = color
                    )
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.lines()
    val result = mutableListOf<MdBlock>()
    val paraBuffer = mutableListOf<String>()
    var inCode = false
    var codeLang = ""
    val codeBuffer = mutableListOf<String>()

    fun flushParagraph() {
        val text = paraBuffer.joinToString("\n").trim()
        if (text.isNotEmpty()) result.add(MdBlock.Paragraph(text))
        paraBuffer.clear()
    }

    for (line in lines) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                flushParagraph()
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
                codeBuffer.clear()
            } else {
                result.add(MdBlock.Code(codeLang, codeBuffer.joinToString("\n").trimEnd()))
                inCode = false
                codeLang = ""
                codeBuffer.clear()
            }
            continue
        }
        if (inCode) {
            codeBuffer.add(line)
            continue
        }

        if (trimmed.isBlank()) {
            flushParagraph()
            continue
        }

        val headingMatch = HEADING_REGEX.find(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            result.add(MdBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2].trim()))
            continue
        }

        val bulletMatch = BULLET_REGEX.find(trimmed)
        if (bulletMatch != null) {
            flushParagraph()
            result.add(MdBlock.Bullet("•", bulletMatch.groupValues[1].trim()))
            continue
        }

        val numMatch = NUMBERED_REGEX.find(trimmed)
        if (numMatch != null) {
            flushParagraph()
            result.add(MdBlock.Bullet("${numMatch.groupValues[1]}.", numMatch.groupValues[2].trim()))
            continue
        }

        paraBuffer.add(line)
    }

    if (inCode && codeBuffer.isNotEmpty()) {
        // Streaming unclosed code block
        result.add(MdBlock.Code(codeLang, codeBuffer.joinToString("\n")))
    }
    flushParagraph()
    return result
}

private fun buildInlineMarkdown(
    text: String,
    codeBackground: Color,
    accent: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = text.length
    while (i < len) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            background = codeBackground,
                            color = accent
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append('`')
                    i++
                }
            }
            text[i] == '*' && (i + 1 < len && text[i + 1] != ' ') -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append('*')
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

private val HEADING_REGEX = Regex("^(#{1,3})\\s+(.+)$")
private val BULLET_REGEX = Regex("^[-*•]\\s+(.+)$")
private val NUMBERED_REGEX = Regex("^(\\d+)[.)]\\s+(.+)$")
