package io.github.harshaggarwal18.stackup.ui.plan

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.plan.Match
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.domain.plan.ParsedPlan
import io.github.harshaggarwal18.stackup.domain.plan.PlanSetGroup
import io.github.harshaggarwal18.stackup.domain.plan.WeightSpec
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.ToggleChip
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch

private const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

fun groupText(g: PlanSetGroup, s: Settings): String {
    val parts = ArrayList<String>()
    parts += "${g.sets} ×"
    parts += when { g.amrap -> "max reps"; g.repsMin == null -> ""; g.repsMin == g.repsMax -> "${g.repsMin}"; else -> "${g.repsMin}–${g.repsMax}" }
    when (val w = g.weight) {
        is WeightSpec.Load -> parts += "@ ${w.value.stripTrailingZeros().toPlainString()} ${w.unit.symbol}"
        is WeightSpec.Bodyweight -> parts += if (w.added == null) "bodyweight" else "BW + ${w.added.stripTrailingZeros().toPlainString()} ${w.unit.symbol}"
        is WeightSpec.Percent -> parts += "@ ${w.x10 / 10.0}% of est. 1RM"
        null -> Unit
    }
    g.durationMs?.let { parts += Fmt.duration(it) }
    g.distanceMm?.let { parts += Fmt.distanceWithUnit(it, s.distanceUnit) }
    g.rpeX10?.let { parts += "RPE ${it / 10.0}" }
    g.rir?.let { parts += "RIR $it" }
    if (g.setType != io.github.harshaggarwal18.stackup.data.db.entity.SetType.NORMAL) parts += "(${Fmt.setTypeName(g.setType).lowercase()})"
    return parts.filter { it.isNotEmpty() }.joinToString(" ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanImportScreen(settings: Settings, onBack: () -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val repo = container.plans
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    val active by repo.state.collectAsStateWithLifecycle(null)
    var plan by remember { mutableStateOf<ParsedPlan?>(null) }
    val matches = remember { mutableStateMapOf<String, Match>() }
    val suggestions = remember { mutableStateMapOf<String, List<ExerciseEntity>>() }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Int?>(null) }

    fun load(p: ParsedPlan) {
        plan = p; matches.clear(); suggestions.clear(); status = null
        scope.launch {
            val found = repo.match(p)
            found.forEach { (ref, e) -> matches[ref] = if (e != null) Match.Existing(e) else Match.CreateCustom }
            found.filterValues { it == null }.keys.forEach { ref -> suggestions[ref] = repo.suggestions(ref) }
        }
    }
    val template = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(XLSX)) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            status = runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { repo.writeTemplate(it) }; "Template saved. Fill the Plan sheet (or give it to your trainer), then open it here." }
                .getOrElse { "Could not save: ${it.message}" }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(XLSX)) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            status = runCatching {
                val n = context.contentResolver.openOutputStream(uri, "wt")!!.use { repo.exportRoutines(it, settings.massUnit) }
                "$n routines saved in the template format. Give the file to your AI or trainer to change, then open it here to bring it back."
            }.getOrElse { "Could not save: ${it.message}" }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                val type = context.contentResolver.getType(uri).orEmpty()
                val head = context.contentResolver.openInputStream(uri)!!.use { io.github.harshaggarwal18.stackup.data.plan.readUpTo(it, 2) }
                val isXlsx = type == XLSX || (head.size == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte())
                load(context.contentResolver.openInputStream(uri)!!.use { repo.parseStream(it, isXlsx, settings.massUnit) })
            } catch (e: Exception) { status = "Could not read the file: ${e.message}" }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar("Import a plan", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            status?.let { StackCard(Modifier.fillMaxWidth(), color = c.goldL) { Text(it, Modifier.padding(14.dp), style = StackUpTheme.type.bodyStrong, color = c.onBright) } }
            active?.let { a ->
                StackCard(Modifier.fillMaxWidth(), color = c.tealL) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Following “${a.name}”", style = StackUpTheme.type.h3, color = c.onBright)
                        Text("Next: ${a.current?.title ?: "—"} (day ${a.next + 1} of ${a.items.size}, round ${a.round})", style = StackUpTheme.type.body, color = c.onBright)
                        StackButton("Stop following this plan", { confirmStop = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Default)
                    }
                }
            }
            val p = plan
            if (p == null) {
                Row {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("1. Get the template", style = StackUpTheme.type.h3, color = c.ink)
                        Muted("An Excel file with a Plan sheet to fill, the rules, every exercise StackUp knows and an example. Give it to your trainer, or use the AI instructions with any chat assistant.")
                    }
                    MascotImage(Mascot.CoachWritingNotebook, 100.dp, decorative = true)
                }
                StackButton("Save Excel template", { template.launch("StackUp-plan-template.xlsx") }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StackButton("Copy AI instructions", {
                        scope.launch {
                            val text = repo.aiPrompt()
                            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("StackUp plan instructions", text))
                            status = "Copied. Paste into your AI chat, fill in your details at the top, and send."
                        }
                    }, Modifier.weight(1f))
                    StackButton("Share", {
                        scope.launch {
                            val text = repo.aiPrompt()
                            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send instructions to"))
                        }
                    }, Modifier.weight(0.6f))
                }
                StackButton("Export my routines to Excel", { export.launch("StackUp-my-routines.xlsx") }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
                Muted("Same format, filled with the routines you already have, so they can be edited and imported back. Importing creates new routines; your current ones are not changed.")
                Text("2. Bring the plan back", style = StackUpTheme.type.h3, color = c.ink, modifier = Modifier.padding(top = 8.dp))
                Muted("Open the filled Excel or CSV file, or paste the AI's reply. Nothing is saved until you check the preview and tap Import.")
                StackButton(if (busy) "Reading…" else "Open file (.xlsx or .csv)", { open.launch(arrayOf(XLSX, "text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream", "*/*")) }, Modifier.fillMaxWidth(), enabled = !busy)
                StackButton("Paste AI reply", { pasting = true }, Modifier.fillMaxWidth())
            } else {
                Preview(p, settings, matches, suggestions)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StackButton("Start over", { plan = null }, Modifier.weight(1f), kind = ButtonKind.Quiet)
                    StackButton("Import", {
                        busy = true
                        scope.launch {
                            try { done = repo.import(p, matches.toMap(), settings.massUnit) } catch (e: Exception) { status = "Import failed: ${e.message}" }
                            busy = false
                        }
                    }, Modifier.weight(1.4f), kind = ButtonKind.Primary, enabled = p.ok && !busy && matches.size == p.exerciseRefs.size)
                }
            }
        }
    }
    if (pasting) PasteDialog(onDismiss = { pasting = false }) { text ->
        pasting = false
        scope.launch { load(repo.parseText(text, settings.massUnit)) }
    }
    if (confirmStop) ConfirmDialog("Stop following the plan?", "Its routines stay in Routines; Today just stops suggesting the next day.", "Stop", { confirmStop = false; scope.launch { repo.stop() } }, { confirmStop = false })
    done?.let { n ->
        AlertDialog(
            onDismissRequest = { done = null; onDone() },
            containerColor = c.surface,
            title = { Text("Plan imported", style = StackUpTheme.type.h2, color = c.ink) },
            text = { Text("$n routines created. Today now shows the next day of your plan; finishing it moves the plan on. A missed day never breaks it.", style = StackUpTheme.type.body, color = c.ink) },
            confirmButton = { StackButton("Go to Today", { done = null; onDone() }, kind = ButtonKind.Primary) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Preview(p: ParsedPlan, settings: Settings, matches: MutableMap<String, Match>, suggestions: Map<String, List<ExerciseEntity>>) {
    val c = StackUpTheme.colors
    Text(p.name, style = StackUpTheme.type.screenTitle, color = c.ink)
    Muted("${p.days.count { !it.rest }} workout days" + (if (p.days.any { it.rest }) " · ${p.days.count { it.rest }} rest days" else "") + (if (p.weeks > 1) " · ${p.weeks} weeks" else " · repeats"))
    val errors = p.issues.filter { it.error }
    val warnings = p.issues.filter { !it.error }
    if (errors.isNotEmpty()) StackCard(Modifier.fillMaxWidth(), color = c.coralL) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Fix these first (${errors.size})", style = StackUpTheme.type.h3, color = c.onBright)
            errors.take(30).forEach { Text((if (it.row > 0) "Row ${it.row}: " else "") + it.message, style = StackUpTheme.type.small, color = c.onBright) }
        }
    }
    if (warnings.isNotEmpty()) StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Notes (${warnings.size})", style = StackUpTheme.type.bodyStrong, color = c.ink)
            warnings.take(20).forEach { Muted((if (it.row > 0) "Row ${it.row}: " else "") + it.message) }
        }
    }
    val unmatched = p.exerciseRefs.filter { (matches[it] as? Match.Existing) == null }
    if (unmatched.isNotEmpty()) {
        SectionLabel("Exercises to check")
        unmatched.forEach { ref ->
            StackCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("“$ref” is not in StackUp's list", style = StackUpTheme.type.bodyStrong, color = c.ink)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions[ref].orEmpty().forEach { e -> ToggleChip(e.name, false, { matches[ref] = Match.Existing(e) }) }
                        ToggleChip("Create it", matches[ref] == Match.CreateCustom, { matches[ref] = Match.CreateCustom })
                        ToggleChip("Leave out", matches[ref] == Match.Skip, { matches[ref] = Match.Skip })
                    }
                }
            }
        }
    }
    SectionLabel("Days")
    p.days.forEach { d ->
        StackCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text((if (p.weeks > 1) "Week ${d.week} · " else "") + "Day ${d.day}: ${d.name}", style = StackUpTheme.type.h3, color = c.ink)
                if (d.rest) Muted("Rest day")
                d.note?.let { Muted(it) }
                d.exercises.forEach { e ->
                    val m = matches[e.ref]
                    val name = when (m) { is Match.Existing -> m.exercise.name; Match.Skip -> "${e.ref} (left out)"; else -> "${e.ref} (new)" }
                    Text((e.superset?.let { "$it · " } ?: "") + name, style = StackUpTheme.type.bodyStrong, color = if (m == Match.Skip) c.ink2 else c.ink)
                    e.groups.forEach { g -> Muted(groupText(g, settings)) }
                }
            }
        }
    }
}

@Composable
private fun PasteDialog(onDismiss: () -> Unit, onRead: (String) -> Unit) {
    val c = StackUpTheme.colors
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Paste the AI reply", style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StackButton("Paste from clipboard", {
                    val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                    text = clip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().take(2_000_000)
                }, Modifier.fillMaxWidth())
                StackField(text.take(4000), { text = it }, Modifier.fillMaxWidth(), hint = "plan,week,day,day_name,…", label = "Plan text", singleLine = false, minHeight = 160.dp)
                if (text.length > 4000) Muted("${text.length} characters pasted (showing the start).")
            }
        },
        confirmButton = { StackButton("Read plan", { onRead(text) }, kind = ButtonKind.Primary, enabled = text.isNotBlank()) },
        dismissButton = { StackButton("Cancel", onDismiss, kind = ButtonKind.Quiet) },
    )
}

