import io
import json
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from zipfile import ZipFile

from check_clips import inspect_clip, main


def clip(keys, channel="rotation"):
    track = {str(t): [x, 0, 0] for t, x in keys}
    return {"animation_length": 1, "bones": {"body": {channel: track}}}


class ClipChecks(unittest.TestCase):
    def test_sparse_keys_and_exact_threshold(self):
        for t in (0.1, 0.5):
            _, errors = inspect_clip(clip([(0, 0), (t, 180), (1, 0)]), True)
            self.assertEqual([], errors)

    def test_mismatched_endpoints(self):
        for channel in ("rotation", "position", "scale"):
            _, errors = inspect_clip(clip([(0, 1), (1, 2)], channel), True)
            self.assertIn("body." + channel, errors[0])

    def test_hit_only_exempts_the_snap(self):
        motion = clip([(0, 0), (0.45, 0), (0.5, 120), (0.8, 120), (0.85, 0), (1, 0)])
        _, errors = inspect_clip(motion, True, hits=[0.5])
        self.assertEqual(1, len(errors))
        self.assertIn("0.85s", errors[0])

    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.folder = self.root / "src/main/resources/assets/companions/bedrock/animations"
        self.folder.mkdir(parents=True)

    def write(self, group, actions):
        path = self.folder / f"companions_{group}.animation.json"
        clips = {f"animation.companions_{group}.{name}": data for name, data in actions.items()}
        path.write_text(json.dumps({"animations": clips}))
        return path

    def run_tool(self, expected):
        with redirect_stdout(io.StringIO()) as out, redirect_stderr(io.StringIO()) as err:
            self.assertEqual(expected, main(self.root), err.getvalue())
        return out.getvalue(), err.getvalue()

    def test_generator_timing_and_habit_in_separate_files(self):
        motion = clip([(0, 0), (0.45, 0), (0.5, 100), (1, 0)])
        script = self.root / "tools/blender/strike_example_punch.py"
        script.parent.mkdir(parents=True)
        script.write_text("import bpy\nIMPACT = 0.5\n")
        self.write("example", {"punch": motion, "hold": clip([(0, 0), (1, 20)])})
        self.run_tool(0)
        self.write("habit_example", {"habit": motion})
        _, errors = self.run_tool(1)
        self.assertIn("habit_example.habit", errors)
        self.assertNotIn("punch", errors)

    def test_jar_optional_and_variant_specific(self):
        path = self.write("habit_example", {"habit": clip([(0, 0), (1, 0)])})
        original = path.read_bytes()
        self.run_tool(0)
        script = self.root / "tools/blender/habit_example.py"
        script.parent.mkdir(parents=True)
        script.write_text('Pokemon(JAR, "0001_example", model="example_male")')
        jar = self.root / "local/cobblemon.jar"
        jar.parent.mkdir()
        with ZipFile(jar, "w") as archive:
            for variant, bone in (("male", "chest"), ("female", "body")):
                geo = {"minecraft:geometry": [{"bones": [{"name": bone}]}]}
                archive.writestr(f"assets/cobblemon/bedrock/pokemon/models/0001_example/example_{variant}.geo.json",
                                 json.dumps(geo))
        _, errors = self.run_tool(1)
        self.assertIn("body absent", errors)
        self.assertEqual(original, path.read_bytes())

    def test_reports_only_thirty_weakest_in_order(self):
        self.write("example", {f"move{i}": clip([(0, 0), (0.5, i), (1, 0)], "position")
                               for i in reversed(range(32))})
        output, _ = self.run_tool(0)
        self.assertEqual([f"move{i}" for i in range(30)],
                         [line.split(".")[-1] for line in output.splitlines() if "animation." in line])
