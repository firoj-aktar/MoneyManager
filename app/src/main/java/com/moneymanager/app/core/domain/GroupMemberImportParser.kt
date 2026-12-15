package com.moneymanager.app.core.domain

import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.model.GroupCustomField
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

data class ImportedGroupMember(
    val rowNumber: Int,
    val name: String,
    val phoneNumber: String,
    val amountMinorUnits: Long,
    val note: String?,
    val customFieldValues: Map<String, String> = emptyMap()
)

data class GroupImportRowError(
    val rowNumber: Int,
    val reason: String
)

data class GroupImportResult(
    val validMembers: List<ImportedGroupMember>,
    val duplicateCount: Int,
    val errors: List<GroupImportRowError>
)

/**
 * 100% offline, zero-dependency Excel (.xlsx) and CSV bulk importer + demo template generator
 * for Group Collections (School, Mess, Tuition, Hostel, Society, Gym, Office, Club, Custom).
 *
 * Security invariants:
 * - Caps uncompressed XML entries at 5 MB and row count at 20,000 against zip-bomb / DoS files.
 * - Disables DTDs and external entities in XML parsing against XXE attacks.
 * - Handles Excel numeric/scientific-notation phone cells via exact BigDecimal (never Double/Float).
 * - Preserves full UTF-8 Bengali, Hindi, and English characters.
 */
object GroupMemberImportParser {

    private const val MAX_XML_ENTRY_BYTES = 5 * 1024 * 1024
    private const val MAX_ROWS = 20_000

    private val NAME_HEADERS = setOf("name", "studentname", "membername", "member", "student", "fullname", "নাম", "नाम")
    private val PHONE_HEADERS = setOf("phone", "phonenumber", "mobile", "mobilenumber", "contact", "number", "ফোন", "फोन")
    private val AMOUNT_HEADERS = setOf("amount", "fee", "fees", "monthlyamount", "monthlyfee", "total", "totalamount", "টাকা", "राशि")
    private val NOTE_HEADERS = setOf("note", "room", "class", "roll", "classrollroomnote", "roomornote", "details", "section", "batch", "ক্লাস")

    fun demoRows(groupType: String): List<List<String>> =
        demoRowsForGroup(groupType, emptyList())

    /**
     * Generates Excel/CSV demo rows matching a group's exact dynamic fields (label headers).
     * When [customFields] is empty, uses the classic 4-column template.
     */
    fun demoRowsForGroup(groupType: String, customFields: List<GroupCustomField>): List<List<String>> {
        if (customFields.isEmpty()) {
            val header = listOf("Name", "Phone", "Amount", "Class / Roll / Room / Note")
            val isAcademic = groupType.equals("School", ignoreCase = true) ||
                groupType.equals("Tuition", ignoreCase = true)
            return if (isAcademic) {
                listOf(
                    header,
                    listOf("Rahul Das", "9876543210", "1500", "Class 6 - Roll 12"),
                    listOf("Priya Sen", "9876543211", "1500", "Class 6 - Roll 13"),
                    listOf("রাহিম শেখ", "9876543212", "1200", "Class 5 - Roll 04")
                )
            } else {
                listOf(
                    header,
                    listOf("Rohan Roy", "9876543210", "3500", "Room 101"),
                    listOf("Suresh Das", "9876543211", "3500", "Room 102"),
                    listOf("অমিত পাল", "9876543212", "3000", "Room 103")
                )
            }
        }
        val header = listOf("Name", "Phone", "Amount") + customFields.map { it.label } + listOf("Note")
        val row1 = listOf("Rahul Das", "9876543210", "1500") +
            customFields.map { sampleValueForField(it, 0) } + listOf("Sample note")
        val row2 = listOf("Priya Sen", "9876543211", "1500") +
            customFields.map { sampleValueForField(it, 1) } + listOf("")
        val row3 = listOf("রাহিম শেখ", "9876543212", "1200") +
            customFields.map { sampleValueForField(it, 2) } + listOf("বাংলা নাম সাপোর্ট")
        return listOf(header, row1, row2, row3)
    }

