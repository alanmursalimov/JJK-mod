#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:domain.glsl>

// Unlimited Void: the inside of a bottomless well, seen from its middle.
// Everything that moves runs through whole turns of GameTime (0..1 in 20 minutes), so nothing jumps when it wraps.

const float WELL = 64.0;
const float LEDGE_GAP = 0.27;
const float LEDGE_CYCLE = 32.0;

// The eye for the parallax. Someone looking at the domain from outside stays within the nearest layer.
vec3 eye() {
    return cameraPos * min(1.0, 18.0 / max(length(cameraPos), 0.001));
}

// Direction in which the ray leaves a sphere of this size around the domain: nearer spheres shift more as you move.
vec3 onSphere(vec3 dir, float size) {
    vec3 e = eye();
    float b = dot(e, dir);
    float t = sqrt(max(b * b + size * size - dot(e, e), 0.0)) - b;
    return (e + dir * t) / size;
}

// One field of drifting motes. Cells lie on the faces of a cube, each mote stays inside its own cell.
vec3 motes(vec3 n, float cells, float layer, float pixel) {
    vec3 a = abs(n);
    float face;
    vec2 uv;
    if (a.x >= a.y && a.x >= a.z) {
        face = n.x > 0.0 ? 0.0 : 1.0;
        uv = n.yz / a.x;
    } else if (a.y >= a.z) {
        face = n.y > 0.0 ? 2.0 : 3.0;
        uv = n.xz / a.y;
    } else {
        face = n.z > 0.0 ? 4.0 : 5.0;
        uv = n.xy / a.z;
    }
    float stretch = 1.0 / sqrt(1.0 + dot(uv, uv));
    uv = (atan(uv) * 1.27323954474 * 0.5 + 0.5) * cells;
    vec2 cell = floor(uv);
    ivec3 id = ivec3(ivec2(cell), int(face + layer * 8.0));
    vec3 h = hash3(id);
    vec3 k = hash3(id + ivec3(311, 173, 97));
    // they gather in drifts and leave wide gaps between them
    float crowd = ramp(0.34, 0.74, softNoise(n * 2.3 + layer * 11.0));
    if (k.x > 0.08 + 0.72 * crowd) {
        return vec3(0.0);
    }
    // the mote as a direction, so that it is round everywhere on the cube
    vec2 m = tan(((cell + 0.25 + 0.5 * h.xy) / cells * 2.0 - 1.0) * 0.78539816339);
    vec3 at = face < 2.0 ? vec3(1.0, m) : (face < 4.0 ? vec3(m.x, 1.0, m.y) : vec3(m, 1.0));
    vec3 b = face < 2.0 ? vec3(a.x, n.yz) : (face < 4.0 ? vec3(n.x, a.y, n.z) : vec3(n.xy, a.z));
    float d = length(b - normalize(at)) * cells * 0.64;
    float grain = pixel * cells * 0.64;
    float size = 0.013 + 0.034 * k.y * k.y * k.y * k.y;
    float wide = max(size, grain);
    float core = exp(-d * d / (wide * wide)) * (size * size) / (wide * wide);
    float edge = clamp(1.0 - d * 6.2 * (0.6 + 0.4 * stretch), 0.0, 1.0);
    float halo = edge * edge * edge * 0.10 * k.y * k.y;
    float breath = 1.0 + mix(0.35, 0.10, control.b) * sin(TURN * (GameTime * (90.0 + floor(h.z * 110.0)) + k.z));
    vec3 tint = mix(vec3(0.48, 0.88, 0.82), vec3(1.00, 0.78, 0.55), ramp(0.62, 0.86, h.z));
    return tint * (core * 1.4 + halo) * breath * (0.45 + 0.55 * crowd);
}

