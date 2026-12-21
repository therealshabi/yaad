package com.technolifestyle.yaad.ui.snap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.ui.meaning.MissingModelCard
import com.technolifestyle.yaad.ui.theme.NightVoid
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
	note: Note,
	unsure: List<String>,
	similar: List<Pair<Note, Float>> = emptyList(),
	similarLoading: Boolean = false,
	tagging: Boolean = false,
	modelMissing: Boolean = false,
	duplicateOffer: Pair<Note, Float>? = null,
	highlightQuote: String? = null,
	onNoteChange: ((Note) -> Note) -> Unit,
	onSave: () -> Unit,
	onDiscard: () -> Unit,
	onSimilarClick: (Note) -> Unit = {},
	onOpenDuplicate: () -> Unit = {},
	onSaveAnyway: () -> Unit = {},
	onDismissDuplicate: () -> Unit = {},
) {
	val colors = YaadTheme.colors
	var zoomOpen by remember { mutableStateOf(false) }
	var datePickerOpen by remember { mutableStateOf(false) }

	val fieldColors = OutlinedTextFieldDefaults.colors(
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
			.navigationBarsPadding(),
	) {
		Column(
			modifier = Modifier
				.fillMaxSize()
				.verticalScroll(rememberScrollState())
				.padding(horizontal = 20.dp, vertical = 16.dp),
		) {
				Text(
					text = "Review",
					style = MaterialTheme.typography.headlineLarge,
					color = colors.brand,
				)
				Spacer(Modifier.height(4.dp))
				Text(
					text = "Confirm what Gemini read",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)

				Spacer(Modifier.height(12.dp))
				if (!highlightQuote.isNullOrBlank()) {
					HighlightedQuote(note = note, quote = highlightQuote)
					Spacer(Modifier.height(16.dp))
				}
				when {
					tagging -> Text(
						text = "Tagging…",
						style = MaterialTheme.typography.labelLarge,
						color = colors.muted,
					)

					note.tag.isNotBlank() -> Text(
						text = "Tag · ${note.tag.replaceFirstChar { it.titlecase() }}",
						style = MaterialTheme.typography.labelLarge,
						color = colors.teal,
						modifier = Modifier
							.background(colors.mint.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
							.padding(horizontal = 10.dp, vertical = 6.dp),
					)
				}

				Spacer(Modifier.height(20.dp))

				if (!note.photoPath.isNullOrBlank()) {
					Box(
						modifier = Modifier
							.fillMaxWidth()
							.height(240.dp)
							.clip(RoundedCornerShape(22.dp))
							.border(1.dp, colors.edge, RoundedCornerShape(22.dp))
							.clickable { zoomOpen = true },
					) {
						AsyncImage(
							model = note.photoPath,
							contentDescription = "Photo — tap to zoom",
							contentScale = ContentScale.Crop,
							modifier = Modifier.fillMaxSize(),
						)
						Box(
							modifier = Modifier
								.align(Alignment.BottomStart)
								.padding(14.dp)
								.background(NightVoid.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
								.padding(horizontal = 10.dp, vertical = 5.dp),
						) {
							Text(
								text = "Tap to zoom",
								style = MaterialTheme.typography.labelSmall,
								color = Color.White,
							)
						}
					}
				} else {
					Box(
						modifier = Modifier
							.fillMaxWidth()
							.height(120.dp)
							.clip(RoundedCornerShape(22.dp))
							.background(colors.panel)
							.border(1.dp, colors.edge, RoundedCornerShape(22.dp)),
						contentAlignment = Alignment.Center,
					) {
						Text(
							text = "Typed note · no photo",
							style = MaterialTheme.typography.bodyMedium,
							color = colors.muted,
						)
					}
				}

				Spacer(Modifier.height(18.dp))

				if (unsure.isNotEmpty()) {
					Column(
						modifier = Modifier
							.fillMaxWidth()
							.background(colors.cautionWash, RoundedCornerShape(16.dp))
							.border(
								1.dp,
								colors.caution.copy(alpha = 0.45f),
								RoundedCornerShape(16.dp),
							)
							.padding(14.dp),
					) {
						Text(
							text = "Please check:",
							style = MaterialTheme.typography.titleSmall,
							color = colors.brand,
						)
						Spacer(Modifier.height(6.dp))
						Text(
							text = unsure.joinToString(" · "),
							style = MaterialTheme.typography.bodyMedium,
							color = colors.brand.copy(alpha = 0.85f),
						)
					}
					Spacer(Modifier.height(16.dp))
				}

				OutlinedTextField(
					value = note.title,
					onValueChange = { value -> onNoteChange { it.copy(title = value) } },
					label = { Text("Title") },
					modifier = Modifier.fillMaxWidth(),
					singleLine = true,
					shape = RoundedCornerShape(14.dp),
					colors = fieldColors,
				)

				Spacer(Modifier.height(12.dp))

				val dateLabel = note.date?.let { raw ->
					runCatching {
						LocalDate.parse(raw)
							.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
					}.getOrDefault(raw)
				}.orEmpty()

				Box(
					modifier = Modifier
						.fillMaxWidth()
						.clickable(
							interactionSource = remember { MutableInteractionSource() },
							indication = null,
						) { datePickerOpen = true },
				) {
					OutlinedTextField(
						value = dateLabel,
						onValueChange = {},
						enabled = false,
						label = { Text("Date") },
						modifier = Modifier.fillMaxWidth(),
						shape = RoundedCornerShape(14.dp),
						colors = OutlinedTextFieldDefaults.colors(
							disabledTextColor = colors.brand,
							disabledBorderColor = colors.edge,
							disabledLabelColor = colors.muted,
							disabledContainerColor = colors.frost.copy(alpha = 0.7f),
						),
					)
				}

				Spacer(Modifier.height(12.dp))

				OutlinedTextField(
					value = note.amount?.toString().orEmpty(),
					onValueChange = { value ->
						onNoteChange { it.copy(amount = value.toDoubleOrNull()) }
					},
					label = { Text("Amount") },
					modifier = Modifier.fillMaxWidth(),
					singleLine = true,
					keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
					shape = RoundedCornerShape(14.dp),
					colors = fieldColors,
				)

				Spacer(Modifier.height(12.dp))

				OutlinedTextField(
					value = note.todos,
					onValueChange = { value -> onNoteChange { it.copy(todos = value) } },
					label = { Text("To-dos") },
					modifier = Modifier
						.fillMaxWidth()
						.height(120.dp),
					minLines = 3,
					shape = RoundedCornerShape(14.dp),
					colors = fieldColors,
				)

				Spacer(Modifier.height(12.dp))

				OutlinedTextField(
					value = note.text,
					onValueChange = { value -> onNoteChange { it.copy(text = value) } },
					label = { Text("Text") },
					modifier = Modifier
						.fillMaxWidth()
						.height(160.dp),
					minLines = 4,
					shape = RoundedCornerShape(14.dp),
					colors = fieldColors,
				)

				Spacer(Modifier.height(10.dp))

				Text(
					text = "Photos are sent to Gemini to be read.",
					style = MaterialTheme.typography.bodySmall,
					color = colors.muted,
				)

				Spacer(Modifier.height(24.dp))

				SimilarNotesSection(
					similar = similar,
					loading = similarLoading,
					modelMissing = modelMissing,
					onSimilarClick = onSimilarClick,
				)

				Spacer(Modifier.height(28.dp))

				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.spacedBy(12.dp),
				) {
					OutlinedButton(
						onClick = onDiscard,
						modifier = Modifier
							.weight(1f)
							.height(52.dp),
						shape = RoundedCornerShape(16.dp),
						border = BorderStroke(1.dp, colors.edge),
						colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.brand),
					) {
						Text("Discard", style = MaterialTheme.typography.labelLarge)
					}
					Button(
						onClick = onSave,
						modifier = Modifier
							.weight(1f)
							.height(52.dp),
						shape = RoundedCornerShape(16.dp),
						colors = ButtonDefaults.buttonColors(
							containerColor = colors.teal,
							contentColor = colors.onTeal,
						),
					) {
						Text("Save", style = MaterialTheme.typography.labelLarge)
					}
				}

				Spacer(Modifier.height(12.dp))
		}
	}

	if (zoomOpen) {
		Dialog(
			onDismissRequest = { zoomOpen = false },
			properties = DialogProperties(usePlatformDefaultWidth = false),
		) {
			Box(
				modifier = Modifier
					.fillMaxSize()
					.background(NightVoid.copy(alpha = 0.94f))
					.clickable { zoomOpen = false },
				contentAlignment = Alignment.Center,
			) {
				AsyncImage(
					model = note.photoPath,
					contentDescription = null,
					contentScale = ContentScale.Fit,
					modifier = Modifier
						.fillMaxWidth()
						.padding(16.dp)
						.clip(RoundedCornerShape(12.dp)),
				)
			}
		}
	}

	if (duplicateOffer != null) {
		val (existing, score) = duplicateOffer
		AlertDialog(
			onDismissRequest = onDismissDuplicate,
			title = { Text("You may already have this") },
			text = {
				Text(
					"Closest match: “${existing.title}” (%.2f). Open it instead of saving a new note?"
						.format(score),
				)
			},
			confirmButton = {
				TextButton(onClick = onOpenDuplicate) {
					Text("Open it", color = colors.teal)
				}
			},
			dismissButton = {
				Row {
					TextButton(onClick = onDismissDuplicate) {
						Text("Cancel", color = colors.muted)
					}
					TextButton(onClick = onSaveAnyway) {
						Text("Save anyway", color = colors.brand)
					}
				}
			},
		)
	}

	if (datePickerOpen) {
		val initialMillis = note.date?.let { raw ->
			runCatching {
				LocalDate.parse(raw)
					.atStartOfDay(ZoneOffset.UTC)
					.toInstant()
					.toEpochMilli()
			}.getOrNull()
		}
		val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
		DatePickerDialog(
			onDismissRequest = { datePickerOpen = false },
			confirmButton = {
				TextButton(
					onClick = {
						val millis = datePickerState.selectedDateMillis
						val picked = millis?.let {
							Instant.ofEpochMilli(it)
								.atZone(ZoneOffset.UTC)
								.toLocalDate()
								.toString()
						}
						onNoteChange { it.copy(date = picked) }
						datePickerOpen = false
					},
				) {
					Text("OK", color = colors.teal)
				}
			},
			dismissButton = {
				TextButton(
					onClick = {
						onNoteChange { it.copy(date = null) }
						datePickerOpen = false
					},
				) {
					Text("Clear", color = colors.muted)
				}
			},
		) {
			DatePicker(state = datePickerState)
		}
	}
}

