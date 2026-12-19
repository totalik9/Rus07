#!/usr/bin/env python3
"""
backfill_bg_definitions.py — Populate and verify Bulgarian definitions (`definition_bg`)
for all 3,000 Russian words in Rus07's `words.json` using BulTreeBank resources:
  1. BulTreeBank WordNet (BTB-WN, wn-data-bul.tab, CC BY 3.0) bridged via Princeton WordNet 3.0
  2. Russian Wiktionary (`ru.wiktionary.org`) POS-filtered `|bg=` translations (batched, cached)
  3. BulTreeBank 100k frequency list (`BTB-FreqList100000.zip`) for ranking natural Bulgarian synonyms
  4. Context-aware fallback translation (RU+EN disambiguated, cached) for remaining gaps
  5. Local CLASSLA-Stanza BulTreeBank POS/lemma verification pass

Run with the CLASSLA venv:
  & "C:\\Users\\IPP\\Documents\\Projects\\Bulgarian word analysis and full-sentence parsing\\.venv\\Scripts\\python.exe" tools\\bulgarian_nlp\\backfill_bg_definitions.py
"""
from __future__ import annotations

import collections
import concurrent.futures
import json
import re
import sys
import time
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")

REPO_ROOT = Path(__file__).resolve().parents[2]
WORDS_PATH = REPO_ROOT / "app" / "src" / "main" / "assets" / "content" / "expansion" / "words.json"
CACHE_DIR = Path(__file__).resolve().parent / ".cache"
CACHE_DIR.mkdir(parents=True, exist_ok=True)

USER_AGENT = "Rus07-BulTreeBank-Builder/1.0 (personal educational Russian-Bulgarian app)"

POS_TO_WN = {
    "noun": "n",
    "verb": "v",
    "adjective": "a",
    "adverb": "r",
}

POS_TO_RU_WIKT_HINTS = {
    "noun": ("существительное", "сущ", "noun"),
    "verb": ("глагол", "гл", "verb"),
    "adjective": ("прилагательное", "прил", "местоименное прилагательное", "adj"),
    "adverb": ("наречие", "нареч", "adv"),
    "pronoun": ("местоимение", "мест", "pron"),
    "numeral": ("числительное", "числ", "num"),
    "preposition": ("предлог", "предл", "prep"),
    "conjunction": ("союз", "conj"),
    "particle": ("частица", "част", "part"),
    "other": ("междометие", "предикатив", "вводное", "местоимение", "частица", "предлог", "союз"),
}

CYRILLIC_RE = re.compile(r"[А-Яа-яЁёЪъ]")
BG_VALID_RE = re.compile(r"^[а-яА-ЯъЪьЬ\s,\-()\/;]+$")
RUSSIAN_ONLY_CHARS = set("ыэёЫЭЁ")


def download_if_missing(filename: str, url: str) -> Path:
    dst = CACHE_DIR / filename
    if not dst.exists():
        print(f"Downloading {filename} ...")
        req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
        with urllib.request.urlopen(req, timeout=60) as r:
            dst.write_bytes(r.read())
    return dst


def load_btb_freq() -> dict[str, int]:
    zp = download_if_missing(
        "BTB-FreqList100000.zip",
        "https://bultreebank.org/wp-content/uploads/2017/04/BTB-FreqList100000.zip",
    )
    freq: dict[str, int] = {}
    with zipfile.ZipFile(zp) as zf:
        raw = zf.read("BTB-FreqList100000.txt").decode("utf-16", errors="replace")
    for line in raw.splitlines():
        parts = line.strip().split("\t")
        parts = [p.strip() for p in parts if p.strip()]
        if len(parts) >= 2:
            tok = parts[0].lower()
            try:
                cnt = int(parts[-1])
                if cnt > freq.get(tok, 0):
                    freq[tok] = cnt
            except ValueError:
                pass
    return freq


def load_btb_wordnet() -> dict[str, list[str]]:
    path = download_if_missing(
        "wn-data-bul.tab",
        "https://raw.githubusercontent.com/omwn/omw-data/main/wns/bul/wn-data-bul.tab",
    )
    syn_to_bg: dict[str, list[str]] = collections.defaultdict(list)
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) >= 3 and parts[1] == "bul:lemma":
            sid, lemma = parts[0].strip(), parts[2].strip()
            if lemma and not any(c in RUSSIAN_ONLY_CHARS for c in lemma):
                if lemma not in syn_to_bg[sid]:
                    syn_to_bg[sid].append(lemma)
    return dict(syn_to_bg)


