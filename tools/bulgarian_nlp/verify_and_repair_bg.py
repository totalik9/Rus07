#!/usr/bin/env python3
"""
verify_and_repair_bg.py — Uses local CLASSLA-Stanza (trained on BulTreeBank) to audit
and auto-repair all 3,000 `definition_bg` entries in Rus07's `words.json`:
  1. Fixes Russian-only letters (ё/ы/э) in Bulgarian definitions (e.g. мой/твой)
  2. Flags verb entries whose Bulgarian gloss was tagged as NOUN/ADJ by CLASSLA (e.g. спать -> сън -> спя)
  3. Normalizes conjugated 3sg/3pl Bulgarian verb glosses back to Bulgarian 1sg citation lemmas via CLASSLA
  4. Cross-checks polysemous BTB-WN glosses against RU->BG translation to eliminate wrong-sense drift
     (e.g. ящик = "box, case" -> кутия, not случай!)
  5. Re-validates all 3,000 entries with CLASSLA and prints final POS agreement stats.
"""
from __future__ import annotations

import collections
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

import classla

sys.stdout.reconfigure(encoding="utf-8")

REPO_ROOT = Path(__file__).resolve().parents[2]
WORDS_PATH = REPO_ROOT / "app" / "src" / "main" / "assets" / "content" / "expansion" / "words.json"
CACHE_DIR = Path(__file__).resolve().parent / ".cache"

RUSSIAN_ONLY_CHARS = set("ыэёЫЭЁ")
CYRILLIC_RE = re.compile(r"[А-Яа-яЪъ]")

EXPECTED_UPOS = {
    "noun": {"NOUN", "PROPN"},
    "verb": {"VERB", "AUX"},
    "adjective": {"ADJ", "DET", "PRON", "NUM"},
    "adverb": {"ADV", "PART", "ADP"},
    "pronoun": {"PRON", "DET"},
    "numeral": {"NUM"},
    "preposition": {"ADP"},
    "conjunction": {"CCONJ", "SCONJ"},
    "particle": {"PART", "INTJ", "ADV"},
}


def translate_gtx(text: str, sl: str, tl: str) -> str:
    url = "https://translate.googleapis.com/translate_a/single?" + urllib.parse.urlencode(
        {"client": "gtx", "sl": sl, "tl": tl, "dt": "t", "q": text}
    )
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=20) as r:
        data = json.loads(r.read().decode("utf-8"))
    return "".join(seg[0] for seg in data[0] if seg and seg[0]).strip()


