package com.technolifestyle.yaad.ui.snap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.technolifestyle.yaad.PhotoResult
import com.technolifestyle.yaad.SizeResult
import com.technolifestyle.yaad.parseNote
import com.technolifestyle.yaad.ui.theme.YaadAtmosphere
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun SizeReportScreen(
	results: List<SizeResult>,
	onDone: () -> Unit,
) {
	val colors = YaadTheme.colors
	val smallestOk = results
		.sortedBy { it.maxSide }
		.firstOrNull { parseNote(it.json, null) is PhotoResult.Read }

	YaadAtmosphere {
		Column(
			modifier = Modifier
				.fillMaxSize()
				.statusBarsPadding()
				.navigationBarsPadding()
				.verticalScroll(rememberScrollState())
				.padding(20.dp),
		) {
			Text(
				text = "Size compare",
				style = MaterialTheme.typography.headlineLarge,
				color = colors.brand,
			)
			Spacer(Modifier.height(4.dp))
			Text(
				text = "Handwritten: pick the smallest size that still reads correctly.",
				style = MaterialTheme.typography.bodyMedium,
				color = colors.muted,
			)

			Spacer(Modifier.height(20.dp))

			if (smallestOk != null) {
				Text(
					text = "Smallest that parses: ${smallestOk.maxSide}px",
					style = MaterialTheme.typography.titleMedium,
					color = colors.mint,
				)
				Spacer(Modifier.height(16.dp))
			}

			Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
				results.forEach { result ->
					SizeResultCard(result)
				}
			}

			Spacer(Modifier.height(28.dp))

			Button(
				onClick = onDone,
				modifier = Modifier
					.fillMaxWidth()
					.height(52.dp),
				shape = RoundedCornerShape(16.dp),
				colors = ButtonDefaults.buttonColors(
					containerColor = colors.teal,
					contentColor = colors.onTeal,
				),
			) {
				Text("Done", style = MaterialTheme.typography.labelLarge)
			}
		}
	}
}

@Composable
private fun SizeResultCard(result: SizeResult) {
	val colors = YaadTheme.colors
	val parsed = runCatching { parseNote(result.json, null) }.getOrNull()
	val readable = parsed is PhotoResult.Read
	val summary = when (parsed) {
		is PhotoResult.Read ->
			buildString {
				append(parsed.note.kind)
				append(" · ")
				append(parsed.note.title)
				if (parsed.unsure.isNotEmpty()) {
					append(" · unsure: ")
					append(parsed.unsure.joinToString(", "))
				}
			}

		PhotoResult.Unreadable -> "Unreadable"
		null -> "Parse failed"
	}

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
	) {
		Text(
			text = "${result.maxSide}px",
			style = MaterialTheme.typography.titleLarge,
			color = colors.brand,
		)
		Spacer(Modifier.height(6.dp))
		Text(
			text = "${result.kb} KB · ${result.ms} ms · tokens ${result.imageTokens ?: "—"}",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
		Spacer(Modifier.height(8.dp))
		Text(
			text = if (readable) "Reads OK" else "Does not read",
			style = MaterialTheme.typography.labelLarge,
			color = if (readable) colors.mint else colors.caution,
		)
		Spacer(Modifier.height(4.dp))
		Text(
			text = summary,
			style = MaterialTheme.typography.bodyMedium,
			color = colors.brand,
		)
		if (parsed is PhotoResult.Read && parsed.note.text.isNotBlank()) {
			Spacer(Modifier.height(8.dp))
			Text(
				text = parsed.note.text.take(280) + if (parsed.note.text.length > 280) "…" else "",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}
	}
}
