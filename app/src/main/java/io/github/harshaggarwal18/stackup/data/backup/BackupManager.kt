package io.github.harshaggarwal18.stackup.data.backup

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupException(message: String) : Exception(message)

/** What a backup file holds, after it has been checked. */
class BackupContent(
    val createdAt: Long,
    val appVersion: String,
    val tables: Map<String, List<JsonObject>>,
    /** Photo files extracted to a private staging folder (name -> file). */
    val photos: Map<String, File>,
) {
    fun count(table: String) = tables[table]?.size ?: 0
}

/**
 * Versioned backup: a zip with backup.json (every user table, row by row) and, only if asked, photos/.
 * Restore checks the format, the schema version, every table and column name, sizes and photo names before
 * touching the database, then writes everything in one transaction.
 */
class BackupManager(private val db: StackUpDatabase, private val photoDir: File, private val stagingDir: File) {
    enum class Mode { REPLACE, MERGE }

    fun interface Clock { fun now(): Long }

    suspend fun write(out: OutputStream, includePhotos: Boolean, appVersion: String, now: Long) = withContext(Dispatchers.IO) {
        val tables = LinkedHashMap<String, JsonArray>()
        val photoNames = ArrayList<String>()
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            for (t in TABLES) {
                val where = WHERE[t] ?: ""
                sql.query("SELECT * FROM $t $where").use { cur -> tables[t] = JsonArray(rows(cur)) }
            }
            sql.query("SELECT file_name FROM progress_photo").use { while (it.moveToNext()) photoNames += it.getString(0) }
        }
        val json = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("schema", db.openHelper.readableDatabase.version)
            put("created_at", now)
            put("app_version", appVersion)
            put("includes_photos", includePhotos)
            put("tables", JsonObject(tables))
        }
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(JSON_NAME))
            zip.write(Json.encodeToString(JsonObject.serializer(), json).toByteArray())
            zip.closeEntry()
            if (includePhotos) for (name in photoNames) {
                val f = File(photoDir, name)
                if (!f.isFile || !SAFE_NAME.matches(name)) continue
                zip.putNextEntry(ZipEntry("photos/$name"))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun rows(cur: Cursor): List<JsonObject> {
        val out = ArrayList<JsonObject>()
        val names = cur.columnNames
        while (cur.moveToNext()) {
            out += JsonObject(names.indices.associate { i ->
                names[i] to when (cur.getType(i)) {
                    Cursor.FIELD_TYPE_NULL -> JsonNull
                    Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(cur.getLong(i))
                    Cursor.FIELD_TYPE_FLOAT -> JsonPrimitive(cur.getDouble(i))
                    else -> JsonPrimitive(cur.getString(i))
                }
            })
        }
        return out
    }

    /** Reads and checks a backup without changing anything. Throws [BackupException] with a plain reason. */
    suspend fun read(input: InputStream): BackupContent = withContext(Dispatchers.IO) {
        stagingDir.deleteRecursively(); stagingDir.mkdirs()
        var jsonBytes: ByteArray? = null
        val photos = HashMap<String, File>()
        var total = 0L
        var entries = 0
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (++entries > MAX_ENTRIES) throw BackupException("The file has too many entries.")
                val name = e.name
                when {
                    e.isDirectory -> Unit
                    name == JSON_NAME -> {
                        if (jsonBytes != null) throw BackupException("The file contains two backups.")
                        jsonBytes = readLimited(zip, MAX_JSON) ?: throw BackupException("The backup data is too large.")
                        total += jsonBytes!!.size
                    }
                    name.startsWith("photos/") -> {
                        val file = name.removePrefix("photos/")
                        if (!SAFE_NAME.matches(file)) throw BackupException("The file contains an unexpected path: $name")
                        val dest = File(stagingDir, file)
                        val n = dest.outputStream().use { copyLimited(zip, it, MAX_PHOTO) } ?: throw BackupException("A photo in the file is too large.")
                        total += n
                        if (total > MAX_TOTAL) throw BackupException("The file is too large.")
                        photos[file] = dest
                    }
                    else -> Unit // unknown entries are ignored, never extracted
                }
            }
        }
        val bytes = jsonBytes ?: throw BackupException("This is not a StackUp backup (backup.json is missing).")
        val root = runCatching { Json.parseToJsonElement(bytes.decodeToString()).jsonObject }.getOrNull()
            ?: throw BackupException("The backup data is damaged.")
        if (root["format"]?.jsonPrimitive?.content != FORMAT) throw BackupException("This is not a StackUp backup.")
        val version = root["version"]?.jsonPrimitive?.int ?: throw BackupException("The backup has no version.")
        if (version > VERSION) throw BackupException("This backup was made by a newer StackUp. Update the app first.")
        val schema = root["schema"]?.jsonPrimitive?.int ?: 0
        val current = db.openHelper.readableDatabase.version
        if (schema > current) throw BackupException("This backup was made by a newer StackUp. Update the app first.")
        val tablesJson = root["tables"]?.jsonObject ?: throw BackupException("The backup has no data.")
        val tables = LinkedHashMap<String, List<JsonObject>>()
        val sql = db.openHelper.readableDatabase
        for ((name, rowsEl) in tablesJson) {
            if (name !in TABLES) throw BackupException("Unknown table in backup: $name")
            val columns = columnsOf(sql, name)
            val rows = runCatching { rowsEl.jsonArray.map { it.jsonObject } }.getOrNull() ?: throw BackupException("Table $name is damaged.")
            if (rows.size > MAX_ROWS) throw BackupException("Table $name has too many rows.")
            rows.forEach { r ->
                r.keys.firstOrNull { it !in columns }?.let { throw BackupException("Unknown column $it in $name.") }
                r.values.forEach { v -> if (v !is JsonPrimitive && v !is JsonNull) throw BackupException("Unexpected value in $name.") }
            }
            tables[name] = rows
        }
        val referenced = tables["progress_photo"].orEmpty().mapNotNull { (it["file_name"] as? JsonPrimitive)?.content }.toSet()
        if (referenced.any { !SAFE_NAME.matches(it) }) throw BackupException("A photo record has an unsafe file name.")
        // Photos not referenced by a record are dropped.
        photos.keys.filter { it !in referenced }.forEach { photos.remove(it)?.delete() }
        BackupContent(
            createdAt = root["created_at"]?.jsonPrimitive?.longOrNull ?: 0,
            appVersion = root["app_version"]?.jsonPrimitive?.content ?: "?",
            tables = tables, photos = photos,
        )
    }

    data class RestoreResult(val inserted: Map<String, Int>, val skipped: Int)

    /** Writes a checked backup in one transaction. REPLACE clears your data first; MERGE keeps it and adds what is new. */
    suspend fun restore(content: BackupContent, mode: Mode): RestoreResult = withContext(Dispatchers.IO) {
        val inserted = HashMap<String, Int>()
        var skipped = 0
        val oldPhotos = photoDir.listFiles()?.map { it.name }.orEmpty()
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            if (mode == Mode.REPLACE) {
                for (t in TABLES.reversed()) sql.execSQL("DELETE FROM $t ${WHERE[t] ?: ""}")
                sql.execSQL("DELETE FROM exercise_fts WHERE exercise_id NOT IN (SELECT id FROM exercise)")
                sql.execSQL("DELETE FROM rest_timer")
            } else if (exists(sql, "SELECT 1 FROM active_workout")) {
                skipped += content.count("active_workout")
            }
            for (t in TABLES) {
                if (t == "active_workout" && mode == Mode.MERGE && exists(sql, "SELECT 1 FROM active_workout")) continue
                val columns = columnsOf(sql, t)
                for (row in content.tables[t].orEmpty()) {
                    val fixed = fixReferences(sql, t, row) ?: run { skipped++; null } ?: continue
                    val cv = ContentValues()
                    for ((k, v) in fixed) if (k in columns) put(cv, k, v)
                    val id = sql.insert(t, SQLiteDatabase.CONFLICT_IGNORE, cv)
                    if (id != -1L) inserted[t] = (inserted[t] ?: 0) + 1 else skipped++
                }
            }
            rebuildFts(sql)
        }
        // Database committed: now move photos in. A crash here leaves only orphan files, cleaned up at start.
        photoDir.mkdirs()
        for ((name, file) in content.photos) {
            val dest = File(photoDir, name)
            if (!dest.exists()) { file.copyTo(dest); }
        }
        if (mode == Mode.REPLACE) {
            val keep = content.tables["progress_photo"].orEmpty().mapNotNull { (it["file_name"] as? JsonPrimitive)?.content }.toSet()
            oldPhotos.filter { it !in keep }.forEach { File(photoDir, it).delete() }
        }
        stagingDir.deleteRecursively()
        RestoreResult(inserted, skipped)
    }

    /** Returns the row with broken links fixed (or null to skip it), so a restore never fails on a foreign key. */
    private fun fixReferences(sql: SupportSQLiteDatabase, table: String, row: JsonObject): JsonObject? {
        fun str(k: String) = (row[k] as? JsonPrimitive)?.takeIf { it !is JsonNull && it.isString }?.content
        fun has(t: String, id: String?) = id != null && exists(sql, "SELECT 1 FROM $t WHERE id = ?", id)
        fun with(k: String, v: JsonElement) = JsonObject(row + (k to v))
        return when (table) {
            "exercise_alias", "exercise_muscle", "exercise_user" -> row.takeIf { has("exercise", str("exercise_id")) }
            "routine_exercise" -> row.takeIf { has("routine", str("routine_id")) && has("exercise", str("exercise_id")) }
            "routine_set" -> row.takeIf { has("routine_exercise", str("routine_exercise_id")) }
            "session" -> if (str("routine_id") != null && !has("routine", str("routine_id"))) with("routine_id", JsonNull) else row
            "session_exercise" -> when {
                !has("session", str("session_id")) -> null
                str("exercise_id") != null && !has("exercise", str("exercise_id")) -> with("exercise_id", JsonNull)
                else -> row
            }
            "session_set" -> row.takeIf { has("session_exercise", str("session_exercise_id")) }
            "active_workout" -> row.takeIf { has("session", str("session_id")) }
            "measurement" -> row.takeIf { str("custom_type_id") == null || has("custom_measurement_type", str("custom_type_id")) }
            else -> row
        }
    }

    private fun rebuildFts(sql: SupportSQLiteDatabase) {
        val missing = ArrayList<Pair<String, String>>()
        sql.query("SELECT id FROM exercise WHERE id NOT IN (SELECT exercise_id FROM exercise_fts)").use { while (it.moveToNext()) missing += it.getString(0) to "" }
        for ((id, _) in missing) {
            val e = sql.query("SELECT name, equipment, group_key FROM exercise WHERE id = ?", arrayOf(id)).use { if (it.moveToFirst()) Triple(it.getString(0), it.getString(1), it.getString(2)) else null } ?: continue
            val aliases = sql.query("SELECT alias FROM exercise_alias WHERE exercise_id = ?", arrayOf(id)).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
            val text = (listOf(e.first) + aliases + listOfNotNull(e.second) + e.third.replace('_', ' ')).joinToString(" ")
            val cv = ContentValues().apply { put("exercise_id", id); put("text", text) }
            sql.insert("exercise_fts", SQLiteDatabase.CONFLICT_NONE, cv)
        }
    }

    private fun put(cv: ContentValues, k: String, v: JsonElement) {
        when {
            v is JsonNull -> cv.putNull(k)
            v is JsonPrimitive && v.isString -> cv.put(k, v.content)
            v is JsonPrimitive && v.longOrNull != null -> cv.put(k, v.longOrNull)
            v is JsonPrimitive && v.doubleOrNull != null -> cv.put(k, v.doubleOrNull)
            v is JsonPrimitive && v.booleanOrNull != null -> cv.put(k, if (v.booleanOrNull == true) 1 else 0)
            else -> cv.putNull(k)
        }
    }

    private fun exists(sql: SupportSQLiteDatabase, q: String, vararg args: String): Boolean =
        sql.query(q, args).use { it.moveToFirst() }

    private fun columnsOf(sql: SupportSQLiteDatabase, table: String): Set<String> =
        sql.query("PRAGMA table_info($table)").use { c -> buildSet { val i = c.getColumnIndexOrThrow("name"); while (c.moveToNext()) add(c.getString(i)) } }

    private fun readLimited(input: InputStream, max: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        return if (copyLimited(input, out, max) == null) null else out.toByteArray()
    }

    private fun copyLimited(input: InputStream, out: OutputStream, max: Long): Long? {
        val buf = ByteArray(64 * 1024)
        var n = 0L
        while (true) {
            val r = input.read(buf)
            if (r < 0) return n
            n += r
            if (n > max) return null
            out.write(buf, 0, r)
        }
    }

    companion object {
        const val FORMAT = "stackup-backup"
        const val VERSION = 1
        const val JSON_NAME = "backup.json"
        /** Parents before children, so foreign keys are satisfied while inserting. */
        val TABLES = listOf(
            "exercise", "exercise_alias", "exercise_muscle", "exercise_user",
            "routine", "routine_exercise", "routine_set",
            "session", "session_exercise", "session_set", "active_workout",
            "custom_measurement_type", "measurement", "progress_photo", "step_day",
        )
        /** Built-in exercises come with the app, so only custom ones (and their names and muscles) are saved. */
        private val WHERE = mapOf(
            "exercise" to "WHERE source = 'USER'",
            "exercise_alias" to "WHERE exercise_id IN (SELECT id FROM exercise WHERE source = 'USER')",
            "exercise_muscle" to "WHERE exercise_id IN (SELECT id FROM exercise WHERE source = 'USER')",
        )
        val SAFE_NAME = Regex("^[A-Za-z0-9_-]{1,80}\\.jpg$")
        private const val MAX_ENTRIES = 20_000
        private const val MAX_JSON = 200L * 1024 * 1024
        private const val MAX_PHOTO = 40L * 1024 * 1024
        private const val MAX_TOTAL = 4L * 1024 * 1024 * 1024
        private const val MAX_ROWS = 2_000_000

    }
}
