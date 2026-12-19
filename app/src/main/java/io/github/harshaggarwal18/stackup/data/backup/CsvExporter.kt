package io.github.harshaggarwal18.stackup.data.backup

import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.core.Units
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.io.Writer
import java.math.BigDecimal
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Spreadsheet-friendly export (a zip of CSV files, UTF-8). For moving data to other apps, not for restoring:
 * use a backup file for that. Weights are in kg and distances in metres, with exact decimals.
 */
class CsvExporter(private val db: StackUpDatabase) {
    suspend fun write(out: OutputStream) = withContext(Dispatchers.IO) {
        ZipOutputStream(out.buffered()).use { zip ->
            val w = zip.writer(Charsets.UTF_8)
            fun entry(name: String, block: (Writer) -> Unit) { zip.putNextEntry(ZipEntry(name)); w.write("\uFEFF"); block(w); w.flush(); zip.closeEntry() }
            db.runInTransaction {
                val sql = db.openHelper.readableDatabase
                entry("workout_sets.csv") { out ->
                    row(out, listOf("date", "start_time_ms", "workout", "exercise", "exercise_order", "set", "set_type", "completed", "weight_kg", "assist_kg", "reps", "duration_s", "distance_m", "rpe", "rir", "exercise_note", "workout_note"))
                    sql.query(
                        """SELECT s.local_date, s.started_at, s.name, se.name_snapshot, se.position, st.position, st.set_type, st.completed, st.load_mg, st.assist_mg,
                           st.reps, st.duration_ms, st.distance_mm, st.rpe_x10, st.rir, se.note, s.note
                           FROM session_set st JOIN session_exercise se ON se.id = st.session_exercise_id JOIN session s ON s.id = se.session_id
                           WHERE s.status = 'FINISHED' ORDER BY s.started_at, se.position, st.position""",
                    ).use { c ->
                        while (c.moveToNext()) row(out, listOf(
                            c.getString(0), c.getLong(1).toString(), c.getString(2), c.getString(3), (c.getInt(4) + 1).toString(), (c.getInt(5) + 1).toString(),
                            c.getString(6).lowercase(), if (c.getInt(7) == 1) "yes" else "no",
                            kg(c.longOrNull(8)), kg(c.longOrNull(9)), c.longOrNull(10)?.toString() ?: "",
                            c.longOrNull(11)?.let { NumberText.plain(BigDecimal.valueOf(it, 3), 3) } ?: "",
                            c.longOrNull(12)?.let { NumberText.plain(BigDecimal.valueOf(it, 3), 3) } ?: "",
                            c.longOrNull(13)?.let { NumberText.plain(BigDecimal.valueOf(it, 1), 1) } ?: "", c.longOrNull(14)?.toString() ?: "",
                            c.getString(15) ?: "", c.getString(16) ?: "",
                        ))
                    }
                }
                entry("body.csv") { out ->
                    row(out, listOf("date", "measure", "value", "unit", "note"))
                    sql.query("SELECT m.local_date, m.kind, t.name, m.value_canonical, t.unit_kind, m.note FROM measurement m LEFT JOIN custom_measurement_type t ON t.id = m.custom_type_id ORDER BY m.measured_at").use { c ->
                        while (c.moveToNext()) {
                            val kind = c.getString(1)
                            val v = c.getLong(3)
                            val (value, unit) = when {
                                kind == "BODY_WEIGHT" -> kg(v) to "kg"
                                c.getString(4) == "NUMBER" -> NumberText.plain(BigDecimal.valueOf(v, 2), 2) to ""
                                else -> NumberText.plain(Units.umToLength(v, io.github.harshaggarwal18.stackup.core.LengthUnit.CM), 4) to "cm"
                            }
                            row(out, listOf(c.getString(0), c.getString(2) ?: kind.lowercase(), value, unit, c.getString(5) ?: ""))
                        }
                    }
                }
                entry("steps.csv") { out ->
                    row(out, listOf("date", "steps"))
                    sql.query("SELECT local_date, steps FROM step_day ORDER BY local_date").use { c -> while (c.moveToNext()) row(out, listOf(c.getString(0), c.getLong(1).toString())) }
                }
            }
        }
    }

    private fun android.database.Cursor.longOrNull(i: Int): Long? = if (isNull(i)) null else getLong(i)
    private fun kg(mg: Long?): String = mg?.let { NumberText.plain(BigDecimal.valueOf(it, 6), 6) } ?: ""

    companion object {
        /** RFC 4180 quoting, and a leading apostrophe on text that a spreadsheet would run as a formula. */
        fun cell(raw: String): String {
            val safe = if (raw.isNotEmpty() && raw[0] in "=+-@\t\r" && raw.toBigDecimalOrNull() == null) "'$raw" else raw
            return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
        }
        fun row(w: Writer, cells: List<String>) { w.write(cells.joinToString(",") { cell(it) }); w.write("\r\n") }
    }
}
