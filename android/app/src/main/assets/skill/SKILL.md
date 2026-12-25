---
name: fyp-planner
description: Generates clean, valid fyp-plan-v1 JSON task lists for the FYP (ИНП) Android Genshin Impact & universal planner app.
---

# FYP (ИНП) — AI Planner Skill (`fyp-plan-v1`)

Use this skill whenever the user describes Genshin Impact build plans (characters, weapons, talents, artifacts, Abyss/Theater/quests) or personal tasks and wants a JSON plan to import into **FYP (ИНП)**.

## Critical Rules (Read First!)

1. **NEVER invent manual `subtasks` or fake `estimatedResin` for `characters` or `weapons`!**
   - FYP has a complete built-in database (`ResourceCalculatorEngine`) with exact ascension materials, talent books, bosses, EXP books, Mystic Ore, Mora, 3:1 alchemy chains, domain days, and live remaining resin.
   - For `"category": "characters"` and `"category": "weapons"`, **ALWAYS OMIT `subtasks` and `estimatedResin`**. Pass the official entity name (`characterName` / `weaponName`) and exact target levels/ascensions/talents — FYP calculates every material automatically with icons and zero errors.
   - If the user mentions materials they already own (e.g. *"у меня есть 4 млн Моры и 12 золотых книжек"*), pass them cleanly in **`materialStocks`** (`{ "Мора": 4000000, "Философия о «Справедливости»": 12 }`) while **still omitting `subtasks`**.
2. **ALWAYS verify official in-game names (NO fan nicknames or guesses)!**
   - Never substitute lore/fan names (e.g. `"Царица"` when the playable name is `"Анастасия"`, or unofficial leaked spellings).
   - If you have web/fetch access, verify exact official RU/EN names directly from FYP's live `data` branch JSONs before writing JSON:
     - Characters: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/characters_ru.json` (or `characters_en.json`)
     - Weapons: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/weapons_ru.json` (or `weapons_en.json`)
     - Artifact sets: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/artifacts.json`
     - Materials: `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/materials.json`
     - Alternate reference: `https://gi.yatta.moe`
   - Never invent numeric Yatta IDs (`characterId`, `weaponId`, `materialId`, `artifactSetId`) from memory. Passing the exact official `characterName` / `weaponName` / `artifactSetNames` is preferred unless you read the exact ID directly from the JSON above.
   - For **Traveler**, include the element explicitly: `"Путешественник (Крио)"` or `"Traveler (Cryo)"` — FYP matches the user's chosen twin + element automatically.
   - If a character is truly unreleased / absent from the dataset, tell the user and create a `"personal"` or `"content"` note with checklist `subtasks` instead of breaking a `"characters"` card.
3. **Manual `subtasks` are ONLY for `"personal"`, `"content"`, or optional domain-run counters on `"artifacts"`.**
4. **Strict JSON cleanliness (`additionalProperties: false`, ZERO `null` values):**
   - Output **one single valid JSON object** inside a fenced ```` ```json ... ``` ```` block conforming 100% to `schema.json`.
   - **NEVER emit `"field": null`!** Simply omit any optional field you don't need.
   - Never wrap integers in strings.

---

## Categories (Synced with `schema.json`)

| `category` | When to use | Include `subtasks`? |
|---|---|---|
| `"characters"` | Building a character (levels, ascensions, talents, optional attached weapon & artifact set) | **NO — omit!** Pass levels/talents (and optional `weaponBuild`, `artifactSetNames`, `artifactSlots`, `materialStocks`). |
| `"weapons"` | Standalone weapon upgrade | **NO — omit!** Pass `weaponName` + `currentLevel` / `targetLevel` (+ `currentAscended`/`targetAscended`). |
| `"artifacts"` | Standalone artifact set farming | **Optional.** Prefer `artifactSetNames` + `artifactNote` + `artifactSlots` (5-slot checklist). Only add a domain-runs subtask if the user explicitly asks for a run count. |
| `"content"` | In-game content checklists (Spiral Abyss, Imaginarium Theater, Stygian Onslaught, quests, exploration) | **YES** (`current: 0, target: 1` or numeric goal). |
| `"personal"` | Personal / IRL tasks, notes, reminders, or unreleased character prep notes | **YES** (`current: 0, target: 1` or numeric goal). |

