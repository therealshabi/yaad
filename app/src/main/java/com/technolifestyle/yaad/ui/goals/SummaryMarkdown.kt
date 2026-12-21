package com.technolifestyle.yaad.ui.goals

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import org.commonmark.node.*
import org.commonmark.parser.Parser

private val markdown = Parser.builder().build()

// Render the model's text with Compose styles. Links and images show their labels only.
internal fun summaryMarkdown(source: String) = buildAnnotatedString {
	fun render(node: Node, depth: Int = 0) {
		fun children() {
			var child = node.firstChild
			while (child != null) {
				render(child, depth)
				child = child.next
			}
		}

		when (node) {
			is Text -> append(node.literal)
			is SoftLineBreak, is HardLineBreak -> append('\n')
			is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { children() }
			is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { children() }
			is Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(node.literal) }
			is Heading -> {
				if (length > 0) append("\n\n")
				withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.15.em)) { children() }
			}
			is Paragraph -> {
				if (length > 0 && (node.parent !is ListItem || node.previous != null)) append("\n\n")
				children()
			}
			is ListBlock -> {
				var number = (node as? OrderedList)?.markerStartNumber ?: 1
				var item = node.firstChild
				while (item != null) {
					if (length > 0) append('\n')
					append("  ".repeat(depth))
					append(if (node is OrderedList) "${number++}. " else "• ")
					render(item, depth + 1)
					item = item.next
				}
			}
			is FencedCodeBlock -> append(node.literal)
			is IndentedCodeBlock -> append(node.literal)
			is HtmlInline -> append(node.literal)
			is HtmlBlock -> append(node.literal)
			else -> children()
		}
	}
	render(markdown.parse(source))
}
