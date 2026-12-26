#!/usr/bin/env python3
"""
Clean v3 KeqingMains (KQM) Quick Guide parser & full-corpus automated auditor.

Supports ALL KQM HTML eras (3.x classic single-build, 4.x sub-headed stats, 5.x/6.x multi-build
chapters, Jean <h5> teams, Faruzan centered <p> teams, 4-column stat tables, grouped weapon rows,
2pc+2pc artifact combos, multi-rotation <p class="rot"> with separated footnotes, and useful
infographic/chart graphics filtering).

Extended-only characters (e.g. Anemo/Geo/Electro Traveler, Xinyan) are returned cleanly as
`guideType="extended_only"` with official KQM infographic(s) and direct link, without scraping
50KB extended-guide prose.
"""

from __future__ import annotations

import copy
import re
from typing import Any, Callable
from bs4 import BeautifulSoup, Tag


KQM_HOME = "https://keqingmains.com/"

# --- Web junk & boilerplate stripping ---

KQM_GLOSSARY_LINE_RE = re.compile(
    r"^(?:[A-Za-z0-9()/\[\]+ ~,]{1,18})\s*=\s*(?:Normal|Charged|Plung|Tap|Hold|Elemental|Burst|Skill|Dash|Jump|Cancel|Aimed|Swap|Attack|Combo|Optional|Repeat|Dash Cancel|Jump Cancel|Walk Cancel)",
    re.IGNORECASE,
)

KQM_JUNK_LINE_RE = re.compile(
    r"(?:"
    r"hover\s+over\s+.{0,60}(?:for\s+more\s+info|images?|icons?|names?|details?)"
    r"|click\s+(?:here|on|the|to)\s+.{0,45}(?:expand|enlarge|zoom|view|open|see\s+full)"
    r"|tap\s+(?:here|on|the|to)\s+.{0,45}(?:expand|enlarge|zoom|view|open)"
    r"|this\s+is\s+not\s+a\s+comprehensive\s+list\s+of\s+teams"
    r"|the\s+inclusion\s+or\s+exclusion\s+of\s+any\s+given\s+team"
    r"|inclusion\s+of\s+a\s+certain\s+team\s+or\s+lack\s+thereof"
    r"|this\s+list\s+is\s+not\s+ranked"
    r"|^table\s+of\s+contents$"
    r"|^back\s+to\s+top$"
    r"|^return\s+to\s+top$"
    r"|^note:\s*hover\s+over"
    r")",
    re.IGNORECASE,
)

KQM_INLINE_JUNK_RE = re.compile(
    r"(?:Note:\s*)?Hover\s+over\s+[^.\n]{3,80}\.?\s*",
    re.IGNORECASE,
)

# --- Artifact set abbreviations (all eras 1.0 -> 7.x) ---

KQM_ARTIFACT_ABBREVS: dict[str, str] = {
    "vv": "Viridescent Venerer",
    "viridescent": "Viridescent Venerer",
    "eosf": "Emblem of Severed Fate",
    "esf": "Emblem of Severed Fate",
    "emblem": "Emblem of Severed Fate",
    "gd": "Gilded Dreams",
    "gilded": "Gilded Dreams",
    "dw": "Deepwood Memories",
    "dm": "Deepwood Memories",
    "deepwood": "Deepwood Memories",
    "gt": "Golden Troupe",
    "mh": "Marechaussee Hunter",
    "marechaussee": "Marechaussee Hunter",
    "cw": "Crimson Witch of Flames",
    "cwof": "Crimson Witch of Flames",
    "crimson witch": "Crimson Witch of Flames",
    "tf": "Thundering Fury",
    "no": "Noblesse Oblige",
    "noblesse": "Noblesse Oblige",
    "totm": "Tenacity of the Millelith",
    "tom": "Tenacity of the Millelith",
    "tenacity": "Tenacity of the Millelith",
    "bs": "Blizzard Strayer",
    "blizzard": "Blizzard Strayer",
    "hod": "Heart of Depth",
    "fopl": "Flower of Paradise Lost",
    "flop": "Flower of Paradise Lost",
    "scroll": "Scroll of the Hero of Cinder City",
    "cinder city": "Scroll of the Hero of Cinder City",
    "cinder": "Scroll of the Hero of Cinder City",
    "oc": "Obsidian Codex",
    "obsidian": "Obsidian Codex",
    "dds": "Disenchantment in Deep Shadow",
    "disenchantment": "Disenchantment in Deep Shadow",
    "disenchantment in deep shadows": "Disenchantment in Deep Shadow",
    "ohc": "Ocean-Hued Clam",
    "clam": "Ocean-Hued Clam",
    "sodp": "Song of Days Past",
    "nd": "Nymph's Dream",
    "nymph": "Nymph's Dream",
    "fohw": "Fragment of Harmonic Whimsy",
    "whimsy": "Fragment of Harmonic Whimsy",
    "ur": "Unfinished Reverie",
    "reverie": "Unfinished Reverie",
    "ap": "Archaic Petra",
    "petra": "Archaic Petra",
    "wt": "Wanderer's Troupe",
    "gf": "Gladiator's Finale",
    "glad": "Gladiator's Finale",
    "gladiator": "Gladiator's Finale",
    "sr": "Shimenawa's Reminiscence",
    "shim": "Shimenawa's Reminiscence",
    "shimenawa": "Shimenawa's Reminiscence",
    "lw": "Lavawalker",
    "ts": "Thundersoother",
    "mb": "Maiden Beloved",
    "maiden": "Maiden Beloved",
    "hood": "Husk of Opulent Dreams",
    "husk": "Husk of Opulent Dreams",
    "vh": "Vermillion Hereafter",
    "vermillion": "Vermillion Hereafter",
    "dpc": "Desert Pavilion Chronicle",
    "dp": "Desert Pavilion Chronicle",
    "desert pavillion chronicle": "Desert Pavilion Chronicle",
    "vg": "Vourukasha's Glow",
    "vourukasha": "Vourukasha's Glow",
    "nw": "Nighttime Whispers in the Echoing Woods",
    "nighttime": "Nighttime Whispers in the Echoing Woods",
    "nighttime whispers": "Nighttime Whispers in the Echoing Woods",
    "pf": "Pale Flame",
    "bc": "Bloodstained Chivalry",
    "bsc": "Bloodstained Chivalry",
    "bloodstained": "Bloodstained Chivalry",
    "rb": "Retracing Bolide",
    "bolide": "Retracing Bolide",
    "echoes": "Echoes of an Offering",
    "eo": "Echoes of an Offering",
    "lno": "Long Night's Oath",
    "fotdg": "Finale of the Deep Galleries",
    "fdg": "Finale of the Deep Galleries",
    "deep galleries": "Finale of the Deep Galleries",
    "notsu": "Night of the Sky's Unveiling",
    "nsu": "Night of the Sky's Unveiling",
    "sms": "Silken Moon's Serenade",
    "silken moon": "Silken Moon's Serenade",
    "aomm": "Aubade of Morningstar and Moon",
    "aubade": "Aubade of Morningstar and Moon",
    "adcrw": "A Day Carved From Rising Winds",
    "rising winds": "A Day Carved From Rising Winds",
    "hotf": "Heart of the Furnace",
    "instructor": "Instructor",
    "inst": "Instructor",
    "exile": "The Exile",
    "scholar": "Scholar",
    "berserker": "Berserker",
    "gambler": "Gambler",
    "sojourner": "Resolution of Sojourner",
}

# Prefixed shorthand like 4CW, 4SR, 4NO, 4ToM, 2ESF, 4TF, 4VV, 4DW, 4MH, 4GT, 4GD
PREFIXED_ART_RE = re.compile(r"\b[24](esf|eosf|cw|cwof|sr|gd|no|tom|totm|tf|ts|vv|dw|dm|mh|gt|bs|hod|wt|gf|lw|ap|mb|ohc|sodp|fopl|fohw|ur|nd|vg|vh|dpc|nw|oc|pf|bc|rb|lno|notsu|sms|adcrw)\b", re.IGNORECASE)

