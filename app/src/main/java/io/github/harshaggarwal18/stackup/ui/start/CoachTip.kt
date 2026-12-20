package io.github.harshaggarwal18.stackup.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch

/**
 * A one-time tip shown where the feature is used, not in an up-front tutorial. "Got it" hides it for good;
 * Settings > Help > "Show tips again" brings all tips back.
 */
@Composable
fun CoachTip(key: String, text: String, modifier: Modifier = Modifier, mascot: Mascot = Mascot.CoachPointingDownRight) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val s = settings ?: return
    if (key in s.seenTips) return
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    StackCard(modifier.fillMaxWidth(), color = c.surface2) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (s.showMascots) MascotImage(mascot, 72.dp, Modifier.padding(end = 10.dp), decorative = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text, style = StackUpTheme.type.body, color = c.ink)
                StackButton("Got it", { scope.launch { container.settings.update { it.copy(seenTips = it.seenTips + key) } } }, kind = ButtonKind.Default)
            }
        }
    }
}
