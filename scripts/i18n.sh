#!/usr/bin/env bash
# Lists missing and empty keys per language compared to EN (the source). Empty values fall back to EN.
#   scripts/i18n.sh            -> report for all languages
#   scripts/i18n.sh new de     -> creates Strings/de.json with all keys empty ("")
#   scripts/i18n.sh fill nl    -> adds only the missing keys, empty, to nl
set -euo pipefail
cd "$(dirname "$0")/.."
python3 -I - "${1:-report}" "${2:-}" <<'PY'
import json, sys, pathlib
cmd, lang = sys.argv[1], sys.argv[2]
d = pathlib.Path("Strings"); src = json.loads((d / "en.json").read_text())
def save(p, m): p.write_text(json.dumps(dict(sorted(m.items())), ensure_ascii=False, indent=2) + "\n")
if cmd == "new":
    p = d / f"{lang}.json"
    if not lang or p.exists(): sys.exit(f"{p} exists or no language given")
    save(p, {k: "" for k in src}); print(f"Created {p} ({len(src)} empty keys)")
elif cmd == "fill":
    p = d / f"{lang}.json"; m = json.loads(p.read_text())
    m.update({k: "" for k in src if k not in m}); save(p, m); print(f"Missing keys added empty to {p}")
elif cmd == "report":
    status = 0
    for p in sorted(d.glob("*.json")):
        if p.stem == "en": continue
        m = json.loads(p.read_text())
        missing = [k for k in src if k not in m]; blank = [k for k in src if m.get(k) == ""]; extra = [k for k in m if k not in src]
        if not (missing or blank or extra): print(f"[{p.stem}] complete"); continue
        status = 1
        for label, ks in (("missing", missing), ("empty (falls back to EN)", blank), ("not in EN", extra)):
            if ks: print(f"[{p.stem}] {label}:"); [print(f"  - {k}") for k in ks]
    sys.exit(status)
else:
    sys.exit("Usage: scripts/i18n.sh [report|new <lang>|fill <lang>]")
PY