# Weapon abbreviations / common KQM shorthand & live site typos per weapon type
KQM_WEAPON_ALIASES: dict[str, dict[str, str]] = {
    "Sword": {
        "pjc": "Primordial Jade Cutter",
        "jade cutter": "Primordial Jade Cutter",
        "hod": "Harbinger of Dawn",
        "mistsplitter": "Mistsplitter Reforged",
        "festering": "Festering Desire",
        "fav sword": "Favonius Sword",
        "favonius": "Favonius Sword",
        "sac sword": "Sacrificial Sword",
        "sacrificial": "Sacrificial Sword",
        "lofi": "Light of Foliar Incision",
        "foliar": "Light of Foliar Incision",
        "haran": "Haran Geppaku Futsu",
        "freedom sworn": "Freedom-Sworn",
        "amenoma": "Amenoma Kageuchi",
        "kagotsurube": "Kagotsurube Isshin",
        "isshin": "Kagotsurube Isshin",
        "black sword": "The Black Sword",
        "wolf fang": "Wolf-Fang",
        "pipe": "Fleuve Cendre Ferryman",
        "ferryman": "Fleuve Cendre Ferryman",
        "fleuve cendre ferrymen": "Fleuve Cendre Ferryman",
        "key": "Key of Khaj-Nisut",
        "khaj nisut": "Key of Khaj-Nisut",
        "uraku": "Uraku Misugiri",
        "absolution": "Absolution",
        "splendor": "Splendor of Tranquil Waters",
        "peak patrol": "Peak Patrol Song",
        "summit shaper": "Summit Shaper",
        "skyward blade": "Skyward Blade",
        "aquila": "Aquila Favonia",
        "lion s roar": "Lion's Roar",
        "lions roar": "Lion's Roar",
        "sapwood": "Sapwood Blade",
        "xiphos": "Xiphos' Moonlight",
        "xiphos moonlight": "Xiphos' Moonlight",
        "toukabou": "Toukabou Shigure",
        "umbrella": "Toukabou Shigure",
        "cinnabar": "Cinnabar Spindle",
        "blackcliff": "Blackcliff Longsword",
        "rancour": "Prototype Rancour",
        "alley flash": "The Alley Flash",
        "dark iron": "Dark Iron Sword",
        "flute of ezpitzal": "Flute of Ezpitzal",
        "calamity of eshu": "Calamity of Eshu",
        "eshu": "Calamity of Eshu",
        "azurelight": "Azurelight",
        "moonweaver": "Moonweaver's Dawn",
    },
    "Claymore": {
        "wgs": "Wolf's Gravestone",
        "gravestone": "Wolf's Gravestone",
        "ss": "Serpent Spine",
        "redhorn": "Redhorn Stonethresher",
        "beacon": "Beacon of the Reed Sea",
        "botrs": "Beacon of the Reed Sea",
        "unforged": "The Unforged",
        "sobp": "Song of Broken Pines",
        "pines": "Song of Broken Pines",
        "verdict": "Verdict",
        "fang": "Fang of the Mountain King",
        "blazing suns": "A Thousand Blazing Suns",
        "fav greatsword": "Favonius Greatsword",
        "favonius": "Favonius Greatsword",
        "sac greatsword": "Sacrificial Greatsword",
        "sacrificial": "Sacrificial Greatsword",
        "whiteblind": "Whiteblind",
        "archaic": "Prototype Archaic",
        "luxurious sea lord": "Luxurious Sea-Lord",
        "sea lord": "Luxurious Sea-Lord",
        "fish": "Luxurious Sea-Lord",
        "akuoumaru": "Akuoumaru",
        "mailed flower": "Mailed Flower",
        "makhaira": "Makhaira Aquamarine",
        "forest regalia": "Forest Regalia",
        "talking stick": "Talking Stick",
        "tidal shadow": "Tidal Shadow",
        "mega magic": "Ultimate Overlord's Mega Magic Sword",
        "overlord": "Ultimate Overlord's Mega Magic Sword",
        "melusine": "Ultimate Overlord's Mega Magic Sword",
        "earth shaker": "Earth Shaker",
        "earthshaker": "Earth Shaker",
        "fruitful hook": "Fruitful Hook",
        "blackcliff": "Blackcliff Slasher",
        "skyward pride": "Skyward Pride",
        "lithic": "Lithic Blade",
    },
    "Polearm": {
        "pjws": "Primordial Jade Winged-Spear",
        "jade spear": "Primordial Jade Winged-Spear",
        "homa": "Staff of Homa",
        "sotss": "Staff of the Scarlet Sands",
        "scarlet sands": "Staff of the Scarlet Sands",
        "el": "Engulfing Lightning",
        "engulfing": "Engulfing Lightning",
        "cq": "Calamity Queller",
        "queller": "Calamity Queller",
        "vortex": "Vortex Vanquisher",
        "dbane": "Dragon's Bane",
        "dragons bane": "Dragon's Bane",
        "dragon s bane": "Dragon's Bane",
        "fav lance": "Favonius Lance",
        "favonius": "Favonius Lance",
        "the catch": '"The Catch"',
        "catch": '"The Catch"',
        "kitain": "Kitain Cross Spear",
        "wavebreaker": "Wavebreaker's Fin",
        "deathmatch": "Deathmatch",
        "ballad": "Ballad of the Fjords",
        "fjords": "Ballad of the Fjords",
        "missive": "Missive Windspear",
        "moonpiercer": "Moonpiercer",
        "blackcliff": "Blackcliff Pole",
        "starglitter": "Prototype Starglitter",
        "crescent pike": "Crescent Pike",
        "dragonspine": "Dragonspine Spear",
        "lithic": "Lithic Spear",
        "skyward spine": "Skyward Spine",
        "black tassel": "Black Tassel",
        "white tassel": "White Tassel",
        "rightful reward": "Rightful Reward",
        "prospector": "Prospector's Drill",
        "dialogues": "Dialogues of the Desert Sages",
        "desert sages": "Dialogues of the Desert Sages",
        "crimson moon": "Crimson Moon's Semblance",
        "lumidouce": "Lumidouce Elegy",
        "footprint": "Footprint of the Rainbow",
        "mountain bracing": "Mountain-Bracing Bolt",
        "tamayuratei": "Tamayuratei no Ohanashi",
        "symphonist": "Symphonist of Scents",
        "fractured halo": "Fractured Halo",
        "bloodsoaked": "Bloodsoaked Ruins",
    },
    "Catalyst": {
        "ttds": "Thrilling Tales of Dragon Slayers",
        "thrilling tales": "Thrilling Tales of Dragon Slayers",
        "widsith": "The Widsith",
        "pamber": "Prototype Amber",
        "proto amber": "Prototype Amber",
        "prototype amber": "Prototype Amber",
        "fav codex": "Favonius Codex",
        "favonius": "Favonius Codex",
        "sac frags": "Sacrificial Fragments",
        "sac fragments": "Sacrificial Fragments",
        "sacrificial": "Sacrificial Fragments",
        "kagura": "Kagura's Verity",
        "kv": "Kagura's Verity",
        "tome": "Tome of the Eternal Flow",
        "cashflow": "Cashflow Supervision",
        "tfd": "A Thousand Floating Dreams",
        "floating dreams": "A Thousand Floating Dreams",
        "tullaytullah": "Tulaytullah's Remembrance",
        "tulaytullah": "Tulaytullah's Remembrance",
        "bell": "Tulaytullah's Remembrance",
        "crane": "Crane's Echoing Call",
        "jadefall": "Jadefall's Splendor",
        "moonglow": "Everlasting Moonglow",
        "donut": "Everlasting Moonglow",
        "lost prayer": "Lost Prayer to the Sacred Winds",
        "lost prayers to the sacred winds": "Lost Prayer to the Sacred Winds",
        "lost prayers": "Lost Prayer to the Sacred Winds",
        "lpttsw": "Lost Prayer to the Sacred Winds",
        "atlas": "Skyward Atlas",
        "memory of dust": "Memory of Dust",
        "mod": "Memory of Dust",
        "solar pearl": "Solar Pearl",
        "sac jade": "Sacrificial Jade",
        "hakushin": "Hakushin Ring",
        "oathsworn": "Oathsworn Eye",
        "mappa": "Mappa Mare",
        "wandering evenstar": "Wandering Evenstar",
        "evenstar": "Wandering Evenstar",
        "fruit of fulfillment": "Fruit of Fulfillment",
        "flowing purity": "Flowing Purity",
        "ballad of the boundless blue": "Ballad of the Boundless Blue",
        "boundless blue": "Ballad of the Boundless Blue",
        "dodoco": "Dodoco Tales",
        "blackcliff": "Blackcliff Agate",
        "magic guide": "Magic Guide",
        "emerald orb": "Emerald Orb",
        "surf s up": "Surf's Up",
        "surfs up": "Surf's Up",
        "starcaller": "Starcaller's Watch",
        "sunny morning": "Sunny Morning Sleep-In",
        "vivid notions": "Vivid Notions",
        "ring of yaxche": "Ring of Yaxche",
        "ash graven": "Ash-Graven Drinking Horn",
        "waveriding": "Waveriding Whirl",
        "nightweaver": "Nightweaver's Looking Glass",
        "reliquary": "Reliquary of Truth",
    },
    "Bow": {
        "aqua": "Aqua Simulacra",
        "polar": "Polar Star",
        "polar star": "Polar Star",
        "harp": "Skyward Harp",
        "tp": "Thundering Pulse",
        "tfgm": "The First Great Magic",
        "fgm": "The First Great Magic",
        "first great magic": "The First Great Magic",
        "elegy": "Elegy for the End",
        "amos": "Amos' Bow",
        "amos bow": "Amos' Bow",
        "hunter s path": "Hunter's Path",
        "hunters path": "Hunter's Path",
        "silvershower": "Silvershower Heartstrings",
        "astral vulture": "Astral Vulture's Crimson Plumage",
        "daybreak": "The Daybreak Chronicles",
        "stringless": "The Stringless",
        "fav warbow": "Favonius Warbow",
        "fav bow": "Favonius Warbow",
        "favonius": "Favonius Warbow",
        "sac bow": "Sacrificial Bow",
        "sacrificial": "Sacrificial Bow",
        "vhunt": "The Viridescent Hunt",
        "viridescent hunt": "The Viridescent Hunt",
        "mouun": "Mouun's Moon",
        "mouuns moon": "Mouun's Moon",
        "alley hunter": "Alley Hunter",
        "windblume": "Windblume Ode",
        "fading twilight": "Fading Twilight",
        "hamayumi": "Hamayumi",
        "crescent": "Prototype Crescent",
        "proto crescent": "Prototype Crescent",
        "rust": "Rust",
        "slingshot": "Slingshot",
        "sharpshooter": "Sharpshooter's Oath",
        "raven bow": "Raven Bow",
        "recurve": "Recurve Bow",
        "king s squire": "King's Squire",
        "kings squire": "King's Squire",
        "end of the line": "End of the Line",
        "ibis": "Ibis Piercer",
        "scion": "Scion of the Blazing Sun",
        "song of stillness": "Song of Stillness",
        "range gauge": "Range Gauge",
        "cloudforged": "Cloudforged",
        "chain breaker": "Chain Breaker",
        "chainbreaker": "Chain Breaker",
        "flower wreathed": "Flower-Wreathed Feathers",
        "blackcliff": "Blackcliff Warbow",
        "mitternachts": "Mitternachts Waltz",
        "predator": "Predator",
        "compound": "Compound Bow",
    },
}

# Standard non-build top-level headings in KQM Quick Guides
GENERIC_H1_HEADINGS = {
    "new content", "infographic", "infographics", "character overview", "overview",
    "playstyles", "playstyle", "talents", "talent priority", "constellations",
    "combos", "combos and mechanics", "mechanics", "artifacts", "artifact stats",
    "artifacts stats", "artifact sets", "er requirements", "energy recharge",
    "energy recharge requirements", "weapons", "teams", "teambuilding",
    "team building", "teams and rotations", "teams & rotations", "teams and synergies",
    "synergies", "builds", "credits", "changelog", "resources", "table of contents",
    "preface", "introduction", "notes", "notable teammates", "example teams",
    "quick guide", "tldr", "tl;dr",
}

FLEX_KEYWORDS = {
    "flex", "any", "phec", "pech", "healer", "shielder", "sustain", "defensive",
    "offensive", "option", "buffer", "support", "driver", "off-field", "on-field",
    "dps", "sub-dps", "subdps", "battery", "grouper", "cc", "anemo", "pyro",
    "hydro", "electro", "dendro", "cryo", "geo", "vape", "melt", "quicken",
    "bloom", "shield", "heal", "applicator", "enabler", "trigger", "carry",
    "main dps", "unit", "character", "slot", "other", "defensive utility",
    "anemo grouper", "pyro/electro", "hydro/cryo", "cryo/hydro", "electro/dendro",
    "dendro/electro", "pyro/hydro", "electro/pyro", "geo/anemo", "hydro/anemo",
    "cryo/anemo", "hexerei", "nightsoul", "natlan", "fontaine", "nod-krai", "lunar",
}

ELEMENT_WORDS = {
    "pyro": "Pyro",
    "hydro": "Hydro",
    "anemo": "Anemo",
    "electro": "Electro",
    "dendro": "Dendro",
    "cryo": "Cryo",
    "geo": "Geo",
}

GENERIC_WEAPON_BUCKETS_RE = re.compile(
    r"(?:"
    r"stat\s*stick|other\s+.*\b(?:sword|claymore|polearm|polerarm|catalyst|bow|weapon|option)s?\b"
    r"|any\s+.*\b(?:sword|claymore|polearm|catalyst|bow|weapon|option)s?\b"
    r"|^[345]\s*[★*]\s*(?:crit|atk|em|er|hp|def|support|offensive|base\s+atk|\d+\s+base\s+atk|weapons?|swords?|claymores?|polearms?|polerarms?|catalysts?|bows?)"
    r"|^[345]-star\s+(?:crit|atk|em|er|hp|def|support|offensive|weapons?|options?)"
    r"|^(?:crit|atk%?|em|er%?|hp%?|def%?|offensive|support|solid|recommended|high\s+crit|f2p|notable|strong|general|beginner|various)\s+.*\b(?:sword|claymore|polearm|polerarm|catalyst|bow|weapon|option)s?\b"
    r"|^\s*(?:other|any|solid|recommended|offensive|support)\s+(?:[345]-?star\s+)?(?:weapons?|options?|catalysts?|swords?|bows?|polearms?|claymores?)\s*$"
    r")",
    re.IGNORECASE,
)

GENERIC_ARTIFACT_BUCKETS_RE = re.compile(
    r"(?:^\s*2\s*(?:pc|p|piece|-pc|-piece)\b.*\b(?:atk|em|hp|er|def|dmg|crit|healing|physical|elemental|mixed|combo|combinations?|sets?|flex|any|\+)|\b2pc\s*\+\s*2pc\b|\b2pc\s+combos?\b|\b2pc\s+mixed\b|\bmixed\s+2pc\b|\bany\s+2pc\b|\b2pc\s*/\s*2pc\b|\b2\s*\+\s*2\b|\bany\s+set\b|\brainbow\b|\bbroken\s+set\b|\bwhatever\b|\bno\s+set\b)",
    re.IGNORECASE,
)


def _norm(s: str) -> str:
    s = (s or "").replace("\u00ad", "").replace("\u200b", "")
    s = s.replace("’", "'").replace("‘", "'").replace("“", '"').replace("”", '"')
    s = s.replace("–", "-").replace("—", "-").replace("\u00a0", " ")
    s = re.sub(r"[^a-z0-9]+", " ", s.lower()).strip()
    return s


def _clean_inline(s: str) -> str:
    txt = (s or "").replace("\u00a0", " ").replace("\u200b", "").replace("\u00ad", "")
    txt = KQM_INLINE_JUNK_RE.sub("", txt)
    txt = re.sub(r"[ \t]+", " ", txt).strip()
    txt = re.sub(r"\s+([,.;:!?])", r"\1", txt)
    txt = re.sub(r"\(\s+", "(", txt)
    txt = re.sub(r"\s+\)", ")", txt)
    return txt


def _text_inline(elem: Tag) -> str:
    """Extract text WITHOUT inserting mid-word spaces between adjacent inline tags (e.g. <strong>Mavuik</strong>a -> Mavuika)."""
    return _clean_inline(elem.get_text("", strip=False))


