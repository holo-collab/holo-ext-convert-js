"""Checks of the format checkers themselves (no module needed): good answers pass, each kind of mistake is named.
Run: python3 -m unittest discover -s tests/contract"""
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", ".."))
from holoconv import contract as c  # noqa: E402

GOOD_FILTERS = [
    {"type": "header", "name": "Note"}, {"type": "separator"},
    {"type": "text", "name": "Author", "state": ""},
    {"type": "checkbox", "name": "Safe", "state": False},
    {"type": "tristate", "name": "Action", "state": 2},
    {"type": "select", "name": "Status", "values": ["Any", "Ongoing"], "state": 1},
    {"type": "sort", "name": "Order", "values": ["Title", "Date"], "index": None, "ascending": True},
    {"type": "group", "name": "Genres", "filters": [{"type": "tristate", "name": "Drama", "state": 0}]},
]
GOOD_ROWS = [
    {"kind": "group", "key": "", "title": "Images", "summary": "", "enabled": True, "value": None, "entries": [], "values": []},
    {"kind": "info", "key": "", "title": "About", "summary": "x", "enabled": True, "value": None, "entries": [], "values": []},
    {"kind": "switch", "key": "a", "title": "A", "summary": "", "enabled": True, "value": True, "entries": [], "values": []},
    {"kind": "list", "key": "b", "title": "B", "summary": "", "enabled": True, "value": "x", "entries": ["X", "Y"], "values": ["x", "y"]},
    {"kind": "multi", "key": "c", "title": "C", "summary": "", "enabled": False, "value": ["x"], "entries": ["X", "Y"], "values": ["x", "y"]},
    {"kind": "text", "key": "d", "title": "D", "summary": "", "enabled": True, "value": "hi", "entries": [], "values": []},
]


def line(v):
    return json.dumps(v, separators=(",", ":")) + "\n"


class Filters(unittest.TestCase):
    def test_good(self):
        self.assertEqual(c.validate_filters(line(GOOD_FILTERS)), [])
        self.assertEqual(c.validate_filters("[]\n"), [])

    def test_bad(self):
        def bad(i, patch, word):
            f = json.loads(json.dumps(GOOD_FILTERS))
            f[i].update(patch)
            p = c.validate_filters(line(f))
            self.assertTrue(p and word in p[0], (patch, p))
        bad(3, {"state": 1}, "true or false")
        bad(4, {"state": 3}, "0, 1 or 2")
        bad(4, {"state": True}, "0, 1 or 2")
        bad(5, {"state": 9}, "outside")
        bad(6, {"index": "1"}, "index or null")
        bad(7, {"filters": [{"type": "nope"}]}, "unknown type")
        bad(2, {"state": None}, "string")
        self.assertTrue(c.validate_filters("not json"))
        self.assertTrue(c.validate_filters('{"a":1}'))
        self.assertTrue(c.validate_filters("[]\n[]\n"))
        self.assertTrue(c.validate_filters("Genre\nSort\n"))     # the old names-only answer is not the contract


class Settings(unittest.TestCase):
    def test_good(self):
        self.assertEqual(c.validate_settings(line(GOOD_ROWS)), [])

    def test_bad(self):
        def bad(i, patch, word):
            r = json.loads(json.dumps(GOOD_ROWS))
            r[i].update(patch)
            p = c.validate_settings(line(r))
            self.assertTrue(p and word in p[0], (patch, p))
        bad(2, {"value": "yes"}, "true or false")
        bad(3, {"value": "z"}, "not one of")
        bad(3, {"values": ["x"]}, "entries")
        r = json.loads(json.dumps(GOOD_ROWS)); r[3].update(value="1", entries=[], values=[])      # entries filled from the network later
        self.assertEqual(c.validate_settings(line(r)), [])
        bad(4, {"value": "x"}, "list of strings")
        bad(5, {"value": 3}, "string")
        bad(0, {"kind": "slider"}, "unknown kind")
        bad(2, {"enabled": "true"}, "enabled")
        r = json.loads(json.dumps(GOOD_ROWS))
        r[2]["key"] = "b"
        self.assertTrue(any("twice" in x for x in c.validate_settings(line(r))))


