"""Run with python3 tools/blender/move_lab/test_record.py."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import record


class CaptureTest(unittest.TestCase):
    def setUp(self):
        self.pairs = ["blastoise-surf", "dragonite-hyperbeam"]
        self.log = ""
        for pair in self.pairs:
            path = record.ROOT / "evidence/move-lab" / f"{pair}.json"
            events = json.loads(path.read_text())["events"]
            self.log += f"FLAME scene {pair}\n" + "\n".join(events) + "\n"
        self.log += "FLAME finished\n"

    def test_disposable_traces(self):
        record.validate(self.log, self.pairs)  # Surf has no contact trace.
        for original, replacement in [
            ("move=surf", "move=waterfall"),
            ("phase=FIRE hyperbeam", "phase=FIRE thunder"),
            ("event=FIRE", "event=REST"),
            ("phase=DONE fim", "phase=DONE cancelado"),
            ("FLAME finished", ""),
        ]:
            with self.subTest(original=original), self.assertRaises(RuntimeError):
                record.validate(self.log.replace(original, replacement, 1), self.pairs)

    def test_approach_before_begin(self):
        log = self.log.replace("event=begin", "event=approach age=0 phase=APPROACH\nFieldLab " +
                               self.log.split("FieldLab ")[1].split()[0] + " event=begin", 1)
        record.validate(log, self.pairs)
        with self.assertRaises(RuntimeError):
            record.validate(log.replace("move=surf", "move=waterfall"), self.pairs)

    def test_missing_frame(self):
        with tempfile.TemporaryDirectory() as tmp, self.assertRaisesRegex(RuntimeError, "Missing frame"):
            record.encode(Path(tmp), self.pairs[0], Path(tmp))

    def test_isolated_failure(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(record, "LEDGER", Path(tmp) / "reviews.json"), \
                patch.object(record, "encode") as encode:
            bad, good = self.pairs
            errors = record.collect(Path(tmp), {}, self.pairs, "abc", self.log.replace("move=surf", "move=waterfall"))
            self.assertEqual(len(errors), 1)
            reviews = json.loads(record.LEDGER.read_text())
            self.assertEqual(reviews[bad][0]["status"], "redo")
            self.assertEqual(reviews[good][0]["status"], "pending")
            encode.assert_called_once_with(Path(tmp) / "run/screenshots", good, Path(tmp))

    def test_overload_before_last_shot_only_skips_affected_pair(self):
        first, second = self.pairs
        marker = f"Can't keep up! Running 6329ms behind\nFLAME_SHOT flame_{first}_120.png\n"
        with tempfile.TemporaryDirectory() as tmp, patch.object(record, "LEDGER", Path(tmp) / "reviews.json"), \
                patch.object(record, "encode"):
            reviews = {}
            late = self.log.replace("event=end ", marker + "event=end ", 1)
            errors = record.collect(Path(tmp), reviews, self.pairs, "abc", late)
            self.assertEqual(errors, [f"{first}: server stalled before recovery"])
            self.assertEqual(list(reviews), [second])
            recovered = self.log.replace("FLAME scene " + second, marker + "FLAME scene " + second)
            self.assertEqual(record.collect(Path(tmp), {}, self.pairs, "abc", recovered), [])

    def test_machine_failure(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(record, "LEDGER", Path(tmp) / "reviews.json"):
            reviews = {}
            for log in ("startup failed", self.log.split("FieldLab")[0]):
                record.collect(Path(tmp), reviews, self.pairs, "abc", log, interrupted=True)
                self.assertEqual(reviews, {})
            with patch.object(record, "encode", side_effect=[OSError("disk full"), None]):
                record.collect(Path(tmp), reviews, self.pairs, "abc", self.log)
            self.assertEqual(list(reviews), [self.pairs[1]])
            with patch.object(record, "encode"):
                reviews = {}
                record.collect(Path(tmp), reviews, self.pairs, "abc", self.log.split("FLAME finished")[0], True)
                self.assertEqual(list(reviews), [self.pairs[0]])

    def test_review_limits(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(record, "LEDGER", Path(tmp) / "reviews.json"):
            with self.assertRaises(ValueError):
                record.check_queue(self.pairs * 3, {})
            for pair, (start, budget) in {**record.RETAKES, "articuno-blizzard": (0, 3)}.items():
                reviews = {pair: [{"status": "approved"}] * start}
                for i in range(budget):
                    record.check_queue([pair], reviews)
                    record.save_attempt(reviews, pair, "abc", "off screen")
                    self.assertEqual(reviews[pair][-1]["status"], "blocked" if i+1 == budget else "redo")
                with self.assertRaises(RuntimeError):
                    record.check_queue([pair], reviews)
            self.assertFalse(record.eligible("articuno-blizzard", {"articuno-blizzard": [{"status": "pending"}]}))

    def test_projection(self):
        box = dict(height=1, width=.9)
        small = record.camera("eevee", "quickattack", box, .3, "dash")
        large = record.camera("gyarados", "hydropump", box, 6.5, "beam")
        sky = record.camera("zapdos", "thunder", box, 1.6, "bolt")
        self.assertLess(small[2], large[2])
        self.assertGreater(sky[1], large[1])
        self.assertGreater(record.frame_count("dragonite-dracometeor"), 160)


if __name__ == "__main__":
    unittest.main()
