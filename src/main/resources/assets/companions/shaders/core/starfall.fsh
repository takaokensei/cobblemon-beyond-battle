#version 150
// Dragonite's Draco Meteor. The sky burns open onto space and rocks fall out of it. The ground is the real one, and the
// falling rocks light it.
#moj_import <companions:scene.glsl>
uniform vec4 Actor;  // chest of the partner, its size
uniform vec4 Goal;   // the target, ticks since the hit or -1
uniform vec4 Gate;   // the burning ring up there, its radius
uniform vec4 Rock0, Rock1, Rock2, Rock3, Rock4, Rock5; // place and radius, or minus the heat left where one came down
uniform vec4 Beam;   // mouth, strength of the light it breathes up
uniform vec4 Beat;   // how high the light got, how open the sky is, ember in the mouth
uniform vec4 World;  // direction of the planet
uniform vec4 Mood;   // height of the floor, seconds, darkness, size
in vec2 at;
out vec4 fragColor;

const vec3 NIGHT = vec3(.006, .009, .030), INDIGO = vec3(.09, .08, .30), FIRE = vec3(1., .36, .07), GOLD = vec3(1., .74, .30), WHITE = vec3(1., .95, .84), TEAL = vec3(.16, .55, .75);

vec3 stars(vec3 dir, float scale, float rare) {
    vec3 g = dir * scale, d = fract(g) - .5;
    float h = hash(floor(g));
    return step(rare, h) * mix(vec3(.75, .85, 1.), GOLD, fract(h * 517.)) * exp(-dot(d, d) * 30.) * (1.2 + .6 * sin(Mood.y * 5. + h * 900.));
}

vec4 planet(vec3 dir) {
    vec3 to = World.xyz, right = normalize(cross(to, vec3(0, 1, 0))), up = cross(right, to);
    float ahead = dot(dir, to);
    if (ahead < .3) return vec4(0);
    vec2 q = vec2(dot(dir, right), dot(dir, up)) / ahead / .27;
    float r = length(q);
    vec4 c = vec4(TEAL * .20 * exp(-max(r - 1., 0.) * 5.), 0.);
    vec3 sun = normalize(vec3(-.65, .55, .5));
    if (r < 1.) {
        vec3 n = vec3(q, sqrt(1. - r * r));
        float band = n.y * 5. + cloud(n * 3. + vec3(Mood.y * .02, 0, 0), 4) * 2.4;
        vec3 ground = mix(vec3(.15, .10, .34), mix(vec3(.60, .30, .30), vec3(.95, .68, .45), .5 + .5 * sin(band * 2.1)), .5 + .5 * sin(band));
        float day = smoothstep(-.15, .7, dot(n, sun));
        c = vec4(ground * (day * .95 + .03) + TEAL * pow(1. - n.z, 3.) * (.25 + day), smoothstep(1., .985, r));
    }
    // Its ring, in front below and behind above.
    vec2 e = mat2(.95, .31, -.31, .95) * q;
    e.y *= 4.6;
    float rr = length(e);
    float ring = smoothstep(1.35, 1.42, rr) * smoothstep(2.25, 2.1, rr) * (.45 + .55 * noise(vec3(rr * 17., 2., 5.)));
    if (e.y > 0. && r < 1.) ring = 0.;
    vec3 dust = mix(vec3(.55, .45, .65), GOLD, .4) * .8;
    return vec4(mix(c.rgb, dust, ring * .8), max(c.a, ring * .8));
}

vec3 space(vec3 dir) {
    float belt = dot(dir, normalize(vec3(.45, .62, -.64)));
    float dust = cloud(dir * 3.2, 5), thick = exp(-belt * belt * 9.);
    vec3 c = mix(NIGHT, INDIGO, .35 * thick + .25 * smoothstep(.4, .8, dust));
    c += (INDIGO * 1.1 + vec3(.35, .12, .28)) * thick * smoothstep(.35, .85, dust) + vec3(.55, .42, .50) * thick * pow(smoothstep(.45, .9, dust), 2.);
    c *= 1. - .6 * thick * smoothstep(.55, .7, cloud(dir * 6. + 4., 4));
    c += stars(dir, 60., .990) * 1.3 + stars(dir, 130., .975) * .8;
    c += FIRE * .16 * exp(-abs(dir.y) * 9.);
    vec4 p = planet(dir);
    return mix(c, p.rgb, p.a) + p.rgb * (1. - p.a);
}

