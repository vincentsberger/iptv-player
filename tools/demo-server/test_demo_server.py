"""Tests für den Demo-Server: feste Antworten (--dump) und die eingebauten Eigenheiten echter Anbieter."""
import glob, json, os, re, sys, tempfile, unittest
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import demo_server  # noqa: E402


class DumpTest(unittest.TestCase):
    def test_dump_is_deterministic(self):
        with tempfile.TemporaryDirectory() as a, tempfile.TemporaryDirectory() as b:
            names = demo_server.dump(a)
            demo_server.dump(b)
            self.assertIn("login.json", names)
            self.assertIn("get_series.json", names)
            for n in names:
                self.assertEqual(Path(a, n).read_bytes(), Path(b, n).read_bytes(), n)


class AuthTest(unittest.TestCase):
    def test_wrong_password_is_rejected(self):
        wrong = {"username": ["demo"], "password": ["falsch"]}
        self.assertEqual(demo_server.api("http://h", "get_live_streams", wrong), {"user_info": {"auth": 0}})
        self.assertEqual(demo_server.api("http://h", None, wrong), {"user_info": {"auth": 0}})
        self.assertEqual(demo_server.api("http://h", None, {"username": ["demo"], "password": ["demo"]})["user_info"]["auth"], 1)

    def test_dump_has_auth_failed_response(self):
        with tempfile.TemporaryDirectory() as d:
            self.assertIn("auth-failed.json", demo_server.dump(d))
            self.assertEqual(json.loads(Path(d, "auth-failed.json").read_text()), {"user_info": {"auth": 0}})


# Felder je Aktion laut Spec (Abschnitt „Demo-Server – Felder“) – jedes kommt in mindestens einem Eintrag vor.
LIVE_FIELDS = {"num", "name", "stream_type", "stream_id", "stream_icon", "epg_channel_id", "added", "is_adult", "category_id",
               "category_ids", "custom_sid", "tv_archive", "direct_source", "tv_archive_duration"}
SPEC_FIELDS = {
    "get_live_categories.json": {"category_id", "category_name", "parent_id"},
    "get_vod_categories.json": {"category_id", "category_name", "parent_id"},
    "get_series_categories.json": {"category_id", "category_name", "parent_id"},
    "get_live_streams.json": LIVE_FIELDS,
    "get_vod_streams.json": (LIVE_FIELDS - {"epg_channel_id", "tv_archive", "tv_archive_duration"})
    | {"rating", "rating_5based", "tmdb", "trailer", "container_extension"},
    "get_series.json": {"num", "name", "series_id", "cover", "plot", "cast", "director", "genre", "releaseDate", "release_date",
                        "last_modified", "rating", "rating_5based", "backdrop_path", "youtube_trailer", "tmdb", "episode_run_time",
                        "category_id", "category_ids"},
}
USER_INFO = {"username", "password", "message", "auth", "status", "exp_date", "is_trial", "active_cons", "created_at",
             "max_connections", "allowed_output_formats"}
SERVER_INFO = {"url", "port", "https_port", "server_protocol", "rtmp_port", "timezone", "timestamp_now", "time_now"}
VOD_INFO = {"tmdb_id", "name", "o_name", "cover_big", "movie_image", "releasedate", "youtube_trailer", "director", "actors", "cast",
            "description", "plot", "age", "mpaa_rating", "country", "genre", "backdrop_path", "duration_secs", "duration", "video",
            "audio", "bitrate", "rating"}
MOVIE_DATA = {"stream_id", "name", "added", "category_id", "category_ids", "container_extension", "custom_sid", "direct_source"}
SEASON = {"air_date", "episode_count", "id", "name", "overview", "season_number", "cover", "cover_big"}
EPISODE = {"id", "episode_num", "title", "container_extension", "custom_sid", "added", "season", "direct_source", "info"}
EPISODE_INFO = {"tmdb_id", "releasedate", "plot", "duration_secs", "duration", "movie_image", "video", "audio", "bitrate", "rating"}
EPG = {"id", "epg_id", "title", "lang", "start", "end", "description", "channel_id", "start_timestamp", "stop_timestamp", "has_archive"}
MISSING_MARK = object()


class Dumped(unittest.TestCase):
    clean = False

    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        demo_server.CLEAN = cls.clean
        try:
            demo_server.dump(cls.tmp.name)
        finally:
            demo_server.CLEAN = False

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def load(self, name):
        return json.loads(Path(self.tmp.name, name).read_text(encoding="utf-8"))

    def files(self, pattern):
        return sorted(os.path.basename(f) for f in glob.glob(os.path.join(self.tmp.name, pattern)))

    def episodes(self):
        out = []
        for f in self.files("get_series_info-*.json"):
            eps = self.load(f)["episodes"]
            for season in (eps.values() if isinstance(eps, dict) else []):
                out += season
        return out


