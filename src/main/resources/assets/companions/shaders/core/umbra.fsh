#version 150
// Gengar's Shadow Ball. A black hole that bends the light behind it, and a realm of its own that swallows the world.
// Places are in blocks from the camera. Creatures are what stands in front of the ground depth, so they stay in the realm.
uniform sampler2D Scene, Depth, Ground;
uniform mat4 Unproject, Project;
uniform vec4 Hole;   // place, radius of the black part
uniform vec4 Spin;   // axis of the disc, its strength
uniform vec4 Trail;  // where the throw began, strength
uniform vec4 Realm;  // center, how far it reaches
uniform vec4 Face;   // direction of the face in the sky, how open it is: eyes up to 1, grin up to 2
uniform vec4 Blast;  // place, ticks since the hit or -1
uniform vec4 Mood;   // height of the floor, seconds, darkness outside the realm, size of the partner
in vec2 at;
out vec4 fragColor;

vec3 sceneAt(vec2 p) { return texture(Scene, p).rgb; }
float depthAt(vec2 p) { return texture(Depth, p).r; }
float groundAt(vec2 p) { return texture(Ground, p).r; }

const vec3 INK = vec3(.012, .004, .030), PLUM = vec3(.16, .035, .30), VIOLET = vec3(.52, .17, .92), LILAC = vec3(.86, .74, 1.0), ROSE = vec3(1.0, .22, .42);

float hash(vec3 p) { p = fract(p * vec3(.1031, .1030, .0973)); p += dot(p, p.yxz + 33.33); return fract((p.x + p.y) * p.z); }
float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3. - 2. * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
        mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + 1.), f.x), f.y), f.z);
}
float cloud(vec3 p, int octaves) {
    float sum = 0., w = .5;
    for (int i = 0; i < octaves; i++) { sum += w * noise(p); p = p.yzx * 2.03 + 7.1; w *= .5; }
    return sum;
}
vec3 place(vec2 p, float depth) { vec4 v = Unproject * vec4(vec3(p, depth) * 2. - 1., 1.); return v.xyz / v.w; }
vec3 onScreen(vec3 p) { vec4 v = Project * vec4(p, 1.); return v.w <= 0. ? vec3(-1) : vec3(v.xy / v.w * .5 + .5, v.w); }
bool inside(vec2 p) { return all(greaterThan(p, vec2(.002))) && all(lessThan(p, vec2(.998))); }
bool creature(vec2 p, out float far) {
    float d = depthAt(p);
    far = length(place(p, d));
    return d < 1. && length(place(p, groundAt(p))) - far > .03;
}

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
    float miss = length(Hole.xyz - ray * along);
    bool front = alive && far < along - R * .6 && !(Trail.w > 0. && along - far < 1.5);
    if (R > .004 && along > 0. && miss < 9. * R && !front) {
        bent = true;
        vec3 p = ray * max(along - 9. * R, 0.) - Hole.xyz, v = ray, k = cross(p, v);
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
                if (rr > 1.5 && rr < 3.6) {
                    float turn = atan(dot(q, other), dot(q, side));
                    float speed = 9. / pow(rr, 1.5);
                    float swirl = turn + Mood.y * speed;
                    float gas = noise(vec3(cos(swirl) * rr * 1.5, sin(swirl) * rr * 1.5, rr * 4.)) * .65 + noise(vec3(cos(swirl) * 3., sin(swirl) * 3., rr * 11.)) * .55;
                    float fade = smoothstep(1.5, 1.8, rr) * smoothstep(3.6, 2.2, rr);
                    float heat = pow(clamp((3.1 - rr) / 1.5, 0., 1.), 2.2);
                    float beam = 1. + .75 * dot(normalize(cross(Spin.xyz, q)), -ray);   // brighter where it comes toward us
                    vec3 c = mix(VIOLET, vec3(1., .93, 1.), heat) * (.30 + 1.15 * heat) * beam * smoothstep(.22, .9, gas) * 1.5;
                    float dense = fade * Spin.w * smoothstep(.2, .6, gas);
                    glow += veil * c * dense;
                    veil *= 1. - .82 * dense;
                }
            }
        }
        dir = normalize(mix(ray, normalize(v), smoothstep(7., 3.4, miss / R)));  // far light goes straight, so bodies stay readable
        float ring = miss / R;
        glow += Spin.w * veil * LILAC * .7 * exp(-abs(ring - 2.62) * 14.);
        glow = glow / (1. + .28 * glow);
    }

    vec3 c;
    if (caught) c = vec3(0);
    else if (bent && !front) {
        vec3 v = onScreen(dir * max(far, along + 3.));
        float there;
        bool someone = inside(v.xy) && creature(v.xy, there) && there > along;
        vec3 plain = sceneAt(inside(v.xy) ? v.xy : uv) * (1. - Mood.z);
        c = someone ? mix(sceneAt(v.xy) * (1. - Mood.z), sceneAt(v.xy) * vec3(.42, .34, .60), in_) : in_ > 0. ? mix(plain, realm(dir, true), in_) : plain;
    } else if (alive) c = lit(uv, sceneAt(uv) * mix(1. - Mood.z, 1., in_), where, in_);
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
