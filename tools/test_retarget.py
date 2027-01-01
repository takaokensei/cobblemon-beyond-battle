"""Standard-library checks for the offline Surf runner."""
import json
import unittest
from pathlib import Path

from blender.retarget.cohort import DOC, JAR, digest
from blender.retarget.motion import decision, match, vector


class SurfRetargetTest(unittest.TestCase):
    def test_split(self):
        rows = json.loads((DOC/"cohort.json").read_text())["rows"]
        self.assertEqual(len({r["folder"] for r in rows}),20)
        self.assertEqual(sum(r["split"]=="test" for r in rows),6)
        self.assertEqual({r["family"] for r in rows if r["split"]=="test"},
                         {r["family"] for r in rows if r["split"]=="dev"})

    @unittest.skipUnless(JAR.exists(),"run prepare first")
    def test_no_overrides_and_pinned_identity(self):
        manifest = json.loads((DOC/"cohort.json").read_text())
        self.assertEqual(manifest["jar"],digest(JAR.read_bytes()))
        self.assertFalse(set(manifest["controls"]) & {r["folder"].split("_")[1] for r in manifest["rows"]})

    def test_between_keys(self):
        channel = {"0":[0,0,1],"0.05":{"pre":[4,2,1],"post":[6,2,1]}}
        identity = lambda x,t: x
        self.assertEqual(vector(channel,.025,identity),(2,1,1))
        self.assertEqual(vector(channel,.05,identity),(6,2,1))

    def test_sparse(self):
        frames = [dict(body=(t/9,),head=(t/12,)) for t in range(9)]
        src = {k:[f[k] for f in frames] for k in frames[0]}
        self.assertEqual(match(src,[("idle",["body"],frames)])["gain"],0)
        self.assertEqual(match(src,[("idle",list(src),frames[:1]*9)])["gain"],0)
        self.assertEqual(match(src,[("reverse",list(src),frames[::-1])])["gain"],0)
        self.assertGreater(match(src,[("cry",list(src),frames)])["gain"],0)

    def test_negative_controls(self):
        clean = dict(slip=None,sink=0,overlap=0,jump=2,launch=8,swing=18)
        self.assertEqual(decision(clean),[])
        for field,value in dict(slip=.05,sink=.05,overlap=.05,jump=80,launch=10,swing=3).items():
            self.assertTrue(decision(dict(clean,**{field:value})),field)

    def test_recorded_evaluation(self):
        import csv
        with (DOC/"first-pass.tsv").open() as stream:
            rows = list(csv.DictReader(stream, delimiter="\t"))
        self.assertEqual(len(rows),80)
        by_key = {(r["rig"],r["variant"]):r for r in rows}
        self.assertEqual(len(by_key),80)
        for row in rows:
            if row["variant"]=="C" and row["effective"]=="B":
                self.assertEqual(by_key[row["rig"],"B"]["sha"],row["sha"])
        self.assertEqual(sum(r["split"]=="test" and r["variant"]=="D" and
                             r["status"]=="screened" for r in rows),5)