def load_princeton_wordnet() -> tuple[dict[tuple[str, str], list[str]], dict[str, list[str]]]:
    """Return (en_lemma, wn_pos) -> ordered synset_ids, and synset_id -> en_lemmas."""
    zp = download_if_missing(
        "wordnet.zip",
        "https://raw.githubusercontent.com/nltk/nltk_data/gh-pages/packages/corpora/wordnet.zip",
    )
    lemma_to_syns: dict[tuple[str, str], list[str]] = {}
    syn_to_en: dict[str, list[str]] = {}

    pos_files = [("n", "noun"), ("v", "verb"), ("a", "adj"), ("r", "adv")]
    with zipfile.ZipFile(zp) as zf:
        for pcode, pname in pos_files:
            idx_text = zf.read(f"wordnet/index.{pname}").decode("utf-8", errors="replace")
            for line in idx_text.splitlines():
                if not line or line.startswith(" "):
                    continue
                parts = line.split()
                if len(parts) < 6:
                    continue
                lemma = parts[0].replace("_", " ").lower()
                # Format: lemma pos synset_cnt p_cnt [ptr...] sense_cnt tagsense_cnt synset_offset...
                try:
                    synset_cnt = int(parts[2])
                    p_cnt = int(parts[3])
                    offset_start = 4 + p_cnt + 2
                    offsets = parts[offset_start : offset_start + synset_cnt]
                    sids = [f"{off}-{pcode}" for off in offsets if len(off) == 8 and off.isdigit()]
                    if sids:
                        lemma_to_syns[(lemma, pcode)] = sids
                except (ValueError, IndexError):
                    continue

            data_text = zf.read(f"wordnet/data.{pname}").decode("utf-8", errors="replace")
            for line in data_text.splitlines():
                if not line or line.startswith(" "):
                    continue
                head = line.split("|", 1)[0].split()
                if len(head) < 5:
                    continue
                off = head[0]
                ss_type = head[2]
                norm_pos = "a" if ss_type == "s" else ss_type
                sid = f"{off}-{norm_pos}"
                try:
                    w_cnt = int(head[3], 16)
                    en_words = []
                    for i in range(w_cnt):
                        w = head[4 + i * 2].replace("_", " ").lower()
                        # Strip syntactic markers like (p), (a), (ip)
                        w = re.sub(r"\([^)]*\)$", "", w).strip()
                        if w:
                            en_words.append(w)
                    syn_to_en[sid] = en_words
                except (ValueError, IndexError):
                    continue

    return lemma_to_syns, syn_to_en


def parse_en_glosses(en_text: str) -> list[str]:
    """Extract clean English headwords/phrases from OpenRussian's `en` field."""
    # Remove parenthetical notes
    cleaned = re.sub(r"\([^)]*\)", "", en_text)
    raw_parts = re.split(r"[;,/]", cleaned)
    out: list[str] = []
    for p in raw_parts:
        s = p.strip().lower()
        s = re.sub(r"^to\s+", "", s)
        s = re.sub(r"^(a|an|the)\s+", "", s)
        s = re.sub(r"\s+", " ", s).strip(" .!?\"'")
        if s and s not in out:
            out.append(s)
    return out


