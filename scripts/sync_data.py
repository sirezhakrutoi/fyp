#!/usr/bin/env python3
"""
FYP (ИНП) — Live Data Pipeline (sync_data.py)

Sources (all verified live HTTP 200):
  - Canonical Yatta API v2: https://gi.yatta.moe/api/v2/{ru|en}/...
  - Yatta UI assets: https://gi.yatta.moe/assets/UI/*.png & .../monster/*.png
  - Skowt hi-res assets: https://pack.skowt.cc/...
  - Optional Beta API: https://api.lunaris.moe/data/{version}/...
  - KQM Quick Guides: https://keqingmains.com/q/<slug>-quickguide/ (3-tier per-guide fallback)
  - Promo Codes API: https://hoyo-codes.seria.moe/codes?game=genshin
  - Curated Local Legends: data/local_legends.json

Outputs clean JSON dataset to --out-dir (default: data/generated) and optional seed copy (--seed-dir).
Pass --verify to run full automated contract & live asset verification (exits non-zero on failure).
"""

from __future__ import annotations

import argparse
import concurrent.futures
import datetime as dt
import difflib
import json
import os
import re
import shutil
import sys
import time
from pathlib import Path
from typing import Any

import requests
from bs4 import BeautifulSoup

ROOT_DIR = Path(__file__).resolve().parent.parent
CONFIG_PATH = ROOT_DIR / "data" / "config.json"
BETA_OVERRIDES_PATH = ROOT_DIR / "data" / "beta_overrides.json"
LOCAL_LEGENDS_PATH = ROOT_DIR / "data" / "local_legends.json"

YATTA_BASE = "https://gi.yatta.moe"
LUNARIS_BASE = "https://api.lunaris.moe"
PROMO_URL = "https://hoyo-codes.seria.moe/codes?game=genshin"
KQM_HOME = "https://keqingmains.com/"
USER_AGENT = "FYP-DataSync/1.0 (+https://github.com/sirezhakrutoi/fyp)"

SESSION = requests.Session()
SESSION.headers.update({"User-Agent": USER_AGENT, "Accept": "application/json, text/html"})

ELEMENT_MAP = {
    "Fire": "Pyro",
    "Water": "Hydro",
    "Wind": "Anemo",
    "Electric": "Electro",
    "Grass": "Dendro",
    "Ice": "Cryo",
    "Rock": "Geo",
    "Pyro": "Pyro",
    "Hydro": "Hydro",
    "Anemo": "Anemo",
    "Electro": "Electro",
    "Dendro": "Dendro",
    "Cryo": "Cryo",
    "Geo": "Geo",
    "None": "None",
    "Unknown": "None",
}

WEAPON_TYPE_MAP = {
    "WEAPON_SWORD_ONE_HAND": "Sword",
    "WEAPON_CLAYMORE": "Claymore",
    "WEAPON_POLE": "Polearm",
    "WEAPON_CATALYST": "Catalyst",
    "WEAPON_BOW": "Bow",
}

LOCALIZED_WEAPON_TYPE_MAP = {
    "sword": "Sword",
    "одноручное": "Sword",
    "одноручный меч": "Sword",
    "claymore": "Claymore",
    "двуручное": "Claymore",
    "двуручный меч": "Claymore",
    "polearm": "Polearm",
    "pole": "Polearm",
    "древковое": "Polearm",
    "копьё": "Polearm",
    "catalyst": "Catalyst",
    "катализатор": "Catalyst",
    "bow": "Bow",
    "стрелковое": "Bow",
    "лук": "Bow",
}


def resolve_weapon_type(*candidates: Any) -> str:
    """Resolve canonical weapon type from Yatta enum code or localized RU/EN label."""
    for raw in candidates:
        if not raw:
            continue
        s = str(raw).strip()
        if s in WEAPON_TYPE_MAP:
            return WEAPON_TYPE_MAP[s]
        sl = s.lower()
        if sl in LOCALIZED_WEAPON_TYPE_MAP:
            return LOCALIZED_WEAPON_TYPE_MAP[sl]
    return "Sword"


def smart_trim(text: str, max_len: int) -> str:
    """Trim text cleanly at sentence or word boundary without ever cutting mid-word."""
    s = (text or "").strip()
    if len(s) <= max_len:
        return s
    head = s[:max_len]
    # Prefer sentence end within the latter 45% of allowed length
    min_sent = int(max_len * 0.55)
    best_sent = max(head.rfind(". "), head.rfind("! "), head.rfind("? "), head.rfind(".\n"))
    if best_sent >= min_sent:
        return head[: best_sent + 1].strip()
    # Otherwise break at last whitespace boundary
    last_space = head.rfind(" ")
    if last_space > int(max_len * 0.4):
        return head[:last_space].rstrip(" ,;:-—–") + "…"
    return head.rstrip(" ,;:-—–") + "…"

PROP_NAMES_RU = {
    "FIGHT_PROP_BASE_HP": "Баз. HP",
    "FIGHT_PROP_HP_PERCENT": "HP%",
    "FIGHT_PROP_BASE_ATTACK": "Баз. АТК",
    "FIGHT_PROP_ATTACK_PERCENT": "АТК%",
    "FIGHT_PROP_BASE_DEFENSE": "Баз. защита",
    "FIGHT_PROP_DEFENSE_PERCENT": "Защита%",
    "FIGHT_PROP_CRITICAL": "Шанс крит. попадания",
    "FIGHT_PROP_CRITICAL_HURT": "Крит. урон",
    "FIGHT_PROP_CHARGE_EFFICIENCY": "Восст. энергии",
    "FIGHT_PROP_ELEMENT_MASTERY": "Мастерство стихий",
    "FIGHT_PROP_HEAL_ADD": "Бонус лечения",
    "FIGHT_PROP_PHYSICAL_ADD_HURT": "Бонус физ. урона",
    "FIGHT_PROP_FIRE_ADD_HURT": "Бонус Пиро урона",
    "FIGHT_PROP_WATER_ADD_HURT": "Бонус Гидро урона",
    "FIGHT_PROP_WIND_ADD_HURT": "Бонус Анемо урона",
    "FIGHT_PROP_ELEC_ADD_HURT": "Бонус Электро урона",
    "FIGHT_PROP_GRASS_ADD_HURT": "Бонус Дендро урона",
    "FIGHT_PROP_ICE_ADD_HURT": "Бонус Крио урона",
    "FIGHT_PROP_ROCK_ADD_HURT": "Бонус Гео урона",
}

PROP_NAMES_EN = {
    "FIGHT_PROP_BASE_HP": "Base HP",
    "FIGHT_PROP_HP_PERCENT": "HP%",
    "FIGHT_PROP_BASE_ATTACK": "Base ATK",
    "FIGHT_PROP_ATTACK_PERCENT": "ATK%",
    "FIGHT_PROP_BASE_DEFENSE": "Base DEF",
    "FIGHT_PROP_DEFENSE_PERCENT": "DEF%",
    "FIGHT_PROP_CRITICAL": "CRIT Rate",
    "FIGHT_PROP_CRITICAL_HURT": "CRIT DMG",
    "FIGHT_PROP_CHARGE_EFFICIENCY": "Energy Recharge",
    "FIGHT_PROP_ELEMENT_MASTERY": "Elemental Mastery",
    "FIGHT_PROP_HEAL_ADD": "Healing Bonus",
    "FIGHT_PROP_PHYSICAL_ADD_HURT": "Physical DMG Bonus",
    "FIGHT_PROP_FIRE_ADD_HURT": "Pyro DMG Bonus",
    "FIGHT_PROP_WATER_ADD_HURT": "Hydro DMG Bonus",
    "FIGHT_PROP_WIND_ADD_HURT": "Anemo DMG Bonus",
    "FIGHT_PROP_ELEC_ADD_HURT": "Electro DMG Bonus",
    "FIGHT_PROP_GRASS_ADD_HURT": "Dendro DMG Bonus",
    "FIGHT_PROP_ICE_ADD_HURT": "Cryo DMG Bonus",
    "FIGHT_PROP_ROCK_ADD_HURT": "Geo DMG Bonus",
}

PERCENT_PROPS = {
    "FIGHT_PROP_HP_PERCENT",
    "FIGHT_PROP_ATTACK_PERCENT",
    "FIGHT_PROP_DEFENSE_PERCENT",
    "FIGHT_PROP_CRITICAL",
    "FIGHT_PROP_CRITICAL_HURT",
    "FIGHT_PROP_CHARGE_EFFICIENCY",
    "FIGHT_PROP_HEAL_ADD",
    "FIGHT_PROP_PHYSICAL_ADD_HURT",
    "FIGHT_PROP_FIRE_ADD_HURT",
    "FIGHT_PROP_WATER_ADD_HURT",
    "FIGHT_PROP_WIND_ADD_HURT",
    "FIGHT_PROP_ELEC_ADD_HURT",
    "FIGHT_PROP_GRASS_ADD_HURT",
    "FIGHT_PROP_ICE_ADD_HURT",
    "FIGHT_PROP_ROCK_ADD_HURT",
}

DAY_INDEX = {
    "monday": 1,
    "tuesday": 2,
    "wednesday": 3,
    "thursday": 4,
    "friday": 5,
    "saturday": 6,
    "sunday": 7,
}


def fetch_json(url: str, retries: int = 3, timeout: int = 25) -> Any:
    last_err: Exception | None = None
    for attempt in range(retries):
        try:
            resp = SESSION.get(url, timeout=timeout)
            if resp.status_code == 200:
                return resp.json()
            if resp.status_code == 404:
                return None
            last_err = RuntimeError(f"HTTP {resp.status_code} for {url}")
        except Exception as exc:
            last_err = exc
        time.sleep(0.4 * (attempt + 1))
    raise RuntimeError(f"Failed to fetch {url}: {last_err}")


def fetch_text(url: str, retries: int = 2, timeout: int = 20) -> str | None:
    for attempt in range(retries):
        try:
            resp = SESSION.get(url, timeout=timeout)
            if resp.status_code == 200:
                return resp.text
            if resp.status_code == 404:
                return None
        except Exception:
            pass
        time.sleep(0.3 * (attempt + 1))
    return None


def clean_game_text(text: str | None, keep_color_slots: bool = False) -> str:
    """Strip Genshin markup cleanly while preserving official verbatim wording and newlines."""
    if not text:
        return ""
    s = str(text)
    # Remove leading hash used by localization placeholders
    if s.startswith("#"):
        s = s[1:]
    # Resolve gender placeholders: prefer masculine/neutral form cleanly (M#... / F#...)
    # e.g. #{F#Экипированная путешественница}{M#Экипированный путешественник}
    s = re.sub(r"\{F#[^}]*\}\{M#([^}]*)\}", r"\1", s)
    s = re.sub(r"\{M#([^}]*)\}\{F#[^}]*\}", r"\1", s)
    s = re.sub(r"\{[MF]#([^}]*)\}", r"\1", s)
    # Resolve layout placeholders like {LAYOUT_MOBILE#Tap}{LAYOUT_PC#Press}{LAYOUT_PS#Press}
    s = re.sub(r"\{LAYOUT_MOBILE#([^}]*)\}(?:\{LAYOUT_[^}]*\})*", r"\1", s)
    s = re.sub(r"\{LAYOUT_[^#]+#([^}]*)\}", r"\1", s)
    # Resolve LINK tags {LINK#N11130005}Term{/LINK} -> Term
    s = re.sub(r"\{LINK#[^}]*\}(.*?)\{/LINK\}", r"\1", s)
    s = s.replace("{/LINK}", "")
    # Normalize escaped newlines
    s = s.replace("\\n", "\n")
    # Remove italic / ruby / size tags
    s = re.sub(r"</?i>", "", s, flags=re.IGNORECASE)
    s = re.sub(r"</?b>", "", s, flags=re.IGNORECASE)
    s = re.sub(r"<size=[^>]*>|</size>", "", s, flags=re.IGNORECASE)
    if not keep_color_slots:
        s = re.sub(r"<color=[^>]*>|</color>", "", s, flags=re.IGNORECASE)
    # Strip any stray non-breaking spaces and excessive trailing spaces per line
    lines = [re.sub(r"[ \t]+", " ", ln).strip() for ln in s.split("\n")]
    out = "\n".join(lines)
    out = re.sub(r"\n{3,}", "\n\n", out).strip()
    return out


def to_good_key(en_name: str, char_id: str = "") -> str:
    """Convert English game name to canonical GOOD PascalCase alphanumeric key."""
    if char_id.startswith("10000005-") or char_id.startswith("10000007-"):
        elem = char_id.split("-", 1)[1].capitalize()
        return f"Traveler{elem}"
    cleaned = re.sub(r"[^A-Za-z0-9 ]+", "", en_name)
    parts = [p for p in cleaned.split() if p]
    return "".join(p[0].upper() + p[1:] if p else "" for p in parts)


def format_param(value: float, fmt: str) -> str:
    fmt = fmt.upper()
    if fmt == "F1P":
        return f"{value * 100:.1f}%"
    if fmt == "F2P":
        return f"{value * 100:.2f}%"
    if fmt == "P":
        return f"{round(value * 100)}%"
    if fmt == "F1":
        return f"{value:.1f}"
    if fmt == "F2":
        return f"{value:.2f}"
    if fmt == "I":
        return f"{round(value)}"
    if abs(value - round(value)) < 1e-6:
        return str(int(round(value)))
    return f"{value:.1f}"


def parse_talent_scalings(promote_entry: dict[str, Any] | None) -> list[dict[str, str]]:
    if not promote_entry:
        return []
    descriptions = promote_entry.get("description") or []
    params = promote_entry.get("params") or []
    rows: list[dict[str, str]] = []
    for raw in descriptions:
        if not raw or "|" not in raw:
            continue
        label, expr = raw.split("|", 1)
        label = clean_game_text(label)
        if not label:
            continue

        def _repl(m: re.Match[str]) -> str:
            idx = int(m.group(1)) - 1
            fmt = m.group(2) or "F1"
            if 0 <= idx < len(params):
                return format_param(float(params[idx]), fmt)
            return m.group(0)

        formatted = re.sub(r"\{param(\d+):([^}]+)\}", _repl, expr)
        formatted = clean_game_text(formatted)
        rows.append({"label": label, "value": formatted})
    return rows


def format_prop_value(prop_type: str, value: float) -> str:
    if prop_type in PERCENT_PROPS:
        return f"{value * 100:.1f}%"
    return str(int(round(value)))


def compute_char_stats90(detail: dict[str, Any], avatar_curve: dict[str, Any], lang: str) -> dict[str, Any]:
    upgrade = detail.get("upgrade") or {}
    props = upgrade.get("prop") or []
    promotes = upgrade.get("promote") or []
    curve90 = (avatar_curve.get("90") or {}).get("curveInfos") or {}
    totals: dict[str, float] = {}
    for p in props:
        pt = p.get("propType")
        init_val = float(p.get("initValue") or 0.0)
        ctype = p.get("type")
        mult = float(curve90.get(ctype, 1.0))
        if pt:
            totals[pt] = init_val * mult
    if promotes:
        max_prom = promotes[-1]
        for k, v in (max_prom.get("addProps") or {}).items():
            totals[k] = totals.get(k, 0.0) + float(v or 0.0)
    special = detail.get("specialProp") or ""
    prop_names = PROP_NAMES_RU if lang == "ru" else PROP_NAMES_EN
    asc_val = totals.get(special, 0.0)
    return {
        "hp": round(totals.get("FIGHT_PROP_BASE_HP", 0.0)),
        "atk": round(totals.get("FIGHT_PROP_BASE_ATTACK", 0.0)),
        "def": round(totals.get("FIGHT_PROP_BASE_DEFENSE", 0.0)),
        "ascensionStatName": prop_names.get(special, special),
        "ascensionStatValue": format_prop_value(special, asc_val) if special else "",
    }


def compute_weapon_stats90(detail: dict[str, Any], weapon_curve: dict[str, Any], lang: str) -> tuple[int, str, str]:
    upgrade = detail.get("upgrade") or {}
    props = upgrade.get("prop") or []
    promotes = upgrade.get("promote") or []
    curve90 = (weapon_curve.get("90") or {}).get("curveInfos") or {}
    totals: dict[str, float] = {}
    sub_prop = ""
    for p in props:
        pt = p.get("propType")
        if not pt:
            continue
        init_val = float(p.get("initValue") or 0.0)
        ctype = p.get("type")
        mult = float(curve90.get(ctype, 1.0))
        totals[pt] = init_val * mult
        if pt != "FIGHT_PROP_BASE_ATTACK":
            sub_prop = pt
    if promotes:
        max_prom = promotes[-1]
        for k, v in (max_prom.get("addProps") or {}).items():
            totals[k] = totals.get(k, 0.0) + float(v or 0.0)
    prop_names = PROP_NAMES_RU if lang == "ru" else PROP_NAMES_EN
    base_atk = int(round(totals.get("FIGHT_PROP_BASE_ATTACK", 0.0)))
    sub_name = prop_names.get(sub_prop, "") if sub_prop else ""
    sub_val = format_prop_value(sub_prop, totals.get(sub_prop, 0.0)) if sub_prop else ""
    return base_atk, sub_name, sub_val


def merge_weapon_r1_r5(raw_r1: str | None, raw_r5: str | None) -> tuple[str, str, str]:
    """
    Build clean R1, R5, and merged R1/R5 passive descriptions.
    Uses <color=#...> slot template equality check:
      - If templates match outside colored slots -> merge differing slot values as `v1/v5` (equal values not duplicated).
      - If structurally different (e.g. Exaiphanes Blade 11521) -> clean separate `R1: ...\\nR5: ...`.
    """
    if not raw_r1:
        return "", "", ""
    c1_slots = clean_game_text(raw_r1, keep_color_slots=True)
    c5_slots = clean_game_text(raw_r5, keep_color_slots=True) if raw_r5 else ""
    plain_r1 = clean_game_text(raw_r1, keep_color_slots=False)
    plain_r5 = clean_game_text(raw_r5, keep_color_slots=False) if raw_r5 else plain_r1

    if not raw_r5 or plain_r1 == plain_r5:
        return plain_r1, plain_r5, plain_r1

    slot_re = re.compile(r"<color=[^>]*>(.*?)</color>", re.IGNORECASE | re.DOTALL)
    vals1 = slot_re.findall(c1_slots)
    vals5 = slot_re.findall(c5_slots)
    tmpl1 = slot_re.sub("<<<SLOT>>>", c1_slots)
    tmpl5 = slot_re.sub("<<<SLOT>>>", c5_slots)

    if vals1 and len(vals1) == len(vals5) and tmpl1 == tmpl5:
        parts = tmpl1.split("<<<SLOT>>>")
        merged_pieces: list[str] = []
        for idx, prefix in enumerate(parts):
            merged_pieces.append(prefix)
            if idx < len(vals1):
                v1 = vals1[idx].strip()
                v5 = vals5[idx].strip()
                merged_pieces.append(v1 if v1 == v5 else f"{v1}/{v5}")
        merged = "".join(merged_pieces)
        return plain_r1, plain_r5, merged

    # Fallback: structurally distinct R1 vs R5 (e.g. 11521 Exaiphanes Blade)
    return plain_r1, plain_r5, f"R1: {plain_r1}\nR5: {plain_r5}"