def _smart_trim(text: str, max_len: int) -> str:
    t = (text or "").strip()
    if len(t) <= max_len:
        return t
    cut = t[:max_len]
    for sep in ("\n", ". ", "! ", "? ", "; ", ", ", " "):
        idx = cut.rfind(sep)
        if idx >= int(max_len * 0.6):
            return cut[: idx + (1 if sep in (". ", "! ", "? ") else 0)].strip()
    return cut.rstrip() + "…"


def _is_glossary_line(line: str) -> bool:
    s = line.strip()
    if not s:
        return True
    if KQM_GLOSSARY_LINE_RE.match(s):
        return True
    if re.match(r"^[A-Z0-9()/\[\]+ ]{1,8}\s*=\s*.{2,45}$", s):
        return True
    return False


def _is_web_junk(text: str) -> bool:
    s = _clean_inline(text)
    if not s:
        return True
    if KQM_JUNK_LINE_RE.search(s):
        return True
    if _is_glossary_line(s):
        return True
    return False


def _extract_lines_br(elem: Tag) -> list[str]:
    """Extract text lines preserving <br> boundaries and inline word continuity (no mid-word splits!)."""
    mini = BeautifulSoup(str(elem), "lxml")
    for br in mini.find_all("br"):
        br.replace_with("\n")
    for blk in mini.find_all(["p", "div", "li"]):
        blk.append("\n")
    raw = mini.get_text("", strip=False)
    lines: list[str] = []
    for ln in raw.replace("\r\n", "\n").split("\n"):
        cleaned = _clean_inline(ln)
        if cleaned:
            lines.append(cleaned)
    return lines


def _cell_text(td: Tag, br_join: str = " / ") -> str:
    """Clean cell text turning <br> into `br_join` cleanly (no stray ` / , / `)."""
    lines = _extract_lines_br(td)
    if not lines:
        return ""
    joined = br_join.join(lines)
    joined = re.sub(r"\s*,\s*,\s*", ", ", joined)
    joined = re.sub(r"\s*/\s*,\s*/\s*", ", ", joined)
    joined = re.sub(r"\s*/\s*/\s*", " / ", joined)
    return _clean_inline(joined)


# --- Matchers (Weapons, Artifact Sets, Characters) ---

def build_kqm_matchers(
    characters_en: list[dict[str, Any]],
    weapons_en: list[dict[str, Any]],
    artifacts_out: list[dict[str, Any]],
) -> dict[str, Any]:
    # 1. Weapons by type (longest-first)
    weapons_by_type: dict[str, list[tuple[str, str]]] = {}
    weapon_name_by_id: dict[str, str] = {}
    for w in weapons_en:
        if int(w.get("rarity") or 0) < 3:
            continue
        wid = str(w["id"])
        wtype = str(w.get("weaponType") or "Sword")
        wname = str(w.get("name") or "")
        weapon_name_by_id[wid] = wname
        norm = _norm(wname)
        if len(norm) >= 4:
            weapons_by_type.setdefault(wtype, []).append((norm, wid))

    # Add aliases resolved to exact weapon IDs
    weapon_aliases_by_type: dict[str, list[tuple[str, str]]] = {}
    for wtype, entries in weapons_by_type.items():
        by_norm = {n: wid for n, wid in entries}
        alias_list: list[tuple[str, str]] = []
        for alias, target_en in (KQM_WEAPON_ALIASES.get(wtype) or {}).items():
            wid = by_norm.get(_norm(target_en))
            if wid:
                alias_list.append((_norm(alias), wid))
        entries.sort(key=lambda x: len(x[0]), reverse=True)
        alias_list.sort(key=lambda x: len(x[0]), reverse=True)
        weapon_aliases_by_type[wtype] = alias_list

    # 2. Artifacts (longest-first + abbreviations)
    art_entries: list[tuple[str, str]] = []
    art_by_norm: dict[str, str] = {}
    for a in artifacts_out:
        aid = str(a["id"])
        norm = _norm(str(a.get("nameEn") or ""))
        if len(norm) >= 4:
            art_entries.append((norm, aid))
            art_by_norm[norm] = aid
    art_entries.sort(key=lambda x: len(x[0]), reverse=True)

    art_abbrev_entries: list[tuple[str, str]] = []
    art_abbrev_map: dict[str, str] = {}
    for abbr, full_en in KQM_ARTIFACT_ABBREVS.items():
        aid = art_by_norm.get(_norm(full_en))
        if aid:
            na = _norm(abbr)
            art_abbrev_entries.append((na, aid))
            art_abbrev_map[na] = aid
    art_abbrev_entries.sort(key=lambda x: len(x[0]), reverse=True)

    # 3. Characters (for clickable team avatars!)
    char_by_norm: dict[str, str] = {}
    char_entries: list[tuple[str, str]] = []
    for c in characters_en:
        cid = str(c["id"])
        # Prefer Aether canonical IDs for Traveler; Android resolves twin dynamically
        if cid.startswith("10000007-"):
            continue
        name = str(c.get("name") or "")
        elem = str(c.get("element") or "").lower()
        if cid.startswith("10000005-"):
            el_tag = cid.split("-", 1)[1]
            for variant in (
                f"{el_tag} traveler",
                f"traveler {el_tag}",
                f"{el_tag} mc",
                f"{el_tag[0]}mc",
            ):
                nv = _norm(variant)
                char_by_norm[nv] = cid
            continue
        nfull = _norm(name)
        if nfull:
            char_by_norm[nfull] = cid
            char_entries.append((nfull, cid))
            # Common unambiguous last-name / short-name forms for multi-word Inazuma/Liyue names
            parts = nfull.split()
            if len(parts) == 2 and parts[0] in ("kaedehara", "kamisato", "sangonomiya", "arataki", "shikanoin", "kujou", "kuki", "yumemizuki", "yae", "hu", "yun", "lan"):
                if parts[0] in ("kaedehara", "kamisato", "sangonomiya", "arataki", "shikanoin", "kujou", "kuki", "yumemizuki"):
                    char_by_norm.setdefault(parts[1], cid)
                if parts[0] == "yae":
                    char_by_norm.setdefault("yae", cid)
                    char_by_norm.setdefault("miko", cid)
                if parts[0] == "kuki":
                    char_by_norm.setdefault("kuki", cid)
                    char_by_norm.setdefault("shinobu", cid)
                if parts[0] == "hu":
                    char_by_norm.setdefault("hutao", cid)
                if parts[0] == "yun":
                    char_by_norm.setdefault("yunjin", cid)
                if parts[0] == "lan":
                    char_by_norm.setdefault("lanyan", cid)
            elif len(parts) == 2 and parts[1] == "shogun":
                char_by_norm.setdefault("raiden", cid)

    explicit_char_aliases = {
        "childe": "tartaglia",
        "scara": "wanderer",
        "scaramouche": "wanderer",
        "benny": "bennett",
        "xq": "xingqiu",
        "xl": "xiangling",
        "zl": "zhongli",
        "ht": "hu tao",
        "kazu": "kaedehara kazuha",
        "koko": "sangonomiya kokomi",
        "ei": "raiden shogun",
        "shogun": "raiden shogun",
        "sara": "kujou sara",
        "yae": "yae miko",
        "shinobu": "kuki shinobu",
        "kuki": "kuki shinobu",
        "ayaka": "kamisato ayaka",
        "ayato": "kamisato ayato",
        "itto": "arataki itto",
        "heizou": "shikanoin heizou",
        "mizuki": "yumemizuki mizuki",
        "yunjin": "yun jin",
        "hutao": "hu tao",
        "lanyan": "lan yan",
        "ning": "ningguang",
        "tigh": "tighnari",
        "alhaitham": "alhaitham",
        "haitham": "alhaitham",
        "cyno": "cyno",
        "baizhu": "baizhu",
        "neuvi": "neuvillette",
        "neuv": "neuvillette",
        "wrio": "wriothesley",
        "arle": "arlecchino",
        "clori": "clorinde",
        "chevy": "chevreuse",
        "chev": "chevreuse",
        "furi": "furina",
        "xilo": "xilonen",
        "mavu": "mavuika",
        "citlali": "citlali",
        "escoffier": "escoffier",
        "coffee": "escoffier",
        "lneffa": "ineffa",
        "wriothesely": "wriothesley",
        "vent": "venti",
        "chevereuse": "chevreuse",
        "charlottel": "charlotte",
    }
    for alias, target in explicit_char_aliases.items():
        tid = char_by_norm.get(_norm(target))
        if tid:
            char_by_norm[_norm(alias)] = tid

    # Rebuild sorted char_entries from all keys (longest first)
    char_entries = sorted(char_by_norm.items(), key=lambda x: len(x[0]), reverse=True)

    return {
        "weapons_by_type": weapons_by_type,
        "weapon_aliases_by_type": weapon_aliases_by_type,
        "weapon_name_by_id": weapon_name_by_id,
        "art_entries": art_entries,
        "art_abbrev_entries": art_abbrev_entries,
        "art_abbrev_map": art_abbrev_map,
        "char_by_norm": char_by_norm,
        "char_entries": char_entries,
    }


def _find_all_non_overlapping(
    text: str,
    patterns: list[tuple[str, str]],
) -> list[tuple[int, str]]:
    """Find all matches ordered by appearance, longest-first so shorter substrings don't shadow longer names."""
    padded = f" {_norm(text)} "
    if len(padded) <= 2:
        return []
    used: list[tuple[int, int]] = []
    hits: list[tuple[int, str]] = []
    seen_ids: set[str] = set()

    for pat, item_id in patterns:
        if not pat:
            continue
        needle = f" {pat} "
        start = 0
        while True:
            pos = padded.find(needle, start)
            if pos < 0:
                break
            span_start = pos + 1
            span_end = span_start + len(pat)
            overlaps = any(not (span_end <= us or span_start >= ue) for us, ue in used)
            if not overlaps:
                used.append((span_start, span_end))
                if item_id not in seen_ids:
                    seen_ids.add(item_id)
                    hits.append((span_start, item_id))
            start = pos + len(pat)

    hits.sort(key=lambda x: x[0])
    return hits


def match_weapons_ordered(
    text: str,
    char_weapon_type: str,
    matchers: dict[str, Any],
) -> list[str]:
    if not text or not char_weapon_type:
        return []
    # Exact names first, then aliases (combined into single non-overlapping pass sorted by length!)
    exact = matchers["weapons_by_type"].get(char_weapon_type) or []
    aliases = matchers["weapon_aliases_by_type"].get(char_weapon_type) or []
    # Merge keeping exact entries ahead of aliases of equal length
    combined = list(exact) + list(aliases)
    combined.sort(key=lambda x: len(x[0]), reverse=True)
    hits = _find_all_non_overlapping(text, combined)
    return [wid for _, wid in hits]


def match_artifacts_ordered(
    text: str,
    matchers: dict[str, Any],
) -> list[str]:
    if not text:
        return []
    # Expand prefixed shorthand like "4CW" / "4SR" / "2ESF" / "4ToM" so word boundaries match cleanly
    expanded = PREFIXED_ART_RE.sub(lambda m: f" {m.group(1)} ", text)
    combined = list(matchers["art_entries"]) + list(matchers["art_abbrev_entries"])
    combined.sort(key=lambda x: len(x[0]), reverse=True)
    hits = _find_all_non_overlapping(expanded, combined)
    return [aid for _, aid in hits]


def detect_pieces_label(title: str, set_ids: list[str]) -> str:
    tl = (title or "").lower()
    has_4 = bool(re.search(r"\b4\s*(?:pc|-pc|piece|-piece)?\s*(?:[a-z]|$)", tl)) and bool(
        re.search(r"(?:^|\b)(?:4\s*(?:pc|-pc|piece|-piece)|4(?:esf|eosf|cw|cwof|sr|gd|no|tom|totm|tf|ts|vv|dw|dm|mh|gt|bs|hod|wt|gf|lw|ap|mb|ohc|sodp|fopl|fohw|ur|nd|vg|vh|dpc|nw|oc|pf|bc|rb|lno|notsu|sms|adcrw)\b|4\s+[a-z]{3,})", tl)
    )
    has_2 = bool(re.search(r"(?:^|\b)(?:2\s*(?:pc|-pc|piece|-piece)|2\s*\+\s*2|2(?:esf|eosf|cw|cwof|sr|gd|no|tom|totm|tf|ts|vv|dw|dm|mh|gt|bs|hod|wt|gf|lw|ap|mb|ohc|sodp|fopl|fohw|ur|nd|vg|vh|dpc|nw|oc|pf|bc|rb|lno|notsu|sms|adcrw)\b|mixed\s+2|any\s+combo\s+of\s+2)", tl))
    if has_4 and has_2:
        return "4pc / 2+2"
    if has_2:
        return "2+2"
    if has_4 or len(set_ids) == 1:
        return "4pc"
    if len(set_ids) >= 2:
        return "2+2"
    return ""


