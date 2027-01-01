"""Small, deterministic Bedrock sampler and sparse reference matcher."""
from bisect import bisect_right
from math import sqrt, dist as math_dist

ZERO = (0., 0., 0.)


def vector(channel, t, sample):
    if not isinstance(channel, dict):
        return sample(channel, t)
    keys = sorted((float(k), v) for k, v in channel.items())
    j = bisect_right([k for k, _ in keys], t)
    lo, a = keys[max(0, j-1)]
    hi, b = keys[min(j, len(keys)-1)]
    if isinstance(a, dict):
        a = a.get("post", a.get("pre"))
    if isinstance(b, dict):
        b = b.get("pre", b.get("post"))
    w = (t-lo)/(hi-lo) if hi > lo else 0
    return tuple(x+(y-x)*w for x, y in zip(sample(a, t), sample(b, t)))


def window(track):
    # Each role supplies a normalized location and a forward direction.
    base = track[0]
    return [x-b for frame in track for x, b in zip(frame, base)] + [
        2*(y-x) for a, b in zip(track, track[1:]) for x, y in zip(a, b)]


def match(source, candidates):
    best = None
    for name, roles, frames in candidates:
        common = sorted(set(roles) & source.keys())
        if len(common) < 2:
            continue
        target = [v for k in common for v in window(source[k])]
        for start in range(len(frames)-8):
            features = [window([f[k] for f in frames[start:start+9]]) for k in common]
            if sum(max(map(abs, f)) > .045 for f in features) < 2:
                continue
            actual = sum(features, [])
            denom = sqrt(sum(x*x for x in target) * sum(y*y for y in actual))
            if denom < 1e-8:
                continue
            score = sum(x*y for x, y in zip(target, actual))/denom
            if best is None or score > best["score"]:
                # Only derive a response gain. Never copy keys or shift FIRE.
                energy = sqrt(sum(x*x for x in actual) / len(actual))
                best = dict(score=score, clip=name, start=start, roles=common,
                            gain=min(.22, energy * 1.6))
                # A dimensionless envelope per chain, independent of joint count.
                best["response"] = {}
                for k in common:
                    track = [f[k] for f in frames[start:start+9]]
                    speeds = [math_dist(a,b) for a,b in zip(track,track[1:])]
                    peak = max(speeds)
                    if peak > .015:
                        best["response"][k] = [v/peak for v in speeds]
    if best is None:
        return dict(gain=0, reason="insufficient moving landmarks")
    if best["score"] < .42:
        best.update(gain=0, reason="weak directional match")
    return best


def decision(metrics):
    reasons = []
    if metrics["slip"] is not None and metrics["slip"] > .045:
        reasons.append("slip")
    for key, limit in (("sink", .025), ("overlap", .04), ("jump", 45)):
        if metrics[key] > limit:
            reasons.append(key)
    if abs(metrics["launch"]-8) > 1:
        reasons.append("timing")
    if metrics["swing"] < 12:
        reasons.append("weak")
    return reasons
