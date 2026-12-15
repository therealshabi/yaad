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
import com.technolifestyle.yaad.EngineCompareResult
import com.technolifestyle.yaad.EngineSide
import com.technolifestyle.yaad.ui.theme.YaadAtmosphere
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun EngineCompareScreen(
	results: List<EngineCompareResult>,
	onDone: () -> Unit,
) {
	val colors = YaadTheme.colors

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
				text = "ML Kit vs Gemini",
				style = MaterialTheme.typography.headlineLarge,
				color = colors.brand,
			)
			Spacer(Modifier.height(4.dp))
			Text(
				text = "Same photos. Speed, accuracy, and what each one understands.",
				style = MaterialTheme.typography.bodyMedium,
				color = colors.muted,
			)

			Spacer(Modifier.height(20.dp))

			Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
				results.forEach { result ->
					PhotoCompareCard(result)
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
private fun PhotoCompareCard(result: EngineCompareResult) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp),
	) {
		Text(
			text = result.label,
			style = MaterialTheme.typography.titleLarge,
			color = colors.brand,
		)
		EngineBlock(name = "ML Kit", side = result.mlKit)
		EngineBlock(name = "Gemini", side = result.gemini)
	}
}

@Composable
private fun EngineBlock(name: String, side: EngineSide) {
	val colors = YaadTheme.colors
	Column {
		Text(
			text = "$name · ${side.ms} ms",
			style = MaterialTheme.typography.titleSmall,
			color = colors.teal,
		)
		Spacer(Modifier.height(4.dp))
		Text(
			text = side.understands,
			style = MaterialTheme.typography.labelMedium,
			color = colors.mint,
		)
		if (side.kind != null || side.title != null || side.date != null || side.amount != null) {
			Spacer(Modifier.height(4.dp))
			Text(
				text = buildString {
					side.kind?.let { append(it); append(" · ") }
					side.title?.let { append(it) }
					side.date?.let { append(" · "); append(it) }
					side.amount?.let { append(" · "); append(it) }
				},
				style = MaterialTheme.typography.bodySmall,
				color = colors.brand,
			)
		}
		side.todos?.let {
			Spacer(Modifier.height(2.dp))
			Text(
				text = "To-dos: ${it.replace("\n", " · ")}",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}
		Spacer(Modifier.height(6.dp))
		Text(
			text = side.text.ifBlank { "(no text)" }.let {
				if (it.length > 320) it.take(320) + "…" else it
			},
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
	}
}
