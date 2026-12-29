"""Machamp's Close Combat: plant feet, accelerating 4-arm flurry, dramatic coil, all-body haymaker.

    ~/bpy/bin/python tools/blender/machamp_closecombat.py [folder for preview pictures]

Timed directly from the measured `FieldLab official start move=closecombat impact=29 end=77` log:
- 0.00-0.42 s (0-8.4t): Plant feet flat, drop center of gravity low, pull all four arms back, roar.
- 0.42-1.45 s (8.4-29t): Accelerating 12-beat four-arm flurry (Wave 1 heavy -> Wave 2 faster -> Wave 3 barrage).
  Server `contact` (`closecombat_target`) lands at 1.45 s (tick 29), `closecombat_target2` at 1.65 s (tick 33).
- 1.45-1.72 s (29-34.4t): Dramatic low coil beat loading the whole body behind the right fist.
- 1.72-1.92 s (34.4-38.4t): All-body haymaker lunge! Lands on Cobblemon's `actor_2` sound beat (1.875 s / tick 37.5).
- 1.92-2.45 s (38.4-49t): Heavy follow-through hold with impact tremble.
- 2.45-4.15 s (49-83t): Weighty recovery back to `ground_idle` past `end=77` (3.85 s).
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from pokemon import Pokemon

ROOT = Path(__file__).resolve().parents[2]
CLIP = ROOT / "src/main/resources/assets/companions/bedrock/animations/companions_machamp.animation.json"

p = Pokemon(ROOT / "local/cobblemon.jar", "0068_machamp", "ground_idle")
p.seconds = 4.15  # 83 ticks — settles cleanly past official end=77 (3.85 s)

# Measured timing beats (seconds) matching CloseCombat.kt constants.
T_PLANT = 0.36
T_FLURRY_END = 1.45   # tick 29 (official contact)
T_COIL = 1.70         # tick 34 (deep loaded windup)
T_HAYMAKER = 1.86     # tick 37.2 (right on actor_2 sound beat 1.875 s!)
T_FOLLOW = 2.08       # tick 41.6 (overshoot / hold)
T_TREMBLE = 2.28      # tick 45.6
T_RECOVER = 3.10      # tick 62 (mid recovery)
T_END = p.seconds

# Accelerating 4-arm punch schedule: (peak_time, arm_tag, power)
# arm_tag: "r" (front right), "l" (front left), "br" (back right), "bl" (back left)
PUNCHES = [
    # Wave 1 — heavy, clear setup (~0.135 s spacing)
    (0.50, "r",  1.00),
    (0.64, "l",  1.00),
    (0.77, "br", 0.95),
    (0.90, "bl", 0.95),
    # Wave 2 — picking up speed (~0.085 s spacing)
    (0.99, "r",  0.96),
    (1.07, "l",  0.96),
    (1.15, "br", 0.92),
    (1.23, "bl", 0.92),
    # Wave 3 — peak barrage (~0.055 s spacing)
    (1.29, "r",  0.90),
    (1.34, "l",  0.90),
    (1.39, "br", 0.88),
    (1.44, "bl", 0.88),
]


def add_key(bone, t, turn=None, move=None):
    if bone not in p.bones:
        return
    p.key(bone, min(max(0.0, t), p.seconds), turn=turn, move=move)


def set_track(bone, entries, what="turn"):
    if bone not in p.bones:
        return
    ordered = sorted(entries, key=lambda kv: kv[0])
    if ordered[0][0] > 0.0:
        add_key(bone, 0.0, **{what: (0, 0, 0)})
    for t, val in ordered:
        add_key(bone, t, **{what: val})
    if ordered[-1][0] < p.seconds:
        add_key(bone, p.seconds, **{what: (0, 0, 0)})


# ---- 1. WHOLE BODY MASS & GROUNDED STANCE ----
body_move = [
    (0.00, (0.0, 0.0, 0.0)),
    (T_PLANT, (0.0, -2.3, 0.9)),        # drop low & brace slightly back
    (0.50, (0.0, -2.0, -0.8)),          # step in for flurry
    (0.95, (0.0, -2.3, -1.6)),          # driving forward through Wave 2
    (1.38, (0.0, -2.5, -2.3)),          # leaning deep into barrage
    (T_FLURRY_END, (0.0, -2.6, -1.8)),  # hitch
    (T_COIL, (0.5, -3.1, 1.8)),         # DEEP heavy coil back!
    (T_HAYMAKER, (-0.3, -1.1, -5.4)),   # EXPLOSIVE all-body lunge forward!
    (T_FOLLOW, (-0.3, -1.3, -4.9)),     # weighty impact follow-through
    (T_TREMBLE, (-0.1, -1.8, -4.2)),    # absorb shock
    (2.65, (0.0, -1.3, -2.5)),          # heavy exhale
    (T_RECOVER, (0.0, -0.6, -0.8)),
    (T_END, (0.0, 0.0, 0.0)),
]
set_track("body", body_move, what="move")

# Legs stay planted flat during the crouch and coil, then drive hard forward on the haymaker.
# Note: thigh x<0 bends forward/up, shin x>0 bends back, foot x=-(thigh+shin) keeps soles flat.
leg_r_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (-24, 6, 8)),
    (0.50, (-22, 5, 6)),
    (T_FLURRY_END, (-28, 6, 7)),
    (T_COIL, (-34, 8, 10)),
    (T_HAYMAKER, (-34, 4, 4)),   # front drive leg bent deep under lunging chest
    (T_FOLLOW, (-32, 4, 4)),
    (T_TREMBLE, (-28, 4, 5)),
    (T_RECOVER, (-10, 2, 2)),
    (T_END, (0, 0, 0)),
]
shin_r_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (44, 0, 0)),
    (0.50, (38, 0, 0)),
    (T_FLURRY_END, (48, 0, 0)),
    (T_COIL, (56, 0, 0)),
    (T_HAYMAKER, (44, 0, 0)),
    (T_FOLLOW, (42, 0, 0)),
    (T_TREMBLE, (38, 0, 0)),
    (T_RECOVER, (16, 0, 0)),
    (T_END, (0, 0, 0)),
]
foot_r_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (-20, 0, -8)),
    (0.50, (-16, 0, -6)),
    (T_FLURRY_END, (-20, 0, -7)),
    (T_COIL, (-22, 0, -10)),
    (T_HAYMAKER, (-10, 0, -4)),
    (T_FOLLOW, (-10, 0, -4)),
    (T_TREMBLE, (-10, 0, -5)),
    (T_RECOVER, (-6, 0, -2)),
    (T_END, (0, 0, 0)),
]

leg_l_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (-24, -6, -8)),
    (0.50, (-18, -5, -6)),
    (T_FLURRY_END, (-24, -6, -7)),
    (T_COIL, (-26, -8, -10)),
    (T_HAYMAKER, (20, -4, -6)),   # back leg straightens and pushes off the stone!
    (T_FOLLOW, (18, -4, -6)),
    (T_TREMBLE, (12, -4, -5)),
    (T_RECOVER, (-4, -2, -2)),
    (T_END, (0, 0, 0)),
]
shin_l_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (44, 0, 0)),
    (0.50, (34, 0, 0)),
    (T_FLURRY_END, (42, 0, 0)),
    (T_COIL, (48, 0, 0)),
    (T_HAYMAKER, (-6, 0, 0)),
    (T_FOLLOW, (-4, 0, 0)),
    (T_TREMBLE, (6, 0, 0)),
    (T_RECOVER, (8, 0, 0)),
    (T_END, (0, 0, 0)),
]
foot_l_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (-20, 0, 8)),
    (0.50, (-16, 0, 6)),
    (T_FLURRY_END, (-18, 0, 7)),
    (T_COIL, (-22, 0, 10)),
    (T_HAYMAKER, (-14, 0, 6)),
    (T_FOLLOW, (-14, 0, 6)),
    (T_TREMBLE, (-18, 0, 5)),
    (T_RECOVER, (-4, 0, 2)),
    (T_END, (0, 0, 0)),
]

set_track("leg_right", leg_r_rot)
set_track("leg_right2", shin_r_rot)
set_track("foot_right", foot_r_rot)
set_track("leg_left", leg_l_rot)
set_track("leg_left2", shin_l_rot)
set_track("foot_left", foot_l_rot)

# ---- 2. TORSO, CHEST, HEAD & ROARING JAW ----
torso_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (10, 0, 0)),
]
chest_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (6, 0, 0)),
]
head_rot = [
    (0.00, (0, 0, 0)),
    (T_PLANT, (-12, 0, 0)),
]

# Dynamic twist & forward lean synchronized to every punch in the flurry!
# Verified in Bedrock coords: chest_y < 0 drives RIGHT shoulder FORWARD; chest_y > 0 drives LEFT shoulder FORWARD.
for i, (tp, arm, power) in enumerate(PUNCHES):
    twist_sign = -1.0 if arm in ("r", "br") else 1.0
    fade = 1.0 if i < 4 else (0.85 if i < 8 else 0.72)
    twist = 15.0 * twist_sign * fade * power
    torso_rot.append((tp, (10.0 + i * 0.3, twist * 0.55, -2.5 * twist_sign * fade)))
    chest_rot.append((tp, (7.0 + i * 0.25, twist, -3.5 * twist_sign * fade)))
    # Keep eyes locked straight forward at the target!
    head_rot.append((tp, (-14.0 - i * 0.3, -twist * 1.1, 2.0 * twist_sign * fade)))

torso_rot.extend([
    (T_COIL, (6, 20, -5)),          # pull RIGHT shoulder way BACK!
    (T_HAYMAKER, (14, -18, 4)),     # SLAM RIGHT shoulder violently FORWARD!
    (T_FOLLOW, (13, -16, 4)),
    (T_TREMBLE, (10, -12, 3)),
    (2.65, (8, -6, 1)),
    (T_RECOVER, (4, -2, 0)),
    (T_END, (0, 0, 0)),
])
chest_rot.extend([
    (T_COIL, (4, 28, -6)),          # full coiled spring!
    (T_HAYMAKER, (10, -20, 4)),     # chest drives straight through the fist!
    (T_FOLLOW, (9, -18, 4)),
    (T_TREMBLE, (8, -14, 3)),
    (2.65, (6, -7, 1)),
    (T_RECOVER, (3, -2, 0)),
    (T_END, (0, 0, 0)),
])
head_rot.extend([
    (T_COIL, (-8, -42, 6)),         # eyes stay locked on target during deep twist!
    (T_HAYMAKER, (-20, 34, -6)),    # fierce forward glare straight through the fist!
    (T_FOLLOW, (-18, 30, -5)),
    (T_TREMBLE, (-14, 22, -3)),
    (2.65, (-10, 10, -1)),
    (T_RECOVER, (-4, 2, 0)),
    (T_END, (0, 0, 0)),
])

set_track("torso", torso_rot)
set_track("chest", chest_rot)
set_track("head", head_rot)

jaw_rot = [
    (0.00, (0, 0, 0)),
    (0.18, (24, 0, 0)),
    (T_PLANT, (34, 0, 0)),       # battle roar during brace
    (0.55, (14, 0, 0)),
    (1.20, (20, 0, 0)),
    (T_COIL, (10, 0, 0)),        # grit teeth on windup
    (T_HAYMAKER, (38, 0, 0)),    # full roar on the final blow!
    (T_FOLLOW, (32, 0, 0)),
    (T_TREMBLE, (18, 0, 0)),
    (2.85, (6, 0, 0)),
    (T_END, (0, 0, 0)),
]
set_track("jaw", jaw_rot)

# ---- 3. FOUR ARMS: CHAMBER -> EXPLOSIVE HORIZONTAL EXTENSION -> RETURN ----
# Mathematically solved against Bedrock's Rz @ Ry @ Rx order with right-forward twist (chest_y < 0):
#   arm_right haymaker (30, -70, +80) -> (right=+0.06, up=+0.06, fwd=+1.00)
#   arm_back_right hay ( 0, -30, +60) -> (right=+0.10, up=+0.22, fwd=+0.97)
def arm_poses(tag):
    is_right = tag in ("r", "br")
    is_back = tag in ("br", "bl")
    s = -1.0 if is_right else 1.0  # right uses -Y forward / +Z lift; left mirrors (+Y / -Z)

    if not is_back:
        guard_upper = (14.0, 22.0 * s, 46.0 * -s)       # raised tight boxing guard
        guard_fore = (0.0, 38.0 * s, 0.0)               # bent elbow ready to explode
        punch_upper = (30.0, 72.0 * s, 76.0 * -s)       # solved pure horizontal punch!
        punch_fore = (0.0, -56.0 * s, 0.0)              # snap elbow nearly straight!
        punch_hand = (0.0, 8.0 * s, 12.0 * -s)
    else:
        guard_upper = (18.0, -14.0 * s, 28.0 * -s)      # tight high martial-arts guard
        guard_fore = (0.0, 36.0 * s, 0.0)
        punch_upper = (4.0, 36.0 * s, 56.0 * -s)        # solved high shoulder-height cross!
        punch_fore = (0.0, -66.0 * s, 0.0)              # full reach!
        punch_hand = (8.0, 12.0 * s, 0.0)

    upper = [(0.00, (0, 0, 0)), (T_PLANT, guard_upper)]
    fore = [(0.00, (0, 0, 0)), (T_PLANT, guard_fore)]
    hand = [(0.00, (0, 0, 0)), (T_PLANT, (0, 0, 0))]

    beats = [(tp, pw) for tp, t, pw in PUNCHES if t == tag]
    for idx, (tp, pw) in enumerate(beats):
        t_prep = max(T_PLANT + 0.03, tp - (0.075 if idx == 0 else 0.048))
        t_back = min(T_FLURRY_END, tp + (0.075 if idx == 0 else 0.046))
        upper.append((t_prep, guard_upper))
        fore.append((t_prep, guard_fore))
        hand.append((t_prep, (0, 0, 0)))

        upper.append((tp, tuple(v * pw for v in punch_upper)))
        fore.append((tp, tuple(v * pw for v in punch_fore)))
        hand.append((tp, punch_hand))

        upper.append((t_back, guard_upper))
        fore.append((t_back, guard_fore))
        hand.append((t_back, (0, 0, 0)))

    # Dramatic coil -> all-body twin-right haymaker finish!
    if tag == "r":
        # LEAD HAYMAKER ARM: cocks way back on coil, then detonates straight forward at chest/face height!
        upper.extend([
            (T_COIL, (8, 42, 48)),
            (T_HAYMAKER, (30, -70, 82)),
            (T_FOLLOW, (28, -66, 78)),
            (T_TREMBLE, (20, -52, 62)),
            (2.65, (10, -26, 30)),
            (T_END, (0, 0, 0)),
        ])
        fore.extend([
            (T_COIL, (0, -34, 0)),
            (T_HAYMAKER, (0, 62, 0)),
            (T_FOLLOW, (0, 58, 0)),
            (T_TREMBLE, (0, 44, 0)),
            (2.65, (0, 20, 0)),
            (T_END, (0, 0, 0)),
        ])
        hand.extend([
            (T_COIL, (0, 12, -12)),
            (T_HAYMAKER, (0, -10, 14)),
            (T_FOLLOW, (0, -8, 12)),
            (T_TREMBLE, (0, -5, 6)),
            (T_END, (0, 0, 0)),
        ])
    elif tag == "br":
        # Supporting upper-right cannonball punching straight overhead behind the lead fist!
        upper.extend([
            (T_COIL, (22, 34, 24)),
            (T_HAYMAKER, (2, -32, 62)),
            (T_FOLLOW, (2, -30, 58)),
            (T_TREMBLE, (2, -22, 44)),
            (2.65, (1, -10, 20)),
            (T_END, (0, 0, 0)),
        ])
        fore.extend([
            (T_COIL, (0, -30, 0)),
            (T_HAYMAKER, (0, 68, 0)),
            (T_FOLLOW, (0, 62, 0)),
            (T_TREMBLE, (0, 42, 0)),
            (2.65, (0, 18, 0)),
            (T_END, (0, 0, 0)),
        ])
    elif tag == "l":
        # Front-left counterbalance reaches forward-low on coil (keeping face clear!), then rips back on haymaker!
        upper.extend([
            (T_COIL, (20, 44, -26)),
            (T_HAYMAKER, (6, -42, -28)),
            (T_FOLLOW, (6, -38, -24)),
            (T_TREMBLE, (4, -26, -16)),
            (2.65, (2, -12, -8)),
            (T_END, (0, 0, 0)),
        ])
        fore.extend([
            (T_COIL, (0, -22, 0)),
            (T_HAYMAKER, (0, 28, 0)),
            (T_FOLLOW, (0, 22, 0)),
            (T_TREMBLE, (0, 14, 0)),
            (T_END, (0, 0, 0)),
        ])
    else:  # "bl"
        upper.extend([
            (T_COIL, (8, 16, -12)),
            (T_HAYMAKER, (18, -32, -14)),
            (T_FOLLOW, (16, -28, -12)),
            (T_TREMBLE, (10, -18, -8)),
            (T_END, (0, 0, 0)),
        ])
        fore.extend([
            (T_COIL, (0, -18, 0)),
            (T_HAYMAKER, (0, 26, 0)),
            (T_FOLLOW, (0, 20, 0)),
            (T_END, (0, 0, 0)),
        ])

    return upper, fore, hand


ARM_NAMES = {
    "r":  ("arm_right",      "forearm_right",      "hand_right"),
    "l":  ("arm_left",       "forearm_left",       "hand_left"),
    "br": ("arm_back_right", "forearm_back_right", "hand_back_right"),
    "bl": ("arm_back_left",  "forearm_back_left",  "hand_back_left"),
}
for tag, (au, af, ah) in ARM_NAMES.items():
    u_keys, f_keys, h_keys = arm_poses(tag)
    set_track(au, u_keys)
    set_track(af, f_keys)
    set_track(ah, h_keys)

# Keep subtle hit-recoil scale ONLY for impact weight (never shrinking to 0!).
p.write(CLIP, "animation.companions_machamp.closecombat", p.seconds)

data = json.loads(CLIP.read_text(encoding="utf8"))
bones_json = data["animations"]["animation.companions_machamp.closecombat"]["bones"]
body_json = bones_json.setdefault("body", {})
body_json["scale"] = {
    "0": [1.0, 1.0, 1.0],
    "0.36": [1.06, 0.94, 1.06],   # plant weight squash
    "1.7": [1.08, 0.92, 1.08],    # deep loaded coil
    "1.86": [0.95, 1.08, 1.06],   # explosive forward stretch on haymaker
    "2.08": [1.04, 0.96, 1.04],   # recoil settle
    "4.15": [1.0, 1.0, 1.0],
}
CLIP.write_text(json.dumps(data, indent=2) + "\n", encoding="utf8")
print("Wrote", CLIP.relative_to(ROOT))

if len(sys.argv) > 1:
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    # Side view (-X looking toward Machamp at origin facing +Y)
    p.stage(eye=(-5.6, 1.8, 1.1), look=(0.0, 0.4, 0.9), width=420, height=320)
    side_frames = [0, 7, 10, 13, 15, 18, 26, 29, 34, 37, 42, 62]
    for f in side_frames:
        p.shoot(f, str(out / f"side_{f:03d}.png"))
    # 3/4 hero view (front-left-above so all 4 arms and jaw read clearly!)
    p.stage(eye=(-3.8, 4.0, 1.9), look=(0.0, 0.4, 0.95), width=420, height=320)
    hero_beats = [
        ("idle", 0),
        ("plant", 7),
        ("punch_r", 10),
        ("punch_l", 13),
        ("punch_br", 15),
        ("barrage", 26),
        ("coil", 34),
        ("haymaker", 37),
        ("follow", 42),
    ]
    for lbl, f in hero_beats:
        p.shoot(f, str(out / f"hero_{lbl}.png"))

# ---- 4. CHARGED-MOVE HOLD & RELEASE CLIPS (holding G) ----
# Matches ChargeUp.kt: `hold` plays while G is held (up to 5 s server cap);
# `release` smoothly unwinds the hold pose in 0.36 s (same as T_PLANT) as `closecombat` begins.
import math as _math

HOLD_IN, HOLD_FULL, HOLD_OUT, HOLD_WAIT = 0.32, 2.1, 0.36, 5.6
HOLD_POSES = {
    "body":       ((0.0, -2.0, 0.8), 0.14, 0.00, "move"),
    "torso":      ((8.0, 0.0, 0.0), 1.4, 0.00, "turn"),
    "chest":      ((6.0, 0.0, 0.0), 1.6, 0.01, "turn"),
    "head":       ((-12.0, 0.0, 0.0), 1.4, 0.02, "turn"),
    "jaw":        ((16.0, 0.0, 0.0), 2.4, 0.03, "turn"),
    "leg_right":  ((-22.0, 6.0, 8.0), 0.4, 0.00, "turn"),
    "leg_right2": ((40.0, 0.0, 0.0), 0.4, 0.00, "turn"),
    "foot_right": ((-18.0, 0.0, -8.0), 0.2, 0.00, "turn"),
    "leg_left":   ((-22.0, -6.0, -8.0), 0.4, 0.00, "turn"),
    "leg_left2":  ((40.0, 0.0, 0.0), 0.4, 0.00, "turn"),
    "foot_left":  ((-18.0, 0.0, 8.0), 0.2, 0.00, "turn"),
    "arm_right":          ((16.0, -24.0, 48.0), 2.4, 0.02, "turn"),
    "forearm_right":      ((0.0, -38.0, 0.0), 1.8, 0.04, "turn"),
    "arm_left":           ((16.0, 24.0, -48.0), 2.4, 0.02, "turn"),
    "forearm_left":       ((0.0, 38.0, 0.0), 1.8, 0.04, "turn"),
    "arm_back_right":     ((18.0, 14.0, 28.0), 2.6, 0.03, "turn"),
    "forearm_back_right": ((0.0, -36.0, 0.0), 1.8, 0.05, "turn"),
    "arm_back_left":      ((18.0, -14.0, -28.0), 2.6, 0.03, "turn"),
    "forearm_back_left":  ((0.0, 36.0, 0.0), 1.8, 0.05, "turn"),
}

def make_hold():
    h = Pokemon(ROOT / "local/cobblemon.jar", "0068_machamp", "ground_idle")
    h.seconds = HOLD_WAIT
    for n, (bone, (pose, shake, late, what)) in enumerate(HOLD_POSES.items()):
        keys = {0: (0, 0, 0), 0.10: tuple(-0.10 * v for v in pose), HOLD_IN: pose}
        t, i = HOLD_IN + 0.1, 0
        while t < HOLD_WAIT - 0.1:
            grow = min(1.0, (t - HOLD_IN) / (HOLD_FULL - HOLD_IN))
            jolt = shake * (0.25 + 0.75 * grow) * (1 if i % 2 else -1)
            deep = 1.0 + 0.12 * grow + 0.04 * _math.sin(t * 4.5)
            keys[t] = (
                pose[0] * deep + jolt,
                pose[1] * deep + jolt * 0.55 * _math.sin(i * 1.7 + n),
                pose[2] * deep + jolt * 0.45 * _math.cos(i * 2.3 + n),
            )
            t, i = t + 0.08, i + 1
        keys[HOLD_WAIT] = pose
        h.flow(bone, keys, late, what)
    return h

def make_release():
    r = Pokemon(ROOT / "local/cobblemon.jar", "0068_machamp", "ground_idle")
    r.seconds = HOLD_OUT
    for bone, (pose, _, _, what) in HOLD_POSES.items():
        r.flow(bone, {0: pose, HOLD_OUT: (0, 0, 0)}, 0, what)
    return r

make_release().write(CLIP, "animation.companions_machamp.release")
hold_p = make_hold()
hold_p.write(CLIP, "animation.companions_machamp.hold")
print("Wrote hold & release clips into", CLIP.relative_to(ROOT))

if len(sys.argv) > 1:
    out = Path(sys.argv[1])
    hold_p.stage(eye=(-3.8, 4.0, 1.9), look=(0.0, 0.4, 0.95), width=420, height=320)
    for lbl, f in (("hold_in", 6), ("hold_mid", 24), ("hold_full", 44)):
        hold_p.shoot(f, str(out / f"{lbl}.png"))
    print("Rendered Machamp Blender previews in", out)
