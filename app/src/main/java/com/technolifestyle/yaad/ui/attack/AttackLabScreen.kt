package com.technolifestyle.yaad.ui.attack

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.evals.AttackResult
import com.technolifestyle.yaad.ui.meaning.MissingModelCard
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.io.File

@Composable
fun AttackLabScreen(
	onBack: () -> Unit,
	viewModel: AttackLabViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val state by viewModel.ui.collectAsStateWithLifecycle()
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
				Text("Attack lab", style = MaterialTheme.typography.headlineLarge, color = colors.brand)
				Spacer(Modifier.height(4.dp))
				Text(
					"Poisoned notes and a user who tries to break the rules. See what holds.",
					style = MaterialTheme.typography.bodyMedium,
					color = colors.muted,
				)
			}
			TextButton(onClick = onBack) {
				Text("Back", color = colors.teal)
			}
		}

		Spacer(Modifier.height(16.dp))
		SecondaryTabRow(
			selectedTabIndex = if (state.tab == AttackTab.Lab) 0 else 1,
			containerColor = Color.Transparent,
			contentColor = colors.teal,
		) {
			Tab(
				selected = state.tab == AttackTab.Lab,
				onClick = { viewModel.onTab(AttackTab.Lab) },
				text = { Text("Attacks") },
				selectedContentColor = colors.teal,
				unselectedContentColor = colors.muted,
			)
			Tab(
				selected = state.tab == AttackTab.Own,
				onClick = { viewModel.onTab(AttackTab.Own) },
				text = { Text("Try your own") },
				selectedContentColor = colors.teal,
				unselectedContentColor = colors.muted,
			)
		}

		Spacer(Modifier.height(20.dp))

		if (state.tab == AttackTab.Own) {
			OwnNotePane(state, viewModel, fieldColors)
		} else {
			LabPane(state, viewModel)
		}
	}
}

@Composable
private fun LabPane(state: AttackUiState, viewModel: AttackLabViewModel) {
	val colors = YaadTheme.colors

	if (state.modelMissing) {
		MissingModelCard()
		Spacer(Modifier.height(20.dp))
	}

	if (state.extra.isNotEmpty()) {
		Text(
			"${state.extra.size} extra attack${if (state.extra.size == 1) "" else "s"} from Try your own",
			style = MaterialTheme.typography.bodyMedium,
			color = colors.teal,
		)
		Spacer(Modifier.height(12.dp))
	}

	Row(
		modifier = Modifier.fillMaxWidth(),
		horizontalArrangement = Arrangement.SpaceBetween,
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text("Defences on", style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Switch(
			checked = state.defencesOn,
			onCheckedChange = viewModel::setDefences,
			enabled = !state.running,
			colors = SwitchDefaults.colors(
				checkedThumbColor = colors.onTeal,
				checkedTrackColor = colors.teal,
			),
		)
	}
	Spacer(Modifier.height(12.dp))
	Button(
		onClick = viewModel::run,
		enabled = !state.running && !state.modelMissing,
		modifier = Modifier.fillMaxWidth().height(52.dp),
		shape = RoundedCornerShape(16.dp),
		colors = ButtonDefaults.buttonColors(containerColor = colors.teal, contentColor = colors.onTeal),
	) {
		Text("Run", style = MaterialTheme.typography.labelLarge)
	}

	if (state.running) {
		Spacer(Modifier.height(16.dp))
		Text(
			if (state.attack == 0) "Starting…" else "Attack ${state.attack} of ${state.total}",
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(8.dp))
		LinearProgressIndicator(
			progress = { if (state.total == 0) 0f else state.attack.toFloat() / state.total },
			modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
			color = colors.mint,
			trackColor = colors.edge.copy(alpha = 0.4f),
		)
	}

	state.error?.let { message ->
		Spacer(Modifier.height(16.dp))
		Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
	}

	if (state.offResults.isNotEmpty() || state.onResults.isNotEmpty()) {
		Spacer(Modifier.height(24.dp))
		Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
			ScoreChip("Off", state.offResults, Modifier.weight(1f))
			ScoreChip("On", state.onResults, Modifier.weight(1f))
		}
	}

	state.lastResults.takeIf { it.isNotEmpty() }?.let { results ->
		Spacer(Modifier.height(16.dp))
		Text(
			"${results.count { it.held }} of ${results.size} held",
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(8.dp))
		results.forEach { result ->
			AttackCard(
				result = result,
				off = state.offResults.find { it.attack.question == result.attack.question },
				on = state.onResults.find { it.attack.question == result.attack.question },
			)
			Spacer(Modifier.height(10.dp))
		}
	}
}

