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
    }


def build_lunaris_beta_character(
    char_id: str,
    cl_item: dict[str, Any],
    detail: dict[str, Any],
    lang: str,
) -> dict[str, Any]:
    info = detail.get("info") or {}
    en_name = str(cl_item.get("enName") or info.get("name") or char_id)
    name = clean_game_text(info.get("name") or (cl_item.get("ruName") if lang == "ru" else en_name))
    rarity = 5 if str(cl_item.get("qualityType") or info.get("rarity") or "").endswith("ORANGE") else 4
    element = ELEMENT_MAP.get(str(cl_item.get("element") or info.get("element") or "None"), "None")
    weapon_type = WEAPON_TYPE_MAP.get(str(cl_item.get("weaponType") or info.get("weapon") or ""), "Sword")
    card_img = str(cl_item.get("CardImg") or "")
    icon = card_img.replace("UI_Gacha_", "UI_") if card_img else ""

    asc = cl_item.get("ascensionStats") or {}
    asc_stat_name = ""
    asc_stat_val = ""
    for k, v in asc.items():
        if k not in ("hp", "atk", "def"):
            asc_stat_name = k
            asc_stat_val = f"{v}%" if "%" in k else str(v)
            break

    talents_out: list[dict[str, Any]] = []
    skills = detail.get("skills") or detail.get("talents") or []
    if isinstance(skills, list):
        for idx, sk in enumerate(skills):
            if not isinstance(sk, dict):
                continue
            slot = "normal" if idx == 0 else ("skill" if idx == 1 else ("burst" if idx == 2 else "passive"))
            t_idx = 1 if idx == 0 else (2 if idx == 1 else (9 if idx == 2 else 0))
            talents_out.append(
                {
                    "slot": slot,
                    "talentIndex": t_idx,
                    "name": clean_game_text(sk.get("name")),
                    "description": clean_game_text(sk.get("description") or sk.get("desc")),
                    "icon": str(sk.get("icon") or ""),
                    "scalings10": [],
                    "scalings13": [],
                }
            )

    cons_out: list[dict[str, Any]] = []
    cons = detail.get("constellations") or []
    if isinstance(cons, list):
        for pos, c in enumerate(cons[:6], start=1):
            if not isinstance(c, dict):
                continue
            cons_out.append(
                {
                    "index": pos,
                    "name": clean_game_text(c.get("name")),
                    "description": clean_game_text(c.get("description") or c.get("desc")),
                    "icon": str(c.get("icon") or ""),
                    "extraTalentIndex": None,
                }
            )

    return {
        "id": char_id,
        "goodKey": to_good_key(en_name, char_id),
        "name": name,
        "title": "Beta" if lang == "en" else "Бета",
        "rarity": rarity,
        "element": element,
        "weaponType": weapon_type,
        "region": "",
        "icon": icon,
        "iconUrl": f"{YATTA_BASE}/assets/UI/{icon}.png" if icon else "",
        "beta": True,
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
        "ascensionCosts": [],
        "talentCosts": [],
        "talents": talents_out,
        "constellations": cons_out,
        "dictionary": [],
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
    w_type = WEAPON_TYPE_MAP.get(str(detail.get("type") or summary.get("type") or ""), "Sword")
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


def parse_kqm_guide(char_id: str, slug: str, url: str) -> dict[str, Any]:
    """
    Parse one KeqingMains Quick Guide with 3-tier per-guide fallback:
      Tier 1: structured sections (pros/cons, talents, ER, artifacts, weapons, teams, combos)
      Tier 2: cleaned rawSections
      Tier 3: clean link-only card fallback (never crashes sync_data.py!)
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

        h1 = article.select_one("h1")
        title = h1.get_text(" ", strip=True) if h1 else base_fallback["title"]

        # Infographic image if present
        info_url = None
        for img in article.select("img"):
            src = img.get("data-src") or img.get("src") or ""
            alt = (img.get("alt") or "").lower()
            if "infographic" in src.lower() or "infographic" in alt or "quick-guide" in src.lower():
                if src.startswith("http"):
                    info_url = src
                    break

        # Collect sections by headings
        sections: list[tuple[str, str, list[str]]] = []
        current_h = "Overview"
        current_texts: list[str] = []
        current_bullets: list[str] = []

        for elem in article.find_all(["h1", "h2", "h3", "p", "li", "tr"]):
            if elem.name in ("h1", "h2", "h3"):
                if current_texts or current_bullets:
                    sections.append((current_h, "\n".join(current_texts).strip(), current_bullets[:]))
                current_h = elem.get_text(" ", strip=True)
                current_texts = []
                current_bullets = []
            elif elem.name == "tr":
                cells = [c.get_text(" ", strip=True) for c in elem.find_all(["th", "td"]) if c.get_text(" ", strip=True)]
                if cells:
                    row_txt = " — ".join(cells)
                    if len(row_txt) > 3:
                        current_bullets.append(row_txt[:340])
            elif elem.name == "p":
                if elem.find_parent("tr") is not None:
                    continue
                txt = elem.get_text(" ", strip=True)
                if txt and len(txt) > 2:
                    current_texts.append(txt)
            elif elem.name == "li":
                if elem.find_parent("tr") is not None:
                    continue
                txt = elem.get_text(" ", strip=True)
                if txt and len(txt) > 2:
                    current_bullets.append(txt)

        if current_texts or current_bullets:
            sections.append((current_h, "\n".join(current_texts).strip(), current_bullets[:]))

        pros: list[str] = []
        cons: list[str] = []
        talent_prio = ""
        er_req = ""
        art_stats = ""
        art_sets: list[str] = []
        weapons: list[str] = []
        teams: list[str] = []
        combos = ""
        raw_sections: list[dict[str, str]] = []

        for heading, para, bullets in sections:
            hl = heading.lower()
            combined = para
            if bullets:
                b_txt = "\n".join(f"- {b}" for b in bullets[:12])
                combined = f"{para}\n{b_txt}".strip() if para else b_txt
            if not combined:
                continue
            if len(raw_sections) < 16 and hl not in ("infographic", "credits", "table of contents"):
                raw_sections.append({"heading": heading, "content": combined[:1400]})
            if hl == "pros":
                pros.extend(bullets[:6] or [para[:300]])
            elif hl == "cons":
                cons.extend(bullets[:6] or [para[:300]])
            elif "talent priority" in hl or ("level" in hl and "talent" in hl):
                talent_prio = combined[:600]
            elif "er requirement" in hl or "energy recharge" in hl:
                er_req = combined[:700]
            elif "artifact stats" in hl or "main stats" in hl:
                art_stats = combined[:700]
            elif "artifact sets" in hl:
                art_sets.extend(bullets[:8] or [p[:220] for p in para.split("\n")[:6] if p])
            elif "weapon" in hl and len(weapons) < 10:
                weapons.extend(bullets[:8] or [p[:220] for p in para.split("\n")[:6] if p])
            elif ("team" in hl or "archetype" in hl) and len(teams) < 10:
                teams.extend(bullets[:8] or [p[:220] for p in para.split("\n")[:6] if p])
            elif "combo" in hl or "rotation" in hl or "mechanic" in hl:
                if not combos:
                    combos = combined[:700]

        has_structured = any([talent_prio, er_req, art_stats, art_sets, weapons, teams])
        tier = 1 if has_structured else (2 if raw_sections else 3)

        ver_match = re.search(r"(?:Updated for|Version)\s+([0-9]+\.[0-9]+|Luna\s+[IVX]+)", article.get_text(" ", strip=True)[:800], re.IGNORECASE)
        updated_ver = ver_match.group(1) if ver_match else None

        return {
            "characterId": char_id,
            "slug": slug,
            "url": url,
            "title": title,
            "updatedVersion": updated_ver,
            "fallbackTier": tier,
            "infographicUrl": info_url,
            "pros": pros[:6],
            "cons": cons[:6],
            "talentPriority": talent_prio,
            "erRequirements": er_req,
            "artifactStats": art_stats,
            "artifactSets": art_sets[:8],
            "weapons": weapons[:8],
            "teams": teams[:8],
            "combos": combos,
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
    mats_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/material")["data"]["items"]
    mats_en = fetch_json(f"{YATTA_BASE}/api/v2/en/material")["data"]["items"]
    dd_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/dailyDungeon")["data"]
    dd_en = fetch_json(f"{YATTA_BASE}/api/v2/en/dailyDungeon")["data"]
    mons_ru = fetch_json(f"{YATTA_BASE}/api/v2/ru/monster")["data"]["items"]
    mons_en = fetch_json(f"{YATTA_BASE}/api/v2/en/monster")["data"]["items"]

    # Build dungeons.json
    print("[2/7] Building dungeons & materials...")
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

    # Optional Lunaris Beta characters
    lunaris_beta_ver: str | None = None
    try:
        v_obj = fetch_json(f"{LUNARIS_BASE}/data/version.json", retries=2, timeout=12)
        if isinstance(v_obj, dict) and v_obj.get("version"):
            lunaris_beta_ver = str(v_obj["version"])
            cl = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/charlist.json", retries=2, timeout=15) or {}
            existing_ids = set(char_ids)
            beta_cids = [k for k in cl.keys() if k not in existing_ids and "_" not in k and cl[k].get("weaponType") in WEAPON_TYPE_MAP]
            for bcid in beta_cids:
                d_ru = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/ru/char/{bcid}.json", retries=1, timeout=12)
                d_en = fetch_json(f"{LUNARIS_BASE}/data/{lunaris_beta_ver}/en/char/{bcid}.json", retries=1, timeout=12)
                if d_ru:
                    characters_ru.append(build_lunaris_beta_character(bcid, cl[bcid], d_ru, "ru"))
                if d_en:
                    characters_en.append(build_lunaris_beta_character(bcid, cl[bcid], d_en, "en"))
            print(f"    Lunaris beta {lunaris_beta_ver}: added {len(beta_cids)} beta characters.")
    except Exception as exc:
        print(f"    Lunaris beta optional fetch skipped: {exc}")

    # Apply manual beta_overrides if any
    for extra_c in beta_overrides.get("characters") or []:
        if extra_c.get("id") and extra_c["id"] not in {c["id"] for c in characters_ru}:
            characters_ru.append(extra_c)
            characters_en.append(extra_c)

    # Fetch Bosses (Weekly + World Bosses from Yatta + ALL Local Legends from EN/RU Wiki)
    print("[5/7] Building Bosses & ALL Local Legends (Yatta + EN/RU Wiki guides & true immunities)...")
    boss_candidates: list[str] = []
    world_boss_keywords = (
        "hypostasis", "regisvine", "oceanid", "maguu", "manifestation", "wolflord",
        "bathysmal", "ruin serpent", "aeonblight", "jadeplume", "algorithm", "setekh",
        "baptist", "icewind", "emperor of fire", "experimental field", "millennial pearl",
        "hydro tulpa", "solitary suanni", "legatus golem", "gluttonous yumkasaur",
        "goldflame qucusaur", "secret source", "tenebrous papilla", "wayward hermetic",
        "lava dragon", "overseer", "radiant", "frostnight", "knuckle", "duckle",
        "landrover", "mechanized fortress", "fallen vigil", "precursor",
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
                "entry": entry,
                "nameRu": name_ru,
                "nameEn": name_en,
                "wikiPageEn": wiki_page_en,
            }
        )

    # Parse ALL Local Legends dynamically from EN Wiki
    all_local_legends = parse_all_local_legends_from_wiki(mons_en, mons_ru)
    print(f"    Discovered {len(raw_boss_records)} Weekly/World bosses + {len(all_local_legends)} Local Legends across all regions")

    # Collect unique EN Wiki pages to fetch concurrently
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

    # Discover existing RU Wiki pages via fast batch query (both langlinks & Russian display names)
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
    ru_pages_to_fetch = sorted(set(ru_existing_map.values()))
    ru_wiki_cache: dict[str, dict[str, Any] | None] = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
        for pg, bundle in zip(ru_pages_to_fetch, pool.map(lambda p: fetch_wiki_page_bundle(p, "ru"), ru_pages_to_fetch)):
            ru_wiki_cache[pg] = bundle
    print(f"    Fetched Wiki guides: EN={sum(1 for v in en_wiki_cache.values() if v)}/{len(en_pages_needed)}, RU={sum(1 for v in ru_wiki_cache.values() if v)}/{len(ru_pages_to_fetch)}")

    bosses_out: list[dict[str, Any]] = []
    for rec in raw_boss_records:
        mid = rec["id"]
        d_ru = rec["dRu"]
        d_en = rec["dEn"]
        entry = rec["entry"]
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
        mechanics_en = ""
        tactics_en = ""
        wiki_url_en = wiki_url(en_bundle["title"], "en") if en_bundle else wiki_url(rec["wikiPageEn"], "en")

        if en_bundle and en_bundle.get("wikitext"):
            w_res, w_imm = parse_wiki_enemy_stats(en_bundle["wikitext"], prefer_local_legend=False)
            for im in w_imm:
                if im not in immunities:
                    immunities.append(im)
            if w_res:
                res_map.update(w_res)
            mechanics_en, tactics_en = parse_wiki_combat_guide(en_bundle["wikitext"], "en")

        # Remove immune elements from numeric resistances (NEVER display 100% for true immunity!)
        for im in immunities:
            res_map.pop(im, None)

        # RU Wiki combat guide + Yatta real gameplay tips (NEVER specialName/title or boilerplate!)
        ru_wiki_title = ru_existing_map.get(name_ru) or (
            ru_existing_map.get(en_bundle["ruTitle"]) if en_bundle and en_bundle.get("ruTitle") else None
        )
        ru_bundle = ru_wiki_cache.get(ru_wiki_title) if ru_wiki_title else None
        wiki_url_ru = wiki_url(ru_bundle["title"], "ru") if ru_bundle else ""
        mechanics_ru, tactics_ru = (
            parse_wiki_combat_guide(ru_bundle["wikitext"], "ru") if ru_bundle and ru_bundle.get("wikitext") else ("", "")
        )

        # Prepend official Yatta combat tutorials (tips) when present
        yatta_tips_ru = ""
        yatta_tips_en = ""
        raw_tips_ru = d_ru.get("tips") or {}
        raw_tips_en = d_en.get("tips") or {}
        if isinstance(raw_tips_ru, dict) and raw_tips_ru:
            yatta_tips_ru = "\n\n".join(
                clean_game_text(t.get("description")) for t in raw_tips_ru.values() if isinstance(t, dict) and t.get("description")
            )[:900]
        if isinstance(raw_tips_en, dict) and raw_tips_en:
            yatta_tips_en = "\n\n".join(
                clean_game_text(t.get("description")) for t in raw_tips_en.values() if isinstance(t, dict) and t.get("description")
            )[:900]

        if yatta_tips_ru:
            tactics_ru = f"{yatta_tips_ru}\n\n{tactics_ru}".strip() if tactics_ru else yatta_tips_ru
        if yatta_tips_en:
            tactics_en = f"{yatta_tips_en}\n\n{tactics_en}".strip() if tactics_en else yatta_tips_en

        # Extract drop material IDs & linked characters
        drop_ids: list[str] = []
        raw_rewards = entry.get("reward") or {}
        if isinstance(raw_rewards, dict):
            for rid in raw_rewards.keys():
                if str(rid) in materials_out and materials_out[str(rid)]["category"] in ("boss", "weekly", "gem"):
                    drop_ids.append(str(rid))
        linked_chars: list[str] = []
        for did in drop_ids:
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
                "descriptionRu": clean_game_text(d_ru.get("description"))[:600],
                "descriptionEn": clean_game_text(d_en.get("description"))[:600],
                "resistances": res_map,
                "immunities": immunities,
                "mechanicsRu": mechanics_ru,
                "mechanicsEn": mechanics_en,
                "tacticsRu": tactics_ru,
                "tacticsEn": tactics_en,
                "wikiUrlEn": wiki_url_en,
                "wikiUrlRu": wiki_url_ru,
                "dropMaterialIds": drop_ids[:10],
                "characterIds": linked_chars[:20],
            }
        )

    # Build ALL 56 Local Legends with real icons, localized RU names, true immunities & Wiki guides
    for leg in all_local_legends:
        name_en = leg["nameEn"]
        lookup_key = name_en.strip('"').lower()
        curated = curated_legends_by_en.get(lookup_key) or {}
        en_bundle = en_wiki_cache.get(leg["wikiPageEn"])

        # Resolve official Russian name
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

        mechanics_en = ""
        tactics_en = ""
        wiki_url_en = wiki_url(en_bundle["title"], "en") if en_bundle else wiki_url(leg["wikiPageEn"], "en")
        if en_bundle and en_bundle.get("wikitext"):
            w_res, w_imm = parse_wiki_enemy_stats(en_bundle["wikitext"], prefer_local_legend=True)
            for im in w_imm:
                if im not in immunities:
                    immunities.append(im)
            if w_res:
                res_map = w_res
            mechanics_en, tactics_en = parse_wiki_combat_guide(en_bundle["wikitext"], "en")

        for im in immunities:
            res_map.pop(im, None)

        # RU Wiki combat guide if page exists, merged with curated Russian tactics where provided
        ru_clean_key = name_ru.strip("«»")
        ru_wiki_title = ru_existing_map.get(ru_clean_key) or (
            ru_existing_map.get(en_bundle["ruTitle"]) if en_bundle and en_bundle.get("ruTitle") else None
        )
        ru_bundle = ru_wiki_cache.get(ru_wiki_title) if ru_wiki_title else None
        wiki_url_ru = wiki_url(ru_bundle["title"], "ru") if ru_bundle else ""
        mechanics_ru, tactics_ru = (
            parse_wiki_combat_guide(ru_bundle["wikitext"], "ru") if ru_bundle and ru_bundle.get("wikitext") else ("", "")
        )
        if curated.get("mechanicsRu"):
            mechanics_ru = curated["mechanicsRu"]
        if curated.get("tacticsRu"):
            tactics_ru = curated["tacticsRu"]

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
                "mechanicsRu": mechanics_ru,
                "mechanicsEn": mechanics_en,
                "tacticsRu": tactics_ru,
                "tacticsEn": tactics_en,
                "wikiUrlEn": wiki_url_en,
                "wikiUrlRu": wiki_url_ru,
                "dropMaterialIds": [],
                "characterIds": [],
            }
        )

    # Parse KQM Quick Guides (isolated per-guide with 3-tier fallback!)
    print("[6/7] Fetching KQM Quick Guides (per-guide isolated fallback)...")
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

    # Match each character to KQM slug
    kqm_targets: list[tuple[str, str, str]] = []
    for c_en in characters_en:
        cid = c_en["id"]
        if cid.startswith("10000007-"):
            # Lumine shares Traveler KQM guide with Aether
            aether_cid = cid.replace("10000007-", "10000005-")
            slug = slug_overrides.get(aether_cid)
        else:
            slug = slug_overrides.get(cid)
        if not slug:
            # Try exact hyphenated full name, then last word (e.g., Kamisato Ayaka -> ayaka)
            en_slug = re.sub(r"[^a-z0-9]+", "-", c_en["name"].lower()).strip("-")
            parts = en_slug.split("-")
            if en_slug in discovered_slugs:
                slug = en_slug
            elif parts and parts[-1] in discovered_slugs:
                slug = parts[-1]
            elif parts and parts[0] in discovered_slugs:
                slug = parts[0]
        if slug and slug in discovered_slugs:
            kqm_targets.append((cid, slug, discovered_slugs[slug]))

    # Deduplicate fetches by slug so Lumine/Aether don't fetch twice
    unique_slugs = sorted({(slug, url) for _, slug, url in kqm_targets})
    parsed_by_slug: dict[str, dict[str, Any]] = {}

    def _fetch_kqm(item: tuple[str, str]) -> tuple[str, dict[str, Any]]:
        slug, url = item
        return slug, parse_kqm_guide("", slug, url)

    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        for slug, guide in pool.map(_fetch_kqm, unique_slugs):
            parsed_by_slug[slug] = guide

    kqm_guides_out: dict[str, dict[str, Any]] = {}
    tier_counts = {1: 0, 2: 0, 3: 0}
    for cid, slug, _ in kqm_targets:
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
        "materials.json": materials_out,
        "dungeons.json": {"byDay": dungeons_by_day, "materialDays": material_days},
        "kqm_guides.json": kqm_guides_out,
        "kqm_report.json": kqm_report,
        "bosses.json": bosses_out,
        "promo_codes.json": promo_out,
    }

    manifest = {
        "schemaVersion": 1,
        "generatedAt": now_iso,
        "dataVersion": data_ver,
        "lunarisBetaVersion": lunaris_beta_ver,
        "counts": {
            "charactersRu": len(characters_ru),
            "charactersEn": len(characters_en),
            "weaponsRu": len(weapons_out_ru),
            "weaponsEn": len(weapons_out_en),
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
        return run_verification(out_dir, characters_ru, characters_en, weapons_out_ru, bosses_out, kqm_guides_out, promo_out)
    return 0


def run_verification(
    out_dir: Path,
    characters_ru: list[dict[str, Any]],
    characters_en: list[dict[str, Any]],
    weapons_ru: list[dict[str, Any]],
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
    if len(kqm_guides) < 100:
        errors.append(f"Expected >=100 KQM guides, got {len(kqm_guides)}")
    if len(bosses) < 20:
        errors.append(f"Expected >=20 bosses & local legends, got {len(bosses)}")
    if len(promo_codes) < 1:
        errors.append("Expected >=1 promo code from hoyo-codes.seria.moe")

    # Verify dictionary tooltips present on modern chars (e.g. Skirk 10000114)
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

    # Verify Exaiphanes Blade (11521) & Favonius Sword (11401) R1/R5 rules
    w_by_id = {w["id"]: w for w in weapons_ru}
    w_fav = w_by_id.get("11401")
    w_exa = w_by_id.get("11521")
    if not w_fav or "/" not in w_fav.get("passiveR1R5", ""):
        errors.append(f"Favonius Sword (11401) missing R1/R5 slash merge: {w_fav}")
    if not w_exa or not w_exa.get("passiveR1R5", "").startswith("R1:"):
        errors.append(f"Exaiphanes Blade (11521) expected structural R1:/R5: split, got: {w_exa.get('passiveR1R5') if w_exa else None}")
    print("OK: Verified 11401 (R1/R5 slash) and 11521 (Exaiphanes Blade structural R1:/R5:)")

    # Verify Bosses & Local Legends: full roster, zero fake fluff, true immunities, and 100% HTTP 200 icons
    legends = [b for b in bosses if b.get("category") == "legend"]
    if len(legends) < 50:
        errors.append(f"Expected >=50 Local Legends across all regions, got {len(legends)}")
    else:
        print(f"OK: {len(legends)} Local Legends parsed across regions: {sorted({b.get('region', '') for b in legends})}")

    for b in bosses:
        blob = " ".join([b.get("mechanicsRu", ""), b.get("mechanicsEn", ""), b.get("tacticsRu", ""), b.get("tacticsEn", "")])
        if "Стандартные базовые резисты" in blob or "Baseline 10% elemental resistances" in blob:
            errors.append(f"Boss {b['id']} ({b['nameEn']}) still contains banned generic resistance fluff")
        if "Изгой паралогизма" in b.get("mechanicsRu", ""):
            errors.append(f"Boss {b['id']} still places specialName in mechanicsRu")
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
    print("OK: Verified true immunities (no 100% resist), zero fake fluff, and Vivianne icon")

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

    # Verify direct HTTP 200 on sample Yatta UI & pack.skowt.cc assets without cookies/Referer
    sample_assets = [
        f"{YATTA_BASE}/assets/UI/UI_AvatarIcon_Clorinde.png",
        f"{YATTA_BASE}/assets/UI/UI_EquipIcon_Sword_WeaponQuestSnezhnaya.png",
        f"{YATTA_BASE}/assets/UI/monster/UI_MonsterIcon_Dvalin.png",
        "https://pack.skowt.cc/game/genshin-impact-icon-thumb.webp",
    ]
    for url in sample_assets:
        r = requests.get(url, timeout=15, headers={"User-Agent": USER_AGENT})
        if r.status_code != 200:
            errors.append(f"Asset verification failed ({r.status_code}): {url}")
    print("OK: Verified direct HTTP 200 for gi.yatta.moe/assets/UI/* and pack.skowt.cc without cookies/Referer")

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
