package io.github.harshaggarwal18.stackup.ui.steps

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import io.github.harshaggarwal18.stackup.data.health.StepApps
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.produceState
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.data.health.HealthConnectSteps
import io.github.harshaggarwal18.stackup.data.health.StepsRepository
import io.github.harshaggarwal18.stackup.data.health.StepsState
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StatBlock
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.progress.ColumnBars
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

fun stepsText(n: Long) = "%,d".format(Locale.getDefault(), n)

@Composable
fun StepsScreen(onBack: () -> Unit) {
    val container = appContainer()
    val repo = container.steps
    val c = StackUpTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<StepsState?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun refresh() {
        scope.launch {
            busy = true
            when (val r = repo.refresh()) {
                is StepsRepository.Refresh.Done -> { state = StepsState.Ready; status = if (r.days == 0) "Health Connect has no step data for the last 30 days yet." else null }
                is StepsRepository.Refresh.Blocked -> { state = r.state; status = null }
                is StepsRepository.Refresh.Failed -> status = "Could not read steps: ${r.reason}"
            }
            busy = false
        }
    }
    val askPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (HealthConnectSteps.READ_STEPS in granted) refresh() else { state = StepsState.NeedsPermission; status = "Step access was not allowed. You can allow it any time." }
    }
    LifecycleResumeEffect(Unit) {
        refresh()
        onPauseOrDispose { }
    }
    val today = repo.today()
    val history by remember(today) { repo.observe(today.minusDays(83), today) }.collectAsStateWithLifecycle(emptyList())
    val days = history.filter { it.localDate >= today.minusDays(29).toString() }
    var range by remember { mutableStateOf(StepRange.WEEK) }
    val lastFetch by repo.lastFetch.collectAsStateWithLifecycle(null)
    val sources by repo.sources.collectAsStateWithLifecycle(null)
    val byDate = days.associateBy { it.localDate }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar("Steps", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (state) {
                null -> Muted("Checking Health Connect…")
                StepsState.Unsupported -> Info("Health Connect is not available on this phone or profile, so steps cannot be shown. Workouts work as normal.")
                StepsState.NotInstalled -> {
                    Info("Steps come from Health Connect, Android's app for sharing health data. Install it from the Play Store, then come back.")
                    StackButton("Get Health Connect", {
                        try { context.startActivity(HealthConnectSteps.storeIntent(context)) } catch (e: ActivityNotFoundException) { status = "The Play Store is not available." }
                    }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
                }
                StepsState.UpdateRequired -> {
                    Info("Health Connect needs an update before StackUp can read steps.")
                    StackButton("Update Health Connect", { runCatching { context.startActivity(HealthConnectSteps.storeIntent(context)) } }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
                }
                StepsState.NeedsPermission -> {
                    Info("StackUp asks only to read your daily step count. It never writes data and reads nothing else.")
                    StackButton("Allow reading steps", { askPermission.launch(HealthConnectSteps.PERMISSIONS) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary)
                }
                StepsState.Ready -> Unit
            }
            status?.let { Text(it, style = StackUpTheme.type.bodyStrong, color = c.coralD) }
            if (days.isNotEmpty() || state == StepsState.Ready) {
                StackCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val t = byDate[today.toString()]
                        Text(t?.let { stepsText(it.steps) } ?: "No data", style = StackUpTheme.type.numberXl, color = c.ink)
                        Muted(if (t == null) "Today, no steps have reached Health Connect yet" else "steps today so far")
                        io.github.harshaggarwal18.stackup.ui.components.Segmented(StepRange.entries, range, { it.label }, { range = it }, Modifier.fillMaxWidth(), equal = true)
                        when (range) {
                            StepRange.WEEK, StepRange.MONTH -> {
                                val n = if (range == StepRange.WEEK) 7 else 30
                                val span = ((n - 1) downTo 0).map { today.minusDays(it.toLong()) }
                                ColumnBars(
                                    span.map { if (n == 7) it.dayOfWeek.name.take(1) else if (it.dayOfMonth == 1 || it == span.first() || it.dayOfWeek == java.time.DayOfWeek.MONDAY) it.dayOfMonth.toString() else "" },
                                    span.map { byDate[it.toString()]?.steps },
                                    "Steps for the last $n days: " + span.joinToString("; ") { d -> "${d.dayOfMonth} ${d.month.name.lowercase().take(3)} ${byDate[d.toString()]?.steps?.let(::stepsText) ?: "no data"}" },
                                )
                            }
                            StepRange.WEEKS -> {
                                val all = history.associateBy { it.localDate }
                                val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                                val weeks = (11 downTo 0).map { monday.minusWeeks(it.toLong()) }
                                val avg = weeks.map { w -> (0..6).mapNotNull { all[w.plusDays(it.toLong()).toString()]?.steps }.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size } }
                                ColumnBars(
                                    weeks.map { if (it.dayOfMonth <= 7) it.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase) else "" }, avg,
                                    "Average daily steps per week, last 12 weeks: " + weeks.zip(avg).joinToString("; ") { (w, a) -> "week of ${w.dayOfMonth} ${w.month.name.lowercase().take(3)} ${a?.let(::stepsText) ?: "no data"}" },
                                )
                                Muted("Average steps per day, week by week (Monday to Sunday). Health Connect shares up to 30 days from before you connected; older weeks fill in as StackUp keeps refreshing.")
                            }
                        }
                        val month = days.filter { it.localDate != today.toString() }
                        Row {
                            StatBlock(if (month.isEmpty()) "—" else stepsText(month.sumOf { it.steps } / month.size), "daily average, 30 days", Modifier.weight(1f))
                            StatBlock(month.maxOfOrNull { it.steps }?.let(::stepsText) ?: "—", "best day", Modifier.weight(1f))
                        }
                        Muted("Days without data show a dash, not zero. Totals are Health Connect's own daily totals, which already remove overlap between apps and devices.")
                        SourcesLine(sources)
                        lastFetch?.let { Muted("Last updated " + Fmt.clock(it, ZoneId.systemDefault().id) + " on " + Fmt.day(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toString())) }
                        StackButton(if (busy) "Refreshing…" else "Refresh", { refresh() }, Modifier.fillMaxWidth(), enabled = !busy && state == StepsState.Ready)
                    }
                }
            }
            SectionLabel("Samsung Health and other apps")
            StackCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("1. In Samsung Health, open Settings → Health Connect and allow it to share Steps.", style = StackUpTheme.type.body, color = c.ink)
                        Text("2. Allow StackUp to read steps (button above).", style = StackUpTheme.type.body, color = c.ink)
                        Text("3. After Samsung Health syncs, tap Refresh.", style = StackUpTheme.type.body, color = c.ink)
                        Muted("Menu names vary by version. A Galaxy Watch or Ring counts only once its steps reach Samsung Health. Other apps work only if they write steps to Health Connect.")
                    }
                    MascotImage(Mascot.CoachWalkingPhone, 110.dp, decorative = true)
                }
            }
            StackButton("Open Health Connect", {
                try { context.startActivity(HealthConnectSteps.settingsIntent()) } catch (e: ActivityNotFoundException) { status = "Health Connect is not installed." }
            }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
        }
    }
}