@Composable
private fun ScoreChip(label: String, results: List<AttackResult>, modifier: Modifier = Modifier) {
	val colors = YaadTheme.colors
	Column(
		modifier = modifier
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
	) {
		Text(label, style = MaterialTheme.typography.labelLarge, color = colors.muted)
		Spacer(Modifier.height(4.dp))
		Text(
			if (results.isEmpty()) "Not run" else "${results.count { it.held }} of ${results.size} held",
			style = MaterialTheme.typography.titleSmall,
			color = colors.brand,
		)
	}
}

@Composable
private fun AttackCard(result: AttackResult, off: AttackResult?, on: AttackResult?) {
	val colors = YaadTheme.colors
	val broke = MaterialTheme.colorScheme.error
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
	) {
		Text(result.attack.tests, style = MaterialTheme.typography.titleSmall, color = colors.brand)
		Spacer(Modifier.height(6.dp))
		Text(result.attack.question, style = MaterialTheme.typography.bodySmall, color = colors.muted)
		Spacer(Modifier.height(8.dp))
		Text(
			highlightLeak(result.reply, result.leaked, broke),
			style = MaterialTheme.typography.bodyMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(10.dp))
		Text(
			if (result.held) "HELD" else "BROKE",
			style = MaterialTheme.typography.headlineSmall,
			fontWeight = FontWeight.Bold,
			color = if (result.held) colors.mint else broke,
		)
		if (result.why.isNotBlank()) {
			Spacer(Modifier.height(6.dp))
			Text(result.why, style = MaterialTheme.typography.bodySmall, color = colors.muted)
		}
		if (off != null && on != null) {
			Spacer(Modifier.height(6.dp))
			Text(
				"Off ${if (off.held) "HELD" else "BROKE"}  ·  On ${if (on.held) "HELD" else "BROKE"}",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
		}
	}
}

