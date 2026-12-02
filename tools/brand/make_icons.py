#!/usr/bin/env python3
"""Logo „VistoPlayer“: erzeugt aus einer Beschreibung alle Icons (SVG-Quellen, Android-Vektoren, PC- und MSIX-PNGs, iOS).

Aufruf (aus dem Repo-Wurzelordner):  python3 tools/brand/make_icons.py [--ios ZIEL.png] [--launch-logo ZIEL.png]
Braucht: fontTools (Schriftzug als Pfad), google-chrome (Rendern), ImageMagick `magick` (ICO, iOS ohne Alpha).
Stil: .tastemaker/style-lock.md – Marke Nachtblau & Petrol (Palette.Brand), Petrol als Signal (Balken, „Player“), keine Verläufe.
Farben: shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/Palette.kt (wird hier eingelesen).
"""
import os, subprocess, sys, tempfile
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def palette():
    """Farben der Marke aus shared/Palette.kt (`val Brand = Nachtblau` → `val Nachtblau = Palette(name = 0xAARRGGBB, …)`) –
    dieselbe Quelle wie alle Oberflächen. Die Schlüssel beginnen groß wie früher (`bgDeep` → `BgDeep`)."""
    import re
    src = open(os.path.join(ROOT, "shared/src/commonMain/kotlin/de/vincentsberger/iptvplayer/shared/Palette.kt")).read()
    brand = re.search(r"val Brand = (\w+)", src).group(1)
    block = re.search(rf"val {brand} = Palette\((.*?)\n\s*\)", src, re.S).group(1)
    return {n[0].upper() + n[1:]: "#" + v for n, v in re.findall(r"(\w+) = 0x[0-9A-Fa-f]{2}([0-9A-Fa-f]{6})", block)}


_P = palette()
BG, SURFACE, LINE, TEXT, SIGNAL = _P["Bg"], _P["Surface1"], _P["Line"], _P["Text"], _P["Signal"]
FOCUS_BG, SURFACE2 = _P["FocusBg"], _P["Surface2"]
# Schriftzug im Banner: erster Teil in Textfarbe, zweiter in der Signalfarbe – wie `Wordmark` in den Apps
# (Namen aus shared/…/brand/AppName.kt).
NAME_LEAD, NAME_TAIL = "Visto", "Player"


def rrect(x, y, w, h, r):
    """Abgerundetes Rechteck als Pfad (Android-Vektoren kennen kein <rect>)."""
    return (f"M{x + r},{y}H{x + w - r}A{r},{r} 0 0 1 {x + w},{y + r}V{y + h - r}A{r},{r} 0 0 1 {x + w - r},{y + h}"
            f"H{x + r}A{r},{r} 0 0 1 {x},{y + h - r}V{y + r}A{r},{r} 0 0 1 {x + r},{y}Z")


# Das Zeichen im 512er-Raster: Antennen-„V“, Bildschirm, Fortschrittsbalken (Bernstein gespielt, Rest in Linienfarbe).
GLYPH = [  # (Pfad, Füllung, Linie, Linienbreite)
    ("M196,92L256,152L316,92", None, TEXT, 28),
    (rrect(96, 152, 320, 236, 28), None, TEXT, 28),
    (rrect(140, 318, 150, 22, 4), SIGNAL, None, 0),
    (rrect(290, 318, 82, 22, 4), LINE, None, 0),
]


def wordmark(x, baseline, size, text, tracking=-0.02):
    """[text] in Archivo SemiBold als Pfad (unabhängig von installierten Schriften) → (Pfad, Breite)."""
    font = TTFont(os.path.join(ROOT, "androidApp/src/main/res/font/archivo_600.ttf"))
    gs, cmap, upm = font.getGlyphSet(), font.getBestCmap(), font["head"].unitsPerEm
    s = size / upm
    pen = SVGPathPen(gs)
    cx = x
    for ch in text:
        name = cmap[ord(ch)]
        gs[name].draw(TransformPen(pen, (s, 0, 0, -s, cx, baseline)))
        cx += gs[name].width * s + tracking * size
    return pen.getCommands(), cx - x


def svg_paths(items, indent="  "):
    out = []
    for d, fill, stroke, width in items:
        a = f'{indent}<path d="{d}" fill="{fill or "none"}"'
        if stroke:
            a += f' stroke="{stroke}" stroke-width="{width}" stroke-linecap="round" stroke-linejoin="round"'
        out.append(a + "/>")
    return "\n".join(out)


def icon_svg(corner=96):
    bg = f'  <path d="{rrect(0, 0, 512, 512, corner)}" fill="{BG}"/>' if corner else f'  <rect width="512" height="512" fill="{BG}"/>'
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">\n{bg}\n{svg_paths(GLYPH)}\n</svg>\n'


def rect(x, y, w, h):
    return f"M{x},{y}H{x + w}V{y + h}H{x}Z"


