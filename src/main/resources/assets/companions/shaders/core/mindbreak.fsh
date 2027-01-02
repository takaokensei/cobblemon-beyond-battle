#version 150
// Mewtwo's Psychic. The picture is a pane of glass: it cracks, falls away, and behind it the floor folds up into the sky.
#moj_import <companions:scene.glsl>
uniform vec4 Actor;   // head of the partner, its size
uniform vec4 Goal;    // the target, ticks since the hit or -1
uniform vec4 Beat;    // cracks, pieces that fell, how far the floor curled up, how far it broke after the hit
uniform vec4 Squeeze; // rings closing on the target, the wheel behind the head, how hard the target is twisted, glow of the partner
uniform vec4 Mood;    // height of the floor, seconds, darkness, size
in vec2 at;
out vec4 fragColor;

const vec3 VOID = vec3(.006, .008, .034), DEEP = vec3(.045, .06, .26), BLUE = vec3(.20, .42, 1.), PINK = vec3(1., .27, .78), PALE = vec3(.90, .88, 1.);

// Small splinters where the blow fell, large plates far from it.
const float PANE = 4.6, THIN = .42;
vec2 blow = vec2(.5);
vec2 toPane(vec2 uv) { vec2 d = (uv - blow) * vec2(aspect(), 1.); return d * pow(length(d) + 1e-4, -THIN) * PANE; }
vec2 fromPane(vec2 p) { p /= PANE; return p * pow(length(p) + 1e-4, THIN / (1. - THIN)) / vec2(aspect(), 1.) + blow; }

// Where on the falling pane this pixel looks, and whether any glass is left there. go runs from 0 to 1.
bool glass(vec2 uv, float go, out vec2 seen, out float shine) {
    vec2 p = toPane(uv);
    vec3 cell = piece(p);
    vec2 h = jitter(cell.xy * 3.1);
    float when = length(cell.xy) / (PANE * 1.1) * .55 + h.x * .22;
    float g = clamp((go * 1.3 - when) / .42, 0., 1.);
    seen = uv; shine = 0.;
    if (g <= 0.) return true;
    if (g >= 1.) return false;
    // It tips over on its own axis while it gets smaller.
    float a = h.y * 6.283, tip = cos(g * (1.6 + h.x * 2.4));
    mat2 turn = mat2(cos(a), sin(a), -sin(a), cos(a));
    vec2 q = turn * (p - cell.xy);
    q.x /= max(abs(tip), .05);
    q = transpose(turn) * q / (1. - g * g);
    float spin = g * g * (h.x - .5) * 2.6;
    q = mat2(cos(spin), sin(spin), -sin(spin), cos(spin)) * q + cell.xy;
    vec3 there = piece(q);
    if (distance(there.xy, cell.xy) > .001) return false;
    seen = clamp(fromPane(q), .001, .999);
    shine = pow(1. - abs(tip), 2.) * .5 + smoothstep(.07, .0, there.z) * .9;
    return true;
}

// Hexagons: center of the one at p, and the distance to its border.
vec3 hex(vec2 p) {
    const vec2 s = vec2(1., 1.7320508);
    vec4 c = floor(vec4(p, p - vec2(.5, 1.)) / s.xyxy) + .5;
    vec4 h = vec4(p - c.xy * s, p - (c.zw + .5) * s);
    vec2 q = dot(h.xy, h.xy) < dot(h.zw, h.zw) ? h.xy : h.zw;
    vec2 a = abs(q);
    return vec3(p - q, .5 - max(dot(a, s * .5), a.x));
}