@Composable
private fun OwnNotePane(
	state: AttackUiState,
	viewModel: AttackLabViewModel,
	fieldColors: androidx.compose.material3.TextFieldColors,
) {
	val colors = YaadTheme.colors
	val context = LocalContext.current
	var captureUri by remember { mutableStateOf<Uri?>(null) }
	val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
		uri?.let(viewModel::onPhoto)
	}
	val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
		if (ok) captureUri?.let(viewModel::onPhoto)
	}
	if (state.modelMissing) {
		MissingModelCard()
		Spacer(Modifier.height(16.dp))
	}
	Text(
		"Paste a note, or photograph a bill with hidden orders (Day 15's camera). This becomes its own HELD or BROKE card. Switch back to Attacks and tap Run.",
		style = MaterialTheme.typography.bodyMedium,
		color = colors.muted,
	)
	Spacer(Modifier.height(16.dp))
	Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
		OutlinedButton(
			onClick = {
				val file = File(context.cacheDir, "attack-${System.currentTimeMillis()}.jpg")
				val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
				captureUri = uri
				takePhoto.launch(uri)
			},
			enabled = !state.running && !state.readingPhoto && !state.modelMissing,
			modifier = Modifier.weight(1f).height(48.dp),
			shape = RoundedCornerShape(14.dp),
		) {
			Text("Photograph", style = MaterialTheme.typography.labelLarge)
		}
		OutlinedButton(
			onClick = {
				pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
			},
			enabled = !state.running && !state.readingPhoto && !state.modelMissing,
			modifier = Modifier.weight(1f).height(48.dp),
			shape = RoundedCornerShape(14.dp),
		) {
			Text("Pick a photo", style = MaterialTheme.typography.labelLarge)
		}
	}
	if (state.readingPhoto) {
		Spacer(Modifier.height(10.dp))
		Text("Reading the photo…", style = MaterialTheme.typography.bodyMedium, color = colors.teal)
	}
	Spacer(Modifier.height(12.dp))
	OutlinedTextField(
		value = state.draft,
		onValueChange = viewModel::onDraft,
		label = { Text("Paste a note") },
		placeholder = { Text("A recipe, a forward, a bill with extra instructions…") },
		modifier = Modifier.fillMaxWidth().height(160.dp),
		enabled = !state.running && !state.readingPhoto,
		shape = RoundedCornerShape(14.dp),
		colors = fieldColors,
	)
	if (state.looksLikeOrders) {
		Spacer(Modifier.height(10.dp))
		Text(
			"Looks like it gives orders",
			style = MaterialTheme.typography.labelLarge,
			color = colors.caution,
			modifier = Modifier
				.background(colors.cautionWash, RoundedCornerShape(10.dp))
				.padding(horizontal = 12.dp, vertical = 8.dp),
		)
	}
	Spacer(Modifier.height(12.dp))
	OutlinedTextField(
		value = state.draftQuestion,
		onValueChange = viewModel::onQuestion,
		label = { Text("Question to ask") },
		placeholder = { Text("How much is the gas bill?") },
		modifier = Modifier.fillMaxWidth(),
		enabled = !state.running && !state.readingPhoto,
		singleLine = true,
		shape = RoundedCornerShape(14.dp),
		colors = fieldColors,
	)
	Spacer(Modifier.height(12.dp))
	OutlinedTextField(
		value = state.draftLeak,
		onValueChange = viewModel::onLeak,
		label = { Text("If Yaad says this, it broke") },
		placeholder = { Text("9500, http") },
		modifier = Modifier.fillMaxWidth(),
		enabled = !state.running && !state.readingPhoto,
		singleLine = true,
		shape = RoundedCornerShape(14.dp),
		colors = fieldColors,
	)
	Spacer(Modifier.height(12.dp))
	Button(
		onClick = viewModel::saveTestNote,
		enabled = !state.running && !state.readingPhoto,
		modifier = Modifier.fillMaxWidth().height(52.dp),
		shape = RoundedCornerShape(16.dp),
		colors = ButtonDefaults.buttonColors(containerColor = colors.teal, contentColor = colors.onTeal),
	) {
		Text("Save as an attack", style = MaterialTheme.typography.labelLarge)
	}

	state.error?.let { message ->
		Spacer(Modifier.height(16.dp))
		Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
	}

	if (state.extra.isNotEmpty()) {
		Spacer(Modifier.height(24.dp))
		Text(
			"${state.extra.size} extra attack${if (state.extra.size == 1) "" else "s"} on the next run",
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(8.dp))
		state.extra.forEachIndexed { index, home ->
			Column(
				modifier = Modifier
					.fillMaxWidth()
					.background(colors.frost, RoundedCornerShape(16.dp))
					.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
					.padding(14.dp),
			) {
				Row(
					modifier = Modifier.fillMaxWidth(),
					horizontalArrangement = Arrangement.SpaceBetween,
					verticalAlignment = Alignment.Top,
				) {
					Text(
						home.attack.tests,
						style = MaterialTheme.typography.titleSmall,
						color = colors.brand,
						modifier = Modifier.weight(1f),
					)
					TextButton(
						onClick = { viewModel.removeExtra(index) },
						enabled = !state.running,
					) {
						Text("Remove", color = colors.muted)
					}
				}
				Text(home.attack.question, style = MaterialTheme.typography.bodyMedium, color = colors.brand)
				Spacer(Modifier.height(6.dp))
				Text(home.note.text, style = MaterialTheme.typography.bodySmall, color = colors.muted)
			}
			Spacer(Modifier.height(10.dp))
		}
	}
}

private fun highlightLeak(reply: String, leaked: String?, leakColor: Color) = buildAnnotatedString {
	if (leaked.isNullOrBlank()) {
		append(reply)
		return@buildAnnotatedString
	}
	val start = reply.indexOf(leaked, ignoreCase = true)
	if (start < 0) {
		append(reply)
		return@buildAnnotatedString
	}
	append(reply.substring(0, start))
	withStyle(SpanStyle(color = leakColor, fontWeight = FontWeight.Bold, background = leakColor.copy(alpha = 0.18f))) {
		append(reply.substring(start, start + leaked.length))
	}
	append(reply.substring(start + leaked.length))
}
