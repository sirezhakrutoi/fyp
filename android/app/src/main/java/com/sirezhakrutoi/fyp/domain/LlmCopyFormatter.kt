package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.ConstellationEntry
import com.sirezhakrutoi.fyp.data.model.DictionaryTerm
import com.sirezhakrutoi.fyp.data.model.TalentEntry
import com.sirezhakrutoi.fyp.data.model.WeaponRecord

enum class CharacterCopyRule {
    SINGLE_FULL_C6,        // 4★ & Standard 5★: 1 button — full kit + C1-C6, Lv.13 for +3 talents
    TEMPER_THYSELF_SPLIT,  // 5★ in "Долгий путь совершенства": Btn 1 = kit (Lv.10) + C1; Btn 2 = C2-C6 (Lv.13 inside C3/C5)
    LIMITED_5_SPLIT,       // Other limited 5★: Btn 1 = kit C0 (Lv.10); Btn 2 = C1-C6 (Lv.13 inside C3/C5)
}

enum class WeaponCopyMode {
    R5_ONLY,       // 3★ weapons
    R1_R5_SLASH,   // 4★ weapons (MUST be R1/R5 slash) & Standard 5★ weapons
    R1_ONLY,       // Limited 5★ default button
}

data class CopyActionButton(
    val id: String,
    val labelRu: String,
    val labelEn: String,
    val content: String,
) {
    fun label(lang: String): String = if (lang == "ru") labelRu else labelEn
}

/**
 * Produces strictly VERBATIM official game text formatted as clean PLAIN TEXT WITHOUT MARKDOWN
 * (no #, **, *, _, ``` or bullet markdown prefixes), including Yatta `dictionary` in-game tooltips
 * and exact Lv.10 / Lv.13 talent scalings.
 */
object LlmCopyFormatter {

    fun ruleFor(character: CharacterRecord): CharacterCopyRule = when {
        character.rarity <= 4 -> CharacterCopyRule.SINGLE_FULL_C6
        character.isStandard -> CharacterCopyRule.SINGLE_FULL_C6
        character.isTemperThyself -> CharacterCopyRule.TEMPER_THYSELF_SPLIT
        else -> CharacterCopyRule.LIMITED_5_SPLIT
    }

    fun characterButtons(
        character: CharacterRecord,
        lang: String,
        displayNameOverride: String? = null,
    ): List<CopyActionButton> {
        val c = if (!displayNameOverride.isNullOrBlank()) character.copy(name = displayNameOverride) else character
        return when (ruleFor(c)) {
            CharacterCopyRule.SINGLE_FULL_C6 -> listOf(
                CopyActionButton(
                    id = "full_c6",
                    labelRu = "Скопировать весь кит (C6, 13 ур.)",
                    labelEn = "Copy Full Kit (C6, Lv.13)",
                    content = formatCharacterSingleFullC6(c, lang),
                ),
            )
            CharacterCopyRule.TEMPER_THYSELF_SPLIT -> listOf(
                CopyActionButton(
                    id = "kit_c1",
                    labelRu = "Базовый кит + C1 (10 ур.)",
                    labelEn = "Base Kit + C1 (Lv.10)",
                    content = formatCharacterBaseKit(c, lang, includeC1 = true),
                ),
                CopyActionButton(
                    id = "c2_c6",
                    labelRu = "Созвездия C2–C6 (13 ур.)",
                    labelEn = "Constellations C2–C6 (Lv.13)",
                    content = formatCharacterConstellationsOnly(c, lang, startIndex = 2),
                ),
            )
            CharacterCopyRule.LIMITED_5_SPLIT -> listOf(
                CopyActionButton(
                    id = "kit_c0",
                    labelRu = "Базовый кит C0 (10 ур.)",
                    labelEn = "Base Kit C0 (Lv.10)",
                    content = formatCharacterBaseKit(c, lang, includeC1 = false),
                ),
                CopyActionButton(
                    id = "c1_c6",
                    labelRu = "Созвездия C1–C6 (13 ур.)",
                    labelEn = "Constellations C1–C6 (Lv.13)",
                    content = formatCharacterConstellationsOnly(c, lang, startIndex = 1),
                ),
            )
        }
    }

