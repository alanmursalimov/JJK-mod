#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:domain.glsl>

// Chimera Shadow Garden: black water without a shore under a dying light, and hands that reach out of it.

// One ring of hands standing in the water. Returns how much of the sky it covers.
float hands(vec3 e, vec3 dir, float radius, float count, float tall, float layer) {
    vec3 p = e + dir * toWall(e, dir, radius);
    float cell = (atan(p.z, p.x) / TURN + 0.5) * count;
    float id = mod(floor(cell), count);
    vec3 h = hash3(ivec3(int(id), int(layer), 21));
    float size = tall * (0.55 + 0.45 * h.y);
    // each one comes up, holds still and goes under again in its own time
    float cycle = fract(SECONDS / (15.0 + 12.0 * h.z) + h.x);
    float up = ramp(0.0, 0.22, cycle) * ramp(0.86, 0.60, cycle);
    float reach = size * 3.0 * (1.0 - up);
    vec2 uv = vec2((fract(cell) - 0.5) * TURN * radius / count - (h.x - 0.5) * size, p.y + reach) / size;
    float sway = 0.10 * sin(SECONDS * 0.7 + h.y * 30.0);
    uv.x += sway * uv.y * uv.y * 0.35;
    uv.x *= h.z > 0.5 ? 1.0 : -1.0;
    float d = hand(uv, 0.20 + 0.45 * ramp(0.45, 0.70, cycle) + 0.10 * sin(SECONDS * 1.3 + h.z * 20.0));
    return ramp(0.035, -0.015, d) * ramp(0.02, 0.10, up);
}

vec3 sky(vec3 dir, vec3 e) {
    float t = SECONDS;
    vec3 n = turnY(dir, t * 0.006);
    float smoke = rough(vec3(n.x * 2.2, n.y * 5.5 - t * 0.02, n.z * 2.2) + 3.0);
    float high = clamp(dir.y, 0.0, 1.0);
    vec3 col = mix(vec3(0.120, 0.135, 0.245), vec3(0.012, 0.012, 0.034), ramp(0.0, 0.55, high));
    col += vec3(0.62, 0.66, 0.90) * exp(-high * 13.0) * (0.35 + 0.65 * softNoise(vec3(n.xz * 2.4, 5.0)));
    col *= 0.45 + 1.0 * ramp(0.25, 0.80, smoke);
    // an eclipsed moon, almost overhead
    vec3 moon = normalize(vec3(0.42, 0.62, -0.50));
    float away = acos(clamp(dot(dir, moon), -1.0, 1.0));
    col = mix(col, vec3(0.004, 0.004, 0.010), ramp(0.112, 0.106, away));
    col += vec3(0.66, 0.68, 0.98) * (exp(-abs(away - 0.112) * 95.0) * 0.9 + exp(-max(away - 0.112, 0.0) * 9.0) * 0.16);
    col = mix(col, vec3(0.055, 0.060, 0.125), hands(e, dir, 64.0, 17.0, 6.0, 1.0));
    col = mix(col, vec3(0.018, 0.020, 0.050), hands(e, dir, 40.0, 11.0, 4.6, 2.0));
    return mix(col, vec3(0.002, 0.002, 0.007), hands(e, dir, 24.0, 7.0, 2.7, 3.0));
}

vec3 room(vec3 dir, vec3 e, float pixel) {
    if (dir.y >= 0.0) {
        return sky(dir, e);
    }
    float far = toFloor(e, dir);
    vec3 p = e + dir * min(far, 400.0);
    // rings spreading from drops, two sizes
    vec2 slope = vec2(0.0);
    for (int k = 0; k < 2; k++) {
        float size = k == 0 ? 7.0 : 3.6;
        vec2 grid = p.xz / size;
        vec2 cell = floor(grid);
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                vec2 c = cell + vec2(float(x), float(y));
                vec3 h = hash3(ivec3(ivec2(c), 40 + k));
                float age = fract(SECONDS / (4.0 + 3.0 * h.z) + h.x);
                vec2 away = (grid - c - 0.25 - 0.5 * h.xy) * size;
                float r = length(away);
                float front = r - age * size * 1.05;
                float ring = sin(front * 7.0) * exp(-front * front * 1.7) * (1.0 - age) * (1.0 - age);
                slope += away / max(r, 0.05) * ring * 0.16;
            }
        }
    }
    slope += (vec2(softNoise(vec3(p.xz * 0.9, SECONDS * 0.25)), softNoise(vec3(p.xz * 0.9 + 40.0, SECONDS * 0.25))) - 0.5) * 0.07;
    slope *= 1.0 / (1.0 + far * 0.055);
    vec3 up = normalize(vec3(-slope.x, 1.0, -slope.y));
    vec3 bounce = reflect(dir, up);
    bounce.y = abs(bounce.y) + 0.002;
    float clear = 0.16 + 0.84 * pow(1.0 - clamp(dot(-dir, up), 0.0, 1.0), 3.0);
    vec3 col = sky(normalize(bounce), vec3(e.x, 0.15, e.z)) * clear + vec3(0.004, 0.005, 0.014);
    // darker shapes turning below the surface
    float under = rough(vec3(p.xz * 0.16 + 5.0, SECONDS * 0.05));
    col += vec3(0.022, 0.018, 0.060) * ramp(0.45, 0.75, under) * (1.0 - clear);
    return col;
}
