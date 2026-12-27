# GEMINI.md — Engineering Context & Architecture Rules for FYP (ИНП)

> Never commit secrets, signing keystores, `authkey` URLs, cookies, GOOD exports, or personal backups to the public repository `sirezhakrutoi/fyp`. Keep `.agents/` ignored in `.gitignore`.

## 1. Project Identity
- **App Name:** `FYP` (Russian abbreviation: `ИНП`).
- **Platform:** Native Android (`Kotlin` + `Jetpack Compose`, `minSdk 26`, `compileSdk/targetSdk 35`), distributed as a signed Release `.apk` via GitHub Releases (`sirezhakrutoi/fyp`) with built-in self-updater.
- **Storage Model (v1.x):** 100% local on-device (`Room` + `DataStore`). No custom backend, Firebase, cloud sync, or user accounts.
- **License:** MIT (`LICENSE`). Personal open-source project (forking & self-building welcome; PRs not accepted).
- **Replaces:** Shiori for GI (native replacement; zero dead buttons, zero "Soon"/"Скоро" stubs).

---

## 2. Requirements Ledger & Product Spec

### A. Core Product Requirements
- **Universal + Genshin Planner:**
  - Two explicit goal creation modes: **Game Goal** (Character with optional collapsible Weapon upgrade strictly filtered to the character's weapon class & structured 5-slot Artifact mainstat/substat checklist via shared `✎ Статы` modal prioritizing KQM recommendations + DB material picker / standalone Weapon across all weapon types / standalone Artifact Set with shared `✎ Статы` modal) and **Manual Note** (free-form checklist).
  - **Unified Account Warehouse & Waterfall Distribution:** Account-wide `material_inventory` (`Long` counts) + `WaterfallPlannerEngine` cascading Mora, unified 3-book Character XP pool (`104003`/`104002`/`104001`), boss drops, and craftable 3:1 materials top-down by priority (`P1–P4`, then manual list order). Top 50%/50% Mora + 3 EXP books bar, dynamic live remaining resin, `+` → `✓` stock toggles, shared `MaterialSourceModal` with direct Archive Boss jump, long-press quick edit, export & import JSON (`fyp-plan-v1`, zero `null` fields, schema-validated).
  - 5 clean categories: `Все · Персонажи · Оружие · Артефакты · Заметки` (no `"Контент"`), plus `Все · За смолу · Без смолы` filter.
  - Grouped **«Можно пофармить»** block: domains (stripped verbose prefixes, EU/Asia/NA 04:00 server reset converted accurately to device local timezone), globally tracked `weekly_boss_status` weekly bosses (auto-resetting Monday 04:00 server time), and open artifact sets, grouped by beneficiary count (`×N перс.`).
- **Standalone AI Skill (`skills/fyp-planner/`):** `SKILL.md` + `schema.json` + `examples.json` (bundled in `assets/skill/`) so an LLM generates valid `fyp-plan-v1` JSON plans (`materialInventory`, `weeklyBossCollected`, `weaponBuild`, structured `artifactSlots`/`artifactSubStats`). **NO Gemini Gem.**
- **Resource Calculator:**
  - Clean empty start on fresh app launch (no default Clorinde/weapon preselection); in-session selections, levels/talents, and Mora input persist across tab switches and backgrounding.
  - Characters & Weapons with any exact level `1..90` + explicit unascended/ascended boundary thresholds (`20`/`20+` .. `80`/`80+`, `90`), `90 / 95 / 100` («Блуждающая Удача») target selector, exact Character EXP book breakdown (**Опыт героя** + **Опыт искателя приключений**) + Mora, individual current/target steppers for all 3 talents + presets (`1/9/9`, `1/10/10`), one-button "Add goal to planner".
  - Pure calculation without GOOD materials overlay (material tracking lives in Planner's account warehouse with live 3:1 auto-alchemy).
- **Verbatim Kits & Smart Copy (NO AI Summarization):**
  - Strictly **verbatim official game text** (including in-game term tooltips from Yatta `dictionary` and exact scalings), formatted as **plain text WITHOUT Markdown**.
  - UI labels use plain «Скопировать» (AI terminology reserved strictly for the standalone AI Skill); standalone «Открыть на GI Gacha Base» links directly to the character's page.
  - Always show real rarity (`5★` / `4★`), appending `(Стандарт)` ONLY to standard 5★ characters (no `"Путь C1"` label).
  - **4★ & Standard 5★ characters:** 1 button — full kit + C1–C6, Lv.13 scalings for talents boosted `+3` by C3/C5 (Lv.10 for remaining talent).
  - **5★ in «Долгий путь совершенства»:** Button 1 = base kit (Lv.10) + **C1**; Button 2 = **C2–C6** with Lv.13 scalings inside C3/C5.
  - **Other limited 5★:** Button 1 = base kit C0 (Lv.10); Button 2 = **C1–C6** with Lv.13 scalings inside C3/C5.
  - **Weapons copy:** Correct weapon type mapping (`Sword`/`Claymore`/`Polearm`/`Catalyst`/`Bow`); 4★ → R1/R5 with slash; 3★ → R5; standard 5★ → R1/R5 slash; limited 5★ → R1 (+ R1/R5 option).
  - **Traveler in Archive:** Displays user's custom Traveler name and hides the non-selected twin.
  - **Beta Mode:** Full kits/scalings/icons/costs for upcoming beta characters (`api.lunaris.moe`) AND filtered beta buffs on existing characters with a clear `Бета` badge strictly on newly added/buffed blocks (wording-only diffs suppressed).
- **Theory & Guides:**
  - **KQM Quick Guides (`schemaVersion: 3`, `scripts/kqm_parser.py`):**
    - Multi-era HTML parser supporting classic Quick Guides (3.x–4.x) and modern multi-build guides (Venti, Keqing 6.6, Raiden, Diluc, etc.) with automated full-corpus audit (`0` web junk, `0` glued stat tables, `0` empty sections, `0` unmatched weapons/artifact sets/team slots, `0` bad graphics).
    - Column-exact per-build Artifact Stats, multi-weapon grouped matching (ALL weapons per row), full Artifact Set matching (including `2+2` dual sets), 4-slot Teams with clickable character IDs & separated rotation footnotes, and filtered useful graphics (infographics/charts only).
    - Extended-only characters (Anemo/Geo/Electro Traveler, Xinyan) display official infographic(s) + clean full-guide link without scraping huge Extended prose; fresh unguided characters show an honest "guide in progress" state.
    - Redesigned Archive «Гайд KQM» tab (`KqmGuideContent.kt`): compact top meta bar + KQM link, multi-build switcher, visual TL;DR summary card, smooth section jump bar, 3-column localized slot cards + substat chain, dual-icon `2+2` sets, multi-weapon grouped cards, 4-avatar clickable teams (with Archive Back stack restoring the active KQM tab) + clean rotation strip with footnotes, collapsible theory/overview blocks, and fullscreen pinch/double-tap zoomable graphics lightbox.
  - **Bosses & Local Legends:** Full roster (Weekly, World covering 100% of live boss drops, and all Local Legends across regions with localized RU region names), clean simplified list cards (icon, 2-line name, category/region), true elemental `Immunities` (`Иммунитет` / `Immune`, never `100%`), full drop material lists & linked characters («Кому нужны материалы») on Weekly/World bosses, and «Открыть на Wiki». *(Auto-parsed Wiki combat mechanics temporarily hidden — see Roadmap for curated Boss Guides & Boss Card Redesign.)*
- **Interactive Map:** AppSample map and all sub-maps open directly in **Chrome Custom Tabs** so Google OAuth, filter drawer, and pin sync work natively.
- **HoYoLAB & Promo Codes:** One-tap HoYoLAB daily check-in via Chrome Custom Tabs with live golden pending highlight/indicator (Plan TopBar & «Ещё» tile) that clears on tap and automatically re-activates at `04:00` of the selected server (`EU`/`Asia`/`NA`); promo code parser checking user's activated list, explicit "Activated" toggle, unredeemed filter, one-tap redeem URL `https://genshin.hoyoverse.com/{ru|en}/gift?code=<CODE>` (no auto-clipboard overwrite on Redeem; explicit copy via tapping code or Copy icon).
- **Wish Tracker (Paimon.moe alternative):**
  - Import via `getGachaLog` temporary `authkey` (~24h): clipboard auto-detect, Android Share Intent (links, `.json`, & `.xlsx`), PC PowerShell command copy hint; `authkey` lives in RAM only (never persisted or backed up).
  - Import **Paimon.moe Excel (`.xlsx`)** across all 5 banner sheets (dependency-free OOXML reader `PaimonXlsxParser` with `"Wish 2"` -> `400`, deterministic 10-pull ordering, idempotent deduplication, pity & Capturing Radiance recalculation), plus import AND export Paimon.moe JSON + UIGF v3/v4.
  - Offline manual controls: `+1`, `+10`, explicit **`Выпала 5★`** action (outcome dialog + pity reset), static non-clickable `50/50 / Гарант 100% / Очко судьбы` indicator on main card with manual status editing inside pencil Edit Pity dialog, `4★ pity` hidden in manual-only mode, compact history filter.
  - All 5 banner types with real rules: Event (90, carry-over 50/50 + **Capturing Radiance `0..3`**), Weapon (80, Fate Point), Standard (90, no 50/50), Chronicled (90, Fate Point — NOT carry-over 50/50), Novice/Beginner (20 cap, hideable).
  - **Smart Capturing Radiance («Пленительное сияние») & Impossible-Outcome Guards:** Character Event banner ONLY (`301/400`), base `1` since 5.0 (`2024-08-28`), auto-recalculated chronologically + manual `0..3`; changes ONLY on 50/50 (loss `+1` max `3` + `guaranteed = true`; regular win `-1` min `0`; Radiance trigger resets to `1`); impossible outcomes locked (`guaranteed` locks out Loss; `50/50` at `3` locks to guaranteed Radiance; Weapon/Chronicled `fatePoints == 1` locks out Loss).
- **GOOD Import (`characters`, `weapons`, `artifacts` — NO `materials`) + Traveler Setup Wizard:**
  - Parse `characters`, `weapons`, and `artifacts` (`AccountArtifactEntity` in Room); report unrecognized keys transparently. Materials intentionally excluded.
  - Auto-prompt Traveler Wizard when Traveler is missing from GOOD: Aether/Lumine toggle, custom Cyrillic name, default sword **`Клинок озарения` (`Exaiphanes Blade`)** (no `11412` Sword of Descension preset, no raw IDs in UI), clickable weapon & 5-slot GOOD artifact cards opening pickers, per-element editor for BOTH constellation (`C0–C6`, default `C6`) AND all 3 talent levels (`auto/skill/burst`) across all 7 elements.
- **Notifications, Self-Updater, Settings, Backup, Reset & Feedback:**
  - Clickable recalculated `OneTimeWorkRequest` for 160/200 resin notifications (`PendingIntent` opening `MainActivity` directly to the relevant tab) using dedicated monochrome crescent-moon Original Resin icon (`ic_notif_resin.xml`) registered via extensible `FypNotificationType`.
  - Built-in GitHub Releases (`sirezhakrutoi/fyp`) self-updater: silent startup check (6-hour cooldown, version skip memory in DataStore), FYP update modal (`Обновить` / `Позже` / `Пропустить` + GitHub fallback), manual check in «Ещё», streaming `.apk` download with progress/cancel, automatic stale APK cache cleanup, and `FileProvider` install handoff.
  - Auto-detect Android system locale (`ru` → `RU`, else `EN`) on first launch + manual `RU / EN` toggle.
  - Unified local backup in a single `.json` file (strictly excluding `authkey` and cookies) + **Full Data Reset** («Сбросить все данные») with confirmation modal.
  - Feedback («Сообщить о баге» / «Предложить идею») routed to Telegram bot `https://t.me/fyp_support_bot?start=bug|idea`.

### B. Explicitly Excluded from v1.x
- NO Gemini Gem.
- NO «Долгий путь совершенства» weekly progress tracker.
- NO `11412` Sword of Descension quick preset in Traveler Wizard.
- NO AI summarization of character/weapon kits.
- NO backend, Firebase, accounts, or cloud sync.

### C. Roadmap (Post-v1.0.7)
- **Curated Boss & Local Legend Guides + Boss Card Redesign:** Replace temporarily hidden auto-parsed Wiki combat mechanics with a curated, cleanly formatted database of real boss phases/shields/tactics and a dedicated redesigned boss detail card.
- **Stygian Moe** (Abyss & Stygian Onslaught metadata/records).
- **Akasha** (artifact ratings, leaderboards, build comparisons).
- **Artifact & Damage Optimizer** (building on `AccountArtifactEntity` already stored in Room from GOOD).

---

## 3. Verified Architecture & Data Contracts
- **Canonical Yatta Domain:** ALWAYS use **`https://gi.yatta.moe`** (direct `HTTP 200`, `CORS *`). NEVER use `gi.yatta.top`.
- **Data Branch Contract:** `.github/workflows/sync-data.yml` maintains orphan branch `data` containing `generated/manifest.json` (`schemaVersion: 3`) and all datasets (`characters_{ru,en}.json`, `weapons_{ru,en}.json`, `materials.json`, `artifacts.json`, `dungeons.json`, `bosses.json`, `kqm_guides.json`, `kqm_report.json`, `promo_codes.json`, `config.json`). KQM parsing and full-corpus auditing live in `scripts/kqm_parser.py` invoked by `scripts/sync_data.py`. `DatasetSyncRepository` reads from `https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/` and auto-reunpacks newer bundled APK seeds when `schemaVersion` or `generatedAt` advances.
- **Beta Data Source:** `https://api.lunaris.moe/data/{version}/...` (full character kits, scalings, hyperlinks, costs, beta materials/icons, and filtered beta-vs-live buff diffs).
- **Assets:** `https://gi.yatta.moe/assets/UI/*.png` + `https://api.lunaris.moe/data/assets/items/*.png` + `https://pack.skowt.cc/asset/...` + KQM infographics/charts (`keqingmains.com/wp-content/uploads/...`).
- **Promo Codes API:** `https://hoyo-codes.seria.moe/codes?game=genshin`.
- **External Links:** AppSample Map, GachaBase, KQM original guides, HoYoLAB Check-in, and Promo Redeem use **Chrome Custom Tabs** (with external browser option/fallback). Telegram support links (`t.me`) use native `ACTION_VIEW` handoff.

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
- **v1.0.0:** Initial native Android FYP (ИНП) release (`scripts/sync_data.py`, `data` orphan branch + CI workflows, Room/DataStore/Compose app across Planner, Calculator, Archive, Wishes, GOOD + Traveler Wizard, Promo Codes, standalone `skills/fyp-planner/`).
- **v1.0.1:** Fixed light-button contrast, added hierarchical `BackHandler` and IME padding, styled Planner goals in dark Training Guide layout, expanded Bosses & Local Legends (true elemental `Immunities` + verified Yatta icons), added MIT `LICENSE` and permanent release signing.
- **v1.0.2:** Fixed global dark-header contrast (`LocalContentColor`), switched AppSample maps to Chrome Custom Tabs, wired full Weekly/World boss drops & linked characters, fixed weapon type mapping & Lunaris beta buffs, removed GOOD `materials`, upgraded Calculator exact levels/EXP books & Planner dual creation modes + 3:1 auto-alchemy, tightened Wishes manual controls, added Original Resin notification icon, full data reset, and Telegram feedback links.
- **v1.0.3:** Replaced app icon & Android 12+ splash screen everywhere with the pierced golden-crown emblem; added Room `MIGRATION_2_3`, live dynamic remaining resin, crash-proof partial JSON import & null-free schema-valid export, optional attached-weapon upgrade & 5-slot Artifact checklist, Mora calculation with `k`/`m` shorthand, weekly boss Monday 04:00 server reset, `Все · За смолу · Без смолы` filter, dataset readiness barrier, and overhauled `skills/fyp-planner/`.
- **v1.0.4:** Replaced `REPLACE` with `@Upsert`/SQL `UPDATE` on `PlannerTaskEntity` (fixing subtask cascade wipe, covered by SQLite FK tests); added unified account `material_inventory` (Room `MIGRATION_3_4`) with priority-ordered `WaterfallPlannerEngine` cascading Mora, unified 3-book XP pool, boss drops, and 3:1 alchemy; added Mora+EXP top bar, collapsible attached-weapon panel, structured artifact mainstat/substat pickers (removed domain-runs), `+`/`✓` stock toggles + shared `MaterialSourceModal`, 8 missing World Bosses, grouped «Можно пофармить» with global weekly boss tracking, and updated `skills/fyp-planner/`.
- **v1.0.5:** Added built-in GitHub Releases (`sirezhakrutoi/fyp`) self-updater (`AppUpdateEngine`, `AppUpdateModal`, `FileProvider` + `REQUEST_INSTALL_PACKAGES`) with 6h startup cooldown, skip-version memory in DataStore, manual check in «Ещё», streaming `.apk` download with progress/cancel, stale APK cache cleanup, unknown-sources settings handoff, RU/EN localization, and unit tests.
- **v1.0.6:** Completely rewrote KQM Quick Guide parser (`scripts/kqm_parser.py`, `schemaVersion: 3`) supporting all KQM HTML eras (classic 3.x–4.x and multi-build 6.x guides like Venti/Keqing/Raiden/Diluc), column-exact per-build artifact stats, zero web junk, full multi-weapon & `2+2` artifact set matching, 4-slot team parsing with separated rotation footnotes, filtered infographics/charts, Extended-only infographic cards, and zero-issue full-corpus auto-audit (`131` guides, `0` issues in `sync_data.py --verify`); redesigned Archive «Гайд KQM» tab (`KqmGuideContent.kt`, `KqmGuideFormatter.kt`) with multi-build switcher, visual TL;DR summary, section jump bar, localized slot cards, dual-icon `2+2` sets, multi-weapon grouped cards, 4-avatar clickable teams with Archive Back-stack tab restoration, and fullscreen pinch/double-tap zoomable lightbox; added `KqmGuideFormatterTest` including full bundled-seed deserialization & quality regression checks.
- **v1.0.7:** Added strict character weapon-type filtering in Planner weapon attachment (`PlannerWeaponFilter`, keeping all types for standalone Weapon goals); added live HoYoLAB daily check-in pending indicator in Plan TopBar and «Ещё» tile that clears on tap and resets at `04:00` of the selected server (`EU`/`Asia`/`NA`, persisted via DataStore); made app notifications clickable via immutable `PendingIntent` routing to the target tab; changed «Расчёт» to start cleanly without preselected Clorinde/weapon while preserving in-session state; replaced legacy artifact text field in Goal Editor with shared structured `✎ Статы` modal (`ArtifactStatsEditorModal`) and removed double-plus button labels; added dependency-free Paimon.moe `.xlsx` wish history importer (`PaimonXlsxParser` + `WishImportEngine.importFromXlsx`, all 5 banner sheets, `"Wish 2"` → `400`, deterministic 10-pull order, idempotent re-import, pity & Capturing Radiance recalculation, file picker + Android Share support); added unit tests (`PlannerWeaponFilterTest`, `PaimonXlsxParserTest`, HoYoLAB reset tests).

