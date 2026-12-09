#!/usr/bin/env python3
"""
scrape_wiktionary_ru.py — scrape Russian grammar entries from ru.wiktionary.org.

Input:  /tmp/rus07_lemmas.txt — one Russian word per line (157 tokens from the
        Rus07 lesson pack, extracted via `tools/extract_lemmas.py`).
Output: app/src/main/assets/content/expansion/grammar.json — a flat list of
        GrammarEntry records:
            {"lemma": "привет", "ipa": "prʲɪˈvʲet",
             "pos": "noun", "gender": "m", "syllables": "при-ве́т",
             "definition": "обращённое к кому-либо выражение дружелюбия…",
             "source": "https://ru.wiktionary.org/wiki/привет"}
        Plus a per-lemma raw HTML cache in tools/scrape/.cache/ for resume.

Strategy:
    * Single thread, 1 request/second (Wiktionary ToS).
    * Exponential backoff on HTTP 429 or 5xx.
    * Conservative User-Agent with contact info.
    * Per-lemma JSON cache so a re-run doesn't re-fetch what we already have.
    * Skip lemmas that don't resolve (HTTP != 200, or empty wikitext).
    * Skip lemmas whose page has no Russian-language section (Wiktionary is
      multilingual; we want the {{-ru-}} section).

Run:
    python3 tools/scrape/scrape_wiktionary_ru.py [--limit 20] [--dry-run]
"""
from __future__ import annotations

import argparse
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

# ---------- config ----------
PROJECT_ROOT = Path("/home/iliyapetkanov/Documents/Projects/Language learning/Rus07")
LEMMA_FILE = Path("/tmp/rus07_lemmas.txt")
CACHE_DIR = PROJECT_ROOT / "tools" / "scrape" / ".cache"
OUTPUT_JSON = PROJECT_ROOT / "app" / "src" / "main" / "assets" / "content" / "expansion" / "grammar.json"
USER_AGENT = "Rus07-personal-scrape/1.0 (contact: iliyapetkanov@local; one-off <200 req, 1 req/s)"
BASE_URL = "https://ru.wiktionary.org/w/api.php"
MIN_INTERVAL_S = 1.05      # a hair over 1.0 to stay under Wiktionary's limit
MAX_RETRIES = 4
TIMEOUT_S = 30

# ---------- wikitext extraction patterns ----------
# Russian section marker — we want the {{-ru-}} block.
RU_SECTION_RE = re.compile(r"=\s*\{\{-ru-\}\}\s*=\n(.*?)(?=\n=\s*\{[^{}]+\}\s*=\n|\Z)", re.S)

# {{сущ ru m ina 1a|...}} — noun, masculine, inanimate, 1st declension (a-stem).
# {{гл ru 1a|...}} — verb, 1st conjugation (a-stem).
# {{прил ru 1a|...}} — adjective, 1st declension.
# {{нар ru}} — adverb.
# {{мест ru}} — pronoun.
# {{числ ru}} — numeral.
# {{предл ru}} — preposition.
# {{союз ru}} — conjunction.
# {{межд ru}} — interjection.
# {{част ru}} — particle.
POS_HEAD_RE = re.compile(r"\{\{(сущ|гл|прил|нар|мест|числ|предл|союз|межд|част)\s+ru\b([^}]*)\}\}", re.S)
GENDER_RE = re.compile(r"\b([mfns])\b")  # crude, but Russian gender chars are m/f/n in the wiki convention

# {{по-слогам|при|ве́т}} — syllable split.
SYLL_RE = re.compile(r"\{\{по-слогам\|([^}]+)\}\}")

# IPA in rendered HTML: Wiktionary wraps the IPA in
#   <span class="IPA" style="white-space: nowrap;">prʲɪˈvʲet</span>
# We strip HTML tags then look for the IPA span by its class attribute, OR
# fall back to `[ IPA ]` brackets (older rendering style).
IPA_SPAN_RE = re.compile(r'<span[^>]*class="IPA"[^>]*>([^<]+)</span>')
IPA_BRACKET_RE = re.compile(r"&#91;\s*([^&#]+?)\s*&#93;")

# {{transcriptions-ru|STRESS|FORMS|AUDIO}} — older style in wikitext; first arg is
# the orthographically stressed word (NOT IPA). Useful as fallback.
TRANSCRIPTIONS_RU_RE = re.compile(r"\{\{transcriptions-ru\|([^|}]+)(?:\|[^}]*)?\}\}")

# === Произношение === block.
PRON_BLOCK_RE = re.compile(r"===\s*Произношение\s*===\s*\n(.*?)(?=\n===|\Z)", re.S)

# === Семантические свойства === / === Значение === block.
MEANING_BLOCK_RE = re.compile(r"====\s*Значение\s*====\s*\n(.*?)(?=\n====|\Z)", re.S)

# Inside a meaning block: "# definition text..." — first "#" line is the lemma's
# first meaning.
DEF_RE = re.compile(r"^#\s*([^\n]+)", re.M)