def detect_constellation_extra_talent(
    char_id: str,
    c_index: int,
    c_obj: dict[str, Any],
    talents_by_name: dict[str, int],
    overrides: dict[str, Any],
) -> int | None:
    """
    Detect +3 talent index for C3/C5:
      1. Structured extraData.addTalentExtraLevel.talentIndex (1=Normal, 2=Skill, 9=Burst)
      2. <color=#FFD780FF>Skill Name</color> match against character's combat talents
      3. talentLevelOverrides in data/config.json
    """
    extra = c_obj.get("extraData") or {}
    if isinstance(extra, dict):
        add_lvl = extra.get("addTalentExtraLevel")
        if isinstance(add_lvl, dict) and add_lvl.get("talentIndex") is not None:
            try:
                return int(add_lvl["talentIndex"])
            except (TypeError, ValueError):
                pass
    desc = str(c_obj.get("description") or "")
    for match in re.findall(r"<color=#FFD780FF>(.*?)</color>", desc, flags=re.IGNORECASE):
        cleaned = clean_game_text(match).lower()
        if cleaned in talents_by_name:
            return talents_by_name[cleaned]
    char_ov = overrides.get(char_id) or {}
    key = f"c{c_index}"
    if key in char_ov:
        return int(char_ov[key])
    return None


def classify_material(mat_id: str, item: dict[str, Any], dungeon_days: dict[str, list[int]]) -> str:
    mtype = str(item.get("type") or "").lower()
    route = str(item.get("route") or "").lower()
    if mat_id == "202":
        return "currency"
    if mat_id == "104319":
        return "crown"
    if mat_id in ("104001", "104002", "104003"):
        return "exp"
    if mat_id in ("104011", "104012", "104013"):
        return "weapon_exp"
    if mat_id in dungeon_days:
        if "talent" in mtype or mat_id.startswith("1043"):
            return "book"
        return "weapon"
    if mat_id.startswith("1041"):
        return "gem"
    if mat_id.startswith("113"):
        # Weekly boss talent mats are rank 5, world boss ascension mats are rank 4
        return "weekly" if int(item.get("rank") or 0) >= 5 else "boss"
    if mat_id.startswith("1000") or mat_id.startswith("1012"):
        return "local"
    if mat_id.startswith("112"):
        return "common"
    if "local" in mtype or "specialty" in route:
        return "local"
    return "other"