class FieldsTest(Dumped):
    def seen(self, entries):
        return set().union(*(e.keys() for e in entries))

    def test_all_spec_fields_present_somewhere(self):
        for name, fields in SPEC_FIELDS.items():
            self.assertLessEqual(fields, self.seen(self.load(name)), name)
        login = self.load("login.json")
        self.assertLessEqual(USER_INFO, set(login["user_info"]))
        self.assertLessEqual(SERVER_INFO, set(login["server_info"]))
        infos = [self.load(f) for f in self.files("get_vod_info-*.json")]
        self.assertLessEqual(VOD_INFO, self.seen([i["info"] for i in infos if isinstance(i["info"], dict)]))
        self.assertLessEqual(MOVIE_DATA, self.seen([i["movie_data"] for i in infos]))
        series = [self.load(f) for f in self.files("get_series_info-*.json")]
        self.assertLessEqual(SEASON, self.seen([s for i in series for s in i["seasons"]]))
        self.assertLessEqual(SPEC_FIELDS["get_series.json"] - {"series_id", "num", "category_id", "category_ids", "last_modified"},
                             self.seen([i["info"] for i in series if "info" in i]))
        self.assertLessEqual(EPISODE, self.seen(self.episodes()))
        self.assertLessEqual(EPISODE_INFO, self.seen([e["info"] for e in self.episodes() if "info" in e]))
        listings = [p for f in self.files("get_s*_e*-*.json") for p in self.load(f)["epg_listings"]]
        self.assertLessEqual(EPG, self.seen(listings))
        self.assertIn("now_playing", self.seen(self.load("get_short_epg-1.json")["epg_listings"]))


class QuirksTest(Dumped):
    def test_rating_in_every_form(self):
        ratings = [v.get("rating", MISSING_MARK) for v in self.load("get_vod_streams.json")]
        self.assertTrue(any(isinstance(r, str) and "." in r for r in ratings))
        self.assertTrue(any(isinstance(r, (int, float)) and not isinstance(r, bool) for r in ratings))
        self.assertTrue(any(isinstance(r, str) and "," in r for r in ratings))
        self.assertIn("", ratings)
        self.assertIn(None, ratings)
        self.assertIn(MISSING_MARK, ratings)
        self.assertIn("0", ratings)

    def test_backdrop_and_category_ids_vary(self):
        series = self.load("get_series.json")
        backdrops = [s.get("backdrop_path") for s in series]
        self.assertTrue(any(isinstance(b, list) and b for b in backdrops))
        self.assertTrue(any(isinstance(b, str) and b for b in backdrops))
        self.assertIn([], backdrops)
        self.assertTrue(any("category_ids" not in s for s in series))

    def test_special_entries(self):
        self.assertEqual(self.load(f"get_vod_info-{demo_server.VOD_INFO_EMPTY}.json")["info"], [])
        self.assertEqual(self.load(f"get_series_info-{demo_server.SERIES_NO_EPISODES_OBJ}.json")["episodes"], {})
        self.assertEqual(self.load(f"get_series_info-{demo_server.SERIES_NO_EPISODES_LIST}.json")["episodes"], [])
        live = self.load("get_live_streams.json")
        self.assertTrue(any(not c.get("epg_channel_id") for c in live))
        self.assertTrue(any(c["category_id"] == demo_server.ORPHAN_CATEGORY for c in live))
        self.assertTrue(any(m["category_id"] == demo_server.ORPHAN_CATEGORY for m in self.load("get_vod_streams.json")))
        cats = {c["category_id"] for c in self.load("get_live_categories.json")}
        self.assertIn(demo_server.EMPTY_LIVE_CAT, cats)
        self.assertNotIn(demo_server.EMPTY_LIVE_CAT, {c["category_id"] for c in live})
        self.assertIn(demo_server.EMPTY_VOD_CAT, {c["category_id"] for c in self.load("get_vod_categories.json")})
        self.assertNotIn(demo_server.EMPTY_VOD_CAT, {m["category_id"] for m in self.load("get_vod_streams.json")})
        self.assertTrue(any(re.search("[\U0001F300-\U0001FAFF]", c["name"]) for c in live))  # Emoji im Namen
        self.assertTrue(any("info" not in e for e in self.episodes()))

    def test_empty_values_in_three_forms(self):
        added = [v.get("added", MISSING_MARK) for v in self.load("get_vod_streams.json")]
        self.assertIn("", added)
        self.assertIn(None, added)
        self.assertIn(MISSING_MARK, added)


class CleanTest(Dumped):
    clean = True

    def test_clean_has_no_gaps(self):
        for name, fields in SPEC_FIELDS.items():
            for e in self.load(name):
                self.assertLessEqual(fields, set(e), name)
                self.assertNotIn(None, e.values(), name)
        for v in self.load("get_vod_streams.json"):
            self.assertIsInstance(v["rating"], float)
            self.assertNotEqual(v["added"], "")
        for f in self.files("get_series_info-*.json"):
            self.assertTrue(self.load(f)["episodes"], f)
        for f in self.files("get_vod_info-*.json"):
            self.assertIsInstance(self.load(f)["info"], dict, f)


if __name__ == "__main__":
    unittest.main()