# === Пример === (single example) inside a meaning.
EXAMPLE_RE = re.compile(r"\{\{пример\|([^}]+)\}\}")


# ---------- HTTP ----------
def fetch_with_backoff(url: str, params: dict[str, str]) -> dict | None:
    """GET url?params... with 1 req/s + exponential backoff on 429/5xx."""
    full = f"{url}?{urllib.parse.urlencode(params)}"
    delay = MIN_INTERVAL_S
    for attempt in range(MAX_RETRIES):
        try:
            req = urllib.request.Request(full, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=TIMEOUT_S) as resp:
                if resp.status == 200:
                    raw = resp.read()
                    return json.loads(raw)
                if resp.status == 429 or resp.status >= 500:
                    print(f"  retry {attempt+1}: HTTP {resp.status}, sleeping {delay:.1f}s")
                    time.sleep(delay)
                    delay *= 2
                    continue
                # other 4xx — caller treats as "no data"
                return None
        except urllib.error.HTTPError as e:
            if e.code == 429 or e.code >= 500:
                print(f"  retry {attempt+1}: HTTPError {e.code}, sleeping {delay:.1f}s")
                time.sleep(delay)
                delay *= 2
                continue
            return None
        except (urllib.error.URLError, TimeoutError) as e:
            print(f"  retry {attempt+1}: {type(e).__name__}, sleeping {delay:.1f}s")
            time.sleep(delay)
            delay *= 2
    return None


# ---------- parsing ----------
def extract_ru_section(wikitext: str) -> str | None:
    m = RU_SECTION_RE.search(wikitext)
    return m.group(1) if m else None


def parse_pos(ru_text: str) -> tuple[str | None, str | None]:
    """Return (pos, gender) from the first {{сущ ru|...}} / {{гл ru|...}} template."""
    m = POS_HEAD_RE.search(ru_text)
    if not m:
        return (None, None)
    head = m.group(1)
    rest = m.group(2)
    pos_map = {
        "сущ": "noun", "гл": "verb", "прил": "adjective",
        "нар": "adverb", "мест": "pronoun", "числ": "numeral",
        "предл": "preposition", "союз": "conjunction",
        "межд": "interjection", "част": "particle",
    }
    pos = pos_map.get(head)
    gender = None
    if head in ("сущ", "прил"):
        gm = GENDER_RE.search(rest)
        if gm:
            gender = {"m": "m", "f": "f", "n": "n"}.get(gm.group(1))
    return (pos, gender)


def parse_ipa(ru_text: str, rendered_text: str | None = None) -> str | None:
    """Return the first true IPA transcription of the lemma, if any.

    ru.wiktionary.org puts the IPA inside the rendered HTML in the form
    `[ IPA ]` (with HTML-encoded brackets). It is NOT in the wikitext as
    `{{IPA-ru|...}}` on most pages — that template was retired. So we look
    in the rendered text first; if absent, fall back to the orthographic
    stressed form from `{{transcriptions-ru|...}}` in the wikitext.
    """
    if rendered_text:
        # Pull the first IPA span. Wiktionary wraps it in `&#91; IPA &#93;`.
        m = IPA_BRACKET_RE.search(rendered_text)
        if m:
            return m.group(1).strip()
    # Fallback: orthographic stressed form (not real IPA but still useful).
    tr = TRANSCRIPTIONS_RU_RE.search(ru_text)
    if tr:
        return tr.group(1).strip()
    return None


def parse_syllables(ru_text: str) -> str | None:
    m = SYLL_RE.search(ru_text)
    if not m:
        return None
    return m.group(1).replace("|", "-").strip()


def parse_definition(ru_text: str) -> str | None:
    m = MEANING_BLOCK_RE.search(ru_text)
    if not m:
        return None
    block = m.group(1)
    # The first "#" line is the primary definition. We strip wikitext:
    #   - {{template|arg}}        — single level, no nesting
    #   - {{пример|text}}         — example markers, drop entirely
    #   - [[wikilink|display]]    — wiki links; keep display, drop target
    #   - [[wikilink]]            — plain links, drop brackets
    #   - '''bold''' / ''italic'' — markdown-style emphasis markers
    #   - <ref>...</ref>          — references, drop entirely
    text = block
    # Drop examples (they have nested templates like {{пример|X}}).
    # A loose nested strip: repeatedly remove {{...}} with a depth counter.
    out = []
    depth = 0
    i = 0
    while i < len(text):
        if text[i:i+2] == "{{":
            depth += 1
            i += 2
            continue
        if text[i:i+2] == "}}" and depth > 0:
            depth -= 1
            i += 2
            continue
        if depth == 0:
            out.append(text[i])
        i += 1
    text = "".join(out)
    # Drop wiki link syntax. Patterns: [[A|B]] → B ; [[A]] → A ; [[A|B#section]] → B
    text = re.sub(r"\[\[[^\]|]*\|([^\]]+)\]\]", r"\1", text)
    text = re.sub(r"\[\[([^\]]+)\]\]", r"\1", text)
    # Drop <ref>...</ref> and self-closing <ref/>.
    text = re.sub(r"<ref[^>]*/>", "", text)
    text = re.sub(r"<ref[^>]*>.*?</ref>", "", text, flags=re.S)
    # Strip emphasis markers.
    text = text.replace("'''", "").replace("''", "")
    # Drop stray pipes from leftover template syntax (rare but defensive).
    text = re.sub(r"\{\|[^{}]*\|\}", "", text)
    text = re.sub(r"\s+", " ", text).strip()
    # Cut at the first period+space to keep just the first sentence.
    sentence_end = text.find(". ")
    if sentence_end != -1 and sentence_end < 200:
        text = text[:sentence_end + 1]
    return text or None


