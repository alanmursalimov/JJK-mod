#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:domain.glsl>

// Self-Embodiment of Perfection: a living hall. Its walls are hands grown into each other, and they breathe.

const float HANDS = 24.0;
const float HALL = 21.0;

// Adds one rounded limb to the shape s. x: distance to its edge, yz: which way the skin faces (length 1 at the edge).
void limb(inout vec3 s, vec2 p, vec2 a, vec2 b, float ra, float rb, float k) {
    vec2 ba = b - a;
    float h = clamp(dot(p - a, ba) / dot(ba, ba), 0.0, 1.0);
    vec2 o = p - a - ba * h;
    float r = mix(ra, rb, h);
    float d = length(o) - r;
    float m = clamp(0.5 + 0.5 * (s.x - d) / k, 0.0, 1.0);
    s = vec3(mix(s.x, d, m) - k * m * (1.0 - m), mix(s.yz, o / r, m));
}

// One arm that reaches up from (0, 0), with a hand 2.8 high. mark: < 0 folds, scars and stitches, > 0 a nail.
vec3 arm(vec2 p, float curl, vec3 h, out float mark) {
    vec3 s = vec3(9.0, 0.0, 0.0);
    limb(s, p, vec2(0.0, -0.3), vec2(0.0, 0.95), 0.40, 0.25, 0.05);
    limb(s, p, vec2(-0.17, 1.22), vec2(0.20, 1.24), 0.34, 0.32, 0.25);
    vec2 thumb = vec2(-0.70 + 0.10 * curl, 1.42);
    limb(s, p, vec2(-0.28, 1.00), thumb, 0.17, 0.115, 0.14);
    limb(s, p, thumb, thumb + vec2(-0.10 + 0.22 * curl, 0.40), 0.110, 0.070, 0.05);
    // the fingers spread from one point, so only the one this pixel belongs to is needed
    float side = clamp(floor(p.x / (0.2 * max(p.y - 0.28, 0.1)) + 2.0), 0.0, 3.0) - 1.5;
    float bent = clamp(curl + 0.5 * sin(side * 2.3 + h.x * 20.0) * h.y, 0.0, 1.0);
    float size = 1.0 - 0.09 * side * side;
    vec2 way = normalize(vec2(side * 0.20, 1.0));
    vec2 root = vec2(side * 0.24, 1.48);
    vec2 mid = root + way * (0.64 - 0.10 * bent) * size;
    // a bent finger points at the eye: shorter, and thicker at the end
    vec2 tip = mid + (way + vec2(0.10 * (h.z - 0.5), 0.0)) * (0.58 - 0.34 * bent) * size;
    limb(s, p, root - way * 0.2, mid, 0.135, 0.112, 0.10);
    limb(s, p, mid, tip, 0.112, 0.070 + 0.035 * bent, 0.03);

    float along = dot(p - mid, way);
    float across = dot(p - mid, vec2(way.y, -way.x));
    float folds = exp(-square(along * 30.0)) + 0.6 * exp(-square((along + 0.055) * 34.0));
    mark = -0.55 * folds * step(1.7, p.y);
    if (h.y > 0.45) {
        vec2 nail = vec2(across, along - (0.55 - 0.34 * bent) * size) / vec2(0.055, 0.095);
        mark += ramp(1.0, 0.7, length(nail));
    } else {
        // the palm: two lines
        mark -= 0.5 * exp(-square((p.y - 1.30 - 0.5 * p.x * p.x - 0.18 * p.x) * 34.0)) * ramp(0.42, 0.2, abs(p.x));
        mark -= 0.5 * exp(-square((length(p - vec2(-0.42, 1.02)) - 0.30) * 34.0)) * ramp(0.0, 0.1, p.x + 0.28);
    }
    if (h.x > 0.6) {
        // sewn on
        float seam = p.y - 0.62 - 0.05 * sin(p.x * 9.0 + h.y * 20.0);
        float stitch = ramp(0.30, 0.12, abs(fract(p.x * 9.0) - 0.5) * 2.0) * ramp(0.085, 0.065, abs(seam));
        mark -= max(0.8 * exp(-square(seam * 60.0)), stitch);
    }
    return s;
}

