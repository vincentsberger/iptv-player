#!/usr/bin/env python3
"""Release-Notizen aus CHANGELOG.md – Prüfung und GitHub-Release-Text (siehe .github/workflows/release.yml).

  release-notes.py check  <version> [--changelog CHANGELOG.md] [--plan android=…,desktop=…,ios=…,ios_pending=…]
      Fehlt der Eintrag „## <version>“, endet das Skript mit Fehler. Mit --plan (Tag-Lauf): Fehler, wenn ein Gerät nicht neu
      gebaut wird, aber Änderungen im Eintrag stehen – die Notizen versprächen sonst etwas, das nicht ausgeliefert wird.
  release-notes.py render <version> --built built.txt --kept kept.txt --ios ios.md --assets assets/ [--changelog …]
      Release-Text auf stdout: Kurzfassung, je Gerät Neu/Verbessert/Behoben, Bekannte Probleme, Danke, Link aufs README,
      Prüfsummen. Gleiche Überschriften wie CHANGELOG.md – die Apps lesen den Text mit demselben Parser (Changelog.kt).

Der Parser spiegelt shared/…/Changelog.kt: Abschnitte am Überschriftentext erkannt, die Ebene zählt nicht.
Lokal testen: python3 -m unittest tools/release/test_release_notes.py
"""
import argparse
import hashlib
import os
import re
import sys

DEVICES = [("tv", "Fire TV / Android TV"), ("pc", "PC (Windows/Linux)"), ("iphone", "iPhone")]
KINDS = ["Neu", "Verbessert", "Behoben"]
README_URL = "https://github.com/vincentsberger/iptv-player#installation"
VERSION_HEADING = re.compile(r"^(\d+\.\d+\.\d+)(?:\s*[–—-]\s*(\S+))?\s*$")
HEADING = re.compile(r"^#{1,6}\s+(.*)$")
BULLET = re.compile(r"^[-*]\s+(.*)$")
TOP_LEVEL = {"Änderungen", "Unveröffentlicht"}
# Bezeichnungen aus built.txt/kept.txt („Unveränderte Dateien übernehmen“ im Workflow) → Gerät
LABELS = {"TV-App": "tv", "Linux": "pc", "Windows": "pc", "Windows (portabel)": "pc", "iPhone": "iphone"}


def parse(markdown, problems=None):
    """{version: {"summary": str, "tv": {"Neu": [...]}, …, "known": [...], "thanks": [...]}} – Punkte mit Markdown.

    Was der Parser still verwerfen würde (Tippfehler in Überschriften, Punkte ohne Abschnitt, nicht eingerückte
    Fortsetzungszeilen), landet in [problems] – `check` macht daraus Fehler, damit keine Notiz unbemerkt verloren geht.
    """
    entries, cur, device, kind, in_summary, last, version = {}, None, None, None, True, None, None
    note = (lambda msg: problems.append(f"{version}: {msg}")) if problems is not None else (lambda msg: None)
    for raw in markdown.splitlines():
        line = raw.rstrip()
        trimmed = line.strip()
        if not trimmed:
            last = None
            continue
        if trimmed == "---":
            device, kind, last = None, None, None
            continue
        h = HEADING.match(trimmed)
        if h:
            text, last = h.group(1).strip(), None
            v = VERSION_HEADING.match(text)
            if v:
                cur = {"summary": [], "known": [], "thanks": [], **{d: {} for d, _ in DEVICES}}
                version = v.group(1)
                entries[version] = cur
                device, kind, in_summary = None, None, True
            elif text[:1].isdigit():
                # Verunglückter Versionskopf: beendet den Eintrag, sonst landeten seine Punkte in der Version darüber.
                note(f"Überschrift „{text}“ ist kein Versionskopf – Form „## X.Y.Z – JJJJ-MM-TT“.")
                cur = None
            elif cur is None or text in TOP_LEVEL:
                cur = None
            else:
                in_summary = False
                dev = next((d for d, title in DEVICES if title == text), None)
                if dev:
                    device, kind = dev, None
                elif text in KINDS:
                    kind = text
                elif text == "Bekannte Probleme":
                    device, kind = None, "known"
                elif text == "Danke":
                    device, kind = None, "thanks"
                else:
                    note(f"Unbekannte Überschrift „{text}“ – Abschnitt wird nicht angezeigt.")
                    device, kind = None, None
            continue
        if cur is None:
            continue
        b = BULLET.match(trimmed)
        if b and line == trimmed:
            in_summary = False
            last = None
            if kind in KINDS and device:
                last = cur[device].setdefault(kind, [])
            elif kind in ("known", "thanks") and device is None:
                last = cur[kind]
            if last is not None:
                last.append(b.group(1))
            else:
                note(f"Punkt „{b.group(1)}“ steht in keinem Abschnitt (Gerät → Neu/Verbessert/Behoben) – wird nicht angezeigt.")
        elif line != trimmed and last:
            last[-1] += " " + trimmed
        elif in_summary:
            cur["summary"].append(trimmed)
        else:
            note(f"Text „{trimmed}“ gehört zu keinem Punkt – Fortsetzungszeilen einrücken.")
    for e in entries.values():
        e["summary"] = " ".join(e["summary"])
    return entries


