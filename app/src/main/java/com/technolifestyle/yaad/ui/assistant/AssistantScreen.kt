package com.technolifestyle.yaad.ui.assistant

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.technolifestyle.yaad.tools.ApprovalGate
import com.technolifestyle.yaad.ui.theme.YaadTheme

private val examplePrompts = listOf(
	"What bills do I have?",
	"Add a task to call the plumber",
	"Remind me to pay the rent tomorrow at 9",
	"Add a task to buy a gift and remind me on Friday at 6",
)

@Composable
fun AssistantScreen(
	onBack: () -> Unit,
	onOpenTasks: () -> Unit,
	viewModel: AssistantViewModel = viewModel(),
) {
	val colors = YaadTheme.colors
	val state by viewModel.ui.collectAsStateWithLifecycle()
	val pending by viewModel.gate.pending.collectAsStateWithLifecycle()
	val listState = rememberLazyListState()
	val context = LocalContext.current
	val lifecycleOwner = LocalLifecycleOwner.current
	val permission = rememberLauncherForActivityResult(
		ActivityResultContracts.RequestPermission(),
	) { granted ->
		val offerSettings = viewModel.ui.value.offerNotifyPermission
		viewModel.onNotificationPermission(granted)
		if (!granted && offerSettings) {
			context.startActivity(
				Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
					.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
			)
		}
	}

	DisposableEffect(lifecycleOwner) {
		val observer = LifecycleEventObserver { _, event ->
			if (event == Lifecycle.Event.ON_RESUME) viewModel.onReturnedToAssistant()
		}
		lifecycleOwner.lifecycle.addObserver(observer)
		onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
	}

	BackHandler(enabled = pending != null) { }

	LaunchedEffect(state.askNotifyPermission) {
		if (state.askNotifyPermission && Build.VERSION.SDK_INT >= 33) {
			permission.launch(Manifest.permission.POST_NOTIFICATIONS)
		}
	}

	LaunchedEffect(state.lines.size, pending != null, state.sending, state.error, state.offerNotifyPermission) {
		val last = listState.layoutInfo.totalItemsCount - 1
		if (last >= 0) listState.animateScrollToItem(last)
	}

	val fieldColors = OutlinedTextFieldDefaults.colors(
		focusedBorderColor = colors.teal,
		unfocusedBorderColor = colors.edge,
		focusedPlaceholderColor = colors.muted,
		unfocusedPlaceholderColor = colors.muted,
		cursorColor = colors.teal,
		focusedTextColor = colors.brand,
		unfocusedTextColor = colors.brand,
		focusedContainerColor = colors.frost,
		unfocusedContainerColor = colors.frost.copy(alpha = 0.7f),
	)
	val busy = state.sending || pending != null
	val empty = state.lines.isEmpty() && state.draft.isBlank() && !state.sending
	val canSend = !busy && state.draft.isNotBlank()

	Column(
		modifier = Modifier
			.fillMaxSize()
			.statusBarsPadding()
			.navigationBarsPadding()
			.imePadding(),
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 4.dp, vertical = 4.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			IconButton(onClick = onBack, enabled = pending == null) {
				Icon(
					Icons.AutoMirrored.Filled.ArrowBack,
					contentDescription = "Home",
					tint = if (pending == null) colors.brand else colors.muted,
				)
			}
			Text(
				"Assistant",
				style = MaterialTheme.typography.titleLarge,
				color = colors.brand,
				modifier = Modifier.weight(1f),
			)
			IconButton(onClick = onOpenTasks, enabled = pending == null) {
				Icon(
					Icons.Outlined.CheckBox,
					contentDescription = "Tasks",
					tint = if (pending == null) colors.teal else colors.muted,
				)
			}
		}

		LazyColumn(
			modifier = Modifier
				.weight(1f)
				.fillMaxWidth(),
			state = listState,
			contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
			verticalArrangement = Arrangement.spacedBy(8.dp),
		) {
			if (empty) {
				item {
					Text(
						"Ask about your notes, add a task, or set a reminder.",
						style = MaterialTheme.typography.bodyMedium,
						color = colors.muted,
					)
					Spacer(Modifier.height(12.dp))
					Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
						examplePrompts.forEach { prompt ->
							FilterChip(
								selected = false,
								onClick = { viewModel.send(prompt) },
								label = { Text(prompt) },
								colors = FilterChipDefaults.filterChipColors(
									containerColor = colors.frost,
									labelColor = colors.brand,
								),
								border = FilterChipDefaults.filterChipBorder(
									enabled = true,
									selected = false,
									borderColor = colors.edge,
									selectedBorderColor = colors.teal,
								),
							)
						}
					}
				}
			}

			itemsIndexed(state.lines) { _, line ->
				when (line) {
					is ChatLine.User -> ChatBubble(line.text, fromUser = true)
					is ChatLine.Assistant -> ChatBubble(line.text, fromUser = false)
					is ChatLine.Ran -> Text(
						line.text,
						style = MaterialTheme.typography.bodySmall,
						color = colors.muted,
						textAlign = TextAlign.Center,
						modifier = Modifier
							.fillMaxWidth()
							.padding(vertical = 2.dp),
					)
				}
			}

			if (state.sending && pending == null) {
				item {
					ChatBubble("…", fromUser = false)
				}
			}

			state.error?.let { message ->
				item {
					Text(message, style = MaterialTheme.typography.bodySmall, color = colors.caution)
				}
			}

			if (state.offerNotifyPermission) {
				item {
					Button(
						onClick = viewModel::requestNotifyPermission,
						enabled = !state.sending,
						shape = RoundedCornerShape(14.dp),
						colors = ButtonDefaults.buttonColors(
							containerColor = colors.teal,
							contentColor = colors.onTeal,
						),
					) {
						Text("Allow notifications")
					}
				}
			}
		}

		pending?.let { request ->
			ApprovalCard(
				request = request,
				onAllow = viewModel::allow,
				onDeny = viewModel::deny,
			)
		}

		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(horizontal = 12.dp, vertical = 10.dp),
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(8.dp),
		) {
			OutlinedTextField(
				value = state.draft,
				onValueChange = viewModel::onDraftChange,
				placeholder = { Text("Message") },
				modifier = Modifier
					.weight(1f)
					.heightIn(min = 56.dp),
				enabled = !busy,
				shape = RoundedCornerShape(28.dp),
				colors = fieldColors,
				singleLine = true,
			)
			IconButton(
				onClick = { viewModel.send() },
				enabled = canSend,
				modifier = Modifier
					.size(56.dp)
					.background(
						if (canSend) colors.teal else colors.edge.copy(alpha = 0.45f),
						CircleShape,
					),
			) {
				Icon(
					Icons.AutoMirrored.Filled.Send,
					contentDescription = "Send",
					tint = if (canSend) colors.onTeal else colors.muted,
				)
			}
		}
	}
}