def parse_one(lemma: str, cache_path: Path) -> dict | None:
    """Fetch + parse one lemma. Returns dict or None on skip."""
    if cache_path.exists():
        try:
            return json.loads(cache_path.read_text())
        except json.JSONDecodeError:
            pass  # corrupt cache, re-fetch

    data = fetch_with_backoff(BASE_URL, {
        "action": "parse",
        "page": lemma,
        "format": "json",
        # Request both: wikitext for templates (POS, definition, syllables),
        # rendered text for IPA (rendered as `[ IPA ]`).
        "prop": "text|wikitext",
        "redirects": "1",
    })
    if not data or "parse" not in data or "error" in data:
        # Cache a sentinel so we don't keep trying on re-runs.
        cache_path.write_text(json.dumps({"lemma": lemma, "skipped": True}, ensure_ascii=False))
        time.sleep(MIN_INTERVAL_S)
        return None

    wikitext = data["parse"].get("wikitext", {}).get("*", "")
    rendered_text = data["parse"].get("text", {}).get("*", "")
    ru_text = extract_ru_section(wikitext)
    if not ru_text:
        # Multilingual Wiktionary entries without a Russian section — skip.
        cache_path.write_text(json.dumps({"lemma": lemma, "skipped": "no_ru_section"}, ensure_ascii=False))
        time.sleep(MIN_INTERVAL_S)
        return None

    pos, gender = parse_pos(ru_text)
    entry = {
        "lemma": lemma,
        "ipa": parse_ipa(ru_text, rendered_text),
        "pos": pos,
        "gender": gender,
        "syllables": parse_syllables(ru_text),
        "definition": parse_definition(ru_text),
        "source": f"https://ru.wiktionary.org/wiki/{urllib.parse.quote(lemma)}",
    }
    cache_path.write_text(json.dumps(entry, ensure_ascii=False, indent=2))
    time.sleep(MIN_INTERVAL_S)
    return entry


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--limit", type=int, default=0,
                        help="stop after N lemmas (0 = no limit)")
    parser.add_argument("--dry-run", action="store_true",
                        help="process the cache only, no network calls")
    args = parser.parse_args()

    if not LEMMA_FILE.exists():
        print(f"FATAL: lemma file not found: {LEMMA_FILE}", file=sys.stderr)
        return 2

    lemmas = [ln.strip() for ln in LEMMA_FILE.read_text().splitlines() if ln.strip()]
    if args.limit:
        lemmas = lemmas[:args.limit]
    print(f"Processing {len(lemmas)} lemmas (limit={args.limit or 'none'}, dry-run={args.dry_run})")

    CACHE_DIR.mkdir(parents=True, exist_ok=True)

    entries: list[dict] = []
    skipped = 0
    for i, lemma in enumerate(lemmas, 1):
        cache_path = CACHE_DIR / f"{urllib.parse.quote(lemma, safe='')}.json"
        if args.dry_run:
            entry = None
            if cache_path.exists():
                try:
                    cached = json.loads(cache_path.read_text())
                    entry = cached if not cached.get("skipped") else None
                except json.JSONDecodeError:
                    entry = None
            if entry:
                entries.append(entry)
                print(f"[{i}/{len(lemmas)}] {lemma}: cached entry")
            else:
                skipped += 1
                print(f"[{i}/{len(lemmas)}] {lemma}: no cache yet")
            continue

        entry = parse_one(lemma, cache_path)
        if entry:
            entries.append(entry)
            print(f"[{i}/{len(lemmas)}] {lemma}: pos={entry['pos']} ipa={entry['ipa']!r}")
        else:
            skipped += 1
            print(f"[{i}/{len(lemmas)}] {lemma}: skipped")

    # Write final JSON
    OUTPUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_JSON.write_text(json.dumps(entries, ensure_ascii=False, indent=2))
    print(f"\nWrote {len(entries)} entries to {OUTPUT_JSON}")
    print(f"Skipped: {skipped}")
    return 0


if __name__ == "__main__":
    sys.exit(main())