# --- Team Slot & Rotation Parsing ---

TRAILING_ARCHETYPE_RE = re.compile(r"\s*\(([^()]{3,36})\)\s*$")
CONSTELLATION_NOTE_RE = re.compile(r"^(?:c[0-6]\+?|r[1-5]\+?|4pc\s+\w+|vv|ttds|fav|flex|driver|dps|support|healer|shielder)$", re.IGNORECASE)
INLINE_SLOT_NOTE_RE = re.compile(r"\(([^()]{1,22})\)")


def _extract_flex_element(slot_text: str) -> str:
    nl = _norm(slot_text)
    words = nl.split()
    found_elems = [ELEMENT_WORDS[w] for w in words if w in ELEMENT_WORDS]
    unique_elems = list(dict.fromkeys(found_elems))
    if len(unique_elems) == 1:
        return unique_elems[0]
    return ""


def parse_team_slots(
    raw_title: str,
    matchers: dict[str, Any],
    guide_char_id: str = "",
) -> tuple[list[dict[str, Any]], str, bool]:
    """
    Parse a team title like `Sara — Raiden — Yae — Kazuha (Mono Electro)` or
    `Keqing — Sara (C6) — Nahida — Xilonen` into up to 4 structured slots.
    Returns `(slots, extracted_archetype, is_template)`.
    """
    title = _clean_inline(raw_title)
    if not title:
        return [], "", False

    extracted_archetype = ""
    m_trail = TRAILING_ARCHETYPE_RE.search(title)
    if m_trail:
        paren = m_trail.group(1).strip()
        if not CONSTELLATION_NOTE_RE.match(paren) and not re.match(r"^c[0-6]", paren, re.I):
            # Make sure removing it leaves at least 3 team slots
            candidate = title[: m_trail.start()].strip()
            if len(re.split(r"\s*[—–|]\s*|\s+-\s+", candidate)) >= 3:
                extracted_archetype = paren
                title = candidate

    parts = [p.strip() for p in re.split(r"\s*[—–|]\s*|\s+-\s+", title) if p.strip()]
    if len(parts) < 3 or len(parts) > 5:
        # Try slash/plus only if exactly 4 parts
        alt_parts = [p.strip() for p in re.split(r"\s*\+\s*", title) if p.strip()]
        if 3 <= len(alt_parts) <= 4:
            parts = alt_parts
        else:
            return [], extracted_archetype, False

    char_by_norm = matchers["char_by_norm"]
    char_entries = matchers["char_entries"]
    slots: list[dict[str, Any]] = []
    flex_count = 0

    for raw_part in parts[:4]:
        part = _clean_inline(raw_part)
        # Extract concise parenthetical note like "(C6)" or "(C2+)"
        note = ""
        m_note = INLINE_SLOT_NOTE_RE.search(part)
        if m_note:
            note = m_note.group(1).strip()
        base = INLINE_SLOT_NOTE_RE.sub("", part).strip(" ,")
        base = re.sub(r"^[★☆*]+\s*", "", base).strip()

        # Check slash alternatives like "Kazuha / Sucrose" or "Anemo / Flex"
        sub_opts = [o.strip() for o in re.split(r"\s*/\s*|\s+or\s+", base, flags=re.IGNORECASE) if o.strip()]
        matched_ids: list[str] = []
        for opt in sub_opts:
            no = _norm(opt)
            if not no:
                continue
            if no == "traveler" or no == "mc":
                cid = guide_char_id if guide_char_id.startswith("10000005-") else "10000005-dendro"
            else:
                cid = char_by_norm.get(no)
                if not cid:
                    # Try non-overlapping longest substring match on this single slot option
                    # (handles e.g. "C6 Fischl", "4pc VV Kazuha", "Off-Field Mavuika")
                    hits = _find_all_non_overlapping(opt, char_entries)
                    if hits:
                        cid = hits[0][1]
            if cid and cid not in matched_ids:
                matched_ids.append(cid)

        # Also check if slot explicitly mentions Flex / Element generic role
        has_generic_opt = any(
            (_norm(o) in FLEX_KEYWORDS or any(k in _norm(o).split() for k in ("flex", "healer", "shielder", "sustain", "phec", "pech", "buffer", "grouper", "support", "driver", "dps", "any")))
            for o in sub_opts
        )
        # Single-word element like "Electro" or "Hydro" with no character match
        is_flex = (len(matched_ids) == 0) or (len(matched_ids) == 0 and has_generic_opt)
        if is_flex:
            flex_count += 1
        flex_elem = _extract_flex_element(base) if is_flex else ""

        slots.append({
            "label": base if base else part,
            "characterId": matched_ids[0] if matched_ids else None,
            "altCharacterIds": matched_ids[1:3] if len(matched_ids) > 1 else [],
            "isFlex": is_flex,
            "flexElement": flex_elem,
            "note": note,
        })

    is_template = flex_count >= 2
    return slots, extracted_archetype, is_template


FOOTNOTE_LINE_RE = re.compile(r"^(?:[¹²³⁴⁵⁶⁷⁸⁹⁰]+\s*|\*+\s*|\[\d+\]\s*|Note\s*:)", re.IGNORECASE)
ROT_HEADER_RE = re.compile(r"^(?:Sample\s+)?Rotations?(?:\s+\d+)?(?:\s*\([^)]*\))?\s*:?\s*(.*)$", re.IGNORECASE)


def parse_rotation_paragraph(p: Tag) -> list[dict[str, Any]]:
    """
    Parse a KQM `<p class="rot">` (which may contain 1 or more named rotations plus `¹`/`²`/`*` footnotes)
    into clean structured `KqmRotation` objects.
    """
    lines = _extract_lines_br(p)
    if not lines:
        return []

    rotations: list[dict[str, Any]] = []
    cur_label = ""
    cur_steps: list[str] = []
    cur_footnotes: list[str] = []

    def _flush() -> None:
        nonlocal cur_label, cur_steps, cur_footnotes
        steps_str = " ".join(cur_steps).strip()
        if steps_str:
            rotations.append({
                "label": cur_label,
                "steps": _smart_trim(steps_str, 500),
                "footnotes": [fn for fn in cur_footnotes if fn],
            })
        elif cur_footnotes and rotations:
            rotations[-1]["footnotes"].extend(cur_footnotes)
        cur_label = ""
        cur_steps = []
        cur_footnotes = []

    for ln in lines:
        if _is_glossary_line(ln) or _is_web_junk(ln):
            continue
        if FOOTNOTE_LINE_RE.match(ln):
            cur_footnotes.append(_smart_trim(ln, 260))
            continue
        m_hdr = ROT_HEADER_RE.match(ln)
        if m_hdr and (">" not in ln.split(":", 1)[0] or ln.lower().startswith("sample rotation")):
            # If we already accumulated steps, start a new rotation entry!
            if cur_steps:
                _flush()
            rest = (m_hdr.group(1) or "").strip()
            # Extract clean header label (e.g. "Rotation 1 (C6 Fischl)" or "Escoffier")
            hdr_only = ln[: len(ln) - len(rest)].strip(" :") if rest else ln.strip(" :")
            hdr_only = re.sub(r"^Sample\s+Rotation\s*", "", hdr_only, flags=re.IGNORECASE).strip(" :")
            # Unwrap outer parens if whole label is "(Escoffier)" -> "Escoffier"
            if hdr_only.startswith("(") and hdr_only.endswith(")") and hdr_only.count("(") == 1:
                hdr_only = hdr_only[1:-1].strip()
            # Fix KQM typo like "(Escoffier" missing closing paren
            if hdr_only.startswith("(") and ")" not in hdr_only:
                hdr_only = hdr_only[1:].strip()
            cur_label = hdr_only
            if rest and (">" in rest or len(rest) >= 8):
                cur_steps.append(rest)
            continue
        cur_steps.append(ln)

    _flush()
    return rotations


# --- Useful Graphics / Infographics Filtering ---

SKIP_IMG_URL_RE = re.compile(
    r"(?:emoji|emote|paimon|weapon_|talent_|constellation_|artifact_|sands\.|goblet\.|circlet\.|"
    r"portrait|portraits-|splash|icon_|_icon|logo|favicon|avatar|sticker|chibi|fanart|"
    r"sword-\d|bow-\d|polearm-\d|catalyst-\d|claymore-\d|element_|kqm-logo|discord|youtube|twitch|"
    r"sarae\d|sarar\d|saraec\d|hu-tao-ex-|yaoyao-keqing|yaoyao-yae|faruzan_heizou|_flex\.|"
    r"keqing-lauma|keqing-ineffa|keqing-—|venti-—|skirk-—|sandrone-—|—)",
    re.IGNORECASE,
)

USEFUL_CHART_URL_RE = re.compile(
    r"(?:infographic|quick.?guide|chart|graph|dps|dmg|damage|comparison|calc|sheet|er.?req|energy.?req|"
    r"timeline|ranking|tier|scaling|hitbox|rotation.?chart|weapon.?comp|artifact.?comp|mastersheet)",
    re.IGNORECASE,
)


def extract_useful_graphics(article: Tag, guide_slug: str = "") -> list[dict[str, str]]:
    """
    Extract ONLY genuinely useful infographics, DPS/weapon charts, and diagram graphics.
    Strictly skips character emojis, weapon/artifact/talent icons, splash art, and 4-char team banners.
    """
    graphics: list[dict[str, str]] = []
    seen_urls: set[str] = set()

    for img in article.find_all("img"):
        src = (img.get("data-src") or img.get("src") or "").strip()
        if not src.startswith("http") or src in seen_urls:
            continue

        # Determine heading context
        prev_h1 = img.find_previous("h1")
        prev_h2 = img.find_previous(["h1", "h2"])
        prev_h3 = img.find_previous(["h1", "h2", "h3"])
        h1_txt = _clean_inline(prev_h1.get_text(" ", strip=True)) if prev_h1 else ""
        h2_txt = _clean_inline(prev_h2.get_text(" ", strip=True)) if prev_h2 else ""
        h3_txt = _clean_inline(prev_h3.get_text(" ", strip=True)) if prev_h3 else ""
        h1l = h1_txt.lower()
        h2l = h2_txt.lower()

        # Skip credits / splash / emojis / icons
        if "credit" in h1l or "credit" in h2l:
            continue

        in_infographic_section = ("infographic" in h1l) or ("infographic" in h2l)
        in_table = img.find_parent("table") is not None
        fig = img.find_parent("figure")
        cap = ""
        if fig:
            fc = fig.find("figcaption")
            if fc:
                cap = _clean_inline(fc.get_text(" ", strip=True))
        alt = _clean_inline(img.get("alt") or "")

        # Parse numeric width/height if present
        w_str = str(img.get("width") or "").strip()
        h_str = str(img.get("height") or "").strip()
        w = int(w_str) if w_str.isdigit() else 0
        h = int(h_str) if h_str.isdigit() else 0

        url_tail = src.rsplit("/", 1)[-1]

        # Skip team banners (usually wide short strips 768x212 or team caption with em-dashes)
        if ("team" in h1l or "team" in h2l or "team" in h3_txt.lower()) and not in_infographic_section:
            if not USEFUL_CHART_URL_RE.search(url_tail) and not USEFUL_CHART_URL_RE.search(cap):
                continue
        if w > 0 and h > 0 and w >= 500 and h <= 260 and not in_infographic_section and not USEFUL_CHART_URL_RE.search(url_tail):
            continue
        if cap and ("—" in cap or " – " in cap) and len(cap.split("—")) >= 3:
            continue

        if in_infographic_section:
            if w > 0 and w < 300:
                continue
            if re.search(r"(?:logo|favicon|icon_|emoji|emote)", url_tail, re.I):
                continue
            caption = cap or (h2_txt if h2_txt.lower() not in ("infographic", "infographics") else "") or (
                h3_txt if h3_txt.lower() not in ("infographic", "infographics") else ""
            ) or "Infographic"
            seen_urls.add(src)
            graphics.append({"url": src, "caption": caption, "kind": "infographic"})
            continue

        # Outside Infographic section: strict positive filter!
        if SKIP_IMG_URL_RE.search(url_tail):
            continue
        if in_table and (w == 0 or w < 500) and not USEFUL_CHART_URL_RE.search(url_tail):
            continue
        if 0 < w < 400:
            continue

        is_chart_hint = bool(
            USEFUL_CHART_URL_RE.search(url_tail)
            or USEFUL_CHART_URL_RE.search(alt)
            or USEFUL_CHART_URL_RE.search(cap)
        )
        if not is_chart_hint:
            continue

        kind = "infographic" if re.search(r"infographic|quick.?guide", f"{url_tail} {alt} {cap}", re.I) else "chart"
        caption = cap or alt or h3_txt or h2_txt or ("Infographic" if kind == "infographic" else "Chart")
        if _is_web_junk(caption):
            caption = h3_txt or h2_txt or "Chart"
        seen_urls.add(src)
        graphics.append({"url": src, "caption": _smart_trim(caption, 90), "kind": kind})

        if len(graphics) >= 8:
            break

    return graphics


