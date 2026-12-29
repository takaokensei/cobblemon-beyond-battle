#!/usr/bin/env python3
"""Procedural original SFX synthesizer for Companions Flamethrower (mono, 44.1 kHz, OGG Vorbis).

All audio is synthesized mathematically from scratch (no third-party samples or copyrighted assets).
Requires Python 3.10+ stdlib and `oggenc` (vorbis-tools) on PATH (or `--wav-only` for inspection).
"""
from __future__ import annotations

import argparse
import json
import math
import random
import shutil
import struct
import subprocess
import tempfile
import wave
from pathlib import Path

SR = 44100


def clamp(x: float, lo: float = -1.0, hi: float = 1.0) -> float:
    return lo if x < lo else (hi if x > hi else x)


def db(value: float) -> float:
    return 20.0 * math.log10(max(value, 1e-12))


def write_wav(path: Path, samples: list[float]) -> None:
    peak = max((abs(s) for s in samples), default=0.0)
    if peak > 0.999:
        raise ValueError(f"Clipping detected before encode in {path}: peak={peak:.4f}")
    pcm = array_to_pcm16(samples)
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm)


def array_to_pcm16(samples: list[float]) -> bytes:
    buf = bytearray(len(samples) * 2)
    for i, s in enumerate(samples):
        struct.pack_into("<h", buf, i * 2, int(round(clamp(s, -0.999, 0.999) * 32767.0)))
    return bytes(buf)


def normalize(samples: list[float], target_peak_db: float) -> list[float]:
    peak = max((abs(s) for s in samples), default=0.0)
    if peak < 1e-9:
        return samples
    gain = (10.0 ** (target_peak_db / 20.0)) / peak
    return [clamp(s * gain, -0.99, 0.99) for s in samples]


