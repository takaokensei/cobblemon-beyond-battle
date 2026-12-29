import os
import pathlib
import shutil
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
HARNESS = ROOT / "tools" / "scene-harness"
EXAMPLES = HARNESS / "examples"


def find_gson():
    direct = ROOT / "local" / "gson-2.10.1.jar"
    if direct.is_file():
        return direct
    matches = sorted((pathlib.Path.home() / ".gradle" / "caches").rglob("gson-*.jar"))
    if matches:
        return matches[-1]
    raise unittest.SkipTest("No local Gson JAR available to compile SceneSpec.java")


class SceneSpecTest(unittest.TestCase):
    def setUp(self):
        self.gson = find_gson()
        self.tmp = pathlib.Path(tempfile.mkdtemp(prefix="companions-scene-spec-"))
        self.addCleanup(shutil.rmtree, self.tmp, True)

        driver = self.tmp / "Driver.java"
        driver.write_text(
            """
            import dev.companions.check.SceneSpec;
            import java.nio.file.Path;
            public class Driver {
                public static void main(String[] args) throws Exception {
                    if (args[0].equals("load")) {
                        var suite = SceneSpec.load(Path.of(args[1]));
                        System.out.println(suite.name() + ":" + suite.scenes().size());
                    } else if (args[0].equals("rel")) {
                        System.out.println(SceneSpec.formatRelative("fill {-3 0 6} {1.5 0.1 6.0}", 10.5, 64.0, 20.5));
                    } else if (args[0].equals("bad")) {
                        SceneSpec.parse(args[1]);
                    }
                }
            }
            """,
            encoding="utf-8",
        )
        subprocess.run(
            ["javac", "-encoding", "UTF-8", "-cp", str(self.gson), "-d", str(self.tmp),
             str(HARNESS / "SceneSpec.java"), str(driver)],
            check=True,
            capture_output=True,
            text=True,
        )
        self.cp = os.pathsep.join((str(self.tmp), str(self.gson)))

    def _run_driver(self, *args):
        return subprocess.run(
            ["java", "-cp", self.cp, "Driver", *args],
            capture_output=True,
            text=True,
        )

    def test_shipped_examples_parse(self):
        for expected, name in (("ghost:3", "ghost.json"), ("fairy:5", "fairy.json")):
            res = self._run_driver("load", str(EXAMPLES / name))
            self.assertEqual(res.returncode, 0, res.stderr)
            self.assertEqual(res.stdout.strip(), expected)

    def test_relative_coord_formatting(self):
        res = self._run_driver("rel")
        self.assertEqual(res.returncode, 0, res.stderr)
        self.assertEqual(res.stdout.strip(), "fill 7 64 26 11.50 64.10 26.00")

    def test_invalid_specs_rejected(self):
        bad_specs = [
            '{"suite":"x","partner":"gengar","scenes":[]}',
            '{"suite":"x","scenes":[{"name":"s","aim":[0,0,1],"expect":"block {0 0 1} air"}]}',
            '{"suite":"x","partner":"gengar","scenes":[{"name":"s","aim":[0,0],"expect":"block {0 0 1} air"}]}',
            '{"suite":"x","partner":"gengar","scenes":[{"name":"s","aim":[0,0,1],"beforeTick":90,"actionTick":80,"expect":"block {0 0 1} air"}]}',
        ]
        for raw in bad_specs:
            res = self._run_driver("bad", raw)
            self.assertNotEqual(res.returncode, 0, f"Expected failure for {raw}")


if __name__ == "__main__":
    unittest.main()
