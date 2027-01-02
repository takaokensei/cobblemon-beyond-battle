#version 150
// Gengar's Shadow Ball. A black hole that bends the light behind it, and a realm of its own that swallows the world.
#moj_import <companions:scene.glsl>
uniform vec4 Hole;   // place, radius of the black part
uniform vec4 Spin;   // axis of the disc, its strength
uniform vec4 Pull;   // the way it is drawn long, and how much (1 is round)
uniform vec4 Soil;   // color of the ground, how much of it is falling in
uniform vec4 Trail;  // where the throw began, strength
uniform vec4 Realm;  // center, how far it reaches
uniform vec4 Face;   // direction of the face in the sky, how open it is: eyes up to 1, grin up to 2
uniform vec4 Blast;  // place, ticks since the hit or -1
uniform vec4 Mood;   // height of the floor, seconds, darkness outside the realm, size of the partner
in vec2 at;
out vec4 fragColor;

const vec3 INK = vec3(.012, .004, .030), PLUM = vec3(.16, .035, .30), VIOLET = vec3(.52, .17, .92), LILAC = vec3(.86, .74, 1.0), ROSE = vec3(1.0, .22, .42);

// Two slanted eyes and a grin, in the plane that Face looks along. rgb, and how much it covers.
vec4 face(vec3 dir) {
    float ahead = dot(dir, Face.xyz);
    if (Face.w <= 0. || ahead < .25) return vec4(0);
    vec3 right = normalize(cross(Face.xyz, vec3(0, 1, 0))), up = cross(right, Face.xyz);
    vec2 q = vec2(dot(dir, right), dot(dir, up)) / ahead / .56;
    q.y += .04;
    q += .012 * (vec2(noise(vec3(q * 9., Mood.y)), noise(vec3(q * 9. + 5., Mood.y))) - .5);
    float eyes = smoothstep(0., 1., Face.w), grin = smoothstep(1., 2., Face.w);
    vec2 e = vec2(abs(q.x) - .36, q.y - .17);
    float lid = dot(e, normalize(vec2(-.52, 1.))) - mix(-.14, .035, eyes);
    float eye = max(length(e * vec2(1., 1.3)) - .19, lid);
    float pupil = length((e - vec2(-.045, -.035)) * vec2(2.3, 1.)) - .05;
    float w = .66 * grin + .001, x = q.x / w;
    float low = -.36 + .40 * q.x * q.x * 1.35, high = -.13 + .27 * q.x * q.x * 1.1;
    float mouth = max(max(low - q.y, q.y - high), abs(q.x) - w * (1. - .0 * x));
    float teeth = smoothstep(.010, .022, abs(fract(q.x * 6.5 + .5) - .5) / 6.5) * smoothstep(.006, .016, abs(q.y - mix(low, high, .5)));
    vec3 c = vec3(0);
    float soft = .006;
    float seen = smoothstep(soft, -soft, eye) * step(.001, eyes);
    c += seen * mix(ROSE * 1.25, vec3(1., .93, .97), smoothstep(.01, -.01, pupil));
    c += ROSE * .32 * eyes * exp(-max(eye, 0.) * 11.);
    float bite = smoothstep(soft, -soft, mouth) * step(.01, grin);
    c += bite * mix(PLUM * .5, LILAC * 1.1, teeth);
    c += VIOLET * .30 * grin * exp(-max(mouth, 0.) * 9.);
    return vec4(c, max(seen, bite));
}

vec3 sky(vec3 dir, bool rich) {
    float t = Mood.y;
    vec3 p = dir * 2.3 + vec3(0, t * .03, 0);
    float warp = cloud(p + t * .05, 3);
    float n = cloud(p * 1.5 + warp * 2.6, rich ? 5 : 3);
    float ridge = pow(clamp(1. - abs(n - .47) * 7., 0., 1.), 3.);
    float body = smoothstep(.40, .74, n);
    vec3 c = mix(INK, PLUM, body * .95) + VIOLET * body * body * .62 + LILAC * ridge * body * .55;
    c += VIOLET * .22 * exp(-abs(dir.y) * 7.);          // a glow on the horizon
    if (rich) {
        vec3 g = dir * 95., cell = floor(g);
        float h = hash(cell);
        vec3 d = fract(g) - .5;
        c += step(.985, h) * LILAC * (1. - body) * exp(-dot(d, d) * 26.) * (1.1 + .8 * sin(t * 4. + h * 900.));
    }
    vec4 f = face(dir);
    return mix(c, f.rgb, f.a) + f.rgb * (1. - f.a);
}