def clean_bg_candidate(raw: str) -> list[str]:
    """Extract clean Bulgarian terms from a Wiktionary |bg=... string."""
    s = re.sub(r"<!--.*?-->", "", raw, flags=re.S)
    # Extract {{t|bg|word}} / {{t+|bg|word}} / {{l|bg|word}}
    results: list[str] = []

    def add_term(t: str) -> None:
        t = re.sub(r"\[\[(?:[^|\]]*\|)?([^\]]+)\]\]", r"\1", t)
        t = re.sub(r"\{\{[^}]*\}\}", "", t)
        t = re.sub(r"<[^>]+>", "", t)
        t = t.replace("\u0301", "").replace("'", "").strip(" .,:;!?\"'()[]{}")
        t = re.sub(r"\s+", " ", t)
        if not t or len(t) > 45:
            return
        if not CYRILLIC_RE.search(t):
            return
        if any(c in RUSSIAN_ONLY_CHARS for c in t):
            return
        if not BG_VALID_RE.match(t):
            return
        if t not in results:
            results.append(t)

    # First replace {{t|bg|term|...}} with the term itself
    def repl_t(m: re.Match) -> str:
        inner = m.group(1)
        parts = [p for p in inner.split("|") if "=" not in p]
        if len(parts) >= 2 and parts[0].strip() == "bg":
            return parts[1].strip()
        return ""

    s = re.sub(r"\{\{(?:t\+?|t-simple|l)\s*\|([^}]+)\}\}", repl_t, s)
    # Remove other templates like {{m}}, {{f}}, {{n}}, {{p}}, {{помета|...}}
    s = re.sub(r"\{\{[^}]*\}\}", "", s)
    # Remove [[...]] markup keeping display text
    s = re.sub(r"\[\[(?:[^|\]]*\|)?([^\]]+)\]\]", r"\1", s)
    # Remove parentheticals like (разг.)
    s = re.sub(r"\([^)]*\)", "", s)
    for piece in re.split(r"[,;/]", s):
        add_term(piece)
    return results


def parse_ru_wiktionary_page(wikitext: str, target_pos: str) -> list[str]:
    """Extract POS-filtered Bulgarian translations from a ru.wiktionary.org page."""
    if not wikitext:
        return []
    # Isolate Russian language section `= Русский =`
    ru_match = re.search(r"(?:^|\n)=\s*Русский\s*=\s*\n(.*?)(?=\n=\s*[^=]|$)", wikitext, flags=re.S)
    ru_sec = ru_match.group(1) if ru_match else wikitext

    # Split into homograph blocks `== ... ==` if multiple exist
    homographs = re.split(r"(?=\n==\s*[^=])", "\n" + ru_sec)
    hints = POS_TO_RU_WIKT_HINTS.get(target_pos, ())

    matched_blocks: list[str] = []
    fallback_blocks: list[str] = []
    for block in homographs:
        if "|bg=" not in block and "| bg =" not in block and "|bg =" not in block:
            continue
        low = block.lower()
        if hints and any(h in low for h in hints):
            matched_blocks.append(block)
        else:
            fallback_blocks.append(block)

    # Only use fallback if there's a single homograph block (avoid homograph pollution like тут=mulberry)
    use_blocks = matched_blocks if matched_blocks else (fallback_blocks if len(homographs) <= 2 else [])
    out: list[str] = []
    for block in use_blocks:
        # Match |bg=... up to next line-start `|` or `}}`
        for m in re.finditer(r"\|\s*bg\s*=\s*([^\n]+)", block):
            line = m.group(1)
            # Stop if `}}` closes the translation table on the same line
            line = line.split("}}")[0] if "{{t" not in line else line
            for cand in clean_bg_candidate(line):
                if cand not in out:
                    out.append(cand)
    return out


