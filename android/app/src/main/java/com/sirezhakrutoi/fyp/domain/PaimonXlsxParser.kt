package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.WishRecordEntity
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.roundToLong

/**
 * Dependency-free OOXML (.xlsx) reader tailored for Paimon.moe Wish History Excel exports.
 *
 * Supports all 5 Paimon.moe banner sheets:
 *  - Character Event (301 / 400 via "Wish 2" in Part column)
 *  - Weapon Event (302)
 *  - Standard (200)
 *  - Beginners' Wish / Beginners Wish (100)
 *  - Chronicled Wish (500)
 *
 * Handles shared strings (plain & rich text), inline strings, sparse column references (e.g. C12),
 * both string and numeric Excel serial dates (1900 & 1904 epochs), ascending or descending row order,
 * and deterministic zero-padded within-second IDs so 10-pull order and idempotent re-imports are exact.
 */
object PaimonXlsxParser {

    private const val MAX_UNCOMPRESSED_BYTES = 64L * 1024L * 1024L // 64 MB zip-bomb safety cap
    private val TIMESTAMP_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
    private val EXCEL_1900_EPOCH_SECONDS: Long = LocalDate.of(1899, 12, 30).atStartOfDay(ZoneOffset.UTC).toEpochSecond()
    private val EXCEL_1904_EPOCH_SECONDS: Long = LocalDate.of(1904, 1, 1).atStartOfDay(ZoneOffset.UTC).toEpochSecond()
    private val ISO_TIME_RE = Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})[T ](\d{1,2}):(\d{2})(?::(\d{2}))?""")
    private val NON_ALNUM_RE = Regex("[^a-z0-9]+")

    fun isZipBytes(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

    fun parse(xlsxBytes: ByteArray): List<WishRecordEntity> {
        require(isZipBytes(xlsxBytes)) { "Файл не является корректной таблицей Excel (.xlsx)" }

        val entries = readRelevantZipEntries(xlsxBytes)
        val workbookXml = entries["xl/workbook.xml"]
            ?: error("В файле .xlsx отсутствует xl/workbook.xml")
        val relsXml = entries["xl/_rels/workbook.xml.rels"]

        val relTargets = relsXml?.let { parseWorkbookRels(it) }.orEmpty()
        val (date1904, sheets) = parseWorkbookSheets(workbookXml, relTargets)
        val sharedStrings = entries["xl/sharedstrings.xml"]?.let { parseSharedStrings(it) }.orEmpty()

        val allRecords = mutableListOf<WishRecordEntity>()
        var matchedWishSheets = 0

        for ((sheetName, sheetPath) in sheets) {
            val bannerType = resolveBannerTypeFromSheetName(sheetName) ?: continue
            val sheetBytes = entries[sheetPath.lowercase(Locale.ROOT)] ?: continue
            matchedWishSheets++
            val parsedRows = parseWorksheetRows(sheetBytes, sharedStrings)
            if (parsedRows.size <= 1) continue

            val extracted = extractBannerRecords(
                bannerType = bannerType,
                rows = parsedRows,
                date1904 = date1904,
            )
            allRecords.addAll(extracted)
        }

        require(matchedWishSheets > 0) {
            "В .xlsx не найдены листы баннеров Paimon.moe (Character Event / Weapon Event / Standard / Chronicled Wish)"
        }
        require(allRecords.isNotEmpty()) {
            "Листы баннеров в .xlsx пусты — записи молитв не найдены"
        }
        return allRecords
    }

    internal fun resolveBannerTypeFromSheetName(sheetName: String): String? {
        val norm = sheetName.trim().lowercase(Locale.ROOT)
            .replace('’', '\'')
            .replace(Regex("\\s+"), " ")
        if (norm.isEmpty() || norm == "information" || norm == "banner list" || norm == "banners") return null
        return when {
            norm.contains("character") || norm.contains("события персонажа") || norm == "301" || norm == "400" ->
                CapturingRadianceEngine.BANNER_EVENT
            norm.contains("weapon") || norm.contains("события оружия") || norm == "302" ->
                CapturingRadianceEngine.BANNER_WEAPON
            norm.contains("chronicled") || norm.contains("chronicle") || norm.contains("хроник") || norm == "500" ->
                CapturingRadianceEngine.BANNER_CHRONICLED
            norm.contains("beginner") || norm.contains("novice") || norm.contains("новичка") || norm == "100" ->
                CapturingRadianceEngine.BANNER_NOVICE
            norm.contains("standard") || norm.contains("permanent") || norm.contains("wanderlust") || norm.contains("стандарт") || norm == "200" ->
                CapturingRadianceEngine.BANNER_STANDARD
            else -> null
        }
    }

    internal fun normalizeTimestamp(raw: String, date1904: Boolean = false): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        // 1. Standard string timestamps: "2024-09-12 15:30:00", "2024-09-12T15:30:00.000Z", "2024/9/2 5:04:01"
        val m = ISO_TIME_RE.find(trimmed)
        if (m != null) {
            val y = m.groupValues[1].toIntOrNull() ?: return trimmed
            val mo = m.groupValues[2].toIntOrNull() ?: return trimmed
            val d = m.groupValues[3].toIntOrNull() ?: return trimmed
            val h = m.groupValues[4].toIntOrNull() ?: 0
            val mi = m.groupValues[5].toIntOrNull() ?: 0
            val s = m.groupValues[6].toIntOrNull() ?: 0
            return runCatching {
                LocalDateTime.of(y, mo, d, h, mi, s).format(TIMESTAMP_FMT)
            }.getOrDefault(trimmed)
        }

        // 2. Numeric Excel serial date (days since 1899-12-30 or 1904-01-01)
        val serial = trimmed.toDoubleOrNull()
        if (serial != null && serial >= 30000.0 && serial <= 90000.0) {
            val epochBase = if (date1904) EXCEL_1904_EPOCH_SECONDS else EXCEL_1900_EPOCH_SECONDS
            val totalSeconds = epochBase + (serial * 86_400.0).roundToLong()
            return Instant.ofEpochSecond(totalSeconds).atOffset(ZoneOffset.UTC).format(TIMESTAMP_FMT)
        }

        return trimmed
    }

    internal fun columnIndexFromRef(cellRef: String): Int? {
        if (cellRef.isBlank()) return null
        var idx = 0
        var hasLetters = false
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
                hasLetters = true
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
                hasLetters = true
            } else {
                break
            }
        }
        return if (hasLetters) idx - 1 else null
    }

    private fun readRelevantZipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val result = HashMap<String, ByteArray>()
        var totalRead = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue
                val normName = entry.name.trimStart('/').replace('\\', '/').lowercase(Locale.ROOT)
                val needed = normName == "xl/workbook.xml" ||
                    normName == "xl/_rels/workbook.xml.rels" ||
                    normName == "xl/sharedstrings.xml" ||
                    (normName.startsWith("xl/worksheets/") && normName.endsWith(".xml"))
                if (needed) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = zis.read(buf)
                        if (n <= 0) break
                        totalRead += n
                        require(totalRead <= MAX_UNCOMPRESSED_BYTES) {
                            "Файл .xlsx слишком большой для обработки"
                        }
                        out.write(buf, 0, n)
                    }
                    result[normName] = out.toByteArray()
                }
                zis.closeEntry()
            }
        }
        return result
    }

    private fun newSafeDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }.newDocumentBuilder()

    private fun parseWorkbookRels(relsBytes: ByteArray): Map<String, String> {
        val doc = newSafeDocumentBuilder().parse(ByteArrayInputStream(relsBytes))
        val map = HashMap<String, String>()
        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            if (el.localName != "Relationship") continue
            val id = el.getAttribute("Id").trim()
            val target = el.getAttribute("Target").trim().replace('\\', '/')
            if (id.isNotEmpty() && target.isNotEmpty()) {
                val resolved = when {
                    target.startsWith("/") -> target.trimStart('/')
                    target.startsWith("xl/", ignoreCase = true) -> target
                    else -> "xl/${target.removePrefix("./")}"
                }
                map[id] = resolved
            }
        }
        return map
    }

    private fun parseWorkbookSheets(
        workbookBytes: ByteArray,
        relTargets: Map<String, String>,
    ): Pair<Boolean, List<Pair<String, String>>> {
        val doc = newSafeDocumentBuilder().parse(ByteArrayInputStream(workbookBytes))
        var date1904 = false
        val sheets = mutableListOf<Pair<String, String>>()
        val nodes = doc.getElementsByTagName("*")
        var sheetCounter = 0

        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            when (el.localName) {
                "workbookPr" -> {
                    val d = el.getAttribute("date1904").trim()
                    if (d == "1" || d.equals("true", ignoreCase = true)) date1904 = true
                }
                "sheet" -> {
                    sheetCounter++
                    val name = el.getAttribute("name").trim()
                    val rId = el.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
                        .ifBlank { el.getAttribute("r:id") }
                        .ifBlank { el.getAttribute("id") }
                        .trim()
                    val path = relTargets[rId] ?: "xl/worksheets/sheet$sheetCounter.xml"
                    if (name.isNotEmpty()) {
                        sheets.add(name to path)
                    }
                }
            }
        }
        return date1904 to sheets
    }

    private fun parseSharedStrings(ssBytes: ByteArray): List<String> {
        val doc = newSafeDocumentBuilder().parse(ByteArrayInputStream(ssBytes))
        val strings = ArrayList<String>()
        val root = doc.documentElement ?: return strings
        val children = root.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            if (el.localName != "si") continue
            val sb = StringBuilder()
            collectTextTagContent(el, sb)
            strings.add(sb.toString())
        }
        return strings
    }

    private fun collectTextTagContent(node: Node, out: StringBuilder) {
        val children = node.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE) {
                val el = child as Element
                if (el.localName == "t") {
                    out.append(el.textContent.orEmpty())
                } else if (el.localName != "rPh" && el.localName != "phoneticPr") {
                    collectTextTagContent(el, out)
                }
            }
        }
    }

    private fun parseWorksheetRows(
        sheetBytes: ByteArray,
        sharedStrings: List<String>,
    ): List<Map<Int, String>> {
        val doc = newSafeDocumentBuilder().parse(ByteArrayInputStream(sheetBytes))
        val rows = ArrayList<Map<Int, String>>()
        val allNodes = doc.getElementsByTagName("*")

        for (i in 0 until allNodes.length) {
            val el = allNodes.item(i) as? Element ?: continue
            if (el.localName != "row") continue
            val rowMap = HashMap<Int, String>()
            var seqCol = 0
            val cellNodes = el.childNodes
            for (j in 0 until cellNodes.length) {
                val cNode = cellNodes.item(j)
                if (cNode.nodeType != Node.ELEMENT_NODE) continue
                val cellEl = cNode as Element
                if (cellEl.localName != "c") continue
                val colIdx = columnIndexFromRef(cellEl.getAttribute("r")) ?: seqCol
                seqCol = colIdx + 1

                val value = decodeCellValue(cellEl, sharedStrings).trim()
                if (value.isNotEmpty()) {
                    rowMap[colIdx] = value
                }
            }
            if (rowMap.isNotEmpty()) {
                rows.add(rowMap)
            }
        }
        return rows
    }

    private fun decodeCellValue(cellEl: Element, sharedStrings: List<String>): String {
        val type = cellEl.getAttribute("t").trim()
        if (type == "inlineStr") {
            val sb = StringBuilder()
            collectTextTagContent(cellEl, sb)
            return sb.toString()
        }
        var rawV = ""
        val children = cellEl.childNodes
        for (i in 0 until children.length) {
            val ch = children.item(i)
            if (ch.nodeType == Node.ELEMENT_NODE && (ch as Element).localName == "v") {
                rawV = ch.textContent.orEmpty()
                break
            }
        }
        return when (type) {
            "s" -> rawV.trim().toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
            "b" -> if (rawV.trim() == "1") "true" else "false"
            else -> rawV
        }
    }

    private data class RawWishRow(
        val itemType: String,
        val itemName: String,
        val time: String,
        val rarity: Int,
        val gachaType: String,
    )

    private fun extractBannerRecords(
        bannerType: String,
        rows: List<Map<Int, String>>,
        date1904: Boolean,
    ): List<WishRecordEntity> {
        val header = rows.first()
        var typeCol = 0
        var nameCol = 1
        var timeCol = 2
        var rarityCol = 3
        var partCol = 8
        var headerMatched = false

        for ((col, rawTitle) in header) {
            val h = rawTitle.trim().lowercase(Locale.ROOT)
            when {
                h == "type" || h == "тип" || h == "item type" -> { typeCol = col; headerMatched = true }
                h == "name" || h == "название" || h == "имя" || h == "item" -> { nameCol = col; headerMatched = true }
                h == "time" || h == "date" || h == "время" || h == "дата" -> { timeCol = col; headerMatched = true }
                h.contains("⭐") || h.contains("★") || h.contains("rarity") || h.contains("star") || h.contains("редк") -> {
                    rarityCol = col; headerMatched = true
                }
                h == "part" || h == "часть" -> { partCol = col; headerMatched = true }
            }
        }

        val dataRows = if (headerMatched) rows.drop(1) else rows
        val parsed = ArrayList<RawWishRow>(dataRows.size)

        for (r in dataRows) {
            val rawName = r[nameCol]?.trim().orEmpty()
            if (rawName.isEmpty()) continue
            val rawType = r[typeCol]?.trim().orEmpty()
            // Skip repeated header rows if a merged sheet has them
            if (rawName.equals("Name", true) && rawType.equals("Type", true)) continue

            val rawTime = r[timeCol]?.trim().orEmpty()
            val normTime = normalizeTimestamp(rawTime, date1904)
            if (normTime.isEmpty()) continue

            val rarityRaw = r[rarityCol]?.trim().orEmpty()
            val rarityParsed = rarityRaw
                .replace("★", "")
                .replace("⭐", "")
                .trim()
                .toDoubleOrNull()
                ?.toInt()
                ?.coerceIn(3, 5)
                ?: 3

            val normItemType = when {
                rawType.contains("weapon", true) || rawType.contains("оруж", true) -> "Weapon"
                rawType.contains("char", true) || rawType.contains("перс", true) -> "Character"
                else -> "Character"
            }

            val partVal = r[partCol]?.trim().orEmpty()
            val gachaType = if (
                bannerType == CapturingRadianceEngine.BANNER_EVENT &&
                (partVal.contains("2") || partVal == "400")
            ) {
                "400"
            } else {
                bannerType
            }

            parsed.add(
                RawWishRow(
                    itemType = normItemType,
                    itemName = rawName,
                    time = normTime,
                    rarity = rarityParsed,
                    gachaType = gachaType,
                ),
            )
        }

        if (parsed.isEmpty()) return emptyList()

        // Ensure chronological order (oldest first) so within-second 10-pull ordering is preserved
        val chronological = if (parsed.size >= 2 && parsed.first().time > parsed.last().time) {
            parsed.asReversed()
        } else {
            parsed
        }

        val seqByTime = HashMap<String, Int>()
        return chronological.map { row ->
            val withinIdx = seqByTime.getOrDefault(row.time, 0)
            seqByTime[row.time] = withinIdx + 1
            val slug = row.itemName.lowercase(Locale.ROOT).replace(NON_ALNUM_RE, "_").trim('_').ifBlank { "item" }
            val safeTime = row.time.replace(' ', '_')
            val deterministicId = "pmx_${bannerType}_${safeTime}_${"%03d".format(Locale.ROOT, withinIdx)}_$slug"
            WishRecordEntity(
                id = deterministicId,
                bannerType = bannerType,
                gachaType = row.gachaType,
                itemName = row.itemName,
                itemType = row.itemType,
                rarity = row.rarity,
                time = row.time,
                manual = false,
            )
        }
    }
}
