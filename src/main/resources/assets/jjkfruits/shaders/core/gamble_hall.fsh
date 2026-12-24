#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:domain.glsl>

// Idle Death Gamble: a hall made of machines. Every panel is a reel; they race while the domain opens, then settle.

const float HALL = 27.0;
const float ROOF = 25.0;

vec3 neon(float k) {
    return 0.5 + 0.5 * cos(TURN * (k + vec3(0.00, 0.36, 0.62)));
}

// Eight plain signs: seven strokes, a cherry pair, a bar, a diamond, a bell, a star, a ring and a drop.
float sign2(vec2 p, int kind) {
    if (kind == 0) {
        return min(segment(p, vec2(-0.26, 0.30), vec2(0.26, 0.30), 0.075, 0.075), segment(p, vec2(0.26, 0.30), vec2(-0.08, -0.34), 0.075, 0.075));
    }
    if (kind == 1) {
        float stems = min(segment(p, vec2(-0.17, -0.12), vec2(0.08, 0.36), 0.03, 0.03), segment(p, vec2(0.20, -0.18), vec2(0.08, 0.36), 0.03, 0.03));
        return min(stems, min(length(p - vec2(-0.18, -0.17)), length(p - vec2(0.20, -0.21))) - 0.15);
    }
    if (kind == 2) {
        return max(abs(p.x) - 0.36, abs(abs(p.y) - 0.13) - 0.075);
    }
    if (kind == 3) {
        return (abs(p.x) * 1.25 + abs(p.y) - 0.38) * 0.62;
    }
    if (kind == 4) {
        float bell = max(abs(p.x) - 0.12 - 0.20 * ramp(0.28, -0.24, p.y), abs(p.y - 0.02) - 0.26);
        return min(bell, length(p - vec2(0.0, -0.32)) - 0.07);
    }
    if (kind == 5) {
        float a = mod(atan(p.x, p.y) + TURN * 0.1, TURN * 0.2) - TURN * 0.1;
        return (length(p) * (cos(a) + abs(sin(a)) * 1.25) - 0.33) * 0.7;
    }
    if (kind == 6) {
        return abs(length(p) - 0.25) - 0.075;
    }
    return min(length(p - vec2(0.0, -0.10)) - 0.21, segment(p, vec2(0.0, -0.02), vec2(0.0, 0.38), 0.17, 0.0));
}

