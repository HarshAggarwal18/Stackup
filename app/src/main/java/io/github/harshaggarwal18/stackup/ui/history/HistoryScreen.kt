package io.github.harshaggarwal18.stackup.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.data.db.dao.SessionSummaryRow
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.Bubble
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.ScreenBody
import io.github.harshaggarwal18.stackup.ui.components.SettingsAction
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackHeader
import io.github.harshaggarwal18.stackup.ui.components.TabHeader
import androidx.compose.ui.draw.clip
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class HistoryItem(val row: SessionSummaryRow, val names: List<String>)
data class HistoryUi(val loaded: Boolean = false, val items: List<HistoryItem> = emptyList(), val month: YearMonth = YearMonth.now(), val days: Set<LocalDate> = emptySet(), val selected: LocalDate? = null, val canLoadMore: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val c: AppContainer) : ViewModel() {
    private val dao = c.database.sessionDao()
    private val limit = MutableStateFlow(60)
    val month = MutableStateFlow(YearMonth.now(ZoneId.systemDefault()))
    val selected = MutableStateFlow<LocalDate?>(null)
    private val rows = limit.flatMapLatest { dao.observeFinishedSummaries(it) }.mapLatest { rs ->
        val names = dao.exerciseNames(rs.map { it.session.id }).groupBy({ it.sessionId }, { it.name })
        rs.map { HistoryItem(it, names[it.session.id].orEmpty()) }
    }
    private val days = month.flatMapLatest { m -> dao.observeFinishedBetween(m.atDay(1).toString(), m.atEndOfMonth().toString()) }
    val ui = combine(rows, month, days, selected, limit) { items, m, ds, sel, lim ->
        HistoryUi(true, if (sel == null) items else items.filter { it.row.session.localDate == sel.toString() }, m, ds.map { LocalDate.parse(it.localDate) }.toSet(), sel, items.size >= lim)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi())

    fun shiftMonth(d: Long) { month.value = month.value.plusMonths(d); selected.value = null }
    fun select(day: LocalDate) { selected.value = if (selected.value == day) null else day }
    fun more() { limit.value += 60 }
}

@Composable
fun HistoryScreen(userName: String, onOpenSettings: () -> Unit, onOpenSession: (String) -> Unit) {
    val vm = appViewModel { HistoryViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxSize()) {
        TabHeader("History", userName, onOpenSettings)
        ScreenBody(withMascot = false) {
            Calendar(ui, vm)
            if (ui.loaded && ui.items.isEmpty() && ui.selected == null) {
                EmptyState(Mascot.BuddyThinking, "No workouts yet", "Finished workouts appear here, newest first. Start one from Train.")
            }
            if (ui.items.isNotEmpty()) SectionLabel(ui.selected?.let { "Workouts on " + Fmt.day(it.toString()) } ?: "Recent workouts")
            ui.items.forEach { item ->
                val s = item.row.session
                StackCard(Modifier.fillMaxWidth().padding(bottom = 8.dp), onClick = { onOpenSession(s.id) }, onClickLabel = "Open workout") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.name, Modifier.weight(1f), style = StackUpTheme.type.h3, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Fmt.day(s.localDate), style = StackUpTheme.type.label, color = c.ink2)
                        }
                        Text(listOfNotNull(s.endedAt?.let { Fmt.minutes(it - s.startedAt) }, "${item.row.setCount} sets", "${item.row.exerciseCount} exercises").joinToString(", "), style = StackUpTheme.type.label, color = c.info, modifier = Modifier.padding(top = 2.dp))
                        if (item.names.isNotEmpty()) Text(item.names.take(4).joinToString(", ") + if (item.names.size > 4) "…" else "", style = StackUpTheme.type.small, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (ui.canLoadMore && ui.selected == null) StackButton("Show older workouts", { vm.more() }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
        }
    }
}

@Composable
private fun Calendar(ui: HistoryUi, vm: HistoryViewModel) {
    val c = StackUpTheme.colors
    val today = LocalDate.now()
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StackIconButton(StackIcons.Back, "Previous month", { vm.shiftMonth(-1) })
                Text(Fmt.month(ui.month.atDay(1)), Modifier.weight(1f), style = StackUpTheme.type.h3, color = c.ink, textAlign = TextAlign.Center)
                StackIconButton(StackIcons.ChevronRight, "Next month", { vm.shiftMonth(1) })
            }
            Row { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), style = StackUpTheme.type.label, color = c.ink2, textAlign = TextAlign.Center) } }
            val first = ui.month.atDay(1)
            val lead = (first.dayOfWeek.value - DayOfWeek.MONDAY.value)
            val cells = lead + ui.month.lengthOfMonth()
            (0 until (cells + 6) / 7).forEach { week ->
                Row {
                    (0 until 7).forEach { col ->
                        val n = week * 7 + col - lead + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                            if (n in 1..ui.month.lengthOfMonth()) {
                                val day = ui.month.atDay(n)
                                val has = day in ui.days
                                val sel = day == ui.selected
                                val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                                Box(
                                    Modifier.fillMaxSize().clip(shape).background(if (has) c.selected else androidx.compose.ui.graphics.Color.Transparent)
                                        .border(if (sel || day == today) 2.dp else 0.dp, if (sel) c.info else if (day == today) c.action else androidx.compose.ui.graphics.Color.Transparent, shape)
                                        .selectable(sel, enabled = has, role = Role.Button) { vm.select(day) }
                                        .semantics { contentDescription = Fmt.day(day.toString()) + (if (has) ", workout" else "") + if (day == today) ", today" else "" },
                                    contentAlignment = Alignment.Center,
                                ) { Text("$n", style = StackUpTheme.type.numberS.copy(fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp)), color = if (has) c.onSelected else c.ink2) }
                            }
                        }
                    }
                }
            }
        }
    }
}