    private fun sampleValueForField(field: GroupCustomField, rowIdx: Int): String {
        val k = "${field.key} ${field.label}".lowercase()
        return when {
            k.contains("class") -> listOf("Class 6", "Class 6", "Class 5")[rowIdx]
            k.contains("roll") -> listOf("12", "13", "04")[rowIdx]
            k.contains("section") -> listOf("A", "A", "B")[rowIdx]
            k.contains("batch") -> listOf("Morning", "Evening", "Morning")[rowIdx]
            k.contains("subject") -> listOf("Maths", "Science", "English")[rowIdx]
            k.contains("room") -> listOf("101", "102", "103")[rowIdx]
            k.contains("bed") -> listOf("B1", "B2", "B1")[rowIdx]
            k.contains("floor") -> listOf("1st", "1st", "2nd")[rowIdx]
            k.contains("flat") -> listOf("A-101", "A-102", "B-201")[rowIdx]
            k.contains("tower") || k.contains("block") -> listOf("Tower A", "Tower A", "Tower B")[rowIdx]
            k.contains("plan") -> listOf("Monthly", "Quarterly", "Monthly")[rowIdx]
            k.contains("slot") || k.contains("time") -> listOf("6 AM", "7 PM", "6 AM")[rowIdx]
            k.contains("code") || k.contains("id") -> listOf("ID-01", "ID-02", "ID-03")[rowIdx]
            k.contains("dept") || k.contains("department") -> listOf("Sales", "Accounts", "HR")[rowIdx]
            k.contains("father") || k.contains("guardian") || k.contains("parent") -> listOf("S. Das", "A. Sen", "K. শেখ")[rowIdx]
            else -> "${field.label} ${rowIdx + 1}"
        }
    }

    fun buildDemoCsvBytes(groupType: String): ByteArray =
        buildDemoCsvBytesForGroup(groupType, emptyList())