vec3 flame(float heat) { return mix(mix(vec3(.45, .05, .02), FIRE, clamp(heat * 1.8, 0., 1.)), WHITE, clamp(heat * 1.7 - .75, 0., 1.)); }

// One rock: a lump with lava in its cracks, fire on its face and a tail behind it.
void rock(vec4 R, vec3 ray, inout vec3 c, inout float far) {
    if (R.w <= 0.) return;
    vec3 back = normalize(Gate.xyz - R.xyz);
    float b = dot(R.xyz, ray), miss = length(R.xyz - ray * b) / R.w;
    vec3 tail = R.xyz + back * min(R.w * 15., length(Gate.xyz - R.xyz));
    vec3 s = beside(ray, R.xyz, tail);
    if (s.y > -.05 && s.y < 1. && s.z > 0. && s.z < far) {
        float u = clamp(s.y, 0., 1.), wide = R.w * (1.25 - .75 * u);
        vec3 p = ray * s.z - R.xyz;
        float lick = cloud(vec3(s.x / R.w * 2.2, u * 9. + Mood.y * 9., R.w * 30.) + p * .05, 4);
        float heat = (1. - u) * (1. - u) * exp(-pow(s.x / wide, 2.) * 2.1) * (.35 + 1.5 * lick);
        c = c * (1. - .55 * clamp(heat, 0., 1.)) + flame(heat) * heat * 1.9 * smoothstep(-.05, .04, s.y);
    }
    if (b > 0. && miss < 1.45 && b - R.w < far) {
        vec3 to = ray * (b - R.w * sqrt(max(1.45 * 1.45 - miss * miss, 0.))) - R.xyz;
        float step_ = 0.; bool hit = false; vec3 p = to / R.w;
        for (int i = 0; i < 14; i++) {
            vec3 n = normalize(p);
            float d = length(p) - .78 - .42 * noise(n * 2.6 + R.w * 40. + vec3(Mood.y * .7)) ;
            if (d < .015) { hit = true; break; }
            p += ray * d * .85; step_ += d;
            if (step_ > 3.2) break;
        }
        if (hit && dot(p * R.w + R.xyz, ray) < far) {
            vec3 n = normalize(p), q = n * 5. + R.w * 40. + Mood.y * .7;
            float crack = pow(1. - abs(noise(q) * 2. - 1.), 9.), front = max(dot(n, -back), 0.);
            float rough = noise(q * 3.);
            c = vec3(.085, .055, .055) * (.5 + rough) + flame(.75 + .3 * rough) * (crack * 1.1 + pow(front, 3.) * (.25 + .7 * rough)) + FIRE * pow(1. - abs(dot(n, ray)), 3.) * .8;
            far = dot(p * R.w + R.xyz, ray);
        }
    }
    if (b > 0. && b < far + R.w) c += FIRE * .55 * exp(-max(miss - .9, 0.) * 1.5) + GOLD * .25 * exp(-max(miss - .9, 0.) * 4.);
}