class Others(unittest.TestCase):
    def test_feed(self):
        self.assertEqual(c.validate_feed("hasNextPage\ttrue\n/a\tT\thttp://x\n"), [])
        self.assertTrue(c.validate_feed("/a\tT\thttp://x\n"))
        self.assertTrue(c.validate_feed("hasNextPage\tfalse\n/a\tT\n"))

    def test_sources(self):
        self.assertEqual(c.validate_sources("1\ten\tN\ttrue\thttp://x\n"), [])
        self.assertEqual(c.validate_sources("1\ten\tN\ttrue\thttp://x\ttrue\n"), [])
        self.assertEqual(c.validate_sources("1\ten\tN\ttrue\thttp://x\tfalse\tanime\n"), [])
        self.assertTrue(c.validate_sources("1\ten\tN\ttrue\thttp://x\tmaybe\n"))

    def test_mutate(self):
        m, what = c.mutate_filters(GOOD_FILTERS)
        self.assertIn("tristate Action", what)         # the first tri-state, then the select (moved off its default)
        self.assertIn("select Status -> Any", what)
        self.assertEqual(m[4]["state"], 1)
        self.assertEqual(m[5]["state"], 0)
        self.assertEqual(GOOD_FILTERS[7]["filters"][0]["state"], 0)
        m, what = c.mutate_filters([{"type": "text", "name": "A", "state": ""}])
        self.assertEqual(m[0]["state"], "holo")
        self.assertIsNone(c.mutate_filters([{"type": "header", "name": "x"}])[1])

    def test_new_value(self):
        self.assertEqual(c.new_value(GOOD_ROWS[2]), False)
        self.assertEqual(c.new_value(GOOD_ROWS[3]), "y")
        self.assertEqual(c.new_value(GOOD_ROWS[4]), [])
        self.assertEqual(c.new_value(GOOD_ROWS[5]), "hix")
        self.assertIsNone(c.new_value(GOOD_ROWS[0]))


VIDEO = {"token": "v|abc", "title": "720p", "url": "https://cdn.example/a.mp4", "preferred": True,
         "headers": {"Referer": "https://x/"}, "subtitles": [{"url": "https://x/a.vtt", "lang": "en"}], "audio": [], "detail": ""}