@Composable
private fun ChatBubble(text: String, fromUser: Boolean) {
	val colors = YaadTheme.colors
	val shape = if (fromUser) {
		RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
	} else {
		RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
	}
	Row(
		modifier = Modifier.fillMaxWidth(),
		horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start,
	) {
		Box(
			modifier = Modifier
				.fillMaxWidth(0.82f)
				.background(if (fromUser) colors.teal else colors.frost, shape)
				.padding(horizontal = 14.dp, vertical = 10.dp),
		) {
			Text(
				text,
				style = MaterialTheme.typography.bodyLarge,
				color = if (fromUser) colors.onTeal else colors.brand,
			)
		}
	}
}

@Composable
private fun ApprovalCard(
	request: ApprovalGate.Request,
	onAllow: () -> Unit,
	onDeny: () -> Unit,
) {
	val colors = YaadTheme.colors
	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 4.dp)
			.background(colors.cautionWash, RoundedCornerShape(16.dp))
			.padding(16.dp),
	) {
		Text(
			request.text,
			style = MaterialTheme.typography.titleMedium,
			fontWeight = FontWeight.Bold,
			color = colors.brand,
		)
		Spacer(Modifier.height(12.dp))
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.spacedBy(10.dp),
		) {
			OutlinedButton(
				onClick = onDeny,
				modifier = Modifier
					.weight(1f)
					.height(48.dp),
				shape = RoundedCornerShape(14.dp),
			) {
				Text("Don't allow")
			}
			Button(
				onClick = onAllow,
				modifier = Modifier
					.weight(1f)
					.height(48.dp),
				shape = RoundedCornerShape(14.dp),
				colors = ButtonDefaults.buttonColors(
					containerColor = colors.teal,
					contentColor = colors.onTeal,
				),
			) {
				Text("Allow")
			}
		}
	}
}
