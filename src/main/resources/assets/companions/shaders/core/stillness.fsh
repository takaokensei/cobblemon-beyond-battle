#version 150
// Articuno's Blizzard. Frost over the real ground, a polar sky, a storm with depth, and then not one flake moves.
#moj_import <companions:scene.glsl>
uniform vec4 Actor;  // the partner, its size
uniform vec4 Goal;   // the target, ticks since the hit or -1
uniform vec4 Beat;   // reach of the frost, thickness of the storm, clock of the wind, how still time stands
uniform vec4 Ice;    // how far the crystals grew, cracks in them, how much of the sky turned
uniform vec4 Mood;   // height of the floor, seconds, darkness, size
in vec2 at;
out vec4 fragColor;

const vec3 NIGHT = vec3(.008, .022, .055), SEA = vec3(.03, .15, .26), CYAN = vec3(.36, .84, 1.), MINT = vec3(.22, 1., .66), SNOW = vec3(.90, .97, 1.), DUSK = vec3(.55, .32, .95);

vec3 polar(vec3 dir) {
    vec3 c = mix(SEA, NIGHT, smoothstep(0., .55, dir.y));
    vec3 g = dir * 110., d = fract(g) - .5;
    float h = hash(floor(g));
    c += step(.982, h) * SNOW * exp(-dot(d, d) * 30.) * (1.1 + .5 * sin(Beat.z * 30. + h * 900.)) * smoothstep(.02, .2, dir.y);
    if (dir.y > .01) {
        // Curtains of light: a few sheets, one above the other.
        for (int i = 0; i < 9; i++) {
            float k = float(i);
            vec2 p = dir.xz / (dir.y + .22) * (1.3 + k * .075);
            float fold = noise(vec3(p * 1.1, Beat.z * .22)) * 2.6;
            float band = pow(1. - abs(sin(p.x * 1.1 + p.y * .7 + fold)), 7.);
            float ray = .45 + .9 * noise(vec3((p.x - p.y) * 9., fold * 3., Beat.z * .6));
            c += mix(MINT, DUSK, k / 8.) * band * ray * .17 * exp(-k * .12) * smoothstep(.02, .22, dir.y);
        }
    }
    return c + CYAN * .10 * exp(-abs(dir.y) * 8.);
}

float ridge(vec3 p) { return 1. - abs(noise(p) * 2. - 1.); }

vec3 frosted(vec3 c, vec3 where, vec3 ray, float far, float k) {
    vec3 n = normalOf(where), p = where - Actor.xyz;
    // Long straight cracks, and finer ones here and there.
    vec2 flat_ = abs(n.y) > .5 ? p.xz : vec2(p.x + p.z, p.y);
    float thin = .010 + far * .0016;
    float crack = smoothstep(thin * 1.6, thin * .3, piece(flat_ * .42).z) + .7 * smoothstep(thin * 2.4, thin * .6, piece(flat_ * 1.25 + 7.).z) * smoothstep(.42, .62, noise(p * .6));
    float rime = cloud(p * 2.2, 4);
    vec3 ice = mix(vec3(.10, .30, .44), vec3(.55, .80, .92), rime * .75) * (.45 + .75 * luma(c));
    ice = mix(ice, SNOW * .80, smoothstep(.45, .75, rime) * max(n.y, 0.) * .8);
    ice += mix(CYAN, SNOW, .3) * crack * .42;
    vec3 back = reflect(ray, normalize(n + (vec3(noise(p * 5.), 0., noise(p * 5. + 9.)) - .5) * .12));
    float glance = .10 + .9 * pow(1. - abs(dot(n, ray)), 4.);
    ice += polar(normalize(back + vec3(0, .02, 0))) * glance * 1.1 * max(n.y, 0.);
    float glint = hash(floor(p * 14.) + floor(ray * 30.));
    ice += SNOW * step(.9965, glint) * .9 * exp(-far * .05);
    return mix(c, ice, k);
}

// Crystals: six-sided, leaning outwards, sharp.
const int SPIKES = 9;
float spike(vec3 p, int i, out float along) {
    float k = float(i), a = k * 2.399 + .6, lean = i == 0 ? .05 : .22 + .42 * hash(vec3(k, 2., 7.));
    float tall = (i == 0 ? 3.3 : mix(1.3, 2.7, hash(vec3(k, 5., 1.)))) * Ice.x, wide = i == 0 ? .74 : .26 + .26 * hash(vec3(k, 9., 3.));
    vec3 foot = i == 0 ? vec3(0) : vec3(cos(a), 0, sin(a)) * (.55 + .5 * hash(vec3(k, 4., 4.)));
    vec3 up = normalize(vec3(cos(a) * lean, 1., sin(a) * lean)), right = normalize(cross(up, vec3(.2, .1, 1.))), ahead = cross(right, up);
    p -= foot;
    along = dot(p, up) / max(tall, .01);
    vec2 q = abs(vec2(dot(p, right), dot(p, ahead)));
    float six = max(q.x * .866 + q.y * .5, q.y), slim = wide * min(1., (1. - along) * 2.6) * min(1., .55 + Ice.x);
    return max((six - slim) * .80, -dot(p, up) - .6);
}
float crystals(vec3 p) {
    float d = 99., a;
    for (int i = 0; i < SPIKES; i++) d = min(d, spike(p, i, a));
    return d;
}