// What a rock does to the ground: light while it falls, lava cracks where it came down.
vec3 warm(vec4 R, vec3 where, vec3 n) {
    vec3 to = R.xyz - where;
    if (R.w > 0.) return mix(FIRE, GOLD, .35) * R.w * 16. / (3. + dot(to, to)) * (.3 + .7 * max(dot(n, normalize(to)), 0.));
    return vec3(0);
}
vec3 burnt(vec4 R, vec3 where, vec3 n, vec3 c) {
    if (R.w >= 0.) return c;
    float heat = -R.w, d = length((where - R.xyz).xz), wide = R.w < -.9 || Goal.w >= 0. && distance(R.xyz, Goal.xyz) < .1 ? 4.2 : 2.0;
    vec3 p = vec3((where - Actor.xyz).xz * 1.5, 3.);
    float vein = pow(1. - abs(noise(p) * 2. - 1.), 7.) + .7 * pow(1. - abs(noise(p * 2.3 + 7.) * 2. - 1.), 8.);
    float in_ = smoothstep(wide, wide * .25, d + noise(p * 1.5) * .9) * step(abs(where.y - Mood.x), 1.6);
    c *= 1. - .7 * in_ * clamp(heat * 2.5, 0., 1.);
    return c + flame(.35 + heat * .6) * vein * in_ * heat * 2.4 + FIRE * heat * .8 * exp(-d * .8);
}

