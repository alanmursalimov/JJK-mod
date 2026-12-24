#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:domain.glsl>

// Deadly Sentencing: a court without a ceiling. Two rings of pillars, black marble, and light that falls like a verdict.

const float OUTER = 40.0;

// The nearest pillar of a ring: distance, and where on the pillar (angle, height).
vec4 pillars(vec3 e, vec3 dir, float radius, float count, float thick) {
    vec4 best = vec4(100000.0, 0.0, 0.0, 0.0);
    float a = max(dot(dir.xz, dir.xz), 0.00001);
    for (float i = 0.0; i < count; i++) {
        float at = TURN * (i + 0.5) / count;
        vec2 o = e.xz - radius * vec2(cos(at), sin(at));
        float b = dot(o, dir.xz);
        float c = dot(o, o) - thick * thick;
        float d = b * b - a * c;
        if (d > 0.0) {
            float t = (-b - sqrt(d)) / a;
            if (t > 0.0 && t < best.x) {
                vec2 q = (o + dir.xz * t) / thick;
                best = vec4(t, atan(q.y, q.x), i, q.x * dir.x + q.y * dir.z);
            }
        }
    }
    return best;
}

float marble(vec3 p) {
    float bend = rough(p * 0.35);
    return exp(-abs(softNoise(p * 0.6 + bend * 3.2) - 0.5) * 26.0);
}

vec3 stone(vec3 e, vec3 dir, vec4 hit, float thick, vec3 tint) {
    vec3 p = e + dir * hit.x;
    float flute = 0.55 + 0.45 * cos(hit.y * 16.0);
    float shade = clamp(-hit.w, 0.0, 1.0);
    float warm = exp(-p.y * 0.050);
    float base = ramp(1.7, 1.5, p.y);
    float ring = ramp(0.10, 0.04, abs(p.y - 1.75)) + ramp(0.10, 0.04, abs(p.y - 20.0));
    vec3 col = tint * (0.18 + 0.82 * shade) * mix(0.45 + 0.65 * flute, 1.0, base) * (0.20 + 1.0 * warm);
    col += tint * marble(p + hit.z * 9.0) * 0.18 * warm;
    return col + vec3(0.62, 0.40, 0.12) * ring * (0.25 + 0.75 * shade) * 0.8;
}

vec3 hall(vec3 e, vec3 dir, float pixel) {
    float wall = toWall(e, dir, OUTER);
    vec3 p = e + dir * wall;
    float a = atan(p.z, p.x) / TURN + 0.5;
    // tall windows between the pillars
    float cell = fract(a * 12.0) - 0.5;
    float x = cell * TURN * OUTER / 12.0;
    float top = 34.0;
    float arch = p.y < top ? abs(x) - 3.2 : length(vec2(x, p.y - top)) - 3.2;
    float open = max(arch, 13.0 - p.y);
    float blur = pixel * wall;
    float glow = 0.55 + 0.45 * softNoise(vec3(a * 40.0, p.y * 0.08, SECONDS * 0.08));
    vec3 pane = mix(vec3(0.92, 0.80, 0.55), vec3(0.62, 0.74, 0.98), ramp(14.0, 38.0, p.y)) * glow * 1.15;
    float bars = ramp(0.10 + blur, 0.05, min(abs(abs(x) - 1.1), abs(fract(p.y / 3.6) - 0.5) * 3.6));
    pane *= 1.0 - 0.85 * bars;
    float dim = exp(-p.y * 0.030);
    vec3 block = vec3(0.060, 0.056, 0.070) * (0.35 + 0.65 * dim) * (0.8 + 0.4 * softNoise(p * 0.5));
    float gallery = ramp(0.35, 0.15, abs(p.y - 11.3)) + 0.6 * ramp(0.12, 0.04, abs(p.y - 12.6)) + 0.45 * ramp(0.5, 0.35, abs(p.y - 12.0)) * step(0.55, fract(a * 180.0));
    block += vec3(0.40, 0.25, 0.08) * gallery * 0.6;
    vec3 col = mix(block, pane, ramp(blur, -blur, open));
    col += pane * exp(-max(open, 0.0) * 0.9) * 0.16;
    col *= ramp(95.0, 30.0, p.y); // no ceiling, only dark

    vec4 far = pillars(e, dir, 31.0, 12.0, 1.7);
    if (far.x < wall) {
        col = stone(e, dir, far, 1.7, vec3(0.30, 0.28, 0.33)) * ramp(80.0, 26.0, e.y + dir.y * far.x);
    }
    vec4 near = pillars(e, dir, 19.0, 8.0, 1.25);
    if (near.x < wall) {
        col = stone(e, dir, near, 1.25, vec3(0.42, 0.39, 0.42)) * ramp(75.0, 24.0, e.y + dir.y * near.x);
    }
    return col;
}

