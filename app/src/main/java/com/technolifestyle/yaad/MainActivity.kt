package com.technolifestyle.yaad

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.ui.snap.ErrorScreen
import com.technolifestyle.yaad.ui.snap.NotesScreen
import com.technolifestyle.yaad.ui.snap.ReviewScreen
import com.technolifestyle.yaad.ui.snap.SizeReportScreen
import com.technolifestyle.yaad.ui.snap.SnapViewModel
import com.technolifestyle.yaad.ui.snap.UiState
import com.technolifestyle.yaad.ui.snap.UnreadableScreen
import com.technolifestyle.yaad.ui.theme.YaadTheme

class MainActivity : ComponentActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		enableEdgeToEdge()
		setContent {
			YaadTheme {
				val viewModel: SnapViewModel = viewModel()
				val uiState by viewModel.uiState.collectAsStateWithLifecycle()
				val notes by viewModel.notes.collectAsStateWithLifecycle()

				AnimatedContent(
					targetState = uiState,
					modifier = Modifier.fillMaxSize(),
					transitionSpec = {
						val forward = targetState !is UiState.Idle &&
							targetState !is UiState.Reading &&
							targetState !is UiState.Comparing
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
							is UiState.Review -> "review"
							is UiState.SizeReport -> "size-report"
							UiState.Unreadable -> "unreadable"
							is UiState.Error -> "error"
						}
					},
					label = "screen",
				) { state ->
					when (state) {
						is UiState.Idle, is UiState.Reading, is UiState.Comparing ->
							NotesScreen(
								notes = notes,
								busyMessage = when (state) {
									is UiState.Reading -> "Reading photo…"
									is UiState.Comparing -> "Comparing sizes…"
									else -> null
								},
								onPhotoReady = viewModel::onPhotoSelected,
								onCompareSizes = viewModel::onCompareSizes,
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
}