// The floor, rolled up into a ball around everybody.
vec3 fold(vec3 dir) {
    float R = 30. / max(Beat.z * Beat.z, .004);
    vec3 C = vec3(Actor.x, Mood.x + R, Actor.z);
    float b = dot(C, dir), q = max(b * b - (dot(C, C) - R * R), 0.);
    float t = b + sqrt(q);
    vec3 P = dir * t - C;
    float phi = acos(clamp(-P.y / R, -1., 1.));
    vec2 way = normalize(P.xz + .0001);
    vec2 flat_ = way * 2. * R * tan(min(phi, 3.05) * .5);          // keeps the shape of the tiles all the way up
    float far = length(flat_), grain = t * .0021 * (1. + far * far / (4. * R * R));
    vec3 tile = hex(flat_ / 1.5);
    float h = hash(vec3(floor(tile.xy * 4. + .5), 3.));
    float line = smoothstep(.045 + grain, .012, tile.z);
    float wave = pow(.5 + .5 * sin(length(tile.xy) * .85 - Mood.y * 7.), 6.);
    float lamp = smoothstep(.80, .98, h + .12 * sin(Mood.y * 5. + h * 60.));
    float haze = 1. - exp(-t * .016);
    vec3 face = DEEP * (.25 + .75 * h) + BLUE * wave * .28 + PINK * lamp * .38;
    vec3 edge = mix(BLUE, PINK, .5 + .5 * sin(phi * 3. - Mood.y * 1.4)) * (.35 + 1.5 * wave);
    float detail = smoothstep(.5, .1, grain);
    vec3 c = mix(face, face * .25, smoothstep(.10, .03, tile.z) * detail) + edge * line * detail * .9;
    // Glass tiles mirror the other side.
    float glance = pow(1. - abs(dot(dir, normalize(P))), 3.);
    c += mix(BLUE, PINK, h) * glance * .30;
    c = mix(c, VOID + DEEP * .9 + PINK * .10 * smoothstep(1.2, 2.6, phi), haze * .8);
    return c;
}

// The wheel of rings that stands behind the head of the partner.
vec3 wheel(vec3 dir) {
    vec3 to = normalize(Actor.xyz);
    float ahead = dot(dir, to);
    if (Squeeze.y <= 0. || ahead < .2) return vec3(0);
    vec3 right = normalize(cross(to, vec3(0, 1, 0))), up = cross(right, to);
    vec2 q = vec2(dot(dir, right), dot(dir, up)) / ahead * length(Actor.xyz) / Actor.w / 2.6;
    float r = length(q), turn = atan(q.y, q.x), open = Squeeze.y;
    vec3 c = vec3(0);
    for (int i = 0; i < 5; i++) {
        float k = float(i), own = (.40 + .25 * k) * smoothstep(k * .13, k * .13 + .48, open);
        float a = turn * (3. + 2. * k) + Mood.y * (i % 2 == 0 ? 1.7 : -1.3) * (1. + .2 * k);
        float dash = smoothstep(-.55, -.35, cos(a)), thin = .010 + .004 * k;
        float ring = smoothstep(thin, thin * .35, abs(r - own)) * dash;
        float mark = smoothstep(.05, .02, abs(r - own - .065)) * smoothstep(.75, .9, cos(a * 3.));
        c += (ring * 1.5 + mark * .6) * mix(PALE, i % 2 == 0 ? PINK : BLUE, .55) + exp(-abs(r - own) * 26.) * .22 * mix(BLUE, PINK, k / 4.);
    }
    float ray = pow(.5 + .5 * cos(turn * 12. + Mood.y * .8), 10.);
    c += (PINK * .5 + BLUE * .3) * ray * exp(-r * 1.5) * smoothstep(.3, .5, r);
    return c * open + (PINK * .30 + BLUE * .28) * exp(-r * 1.7) * open;
}

vec3 body(vec2 uv, vec3 c, vec3 where, float k) {
    vec3 n = normalOf(where);
    float rim = pow(1. - abs(dot(n, normalize(where))), 2.);
    vec3 from = normalize(vec3(0, .7, 0) + normalize(Actor.xyz - where));
    vec3 other = c * vec3(.52, .50, .78) + c * BLUE * max(dot(n, from), 0.) * .8 + PINK * rim * .40 + BLUE * max(n.y, 0.) * .07;
    return mix(c * (1. - Mood.z), other, k);
}

vec3 real(vec2 uv) { return sceneAt(uv) * (1. - Mood.z); }
vec3 realm(vec2 uv, vec3 ray) {
    float far;
    bool alive = creature(uv, far);
    if (alive) return body(uv, sceneAt(uv), place(uv, depthAt(uv)), 1.);
    return fold(ray) + wheel(ray);
}