// Ledges of light around the wall of the well, evenly spaced, so that they crowd together with distance.
vec3 ledges(vec3 dir, float pixel) {
    vec3 e = eye();
    float a = max(dot(dir.xz, dir.xz), 0.00001);
    float b = dot(e.xz, dir.xz);
    float t = (sqrt(max(b * b + a * (WELL * WELL - dot(e.xz, e.xz)), 0.0)) - b) / a;
    vec3 q = (e + dir * t) / WELL;
    float s = q.y;
    float far = exp(-0.34 * abs(s));
    if (far < 0.004) {
        return vec3(0.0);
    }
    float k = s / LEDGE_GAP + GameTime * LEDGE_CYCLE + 0.5;
    float index = floor(k);
    float f = (k - index - 0.5) * LEDGE_GAP;
    float id = mod(index, LEDGE_CYCLE);
    vec2 around = turnY(vec3(q.x, 0.0, q.z), id * 2.4).xz;
    float arc = ramp(0.30, 0.66, softNoise(vec3(around * 1.9, id * 3.7 + 0.5)));
    float grain = pixel * (1.0 + s * s);
    float width = 0.0022 + 0.0030 * arc;
    float wide = max(width, grain);
    float line = exp(-f * f / (wide * wide)) * width / wide;
    float threads = softNoise(vec3(around * 26.0, id * 5.3 + 0.5));
    float fine = softNoise(vec3(around * 90.0, id * 1.9 + 0.5));
    float veil = threads * threads * (0.45 + 0.55 * mix(fine, 0.5, ramp(0.5, 3.0, grain * 90.0)));
    float fall = ramp(0.0, -0.004 - grain, f) * exp(f * mix(34.0, 8.0, threads)) * ramp(-0.49 * LEDGE_GAP, -0.18 * LEDGE_GAP, f);
    float strength = far * (0.25 + 0.75 * hash3(ivec3(int(id), 5, 11)).x);
    vec3 pale = mix(vec3(0.62, 0.86, 0.84), vec3(0.98, 0.88, 0.76), hash3(ivec3(int(id), 7, 3)).y);
    return pale * strength * arc * (line * 1.05 + fall * veil * 0.62);
}

// Slow banks of mist far outside the ledges.
vec3 mist(vec3 dir) {
    vec3 n = turnY(onSphere(dir, 240.0), TURN * GameTime + seed);
    vec3 p = n * vec3(2.2, 5.0, 2.2) + 17.0;
    float bend = softNoise(p * 0.8 + 9.0);
    float m = softNoise(p + bend * 1.6) * 0.55 + softNoise(p * 2.1 + bend * 2.0) * 0.30 + softNoise(p * 4.3) * 0.15;
    float bank = ramp(0.42, 0.85, m);
    vec3 tint = mix(vec3(0.020, 0.075, 0.085), vec3(0.070, 0.040, 0.105), ramp(0.30, 0.70, bend));
    return tint * bank * 1.25;
}

// The distant pale ring: level with the eye, all the way around.
vec3 horizon(vec3 dir, float pixel) {
    vec3 n = turnY(dir, -TURN * GameTime + seed);
    float sway = (softNoise(vec3(n.xz * 2.0, 3.5)) - 0.5) * 0.020;
    float y = dir.y - 0.030 - sway;
    float body = 0.55 + 0.45 * softNoise(vec3(n.xz * 3.4, 8.5));
    float width = 0.0022;
    float wide = max(width, pixel);
    float line = exp(-y * y / (wide * wide)) * width / wide;
    float glow = exp(-abs(y) * 26.0) * 0.22 + exp(-abs(y) * 6.0) * 0.075;
    vec3 tint = mix(vec3(0.66, 0.90, 0.88), vec3(1.00, 0.87, 0.74), ramp(-0.7, 0.7, n.x));
    return tint * body * (line * 0.95 + glow);
}

vec3 depths(vec3 dir, float pixel) {
    vec3 col = mix(vec3(0.0015, 0.0060, 0.0085), vec3(0.0055, 0.0050, 0.0150), ramp(-0.5, 0.6, dir.y));
    col += mist(dir);
    // the light thins out towards the two ends of the well
    float ends = 1.0 - 0.65 * ramp(0.55, 1.0, abs(dir.y));
    float w = TURN * GameTime;
    vec3 field = motes(turnY(turnX(onSphere(dir, 190.0), 0.35), w), 44.0, 1.0, pixel) * 0.45;
    field += motes(turnY(turnX(onSphere(dir, 100.0), 1.10), -w * 2.0), 30.0, 2.0, pixel) * 0.60;
    field += motes(turnY(turnX(onSphere(dir, 56.0), 2.05), w * 3.0), 19.0, 3.0, pixel) * 0.80;
    field += motes(turnY(turnX(onSphere(dir, 34.0), 0.80), -w * 4.0), 12.0, 4.0, pixel);
    field += motes(turnY(turnX(onSphere(dir, 21.0), 1.60), w * 5.0), 7.0, 5.0, pixel) * 1.15;
    col += field * ends;
    col += ledges(dir, pixel);
    col += horizon(dir, pixel);
    return col;
}

vec3 room(vec3 dir, vec3 e, float pixel) {
    vec3 col = depths(dir, pixel);
    if (control.a < 0.5) {
        // a sheet of glass over the depth: a little darker, with slow rings running outward
        float r = length(cameraPos.xz + viewRay.xz);
        float ring = sin(TURN * (r * 0.16 - GameTime * 200.0));
        float sheen = pow(1.0 - clamp(-dir.y, 0.0, 1.0), 4.0);
        col = col * 0.72 + vec3(0.020, 0.046, 0.050) * (0.18 + 0.82 * sheen) * (0.75 + 0.25 * ring);
    }
    return col;
}