// The hands of one layer at this spot, the lower row in front of the arms of the next one.
// xy: which way the skin faces, z: brightness of the skin, w: how much of the wall behind is covered.
vec4 hands(vec2 uv, int k, float t, float pulse, float pixel) {
    vec4 all = vec4(0.0);
    float near = 1.0; // to the closest hand in front
    for (int y = -1; y <= 0; y++) {
        float row = floor(uv.y) + float(y);
        float shift = mod(row, 2.0) * 0.5 + float(k) * 0.37;
        float x = floor(uv.x + shift - 0.5);
        for (int i = 0; i <= 1; i++) {
            float column = x + float(i);
            vec3 h = hash3(ivec3(int(mod(column, HANDS)), int(row), k));
            vec2 at = vec2(uv.x + shift - column - 0.5, uv.y - row);
            vec2 p = at - vec2(0.16 * (h.x - 0.5), 0.14 * h.y);
            float lean = 0.4 * (h.z - 0.5) + 0.05 * sin(t * 0.8 + h.x * 20.0);
            p = vec2(p.x * cos(lean) - p.y * sin(lean), p.x * sin(lean) + p.y * cos(lean)) * (1.62 + 0.25 * h.x);
            if (abs(p.x) > 1.15 || p.y > 2.95) {
                continue;
            }
            p.x *= h.y > 0.5 != h.z > 0.5 ? 1.0 : -1.0;
            float mark;
            vec3 s = arm(p, clamp(0.35 + 0.30 * sin(t * 0.5 + h.y * 30.0) + 0.5 * (h.z - 0.5) - 0.25 * pulse, 0.0, 1.0), h, mark);
            // the arm rises slowly out of the flesh
            float cover = ramp(pixel, -pixel, s.x) * ramp(0.0, 0.75, p.y + 0.12 * s.y);
            vec2 face = vec2(h.y > 0.5 != h.z > 0.5 ? s.y : -s.y, s.z);
            face = vec2(face.x * cos(lean) + face.y * sin(lean), face.y * cos(lean) - face.x * sin(lean));
            float bright = (0.72 + 0.40 * h.x) * (1.0 + (mark > 0.0 ? 0.35 : 0.75) * mark) * (0.25 + 0.75 * ramp(-0.02, 0.19, near));
            all += (1.0 - all.w) * cover * vec4(face * (0.45 + 0.5 * length(s.yz)), bright, 1.0);
            // its shadow ends before the next pixel stops looking at this hand
            float end = max(max(ramp(0.75, 1.0, abs(at.x)), ramp(1.7, 2.0, at.y)), max(ramp(0.9, 1.15, abs(p.x)), ramp(2.75, 2.95, p.y)));
            near = min(near, s.x + 0.4 * max(end, ramp(0.7, 0.0, p.y)));
            if (all.w > 0.99) {
                return all;
            }
        }
    }
    return all;
}

vec3 room(vec3 dir, vec3 e, float pixel) {
    float t = SECONDS;
    // two beats, then a pause
    float beat = fract(t / 1.9);
    float pulse = (exp(-square((beat - 0.10) * 13.0)) + 0.65 * exp(-square((beat - 0.30) * 13.0))) * (1.0 - 0.6 * control.b);
    float dome = HALL - 0.45 * pulse;
    float b = dot(e, dir);
    float wall = sqrt(max(b * b + dome * dome - dot(e, e), 0.0)) - b;
    float ground = toFloor(e, dir);
    vec3 deep = vec3(0.115, 0.020, 0.030);
    vec3 col;
    if (ground < wall) {
        vec3 p = e + dir * ground;
        float r = length(p.xz);
        float lump = rough(vec3(p.xz * 0.55, 3.0 + t * 0.03));
        float vein = abs(softNoise(vec3(p.xz * 0.42 + lump * 1.2, 7.0)) - 0.5) + 0.4 * abs(softNoise(vec3(p.xz * 1.5 + lump, 2.0)) - 0.5);
        float line = exp(-vein * 17.0);
        float wave = exp(-square((fract(r * 0.045 - t / 1.9 + 0.1) - 0.5) * 7.0));
        float fold = softNoise(vec3(p.xz * 2.6 + lump * 3.0, 5.0));
        col = mix(vec3(0.135, 0.090, 0.092), vec3(0.330, 0.265, 0.255), lump * lump * 1.3) * (0.55 + 0.6 * fold);
        col = mix(col, vec3(0.36, 0.030, 0.045) * (0.45 + 0.9 * wave * (1.0 - 0.6 * control.b)), line * 0.85);
        col *= 1.0 - 0.45 * ramp(8.0, 21.0, r);
    } else {
        vec3 p = e + dir * wall;
        float around = atan(p.z, p.x) / TURN + 0.5;
        // the rows close in towards the roof without squeezing a single hand
        float high = clamp(p.y / dome, 0.0, 0.995);
        vec2 uv = vec2(around, 0.5 * log((1.0 + high) / (1.0 - high)) / TURN) * HANDS;
        uv += 0.05 * sin(uv.yx * TURN / vec2(2.7, 3.0) + t * 0.25);
        vec4 skin = hands(uv, 1, t, pulse, pixel * wall * 0.45);
        vec4 behind = skin.w > 0.99 ? vec4(0.0) : hands(uv + vec2(0.5, 0.53), 2, t, pulse, pixel * wall * 0.45);
        behind.z *= 0.42;
        skin += (1.0 - skin.w) * behind;
        vec3 up = vec3(skin.xy, sqrt(max(1.0 - dot(skin.xy, skin.xy), 0.0)));
        // a pale light from the middle of the floor, a red one from inside the wall
        float lit = max(dot(up, normalize(vec3(0.35, -0.60, 0.70))), 0.0);
        float tone = rough(p * 1.1);
        col = mix(vec3(0.200, 0.165, 0.170), vec3(0.480, 0.430, 0.410), tone) * skin.z * (0.14 + 0.95 * lit);
        col += vec3(0.30, 0.10, 0.10) * square(1.0 - up.z) * skin.z * (0.30 + 0.8 * pulse);
        if (skin.w < 0.99) {
            float vein = abs(softNoise(vec3(p * 0.7 + tone * 1.5)) - 0.5);
            vec3 flesh = deep * (0.35 + 1.1 * tone) + vec3(0.42, 0.035, 0.05) * exp(-vein * 16.0) * (0.25 + 1.5 * pulse);
            col += flesh * (1.0 - skin.w);
        }
        col *= mix(1.0, 0.10, ramp(0.35, 0.98, high));
    }
    col += vec3(0.10, 0.012, 0.016) * pulse * 0.35;
    float motes = sparks(e, dir, 7.0, 1.6, 0.10, pixel) * 0.6 + sparks(e, dir, 13.0, 2.2, 0.16, pixel);
    return col * 1.12 + vec3(0.62, 0.72, 0.74) * motes * 0.9;
}
