package com.technolifestyle.yaad.ui.snap

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.technolifestyle.yaad.database.Note
import com.technolifestyle.yaad.ui.theme.YaadAtmosphere
import com.technolifestyle.yaad.ui.theme.YaadTheme
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay

@Composable
fun NotesScreen(
	notes: List<Note>,
	busyMessage: String?,
	onPhotoReady: (Uri) -> Unit,
	onBillSidesReady: (List<Uri>) -> Unit,
	onCompareSizes: (Uri) -> Unit,
	onCompareEngines: (List<Uri>) -> Unit,
	onNoteClick: (Note) -> Unit,
) {
	val colors = YaadTheme.colors
	val context = LocalContext.current
	var snapMenuOpen by remember { mutableStateOf(false) }
	var captureUri by remember { mutableStateOf<Uri?>(null) }
	var brandVisible by remember { mutableStateOf(false) }
	val busy = busyMessage != null

	LaunchedEffect(Unit) {
		brandVisible = true
	}

	val pickPhoto = rememberLauncherForActivityResult(
		ActivityResultContracts.PickVisualMedia(),
	) { uri ->
		uri?.let(onPhotoReady)
	}

	val pickBillSides = rememberLauncherForActivityResult(
		ActivityResultContracts.PickMultipleVisualMedia(maxItems = 2),
	) { uris ->
		if (uris.isNotEmpty()) onBillSidesReady(uris)
	}

	val comparePhoto = rememberLauncherForActivityResult(
		ActivityResultContracts.PickVisualMedia(),
	) { uri ->
		uri?.let(onCompareSizes)
	}

	val compareEngines = rememberLauncherForActivityResult(
		ActivityResultContracts.PickMultipleVisualMedia(maxItems = 3),
	) { uris ->
		if (uris.isNotEmpty()) onCompareEngines(uris)
	}

	val takePhoto = rememberLauncherForActivityResult(
		ActivityResultContracts.TakePicture(),
	) { ok ->
		if (ok) captureUri?.let(onPhotoReady)
	}

	fun launchCamera() {
		val file = File(context.cacheDir, "snap-${System.currentTimeMillis()}.jpg")
		val uri = FileProvider.getUriForFile(
			context,
			"${context.packageName}.fileprovider",
			file,
		)
		captureUri = uri
		takePhoto.launch(uri)
	}

	YaadAtmosphere {
		Column(
			modifier = Modifier
				.fillMaxSize()
				.statusBarsPadding()
				.navigationBarsPadding(),
		) {
			AnimatedVisibility(
				visible = brandVisible,
				enter = fadeIn(tween(700)) + slideInVertically(
					animationSpec = tween(700, easing = FastOutSlowInEasing),
					initialOffsetY = { it / 8 },
				),
			) {
				Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
					Text(
						text = "Yaad",
						style = MaterialTheme.typography.displayMedium,
						color = colors.brand,
					)
					if (notes.isNotEmpty() && !busy) {
						Spacer(Modifier.height(4.dp))
						Text(
							text = "${notes.size} captured",
							style = MaterialTheme.typography.labelMedium,
							color = colors.muted,
						)
					}
				}
			}

			Box(
				modifier = Modifier
					.weight(1f)
					.fillMaxWidth(),
			) {
				when {
					busyMessage != null ->
						ReadingState(
							message = busyMessage,
							modifier = Modifier.align(Alignment.Center),
						)

					notes.isEmpty() -> EmptyState(modifier = Modifier.align(Alignment.Center))

					else -> {
						LazyColumn(
							contentPadding = PaddingValues(
								start = 20.dp,
								end = 20.dp,
								bottom = 108.dp,
								top = 4.dp,
							),
							verticalArrangement = Arrangement.spacedBy(10.dp),
						) {
							itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
								NoteRow(
									note = note,
									index = index,
									onClick = { onNoteClick(note) },
								)
							}
						}
					}
				}

				SnapButton(
					expanded = snapMenuOpen,
					onExpandChange = { snapMenuOpen = it },
					onTakePhoto = {
						snapMenuOpen = false
						launchCamera()
					},
					onChoosePhoto = {
						snapMenuOpen = false
						pickPhoto.launch(
							PickVisualMediaRequest(
								ActivityResultContracts.PickVisualMedia.ImageOnly,
							),
						)
					},
					onBillSides = {
						snapMenuOpen = false
						pickBillSides.launch(
							PickVisualMediaRequest(
								ActivityResultContracts.PickVisualMedia.ImageOnly,
							),
						)
					},
					onCompareSizes = {
						snapMenuOpen = false
						comparePhoto.launch(
							PickVisualMediaRequest(
								ActivityResultContracts.PickVisualMedia.ImageOnly,
							),
						)
					},
					onCompareEngines = {
						snapMenuOpen = false
						compareEngines.launch(
							PickVisualMediaRequest(
								ActivityResultContracts.PickVisualMedia.ImageOnly,
							),
						)
					},
					modifier = Modifier
						.align(Alignment.BottomEnd)
						.padding(24.dp),
				)
			}
		}
	}
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
	val colors = YaadTheme.colors
	var visible by remember { mutableStateOf(false) }
	LaunchedEffect(Unit) {
		delay(120)
		visible = true
	}

	AnimatedVisibility(
		visible = visible,
		enter = fadeIn(tween(600)) + scaleIn(
			initialScale = 0.96f,
			animationSpec = spring(dampingRatio = 0.85f, stiffness = 180f),
		),
		modifier = modifier.padding(horizontal = 32.dp),
	) {
		Column(horizontalAlignment = Alignment.CenterHorizontally) {
			Box(
				modifier = Modifier
					.size(72.dp)
					.border(1.dp, colors.edge, CircleShape)
					.background(colors.panel, CircleShape),
				contentAlignment = Alignment.Center,
			) {
				Box(
					modifier = Modifier
						.size(18.dp)
						.background(colors.mint, CircleShape),
				)
			}
			Spacer(Modifier.height(28.dp))
			Text(
				text = "Snap a bill, an invite or a whiteboard.",
				style = MaterialTheme.typography.bodyLarge,
				color = colors.muted,
			)
		}
	}
}

