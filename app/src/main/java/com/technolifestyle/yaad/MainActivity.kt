package com.technolifestyle.yaad

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.ui.HomeScreen
import com.technolifestyle.yaad.ui.MainLayout
import com.technolifestyle.yaad.ui.ask.AskScreen
import com.technolifestyle.yaad.ui.attack.AttackLabScreen
import com.technolifestyle.yaad.ui.costs.CostsScreen
import com.technolifestyle.yaad.ui.exam.ExamScreen
import com.technolifestyle.yaad.ui.assistant.AssistantScreen
import com.technolifestyle.yaad.ui.goals.GoalsScreen
import com.technolifestyle.yaad.ui.goals.GoalsViewModel
import com.technolifestyle.yaad.ui.memory.MemoryScreen
import com.technolifestyle.yaad.ui.tasks.TasksScreen
import com.technolifestyle.yaad.ui.meaning.MeaningLabScreen
import com.technolifestyle.yaad.ui.meaning.SimilarityMapScreen
import com.technolifestyle.yaad.ui.search.SearchScreen
import com.technolifestyle.yaad.ui.search.SearchTestScreen
import com.technolifestyle.yaad.ui.snap.EngineCompareScreen
import com.technolifestyle.yaad.ui.snap.ErrorScreen
import com.technolifestyle.yaad.ui.snap.NotesScreen
import com.technolifestyle.yaad.ui.snap.ReviewScreen
import com.technolifestyle.yaad.ui.snap.SizeReportScreen
import com.technolifestyle.yaad.ui.snap.SnapViewModel
import com.technolifestyle.yaad.ui.snap.UiState
import com.technolifestyle.yaad.ui.snap.UnreadableScreen
import com.technolifestyle.yaad.ui.talk.TalkScreen
import com.technolifestyle.yaad.ui.theme.YaadTheme
import kotlinx.coroutines.flow.MutableStateFlow

private fun navDepth(state: UiState): Int = when (state) {
	is UiState.Home -> 0
	is UiState.Snap,
	is UiState.Reading,
	is UiState.Comparing,
	is UiState.ComparingEngines,
	is UiState.MeaningLab,
	is UiState.SimilarityMap,
	is UiState.Search,
	is UiState.Ask,
	is UiState.Assistant,
	is UiState.Tasks,
	is UiState.Goals,
	is UiState.Talk,
	is UiState.Memory,
	is UiState.Exam,
	is UiState.Attack,
	is UiState.Costs,
	-> 1

	else -> 2
}

private fun navKey(state: UiState): String = when (state) {
	is UiState.Home -> "home"
	is UiState.Snap,
	is UiState.Reading,
	is UiState.Comparing,
	is UiState.ComparingEngines,
	-> "snap"

	is UiState.MeaningLab -> "meaning-lab"
	is UiState.SimilarityMap -> "similarity-map"
	is UiState.Search -> "search"
	is UiState.SearchTest -> "search-test"
	is UiState.Ask -> "ask"
	is UiState.Assistant -> "assistant"
	is UiState.Tasks -> "tasks"
	is UiState.Goals -> "goals"
	is UiState.Talk -> "talk"
	is UiState.Memory -> "memory"
	is UiState.Exam -> "exam"
	is UiState.Attack -> "attack"
	is UiState.Costs -> "costs"
	is UiState.Review -> "review"
	is UiState.SizeReport -> "size-report"
	is UiState.EngineReport -> "engine-report"
	UiState.Unreadable -> "unreadable"
	is UiState.Error -> "error"
}