// Light falling through the windows, thinner the further it goes.
vec3 shafts(vec3 e, vec3 dir, float until) {
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 6; i++) {
        float at = TURN * (float(i) * 2.0 + 0.5) / 12.0;
        vec3 from = vec3(cos(at) * 38.0, 33.0, sin(at) * 38.0);
        vec3 to = vec3(cos(at + 0.35) * 5.0, 0.0, sin(at + 0.35) * 5.0);
        vec3 way = normalize(to - from);
        vec3 o = e - from;
        float b = dot(dir, way);
        float d = dot(dir, o);
        float k = dot(way, o);
        float den = max(1.0 - b * b, 0.02);
        float t = clamp((b * k - d) / den, 0.0, until);
        float s = clamp(k + b * t, 0.0, 56.0);
        float off = length(o + dir * t - way * s);
        float width = 1.5 + s * 0.020;
        float dust = 0.65 + 0.35 * softNoise(vec3((e + dir * t) * 0.7 + vec3(0.0, SECONDS * 0.15, 0.0)));
        sum += vec3(1.0, 0.88, 0.62) * exp(-off * off / (width * width)) * dust * 0.115 / sqrt(den);
    }
    return sum;
}

vec3 room(vec3 dir, vec3 e, float pixel) {
    float ground = toFloor(e, dir);
    vec4 near = pillars(e, dir, 19.0, 8.0, 1.25);
    vec4 far = pillars(e, dir, 31.0, 12.0, 1.7);
    float until = min(min(near.x, far.x), min(ground, toWall(e, dir, OUTER)));
    if (until < ground) {
        return hall(e, dir, pixel) + shafts(e, dir, until);
    }
    vec3 p = e + dir * ground;
    float r = length(p.xz);
    float a = atan(p.z, p.x) / TURN + 0.5;
    float blur = pixel * ground / max(-dir.y, 0.08);
    // black and white stones, with a gold scale of rings around the dock
    vec2 q = p.xz / 2.2;
    vec2 f = abs(fract(q) - 0.5);
    bool white = mod(floor(q.x) + floor(q.y), 2.0) > 0.5;
    float joint = ramp(0.485 - blur * 0.3, 0.5, max(f.x, f.y));
    vec3 tile = white ? vec3(0.235, 0.225, 0.220) : vec3(0.020, 0.019, 0.026);
    tile += (white ? vec3(-0.12, -0.11, -0.10) : vec3(0.16, 0.14, 0.11)) * marble(vec3(p.x, floor(q.x) * 5.0 + floor(q.y) * 3.0, p.z));
    tile = mix(tile, vec3(0.010), joint);
    float band = ramp(0.16 + blur, 0.10, abs(r - 10.4)) + ramp(0.08 + blur, 0.04, abs(r - 11.0));
    float notch = ramp(0.05 + blur, 0.0, abs(fract(a * 60.0) - 0.5) * TURN * r / 60.0) * step(10.4, r) * step(r, 11.0);
    tile = mix(tile, vec3(0.60, 0.40, 0.13), clamp(band + notch, 0.0, 1.0));
    float pool = 0.0;
    for (int i = 0; i < 6; i++) {
        float at = TURN * (float(i) * 2.0 + 0.5) / 12.0 + 0.35;
        vec2 d = p.xz - vec2(cos(at), sin(at)) * 5.0;
        pool += exp(-dot(d, d) * 0.16);
    }
    vec3 col = tile * (0.42 + 1.1 * pool) * vec3(1.0, 0.94, 0.82);
    vec3 bounce = vec3(dir.x, -dir.y, dir.z);
    float clear = 0.07 + 0.60 * pow(1.0 - clamp(-dir.y, 0.0, 1.0), 4.0);
    col += hall(p + vec3(0.0, 0.01, 0.0), bounce, pixel) * clear;
    return col + shafts(e, dir, until);
}