@Composable
private fun ReadingState(
	message: String,
	modifier: Modifier = Modifier,
) {
	val colors = YaadTheme.colors
	val pulse = rememberInfiniteTransition(label = "reading")
	val scale by pulse.animateFloat(
		initialValue = 0.92f,
		targetValue = 1.08f,
		animationSpec = infiniteRepeatable(
			animation = tween(1100, easing = FastOutSlowInEasing),
			repeatMode = RepeatMode.Reverse,
		),
		label = "pulse",
	)
	val ring by pulse.animateFloat(
		initialValue = 0.4f,
		targetValue = 1f,
		animationSpec = infiniteRepeatable(
			animation = tween(1600),
			repeatMode = RepeatMode.Restart,
		),
		label = "ring",
	)

	Column(
		modifier = modifier,
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		Box(contentAlignment = Alignment.Center) {
			Box(
				modifier = Modifier
					.size((88 * ring).dp)
					.border(1.dp, colors.teal.copy(alpha = 1f - ring), CircleShape),
			)
			Box(
				modifier = Modifier
					.size(56.dp)
					.scale(scale)
					.background(
						Brush.linearGradient(listOf(colors.teal, colors.mint)),
						CircleShape,
					),
			)
		}
		Spacer(Modifier.height(28.dp))
		Text(
			text = message,
			style = MaterialTheme.typography.titleMedium,
			color = colors.brand,
		)
		Spacer(Modifier.height(6.dp))
		Text(
			text = "Gemini is working on the photo",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
	}
}

@Composable
private fun NoteRow(
	note: Note,
	index: Int,
	onClick: () -> Unit,
) {
	val colors = YaadTheme.colors
	var visible by remember { mutableStateOf(false) }
	LaunchedEffect(note.id) {
		delay(40L * index.coerceAtMost(8))
		visible = true
	}

	AnimatedVisibility(
		visible = visible,
		enter = fadeIn(tween(420)) + slideInVertically(
			animationSpec = tween(420, easing = FastOutSlowInEasing),
			initialOffsetY = { it / 5 },
		),
		exit = fadeOut(),
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.clickable(onClick = onClick)
				.padding(vertical = 10.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Box(
				modifier = Modifier
					.width(3.dp)
					.height(52.dp)
					.background(
						Brush.verticalGradient(listOf(colors.mint, colors.teal)),
						RoundedCornerShape(2.dp),
					),
			)
			Spacer(Modifier.width(14.dp))
			AsyncImage(
				model = note.photoPath,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				modifier = Modifier
					.size(58.dp)
					.clip(RoundedCornerShape(12.dp))
					.border(1.dp, colors.edge, RoundedCornerShape(12.dp)),
			)
			Spacer(Modifier.width(14.dp))
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = note.title,
					style = MaterialTheme.typography.titleMedium,
					color = colors.brand,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
				note.date?.let { raw ->
					val label = runCatching {
						LocalDate.parse(raw)
							.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
					}.getOrDefault(raw)
					Spacer(Modifier.height(2.dp))
					Text(
						text = label,
						style = MaterialTheme.typography.bodySmall,
						color = colors.muted,
					)
				}
			}
			Spacer(Modifier.width(8.dp))
			KindMark(kind = note.kind)
		}
	}
}

