package io.github.harshaggarwal18.stackup.ui.library

import io.github.harshaggarwal18.stackup.ui.start.CoachTip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.repo.ExerciseRepository
import io.github.harshaggarwal18.stackup.data.repo.LibraryItem
import io.github.harshaggarwal18.stackup.ui.common.ExerciseThumb
import io.github.harshaggarwal18.stackup.ui.common.Labels
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.ToggleChip
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryFilters(val query: String = "", val muscle: Muscle? = null, val equipment: String? = null, val group: String? = null, val favorites: Boolean = false) {
    val isEmpty get() = query.isBlank() && muscle == null && equipment == null && group == null && !favorites
}

data class LibraryUi(val loading: Boolean = true, val recent: List<LibraryItem> = emptyList(), val items: List<LibraryItem> = emptyList(), val total: Int = 0)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class LibraryViewModel(private val c: AppContainer) : ViewModel() {
    private val repo = c.exercises
    val filters = MutableStateFlow(LibraryFilters())
    private val matched = filters.debounce(120).mapLatest { f -> f to repo.searchIds(f.query) }.onStart { emit(LibraryFilters() to null) }

    val ui = combine(repo.library, matched, c.catalogReady) { all, (f, ids), ready ->
        val filtered = all.filter { item ->
            (ids == null || item.id in ids) &&
                (f.muscle == null || f.muscle in item.primary || f.muscle in item.secondary) &&
                (f.equipment == null || item.exercise.equipment == f.equipment) &&
                (f.group == null || (if (f.group == "custom") item.exercise.isCustom else item.exercise.groupKey == f.group)) &&
                (!f.favorites || item.favorite)
        }
        val ranked = ExerciseRepository.rank(filtered, f.query)
        val withPrimaryFirst = if (f.muscle != null) ranked.sortedBy { if (f.muscle in it.primary) 0 else 1 } else ranked
        val recent = if (f.isEmpty) all.filter { it.lastUsedAt != null }.sortedByDescending { it.lastUsedAt }.take(6) else emptyList()
        LibraryUi(loading = !ready && all.isEmpty(), recent = recent, items = withPrimaryFirst, total = all.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUi())

    fun update(f: (LibraryFilters) -> LibraryFilters) { filters.value = f(filters.value) }
    fun toggleFavorite(id: String) = viewModelScope.launch { repo.toggleFavorite(id) }
}

/**
 * The exercise library. With [pickMode] it is a multi-select picker that returns ids in the order they were picked.
 */
@Composable
fun LibraryScreen(
    pickMode: Boolean,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    onPicked: (List<String>) -> Unit,
    embedded: Boolean = false,
) {
    val vm = appViewModel { LibraryViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val f by vm.filters.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf(listOf<String>()) }
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxSize().background(c.bg)) {
        if (!embedded) TopBar(if (pickMode) "Add exercises" else "Exercise library", onBack, backLabel = if (pickMode) "Cancel" else "Back") {
            StackIconButton(StackIcons.Plus, "New custom exercise", onCreate)
        }
        Column(Modifier.padding(horizontal = 16.dp).padding(top = if (embedded) 12.dp else 0.dp)) {
            StackField(f.query, { q -> vm.update { it.copy(query = q) } }, Modifier.fillMaxWidth(), hint = "Search ${ui.total.takeIf { it > 0 }?.let { "$it exercises" } ?: "exercises"}, or a nickname", label = "Search exercises")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleChip("Favourites", f.favorites, { vm.update { it.copy(favorites = !it.favorites) } })
                PickerChip("Muscle", f.muscle?.let(Labels::muscle), Muscle.entries.map { it to Labels.muscle(it) }) { m -> vm.update { it.copy(muscle = m) } }
                PickerChip("Equipment", f.equipment?.let(Labels::equipment), Labels.equipment.map { it.key to it.value }) { e -> vm.update { it.copy(equipment = e) } }
                PickerChip("Type", f.group?.let(Labels::group), Labels.groups.map { it.key to it.value }) { g -> vm.update { it.copy(group = g) } }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (pickMode) item("tip") { CoachTip("picker", "Tap every exercise you want, in order, then tap Add. Search works with nicknames too, like \"rdl\" or \"dand\".", Modifier.padding(top = 8.dp), mascot = io.github.harshaggarwal18.stackup.ui.components.Mascot.CoachThinkingMagnifier) }
            if (ui.recent.isNotEmpty()) {
                item("recent-label") { SectionLabel("Recent") }
                items(ui.recent, key = { "r-" + it.id }) { item -> Row(item, pickMode, item.id in picked, onToggle = { picked = picked.toggled(item.id) }, onOpen = { onOpen(item.id) }, onStar = { vm.toggleFavorite(item.id) }) }
                item("all-label") { SectionLabel("All exercises") }
            }
            items(ui.items, key = { it.id }) { item -> Row(item, pickMode, item.id in picked, onToggle = { picked = picked.toggled(item.id) }, onOpen = { onOpen(item.id) }, onStar = { vm.toggleFavorite(item.id) }) }
            if (!ui.loading && ui.items.isEmpty()) {
                item("empty") {
                    EmptyState(Mascot.CoachThinkingMagnifier, "Nothing matches", "Try fewer filters or another name. You can also add it as your own exercise.") {
                        StackButton("Create custom exercise", onCreate, kind = ButtonKind.Soft, icon = StackIcons.Plus)
                    }
                }
            }
        }
        if (embedded) {
            Box(Modifier.fillMaxWidth().background(c.bg).padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.CenterEnd) {
                StackButton("New exercise", onCreate, icon = StackIcons.Plus)
            }
        }
        if (pickMode) {
            Box(Modifier.fillMaxWidth().background(c.bg).navigationBarsPadding().padding(16.dp)) {
                StackButton(
                    if (picked.isEmpty()) "Pick exercises" else "Add ${picked.size} exercise${if (picked.size == 1) "" else "s"}",
                    { onPicked(picked) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, enabled = picked.isNotEmpty(),
                )
            }
        }
    }
}

private fun List<String>.toggled(id: String) = if (id in this) this - id else this + id

@Composable
private fun Row(item: LibraryItem, pickMode: Boolean, selected: Boolean, onToggle: () -> Unit, onOpen: () -> Unit, onStar: () -> Unit) {
    val c = StackUpTheme.colors
    val base = Modifier.fillMaxWidth().heightIn(min = 64.dp)
    val click = if (pickMode) base.toggleable(selected, role = Role.Checkbox, onValueChange = { onToggle() }) else base.clickable(onClickLabel = "Open details", onClick = onOpen)
    Row(
        click.background(if (selected) c.surface2 else androidx.compose.ui.graphics.Color.Transparent, Dimens.flatShape).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseThumb(item.exercise.imageKey, 60.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(item.exercise.name, style = StackUpTheme.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = (item.primary.take(2).map(Labels::muscle) + Labels.equipment(item.exercise.equipment)).joinToString(", ")
            Text(sub, style = StackUpTheme.type.label, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (pickMode) {
            Box(Modifier.size(28.dp).background(if (selected) c.selected else c.surface, Dimens.pill).border(Dimens.stroke, if (selected) c.selected else c.outline, Dimens.pill), contentAlignment = Alignment.Center) {
                if (selected) Icon(StackIcons.Check, null, Modifier.size(18.dp), tint = c.onSelected)
            }
        } else {
            StackIconButton(StackIcons.Star, if (item.favorite) "Remove from favourites" else "Add to favourites", onStar, tint = if (item.favorite) c.ink else c.ink3)
        }
    }
}

@Composable
private fun <T> PickerChip(label: String, selectedLabel: String?, options: List<Pair<T, String>>, onSelect: (T?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToggleChip(selectedLabel ?: label, selectedLabel != null, { open = true })
        DropdownMenu(open, { open = false }, containerColor = StackUpTheme.colors.surface2) {
            if (selectedLabel != null) DropdownMenuItem(text = { Text("Any ${label.lowercase()}", style = StackUpTheme.type.bodyStrong) }, onClick = { onSelect(null); open = false })
            options.forEach { (v, l) -> DropdownMenuItem(text = { Text(l, style = StackUpTheme.type.body) }, onClick = { onSelect(v); open = false }) }
        }
    }
}