# --- Build Chapter Pre-Scanner ---

def _is_build_section_heading(h_text: str) -> bool:
    hl = _clean_inline(h_text).lower()
    if not hl or hl in GENERIC_H1_HEADINGS:
        return False
    if any(k in hl for k in ("credit", "infographic", "changelog", "table of contents", "new content", "overview")):
        return False
    return True


def _detect_build_chapters(article: Tag, page_title: str) -> set[tuple[str, str]]:
    """
    Detect which headings (`("h1", text)` or `("h2", text)` under `<h1>Builds</h1>`) act as
    dedicated Build chapters (e.g. Venti's Off-Field Support / On-Field DPS / On-Field Driver,
    Keqing's Dendro / Overload / Lunar-Charged, Hydro Traveler's Builds -> DPS / Support / Nilou Bloom).
    """
    headings = article.find_all(["h1", "h2", "h3"])
    h1_children: dict[str, set[str]] = {}
    builds_h2_children: dict[str, set[str]] = {}

    cur_h1 = ""
    cur_builds_h2 = ""
    for h in headings:
        txt = _clean_inline(h.get_text(" ", strip=True))
        if not txt or txt == page_title:
            continue
        tl = txt.lower()
        if h.name == "h1":
            cur_h1 = txt
            cur_builds_h2 = ""
            h1_children.setdefault(cur_h1, set())
        elif h.name == "h2":
            if cur_h1.lower() == "builds":
                cur_builds_h2 = txt
                builds_h2_children.setdefault(cur_builds_h2, set())
            if cur_h1:
                h1_children.setdefault(cur_h1, set()).add(tl)
        elif h.name == "h3":
            if cur_h1:
                h1_children.setdefault(cur_h1, set()).add(tl)
            if cur_builds_h2:
                builds_h2_children.setdefault(cur_builds_h2, set()).add(tl)

    def _has_gear_subs(subs: set[str]) -> bool:
        hits = 0
        if any("artifact stat" in s or "artifacts stat" in s or "main stat" in s for s in subs):
            hits += 1
        if any("artifact set" in s for s in subs):
            hits += 1
        if any("weapon" in s for s in subs):
            hits += 1
        if any("team" in s or "aggravate" in s or "quickbloom" in s for s in subs):
            hits += 1
        return hits >= 2

    build_chapters: set[tuple[str, str]] = set()
    for h1_name, subs in h1_children.items():
        if _is_build_section_heading(h1_name) and _has_gear_subs(subs):
            build_chapters.add(("h1", h1_name))

    for h2_name, subs in builds_h2_children.items():
        if _is_build_section_heading(h2_name) and _has_gear_subs(subs):
            build_chapters.add(("h2", h2_name))

    return build_chapters


def _new_build(name: str) -> dict[str, Any]:
    return {
        "name": name,
        "statBuilds": [],
        "erItems": [],
        "erNotes": "",
        "artifactSets": [],
        "weapons": [],
        "teams": [],
    }


# --- Artifact Stats Table Parser (Column-Exact, Never Drops Empty Cells!) ---

def _parse_artifact_stats_table(table: Tag, default_label: str) -> list[dict[str, Any]]:
    raw_rows: list[list[str]] = []
    for tr in table.find_all("tr"):
        cells = [_cell_text(td, br_join=" / ") for td in tr.find_all(["th", "td"])]
        if any(cells):
            raw_rows.append(cells)
    if len(raw_rows) < 2:
        return []

    # Locate header row containing Sands / Goblet / Circlet
    header_idx = -1
    sands_col = goblet_col = circlet_col = -1
    for i, r in enumerate(raw_rows[:3]):
        s = g = c = -1
        for ci, cell in enumerate(r):
            cl = cell.lower()
            if "sand" in cl and s < 0:
                s = ci
            elif "goblet" in cl and g < 0:
                g = ci
            elif "circlet" in cl and c < 0:
                c = ci
        if sum(1 for x in (s, g, c) if x >= 0) >= 2:
            header_idx = i
            sands_col, goblet_col, circlet_col = s, g, c
            break

    if header_idx < 0:
        return []

    min_stat_col = min(x for x in (sands_col, goblet_col, circlet_col) if x >= 0)
    label_col = 0 if min_stat_col > 0 else -1

    results: list[dict[str, Any]] = []
    for r in raw_rows[header_idx + 1 :]:
        def _at(idx: int) -> str:
            return r[idx].strip() if 0 <= idx < len(r) else ""

        sands = _at(sands_col)
        goblet = _at(goblet_col)
        circlet = _at(circlet_col)
        # Never accept literal header names as values
        if sands.lower() in ("sands", "goblet", "circlet") and goblet.lower() in ("sands", "goblet", "circlet"):
            continue
        if not any((sands, goblet, circlet)):
            continue
        row_label = _at(label_col) if label_col >= 0 else default_label
        results.append({
            "label": row_label,
            "sands": sands,
            "goblet": goblet,
            "circlet": circlet,
            "substats": "",
            "notes": "",
        })
    return results


def _clean_substats_paragraph(p: Tag) -> str:
    lines = _extract_lines_br(p)
    cleaned_lines: list[str] = []
    for ln in lines:
        if _is_web_junk(ln):
            continue
        # Strip bare heading line "Substats" / "Stat Priority"
        if re.match(r"^(?:substat(?:s|\s+priorit(?:y|ies))?|stat\s+priorit(?:y|ies))\s*:?$", ln, re.I):
            continue
        # Turn "Stat Priority (EM Build): ER > EM" into "EM Build: ER > EM"
        ln = re.sub(r"^(?:Substat\s+priorit(?:y|ies)|Stat\s+Priority)\s*\(([^)]+)\)\s*:\s*", r"\1: ", ln, flags=re.I).strip()
        ln = re.sub(r"^(?:Substat\s+priorit(?:y|ies)|Substats|Stat\s+Priority)\s*:\s*", "", ln, flags=re.I).strip()
        if ln:
            cleaned_lines.append(ln)
    return "\n".join(cleaned_lines)


VERSION_RE = re.compile(
    r"(?:Updated\s+(?:for|to)\s+)?(?:Version|Patch)\s+[“\"']?([0-9]+\.[0-9]+|Luna\s+[IVX]+)[”\"']?"
    r"|Updated\s+(?:for|to)\s+[“\"']?([0-9]+\.[0-9]+|Luna\s+[IVX]+)[”\"']?",
    re.IGNORECASE,
)


def _extract_version(text: str) -> str | None:
    m = VERSION_RE.search(text or "")
    if not m:
        return None
    return (m.group(1) or m.group(2) or "").strip() or None


# --- Main Quick Guide Parser ---

