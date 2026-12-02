"""Demo-Xtream-Server mit erfundenen Inhalten – für Screenshots und manuelle Tests.

Realistisch angelegt: Kategorie- und Sendernamen im typischen Anbieter-Stil (Länderpräfix, HD/FHD/ᴿᴬᵂ,
Backup-Feeds), generierte Senderlogos (einige fehlen oder sind kaputt, wie bei echten Anbietern),
selbst erzeugte Testvideos (vod.mp4 mit Laufzeit-Einblendung, live.ts mit Testbild). Keine fremden Inhalte.
Bild- und Stream-Adressen nutzen den Host der Anfrage → funktioniert im Emulator (10.0.2.2) und am PC (localhost).
"""
import argparse, base64, calendar, colorsys, datetime, hashlib, io, json, os, re, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

PORT = 8099
PASSWORD = "demo"  # --password: geändertes Passwort beim Anbieter nachstellen (gespeichertes Konto wird abgelehnt)
CLEAN = False  # --clean: alle Felder gefüllt, keine Lücken (README-Screenshots)
FIXED_NOW = None  # --dump: feste Uhr, damit die Dateien bei jedem Lauf gleich sind
DUMP_NOW = datetime.datetime(2026, 1, 1, 12, 0, 0)
DELAY = float(os.environ.get("DEMO_DELAY", "0"))  # Sekunden Verzögerung je Listen-Abruf, z. B. DEMO_DELAY=3
HERE = os.path.dirname(os.path.abspath(__file__))
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"

LIVE = [  # (Kategorie, [Sender …])
    ("DE | NACHRICHTEN & INFO ᴴᴰ", ["DE: Nachrichten 24 HD", "DE: Welt Aktuell FHD", "DE: Info Plus HD", "DE: Börse & Wirtschaft TV HD", "DE: Nachrichten 24 HD (Backup)"]),
    ("DE | SPORT ▸ FUSSBALL & LIVE-EVENTS", ["DE: Sport Arena 1 FHD", "DE: Sport Arena 2 FHD", "DE: Sport Arena 3 HD ᴿᴬᵂ", "DE: Motor TV HD", "DE: Fußball Live Event 1 (nur bei Spielen)", "DE: Golf & Tennis HD", "DE: Kampfsport Channel HD"]),
    ("DE | UNTERHALTUNG & SHOWS", ["DE: Show Kanal HD", "DE: Serien Eins FHD", "DE: Komödie TV HD", "DE: Krimi Zeit HD", "DE: Abenteuer Kanal HD", "DE: Lifestyle & Kochen HD"]),
    ("DE | KINDER & FAMILIE", ["DE: Kinder Kanal HD", "DE: Toon Time", "DE: Junior Wissen HD", "DE: Familien Kino HD"]),
    ("DE | DOKU & WISSEN", ["DE: Planet Doku HD", "DE: Natur & Tier FHD", "DE: Geschichte TV HD", "DE: Technik & Zukunft HD", "DE: Reise Welt HD"]),
    ("DE | MUSIK", ["DE: Musik Plus HD", "DE: Schlager Welle", "DE: Rock Station HD", "DE: Klassik Live"]),
    ("DE | REGIONAL ▸ NORD / OST / SÜD / WEST", ["DE: Region Nord HD", "DE: Region Ost HD", "DE: Region Süd HD", "DE: Region West HD", "DE: Stadtsender Hafenstadt"]),
    ("AT | ÖSTERREICH ALLGEMEIN", ["AT: Alpen TV HD", "AT: Donau Info HD", "AT: Wiener Bühne"]),
    ("CH | SCHWEIZ ALLGEMEIN", ["CH: Helvetia Eins HD", "CH: Bergkanal HD"]),
    ("4K | ULTRA HD SENDER (NUR MIT SCHNELLER LEITUNG)", ["4K: Natur & Tier UHD", "4K: Sport Arena 1 UHD", "4K: Planet Doku UHD HDR"]),
    ("EN | INTERNATIONAL NEWS 24/7", ["EN: World News 24 HD", "EN: Global Business HD", "EN: Breaking Report"]),
    ("DE | 24/7 SERIEN-SENDER", ["24/7 | Hafenwache – alle Staffeln", "24/7 | Nordlicht – Krimi rund um die Uhr", "24/7 | Familienbande Classics"]),
    ("DE | SPORT ▸ RADSPORT (SAISONPAUSE)", []),  # Kategorie ohne Sender (EMPTY_LIVE_CAT)
]
LIVE_CATS = [(str(i + 1), name) for i, (name, _) in enumerate(LIVE)]
CHANNELS = [(ch, str(i + 1)) for i, (_, chs) in enumerate(LIVE) for ch in chs]
EMPTY_LIVE_CAT = LIVE_CATS[-1][0]
ORPHAN_CATEGORY = "999"  # Kategorie, die der Anbieter nicht (mehr) listet
CHANNELS.append(("DE: Advent 🎄 Lichterkanal ★ & Co.", ORPHAN_CATEGORY))  # Emoji/Sonderzeichen, Kategorie fehlt

