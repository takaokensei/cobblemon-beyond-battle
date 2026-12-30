"""Decode every preview and catch malformed, blank, motionless or clipped renders."""
import json
from pathlib import Path
import subprocess
import statistics
import numpy as np

sizes = []
for file in sorted(Path("public/previews").glob("*/*.mp4")):
    sizes.append(file.stat().st_size)
    streams = json.loads(subprocess.check_output(["ffprobe", "-loglevel", "error", "-show_streams",
                                                  "-of", "json", file]))["streams"]
    assert len(streams) == 1 and streams[0]["codec_name"] == "h264", file
    assert streams[0]["pix_fmt"] == "yuv420p" and float(streams[0]["duration"]) > 0, file
    assert streams[0]["width"] == streams[0]["height"] == 320, file
    raw = subprocess.check_output(["ffmpeg", "-v", "error", "-xerror", "-threads", "1", "-i", file,
                                   "-pix_fmt", "gray", "-f", "rawvideo", "-"])
    frames = np.frombuffer(raw, dtype=np.uint8).reshape(-1,320,320)
    assert frames.std(axis=(1,2)).min() > 1, file
    assert np.ptp(frames, axis=0).max() > 4, file
    for border in (frames[:,[0,-1]], frames[:,:,[0,-1]]):
        assert border.max() - border.min() < 20, file
print(len(sizes), "clips, bytes", sum(sizes), "min/median/max", min(sizes), statistics.median(sizes), max(sizes))
