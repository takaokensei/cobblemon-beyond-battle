#!/usr/bin/env python3
"""Generate original Body Slam anticipation and impact sounds (mono, 44.1 kHz Vorbis).

The output replaces Cobblemon's existing `move/bodyslam/bodyslam_actor_1` and
`bodyslam_actor_2` assets. Their action-effect timing and all target sounds stay intact.
"""
from __future__ import annotations

import argparse
import math
import random
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_sfx

SR = gen_sfx.SR


def synth_fall() -> list[float]:
    """A broad, low air rush that swells into the fall without a high whistle."""
    rng = random.Random(6101)
    n = round(SR * 1.08)
    pink = gen_sfx.pink_noise(n, rng)
    white = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    air = gen_sfx.biquad_bandpass(
        [0.72 * pink[i] + 0.28 * white[i] for i in range(n)],
        lambda t, u: 260.0 + 520.0 * u,
        lambda _t, u: 0.75 + 0.25 * u,
    )
    low = gen_sfx.lowpass_onepole(pink, 170.0)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        u = i / max(1, n - 1)
        t = i / SR
        # Let the air gather, then tighten just before the 1.2 s impact beat.
        env = min(1.0, u / 0.2) ** 1.3
        env *= max(0.0, 1.0 - max(0.0, u - 0.88) / 0.12) ** 0.45
        freq = 62.0 + 31.0 * u
        phase += 2.0 * math.pi * freq / SR
        rumble = math.sin(phase) * 0.20
        out[i] = env * (0.56 * air[i] + 0.50 * low[i] + rumble)
    return gen_sfx.normalize(out, -4.0)


def synth_impact() -> list[float]:
    """A short chesty boom: one soft-edged attack and a low, quick decay."""
    rng = random.Random(6102)
    n = round(SR * 0.26)
    pink = gen_sfx.pink_noise(n, rng)
    white = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    thud = gen_sfx.lowpass_onepole([0.75 * pink[i] + 0.25 * white[i] for i in range(n)], 240.0)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / SR
        attack = min(1.0, t / 0.006)
        decay = math.exp(-18.0 * t)
        frequency = 88.0 * math.exp(-7.0 * t) + 38.0
        phase += 2.0 * math.pi * frequency / SR
        out[i] = attack * decay * (0.8 * thud[i] + 0.45 * math.sin(phase))
    return gen_sfx.normalize(out, -2.5)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--out",
        type=Path,
        default=Path("src/main/resources/assets/cobblemon/sounds/move/bodyslam"),
    )
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    sounds = {
        "bodyslam_actor_1": synth_fall,
        "bodyslam_actor_2": synth_impact,
    }
    with tempfile.TemporaryDirectory() as temp:
        temp = Path(temp)
        for name, render in sounds.items():
            wav = temp / f"{name}.wav"
            gen_sfx.write_wav(wav, render())
            gen_sfx.encode_ogg(wav, args.out / f"{name}.ogg")
    print(f"Generated {len(sounds)} Body Slam sounds in {args.out}")


if __name__ == "__main__":
    main()