PROGRAMS = ["Tagesüberblick", "Weltspiegel kompakt", "Spieltag live – Konferenz", "Die große Quizshow", "Expedition Arktis",
            "Abenteuer im Wald", "Wetter & Verkehr", "Talk am Abend", "Börse am Mittag", "Kochduell regional",
            "Musik der 90er – die Hits", "Reportage: Hafen bei Nacht", "Kinderkino am Nachmittag", "Spätnachrichten"]

VOD = [
    ("DE | KINO-HIGHLIGHTS 2024/2025", ["Signal aus dem Nebel (2024) [FHD]", "Die letzte Station – Extended Edition (2023)", "Orbit 9 (2025)", "Unter dem Eis (2024) [4K]", "Der Brief (2024)"]),
    ("DE | ACTION & THRILLER", ["Nachtschicht in Sektor 7 (2021)", "Der falsche Zeuge (2019)", "Kaltfront (2022) [FHD]", "Gegenwind – Die Jagd beginnt (2020)", "Brücke der Spione von nebenan (2018)"]),
    ("DE | KOMÖDIE", ["Chaos im Ferienhaus (2022)", "Der falsche Onkel (2020)", "Hochzeit mit Hindernissen 2: Jetzt erst recht (2023)", "Opa fährt Rennrad (2021)"]),
    ("DE | DRAMA & ROMANZE", ["Das stille Haus (2019)", "Zwischen den Wellen (2022)", "Ein Sommer in Lissabon (2021) [OmU]", "Was vom Winter bleibt (2020)"]),
    ("DE | SCIENCE-FICTION & FANTASY", ["Echo der Sterne (2023)", "Die Stadt unter Glas (2024)", "Zeitfenster 2049 (2022) [4K HDR]", "Der Hüter des Nordlichts (2021)"]),
    ("DE | DOKUMENTATIONEN", ["Wildes Island – Eine Reise ans Ende der Welt (2023)", "Die Bienen von Berlin (2022)", "Tiefsee: Leben im Dunkeln (2024) [4K]"]),
    ("DE | KINDER- & FAMILIENFILME", ["Pixel und die verlorene Insel (2023)", "Das Geheimnis der Drachenhöhle (2021)", "Ferien auf dem Kuhhof (2022)"]),
    ("EN | ORIGINAL MIT UNTERTITEL", ["The Long Way Home (2022) [EN]", "Midnight at the Lighthouse (2023) [EN/OmU]", "Paper Planes Over Paris (2021) [EN]"]),
    ("DE | WESTERN (DEMNÄCHST)", []),  # Kategorie ohne Filme (EMPTY_VOD_CAT)
]
VOD_CATS = [(str(10 + i), name) for i, (name, _) in enumerate(VOD)]
MOVIES = [(m, str(10 + i)) for i, (_, ms) in enumerate(VOD) for m in ms]
EMPTY_VOD_CAT = VOD_CATS[-1][0]
MOVIES.append(("Ohne Schublade – Der Kurzfilm (2020)", ORPHAN_CATEGORY))

SER = [
    ("DE | SERIEN ▸ KRIMI & THRILLER", ["Hafenwache", "Nordlicht", "Die Akte Brandt", "Schatten über Lübeck"]),
    ("DE | SERIEN ▸ DRAMA", ["Die Werft", "Familienbande", "Station 7 – Notaufnahme"]),
    ("DE | SERIEN ▸ COMEDY", ["WG Sonnenallee", "Der Hausmeister", "Büro Büro reloaded"]),
    ("DE | DOKU-SERIEN", ["Abenteuer Alpen", "Megastädte der Zukunft"]),
]
SER_CATS = [(str(40 + i), name) for i, (name, _) in enumerate(SER)]
SERIES = [(s, str(40 + i)) for i, (_, ss) in enumerate(SER) for s in ss]

