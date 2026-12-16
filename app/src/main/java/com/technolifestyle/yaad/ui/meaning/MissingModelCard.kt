package com.technolifestyle.yaad.ui.meaning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.technolifestyle.yaad.ui.theme.YaadTheme

@Composable
fun MissingModelCard(modifier: Modifier = Modifier) {
	val colors = YaadTheme.colors
	Column(
		modifier = modifier
			.fillMaxWidth()
			.background(colors.frost, RoundedCornerShape(16.dp))
			.border(1.dp, colors.edge, RoundedCornerShape(16.dp))
			.padding(14.dp),
	) {
		Text(
			text = "Embedding model missing",
			style = MaterialTheme.typography.titleSmall,
			color = colors.brand,
		)
		Spacer(Modifier.height(6.dp))
		Text(
			text = "Put embeddinggemma-2-text-270m.litertlm in the app’s files folder, then reopen this screen.",
			style = MaterialTheme.typography.bodySmall,
			color = colors.muted,
		)
	}
}
