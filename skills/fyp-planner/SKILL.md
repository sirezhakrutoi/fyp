---
name: fyp-planner
description: Generates valid fyp-plan-v1 JSON task lists for the FYP (ИНП) Android Genshin Impact & universal planner app.
---

# FYP (ИНП) — AI Planner Skill (`fyp-plan-v1`)

Use this skill whenever the user describes farming goals in Genshin Impact (building characters, weapons, talents, artifact sets) or personal notes/tasks and asks for a JSON file to import into **FYP (ИНП)**.

## Output Rules
1. Always output a **single valid JSON object** conforming strictly to `schema.json` (`"format": "fyp-plan-v1"`).
2. Do not wrap numbers in strings or add unknown fields (`additionalProperties` is `false`).
3. Put the JSON inside a fenced ` ```json ... ``` ` block so the user can copy it or save it as `.json` and import directly into FYP via Clipboard, File Picker, or Android Share.

## Field Reference
- `format`: Always `"fyp-plan-v1"`.
- `tasks`: Non-empty array of goal objects:
  - `title`: Concise, clear task title in the user's language (RU or EN).
  - `priority`:
    - `"P1"` — urgent / current banner / active resin target
    - `"P2"` — high priority / next character or weapon in queue
    - `"P3"` — medium / long-term artifacts or optional upgrades
    - `"P4"` — backlog / someday
  - `category`: One of `"characters"`, `"weapons"`, `"artifacts"`, `"personal"` (use `"personal"` for free-form notes, quests, Abyss/Theater checklists, or non-Genshin tasks).
  - `notes`: Optional concise notes (e.g., target stats, ER breakpoint, boss schedule). Do NOT repeat `"Оценка смолы: ..."` in `notes` — FYP renders `estimatedResin` in its own dedicated badge.
  - **Game Entity Linking (so FYP renders full visual game cards with portraits, icons, and 3:1 alchemy!):**
    - `characterId` and/or `characterName`: Official Yatta ID (e.g. `"10000098"`) and/or RU/EN character name (e.g. `"Клоринда"` or `"Clorinde"`). Even if you don't remember the exact Yatta ID, ALWAYS pass `characterName` — FYP matches it automatically against its local database!
    - `weaponId` and/or `weaponName`: Optional weapon attached to a character build OR standalone weapon goal (e.g. `"11515"` / `"Absolution"` / `"Отпущение грехов"`).
    - `artifactSetId` / `artifactSetIds` / `artifactSetName` / `artifactSetNames`: Optional artifact set(s) attached to a character goal OR standalone artifact farming goal (e.g. `["Fragment of Harmonic Whimsy"]` or `["15035"]`).
    - Optional auto-calculation fields for `characters` / `weapons` goals: `currentLevel` (1–90), `targetLevel` (1–90), `currentAscended` / `targetAscended` (boolean for `70+`/`80+` boundaries), `currentTalents` (`[a, s, b]`), `targetTalents` (`[a, s, b]`). If you omit `subtasks` and supply these level/talent fields with `characterName`/`weaponName`, FYP automatically fills all exact materials, EXP books, and resin from its local database!
  - `estimatedResin`: Optional integer total resin estimate.
  - `subtasks`: Array of concrete steps:
    - For material farming, write the official material name in `title` and integer `current` / `target` (e.g., `current: 12, target: 38`). Include `materialId` if known; if unsure, omit `materialId` — FYP matches the material name against its local database and auto-links icons, 3:1 alchemy chains, and **«Сегодня в данжах»**!
    - For binary checklist items (notes, quests, personal chores), set `current: 0, target: 1, done: false`.

## Guidelines
- Group a character's ascension, talents, attached weapon, and target artifact set inside ONE `"characters"` goal instead of splitting into 15 tiny tasks.
- Never invent fake numeric Yatta IDs (`characterId`, `weaponId`, `materialId`, `artifactSetId`): when in doubt, pass `characterName`, `weaponName`, `artifactSetNames`, and exact material names in `subtasks[].title` — FYP resolves them reliably against its local dataset.
- Support mixed Genshin + personal tasks seamlessly using `"category": "personal"`.
