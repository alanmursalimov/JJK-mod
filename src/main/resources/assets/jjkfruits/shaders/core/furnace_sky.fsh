#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:sky.glsl>

// Suzugama's domain: the sky is the inside of a closed furnace, and a great ghostly bell hangs in it.

// What the sky fades to at and below the horizon. The same colour as the fog in BloodSkyVisual.FURNACE.
const vec3 HAZE = vec3(0.46, 0.150, 0.045);
// Behind the crossing, seen from the station: the first thing people see when they look up.
const vec3 BELL = vec3(-0.40, 0.70, -0.59);
const float BELL_SIZE = 0.45;
// Height of the lid's middle in the picture of the bell: the chain ends there.
const float HOOK = 2.24;

// Glowing iron: from dull red to white hot.
vec3 heat(float t) {
    return vec3(1.30, 0.42, 0.10) * t + vec3(0.40, 0.50, 0.34) * max(t - 0.75, 0.0) * 2.0;
}

// Iron plates in rings around the zenith. x: heat of the seams and rivets, y: brightness of the plate.
vec2 plates(vec3 dir, float pixel) {
    float high = asin(clamp(dir.y, 0.0, 1.0)) / (TURN * 0.25) * 6.0;
    float ring = floor(high);
    float columns = max(6.0, floor(26.0 * cos((ring + 0.5) / 6.0 * TURN * 0.25)));
    float around = (atan(dir.z, dir.x) / TURN + 0.5) * columns + 0.5 * mod(ring, 2.0);
    vec3 h = hash3(ivec3(int(mod(floor(around), columns)), int(ring), 3));
    float wide = TURN * sqrt(max(1.0 - dir.y * dir.y, 0.0)) / columns;
    float tall = TURN * 0.25 / 6.0;
    vec2 at = vec2(fract(around), high - ring);
    if (ring > 4.5) { // one round lid closes it at the top
        at.x = 0.5;
        h = vec3(0.3);
    }
    vec2 edge = min(at, 1.0 - at) * vec2(wide, tall);
    float d = min(ring > 4.5 ? 1.0 : edge.x, edge.y);
    float breath = 0.75 + 0.25 * sin(SECONDS * (0.5 + h.y) + h.z * TURN);
    float hot = (0.35 + 0.65 * h.x) * breath;
    float seam = line(d, 0.0022, pixel) + 0.42 * exp(-d * 70.0) + 0.16 * exp(-d * 18.0);
    // a row of rivets inside every edge
    vec2 near = vec2(edge.x - 0.022, edge.y - 0.022);
    vec2 along = (fract(vec2(at.y * 5.0, at.x * floor(wide / 0.05 + 1.0))) - 0.5) * vec2(tall / 5.0, wide / floor(wide / 0.05 + 1.0));
    float rivet = min(length(vec2(near.x, along.x)), length(vec2(near.y, along.y)));
    float knob = 1.0 - smoothstep(0.0045, 0.0045 + 2.0 * pixel, rivet);
    return vec2(seam * hot, 0.55 + 0.65 * h.z + knob * 1.6);
}

// Half the width of the bell at this height; it stands from -1 to 1.
float profile(float y) {
    float flare = max(-0.55 - y, 0.0);
    float dome = clamp((y - 0.45) / 0.55, 0.0, 1.0);
    return (0.62 - 0.06 * y + 0.22 * flare * flare) * sqrt(max(1.0 - dome * dome * dome, 0.0));
}

