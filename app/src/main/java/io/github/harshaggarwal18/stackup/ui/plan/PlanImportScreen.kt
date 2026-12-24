package io.github.harshaggarwal18.stackup.ui.plan

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import io.github.harshaggarwal18.stackup.data.plan.ImportImpact
import io.github.harshaggarwal18.stackup.data.plan.PlanState
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.SwitchRow
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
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
import androidx.compose.runtime.LaunchedEffect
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

/** "Day 3 of 6, round 2" */
internal fun placeText(s: PlanState) = "Day ${s.next.coerceAtMost((s.items.size - 1).coerceAtLeast(0)) + 1} of ${s.items.size}" + (if (s.round > 1) ", round ${s.round}" else "")

private fun plural(n: Int, one: String, many: String = one + "s") = "$n " + if (n == 1) one else many

/** [preload]: a plan to show straight away (previews and tests). */
@Composable
fun PlanImportScreen(settings: Settings, onBack: () -> Unit, onDone: () -> Unit, preload: ParsedPlan? = null) {
    val container = appContainer()
    val repo = container.plans
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    val active by repo.state.collectAsStateWithLifecycle(null)
    val paused by repo.paused.collectAsStateWithLifecycle(emptyList())
    var plan by remember { mutableStateOf<ParsedPlan?>(null) }
    val matches = remember { mutableStateMapOf<String, Match>() }
    val suggestions = remember { mutableStateMapOf<String, List<ExerciseEntity>>() }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var confirmPause by remember { mutableStateOf(false) }
    var confirmForget by remember { mutableStateOf<Int?>(null) }
    var choice by remember { mutableStateOf<ImportImpact?>(null) }
    var done by remember { mutableStateOf<String?>(null) }

    fun load(p: ParsedPlan) {
        plan = p; matches.clear(); suggestions.clear(); status = null
        scope.launch {
            val found = repo.match(p)
            found.forEach { (ref, e) -> matches[ref] = if (e != null) Match.Existing(e) else Match.CreateCustom }
            found.filterValues { it == null }.keys.forEach { ref -> suggestions[ref] = repo.suggestions(ref) }
        }
    }
    LaunchedEffect(preload) { preload?.let { load(it) } }
    fun runImport(p: ParsedPlan, replace: Boolean, keepPlace: Boolean, keepOwn: Boolean, old: PlanState?) {
        busy = true; choice = null
        scope.launch {
            try {
                val r = repo.import(p, matches.toMap(), settings.massUnit, replace, keepPlace, keepOwn)
                done = buildString {
                    if (replace && (r.updated > 0 || r.removed > 0)) {
                        val parts = listOfNotNull(
                            r.updated.takeIf { it > 0 }?.let { "${plural(it, "routine")} updated" },
                            r.created.takeIf { it > 0 }?.let { "$it added" },
                            r.removed.takeIf { it > 0 }?.let { "$it removed" },
                        )
                        append(parts.joinToString(", ").replaceFirstChar { it.uppercase() }).append(". ")
                    } else append("${plural(r.created, "routine")} created. ")
                    append(if (r.next > 0) "You carry on from day ${r.next + 1}. " else "Today shows day 1; finishing a workout moves the plan on, and a missed day never breaks it. ")
                    if (!replace && old != null) append("“${old.name}” is paused with its place kept, so you can go back to it. ")
                    append("Your workouts, records and charts are unchanged.")
                }
            } catch (e: Exception) { status = "Import failed: ${e.message}" }
            busy = false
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
                "${plural(n, "routine")} saved in the template format. Give the file to your AI or trainer to change, then open it here to bring it back."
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
        TopBar("Plans", onBack)
        val p = plan
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .then(if (p == null) Modifier.navigationBarsPadding() else Modifier).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            status?.let { StackCard(Modifier.fillMaxWidth(), color = c.surface2) { Text(it, Modifier.padding(14.dp), style = StackUpTheme.type.bodyStrong, color = c.ink) } }
            if (p == null) {
                active?.let { a ->
                    StackCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Muted("Following")
                                Text(a.name, style = StackUpTheme.type.h3, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(placeText(a) + (a.current?.title?.let { ". Next: $it" } ?: ""), style = StackUpTheme.type.body, color = c.ink2)
                            }
                            StackButton("Pause", { confirmPause = true }, kind = ButtonKind.Quiet)
                        }
                    }
                }
                if (paused.isNotEmpty()) {
                    SectionLabel("Paused plans")
                    paused.forEachIndexed { i, s ->
                        StackCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, style = StackUpTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Muted(placeText(s))
                                }
                                StackButton("Continue", {
                                    scope.launch { if (!repo.resume(i)) status = "None of “${s.name}”'s routines are left, so it was taken off the list." }
                                }, kind = ButtonKind.Default)
                                StackIconButton(StackIcons.Close, "Remove “${s.name}” from paused plans", { confirmForget = i })
                            }
                        }
                    }
                }
                StackCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("1. Make the plan", style = StackUpTheme.type.h3, color = c.ink)
                                Muted("Give the instructions to any AI chat, or the Excel template to your trainer.")
                            }
                            MascotImage(Mascot.CoachWritingNotebook, 72.dp, decorative = true)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StackButton("Copy AI instructions", {
                                scope.launch {
                                    val text = repo.aiPrompt()
                                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("StackUp plan instructions", text))
                                    status = "Copied. Paste into your AI chat, fill in your details at the top, and send."
                                }
                            }, Modifier.weight(1f), icon = StackIcons.Copy)
                            StackIconButton(StackIcons.Share, "Share AI instructions", {
                                scope.launch {
                                    val text = repo.aiPrompt()
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send instructions to"))
                                }
                            })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StackButton("Excel template", { template.launch("StackUp-plan-template.xlsx") }, Modifier.weight(1f), kind = ButtonKind.Quiet, icon = StackIcons.Download)
                            StackButton("My routines", { export.launch("StackUp-my-routines.xlsx") }, Modifier.weight(1f), kind = ButtonKind.Quiet, icon = StackIcons.Download)
                        }
                        Muted("“My routines” saves the routines you have in the same format, so an AI or trainer can change them and you bring them back.")
                    }
                }
                StackCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("2. Bring it back", style = StackUpTheme.type.h3, color = c.ink)
                        Muted("Nothing is saved until you check it and tap Import.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StackButton(if (busy) "Reading…" else "Open file", { open.launch(arrayOf(XLSX, "text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream", "*/*")) }, Modifier.weight(1f), kind = ButtonKind.Primary, icon = StackIcons.File, enabled = !busy)
                            StackButton("Paste reply", { pasting = true }, Modifier.weight(1f), icon = StackIcons.Paste)
                        }
                    }
                }
            } else {
                Preview(p, settings, matches, suggestions)
            }
        }
        if (p != null) {
            // Always on screen, above Android's navigation bar, however long the plan is.
            val errors = p.issues.count { it.error }
            val checking = matches.size < p.exerciseRefs.size
            val ready = p.ok && !busy && !checking
            Column(Modifier.fillMaxWidth().background(c.bg)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!ready) Text(
                        when {
                            busy -> "Importing…"
                            errors > 0 -> "Fix ${plural(errors, "problem")} in the file first, then open it again."
                            !p.ok -> "This file has no workout days."
                            else -> "Checking exercises…"
                        },
                        style = StackUpTheme.type.small, color = if (errors > 0) c.less else c.ink2,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StackButton("Start over", { plan = null }, Modifier.weight(1f), kind = ButtonKind.Quiet)
                        StackButton("Import", {
                            scope.launch {
                                val im = repo.impact(p, matches.toMap())
                                if (im.asks) choice = im else runImport(p, replace = false, keepPlace = false, keepOwn = false, old = null)
                            }
                        }, Modifier.weight(1.4f), kind = ButtonKind.Primary, enabled = ready)
                    }
                }
            }
        }
    }
    if (pasting) PasteDialog(onDismiss = { pasting = false }) { text ->
        pasting = false
        scope.launch { load(repo.parseText(text, settings.massUnit)) }
    }
    choice?.let { im -> plan?.let { p -> ImportChoiceDialog(p.name, im, onDismiss = { choice = null }) { replace, keep, own -> runImport(p, replace, keep, own, im.old) } } }
    if (confirmPause) active?.let { a ->
        ConfirmDialog(
            "Pause “${a.name}”?", "It moves to Paused plans at ${placeText(a).replaceFirstChar { it.lowercase() }}, so you can continue it later. Its routines stay in Routines.",
            "Pause", { confirmPause = false; scope.launch { repo.stop() } }, { confirmPause = false },
        )
    }
    confirmForget?.let { i ->
        val s = paused.getOrNull(i)
        if (s == null) confirmForget = null
        else ConfirmDialog("Remove “${s.name}” from paused plans?", "Its place is forgotten. Its routines stay in Routines, and your workouts are not changed.", "Remove", { confirmForget = null; scope.launch { repo.forget(i) } }, { confirmForget = null }, destructive = true)
    }
    done?.let { text ->
        AlertDialog(
            onDismissRequest = { done = null; onDone() },
            containerColor = c.surface,
            title = { Text("Plan ready", style = StackUpTheme.type.h2, color = c.ink) },
            text = { Text(text, style = StackUpTheme.type.body, color = c.ink) },
            confirmButton = { StackButton("Go to Today", { done = null; onDone() }, kind = ButtonKind.Primary) },
        )
    }
}

/** Replace your routines with the plan's, or keep both. Shown whenever you already have routines. */
@Composable
private fun ImportChoiceDialog(newName: String, im: ImportImpact, onDismiss: () -> Unit, onImport: (replace: Boolean, keepPlace: Boolean, keepOwn: Boolean) -> Unit) {
    val c = StackUpTheme.colors
    val old = im.old
    var replace by remember { mutableStateOf(true) }
    var keepOwn by remember { mutableStateOf(false) }
    var keepPlace by remember { mutableStateOf(old != null && old.name.trim().equals(newName.trim(), ignoreCase = true)) }
    val e = if (keepOwn) im.replaceKeepOwn else im.replaceAll
    val replaceText = buildString {
        val parts = listOfNotNull(
            e.updates.takeIf { it > 0 }?.let { "updates ${plural(it, "routine")} with the same name" },
            e.adds.takeIf { it > 0 }?.let { "adds ${plural(it, "new one", "new ones")}" },
        )
        append(parts.joinToString(" and ").replaceFirstChar { it.uppercase() }.ifEmpty { "Follows the new plan" }).append(". ")
        if (e.removes.isEmpty()) append("Nothing is removed.")
        else append("Removes ${plural(e.removes.size, "routine")}: ${e.removes.take(4).joinToString(", ")}${if (e.removes.size > 4) " and ${e.removes.size - 4} more" else ""}.")
        if (e.updates > 0) append(" Weights the file leaves blank keep your current goals.")
    }
    val keepText = "Adds ${plural(im.routines, "routine")} next to your ${im.existing}." +
        (old?.let { " “${it.name}” is paused at ${placeText(it).replaceFirstChar { ch -> ch.lowercase() }}, so you can go back to it." } ?: "")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = Dimens.cardShape,
        title = { Text(if (old != null) "You're following “${old.name}”" else "You have ${plural(im.existing, "routine")}", style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceOption("Replace them", replaceText, replace) { replace = true }
                ChoiceOption("Keep both", keepText, !replace) { replace = false }
                if (replace && (im.own > 0 || old != null)) StackCard(Modifier.fillMaxWidth(), color = c.surface2) {
                    Column {
                        if (im.own > 0) SwitchRow("Keep routines I made myself", keepOwn, { keepOwn = it }, note = "${plural(im.own, "routine")} you built by hand" + if (keepOwn) " stay as they are." else " will be removed.")
                        if (old != null) SwitchRow("Keep my place", keepPlace, { keepPlace = it }, note = if (keepPlace) "Carry on at ${placeText(old).replaceFirstChar { it.lowercase() }}." else "Start the new plan at day 1.")
                    }
                }
                Muted("Your workouts, records and charts never change.")
            }
        },
        confirmButton = { StackButton(if (replace) "Replace" else "Import", { onImport(replace, replace && keepPlace, keepOwn) }, kind = ButtonKind.Primary) },
        dismissButton = { StackButton("Cancel", onDismiss, kind = ButtonKind.Quiet) },
    )
}