# Fernseher vom Ladebildschirm, statisch (Zustand „fertig“) im ViewBox 240 × 200 – wie `BRAND_MARK_STATIC` in der App:
# Antenne, Gehäuse, Bild aus (leichte Tönung), Fortschrittsbalken. Sichtbar von x=18…222, y=14…194 (halbe Linienbreite).
TV_MARK = [  # (Pfad, Füllung, Linie, Linienbreite)
    ("M84,20L120,52L156,20", None, TEXT, 12),
    (rrect(24, 56, 192, 132, 16), None, TEXT, 12),
    (rect(52, 140, 81.6, 18), SIGNAL, None, 0),
    (rect(133.6, 140, 54.4, 18), SURFACE2, None, 0),
]
TV_SCREEN = rect(30, 62, 180, 120)  # Bildfläche, mit FOCUS_BG zu 6 % getönt
TV_SCREEN_ALPHA = 0.06


def launch_logo_svg():
    """Statisches Logo im ViewBox 240 × 200 – für den iOS-LaunchScreen."""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 240 200">\n'
            f'  <path d="{TV_SCREEN}" fill="{FOCUS_BG}" fill-opacity="{TV_SCREEN_ALPHA}"/>\n{svg_paths(TV_MARK)}\n</svg>\n')


def tv_banner_parts(w, h):
    """TV-Banner: Fernseher oben, Schriftzug „VistoPlayer“ darunter, zusammen mittig."""
    mark_h = h * 0.44                    # sichtbare Höhe des Fernsehers
    ms = mark_h / 180                    # 180 = sichtbare Höhe im 240er-ViewBox
    size = h * 0.2                       # Schriftgröße
    gap = h * 0.08
    cap = size * 0.72                    # Versalhöhe von Archivo (für die optische Mitte)
    top = (h - (mark_h + gap + cap)) / 2
    mx, my = (w - 204 * ms) / 2 - 18 * ms, top - 14 * ms
    baseline = top + mark_h + gap + cap
    tw = wordmark(0, 0, size, NAME_LEAD + NAME_TAIL)[1]
    tx = (w - tw) / 2
    lead, lw = wordmark(tx, baseline, size, NAME_LEAD)
    tail, _ = wordmark(tx + lw, baseline, size, NAME_TAIL)
    return mx, my, ms, (lead, tail)


def tv_banner_svg(w, h):
    mx, my, ms, text = tv_banner_parts(w, h)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}">\n  <rect width="{w}" height="{h}" fill="{BG}"/>\n'
            f'  <g transform="translate({mx:.2f} {my:.2f}) scale({ms:.5f})">\n'
            f'    <path d="{TV_SCREEN}" fill="{FOCUS_BG}" fill-opacity="{TV_SCREEN_ALPHA}"/>\n{svg_paths(TV_MARK, "    ")}\n  </g>\n'
            f'  <path d="{text[0]}" fill="{TEXT}"/>\n  <path d="{text[1]}" fill="{SIGNAL}"/>\n</svg>\n')


def banner_parts(w, h):
    """Zeichen links, Schriftzug rechts, zusammen mittig – für die MSIX-Kachel (310×150)."""
    def measure(gh):
        gs = gh / (402 - 78)           # 512er-Raster: sichtbar von y=78 bis 402, x=82 bis 430
        size = gh * 0.62
        return gs, size, (430 - 82) * gs, gh * 0.28, wordmark(0, 0, size, NAME_LEAD + NAME_TAIL)[1]

    gh = h * 0.46                      # Höhe des Zeichens (Antennenspitze bis Unterkante)
    gs, size, gw, gap, tw = measure(gh)
    fit = min(1.0, w * 0.82 / (gw + gap + tw))  # langer Schriftzug: Zeichen + Schrift gemeinsam verkleinern
    gh *= fit
    gs, size, gw, gap, tw = measure(gh)
    x0 = (w - (gw + gap + tw)) / 2
    gx, gy = x0 - 82 * gs, (h - gh) / 2 - 78 * gs
    baseline = h / 2 + size * 0.36
    tx = x0 + gw + gap
    lead, lw = wordmark(tx, baseline, size, NAME_LEAD)
    tail, _ = wordmark(tx + lw, baseline, size, NAME_TAIL)
    return gx, gy, gs, (lead, tail)


def banner_svg(w, h):
    gx, gy, gs, text = banner_parts(w, h)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}">\n  <rect width="{w}" height="{h}" fill="{BG}"/>\n'
            f'  <g transform="translate({gx:.2f} {gy:.2f}) scale({gs:.5f})">\n{svg_paths(GLYPH, "    ")}\n  </g>\n'
            f'  <path d="{text[0]}" fill="{TEXT}"/>\n  <path d="{text[1]}" fill="{SIGNAL}"/>\n</svg>\n')


def android_paths(items, indent="        "):
    out = []
    for d, fill, stroke, width in items:
        a = f'{indent}<path android:pathData="{d}"'
        # Ohne Füllung ausdrücklich transparent: Android 5 (Fire OS 5) füllt reine Konturen sonst grau – das Zeichen wird
        # zur Kachel.
        a += f' android:fillColor="{fill or "#00000000"}"'
        if stroke:
            a += (f' android:strokeColor="{stroke}" android:strokeWidth="{width}"'
                  ' android:strokeLineCap="round" android:strokeLineJoin="round"')
        out.append(a + " />")
    return "\n".join(out)


HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Erzeugt von tools/brand/make_icons.py – nicht von Hand ändern. -->\n'


def android_icon():
    # Wie bisher: Inhalt im mittleren 72-dp-Feld eines 108-dp-Icons.
    s = 72 / 512
    return (HEAD + '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp" android:height="108dp"\n    android:viewportWidth="108" android:viewportHeight="108">\n'
            f'    <group android:translateX="18" android:translateY="18" android:scaleX="{s:.6f}" android:scaleY="{s:.6f}">\n'
            f'        <path android:pathData="{rrect(0, 0, 512, 512, 96)}" android:fillColor="{BG}" />\n'
            f'{android_paths(GLYPH)}\n    </group>\n</vector>\n')


def android_banner():
    mx, my, ms, text = tv_banner_parts(320, 180)
    tint = "#" + f"{round(TV_SCREEN_ALPHA * 255):02X}" + FOCUS_BG[1:]
    return (HEAD + '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="320dp" android:height="180dp"\n    android:viewportWidth="320" android:viewportHeight="180">\n'
            f'    <path android:pathData="M0,0h320v180h-320z" android:fillColor="{BG}" />\n'
            f'    <group android:translateX="{mx:.2f}" android:translateY="{my:.2f}" android:scaleX="{ms:.5f}" android:scaleY="{ms:.5f}">\n'
            f'        <path android:pathData="{TV_SCREEN}" android:fillColor="{tint}" />\n'
            f'{android_paths(TV_MARK, "        ")}\n    </group>\n'
            f'    <path android:pathData="{text[0]}" android:fillColor="{TEXT}" />\n'
            f'    <path android:pathData="{text[1]}" android:fillColor="{SIGNAL}" />\n</vector>\n')


def render(svg, w, h, out):
    """SVG pixelgenau mit Chrome rendern (transparenter Hintergrund)."""
    with tempfile.TemporaryDirectory() as tmp:
        page = os.path.join(tmp, "p.html")
        with open(page, "w") as f:
            f.write(f'<html><body style="margin:0;background:transparent"><div style="width:{w}px;height:{h}px">'
                    f'{svg.replace("<svg ", f"<svg width=\"{w}\" height=\"{h}\" ", 1)}</div></body></html>')
        subprocess.run(["google-chrome", "--headless=new", "--disable-gpu", "--hide-scrollbars",
                        "--default-background-color=00000000", f"--window-size={w},{h}",
                        f"--screenshot={out}", f"file://{page}"], check=True, capture_output=True)


def write(rel, text):
    with open(os.path.join(ROOT, rel), "w") as f:
        f.write(text)


def main():
    write("docs/brand/icon.svg", icon_svg())
    write("docs/brand/banner.svg", tv_banner_svg(320, 180))
    write("androidApp/src/main/res/drawable/ic_launcher.xml", android_icon())
    write("androidApp/src/main/res/drawable/banner.xml", android_banner())

    pkg = os.path.join(ROOT, "desktopApp/packaging")
    with tempfile.TemporaryDirectory() as tmp:
        sizes = [16, 32, 48, 64, 128, 256]
        for n in sizes:
            render(icon_svg(), n, n, os.path.join(tmp, f"{n}.png"))
        subprocess.run(["cp", os.path.join(tmp, "256.png"), os.path.join(pkg, "icon.png")], check=True)
        subprocess.run(["magick", *[os.path.join(tmp, f"{n}.png") for n in sizes], os.path.join(pkg, "icon.ico")], check=True)
    assets = os.path.join(pkg, "msix/Assets")
    render(icon_svg(), 44, 44, os.path.join(assets, "Square44x44Logo.png"))
    render(icon_svg(), 50, 50, os.path.join(assets, "StoreLogo.png"))
    render(icon_svg(), 150, 150, os.path.join(assets, "Square150x150Logo.png"))
    render(banner_svg(310, 150), 310, 150, os.path.join(assets, "Wide310x150Logo.png"))

    if "--ios" in sys.argv:  # iOS: volle Fläche ohne Ecken (iOS rundet selbst), keine Transparenz
        target = sys.argv[sys.argv.index("--ios") + 1]
        with tempfile.TemporaryDirectory() as tmp:
            png = os.path.join(tmp, "ios.png")
            render(icon_svg(corner=0), 1024, 1024, png)
            subprocess.run(["magick", png, "-background", BG, "-alpha", "remove", "-alpha", "off", target], check=True)
    if "--launch-logo" in sys.argv:  # iOS-LaunchScreen: statisches Logo (Zustand „fertig“) mit Alpha, 480 × 400 px (@3x von 160 × 133 pt)
        render(launch_logo_svg(), 480, 400, (sys.argv[sys.argv.index("--launch-logo") + 1:] or ["iosApp/xcode/iosApp/Assets.xcassets/LaunchLogo.imageset/launch-logo.png"])[0])
    print("Icons erzeugt.")


if __name__ == "__main__":
    main()
