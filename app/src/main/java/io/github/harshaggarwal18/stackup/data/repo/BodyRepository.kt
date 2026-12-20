package io.github.harshaggarwal18.stackup.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import io.github.harshaggarwal18.stackup.core.Ids
import io.github.harshaggarwal18.stackup.core.LengthUnit
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.core.Units
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.CustomMeasurementTypeEntity
import io.github.harshaggarwal18.stackup.data.db.entity.CustomUnitKind
import io.github.harshaggarwal18.stackup.data.db.entity.EnteredUnit
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementEntity
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementKind
import io.github.harshaggarwal18.stackup.data.db.entity.PhotoPose
import io.github.harshaggarwal18.stackup.data.db.entity.ProgressPhotoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId

/** Body weight, body measurements and private progress photos. Nothing here touches the network. */
class BodyRepository(private val context: Context, private val db: StackUpDatabase, private val time: TimeSource) {
    private val dao = db.bodyDao()
    val measurements: Flow<List<MeasurementEntity>> = dao.observeMeasurements()
    val hasBodyWeight: Flow<Boolean> = dao.observeHasKind(MeasurementKind.BODY_WEIGHT)
    val customTypes: Flow<List<CustomMeasurementTypeEntity>> = dao.observeCustomTypes()
    val photos: Flow<List<ProgressPhotoEntity>> = dao.observePhotos()

    sealed interface Value {
        data class Mass(val value: BigDecimal, val unit: MassUnit) : Value
        data class Length(val value: BigDecimal, val unit: LengthUnit) : Value
        data class Number(val value: BigDecimal) : Value
    }

    /** Body weight 20-400 kg; lengths 1-300 cm; plain numbers 0-100000. Returns false when out of range. */
    suspend fun addMeasurement(kind: MeasurementKind, customTypeId: String?, v: Value, date: LocalDate, note: String?): Boolean {
        val (canonical, unit, x100) = when (v) {
            is Value.Mass -> Triple(Units.massToMg(v.value, v.unit), if (v.unit == MassUnit.KG) EnteredUnit.KG else EnteredUnit.LB, x100(v.value))
            is Value.Length -> Triple(Units.lengthToUm(v.value, v.unit), if (v.unit == LengthUnit.CM) EnteredUnit.CM else EnteredUnit.IN, x100(v.value))
            is Value.Number -> Triple(x100(v.value), null, null)
        }
        val ok = when (v) {
            is Value.Mass -> canonical in 20 * Units.MG_PER_KG..400 * Units.MG_PER_KG
            is Value.Length -> canonical in Units.UM_PER_CM..300 * Units.UM_PER_CM
            is Value.Number -> canonical in 0..10_000_000
        }
        if (!ok) return false
        val zone = time.zone()
        val today = java.time.Instant.ofEpochMilli(time.nowMillis()).atZone(zone).toLocalDate()
        val at = if (date == today) time.nowMillis() else date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        dao.upsertMeasurement(
            MeasurementEntity(
                id = Ids.newId(time.nowMillis()), kind = kind, customTypeId = customTypeId, valueCanonical = canonical,
                enteredUnit = unit, enteredX100 = x100, measuredAt = at, zoneId = zone.id, localDate = date.toString(),
                note = note?.trim()?.take(200)?.ifEmpty { null },
            ),
        )
        return true
    }

    private fun x100(v: BigDecimal) = v.setScale(2, RoundingMode.HALF_EVEN).unscaledValue().longValueExact()

    suspend fun deleteMeasurement(id: String) = dao.deleteMeasurement(id)

    /** Creates (or brings back) a custom measurement such as "Neck" or "Wrist". */
    suspend fun addCustomType(name: String, kind: CustomUnitKind): String? {
        val n = name.trim().take(30)
        if (n.isEmpty()) return null
        val existing = dao.customTypeByName(n)
        if (existing != null) { dao.upsertCustomType(existing.copy(archived = false)); return existing.id }
        val id = Ids.newId(time.nowMillis())
        dao.upsertCustomType(CustomMeasurementTypeEntity(id, n, kind))
        return id
    }

    suspend fun archiveCustomType(t: CustomMeasurementTypeEntity) = dao.upsertCustomType(t.copy(archived = true))

    // ---- photos ----

    val photoDir: File get() = File(context.filesDir, "photos").apply { mkdirs() }
    fun photoFile(p: ProgressPhotoEntity) = File(photoDir, p.fileName)

    /**
     * Copies a picked or captured picture into app-private storage. It is decoded and saved again as JPEG
     * (longest side at most 2048 px), which also drops location and other metadata. The original is never changed.
     */
    suspend fun importPhoto(uri: Uri, note: String? = null, pose: PhotoPose? = null): ProgressPhotoEntity? = withContext(Dispatchers.IO) {
        val bitmap = runCatching {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width; val h = info.size.height
                val scale = minOf(1.0, 2048.0 / maxOf(w, h))
                if (scale < 1.0) decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
            }
        }.getOrNull() ?: return@withContext null
        val id = Ids.newId(time.nowMillis())
        val file = File(photoDir, "$id.jpg")
        val tmp = File(photoDir, "$id.tmp")
        try {
            tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            if (!tmp.renameTo(file)) return@withContext null
            val zone = time.zone()
            val now = time.nowMillis()
            val entity = ProgressPhotoEntity(
                id = id, fileName = file.name, takenAt = now, zoneId = zone.id,
                localDate = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString(), note = note, pose = pose,
                width = bitmap.width, height = bitmap.height, bytes = file.length(), sha256 = sha256(file),
            )
            dao.insertPhoto(entity)
            entity
        } catch (e: Exception) {
            file.delete(); null
        } finally {
            tmp.delete(); bitmap.recycle()
        }
    }

    suspend fun updatePhoto(p: ProgressPhotoEntity) = dao.updatePhoto(p)

    /** Deletes the app's own copy and its record. Pictures in the phone's gallery are never touched. */
    suspend fun deletePhoto(p: ProgressPhotoEntity) = withContext(Dispatchers.IO) {
        dao.deletePhoto(p.id)
        File(photoDir, p.fileName).delete()
    }

    /** Removes files left behind by an interrupted import or restore. */
    suspend fun cleanOrphanPhotos() = withContext(Dispatchers.IO) {
        val known = dao.photoFiles().toSet()
        photoDir.listFiles()?.filter { it.name !in known }?.forEach { it.delete() }
    }

    fun zone(): ZoneId = time.zone()

    companion object {
        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { input -> val buf = ByteArray(64 * 1024); while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