@Composable
private fun SimilarNotesSection(
	similar: List<Pair<Note, Float>>,
	loading: Boolean,
	modelMissing: Boolean,
	onSimilarClick: (Note) -> Unit,
) {
	val colors = YaadTheme.colors
	Text(
		text = "Similar notes",
		style = MaterialTheme.typography.titleLarge,
		color = colors.brand,
	)
	Spacer(Modifier.height(10.dp))

	when {
		modelMissing -> MissingModelCard()

		loading -> Text(
			text = "Loading model…",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)

		similar.isEmpty() -> Text(
			text = "No similar notes above the limit yet.",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)

		else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
			similar.forEach { (other, score) ->
				Row(
					modifier = Modifier
						.fillMaxWidth()
						.background(colors.frost, RoundedCornerShape(14.dp))
						.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
						.clickable { onSimilarClick(other) }
						.padding(horizontal = 14.dp, vertical = 12.dp),
					horizontalArrangement = Arrangement.SpaceBetween,
					verticalAlignment = Alignment.CenterVertically,
				) {
					Text(
						text = other.title,
						style = MaterialTheme.typography.titleMedium,
						color = colors.brand,
						modifier = Modifier.weight(1f),
					)
					Text(
						text = "%.2f".format(score),
						style = MaterialTheme.typography.labelLarge,
						color = colors.mint,
					)
				}
			}
		}
	}
}