@Composable
private fun KindMark(kind: String) {
	val colors = YaadTheme.colors
	Text(
		text = kind.replaceFirstChar { it.titlecase() },
		style = MaterialTheme.typography.labelSmall,
		color = colors.teal,
		modifier = Modifier
			.background(colors.mint.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
			.padding(horizontal = 10.dp, vertical = 6.dp),
	)
}

@Composable
private fun SnapButton(
	expanded: Boolean,
	onExpandChange: (Boolean) -> Unit,
	onTakePhoto: () -> Unit,
	onChoosePhoto: () -> Unit,
	onBillSides: () -> Unit,
	onCompareSizes: () -> Unit,
	onCompareEngines: () -> Unit,
	modifier: Modifier = Modifier,
) {
	val colors = YaadTheme.colors
	val press = rememberInfiniteTransition(label = "snapIdle")
	val breathe by press.animateFloat(
		initialValue = 1f,
		targetValue = 1.03f,
		animationSpec = infiniteRepeatable(
			animation = tween(2200, easing = FastOutSlowInEasing),
			repeatMode = RepeatMode.Reverse,
		),
		label = "breathe",
	)

	Box(modifier = modifier.scale(if (expanded) 1f else breathe)) {
		Row(
			modifier = Modifier
				.clip(RoundedCornerShape(28.dp))
				.background(
					Brush.horizontalGradient(listOf(colors.teal, colors.teal.copy(alpha = 0.92f))),
				)
				.clickable { onExpandChange(true) }
				.padding(horizontal = 22.dp, vertical = 16.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Box(
				modifier = Modifier
					.size(8.dp)
					.background(colors.mint, CircleShape),
			)
			Spacer(Modifier.width(12.dp))
			Text(
				text = "Snap",
				style = MaterialTheme.typography.labelLarge,
				color = colors.onTeal,
			)
		}

		DropdownMenu(
			expanded = expanded,
			onDismissRequest = { onExpandChange(false) },
			shape = RoundedCornerShape(16.dp),
			containerColor = colors.frost,
		) {
			DropdownMenuItem(
				text = {
					Text(
						"Take a photo",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.brand,
					)
				},
				leadingIcon = {
					Icon(Icons.Default.CameraAlt, contentDescription = null, tint = colors.teal)
				},
				onClick = onTakePhoto,
			)
			DropdownMenuItem(
				text = {
					Text(
						"Choose a photo",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.brand,
					)
				},
				leadingIcon = {
					Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = colors.teal)
				},
				onClick = onChoosePhoto,
			)
			DropdownMenuItem(
				text = {
					Text(
						"Front + back of a bill",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.brand,
					)
				},
				leadingIcon = {
					Icon(Icons.Default.Flip, contentDescription = null, tint = colors.teal)
				},
				onClick = onBillSides,
			)
			DropdownMenuItem(
				text = {
					Text(
						"Compare sizes",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.brand,
					)
				},
				leadingIcon = {
					Icon(Icons.Default.Straighten, contentDescription = null, tint = colors.teal)
				},
				onClick = onCompareSizes,
			)
			DropdownMenuItem(
				text = {
					Text(
						"ML Kit vs Gemini",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.brand,
					)
				},
				leadingIcon = {
					Icon(Icons.Default.Compare, contentDescription = null, tint = colors.teal)
				},
				onClick = onCompareEngines,
			)
		}
	}
}
