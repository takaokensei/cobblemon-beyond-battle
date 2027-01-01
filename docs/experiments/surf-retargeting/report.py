"""Summarize the immutable offline pass. Run from the repository root."""
import csv
import json
import statistics
import sys
from pathlib import Path

root = Path(sys.argv[1])
second = Path(sys.argv[2])
out = Path(sys.argv[3])
out.mkdir(parents=True, exist_ok=True)
freeze = json.loads(Path(__file__).with_name("freeze.json").read_text())
rows = []
pairs = []
for split, size in (("dev",14),("test",6)):
    def read(folder):
        data = json.loads((folder/split/"results.json").read_text())
        assert data["inputs"] == freeze["inputs"]
        results = {(r["folder"],r["variant"]):r for r in data["rows"]}
        assert len(results) == size*4
        return results

    result = read(root)
    repeat = read(second)
    for key,r in result.items():
        assert r.get("sha") == repeat[key].get("sha") and r["rejected"] == repeat[key]["rejected"]
        m = r.get("metrics",{})
        match = r.get("match",{})
        rows.append(dict(split=split, rig=r["folder"], variant=r["variant"], capture=r["capture"],
                         status=r.get("error") or ",".join(r["rejected"]) or "screened",
                         effective=r.get("effective",""), reference=match.get("clip",""),
                         reason=match.get("reason",""), score=match.get("score",""), gain=match.get("gain",""),
                         seconds=r["seconds"], bytes=r.get("bytes",""), sha=r.get("sha",""),
                         **{k:round(v,6) if v is not None else "" for k,v in m.items()}))
    for lo,hi in ("AB","BC","CD","AD"):
        for metric in ("sink","slip","overlap","jump","acceleration","launch"):
            diffs = {}
            for folder,variant in result:
                if variant != lo:
                    continue
                a,b = [result[folder,v].get("metrics",{}).get(metric) for v in (lo,hi)]
                if a is None or b is None:
                    continue
                diffs[folder] = abs(b-8)-abs(a-8) if metric=="launch" else b-a
            if diffs:
                pairs.append(dict(split=split, pair=hi+"-"+lo, metric=metric, n=len(diffs),
                                  median=round(statistics.median(diffs.values()),6),
                                  largest=round(max(diffs.values()),6),rig=max(diffs,key=diffs.get)))

for name,records in (("first-pass",rows),("paired",pairs)):
    with (out/(name+".tsv")).open("w",newline="") as f:
        writer = csv.DictWriter(f,list(records[0]),delimiter="\t",lineterminator="\n")
        writer.writeheader()
        writer.writerows(records)