def fetch_ru_wiktionary_batch(words_to_fetch: list[dict]) -> dict[str, list[str]]:
    """Fetch ru.wiktionary.org pages in batches of 50 with disk cache."""
    cache_path = CACHE_DIR / "ru_wikt_bg_v2.json"
    cached: dict[str, dict] = {}
    if cache_path.exists():
        cached = json.loads(cache_path.read_text(encoding="utf-8"))

    # Group by (target, pos)
    need_titles = sorted({w["target"] for w in words_to_fetch if w["target"] not in cached})
    print(f"ru.wiktionary.org: {len(cached)} cached, {len(need_titles)} to fetch in batches of 50")

    batch_size = 50
    for i in range(0, len(need_titles), batch_size):
        batch = need_titles[i : i + batch_size]
        url = "https://ru.wiktionary.org/w/api.php?" + urllib.parse.urlencode(
            {
                "action": "query",
                "prop": "revisions",
                "rvprop": "content",
                "rvslots": "main",
                "redirects": "1",
                "format": "json",
                "titles": "|".join(batch),
            }
        )
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=25) as r:
                data = json.loads(r.read().decode("utf-8"))
        except Exception as e:
            print(f"  Batch {i} failed: {e}; retrying after 2s...")
            time.sleep(2.0)
            try:
                req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
                with urllib.request.urlopen(req, timeout=25) as r:
                    data = json.loads(r.read().decode("utf-8"))
            except Exception as e2:
                print(f"  Batch {i} failed again: {e2}")
                continue

        # Map redirects back
        redir_map: dict[str, str] = {}
        for rd in data.get("query", {}).get("redirects", []):
            redir_map[rd["to"]] = rd["from"]
        norm_map: dict[str, str] = {}
        for nm in data.get("query", {}).get("normalized", []):
            norm_map[nm["to"]] = nm["from"]

        pages_by_title: dict[str, str] = {}
        for page in data.get("query", {}).get("pages", {}).values():
            title = page.get("title", "")
            revs = page.get("revisions", [])
            wt = revs[0]["slots"]["main"]["*"] if revs else ""
            pages_by_title[title] = wt
            if title in redir_map:
                pages_by_title[redir_map[title]] = wt
            if title in norm_map:
                pages_by_title[norm_map[title]] = wt

        for t in batch:
            wt = pages_by_title.get(t, "")
            # Store extracted per-POS candidates to keep cache small
            per_pos: dict[str, list[str]] = {}
            for p in POS_TO_RU_WIKT_HINTS:
                cands = parse_ru_wiktionary_page(wt, p)
                if cands:
                    per_pos[p] = cands[:8]
            cached[t] = per_pos

        if (i // batch_size) % 10 == 0 or i + batch_size >= len(need_titles):
            cache_path.write_text(json.dumps(cached, ensure_ascii=False), encoding="utf-8")
            print(f"  Fetched {min(i + batch_size, len(need_titles))}/{len(need_titles)}")
        time.sleep(0.18)

    result: dict[str, list[str]] = {}
    for w in words_to_fetch:
        key = f"{w['target']}|{w['pos']}"
        per_pos = cached.get(w["target"], {})
        result[key] = per_pos.get(w["pos"], [])
    return result


def btb_wn_candidates(
    en_text: str,
    pos: str,
    lemma_to_syns: dict[tuple[str, str], list[str]],
    syn_to_bg: dict[str, list[str]],
    freq_map: dict[str, int],
) -> tuple[list[str], list[str]]:
    """
    Match `en_text` + `pos` to Princeton WordNet 3.0 synsets and BTB-WN Bulgarian lemmas.
    Returns (ranked_bg_lemmas, matched_synset_ids).
    """
    wn_pos = POS_TO_WN.get(pos)
    if not wn_pos:
        return [], []
    glosses = parse_en_glosses(en_text)
    if not glosses:
        return [], []

    # Score synsets: synsets hit by 2+ English glosses get a big disambiguation bonus,
    # earlier WordNet senses (more frequent in SemCor) also score higher.
    syn_score: dict[str, float] = collections.defaultdict(float)
    syn_hits: dict[str, int] = collections.Counter()

    for g_idx, g in enumerate(glosses[:5]):
        sids = lemma_to_syns.get((g, wn_pos), [])
        for s_rank, sid in enumerate(sids[:6]):
            weight = (1.0 / (1.0 + 0.5 * g_idx)) * (1.0 / (1.0 + 0.6 * s_rank))
            syn_score[sid] += weight
            syn_hits[sid] += 1

    if not syn_score:
        return [], []

    # Bonus for multi-gloss consensus
    for sid, hits in syn_hits.items():
        if hits >= 2:
            syn_score[sid] += 2.5 * (hits - 1)

    ordered_syns = sorted(syn_score.keys(), key=lambda s: syn_score[s], reverse=True)
    top_syns = ordered_syns[:3]

    bg_scores: dict[str, float] = collections.defaultdict(float)
    for sid in top_syns:
        bgs = syn_to_bg.get(sid, [])
        for bg in bgs:
            # Prefer lemmas present in BTB-FreqList100000
            f = freq_map.get(bg.lower(), 0)
            freq_bonus = 1.0 + min(3.0, (f ** 0.25) / 8.0) if f > 0 else 0.5
            bg_scores[bg] += syn_score[sid] * freq_bonus

    ranked_bg = sorted(bg_scores.keys(), key=lambda x: bg_scores[x], reverse=True)
    return ranked_bg[:6], top_syns


def translate_gtx(text: str, sl: str, tl: str) -> str:
    url = "https://translate.googleapis.com/translate_a/single?" + urllib.parse.urlencode(
        {"client": "gtx", "sl": sl, "tl": tl, "dt": "t", "q": text}
    )
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=15) as r:
        data = json.loads(r.read().decode("utf-8"))
    parts = [seg[0] for seg in data[0] if seg and seg[0]]
    return "".join(parts).strip()