@Composable
private fun ChoiceOption(title: String, body: String, selected: Boolean, onSelect: () -> Unit) {
    val c = StackUpTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(Dimens.cardShape).background(if (selected) c.surface2 else Color.Transparent)
            .border(1.dp, if (selected) c.selected else c.line, Dimens.cardShape)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.padding(top = 2.dp).size(20.dp).clip(CircleShape).border(2.dp, if (selected) c.selected else c.ink3, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(c.selected))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = StackUpTheme.type.bodyStrong, color = c.ink)
            Text(body, style = StackUpTheme.type.small, color = c.ink2)
        }
    }
}

/** A row that opens and closes, with a chevron; the whole row is the touch target. */
@Composable
private fun Expander(title: String, sub: String?, open: Boolean, onToggle: () -> Unit, strong: Boolean = true) {
    val c = StackUpTheme.colors
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).clickable(onClickLabel = if (open) "Hide" else "Show", onClick = onToggle).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = if (strong) StackUpTheme.type.bodyStrong else StackUpTheme.type.body, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            sub?.let { Muted(it) }
        }
        Icon(StackIcons.ChevronDown, null, Modifier.size(20.dp).rotate(if (open) 180f else 0f), tint = c.ink2)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Preview(p: ParsedPlan, settings: Settings, matches: MutableMap<String, Match>, suggestions: Map<String, List<ExerciseEntity>>) {
    val c = StackUpTheme.colors
    val workouts = p.days.count { !it.rest }
    val rests = p.days.count { it.rest }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(p.name.ifBlank { "Plan" }, style = StackUpTheme.type.h2, color = c.ink)
        Muted(plural(workouts, "workout day") + (if (rests > 0) ", ${plural(rests, "rest day")}" else "") + (if (p.weeks > 1) ", ${p.weeks} weeks" else ", repeats") + ". Tap a day to see its sets.")
    }
    val errors = p.issues.filter { it.error }
    val warnings = p.issues.filter { !it.error }
    var allErrors by remember(p) { mutableStateOf(false) }
    if (errors.isNotEmpty()) StackCard(Modifier.fillMaxWidth(), color = c.lessTint) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Fix these in the file (${errors.size})", style = StackUpTheme.type.h3, color = c.ink)
            errors.take(if (allErrors) 50 else 3).forEach { Text((if (it.row > 0) "Row ${it.row}: " else "") + it.message, style = StackUpTheme.type.small, color = c.ink) }
            if (errors.size > 3) StackButton(if (allErrors) "Show fewer" else "Show all ${errors.size}", { allErrors = !allErrors }, kind = ButtonKind.Quiet)
        }
    }
    val unmatched = p.exerciseRefs.filter { (matches[it] as? Match.Existing) == null }
    if (unmatched.isNotEmpty()) {
        SectionLabel("Exercises to check (${unmatched.size})")
        unmatched.forEach { ref ->
            StackCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("“$ref” is not in StackUp's list", style = StackUpTheme.type.bodyStrong, color = c.ink)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions[ref].orEmpty().take(3).forEach { e -> ToggleChip(e.name, false, { matches[ref] = Match.Existing(e) }) }
                        ToggleChip("Create it", matches[ref] == Match.CreateCustom, { matches[ref] = Match.CreateCustom })
                        ToggleChip("Leave out", matches[ref] == Match.Skip, { matches[ref] = Match.Skip })
                    }
                }
            }
        }
    }
    if (warnings.isNotEmpty()) {
        var open by remember(p) { mutableStateOf(false) }
        StackCard(Modifier.fillMaxWidth()) {
            Column {
                Expander("Notes about the file (${warnings.size})", "Nothing to fix; tap to read", open, { open = !open })
                if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    warnings.take(30).forEach { Muted((if (it.row > 0) "Row ${it.row}: " else "") + it.message) }
                }
            }
        }
    }
    SectionLabel(if (p.weeks > 1) "Weeks" else "Days")
    val openDays = remember(p) { mutableStateMapOf<Int, Boolean>() }
    val openWeeks = remember(p) { mutableStateMapOf<Int, Boolean>().apply { p.days.firstOrNull()?.let { put(it.week, true) } } }
    @Composable
    fun dayCard(i: Int, d: io.github.harshaggarwal18.stackup.domain.plan.PlanDay) {
        val open = openDays[i] == true
        val sets = d.exercises.filter { matches[it.ref] != Match.Skip }.sumOf { e -> e.groups.sumOf { it.sets } }
        val n = d.exercises.count { matches[it.ref] != Match.Skip }
        StackCard(Modifier.fillMaxWidth(), color = if (open) c.surface2 else null) {
            Column {
                Expander("Day ${d.day}: ${d.name}", if (d.rest) "Rest day" else "${plural(n, "exercise")}, ${plural(sets, "set")}", open, { openDays[i] = !open })
                if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    d.note?.let { Muted(it) }
                    d.exercises.forEach { e ->
                        val m = matches[e.ref]
                        val name = when (m) { is Match.Existing -> m.exercise.name; Match.Skip -> "${e.ref} (left out)"; else -> "${e.ref} (new)" }
                        Column {
                            Text((e.superset?.let { "$it: " } ?: "") + name, style = StackUpTheme.type.bodyStrong, color = if (m == Match.Skip) c.ink3 else c.ink)
                            e.groups.forEach { g -> Muted(groupText(g, settings)) }
                        }
                    }
                }
            }
        }
    }
    if (p.weeks > 1) {
        p.days.withIndex().groupBy { it.value.week }.forEach { (week, days) ->
            val open = openWeeks[week] == true
            val w = days.count { !it.value.rest }
            StackCard(Modifier.fillMaxWidth()) {
                Column {
                    Expander("Week $week", plural(w, "workout") + (if (days.size > w) ", ${plural(days.size - w, "rest day")}" else ""), open, { openWeeks[week] = !open })
                    if (open) Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        days.forEach { (i, d) -> dayCard(i, d) }
                    }
                }
            }
        }
    } else p.days.forEachIndexed { i, d -> dayCard(i, d) }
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
                // A long paste is not put in the text box: editing a cut-down copy would silently drop the rest of the plan.
                if (text.length <= 4000) StackField(text, { text = it }, Modifier.fillMaxWidth(), hint = "plan,week,day,day_name,…", label = "Plan text", singleLine = false, minHeight = 160.dp)
                else StackCard(Modifier.fillMaxWidth(), color = c.surface2) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${"%,d".format(text.length)} characters pasted", style = StackUpTheme.type.bodyStrong, color = c.ink)
                            Muted(text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().take(60))
                        }
                        StackButton("Clear", { text = "" }, kind = ButtonKind.Quiet)
                    }
                }
            }
        },
        confirmButton = { StackButton("Read plan", { onRead(text) }, kind = ButtonKind.Primary, enabled = text.isNotBlank()) },
        dismissButton = { StackButton("Cancel", onDismiss, kind = ButtonKind.Quiet) },
    )
}