void main() {
    vec2 uv = at;
    float since = Goal.w, size = Mood.w;
    vec3 mark = onScreen(Goal.xyz);
    if (since >= 0. && mark.z > 0.) {
        vec2 away = uv - mark.xy;
        uv = clamp(uv - away * .30 * pow(clamp(1. - since / 6., 0., 1.), 2.) * exp(-length(away) * 1.5), .001, .999);
    }
    float d = depthAt(uv), far;
    bool alive = creature(uv, far);
    vec3 ray = normalize(place(uv, 1.)), where = place(uv, d), c = sceneAt(uv);
    bool open = d >= 1. || where.y - Mood.x > 70. || far > 180.;
    vec3 gate = normalize(Gate.xyz);
    if (open) {
        far = 1e5;
        float turn = acos(clamp(dot(ray, gate), -1., 1.));
        float edge = Beat.y * 3.9 - .25 - turn + (cloud(ray * 5. + Mood.y * .25, 3) - .45) * .9;
        vec3 plain = c * (1. - Mood.z) * mix(vec3(1), vec3(1., .62, .42), Beat.y);
        float in_ = Beat.y > 0. ? smoothstep(0., .05, edge) : 0.;
        c = in_ > 0. ? mix(plain, space(ray), in_) : plain;
        if (Beat.y > 0. && Beat.y < 1.) c += flame(.55) * exp(-abs(edge) * 15.) * 1.4 + FIRE * .30 * exp(-abs(edge) * 4.);
    } else {
        vec3 n = normalOf(where), plain = c;
        vec3 heat = warm(Rock0, where, n) + warm(Rock1, where, n) + warm(Rock2, where, n) + warm(Rock3, where, n) + warm(Rock4, where, n) + warm(Rock5, where, n);
        vec3 lamp = Actor.xyz + vec3(0, size * .6, 0) - where;
        heat += mix(GOLD, WHITE, .4) * (Beam.w * 1.9 + Beat.z * .9) / (.7 + dot(lamp, lamp) * .5);
        float rim = pow(1. - abs(dot(n, ray)), 2.);
        vec3 night = mix(vec3(1), vec3(.62, .68, 1.15), Mood.z / .72);
        c = plain * (1. - Mood.z * (alive ? .55 : .85)) * night + plain * heat * 1.25;
        c += plain * FIRE * Beat.y * (Gate.w > 0. ? .22 : 0.) * max(dot(n, normalize(Gate.xyz - where)), 0.);
        if (alive) c += mix(TEAL, GOLD, clamp(luma(heat), 0., 1.)) * rim * .28 * Beat.y;
        else {
            c = burnt(Rock0, where, n, c); c = burnt(Rock1, where, n, c); c = burnt(Rock2, where, n, c);
            c = burnt(Rock3, where, n, c); c = burnt(Rock4, where, n, c); c = burnt(Rock5, where, n, c);
        }
        if (since >= 0. && !alive) {
            float run = length((where - Goal.xyz).xz) - since * 1.5;
            c += flame(.8) * 1.3 * exp(-run * run * 1.6) * exp(-since * .16);
        }
        c = mix(c, INDIGO * .5 + FIRE * .10, (1. - exp(-far * .010)) * Beat.y);
    }
    // The ring the rocks come out of.
    if (Gate.w > .01 && ray.y > .01) {
        vec3 p = ray * (Gate.y / ray.y);
        float rr = length(p.xz - Gate.xz) / Gate.w;
        if (Gate.y > 0. && length(p) < far && rr < 2.5) {
            float a = atan(p.z - Gate.z, p.x - Gate.x);
            float fire = cloud(vec3(cos(a + Mood.y) * 3., sin(a + Mood.y) * 3., rr * 4. - Mood.y * 2.), 4);
            c = mix(c, vec3(.05, .01, .02), smoothstep(1., .8, rr) * .8);
            c += flame(.5 + .5 * fire) * exp(-abs(rr - 1.) * 9.) * (.6 + 1.7 * fire) + FIRE * .35 * exp(-abs(rr - 1.) * 2.6);
            float swirl = pow(.5 + .5 * sin(a * 5. + rr * 9. - Mood.y * 6.), 4.);
            c += FIRE * swirl * smoothstep(1., .5, rr) * .5;
        }
    }
    if (Beam.w > 0. || Beat.z > 0.) {
        vec3 tip = mix(Beam.xyz, Gate.xyz, Beat.x);
        vec3 s = beside(ray, Beam.xyz, tip);
        if (Beam.w > 0. && s.y > 0. && s.y < 1. && s.z > 0. && s.z < far) {
            float w = .20 * size * (1. + .25 * sin(s.y * 60. - Mood.y * 50.)) + s.z * .004;
            c += Beam.w * (WHITE * 1.6 * exp(-pow(s.x / w, 2.) * 3.) + GOLD * .9 * exp(-s.x / w * 1.1) + FIRE * .35 * exp(-s.x / w * .35));
        }
        float ball = length(cross(ray, Beam.xyz)) / size, head = length(cross(ray, tip));
        if (length(Beam.xyz) < far + .8 * size) c += max(Beam.w, Beat.z) * (WHITE * 1.5 * exp(-ball * ball * 60.) + GOLD * exp(-ball * 6.) + FIRE * .4 * exp(-ball * 2.4));
        if (Beam.w > 0.) c += Beam.w * (WHITE * exp(-head * 1.6) + GOLD * .6 * exp(-head * .5)) * step(length(tip), far);
    }
    rock(Rock5, ray, c, far); rock(Rock4, ray, c, far); rock(Rock3, ray, c, far); rock(Rock2, ray, c, far); rock(Rock1, ray, c, far); rock(Rock0, ray, c, far);
    if (since >= 0.) {
        float off = length(cross(ray, Goal.xyz));
        // A pillar of fire, and the dome of pressure around it.
        vec3 s = beside(ray, Goal.xyz - vec3(0, 1, 0), Goal.xyz + vec3(0, 13, 0));
        float up = s.y * 13., life = exp(-since * .15), tall = min(since * 2.6, 13.);
        if (s.y > 0. && up < tall && !(alive && far < s.z - .4)) {
            float w = (1.5 + .16 * up + .9 * exp(-up * .8)) * (1. - exp(-since * .7)) * (1. + since * .03);
            float lick = cloud(vec3(s.x * 1.6, up * .9 - Mood.y * 16., s.x * .7 + 3.), 4);
            float heat = exp(-pow(s.x / w, 2.) * 1.6) * (.25 + 1.5 * lick) * life * (1. - up / 13.) * smoothstep(tall, tall - 2., up);
            c = c * (1. - .6 * clamp(heat, 0., 1.)) + flame(heat * 1.3) * heat * 2.4;
        }
        float dome = (off - since * 1.5) / (.14 + .06 * since);
        c += GOLD * 1.3 * exp(-dome * dome) * exp(-since * .24) + WHITE * 1.6 * exp(-off * (.7 + since * .5)) * exp(-since * .3);
        if (since < 1.6) c = alive ? vec3(.03, .005, .0) : mix(FIRE * 1.05, vec3(1., .98, .90), exp(-off * .25));
    }
    vec2 o = at - .5;
    c *= 1. - dot(o, o) * .8 * Mood.z;
    fragColor = vec4(c, 1.);
}