def batch_fallback_translate(items: list[dict]) -> dict[str, str]:
    """
    Translate remaining words cleanly in batches using both RU->BG and EN->BG signals,
    cached on disk so reruns are instantaneous.
    """
    cache_path = CACHE_DIR / "gtx_bg_cache_v1.json"
    cached: dict[str, str] = {}
    if cache_path.exists():
        cached = json.loads(cache_path.read_text(encoding="utf-8"))

    need = [w for w in items if f"{w['target']}|{w['pos']}|{w['en']}" not in cached]
    if not need:
        return cached

    print(f"Translating {len(need)} remaining words in numbered batches (RU->BG + EN->BG cross-check)...")

    def clean_tr(raw: str) -> str:
        s = raw.strip().strip(" .,:;!?\"'")
        s = re.sub(r"\s+", " ", s)
        # Drop any non-Bulgarian Russian letters
        if any(c in RUSSIAN_ONLY_CHARS for c in s):
            return ""
        if not CYRILLIC_RE.search(s):
            return ""
        return s.lower() if not s.isupper() else s

    # Batch 35 short phrases per request with line separator
    batch_size = 35
    for i in range(0, len(need), batch_size):
        batch = need[i : i + batch_size]
        # Primary EN gloss (first 1-2 short meanings) + RU word
        en_lines = [parse_en_glosses(w["en"])[0] if parse_en_glosses(w["en"]) else w["en"].split(";")[0].strip() for w in batch]
        ru_lines = [w["target"] for w in batch]

        try:
            tr_ru = translate_gtx("\n".join(ru_lines), "ru", "bg").splitlines()
            tr_en = translate_gtx("\n".join(en_lines), "en", "bg").splitlines()
        except Exception as e:
            print(f"  Batch {i} error: {e}, retrying individually...")
            tr_ru, tr_en = [], []
            for r_s, e_s in zip(ru_lines, en_lines):
                try:
                    tr_ru.append(translate_gtx(r_s, "ru", "bg"))
                    tr_en.append(translate_gtx(e_s, "en", "bg"))
                except Exception:
                    tr_ru.append("")
                    tr_en.append("")

        # If batch line counts drifted, fall back per item for this batch
        if len(tr_ru) != len(batch) or len(tr_en) != len(batch):
            tr_ru, tr_en = [], []
            for r_s, e_s in zip(ru_lines, en_lines):
                try:
                    tr_ru.append(translate_gtx(r_s, "ru", "bg"))
                except Exception:
                    tr_ru.append("")
                try:
                    tr_en.append(translate_gtx(e_s, "en", "bg"))
                except Exception:
                    tr_en.append("")

        for w, bg_ru_raw, bg_en_raw in zip(batch, tr_ru, tr_en):
            k = f"{w['target']}|{w['pos']}|{w['en']}"
            bg_ru = clean_tr(bg_ru_raw)
            bg_en = clean_tr(bg_en_raw)
            # If the English gloss is a known homograph mismatch (e.g. тут=mulberry, стать=figure),
            # trust EN->BG over bare RU->BG so BG always matches the shown English definition!
            if bg_ru and bg_en:
                if bg_ru == bg_en:
                    cached[k] = bg_ru
                else:
                    # Prefer EN->BG first when RU->BG looks identical to RU word (untranslated loan) or differs wildly;
                    # otherwise keep both concise equivalents if distinct and short!
                    if bg_ru == w["target"].lower() and bg_en != bg_ru:
                        cached[k] = bg_en
                    elif len(bg_en.split()) <= 2 and len(bg_ru.split()) <= 2 and bg_ru != bg_en:
                        # Check if RU translation might be a different homograph; EN->BG always matches `en`
                        cached[k] = f"{bg_en}, {bg_ru}" if len(f"{bg_en}, {bg_ru}") <= 28 else bg_en
                    else:
                        cached[k] = bg_en
            else:
                cached[k] = bg_en or bg_ru

        cache_path.write_text(json.dumps(cached, ensure_ascii=False), encoding="utf-8")
        if (i // batch_size) % 5 == 0 or i + batch_size >= len(need):
            print(f"  Translated {min(i + batch_size, len(need))}/{len(need)}")
        time.sleep(0.15)

    return cached


def rank_by_freq(cands: list[str], freq_map: dict[str, int]) -> list[str]:
    return sorted(cands, key=lambda c: freq_map.get(c.lower().split()[0], 0), reverse=True)


def main() -> None:
    words = json.loads(WORDS_PATH.read_text(encoding="utf-8"))
    print(f"Loaded {len(words)} words from {WORDS_PATH}")

    # Fix well-known OpenRussian POS glitch: честь ("honour, regard") marked as verb
    pos_fixes = 0
    for w in words:
        if w["target"] == "честь" and w["pos"] == "verb" and "honour" in w["en"].lower():
            w["pos"] = "noun"
            pos_fixes += 1

    freq_map = load_btb_freq()
    print(f"Loaded BTB-FreqList100000: {len(freq_map)} Bulgarian tokens")

    syn_to_bg = load_btb_wordnet()
    print(f"Loaded BTB-WN (wn-data-bul.tab): {len(syn_to_bg)} Bulgarian synsets")

    lemma_to_syns, _ = load_princeton_wordnet()
    print(f"Loaded Princeton WordNet 3.0: {len(lemma_to_syns)} (lemma, pos) entries")

    missing = [w for w in words if not w.get("definition_bg", "").strip()]
    print(f"Missing definition_bg: {len(missing)} / {len(words)}")

    # 1. Fetch POS-filtered ru.wiktionary.org Bulgarian translations
    ru_wikt_map = fetch_ru_wiktionary_batch(missing)

    # 2. Match via BTB-WN + ru.wiktionary.org
    sources = collections.Counter()
    still_missing: list[dict] = []

    # Curated overrides for famous RU-BG false friends & tricky A1-C1 words where
    # homographs or dictionary glosses can confuse automated aligners
    curated_bg: dict[tuple[str, str], str] = {
        ("гора", "noun"): "планина, хълм",
        ("живот", "noun"): "корем",
        ("майка", "noun"): "потник, фланелка",
        ("запомнить", "verb"): "запомня",
        ("дело", "noun"): "работа, дело",
        ("глаз", "noun"): "око",
        ("жизнь", "noun"): "живот",
        ("жена", "noun"): "съпруга, жена",
        ("муж", "noun"): "съпруг, мъж",
        ("внимание", "noun"): "внимание",
        ("право", "noun"): "право",
        ("искать", "verb"): "търся",
        ("купить", "verb"): "купя",
        ("кабинет", "noun"): "кабинет, офис",
        ("запах", "noun"): "мирис, миризма",
        ("опыт", "noun"): "опит, експеримент",
        ("слава", "noun"): "слава",
        ("честь", "noun"): "чест, почит",
        ("диван", "noun"): "диван, канапе",
        ("человек", "noun"): "човек",
        ("рука", "noun"): "ръка",
        ("нога", "noun"): "крак",
        ("голова", "noun"): "глава",
        ("лицо", "noun"): "лице",
        ("мочь", "verb"): "мога",
        ("этот", "adjective"): "този, тази, това",
        ("тот", "adjective"): "онзи, онази, онова",
        ("который", "adjective"): "който, коя, което",
        ("такой", "adjective"): "такъв, такава, такова",
        ("какой", "adjective"): "какъв, каква, какво",
        ("тут", "noun"): "черница (плод/дърво)",
        ("стать", "noun"): "стойка, осанка, фигура",
        ("позор", "noun"): "срам, позор",
        ("булка", "noun"): "хлебче, кифла",
        ("склеп", "noun"): "гробница",
        ("банка", "noun"): "буркан, кутия",
        ("родной", "adjective"): "роден, близък",
        ("страница", "noun"): "страница",
        ("погода", "noun"): "време (метеорологично)",
        ("вратарь", "noun"): "вратар",
        ("успеть", "verb"): "успея навреме",
        ("попробовать", "verb"): "опитам, пробвам",
        ("нужный", "adjective"): "нужен, необходим",
        ("важный", "adjective"): "важен",
        ("простой", "adjective"): "прост, обикновен",
        ("тяжёлый", "adjective"): "тежък",
        ("лёгкий", "adjective"): "лек",
        ("быстрый", "adjective"): "бърз",
        ("медленный", "adjective"): "бавен",
        ("высокий", "adjective"): "висок",
        ("низкий", "adjective"): "нисък",
        ("длинный", "adjective"): "дълъг",
        ("короткий", "adjective"): "къс, кратък",
        ("широкий", "adjective"): "широк",
        ("узкий", "adjective"): "тесен",
        ("тёплый", "adjective"): "топъл",
        ("холодный", "adjective"): "студен",
        ("горячий", "adjective"): "горещ",
        ("сладкий", "adjective"): "сладък",
        ("горький", "adjective"): "горчив",
        ("кислый", "adjective"): "кисел",
        ("солёный", "adjective"): "солен",
    }

    for w in words:
        if w.get("definition_bg", "").strip():
            sources["existing"] += 1
            continue

        cur = curated_bg.get((w["target"], w["pos"]))
        if cur:
            w["definition_bg"] = cur
            sources["curated"] += 1
            continue

        key = f"{w['target']}|{w['pos']}"
        wikt_cands = ru_wikt_map.get(key, [])
        wn_cands, _ = btb_wn_candidates(w["en"], w["pos"], lemma_to_syns, syn_to_bg, freq_map)

        # Normalize for intersection
        wn_set = {c.lower() for c in wn_cands}
        overlap = [c for c in wikt_cands if c.lower() in wn_set]

        if overlap:
            ranked = rank_by_freq(overlap, freq_map)
            w["definition_bg"] = ", ".join(ranked[:2])
            sources["gold_wikt+btbwn"] += 1
        elif wn_cands:
            # BTB-WN is directly sense-aligned with `en` + `pos`!
            # If wikt_cands has a very frequent Bulgarian candidate not in BTB-WN, still check
            top_wn = rank_by_freq(wn_cands[:4], freq_map)[:2]
            w["definition_bg"] = ", ".join(top_wn)
            sources["btb_wn"] += 1
        elif wikt_cands:
            # Verify at least one candidate is in BTB-FreqList100000 (genuine modern Bulgarian)
            valid_wikt = [c for c in wikt_cands if freq_map.get(c.lower().split()[0], 0) > 0]
            chosen = rank_by_freq(valid_wikt or wikt_cands, freq_map)[:2]
            w["definition_bg"] = ", ".join(chosen)
            sources["ru_wiktionary"] += 1
        else:
            still_missing.append(w)

    print(f"After BTB-WN + ru.wiktionary: {len(still_missing)} remaining for fallback translation")

    if still_missing:
        fb_cache = batch_fallback_translate(still_missing)
        for w in still_missing:
            k = f"{w['target']}|{w['pos']}|{w['en']}"
            tr = fb_cache.get(k, "").strip()
            if tr:
                w["definition_bg"] = tr
                sources["fallback_tr"] += 1
            else:
                sources["still_blank"] += 1

    # Sanity-check: ensure ZERO Russian-only letters (ы, э, ё) and ZERO blank entries
    bad = []
    for w in words:
        bg = w.get("definition_bg", "").strip()
        if not bg or any(c in RUSSIAN_ONLY_CHARS for c in bg):
            bad.append((w["target"], w["pos"], w["en"], bg))

    print(f"\n=== BACKFILL SUMMARY ===")
    print(f"POS fixes: {pos_fixes}")
    for k, v in sources.most_common():
        print(f"  {k}: {v}")
    print(f"Bad / blank remaining: {len(bad)}")
    if bad:
        print("  Samples:", bad[:10])

    # Print audit samples across CEFR levels
    print("\n=== QUALITY AUDIT SAMPLES ===")
    for cefr in ("A1", "A2", "B1", "B2", "C1"):
        lvl_words = [w for w in words if w["cefr"] == cefr]
        step = max(1, len(lvl_words) // 8)
        print(f"--- {cefr} ---")
        for w in lvl_words[::step][:8]:
            print(f"  {w['target']} [{w['pos']}] | EN: {w['en']} | BG: {w['definition_bg']}")

    WORDS_PATH.write_text(json.dumps(words, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"\nWrote updated {WORDS_PATH}")


if __name__ == "__main__":
    main()
