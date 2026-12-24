---
name: fyp-planner
description: Generates valid fyp-plan-v1 JSON task lists for the FYP (ИНП) Android Genshin Impact & universal planner app.
---

# FYP (ИНП) — AI Planner Skill (`fyp-plan-v1`)

Use this skill whenever the user describes farming goals in Genshin Impact (building characters, weapons, talents, artifacts, Abyss/Theater/quests) or personal tasks and asks for a JSON file to import into **FYP (ИНП)**.

## Output Rules
1. Always output a **single valid JSON object** conforming strictly to `schema.json` (`"format": "fyp-plan-v1"`).
2. Do not wrap numbers in strings or add unknown fields (`additionalProperties` is `false`).
3. Put the JSON inside a fenced ` ```json ... ``` ` block so the user can copy it or save it as `.json` and import directly into FYP via Clipboard, File Picker, or Android Share.

## Field Reference
- `format`: Always `"fyp-plan-v1"`.
- `tasks`: Non-empty array of goal objects:
  - `title`: Concise, clear task title in the user's language (RU or EN).
  - `priority`:
    - `"P1"` — urgent / current patch banner / active resin target
    - `"P2"` — high priority / next character or weapon in queue
    - `"P3"` — medium / long-term artifacts, exploration, quests
    - `"P4"` — backlog / someday / optional
  - `category`: One of `"characters"`, `"weapons"`, `"artifacts"`, `"content"`, `"personal"`.
  - `notes`: Optional concise notes (e.g., target stats, ER breakpoint, boss schedule).
  - `characterId` / `weaponId`: Optional Yatta ID string if known (e.g. `"10000098"` for Clorinde).
  - `estimatedResin`: Optional integer total resin estimate.
  - `subtasks`: Array of concrete steps:
    - For material farming, set integer `current` and `target` (e.g., `current: 12, target: 38`), plus `materialId` and `dungeonDays` (`1`=Mon .. `7`=Sun) when domain-gated so FYP links them automatically to **«Сегодня в данжах»**.
    - For binary checklist items (quests, personal chores), set `current: 0, target: 1, done: false`.

## Guidelines
- Group related farming materials under one character/weapon goal instead of creating 15 top-level tasks.
- Separate weekly boss materials from resin-intensive talent/weapon domains so the user can track weekly lockouts cleanly.
- Support mixed Genshin + personal tasks seamlessly using `"category": "personal"`.
- Never invent fake `materialId` values: omit `materialId` if unsure, and still include accurate `dungeonDays` if known (`[1,4,7]`, `[2,5,7]`, or `[3,6,7]`).
