package io.github.harshaggarwal18.stackup.ui.start

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.core.Ids
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import kotlinx.coroutines.launch

/** What to start: an empty workout, a routine, or a repeat of a past workout. */
sealed interface StartKind {
    data object Empty : StartKind
    data class Routine(val id: String) : StartKind
    data class Repeat(val sessionId: String) : StartKind
}

/**
 * Starts workouts safely: one token per tap request (so a double tap or retry never makes two),
 * and a clear choice when another workout is still open.
 */
class Starter(private val c: AppContainer, private val scope: kotlinx.coroutines.CoroutineScope, private val onOpen: (String) -> Unit, private val onConflict: (String, StartKind) -> Unit) {
    private var busy = false
    private var token: String? = null

    fun start(kind: StartKind) {
        if (busy) return
        busy = true
        val t = token ?: Ids.newId().also { token = it }
        scope.launch {
            try {
                val r = when (kind) {
                    StartKind.Empty -> c.workouts.startEmpty(t)
                    is StartKind.Routine -> c.workouts.startRoutine(kind.id, t)
                    is StartKind.Repeat -> c.workouts.repeat(kind.sessionId, t)
                }
                when (r) {
                    is StartResult.Started, is StartResult.AlreadyStarted -> { token = null; onOpen(r.session.id) }
                    is StartResult.OtherActive -> { token = null; onConflict(r.session.id, kind) }
                    null -> token = null
                }
            } finally { busy = false }
        }
    }

    fun discardAndStart(activeId: String, kind: StartKind) {
        scope.launch {
            c.restTimer.skip()
            c.workouts.discard(activeId)
            start(kind)
        }
    }
}

/** Remembers a [Starter] and shows the "workout already open" choice when needed. */
@Composable
fun rememberStarter(onOpen: (String) -> Unit): Starter {
    val c = appContainer()
    val scope = rememberCoroutineScope()
    var conflict by remember { mutableStateOf<Pair<String, StartKind>?>(null) }
    val starter = remember { Starter(c, scope, onOpen) { id, kind -> conflict = id to kind } }
    conflict?.let { (id, kind) ->
        ConfirmDialog(
            "A workout is still open", "Continue it, or discard it and start the new one?", "Continue it",
            { conflict = null; onOpen(id) }, { conflict = null; starter.discardAndStart(id, kind) }, dismiss = "Discard & start",
        )
    }
    return starter
}
