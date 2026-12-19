package io.github.harshaggarwal18.stackup.data.plan

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Just enough of the .xlsx format to write the plan template and read a filled sheet back. No library needed. */
object Xlsx {
    private const val MAX_PART = 20L * 1024 * 1024

    /** Rows of text from the sheet named "Plan" (else the first sheet). Numbers come back as written by Excel. */
    fun read(input: InputStream): List<List<String>> {
        val parts = HashMap<String, ByteArray>()
        ZipInputStream(input.buffered()).use { zip ->
            var count = 0
            while (true) {
                val e = zip.nextEntry ?: break
                if (++count > 500) break
                val n = e.name
                if (n == "xl/workbook.xml" || n == "xl/_rels/workbook.xml.rels" || n == "xl/sharedStrings.xml" || (n.startsWith("xl/worksheets/") && n.endsWith(".xml"))) {
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(32 * 1024); var total = 0L
                    while (true) { val r = zip.read(buf); if (r < 0) break; total += r; require(total <= MAX_PART) { "The Excel file is too large." }; out.write(buf, 0, r) }
                    parts[n] = out.toByteArray()
                }
            }
        }
        val strings = parts["xl/sharedStrings.xml"]?.let(::sharedStrings).orEmpty()
        val sheetPath = sheetPath(parts) ?: parts.keys.filter { it.startsWith("xl/worksheets/") }.minOrNull() ?: return emptyList()
        return rows(parts[sheetPath] ?: return emptyList(), strings)
    }

    private fun parser(bytes: ByteArray): XmlPullParser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(bytes.inputStream(), "UTF-8")
    }

    private fun sheetPath(parts: Map<String, ByteArray>): String? {
        val wb = parts["xl/workbook.xml"] ?: return null
        val rels = parts["xl/_rels/workbook.xml.rels"] ?: return null
        var rid: String? = null; var firstRid: String? = null
        parser(wb).let { p -> while (p.next() != XmlPullParser.END_DOCUMENT) if (p.eventType == XmlPullParser.START_TAG && p.name == "sheet") {
            val id = p.getAttributeValue(null, "r:id"); if (firstRid == null) firstRid = id
            if (p.getAttributeValue(null, "name")?.equals("Plan", true) == true) rid = id
        } }
        val want = rid ?: firstRid ?: return null
        parser(rels).let { p -> while (p.next() != XmlPullParser.END_DOCUMENT) if (p.eventType == XmlPullParser.START_TAG && p.name == "Relationship" && p.getAttributeValue(null, "Id") == want) {
            val target = p.getAttributeValue(null, "Target") ?: return null
            return if (target.startsWith("/")) target.removePrefix("/") else "xl/" + target.removePrefix("./")
        } }
        return null
    }

    private fun sharedStrings(bytes: ByteArray): List<String> {
        val out = ArrayList<String>()
        val p = parser(bytes)
        var cur: StringBuilder? = null
        var inT = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) { "si" -> cur = StringBuilder(); "t" -> inT = true }
                XmlPullParser.TEXT -> if (inT) cur?.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) { "t" -> inT = false; "si" -> { out += cur.toString(); cur = null } }
            }
        }
        return out
    }

    private fun colIndex(ref: String): Int { var n = 0; for (ch in ref) { if (!ch.isLetter()) break; n = n * 26 + (ch.uppercaseChar() - 'A' + 1) }; return n - 1 }

    private fun rows(bytes: ByteArray, strings: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val p = parser(bytes)
        var row: MutableMap<Int, String>? = null
        var col = 0; var type: String? = null; var value = StringBuilder(); var inValue = false
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> row = HashMap()
                    "c" -> { col = p.getAttributeValue(null, "r")?.let(::colIndex) ?: ((row?.keys?.maxOrNull() ?: -1) + 1); type = p.getAttributeValue(null, "t"); value = StringBuilder() }
                    "v", "t" -> inValue = true
                }
                XmlPullParser.TEXT -> if (inValue) value.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> inValue = false
                    "c" -> row?.set(col, if (type == "s") strings.getOrNull(value.toString().trim().toIntOrNull() ?: -1).orEmpty() else value.toString())
                    "row" -> { row?.let { r -> val max = r.keys.maxOrNull() ?: -1; rows += (0..max).map { r[it].orEmpty() } }; row = null; if (rows.size > 3100) return rows }
                }
            }
        }
        return rows
    }

    /** Writes a workbook of text cells. Every cell is stored as text so Excel never turns "8-12" into a date. */
    fun write(out: OutputStream, sheets: List<Pair<String, List<List<String>>>>) {
        ZipOutputStream(out.buffered()).use { zip ->
            fun put(name: String, text: String) { zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
                sheets.indices.joinToString("") { """<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" } + "</Types>")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""" +
                sheets.mapIndexed { i, s -> """<sheet name="${esc(s.first)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""" }.joinToString("") + "</sheets></workbook>")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                sheets.indices.joinToString("") { """<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""" } +
                """<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border/></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="49" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="49" fontId="1" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyFont="1"/></cellXfs></styleSheet>""")
            sheets.forEachIndexed { i, (_, rows) ->
                val width = rows.maxOfOrNull { it.size } ?: 1
                val sb = StringBuilder("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols><col min="1" max="${maxOf(width, 18)}" width="16" style="1" customWidth="1"/></cols><sheetData>""")
                rows.forEachIndexed { r, cells ->
                    sb.append("""<row r="${r + 1}">""")
                    cells.forEachIndexed { c, v -> sb.append("""<c r="${colName(c)}${r + 1}" t="inlineStr" s="${if (r == 0) 2 else 1}"><is><t xml:space="preserve">${esc(v)}</t></is></c>""") }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
                put("xl/worksheets/sheet${i + 1}.xml", sb.toString())
            }
        }
    }

    private fun colName(i: Int): String { var n = i + 1; val sb = StringBuilder(); while (n > 0) { val m = (n - 1) % 26; sb.insert(0, 'A' + m); n = (n - 1) / 26 }; return sb.toString() }
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").filter { it == '\t' || it == '\n' || it >= ' ' }
}