_cache = {}


def now():
    """Aktuelle Zeit auf die Minute – im Dump-Modus fest (DUMP_NOW), sonst die echte Uhr."""
    return FIXED_NOW or datetime.datetime.now().replace(second=0, microsecond=0)


def now_ts():
    """Unix-Sekunden; die feste Dump-Uhr gilt als UTC – sonst hinge die Datei von der Zeitzone des Rechners ab (CI: UTC)."""
    if FIXED_NOW:
        return int(FIXED_NOW.replace(tzinfo=datetime.timezone.utc).timestamp())
    return int(now().timestamp())


def font(size):
    from PIL import ImageFont  # erst beim Zeichnen: --dump und die Tests laufen ohne Pillow
    try:
        return ImageFont.truetype(FONT, size)
    except OSError:
        return ImageFont.load_default()


def png(img):
    buf = io.BytesIO(); img.save(buf, "PNG"); return buf.getvalue()


def poster(title, w, h, seed):
    from PIL import Image, ImageDraw
    hue = (seed * 0.137) % 1.0
    top = tuple(int(c * 255) for c in colorsys.hsv_to_rgb(hue, 0.55, 0.55))
    bottom = tuple(int(c * 255) for c in colorsys.hsv_to_rgb((hue + 0.08) % 1, 0.7, 0.18))
    img = Image.new("RGB", (w, h)); d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / h
        d.line([(0, y), (w, y)], fill=tuple(int(top[i] * (1 - t) + bottom[i] * t) for i in range(3)))
    title = re.sub(r"\s*[\(\[].*$", "", title)  # Jahr/Qualität nicht aufs Cover
    words, lines, cur = title.split(), [], ""
    for wd in words:
        if len(cur + " " + wd) > 14 and cur:
            lines.append(cur); cur = wd
        else:
            cur = (cur + " " + wd).strip()
    lines.append(cur)
    f = font(max(18, w // 11)); y = h - 30 - len(lines) * (w // 9)
    for ln in lines:
        d.text((20, y), ln, font=f, fill=(255, 255, 255)); y += w // 9
    return png(img)


def logo(name, seed):
    """Erfundenes Senderlogo: Form + Kürzel/Wortmarke in Senderfarbe, transparenter Hintergrund."""
    from PIL import Image, ImageDraw
    base = re.sub(r"^[A-Z0-9/]+\s*[:|]\s*", "", name)
    base = re.sub(r"\s*(\(.*\)|HD|FHD|UHD|HDR|ᴿᴬᵂ|–.*)\s*", " ", base).strip()
    words = [w for w in re.split(r"[\s&]+", base) if w]
    short = "".join(w[0] for w in words[:3]).upper() if len(words) > 1 else base[:6].upper()
    hue = (int(hashlib.md5(base.encode()).hexdigest()[:6], 16) % 360) / 360
    col = tuple(int(c * 255) for c in colorsys.hsv_to_rgb(hue, 0.75, 0.95))
    W, H = 320, 180
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(img)
    style = seed % 4
    if style == 0:   # Kreis mit Kürzel
        d.ellipse((W / 2 - 70, H / 2 - 70, W / 2 + 70, H / 2 + 70), fill=col)
        f = font(64 if len(short) <= 2 else 48); d.text((W / 2, H / 2), short, font=f, fill="white", anchor="mm")
    elif style == 1:  # Abgerundetes Rechteck mit Kürzel
        d.rounded_rectangle((40, 30, W - 40, H - 30), 22, fill=col)
        d.text((W / 2, H / 2), short, font=font(70 if len(short) <= 3 else 52), fill="white", anchor="mm")
    elif style == 2:  # Wortmarke mit Farbbalken
        d.rectangle((20, H / 2 + 30, W - 20, H / 2 + 40), fill=col)
        d.text((W / 2, H / 2 - 4), base[:14], font=font(40 if len(base) <= 10 else 30), fill="white", anchor="mm")
    else:             # Schräges Band
        d.polygon([(30, 130), (90, 40), (W - 30, 40), (W - 90, 130)], fill=col)
        d.text((W / 2, 86), short, font=font(60), fill="white", anchor="mm")
    return png(img)


DURATIONS = [15, 30, 45, 60, 90, 120]  # wechselnde Längen: Zuschnitt im Raster und ▲▼-Zeitanker werden sichtbar


def has_archive(k):
    return k % 4 == 0  # jeder vierte Sender hat 3 Tage Archiv


def programme(stream_id):
    """Durchgehendes Programm von 3 Tagen zurück bis 3 Tage vor – deterministisch je Sender; manche Sender ohne Programm."""
    sid = int(stream_id); k = sid - 1
    if k % 9 == 5 and not CLEAN:
        return []
    now_ = now()
    t = (now_ - datetime.timedelta(days=3)).replace(hour=0, minute=0)
    end, out, i = now_ + datetime.timedelta(days=3), [], 0
    while t < end:
        e = t + datetime.timedelta(minutes=DURATIONS[(sid * 7 + i * 3) % len(DURATIONS)])
        title = PROGRAMS[(sid * 3 + i) % len(PROGRAMS)]
        out.append({"id": str(sid * 10000 + i), "epg_id": str(sid), "lang": "de", "channel_id": f"demo{sid}.de",
                    "title": base64.b64encode(title.encode()).decode(),
                    "description": base64.b64encode(f"{title} – Folge {i + 1}, Sender {sid}.".encode()).decode(),
                    "start": t.strftime("%Y-%m-%d %H:%M:%S"), "end": e.strftime("%Y-%m-%d %H:%M:%S"),
                    # Zeitstempel als Text, wie bei Xtream; die Ortszeit gilt hier als UTC (deterministisch).
                    "start_timestamp": str(calendar.timegm(t.timetuple())), "stop_timestamp": str(calendar.timegm(e.timetuple())),
                    "has_archive": "1" if has_archive(k) and e <= now_ else "0"})
        t, i = e, i + 1
    return out


def epg(stream_id):
    """Kurzes Programm (get_short_epg): die nächsten 10 Sendungen ab jetzt aus derselben Folge."""
    cut = now().strftime("%Y-%m-%d %H:%M:%S")
    upcoming = [p for p in programme(stream_id) if p["end"] > cut][:10]
    return {"epg_listings": [{**p, "now_playing": 1 if p["start"] <= cut else 0} for p in upcoming]}


def channel_icon(host, k):
    if k % 9 == 4 and not CLEAN: return None                       # manche Sender haben kein Logo …
    if k % 13 == 7 and not CLEAN: return f"{host}/img/missing.png"  # … und manche ein kaputtes
    return f"{host}/img/l{k}.png"


def added(k):
    """Unix-Sekunden wie bei Xtream: jeder dritte Eintrag vor 1–3 Tagen, die übrigen vor 20–60 Tagen."""
    days = 1 + k % 3 if k % 3 == 0 else 20 + k % 40
    return str(now_ts() - days * 86400)


# ---------- Eigenheiten echter Anbieter (fest nach Position, bei --clean aus) ----------

VOD_INFO_EMPTY = 1004            # get_vod_info liefert "info": [] (Panel ohne Film-Infos)
SERIES_NO_EPISODES_OBJ = 2010    # get_series_info: "episodes": {} und keine Staffeln
SERIES_NO_EPISODES_LIST = 2011   # get_series_info: "episodes": [] (Liste statt Objekt)
NO_INFO_EPISODE = (2, 6)         # Staffel 2, Folge 6 jeder Serie: ganz ohne "info"
MISSING = object()               # Feld fehlt ganz (obj() lässt es weg)


def gap(k, value):
    """Leeres Feld in drei Formen, fest nach Position: k % 5 == 1 fehlt ganz, == 2 "", == 3 null; sonst der Wert."""
    if CLEAN:
        return value
    return {1: MISSING, 2: "", 3: None}.get(k % 5, value)


def num(k, value):
    """Zahl in drei Formen: k % 3 == 0 Text mit Punkt („7.4“), == 1 Zahl, == 2 Text mit Komma („7,4“); --clean: immer Zahl."""
    if CLEAN:
        return value
    return [f"{value}", value, f"{value}".replace(".", ",")][k % 3]


def obj(**fields):
    return {k: v for k, v in fields.items() if v is not MISSING}


def category_ids(k, c):
    """Wie bei neueren Panels als Liste – fehlt bei jedem vierten Eintrag (k % 4 == 3), wie bei älteren."""
    return MISSING if k % 4 == 3 and not CLEAN else [int(c)]


def backdrop(host, k):
    """Hintergrundbild: Liste (k % 3 == 0), einzelner Text (== 1) oder leere Liste (== 2)."""
    url = f"{host}/img/b{k}.png"
    if CLEAN:
        return [url]
    return [[url], url, []][k % 3]


def rating(k):
    return round(6 + k % 4 + (k % 10) / 10, 1)


def categories(cats):
    return [{"category_id": i, "category_name": n, "parent_id": 0} for i, n in cats]


def server_parts(host):
    hostport = host.split("://", 1)[-1]
    name, _, port = hostport.partition(":")
    return name, port or "80"


def login_info(host, q):
    # Abo-Daten für die Abo-Zeile der Startseite: läuft in 30 Tagen ab, 1 von 2 Verbindungen belegt.
    name, port = server_parts(host)
    return {
        "user_info": {"username": q.get("username", ["demo"])[0], "password": q.get("password", ["demo"])[0],
                      "message": "Willkommen beim Demo-Server", "auth": 1, "status": "Active",
                      "exp_date": str(now_ts() + 30 * 86400), "is_trial": "0", "active_cons": "1",
                      "created_at": str(now_ts() - 400 * 86400), "max_connections": "2", "allowed_output_formats": ["ts"]},
        "server_info": {"url": name, "port": port, "https_port": "443", "server_protocol": "http", "rtmp_port": "8880",
                        "timezone": "Europe/Berlin", "timestamp_now": now_ts(), "time_now": now().strftime("%Y-%m-%d %H:%M:%S")},
    }


def live_streams(host):
    out = []
    for k, (n, c) in enumerate(CHANNELS):
        archive = has_archive(k)
        out.append(obj(
            num=k + 1, name=n, stream_type="live", stream_id=k + 1, stream_icon=channel_icon(host, k),
            # EPG-Kennung: ohne sie fragt die App für die Senderliste kein Programm ab. Jeder vierte Sender (k % 4 == 3)
            # bekommt eine Lücke (fehlt / "" / null) – die übrigen behalten ihr Programm in der Liste.
            epg_channel_id=gap(k, f"demo{k + 1}.de") if k % 4 == 3 else f"demo{k + 1}.de",
            added=added(k), is_adult="0", category_id=c, category_ids=category_ids(k, c), custom_sid="",
            tv_archive=1 if archive else 0, direct_source="",
            tv_archive_duration=(str(3) if k % 8 == 0 else 3) if archive else 0,  # mal Text, mal Zahl
        ))
    return out


def vod_streams(host):
    # „added“: jeder dritte Film gilt als neu (letzte Tage) – für „Neue Filme“ auf der Startseite; Lücken nach gap(k).
    out = []
    for k, (n, c) in enumerate(MOVIES):
        r = rating(k)
        out.append(obj(
            num=k + 1, name=n, stream_type="movie", stream_id=1000 + k,
            stream_icon=None if k % 11 == 5 and not CLEAN else f"{host}/img/m{k}.png",
            # Bewertung in allen Formen: Lücke nach gap(k), „0“ für „keine Bewertung“ (k % 7 == 6), sonst num(k).
            rating=gap(k, "0" if k % 7 == 6 and not CLEAN else num(k, r)), rating_5based=num(k, round(r / 2, 1)),
            added=gap(k, added(k)), is_adult="0", category_id=c, category_ids=category_ids(k, c),
            container_extension="mp4", custom_sid="", direct_source="", tmdb=gap(k + 1, str(500000 + k)), trailer="",
        ))
    return out


def series_list(host):
    out = []
    for k, (n, c) in enumerate(SERIES):
        r = rating(k)
        date = f"{2012 + k % 12}-09-01"
        out.append(obj(
            num=k + 1, name=n, series_id=2000 + k,
            cover="" if k % 9 == 8 and not CLEAN else f"{host}/img/s{k}.png",  # eine Serie mit leerem Cover
            plot=gap(k, f"{n}: Eine Serie über Menschen, die mehr verbindet, als sie ahnen."),
            cast=gap(k + 1, ", ".join(f"Darstellerin {i}" for i in range(1, 5))), director=gap(k + 2, "Demo Regie"),
            genre=gap(k + 3, "Krimi, Drama"), releaseDate=date, release_date=gap(k + 4, date), last_modified=added(k),
            rating=gap(k, num(k, r)), rating_5based=num(k, round(r / 2, 1)), backdrop_path=backdrop(host, k),
            youtube_trailer="", tmdb=gap(k + 1, str(80000 + k)), episode_run_time=num(k, 45) if k % 2 else "45",
            category_id=c, category_ids=category_ids(k, c),
        ))
    return out


def vod_info(host, k):
    """Film-Details: langer Text (Detailseite muss scrollen), wechselnde Altersfreigaben (FSK-Zahl oder „PG-13“), Lücken nach gap(k)."""
    sid = 1000 + k
    name, c = MOVIES[k % len(MOVIES)]
    movie_data = obj(stream_id=sid, name=name, added=added(k), category_id=c, category_ids=category_ids(k, c),
                     container_extension="mp4", custom_sid="", direct_source="")
    if sid == VOD_INFO_EMPTY and not CLEAN:
        return {"info": [], "movie_data": movie_data}
    plot = " ".join(f"{name}: " + PROGRAMS[(k + i) % len(PROGRAMS)] + " – eine Geschichte über Mut, Freundschaft und"
                    " die Frage, was am Ende wirklich zählt." for i in range(8))
    secs = 5400 + k * 60
    cast = ", ".join(f"Darsteller {i}" for i in range(1, 25))
    return {"info": obj(
        tmdb_id=gap(k + 1, str(500000 + k)), name=name, o_name=gap(k + 2, re.sub(r"\s*[\(\[].*$", "", name)),
        cover_big=f"{host}/img/m{k}.png", movie_image=f"{host}/img/m{k}.png", releasedate=gap(k + 3, f"{2010 + k % 15}-05-01"),
        youtube_trailer="", director=gap(k + 1, "Demo Regie"), actors=gap(k + 4, cast), cast=gap(k + 4, cast),
        description=plot, plot=plot,
        age=["0", "6", "12", "16", "18"][k % 5] if k % 3 or CLEAN else "", mpaa_rating="PG-13" if k % 3 == 0 else "",
        country=gap(k + 2, "Deutschland"), genre=gap(k, "Drama, Abenteuer"), backdrop_path=backdrop(host, k),
        duration_secs=num(k, secs), duration=f"{secs // 3600:02d}:{secs % 3600 // 60:02d}:00",
        video={} if k % 2 else [], audio={} if k % 2 else [], bitrate=num(k, 4500),
        rating="0" if k % 5 == 3 and not CLEAN else num(k, rating(k)),  # „0“ = keine Bewertung (Film 1003)
    ), "movie_data": movie_data}


def series_info(host, sid):
    k = sid - 2000
    name, c = SERIES[k % len(SERIES)]
    if not CLEAN and sid == SERIES_NO_EPISODES_LIST:
        return {"seasons": [], "info": {"name": name}, "episodes": []}
    eps, seasons = {}, []
    for season in ((1, 2, 3) if sid % 2 else (1, 2)) if CLEAN or sid != SERIES_NO_EPISODES_OBJ else ():
        eps[str(season)] = [episode(host, sid, season, e) for e in range(1, 9 if season == 1 else 7)]
        seasons.append(obj(air_date=gap(season, f"{2012 + k % 12 + season}-09-01"), episode_count=len(eps[str(season)]),
                           id=sid * 10 + season, name=f"Staffel {season}", overview=gap(season + 1, f"Staffel {season} von {name}."),
                           season_number=season, cover=f"{host}/img/s{k}.png", cover_big=f"{host}/img/s{k}.png"))
    # Serien-Infos: langer Text, damit die TV-Serienseite ihre Ebene „ganze Beschreibung“ zeigen kann; jede dritte Serie ohne.
    if k % 3 == 2 and not CLEAN:
        return {"seasons": seasons, "episodes": eps}
    plot = " ".join(f"{name}: " + PROGRAMS[(k + i) % len(PROGRAMS)] + " – Staffel für Staffel geraten alte Gewissheiten ins Wanken."
                    for i in range(6))
    r = rating(k)
    date = f"{2012 + k % 12}-09-01"
    info = obj(name=name, cover=f"{host}/img/s{k}.png", plot=plot, cast=", ".join(f"Darstellerin {i}" for i in range(1, 9)),
               director=gap(k + 2, "Demo Regie"), genre="Krimi, Drama", releaseDate=date, release_date=date, releasedate=date,
               last_modified=added(k), rating=num(k, r), rating_5based=num(k, round(r / 2, 1)), backdrop_path=backdrop(host, k),
               youtube_trailer="", tmdb=str(80000 + k), episode_run_time="45", category_id=c)
    return {"seasons": seasons, "info": info, "episodes": eps}


def episode(host, sid, season, e):
    ep = {"id": f"{sid}{season}{e:02d}", "episode_num": e, "title": f"Folge {e}: " + PROGRAMS[(e + season) % len(PROGRAMS)],
          "container_extension": "mp4", "custom_sid": "", "added": added(e), "season": season, "direct_source": ""}
    if (season, e) == NO_INFO_EPISODE and not CLEAN:
        return ep  # Folge ganz ohne "info"
    secs = 2400 + e * 120
    # Folgen-Infos: Handlung (eine Zeile in der Liste) und Dauer; jede vierte Folge ohne Handlung.
    plot = (f"In Folge {e} spitzt sich die Lage zu: " + PROGRAMS[(e + season + 3) % len(PROGRAMS)]
            + " bringt alte Rechnungen wieder auf den Tisch.")
    ep["info"] = obj(tmdb_id=gap(e, str(900000 + sid * 100 + e)), releasedate=gap(e + 1, f"{2012 + season}-10-{e:02d}"),
                     plot=MISSING if e % 4 == 0 and not CLEAN else plot, duration_secs=num(e, secs),
                     duration=f"00:{secs // 60:02d}:00", movie_image=f"{host}/img/e{(e + season) % 6}.png",
                     video={} if e % 2 else [], audio={} if e % 2 else [], bitrate=num(e, 2500), rating=gap(e + 2, num(e, rating(e))))
    return ep


def api(host, action, q):
    # Zugang wie beim echten Anbieter prüfen: falsche Daten → auf jede Aktion nur {"user_info": {"auth": 0}} (statt Liste).
    if (q.get("username", ["demo"])[0], q.get("password", [PASSWORD])[0]) != ("demo", PASSWORD):
        return {"user_info": {"auth": 0}}
    if action is None:
        return login_info(host, q)
    if action == "get_live_categories":
        return categories(LIVE_CATS)
    if action == "get_live_streams":
        return live_streams(host)
    if action == "get_vod_categories":
        return categories(VOD_CATS)
    if action == "get_vod_streams":
        return vod_streams(host)
    if action == "get_series_categories":
        return categories(SER_CATS)
    if action == "get_series":
        return series_list(host)
    if action == "get_vod_info":
        return vod_info(host, int(q.get("vod_id", ["1000"])[0]) - 1000)
    if action == "get_series_info":
        return series_info(host, int(q.get("series_id", ["2000"])[0]))
    if action == "get_short_epg":
        return epg(q.get("stream_id", ["1"])[0])
    if action == "get_simple_data_table":
        return {"epg_listings": programme(q.get("stream_id", ["1"])[0])}
    return []


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def send_file(self, path, ctype):
        size = os.path.getsize(path)
        rng = re.match(r"bytes=(\d*)-(\d*)", self.headers.get("Range", ""))
        start, end = 0, size - 1
        if rng:
            if rng[1]: start = int(rng[1])
            if rng[2]: end = min(int(rng[2]), size - 1)
            self.send_response(206); self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        else:
            self.send_response(200)
        self.send_header("Content-Type", ctype); self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(end - start + 1)); self.end_headers()
        with open(path, "rb") as f:
            f.seek(start); left = end - start + 1
            try:
                while left > 0:
                    chunk = f.read(min(65536, left))
                    if not chunk: break
                    self.wfile.write(chunk); left -= len(chunk)
            except (BrokenPipeError, ConnectionResetError):
                pass

    def send_body(self, code, body, ctype):
        self.send_response(code); self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)

    def do_GET(self):
        u = urlparse(self.path); host = f"http://{self.headers.get('Host', f'localhost:{PORT}')}"
        if u.path.startswith(("/live/", "/movie/", "/series/", "/timeshift/")):  # /timeshift/: Sendung verpasst
            name, ctype = ("live.ts", "video/mp2t") if u.path.startswith(("/live/", "/timeshift/")) else ("vod.mp4", "video/mp4")
            path = os.path.join(HERE, name)
            if not os.path.exists(path):
                return self.send_body(404, b"Testvideo fehlt: ./make_videos.sh ausfuehren", "text/plain")
            return self.send_file(path, ctype)
        if u.path.startswith("/img/"):
            name = u.path[5:-4]
            if name == "missing" or not name[1:].isdigit():
                return self.send_body(404, b"", "text/plain")
            kind, idx = name[0], int(name[1:])
            if name not in _cache:
                if kind == "m": _cache[name] = poster(MOVIES[idx][0], 300, 450, idx)
                elif kind == "s": _cache[name] = poster(SERIES[idx][0], 300, 450, idx + 20)
                elif kind == "l": _cache[name] = logo(CHANNELS[idx][0], idx)
                else: _cache[name] = poster("", 480, 270, idx + 40)
            return self.send_body(200, _cache[name], "image/png")
        if u.path.endswith("player_api.php"):
            q = parse_qs(u.query)
            if DELAY and (q.get("action", [""])[0] or "").startswith("get_"):
                time.sleep(DELAY)  # langsamen Anbieter simulieren (Ladebildschirm prüfen)
            return self.send_body(200, json.dumps(api(host, q.get("action", [None])[0], q)).encode(), "application/json")
        self.send_body(404, b"", "text/plain")

    def log_message(self, *a):
        pass