    fun buildDemoCsvBytesForGroup(groupType: String, customFields: List<GroupCustomField>): ByteArray {
        val sb = StringBuilder()
        // UTF-8 BOM ensures Excel opens Bengali / Hindi text cleanly without garbling.
        sb.append('\uFEFF')
        for (row in demoRowsForGroup(groupType, customFields)) {
            sb.append(row.joinToString(",") { escapeCsv(it) })
            sb.append("\r\n")
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    /**
     * Generates a genuine OOXML `.xlsx` Excel workbook (opens in Excel, Google Sheets, WPS, LibreOffice).
     * Includes Sheet 1 ("Members") with the group's dynamic columns and Sheet 2 ("Field Guide")
     * documenting each column's exact **Label**, **Key**, and **Required / Optional** rule.
     */
    fun buildDemoXlsxBytes(groupType: String): ByteArray =
        buildDemoXlsxBytesForGroup(groupType, emptyList())

    fun buildDemoXlsxBytesForGroup(groupType: String, customFields: List<GroupCustomField>): ByteArray {
        val rows = demoRowsForGroup(groupType, customFields)
        val guideRows = buildList {
            add(listOf("Column Label", "Field Key", "Required", "Notes"))
            add(listOf("Name", "name", "Yes", "Full name (English, বাংলা or हिन्दी)"))
            add(listOf("Phone", "phone", "Yes", "7-15 digit mobile number (for SIM SMS)"))
            add(listOf("Amount", "amount", "Yes", "Monthly fee / amount (> 0)"))
            for (f in customFields) {
                add(listOf(f.label, f.key, if (f.required) "Yes" else "Optional", "Custom field for this group"))
            }
            add(listOf("Note", "note", "Optional", "Extra remarks or details"))
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun put(path: String, xml: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(xml.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }

            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )

            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Members" sheetId="1" r:id="rId1"/>
    <sheet name="Field Guide" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""
            )

            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
</Relationships>"""
            )

            fun buildSheetXml(sheetRows: List<List<String>>, numericColIdx: Int?): String = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                sheetRows.forEachIndexed { rIdx, row ->
                    val rNum = rIdx + 1
                    append("""<row r="$rNum">""")
                    row.forEachIndexed { cIdx, cellVal ->
                        val colLetter = columnIndexToLetters(cIdx)
                        val isNumeric = rIdx > 0 && numericColIdx != null && cIdx == numericColIdx && cellVal.all { it.isDigit() || it == '.' }
                        if (isNumeric) {
                            append("""<c r="$colLetter$rNum"><v>${escapeXml(cellVal)}</v></c>""")
                        } else {
                            append("""<c r="$colLetter$rNum" t="inlineStr"><is><t>${escapeXml(cellVal)}</t></is></c>""")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }

            put("xl/worksheets/sheet1.xml", buildSheetXml(rows, numericColIdx = 2))
            put("xl/worksheets/sheet2.xml", buildSheetXml(guideRows, numericColIdx = null))
        }
        return baos.toByteArray()
    }

    fun parseAuto(
        fileName: String,
        bytes: ByteArray,
        existingPhones: Set<String>
    ): GroupImportResult = parseAutoForGroup(fileName, bytes, existingPhones, emptyList())

    fun parseAutoForGroup(
        fileName: String,
        bytes: ByteArray,
        existingPhones: Set<String>,
        customFields: List<GroupCustomField>
    ): GroupImportResult {
        val isZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()
        return if (fileName.lowercase().endsWith(".xlsx") || isZip) {
            parseXlsxBytes(bytes, existingPhones, customFields)
        } else {
            parseCsvBytes(bytes, existingPhones, customFields)
        }
    }

    fun parseCsvBytes(
        bytes: ByteArray,
        existingPhones: Set<String>,
        customFields: List<GroupCustomField> = emptyList()
    ): GroupImportResult {
        val text = String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
        val rows = parseCsvText(text)
        return mapRowsToMembers(rows, existingPhones, customFields)
    }

    fun parseXlsxBytes(
        bytes: ByteArray,
        existingPhones: Set<String>,
        customFields: List<GroupCustomField> = emptyList()
    ): GroupImportResult {
        var sharedStringsXml: ByteArray? = null
        var firstSheetXml: ByteArray? = null
        val sheetEntries = mutableListOf<Pair<String, ByteArray>>()

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val lower = entry.name.lowercase()
                    when {
                        lower == "xl/sharedstrings.xml" -> sharedStringsXml = readBounded(zis)
                        lower == "xl/worksheets/sheet1.xml" -> firstSheetXml = readBounded(zis)
                        lower.startsWith("xl/worksheets/sheet") && lower.endsWith(".xml") -> {
                            sheetEntries.add(lower to readBounded(zis))
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sheetBytes = firstSheetXml
            ?: sheetEntries.minByOrNull { it.first }?.second
            ?: return GroupImportResult(
                validMembers = emptyList(),
                duplicateCount = 0,
                errors = listOf(GroupImportRowError(0, "No worksheet found inside Excel (.xlsx) file."))
            )

        val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        val rows = parseWorksheetRows(sheetBytes, sharedStrings)
        return mapRowsToMembers(rows, existingPhones, customFields)
    }

    private fun readBounded(zis: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zis.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_XML_ENTRY_BYTES) {
                throw IllegalArgumentException("Excel file is too large to process safely (max 5 MB XML).")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun newSafeDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true) }
    }.newDocumentBuilder()

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val doc = newSafeDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
        val siNodes = doc.getElementsByTagName("si")
        val list = ArrayList<String>(siNodes.length)
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as? Element ?: continue
            val tNodes = si.getElementsByTagName("t")
            val combined = buildString {
                for (j in 0 until tNodes.length) {
                    append(tNodes.item(j).textContent.orEmpty())
                }
            }
            list.add(combined)
        }
        return list
    }

    private fun parseWorksheetRows(sheetBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = newSafeDocumentBuilder().parse(ByteArrayInputStream(sheetBytes))
        val rowNodes = doc.getElementsByTagName("row")
        val result = mutableListOf<List<String>>()
        val limit = rowNodes.length.coerceAtMost(MAX_ROWS)
        for (i in 0 until limit) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val cellNodes = rowEl.getElementsByTagName("c")
            val cellMap = sortedMapOf<Int, String>()
            for (j in 0 until cellNodes.length) {
                val cEl = cellNodes.item(j) as? Element ?: continue
                val ref = cEl.getAttribute("r")
                val colIdx = columnLettersToIndex(ref.takeWhile { it.isLetter() }).takeIf { it >= 0 } ?: j
                val type = cEl.getAttribute("t")
                val value = when (type) {
                    "s" -> {
                        val idxStr = cEl.getElementsByTagName("v").item(0)?.textContent?.trim()
                        val idx = idxStr?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        val tNodes = cEl.getElementsByTagName("t")
                        buildString {
                            for (k in 0 until tNodes.length) append(tNodes.item(k).textContent.orEmpty())
                        }
                    }
                    "str" -> cEl.getElementsByTagName("v").item(0)?.textContent.orEmpty()
                    else -> cEl.getElementsByTagName("v").item(0)?.textContent.orEmpty()
                }
                cellMap[colIdx] = value.trim()
            }
            if (cellMap.isEmpty()) continue
            val maxCol = cellMap.lastKey()
            val rowList = List(maxCol + 1) { col -> cellMap[col].orEmpty() }
            if (rowList.any { it.isNotBlank() }) {
                result.add(rowList)
            }
        }
        return result
    }

    private fun parseCsvText(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length && rows.size < MAX_ROWS) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(field.toString().trim())
                    field.clear()
                }
                ch == '\r' || ch == '\n' -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(field.toString().trim())
                    field.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString().trim())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
        }
        return rows
    }

    private fun mapRowsToMembers(
        rawRows: List<List<String>>,
        existingPhones: Set<String>,
        customFields: List<GroupCustomField> = emptyList()
    ): GroupImportResult {
        if (rawRows.isEmpty()) {
            return GroupImportResult(
                validMembers = emptyList(),
                duplicateCount = 0,
                errors = listOf(GroupImportRowError(0, "File is empty."))
            )
        }

        val firstRowNorm = rawRows.first().map { normalizeHeader(it) }
        val nameColHeader = firstRowNorm.indexOfFirst { it in NAME_HEADERS }
        val phoneColHeader = firstRowNorm.indexOfFirst { it in PHONE_HEADERS }
        val amountColHeader = firstRowNorm.indexOfFirst { it in AMOUNT_HEADERS }
        val noteColHeader = firstRowNorm.indexOfFirst { it in NOTE_HEADERS }
        val hasHeader = nameColHeader >= 0 && phoneColHeader >= 0 && amountColHeader >= 0

        val nameIdx = if (hasHeader) nameColHeader else 0
        val phoneIdx = if (hasHeader) phoneColHeader else 1
        val amountIdx = if (hasHeader) amountColHeader else 2
        val dataStart = if (hasHeader) 1 else 0

        // Map each dynamic GroupCustomField to its column index (by normalized label or key, else positional).
        val customFieldColumns = mutableMapOf<String, Int>()
        if (customFields.isNotEmpty()) {
            customFields.forEachIndexed { idx, field ->
                val col = if (hasHeader) {
                    val normLabel = normalizeHeader(field.label)
                    val normKey = normalizeHeader(field.key)
                    firstRowNorm.indexOfFirst { it == normLabel || it == normKey }
                } else {
                    3 + idx
                }
                if (col >= 0) customFieldColumns[field.key] = col
            }
        }

        val usedCols = customFieldColumns.values.toSet()
        val noteIdx = if (hasHeader) {
            if (noteColHeader >= 0 && noteColHeader !in usedCols) noteColHeader else -1
        } else {
            3 + customFields.size
        }

        val seenPhones = existingPhones
            .map { FriendLoanSmsFormatter.normalizePhoneNumber(it) }
            .filter { it.isNotEmpty() }
            .toMutableSet()

        val valid = mutableListOf<ImportedGroupMember>()
        val errors = mutableListOf<GroupImportRowError>()
        var duplicates = 0

        for (r in dataStart until rawRows.size) {
            val row = rawRows[r]
            val excelRowNum = r + 1
            val rawName = row.getOrNull(nameIdx).orEmpty().trim()
            val rawPhone = normalizeExcelPhone(row.getOrNull(phoneIdx).orEmpty())
            val rawAmount = normalizeExcelAmount(row.getOrNull(amountIdx).orEmpty())
            val rawNote = if (noteIdx >= 0) row.getOrNull(noteIdx).orEmpty().trim().takeIf { it.isNotEmpty() } else null

            if (rawName.isEmpty() && rawPhone.isEmpty() && rawAmount.isEmpty()) continue

            if (rawName.isEmpty()) {
                errors.add(GroupImportRowError(excelRowNum, "Missing name."))
                continue
            }
            val normalizedPhone = FriendLoanSmsFormatter.normalizePhoneNumber(rawPhone)
            if (!FriendLoanSmsFormatter.isValidPhoneNumber(normalizedPhone)) {
                errors.add(GroupImportRowError(excelRowNum, "Invalid phone '$rawPhone' for $rawName."))
                continue
            }
            val amountMinor = MoneyFormatter.parseToMinorUnits(rawAmount)
            if (amountMinor == null || amountMinor <= 0L) {
                errors.add(GroupImportRowError(excelRowNum, "Invalid amount '$rawAmount' for $rawName."))
                continue
            }

            // Collect dynamic custom field values & enforce required fields.
            val fieldValues = linkedMapOf<String, String>()
            var missingRequiredLabel: String? = null
            for (field in customFields) {
                val colIdx = customFieldColumns[field.key]
                val value = if (colIdx != null) row.getOrNull(colIdx).orEmpty().trim() else ""
                if (field.required && value.isEmpty()) {
                    missingRequiredLabel = field.label
                    break
                }
                if (value.isNotEmpty()) {
                    fieldValues[field.key] = value
                }
            }
            if (missingRequiredLabel != null) {
                errors.add(GroupImportRowError(excelRowNum, "Missing required '$missingRequiredLabel' for $rawName."))
                continue
            }

            if (!seenPhones.add(normalizedPhone)) {
                duplicates++
                continue
            }

            valid.add(
                ImportedGroupMember(
                    rowNumber = excelRowNum,
                    name = rawName,
                    phoneNumber = normalizedPhone,
                    amountMinorUnits = amountMinor,
                    note = rawNote,
                    customFieldValues = fieldValues
                )
            )
        }

        return GroupImportResult(validMembers = valid, duplicateCount = duplicates, errors = errors)
    }

    private fun normalizeHeader(raw: String): String =
        raw.lowercase().filter { it.isLetterOrDigit() || it in '\u0980'..'\u09FF' || it in '\u0900'..'\u097F' }

    /**
     * Converts Excel numeric phone cells like "9.87654321E9" or "9876543210.0" back into plain digits.
     */
    internal fun normalizeExcelPhone(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val looksNumeric = trimmed.matches(Regex("^\\+?\\d+(\\.\\d+)?([eE][+-]?\\d+)?$"))
        return if (looksNumeric && (trimmed.contains('E', ignoreCase = true) || trimmed.endsWith(".0"))) {
            runCatching {
                val bd = BigDecimal(trimmed.removePrefix("+")).toBigInteger().toString()
                if (trimmed.startsWith("+")) "+$bd" else bd
            }.getOrDefault(trimmed)
        } else {
            trimmed
        }
    }

    private fun normalizeExcelAmount(raw: String): String {
        val cleaned = raw.trim()
            .replace("₹", "")
            .replace(",", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return ""
        return if (cleaned.contains('E', ignoreCase = true)) {
            runCatching { BigDecimal(cleaned).toPlainString() }.getOrDefault(cleaned)
        } else {
            cleaned
        }
    }

    private fun columnIndexToLetters(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun columnLettersToIndex(letters: String): Int {
        if (letters.isEmpty()) return -1
        var result = 0
        for (ch in letters.uppercase()) {
            result = result * 26 + (ch.code - 'A'.code + 1)
        }
        return result - 1
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun escapeCsv(s: String): String =
        if (s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r')) {
            "\"" + s.replace("\"", "\"\"") + "\""
        } else s
}
