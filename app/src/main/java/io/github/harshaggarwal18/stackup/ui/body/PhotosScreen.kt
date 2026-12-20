package io.github.harshaggarwal18.stackup.ui.body

import android.content.ActivityNotFoundException
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.data.db.entity.PhotoPose
import io.github.harshaggarwal18.stackup.data.db.entity.ProgressPhotoEntity
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.Segmented
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Decodes an app-private photo at about [maxEdge] pixels, off the main thread. */
@Composable
fun rememberFileBitmap(file: File, maxEdge: Int): ImageBitmap? {
    val state by produceState<ImageBitmap?>(null, file.path, maxEdge) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    return state
}

private fun poseName(p: PhotoPose?) = when (p) { PhotoPose.FRONT -> "Front"; PhotoPose.SIDE -> "Side"; PhotoPose.BACK -> "Back"; null -> "" }

@Composable
fun PhotosScreen(onBack: () -> Unit) {
    val container = appContainer()
    val repo = container.body
    val photos by repo.photos.collectAsStateWithLifecycle(null)
    val c = StackUpTheme.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var viewing by remember { mutableStateOf<ProgressPhotoEntity?>(null) }
    var compare by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(listOf<String>()) }
    val captureFile = remember { File(context.cacheDir, "camera/capture.jpg") }
    fun import(uri: Uri, cleanup: (() -> Unit)? = null) {
        busy = true
        scope.launch {
            val p = repo.importPhoto(uri)
            cleanup?.invoke()
            busy = false
            message = if (p == null) "That picture could not be read." else null
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { import(it) } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) import(Uri.fromFile(captureFile)) { captureFile.delete() } else captureFile.delete()
    }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar("Progress photos", onBack) {
            if ((photos?.size ?: 0) >= 2) StackButton(if (compare) "Done" else "Compare", { compare = !compare; picked = emptyList() }, kind = ButtonKind.Quiet)
        }
        LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StackButton("Take photo", {
                            captureFile.parentFile?.mkdirs()
                            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", captureFile)
                            try { camera.launch(uri) } catch (e: ActivityNotFoundException) { message = "No camera app found. Choose a picture instead." }
                        }, Modifier.weight(1f), kind = ButtonKind.Primary, enabled = !busy)
                        StackButton("Choose", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), enabled = !busy)
                    }
                    Muted("Photos stay inside StackUp on this phone. They are copied in without location data, never uploaded, and only go into a backup file if you choose that.")
                    if (busy) Muted("Saving…")
                    message?.let { Text(it, style = StackUpTheme.type.bodyStrong, color = c.coralD) }
                    if (compare) {
                        Muted(if (picked.size < 2) "Pick two photos to compare." else "Side by side, older on the left.")
                        val chosen = photos.orEmpty().filter { it.id in picked }.sortedBy { it.takenAt }
                        if (chosen.size == 2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            chosen.forEach { p ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    PhotoImage(p, 900, Modifier.fillMaxWidth().aspectRatio(3f / 4f))
                                    Text(Fmt.day(p.localDate), style = StackUpTheme.type.bodyStrong, color = c.ink)
                                }
                            }
                        }
                    }
                    if (photos?.isEmpty() == true) EmptyState(Mascot.CoachHoldingPhone, "No photos yet", "Take one now and compare them side by side later.")
                }
            }
            items(photos.orEmpty(), key = { it.id }) { p ->
                val selected = p.id in picked
                Column {
                    PhotoImage(
                        p, 360,
                        Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                            .border(if (selected) 4.dp else Dimens.stroke, if (selected) c.coral else c.line, Dimens.tileShape)
                            .clickable(onClickLabel = if (compare) "Select for comparing" else "Open photo") {
                                if (compare) picked = if (selected) picked - p.id else (picked + p.id).takeLast(2) else viewing = p
                            },
                    )
                    Text(Fmt.day(p.localDate) + (if (p.pose != null) " · " + poseName(p.pose) else ""), style = StackUpTheme.type.small, color = c.ink2)
                }
            }
        }
    }
    viewing?.let { p -> PhotoDialog(p, onDismiss = { viewing = null }, onSave = { scope.launch { repo.updatePhoto(it) }; viewing = null }, onDelete = { scope.launch { repo.deletePhoto(p) }; viewing = null }) }
}

@Composable
private fun PhotoImage(p: ProgressPhotoEntity, maxEdge: Int, modifier: Modifier) {
    val repo = appContainer().body
    val bmp = rememberFileBitmap(repo.photoFile(p), maxEdge)
    Box(modifier.clip(Dimens.tileShape).background(StackUpTheme.colors.soft).semantics { contentDescription = "Progress photo from ${Fmt.day(p.localDate)}" }) {
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun PhotoDialog(p: ProgressPhotoEntity, onDismiss: () -> Unit, onSave: (ProgressPhotoEntity) -> Unit, onDelete: () -> Unit) {
    val c = StackUpTheme.colors
    var note by remember { mutableStateOf(p.note ?: "") }
    var pose by remember { mutableStateOf(p.pose) }
    var confirm by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(Fmt.day(p.localDate), style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PhotoImage(p, 1400, Modifier.fillMaxWidth().heightIn(max = 380.dp).aspectRatio(p.width.toFloat() / p.height.coerceAtLeast(1)))
                Segmented(listOf<PhotoPose?>(null) + PhotoPose.entries, pose, { if (it == null) "—" else poseName(it) }, { pose = it }, Modifier.fillMaxWidth(), equal = true)
                StackField(note, { note = it.take(200) }, Modifier.fillMaxWidth(), hint = "Note (optional)", label = "Note")
                StackButton("Delete photo", { confirm = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
            }
        },
        confirmButton = { StackButton("Save", { onSave(p.copy(note = note.trim().ifEmpty { null }, pose = pose)) }, kind = ButtonKind.Primary) },
        dismissButton = { StackButton("Close", onDismiss, kind = ButtonKind.Quiet) },
    )
    if (confirm) ConfirmDialog("Delete this photo?", "It is removed from StackUp. Pictures in your phone's gallery are not touched.", "Delete", { confirm = false; onDelete() }, { confirm = false }, destructive = true)
}