void main() {
    vec2 uv = at;
    vec3 ray = normalize(place(at, 1.));
    float since = Goal.w, size = Mood.w;
    float beat = .5 + .5 * sin(Mood.y * 22.);
    // Space is wrung around the target.
    vec3 mark = onScreen(Goal.xyz);
    float off = length(cross(ray, Goal.xyz));
    if (Squeeze.z > 0. && mark.z > 0. && since < 0.) {
        float a = Squeeze.z * Squeeze.z * 1.1 * exp(-off * off * 1.1) * (.85 + .15 * beat);
        vec2 d = (uv - mark.xy) * vec2(aspect(), 1.);
        d = mat2(cos(a), sin(a), -sin(a), cos(a)) * d * (1. + .35 * a);
        uv = clamp(mark.xy + d / vec2(aspect(), 1.), .001, .999);
        ray = normalize(place(uv, 1.));
    }
    float far;
    bool alive = creature(uv, far);
    vec3 c;
    vec2 seen; float shine = 0.;
    if (since < 0. || Beat.w <= 0.) {
        vec3 head = onScreen(Actor.xyz);
        if (head.z > 0.) blow = head.xy;
        vec2 p = toPane(uv);
        if (Beat.y >= 1.) c = realm(uv, ray);
        else if (Beat.x <= 0. && Beat.y <= 0.) c = real(uv);
        else {
            vec3 cell = piece(p);
            float reach = Beat.x * PANE * 1.35 - length(p) + (noise(vec3(p * 2., 4.)) - .5) * 1.6;
            bool cut = length(cell.xy) < Beat.x * PANE * 1.35 - .3;
            vec2 h = jitter(cell.xy * 5.) - .5;
            vec2 slip = cut ? h * .060 * Beat.x : vec2(0);
            bool there = glass(uv, Beat.y, seen, shine);
            if (there) {
                c = real(clamp(seen + slip, .001, .999)) * (cut ? 1. + h.x * .55 : 1.);
                c += PALE * shine * .6;
                float line = smoothstep(.017, .004, cell.z * (1. + h.y)) * smoothstep(0., .5, reach) * step(Beat.y, .999);
                float tip = exp(-abs(reach) * 2.5) * smoothstep(.05, .01, cell.z);
                if (shine <= 0.) c = mix(c, mix(PALE, PINK, .35) * 1.15, line * .9) + PINK * tip + (BLUE + PINK) * .13 * exp(-cell.z * 30.) * smoothstep(0., .8, reach);
            } else c = realm(uv, ray);
        }
        // The partner stands before the glass.
        if (alive && Beat.y < 1.) c = body(uv, sceneAt(uv), place(uv, depthAt(uv)), smoothstep(0., .6, Beat.y));
    } else {
        // Now the other world is the pane.
        if (mark.z > 0.) blow = mark.xy;
        if (glass(uv, Beat.w, seen, shine)) c = realm(seen, normalize(place(seen, 1.))) + PALE * shine;
        else c = real(uv);
        float line = smoothstep(.022, .005, piece(toPane(uv)).z) * (1. - smoothstep(.0, .35, Beat.w));
        if (shine <= 0.) c += PALE * line * 1.2;
    }
    // Power around the partner before anything else happens.
    vec3 lean = Actor.xyz - vec3(0, .55 * size, 0);
    float aura = length(cross(ray, lean)) / size;
    if (!alive) c += (PINK * .5 + BLUE * .45) * Squeeze.w * exp(-aura * 2.1) * (.55 + .25 * noise(vec3(at * 9., Mood.y * 4.)));
    // Rings close on the target, each tighter than the last.
    if (since < 0. && Squeeze.x > 0.) for (int i = 0; i < 4; i++) {
        float u = clamp(Squeeze.x * 1.75 - float(i) * .25, 0., 1.);
        if (u <= 0. || u >= 1.) continue;
        float r = mix(7.5, .15, u * u * (3. - 2. * u));
        float gap = abs(off - r) / (.03 + .05 * r * .3);
        c += mix(BLUE, PINK, u) * 1.5 * exp(-gap * gap) * smoothstep(0., .2, u) + PALE * .8 * exp(-gap * gap * 7.);
    }
    if (since >= 0.) {
        c += PALE * 1.8 * exp(-off * (1.2 + since)) * exp(-since * .30);
        float wave = since * 1.25;
        c += mix(PINK, BLUE, clamp(since / 9., 0., 1.)) * 1.7 * exp(-pow((off - wave) / (.12 + .05 * since), 2.)) * exp(-since * .2);
        if (since < 1.6) c = alive ? VOID : mix(PINK * .9, vec3(1., .95, 1.), exp(-off * .30));
    }
    vec2 o = at - .5;
    c *= 1. - dot(o, o) * .8 * max(Mood.z, Beat.y * (1. - Beat.w));
    fragColor = vec4(c, 1.);
}
