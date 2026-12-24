#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:domain.glsl>

// Coffin of the Iron Mountain: the floor of a crater. Lava creeps through the cracks and falls down the walls.

const float CRATER = 44.0;

vec3 molten(float heat) {
    return vec3(1.0, 0.20, 0.025) * heat * 1.6 + vec3(1.0, 0.62, 0.18) * heat * heat * heat * 1.9;
}

// x: distance to the nearest crack, y: random number of the plate
vec2 plates(vec2 p) {
    vec2 cell = floor(p);
    float first = 9.0;
    float second = 9.0;
    float id = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            vec2 o = vec2(float(x), float(y));
            vec3 h = hash3(ivec3(ivec2(cell + o), 71));
            vec2 d = cell + o + h.xy - p;
            float r = dot(d, d);
            if (r < first) {
                second = first;
                first = r;
                id = h.z;
            } else if (r < second) {
                second = r;
            }
        }
    }
    return vec2(sqrt(second) - sqrt(first), id);
}

vec3 room(vec3 dir, vec3 e, float pixel) {
    float t = SECONDS;
    // hot air over the ground
    float low = exp(-abs(dir.y) * 7.0);
    dir = normalize(dir + (vec3(softNoise(dir * 34.0 - vec3(0.0, t * 1.9, 0.0)), softNoise(dir * 34.0 + vec3(9.0, -t * 1.9, 0.0)), 0.5) - 0.5) * 0.020 * low);

    float wall = toWall(e, dir, CRATER);
    float ground = toFloor(e, dir);
    float pulse = 0.85 + 0.15 * sin(t * 0.9) * (1.0 - 0.7 * control.b);
    vec3 col;
    if (ground < wall) {
        vec3 p = e + dir * ground;
        vec2 bend = vec2(softNoise(vec3(p.xz * 0.35, 1.0)), softNoise(vec3(p.xz * 0.35, 9.0))) * 1.5;
        vec2 big = plates(p.xz * 0.17 + bend * 0.45);
        vec2 small = plates(p.xz * 0.62 + bend);
        float blur = clamp(pixel * ground * 0.9, 0.0, 0.5);
        float flow = 0.45 + 0.55 * softNoise(vec3(p.xz * 0.5 + bend + vec2(t * 0.22, t * 0.13), t * 0.16));
        float heat = ramp(0.17 + blur, 0.0, big.x) * flow + ramp(0.075 + blur, 0.0, small.x) * flow * flow * 0.55;
        float glow = exp(-big.x * 5.0) * flow;
        float grain = rough(vec3(p.xz * 2.4, 2.0));
        vec3 crust = vec3(0.036, 0.026, 0.026) * (0.45 + 1.0 * grain) * (0.7 + 0.6 * big.y);
        col = crust + molten(heat * pulse) + vec3(0.42, 0.075, 0.012) * glow * glow * 0.55 * pulse;
        col = mix(col, vec3(0.34, 0.070, 0.018), 1.0 - exp(-ground * 0.017));
    } else {
        vec3 p = e + dir * wall;
        float around = atan(p.z, p.x);
        vec3 n = vec3(p.x, 0.0, p.z) / CRATER;
        float rimAt = 30.0 + 13.0 * softNoise(n * 3.1) + 4.0 * softNoise(n * 14.0);
        if (p.y > rimAt) {
            // smoke over the mouth of the mountain, lit from below
            vec3 q = e + dir * (70.0 / max(dir.y, 0.05));
            float smoke = rough(vec3(q.xz * 0.028 + t * 0.022, t * 0.03));
            float lit = ramp(0.35, 0.8, smoke);
            col = mix(vec3(0.035, 0.012, 0.012), vec3(0.62, 0.13, 0.030), lit * lit) * (0.35 + 0.65 * ramp(1.0, 0.35, dir.y));
            col += vec3(0.60, 0.13, 0.03) * exp(-(p.y - rimAt) * 0.16) * 0.5;
        } else {
            float ledge = softNoise(vec3(n.xz * 7.0, p.y * 0.55)) * 0.6 + softNoise(vec3(n.xz * 21.0, p.y * 0.22)) * 0.4;
            float strata = 0.5 + 0.5 * sin(p.y * 1.3 + ledge * 6.0 + softNoise(n * 5.0) * 9.0);
            vec3 rock = vec3(0.060, 0.034, 0.030) * (0.30 + 0.9 * ledge * ledge + 0.35 * strata);
            float below = exp(-p.y * 0.085);
            col = rock * (0.5 + 5.5 * below * pulse) + vec3(0.30, 0.050, 0.010) * below * below * 0.9;
            // lava falls
            float lane = (around / TURN + 0.5) * 9.0;
            vec3 h = hash3(ivec3(int(floor(lane)), 4, 4));
            float width = 0.030 + 0.085 * h.y;
            float x = fract(lane) - 0.5 - 0.22 * (h.x - 0.5) + 0.05 * (softNoise(vec3(p.y * 0.16, h.z * 40.0, 1.0)) - 0.5);
            float body = ramp(width, width * 0.35, abs(x)) * step(h.z, 0.72);
            float streak = softNoise(vec3(x * 46.0, p.y * 0.30 + t * 2.6, h.z * 30.0)) * 0.6 + softNoise(vec3(x * 120.0, p.y * 0.8 + t * 4.0, h.z * 9.0)) * 0.4;
            float fade = ramp(rimAt, rimAt - 4.0, p.y);
            col = mix(col, molten(0.42 + 0.62 * streak), body * fade);
            col += vec3(0.70, 0.13, 0.02) * exp(-abs(x) * 13.0) * step(h.z, 0.72) * fade * 0.34;
            col += vec3(0.85, 0.30, 0.08) * exp(-p.y * 0.55) * exp(-abs(x) * 9.0) * step(h.z, 0.72) * 0.7;
        }
    }
    float embers = sparks(e, dir, 5.0, 1.1, 0.9, pixel) * 0.7 + sparks(e, dir, 11.0, 1.7, 1.5, pixel) + sparks(e, dir, 23.0, 2.6, 2.2, pixel);
    return col + vec3(1.0, 0.42, 0.10) * embers * 2.6;
}