// Cheap version for the mirror: a dark ball with a bright edge.
vec3 reflectedHole(vec3 from, vec3 dir, vec3 back) {
    if (Hole.w <= 0.) return back;
    vec3 to = Hole.xyz - from;
    float along = dot(to, dir);
    if (along <= 0.) return back;
    float b = length(to - dir * along) / Hole.w;
    vec3 c = back * smoothstep(.95, 1.1, b);
    return c + Spin.w * (LILAC * exp(-abs(b - 1.25) * 7.) + VIOLET * .75 * exp(-max(b - 1.2, 0.) * 1.1));
}

vec3 mirror(vec3 dir) {
    vec3 p = dir * (Mood.x / dir.y);
    float far = length(p);
    vec3 flow = vec3(p.xz * 1.6, Mood.y * .7);
    vec2 wave = vec2(noise(flow), noise(flow + 9.)) - .5;
    // Rings run over the floor from under the ball.
    vec2 from = p.xz - Hole.xz;
    float ring = sin(length(from) * 7. - Mood.y * 9.) * exp(-length(from) * .55) * step(.001, Hole.w);
    wave = wave * .07 + normalize(from + .001) * ring * .035;
    vec3 up = normalize(vec3(dir.x + wave.x, -dir.y + .01, dir.z + wave.y));
    vec3 c = reflectedHole(p, up, sky(up, false));
    for (int i = 1; i <= 26; i++) {
        float s = Mood.w * (.02 + .0042 * float(i * i));
        vec3 q = p + up * s, v = onScreen(q);
        float depth;
        if (inside(v.xy) && creature(v.xy, depth) && abs(depth - length(q)) < .10 + s * .16) { c = mix(c, sceneAt(v.xy) * vec3(.50, .38, .72), .85); break; }
    }
    float glance = pow(1. - abs(dir.y), 3.);
    return c * mix(.42, .9, glance) * exp(-far * .004) + PLUM * .05;
}

vec3 realm(vec3 dir, bool rich) { return dir.y < -.004 ? mix(mirror(dir), sky(vec3(dir.x, 0, dir.z), false), smoothstep(-.03, -.004, dir.y)) : sky(dir, rich); }

vec3 lit(vec2 p, vec3 c, vec3 where, float k) {
    vec3 n = normalize(cross(dFdx(where), dFdy(where)));
    if (dot(n, where) > 0.) n = -n;
    vec3 to = Hole.xyz - where;
    float near = Hole.w > 0. ? Spin.w * 1.5 / (1. + dot(to, to) * .9) : 0.;
    float facing = .25 + .75 * max(dot(n, normalize(to)), 0.);
    float rim = pow(1. - abs(dot(n, normalize(where))), 2.);
    vec3 dim = c * vec3(.40, .33, .58);
    return mix(c, dim + c * LILAC * near * facing * 1.7 + VIOLET * (near * facing * .25 + rim * .28), k);
}

vec3 flat_(vec3 p) { return p + Pull.xyz * dot(p, Pull.xyz) * (1. / Pull.w - 1.); }

