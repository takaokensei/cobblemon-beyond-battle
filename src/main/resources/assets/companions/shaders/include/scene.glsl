// What every scene shares. Places are in blocks from the camera.
// Creatures are what stands in front of the ground depth, so they stay when the world goes.
uniform sampler2D Scene, Depth, Ground;
uniform mat4 Unproject, Project;

vec3 sceneAt(vec2 p) { return texture(Scene, p).rgb; }
float depthAt(vec2 p) { return texture(Depth, p).r; }
float groundAt(vec2 p) { return texture(Ground, p).r; }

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

float aspect() { vec2 s = vec2(textureSize(Scene, 0)); return s.x / s.y; }
vec3 normalOf(vec3 where) { vec3 n = normalize(cross(dFdx(where), dFdy(where))); return dot(n, where) > 0. ? -n : n; }
float luma(vec3 c) { return dot(c, vec3(.3, .59, .11)); }

/** Distance from a ray to the stretch a-b in .x, how far along it in .y, and how far from the eye in .z. */
vec3 beside(vec3 ray, vec3 a, vec3 b) {
    vec3 ab = b - a, n = cross(ray, ab), m = cross(ab, n);
    float t = dot(a, m) / dot(ray, m);
    return vec3(abs(dot(a, n)) / max(length(n), .0001), dot(ray * t - a, ab) / dot(ab, ab), t);
}

vec2 jitter(vec2 i) { return vec2(hash(vec3(i, 1.7)), hash(vec3(i, 8.3))); }
// The corners are sharp because the centers are free in their cells.
// The piece of glass at p: its center, and the distance to its border.
vec3 piece(vec2 p) {
    vec2 i = floor(p), best = vec2(0), cell = i;
    float near = 9.;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 c = i + vec2(x, y), q = c + jitter(c);
        float d = dot(q - p, q - p);
        if (d < near) { near = d; best = q; cell = c; }
    }
    float border = 9.;
    for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) {
        vec2 c = cell + vec2(x, y), q = c + jitter(c);
        if (dot(q - best, q - best) > .0001) border = min(border, dot(.5 * (best + q) - p, normalize(q - best)));
    }
    return vec3(best, border);
}
