# GEMINI.md — Engineering Context & Architecture Rules for FYP (ИНП)

> Never commit secrets, signing keystores, `authkey` URLs, cookies, GOOD exports, or personal backups to the public repository `sirezhakrutoi/fyp`. Keep `.agents/` ignored in `.gitignore`.

## 1. Project Identity
- **App Name:** `FYP` (Russian abbreviation: `ИНП`).
- **Platform:** Native Android (`Kotlin` + `Jetpack Compose`, `minSdk 26`, `compileSdk/targetSdk 35`), distributed as a signed Release `.apk` via GitHub Releases (`sirezhakrutoi/fyp`).
- **Storage Model (v1.x):** 100% local on-device (`Room` + `DataStore`). No custom backend, Firebase, cloud sync, or user accounts.
- **License:** MIT (`LICENSE`). Personal open-source project (forking & self-building welcome; PRs not accepted).
- **Replaces:** Shiori for GI (native replacement; zero dead buttons, zero "Soon"/"Скоро" stubs).

---

## 2. Requirements Ledger & Product Spec

### A. Core Product Requirements
- **Universal + Genshin Planner:**
  - Two explicit goal creation modes: **Game Goal** (Character with optional Weapon & Artifact Sets prioritizing KQM recommendations + DB material picker / standalone Weapon / standalone Artifact Set) and **Manual Note** (free-form checklist).
  - Priority-based goals (`P1–P4`), manual ordering/reordering, long-press quick edit, edit/delete menu, export & import JSON (`fyp-plan-v1`) with resilient fuzzy DB matching, unified Training Guide visual cards for manual/Calculator/JSON game goals, live **in-planner 3:1 Auto-Alchemy** across real user material tier stocks, logical check-off for incomplete quantitative subtasks.
  - 5 clean categories: `Все · Персонажи · Оружие · Артефакты · Заметки` (no `"Контент"`).
  - Clean domain availability days without verbose prefixes (`Подземелье воли: ...` / `Domain of ...: `) and «Сегодня в данжах» (EU/Asia/NA 04:00 server reset converted accurately to user's device local timezone).
- **Standalone AI Skill (`skills/fyp-planner/`):** `SKILL.md` + `schema.json` + `examples.json` (bundled in `assets/skill/`) so an LLM generates valid `fyp-plan-v1` JSON plans. **NO Gemini Gem.**
- **Resource Calculator:**
  - Characters & Weapons with any exact level `1..90` + explicit unascended/ascended boundary thresholds (`20`/`20+` .. `80`/`80+`, `90`), `90 / 95 / 100` («Блуждающая Удача») target selector, exact Character EXP book breakdown (**Опыт героя** + **Опыт искателя приключений**), individual current/target steppers for all 3 talents + presets (`1/9/9`, `1/10/10`), one-button "Add goal to planner".
  - Pure calculation without GOOD materials overlay (material tracking lives directly inside Planner goals with live 3:1 auto-alchemy).
- **Verbatim Kits & Smart Copy (NO AI Summarization):**
  - Strictly **verbatim official game text** (including in-game term tooltips from Yatta `dictionary` and exact scalings), formatted as **plain text WITHOUT Markdown**.
  - UI labels use plain «Скопировать» (AI terminology reserved strictly for the standalone AI Skill); standalone «Открыть на GI Gacha Base» links directly to the character's page.
  - Always show real rarity (`5★` / `4★`), appending `(Стандарт)` ONLY to standard 5★ characters (no `"Путь C1"` label).
  - **4★ characters:** 1 button — full kit + C1–C6, Lv.13 scalings for talents boosted `+3` by C3/C5 (Lv.10 for remaining talent).
  - **Standard 5★ characters:** 1 button — full kit + C1–C6, Lv.13 scalings for `+3` talents.
  - **5★ in «Долгий путь совершенства» ("To Temper Thyself" selector):** Button 1 = base kit (Lv.10) + **C1**; Button 2 = **C2–C6** with Lv.13 scalings inside C3/C5.
  - **Other limited 5★:** Button 1 = base kit C0 (Lv.10); Button 2 = **C1–C6** with Lv.13 scalings inside C3/C5.
  - **Weapons copy:** Correct weapon type mapping (`Sword`/`Claymore`/`Polearm`/`Catalyst`/`Bow`); 4★ → R1/R5 with slash; 3★ → R5; standard 5★ → R1/R5 slash; limited 5★ → R1 (+ R1/R5 option).
  - **Traveler in Archive:** Displays user's custom Traveler name and hides the non-selected twin.
  - **Beta Mode:** Full kits/scalings/icons/costs for upcoming beta characters (`api.lunaris.moe`) AND filtered beta buffs on existing characters with a clear `Бета` badge strictly on newly added/buffed blocks (wording-only diffs suppressed).
- **Theory & Guides:**
  - **KQM Quick Guides:** Cleanly parsed offline structured cards (`Playstyles`, `Constellations`, `Combos`, `ER`, `Main Stats`, `Artifact Sets`, `Weapons`, `Teams & Rotations`, `New Content`) with zero combo glossary bleed, zero mid-word truncation, and extracted `recommendedWeaponIds` / `recommendedArtifactSetIds` shared with Planner; 3-tier per-guide fallback.
  - **Bosses & Local Legends:** Full roster (Weekly, World, and all Local Legends across regions with localized RU region names), clean simplified list cards (icon, 2-line name, category/region), true elemental `Immunities` (`Иммунитет` / `Immune`, never `100%`), full drop material lists & linked characters («Кому нужны материалы») on Weekly/World bosses, and «Открыть на Wiki». *(Auto-parsed Wiki combat mechanics temporarily hidden — see Roadmap for curated Boss Guides & Boss Card Redesign.)*
- **Interactive Map:** AppSample map and all sub-maps open directly in **Chrome Custom Tabs** so Google OAuth, filter drawer, and pin sync work natively.
- **HoYoLAB & Promo Codes:** One-tap HoYoLAB daily check-in via Chrome Custom Tabs; promo code parser checking user's activated list, explicit "Activated" toggle, unredeemed filter, one-tap redeem URL `https://genshin.hoyoverse.com/{ru|en}/gift?code=<CODE>` (no auto-clipboard overwrite on Redeem; explicit copy via tapping code or Copy icon).
- **Wish Tracker (Paimon.moe alternative):**
  - Import via `getGachaLog` temporary `authkey` (~24h): clipboard auto-detect, Android Share Intent (links & `.json`), PC PowerShell command copy hint; `authkey` lives in RAM only (never persisted or backed up).
  - Import AND export Paimon.moe JSON + UIGF v3/v4.
  - Offline manual controls: `+1`, `+10`, explicit **`Выпала 5★`** action (outcome dialog + pity reset), static non-clickable `50/50 / Гарант 100% / Очко судьбы` indicator on main card with manual status editing inside the pencil Edit Pity dialog, `4★ pity` hidden when banner has no imported non-manual history, compact history filter.
  - All 5 banner types with real rules: Event (90, carry-over 50/50 + **Capturing Radiance `0..3`**), Weapon (80, Fate Point), Standard (90, no 50/50), Chronicled (90, Fate Point — NOT carry-over 50/50), Novice/Beginner (20 cap, hideable).
  - **Smart Capturing Radiance («Пленительное сияние») & Impossible-Outcome Guards:**
    - Character Event banner ONLY (`301/400`); base value since patch 5.0 is `1`; auto-recalculated chronologically from imported history (from 5.0 / `2024-08-28`, starting at `1`) + manual `0..3` adjustment.
    - Changes ONLY on 50/50: lose 50/50 → `+1` (max `3`) and `guaranteed = true`; regular win 50/50 → `-1` (min `0`); Capturing Radiance trigger → strict reset to `1`.
    - Impossible-outcome guards: `guaranteed == true` locks out Loss; `50/50` at `0..2` offers all 3 outcomes; `50/50` at `3` locks to guaranteed Capturing Radiance and blocks manual cancellation; Weapon/Chronicled `fatePoints == 1` locks out Loss.
- **GOOD Import (`characters`, `weapons`, `artifacts` — NO `materials`) + Traveler Setup Wizard:**
  - Parse `characters`, `weapons`, and `artifacts` (`AccountArtifactEntity` in Room); report unrecognized keys transparently. Materials are intentionally excluded from GOOD import.
  - Auto-prompt Traveler Wizard when Traveler is missing from GOOD: Aether/Lumine toggle, custom Cyrillic name, default sword **`Клинок озарения` (`Exaiphanes Blade`)** (no `11412` Sword of Descension preset, no raw IDs in UI), clickable weapon & 5-slot GOOD artifact cards opening pickers, per-element editor for BOTH constellation (`C0–C6`, default `C6`) AND all 3 talent levels (`auto/skill/burst`) across all 7 elements.
- **Notifications, Settings, Backup, Reset & Feedback:**
  - Recalculated `OneTimeWorkRequest` for 160/200 resin notifications using dedicated monochrome crescent-moon Original Resin icon (`ic_notif_resin.xml`) registered via extensible `FypNotificationType`.
  - Auto-detect Android system locale (`ru` → `RU`, else `EN`) on first launch + manual `RU / EN` toggle.
  - Unified local backup in a single `.json` file (strictly excluding `authkey` and cookies) + **Full Data Reset** («Сбросить все данные») with confirmation modal.
  - Feedback («Сообщить о баге» / «Предложить идею») routed to Telegram bot `https://t.me/fyp_support_bot?start=bug|idea`.

### B. Explicitly Excluded from v1.x
- NO Gemini Gem.
- NO «Долгий путь совершенства» weekly progress tracker.
- NO `11412` Sword of Descension quick preset in Traveler Wizard.
- NO AI summarization of character/weapon kits.
- NO backend, Firebase, accounts, or cloud sync.

### C. Roadmap (Post-v1.0.2)
- **Curated Boss & Local Legend Guides + Boss Card Redesign:** Replace temporarily hidden auto-parsed Wiki combat mechanics with a curated, cleanly formatted database of real boss phases/shields/tactics and a dedicated redesigned boss detail card.
- **Stygian Moe** (Abyss & Stygian Onslaught metadata/records).
- **Akasha** (artifact ratings, leaderboards, build comparisons).
- **Artifact & Damage Optimizer** (building on `AccountArtifactEntity` already stored in Room from GOOD).

---

## 3. Verified Architecture & Data Contracts
- **Canonical Yatta Domain:** ALWAYS use **`https://gi.yatta.moe`** (direct `HTTP 200`, `CORS *`). NEVER use `gi.yatta.top`.
- **Data Branch Contract:** `.github/workflows/sync-data.yml` maintains orphan branch `data` containing `generated/manifest.json` (`schemaVersion: 2`) and all datasets (`characters_{ru,en}.json`, `weapons_{ru,en}.json`, `materials.json`, `artifacts.json`, `dungeons.json`, `bosses.json`, `kqm_guides.json`, `promo_codes.json`, `config.json`). `DatasetSyncRepository` reads from `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/` and auto-reunpacks newer bundled APK seeds when `schemaVersion` or `generatedAt` advances.
- **Beta Data Source:** `https://api.lunaris.moe/data/{version}/...` (full character kits, scalings, hyperlinks, costs, beta materials/icons, and filtered beta-vs-live buff diffs).
- **Assets:** `https://gi.yatta.moe/assets/UI/*.png` + `https://api.lunaris.moe/data/assets/items/*.png` + `https://pack.skowt.cc/asset/...`.
- **Promo Codes API:** `https://hoyo-codes.seria.moe/codes?game=genshin`.
- **External Links:** AppSample Map, GachaBase, HoYoLAB Check-in, and Promo Redeem use **Chrome Custom Tabs** (with external browser option/fallback). Telegram support links (`t.me`) use native `ACTION_VIEW` handoff.

---

## 4. Visual & UX Rules (`FypTokens.kt`)
- **Compose Color Tokens:**
  - Matte dark surfaces: `Canvas #1C1D22`, `Surface #25272F`, `SurfaceRaised #2F333E`, `ModalSurface #383F4E`, `NavBar #202229`.
  - Warm parchment: `Parchment #E2DCD0`, `ParchmentPressed #ECE7DC`, `ParchmentTile #F0ECE4`, `ParchmentInk #343B4A`.
  - Muted gold & borders: `Gold #D3BE94`, `GoldMuted #9A8D6E`, `BorderSubtle #ECE6DA@8%`, `BorderFrame #A89C84@32%`, `BorderModal #888172` (single inset `1.5.dp` border inside modal shell).
  - Text roles: `TextPrimary #ECE6DA`, `TextSecondary #B0ABA2`, `TextMuted #918E88` (all ≥ 4.6:1 contrast; `FypTheme` provides `LocalContentColor = FypColors.TextPrimary` globally so dark headers never regress to black text).
  - 7 Elements: Pyro `#DF7D4A`, Hydro `#58B4DE`, Anemo `#6FBBA3`, Electro `#B78BF2`, Dendro `#98B948`, Cryo `#93CAD8`, Geo `#D9AC4B`.
  - Rarity tile gradients: 5★ `#8C5E30→#B88145`, 4★ `#5A4A7A→#7E68A6`, 3★ `#3F5C78→#567DA1`, 2★ `#3A6152→#4F7E6C`.
- **Navigation (5 Tabs, Zero Clipping at 360dp):** `План · Расчёт · Архив · Крутки · Ещё`. AppSample Map launches from TopBar and «Ещё».
- **Clean UI & Copy Constraints:**
  - ZERO emojis or unicode ornaments (`✦`, `❖`, `◈`, `⚡`).
  - ZERO pill-hell, neon glows, double nested thick frames, font salad, `ALL CAPS` tracked labels, or blur-on-scroll.
  - ZERO technical jargon or misleading copy in user-facing UI: NEVER display `ИИ-киты`, `Копирование для нейросети`, `Путь C1`, `extraData API`, `(SAF)`, or `ID 11521`.
  - `tabular-nums` (`tnum`) on ALL numbers/counters; weights `400 / 500 / 600` only; single easing curve `CubicBezierEasing(0.22f, 1f, 0.36f, 1f)`.
  - **7-Element Loading Screen:** Shown ONLY on real blocking work (initial seed unpack or remote dataset sync), NEVER artificial delay on every launch.

---

## 5. Quality & Completion Gates
1. **Living Context Log:** After every completed milestone, architectural decision, bug fix, or release, append a concise entry to **Section 6 (Decision & Progress Log)** below.
2. **Release Verification Gate (Mandatory Before Tagging/Pushing):**
   - Run `python3 scripts/sync_data.py --verify --seed-dir android/app/src/main/assets/seed`.
   - Run `./gradlew testDebugUnitTest lintDebug assembleRelease --no-daemon` (`0` compiler warnings, `0` Android Lint errors, all unit tests passing).
   - Verify UI contrast, zero clipped text at 360dp, zero dead buttons, zero banned copy strings.
   - Verify `git status --ignored`: confirm `.agents/`, keystores (`.jks`, `keystore.properties`), and user exports/backups are strictly untracked/ignored.

## Pre-Release Sanity Check

Обязательный универсальный чеклист перед каждым коммитом и релизом (прогонять целиком без исключений):

1. **Цепочка мутаций данных (`UI → AppState → Room DAO → БД → UI`):**
   - Для каждого добавленного или изменённого действия, меняющего данные, проверь всю цепочку целиком до БД и обратно в UI.
   - **Room / Foreign Keys:** никогда не используй `@Insert(onConflict = REPLACE)` для обновления родительской сущности, на которую ссылаются дочерние таблицы с `ForeignKey.CASCADE` (`REPLACE` в SQLite выполняет `DELETE + INSERT` и молча сносит связанные записи). Для обновлений используй `@Update`, `@Upsert` или точечный `@Query("UPDATE ...")`.
   - **Атомарность:** любые многошаговые записи, импорты, восстановление бэкапов и сбросы выполняй внутри `db.withTransaction`.
2. **Состояния UI (`Jetpack Compose`):**
   - Убедись, что пользовательский ввод, фильтры и раскрытые блоки не сбрасываются при скролле (`LazyColumn`/`LazyRow`), рекомпозиции или обновлении `Flow` из БД (поднимай состояние выше элемента списка / привязывай к стабильному `id`, а не к изменяемым полям).
   - Проверь пустые/`null`-состояния, адекватный размер кликабельных элементов (тач-таргеты `≥ 36dp`) и контраст текста/иконок на тёмном и светлом фонах.
3. **Сохранность данных и отказоустойчивость:**
   - Любые изменения схемы Room — только через явную `Migration` без потери существующих пользовательских данных и без деструктивных откатов (`fallbackToDestructiveMigration`) в релизной сборке.
   - Импорт/экспорт и внешние файлы: полная обратная совместимость со старыми версиями, валидация по схеме, защита от кривых/частичных/отрицательных данных, отсутствие переполнения `Int` на больших суммах (`Long` там, где нужно) и отсутствие гонок на холодном старте до загрузки локальной базы.
4. **Реальные проверки вместо формальности:**
   - На каждую новую мутацию данных и исправленный критический баг пиши регрессионный тест (включая реальную SQLite-проверку миграций и `FOREIGN KEY ... CASCADE`), а не ограничивайся проверкой чистых формул.
   - Перед публикацией прогоняй все юнит-тесты (`testDebugUnitTest`), Android Lint (`0` ошибок) и `assembleRelease`; в финальном отчёте чётко разделяй, что проверено автоматически, а что требует ручной проверки на телефоне.
5. **Безопасность `GEMINI.md` и репозитория:**
   - В `GEMINI.md` хранятся только архитектура, правила разработки и публичный лог версий — строго без токенов, паролей, ключей подписи, отпечатков/алиасов keystore, содержимого `keystore.properties`, приватных ссылок, личных UID или локальных секретных путей.

---

## 6. Decision & Progress Log
- **v1.0.0:** Built initial native Android FYP (ИНП) release across `M1–M5` (`scripts/sync_data.py`, `data` orphan branch + GitHub Actions workflows, full Jetpack Compose app with Room/DataStore/Coil/WorkManager/Custom Tabs, standalone AI skill `skills/fyp-planner/`, 22/22 unit tests, 0 lint errors).
- **v1.0.1:** Fixed light-button contrast, added hierarchical `BackHandler` and proper IME padding, redesigned Planner character/weapon goals in dark FYP Training Guide style, expanded Bosses & Local Legends to 113 entries with true elemental `Immunities` and 108/108 verified Yatta icons, added MIT `LICENSE`, configured permanent PKCS12 release signing in GitHub Secrets.
- **v1.0.2:**
  - Fixed dark-surface header contrast globally via `LocalContentColor = FypColors.TextPrimary` in `FypTheme.kt`.
  - Switched AppSample Interactive Map & all 5 sub-maps to forced Chrome Custom Tabs (`AppSampleMapScreen.kt`, `ExternalLinksHelper.kt`) so Google OAuth and filter drawer work natively.
  - Simplified Boss & Local Legend list cards, temporarily hid auto-parsed Wiki combat mechanics (tracked in Roadmap for curated boss database & card redesign), and wired full drop material lists + linked characters on all 15 Weekly Bosses & World Bosses (including Doctor, Matrix, and The Game Before the Gate).
  - Overhauled KQM Quick Guides parser (zero combo glossary bleed, zero mid-word truncation, all sections extracted, structured `recommendedWeaponIds` & `recommendedArtifactSetIds` across 122 guides) and redesigned Archive «Гайд KQM» tab into clean scannable cards.
  - Fixed weapon type mapping (`resolve_weapon_type` — Amos' Bow correctly `Bow`, all 282 weapons across 5 types verified), removed `"Путь C1"` label (always real rarity + `(Стандарт)` only for standard 5★), renamed copy header to «Скопировать» with standalone GI Gacha Base direct character link, applied user's custom Traveler name & single-twin filtering in Archive, and upgraded Beta mode to load full Lunaris beta character kits/scalings/costs plus noise-filtered beta buffs with `Бета` badges on buffed blocks only.
  - Removed GOOD `materials` import (characters, weapons, artifacts only) and GOOD inventory toggle in Calculator; added exact level `1..90` + unascended/ascended boundary thresholds (`20`/`20+`..`80`/`80+`, `90`) and exact Character EXP book breakdown (`Hero's Wit` + `Adventurer's Experience`).
  - Upgraded Planner with dual creation modes (Game Goal with KQM-first Weapon/Artifact pickers & DB materials vs Manual Note), unified visual Training Guide cards for manual/Calculator/JSON goals, resilient fuzzy DB matching in `PlanJsonCodec` + updated `skills/fyp-planner/`, live in-planner 3:1 Auto-Alchemy from real user stocks, long-press quick edit, 5 clean filter tabs (dropped `"Контент"`), stripped verbose dungeon prefixes, and removed duplicate resin lines.
  - Updated Wishes: static non-clickable top-right guarantee status indicator, manual status editor inside pencil Edit Pity dialog (preserving Radiance 3/3 lock), and hidden `4★ pity` in manual-only mode.
  - Added dedicated monochrome Original Resin crescent-moon notification icon (`ic_notif_resin.xml` via `FypNotificationType`), Full Data Reset («Сбросить все данные») with confirmation modal, exact device-local timezone conversion for 04:00 server reset, promo code explicit-copy-only fix, and Telegram support bot (`@fyp_support_bot`) feedback links.
- **v1.0.3:**
  - Replaced app icon everywhere with new pierced golden-crown emblem: adaptive foreground/background/monochrome across `mdpi..xxxhdpi` with verified safe-zones, legacy mipmaps, Android 12+ `Theme.FYP.Splash` (`core-splashscreen:1.0.1` + `ic_splash_crown`), 7-element Compose loader, TopBar & More brand footer; deleted legacy vector `ic_launcher_foreground.xml`.
  - Added Room `MIGRATION_2_3` (`planner_subtasks.sourceGroup`, `planner_subtasks.weeklyCollectedWeekKey`) + full `GoalMeta` (`currentLevel/targetLevel/ascensions/talents/weaponBuild/artifactSlots/artifactNote`) persistence in `PlanTaskEditorModal`, `CalculatorScreen`, and `PlanJsonCodec`.
  - Fixed critical Planner & JSON bugs: dynamic live remaining resin (`computeRemainingGoalResin`) accounting for stocks/checkmarks/3:1 alchemy/attached weapons/weekly boss locks; crash-proof per-task isolated JSON import on partial fields (`targetLevel`-only, talents-only); preserved manual/unmatched subtasks in «Шаги / Прочее» block; removed false "all complete" text on empty/unfinished blocks; prevented weapon-icon avatar hijack on unmatched `characterName`; fixed Traveler element+twin matching; eliminated all `null` fields on JSON export (`explicitNulls = false`, `@EncodeDefault` on required `priority`/`category`) validated 100% against `schema.json`.
  - Added optional attached-weapon upgrade block (`Уже готово` vs `Нужно прокачивать` with `current→target` nested `Оружие` block & Today in Domains integration), interactive 5-slot Artifact checklist (`Цветок/Перо/Часы/Кубок/Корона`, 3-state tap cycle + desired stats editor), Mora calculation in Calculator & Planner with `k`/`к`/`m`/`м` shorthand input, Weekly Boss «Собран на этой неделе» toggle auto-resetting Monday `04:00` server time (`EU`/`Asia`/`NA`), and `Все · За смолу · Без смолы` quick filter.
  - Completely overhauled AI Skill (`skills/fyp-planner/{SKILL.md,schema.json,examples.json}` synced to `assets/skill/`) with strict no-manual-subtasks rule on characters/weapons, `weaponBuild`/`artifactSlots`/`materialStocks` support, official `data`-branch verification URLs, and removed `materials` from GOOD description in `README.md`.
  - QA audit fixes: `CompletableDeferred` dataset readiness barrier fixing cold-start Android Share race condition, corrupted-cache seed fallback + pre-swap JSON syntax validation in `DatasetSyncRepository`, Room transactions & orphan-subtask FK guards on backup restore / GOOD import / full reset, shared material summation across char+weapon in 3:1 alchemy modal, and tightened GOOD JSON share routing.
- **v1.0.4:**
  - Fixed critical v1.0.3 bug where toggling artifact slots wiped all subtasks: replaced `@Insert(onConflict = REPLACE)` on `PlannerTaskEntity` with `@Upsert` and direct SQL `UPDATE` queries (`updateTaskGoalMeta`, `updateTaskCompleted`, `updateTaskSortOrder`), verified with real `sqlite-jdbc` `PRAGMA foreign_keys = ON` + `PlannerDao_Impl` SQL audit tests.
  - Added unified account-wide warehouse (`material_inventory` with `Long` counts, lossless Room `MIGRATION_3_4`) and `WaterfallPlannerEngine` cascading Mora, unified 3-book Character XP pool (`104003`/`104002`/`104001`), boss drops, and craftable 3:1 materials top-down by priority (`P1 → P2 → P3 → P4`, then list order).
  - Added 50%/50% Mora + 3 EXP books top bar in Plan screen, unified single «Опыт персонажа» row inside character cards, dedicated collapsible nested panel for attached weapons (removed from character's `Все` list), and transparent waterfall stock breakdown in edit modals.
  - Upgraded artifact stats to structured mainstat dropdowns (`Часы`/`Кубок`/`Корона`, fixed `HP`/`АТК` on Flower/Plume) + multi-select substat chips (`ArtifactStatCatalog`), displayed chosen mainstats compactly on cards, and completely removed «Заходы в данж».
  - Replaced DB material row checkboxes with `+` → green `✓` stock buttons (still editable on `✓`), added shared `MaterialSourceModal` with direct Archive Boss jump across Plan, Calculator, and Archive, and added 8 previously missing live World Bosses in `scripts/sync_data.py` (50 world + 15 weekly bosses covering 100% of live boss drops).
  - Upgraded «Сегодня в данжах» into grouped «Можно пофармить» (domains + globally tracked `weekly_boss_status` weekly bosses + open artifact sets, sorted by beneficiary count `×N перс.` with `<Weapon> для <Char>` labels and large `36dp+` weekly collected toggle chips).
  - Updated `skills/fyp-planner/` (`materialInventory`, `weeklyBossCollected`, structured `mainStat` & `artifactSubStats`, zero domain-runs), bundled into `assets/skill/`, and verified 44/44 unit & SQLite tests across 12 suites + 0 Lint errors + schema-validated real exports.
- **v1.0.5:**
  - Added built-in GitHub Releases (`sirezhakrutoi/fyp`) self-updater (`AppUpdateEngine`, `AppUpdateModal`, `FileProvider` over `cache/updates/`, `REQUEST_INSTALL_PACKAGES`) with 6-hour startup check cooldown, version skip memory (`PreferencesRepository` DataStore — no Room migration needed), clean changelog modal (`Обновить`, `Позже`, `Пропустить`, fallback GitHub link), manual check in «Ещё» showing installed version and check status, streaming APK download with progress bar & cancel, automatic stale APK cache cleanup, Android unknown-sources settings handoff with auto-resume on return, rate-limit redirect fallback, RU/EN localization, and unit tests (`AppUpdateEngineTest`).