def parse_kqm_quick_guide(
    char_id: str,
    slug: str,
    url: str,
    char_weapon_type: str,
    matchers: dict[str, Any],
    fetch_text_fn: Callable[[str], str | None],
) -> dict[str, Any]:
    """
    Parse one KeqingMains Quick Guide into the clean v3 structured format.
    Populates both the new v3 `builds` / `graphics` fields AND backward-compatible
    `recommendedWeaponIds` / `recommendedArtifactSetIds` for Planner KQM-first pickers.
    """
    base_fallback = {
        "characterId": char_id,
        "slug": slug,
        "url": url,
        "title": f"{slug.replace('-', ' ').title()} Quick Guide",
        "guideType": "quick",
        "updatedVersion": None,
        "fallbackTier": 3,
        "infographicUrl": None,
        "graphics": [],
        "pros": [],
        "cons": [],
        "playstyles": [],
        "talentPriority": "",
        "combosList": [],
        "constellationsList": [],
        "erItems": [],
        "erNotes": "",
        "builds": [],
        "extraSections": [],
        "recommendedWeaponIds": [],
        "recommendedArtifactSetIds": [],
    }

    try:
        html = fetch_text_fn(url)
        if not html:
            return base_fallback
        soup = BeautifulSoup(html, "lxml")
        article = soup.select_one(".entry-content") or soup.select_one("article") or soup.select_one("main") or soup.body
        if not article:
            return base_fallback

        # Title & updated version (search full article top/header)
        title_el = soup.select_one("h1.entry-title") or article.select_one("h1")
        title = _text_inline(title_el) if title_el else base_fallback["title"]
        if title.lower() in ("infographic", "infographics", "new content", "character overview"):
            title = f"{slug.replace('-', ' ').title()} Quick Guide"

        top_text = _clean_inline((soup.select_one("article") or article).get_text(" ", strip=True))[:1800]
        updated_ver = _extract_version(top_text)

        # 1. Extract useful graphics (infographics & charts ONLY) BEFORE decomposing sections
        graphics = extract_useful_graphics(article, slug)
        info_url = next((g["url"] for g in graphics if g["kind"] == "infographic"), None)
        if not info_url and graphics:
            info_url = graphics[0]["url"]

        # 2. Decompose scripts, styles, TOC, glossary & verbatim talent/constellation description accordions
        for bad in article.select("script, style, nav, .ez-toc-container, .kqm-toc, .wp-block-ub-table-of-contents, .wp-block-spacer"):
            bad.decompose()

        for tog in list(article.select(".wp-block-ub-content-toggle, .wp-block-ub-content-toggle-accordion")):
            title_wrap = tog.select_one(".wp-block-ub-content-toggle-accordion-title-wrap, .wp-block-ub-content-toggle-accordion-title")
            t_low = _text_inline(title_wrap).lower() if title_wrap else ""
            body_txt = tog.get_text("\n", strip=True)
            glossary_hits = sum(1 for ln in body_txt.splitlines() if _is_glossary_line(ln))
            if (
                any(
                    k in t_low
                    for k in (
                        "glossary", "notation", "legend", "abbreviation",
                        "talent description", "constellation description",
                        "ascension", "changelog", "credits", "teammate artifact",
                    )
                )
                or glossary_hits >= 2
            ):
                tog.decompose()

        # 3. Extract tabbed Constellations cleanly (and strip Talent Overview verbatim tabs)
        constellations_list: list[dict[str, Any]] = []
        for tab_block in list(article.select(".wp-block-ub-tabbed-content")):
            tab_titles = [_text_inline(t) for t in tab_block.select(".wp-block-ub-tabbed-content-tab-title-wrap")]
            tab_contents = tab_block.select(".wp-block-ub-tabbed-content-tab-content-wrap")
            is_cons = any("constellation" in tt.lower() or re.match(r"^c[1-6]\b", tt.lower()) for tt in tab_titles)
            if is_cons and tab_titles and tab_contents:
                for tt, tc in zip(tab_titles, tab_contents):
                    for nt in tc.select(".wp-block-ub-content-toggle"):
                        nt.decompose()
                    paras = [
                        _text_inline(p)
                        for p in tc.find_all(["p", "li"])
                        if _text_inline(p) and not _is_web_junk(_text_inline(p))
                    ]
                    body = "\n".join(dict.fromkeys(paras))
                    if body:
                        constellations_list.append({
                            "title": re.sub(r"\s+", " ", tt),
                            "details": _smart_trim(body, 900),
                            "tag": "",
                            "rotation": "",
                            "matchedId": None,
                        })
                tab_block.decompose()
            else:
                prev_h = tab_block.find_previous(["h1", "h2", "h3"])
                if prev_h and any(k in _text_inline(prev_h).lower() for k in ("talent overview", "talents")):
                    tab_block.decompose()

        # Also decompose Notable Teammates interactive filter widgets so teammate blurbs don't flood teams
        for cf in list(article.select(".wp-block-ub-content-filter")):
            cf.decompose()

        # 4. Pre-scan multi-build chapters
        build_chapters = _detect_build_chapters(article, title)

        # 5. Linear structured traversal
        pros: list[str] = []
        cons: list[str] = []
        playstyles: list[dict[str, Any]] = []
        talent_prio_parts: list[str] = []
        combos_list: list[dict[str, Any]] = []
        top_er_items: list[dict[str, Any]] = []
        top_er_notes: list[str] = []
        extra_buffers: dict[str, list[str]] = {}
        extra_order: list[str] = []

        builds: list[dict[str, Any]] = []
        default_build = _new_build("")
        active_build: dict[str, Any] = default_build
        in_named_build = False

        rec_weapon_ids: list[str] = []
        rec_artifact_ids: list[str] = []

        cur_h1 = ""
        cur_h2 = ""
        cur_h3 = ""
        cur_h4 = ""
        cur_playstyle: dict[str, Any] | None = None
        last_team_item: dict[str, Any] | None = None
        last_stat_build: dict[str, Any] | None = None
        seen_example_teams_heading = False

        def _ensure_build(name: str) -> dict[str, Any]:
            nonlocal active_build, in_named_build
            for b in builds:
                if b["name"].lower() == name.lower():
                    active_build = b
                    in_named_build = True
                    return b
            b = _new_build(name)
            builds.append(b)
            active_build = b
            in_named_build = True
            return b

        def _append_extra(h: str, txt: str) -> None:
            if not txt or _is_web_junk(txt):
                return
            if h not in extra_buffers:
                extra_buffers[h] = []
                extra_order.append(h)
            if txt not in extra_buffers[h]:
                extra_buffers[h].append(txt)

        def _section_mode() -> str:
            h1l, h2l, h3l, h4l = cur_h1.lower(), cur_h2.lower(), cur_h3.lower(), cur_h4.lower()
            if any(k in h1l for k in ("infographic", "credits", "table of contents", "changelog")) or any(
                k in h2l for k in ("infographic", "credits", "table of contents", "changelog")
            ):
                return "skip"
            if h2l == "pros" or h3l == "pros":
                return "pros"
            if h2l == "cons" or h3l == "cons":
                return "cons"
            # Check specific gear/team subsections FIRST so H1="Playstyles" (Barbara) or H2="Teammate Artifact Sets" (Skirk) never misroute!
            if any(k in h3l or k in h2l or k in h4l for k in ("teammate artifact", "notable teammate", "limited roster")):
                return "skip_teammates"
            if any(k in h3l or k in h2l or k in h4l for k in ("example team", "notable team")):
                return "teams"
            if any(k in h3l or k in h2l or k in h4l for k in ("artifact stat", "artifacts stat", "main stat")):
                return "artifact_stats"
            if any(k in h3l or k in h2l or k in h4l for k in ("artifact set", "artifacts set")):
                return "artifact_sets"
            if any(k in h3l or k in h2l or k in h1l for k in ("weapon",)):
                return "weapons"
            if any(k in h3l or k in h2l or k in h1l for k in ("er requirement", "energy recharge")):
                return "er"
            if "talent priority" in h3l or "talent priority" in h2l or ("level" in h3l and "talent" in h3l) or ("level" in h2l and "talent" in h2l):
                return "talent_priority"
            if "talent overview" in h3l or "talent overview" in h2l or h2l == "talents":
                return "skip"
            if "playstyle" in h2l or ("playstyle" in h1l and not h3l):
                return "playstyles"
            if any(k in h3l or k in h2l for k in ("c1 vs", "constellation vs", "signature vs")):
                return "extra"
            if "new content" in h1l or "new content" in h2l:
                return "extra"
            if "constellation" in h2l or "constellation" in h1l:
                return "constellations"
            if any(k in h2l or k in h1l for k in ("combo", "attack cancel", "melee duration")) or any(
                k in h3l or k in h4l for k in ("cancel", "combo")
            ):
                if "team" not in h1l and "team" not in h2l:
                    return "combos"
            if any(k in h1l or k in h2l or k in h3l for k in ("team", "archetype")) or (
                in_named_build and h2l in ("aggravate", "quickbloom/hyperbloom", "quickbloom", "hyperbloom", "overload", "vaporize", "freeze", "electro-charged", "burgeon", "bloom", "mono pyro", "mono geo", "mono electro", "mono hydro", "mono cryo", "sunfire")
            ):
                return "teams"
            if "playstyle" in h1l:
                return "playstyles"
            if h2l in ("artifacts", "builds") and not h3l:
                return "skip"
            if h2l or h3l or h4l:
                return "extra"
            return "skip"

        def _team_archetype_label() -> str:
            skip_names = {"teams", "teambuilding", "team building", "team-building", "example teams", "notable teams", "teams and rotations", "teams & rotations", ""}
            for cand in (cur_h4, cur_h3, cur_h2):
                cl = cand.lower()
                if cl not in skip_names and cl != active_build["name"].lower():
                    return cand
            return ""

        def _register_team(raw_title: str, explicit_template: bool = False) -> dict[str, Any] | None:
            nonlocal last_team_item
            clean_t = _clean_inline(raw_title)
            if not clean_t or len(clean_t) < 4 or len(clean_t) > 130:
                return None
            if FOOTNOTE_LINE_RE.match(clean_t) or _is_web_junk(clean_t):
                return None
            slots, extracted_arch, slots_template = parse_team_slots(clean_t, matchers, char_id)
            if len(slots) < 3:
                return None
            arch = extracted_arch or _team_archetype_label()
            is_template = explicit_template or slots_template
            # Avoid exact duplicate team in same build
            for existing in active_build["teams"]:
                if existing["title"].lower() == clean_t.lower():
                    last_team_item = existing
                    return existing
            item = {
                "title": clean_t,
                "archetype": arch,
                "isTemplate": is_template,
                "slots": slots,
                "rotations": [],
                "details": "",
            }
            active_build["teams"].append(item)
            last_team_item = item
            return item

        def _register_notable_duo_team(heading_text: str) -> dict[str, Any] | None:
            """Fallback for Lisa-style `<h4>Notable Teams</h4><h5>Non-Quicken Raiden Shogun</h5>` cards."""
            nonlocal last_team_item
            clean_h = _clean_inline(heading_text)
            if not clean_h or len(clean_h) > 70:
                return None
            hits = _find_all_non_overlapping(clean_h, matchers["char_entries"])
            partner_id = next((cid for _, cid in hits if cid != char_id), None)
            if not partner_id:
                return None
            guide_lbl = slug.replace("-", " ").title()
            slots = [
                {"label": guide_lbl, "characterId": char_id or None, "altCharacterIds": [], "isFlex": False, "flexElement": "", "note": ""},
                {"label": clean_h, "characterId": partner_id, "altCharacterIds": [], "isFlex": False, "flexElement": "", "note": ""},
                {"label": "Flex", "characterId": None, "altCharacterIds": [], "isFlex": True, "flexElement": "", "note": ""},
                {"label": "Flex", "characterId": None, "altCharacterIds": [], "isFlex": True, "flexElement": "", "note": ""},
            ]
            item = {
                "title": f"{guide_lbl} — {clean_h}",
                "archetype": _team_archetype_label(),
                "isTemplate": True,
                "slots": slots,
                "rotations": [],
                "details": "",
            }
            active_build["teams"].append(item)
            last_team_item = item
            return item

        for elem in article.find_all(["h1", "h2", "h3", "h4", "h5", "table", "figure", "p", "li"]):
            # Headings
            if elem.name == "h1":
                t = _text_inline(elem)
                if not t or t == title:
                    continue
                cur_h1, cur_h2, cur_h3, cur_h4 = t, "", "", ""
                cur_playstyle = None
                last_team_item = None
                last_stat_build = None
                seen_example_teams_heading = False
                if ("h1", t) in build_chapters:
                    _ensure_build(t)
                elif t.lower() in GENERIC_H1_HEADINGS and in_named_build:
                    # Returning to a generic H1 like Credits or shared Teams (e.g. Hydro Traveler!)
                    if t.lower() in ("teams", "teambuilding", "teams and rotations"):
                        active_build = default_build
                        in_named_build = False
                continue

            if elem.name == "h2":
                t = _text_inline(elem)
                if not t:
                    continue
                cur_h2, cur_h3, cur_h4 = t, "", ""
                cur_playstyle = None
                last_team_item = None
                if ("h2", t) in build_chapters and cur_h1.lower() == "builds":
                    _ensure_build(t)
                    last_stat_build = None
                if "example team" in t.lower():
                    seen_example_teams_heading = True
                if "artifact stat" in t.lower() or "artifacts stat" in t.lower():
                    last_stat_build = None
                continue

            if elem.name == "h3":
                t = _text_inline(elem)
                if not t:
                    continue
                cur_h3, cur_h4 = t, ""
                last_team_item = None
                if "example team" in t.lower():
                    seen_example_teams_heading = True
                if _section_mode() == "playstyles":
                    cur_playstyle = {"title": t, "details": "", "tag": "", "rotation": "", "matchedId": None}
                    playstyles.append(cur_playstyle)
                continue

            if elem.name == "h4":
                t = _text_inline(elem)
                if not t:
                    continue
                cur_h4 = t
                last_team_item = None
                if _section_mode() == "playstyles":
                    cur_playstyle = {"title": t, "details": "", "tag": "", "rotation": "", "matchedId": None}
                    playstyles.append(cur_playstyle)
                continue

            if elem.name == "h5":
                # Jean-style 4-char team headers OR Lisa-style Notable Teams duo headers
                if _section_mode() == "teams":
                    t = _text_inline(elem)
                    if t:
                        if _register_team(t) is None and "notable team" in cur_h4.lower():
                            _register_notable_duo_team(t)
                continue

            mode = _section_mode()
            if mode in ("skip", "skip_teammates"):
                continue

            # Skip nested p/li inside tables or figures (handled by parent table/figure!)
            if elem.name in ("p", "li") and (elem.find_parent("table") is not None or elem.find_parent("figure") is not None):
                continue

            # --- TABLES ---
            if elem.name == "table":
                if mode == "artifact_stats":
                    sub_lbl = ""
                    if cur_h4 and "artifact stat" not in cur_h4.lower():
                        sub_lbl = cur_h4
                    elif cur_h3 and "artifact stat" not in cur_h3.lower() and "artifacts stat" not in cur_h3.lower():
                        sub_lbl = cur_h3
                    parsed_stats = _parse_artifact_stats_table(elem, sub_lbl)
                    if parsed_stats:
                        active_build["statBuilds"].extend(parsed_stats)
                        last_stat_build = parsed_stats[-1]
                    continue

                if mode == "er":
                    rows = []
                    for tr in elem.find_all("tr"):
                        cells = [_cell_text(td, br_join=" / ") for td in tr.find_all(["th", "td"])]
                        if any(cells):
                            rows.append(cells)
                    if not rows:
                        continue
                    header = rows[0] if len(rows) >= 2 and any(
                        k in (rows[0][0] or "").lower() for k in ("team", "scenario", "condition", "build", "burst", "situation", "role", "playstyle")
                    ) else None
                    data_rows = rows[1:] if header else rows
                    target_er = active_build["erItems"] if in_named_build else top_er_items
                    for r in data_rows:
                        non_empty = [c for c in r if c]
                        if not non_empty:
                            continue
                        if len(non_empty) >= 2:
                            if header and len(header) >= len(r):
                                det = " · ".join(f"{header[i]}: {r[i]}" for i in range(1, len(r)) if r[i])
                            else:
                                det = " · ".join(non_empty[1:])
                            target_er.append({"title": non_empty[0], "details": _smart_trim(det, 280), "tag": "", "rotation": "", "matchedId": None})
                        else:
                            if in_named_build:
                                active_build["erNotes"] = f"{active_build['erNotes']}\n{non_empty[0]}".strip()
                            else:
                                top_er_notes.append(non_empty[0])
                    continue

                if mode == "artifact_sets":
                    for tr in elem.find_all("tr"):
                        tds = tr.find_all(["th", "td"])
                        if not tds:
                            continue
                        t_col = _cell_text(tds[0], br_join=" / ")
                        d_col = "\n".join(_cell_text(td, br_join="\n") for td in tds[1:] if _cell_text(td, br_join="\n")).strip()
                        if not t_col or t_col.lower() in ("artifact set", "artifact sets", "set", "sets", "artifact") or _is_web_junk(t_col):
                            continue
                        d_col = _clean_inline(d_col)
                        if _is_web_junk(d_col):
                            d_col = ""
                        matched_title = match_artifacts_ordered(t_col, matchers)
                        # Fallback to description ONLY when title mentions a generic placeholder without set names
                        matched_all = matched_title if matched_title else (
                            [] if GENERIC_ARTIFACT_BUCKETS_RE.search(t_col) else match_artifacts_ordered(d_col, matchers)[:2]
                        )
                        for aid in matched_title:
                            if aid not in rec_artifact_ids:
                                rec_artifact_ids.append(aid)
                        pieces = detect_pieces_label(t_col, matched_title)
                        active_build["artifactSets"].append({
                            "title": _smart_trim(t_col, 160),
                            "piecesLabel": pieces,
                            "setIds": matched_all,
                            "details": _smart_trim(d_col, 900),
                        })
                    continue

                if mode == "weapons":
                    for tr in elem.find_all("tr"):
                        tds = tr.find_all(["th", "td"])
                        if not tds:
                            continue
                        t_col = _cell_text(tds[0], br_join=", ")
                        d_col = "\n".join(_cell_text(td, br_join="\n") for td in tds[1:] if _cell_text(td, br_join="\n")).strip()
                        if (
                            not t_col
                            or t_col.lower() in ("weapon", "weapons", "name", "weapon(s)", "sword", "claymore", "polearm", "catalyst", "bow")
                            or _is_web_junk(t_col)
                        ):
                            continue
                        d_col = _clean_inline(d_col)
                        if _is_web_junk(d_col):
                            d_col = ""
                        matched_title = match_weapons_ordered(t_col, char_weapon_type, matchers)
                        for wid in matched_title:
                            if wid not in rec_weapon_ids:
                                rec_weapon_ids.append(wid)
                        # Also collect specific weapons mentioned in description for Planner recommendations
                        if not matched_title and d_col:
                            for wid in match_weapons_ordered(d_col, char_weapon_type, matchers)[:3]:
                                if wid not in rec_weapon_ids:
                                    rec_weapon_ids.append(wid)
                        active_build["weapons"].append({
                            "title": _smart_trim(t_col, 180),
                            "weaponIds": matched_title,
                            "details": _smart_trim(d_col, 900),
                        })
                    continue

                if mode == "combos":
                    tag_lbl = cur_h4 or cur_h3 or ""
                    if tag_lbl.lower() == cur_h2.lower():
                        tag_lbl = ""
                    for tr in elem.find_all("tr"):
                        tds = tr.find_all(["th", "td"])
                        cells = [_cell_text(td, br_join=" ") for td in tds]
                        cells = [c for c in cells if c and not _is_web_junk(c)]
                        if not cells:
                            continue
                        if len(cells) >= 2:
                            combos_list.append({
                                "title": _smart_trim(cells[0], 140),
                                "details": _smart_trim(" ".join(cells[1:]), 700),
                                "tag": tag_lbl,
                                "rotation": "",
                                "matchedId": None,
                            })
                        else:
                            combos_list.append({
                                "title": _smart_trim(cells[0], 140),
                                "details": "",
                                "tag": tag_lbl,
                                "rotation": "",
                                "matchedId": None,
                            })
                    continue

                if mode == "teams":
                    for tr in elem.find_all("tr"):
                        tds = tr.find_all(["th", "td"])
                        cells = [_cell_text(td, br_join=" ") for td in tds]
                        cells = [c for c in cells if c]
                        if len(cells) >= 2 and ("—" in cells[0] or "–" in cells[0] or " - " in cells[0]):
                            tm = _register_team(cells[0])
                            if tm and not _is_web_junk(cells[1]):
                                tm["details"] = _smart_trim(" ".join(cells[1:]), 600)
                    continue

                if mode == "extra":
                    sec_h = cur_h4 or cur_h3 or cur_h2 or cur_h1 or "Notes"
                    for tr in elem.find_all("tr"):
                        cells = [_cell_text(td, br_join=" ") for td in tr.find_all(["th", "td"])]
                        cells = [c for c in cells if c and not _is_web_junk(c)]
                        if not cells:
                            continue
                        line = f"{cells[0]}: {' '.join(cells[1:])}" if len(cells) >= 2 else cells[0]
                        _append_extra(sec_h, _smart_trim(line, 500))
                    continue
                continue

            # --- FIGURES ---
            if elem.name == "figure":
                cap = elem.find("figcaption")
                if not cap:
                    continue
                cap_txt = _text_inline(cap)
                if not cap_txt or _is_web_junk(cap_txt):
                    continue
                if mode == "teams":
                    explicit_tpl = (not seen_example_teams_heading) and ("example" not in cur_h2.lower() and "example" not in cur_h3.lower())
                    _register_team(cap_txt, explicit_template=explicit_tpl)
                continue

            # --- PARAGRAPHS & LIST ITEMS ---
            classes = elem.get("class") or []

            # Substats callout box (`<p class="substats">`, `<p class="substats-2">`)
            if mode == "artifact_stats" and (
                "substats" in classes
                or "substats-2" in classes
                or re.match(r"^(?:Substat(?:s|\s+priorit)|Stat\s+Priorit)", _text_inline(elem), re.I)
            ):
                sub_txt = _clean_substats_paragraph(elem)
                if sub_txt:
                    if last_stat_build is None:
                        # Create a stat build container if substats appeared before/without table
                        sb = {"label": "", "sands": "", "goblet": "", "circlet": "", "substats": sub_txt, "notes": ""}
                        active_build["statBuilds"].append(sb)
                        last_stat_build = sb
                    else:
                        if last_stat_build["substats"]:
                            last_stat_build["substats"] = f"{last_stat_build['substats']}\n{sub_txt}"
                        else:
                            last_stat_build["substats"] = sub_txt
                continue

            # Rotation callout box (`<p class="rot">`)
            if mode == "teams" and (
                "rot" in classes
                or _text_inline(elem).lower().startswith("sample rotation")
            ):
                rots = parse_rotation_paragraph(elem)
                if rots and last_team_item is not None:
                    last_team_item["rotations"].extend(rots)
                continue

            txt = _text_inline(elem)
            if not txt or len(txt) < 3 or _is_web_junk(txt):
                continue

            # Faruzan-style centered bold team header: <p class="has-text-align-center"><strong>Faruzan — Wanderer — ...</strong></p>
            if mode == "teams" and elem.name == "p" and ("has-text-align-center" in classes or elem.find("strong") is not None):
                if ("—" in txt or "–" in txt) and len(txt) <= 115:
                    if _register_team(txt) is not None:
                        continue

            if mode == "pros":
                if txt not in pros:
                    pros.append(_smart_trim(txt, 320))
            elif mode == "cons":
                if txt not in cons:
                    cons.append(_smart_trim(txt, 320))
            elif mode == "playstyles":
                if cur_playstyle is not None:
                    cur_playstyle["details"] = f"{cur_playstyle['details']}\n{txt}".strip() if cur_playstyle["details"] else txt
                else:
                    cur_playstyle = {"title": cur_h2 or "Playstyle", "details": txt, "tag": "", "rotation": "", "matchedId": None}
                    playstyles.append(cur_playstyle)
            elif mode == "talent_priority":
                if txt not in talent_prio_parts:
                    talent_prio_parts.append(txt)
            elif mode == "constellations":
                if not constellations_list and re.match(r"^C[1-6]\b", txt):
                    constellations_list.append({
                        "title": txt.split(":", 1)[0],
                        "details": _smart_trim(txt, 600),
                        "tag": "",
                        "rotation": "",
                        "matchedId": None,
                    })
            elif mode == "combos":
                if len(combos_list) < 12 and not FOOTNOTE_LINE_RE.match(txt):
                    combos_list.append({
                        "title": cur_h4 or cur_h3 or cur_h2 or "Combo",
                        "details": _smart_trim(txt, 700),
                        "tag": "",
                        "rotation": "",
                        "matchedId": None,
                    })
            elif mode == "er":
                if in_named_build:
                    active_build["erNotes"] = f"{active_build['erNotes']}\n{txt}".strip()
                else:
                    top_er_notes.append(txt)
            elif mode == "artifact_stats":
                if last_stat_build is not None:
                    if len(last_stat_build["notes"]) < 700:
                        last_stat_build["notes"] = _smart_trim(
                            f"{last_stat_build['notes']}\n{txt}".strip() if last_stat_build["notes"] else txt,
                            750,
                        )
            elif mode == "artifact_sets":
                if elem.name == "li" and not active_build["artifactSets"]:
                    matched = match_artifacts_ordered(txt, matchers)
                    for aid in matched:
                        if aid not in rec_artifact_ids:
                            rec_artifact_ids.append(aid)
                    active_build["artifactSets"].append({
                        "title": _smart_trim(txt, 140),
                        "piecesLabel": detect_pieces_label(txt, matched),
                        "setIds": matched,
                        "details": _smart_trim(txt, 600),
                    })
            elif mode == "weapons":
                if elem.name == "li" and not active_build["weapons"]:
                    matched = match_weapons_ordered(txt, char_weapon_type, matchers)
                    for wid in matched:
                        if wid not in rec_weapon_ids:
                            rec_weapon_ids.append(wid)
                    active_build["weapons"].append({
                        "title": _smart_trim(txt, 140),
                        "weaponIds": matched,
                        "details": _smart_trim(txt, 600),
                    })
            elif mode == "teams":
                if last_team_item is not None:
                    # Footnote paragraph immediately after a rotation
                    if FOOTNOTE_LINE_RE.match(txt) and last_team_item["rotations"]:
                        last_team_item["rotations"][-1]["footnotes"].append(_smart_trim(txt, 260))
                    elif not last_team_item["isTemplate"] or not last_team_item["details"]:
                        if len(last_team_item["details"]) < 550:
                            last_team_item["details"] = _smart_trim(
                                f"{last_team_item['details']}\n{txt}".strip() if last_team_item["details"] else txt,
                                650,
                            )
            elif mode == "extra":
                sec_h = cur_h4 or cur_h3 or cur_h2 or cur_h1 or "Notes"
                _append_extra(sec_h, txt)

        # Finalize builds list cleanly:
        # If multi-build guide ALSO had shared Teams at top level (`default_build["teams"]`), attach or preserve cleanly.
        has_default_content = any([
            default_build["statBuilds"],
            default_build["artifactSets"],
            default_build["weapons"],
            default_build["teams"],
            default_build["erItems"],
        ])
        if builds:
            if has_default_content:
                # If default_build ONLY has shared teams (like Hydro Traveler!) and named builds lack teams, attach shared teams to each or keep as shared
                if default_build["teams"] and not any(b["teams"] for b in builds):
                    for b in builds:
                        b["teams"] = list(default_build["teams"])
                    default_build["teams"] = []
                if any([default_build["statBuilds"], default_build["artifactSets"], default_build["weapons"], default_build["teams"]]):
                    default_build["name"] = "General"
                    builds.insert(0, default_build)
            # Filter out completely empty ghost builds
            builds = [
                b for b in builds
                if any([b["statBuilds"], b["artifactSets"], b["weapons"], b["teams"], b["erItems"]])
            ]
        elif has_default_content:
            builds = [default_build]

        # Post-clean each build: trim erNotes, drop template teams if real example teams exist? Keep templates tagged `isTemplate=True` so UI shows real teams first!
        for b in builds:
            b["erNotes"] = _smart_trim(b["erNotes"], 600)
            b["erItems"] = b["erItems"][:12]
            b["artifactSets"] = b["artifactSets"][:12]
            b["weapons"] = b["weapons"][:18]
            b["teams"] = b["teams"][:16]

        for ps in playstyles:
            ps["details"] = _smart_trim(ps["details"], 900)

        extra_sections: list[dict[str, str]] = []
        for h in extra_order:
            joined = "\n".join(extra_buffers[h]).strip()
            if len(joined) >= 20 and len(extra_sections) < 6:
                extra_sections.append({"heading": h, "content": _smart_trim(joined, 1200)})

        talent_prio = _smart_trim("\n".join(talent_prio_parts), 900)
        top_er_notes_str = _smart_trim("\n".join(dict.fromkeys(top_er_notes)), 650)

        has_structured = bool(builds or playstyles or constellations_list or talent_prio or top_er_items or graphics)
        tier = 1 if has_structured else 3

        return {
            "characterId": char_id,
            "slug": slug,
            "url": url,
            "title": title,
            "guideType": "quick",
            "updatedVersion": updated_ver,
            "fallbackTier": tier,
            "infographicUrl": info_url,
            "graphics": graphics,
            "pros": pros[:8],
            "cons": cons[:8],
            "playstyles": playstyles[:8],
            "talentPriority": talent_prio,
            "combosList": combos_list[:10],
            "constellationsList": constellations_list[:8],
            "erItems": top_er_items[:12],
            "erNotes": top_er_notes_str,
            "builds": builds,
            "extraSections": extra_sections,
            "recommendedWeaponIds": rec_weapon_ids[:16],
            "recommendedArtifactSetIds": rec_artifact_ids[:12],
        }
    except Exception:
        return base_fallback