---

## Priorities
- `"P1"` — Urgent / active resin target right now
- `"P2"` — High priority / next build in queue
- `"P3"` — Medium / artifact optimization or secondary upgrades
- `"P4"` — Backlog / low priority

---

## Exact Field Reference for Build Goals

### 1. Character Goal (`"category": "characters"`)
- `title`: Concise title in the user's language (e.g. `"Прокачать Клоринду (70+ → 90, 1/10/10)"`).
- `characterName` (and/or verified `characterId`): Official RU or EN name.
- **Levels & Ascensions (omit BOTH if only upgrading talents!):**
  - `currentLevel` (`1..90`), `targetLevel` (`1..90`)
  - `currentAscended` (`true` for `70+` / `80+`, `false` for unascended `70` / `80`)
  - `targetAscended` (`true` if goal ascends at target threshold, e.g. `80+`)
  - `highCapTarget`: Optional `95` or `100` (if the user wants Lv.95/100 Masterless Stella Fortuna).
- **Talents (omit BOTH if only leveling!):**
  - `currentTalents`: `[normalAttack, skill, burst]` (each `1..10`)
  - `targetTalents`: `[normalAttack, skill, burst]` (each `1..10`)
  - *Tip:* If a character is already Lv.90 and the user only wants talents `1/6/6 → 1/8/8`, pass **only** `currentTalents` + `targetTalents` and omit `currentLevel`/`targetLevel` so FYP doesn't add ascension/EXP materials!
- **Optional Attached Weapon (keep inside the character goal instead of duplicating!):**
  - `weaponName` (and/or verified `weaponId`)
  - `weaponBuild`:
    - Already Lv.90 / ready: `{ "needsUpgrade": false }` (renders a green "Готово" badge on the card).
    - Needs leveling too: `{ "needsUpgrade": true, "currentLevel": 1, "currentAscended": false, "targetLevel": 90, "targetAscended": false }` (adds a nested "Оружие" block inside the card with materials, Mora, and Today in Domains!).
- **Optional Attached Artifacts (5-slot interactive checklist):**
  - `artifactSetNames`: `["Set Name"]` (1 for 4pc) or `["Set 1", "Set 2"]` (2 for 2pc+2pc).
  - `artifactNote`: Short desired substats/breakpoints (e.g. `"КШ 75%+, КУ 190%+, ВЭ 120%"`).
  - `artifactSlots`: Array of up to 5 slots (`flower`, `plume`, `sands`, `goblet`, `circlet`) with `state` (`0` = missing, `1` = temporary `?`, `2` = good check) and optional short `desiredStat` (e.g. `"АТК%"`, `"Крио"`, `"КУ"`).
- **Optional `materialStocks`:** Map of already-owned materials (`{ "Мора": 3500000, "Опыт героя": 210 }`) — FYP applies these directly to the generated materials and 3:1 alchemy without needing manual `subtasks`.
- **Notes (`notes`):** Optional concise build notes. Do **not** write `"Оценка смолы: ..."` in `notes` — FYP calculates and displays remaining resin dynamically in the card header.

### 2. Standalone Weapon Goal (`"category": "weapons"`)
- Pass `weaponName`, `currentLevel` (always include `currentLevel`, e.g. `1`), `targetLevel` (e.g. `90`), optional `currentAscended` / `targetAscended`, and optional `materialStocks`. Omit `subtasks` and `estimatedResin`.

### 3. Standalone Artifact Goal (`"category": "artifacts"`)
- Pass `artifactSetNames`, `artifactNote`, and `artifactSlots` (5 slots with `desiredStat` and initial `state`). Omit `subtasks` unless the user specifically wants a domain-runs counter.

### 4. Content & Personal Goals (`"category": "content"` / `"personal"`)
- Pass `title`, `priority`, `category`, optional `notes`, and `subtasks` (`[{ "title": "...", "current": 0, "target": 1, "done": false }]`).
