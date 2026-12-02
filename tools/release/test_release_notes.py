"""Tests für release-notes.py – lokal: python3 -m unittest tools/release/test_release_notes.py"""
import importlib.util
import os
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = os.path.join(HERE, "release-notes.py")
_spec = importlib.util.spec_from_file_location("release_notes", SCRIPT)
rn = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rn)

CHANGELOG = """# Änderungen

## Unveröffentlicht

- noch offen

## 2.7.0 – 2026-12-10

Nach dem Update zeigt die App, was neu ist.

### Fire TV / Android TV
#### Neu
- Was ist neu nach dem Update
- Langer Punkt, der
  weitergeht
#### Behoben
- Absturz beim **Zappen** (#12)

### iPhone
#### Neu
- Versionsverlauf

### Bekannte Probleme
- Untertitel fehlen manchmal

### Danke
- Anna für #12

## 2.6.4 – 2026-12-01

Kurz.

### PC (Windows/Linux)
#### Behoben
- Etwas am PC
"""


def render(built=(), kept=(), ios="", assets=None, version="2.7.0"):
    return rn.render(CHANGELOG, version, list(built), list(kept), ios, assets)


class CheckTest(unittest.TestCase):
    def test_check_missing_version_fails(self):
        self.assertTrue(rn.check(CHANGELOG, "2.8.0"))

    def test_check_present_passes(self):
        self.assertEqual([], rn.check(CHANGELOG, "2.7.0"))

    def test_check_kept_with_section_fails(self):
        errors = rn.check(CHANGELOG, "2.7.0", "android=false,desktop=true,ios=true,ios_pending=false")
        self.assertEqual(1, len(errors))
        self.assertIn("Fire TV / Android TV", errors[0])

    def test_check_pending_ios_ok(self):
        self.assertEqual([], rn.check(CHANGELOG, "2.7.0", "android=true,desktop=false,ios=false,ios_pending=true"))

    def test_check_cli_exit_code(self):
        with tempfile.NamedTemporaryFile("w", suffix=".md", delete=False, encoding="utf-8") as f:
            f.write(CHANGELOG)
        try:
            ok = subprocess.run([sys.executable, "-I", SCRIPT, "check", "2.7.0", "--changelog", f.name], capture_output=True, text=True)
            bad = subprocess.run([sys.executable, "-I", SCRIPT, "check", "9.9.9", "--changelog", f.name], capture_output=True, text=True)
        finally:
            os.unlink(f.name)
        self.assertEqual(0, ok.returncode)
        self.assertEqual(1, bad.returncode)
        self.assertIn("::error::", bad.stdout)