# --- Extended-Only Stub Builder (NO scraping huge Extended Guide prose!) ---

def build_extended_only_guide(
    char_id: str,
    slug: str,
    extended_url: str,
    infographic_page_urls: list[tuple[str, str]],
    fetch_text_fn: Callable[[str], str | None],
) -> dict[str, Any]:
    """
    Build a crisp `guideType="extended_only"` record for characters without a Quick Guide
    (e.g. Anemo/Geo/Electro Traveler, Xinyan): grabs official KQM infographic image URL(s)
    from `/i/<slug>/` pages or the Extended Guide header, plus direct link to the full guide.
    """
    graphics: list[dict[str, str]] = []
    seen: set[str] = set()

    for label, i_url in infographic_page_urls[:4]:
        html = fetch_text_fn(i_url) or ""
        if not html:
            continue
        # KQM /i/ pages embed the full infographic URL directly in og:image / page HTML
        matches = re.findall(r"https://kqm-uploads\.keqingmains\.com/wp-content/uploads/[^\s\"'<>]+\.(?:png|webp|jpg|jpeg)", html, re.I)
        best = next(
            (u for u in matches if not re.search(r"logo|favicon|cropped-|icon|150x150|300x", u, re.I)),
            None,
        )
        if best and best not in seen:
            seen.add(best)
            graphics.append({"url": best, "caption": label or "Infographic", "kind": "infographic"})

    # Also grab title & updatedVersion (and fallback infographic if /i/ had none) from Extended page
    title = f"{slug.replace('-', ' ').title()} Extended Guide"
    updated_ver = None
    ext_html = fetch_text_fn(extended_url) or ""
    if ext_html:
        soup = BeautifulSoup(ext_html, "lxml")
        h1 = soup.select_one("h1.entry-title") or soup.select_one("h1")
        if h1:
            t = _clean_inline(h1.get_text(" ", strip=True))
            if t:
                title = t
        top_txt = _clean_inline((soup.select_one("article") or soup.body or soup).get_text(" ", strip=True))[:1500]
        updated_ver = _extract_version(top_txt)
        if not graphics:
            for im in (soup.select_one(".entry-content") or soup).find_all("img"):
                src = (im.get("data-src") or im.get("src") or "").strip()
                if src.startswith("http") and "infographic" in src.lower() and src not in seen:
                    seen.add(src)
                    cap = _clean_inline(im.get("alt") or "") or "Infographic"
                    graphics.append({"url": src, "caption": cap, "kind": "infographic"})
                    if len(graphics) >= 4:
                        break

    return {
        "characterId": char_id,
        "slug": slug,
        "url": extended_url,
        "title": title,
        "guideType": "extended_only",
        "updatedVersion": updated_ver,
        "fallbackTier": 1,
        "infographicUrl": graphics[0]["url"] if graphics else None,
        "graphics": graphics,
        "pros": [],
        "cons": [],
        "playstyles": [],
        "talentPriority": "",
        "combosList": [],
        "constellationsList": [],
        "erItems": [],
        "erNotes": "",
        "builds": [],
        "extraSections": [],
        "recommendedWeaponIds": [],
        "recommendedArtifactSetIds": [],
    }