// Blocks of the ground and sparks that spiral into the ball. Returns how far the nearest one is, or -1.
float falling(vec3 ray, out vec3 c) {
    float best = 1e9, reach = Mood.w * 2.3, R = max(Hole.w, .02);
    c = vec3(0);
    for (int i = 0; i < 12; i++) {
        float k = float(i), run = Mood.y / 1.35 + hash(vec3(k, 2., 3.)), u = fract(run), seed = floor(run) * 7. + k;
        float r = mix(reach * (.6 + .4 * hash(vec3(seed, 1., 5.))), R, pow(u, 2.4));
        float a = hash(vec3(seed, 4., 4.)) * 6.283 - u * 1.3 - 6. * pow(u, 4.);
        float high = mix(Mood.x + .05, Hole.y + (hash(vec3(seed, 9., 1.)) - .3) * r * .6, smoothstep(0., .55, u));
        vec3 p = vec3(Hole.x + cos(a) * r, high, Hole.z + sin(a) * r);
        float s = Mood.w * (.045 + .075 * hash(vec3(seed, 6., 2.))) * smoothstep(0., .12, u) * (1. - .85 * u * u * u) * Soil.w;
        if (s < .004 || length(p - ray * dot(p, ray)) > s * 1.8) continue;
        float y = u * 9. + seed, x = u * 6. + seed * 2.;
        mat3 m = mat3(cos(y), 0, sin(y), 0, 1, 0, -sin(y), 0, cos(y)) * mat3(1, 0, 0, 0, cos(x), -sin(x), 0, sin(x), cos(x));
        vec3 o = -p * m, d = ray * m, e = 1. / d, lo = -o * e - abs(e) * s, hi = -o * e + abs(e) * s;
        float near = max(max(lo.x, lo.y), lo.z), end = min(min(hi.x, hi.y), hi.z);
        if (near > end || near < .05 || near > best) continue;
        best = near;
        vec3 n = m * (-sign(d) * step(lo.yzx, lo) * step(lo.zxy, lo)), to = Hole.xyz - p;
        vec3 q = (o + d * near) / s;
        float grain = .75 + .5 * hash(floor(q * 2.5 + 20.) + seed);
        float light = max(dot(n, normalize(to)), 0.) / (.25 + dot(to, to) * 1.2);
        c = Soil.rgb * grain * (.16 + .10 * max(n.y, 0.)) + (Soil.rgb * .6 + .4) * LILAC * light * .8 + VIOLET * .8 * u * u;
    }
    return best > 1e8 ? -1. : best;
}

vec3 sparks(vec3 ray, float stop, float along, float ring) {
    vec3 c = vec3(0);
    for (int i = 0; i < 16; i++) {
        float k = float(i), run = Mood.y / .7 + hash(vec3(k, 12., 3.)), u = fract(run), seed = floor(run) * 5. + k * 3.;
        vec3 a = normalize(vec3(hash(vec3(seed, 1., 1.)), hash(vec3(seed, 2., 2.)), hash(vec3(seed, 3., 3.))) - .5), b = normalize(cross(a, Spin.xyz + .01));
        float w = u + .07;
        vec3 p = Hole.xyz + (a * cos(u * u * 5.) + b * sin(u * u * 5.)) * Hole.w * mix(9., 1.4, pow(u, 1.5));
        vec3 q = Hole.xyz + (a * cos(w * w * 5.) + b * sin(w * w * 5.)) * Hole.w * mix(9., 1.4, pow(min(w, 1.), 1.5));
        vec3 s = beside(ray, p, q);
        if (s.y < 0. || s.y > 1. || s.z < 0. || s.z > stop || s.z > along && ring < 2.6) continue;
        float wide = Hole.w * .075;
        c += mix(VIOLET, LILAC, u) * exp(-pow(s.x / wide, 2.)) * s.y * smoothstep(0., .25, u) * 1.6;
    }
    return c;
}