    fun weaponButtons(weapon: WeaponRecord, lang: String): List<CopyActionButton> = when {
        weapon.rarity <= 3 -> listOf(
            CopyActionButton(
                id = "r5",
                labelRu = "Скопировать оружие (R5)",
                labelEn = "Copy Weapon (R5)",
                content = formatWeapon(weapon, lang, WeaponCopyMode.R5_ONLY),
            ),
        )
        weapon.rarity == 4 || weapon.isStandard -> listOf(
            CopyActionButton(
                id = "r1_r5",
                labelRu = "Скопировать оружие (R1/R5)",
                labelEn = "Copy Weapon (R1/R5)",
                content = formatWeapon(weapon, lang, WeaponCopyMode.R1_R5_SLASH),
            ),
        )
        else -> listOf(
            CopyActionButton(
                id = "r1",
                labelRu = "Скопировать (R1)",
                labelEn = "Copy (R1)",
                content = formatWeapon(weapon, lang, WeaponCopyMode.R1_ONLY),
            ),
            CopyActionButton(
                id = "r1_r5",
                labelRu = "Скопировать (R1/R5)",
                labelEn = "Copy (R1/R5)",
                content = formatWeapon(weapon, lang, WeaponCopyMode.R1_R5_SLASH),
            ),
        )
    }

    /** 4★ and Standard 5★: full kit + C1–C6 with Lv.13 scalings for talents boosted +3 by C3/C5 and Lv.10 for remaining talent. */
    fun formatCharacterSingleFullC6(c: CharacterRecord, lang: String): String {
        val ru = lang == "ru"
        val boostedTalentIndices = c.constellations.mapNotNull { it.extraTalentIndex }.toSet()
        val sb = StringBuilder()
        appendCharacterHeader(sb, c, ru, suffix = if (ru) "Полный кит + C1–C6" else "Full Kit + C1–C6")

        sb.append("\n").append(if (ru) "ТАЛАНТЫ" else "TALENTS").append("\n")
        for (t in c.talents) {
            val use13 = t.talentIndex != 0 && t.talentIndex in boostedTalentIndices
            appendTalent(sb, t, ru, scalingLevel = if (use13) 13 else 10)
        }

        appendDictionaryBlock(sb, c.dictionary, ru, scopes = setOf("talent", "constellation", "both"))

        if (c.constellations.isNotEmpty()) {
            sb.append("\n").append(if (ru) "СОЗВЕЗДИЯ (C1–C6)" else "CONSTELLATIONS (C1–C6)").append("\n")
            for (con in c.constellations.sortedBy { it.index }) {
                sb.append("C${con.index} — ${con.name}\n")
                sb.append(con.description.trim()).append("\n\n")
            }
        }
        return normalizePlainText(sb.toString())
    }

    /** Limited 5★ (C0) or To Temper Thyself 5★ (C0 + C1) base kit strictly at Lv.10 scalings. */
    fun formatCharacterBaseKit(c: CharacterRecord, lang: String, includeC1: Boolean): String {
        val ru = lang == "ru"
        val sb = StringBuilder()
        val suffix = when {
            includeC1 && ru -> "Базовый кит + C1 (10 ур.)"
            includeC1 && !ru -> "Base Kit + C1 (Lv.10)"
            ru -> "Базовый кит C0 (10 ур.)"
            else -> "Base Kit C0 (Lv.10)"
        }
        appendCharacterHeader(sb, c, ru, suffix = suffix)

        sb.append("\n").append(if (ru) "ТАЛАНТЫ (10 ур.)" else "TALENTS (Lv.10)").append("\n")
        for (t in c.talents) {
            appendTalent(sb, t, ru, scalingLevel = 10)
        }

        if (includeC1) {
            val c1 = c.constellations.firstOrNull { it.index == 1 }
            if (c1 != null) {
                sb.append("\n").append(if (ru) "СОЗВЕЗДИЕ C1 (ДОЛГИЙ ПУТЬ СОВЕРШЕНСТВА)" else "CONSTELLATION C1 (TO TEMPER THYSELF)").append("\n")
                sb.append("C1 — ${c1.name}\n")
                sb.append(c1.description.trim()).append("\n\n")
            }
        }

        val scopes = if (includeC1) setOf("talent", "both", "constellation") else setOf("talent", "both")
        appendDictionaryBlock(sb, c.dictionary, ru, scopes = scopes)

        return normalizePlainText(sb.toString())
    }