def batch_translate_ru_to_bg(targets: list[str], cache_file: Path) -> dict[str, str]:
    cached: dict[str, str] = {}
    if cache_file.exists():
        cached = json.loads(cache_file.read_text(encoding="utf-8"))
    need = [t for t in sorted(set(targets)) if t not in cached]
    print(f"RU->BG cross-check cache: {len(cached)} cached, {len(need)} to fetch", flush=True)
    batch_size = 50
    for i in range(0, len(need), batch_size):
        batch = need[i : i + batch_size]
        try:
            lines = translate_gtx("\n".join(batch), "ru", "bg").splitlines()
        except Exception:
            lines = []
        if len(lines) != len(batch):
            lines = []
            for t in batch:
                try:
                    lines.append(translate_gtx(t, "ru", "bg"))
                except Exception:
                    lines.append("")
        for t, tr in zip(batch, lines):
            s = tr.strip().strip(" .,:;!?\"'").lower()
            s = re.sub(r"\s+", " ", s)
            cached[t] = "" if any(c in RUSSIAN_ONLY_CHARS for c in s) else s
        cache_file.write_text(json.dumps(cached, ensure_ascii=False), encoding="utf-8")
        if (i // batch_size) % 10 == 0 or i + batch_size >= len(need):
            print(f"  RU->BG fetched {min(i + batch_size, len(need))}/{len(need)}", flush=True)
        time.sleep(0.12)
    return cached


def analyze_glosses_classla(nlp, glosses: list[str]) -> list[list[tuple[str, str, str, str]]]:
    """Run CLASSLA over a list of short Bulgarian glosses in chunks. Returns [(text, lemma, upos, feats)]."""
    results: list[list[tuple[str, str, str, str]]] = []
    chunk = 250
    for i in range(0, len(glosses), chunk):
        sub = glosses[i : i + chunk]
        # Separate each gloss on its own line with period so sentence splitter keeps 1-to-1 alignment
        # Better: use pretokenized / newline-safe separator token `|||` in a single call?
        # Even safer: pass joined with `\n\n` and split by sentinel word!
        text = "\n\n".join(f"ZZZ{idx}ZZZ {g or 'празно'}" for idx, g in enumerate(sub))
        doc = nlp(text)
        buckets: dict[int, list[tuple[str, str, str, str]]] = {idx: [] for idx in range(len(sub))}
        cur_idx = -1
        for sent in doc.sentences:
            for w in sent.words:
                m = re.fullmatch(r"ZZZ(\d+)ZZZ", w.text)
                if m:
                    cur_idx = int(m.group(1))
                    continue
                if cur_idx in buckets:
                    buckets[cur_idx].append((w.text, w.lemma or w.text.lower(), w.upos or "", w.feats or ""))
        for idx in range(len(sub)):
            results.append(buckets[idx])
    return results


def first_gloss_segment(bg: str) -> str:
    return re.split(r"[,;/]", bg)[0].strip()


def norm_stem(s: str) -> str:
    return re.sub(r"[^а-яъ]", "", s.lower())


def main() -> None:
    words = json.loads(WORDS_PATH.read_text(encoding="utf-8"))
    print(f"Loaded {len(words)} words", flush=True)

    # 1. Fix any Russian-only letters (ё/ы/э) in Bulgarian definitions (e.g. мой/твой)
    fixed_ru_chars = 0
    for w in words:
        bg = w.get("definition_bg", "")
        if any(c in RUSSIAN_ONLY_CHARS for c in bg):
            bg2 = bg.replace("ё", "е").replace("Ё", "Е").replace("ы", "и").replace("э", "е")
            w["definition_bg"] = bg2
            fixed_ru_chars += 1
    print(f"Fixed Russian-only letters in {fixed_ru_chars} entries", flush=True)

    # 2. Fetch RU->BG reference translation for all 3,000 words (cached, ~12s)
    ru_bg_ref = batch_translate_ru_to_bg([w["target"] for w in words], CACHE_DIR / "ru_to_bg_ref_3000.json")

    # 3. Load CLASSLA BulTreeBank pipeline (pos + lemma)
    print("Loading CLASSLA BulTreeBank (tokenize,pos,lemma)...", flush=True)
    nlp = classla.Pipeline("bg", processors="tokenize,pos,lemma", logging_level="ERROR")

    # Analyze all 3,000 primary gloss segments with CLASSLA
    print("Analyzing all 3,000 Bulgarian definitions with CLASSLA...", flush=True)
    gloss_analyses = analyze_glosses_classla(nlp, [w["definition_bg"] for w in words])
    ref_analyses = analyze_glosses_classla(nlp, [ru_bg_ref.get(w["target"], "") for w in words])

    # Identify and repair issues (skip the first 349 hand-curated A1 words except Russian-char fix above)
    repaired_verb_pos = 0
    repaired_verb_lemma = 0
    repaired_polysemy = 0
    repaired_other_pos = 0

    # Keep track of existing curated A1 indices (those with `example` present — all 349 original A1 words)
    curated_targets = {w["target"] for w in words if w.get("example", "").strip()}

    # Extra explicit verb/homograph repairs where even bare RU->BG can pick a noun/3sg
    verb_frame_needed: list[int] = []

    for idx, (w, toks, ref_toks) in enumerate(zip(words, gloss_analyses, ref_analyses)):
        pos = w["pos"]
        bg = w["definition_bg"].strip()
        ref = ru_bg_ref.get(w["target"], "").strip()
        uposes = {t[2] for t in toks if t[2] != "PUNCT"}
        ref_uposes = {t[2] for t in ref_toks if t[2] != "PUNCT"}

        if w["target"] in curated_targets:
            continue
        # Don't override our explicit homograph fixes (тут=mulberry, стать=figure)
        if (w["target"], pos) in {("тут", "noun"), ("стать", "noun")}:
            continue

        # Repair A: Verb gloss tagged as NOUN/ADJ (no VERB/AUX) — e.g. спать -> сън, заказать -> поръчка
        if pos == "verb" and not (uposes & {"VERB", "AUX"}):
            if ref and (ref_uposes & {"VERB", "AUX"}):
                # Prefer CLASSLA 1sg lemma of the RU->BG verb
                v_lemmas = [t[1] for t in ref_toks if t[2] in {"VERB", "AUX"}]
                has_se = any(t[0].lower() in {"се", "си"} for t in ref_toks)
                if v_lemmas:
                    fixed = f"{v_lemmas[0]} се" if has_se and not v_lemmas[0].endswith(" се") else v_lemmas[0]
                    w["definition_bg"] = fixed
                    repaired_verb_pos += 1
                    continue
            verb_frame_needed.append(idx)
            continue

        # Repair B: Verb gloss is a verb, but conjugated in 3pl/3sg/past instead of 1sg citation lemma
        # (e.g. "оказват се" -> "оказвам се")
        if pos == "verb" and (uposes & {"VERB"}):
            segs = [s.strip() for s in re.split(r"[,;]", bg) if s.strip()]
            first_verb = next((t for t in toks if t[2] == "VERB"), None)
            if first_verb and ("Person=3" in first_verb[3] or "Number=Plur" in first_verb[3]):
                # Check if lemma differs from surface form (e.g. оказват -> оказвам)
                surf, lem = first_verb[0].lower(), first_verb[1].lower()
                if lem and lem != surf and not any(c in RUSSIAN_ONLY_CHARS for c in lem):
                    new_seg = re.sub(rf"\b{re.escape(surf)}\b", lem, segs[0].lower(), count=1)
                    segs[0] = new_seg
                    w["definition_bg"] = ", ".join(dict.fromkeys(segs[:2]))
                    repaired_verb_lemma += 1

        # Repair C: Noun/Adj/Adv gloss POS mismatch where RU->BG matches the expected POS cleanly
        expected = EXPECTED_UPOS.get(pos)
        if expected and not (uposes & expected) and ref and (ref_uposes & expected):
            w["definition_bg"] = ref
            repaired_other_pos += 1
            continue

        # Repair D: Polysemy drift check (e.g., ящик = "box, case" -> "случай, кутия" instead of "кутия")
        # If `definition_bg` has 2+ comma-separated terms and `ref` matches one of them or shares a lemma
        # with one of them, put the matching term FIRST!
        if ref and "," in w["definition_bg"]:
            segs = [s.strip() for s in w["definition_bg"].split(",") if s.strip()]
            ref_lemmas = {t[1].lower() for t in ref_toks if t[2] not in {"PUNCT", "ADP"}}
            # If the second segment matches RU->BG and the first does NOT, swap so the exact RU sense leads!
            s0_norm = norm_stem(segs[0])
            s1_norm = norm_stem(segs[1]) if len(segs) > 1 else ""
            ref_norm = norm_stem(ref)
            if s1_norm and (s1_norm == ref_norm or segs[1].lower() in ref_lemmas) and s0_norm != ref_norm and segs[0].lower() not in ref_lemmas:
                w["definition_bg"] = segs[1]
                repaired_polysemy += 1
                continue

        # Repair E: If a noun/adj/adv got a completely unrelated polysemous BTB-WN gloss
        # (neither token lemma nor stem overlaps with RU->BG, AND RU->BG has the right POS and isn't identical to RU word when RU word isn't BG),
        # check if ref is a clean Bulgarian equivalent and put `ref` first (keeping up to 2 terms if short).
        if pos in {"noun", "adjective", "adverb"} and ref and (ref_uposes & EXPECTED_UPOS[pos]):
            bg_lemmas = {t[1].lower() for t in toks if t[2] not in {"PUNCT", "ADP"}}
            ref_lemmas = {t[1].lower() for t in ref_toks if t[2] not in {"PUNCT", "ADP"}}
            if bg_lemmas and ref_lemmas and not (bg_lemmas & ref_lemmas):
                # Check stem similarity — if completely disjoint, likely wrong English WordNet sense!
                # Keep `ref` as primary if `ref` is clean Cyrillic (1-2 words)
                if len(ref.split()) <= 2 and CYRILLIC_RE.search(ref):
                    # Avoid clobbering true false friends where bare RU->BG might echo the false friend!
                    if norm_stem(ref) != norm_stem(w["target"]) or pos != "noun":
                        # Check if ref is already valid Bulgarian (verified by CLASSLA!)
                        w["definition_bg"] = ref
                        repaired_polysemy += 1

    # Batch-fix remaining verbs whose bare RU->BG also returned a noun (use Russian verb frame "я хочу <verb>")
    if verb_frame_needed:
        print(f"Repairing {len(verb_frame_needed)} stubborn verb glosses via verb-frame translation...", flush=True)
        frames = [f"я хочу {words[i]['target']}" for i in verb_frame_needed]
        frame_tr: list[str] = []
        for start in range(0, len(frames), 40):
            sub = frames[start : start + 40]
            try:
                out = translate_gtx("\n".join(sub), "ru", "bg").splitlines()
            except Exception:
                out = []
            if len(out) != len(sub):
                out = []
                for s in sub:
                    try:
                        out.append(translate_gtx(s, "ru", "bg"))
                    except Exception:
                        out.append("")
            frame_tr.extend(out)
            time.sleep(0.12)

        frame_analyses = analyze_glosses_classla(nlp, frame_tr)
        for idx, tr_text, ftoks in zip(verb_frame_needed, frame_tr, frame_analyses):
            # In "искам да <verb> [се]", extract the verb AFTER "да"
            seen_da = False
            chosen_v = ""
            has_se = False
            for t in ftoks:
                if t[0].lower() == "да":
                    seen_da = True
                    continue
                if seen_da:
                    if t[2] == "VERB" and not chosen_v:
                        chosen_v = t[1].lower()
                    elif t[0].lower() in {"се", "си"}:
                        has_se = True
            if chosen_v and not any(c in RUSSIAN_ONLY_CHARS for c in chosen_v):
                words[idx]["definition_bg"] = f"{chosen_v} се" if has_se else chosen_v
                repaired_verb_pos += 1

    # Final CLASSLA verification pass across all 3,000 entries
    print("Running final CLASSLA POS verification pass across all 3,000 entries...", flush=True)
    final_analyses = analyze_glosses_classla(nlp, [w["definition_bg"] for w in words])
    pos_match = 0
    pos_checked = 0
    blanks = 0
    for w, toks in zip(words, final_analyses):
        if not w["definition_bg"].strip():
            blanks += 1
        exp = EXPECTED_UPOS.get(w["pos"])
        if exp:
            pos_checked += 1
            uposes = {t[2] for t in toks if t[2] != "PUNCT"}
            if uposes & exp:
                pos_match += 1

    print(f"\n=== CLASSLA VERIFICATION & REPAIR SUMMARY ===", flush=True)
    print(f"  Verb POS repairs (noun->verb): {repaired_verb_pos}", flush=True)
    print(f"  Verb citation lemma repairs:   {repaired_verb_lemma}", flush=True)
    print(f"  Other POS repairs:             {repaired_other_pos}", flush=True)
    print(f"  Polysemy sense repairs:        {repaired_polysemy}", flush=True)
    print(f"  Blank entries remaining:       {blanks}", flush=True)
    print(f"  Final CLASSLA POS agreement:   {pos_match}/{pos_checked} ({pos_match * 100.0 / pos_checked:.1f}%)", flush=True)

    # Spot-check the exact problematic words we saw earlier!
    spot = {"спать", "заказать", "ящик", "оказываться", "мой", "твой", "гора", "живот", "майка", "стол", "стул", "неделя", "направо", "друг", "искать", "врач", "честь", "погода"}
    print("\n=== SPOT CHECK ===", flush=True)
    for w in words:
        if w["target"] in spot:
            print(f"  {w['cefr']} | {w['target']} [{w['pos']}] | EN: {w['en']} | BG: {w['definition_bg']}", flush=True)

    WORDS_PATH.write_text(json.dumps(words, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"\nSaved verified {WORDS_PATH}", flush=True)


if __name__ == "__main__":
    main()
