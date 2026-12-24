package com.technolifestyle.yaad.ui.costs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.budgeting.CallCost
import com.technolifestyle.yaad.budgeting.FeatureShare
import com.technolifestyle.yaad.budgeting.featureLabel
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.util.Locale

@Composable
fun CostsScreen(
	onBack: () -> Unit,
	viewModel: CostsViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val state by viewModel.ui.collectAsStateWithLifecycle()
	LaunchedEffect(Unit) { viewModel.refresh() }
	val fields = OutlinedTextFieldDefaults.colors(
		focusedBorderColor = colors.teal,
		unfocusedBorderColor = colors.edge,
		focusedLabelColor = colors.teal,
		unfocusedLabelColor = colors.muted,
		cursorColor = colors.teal,
		focusedTextColor = colors.brand,
		unfocusedTextColor = colors.brand,
		focusedContainerColor = colors.frost,
		unfocusedContainerColor = colors.frost.copy(alpha = 0.7f),
	)

	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.verticalScroll(rememberScrollState())
			.padding(20.dp),
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.Top,
		) {
			Column(modifier = Modifier.weight(1f)) {
				Text("Costs", style = MaterialTheme.typography.headlineLarge, color = colors.brand)
				Spacer(Modifier.height(4.dp))
				Text(
					"What Gemini spent today, and what a month of users would cost.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
			}
			TextButton(onClick = onBack) {
				Text("Back", color = colors.teal)
			}
		}

		Spacer(Modifier.height(20.dp))
		SpendCard(state)
		Spacer(Modifier.height(16.dp))
		RateField(state.rupeesPerDollar, fields, viewModel::onRate)
		Spacer(Modifier.height(16.dp))
		FeatureBars(state.snapshot.features, state.rate)
		Spacer(Modifier.height(16.dp))
		StatRow(state)
		Spacer(Modifier.height(16.dp))
		WhatIfCard(state, fields, viewModel::onUsers, viewModel::onQuestions)
		Spacer(Modifier.height(16.dp))
		CallsCard(state.snapshot.calls, state.rate)
	}
}

@Composable
private fun SpendCard(state: CostsUiState) {
	val colors = YaadTheme.colors
	val over = state.used > 1f
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(16.dp),
	) {
		Text("Today", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Spacer(Modifier.height(6.dp))
		Text(
			"${inr(state.spentInr)} of ${inr(state.limitInr)}  ·  ${usd(state.snapshot.spentUsd)} of ${usd(state.snapshot.limitUsd)}",
			style = MaterialTheme.typography.bodyMedium,
			color = if (over) MaterialTheme.colorScheme.error else colors.muted,
		)
		Spacer(Modifier.height(10.dp))
		LinearProgressIndicator(
			progress = { state.used.coerceIn(0f, 1f) },
			modifier = Modifier.fillMaxWidth().height(8.dp),
			color = if (over) MaterialTheme.colorScheme.error else colors.mint,
			trackColor = colors.edge.copy(alpha = 0.4f),
		)
	}
}

@Composable
private fun RateField(
	value: String,
	colors: androidx.compose.material3.TextFieldColors,
	onChange: (String) -> Unit,
) {
	OutlinedTextField(
		value = value,
		onValueChange = onChange,
		label = { Text("Rupees per dollar") },
		keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
		singleLine = true,
		modifier = Modifier.fillMaxWidth(),
		colors = colors,
	)
}

@Composable
private fun FeatureBars(features: List<FeatureShare>, rate: Double) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp),
	) {
		Text("By feature", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		if (features.isEmpty()) {
			Text("No Gemini calls yet today.", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
		} else {
			features.forEach { row ->
				Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
					Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
						Text(featureLabel(row.feature), style = MaterialTheme.typography.bodyMedium, color = colors.brand)
						Text(
							"${(row.share * 100).toInt()}%  ·  ${inr(row.usd * rate)}",
							style = MaterialTheme.typography.bodySmall,
							color = colors.muted,
						)
					}
					LinearProgressIndicator(
						progress = { row.share.coerceIn(0f, 1f) },
						modifier = Modifier.fillMaxWidth().height(6.dp),
						color = colors.teal,
						trackColor = colors.edge.copy(alpha = 0.4f),
					)
				}
			}
		}
	}
}

@Composable
private fun StatRow(state: CostsUiState) {
	Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
		val ratePct = (state.snapshot.cacheRate * 100).toInt()
		val hits = state.snapshot.cacheHits
		StatCard(
			Modifier.weight(1f),
			title = "Cache rate",
			body = "$ratePct% of input came from the cache",
		)
		StatCard(
			Modifier.weight(1f),
			title = "Cache hits",
			body = "$hits ${if (hits == 1) "answer" else "answers"} for free",
		)
		StatCard(
			Modifier.weight(1f),
			title = "Per answer",
			body = state.snapshot.avgUsd?.let { "${inr(it * state.rate)}  ·  ${usd(it)}" } ?: "—",
		)
	}
}

@Composable
private fun StatCard(modifier: Modifier, title: String, body: String) {
	val colors = YaadTheme.colors
	Column(
		modifier = modifier
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(12.dp),
		verticalArrangement = Arrangement.spacedBy(6.dp),
	) {
		Text(title, style = MaterialTheme.typography.labelLarge, color = colors.muted)
		Text(body, style = MaterialTheme.typography.bodySmall, color = colors.brand)
	}
}

@Composable
private fun WhatIfCard(
	state: CostsUiState,
	colors: androidx.compose.material3.TextFieldColors,
	onUsers: (String) -> Unit,
	onQuestions: (String) -> Unit,
) {
	val yaad = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(yaad.frost, RoundedCornerShape(16.dp))
			.border(1.dp, yaad.edge, RoundedCornerShape(16.dp))
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(10.dp),
	) {
		Text("What if", style = MaterialTheme.typography.titleMedium, color = yaad.brand)
		Text(
			"Users × questions per day × 30 × today's average answer.",
			style = MaterialTheme.typography.bodySmall,
			color = yaad.muted,
		)
		Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
			OutlinedTextField(
				value = state.users,
				onValueChange = onUsers,
				label = { Text("Users") },
				keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
				singleLine = true,
				modifier = Modifier.weight(1f),
				colors = colors,
			)
			OutlinedTextField(
				value = state.questionsPerDay,
				onValueChange = onQuestions,
				label = { Text("Questions / day") },
				keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
				singleLine = true,
				modifier = Modifier.weight(1f),
				colors = colors,
			)
		}
		Text(
			"${inr(state.monthlyInr)} a month  ·  ${usd(state.monthUsd)}",
			style = MaterialTheme.typography.titleSmall,
			color = yaad.brand,
		)
	}
}

@Composable
private fun CallsCard(calls: List<CallCost>, rate: Double) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(10.dp),
	) {
		Text("Last ${calls.size.coerceAtMost(20)} calls", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		if (calls.isEmpty()) {
			Text("Nothing recorded yet.", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
		} else {
			calls.forEach { call ->
				Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
					Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
						Text(featureLabel(call.feature), style = MaterialTheme.typography.bodyMedium, color = colors.brand)
						Text(inr(call.usd * rate), style = MaterialTheme.typography.bodySmall, color = colors.muted)
					}
					Text(
						"in ${call.input} · cached ${call.cached} · out ${call.output}  ·  ${usd(call.usd)}",
						style = MaterialTheme.typography.bodySmall,
						color = colors.muted,
					)
				}
			}
		}
	}
}

private fun usd(value: Double): String = "$" + String.format(Locale.US, "%.4f", value)

private fun inr(value: Double): String = "₹" + String.format(Locale.US, "%.2f", value)