// rgb: its light, a: how much it hides
vec4 bell(vec2 q, float pixel) {
    float x = q.x;
    float y = q.y;
    vec4 col = vec4(0.0);

    // the chain it hangs on, and the loop at its head
    float link = fract(y * 3.2) - 0.5;
    bool flat_ = mod(floor(y * 3.2), 2.0) < 1.0;
    float chain = flat_ ? abs(length(vec2(x * 2.6, link * 0.85)) - 0.34) * 0.38 : max(abs(x) - 0.012, abs(link) * 0.30 - 0.19);
    float loop = abs(length((q - vec2(0.0, 1.10)) * vec2(1.0, 0.8)) - 0.13);
    float iron = max(line(chain, 0.022, pixel) * step(1.28, y) * step(y, HOOK), line(loop, 0.035, pixel) * step(0.9, y));
    col = vec4(vec3(0.42, 0.13, 0.035) * iron, iron * 0.85);

    float bottom = profile(-1.0);
    vec2 inside = vec2(x / bottom, (y + 1.0) / 0.17);
    float mouth = length(inside);
    float half_ = profile(clamp(y, -1.0, 1.0));
    float side = abs(x) / max(half_, 0.001);
    if (y > -1.0 && y < 1.0 && side < 1.0) {
        float front = sqrt(1.0 - side * side);
        // height on the bell itself: its rings bow upwards, because it is seen from below
        float h = y - 0.17 * front * (1.0 - 0.5 * smoothstep(-1.0, 1.0, y));
        float phi = asin(clamp(x / half_, -1.0, 1.0));
        float w = pixel * 1.5;
        float carved = line(abs(h + 0.80), 0.016, w) + line(abs(h + 0.70), 0.007, w) + line(abs(h - 0.12), 0.012, w)
            + line(abs(h - 0.20), 0.007, w) + line(abs(h - 0.55), 0.012, w);
        float post = min(min(abs(phi), abs(abs(phi) - 0.62)), abs(abs(phi) - 1.22));
        carved += line(post, 0.030, w) * step(-0.70, h) * step(h, 0.55) * 0.8;
        // where it is struck
        float strike = length(vec2(phi * 0.62, h + 0.32));
        carved += line(abs(strike - 0.17), 0.012, w) + line(strike, 0.10 + 0.02 * cos(8.0 * atan(phi * 0.62, h + 0.32)), w);
        // studs in the upper fields
        vec2 stud = vec2(fract(phi / 0.155 + 0.5) - 0.5, fract((h - 0.24) / 0.10) - 0.5) * vec2(0.095, 0.10);
        float studs = (1.0 - smoothstep(0.018, 0.034, length(stud))) * step(0.24, h) * step(h, 0.54) * step(0.06, post);
        float rim = pow(side, 5.0);
        float glow = exp(-2.4 * (y + 1.0));
        vec3 body = vec3(0.150, 0.050, 0.022) * (0.5 + 0.9 * front) + heat(0.55) * (rim * 0.90 + 0.42 * glow);
        body += heat(0.62) * min(carved, 1.0) * (0.52 + 0.5 * glow) + heat(0.75) * studs * 0.52;
        col = vec4(body, 1.0);
    }
    if (mouth < 1.0) {
        // the fire inside, the far wall lit by it, and the clapper before it
        float fire = 0.62 + 0.38 * (1.0 - mouth) + 0.10 * sin(SECONDS * 5.0 + x * 9.0);
        vec3 in_ = heat(fire * (0.75 + 0.35 * inside.y));
        in_ = mix(in_, vec3(0.12, 0.03, 0.01), 1.0 - smoothstep(0.10, 0.13, length(vec2(x, (y + 1.02) * 1.2))));
        col = vec4(in_, 1.0);
    }
    float lip = abs(mouth - 1.0) * 0.17;
    col.rgb += heat(0.95) * line(lip, 0.013, pixel) * step(-1.3, y) * step(y, -0.7);
    col.a = max(col.a, line(lip, 0.013, pixel));
    return col;
}

// Sparks that climb; cells stand in columns around the sky.
float embers(vec3 dir, float columns, float climb, float pixel) {
    float u = (atan(dir.z, dir.x) / TURN + 0.5) * columns;
    float level = sqrt(max(1.0 - dir.y * dir.y, 0.0001));
    float size = TURN / columns;
    int column = int(floor(u));
    vec3 c = hash3(ivec3(column, int(columns), 1));
    float v = dir.y / size - SECONDS * climb * (0.6 + 0.8 * c.x) / size + c.y * 50.0;
    vec3 h = hash3(ivec3(column, int(floor(v)), int(columns)));
    if (h.z > 0.42) {
        return 0.0;
    }
    float sway = 0.12 * sin(SECONDS * 1.7 + h.y * TURN);
    vec2 at = (vec2(fract(u), fract(v)) - 0.25 - 0.5 * h.xy + vec2(sway, 0.0)) * size * vec2(level, 1.0);
    float wide = max(0.0016 + 0.0022 * h.y, pixel);
    return exp(-dot(at, at) / (wide * wide)) * (1.0 - smoothstep(0.35, 0.9, dir.y)) * smoothstep(-0.10, 0.05, dir.y);
}

