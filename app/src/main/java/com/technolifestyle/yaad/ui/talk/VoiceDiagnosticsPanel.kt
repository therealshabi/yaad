package com.technolifestyle.yaad.ui.talk

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.androidengineers.agent_quickstart_android.rtc.VoiceDiagnostics
import com.androidengineers.agent_quickstart_android.rtc.VoiceTiming
import com.androidengineers.agent_quickstart_android.rtc.seconds
import com.technolifestyle.yaad.ui.theme.YaadTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceDiagnosticsPanel(diagnostics: VoiceDiagnostics) {
	val turns by diagnostics.turns.collectAsStateWithLifecycle()
	val latest = turns.firstOrNull() ?: return
	val approving = latest.approvalStart != null
	var expanded by remember { mutableStateOf(false) }
	LaunchedEffect(approving) { if (approving) expanded = false }
	val colors = YaadTheme.colors
	HorizontalDivider(color = colors.edge)
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.clickable(enabled = !approving) { expanded = true }
			.heightIn(min = 48.dp)
			.padding(horizontal = 16.dp, vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Text("Voice diagnostics", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.brand)
		Text(latest.summary(), style = MaterialTheme.typography.bodyMedium, color = colors.teal)
		if (!approving) Icon(Icons.Outlined.ExpandLess, contentDescription = "Open voice diagnostics", tint = colors.muted)
	}
	if (expanded && !approving) {
		ModalBottomSheet(onDismissRequest = { expanded = false }) {
			LazyColumn(
				Modifier.fillMaxWidth(),
				contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
				verticalArrangement = Arrangement.spacedBy(16.dp),
			) {
				item {
					Text("Voice diagnostics", style = MaterialTheme.typography.titleLarge, color = colors.brand)
					Text(
						"Last detected speech to first incoming agent audio. Estimates use 100 ms audio samples. " +
							"Stages use transcript arrival times and can overlap. A dash means no reliable timing.",
						Modifier.padding(top = 8.dp),
						style = MaterialTheme.typography.bodySmall,
						color = colors.muted,
					)
				}
				items(turns) { turn -> TurnDetails(turn) }
			}
		}
	}
}

@Composable
private fun TurnDetails(turn: VoiceTiming) {
	val colors = YaadTheme.colors
	Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
		HorizontalDivider(color = colors.edge)
		Text(
			"Session ${turn.session} · Turn ${turn.number}",
			style = MaterialTheme.typography.labelMedium,
			color = colors.muted,
		)
		Text(turn.question, style = MaterialTheme.typography.titleMedium, color = colors.brand)
		Text(turn.summary(), style = MaterialTheme.typography.titleMedium, color = colors.teal)
		Row(Modifier.fillMaxWidth()) {
			Stage("Hearing", turn.hearingMs, Modifier.weight(1f))
			Stage("Thinking", turn.thinkingMs, Modifier.weight(1f))
			Stage("Speaking", turn.speakingMs, Modifier.weight(1f))
		}
		if (turn.firstApproval != null) {
			Text(
				"Card appeared: ${turn.timeToApprovalMs.seconds()} · Approval wait: ${turn.approvalWaitMs.seconds()}",
				style = MaterialTheme.typography.bodySmall,
				color = colors.muted,
			)
			if (turn.withoutApprovalMs != null) {
				Text("Excluding approval: ${turn.withoutApprovalMs.seconds()}", color = colors.brand)
			}
		}
	}
}

@Composable
private fun Stage(label: String, duration: Long?, modifier: Modifier = Modifier) {
	val colors = YaadTheme.colors
	Column(modifier) {
		Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted)
		Text(duration.seconds(), style = MaterialTheme.typography.titleMedium, color = colors.brand)
	}
}