vec4 snow(vec3 ray, float far) {
    vec3 wind = vec3(7.5, -2.6, 3.4);
    float sum = 0., fog = 0.;
    for (int i = 0; i < 9; i++) {
        float t = 2.0 * pow(1.36, float(i));
        if (t > far) break;
        float grid = .55 + .10 * float(i);
        vec3 p = (ray * t - Actor.xyz - wind * Beat.z * (1. + .06 * float(i))) / grid;
        // In the wind a flake is a streak. When time stops it is a round dot.
        vec3 w = normalize(wind), cell = floor(p), f = fract(p) - .5;
        vec3 shift = (vec3(hash(cell), hash(cell + 11.), hash(cell + 23.)) - .5) * .5;
        vec3 q = f - shift;
        q -= ray * dot(q, ray);
        float way = dot(q, w);
        q -= w * way * mix(.72, 0., Beat.w);
        float size = (.030 + .050 * hash(cell + 41.)) * mix(1., .85, Beat.w);
        float seen = step(hash(cell + 3.), Beat.y * .75);
        sum += seen * smoothstep(size, size * .35, length(q)) * (1. - .055 * float(i));
    }
    return vec4(SNOW, clamp(sum, 0., 1.));
}

void main() {
    vec2 uv = at;
    float since = Goal.w, size = Mood.w;
    vec3 mark = onScreen(Goal.xyz);
    if (since >= 0. && mark.z > 0.) {
        vec2 away = uv - mark.xy;
        uv = clamp(uv + away * .28 * pow(clamp(1. - since / 6., 0., 1.), 2.) * exp(-length(away) * 1.8), .001, .999);
    }
    float d = depthAt(uv), far;
    bool alive = creature(uv, far);
    vec3 ray = normalize(place(uv, 1.)), where = place(uv, d), c = sceneAt(uv);
    bool open = d >= 1. || far > 180.;
    if (open) {
        far = 1e5;
        float in_ = Ice.z * 1.5 - .25 - max(ray.y, 0.) + (noise(ray * 6.) - .5) * .3;
        c = mix(c * (1. - Mood.z), polar(ray), Ice.z > 0. ? smoothstep(-.1, .25, in_) : 0.);
    } else {
        float edge = Beat.x - length(where - Actor.xyz) + (cloud((where - Actor.xyz) * 1.3, 3) - .45) * 3.4;
        float k = Beat.x > 0. ? smoothstep(0., .5, edge) : 0.;
        vec3 plain = c * (1. - Mood.z) * mix(vec3(1), vec3(.72, .90, 1.12), Ice.z);
        if (alive) {
            vec3 n = normalOf(where);
            float rim = pow(1. - abs(dot(n, ray)), 2.);
            c = plain * 1.12 + c * CYAN * max(n.y, 0.) * .30 * Ice.z + (CYAN * .34 + MINT * .12) * rim * Ice.z;
            // Rime on whoever stands in it, and much more on the target.
            float near = smoothstep(2.2, .6, length((where - Goal.xyz).xz)) * step(.01, Ice.x);
            c = mix(c, SNOW * (.35 + .6 * luma(c)), smoothstep(.55, .8, cloud((where - Actor.xyz) * 5., 3)) * (.25 * Ice.z + .5 * near));
        } else {
            c = k > 0. ? frosted(plain, where, ray, far, k) : plain;
            if (Beat.x > 0. && Beat.x < 41.) c += (CYAN * .9 + SNOW * .4) * exp(-abs(edge) * 3.2);
        }
        c = mix(c, polar(normalize(vec3(ray.x, .03, ray.z))), (1. - exp(-far * .018)) * Ice.z);
    }
    // The ice that closes around the target.
    vec3 foot = vec3(Goal.x, min(Goal.y, Mood.x + 1.6) == Goal.y ? Mood.x : Goal.y - 1., Goal.z), heart = foot + vec3(0, 1.5, 0);
    if (Ice.x > .01) {
        float b = dot(heart, ray), q = b * b - dot(heart, heart) + 3.0 * 3.0;
        if (q > 0. && b + sqrt(q) > 0.) {
            float t = max(b - sqrt(q), 0.), end = min(b + sqrt(q), far + .05);
            bool hit = false;
            for (int i = 0; i < 56 && t < end; i++) {
                float s = crystals(ray * t - foot);
                if (s < .004) { hit = true; break; }
                t += max(s * .85, .004);
            }
            if (hit && t < far) {
                vec3 p = ray * t - foot;
                vec2 e = vec2(.006, 0);
                vec3 n = normalize(vec3(crystals(p + e.xyy) - crystals(p - e.xyy), crystals(p + e.yxy) - crystals(p - e.yxy), crystals(p + e.yyx) - crystals(p - e.yyx)));
                float edge = abs(crystals(p + n.zxy * .05) + crystals(p - n.zxy * .05)) * 14.;
                vec2 through = clamp(uv + (Project * vec4(n, 0.)).xy * vec2(.5) * .050, .001, .999);
                float deep;
                bool someone = creature(through, deep);
                vec3 behind = someone ? sceneAt(through) * vec3(.50, .78, .98) + CYAN * .05 : polar(normalize(refract(ray, n, .80) + vec3(0, .12, 0))) * .9 + SEA * .35;
                float glance = .06 + .94 * pow(1. - max(dot(n, -ray), 0.), 4.);
                vec3 ice = behind * .95 + polar(normalize(reflect(ray, n) + vec3(0, .15, 0))) * glance * 1.3;
                ice += CYAN * (.13 + .18 * max(n.y, 0.)) + SNOW * pow(max(dot(reflect(ray, n), normalize(vec3(.4, .8, -.3))), 0.), 28.) * .8;
                ice = mix(ice, SNOW, clamp(edge, 0., 1.) * .50);
                ice = mix(ice, SNOW * .9, smoothstep(.9, 0., p.y) * .45 * cloud(p * 6., 3) * 1.6);
                float split = 0.;
                for (int i = 0; i < 6; i++) {
                    float k = float(i);
                    vec3 cut = normalize(vec3(hash(vec3(k, 1., 2.)), hash(vec3(k, 3., 4.)) * .9, hash(vec3(k, 5., 6.))) - .5);
                    float line = abs(fract(dot(p, cut) * 1.15 + k * .37) - .5) / 1.15;
                    split += smoothstep(.016, .004, line) * step(.48, noise(p * 2.1 + k * 9.));
                }
                split *= smoothstep(0., .25, Ice.y * 1.25 - length(p - vec3(0, 1, 0)) * .30);
                ice += SNOW * min(split, 1.) * 1.3;
                c = ice;
                far = t; alive = false;
            }
        }
    }
    vec4 flakes = snow(ray, far);
    c = mix(c, mix(SEA, SNOW, .42), clamp(Beat.y * (1. - Beat.w) * (1. - exp(-min(far, 60.) * .026)) * .95, 0., .78));
    c = mix(c, flakes.rgb, flakes.a * .92);
    // No time, hardly any color.
    c = mix(c, vec3(luma(c)) * vec3(.86, .97, 1.08), Beat.w * .55);
    if (since >= 0.) {
        float off = length(cross(ray, Goal.xyz));
        // Splinters.
        for (int i = 0; i < 46; i++) {
            float k = float(i), a = k * 2.399, rise = hash(vec3(k, 1., 1.)), fast = .30 + .55 * hash(vec3(k, 2., 2.));
            vec3 to = heart + vec3(cos(a) * (1. - .5 * rise), rise * 1.1 - .15, sin(a) * (1. - .5 * rise)) * (.5 + 3.4 * (1. - exp(-since * fast * .32))) - vec3(0, .008 * since * since, 0);
            float b = dot(to, ray);
            if (b < .2 || b > far + .1) continue;
            vec3 o = ray * b - to, x = normalize(cross(ray, vec3(0, 1, 0))), y = cross(x, ray);
            float s = since * (rise - .5) * .9 + k;
            vec2 q = mat2(cos(s), sin(s), -sin(s), cos(s)) * vec2(dot(o, x), dot(o, y));
            float big = (.07 + .17 * hash(vec3(k, 3., 3.))) * (1. - smoothstep(13., 24., since));
            float m = abs(q.x) * 2.2 + abs(q.y);
            if (m < big) c = mix(mix(c, CYAN, .30) + SNOW * .18, SNOW * 1.1, step(q.x, 0.) * .55 + .45 * smoothstep(big * .7, big, m));
        }
        c += SNOW * 1.5 * exp(-off * (1. + since * .6)) * exp(-since * .28);
        float wave = (off - since * 1.1) / (.12 + .07 * since);
        c += CYAN * 1.2 * exp(-wave * wave) * exp(-since * .2);
        if (since < 1.6) c = alive ? vec3(.0, .03, .07) : mix(CYAN * .85, vec3(1), exp(-off * .25));
    }
    vec2 o = at - .5;
    c *= 1. - dot(o, o) * .7 * max(Mood.z, Ice.z * .8);
    fragColor = vec4(c, 1.);
}