class Anime(unittest.TestCase):
    def test_details(self):
        good = "title\tT\nauthor\t\nartist\t\nstatus\t1\ngenre\ta, b\nthumbnail\thttp://x\ndescription\td\n"
        self.assertEqual(c.validate_details(good), [])
        self.assertTrue(c.validate_details(good.replace("status\t1", "status\t9")))
        self.assertTrue(c.validate_details("title\tT\n"))

    def test_episodes(self):
        self.assertEqual(c.validate_episodes("/e/1\tEpisode 1\t1.0\t0\t\n/e/2\tEpisode 2\t2.0\t1700000000000\tg\n"), [])
        self.assertTrue(c.validate_episodes("/e/1\tEpisode 1\tone\t0\t\n"))
        self.assertTrue(c.validate_episodes("/e/1\tEpisode 1\t1.0\t2024-01-01\t\n"))
        self.assertTrue(c.validate_episodes("/e/1\tEpisode 1\t1.0\t0\n"))

    def test_videos(self):
        good = [{"name": "Direct", "token": "h|0", "lazy": False, "videos": [VIDEO]}, {"name": "Backup", "token": "h|1", "lazy": True, "videos": []}]
        self.assertEqual(c.validate_videos(line(good)), [])
        self.assertEqual(c.validate_videos("[]\n"), [])
        bad = json.loads(json.dumps(good)); bad[1]["videos"] = [VIDEO]
        self.assertTrue(any("lazy" in x for x in c.validate_videos(line(bad))))
        bad = json.loads(json.dumps(good)); bad[0]["videos"][0]["url"] = "ftp://x"
        self.assertTrue(any("http" in x for x in c.validate_videos(line(bad))))
        bad = json.loads(json.dumps(good)); bad[0]["videos"][0]["token"] = "s12|x"
        self.assertTrue(any("prefix" in x for x in c.validate_videos(line(bad))))
        bad = json.loads(json.dumps(good)); bad[0]["videos"][0]["headers"] = {"a": 1}
        self.assertTrue(c.validate_videos(line(bad)))

    def test_hoster_and_resolve(self):
        self.assertEqual(c.validate_video_list(line([VIDEO])), [])
        self.assertEqual(c.validate_resolved(line(VIDEO)), [])
        empty = dict(VIDEO, url="")
        self.assertTrue(c.validate_resolved(line(empty)))
        self.assertEqual(c.validate_video_list(line([empty])), [])      # an unresolved video is fine in a list

    def test_needed_host_calls_are_named(self):
        self.assertEqual(c.host_call_needed("js_eval is not available: the app does not run scripts for modules yet"), "js_eval")
        self.assertEqual(c.host_call_needed("web view is not available: the app does not provide one for modules yet"), "webview")
        self.assertIsNone(c.host_call_needed("HTTP error 403"))
        self.assertIsNone(c.host_call_needed(None))

    def test_probe_media(self):
        import http.server, threading
        seen = {}

        class H(http.server.BaseHTTPRequestHandler):
            def log_message(self, *a): pass

            def do_GET(self):
                seen[self.path] = dict(self.headers)
                if self.path == "/a.m3u8":
                    body, ctype = b"#EXTM3U\n#EXT-X-VERSION:3\n", "application/vnd.apple.mpegurl"
                elif self.path == "/b.mp4":
                    body, ctype = b"\x00\x00\x00\x18ftypmp42" + b"\x00" * 40, "video/mp4"
                else:
                    body, ctype = b"<html>nope</html>", "text/html"
                self.send_response(200)
                self.send_header("Content-Type", ctype)
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

        srv = http.server.HTTPServer(("127.0.0.1", 0), H)
        threading.Thread(target=srv.serve_forever, daemon=True).start()
        base = f"http://127.0.0.1:{srv.server_address[1]}"
        try:
            hls = c.probe_media(base + "/a.m3u8", {"referer": "https://x/"})
            self.assertTrue(hls["playable"], hls)
            self.assertEqual(hls["kind"], "hls")
            mp4 = c.probe_media(base + "/b.mp4", {})
            self.assertTrue(mp4["playable"], mp4)
            self.assertEqual(mp4["kind"], "file")
            html = c.probe_media(base + "/c", {})
            self.assertFalse(html["playable"], html)
            self.assertEqual({k.lower(): v for k, v in seen["/a.m3u8"].items()}.get("referer"), "https://x/")       # the video's own headers are sent
            self.assertTrue({k.lower(): v for k, v in seen["/b.mp4"].items()}.get("range", "").startswith("bytes=0-"))  # a file is asked for its first bytes only
            self.assertFalse(c.probe_media("http://127.0.0.1:9/none", {})["playable"])
        finally:
            srv.shutdown()

    def test_pages(self):
        self.assertEqual(c.validate_pages("0\t/p/1\thttps://x/1.jpg\n1\t/p/1\t\n"), [])
        self.assertTrue(c.validate_pages(""))
        self.assertTrue(c.validate_pages("0\t/p/1\n"))
        self.assertTrue(c.validate_pages("a\t/p/1\thttps://x/1.jpg\n"))

    def test_cover(self):
        good = "url\thttps://x.test/c.jpg\nheader\tReferer\thttps://x.test/\nheader\tUser-Agent\tUA\n"
        self.assertEqual(c.validate_cover(good), [])
        self.assertEqual(c.validate_cover(good + "intercept\ttrue\n"), [])
        self.assertTrue(c.validate_cover(""))
        self.assertTrue(c.validate_cover("url\tftp://x\n"))
        self.assertTrue(c.validate_cover("url\thttps://x/\nheader\tReferer\n"))
        self.assertTrue(c.validate_cover("url\thttps://x/\nintercept\tmaybe\n"))
        self.assertTrue(c.validate_cover("url\thttps://x/\nbogus\ta\tb\n"))

    def test_one_preferred(self):
        a, b = dict(VIDEO, preferred=False), dict(VIDEO, preferred=False)
        srv = lambda vs: [{"name": "D", "token": "h|0", "lazy": False, "videos": vs}]
        self.assertTrue(any("preferred" in x for x in c.validate_videos(line(srv([a, b])))))
        self.assertEqual(c.validate_videos(line(srv([a, dict(b, preferred=True)]))), [])
        self.assertEqual(c.validate_videos(line([{"name": "L", "token": "h|1", "lazy": True, "videos": []}])), [])
        self.assertTrue(any("preferred" in x for x in c.validate_video_list(line([a, b]))))
        self.assertEqual(c.validate_video_list(line([a, dict(b, preferred=True)])), [])

    def test_header_names_not_repeated(self):
        bad = dict(VIDEO, headers={"Referer": "a", "referer": "b"})
        self.assertTrue(any("header" in x for x in c.validate_video_list(line([bad]))))


if __name__ == "__main__":
    unittest.main()
