package io.github.harshaggarwal18.stackup.ui.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.Bubble
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackHeader
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.Tag
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FeatureSection(val title: String, val items: List<Pair<String, String>>)

/** Parses help/features.txt: "# Section" lines, then "Feature | how to use it" lines. */
fun parseFeatures(text: String): List<FeatureSection> {
    val out = mutableListOf<FeatureSection>()
    text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
        if (line.startsWith("# ")) out += FeatureSection(line.removePrefix("# ").trim(), emptyList())
        else {
            val i = line.indexOf('|')
            if (i > 0 && out.isNotEmpty()) {
                val last = out.removeAt(out.lastIndex)
                out += last.copy(items = last.items + (line.substring(0, i).trim() to line.substring(i + 1).trim()))
            }
        }
    }
    return out
}

/** Every feature in one line each, grouped the way people use the app. */
@Composable
fun FeaturesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val container = appContainer()
    val c = StackUpTheme.colors
    var sections by remember { mutableStateOf<List<FeatureSection>>(emptyList()) }
    LaunchedEffect(Unit) {
        sections = withContext(Dispatchers.IO) { context.assets.open("help/features.txt").bufferedReader().use { parseFeatures(it.readText()) } }
        container.settings.update { it.copy(seenTips = it.seenTips + "features") }
    }
    val tags = listOf(c.teal, c.coral, c.gold, c.sprout)
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "All features", tint = c.goldL,
            navigation = { StackIconButton(StackIcons.Back, "Back", onBack) },
            bubble = { Bubble("Everything StackUp does, one line each. No need to learn it all now.", it) },
            mascot = Mascot.CoachWritingNotebook,
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            sections.forEachIndexed { si, sec ->
                item(key = sec.title) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(sec.title.uppercase(), color = tags[si % tags.size], modifier = Modifier.padding(start = 4.dp).semantics { heading() })
                        StackCard(Modifier.fillMaxWidth()) {
                            Column {
                                sec.items.forEachIndexed { i, (name, how) ->
                                    if (i > 0) HorizontalDivider(color = c.soft, thickness = 2.dp)
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp).semantics(mergeDescendants = true) {}) {
                                        Text(name, style = StackUpTheme.type.bodyStrong, color = c.ink)
                                        Text(how, style = StackUpTheme.type.small, color = c.ink2)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
