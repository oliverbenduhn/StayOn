"""Android shell samples at the Quick Settings boundary."""
import unittest
from unittest.mock import patch

from tile import wait_for_tile

TILE = "de.obxy.stayon/.StayOnTileService"
HEADER = f"  * ServiceRecord{{d6f968a u0 {TILE}}}\n"
BOUND = "      requested=true received=true hasBound=true doRebind=false\n"
OTHER = "  * ServiceRecord{1c3 u0 com.example/.Other}\n" + BOUND


class TileBinding(unittest.TestCase):
    @patch("time.sleep")
    def test_requires_two_consecutive_bindings_for_this_service(self, sleep):
        samples = iter([HEADER + OTHER, HEADER + BOUND, OTHER, HEADER + BOUND, HEADER + BOUND])
        calls = []

        def shell(*args):
            calls.append(args)
            return next(samples)

        wait_for_tile(shell, TILE)
        self.assertEqual(calls, [("dumpsys", "activity", "services", TILE)] * 5)

    @patch("time.sleep")
    def test_never_accepts_similar_name_or_another_service(self, sleep):
        dump = HEADER.replace(TILE, TILE + "Extra") + BOUND + HEADER + OTHER
        with self.assertRaisesRegex(SystemExit, "did not bind"):
            wait_for_tile(lambda *args: dump, TILE)


if __name__ == "__main__":
    unittest.main()
