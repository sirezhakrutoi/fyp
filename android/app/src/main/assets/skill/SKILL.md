---
name: fyp-planner
description: Generates clean, valid fyp-plan-v1 JSON task lists for the FYP (ИНП) Android Genshin Impact & universal planner app.
---

# FYP (ИНП) — AI Planner Skill (`fyp-plan-v1`)

Use this skill whenever the user describes Genshin Impact build plans (characters, weapons, talents, artifacts, Abyss/Theater/quests) or personal tasks and wants a JSON plan to import into **FYP (ИНП)**.

## Critical Rules (Read First!)

1. **NEVER invent manual `subtasks` or fake `estimatedResin` for `characters`, `weapons`, or `artifacts`!**
   - FYP has a complete built-in database (`ResourceCalculatorEngine` + `WaterfallPlannerEngine`) with exact ascension materials, talent books, bosses, unified 3-book Character EXP pool, Mystic Ore, Mora, 3:1 alchemy chains, domain days, and live Waterfall remaining resin.
   - For `"category": "characters"` and `"category": "weapons"`, **ALWAYS OMIT `subtasks` and `estimatedResin`**. Pass the official entity name (`characterName` / `weaponName`) and exact target levels/ascensions/talents — FYP calculates every material automatically with icons and zero errors.
   - For `"category": "artifacts"`, **ALWAYS OMIT `subtasks` and NEVER create "domain runs / заходы в данж" subtasks** — FYP renders an interactive 5-slot artifact checklist (`artifactSlots`) with structured mainstats (`mainStat`) and substats (`artifactSubStats`).
2. **Unified Account Warehouse (`materialInventory` at root):**
   - FYP stores resources in ONE account-wide warehouse and cascades them top-down across active goals by priority (`P1 → P2 → P3 → P4`, then list order).
   - If the user mentions owned resources (Mora, EXP books, boss drops, books, gems, etc.), put them ONCE in top-level **`materialInventory`** (supports Yatta IDs or official RU/EN names, e.g. `"Мора": 4100000`, `"Опыт героя": 320`, `"Опыт искателя приключений": 150`, `"Опыт странника": 80`, `"Рог Фонтмера": 49`). Never duplicate owned counts into fake `subtasks`!
3. **ALWAYS verify official in-game names (NO fan nicknames or guesses)!**
   - Never substitute lore/fan names (e.g. `"Царица"` when the playable name is `"Анастасия"`, or unofficial leaked spellings).
   - If you have web/fetch access, verify exact official RU/EN names directly from FYP's live `data` branch JSONs before writing JSON:
     - Characters: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/characters_ru.json` (or `characters_en.json`)
     - Weapons: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/weapons_ru.json` (or `weapons_en.json`)
     - Artifact sets: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/artifacts.json`
     - Materials: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/materials.json`
     - Alternate reference: `https://gi.yatta.moe`
   - Never invent numeric Yatta IDs (`characterId`, `weaponId`, `materialId`, `artifactSetId`) from memory. Passing exact official RU/EN names is preferred unless you read the exact ID directly from the JSON above.
   - For **Traveler**, include the element explicitly: `"Путешественник (Крио)"` or `"Traveler (Cryo)"` — FYP matches the user's chosen twin + element automatically.
   - If a character is truly unreleased / absent from the dataset, tell the user and create a `"personal"` or `"content"` note with checklist `subtasks` instead of breaking a `"characters"` card.
4. **Manual `subtasks` are ONLY for `"personal"` and `"content"` checklists.**
5. **Strict JSON cleanliness (`additionalProperties: false`, ZERO `null` values):**
   - Output **one single valid JSON object** inside a fenced ```` ```json ... ``` ```` block conforming 100% to `schema.json`.
   - **NEVER emit `"field": null`!** Simply omit any optional field you don't need.
   - Never wrap integers in strings.

---

## Categories (Synced with `schema.json`)

| `category` | When to use | Include `subtasks`? |
|---|---|---|
| `"characters"` | Building a character (levels, ascensions, talents, optional attached weapon & artifact set) | **NO — omit!** Pass levels/talents (and optional `weaponBuild`, `artifactSetNames`, `artifactSlots`, `artifactSubStats`). |
| `"weapons"` | Standalone weapon upgrade | **NO — omit!** Pass `weaponName` + `currentLevel` / `targetLevel` (+ `currentAscended`/`targetAscended`). |
| `"artifacts"` | Standalone artifact set farming | **NO — omit!** Pass `artifactSetNames` + `artifactSlots` (with `mainStat`) + `artifactSubStats` (+ optional `artifactNote`). |
| `"content"` | In-game content checklists (Spiral Abyss, Imaginarium Theater, Stygian Onslaught, quests, exploration) | **YES** (`current: 0, target: 1` or numeric goal). |
| `"personal"` | Personal / IRL tasks, notes, reminders, or unreleased character prep notes | **YES** (`current: 0, target: 1` or numeric goal). |

---

