package com.sirezhakrutoi.fyp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PaimonXlsxParserTest {

    private fun buildZip(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((path, content) in entries) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun buildPaimonWorkbook(
        sheets: List<Triple<String, String, String>>, // (sheetName, relTarget, sheetXml)
        sharedStringsXml: String? = null,
        date1904: Boolean = false,
    ): ByteArray {
        val workbookPr = if (date1904) """<workbookPr date1904="1"/>""" else """<workbookPr/>"""
        val sheetTags = sheets.mapIndexed { idx, (name, _, _) ->
            val safeName = name.replace("&", "&amp;").replace("'", "&apos;").replace("\"", "&quot;")
            """<sheet name="$safeName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("")
        val workbookXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                      xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              $workbookPr
              <sheets>$sheetTags</sheets>
            </workbook>
        """.trimIndent()

        val relTags = sheets.mapIndexed { idx, (_, target, _) ->
            """<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="$target"/>"""
        }.joinToString("")
        val relsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              $relTags
            </Relationships>
        """.trimIndent()

        val zipMap = linkedMapOf(
            "xl/workbook.xml" to workbookXml,
            "xl/_rels/workbook.xml.rels" to relsXml,
        )
        if (sharedStringsXml != null) {
            zipMap["xl/sharedStrings.xml"] = sharedStringsXml
        }
        for ((_, target, xml) in sheets) {
            val zipPath = if (target.startsWith("/")) target.trimStart('/') else if (target.startsWith("xl/")) target else "xl/$target"
            zipMap[zipPath] = xml
        }
        return buildZip(zipMap)
    }

    private fun worksheetXml(rowsXml: String): String =
        """<?xml version="1.0" encoding="UTF-8"?>""" +
            """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$rowsXml</sheetData></worksheet>"""

    @Test
    fun `parses all 5 Paimon moe banner sheets, ignores metadata tabs, handles Wish 2 and rich shared strings`() {
        // Shared strings table mixing plain <t> and rich text <r><t>
        val ssXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="15" uniqueCount="15">
              <si><t>Type</t></si>
              <si><t>Name</t></si>
              <si><t>Time</t></si>
              <si><t>⭐</t></si>
              <si><t>Pity</t></si>
              <si><t>#Roll</t></si>
              <si><t>Group</t></si>
              <si><t>Banner</t></si>
              <si><t>Part</t></si>
              <si><t>Character</t></si>
              <si><t>Weapon</t></si>
              <si><r><t>Fur</t></r><r><t>ina</t></r></si>
              <si><t>Wish 2</t></si>
              <si><t>Diluc</t></si>
              <si><t>Noelle</t></si>
            </sst>
        """.trimIndent()

        val headerRow = """
            <row r="1">
              <c r="A1" t="s"><v>0</v></c>
              <c r="B1" t="s"><v>1</v></c>
              <c r="C1" t="s"><v>2</v></c>
              <c r="D1" t="s"><v>3</v></c>
              <c r="E1" t="s"><v>4</v></c>
              <c r="F1" t="s"><v>5</v></c>
              <c r="G1" t="s"><v>6</v></c>
              <c r="H1" t="s"><v>7</v></c>
              <c r="I1" t="s"><v>8</v></c>
            </row>
        """.trimIndent()

        // Character Event: 10-pull loss (Diluc, 5★) + guaranteed Furina on Wish 2 (gachaType 400) + sparse I3 cell
        val charSheet = worksheetXml(
            headerRow + """
            <row r="2">
              <c r="A2" t="s"><v>9</v></c>
              <c r="B2" t="s"><v>13</v></c>
              <c r="C2" t="inlineStr"><is><t>2024-09-10 12:00:00</t></is></c>
              <c r="D2"><v>5</v></c>
            </row>
            <row r="3">
              <c r="A3" t="s"><v>9</v></c>
              <c r="B3" t="s"><v>11</v></c>
              <c r="C3" t="inlineStr"><is><t>2024-09-12 15:30:00</t></is></c>
              <c r="D3"><v>5</v></c>
              <c r="I3" t="s"><v>12</v></c>
            </row>
            """.trimIndent(),
        )

        val weaponSheet = worksheetXml(
            headerRow + """
            <row r="2">
              <c r="A2" t="s"><v>10</v></c>
              <c r="B2" t="inlineStr"><is><t>Mistsplitter Reforged</t></is></c>
              <c r="C2" t="inlineStr"><is><t>2024-09-15 10:00:00</t></is></c>
              <c r="D2"><v>5</v></c>
            </row>
            """.trimIndent(),
        )

        val standardSheet = worksheetXml(
            headerRow + """
            <row r="2">
              <c r="A2" t="s"><v>10</v></c>
              <c r="B2" t="inlineStr"><is><t>Debate Club</t></is></c>
              <c r="C2" t="inlineStr"><is><t>2024-09-16 11:00:00</t></is></c>
              <c r="D2"><v>3</v></c>
            </row>
            """.trimIndent(),
        )

        val beginnersSheet = worksheetXml(
            headerRow + """
            <row r="2">
              <c r="A2" t="s"><v>9</v></c>
              <c r="B2" t="s"><v>14</v></c>
              <c r="C2" t="inlineStr"><is><t>2024-08-01 09:00:00</t></is></c>
              <c r="D2"><v>4</v></c>
            </row>
            """.trimIndent(),
        )

        val chronicledSheet = worksheetXml(
            headerRow + """
            <row r="2">
              <c r="A2" t="s"><v>9</v></c>
              <c r="B2" t="inlineStr"><is><t>Eula</t></is></c>
              <c r="C2" t="inlineStr"><is><t>2024-09-20 18:45:00</t></is></c>
              <c r="D2"><v>5</v></c>
            </row>
            """.trimIndent(),
        )

        val infoSheet = worksheetXml(
            """
            <row r="1"><c r="A1" t="inlineStr"><is><t>Paimon.moe Wish History Export</t></is></c></row>
            <row r="2"><c r="A2" t="inlineStr"><is><t>Version 3</t></is></c></row>
            """.trimIndent(),
        )

        val xlsx = buildPaimonWorkbook(
            sheets = listOf(
                Triple("Character Event", "worksheets/sheet1.xml", charSheet),
                Triple("Weapon Event", "worksheets/sheet2.xml", weaponSheet),
                Triple("Standard", "worksheets/sheet3.xml", standardSheet),
                Triple("Beginners' Wish", "worksheets/sheet4.xml", beginnersSheet),
                Triple("Chronicled Wish", "/xl/worksheets/sheet5.xml", chronicledSheet),
                Triple("Banner List", "worksheets/sheet6.xml", infoSheet),
                Triple("Information", "worksheets/sheet7.xml", infoSheet),
            ),
            sharedStringsXml = ssXml,
        )

        assertTrue(PaimonXlsxParser.isZipBytes(xlsx))
        val records = PaimonXlsxParser.parse(xlsx)
        assertEquals(6, records.size)

        val charRecords = records.filter { it.bannerType == CapturingRadianceEngine.BANNER_EVENT }
        assertEquals(2, charRecords.size)
        assertEquals("Diluc", charRecords[0].itemName)
        assertEquals("301", charRecords[0].gachaType)
        assertEquals("Furina", charRecords[1].itemName)
        assertEquals("400", charRecords[1].gachaType) // Wish 2 mapped to 400

        assertEquals(1, records.count { it.bannerType == CapturingRadianceEngine.BANNER_WEAPON && it.itemName == "Mistsplitter Reforged" })
        assertEquals(1, records.count { it.bannerType == CapturingRadianceEngine.BANNER_STANDARD && it.rarity == 3 })
        assertEquals(1, records.count { it.bannerType == CapturingRadianceEngine.BANNER_NOVICE && it.itemName == "Noelle" })
        assertEquals(1, records.count { it.bannerType == CapturingRadianceEngine.BANNER_CHRONICLED && it.itemName == "Eula" })
    }

    @Test
    fun `recalculates pity, Capturing Radiance, 10-pull ordering, and idempotent re-import via WishImportEngine`() {
        // Reverse-ordered Character Event sheet (newest first) to verify automatic chronological flip + 10-pull order!
        // Chronological sequence (post-5.0, base radiance = 1):
        //  1) 2024-09-01 10:00:00 — 3★ Cool Steel
        //  2) 2024-09-01 10:00:00 — 5★ Qiqi (50/50 loss -> radiance 1 -> 2, guaranteed = true)
        //  3) 2024-09-01 10:00:00 — 5★ Kinich (100% guaranteed win -> radiance stays 2, guaranteed = false)
        //  4) 2024-09-05 14:00:00 — 5★ Mona (50/50 loss -> radiance 2 -> 3, guaranteed = true)
        //  5) 2024-09-06 14:00:00 — 4★ Bennett (pity5 = 1, pity4 = 0)
        //  6) 2024-09-06 14:00:00 — 3★ Slingshot (pity5 = 2, pity4 = 1)
        val charSheetReversed = worksheetXml(
            """
            <row r="1">
              <c r="A1" t="inlineStr"><is><t>Type</t></is></c>
              <c r="B1" t="inlineStr"><is><t>Name</t></is></c>
              <c r="C1" t="inlineStr"><is><t>Time</t></is></c>
              <c r="D1" t="inlineStr"><is><t>⭐</t></is></c>
            </row>
            <row r="2"><c r="A2" t="inlineStr"><is><t>Weapon</t></is></c><c r="B2" t="inlineStr"><is><t>Slingshot</t></is></c><c r="C2" t="inlineStr"><is><t>2024-09-06 14:00:00</t></is></c><c r="D2"><v>3</v></c></row>
            <row r="3"><c r="A3" t="inlineStr"><is><t>Character</t></is></c><c r="B3" t="inlineStr"><is><t>Bennett</t></is></c><c r="C3" t="inlineStr"><is><t>2024-09-06 14:00:00</t></is></c><c r="D3"><v>4</v></c></row>
            <row r="4"><c r="A4" t="inlineStr"><is><t>Character</t></is></c><c r="B4" t="inlineStr"><is><t>Mona</t></is></c><c r="C4" t="inlineStr"><is><t>2024-09-05 14:00:00</t></is></c><c r="D4"><v>5</v></c></row>
            <row r="5"><c r="A5" t="inlineStr"><is><t>Character</t></is></c><c r="B5" t="inlineStr"><is><t>Kinich</t></is></c><c r="C5" t="inlineStr"><is><t>2024-09-01 10:00:00</t></is></c><c r="D5"><v>5</v></c></row>
            <row r="6"><c r="A6" t="inlineStr"><is><t>Character</t></is></c><c r="B6" t="inlineStr"><is><t>Qiqi</t></is></c><c r="C6" t="inlineStr"><is><t>2024-09-01 10:00:00</t></is></c><c r="D6"><v>5</v></c></row>
            <row r="7"><c r="A7" t="inlineStr"><is><t>Weapon</t></is></c><c r="B7" t="inlineStr"><is><t>Cool Steel</t></is></c><c r="C7" t="inlineStr"><is><t>2024-09-01 10:00:00</t></is></c><c r="D7"><v>3</v></c></row>
            """.trimIndent(),
        )

        val xlsx = buildPaimonWorkbook(
            sheets = listOf(Triple("Character Event", "worksheets/sheet1.xml", charSheetReversed)),
        )
        val standards = setOf("qiqi", "mona", "diluc", "jean", "keqing", "tighnari", "dehya", "mizuki")

        val firstImport = WishImportEngine.importFromXlsx(xlsx, emptyList(), standards).getOrThrow()
        assertEquals(6, firstImport.newAddedCount)
        assertEquals("Paimon.moe Excel (.xlsx)", firstImport.sourceLabel)

        val eventState = firstImport.updatedStates.first { it.bannerType == CapturingRadianceEngine.BANNER_EVENT }
        assertEquals(6, eventState.totalPulls)
        assertEquals(2, eventState.pity5)
        assertEquals(1, eventState.pity4)
        assertTrue("Loss on Mona must leave guaranteed = true", eventState.guaranteed)
        assertEquals("1 -> 2 (Qiqi) -> stays 2 (guaranteed Kinich) -> 3 (Mona)", 3, eventState.radianceCounter)

        // Idempotent re-import of the exact same .xlsx adds 0 duplicates and keeps identical state!
        val secondImport = WishImportEngine.importFromXlsx(xlsx, firstImport.mergedRecords, standards).getOrThrow()
        assertEquals(0, secondImport.newAddedCount)
        assertEquals(6, secondImport.mergedRecords.size)
        val eventState2 = secondImport.updatedStates.first { it.bannerType == CapturingRadianceEngine.BANNER_EVENT }
        assertEquals(3, eventState2.radianceCounter)
        assertEquals(2, eventState2.pity5)
    }

    @Test
    fun `handles Excel serial numeric dates for both 1900 and 1904 epochs and rejects invalid non-xlsx bytes`() {
        // 45547.5 in 1900 Excel epoch (days since 1899-12-30) == 2024-09-12 12:00:00
        assertEquals("2024-09-12 12:00:00", PaimonXlsxParser.normalizeTimestamp("45547.5", date1904 = false))
        // 44085.5 in 1904 Excel epoch (days since 1904-01-01) == 2024-09-12 12:00:00
        assertEquals("2024-09-12 12:00:00", PaimonXlsxParser.normalizeTimestamp("44085.5", date1904 = true))
        // ISO timestamp with T and single-digit month/day
        assertEquals("2024-09-02 05:04:01", PaimonXlsxParser.normalizeTimestamp("2024/9/2 5:04:01"))

        assertEquals(0, PaimonXlsxParser.columnIndexFromRef("A1"))
        assertEquals(8, PaimonXlsxParser.columnIndexFromRef("I42"))
        assertEquals(26, PaimonXlsxParser.columnIndexFromRef("AA5"))

        val badJson = """{"info":{"uid":"123"}}""".toByteArray(StandardCharsets.UTF_8)
        assertFalse(WishImportEngine.isZipOrXlsxBytes(badJson))
        assertTrue(WishImportEngine.importFromXlsx(badJson, emptyList(), emptySet()).isFailure)
    }
}