vec4 sky(vec3 dir, float pixel) {
    float up = max(dir.y, 0.0);
    float struck = control.b;
    float age = 1.0 - struck;
    vec3 at = normalize(BELL);
    float off = length(dir - at);
    float wave = (off - 2.4 * age) * 6.0;
    float ring = exp(-wave * wave) * struck;

    vec2 wall = plates(dir, pixel);
    vec3 iron = mix(vec3(0.150, 0.046, 0.020), vec3(0.052, 0.020, 0.016), smoothstep(0.0, 0.7, up)) * wall.y;
    vec3 col = iron + heat(wall.x * (0.62 - 0.22 * up + 0.5 * struck * struck + 1.2 * ring));

    // smoke rolls under the iron and hides parts of it
    float angle = atan(dir.z, dir.x) / TURN + 0.5;
    float far = -log(up + 0.12);
    vec2 q = vec2(angle * 8.0 + far * 0.5, far * 2.0 + GameTime * 64.0);
    float n = cloudNoise(q, ivec2(8, 64)) * 0.5;
    n += cloudNoise(q * vec2(4.0, 2.0) + n * 3.0, ivec2(32, 128)) * 0.3;
    n += cloudNoise(q * vec2(8.0, 8.0) + n * 5.0, ivec2(64, 512)) * 0.2;
    float smoke = smoothstep(0.42, 0.74, n);
    vec3 lit = mix(vec3(0.44, 0.135, 0.040), vec3(0.090, 0.030, 0.020), smoothstep(0.02, 0.55, up));
    col = mix(col, lit * (0.6 + 0.9 * n), smoke * 0.80);

    // the fire below: tongues that lick up from behind the roofs
    float tongue = cloudNoise(vec2(angle * 128.0, up * 7.0 - GameTime * 1024.0), ivec2(128, 1024)) * 0.6
        + cloudNoise(vec2(angle * 256.0, up * 16.0 - GameTime * 2048.0), ivec2(256, 2048)) * 0.4;
    float flame = smoothstep(0.0, 0.34, tongue - 0.12 - up * 2.4);
    col = mix(col, HAZE, exp(-up * 13.0));
    col += (heat(0.80) * flame * 0.55 + vec3(0.35, 0.22, 0.06) * flame * flame) * smoothstep(0.0, 0.10, up);
    col += vec3(0.50, 0.16, 0.035) * 9.0 * up * exp(1.0 - 9.0 * up) * 0.55;

    if (dot(dir, at) > 0.55) {
        vec2 p = picture(dir, at) / BELL_SIZE;
        float a = 0.13 * struck * sin(age * 21.0); // it swings on its chain
        p.y -= HOOK;
        p = vec2(cos(a) * p.x - sin(a) * p.y, sin(a) * p.x + cos(a) * p.y);
        p.y += HOOK;
        vec4 b = bell(p, pixel / BELL_SIZE);
        // a ghost: the smoke before it, the iron faintly through it
        col += vec3(0.60, 0.17, 0.035) * exp(-2.6 * max(length(p * vec2(1.25, 1.0)) - 0.6, 0.0)) * (0.30 + 0.9 * struck);
        col = mix(col, b.rgb * (1.0 + 1.1 * struck), b.a * (0.88 - 0.42 * smoke));
    }

    col += heat(1.0) * (embers(dir, 44.0, 0.030, pixel) + 0.7 * embers(dir, 90.0, 0.018, pixel));
    // a stroke: a wave of light runs out from the bell over the whole sky
    col += vec3(0.85, 0.30, 0.070) * (0.65 * ring + 0.18 * struck * struck);
    return vec4(col, control.r);
}