/** Which apps the totals came from, as Health Connect reported them at the last refresh. */
@Composable
private fun SourcesLine(packages: List<String>?) {
    val c = StackUpTheme.colors
    val context = LocalContext.current
    val list = packages ?: return
    val names by produceState(list.map { it }, list) {
        value = withContext(Dispatchers.IO) { list.map { StepApps.label(context.applicationContext, it) }.distinct() }
    }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Where these steps come from", style = StackUpTheme.type.label, color = c.ink2)
        if (names.isEmpty()) {
            Text("No app has shared steps with Health Connect in the last 30 days.", style = StackUpTheme.type.bodyStrong, color = c.ink)
        } else {
            Text(names.joinToString(", "), style = StackUpTheme.type.bodyStrong, color = c.ink)
            Muted("If two apps count the same walk, Health Connect counts it once, using the app order in its own settings.")
        }
    }
}

@Composable
private fun Info(text: String) {
    StackCard(Modifier.fillMaxWidth(), color = StackUpTheme.colors.surface2) {
        Text(text, Modifier.padding(16.dp), style = StackUpTheme.type.bodyStrong, color = StackUpTheme.colors.ink)
    }
}

private enum class StepRange(val label: String) { WEEK("7 days"), MONTH("30 days"), WEEKS("12 weeks") }