vec3 panels(vec3 e, vec3 dir, float pixel) {
    float t = SECONDS;
    float wall = toWall(e, dir, HALL);
    vec3 p = e + dir * wall;
    if (p.y > ROOF) {
        // the roof: rings of bulbs and slow beams
        p = e + dir * ((ROOF - e.y) / max(dir.y, 0.001));
        float r = length(p.xz);
        float a = atan(p.z, p.x) / TURN + 0.5;
        float ring = floor(r / 2.7);
        float bulbs = floor(8.0 + ring * 7.0);
        vec2 q = vec2((fract(a * bulbs) - 0.5) * TURN * r / bulbs, (fract(r / 2.7) - 0.5) * 2.7);
        float on = 0.30 + 0.70 * step(0.5, fract((floor(a * bulbs) + floor(t * 5.0) * (mod(ring, 2.0) * 2.0 - 1.0)) * 0.25));
        on = mix(on, 0.8, control.b);
        vec3 light = neon(ring * 0.13 + t * 0.03);
        float d = length(q);
        vec3 col = vec3(0.020, 0.008, 0.030) + light * on * (ramp(0.24, 0.16, d) * 1.7 + exp(-d * 2.6) * 0.32);
        float beam = pow(0.5 + 0.5 * cos((a * 6.0 + t * 0.045) * TURN), 10.0);
        col += neon(t * 0.03 + 0.6) * beam * 0.18 * ramp(0.0, 8.0, r);
        return mix(col, vec3(1.0, 0.86, 0.55), exp(-r * 0.55) * 0.9);
    }
    float a = atan(p.z, p.x) / TURN + 0.5;
    const float COLUMNS = 36.0;
    float column = floor(a * COLUMNS);
    vec3 c = hash3(ivec3(int(column), 1, 8));
    // reels: they run now and then, and all of them together while the domain opens
    float opening = 1.0 - ramp(0.35, 1.0, control.r);
    float cycle = t / (9.0 + 6.0 * c.x) + c.y;
    float spin = ramp(0.0, 0.34, fract(cycle));
    float run = floor(cycle) * 7.0 + spin * spin * (3.0 - 2.0 * spin) * 7.0 + opening * opening * 26.0 * (0.6 + 0.8 * c.z);
    float speed = clamp((1.0 - abs(spin * 2.0 - 1.0)) * 1.2 + opening * 2.0, 0.0, 1.0) * (1.0 - 0.6 * control.b);
    const float TALL = 3.6;
    float y = p.y / TALL + run;
    float row = floor(y);
    vec2 q = vec2((fract(a * COLUMNS) - 0.5) * TURN * HALL / COLUMNS, (fract(y) - 0.5) * TALL);
    vec3 h = hash3(ivec3(int(column), int(row), 77));
    float blur = pixel * wall;
    float box = max(abs(q.x) - 2.08, abs(q.y) - 1.55);
    vec3 tint = neon(h.x * 0.55 + column / COLUMNS + t * 0.012);
    float face = ramp(blur, -blur, box);
    vec3 screen = tint * (0.10 + 0.14 * (0.5 - q.y / TALL)) + vec3(0.02, 0.01, 0.03);
    float d = sign2(q / 2.7, int(h.y * 7.99)) * 2.7;
    float ink = ramp(blur + speed * 0.7, -blur - speed * 0.5, d);
    float halo = exp(-max(d, 0.0) * 2.4);
    screen += mix(tint, vec3(1.0, 0.92, 0.75), 0.55) * ink * 1.25 * (1.0 - 0.45 * speed) + tint * halo * 0.22;
    screen *= 1.0 + 0.10 * sin(q.y * 46.0) * exp(-wall * 0.05);
    vec3 col = mix(vec3(0.012, 0.006, 0.018), screen, face);
    col += tint * exp(-abs(box) * 9.0) * 0.55;
    // three gold bands with running bulbs, standing still in front of the reels
    for (int i = 0; i < 3; i++) {
        float at = 0.55 + float(i) * 9.6;
        float off = abs(p.y - at);
        if (off < 0.62) {
            float bulbs = 150.0;
            float n = floor(a * bulbs);
            vec2 b = vec2((fract(a * bulbs) - 0.5) * TURN * HALL / bulbs, p.y - at);
            float on = 0.25 + 0.75 * step(0.5, fract((n - floor(t * 9.0)) / 3.0));
            on = mix(on, 0.8, control.b);
            float cover = ramp(0.55 + blur, 0.55 - blur, off);
            vec3 gold = vec3(0.30, 0.17, 0.045) * (0.6 + 0.8 * ramp(0.55, 0.0, abs(p.y - at - 0.2)));
            col = mix(col, gold, cover);
            col += vec3(1.0, 0.80, 0.42) * on * (ramp(0.24, 0.14, length(b)) * 1.8 + exp(-length(b) * 4.0) * 0.5) * cover;
        }
    }
    return col;
}

vec3 room(vec3 dir, vec3 e, float pixel) {
    float ground = toFloor(e, dir);
    if (ground > toWall(e, dir, HALL)) {
        return panels(e, dir, pixel);
    }
    // a polished floor: lanes of light under glass, and the hall upside down in it
    vec3 p = e + dir * ground;
    float r = length(p.xz);
    float a = atan(p.z, p.x) / TURN + 0.5;
    vec3 up = normalize(vec3((softNoise(p * 1.7) - 0.5) * 0.02, 1.0, (softNoise(p * 1.7 + 9.0) - 0.5) * 0.02));
    float clear = 0.13 + 0.70 * pow(1.0 - clamp(-dir.y, 0.0, 1.0), 3.0);
    vec3 col = panels(p + vec3(0.0, 0.01, 0.0), reflect(dir, up), pixel) * clear;
    float blur = pixel * ground / max(-dir.y, 0.08);
    float lane = fract(r / 3.4 - SECONDS * 0.16);
    float line = ramp(0.045 + blur, 0.0, abs(lane - 0.5));
    float spoke = ramp(0.05 + blur, 0.0, abs(fract(a * 12.0) - 0.5) * TURN * r / 12.0);
    col += neon(r * 0.05 - SECONDS * 0.05) * line * 0.42 + vec3(0.85, 0.55, 0.22) * spoke * 0.34;
    vec3 felt = mod(floor(a * 12.0 + 0.5) + floor(r / 3.4), 2.0) < 0.5 ? vec3(0.070, 0.010, 0.030) : vec3(0.022, 0.012, 0.045);
    return col + felt;
}