def has_changes(entry, device):
    return any(entry[device].get(k) for k in KINDS)


def check(changelog, version, plan=None):
    """Liste der Fehler (leer = in Ordnung)."""
    problems = []
    entry = parse(changelog, problems).get(version)
    if entry is None:
        return [f"CHANGELOG.md hat keinen Eintrag „## {version}“ – vor dem Release ergänzen (tools/release/draft-changelog.sh)."]
    problems = [f"CHANGELOG.md {p}" for p in problems]
    if not plan:
        return problems
    flags = dict(p.split("=", 1) for p in plan.replace(" ", ",").split(",") if "=" in p)
    built = {"tv": flags.get("android") == "true", "pc": flags.get("desktop") == "true",
             "iphone": flags.get("ios") == "true" or flags.get("ios_pending") == "true"}
    return problems + [f"{title}: Änderungen in CHANGELOG.md {version}, aber nicht neu gebaut – Eintrag oder Bauplan prüfen."
                       for d, title in DEVICES if not built[d] and has_changes(entry, d)]


def sha256_bytes(data):
    return hashlib.sha256(data).hexdigest()


def asset_line(line):
    """„Linux (vistoplayer_2.6.3-1_amd64.deb)“ → („Linux“, „2.6.3“); „Windows (portabel)“ ohne Datei → (…, None)."""
    line = line.strip()
    m = re.match(r"^(.*) \(([^()]*\d+\.\d+\.\d+[^()]*)\)$", line)
    if not m:
        return line, None
    return m.group(1), re.search(r"\d+\.\d+\.\d+", m.group(2)).group(0)


def classify(version, built, kept):
    """(neu gebaute Geräte, Gerät → alte Version). Entscheidend ist die Version im Dateinamen: Im zweiten Lauf (nur iOS)
    kommen auch im Tag-Lauf übernommene alte Dateien aus dem Release dieses Tags und stehen deshalb in built.txt."""
    new, old = set(), {}
    for line in [*built, *kept]:
        label, v = asset_line(line)
        if label not in LABELS:
            continue
        if v is None or v == version:
            new.add(LABELS[label])
        else:
            old.setdefault(LABELS[label], v)
    return new - set(old), old


def render(changelog, version, built, kept, ios, assets_dir):
    entry = parse(changelog)[version]
    built_devices, old = classify(version, built, kept)
    ios_line = re.sub(r"^\*\*iPhone:\*\*\s*", "", ios.strip())
    ios_line = ios_line[:1].upper() + ios_line[1:]
    out = [entry["summary"], ""] if entry["summary"] else []
    for d, title in DEVICES:
        out += [f"### {title}", ""]
        if has_changes(entry, d):
            for k in KINDS:
                if entry[d].get(k):
                    out += [f"#### {k}", *(f"- {p}" for p in entry[d][k]), ""]
            if d == "iphone" and ios_line:
                out += [ios_line, ""]
        elif d == "iphone" and ios_line:
            out += [ios_line, ""]
        elif d in built_devices:
            out += ["Wartung und kleinere Verbesserungen.", ""]
        elif d in old:
            out += [f"Keine Änderungen – es bleibt bei Version {old[d]}.", ""]
        else:
            out += ["Keine Änderungen.", ""]
    for key, title in (("known", "Bekannte Probleme"), ("thanks", "Danke")):
        if entry[key]:
            out += [f"### {title}", "", *(f"- {p}" for p in entry[key]), ""]
    out += ["---", "", f"Installation und Systemvoraussetzungen: [README]({README_URL})", ""]
    files = sorted(f for f in os.listdir(assets_dir) if os.path.isfile(os.path.join(assets_dir, f))) if assets_dir else []
    if files:
        out += ["<details><summary>Prüfsummen (SHA-256)</summary>", "", "| Datei | SHA-256 |", "|---|---|"]
        for f in files:
            with open(os.path.join(assets_dir, f), "rb") as fh:
                out.append(f"| `{f}` | `{sha256_bytes(fh.read())}` |")
        out += ["", "</details>", ""]
    return "\n".join(out)


def _lines(path):
    if not path or not os.path.exists(path):
        return []
    with open(path, encoding="utf-8") as f:
        return [line for line in f.read().splitlines() if line.strip()]


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("command", choices=["check", "render"])
    ap.add_argument("version")
    ap.add_argument("--changelog", default="CHANGELOG.md")
    ap.add_argument("--plan")
    ap.add_argument("--built")
    ap.add_argument("--kept")
    ap.add_argument("--ios")
    ap.add_argument("--assets")
    a = ap.parse_args(argv)
    with open(a.changelog, encoding="utf-8") as f:
        changelog = f.read()
    if a.command == "check":
        errors = check(changelog, a.version, a.plan)
        for e in errors:
            print(f"::error::{e}")
        if not errors:
            print(f"CHANGELOG.md: Eintrag {a.version} vorhanden.")
        return 1 if errors else 0
    errors = check(changelog, a.version)
    if errors:
        print(f"::error::{errors[0]}")
        return 1
    ios = "\n".join(_lines(a.ios))
    sys.stdout.write(render(changelog, a.version, _lines(a.built), _lines(a.kept), ios, a.assets))
    return 0


if __name__ == "__main__":
    sys.exit(main())