# --- Homepage Discovery (Quick Guides + Extended Guides + /i/ Infographics) ---

NON_CHARACTER_KQM_SLUGS = {
    "misc", "about", "contribute", "guides", "blog", "news", "tcg", "events",
    "infographics", "archive", "feedback", "privacy-policy", "support-us",
    "partners", "contact", "contact-us", "cookie-policy", "join-us", "authors",
    "theorycrafting", "eventrules", "kqm-bot", "network", "other-guides",
    "patreon", "standards", "methodology", "kqm-standards", "genshin-impact",
}


def discover_kqm_homepage(html: str) -> tuple[dict[str, str], dict[str, str], dict[str, list[tuple[str, str]]]]:
    """
    Parse KQM homepage to discover:
      1. `quick_guides`: slug -> Quick Guide URL (`/q/<slug>-quickguide/`)
      2. `extended_guides`: slug -> Extended Guide URL (`/<slug>/`)
      3. `infographic_pages`: base_slug -> list of `(caption, url)` from `/i/<slug>/`
    """
    quick_guides: dict[str, str] = {}
    extended_guides: dict[str, str] = {}
    infographic_pages: dict[str, list[tuple[str, str]]] = {}

    if not html:
        return quick_guides, extended_guides, infographic_pages

    soup = BeautifulSoup(html, "lxml")
    for a in soup.find_all("a", href=True):
        href = (a.get("href") or "").strip()
        if not href:
            continue
        full_url = href if href.startswith("http") else f"https://keqingmains.com{href}"

        mq = re.search(r"/q/([a-z0-9-]+)-quickguide/?$", full_url)
        if mq:
            quick_guides[mq.group(1)] = full_url.rstrip("/") + "/"
            continue

        mi = re.search(r"/i/([a-z0-9-]+)/?$", full_url)
        if mi:
            islug = mi.group(1)
            norm_url = full_url.rstrip("/") + "/"
            # Map both exact slug and prefix (e.g. "xinyan-physical" -> "xinyan")
            cap = islug.replace("-", " ").title()
            for key in {islug, islug.split("-")[0]}:
                lst = infographic_pages.setdefault(key, [])
                if all(u != norm_url for _, u in lst):
                    lst.append((cap, norm_url))
            continue

        me = re.match(r"^https://keqingmains\.com/([a-z0-9-]+)/?$", full_url)
        if me:
            eslug = me.group(1)
            if eslug not in NON_CHARACTER_KQM_SLUGS and not eslug.endswith("-1"):
                extended_guides[eslug] = full_url.rstrip("/") + "/"

    return quick_guides, extended_guides, infographic_pages


# --- Automated Full-Corpus KQM Audit ---

AUDIT_WEB_JUNK_RE = re.compile(
    r"(?:hover\s+over|click\s+to\s+expand|tap\s+to\s+expand|table\s+of\s+contents|this\s+is\s+not\s+a\s+comprehensive\s+list|this\s+list\s+is\s+not\s+ranked)",
    re.IGNORECASE,
)


def audit_kqm_guides(
    kqm_guides: dict[str, dict[str, Any]],
) -> dict[str, Any]:
    """
    Comprehensive automated quality audit over the entire generated `kqm_guides.json`.
    Detects leftover web junk, glued stat tables, empty sections, unmatched weapons/sets/team slots,
    and noisy graphic URLs across ALL unique slugs.
    """
    seen_slugs: set[str] = set()
    web_junk_hits: list[tuple[str, str]] = []
    glued_stats_hits: list[tuple[str, dict[str, Any]]] = []
    empty_stats: list[str] = []
    empty_sets: list[str] = []
    empty_weapons: list[str] = []
    empty_teams: list[str] = []
    unmatched_weapons: list[tuple[str, str]] = []
    unmatched_artifacts: list[tuple[str, str]] = []
    unmatched_team_slots: list[tuple[str, str]] = []
    bad_graphics: list[tuple[str, str]] = []

    quick_count = 0
    extended_count = 0
    total_graphics = 0
    multi_build_count = 0
    grouped_weapons_matched = 0
    combo_sets_matched = 0

    for g in kqm_guides.values():
        slug = str(g.get("slug") or "")
        if slug in seen_slugs:
            continue
        seen_slugs.add(slug)

        gtype = g.get("guideType", "quick")
        graphics = g.get("graphics") or []
        total_graphics += len(graphics)

        for gr in graphics:
            u = str(gr.get("url") or "")
            if SKIP_IMG_URL_RE.search(u.rsplit("/", 1)[-1]):
                bad_graphics.append((slug, u))

        if gtype == "extended_only":
            extended_count += 1
            continue

        quick_count += 1

        # Scan all textual content for leftover web junk
        def _scan_text(val: Any, path: str) -> None:
            if isinstance(val, str):
                m = AUDIT_WEB_JUNK_RE.search(val)
                if m:
                    web_junk_hits.append((slug, f"{path}: {m.group(0)}"))
            elif isinstance(val, list):
                for idx, it in enumerate(val):
                    _scan_text(it, f"{path}[{idx}]")
            elif isinstance(val, dict):
                for k, v in val.items():
                    if k not in ("url", "htmlUrl", "infographicUrl"):
                        _scan_text(v, f"{path}.{k}")

        _scan_text(g, slug)

        builds = g.get("builds") or []
        if len(builds) >= 2:
            multi_build_count += 1

        any_stats = False
        any_sets = False
        any_weapons = False
        any_teams = False

        for b in builds:
            sbs = b.get("statBuilds") or []
            if sbs:
                any_stats = True
            for sb in sbs:
                for slot_k in ("sands", "goblet", "circlet"):
                    sv = str(sb.get(slot_k) or "")
                    if re.search(r"\b(?:sands|goblet|circlet)\b", sv, re.I):
                        glued_stats_hits.append((slug, sb))
                        break

            sets = b.get("artifactSets") or []
            if sets:
                any_sets = True
            for s in sets:
                sids = s.get("setIds") or []
                if len(sids) >= 2:
                    combo_sets_matched += 1
                stitle = str(s.get("title") or "")
                if not sids and not GENERIC_ARTIFACT_BUCKETS_RE.search(stitle):
                    unmatched_artifacts.append((slug, stitle))

            weaps = b.get("weapons") or []
            if weaps:
                any_weapons = True
            for w in weaps:
                wids = w.get("weaponIds") or []
                if len(wids) >= 2:
                    grouped_weapons_matched += 1
                wtitle = str(w.get("title") or "")
                if not wids and not GENERIC_WEAPON_BUCKETS_RE.search(wtitle):
                    unmatched_weapons.append((slug, wtitle))

            teams = b.get("teams") or []
            if teams:
                any_teams = True
            for tm in teams:
                for sl in tm.get("slots") or []:
                    if not sl.get("characterId") and sl.get("isFlex"):
                        lbl = str(sl.get("label") or "")
                        nl = _norm(lbl)
                        # Check if it's genuinely a flex/role/element slot vs an unmatched character name!
                        words = set(nl.split())
                        if not (nl in FLEX_KEYWORDS or words.intersection(FLEX_KEYWORDS)):
                            unmatched_team_slots.append((slug, lbl))

        if not any_stats:
            empty_stats.append(slug)
        if not any_sets:
            empty_sets.append(slug)
        if not any_weapons:
            empty_weapons.append(slug)
        if not any_teams:
            empty_teams.append(slug)

    return {
        "uniqueQuickGuides": quick_count,
        "uniqueExtendedOnly": extended_count,
        "multiBuildGuides": multi_build_count,
        "totalGraphics": total_graphics,
        "groupedWeaponsMatched": grouped_weapons_matched,
        "comboSetsMatched": combo_sets_matched,
        "webJunkHits": web_junk_hits,
        "gluedStatsHits": glued_stats_hits,
        "emptyStats": empty_stats,
        "emptySets": empty_sets,
        "emptyWeapons": empty_weapons,
        "emptyTeams": empty_teams,
        "unmatchedWeapons": unmatched_weapons,
        "unmatchedArtifacts": unmatched_artifacts,
        "unmatchedTeamSlots": unmatched_team_slots,
        "badGraphics": bad_graphics,
    }
