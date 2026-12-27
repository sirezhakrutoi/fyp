package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.WeaponRecord

data class FilteredWeaponPickerResult(
    val recommended: List<WeaponRecord>,
    val others: List<WeaponRecord>,
)

/**
 * Pure filtering helper for the Planner weapon picker:
 *  - When attaching a weapon to a Character ([requiredWeaponType] is non-blank), strictly shows ONLY
 *    weapons matching that character's weapon type (e.g. Claymore -> only Claymores, zero bows/swords/etc.).
 *  - For standalone Weapon goals ([requiredWeaponType] is null or blank), all weapon types stay available.
 */
object PlannerWeaponFilter {

    fun filterForPicker(
        weapons: List<WeaponRecord>,
        requiredWeaponType: String?,
        query: String = "",
        kqmRecommendedIds: List<String> = emptyList(),
    ): FilteredWeaponPickerResult {
        val reqType = requiredWeaponType?.trim().orEmpty()
        val ql = query.trim().lowercase()

        val eligible = weapons.filter { w ->
            val typeOk = reqType.isEmpty() || w.weaponType.equals(reqType, ignoreCase = true)
            val queryOk = ql.isEmpty() ||
                w.name.lowercase().contains(ql) ||
                w.goodKey.lowercase().contains(ql)
            typeOk && queryOk
        }

        val recIds = if (reqType.isEmpty()) emptyList() else kqmRecommendedIds
        val recSet = recIds.toSet()
        val recommended = recIds.mapNotNull { id -> eligible.firstOrNull { it.id == id } }
        val others = eligible
            .filter { it.id !in recSet }
            .sortedWith(compareByDescending<WeaponRecord> { it.rarity }.thenBy { it.name })

        return FilteredWeaponPickerResult(recommended = recommended, others = others)
    }

    fun isCompatibleWithCharacter(weapon: WeaponRecord?, characterWeaponType: String?): Boolean {
        if (weapon == null) return true
        val reqType = characterWeaponType?.trim().orEmpty()
        if (reqType.isEmpty()) return true
        return weapon.weaponType.equals(reqType, ignoreCase = true)
    }
}