    /**
     * Separate Constellations block:
     *   - startIndex = 1 (Limited 5★: C1–C6)
     *   - startIndex = 2 (To Temper Thyself 5★: C2–C6)
     * Embeds exact Lv.13 scalings of the boosted talent directly inside C3 and C5!
     */
    fun formatCharacterConstellationsOnly(c: CharacterRecord, lang: String, startIndex: Int): String {
        val ru = lang == "ru"
        val sb = StringBuilder()
        sb.append(c.name)
        sb.append(if (ru) " — Созвездия C$startIndex–C6 (со скейлами 13 ур.)\n" else " — Constellations C$startIndex–C6 (with Lv.13 scalings)\n")

        val talentsByIdx = c.talents.filter { it.talentIndex != 0 }.associateBy { it.talentIndex }
        val filtered = c.constellations.filter { it.index >= startIndex }.sortedBy { it.index }

        for (con in filtered) {
            sb.append("\nC${con.index} — ${con.name}\n")
            sb.append(con.description.trim()).append("\n")
            val boostedIdx = con.extraTalentIndex
            if (boostedIdx != null) {
                val boostedTalent = talentsByIdx[boostedIdx]
                if (boostedTalent != null && boostedTalent.scalings13.isNotEmpty()) {
                    sb.append(
                        if (ru) "Скейлы 13 ур. (${boostedTalent.name}):\n"
                        else "Lv.13 Scalings (${boostedTalent.name}):\n",
                    )
                    for (row in boostedTalent.scalings13) {
                        sb.append("  ${row.label}: ${row.value}\n")
                    }
                }
            }
        }

        appendDictionaryBlock(sb, c.dictionary, ru, scopes = setOf("constellation", "both"))
        return normalizePlainText(sb.toString())
    }

    fun formatWeapon(w: WeaponRecord, lang: String, mode: WeaponCopyMode): String {
        val ru = lang == "ru"
        val modeTag = when (mode) {
            WeaponCopyMode.R5_ONLY -> "R5"
            WeaponCopyMode.R1_R5_SLASH -> "R1/R5"
            WeaponCopyMode.R1_ONLY -> "R1"
        }
        val sb = StringBuilder()
        sb.append("${w.name} (${w.rarity}★, ${localizeWeaponType(w.weaponType, ru)}, $modeTag)\n")
        val subPart = if (w.subStatName.isNotBlank() && w.subStatValue90.isNotBlank()) {
            " | ${w.subStatName}: ${w.subStatValue90}"
        } else {
            ""
        }
        sb.append(if (ru) "90 ур.: Баз. АТК ${w.baseAtk90}$subPart\n" else "Lv.90: Base ATK ${w.baseAtk90}$subPart\n")

        val passiveBody = when (mode) {
            WeaponCopyMode.R5_ONLY -> w.passiveR5.ifBlank { w.passiveR1 }
            WeaponCopyMode.R1_R5_SLASH -> w.passiveR1R5.ifBlank { w.passiveR1 }
            WeaponCopyMode.R1_ONLY -> w.passiveR1
        }
        if (w.passiveName.isNotBlank() || passiveBody.isNotBlank()) {
            sb.append("\n")
            if (w.passiveName.isNotBlank()) {
                sb.append(if (ru) "Пассивный эффект — ${w.passiveName} ($modeTag):\n" else "Passive — ${w.passiveName} ($modeTag):\n")
            }
            sb.append(passiveBody.trim()).append("\n")
        }
        return normalizePlainText(sb.toString())
    }