class MainActivity : ComponentActivity() {
	private val sharedImageUris = MutableStateFlow<List<Uri>>(emptyList())

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		sharedImageUris.value = extractSharedImageUris(intent)
		enableEdgeToEdge()
		setContent {
			YaadTheme {
				val viewModel: SnapViewModel = viewModel()
				val goals: GoalsViewModel = viewModel()
				val uiState by viewModel.uiState.collectAsStateWithLifecycle()
				val goalApproval by goals.gate.pending.collectAsStateWithLifecycle()
				val notes by viewModel.notes.collectAsStateWithLifecycle()
				val mapScores by viewModel.mapScores.collectAsStateWithLifecycle()
				val mapLoading by viewModel.mapLoading.collectAsStateWithLifecycle()
				val mapError by viewModel.mapError.collectAsStateWithLifecycle()
				val shareUris by sharedImageUris.collectAsStateWithLifecycle()

				LaunchedEffect(goals) {
					if (shareUris.isEmpty() && goals.shouldOpenRecovery() && viewModel.uiState.value == UiState.Home) {
						viewModel.openGoals()
					}
				}

				BackHandler(enabled = uiState !is UiState.Home) {
					viewModel.onBack()
				}

				LaunchedEffect(shareUris) {
					if (shareUris.isEmpty()) return@LaunchedEffect
					val uris = shareUris
					sharedImageUris.value = emptyList()
					when {
						uris.size >= 2 -> viewModel.onBillSidesSelected(uris.take(2))
						else -> viewModel.onPhotoSelected(uris.first())
					}
				}

				MainLayout(uiState, viewModel, awaitingGoalApproval = goalApproval != null) {
					AnimatedContent(
						targetState = uiState,
						modifier = Modifier.fillMaxSize(),
						transitionSpec = {
							val from = navDepth(initialState)
							val to = navDepth(targetState)
							val slide = tween<IntOffset>(durationMillis = 280, easing = FastOutSlowInEasing)
							val transform = when {
								to > from ->
									slideInHorizontally(slide) { full -> full } togetherWith
										slideOutHorizontally(slide) { full -> -full / 4 }

								to < from ->
									slideInHorizontally(slide) { full -> -full / 4 } togetherWith
										slideOutHorizontally(slide) { full -> full }

								else ->
									slideInHorizontally(slide) { full -> full / 5 } togetherWith
										slideOutHorizontally(slide) { full -> -full / 5 }
							}
							// clip=false so mid-list scroll capture isn't clipped by AnimatedContent
							transform.using(SizeTransform(clip = false) { _, _ -> snap() })
						},
						contentKey = ::navKey,
						label = "screen",
					) { state ->
					when (state) {
						is UiState.Home ->
							HomeScreen(
								onOpenSnap = viewModel::openSnap,
								onOpenSearch = { viewModel.openSearch() },
								onOpenAsk = viewModel::openAsk,
								onOpenAssistant = viewModel::openAssistant,
								onOpenTasks = { viewModel.openTasks() },
								onOpenGoals = viewModel::openGoals,
								onOpenMemory = { viewModel.openMemory() },
								onOpenMeaningLab = viewModel::openMeaningLab,
								onOpenSimilarityMap = viewModel::openSimilarityMap,
								onOpenExam = if (BuildConfig.DEBUG) viewModel::openExam else null,
								onOpenAttack = if (BuildConfig.DEBUG) viewModel::openAttack else null,
								onOpenCosts = if (BuildConfig.DEBUG) viewModel::openCosts else null,
							)

						is UiState.Snap,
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
								onBack = viewModel::goHome,
							)

						is UiState.Search ->
							SearchScreen(
								onBack = { viewModel.onBack() },
								onOpenNote = viewModel::openSearchNote,
								onOpenTest = viewModel::openSearchTest,
								initialQuery = state.query,
							)

						is UiState.SearchTest ->
							SearchTestScreen(onBack = { viewModel.openSearch() })

						is UiState.Ask ->
							AskScreen(
								onBack = viewModel::goHome,
								onOpenNote = viewModel::openAskNote,
								onSearchInstead = { words -> viewModel.openSearch(words, fromAsk = true) },
							)

						is UiState.Assistant ->
							AssistantScreen(
								onBack = viewModel::goHome,
								onOpenTasks = { viewModel.openTasks(fromAssistant = true) },
							)

						is UiState.Tasks ->
							TasksScreen(onBack = { viewModel.onBack() })

						is UiState.Goals ->
							GoalsScreen(
								viewModel = goals,
								onBack = viewModel::goHome,
								onOpenMemory = { viewModel.openMemory(fromGoals = true) },
							)

						UiState.Talk -> TalkScreen(onBack = viewModel::goHome)

						is UiState.Memory ->
							MemoryScreen(onBack = { viewModel.onBack() })

						is UiState.Exam ->
							ExamScreen(onBack = viewModel::goHome)

						is UiState.Attack ->
							AttackLabScreen(onBack = viewModel::goHome)

						is UiState.Costs ->
							CostsScreen(onBack = viewModel::goHome)

						is UiState.MeaningLab ->
							MeaningLabScreen(onBack = viewModel::goHome)

						is UiState.SimilarityMap ->
							SimilarityMapScreen(
								scores = mapScores,
								loading = mapLoading,
								error = mapError,
								onBack = viewModel::goHome,
							)

						is UiState.Review ->
							ReviewScreen(
								note = state.note,
								unsure = state.unsure,
								similar = state.similar,
								similarLoading = state.similarLoading,
								tagging = state.tagging,
								modelMissing = state.modelMissing,
								duplicateOffer = state.duplicateOffer,
								highlightQuote = state.highlightQuote,
								onNoteChange = viewModel::updateReview,
								onSave = viewModel::save,
								onDiscard = viewModel::discard,
								onSimilarClick = viewModel::openNote,
								onOpenDuplicate = viewModel::openDuplicate,
								onSaveAnyway = viewModel::saveAnyway,
								onDismissDuplicate = viewModel::dismissDuplicateOffer,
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
