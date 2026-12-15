package com.technolifestyle.yaad

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.ui.snap.EngineCompareScreen
import com.technolifestyle.yaad.ui.snap.ErrorScreen
import com.technolifestyle.yaad.ui.snap.NotesScreen
import com.technolifestyle.yaad.ui.snap.ReviewScreen
import com.technolifestyle.yaad.ui.snap.SizeReportScreen
import com.technolifestyle.yaad.ui.snap.SnapViewModel
import com.technolifestyle.yaad.ui.snap.UiState
import com.technolifestyle.yaad.ui.snap.UnreadableScreen
import com.technolifestyle.yaad.ui.theme.YaadTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
	private val sharedImageUris = MutableStateFlow<List<Uri>>(emptyList())

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		sharedImageUris.value = extractSharedImageUris(intent)
		enableEdgeToEdge()
		setContent {
			YaadTheme {
				val viewModel: SnapViewModel = viewModel()
				val uiState by viewModel.uiState.collectAsStateWithLifecycle()
				val notes by viewModel.notes.collectAsStateWithLifecycle()
				val shareUris by sharedImageUris.collectAsStateWithLifecycle()

				LaunchedEffect(shareUris) {
					if (shareUris.isEmpty()) return@LaunchedEffect
					val uris = shareUris
					sharedImageUris.value = emptyList()
					when {
						uris.size >= 2 -> viewModel.onBillSidesSelected(uris.take(2))
						else -> viewModel.onPhotoSelected(uris.first())
					}
				}

				AnimatedContent(
					targetState = uiState,
					modifier = Modifier.fillMaxSize(),
					transitionSpec = {
						val forward = targetState !is UiState.Idle &&
							targetState !is UiState.Reading &&
							targetState !is UiState.Comparing &&
							targetState !is UiState.ComparingEngines
						if (forward) {
							(slideInHorizontally { it / 6 } + fadeIn()) togetherWith
								(slideOutHorizontally { -it / 8 } + fadeOut())
						} else {
							(slideInHorizontally { -it / 6 } + fadeIn()) togetherWith
								(slideOutHorizontally { it / 8 } + fadeOut())
						}
					},
					contentKey = { state ->
						when (state) {
							is UiState.Idle -> "idle"
							is UiState.Reading -> "reading"
							is UiState.Comparing -> "comparing"
							is UiState.ComparingEngines -> "comparing-engines"
							is UiState.Review -> "review"
							is UiState.SizeReport -> "size-report"
							is UiState.EngineReport -> "engine-report"
							UiState.Unreadable -> "unreadable"
							is UiState.Error -> "error"
						}
					},
					label = "screen",
				) { state ->
					when (state) {
						is UiState.Idle,
						is UiState.Reading,
						is UiState.Comparing,
						is UiState.ComparingEngines,
						->
							NotesScreen(
								notes = notes,
								busyMessage = when (state) {
									is UiState.Reading -> "Reading photo…"
									is UiState.Comparing -> "Comparing sizes…"
									is UiState.ComparingEngines -> "ML Kit vs Gemini…"
									else -> null
								},
								onPhotoReady = viewModel::onPhotoSelected,
								onBillSidesReady = viewModel::onBillSidesSelected,
								onCompareSizes = viewModel::onCompareSizes,
								onCompareEngines = viewModel::onCompareEngines,
								onNoteClick = viewModel::openNote,
							)

						is UiState.Review ->
							ReviewScreen(
								note = state.note,
								unsure = state.unsure,
								onNoteChange = viewModel::updateReview,
								onSave = viewModel::save,
								onDiscard = viewModel::discard,
							)

						is UiState.SizeReport ->
							SizeReportScreen(
								results = state.results,
								onDone = viewModel::retake,
							)

						is UiState.EngineReport ->
							EngineCompareScreen(
								results = state.results,
								onDone = viewModel::retake,
							)

						UiState.Unreadable ->
							UnreadableScreen(onRetake = viewModel::retake)

						is UiState.Error ->
							ErrorScreen(
								reason = state.reason,
								onDismiss = viewModel::dismissError,
							)
					}
				}
			}
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent)
		sharedImageUris.value = extractSharedImageUris(intent)
	}

	private fun extractSharedImageUris(intent: Intent?): List<Uri> {
		if (intent == null) return emptyList()
		return when (intent.action) {
			Intent.ACTION_SEND -> {
				@Suppress("DEPRECATION")
				listOfNotNull(intent.getParcelableExtra(Intent.EXTRA_STREAM))
			}

			Intent.ACTION_SEND_MULTIPLE -> {
				@Suppress("DEPRECATION")
				intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
					.orEmpty()
					.filterNotNull()
			}

			else -> emptyList()
		}
	}
}
