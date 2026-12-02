"""Tests für den Demo-Server: feste Antworten (--dump) und die eingebauten Eigenheiten echter Anbieter."""
import os, sys, tempfile, unittest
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


if __name__ == "__main__":
    unittest.main()