def biquad_bandpass(samples: list[float], freq_fn, q_fn) -> list[float]:
    """Time-varying RBJ bandpass filter (constant 0 dB peak gain)."""
    out = [0.0] * len(samples)
    x1 = x2 = y1 = y2 = 0.0
    n = len(samples)
    for i, x0 in enumerate(samples):
        t = i / SR
        u = i / max(1, n - 1)
        fc = max(30.0, min(SR * 0.45, freq_fn(t, u)))
        q = max(0.35, q_fn(t, u))
        w0 = 2.0 * math.pi * fc / SR
        alpha = math.sin(w0) / (2.0 * q)
        cos_w0 = math.cos(w0)
        b0 = alpha
        b1 = 0.0
        b2 = -alpha
        a0 = 1.0 + alpha
        a1 = -2.0 * cos_w0
        a2 = 1.0 - alpha
        y0 = (b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0
        out[i] = y0
        x2, x1 = x1, x0
        y2, y1 = y1, y0
    return out


def lowpass_onepole(samples: list[float], cutoff_hz: float) -> list[float]:
    rc = 1.0 / (2.0 * math.pi * max(20.0, cutoff_hz))
    dt = 1.0 / SR
    a = dt / (rc + dt)
    out = [0.0] * len(samples)
    y = 0.0
    for i, x in enumerate(samples):
        y += a * (x - y)
        out[i] = y
    return out


def pink_noise(n: int, rng: random.Random) -> list[float]:
    """Voss-McCartney inspired 3-stage pink approximation (fast, deterministic)."""
    b0 = b1 = b2 = b3 = b4 = b5 = b6 = 0.0
    out = [0.0] * n
    for i in range(n):
        white = rng.uniform(-1.0, 1.0)
        b0 = 0.99886 * b0 + white * 0.0555179
        b1 = 0.99332 * b1 + white * 0.0750759
        b2 = 0.96900 * b2 + white * 0.1538520
        b3 = 0.86650 * b3 + white * 0.3104856
        b4 = 0.55000 * b4 + white * 0.5329522
        b5 = -0.7616 * b5 - white * 0.0168980
        out[i] = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11
        b6 = white * 0.115926
    return out


def synth_charge() -> list[float]:
    """0.45s: warm inhaled draft + rising resonant rush + subtle spark crackles."""
    rng = random.Random(101)
    n = int(SR * 0.45)
    p = pink_noise(n, rng)
    w = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    rush = biquad_bandpass(
        [0.75 * p[i] + 0.25 * w[i] for i in range(n)],
        lambda t, u: 140.0 + 1350.0 * (u ** 1.85),
        lambda t, u: 1.4 + 1.1 * u,
    )
    sub = lowpass_onepole(p, 190.0)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        u = i / max(1, n - 1)
        t = i / SR
        env = math.sin(min(1.0, u / 0.86) * math.pi * 0.5) ** 1.5
        if u > 0.86:
            env *= max(0.0, 1.0 - (u - 0.86) / 0.14)
        freq = 72.0 + 145.0 * (u ** 2.1)
        phase += 2.0 * math.pi * freq / SR
        body = math.sin(phase) * 0.22 * (u ** 1.2)
        crackle = 0.0
        if u > 0.55 and rng.random() < 0.0022:
            crackle = rng.uniform(-0.45, 0.45)
        out[i] = (rush[i] * 1.15 + sub[i] * 0.8 + body + crackle * 0.5) * env
    return normalize(out, -2.5)


def synth_ignite() -> list[float]:
    """0.35s: punchy warm ignition burst (low thump + expanding flame whoosh)."""
    rng = random.Random(202)
    n = int(SR * 0.35)
    p = pink_noise(n, rng)
    w = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    mid = biquad_bandpass(
        [0.5 * p[i] + 0.5 * w[i] for i in range(n)],
        lambda t, u: 2400.0 * math.exp(-3.6 * t) + 320.0,
        lambda t, u: 0.9,
    )
    low = lowpass_onepole([0.7 * p[i] + 0.3 * w[i] for i in range(n)], 260.0)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / SR
        u = i / max(1, n - 1)
        atk = min(1.0, t / 0.012)
        decay = math.exp(-7.5 * t) * (1.0 - u ** 5)
        freq = 165.0 * math.exp(-10.0 * t) + 48.0
        phase += 2.0 * math.pi * freq / SR
        punch = math.sin(phase) * math.exp(-14.0 * t) * 0.65
        snap = w[i] * math.exp(-42.0 * t) * 0.35
        out[i] = atk * ((mid[i] * 1.05 + low[i] * 1.2) * decay + punch + snap)
    return normalize(out, -1.8)


def synth_loop() -> list[float]:
    """1.25s: seamless turbulent flame roar loop (zero-click circular crossfade)."""
    rng = random.Random(303)
    target_n = int(SR * 1.25)
    xfade = int(SR * 0.14)
    gen_n = target_n + xfade
    p = pink_noise(gen_n, rng)
    w = [rng.uniform(-1.0, 1.0) for _ in range(gen_n)]

    # Use integer cycles across target_n so LFOs wrap smoothly at loop boundary.
    dur = target_n / SR
    roar_raw = biquad_bandpass(
        p,
        lambda t, u: 260.0 + 95.0 * math.sin(2.0 * math.pi * (3.0 / dur) * t)
        + 48.0 * math.cos(2.0 * math.pi * (7.0 / dur) * t),
        lambda t, u: 0.72,
    )
    hiss_raw = biquad_bandpass(
        [0.3 * p[i] + 0.7 * w[i] for i in range(gen_n)],
        lambda t, u: 1180.0 + 360.0 * math.sin(2.0 * math.pi * (5.0 / dur) * t + 0.8),
        lambda t, u: 1.05,
    )
    low_raw = lowpass_onepole(p, 160.0)

    raw = [0.0] * gen_n
    ember = 0.0
    for i in range(gen_n):
        t = i / SR
        flutter = 0.84 + 0.11 * math.sin(2.0 * math.pi * (4.0 / dur) * t) + 0.05 * math.sin(2.0 * math.pi * (11.0 / dur) * t)
        if rng.random() < 0.0014:
            ember = rng.uniform(-0.35, 0.35)
        ember *= 0.94
        raw[i] = (low_raw[i] * 1.35 + roar_raw[i] * 1.15 + hiss_raw[i] * 0.42 + ember * 0.35) * flutter

    # Equal-power circular crossfade over `xfade` samples.
    out = raw[:target_n]
    for i in range(xfade):
        theta = (i / xfade) * (math.pi * 0.5)
        out[i] = raw[i] * math.sin(theta) + raw[target_n + i] * math.cos(theta)
    # Remove any tiny residual seam discontinuity after filtering.
    seam = out[0] - out[-1]
    for i in range(32):
        w_end = (i + 1) / 32.0
        out[target_n - 32 + i] += seam * 0.5 * w_end
        out[i] -= seam * 0.5 * (1.0 - (i / 32.0))
    return normalize(out, -3.0)


def synth_impact() -> list[float]:
    """0.45s: dry thermal hit + radiant buffet (distinct from water extinguish hiss)."""
    rng = random.Random(404)
    n = int(SR * 0.45)
    p = pink_noise(n, rng)
    w = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    flare = biquad_bandpass(
        [0.65 * p[i] + 0.35 * w[i] for i in range(n)],
        lambda t, u: 920.0 * math.exp(-4.2 * t) + 210.0,
        lambda t, u: 1.0,
    )
    low = lowpass_onepole(p, 210.0)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / SR
        u = i / max(1, n - 1)
        atk = min(1.0, t / 0.015)
        env = math.exp(-6.2 * t) * (1.0 - u ** 4)
        phase += 2.0 * math.pi * (120.0 * math.exp(-8.0 * t) + 46.0) / SR
        thud = math.sin(phase) * math.exp(-15.0 * t) * 0.48
        sizzle = 0.0
        if rng.random() < 0.0025 * (1.0 - u):
            sizzle = rng.uniform(-0.32, 0.32)
        out[i] = atk * ((flare[i] * 1.15 + low[i] * 1.1) * env + thud + sizzle * env)
    return normalize(out, -2.5)


def synth_tail() -> list[float]:
    """0.45s: smooth flame cut-off decay with descending resonant filter."""
    rng = random.Random(505)
    n = int(SR * 0.45)
    p = pink_noise(n, rng)
    w = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    body = biquad_bandpass(
        [0.7 * p[i] + 0.3 * w[i] for i in range(n)],
        lambda t, u: 900.0 * ((1.0 - u) ** 1.35) + 120.0,
        lambda t, u: 0.9,
    )
    low = lowpass_onepole(p, 180.0)
    out = [0.0] * n
    for i in range(n):
        u = i / max(1, n - 1)
        t = i / SR
        atk = min(1.0, t / 0.008)
        env = ((1.0 - u) ** 1.75) * math.exp(-3.2 * t)
        out[i] = atk * (body[i] * 1.1 + low[i] * 0.85) * env
    return normalize(out, -3.5)


SOUNDS = {
    "charge": synth_charge,
    "ignite": synth_ignite,
    "loop": synth_loop,
    "impact": synth_impact,
    "tail": synth_tail,
}


def encode_ogg(wav_path: Path, ogg_path: Path) -> None:
    oggenc = shutil.which("oggenc")
    if oggenc:
        subprocess.run(
            [oggenc, "-Q", "-q", "5", "-o", str(ogg_path), str(wav_path)],
            check=True,
        )
        return
    ffmpeg = shutil.which("ffmpeg")
    if ffmpeg:
        subprocess.run(
            [ffmpeg, "-y", "-loglevel", "error", "-i", str(wav_path), "-c:a", "libvorbis", "-q:a", "5", "-ac", "1", "-ar", str(SR), str(ogg_path)],
            check=True,
        )
        return
    raise RuntimeError("Neither oggenc nor ffmpeg is available on PATH.")


def decode_and_analyze(ogg_path: Path, is_loop: bool) -> dict:
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        raise RuntimeError("ffmpeg required for --verify")
    with tempfile.TemporaryDirectory() as d:
        wav_path = Path(d) / "decoded.wav"
        subprocess.run(
            [ffmpeg, "-y", "-loglevel", "error", "-i", str(ogg_path), str(wav_path)],
            check=True,
        )
        with wave.open(str(wav_path), "rb") as wf:
            channels = wf.getnchannels()
            rate = wf.getframerate()
            frames = wf.getnframes()
            raw = wf.readframes(frames)
        samples = [struct.unpack_from("<h", raw, i * 2)[0] / 32768.0 for i in range(frames)]
    peak = max((abs(s) for s in samples), default=0.0)
    rms = math.sqrt(sum(s * s for s in samples) / max(1, len(samples)))
    report = {
        "file": ogg_path.name,
        "bytes": ogg_path.stat().st_size,
        "channels": channels,
        "sample_rate": rate,
        "duration_s": round(frames / rate, 4),
        "peak_dbfs": round(db(peak), 2),
        "rms_dbfs": round(db(rms), 2),
        "clipping_samples": sum(1 for s in samples if abs(s) >= 0.998),
    }
    if is_loop and len(samples) > 10:
        seam_diff = abs(samples[-1] - samples[0])
        report["loop_seam_delta_dbfs"] = round(db(seam_diff), 2)
    return report


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate and verify original Flamethrower OGG SFX.")
    parser.add_argument(
        "--out",
        type=Path,
        default=Path("src/main/resources/assets/companions/sounds/flamethrower"),
    )
    parser.add_argument("--report", type=Path, default=Path("build/sfx-report.json"))
    parser.add_argument("--verify", action="store_true", help="Verify OGG metrics after encoding.")
    args = parser.parse_args()

    args.out.mkdir(parents=True, exist_ok=True)
    reports = []
    with tempfile.TemporaryDirectory() as d:
        tmp = Path(d)
        for name, fn in SOUNDS.items():
            samples = fn()
            wav_path = tmp / f"{name}.wav"
            ogg_path = args.out / f"{name}.ogg"
            write_wav(wav_path, samples)
            encode_ogg(wav_path, ogg_path)
            if args.verify:
                r = decode_and_analyze(ogg_path, is_loop=(name == "loop"))
                if r["channels"] != 1 or r["sample_rate"] != SR:
                    raise SystemExit(f"Invalid format for {name}: {r}")
                if r["clipping_samples"] != 0 or r["peak_dbfs"] > -1.0:
                    raise SystemExit(f"Peak/clipping violation for {name}: {r}")
                if name == "loop" and r.get("loop_seam_delta_dbfs", 0.0) > -26.0:
                    raise SystemExit(f"Loop seam too loud for {name}: {r}")
                reports.append(r)

    if args.verify:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        payload = {"sample_rate": SR, "channels": 1, "license": "Original procedural synthesis (Companions)", "sounds": reports}
        args.report.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")
        print(json.dumps(payload, indent=2))
    else:
        print(f"Generated {len(SOUNDS)} OGG files in {args.out}")


if __name__ == "__main__":
    main()
