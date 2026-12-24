#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:domain.glsl>

// Authentic Mutual Love: a meadow at the last light of the day. Blades stand in the grass as far as you can see.

const vec3 SUN = normalize(vec3(-0.55, 0.085, -0.83));

vec3 sky(vec3 dir, float pixel) {
    float high = max(dir.y, 0.0);
    float toSun = max(dot(dir, SUN), 0.0);
    vec3 col = mix(vec3(0.98, 0.42, 0.30), vec3(0.50, 0.23, 0.42), ramp(0.0, 0.22, high));
    col = mix(col, vec3(0.085, 0.090, 0.270), ramp(0.10, 0.75, high));
    col = mix(col * vec3(0.52, 0.50, 0.78), col, 0.25 + 0.75 * ramp(-0.6, 0.9, dot(dir, SUN)));
    // long thin clouds, lit from beneath
    vec2 q = dir.xz / (high + 0.12);
    float cloud = rough(vec3(q.x * 0.55 + q.y * 0.25, q.y * 1.5 - q.x * 0.4, SECONDS * 0.012) + vec3(SECONDS * 0.010, 0.0, 0.0));
    float bank = ramp(0.46, 0.74, cloud) * ramp(0.015, 0.14, high);
    vec3 lit = mix(vec3(0.42, 0.20, 0.38), vec3(1.25, 0.56, 0.36), ramp(0.2, 1.0, toSun) * 0.8 + 0.2 * (1.0 - high));
    col = mix(col, lit, bank * 0.75);
    col += vec3(1.0, 0.60, 0.34) * (pow(toSun, 9.0) * 0.40 + pow(toSun, 90.0) * 0.60);
    float disc = acos(clamp(dot(dir, SUN), -1.0, 1.0));
    col = mix(col, vec3(2.2, 1.50, 0.95), ramp(0.062, 0.058, disc));
    // the first stars
    vec3 s = dir * 60.0;
    vec3 h = hash3(ivec3(floor(s)));
    float star = h.x > 0.975 ? ramp(0.16, 0.0, length(fract(s) - 0.5)) : 0.0;
    return col + vec3(0.8, 0.85, 1.0) * star * ramp(0.35, 0.8, high) * (1.0 - bank);
}

// One ring of blades stuck in the ground. x: how much is covered, y: light on the edge.
vec2 blades(vec3 e, vec3 dir, float radius, float count, float layer, float pixel) {
    vec3 p = e + dir * toWall(e, dir, radius);
    float cell = (atan(p.z, p.x) / TURN + 0.5) * count;
    vec3 h = hash3(ivec3(int(mod(floor(cell), count)), int(layer), 63));
    vec2 uv = vec2((fract(cell) - 0.5) * TURN * radius / count - (h.x - 0.5) * 0.8, p.y);
    float lean = (h.y - 0.5) * 0.9;
    uv = vec2(uv.x * cos(lean) - uv.y * sin(lean), uv.x * sin(lean) + uv.y * cos(lean)) / (1.35 + 0.75 * h.z);
    float blur = pixel * radius;
    float blade = max(abs(uv.x) - 0.060, uv.y - 1.25);
    float guard = max(abs(uv.x) - 0.24, abs(uv.y - 1.27) - 0.035);
    float grip = max(abs(uv.x) - 0.036, abs(uv.y - 1.45) - 0.20);
    float d = min(min(blade, guard), min(grip, length(uv - vec2(0.0, 1.68)) - 0.060));
    float shine = pow(max(sin(SECONDS * 0.55 + h.x * 40.0), 0.0), 24.0);
    float glint = exp(-square((uv.y - fract(SECONDS * 0.55 / TURN + h.x * 6.4) * 1.4) * 5.0)) * shine * step(uv.y, 1.25);
    return vec2(ramp(blur, -blur, d), ramp(-0.028 - blur, 0.0, d) * 0.35 + glint * 1.6) * step(0.0, p.y);
}

vec3 room(vec3 dir, vec3 e, float pixel) {
    float t = SECONDS;
    vec3 haze = mix(vec3(0.42, 0.22, 0.36), vec3(1.05, 0.50, 0.32), ramp(-0.2, 1.0, dot(normalize(vec3(dir.x, 0.0, dir.z)), normalize(vec3(SUN.x, 0.0, SUN.z)))));
    vec3 col;
    float ground = toFloor(e, dir);
    if (ground > 900.0) {
        col = sky(vec3(dir.x, max(dir.y, 0.0), dir.z), pixel);
        // hills
        float around = atan(dir.z, dir.x);
        vec3 n = vec3(cos(around), sin(around), 0.0);
        float ridge = 0.028 * softNoise(n * 2.2 + 4.0) + 0.012 * softNoise(n * 8.0);
        col = mix(col, haze * vec3(0.42, 0.40, 0.62), ramp(0.001, -0.001, dir.y - ridge));
    } else {
        vec3 p = e + dir * ground;
        // gusts running over the grass
        float gust = softNoise(vec3(p.xz * 0.13 + vec2(t * 0.42, t * 0.20), 2.0)) * 0.65 + softNoise(vec3(p.xz * 0.42 + vec2(t * 0.95, t * 0.45), 6.0)) * 0.35;
        vec2 along = vec2(p.x * 0.8 + p.z * 0.6, p.z * 0.8 - p.x * 0.6);
        float near = exp(-ground * 0.075);
        float straw = softNoise(vec3(along.x * 9.0 + gust * 4.0, along.y * 5.0, 1.0)) * 0.6 + softNoise(vec3(along.x * 21.0 + gust * 7.0, along.y * 13.0, 8.0)) * 0.4;
        straw = mix(0.5, straw, near * 0.75);
        float facing = 0.5 + 0.5 * dot(normalize(vec3(dir.x, 0.0, dir.z)), normalize(vec3(SUN.x, 0.0, SUN.z)));
        vec3 dark = vec3(0.070, 0.045, 0.085);
        vec3 bright = mix(vec3(0.30, 0.19, 0.30), vec3(0.82, 0.40, 0.25), facing);
        col = mix(dark, bright, clamp(straw * straw * 1.25 * (0.35 + 1.1 * gust), 0.0, 1.0));
        col = mix(col, haze * 0.72, 1.0 - exp(-ground * 0.020));
    }
    vec3 edge = mix(vec3(0.75, 0.55, 0.85), vec3(1.5, 0.85, 0.50), ramp(-0.2, 1.0, dot(dir, SUN)));
    for (int i = 3; i >= 0; i--) {
        float radius = 14.0 + float(i) * (4.5 + 2.6 * float(i));
        vec2 b = blades(e, dir, radius, floor(radius * 1.25), float(i), pixel);
        float mist = 1.0 - exp(-radius * 0.016);
        col = mix(col, mix(vec3(0.030, 0.022, 0.055), haze * 0.55, mist * 0.75) + edge * b.y, b.x);
    }
    float light = sparks(e, dir, 6.0, 1.5, 0.16, pixel) * 0.8 + sparks(e, dir, 10.5, 2.0, 0.24, pixel) + sparks(e, dir, 21.0, 2.8, 0.32, pixel);
    return col + vec3(1.0, 0.72, 0.86) * light * 1.9;
}