class RenderTest(unittest.TestCase):
    def test_render_layout(self):
        with tempfile.TemporaryDirectory() as d:
            for name, data in (("VistoPlayer-2.7.0.apk", b"apk"), ("VistoPlayer-2.7.0.msi", b"msi")):
                with open(os.path.join(d, name), "wb") as f:
                    f.write(data)
            text = render(built=["TV-App", "Linux", "Windows", "iPhone"], assets=d)
        order = [
            "Nach dem Update zeigt die App, was neu ist.",
            "### Fire TV / Android TV", "#### Neu", "- Was ist neu nach dem Update", "#### Behoben",
            "### PC (Windows/Linux)", "### iPhone", "### Bekannte Probleme", "### Danke", "---",
            "Installation und Systemvoraussetzungen: [README](https://github.com/vincentsberger/iptv-player#installation)",
            "<details><summary>Prüfsummen (SHA-256)</summary>", "| Datei | SHA-256 |",
        ]
        positions = [text.index(s) for s in order]
        self.assertEqual(sorted(positions), positions)
        self.assertIn("- Langer Punkt, der weitergeht", text)
        self.assertIn("- Absturz beim **Zappen** (#12)", text)  # Markdown bleibt im Release-Text erhalten
        self.assertIn("| `VistoPlayer-2.7.0.apk` | `" + rn.sha256_bytes(b"apk") + "` |", text)
        self.assertNotIn("noch offen", text)
        self.assertNotIn("Etwas am PC", text)

    def test_render_kept_device(self):
        text = render(built=["TV-App", "iPhone"], kept=["Linux (vistoplayer_2.6.3-1_amd64.deb)", "Windows (VistoPlayer-2.6.3.msi)"])
        self.assertIn("### PC (Windows/Linux)\n\nKeine Änderungen – es bleibt bei Version 2.6.3.", text)

    def test_render_built_without_section(self):
        text = render(built=["TV-App", "Linux", "Windows", "iPhone"])
        self.assertIn("### PC (Windows/Linux)\n\nWartung und kleinere Verbesserungen.", text)

    def test_render_ios_line(self):
        text = render(built=["TV-App", "Linux", "Windows"], ios="**iPhone:** Version 2.7.0 folgt in Kürze – bis dahin gilt [2.6.2](https://x/a.ipa).\n")
        ios = text[text.index("### iPhone"):text.index("### Bekannte Probleme")]
        self.assertIn("- Versionsverlauf", ios)
        self.assertIn("Version 2.7.0 folgt in Kürze – bis dahin gilt [2.6.2](https://x/a.ipa).", ios)
        self.assertNotIn("**iPhone:**", ios)

    def test_render_ios_unchanged_without_section(self):
        text = render(built=["TV-App"], ios="**iPhone:** unverändert seit [2.6.2](https://x/a.ipa).", version="2.6.4")
        self.assertIn("### iPhone\n\nUnverändert seit [2.6.2](https://x/a.ipa).", text)

    def test_render_second_run(self):
        text = render(built=["TV-App", "Linux", "Windows", "Windows (portabel)", "iPhone"])
        self.assertNotIn("Keine Änderungen", text)
        self.assertNotIn("folgt in Kürze", text)


    def test_render_second_run_keeps_old_version(self):
        # Zweiter Lauf (nur iOS): Die Datei kommt aus dem Release dieses Tags, ist aber die im Tag-Lauf übernommene alte.
        text = render(built=["TV-App (VistoPlayer-2.7.0.apk)", "Linux (vistoplayer_2.6.3-1_amd64.deb)",
                             "Windows (VistoPlayer-2.6.3.msi)", "Windows (portabel) (VistoPlayer-2.6.3-windows-portable.zip)"])
        self.assertIn("### PC (Windows/Linux)\n\nKeine Änderungen – es bleibt bei Version 2.6.3.", text)


class LintTest(unittest.TestCase):
    def errors(self, changelog):
        return rn.check(changelog, "2.7.0")

    def test_clean_changelog_passes(self):
        self.assertEqual([], self.errors(CHANGELOG))

    def test_unknown_device_heading_fails(self):
        self.assertTrue(self.errors(CHANGELOG.replace("### iPhone", "### iPhone (Vorabversion)")))

    def test_malformed_version_heading_fails(self):
        self.assertTrue(self.errors(CHANGELOG.replace("## 2.6.4 – 2026-12-01", "## 2.6.4 – 2026-12-01 (Hotfix)")))

    def test_malformed_version_heading_ends_entry(self):
        entries = rn.parse(CHANGELOG.replace("## 2.6.4 – 2026-12-01", "## 2.6.4 – 2026-12-01 (Hotfix)"))
        self.assertNotIn("Etwas am PC", str(entries["2.7.0"]))

    def test_unindented_continuation_fails(self):
        self.assertTrue(self.errors(CHANGELOG.replace("  weitergeht", "weitergeht")))

    def test_bullet_without_kind_fails(self):
        self.assertTrue(self.errors(CHANGELOG.replace("### iPhone\n#### Neu\n", "### iPhone\n")))


if __name__ == "__main__":
    unittest.main()