## Priorities (Waterfall Order!)
Because FYP cascades shared warehouse resources top-down, put highest-priority builds first:
- `"P1"` — Urgent / active resin target right now (gets warehouse resources first!)
- `"P2"` — High priority / next build in queue
- `"P3"` — Medium / artifact optimization or secondary upgrades
- `"P4"` — Backlog / low priority

---

## Exact Field Reference

### Top-Level Fields
- `format`: Always `"fyp-plan-v1"`.
- `materialInventory` *(optional)*: Unified account-wide warehouse (`{ "Мора": 4100000, "Опыт героя": 320, "Опыт искателя приключений": 150, "Опыт странника": 60 }`). Supports large numbers (e.g. > 2 billion Mora).
- `weeklyBossCollected` *(optional)*: Array of weekly boss IDs already collected this week.
- `tasks`: Non-empty array of goal objects.

### 1. Character Goal (`"category": "characters"`)
- `title`: Concise title in the user's language (e.g. `"Прокачать Клоринду (70+ → 90, 1/10/10)"`).
- `characterName` (and/or verified `characterId`): Official RU or EN name.
- **Levels & Ascensions (omit BOTH if only upgrading talents!):**
  - `currentLevel` (`1..90`), `targetLevel` (`1..90`)
  - `currentAscended` (`true` for `70+` / `80+`, `false` for unascended `70` / `80`)
  - `targetAscended` (`true` if goal ascends at target threshold, e.g. `80+`)
  - `highCapTarget`: Optional `95` or `100` (Masterless Stella Fortuna).
- **Talents (omit BOTH if only leveling!):**
  - `currentTalents`: `[normalAttack, skill, burst]` (each `1..10`)
  - `targetTalents`: `[normalAttack, skill, burst]` (each `1..10`)
  - *Tip:* If a character is already Lv.90 and the user only wants talents `1/6/6 → 1/8/8`, pass **only** `currentTalents` + `targetTalents` and omit `currentLevel`/`targetLevel`.
- **Optional Attached Weapon (renders as a dedicated collapsible block inside the character card!):**
  - `weaponName` (and/or verified `weaponId`)
  - `weaponBuild`:
    - Already Lv.90 / ready: `{ "needsUpgrade": false }` (compact green "Готово" pill).
    - Needs leveling too: `{ "needsUpgrade": true, "currentLevel": 1, "currentAscended": false, "targetLevel": 90, "targetAscended": false }` (collapsible nested weapon materials block, kept separate from character materials and labeled `<Weapon> для <Character>` in "Можно пофармить"!).
- **Optional Attached Artifacts (5-slot checklist + structured stats):**
  - `artifactSetNames`: `["Set Name"]` (1 for 4pc) or `["Set 1", "Set 2"]` (2 for 2pc+2pc).
  - `artifactSlots`: Up to 5 slots (`flower`, `plume`, `sands`, `goblet`, `circlet`) with `state` (`0` = missing, `1` = temporary `?`, `2` = good check) and structured `mainStat`:
    - `flower`: `"HP"` (fixed)
    - `plume`: `"ATK"` (fixed)
    - `sands`: `"HP%" | "ATK%" | "DEF%" | "EM" | "ER%"`
    - `goblet`: `"PYRO_DMG" | "HYDRO_DMG" | "ELECTRO_DMG" | "CRYO_DMG" | "ANEMO_DMG" | "GEO_DMG" | "DENDRO_DMG" | "PHYS_DMG" | "ATK%" | "HP%" | "DEF%" | "EM"`
    - `circlet`: `"CRIT_RATE" | "CRIT_DMG" | "ATK%" | "HP%" | "DEF%" | "EM" | "HEAL_BONUS"`
  - `artifactSubStats`: Priority array of canonical codes: `["CRIT_RATE", "CRIT_DMG", "ATK%", "HP%", "DEF%", "ER%", "EM"]`.
  - `artifactNote`: Optional short note (e.g. `"ВЭ 120%+"`).
- **Notes (`notes`):** Optional concise build notes. Do **not** write `"Оценка смолы: ..."` in `notes` — FYP calculates live Waterfall remaining resin automatically.

### 2. Standalone Weapon Goal (`"category": "weapons"`)
- Pass `weaponName`, `currentLevel` (always include `currentLevel`, e.g. `1`), `targetLevel` (e.g. `90`), optional `currentAscended` / `targetAscended`. Omit `subtasks` and `estimatedResin`.

### 3. Standalone Artifact Goal (`"category": "artifacts"`)
- Pass `artifactSetNames`, `artifactSlots` (with `mainStat` and `state`), `artifactSubStats`, and optional `artifactNote`. **ALWAYS omit `subtasks` (never add domain-runs subtasks!).**

### 4. Content & Personal Goals (`"category": "content"` / `"personal"`)
- Pass `title`, `priority`, `category`, optional `notes`, and `subtasks` (`[{ "title": "...", "current": 0, "target": 1, "done": false }]`).