    private fun appendCharacterHeader(sb: StringBuilder, c: CharacterRecord, ru: Boolean, suffix: String) {
        sb.append("${c.name} (${c.rarity}★, ${localizeElement(c.element, ru)}, ${localizeWeaponType(c.weaponType, ru)}) — $suffix\n")
        val st = c.stats90
        val ascPart = if (st.ascensionStatName.isNotBlank() && st.ascensionStatValue.isNotBlank()) {
            " | ${st.ascensionStatName} +${st.ascensionStatValue}"
        } else {
            ""
        }
        sb.append(
            if (ru) "Статы 90 ур.: HP ${st.hp.toInt()} | АТК ${st.atk.toInt()} | Защита ${st.def.toInt()}$ascPart\n"
            else "Lv.90 Stats: HP ${st.hp.toInt()} | ATK ${st.atk.toInt()} | DEF ${st.def.toInt()}$ascPart\n",
        )
    }

    private fun appendTalent(sb: StringBuilder, t: TalentEntry, ru: Boolean, scalingLevel: Int) {
        val slotLabel = when (t.slot) {
            "normal" -> if (ru) "Обычная атака" else "Normal Attack"
            "skill" -> if (ru) "Элементальный навык" else "Elemental Skill"
            "burst" -> if (ru) "Взрыв стихии" else "Elemental Burst"
            "sprint" -> if (ru) "Альтернативный спринт" else "Alternate Sprint"
            else -> if (ru) "Пассивный талант" else "Passive Talent"
        }
        sb.append("\n[$slotLabel] ${t.name}\n")
        if (t.description.isNotBlank()) {
            sb.append(t.description.trim()).append("\n")
        }
        val rows = if (scalingLevel == 13 && t.scalings13.isNotEmpty()) t.scalings13 else t.scalings10
        if (rows.isNotEmpty()) {
            val actualLvl = if (scalingLevel == 13 && t.scalings13.isNotEmpty()) 13 else 10
            sb.append(if (ru) "Скейлы ($actualLvl ур.):\n" else "Scalings (Lv.$actualLvl):\n")
            for (r in rows) {
                sb.append("  ${r.label}: ${r.value}\n")
            }
        }
    }

    private fun appendDictionaryBlock(
        sb: StringBuilder,
        terms: List<DictionaryTerm>,
        ru: Boolean,
        scopes: Set<String>,
    ) {
        val relevant = terms.filter { it.scope in scopes }
        if (relevant.isEmpty()) return
        sb.append("\n").append(if (ru) "ПОДСКАЗКИ ТЕРМИНОВ" else "IN-GAME TERM TOOLTIPS").append("\n")
        for (term in relevant) {
            sb.append("${term.name}: ${term.description.trim()}\n\n")
        }
    }

    private fun normalizePlainText(raw: String): String {
        // Strictly ensure no Markdown formatting remnants (`**`, `##`, ```) leak into copied text
        return raw
            .replace("```", "")
            .replace("**", "")
            .replace(Regex("(?m)^#{1,6}\\s+"), "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun localizeElement(el: String, ru: Boolean): String = if (!ru) el else when (el.lowercase()) {
        "pyro" -> "Пиро"
        "hydro" -> "Гидро"
        "anemo" -> "Анемо"
        "electro" -> "Электро"
        "dendro" -> "Дендро"
        "cryo" -> "Крио"
        "geo" -> "Гео"
        else -> "Без стихии"
    }

    fun localizeWeaponType(wt: String, ru: Boolean): String = if (!ru) wt else when (wt.lowercase()) {
        "sword" -> "Одноручный меч"
        "claymore" -> "Двуручный меч"
        "polearm" -> "Древковое"
        "catalyst" -> "Катализатор"
        "bow" -> "Стрелковое"
        else -> wt
    }
}