# Aktionen mit Kennung: welche IDs --dump ablegt (je eine normale; Sonderfälle ergänzt der Abschnitt Eigenheiten).
DUMP_IDS = {
    "get_vod_info": [1000, 1001, 1002, 1003, VOD_INFO_EMPTY],
    "get_series_info": [2000, 2001, 2002, SERIES_NO_EPISODES_OBJ, SERIES_NO_EPISODES_LIST],
    "get_short_epg": [1, 6],  # Sender 6 ohne Programm
    "get_simple_data_table": [1],
}
ID_PARAM = {"get_vod_info": "vod_id", "get_series_info": "series_id", "get_short_epg": "stream_id", "get_simple_data_table": "stream_id"}
LIST_ACTIONS = ["get_live_categories", "get_live_streams", "get_vod_categories", "get_vod_streams", "get_series_categories", "get_series"]


def dump(directory, host="http://demo.local:8099"):
    """Alle Antworten mit fester Uhr als JSON-Dateien ablegen (für DemoServerResponsesTest); gibt die Dateinamen zurück."""
    global FIXED_NOW
    saved, FIXED_NOW = FIXED_NOW, DUMP_NOW
    try:
        os.makedirs(directory, exist_ok=True)
        files = {"login.json": api(host, None, {}),
                 "auth-failed.json": api(host, "get_live_categories", {"username": ["demo"], "password": ["falsch"]})}
        for action in LIST_ACTIONS:
            files[f"{action}.json"] = api(host, action, {})
        for action, ids in DUMP_IDS.items():
            for i in ids:
                files[f"{action}-{i}.json"] = api(host, action, {ID_PARAM[action]: [str(i)]})
        for name, body in files.items():
            with open(os.path.join(directory, name), "w", encoding="utf-8") as f:
                f.write(json.dumps(body, ensure_ascii=False, indent=1, sort_keys=True) + "\n")
        return sorted(files)
    finally:
        FIXED_NOW = saved