void main() {
    vec2 uv = at;
    float since = Blast.w;
    vec3 hit = onScreen(Blast.xyz);
    if (since >= 0. && hit.z > 0.) {
        vec2 away = uv - hit.xy;
        uv = clamp(uv + away * .55 * pow(clamp(1. - since / 7., 0., 1.), 2.) * exp(-length(away) * 2.2), .001, .999);
    }
    float d = depthAt(uv), far;
    bool alive = creature(uv, far);
    vec3 where = place(uv, d), ray = normalize(place(uv, 1.));
    float reach = d >= 1. ? 16. + 44. * clamp(ray.y * 1.15, 0., 1.) : min(length(where - Realm.xyz), 60.);
    float edge = Realm.w - reach + (noise((d >= 1. ? ray * 9. : where * 1.3) + Mood.y * 2.) - .5) * (d >= 1. ? 5. : .9);
    float in_ = Realm.w > 0. ? smoothstep(-.05, .25, edge) : 0.;

    // The path of the light past the hole.
    vec3 dir = ray, glow = vec3(0);
    float veil = 1., along = dot(Hole.xyz, ray), R = Hole.w;
    bool caught = false, bent = false;
    // The march runs in a space where the long ball is round.
    vec3 from = flat_(-Hole.xyz), way = normalize(flat_(ray));
    float ahead = -dot(from, way), miss = length(from + way * ahead), ring = R > 0. ? miss / R : 99., t = Mood.y;
    bool front = alive && far < along - R * .6 && !(Trail.w > 0. && along - far < 1.5);
    if (R > .004 && along > 0. && ring < 11. && !front) {
        bent = true;
        vec3 p = from + way * max(ahead - 9. * R, 0.), v = way, k = cross(p, v);
        float h2 = dot(k, k);
        vec3 side = normalize(cross(Spin.xyz, vec3(.3, .2, .9))), other = cross(Spin.xyz, side);
        for (int i = 0; i < 70; i++) {
            float r = length(p);
            if (r < R) { caught = true; break; }
            if (r > 9.2 * R && dot(p, v) > 0.) break;
            float ds = clamp(r * .15, .05 * R, 1.1 * R);
            v += -1.5 * R * h2 * p / pow(r, 5.) * ds;
            vec3 old = p;
            p += v * ds;
            float a = dot(old, Spin.xyz), b = dot(p, Spin.xyz);
            if (a * b < 0.) {
                vec3 q = mix(old, p, a / (a - b));
                float rr = length(q) / R;
                if (rr > 1.5 && rr < 5.2) {
                    float turn = atan(dot(q, other), dot(q, side));
                    // The inside turns faster. Two flows take turns, or they would wind up into smooth rings that seem to stand still.
                    float speed = 17. / pow(rr, 1.2), gas = 0.;
                    for (int j = 0; j < 2; j++) {
                        float f = fract(t / .9 + float(j) * .5), swirl = turn + speed * (f - .5) * .9;
                        vec3 n = vec3(cos(swirl) * rr * 1.5, sin(swirl) * rr * 1.5, rr * 1.3 + float(j) * 7.);
                        gas += (noise(n) * .6 + noise(n * 2.7) * .5) * (1. - abs(2. * f - 1.));
                    }
                    // Two arms and a hot lump go round as one.
                    float arm = pow(.5 + .5 * cos(2. * (turn - 2.3 * log(rr) + t * 6.5)), 2.5);
                    float lump = pow(.5 + .5 * cos(turn + t * 10.), 14.) * exp(-pow((rr - 2.1) * 2.2, 2.));
                    float fade = smoothstep(1.5, 1.8, rr) * smoothstep(5.2, 2.4, rr);
                    float heat = pow(clamp((3.3 - rr) / 1.7, 0., 1.), 2.);
                    float beam = 1. + .75 * dot(normalize(cross(Spin.xyz, q)), -ray);   // brighter where it comes toward us
                    vec3 c = mix(VIOLET, vec3(1., .93, 1.), clamp(heat * (.3 + arm) + lump, 0., 1.)) * (.25 + heat + 1.1 * arm) * beam * smoothstep(.2, .8, gas) * 1.5 + lump * LILAC * 3.;
                    float dense = fade * Spin.w * (smoothstep(.25, .6, gas) * (.22 + .78 * arm) + lump);
                    dense = min(dense, 1.);
                    glow += veil * c * dense;
                    veil *= 1. - .82 * dense;
                }
            }
        }
        dir = normalize(mix(ray, normalize(v + Pull.xyz * dot(v, Pull.xyz) * (Pull.w - 1.)), smoothstep(7., 3.4, ring)));  // far light goes straight, so bodies stay readable
        // What lies behind is dragged round, and waves of it run inward.
        vec3 center = normalize(Hole.xyz), out_ = normalize(ray - center * dot(ray, center) + 1e-5);
        float hold = Spin.w * smoothstep(10., 3., ring) * smoothstep(2.2, 3.2, ring) * R / max(along, .1);
        dir = normalize(dir + out_ * hold * .55 * sin(ring * 3.2 + t * 17.) + cross(center, out_) * hold * 1.5);
        glow += Spin.w * veil * LILAC * .7 * exp(-abs(ring - 2.62) * 14.);
        // Rings of light close in on it, one after the other.
        for (int i = 0; i < 2; i++) {
            float u = fract(t / .8 + float(i) * .5), at_ = 9. - 6.3 * u * u;
            glow += Spin.w * veil * VIOLET * .55 * u * smoothstep(1., .9, u) * exp(-abs(ring - at_) * (3. + 5. * u));
        }
        glow = glow / (1. + .28 * glow);
    }

    vec3 c, here = alive ? lit(uv, sceneAt(uv) * mix(1. - Mood.z, 1., in_), where, in_) : vec3(0);
    if (caught) c = vec3(0);
    else if (bent && !front) {
        vec3 v = onScreen(dir * max(far, along + 3.));
        float there;
        bool someone = inside(v.xy) && creature(v.xy, there) && there > along;
        vec3 plain = sceneAt(inside(v.xy) ? v.xy : uv) * (1. - Mood.z);
        // The same light as on the rest of the body, so no edge shows where the bending starts.
        vec3 gap = Hole.xyz - dir * there;
        vec3 body = sceneAt(v.xy) * mix(vec3(1. - Mood.z), vec3(.40, .33, .58) + LILAC * Spin.w * 1.5 / (1. + dot(gap, gap) * .9), in_);
        c = someone ? alive ? mix(here, body, smoothstep(7., 4., ring)) : body : in_ > 0. ? mix(plain, realm(dir, true), in_) : plain;
    } else if (alive) c = here;
    else {
        vec3 plain = sceneAt(uv) * (1. - Mood.z);
        c = in_ > 0. ? mix(plain, realm(ray, true), in_) : plain;
    }
    c = c * veil + glow;
    // Light around the ball, and the streak it leaves in flight.
    if (R > .004 && along > 0. && !front) c += Spin.w * VIOLET * .42 * exp(-max(miss / R - 2., 0.) * .75) * (caught ? 0. : 1.);
    if (Trail.w > 0.) {
        vec3 a = Trail.xyz, ab = Hole.xyz - a;
        vec3 n = cross(ray, ab);
        float gap = abs(dot(a, n)) / max(length(n), .0001);
        vec3 m = cross(ab, n);
        float t = dot(a, m) / dot(ray, m);
        float u = dot(ray * t - a, ab) / dot(ab, ab);
        float width = Hole.w * (.25 + 1.5 * u);
        if (u > 0. && u < 1. && t > 0. && !(alive && far < t)) {
            float core = exp(-pow(gap / (width * .35), 2.)), wide = exp(-pow(gap / width, 2.) * 1.6);
            float torn = .45 + .9 * noise(vec3(u * 14. - Mood.y * 30., gap / width * 3., 2.));
            torn *= smoothstep(1.8 * R, 3.4 * R, length(ray * t - Hole.xyz));
            c += Trail.w * u * torn * (LILAC * core * 1.3 + VIOLET * wide * .9);
        }
    }
    if (R > .004 && along > 0. && Spin.w > 0. && ring < 14.) c += Spin.w * sparks(ray, alive ? far : 1e9, along, ring);
    if (Soil.w > 0. && length(Hole.xyz - ray * along) < 3.2 * Mood.w) {
        vec3 stone;
        float near = falling(ray, stone);
        if (near > 0. && (!alive || near < far) && (near < along || ring > 2.6) && (d >= 1. || near < length(where))) c = stone;
    }
    // The rim of the realm as it opens, and as it is pulled back in.
    if (Realm.w > 0. && Realm.w < 60.) {
        float rim = exp(-abs(edge) * 2.6) * (d >= 1. ? .6 : 1.);
        c += rim * (VIOLET * 1.1 + LILAC * exp(-abs(edge) * 9.));
    }
    if (since >= 0.) {
        float ring = length(ray * dot(Blast.xyz, ray) - Blast.xyz), age = since;
        c += LILAC * 2.2 * exp(-ring * (1.3 + age * .9)) * exp(-age * .33);
        float wave = age * .95;
        c += VIOLET * 1.6 * exp(-pow((ring - wave) / (.10 + .05 * age), 2.)) * exp(-age * .22);
        // One printed frame at the hit: everybody is a black shape.
        if (age < 1.6) c = alive ? INK : mix(VIOLET * .8, vec3(1., .96, 1.), exp(-ring * .28));
    }
    vec2 off = at - .5;
    c *= 1. - dot(off, off) * .9 * max(in_, Mood.z);
    fragColor = vec4(c, 1.);
}
