package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/** Empty screen: the character, one plain sentence, and at most one clear next action. */
@Composable
fun EmptyState(
    mascot: Mascot,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val c = StackUpTheme.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MascotImage(mascot, Dimens.emptyMascot, decorative = true)
        Text(title, style = StackUpTheme.type.h2, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(body, style = StackUpTheme.type.body, color = c.ink2, textAlign = TextAlign.Center)
        action?.invoke()
    }
}