def main():
    global PORT, CLEAN, PASSWORD
    ap = argparse.ArgumentParser(description="Demo-Xtream-Server")
    ap.add_argument("port", nargs="?", type=int, default=8099)
    ap.add_argument("--clean", action="store_true", help="alle Felder gefüllt, keine Lücken (für Screenshots)")
    ap.add_argument("--dump", metavar="DIR", help="alle Antworten als JSON-Dateien ablegen und beenden")
    ap.add_argument("--password", default="demo", help="Passwort für Benutzer demo (Standard: demo)")
    args = ap.parse_args()
    PORT, CLEAN, PASSWORD = args.port, args.clean, args.password
    if args.dump:
        names = dump(args.dump)
        print(f"{len(names)} Antworten in {args.dump}")
        return
    serve()


def serve():
    if not all(os.path.exists(os.path.join(HERE, f)) for f in ("vod.mp4", "live.ts")):
        print("Hinweis: Testvideos fehlen – erst ./make_videos.sh ausführen, sonst schlägt die Wiedergabe fehl.")
    # Ein eigenes Passwort (--password) nicht ausgeben – nur das bekannte Standard-Passwort.
    password_hint = "demo" if PASSWORD == "demo" else "wie bei --password angegeben"
    print(f"Demo-Server läuft auf Port {PORT} (Benutzer demo / Passwort {password_hint}{', ohne Lücken' if CLEAN else ''})")
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()


if __name__ == "__main__":
    main()