def infer_craft_chains(materials: dict[str, dict[str, Any]]) -> None:
    """
    Assign craftFromId for standard 3:1 Genshin alchemy chains:
      - Talent books (1043xx): contiguous triplets rank 2 -> 3 -> 4
      - Weapon ascension mats (1140xx): contiguous quadruplets rank 2 -> 3 -> 4 -> 5
      - Elemental gems (1041xx): contiguous quadruplets rank 2 -> 3 -> 4 -> 5
      - Common drops (112xxx): contiguous triplets rank 1 -> 2 -> 3 (or 2 -> 3 -> 4)
    """
    numeric_ids = sorted(int(k) for k in materials.keys() if k.isdigit())
    id_set = set(numeric_ids)
    for num_id in numeric_ids:
        cur = materials[str(num_id)]
        cat = cur["category"]
        if cat not in ("book", "weapon", "gem", "common"):
            continue
        prev_id = num_id - 1
        if prev_id not in id_set:
            continue
        prev = materials[str(prev_id)]
        if prev["category"] != cat:
            continue
        if cur["rarity"] == prev["rarity"] + 1:
            # Verify same domain days for domain materials
            if cat in ("book", "weapon") and cur["days"] != prev["days"]:
                continue
            # Ensure gem family matches (e.g. 104101..104104 Brilliant Diamond, 104111..104114 Agnidus, etc.)
            if cat == "gem" and (num_id // 10) != (prev_id // 10):
                continue
            cur["craftFromId"] = str(prev_id)


def build_character_record(
    char_id: str,
    summary: dict[str, Any],
    en_summary: dict[str, Any],
    detail: dict[str, Any],
    avatar_curve: dict[str, Any],
    lang: str,
    config: dict[str, Any],
) -> dict[str, Any]:
    en_name = str(en_summary.get("name") or summary.get("name") or char_id)
    good_key = to_good_key(en_name, char_id)
    rarity = int(detail.get("rank") or summary.get("rank") or 4)
    element = ELEMENT_MAP.get(str(detail.get("element") or summary.get("element") or "None"), "None")
    weapon_type = WEAPON_TYPE_MAP.get(str(detail.get("weaponType") or summary.get("weaponType") or ""), "Sword")
    icon = str(detail.get("icon") or summary.get("icon") or "")

    # Ascension stages 1..6
    asc_costs: list[dict[str, Any]] = []
    for stage in (detail.get("upgrade") or {}).get("promote") or []:
        pl = int(stage.get("promoteLevel") or 0)
        if pl <= 0:
            continue
        items = {str(k): int(v) for k, v in (stage.get("costItems") or {}).items()}
        asc_costs.append(
            {
                "promoteLevel": pl,
                "unlockMaxLevel": int(stage.get("unlockMaxLevel") or 90),
                "mora": int(stage.get("coinCost") or 0),
                "items": items,
            }
        )

    # Talents & combat talent index mapping
    raw_talents = detail.get("talent") or {}
    talents_out: list[dict[str, Any]] = []
    talents_by_name: dict[str, int] = {}
    talent_costs: list[dict[str, Any]] = []

    sorted_tkeys = sorted(raw_talents.keys(), key=lambda x: int(x) if str(x).isdigit() else 999)
    combat_seen = 0
    for tk in sorted_tkeys:
        t = raw_talents[tk]
        if not isinstance(t, dict):
            continue
        ttype = t.get("type")
        name = clean_game_text(t.get("name"))
        desc = clean_game_text(t.get("description"))
        promote = t.get("promote") or {}
        if ttype in (0, 1) and promote:
            combat_seen += 1
            if combat_seen == 1:
                slot, t_idx = "normal", 1
            elif combat_seen == 2:
                slot, t_idx = "skill", 2
            else:
                slot, t_idx = "burst", 9
            talents_by_name[name.lower()] = t_idx
            # Extract shared talent upgrade cost table from first combat talent
            if not talent_costs:
                for lvl in range(2, 11):
                    pe = promote.get(str(lvl))
                    if pe:
                        talent_costs.append(
                            {
                                "level": lvl,
                                "mora": int(pe.get("coinCost") or 0),
                                "items": {str(k): int(v) for k, v in (pe.get("costItems") or {}).items()},
                            }
                        )
            scalings10 = parse_talent_scalings(promote.get("10"))
            scalings13 = parse_talent_scalings(promote.get("13"))
        elif ttype == 1 and not promote:
            slot, t_idx = "sprint", 0
            scalings10, scalings13 = [], []
        else:
            slot, t_idx = "passive", 0
            scalings10, scalings13 = [], []

        talents_out.append(
            {
                "slot": slot,
                "talentIndex": t_idx,
                "name": name,
                "description": desc,
                "icon": str(t.get("icon") or ""),
                "scalings10": scalings10,
                "scalings13": scalings13,
            }
        )

    # Constellations C1..C6
    raw_cons = detail.get("constellation") or {}
    sorted_ckeys = sorted(raw_cons.keys(), key=lambda x: int(x) if str(x).isdigit() else 999)
    cons_out: list[dict[str, Any]] = []
    overrides = config.get("talentLevelOverrides") or {}
    for pos, ck in enumerate(sorted_ckeys, start=1):
        c = raw_cons[ck]
        if not isinstance(c, dict):
            continue
        extra_idx = detect_constellation_extra_talent(char_id, pos, c, talents_by_name, overrides)
        cons_out.append(
            {
                "index": pos,
                "name": clean_game_text(c.get("name")),
                "description": clean_game_text(c.get("description")),
                "icon": str(c.get("icon") or ""),
                "extraTalentIndex": extra_idx,
            }
        )

    # Dictionary in-game tooltips (official verbatim!)
    dict_out: list[dict[str, str]] = []
    raw_dict = detail.get("dictionary")
    if isinstance(raw_dict, dict):
        effects = raw_dict.get("effectsInfo") or {}
        t_terms = set(raw_dict.get("talent") or [])
        c_terms = set(raw_dict.get("constellation") or [])
        seen_ids: set[str] = set()
        for tid in list(raw_dict.get("talent") or []) + list(raw_dict.get("constellation") or []) + list(effects.keys()):
            if tid in seen_ids or tid not in effects:
                continue
            seen_ids.add(tid)
            eff = effects[tid]
            if not isinstance(eff, dict):
                continue
            in_t = tid in t_terms
            in_c = tid in c_terms
            scope = "both" if (in_t and in_c) else ("talent" if in_t else ("constellation" if in_c else "both"))
            dict_out.append(
                {
                    "id": str(tid),
                    "name": clean_game_text(eff.get("name")),
                    "description": clean_game_text(eff.get("description")),
                    "scope": scope,
                }
            )

    fetter = detail.get("fetter") or {}
    title = clean_game_text(fetter.get("title")) if isinstance(fetter, dict) else ""
    region = str(detail.get("region") or summary.get("region") or "")

    return {
        "id": char_id,
        "goodKey": good_key,
        "name": clean_game_text(detail.get("name") or summary.get("name")),
        "title": title,
        "rarity": rarity,
        "element": element,
        "weaponType": weapon_type,
        "region": region,
        "icon": icon,
        "iconUrl": f"{YATTA_BASE}/assets/UI/{icon}.png" if icon else "",
        "beta": bool(summary.get("beta")),
        "hasBetaBuffs": False,
        "betaVersion": None,
        "isStandard": char_id in set(config.get("standard5StarIds") or []),
        "isTemperThyself": char_id in set(config.get("temperThyselfIds") or []),
        "isTraveler": char_id.startswith("10000005-") or char_id.startswith("10000007-"),
        "release": int(detail.get("release") or summary.get("release") or 0),
        "stats90": compute_char_stats90(detail, avatar_curve, lang),
        "ascensionCosts": asc_costs,
        "talentCosts": talent_costs,
        "talents": talents_out,
        "constellations": cons_out,
        "dictionary": dict_out,
        "betaTalents": [],
        "betaConstellations": [],
        "betaDictionary": [],
    }


def parse_lunaris_kit(
    char_id: str,
    detail: dict[str, Any],
    overrides: dict[str, Any],
) -> tuple[list[dict[str, Any]], list[dict[str, Any]], list[dict[str, Any]]]:
    """Parse complete verbatim kit (skills, passives, constellations, hyperlinks) from Lunaris char JSON."""
    talents_out: list[dict[str, Any]] = []
    talents_by_name: dict[str, int] = {}

    skills = detail.get("skills") or {}
    if isinstance(skills, dict):
        combat_spec = [
            ("normalattack", "normal", 1),
            ("elementalskill", "skill", 2),
            ("elementalburst", "burst", 9),
        ]
        for key, slot, t_idx in combat_spec:
            sk = skills.get(key)
            if not isinstance(sk, dict):
                continue
            name = clean_game_text(sk.get("name"))
            desc = clean_game_text(sk.get("description") or sk.get("desc"))
            if name:
                talents_by_name[name.lower()] = t_idx
            mults = sk.get("multipliers") or {}
            scalings10: list[dict[str, str]] = []
            scalings13: list[dict[str, str]] = []
            if isinstance(mults, dict):
                for mlabel, vals in mults.items():
                    lbl = clean_game_text(mlabel)
                    if not lbl or not isinstance(vals, list) or not vals:
                        continue
                    v10 = clean_game_text(vals[9] if len(vals) >= 10 else vals[-1])
                    v13 = clean_game_text(vals[12] if len(vals) >= 13 else vals[-1])
                    scalings10.append({"label": lbl, "value": v10})
                    scalings13.append({"label": lbl, "value": v13})
            talents_out.append(
                {
                    "slot": slot,
                    "talentIndex": t_idx,
                    "name": name,
                    "description": desc,
                    "icon": str(sk.get("icon") or ""),
                    "scalings10": scalings10,
                    "scalings13": scalings13,
                    "isBetaNew": False,
                }
            )
        # Alternate sprint if present
        alt_sprint = skills.get("sprint") or skills.get("alternatesprint")
        if isinstance(alt_sprint, dict) and alt_sprint.get("name"):
            talents_out.append(
                {
                    "slot": "sprint",
                    "talentIndex": 0,
                    "name": clean_game_text(alt_sprint.get("name")),
                    "description": clean_game_text(alt_sprint.get("description") or alt_sprint.get("desc")),
                    "icon": str(alt_sprint.get("icon") or ""),
                    "scalings10": [],
                    "scalings13": [],
                    "isBetaNew": False,
                }
            )

    passives = detail.get("passives") or {}
    if isinstance(passives, dict):
        def _pk_sort(k: str) -> tuple[int, str]:
            m = re.search(r"(\d+)", k)
            return (int(m.group(1)) if m else 99, k)

        for pk in sorted(passives.keys(), key=_pk_sort):
            p = passives[pk]
            if not isinstance(p, dict):
                continue
            pname = clean_game_text(p.get("name"))
            pdesc = clean_game_text(p.get("description") or p.get("desc"))
            if not pname and not pdesc:
                continue
            talents_out.append(
                {
                    "slot": "passive",
                    "talentIndex": 0,
                    "name": pname,
                    "description": pdesc,
                    "icon": str(p.get("icon") or ""),
                    "scalings10": [],
                    "scalings13": [],
                    "isBetaNew": False,
                }
            )

    cons_out: list[dict[str, Any]] = []
    cons = detail.get("constellations") or {}
    if isinstance(cons, dict):
        for pos in range(1, 7):
            c = cons.get(f"const{pos}") or cons.get(str(pos))
            if not isinstance(c, dict):
                continue
            extra_idx = detect_constellation_extra_talent(char_id, pos, c, talents_by_name, overrides)
            cons_out.append(
                {
                    "index": pos,
                    "name": clean_game_text(c.get("name")),
                    "description": clean_game_text(c.get("description") or c.get("desc")),
                    "icon": str(c.get("icon") or ""),
                    "extraTalentIndex": extra_idx,
                    "isBetaNew": False,
                }
            )

    dict_out: list[dict[str, Any]] = []
    seen_h: set[str] = set()
    for hl in detail.get("hyperlinks") or []:
        if not isinstance(hl, dict):
            continue
        hid = str(hl.get("id") or "")
        hname = clean_game_text(hl.get("name"))
        hdesc = clean_game_text(hl.get("description"))
        if not hname or not hdesc:
            continue
        dedup_k = hid or hname.lower()
        if dedup_k in seen_h:
            continue
        seen_h.add(dedup_k)
        dict_out.append(
            {
                "id": hid or dedup_k,
                "name": hname,
                "description": hdesc,
                "scope": "both",
                "isBetaNew": False,
            }
        )

    return talents_out, cons_out, dict_out


def build_lunaris_costs(detail: dict[str, Any]) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    """Expand Lunaris total ascension & leveling material pools into standard 6-stage ascension & Lv2..10 talent tables."""
    asc_costs: list[dict[str, Any]] = []
    asc = detail.get("ascension") or {}
    if isinstance(asc, dict):
        spec_ids = sorted((asc.get("speciality") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        gem_ids = sorted((asc.get("elemental") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        mon_ids = sorted((asc.get("worldmonster") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        boss_ids = sorted((asc.get("elitemonster") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        if spec_ids and len(gem_ids) >= 4 and len(mon_ids) >= 3:
            spec_id = spec_ids[0]
            boss_id = boss_ids[0] if boss_ids else None
            stage_specs = [
                (1, 40, 20000, gem_ids[0], 1, None, 0, spec_id, 3, mon_ids[0], 3),
                (2, 50, 40000, gem_ids[1], 3, boss_id, 2, spec_id, 10, mon_ids[0], 15),
                (3, 60, 60000, gem_ids[1], 6, boss_id, 4, spec_id, 20, mon_ids[1], 12),
                (4, 70, 80000, gem_ids[2], 3, boss_id, 8, spec_id, 30, mon_ids[1], 18),
                (5, 80, 100000, gem_ids[2], 6, boss_id, 12, spec_id, 45, mon_ids[2], 12),
                (6, 90, 120000, gem_ids[3], 6, boss_id, 20, spec_id, 60, mon_ids[2], 24),
            ]
            for pl, unlock, mora, gid, gc, bid, bc, sid, sc, mid, mc in stage_specs:
                items: dict[str, int] = {str(gid): gc, str(sid): sc, str(mid): mc}
                if bid and bc > 0:
                    items[str(bid)] = bc
                asc_costs.append({"promoteLevel": pl, "unlockMaxLevel": unlock, "mora": mora, "items": items})

    talent_costs: list[dict[str, Any]] = []
    lvl = (detail.get("skills") or {}).get("leveling") or {}
    if isinstance(lvl, dict):
        book_ids = sorted((lvl.get("books") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        mon_ids = sorted((lvl.get("worldmonster") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        wk_ids = sorted((lvl.get("weekly") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        crown_ids = sorted((lvl.get("crown") or {}).keys(), key=lambda x: int(x) if str(x).isdigit() else 0)
        if len(book_ids) >= 3 and len(mon_ids) >= 3:
            wk_id = wk_ids[0] if wk_ids else None
            crown_id = crown_ids[0] if crown_ids else "104319"
            lvl_specs = [
                (2, 12500, book_ids[0], 3, mon_ids[0], 6, 0, False),
                (3, 17500, book_ids[1], 2, mon_ids[1], 3, 0, False),
                (4, 25000, book_ids[1], 4, mon_ids[1], 4, 0, False),
                (5, 30000, book_ids[1], 6, mon_ids[1], 6, 0, False),
                (6, 37500, book_ids[1], 9, mon_ids[1], 9, 0, False),
                (7, 120000, book_ids[2], 4, mon_ids[2], 4, 1, False),
                (8, 260000, book_ids[2], 6, mon_ids[2], 6, 1, False),
                (9, 450000, book_ids[2], 12, mon_ids[2], 9, 2, False),
                (10, 700000, book_ids[2], 16, mon_ids[2], 12, 2, True),
            ]
            for lv, mora, bk, bc, mi, mc, wc, has_crown in lvl_specs:
                items = {str(bk): bc, str(mi): mc}
                if wk_id and wc > 0:
                    items[str(wk_id)] = wc
                if has_crown and crown_id:
                    items[str(crown_id)] = 1
                talent_costs.append({"level": lv, "mora": mora, "items": items})

    return asc_costs, talent_costs


def is_meaningful_beta_change(old_text: str, new_text: str, old_scalings: list[dict[str, str]] | None = None, new_scalings: list[dict[str, str]] | None = None) -> bool:
    """
    True iff a live -> beta entry represents a real gameplay buff/mechanic change,
    filtering out minor wording tweaks (like punctuation/typo edits).
    """
    if old_scalings is not None and new_scalings is not None:
        old_vals = [r.get("value", "") for r in old_scalings]
        new_vals = [r.get("value", "") for r in new_scalings]
        if old_vals != new_vals:
            return True
    norm_old = re.sub(r"\s+", " ", (old_text or "").strip())
    norm_new = re.sub(r"\s+", " ", (new_text or "").strip())
    if norm_old == norm_new:
        return False
    if not norm_old and norm_new:
        return True
    nums_old = re.findall(r"\d+(?:\.\d+)?%?", norm_old)
    nums_new = re.findall(r"\d+(?:\.\d+)?%?", norm_new)
    if nums_old != nums_new:
        return True
    if abs(len(norm_new) - len(norm_old)) >= 25:
        return True
    ratio = difflib.SequenceMatcher(None, norm_old, norm_new).ratio()
    return ratio < 0.93


def find_lunaris_live_version(versions: list[str], beta_ver: str) -> str | None:
    """Select the latest live '.0' version immediately preceding beta_ver."""
    for v in versions:
        if v == beta_ver:
            continue
        if v.endswith(".0"):
            return v
    return None


def compute_beta_buff_overlay(
    base_char: dict[str, Any],
    live_detail: dict[str, Any],
    beta_detail: dict[str, Any],
    overrides: dict[str, Any],
    beta_version: str,
) -> bool:
    """
    Compare Lunaris live vs beta JSON for an existing character.
    If real gameplay changes exist, populate betaTalents / betaConstellations / betaDictionary
    (preserving Yatta base text for unchanged items and marking ONLY changed/new items with isBetaNew=True).
    Returns True if meaningful beta buffs were attached.
    """
    cid = base_char["id"]
    live_t, live_c, live_d = parse_lunaris_kit(cid, live_detail, overrides)
    beta_t, beta_c, beta_d = parse_lunaris_kit(cid, beta_detail, overrides)

    any_change = False

    # 1. Talents (match combat by talentIndex, passives by index position or name)
    live_combat = {t["talentIndex"]: t for t in live_t if t["talentIndex"] in (1, 2, 9)}
    beta_combat = {t["talentIndex"]: t for t in beta_t if t["talentIndex"] in (1, 2, 9)}
    live_passives = [t for t in live_t if t["slot"] == "passive"]
    beta_passives = [t for t in beta_t if t["slot"] == "passive"]

    changed_combat_idxs: set[int] = set()
    for idx in (1, 2, 9):
        lt = live_combat.get(idx)
        bt = beta_combat.get(idx)
        if bt and (not lt or is_meaningful_beta_change(lt["description"], bt["description"], lt["scalings10"], bt["scalings10"])):
            changed_combat_idxs.add(idx)
            any_change = True

    changed_passive_pos: set[int] = set()
    for pos, bp in enumerate(beta_passives):
        lp = live_passives[pos] if pos < len(live_passives) else None
        if lp is None or is_meaningful_beta_change(lp["description"], bp["description"]):
            changed_passive_pos.add(pos)
            any_change = True

    # 2. Constellations C1..C6
    live_c_map = {c["index"]: c for c in live_c}
    beta_c_map = {c["index"]: c for c in beta_c}
    changed_c_idxs: set[int] = set()
    for idx in range(1, 7):
        lc = live_c_map.get(idx)
        bc = beta_c_map.get(idx)
        if bc and (not lc or is_meaningful_beta_change(lc["description"], bc["description"])):
            changed_c_idxs.add(idx)
            any_change = True

    # 3. Hyperlinks / Dictionary terms
    live_d_by_id = {d["id"]: d for d in live_d}
    live_d_by_name = {d["name"].lower(): d for d in live_d}
    new_or_changed_dict: list[dict[str, Any]] = []
    for bd in beta_d:
        ld = live_d_by_id.get(bd["id"]) or live_d_by_name.get(bd["name"].lower())
        if ld is None or is_meaningful_beta_change(ld["description"], bd["description"]):
            new_or_changed_dict.append({**bd, "isBetaNew": True})
            any_change = True

    if not any_change:
        return False

    # Construct merged betaTalents keeping Yatta base text for unchanged entries
    merged_talents: list[dict[str, Any]] = []
    base_passives = [t for t in base_char["talents"] if t["slot"] == "passive"]
    for t in base_char["talents"]:
        if t["talentIndex"] in changed_combat_idxs and t["talentIndex"] in beta_combat:
            bt = dict(beta_combat[t["talentIndex"]])
            bt["isBetaNew"] = True
            if not bt["icon"]:
                bt["icon"] = t.get("icon", "")
            merged_talents.append(bt)
        elif t["slot"] != "passive":
            merged_talents.append({**t, "isBetaNew": False})

    # Re-append passives in order (keeping unchanged Yatta base passive, updating/appending beta passives)
    for pos, bp in enumerate(beta_passives):
        if pos in changed_passive_pos:
            entry = dict(bp)
            entry["isBetaNew"] = True
            if pos < len(base_passives) and not entry["icon"]:
                entry["icon"] = base_passives[pos].get("icon", "")
            merged_talents.append(entry)
        elif pos < len(base_passives):
            merged_talents.append({**base_passives[pos], "isBetaNew": False})
        else:
            merged_talents.append({**bp, "isBetaNew": False})

    # Construct merged betaConstellations
    merged_cons: list[dict[str, Any]] = []
    for c in base_char["constellations"]:
        idx = c["index"]
        if idx in changed_c_idxs and idx in beta_c_map:
            bc = dict(beta_c_map[idx])
            bc["isBetaNew"] = True
            if bc.get("extraTalentIndex") is None:
                bc["extraTalentIndex"] = c.get("extraTalentIndex")
            if not bc["icon"]:
                bc["icon"] = c.get("icon", "")
            merged_cons.append(bc)
        else:
            merged_cons.append({**c, "isBetaNew": False})

    # Construct merged betaDictionary
    merged_dict = [{**d, "isBetaNew": False} for d in base_char["dictionary"]]
    existing_d_names = {d["name"].lower() for d in merged_dict}
    for nd in new_or_changed_dict:
        if nd["name"].lower() in existing_d_names:
            merged_dict = [nd if d["name"].lower() == nd["name"].lower() else d for d in merged_dict]
        else:
            merged_dict.append(nd)
            existing_d_names.add(nd["name"].lower())

    base_char["hasBetaBuffs"] = True
    base_char["betaVersion"] = beta_version
    base_char["betaTalents"] = merged_talents
    base_char["betaConstellations"] = merged_cons
    base_char["betaDictionary"] = merged_dict
    return True


def build_lunaris_beta_character(
    char_id: str,
    cl_item: dict[str, Any],
    detail: dict[str, Any],
    lang: str,
    config: dict[str, Any],
    beta_version: str,
) -> dict[str, Any]:
    info = detail.get("info") or {}
    en_name = str(cl_item.get("enName") or info.get("name") or char_id)
    name = clean_game_text(info.get("name") or (cl_item.get("ruName") if lang == "ru" else en_name))
    rarity = 5 if str(cl_item.get("qualityType") or info.get("rarity") or "").endswith("ORANGE") else 4
    element = ELEMENT_MAP.get(str(cl_item.get("element") or info.get("element") or "None"), "None")
    weapon_type = resolve_weapon_type(cl_item.get("weaponType"), info.get("weapon"), info.get("weaponType"))

    icons = detail.get("icons") or {}
    forward_icon = str(icons.get("forward") or "")
    card_img = str(cl_item.get("CardImg") or "")
    icon = forward_icon or (card_img.replace("UI_Gacha_", "UI_") if card_img else "")
    icon_url = f"{LUNARIS_BASE}/data/assets/avataricon/{forward_icon}.webp" if forward_icon else (
        f"{YATTA_BASE}/assets/UI/{icon}.png" if icon else ""
    )

    asc = cl_item.get("ascensionStats") or {}
    asc_stat_name = ""
    asc_stat_val = ""
    for k, v in asc.items():
        if k not in ("hp", "atk", "def"):
            asc_stat_name = k
            asc_stat_val = f"{v}%" if "%" in k else str(v)
            break

    overrides = config.get("talentLevelOverrides") or {}
    talents_out, cons_out, dict_out = parse_lunaris_kit(char_id, detail, overrides)
    asc_costs, talent_costs = build_lunaris_costs(detail)

    return {
        "id": char_id,
        "goodKey": to_good_key(en_name, char_id),
        "name": name,
        "title": clean_game_text(info.get("title")) or ("Beta" if lang == "en" else "Бета"),
        "rarity": rarity,
        "element": element,
        "weaponType": weapon_type,
        "region": clean_game_text(info.get("region") or info.get("native") or ""),
        "icon": icon,
        "iconUrl": icon_url,
        "beta": True,
        "hasBetaBuffs": False,
        "betaVersion": beta_version,
        "isStandard": False,
        "isTemperThyself": False,
        "isTraveler": False,
        "release": 0,
        "stats90": {
            "hp": int(round(float(asc.get("hp") or 0))),
            "atk": int(round(float(asc.get("atk") or 0))),
            "def": int(round(float(asc.get("def") or 0))),
            "ascensionStatName": asc_stat_name,
            "ascensionStatValue": asc_stat_val,
        },
        "ascensionCosts": asc_costs,
        "talentCosts": talent_costs,
        "talents": talents_out,
        "constellations": cons_out,
        "dictionary": dict_out,
        "betaTalents": [],
        "betaConstellations": [],
        "betaDictionary": [],
    }


def build_weapon_record(
    w_id: str,
    summary: dict[str, Any],
    en_summary: dict[str, Any],
    detail: dict[str, Any],
    weapon_curve: dict[str, Any],
    lang: str,
    config: dict[str, Any],
) -> dict[str, Any]:
    en_name = str(en_summary.get("name") or summary.get("name") or w_id)
    rarity = int(detail.get("rank") or summary.get("rank") or 3)
    # Summary holds canonical WEAPON_BOW / WEAPON_SWORD_ONE_HAND; detail holds localized RU/EN string!
    w_type = resolve_weapon_type(summary.get("type"), en_summary.get("type"), detail.get("type"))
    icon = str(detail.get("icon") or summary.get("icon") or "")
    base_atk, sub_name, sub_val = compute_weapon_stats90(detail, weapon_curve, lang)

    passive_name = ""
    raw_r1 = ""
    raw_r5 = ""
    affix = detail.get("affix")
    if isinstance(affix, dict) and affix:
        first_affix = next(iter(affix.values()))
        if isinstance(first_affix, dict):
            passive_name = clean_game_text(first_affix.get("name"))
            upg = first_affix.get("upgrade") or {}
            if isinstance(upg, dict):
                raw_r1 = upg.get("0") or ""
                raw_r5 = upg.get("4") or raw_r1

    p_r1, p_r5, p_r1r5 = merge_weapon_r1_r5(raw_r1, raw_r5)
    override = (config.get("weaponAffixOverrides") or {}).get(w_id)
    if isinstance(override, dict) and lang in override:
        p_r1r5 = str(override[lang])

    asc_costs: list[dict[str, Any]] = []
    for stage in (detail.get("upgrade") or {}).get("promote") or []:
        pl = int(stage.get("promoteLevel") or 0)
        if pl <= 0:
            continue
        items = {str(k): int(v) for k, v in (stage.get("costItems") or {}).items()}
        asc_costs.append(
            {
                "promoteLevel": pl,
                "unlockMaxLevel": int(stage.get("unlockMaxLevel") or 90),
                "mora": int(stage.get("coinCost") or 0),
                "items": items,
            }
        )

    return {
        "id": w_id,
        "goodKey": to_good_key(en_name),
        "name": clean_game_text(detail.get("name") or summary.get("name")),
        "rarity": rarity,
        "weaponType": w_type,
        "icon": icon,
        "iconUrl": f"{YATTA_BASE}/assets/UI/{icon}.png" if icon else "",
        "beta": bool(summary.get("beta")),
        "isStandard": w_id in set(config.get("standard5StarWeaponIds") or []),
        "baseAtk90": base_atk,
        "subStatName": sub_name,
        "subStatValue90": sub_val,
        "passiveName": passive_name,
        "passiveR1": p_r1,
        "passiveR5": p_r5,
        "passiveR1R5": p_r1r5,
        "ascensionCosts": asc_costs,
    }


KQM_GLOSSARY_LINE_RE = re.compile(
    r"^(?:[A-Za-z0-9()/\[\]+ ~,]{1,18})\s*=\s*(?:Normal|Charged|Plung|Tap|Hold|Elemental|Burst|Skill|Dash|Jump|Cancel|Aimed|Swap|Attack|Combo|Optional|Repeat)",
    re.IGNORECASE,
)

KQM_ARTIFACT_ABBREVS: dict[str, str] = {
    "vv": "Viridescent Venerer",
    "eosf": "Emblem of Severed Fate",
    "gd": "Gilded Dreams",
    "dw": "Deepwood Memories",
    "dm": "Deepwood Memories",
    "gt": "Golden Troupe",
    "mh": "Marechaussee Hunter",
    "cw": "Crimson Witch of Flames",
    "cwof": "Crimson Witch of Flames",
    "tf": "Thundering Fury",
    "no": "Noblesse Oblige",
    "totm": "Tenacity of the Millelith",
    "tom": "Tenacity of the Millelith",
    "bs": "Blizzard Strayer",
    "hod": "Heart of Depth",
    "fopl": "Flower of Paradise Lost",
    "scroll": "Scroll of the Hero of Cinder City",
    "cinder city": "Scroll of the Hero of Cinder City",
    "oc": "Obsidian Codex",
    "obsidian": "Obsidian Codex",
    "dds": "Disenchantment in Deep Shadow",
    "disenchantment in deep shadows": "Disenchantment in Deep Shadow",
    "ohc": "Ocean-Hued Clam",
    "sodp": "Song of Days Past",
    "nd": "Nymph's Dream",
    "fohw": "Fragment of Harmonic Whimsy",
    "whimsy": "Fragment of Harmonic Whimsy",
    "ur": "Unfinished Reverie",
    "ap": "Archaic Petra",
    "wt": "Wanderer's Troupe",
    "gf": "Gladiator's Finale",
    "glad": "Gladiator's Finale",
    "sr": "Shimenawa's Reminiscence",
    "shim": "Shimenawa's Reminiscence",
    "lw": "Lavawalker",
    "ts": "Thundersoother",
    "mb": "Maiden Beloved",
    "hood": "Husk of Opulent Dreams",
    "husk": "Husk of Opulent Dreams",
    "vh": "Vermillion Hereafter",
    "dpc": "Desert Pavilion Chronicle",
    "vg": "Vourukasha's Glow",
    "nw": "Nighttime Whispers in the Echoing Woods",
    "instructor": "Instructor",
    "exile": "The Exile",
}


def _norm_match(s: str) -> str:
    s = (s or "").replace("’", "'").replace("‘", "'").replace("“", '"').replace("”", '"')
    s = re.sub(r"[^a-z0-9']+", " ", s.lower()).strip()
    return s


def _is_glossary_line(line: str) -> bool:
    s = line.strip()
    if not s:
        return True
    if KQM_GLOSSARY_LINE_RE.match(s):
        return True
    if re.match(r"^[A-Z0-9()/\[\]+ ]{1,8}\s*=\s*.{2,45}$", s):
        return True
    return False


def build_kqm_matchers(
    weapons_en: list[dict[str, Any]],
    artifacts_out: list[dict[str, Any]],
) -> tuple[dict[str, list[tuple[str, str]]], list[tuple[str, str]], dict[str, str]]:
    """Build fast longest-name-first lookup tables for KQM -> dataset weapon & artifact ID matching."""
    weapons_by_type: dict[str, list[tuple[str, str]]] = {}
    for w in weapons_en:
        if int(w.get("rarity") or 0) < 3:
            continue
        wtype = str(w.get("weaponType") or "Sword")
        norm = _norm_match(str(w.get("name") or ""))
        if len(norm) >= 4:
            weapons_by_type.setdefault(wtype, []).append((norm, str(w["id"])))
    for wtype in weapons_by_type:
        weapons_by_type[wtype].sort(key=lambda x: len(x[0]), reverse=True)

    art_entries: list[tuple[str, str]] = []
    art_by_norm: dict[str, str] = {}
    for a in artifacts_out:
        norm = _norm_match(str(a.get("nameEn") or ""))
        if len(norm) >= 4:
            art_entries.append((norm, str(a["id"])))
            art_by_norm[norm] = str(a["id"])
    art_entries.sort(key=lambda x: len(x[0]), reverse=True)

    abbrev_to_id: dict[str, str] = {}
    for abbr, full_en in KQM_ARTIFACT_ABBREVS.items():
        aid = art_by_norm.get(_norm_match(full_en))
        if aid:
            abbrev_to_id[abbr] = aid

    return weapons_by_type, art_entries, abbrev_to_id


def match_weapon_ids(text: str, char_weapon_type: str, weapons_by_type: dict[str, list[tuple[str, str]]]) -> list[str]:
    norm = f" {_norm_match(text)} "
    found: list[str] = []
    candidates = weapons_by_type.get(char_weapon_type) or []
    # Check common abbreviations first
    abbr_aliases = {
        "Sword": {"pjc": "primordial jade cutter", "hod": "harbinger of dawn", "mistsplitter": "mistsplitter reforged", "festering": "festering desire"},
        "Claymore": {"wgs": "wolf's gravestone", "ss": "serpent spine", "redhorn": "redhorn stonethresher"},
        "Polearm": {"pjws": "primordial jade winged spear", "homa": "staff of homa", "dbane": "dragon's bane", "fav lance": "favonius lance"},
        "Catalyst": {"ttds": "thrilling tales of dragon slayers", "widsith": "the widsith", "pamber": "prototype amber", "proto amber": "prototype amber"},
        "Bow": {"aqua": "aqua simulacra", "polar star": "polar star", "stringless": "the stringless", "fav warbow": "favonius warbow"},
    }
    by_norm = {n: wid for n, wid in candidates}
    for n, wid in candidates:
        if f" {n} " in norm and wid not in found:
            found.append(wid)
    for abbr, full_n in (abbr_aliases.get(char_weapon_type) or {}).items():
        if re.search(rf"\b{re.escape(abbr)}\b", norm):
            wid = by_norm.get(_norm_match(full_n))
            if wid and wid not in found:
                found.append(wid)
    return found


def match_artifact_ids(text: str, art_entries: list[tuple[str, str]], abbrev_to_id: dict[str, str]) -> list[str]:
    norm = f" {_norm_match(text)} "
    found: list[str] = []
    for n, aid in art_entries:
        if f" {n} " in norm and aid not in found:
            found.append(aid)
    for abbr, aid in abbrev_to_id.items():
        if re.search(rf"\b{re.escape(abbr)}\b", norm) and aid not in found:
            found.append(aid)
    return found


def _clean_kqm_text(s: str) -> str:
    txt = re.sub(r"\s+", " ", (s or "").replace("\u00a0", " ")).strip()
    txt = re.sub(r"\s+([,.;:!?])", r"\1", txt)
    return txt


def parse_kqm_guide(
    char_id: str,
    slug: str,
    url: str,
    char_weapon_type: str = "",
    weapons_by_type: dict[str, list[tuple[str, str]]] | None = None,
    art_entries: list[tuple[str, str]] | None = None,
    abbrev_to_id: dict[str, str] | None = None,
) -> dict[str, Any]:
    """
    Parse one KeqingMains Quick Guide cleanly:
      - Strips combo glossary / talent-description accordions so notation never leaks into Teams
      - Captures h1..h4, tabbed Constellations, tables, <figcaption> Example Teams, <p class="rot"> rotations
      - Word-safe trimming only (never cuts mid-word!)
      - Extracts structured recommendedWeaponIds & recommendedArtifactSetIds matched against dataset
      - 3-tier per-guide fallback (never crashes sync_data.py)
    """
    base_fallback = {
        "characterId": char_id,
        "slug": slug,
        "url": url,
        "title": f"{slug.replace('-', ' ').title()} Quick Guide",
        "updatedVersion": None,
        "fallbackTier": 3,
        "infographicUrl": None,
        "pros": [],
        "cons": [],
        "talentPriority": "",
        "erRequirements": "",
        "artifactStats": "",
        "artifactSets": [],
        "weapons": [],
        "teams": [],
        "combos": "",
        "playstyles": [],
        "constellationsList": [],
        "combosList": [],
        "erItems": [],
        "mainStatsSlots": {},
        "substatsPriority": "",
        "artifactSetItems": [],
        "weaponItems": [],
        "teamItems": [],
        "recommendedWeaponIds": [],
        "recommendedArtifactSetIds": [],
        "extraSections": [],
        "rawSections": [],
    }
    try:
        html = fetch_text(url, retries=2, timeout=20)
        if not html:
            return base_fallback
        soup = BeautifulSoup(html, "lxml")
        article = soup.select_one("article") or soup.select_one("main") or soup.body
        if not article:
            return base_fallback

        # Grab version & title before decomposing noise
        h1_first = article.select_one("h1")
        title = _clean_kqm_text(h1_first.get_text(" ", strip=True)) if h1_first else base_fallback["title"]
        top_text = _clean_kqm_text(article.get_text(" ", strip=True))[:1000]
        ver_match = re.search(r"(?:Updated for|Version)\s+([0-9]+\.[0-9]+|Luna\s+[IVX]+)", top_text, re.IGNORECASE)
        updated_ver = ver_match.group(1) if ver_match else None

        # Infographic image if present
        info_url = None
        for img in article.select("img"):
            src = img.get("data-src") or img.get("src") or ""
            alt = (img.get("alt") or "").lower()
            if "infographic" in src.lower() or "infographic" in alt or "quick-guide" in src.lower():
                if src.startswith("http"):
                    info_url = src
                    break

        # Decompose noise blocks: scripts, styles, TOC, glossary & verbatim talent/constellation description accordions
        for bad in article.select("script, style, nav, .ez-toc-container, .kqm-toc, .wp-block-ub-table-of-contents"):
            bad.decompose()

        for tog in list(article.select(".wp-block-ub-content-toggle, .wp-block-ub-content-toggle-accordion")):
            title_el = tog.select_one(".wp-block-ub-content-toggle-accordion-title-wrap, .wp-block-ub-content-toggle-accordion-title")
            t_low = _clean_kqm_text(title_el.get_text(" ", strip=True)).lower() if title_el else ""
            body_txt = tog.get_text("\n", strip=True)
            glossary_hits = sum(1 for ln in body_txt.splitlines() if _is_glossary_line(ln))
            if (
                any(k in t_low for k in ("glossary", "notation", "legend", "abbreviation", "talent description", "constellation description", "ascension", "changelog", "credits"))
                or glossary_hits >= 2
            ):
                tog.decompose()

        # Extract tabbed Constellations block cleanly BEFORE linear traversal
        constellations_list: list[dict[str, Any]] = []
        for tab_block in list(article.select(".wp-block-ub-tabbed-content")):
            tab_titles = [_clean_kqm_text(t.get_text(" ", strip=True)) for t in tab_block.select(".wp-block-ub-tabbed-content-tab-title-wrap")]
            tab_contents = tab_block.select(".wp-block-ub-tabbed-content-tab-content-wrap")
            is_cons = any("constellation" in tt.lower() or re.match(r"^c[1-6]\b", tt.lower()) for tt in tab_titles)
            if is_cons and tab_titles and tab_contents:
                for tt, tc in zip(tab_titles, tab_contents):
                    # Drop any remaining nested toggles inside tab content
                    for nt in tc.select(".wp-block-ub-content-toggle"):
                        nt.decompose()
                    paras = [_clean_kqm_text(p.get_text(" ", strip=True)) for p in tc.find_all(["p", "li"]) if _clean_kqm_text(p.get_text(" ", strip=True))]
                    body = "\n".join(dict.fromkeys(paras))
                    if body:
                        constellations_list.append({
                            "title": re.sub(r"\s+", " ", tt),
                            "details": smart_trim(body, 900),
                            "tag": "",
                            "rotation": "",
                            "matchedId": None,
                        })
                tab_block.decompose()
            else:
                # Talent Overview tabbed block — also strip so verbatim descriptions don't flood prose
                prev_h = tab_block.find_previous(["h1", "h2", "h3"])
                if prev_h and "talent overview" in prev_h.get_text(" ", strip=True).lower():
                    tab_block.decompose()

        # Linear structured walk over headings, tables, figures, rotations, paragraphs, and lists
        pros: list[str] = []
        cons: list[str] = []
        playstyles: list[dict[str, Any]] = []
        talent_prio_parts: list[str] = []
        combos_list: list[dict[str, Any]] = []
        er_items: list[dict[str, Any]] = []
        er_notes: list[str] = []
        main_stats_slots: dict[str, str] = {}
        substats_parts: list[str] = []
        artifact_set_items: list[dict[str, Any]] = []
        weapon_items: list[dict[str, Any]] = []
        team_items: list[dict[str, Any]] = []
        extra_sections: list[dict[str, str]] = []
        raw_sections: list[dict[str, str]] = []

        rec_weapon_ids: list[str] = []
        rec_artifact_ids: list[str] = []

        cur_h1 = ""
        cur_h2 = ""
        cur_h3 = ""
        cur_h4 = ""
        cur_playstyle: dict[str, Any] | None = None
        last_team_item: dict[str, Any] | None = None
        extra_buffers: dict[str, list[str]] = {}
        extra_order: list[str] = []
        raw_buffers: dict[str, list[str]] = {}
        raw_order: list[str] = []

        def _active_heading() -> str:
            return cur_h4 or cur_h3 or cur_h2 or cur_h1 or "Overview"

        def _append_extra(h: str, text: str) -> None:
            if not text or _is_glossary_line(text):
                return
            if h not in extra_buffers:
                extra_buffers[h] = []
                extra_order.append(h)
            if text not in extra_buffers[h]:
                extra_buffers[h].append(text)

        def _append_raw(h: str, text: str) -> None:
            if not text or _is_glossary_line(text):
                return
            if h not in raw_buffers:
                raw_buffers[h] = []
                raw_order.append(h)
            if text not in raw_buffers[h]:
                raw_buffers[h].append(text)

        def _section_mode() -> str:
            h1l, h2l, h3l, h4l = cur_h1.lower(), cur_h2.lower(), cur_h3.lower(), cur_h4.lower()
            if h1l in ("infographic", "credits", "table of contents") or h2l in ("infographic", "credits", "table of contents"):
                return "skip"
            if h2l == "pros":
                return "pros"
            if h2l == "cons":
                return "cons"
            if "playstyle" in h2l:
                return "playstyles"
            if "talent priority" in h3l or ("level" in h3l and "talent" in h3l) or "talent priority" in h2l:
                return "talent_priority"
            if "c1 vs" in h3l or "constellation vs" in h3l or "signature vs" in h3l or "new content" in h1l or "new content" in h2l:
                return "extra"
            if "constellation" in h2l:
                return "constellations"
            if any(k in h2l for k in ("combo", "mechanic", "rotation")) or "cancel" in h4l or "cancel" in h3l:
                return "combos"
            if "er requirement" in h2l or "energy recharge" in h2l:
                return "er"
            if "artifact stats" in h2l or "main stats" in h2l:
                return "artifact_stats"
            if "artifact sets" in h2l or "artifact set" in h2l:
                return "artifact_sets"
            if "weapon" in h1l or "weapon" in h2l:
                return "weapons"
            if "team" in h1l or "team" in h2l or "team" in h3l or "archetype" in h2l:
                if "limited roster" in h3l or "notable teammate" in h3l or "notable teammate" in h2l:
                    return "teammates_note"
                return "teams"
            if "notable teammate" in h2l or "notable teammate" in h3l:
                return "teammates_note"
            if h3l or h4l or h2l:
                return "extra"
            return "skip"

        for elem in article.find_all(["h1", "h2", "h3", "h4", "table", "figure", "p", "li"]):
            if elem.name == "h1":
                t = _clean_kqm_text(elem.get_text(" ", strip=True))
                if t == title:
                    continue
                cur_h1, cur_h2, cur_h3, cur_h4 = t, "", "", ""
                cur_playstyle = None
                last_team_item = None
                continue
            if elem.name == "h2":
                cur_h2 = _clean_kqm_text(elem.get_text(" ", strip=True))
                cur_h3, cur_h4 = "", ""
                cur_playstyle = None
                last_team_item = None
                continue
            if elem.name == "h3":
                cur_h3 = _clean_kqm_text(elem.get_text(" ", strip=True))
                cur_h4 = ""
                if _section_mode() == "playstyles" and cur_h3:
                    cur_playstyle = {"title": cur_h3, "details": "", "tag": "", "rotation": "", "matchedId": None}
                    playstyles.append(cur_playstyle)
                last_team_item = None
                continue
            if elem.name == "h4":
                cur_h4 = _clean_kqm_text(elem.get_text(" ", strip=True))
                if _section_mode() == "playstyles" and cur_h4:
                    cur_playstyle = {"title": cur_h4, "details": "", "tag": "", "rotation": "", "matchedId": None}
                    playstyles.append(cur_playstyle)
                last_team_item = None
                continue

            mode = _section_mode()
            if mode == "skip":
                continue

            # Skip elements already handled inside table or figure
            if elem.name in ("p", "li") and (elem.find_parent("table") is not None or elem.find_parent("figure") is not None):
                continue

            if elem.name == "table":
                rows = []
                for tr in elem.find_all("tr"):
                    cells = [_clean_kqm_text(c.get_text(" ", strip=True)) for c in tr.find_all(["th", "td"])]
                    cells = [c for c in cells if c]
                    if cells:
                        rows.append(cells)
                if not rows:
                    continue

                if mode == "artifact_stats":
                    # Standard 2-row Sands/Goblet/Circlet table
                    if len(rows) >= 2 and any(k in " ".join(rows[0]).lower() for k in ("sands", "goblet", "circlet")):
                        for hdr, val in zip(rows[0], rows[1]):
                            hl = hdr.lower()
                            if "sand" in hl:
                                main_stats_slots["Sands"] = val
                            elif "goblet" in hl:
                                main_stats_slots["Goblet"] = val
                            elif "circlet" in hl:
                                main_stats_slots["Circlet"] = val
                            else:
                                main_stats_slots[hdr] = val
                    else:
                        for r in rows:
                            substats_parts.append(" — ".join(r))
                elif mode == "er":
                    header = rows[0] if len(rows) >= 2 and any(k in rows[0][0].lower() for k in ("team", "scenario", "condition", "build", "burst")) else None
                    data_rows = rows[1:] if header else rows
                    for r in data_rows:
                        if len(r) >= 2:
                            if header and len(header) >= len(r):
                                det = " · ".join(f"{header[i]}: {r[i]}" for i in range(1, len(r)))
                            else:
                                det = " · ".join(r[1:])
                            er_items.append({"title": r[0], "details": smart_trim(det, 320), "tag": "", "rotation": "", "matchedId": None})
                        else:
                            er_notes.append(r[0])
                elif mode == "artifact_sets":
                    for r in rows:
                        if r[0].lower() in ("artifact set", "set", "sets"):
                            continue
                        t_col = r[0]
                        d_col = " ".join(r[1:]) if len(r) > 1 else ""
                        matched = match_artifact_ids(f"{t_col} {d_col}", art_entries or [], abbrev_to_id or {})
                        for aid in matched:
                            if aid not in rec_artifact_ids:
                                rec_artifact_ids.append(aid)
                        primary_id = match_artifact_ids(t_col, art_entries or [], abbrev_to_id or {})
                        artifact_set_items.append({
                            "title": t_col,
                            "details": smart_trim(d_col, 900),
                            "tag": "",
                            "rotation": "",
                            "matchedId": primary_id[0] if primary_id else None,
                        })
                elif mode == "weapons":
                    for r in rows:
                        if r[0].lower() in ("weapon", "weapons", "name"):
                            continue
                        t_col = r[0]
                        d_col = " ".join(r[1:]) if len(r) > 1 else ""
                        matched_title = match_weapon_ids(t_col, char_weapon_type, weapons_by_type or {}) if char_weapon_type else []
                        matched_all = match_weapon_ids(f"{t_col} {d_col}", char_weapon_type, weapons_by_type or {}) if char_weapon_type else []
                        for wid in matched_title + matched_all:
                            if wid not in rec_weapon_ids:
                                rec_weapon_ids.append(wid)
                        weapon_items.append({
                            "title": t_col,
                            "details": smart_trim(d_col, 900),
                            "tag": "",
                            "rotation": "",
                            "matchedId": matched_title[0] if matched_title else None,
                        })
                elif mode == "combos":
                    tag_lbl = cur_h4 or cur_h3 or ""
                    for r in rows:
                        if _is_glossary_line(" — ".join(r)):
                            continue
                        if len(r) >= 2:
                            combos_list.append({
                                "title": r[0],
                                "details": smart_trim(" ".join(r[1:]), 700),
                                "tag": tag_lbl if tag_lbl.lower() != cur_h2.lower() else "",
                                "rotation": "",
                                "matchedId": None,
                            })
                        else:
                            combos_list.append({
                                "title": r[0],
                                "details": "",
                                "tag": tag_lbl,
                                "rotation": "",
                                "matchedId": None,
                            })
                elif mode == "extra":
                    sec_h = _active_heading()
                    for r in rows:
                        line = f"• {r[0]}: {' '.join(r[1:])}" if len(r) >= 2 else f"• {r[0]}"
                        _append_extra(sec_h, smart_trim(line, 500))
                elif mode == "teams":
                    for r in rows:
                        row_line = " — ".join(r)
                        if _is_glossary_line(row_line):
                            continue
                        if len(r) >= 2 and ("—" in r[0] or "/" in r[0] or " - " in r[0]):
                            team_items.append({
                                "title": r[0],
                                "details": smart_trim(" ".join(r[1:]), 600),
                                "tag": cur_h2 or cur_h3 or "",
                                "rotation": "",
                                "matchedId": None,
                            })
                continue

            if elem.name == "figure":
                cap = elem.select_one("figcaption")
                if not cap:
                    continue
                cap_txt = _clean_kqm_text(cap.get_text(" ", strip=True))
                if not cap_txt or len(cap_txt) < 4 or _is_glossary_line(cap_txt):
                    continue
                if mode == "teams":
                    tag_lbl = cur_h2 if cur_h2 and cur_h2.lower() not in ("example teams", "teambuilding", "teams") else (cur_h3 if cur_h3 and cur_h3.lower() != "example teams" else "")
                    item = {
                        "title": cap_txt,
                        "details": "",
                        "tag": tag_lbl,
                        "rotation": "",
                        "matchedId": None,
                    }
                    team_items.append(item)
                    last_team_item = item
                continue

            # Paragraph or list item
            txt = _clean_kqm_text(elem.get_text(" ", strip=True))
            if not txt or len(txt) < 3 or _is_glossary_line(txt):
                continue

            _append_raw(_active_heading(), txt)

            if mode == "pros":
                if txt not in pros:
                    pros.append(smart_trim(txt, 360))
            elif mode == "cons":
                if txt not in cons:
                    cons.append(smart_trim(txt, 360))
            elif mode == "playstyles":
                if cur_playstyle is not None:
                    cur_playstyle["details"] = f"{cur_playstyle['details']}\n{txt}".strip() if cur_playstyle["details"] else txt
                else:
                    cur_playstyle = {"title": cur_h2 or "Playstyle", "details": txt, "tag": "", "rotation": "", "matchedId": None}
                    playstyles.append(cur_playstyle)
            elif mode == "talent_priority":
                talent_prio_parts.append(txt)
            elif mode == "constellations":
                # Fallback if constellations aren't in tabs
                if not constellations_list and re.match(r"^C[1-6]\b", txt):
                    constellations_list.append({"title": txt.split(":", 1)[0], "details": smart_trim(txt, 600), "tag": "", "rotation": "", "matchedId": None})
            elif mode == "combos":
                if len(combos_list) < 12:
                    combos_list.append({
                        "title": cur_h4 or cur_h3 or cur_h2 or "Combo",
                        "details": smart_trim(txt, 700),
                        "tag": "",
                        "rotation": "",
                        "matchedId": None,
                    })
            elif mode == "er":
                er_notes.append(txt)
            elif mode == "artifact_stats":
                substats_parts.append(txt)
            elif mode == "artifact_sets":
                if elem.name == "li" and not artifact_set_items:
                    matched = match_artifact_ids(txt, art_entries or [], abbrev_to_id or {})
                    for aid in matched:
                        if aid not in rec_artifact_ids:
                            rec_artifact_ids.append(aid)
                    artifact_set_items.append({"title": smart_trim(txt, 140), "details": smart_trim(txt, 600), "tag": "", "rotation": "", "matchedId": matched[0] if matched else None})
            elif mode == "weapons":
                if elem.name == "li" and not weapon_items:
                    matched = match_weapon_ids(txt, char_weapon_type, weapons_by_type or {}) if char_weapon_type else []
                    for wid in matched:
                        if wid not in rec_weapon_ids:
                            rec_weapon_ids.append(wid)
                    weapon_items.append({"title": smart_trim(txt, 140), "details": smart_trim(txt, 600), "tag": "", "rotation": "", "matchedId": matched[0] if matched else None})
            elif mode == "teams":
                classes = elem.get("class") or []
                is_rot = "rot" in classes or txt.lower().startswith("sample rotation")
                if is_rot and last_team_item is not None:
                    rot_clean = re.sub(r"^Sample Rotation\s*", "", txt, flags=re.IGNORECASE).strip()
                    last_team_item["rotation"] = smart_trim(
                        f"{last_team_item['rotation']}\n{rot_clean}".strip() if last_team_item["rotation"] else rot_clean,
                        700,
                    )
                elif last_team_item is not None and not is_rot:
                    if len(last_team_item["details"]) < 500:
                        last_team_item["details"] = smart_trim(
                            f"{last_team_item['details']}\n{txt}".strip() if last_team_item["details"] else txt,
                            650,
                        )
                elif elem.name == "li" and not team_items:
                    team_items.append({"title": smart_trim(txt, 140), "details": smart_trim(txt, 600), "tag": cur_h2 or "", "rotation": "", "matchedId": None})
            elif mode == "extra":
                _append_extra(_active_heading(), txt)

        # Finalize playstyles trim
        for ps in playstyles:
            ps["details"] = smart_trim(ps["details"], 900)

        # Finalize extraSections (skip empty or already-covered headings)
        for h in extra_order:
            joined = "\n".join(extra_buffers[h]).strip()
            if len(joined) >= 20 and len(extra_sections) < 8:
                extra_sections.append({"heading": h, "content": smart_trim(joined, 1400)})

        for h in raw_order:
            hl = h.lower()
            if hl in ("infographic", "credits", "table of contents"):
                continue
            joined = "\n".join(raw_buffers[h]).strip()
            if joined and len(raw_sections) < 18:
                raw_sections.append({"heading": h, "content": smart_trim(joined, 1600)})

        # Build backward-compatible summary strings/lists (cleanly trimmed at word boundaries)
        talent_prio = smart_trim("\n".join(dict.fromkeys(talent_prio_parts)), 900)
        er_req_lines = [f"• {x['title']}: {x['details']}" for x in er_items[:10]] + er_notes[:4]
        er_req = smart_trim("\n".join(er_req_lines), 1000)
        substats_priority = smart_trim("\n".join(dict.fromkeys(substats_parts)), 700)
        art_stats_lines = [f"{k}: {v}" for k, v in main_stats_slots.items()]
        if substats_priority:
            art_stats_lines.append(substats_priority)
        art_stats = smart_trim("\n".join(art_stats_lines), 900)
        art_sets_compat = [f"{x['title']} — {x['details']}" if x["details"] else x["title"] for x in artifact_set_items[:10]]
        weapons_compat = [f"{x['title']} — {x['details']}" if x["details"] else x["title"] for x in weapon_items[:12]]
        teams_compat = [f"{x['title']} — {x['details']}" if x["details"] else x["title"] for x in team_items[:12]]
        combos_compat = smart_trim(
            "\n".join(f"• {x['title']}: {x['details']}" if x["details"] else f"• {x['title']}" for x in combos_list[:8]),
            1000,
        )

        has_structured = any([
            talent_prio, er_items, er_req, main_stats_slots, art_stats,
            artifact_set_items, weapon_items, team_items, playstyles, constellations_list,
        ])
        tier = 1 if has_structured else (2 if raw_sections else 3)

        return {
            "characterId": char_id,
            "slug": slug,
            "url": url,
            "title": title,
            "updatedVersion": updated_ver,
            "fallbackTier": tier,
            "infographicUrl": info_url,
            "pros": pros[:8],
            "cons": cons[:8],
            "talentPriority": talent_prio,
            "erRequirements": er_req,
            "artifactStats": art_stats,
            "artifactSets": art_sets_compat,
            "weapons": weapons_compat,
            "teams": teams_compat,
            "combos": combos_compat,
            "playstyles": playstyles[:8],
            "constellationsList": constellations_list[:8],
            "combosList": combos_list[:10],
            "erItems": er_items[:10],
            "mainStatsSlots": main_stats_slots,
            "substatsPriority": substats_priority,
            "artifactSetItems": artifact_set_items[:10],
            "weaponItems": weapon_items[:14],
            "teamItems": team_items[:14],
            "recommendedWeaponIds": rec_weapon_ids[:14],
            "recommendedArtifactSetIds": rec_artifact_ids[:10],
            "extraSections": extra_sections,
            "rawSections": raw_sections,
        }
    except Exception:
        return base_fallback


EN_WIKI_API = "https://genshin-impact.fandom.com/api.php"
RU_WIKI_API = "https://genshin-impact.fandom.com/ru/api.php"

WEEKLY_BOSS_WIKI_PAGES: dict[str, str] = {
    "29010101": "Stormterror Dvalin",
    "29020101": "Andrius",
    "29030101": "Childe",
    "29040101": "Azhdaha (Weekly Boss)",
    "29050101": "La Signora",
    "29060201": "Magatsu Mitake Narukami no Mikoto",
    "29070101": "Everlasting Lord of Arcane Wisdom",
    "29080101": "Guardian of Apep's Oasis",
    "29090101": "All-Devouring Narwhal",
    "29091001": "The Knave",
    "29091101": "Lord of Eroded Primal Fire",
    "29122000": "The Game Before the Gate",
    "29130201": "Heretic of the False Moon",
    "29150101": "Exalted Master of the Heretical Path",
    "29170101": "Matrix of Eternally Transcendent Algorithms",
}

INNATE_IMMUNITIES: dict[str, list[str]] = {
    "pyro hypostasis": ["Pyro"],
    "hydro hypostasis": ["Hydro"],
    "anemo hypostasis": ["Anemo"],
    "electro hypostasis": ["Electro"],
    "dendro hypostasis": ["Dendro"],
    "cryo hypostasis": ["Cryo"],
    "geo hypostasis": ["Geo"],
    "oceanid": ["Hydro"],
    "hydro tulpa": ["Hydro"],
    "thunder manifestation": ["Electro"],
    "lupus boreas, dominator of wolves": ["Anemo", "Cryo"],
    "andrius": ["Anemo", "Cryo"],
    "vivianne of the lake": ["Hydro"],
    "ninianne of the lake": ["Hydro"],
    "tainted water-spouting phantasm": ["Hydro"],
    "tainted water-splitting phantasm": ["Hydro"],
}

LOCAL_LEGEND_ICON_OVERRIDES: dict[str, str] = {
    "churldric": "UI_MonsterIcon_Shaman_Grass_01",
    "liam": "UI_MonsterIcon_Thoarder_Male_Chemist_Fire_01",
    "rocky avildsen": "UI_MonsterIcon_Thoarder_MuscleMan_Boxer_01",
    "\"he never dies\"": "UI_AnimalIcon_Capybara_01",
    "he never dies": "UI_AnimalIcon_Capybara_01",
    "cocijo": "UI_AnimalIcon_Tortoise_01",
    "polychrome tri-stars": "UI_MonsterIcon_Skirmisher_Male_Standard_Rifle_Fire_01",
    "the peak": "UI_MonsterIcon_Natsaurus_Bisonsaurus_Normal",
    "\"battlegoat\" and \"ironclaw\"": "UI_AnimalIcon_Capra_01",
    "the last survivor of tenochtzitoc": "UI_MonsterIcon_Human_MuscleMan_Claymore_Bisonsaurus",
    "the last survivor of tenochtzitoc (local legend)": "UI_MonsterIcon_Human_MuscleMan_Claymore_Bisonsaurus",
    "sigurd": "UI_MonsterIcon_WildHunt_Elite",
    "sigurd (local legend)": "UI_MonsterIcon_WildHunt_Elite",
    "crab tsar": "UI_MonsterIcon_HermitCrab_Mature",
    "hexadecatonic mandragora": "UI_MonsterIcon_Fungus_Amanita_Unu_Anudatta_Grass",
    "\"the homesick lone wolf\"": "UI_MonsterIcon_Magbeast_Steppenwolf",
    "the homesick lone wolf": "UI_MonsterIcon_Magbeast_Steppenwolf",
    "hiljetta": "UI_MonsterIcon_NodKrai_Oprichnik_Female",
    "hiljetta (local legend)": "UI_MonsterIcon_NodKrai_Oprichnik_Female",
    "prism slime": "UI_MonsterIcon_Slime_Electric_03_Positive",
    "mushteshir": "UI_MonsterIcon_Monitor_01",
    "churin": "UI_MonsterIcon_Chimera_BearDeer",
    "rowdy beast host": "UI_MonsterIcon_Volkodlak_Sheepdog",
    "ancient ironquill": "UI_AnimalIcon_Hedgehog_02",
}

LOCAL_LEGEND_RU_NAMES: dict[str, str] = {
    "churldric": "Чурльдрик",
    "ruler of the chizhang mountains: yiji & ruler of the chizhang mountains: tianyu": "Владыки гор Чичжан: Ицзи и Тяньюй",
    "dobharcu, lord of the hidden": "Добхарку, владыка глубин",
    "fading veteran": "Угасающий ветеран",
    "angelica, fairy knight twin & medoro, fairy knight twin": "Анжелика и Медоро",
    "murgleis, sword of the gorge & cortana, sword of the gorge": "Мюргле и Кортана",
    "iron viscount": "Железный виконт",
    "ocean circuit judge": "Судья океанического круга",
    "luachra the brilliant": "Сияющая Луахра",
    "chassanion": "Шассаньон",
    "mageblade corrouge": "Магический клинок Корруж",
    "ninianne of the lake": "Нинианна Озёрная",
    "vivianne of the lake": "Вивианна Озёрная",
    "yseut": "Изольда",
    "deianeira of snezhevna": "Деянира из Снежны",
    "automated supercomputing field generator": "Автоматический генератор супервычислительного поля",
    "liam": "Лиам",
    "rocky avildsen": "Рокки Авильдсен",
    "cineas": "Синеас",
    "\"he never dies\"": "«Он никогда не умирает»",
    "\"ichcahuipilli's aegis\"": "Эгида Ичкауипилли",
    "\"atlatl's blessing\"": "Благословение Атлатля",
    "cihuacoatl of chimeric bone": "Сиуакоатль из костяной химеры",
    "\"tlatzacuilotl\"": "Тлацакуилотль",
    "\"chimalli's shade\"": "Тень Чималли",
    "\"ironbeard\"": "Железная Борода",
    "\"potapo's solidarity\"": "Солидарность Потапо",
    "\"tupayo's aid\"": "Помощь Тупайо",
    "\"spirit of the fallen dawnstar\"": "Дух Упавшей Утренней Звезды",
    "\"tupu's lushness\"": "Изобилие Тупу",
    "reji": "Реджи",
    "\"sappho amidst the waves\"": "Сапфо среди волн",
    "cocijo": "Косихо",
    "polychrome tri-stars": "Полихромная триада",
    "\"balachko\"": "Балачко",
    "\"bronzelock\"": "Бронзовый Замок",
    "rilai": "Рилай",
    "the peak": "Пик",
    "\"battlegoat\" and \"ironclaw\"": "«Боевой козёл» и «Железный коготь»",
    "\"infinitesimal\"": "«Ничтожный»",
    "the last survivor of tenochtzitoc": "Последний выживший из Теночцитока",
    "sigurd": "Сигурд",
    "crab tsar": "Царский краб",
    "raskolnikov": "Раскольников",
    "hexadecatonic mandragora": "Шестнадцатикратная мандрагора",
    "\"the homesick lone wolf\"": "Тоскующий по родине волк-одиночка",
    "hiljetta": "Хильетта",
    "prism slime": "Призматический слайм",
    "mushteshir": "Муштешир",
    "\"maha vasudevayaputra\"": "Маха Васудеваяпутра",
    "churin": "Чурин",
    "bandersnatch": "Брандашмыг",
    "furiosa": "Фуриоса",
    "elder blighttree": "Древний гибельный леший",
    "rowdy beast host": "Шумная стая",
    "ancient ironquill": "Древний железный ёж",
}


def wiki_url(title: str, lang: str = "en") -> str:
    if not title:
        return ""
    slug = requests.utils.quote(title.strip().replace(" ", "_"), safe=":/()'-_")
    if lang == "ru":
        return f"https://genshin-impact.fandom.com/ru/wiki/{slug}"
    return f"https://genshin-impact.fandom.com/wiki/{slug}"


def clean_wikitext(text: str) -> str:
    """Convert MediaWiki markup into clean, readable plain text."""
    if not text:
        return ""
    s = text
    s = re.sub(r"<!--.*?-->", "", s, flags=re.DOTALL)
    s = re.sub(r"<ref[^>]*>.*?</ref>", "", s, flags=re.DOTALL | re.IGNORECASE)
    s = re.sub(r"<ref[^/>]*/\s*>", "", s, flags=re.IGNORECASE)
    s = re.sub(r"<gallery[^>]*>.*?</gallery>", "", s, flags=re.DOTALL | re.IGNORECASE)
    s = re.sub(r"<br\s*/?>", "\n", s, flags=re.IGNORECASE)
    s = re.sub(r"</?(?:span|div|small|big|sup|sub|center|font|nowiki|code)[^>]*>", "", s, flags=re.IGNORECASE)
    # Remove file/image/category links
    s = re.sub(r"\[\[(?:File|Image|Файл|Изображение|Category|Категория):[^\]]+\]\]", "", s, flags=re.IGNORECASE)
    # Expand common Genshin Wiki templates cleanly (multi-pass for light nesting)
    for _ in range(3):
        # {{Color|buzzword|text}} or {{Color|Pyro DMG}} or {{Цвет|...}}
        s = re.sub(r"\{\{(?:Color|Цвет)\|[^|}]*\|([^|}]+)\}\}", r"\1", s, flags=re.IGNORECASE)
        s = re.sub(r"\{\{(?:Color|Цвет)\|([^|}]+)\}\}", r"\1", s, flags=re.IGNORECASE)
        # {{Item|Name|...}} / {{Предмет|Name|...}} / {{Element|Pyro}} / {{Элемент|Пиро}}
        s = re.sub(r"\{\{(?:Item|Предмет|Element|Элемент|Enemy|Враг|Character|Персонаж|Talent|Талант)\|([^|}]+)(?:\|[^}]*)?\}\}", r"\1", s, flags=re.IGNORECASE)
        # {{Icon|...}} -> empty
        s = re.sub(r"\{\{(?:Icon|Иконка|Key|Кнопка|Ref|Note)\|[^}]*\}\}", "", s, flags=re.IGNORECASE)
        # Remove remaining simple templates
        s = re.sub(r"\{\{[^{}]*\}\}", "", s)
    # Wiki links [[Target|Display]] -> Display, [[Target]] -> Target
    s = re.sub(r"\[\[[^|\]]+\|([^\]]+)\]\]", r"\1", s)
    s = re.sub(r"\[\[([^\]]+)\]\]", r"\1", s)
    # Strip bold / italic quotes
    s = s.replace("'''", "").replace("''", "")
    # Decode common HTML entities
    s = (
        s.replace("&minus;", "-")
        .replace("−", "-")
        .replace("&nbsp;", " ")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&quot;", '"')
        .replace("&amp;", "&")
    )
    # Clean whitespace and MediaWiki subheadings per line
    lines = []
    for ln in s.splitlines():
        hm = re.match(r"^=+\s*(.*?)\s*=+$", ln.strip())
        if hm:
            ln = hm.group(1).strip()
            if ln:
                lines.append(f"{ln}:")
            continue
        ln = re.sub(r"^[#*:;]+\s*", "", ln).strip()
        ln = re.sub(r"[ \t]{2,}", " ", ln)
        if ln:
            lines.append(ln)
    return "\n".join(lines).strip()


def extract_balanced_template(wikitext: str, template_name: str, start_pos: int = 0) -> list[str]:
    """Extract full bodies of all {{template_name ...}} blocks respecting nested braces."""
    results: list[str] = []
    pat = re.compile(r"\{\{\s*" + re.escape(template_name) + r"\b", re.IGNORECASE)
    pos = start_pos
    while True:
        m = pat.search(wikitext, pos)
        if not m:
            break
        i = m.start()
        depth = 0
        j = i
        while j < len(wikitext) - 1:
            if wikitext[j : j + 2] == "{{":
                depth += 1
                j += 2
            elif wikitext[j : j + 2] == "}}":
                depth -= 1
                j += 2
                if depth == 0:
                    results.append(wikitext[i:j])
                    pos = j
                    break
            else:
                j += 1
        else:
            break
    return results


def parse_wiki_enemy_stats(wikitext: str, prefer_local_legend: bool = False) -> tuple[dict[str, int], list[str]]:
    """
    Parse {{Enemy Stats}} from EN Wiki wikitext.
    Returns (resistances_map, immunities_list).
    Immune elements are NEVER placed as 100 in resistances_map; they go into immunities_list!
    """
    search_start = 0
    if prefer_local_legend:
        ll_m = re.search(r"===+\s*Local Legend\s*===+", wikitext, re.IGNORECASE)
        if ll_m:
            search_start = ll_m.start()

    blocks = extract_balanced_template(wikitext, "Enemy Stats", search_start)
    if not blocks and search_start > 0:
        blocks = extract_balanced_template(wikitext, "Enemy Stats", 0)
    if not blocks:
        return {}, []

    block = blocks[0]
    kv: dict[str, str] = {}
    for line in block.splitlines():
        m = re.match(r"^\s*\|\s*([a-zA-Z0-9_]+)\s*=\s*(.*)$", line)
        if m:
            kv[m.group(1).strip().lower()] = m.group(2).strip()

    def _parse_val(raw: str) -> tuple[bool, int | None]:
        cleaned = raw.replace("&minus;", "-").replace("−", "-").strip()
        if "immune" in cleaned.lower():
            return True, None
        nm = re.search(r"-?\d+", cleaned)
        if nm:
            return False, int(nm.group(0))
        return False, None

    base_res = 10
    if "resglobal" in kv:
        _, gval = _parse_val(kv["resglobal"])
        if gval is not None:
            base_res = gval

    key_map = [
        ("pyro_res", "Pyro"),
        ("hydro_res", "Hydro"),
        ("anemo_res", "Anemo"),
        ("electro_res", "Electro"),
        ("dendro_res", "Dendro"),
        ("cryo_res", "Cryo"),
        ("geo_res", "Geo"),
        ("phys_res", "Physical"),
    ]
    res_out: dict[str, int] = {}
    immunities: list[str] = []
    for wk, el in key_map:
        if wk in kv:
            is_imm, val = _parse_val(kv[wk])
            if is_imm:
                immunities.append(el)
            elif val is not None:
                res_out[el] = val
            else:
                res_out[el] = base_res
        else:
            res_out[el] = base_res
    return res_out, immunities


def parse_wiki_combat_guide(wikitext: str, lang: str = "en") -> tuple[str, str]:
    """
    Extract real combat mechanics (abilities/attacks) and strategy/tutorials from Wiki wikitext.
    Returns (mechanics, tactics). Returns ("", "") if none exist — NEVER fabricates boilerplate!
    """
    mechanics_items: list[str] = []
    tactics_parts: list[str] = []

    if lang == "en":
        # 1. Extract {{Enemy Attacks}} entries
        for block in extract_balanced_template(wikitext, "Enemy Attacks"):
            names: dict[str, str] = {}
            descs: dict[str, str] = {}
            cur_key: str | None = None
            cur_buf: list[str] = []

            def _flush() -> None:
                if cur_key:
                    val = "\n".join(cur_buf).strip()
                    if cur_key.startswith("name_"):
                        names[cur_key[5:]] = clean_wikitext(val)
                    elif cur_key.startswith("desc_"):
                        descs[cur_key[5:]] = clean_wikitext(val)

            for raw_ln in block.splitlines()[1:-1]:
                km = re.match(r"^\s*\|\s*([a-zA-Z0-9_]+)\s*=\s*(.*)$", raw_ln)
                if km:
                    _flush()
                    cur_key = km.group(1).strip().lower()
                    cur_buf = [km.group(2)]
                elif cur_key is not None:
                    cur_buf.append(raw_ln)
            _flush()

            for k in sorted(names.keys(), key=lambda x: [int(p) if p.isdigit() else 0 for p in x.split("_")]):
                nm = names.get(k, "").strip()
                ds = descs.get(k, "").replace("\n", " ").strip()
                if nm and ds:
                    mechanics_items.append(f"• {nm}: {ds[:260]}")
                if len(mechanics_items) >= 7:
                    break
            if len(mechanics_items) >= 7:
                break

        # 2. Extract ==Strategy== section
        strat_m = re.search(r"==\s*Strategy\s*==\n(.*?)(?=\n==[^=]|\Z)", wikitext, re.DOTALL | re.IGNORECASE)
        if strat_m:
            txt = clean_wikitext(strat_m.group(1))
            if len(txt) > 30:
                tactics_parts.append(txt[:900])

        # 3. Extract {{Tutorial}} blocks (official in-game combat hints!)
        for tblock in extract_balanced_template(wikitext, "Tutorial"):
            for m in re.finditer(r"\|\s*text\d*\s*=\s*([^\n|]+(?:\n(?![|}])[^\n]+)*)", tblock):
                t_clean = clean_wikitext(m.group(1))
                if len(t_clean) > 25 and t_clean not in tactics_parts:
                    tactics_parts.append(t_clean[:450])

    else:
        # RU Wiki: ==Способности и атаки== / ==Способности== and ==Стратегия==
        ab_m = re.search(r"==\s*(?:Способности и атаки|Способности|Атаки)\s*==\n(.*?)(?=\n==[^=]|\Z)", wikitext, re.DOTALL | re.IGNORECASE)
        if ab_m:
            raw_ab = ab_m.group(1)
            # Check for {{Атаки врага}} / {{Enemy Attacks}} first
            ru_blocks = extract_balanced_template(raw_ab, "Enemy Attacks") + extract_balanced_template(raw_ab, "Атаки врага")
            if ru_blocks:
                for block in ru_blocks[:2]:
                    for km in re.finditer(r"\|\s*(?:name|название)_(\d+)\s*=\s*([^\n]+).*?\|\s*(?:desc|описание)_\1\s*=\s*([^\n]+(?:\n(?!\|)[^\n]+)*)", block, re.DOTALL | re.IGNORECASE):
                        nm = clean_wikitext(km.group(2))
                        ds = clean_wikitext(km.group(3)).replace("\n", " ")
                        if nm and ds:
                            mechanics_items.append(f"• {nm}: {ds[:260]}")
                        if len(mechanics_items) >= 7:
                            break
            else:
                cleaned = clean_wikitext(raw_ab)
                if len(cleaned) > 40:
                    mechanics_items.append(cleaned[:1100])

        st_m = re.search(r"==\s*(?:Стратегия|Тактика|Советы)\s*==\n(.*?)(?=\n==[^=]|\Z)", wikitext, re.DOTALL | re.IGNORECASE)
        if st_m:
            cleaned = clean_wikitext(st_m.group(1))
            if len(cleaned) > 35:
                tactics_parts.append(cleaned[:1000])

    mechanics = "\n".join(mechanics_items)[:1500].strip()
    tactics = "\n\n".join(tactics_parts)[:1200].strip()
    return mechanics, tactics


def extract_ru_other_language(wikitext: str) -> str:
    blocks = extract_balanced_template(wikitext, "Other Languages")
    if not blocks:
        return ""
    m = re.search(r"\|\s*ru\s*=\s*([^\n|}]+)", blocks[0])
    if not m:
        return ""
    val = clean_wikitext(m.group(1))
    # Strip trailing parenthetical footnotes if any
    return val.strip()


def fetch_wiki_page_bundle(page_title: str, lang: str = "en") -> dict[str, Any] | None:
    if not page_title:
        return None
    api = EN_WIKI_API if lang == "en" else RU_WIKI_API
    try:
        r = SESSION.get(
            api,
            params={
                "action": "parse",
                "page": page_title,
                "prop": "wikitext|langlinks" if lang == "en" else "wikitext",
                "redirects": 1,
                "format": "json",
            },
            timeout=20,
        )
        if r.status_code != 200:
            return None
        data = r.json()
        if "parse" not in data:
            return None
        p = data["parse"]
        ru_ll = ""
        if lang == "en":
            for ll in p.get("langlinks") or []:
                if ll.get("lang") == "ru":
                    ru_ll = str(ll.get("*") or "")
                    break
        return {
            "title": str(p.get("title") or page_title),
            "wikitext": str((p.get("wikitext") or {}).get("*") or ""),
            "ruTitle": ru_ll,
        }
    except Exception:
        return None


def batch_check_ru_wiki_titles(titles: list[str]) -> dict[str, str]:
    """Batch-check which Russian titles exist on genshin-impact.fandom.com/ru/api.php (50 per request)."""
    existing: dict[str, str] = {}
    unique = list(dict.fromkeys(t.strip() for t in titles if t and t.strip()))
    for i in range(0, len(unique), 45):
        chunk = unique[i : i + 45]
        try:
            r = SESSION.get(
                RU_WIKI_API,
                params={
                    "action": "query",
                    "titles": "|".join(chunk),
                    "redirects": 1,
                    "format": "json",
                },
                timeout=20,
            )
            if r.status_code != 200:
                continue
            q = r.json().get("query") or {}
            # Build normalization / redirect resolution chain
            norm_map = {n["from"]: n["to"] for n in q.get("normalized") or []}
            redir_map = {rd["from"]: rd["to"] for rd in q.get("redirects") or []}
            valid_titles = {
                p["title"]
                for p in (q.get("pages") or {}).values()
                if "missing" not in p and p.get("title")
            }
            for orig in chunk:
                cur = norm_map.get(orig, orig)
                cur = redir_map.get(cur, cur)
                if cur in valid_titles:
                    existing[orig] = cur
        except Exception:
            continue
    return existing


def parse_all_local_legends_from_wiki(
    mons_en: dict[str, Any],
    mons_ru: dict[str, Any],
) -> list[dict[str, Any]]:
    """
    Dynamically fetch ALL Local Legends across all regions from EN Wiki Local_Legend section 2
    and map each to its exact Yatta monster/animal icon URL.
    """
    en_to_mon: dict[str, tuple[str, str, str]] = {}
    for mid, m in mons_en.items():
        nm = str(m.get("name") or "").strip().lower()
        ic = str(m.get("icon") or "").strip()
        ru_nm = str((mons_ru.get(mid) or {}).get("name") or "").strip()
        if nm and ic:
            en_to_mon[nm] = (mid, ic, ru_nm)

    bundle = SESSION.get(
        EN_WIKI_API,
        params={
            "action": "parse",
            "page": "Local_Legend",
            "prop": "wikitext",
            "section": 2,
            "redirects": 1,
            "format": "json",
        },
        timeout=20,
    ).json()
    wt = str(((bundle.get("parse") or {}).get("wikitext") or {}).get("*") or "")

    legends: list[dict[str, Any]] = []
    cur_region = ""
    seen_ids: set[str] = set()

    for raw_line in wt.splitlines():
        line = raw_line.strip()
        hm = re.match(r"^===\s*(.*?)\s*===$", line)
        if hm:
            cur_region = clean_wikitext(hm.group(1)).strip()
            continue
        if line.startswith("**"):
            # Sub-member of grouped encounter (Polychrome Tri-Stars / Rowdy Beast Host)
            continue

        # Special grouped legend line without {{Enemy|...}}: e.g. * [[Polychrome Tri-Stars]]
        if line.startswith("*") and "{{Enemy|" not in line:
            lm = re.search(r"\[\[([^|\]]+)(?:\|([^\]]+))?\]\]", line)
            if lm:
                wiki_pg = lm.group(1).strip()
                display_en = (lm.group(2) or wiki_pg).strip()
                slug_id = "legend_" + re.sub(r"[^a-z0-9]+", "_", display_en.lower()).strip("_")
                if slug_id in seen_ids:
                    continue
                seen_ids.add(slug_id)
                icon_name = LOCAL_LEGEND_ICON_OVERRIDES.get(display_en.lower(), "UI_MonsterIcon_Skirmisher_Male_Standard_Rifle_Fire_01")
                legends.append(
                    {
                        "id": slug_id,
                        "nameEn": display_en,
                        "titleEn": "",
                        "baseEnemyEn": display_en,
                        "wikiPageEn": wiki_pg,
                        "region": cur_region,
                        "iconName": icon_name,
                        "baseRuName": "",
                    }
                )
            continue

        em = re.search(r"\{\{Enemy\|([^}]+)\}\}", line)
        if not em:
            continue
        parts = em.group(1).split("|")
        base = parts[0].strip()
        kv: dict[str, str] = {}
        for p in parts[1:]:
            if "=" in p:
                k, v = p.split("=", 1)
                kv[k.strip()] = v.strip()

        link = kv.get("link", "").strip()
        raw_text = kv.get("text", "").strip() or base
        # Split "Name — Epithet"
        if " — " in raw_text:
            name_en, title_en = raw_text.split(" — ", 1)
        else:
            name_en, title_en = raw_text, ""
        name_en = name_en.strip()
        title_en = title_en.strip()
        slug_id = "legend_" + re.sub(r"[^a-z0-9]+", "_", name_en.lower()).strip("_")
        if slug_id in seen_ids:
            continue
        seen_ids.add(slug_id)

        # Resolve Yatta monster icon cleanly (explicit override -> base/link match in Yatta)
        icon_name = ""
        base_ru_name = ""
        for kcand in (name_en.lower(), name_en.strip('"').lower(), base.lower(), base.strip('"').lower()):
            if kcand in LOCAL_LEGEND_ICON_OVERRIDES:
                icon_name = LOCAL_LEGEND_ICON_OVERRIDES[kcand]
                break
        if not icon_name:
            for cand in (
                base,
                link,
                base.replace(" Local Legend", ""),
                base.replace(" (Local Legend)", ""),
                base.replace("Battle-Hardened ", ""),
                base.replace("_", " "),
                link.replace("_", " "),
            ):
                clow = cand.strip().lower()
                if clow in en_to_mon:
                    _, icon_name, base_ru_name = en_to_mon[clow]
                    break

        # Choose best EN Wiki page for combat stats & abilities:
        # Named unique Local Legends (e.g. Cocijo, Liam, Sigurd (Local Legend), Vivianne of the Lake)
        # have dedicated pages or redirects to their base enemy page.
        wiki_page_en = link or base
        if base.lower() in (
            "liam", "rocky avildsen", "\"he never dies\"", "cocijo", "the peak",
            "\"battlegoat\" and \"ironclaw\"", "the last survivor of tenochtzitoc (local legend)",
            "sigurd (local legend)", "crab tsar", "hexadecatonic mandragora",
            "\"the homesick lone wolf\"", "hiljetta (local legend)", "prism slime",
            "mushteshir", "churldric", "churin", "rowdy beast host", "ancient ironquill",
        ):
            wiki_page_en = base
        elif link:
            wiki_page_en = link
        else:
            wiki_page_en = base.replace("_", " ")

        legends.append(
            {
                "id": slug_id,
                "nameEn": name_en,
                "titleEn": title_en,
                "baseEnemyEn": base,
                "wikiPageEn": wiki_page_en,
                "region": cur_region,
                "iconName": icon_name,
                "baseRuName": base_ru_name,
            }
        )
    return legends


def sync_all(out_dir: Path, seed_dir: Path | None, verify: bool) -> int:
    t0 = time.time()
    out_dir.mkdir(parents=True, exist_ok=True)
    config = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
    beta_overrides = json.loads(BETA_OVERRIDES_PATH.read_text(encoding="utf-8")) if BETA_OVERRIDES_PATH.exists() else {}
    curated_legends_raw = json.loads(LOCAL_LEGENDS_PATH.read_text(encoding="utf-8")) if LOCAL_LEGENDS_PATH.exists() else []
    curated_legends_by_en = {
        str(x.get("matchNameEn") or x.get("nameEn") or "").strip('"').strip().lower(): x
        for x in curated_legends_raw
    }

    print("[1/7] Fetching Yatta catalogs & static curves...")
    avatar_curve = fetch_json(f"{YATTA_BASE}/api/v2/static/avatarCurve")["data"]
    weapon_curve = fetch_json(f"{YATTA_BASE}/api/v2/static/weaponCurve")["data"]
    avatars_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/avatar")["data"]["items"]
    avatars_en = fetch_json(f"{YATTA_BASE}/api/v2/en/avatar")["data"]["items"]
    weapons_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/weapon")["data"]["items"]
    weapons_en = fetch_json(f"{YATTA_BASE}/api/v2/en/weapon")["data"]["items"]
    reliquary_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/reliquary")["data"]["items"]
    reliquary_en = fetch_json(f"{YATTA_BASE}/api/v2/en/reliquary")["data"]["items"]
    mats_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/material")["data"]["items"]
    mats_en = fetch_json(f"{YATTA_BASE}/api/v2/en/material")["data"]["items"]
    dd_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/dailyDungeon")["data"]
    dd_en = fetch_json(f"{YATTA_BASE}/api/v2/en/dailyDungeon")["data"]
    mons_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/monster")["data"]["items"]
    mons_en = fetch_json(f"{YATTA_BASE}/api/v2/en/monster")["data"]["items"]

    # Build artifacts.json from Yatta reliquary RU + EN
    artifacts_out: list[dict[str, Any]] = []
    for aid, a_ru in reliquary_ru.items():
        a_en = reliquary_en.get(aid) or {}
        name_ru = clean_game_text(a_ru.get("name"))
        name_en = clean_game_text(a_en.get("name") or a_ru.get("route") or name_ru)
        levels = a_ru.get("levelList") or [5]
        max_rarity = max(int(x) for x in levels) if levels else 5
        icon = str(a_ru.get("icon") or a_en.get("icon") or "")
        aff_ru = a_ru.get("affixList") or {}
        aff_en = a_en.get("affixList") or {}
        ru_vals = [clean_game_text(aff_ru[k]) for k in sorted(aff_ru.keys())] if isinstance(aff_ru, dict) else []
        en_vals = [clean_game_text(aff_en[k]) for k in sorted(aff_en.keys())] if isinstance(aff_en, dict) else []
        artifacts_out.append(
            {
                "id": str(aid),
                "goodKey": to_good_key(name_en),
                "nameRu": name_ru,
                "nameEn": name_en,
                "maxRarity": max_rarity,
                "iconUrl": f"{YATTA_BASE}/assets/UI/reliquary/{icon}.png" if icon else "",
                "bonus2Ru": ru_vals[0] if len(ru_vals) >= 1 else "",
                "bonus4Ru": ru_vals[1] if len(ru_vals) >= 2 else "",
                "bonus2En": en_vals[0] if len(en_vals) >= 1 else "",
                "bonus4En": en_vals[1] if len(en_vals) >= 2 else "",
                "_sortOrder": int(a_ru.get("sortOrder") or 9999),
            }
        )
    artifacts_out.sort(key=lambda x: (-x["maxRarity"], x["_sortOrder"], x["id"]))
    for a in artifacts_out:
        a.pop("_sortOrder", None)

    # Build dungeons.json
    print("[2/7] Building dungeons, artifacts & materials...")
    dungeons_by_day: dict[str, list[dict[str, Any]]] = {}
    material_days: dict[str, list[int]] = {}
    material_dungeon_name: dict[str, tuple[str, str]] = {}
    for day_key, day_num in DAY_INDEX.items():
        day_entries: list[dict[str, Any]] = []
        ru_map = dd_ru.get(day_key) or {}
        en_map = dd_en.get(day_key) or {}
        for dk, d_ru in ru_map.items():
            d_en = en_map.get(dk) or {}
            rewards = [str(r) for r in (d_ru.get("reward") or []) if str(r) not in ("102", "202", "105")]
            name_ru = clean_game_text(d_ru.get("name"))
            name_en = clean_game_text(d_en.get("name") or name_ru)
            day_entries.append(
                {
                    "id": str(d_ru.get("id") or dk),
                    "nameRu": name_ru,
                    "nameEn": name_en,
                    "city": int(d_ru.get("city") or 0),
                    "rewardIds": rewards,
                }
            )
            for rid in rewards:
                material_days.setdefault(rid, [])
                if day_num not in material_days[rid]:
                    material_days[rid].append(day_num)
                if rid not in material_dungeon_name:
                    material_dungeon_name[rid] = (name_ru, name_en)
        dungeons_by_day[day_key] = day_entries

    for days_list in material_days.values():
        days_list.sort()

    materials_out: dict[str, dict[str, Any]] = {}
    for mid, m_ru in mats_ru.items():
        m_en = mats_en.get(mid) or {}
        name_ru = clean_game_text(m_ru.get("name"))
        name_en = clean_game_text(m_en.get("name") or name_ru)
        icon = str(m_ru.get("icon") or "")
        cat = classify_material(mid, m_ru, material_days)
        d_names = material_dungeon_name.get(mid)
        materials_out[mid] = {
            "id": mid,
            "goodKey": to_good_key(name_en),
            "nameRu": name_ru,
            "nameEn": name_en,
            "rarity": int(m_ru.get("rank") or 1),
            "category": cat,
            "icon": icon,
            "iconUrl": f"{YATTA_BASE}/assets/UI/{icon}.png" if icon else "",
            "craftFromId": None,
            "days": material_days.get(mid, []),
            "dungeonNameRu": d_names[0] if d_names else None,
            "dungeonNameEn": d_names[1] if d_names else None,
        }
    infer_craft_chains(materials_out)

    # Fetch character details RU + EN concurrently
    char_ids = sorted(avatars_ru.keys())
    print(f"[3/7] Fetching {len(char_ids)} character details (RU & EN)...")
    char_details_ru: dict[str, dict[str, Any]] = {}
    char_details_en: dict[str, dict[str, Any]] = {}

    def _fetch_char(args: tuple[str, str]) -> tuple[str, str, dict[str, Any] | None]:
        lang, cid = args
        res = fetch_json(f"{YATTA_BASE}/api/v2/{lang}/avatar/{cid}")
        return lang, cid, (res or {}).get("data")

    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
        tasks = [("ru", cid) for cid in char_ids] + [("en", cid) for cid in char_ids]
        for lang, cid, data in pool.map(_fetch_char, tasks):
            if data:
                if lang == "ru":
                    char_details_ru[cid] = data
                else:
                    char_details_en[cid] = data

    characters_ru: list[dict[str, Any]] = []
    characters_en: list[dict[str, Any]] = []
    boss_drop_to_chars: dict[str, list[str]] = {}

    for cid in char_ids:
        en_sum = avatars_en.get(cid) or avatars_ru[cid]
        if cid in char_details_ru:
            rec_ru = build_character_record(cid, avatars_ru[cid], en_sum, char_details_ru[cid], avatar_curve, "ru", config)
            characters_ru.append(rec_ru)
            # Map boss/weekly material drops to characters
            for stage in rec_ru["ascensionCosts"]:
                for mid in stage["items"].keys():
                    if mid in materials_out and materials_out[mid]["category"] in ("boss", "weekly"):
                        boss_drop_to_chars.setdefault(mid, [])
                        if cid not in boss_drop_to_chars[mid]:
                            boss_drop_to_chars[mid].append(cid)
            for tc in rec_ru["talentCosts"]:
                for mid in tc["items"].keys():
                    if mid in materials_out and materials_out[mid]["category"] == "weekly":
                        boss_drop_to_chars.setdefault(mid, [])
                        if cid not in boss_drop_to_chars[mid]:
                            boss_drop_to_chars[mid].append(cid)
        if cid in char_details_en:
            rec_en = build_character_record(cid, en_sum, en_sum, char_details_en[cid], avatar_curve, "en", config)
            characters_en.append(rec_en)

    # Fetch weapon details RU + EN concurrently
    weapon_ids = sorted(weapons_ru.keys())
    print(f"[4/7] Fetching {len(weapon_ids)} weapon details (RU & EN)...")
    weapon_details_ru: dict[str, dict[str, Any]] = {}
    weapon_details_en: dict[str, dict[str, Any]] = {}

    def _fetch_weapon(args: tuple[str, str]) -> tuple[str, str, dict[str, Any] | None]:
        lang, wid = args
        res = fetch_json(f"{YATTA_BASE}/api/v2/{lang}/weapon/{wid}")
        return lang, wid, (res or {}).get("data")

    with concurrent.futures.ThreadPoolExecutor(max_workers=14) as pool:
        tasks = [("ru", wid) for wid in weapon_ids] + [("en", wid) for wid in weapon_ids]
        for lang, wid, data in pool.map(_fetch_weapon, tasks):
            if data:
                if lang == "ru":
                    weapon_details_ru[wid] = data
                else:
                    weapon_details_en[wid] = data

    weapons_out_ru: list[dict[str, Any]] = []
    weapons_out_en: list[dict[str, Any]] = []
    for wid in weapon_ids:
        en_sum = weapons_en.get(wid) or weapons_ru[wid]
        if wid in weapon_details_ru:
            weapons_out_ru.append(build_weapon_record(wid, weapons_ru[wid], en_sum, weapon_details_ru[wid], weapon_curve, "ru", config))
        if wid in weapon_details_en:
            weapons_out_en.append(build_weapon_record(wid, en_sum, en_sum, weapon_details_en[wid], weapon_curve, "en", config))

    # Lunaris Beta characters, beta materials & beta buffs on existing characters
    lunaris_beta_ver: str | None = None
    try:
        v_obj = fetch_json(f"{LUNARIS_BASE}/data/version.json", retries=2, timeout=12)
        if isinstance(v_obj, dict) and v_obj.get("version"):
            lunaris_beta_ver = str(v_obj["version"])
            lunaris_live_ver = find_lunaris_live_version(v_obj.get("versions") or [], lunaris_beta_ver)
            cl = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/charlist.json", retries=2, timeout=15) or {}
            existing_ids = set(char_ids)
            beta_cids = [
                k for k in cl.keys()
                if k not in existing_ids and "_" not in k and "-" not in k and resolve_weapon_type(cl[k].get("weaponType"))
                and cl[k].get("weaponType") in WEAPON_TYPE_MAP
            ]
            referenced_beta_mat_ids: set[str] = set()
            for bcid in beta_cids:
                d_ru = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/ru/char/{bcid}.json", retries=1, timeout=12)
                d_en = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/en/char/{bcid}.json", retries=1, timeout=12)
                if d_ru:
                    rec_b_ru = build_lunaris_beta_character(bcid, cl[bcid], d_ru, "ru", config, lunaris_beta_ver)
                    characters_ru.append(rec_b_ru)
                    for st in rec_b_ru["ascensionCosts"]:
                        referenced_beta_mat_ids.update(st["items"].keys())
                    for tc in rec_b_ru["talentCosts"]:
                        referenced_beta_mat_ids.update(tc["items"].keys())
                if d_en:
                    characters_en.append(build_lunaris_beta_character(bcid, cl[bcid], d_en, "en", config, lunaris_beta_ver))

            # Add any unreleased beta materials from Lunaris materiallist.json so calculator/planner never show raw IDs
            missing_mats = [m for m in referenced_beta_mat_ids if m not in materials_out]
            if missing_mats:
                mat_list = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/materiallist.json", retries=2, timeout=15) or {}
                qual_map = {"QUALITY_ORANGE": 5, "QUALITY_PURPLE": 4, "QUALITY_BLUE": 3, "QUALITY_GREEN": 2, "QUALITY_WHITE": 1}
                for mid in missing_mats:
                    lm = mat_list.get(mid)
                    if not isinstance(lm, dict):
                        continue
                    ic = str(lm.get("icon") or "")
                    nm_en = clean_game_text(lm.get("enName") or mid)
                    nm_ru = clean_game_text(lm.get("ruName") or nm_en)
                    rar = qual_map.get(str(lm.get("qualityType") or ""), 4)
                    cat = classify_material(mid, {"rank": rar, "type": lm.get("type")}, material_days)
                    materials_out[mid] = {
                        "id": mid,
                        "goodKey": to_good_key(nm_en),
                        "nameRu": nm_ru,
                        "nameEn": nm_en,
                        "rarity": rar,
                        "category": cat,
                        "icon": ic,
                        "iconUrl": f"{LUNARIS_BASE}/data/assets/items/{ic}.png" if ic else "",
                        "craftFromId": None,
                        "days": material_days.get(mid, []),
                        "dungeonNameRu": None,
                        "dungeonNameEn": None,
                    }
                infer_craft_chains(materials_out)

            # Detect real beta buffs on existing characters (diffing Lunaris live_ver vs lunaris_beta_ver)
            buffed_count = 0
            if lunaris_live_ver:
                en_by_id = {c["id"]: c for c in characters_en}
                ru_by_id = {c["id"]: c for c in characters_ru}
                candidate_existing = [
                    cid for cid in cl.keys()
                    if cid in en_by_id and not cid.startswith("10000005") and not cid.startswith("10000007")
                ]

                def _fetch_lunaris_pair(args: tuple[str, str]) -> tuple[str, dict[str, Any] | None, dict[str, Any] | None]:
                    lang_code, cid = args
                    live_d = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_live_ver}/{lang_code}/char/{cid}.json", retries=1, timeout=12)
                    beta_d = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/{lang_code}/char/{cid}.json", retries=1, timeout=12)
                    return cid, live_d, beta_d

                overrides = config.get("talentLevelOverrides") or {}
                buffed_cids: list[str] = []
                with concurrent.futures.ThreadPoolExecutor(max_workers=16) as pool:
                    for cid, live_en, beta_en in pool.map(_fetch_lunaris_pair, [("en", cid) for cid in candidate_existing]):
                        if live_en and beta_en:
                            if compute_beta_buff_overlay(en_by_id[cid], live_en, beta_en, overrides, lunaris_beta_ver):
                                buffed_cids.append(cid)

                if buffed_cids:
                    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
                        for cid, live_ru, beta_ru in pool.map(_fetch_lunaris_pair, [("ru", cid) for cid in buffed_cids]):
                            if live_ru and beta_ru and cid in ru_by_id:
                                compute_beta_buff_overlay(ru_by_id[cid], live_ru, beta_ru, overrides, lunaris_beta_ver)
                    buffed_count = len(buffed_cids)
            print(f"    Lunaris beta {lunaris_beta_ver} (vs {lunaris_live_ver}): added {len(beta_cids)} new beta chars, {buffed_count} buffed existing chars.")
    except Exception as exc:
        print(f"    Lunaris beta optional fetch skipped: {exc}")

    # Apply manual beta_overrides if any
    for extra_c in beta_overrides.get("characters") or []:
        if extra_c.get("id") and extra_c["id"] not in {c["id"] for c in characters_ru}:
            characters_ru.append(extra_c)
            characters_en.append(extra_c)

    # Fetch Bosses (Weekly + World Bosses from Yatta + ALL Local Legends from EN Wiki)
    print("[5/7] Building Bosses & ALL Local Legends (Yatta drops + Wiki resistances/immunities)...")
    boss_candidates: list[str] = []
    world_boss_keywords = (
        "hypostasis", "regisvine", "oceanid", "maguu", "manifestation", "wolflord",
        "primo geovishap", "perpetual mechanical",
        "bathysmal", "ruin serpent", "aeonblight", "jadeplume", "algorithm", "setekh",
        "baptist", "icewind", "emperor of fire", "experimental field", "millennial pearl",
        "hydro tulpa", "solitary suanni", "legatus golem", "gluttonous yumkasaur",
        "goldflame qucusaur", "secret source", "tenebrous papilla", "wayward hermetic",
        "lava dragon", "overseer", "radiant", "frostnight", "knuckle", "duckle",
        "landrover", "mechanized fortress", "fallen vigil", "precursor",
        "whisperer of nightmares", "immortal construct", "chimeric winged lion",
        "guardian blade of drifting snow", "wavebinder", "chimeric shellspinner",
    )
    for mid, m_en in mons_en.items():
        mtype = str(m_en.get("type") or "")
        mname = str(m_en.get("name") or "").lower()
        if mtype == "BOSS" or mid.startswith("29") or any(kw in mname for kw in world_boss_keywords):
            boss_candidates.append(mid)

    boss_details_ru: dict[str, dict[str, Any]] = {}
    boss_details_en: dict[str, dict[str, Any]] = {}

    def _fetch_mon(args: tuple[str, str]) -> tuple[str, str, dict[str, Any] | None]:
        lang, mid = args
        res = fetch_json(f"{YATTA_BASE}/api/v2/{lang}/monster/{mid}", retries=2, timeout=15)
        return lang, mid, (res or {}).get("data")

    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
        btasks = [("ru", mid) for mid in boss_candidates] + [("en", mid) for mid in boss_candidates]
        for lang, mid, data in pool.map(_fetch_mon, btasks):
            if data:
                if lang == "ru":
                    boss_details_ru[mid] = data
                else:
                    boss_details_en[mid] = data

    # Filter down to actual Weekly + World Boss records first
    raw_boss_records: list[dict[str, Any]] = []
    for mid in sorted(boss_candidates):
        d_ru = boss_details_ru.get(mid)
        d_en = boss_details_en.get(mid)
        if not d_ru:
            continue
        entries = list((d_ru.get("entries") or {}).values())
        entry = entries[0] if entries else {}
        etype = str(entry.get("type") or "")
        is_weekly = str(mons_en[mid].get("type") or "") == "BOSS" or mid.startswith("29")
        if not is_weekly and etype != "MONSTER_BOSS":
            continue
        name_ru = clean_game_text(d_ru.get("name"))
        name_en = clean_game_text((d_en or {}).get("name") or d_ru.get("name"))
        wiki_page_en = WEEKLY_BOSS_WIKI_PAGES.get(mid, name_en)
        raw_boss_records.append(
            {
                "id": mid,
                "isWeekly": is_weekly,
                "dRu": d_ru,
                "dEn": d_en or {},
                "entries": entries,
                "entry": entry,
                "nameRu": name_ru,
                "nameEn": name_en,
                "wikiPageEn": wiki_page_en,
            }
        )

    # Parse ALL Local Legends dynamically from EN Wiki
    all_local_legends = parse_all_local_legends_from_wiki(mons_en, mons_ru)
    print(f"    Discovered {len(raw_boss_records)} Weekly/World bosses + {len(all_local_legends)} Local Legends across all regions")

    # Fetch EN Wiki pages for Enemy Stats (resistances & true immunities), RU langlinks & RU names
    en_pages_needed = sorted(
        {
            *(b["wikiPageEn"] for b in raw_boss_records if b["wikiPageEn"]),
            *(leg["wikiPageEn"] for leg in all_local_legends if leg["wikiPageEn"]),
        }
    )
    en_wiki_cache: dict[str, dict[str, Any] | None] = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
        for pg, bundle in zip(en_pages_needed, pool.map(lambda p: fetch_wiki_page_bundle(p, "en"), en_pages_needed)):
            en_wiki_cache[pg] = bundle

    # Batch-check existing RU Wiki titles for clean Russian Wiki URLs
    ru_title_candidates: list[str] = []
    for b in raw_boss_records:
        ru_title_candidates.append(b["nameRu"])
        eb = en_wiki_cache.get(b["wikiPageEn"])
        if eb and eb.get("ruTitle"):
            ru_title_candidates.append(eb["ruTitle"])
    for leg in all_local_legends:
        cur = curated_legends_by_en.get(leg["nameEn"].strip('"').lower())
        ru_nm = (
            (cur or {}).get("nameRu")
            or LOCAL_LEGEND_RU_NAMES.get(leg["nameEn"].lower())
            or LOCAL_LEGEND_RU_NAMES.get(leg["nameEn"].strip('"').lower())
            or ""
        )
        if ru_nm:
            ru_title_candidates.append(ru_nm.strip("«»"))
        eb = en_wiki_cache.get(leg["wikiPageEn"])
        if eb and eb.get("ruTitle"):
            ru_title_candidates.append(eb["ruTitle"])

    ru_existing_map = batch_check_ru_wiki_titles(ru_title_candidates)
    print(f"    Resolved Wiki metadata: EN={sum(1 for v in en_wiki_cache.values() if v)}/{len(en_pages_needed)}, RU links={len(set(ru_existing_map.values()))}")

    bosses_out: list[dict[str, Any]] = []
    for rec in raw_boss_records:
        mid = rec["id"]
        d_ru = rec["dRu"]
        d_en = rec["dEn"]
        entry = rec["entry"]
        entries = rec["entries"]
        name_ru = rec["nameRu"]
        name_en = rec["nameEn"]

        raw_res = entry.get("resistance") or {}
        res_map: dict[str, int] = {
            "Pyro": int(round(float(raw_res.get("fireSubHurt") or 0.1) * 100)),
            "Hydro": int(round(float(raw_res.get("waterSubHurt") or 0.1) * 100)),
            "Anemo": int(round(float(raw_res.get("windSubHurt") or 0.1) * 100)),
            "Electro": int(round(float(raw_res.get("elecSubHurt") or 0.1) * 100)),
            "Dendro": int(round(float(raw_res.get("grassSubHurt") or 0.1) * 100)),
            "Cryo": int(round(float(raw_res.get("iceSubHurt") or 0.1) * 100)),
            "Geo": int(round(float(raw_res.get("rockSubHurt") or 0.1) * 100)),
            "Physical": int(round(float(raw_res.get("physicalSubHurt") or 0.1) * 100)),
        }

        en_bundle = en_wiki_cache.get(rec["wikiPageEn"])
        immunities: list[str] = list(INNATE_IMMUNITIES.get(name_en.lower(), []))
        wiki_url_en = wiki_url(en_bundle["title"], "en") if en_bundle else wiki_url(rec["wikiPageEn"], "en")

        if en_bundle and en_bundle.get("wikitext"):
            w_res, w_imm = parse_wiki_enemy_stats(en_bundle["wikitext"], prefer_local_legend=False)
            for im in w_imm:
                if im not in immunities:
                    immunities.append(im)
            if w_res:
                res_map.update(w_res)

        # Remove immune elements from numeric resistances (NEVER display 100% for true immunity!)
        for im in immunities:
            res_map.pop(im, None)

        ru_wiki_title = ru_existing_map.get(name_ru) or (
            ru_existing_map.get(en_bundle["ruTitle"]) if en_bundle and en_bundle.get("ruTitle") else None
        )
        wiki_url_ru = wiki_url(ru_wiki_title, "ru") if ru_wiki_title else ""

        # Aggregate drop material IDs across ALL sub-entries (fixes Doctor 29130201 & Matrix 29170101!)
        # Order weekly & boss signature drops BEFORE gems so signature drops are never truncated.
        primary_drops: list[str] = []
        gem_drops: list[str] = []
        boss_drop_fallbacks = {
            "29122000": ["113073", "113074", "113075"],  # The Game Before the Gate: Knight / Rook / Queen
            "26050801": ["113032"],                      # Bolteater Bathysmal Vishap: Dragonheir's False Fin
        }
        for sub_e in entries:
            raw_rewards = sub_e.get("reward") if isinstance(sub_e, dict) else None
            if not isinstance(raw_rewards, dict):
                continue
            for rid in raw_rewards.keys():
                srid = str(rid)
                mat = materials_out.get(srid)
                if not mat:
                    continue
                cat = mat.get("category")
                if cat in ("weekly", "boss") and srid not in primary_drops:
                    primary_drops.append(srid)
                elif cat == "gem" and srid not in gem_drops:
                    gem_drops.append(srid)
        if not primary_drops and mid in boss_drop_fallbacks:
            for fid in boss_drop_fallbacks[mid]:
                if fid in materials_out and fid not in primary_drops:
                    primary_drops.append(fid)
        drop_ids = (primary_drops + gem_drops)[:12]

        linked_chars: list[str] = []
        for did in primary_drops + gem_drops:
            for cid in boss_drop_to_chars.get(did, []):
                if cid not in linked_chars:
                    linked_chars.append(cid)

        icon = str(d_ru.get("icon") or "")
        bosses_out.append(
            {
                "id": mid,
                "nameRu": name_ru,
                "nameEn": name_en,
                "category": "weekly" if rec["isWeekly"] else "world",
                "region": "",
                "iconUrl": f"{YATTA_BASE}/assets/UI/monster/{icon}.png" if icon else "",
                "descriptionRu": smart_trim(clean_game_text(d_ru.get("description")), 900),
                "descriptionEn": smart_trim(clean_game_text(d_en.get("description")), 900),
                "resistances": res_map,
                "immunities": immunities,
                # Auto-parsed Wiki combat mechanics intentionally hidden until curated boss guides land
                "mechanicsRu": "",
                "mechanicsEn": "",
                "tacticsRu": "",
                "tacticsEn": "",
                "wikiUrlEn": wiki_url_en,
                "wikiUrlRu": wiki_url_ru,
                "dropMaterialIds": drop_ids,
                "characterIds": linked_chars[:30],
            }
        )

    # Build ALL Local Legends with real icons, localized RU names, true immunities & clean Wiki links
    for leg in all_local_legends:
        name_en = leg["nameEn"]
        lookup_key = name_en.strip('"').lower()
        curated = curated_legends_by_en.get(lookup_key) or {}
        en_bundle = en_wiki_cache.get(leg["wikiPageEn"])

        ol_ru = extract_ru_other_language(en_bundle["wikitext"]) if en_bundle and en_bundle.get("wikitext") else ""
        name_ru = (
            curated.get("nameRu")
            or LOCAL_LEGEND_RU_NAMES.get(name_en.lower())
            or LOCAL_LEGEND_RU_NAMES.get(lookup_key)
            or ol_ru
            or name_en
        )

        res_map: dict[str, int] = {
            "Pyro": 10, "Hydro": 10, "Anemo": 10, "Electro": 10,
            "Dendro": 10, "Cryo": 10, "Geo": 10, "Physical": 10,
        }
        immunities: list[str] = list(INNATE_IMMUNITIES.get(lookup_key, []))
        for cim in curated.get("immunities") or []:
            if cim not in immunities:
                immunities.append(cim)

        wiki_url_en = wiki_url(en_bundle["title"], "en") if en_bundle else wiki_url(leg["wikiPageEn"], "en")
        if en_bundle and en_bundle.get("wikitext"):
            w_res, w_imm = parse_wiki_enemy_stats(en_bundle["wikitext"], prefer_local_legend=True)
            for im in w_imm:
                if im not in immunities:
                    immunities.append(im)
            if w_res:
                res_map = w_res

        for im in immunities:
            res_map.pop(im, None)

        ru_clean_key = name_ru.strip("«»")
        ru_wiki_title = ru_existing_map.get(ru_clean_key) or (
            ru_existing_map.get(en_bundle["ruTitle"]) if en_bundle and en_bundle.get("ruTitle") else None
        )
        wiki_url_ru = wiki_url(ru_wiki_title, "ru") if ru_wiki_title else ""

        icon_url = f"{YATTA_BASE}/assets/UI/monster/{leg['iconName']}.png" if leg["iconName"] else curated.get("iconUrl", "")
        desc_ru = curated.get("descriptionRu") or ""
        desc_en = leg["titleEn"] or ""

        bosses_out.append(
            {
                "id": leg["id"],
                "nameRu": name_ru,
                "nameEn": name_en,
                "category": "legend",
                "region": leg["region"],
                "iconUrl": icon_url,
                "descriptionRu": desc_ru,
                "descriptionEn": desc_en,
                "resistances": res_map,
                "immunities": immunities,
                "mechanicsRu": "",
                "mechanicsEn": "",
                "tacticsRu": "",
                "tacticsEn": "",
                "wikiUrlEn": wiki_url_en,
                "wikiUrlRu": wiki_url_ru,
                "dropMaterialIds": [],
                "characterIds": [],
            }
        )

    # Parse KQM Quick Guides (clean structured parser + weapon/artifact ID recommendations!)
    print("[6/7] Fetching KQM Quick Guides (clean structured parser + recommended gear IDs)...")
    weapons_by_type, art_entries, abbrev_to_id = build_kqm_matchers(weapons_out_en, artifacts_out)
    slug_overrides = config.get("kqmSlugOverrides") or {}
    kqm_homepage = fetch_text(KQM_HOME, retries=2, timeout=20) or ""
    discovered_slugs: dict[str, str] = {}
    if kqm_homepage:
        hsoup = BeautifulSoup(kqm_homepage, "lxml")
        for a in hsoup.select('a[href*="/q/"]'):
            href = a.get("href") or ""
            m = re.search(r"/q/([a-z0-9-]+)-quickguide/?", href)
            if m:
                slug = m.group(1)
                full_url = href if href.startswith("http") else f"https://keqingmains.com{href}"
                discovered_slugs[slug] = full_url

    # Match each character to KQM slug + weapon type
    kqm_targets: list[tuple[str, str, str, str]] = []
    for c_en in characters_en:
        cid = c_en["id"]
        if cid.startswith("10000007-"):
            aether_cid = cid.replace("10000007-", "10000005-")
            slug = slug_overrides.get(aether_cid)
        else:
            slug = slug_overrides.get(cid)
        if not slug:
            en_slug = re.sub(r"[^a-z0-9]+", "-", c_en["name"].lower()).strip("-")
            parts = en_slug.split("-")
            if en_slug in discovered_slugs:
                slug = en_slug
            elif parts and parts[-1] in discovered_slugs:
                slug = parts[-1]
            elif parts and parts[0] in discovered_slugs:
                slug = parts[0]
        if slug and slug in discovered_slugs:
            kqm_targets.append((cid, slug, discovered_slugs[slug], str(c_en.get("weaponType") or "Sword")))

    # Deduplicate fetches by (slug, url, weaponType) so Lumine/Aether don't fetch twice
    slug_meta: dict[str, tuple[str, str]] = {}
    for _, slug, url, wtype in kqm_targets:
        if slug not in slug_meta:
            slug_meta[slug] = (url, wtype)
    unique_slugs = sorted((slug, url, wtype) for slug, (url, wtype) in slug_meta.items())
    parsed_by_slug: dict[str, dict[str, Any]] = {}

    def _fetch_kqm(item: tuple[str, str, str]) -> tuple[str, dict[str, Any]]:
        slug, url, wtype = item
        return slug, parse_kqm_guide("", slug, url, wtype, weapons_by_type, art_entries, abbrev_to_id)

    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        for slug, guide in pool.map(_fetch_kqm, unique_slugs):
            parsed_by_slug[slug] = guide

    kqm_guides_out: dict[str, dict[str, Any]] = {}
    tier_counts = {1: 0, 2: 0, 3: 0}
    for cid, slug, _, _ in kqm_targets:
        g = dict(parsed_by_slug[slug])
        g["characterId"] = cid
        kqm_guides_out[cid] = g
        tier_counts[g["fallbackTier"]] = tier_counts.get(g["fallbackTier"], 0) + 1

    kqm_report = {
        "discoveredOnHomepage": len(discovered_slugs),
        "matchedCharacters": len(kqm_guides_out),
        "tier1Structured": tier_counts[1],
        "tier2RawSections": tier_counts[2],
        "tier3LinkFallback": tier_counts[3],
        "withRecommendedWeapons": sum(1 for g in kqm_guides_out.values() if g.get("recommendedWeaponIds")),
        "withRecommendedArtifacts": sum(1 for g in kqm_guides_out.values() if g.get("recommendedArtifactSetIds")),
    }

    # Fetch Promo Codes
    print("[7/7] Fetching Promo Codes...")
    promo_out: list[dict[str, Any]] = []
    try:
        promo_raw = fetch_json(PROMO_URL, retries=2, timeout=15)
        items = promo_raw.get("codes") if isinstance(promo_raw, dict) else (promo_raw if isinstance(promo_raw, list) else [])
        for p in items or []:
            code = str(p.get("code") or "").strip().upper()
            if not code:
                continue
            rewards = p.get("rewards") or []
            if isinstance(rewards, str):
                rewards = [rewards]
            promo_out.append(
                {
                    "code": code,
                    "rewards": [str(r) for r in rewards],
                    "status": "active",
                }
            )
    except Exception as exc:
        print(f"    Promo codes fetch warning: {exc}")

    # Write all generated JSON files
    now_iso = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    data_ver = dt.datetime.now(dt.timezone.utc).strftime("%Y.%m.%d")

    files_to_write: dict[str, Any] = {
        "config.json": config,
        "characters_ru.json": characters_ru,
        "characters_en.json": characters_en,
        "weapons_ru.json": weapons_out_ru,
        "weapons_en.json": weapons_out_en,
        "artifacts.json": artifacts_out,
        "materials.json": materials_out,
        "dungeons.json": {"byDay": dungeons_by_day, "materialDays": material_days},
        "kqm_guides.json": kqm_guides_out,
        "kqm_report.json": kqm_report,
        "bosses.json": bosses_out,
        "promo_codes.json": promo_out,
    }

    manifest = {
        "schemaVersion": 2,
        "generatedAt": now_iso,
        "dataVersion": data_ver,
        "lunarisBetaVersion": lunaris_beta_ver,
        "counts": {
            "charactersRu": len(characters_ru),
            "charactersEn": len(characters_en),
            "weaponsRu": len(weapons_out_ru),
            "weaponsEn": len(weapons_out_en),
            "artifactSets": len(artifacts_out),
            "materials": len(materials_out),
            "bosses": len(bosses_out),
            "kqmGuides": len(kqm_guides_out),
            "promoCodes": len(promo_out),
        },
        "files": list(files_to_write.keys()),
    }
    files_to_write["manifest.json"] = manifest

    for fname, payload in files_to_write.items():
        (out_dir / fname).write_text(
            json.dumps(payload, ensure_ascii=False, separators=(",", ":")),
            encoding="utf-8",
        )

    if seed_dir:
        seed_dir.mkdir(parents=True, exist_ok=True)
        for fname in files_to_write.keys():
            shutil.copy2(out_dir / fname, seed_dir / fname)

    elapsed = time.time() - t0
    print(f"Sync completed in {elapsed:.1f}s -> {out_dir}")
    print("Manifest counts:", json.dumps(manifest["counts"], ensure_ascii=False))
    print("KQM report:", json.dumps(kqm_report, ensure_ascii=False))

    if verify:
        return run_verification(out_dir, characters_ru, characters_en, weapons_out_ru, artifacts_out, bosses_out, kqm_guides_out, promo_out)
    return 0


def run_verification(
    out_dir: Path,
    characters_ru: list[dict[str, Any]],
    characters_en: list[dict[str, Any]],
    weapons_ru: list[dict[str, Any]],
    artifacts_out: list[dict[str, Any]],
    bosses: list[dict[str, Any]],
    kqm_guides: dict[str, dict[str, Any]],
    promo_codes: list[dict[str, Any]],
) -> int:
    print("\n--- Running --verify checks ---")
    errors: list[str] = []

    if len(characters_ru) < 135 or len(characters_en) < 135:
        errors.append(f"Expected >=135 characters RU/EN, got RU={len(characters_ru)} EN={len(characters_en)}")
    if len(weapons_ru) < 180:
        errors.append(f"Expected >=180 weapons, got {len(weapons_ru)}")
    if len(artifacts_out) < 55:
        errors.append(f"Expected >=55 artifact sets, got {len(artifacts_out)}")
    if len(kqm_guides) < 100:
        errors.append(f"Expected >=100 KQM guides, got {len(kqm_guides)}")
    if len(bosses) < 90:
        errors.append(f"Expected >=90 bosses & local legends, got {len(bosses)}")
    if len(promo_codes) < 1:
        errors.append("Expected >=1 promo code from hoyo-codes.seria.moe")

    # Verify dictionary tooltips present on modern chars
    dict_chars = [c for c in characters_ru if c.get("dictionary")]
    if not dict_chars:
        errors.append("No character had Yatta dictionary tooltips parsed")
    else:
        print(f"OK: {len(dict_chars)} characters carry verbatim Yatta dictionary tooltips")

    # Verify Lv.10 & Lv.13 scalings and extraData +3 on Clorinde (10000098), Tartaglia (10000033), Lyney (10000084)
    by_id = {c["id"]: c for c in characters_ru}
    for cid, expected_c3, expected_c5 in [("10000098", 2, 9), ("10000033", 2, 9), ("10000084", 1, 9)]:
        ch = by_id.get(cid)
        if not ch:
            errors.append(f"Missing expected character {cid}")
            continue
        c3 = next((c for c in ch["constellations"] if c["index"] == 3), None)
        c5 = next((c for c in ch["constellations"] if c["index"] == 5), None)
        if not c3 or c3.get("extraTalentIndex") != expected_c3:
            errors.append(f"{cid} C3 extraTalentIndex expected {expected_c3}, got {c3}")
        if not c5 or c5.get("extraTalentIndex") != expected_c5:
            errors.append(f"{cid} C5 extraTalentIndex expected {expected_c5}, got {c5}")
        combat = [t for t in ch["talents"] if t["talentIndex"] in (1, 2, 9)]
        if len(combat) < 3 or not all(t["scalings10"] and t["scalings13"] for t in combat):
            errors.append(f"{cid} missing Lv.10 or Lv.13 scalings on combat talents")
    print("OK: Verified Clorinde, Tartaglia, Lyney C3/C5 extraTalentIndex and Lv.10/Lv.13 scalings")

    # Verify weaponType mapping across all 5 types + specific iconic weapons (Amos' Bow MUST be Bow!)
    w_by_id = {w["id"]: w for w in weapons_ru}
    w_type_counts: dict[str, int] = {}
    for w in weapons_ru:
        wt = w.get("weaponType", "")
        w_type_counts[wt] = w_type_counts.get(wt, 0) + 1
    for wt in ("Sword", "Claymore", "Polearm", "Catalyst", "Bow"):
        if w_type_counts.get(wt, 0) < 20:
            errors.append(f"Expected >=20 weapons of type {wt}, got {w_type_counts}")
    for wid, expected_type in [("15502", "Bow"), ("12502", "Claymore"), ("13501", "Polearm"), ("14502", "Catalyst"), ("11401", "Sword")]:
        w = w_by_id.get(wid)
        if not w or w.get("weaponType") != expected_type:
            errors.append(f"Weapon {wid} expected type {expected_type}, got {w.get('weaponType') if w else None}")
    print(f"OK: Verified all 5 weapon types {w_type_counts} including Amos' Bow (15502) == Bow")

    # Verify Exaiphanes Blade (11521) & Favonius Sword (11401) R1/R5 rules
    w_fav = w_by_id.get("11401")
    w_exa = w_by_id.get("11521")
    if not w_fav or "/" not in w_fav.get("passiveR1R5", ""):
        errors.append(f"Favonius Sword (11401) missing R1/R5 slash merge: {w_fav}")
    if not w_exa or not w_exa.get("passiveR1R5", "").startswith("R1:"):
        errors.append(f"Exaiphanes Blade (11521) expected structural R1:/R5: split, got: {w_exa.get('passiveR1R5') if w_exa else None}")
    print("OK: Verified 11401 (R1/R5 slash) and 11521 (Exaiphanes Blade structural R1:/R5:)")

    # Verify Lunaris Beta characters have full kits & costs, and real beta buffs are detected without wording-only noise
    beta_chars = [c for c in characters_ru if c.get("beta")]
    for bc in beta_chars:
        combat = [t for t in bc.get("talents") or [] if t.get("talentIndex") in (1, 2, 9)]
        if len(combat) < 3 or not all(t.get("description") and t.get("scalings10") for t in combat):
            errors.append(f"Beta character {bc['id']} ({bc['name']}) missing full combat talents/scalings")
        if len(bc.get("constellations") or []) < 6:
            errors.append(f"Beta character {bc['id']} ({bc['name']}) has <6 constellations")
    buffed_chars = [c for c in characters_ru if c.get("hasBetaBuffs")]
    print(f"OK: Verified {len(beta_chars)} beta characters with full kits & {len(buffed_chars)} existing characters with real beta buffs")
    # Ensure wording-only diff (Anastasya 10000149) is NOT falsely flagged as a beta buff
    anastasya = by_id.get("10000149")
    if anastasya and anastasya.get("hasBetaBuffs"):
        errors.append("Anastasya (10000149) was falsely flagged with hasBetaBuffs for wording-only diff!")

    # Verify KQM guides: clean Teams (no combo glossary), no mid-word truncation, and recommended weapon/artifact IDs
    sandrone_kqm = next((g for g in kqm_guides.values() if g.get("slug") == "sandrone"), None)
    if sandrone_kqm:
        teams_blob = " ".join(sandrone_kqm.get("teams") or [])
        if "N = Normal Attack" in teams_blob or "tE = Tap Skill" in teams_blob:
            errors.append("Sandrone KQM teams still contain leaked combo glossary!")
        if not sandrone_kqm.get("recommendedWeaponIds") or not sandrone_kqm.get("recommendedArtifactSetIds"):
            errors.append(f"Sandrone KQM missing matched weapon/artifact IDs: w={sandrone_kqm.get('recommendedWeaponIds')} a={sandrone_kqm.get('recommendedArtifactSetIds')}")
        if not sandrone_kqm.get("playstyles") or not sandrone_kqm.get("constellationsList") or not sandrone_kqm.get("teamItems"):
            errors.append("Sandrone KQM missing playstyles/constellationsList/teamItems")
        print(
            f"OK: Sandrone KQM verified — playstyles={len(sandrone_kqm['playstyles'])}, "
            f"cons={len(sandrone_kqm['constellationsList'])}, weapons={len(sandrone_kqm['recommendedWeaponIds'])}, "
            f"artifacts={len(sandrone_kqm['recommendedArtifactSetIds'])}, teams={len(sandrone_kqm['teamItems'])}"
        )

    # Verify Bosses & Local Legends: full roster, weekly boss drops + chars (incl. Doctor & Matrix), zero auto-parsed mechanics, true immunities
    legends = [b for b in bosses if b.get("category") == "legend"]
    weekly_bosses = [b for b in bosses if b.get("category") == "weekly"]
    if len(legends) < 50:
        errors.append(f"Expected >=50 Local Legends across all regions, got {len(legends)}")
    else:
        print(f"OK: {len(legends)} Local Legends parsed across regions: {sorted({b.get('region', '') for b in legends})}")

    boss_by_id = {b["id"]: b for b in bosses}
    for wb in weekly_bosses:
        if not wb.get("dropMaterialIds"):
            errors.append(f"Weekly boss {wb['id']} ({wb['nameEn']}) has empty dropMaterialIds!")
    for special_id in ("29130201", "29170101"):
        sb = boss_by_id.get(special_id)
        if sb and (not sb.get("dropMaterialIds") or not sb.get("characterIds")):
            errors.append(f"Weekly boss {special_id} ({sb['nameEn']}) missing drops or characterIds: drops={sb.get('dropMaterialIds')} chars={sb.get('characterIds')}")
    print(f"OK: Verified dropMaterialIds on all {len(weekly_bosses)} Weekly Bosses (incl. Doctor & Matrix)")

    for b in bosses:
        if b.get("mechanicsRu") or b.get("mechanicsEn") or b.get("tacticsRu") or b.get("tacticsEn"):
            errors.append(f"Boss {b['id']} still has auto-parsed mechanics/tactics enabled")
        if not b.get("iconUrl"):
            errors.append(f"Boss/Legend {b['id']} ({b['nameEn']}) missing iconUrl")
        for im in b.get("immunities") or []:
            if b.get("resistances", {}).get(im) == 100:
                errors.append(f"Boss/Legend {b['nameEn']} has both immunity and 100% resist for {im}")

    boss_by_en = {b["nameEn"].strip('"').lower(): b for b in bosses}
    for key_en, expected_imm in [
        ("vivianne of the lake", "Hydro"),
        ("ninianne of the lake", "Hydro"),
        ("hydro tulpa", "Hydro"),
        ("hydro hypostasis", "Hydro"),
        ("electro hypostasis", "Electro"),
        ("thunder manifestation", "Electro"),
        ("lupus boreas, dominator of wolves", "Cryo"),
    ]:
        rec = boss_by_en.get(key_en)
        if not rec:
            errors.append(f"Missing expected boss/legend: {key_en}")
        elif expected_imm not in (rec.get("immunities") or []):
            errors.append(f"{key_en} missing expected true immunity {expected_imm}: immunities={rec.get('immunities')}")

    viv = boss_by_en.get("vivianne of the lake")
    if viv and "UI_MonsterIcon_Necalevia_Big.png" not in viv.get("iconUrl", ""):
        errors.append(f"Vivianne of the Lake has wrong iconUrl: {viv.get('iconUrl')}")
    print("OK: Verified true immunities (no 100% resist), hidden auto-mechanics, and Vivianne icon")

    # Verify HTTP 200 on ALL unique boss & Local Legend icon URLs concurrently
    unique_boss_icons = sorted({b["iconUrl"] for b in bosses if b.get("iconUrl")})
    broken_icons: list[tuple[int, str]] = []

    def _head_icon(u: str) -> tuple[int, str]:
        try:
            resp = SESSION.head(u, timeout=12)
            return resp.status_code, u
        except Exception:
            return 0, u

    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool:
        for code, u in pool.map(_head_icon, unique_boss_icons):
            if code != 200:
                broken_icons.append((code, u))
    if broken_icons:
        errors.append(f"{len(broken_icons)} boss/legend icons returned non-200: {broken_icons[:5]}")
    else:
        print(f"OK: Verified HTTP 200 on all {len(unique_boss_icons)} unique Boss & Local Legend icons")

    # Verify direct HTTP 200 on sample Yatta UI, reliquary, Lunaris beta, and pack.skowt.cc assets
    sample_assets = [
        f"{YATTA_BASE}/assets/UI/UI_AvatarIcon_Clorinde.png",
        f"{YATTA_BASE}/assets/UI/UI_EquipIcon_Sword_WeaponQuestSnezhnaya.png",
        f"{YATTA_BASE}/assets/UI/monster/UI_MonsterIcon_Dvalin.png",
        artifacts_out[0]["iconUrl"],
        "https://pack.skowt.cc/game/genshin-impact-icon-thumb.webp",
    ]
    for bc in beta_chars[:2]:
        if bc.get("iconUrl"):
            sample_assets.append(bc["iconUrl"])
    for url in sample_assets:
        r = requests.get(url, timeout=15, headers={"User-Agent": USER_AGENT})
        if r.status_code != 200:
            errors.append(f"Asset verification failed ({r.status_code}): {url}")
    print("OK: Verified direct HTTP 200 for Yatta UI, Reliquary, Lunaris beta & pack.skowt.cc assets")

    if errors:
        print("VERIFICATION FAILED:")
        for e in errors:
            print("  -", e)
        return 1
    print("ALL VERIFICATION CHECKS PASSED!")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="FYP Live Data Sync Pipeline")
    parser.add_argument("--out-dir", type=Path, default=ROOT_DIR / "data" / "generated")
    parser.add_argument("--seed-dir", type=Path, default=None)
    parser.add_argument("--verify", action="store_true")
    args = parser.parse_args()
    return sync_all(args.out_dir, args.seed_dir, args.verify)


if __name__ == "__main__":
    sys.exit(main())