@Composable
fun UnreadableScreen(onRetake: () -> Unit) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.padding(28.dp),
		verticalArrangement = Arrangement.Center,
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(
			text = "Yaad",
			style = MaterialTheme.typography.headlineMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(28.dp))
		Text(
			text = "I can't read this photo.",
			style = MaterialTheme.typography.headlineMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(10.dp))
		Text(
			text = "Try again with more light.",
			style = MaterialTheme.typography.bodyLarge,
			color = colors.muted,
		)
		Spacer(Modifier.height(36.dp))
		Button(
			onClick = onRetake,
			modifier = Modifier
				.fillMaxWidth()
				.height(52.dp),
			shape = RoundedCornerShape(16.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.teal,
				contentColor = colors.onTeal,
			),
		) {
			Text("Retake", style = MaterialTheme.typography.labelLarge)
		}
		Spacer(Modifier.height(18.dp))
		Text(
			text = "Photos are sent to Gemini to be read.",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
	}
}

@Composable
fun ErrorScreen(reason: String, onDismiss: () -> Unit) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.padding(28.dp),
		verticalArrangement = Arrangement.Center,
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Text(
			text = "Yaad",
			style = MaterialTheme.typography.headlineMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(28.dp))
		Text(
			text = reason,
			style = MaterialTheme.typography.bodyLarge,
			color = colors.brand,
		)
		Spacer(Modifier.height(36.dp))
		Button(
			onClick = onDismiss,
			modifier = Modifier
				.fillMaxWidth()
				.height(52.dp),
			shape = RoundedCornerShape(16.dp),
			colors = ButtonDefaults.buttonColors(
				containerColor = colors.teal,
				contentColor = colors.onTeal,
			),
		) {
			Text("OK", style = MaterialTheme.typography.labelLarge)
		}
	}
}

@Composable
private fun HighlightedQuote(note: Note, quote: String) {
	val colors = YaadTheme.colors
	val haystack = listOf(note.title, note.date.orEmpty(), note.todos, note.text)
		.filter { it.isNotBlank() }
		.joinToString("\n")
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.cautionWash, RoundedCornerShape(14.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(14.dp))
			.padding(14.dp),
	) {
		Text("Quote from Ask", style = MaterialTheme.typography.labelLarge, color = colors.muted)
		Spacer(Modifier.height(8.dp))
		Text(
			text = highlightQuote(haystack, quote, colors.caution.copy(alpha = 0.45f)),
			style = MaterialTheme.typography.bodyMedium,
			color = colors.brand,
		)
	}
}

private fun highlightQuote(text: String, quote: String, highlight: Color) = buildAnnotatedString {
	val needle = quote.trim()
	if (needle.isEmpty()) {
		append(text)
		return@buildAnnotatedString
	}
	val lower = text.lowercase()
	val find = needle.lowercase()
	var start = 0
	while (true) {
		val at = lower.indexOf(find, start)
		if (at < 0) {
			append(text.substring(start))
			break
		}
		append(text.substring(start, at))
		withStyle(SpanStyle(background = highlight, fontWeight = FontWeight.SemiBold)) {
			append(text.substring(at, at + needle.length))
		}
		start = at + needle.length
	}
}
