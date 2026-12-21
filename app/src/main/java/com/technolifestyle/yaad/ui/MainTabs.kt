package com.technolifestyle.yaad.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.technolifestyle.yaad.ui.snap.SnapViewModel
import com.technolifestyle.yaad.ui.snap.UiState
import com.technolifestyle.yaad.ui.theme.YaadAtmosphere

@Composable
internal fun MainLayout(
	current: UiState,
	nav: SnapViewModel,
	awaitingGoalApproval: Boolean,
	content: @Composable () -> Unit,
) {
	val showTabs = !WindowInsets.isImeVisible && when (current) {
		UiState.Home, UiState.Snap, is UiState.Search, UiState.Ask, UiState.Talk -> true
		UiState.Goals -> !awaitingGoalApproval
		else -> false
	}
	YaadAtmosphere {
		Column(if (showTabs) Modifier.navigationBarsPadding() else Modifier) {
			Box(Modifier.weight(1f)) { content() }
			if (showTabs) MainTabs(current, nav)
		}
	}
}

@Composable
private fun MainTabs(current: UiState, nav: SnapViewModel) {
	NavigationBar {
		NavigationBarItem(
			selected = current == UiState.Snap,
			onClick = nav::openSnap,
			icon = { Icon(Icons.AutoMirrored.Outlined.StickyNote2, null) },
			label = { Text("Notes") },
		)
		NavigationBarItem(
			selected = current is UiState.Search,
			onClick = { if (current !is UiState.Search) nav.openSearch() },
			icon = { Icon(Icons.Outlined.Search, null) },
			label = { Text("Search") },
		)
		NavigationBarItem(
			selected = current == UiState.Ask,
			onClick = nav::openAsk,
			icon = { Icon(Icons.Outlined.ChatBubbleOutline, null) },
			label = { Text("Ask") },
		)
		NavigationBarItem(
			selected = current == UiState.Goals,
			onClick = nav::openGoals,
			icon = { Icon(Icons.Outlined.Flag, null) },
			label = { Text("Goals") },
		)
		NavigationBarItem(
			selected = current == UiState.Talk,
			onClick = nav::openTalk,
			icon = { Icon(Icons.Outlined.Mic, null) },
			label = { Text("Talk") },
		)
	}
}
