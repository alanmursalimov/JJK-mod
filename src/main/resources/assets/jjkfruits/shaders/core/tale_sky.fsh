#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:sky.glsl>

// The domains of the archive's seven strongest enemies, one KIND each (set by client.fx.BloodSkyVisual):
// 0 Tallow, 1 Moth Mother, 2 Glass, 3 Railman, 4 Rime, 5 Paper Eater, 6 Hollow King.

// HAZE: what the sky fades to at and below the horizon, the same colour as the fog in BloodSkyVisual.
#if KIND == 0
const vec3 HAZE = vec3(0.44, 0.24, 0.09);
#elif KIND == 1
const vec3 HAZE = vec3(0.23, 0.17, 0.29);
#elif KIND == 2
const vec3 HAZE = vec3(0.42, 0.50, 0.58);
#elif KIND == 3
const vec3 HAZE = vec3(0.09, 0.12, 0.26);
#elif KIND == 4
const vec3 HAZE = vec3(0.58, 0.72, 0.82);
#elif KIND == 5
const vec3 HAZE = vec3(0.36, 0.29, 0.20);
#else
const vec3 HAZE = vec3(0.17, 0.07, 0.25);
#endif

// How sharp something still is where one pixel covers this much of it.
float near(float size, float covered) {
    return ramp(size, size * 0.25, covered);
}

float box(vec2 p, vec2 half_) {
    vec2 d = abs(p) - half_;
    return max(d.x, d.y);
}

vec2 turn(vec2 p, float a) {
    float s = sin(a);
    float c = cos(a);
    return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
}

// A flame standing on (0, 0), about 1 high: x its body, y the light around it.
vec2 flame(vec2 p, float phase) {
    p.x += 0.10 * p.y * sin(SECONDS * 5.0 + phase) + 0.05 * p.y * sin(SECONDS * 11.0 + phase * 3.0);
    float wide = 0.24 * sqrt(max(p.y, 0.0)) * max(1.05 - p.y, 0.0) * 1.9;
    float body = ramp(0.06, -0.06, abs(p.x) - wide) * step(0.0, p.y) * step(p.y, 1.0);
    return vec2(body, exp(-2.2 * length(p - vec2(0.0, 0.4))));
}

// Nearest and second nearest of scattered points: distances, and the cell of the nearest.
vec4 shards(vec2 p) {
    vec2 cell = floor(p);
    vec4 best = vec4(9.0, 9.0, 0.0, 0.0);
    for (int i = -1; i <= 1; i++) {
        for (int j = -1; j <= 1; j++) {
            vec2 c = cell + vec2(i, j);
            float d = length(c + 0.1 + 0.8 * hash3(ivec3(ivec2(c), 11)).xy - p);
            best = d < best.x ? vec4(d, best.x, c) : vec4(best.x, min(best.y, d), best.zw);
        }
    }
    return best;
}

#if KIND == 0
// The Long Dinner: a hall without a ceiling, wreaths of candles one above the other, wax running from them.
vec3 view(vec3 dir, float up, float angle, float pixel) {
    float high = asin(clamp(dir.y, 0.0, 1.0));
    float level = sqrt(max(1.0 - dir.y * dir.y, 0.0001));
    vec3 col = mix(vec3(0.16, 0.055, 0.035), vec3(0.035, 0.014, 0.018), ramp(0.0, 0.8, up));
    // red drapes with folds behind everything
    float fold = sin(angle * TURN * 36.0 + 1.5 * sin(angle * TURN * 7.0 + up * 3.0));
    col *= 0.75 + 0.35 * fold;
    for (int i = 0; i < 4; i++) {
        float ring = 0.24 + 0.29 * float(i);
        float count = floor(40.0 * cos(ring) / (1.0 + 0.25 * float(i)));
        float size = TURN * cos(ring) / count;
        float u = (angle + 0.003 * SECONDS * (mod(float(i), 2.0) * 2.0 - 1.0) * 0.4) * count;
        float cell = mod(floor(u), count);
        vec3 h = hash3(ivec3(int(cell), i, 21));
        vec2 at = vec2((fract(u) - 0.5) * size * level / cos(ring), high - ring);
        float light = 1.0 + 0.8 * control.b;
        // the iron, and the wax that hangs from it
        float iron = line(abs(at.y), 0.006, pixel);
        float drip = 0.02 + 0.07 * h.x;
        float wax = ramp(pixel, -pixel, box(at + vec2(0.0, 0.5 * drip), vec2(0.007 + 0.006 * h.y, 0.5 * drip)));
        float tall = 0.045 + 0.05 * h.z;
        float body = ramp(pixel, -pixel, box(at - vec2(0.0, 0.5 * tall), vec2(0.014, 0.5 * tall)));
        vec2 f = flame((at - vec2(0.0, tall)) / 0.06, h.x * 40.0);
        col = mix(col, vec3(0.10, 0.06, 0.05), iron);
        col = mix(col, vec3(0.86, 0.66, 0.40) * (0.45 + 0.55 * exp(-(tall - at.y) * 16.0)), max(wax * 0.8, body));
        col += vec3(0.70, 0.30, 0.07) * f.y * 0.62 * light;
        col = mix(col, vec3(1.30, 0.95, 0.45), f.x);
    }
    return col;
}
#elif KIND == 1
// Ten Thousand Porch Lights: an endless evening, every lamp of the town hangs in it, and moths circle them.
vec3 view(vec3 dir, float up, float angle, float pixel) {
    vec3 col = mix(vec3(0.24, 0.15, 0.27), vec3(0.045, 0.040, 0.095), ramp(0.0, 0.65, up));
    float level = sqrt(max(1.0 - dir.y * dir.y, 0.0001));
    float high = asin(clamp(dir.y, 0.0, 1.0));
    for (int i = 0; i < 3; i++) {
        float rows = 4.0 + 3.0 * float(i);
        float size = TURN * 0.25 / rows;
        float v = high / size - 0.15 * float(i);
        float row = floor(v);
        float count = max(3.0, floor(4.0 * rows * cos((row + 0.5) * size)));
        float u = angle * count + hash3(ivec3(int(row), i, 3)).x + SECONDS * 0.004;
        float cell = mod(floor(u), count);
        vec3 h = hash3(ivec3(int(cell), int(row), 40 + i));
        if (h.z > 0.5) {
            continue;
        }
        vec2 at = (vec2(fract(u), fract(v)) - 0.5) * vec2(TURN * level / count, size);
        at -= (h.xy - 0.5) * size * 0.45;
        float r = size * 0.13;
        float flick = 0.85 + 0.15 * sin(SECONDS * (2.0 + 3.0 * h.x) + h.y * TURN) + 0.6 * control.b;
        float fade = 1.0 - 0.17 * float(i);
        // glass, roof and hook of a porch lamp
        float glass = ramp(pixel, -pixel, box(at, vec2(r * 0.7, r)));
        float roof = ramp(pixel, -pixel, max(abs(at.x) - r * 1.25 + (at.y - r) * 0.9, abs(at.y - r * 1.4) - r * 0.4));
        float wire = line(abs(at.x), 0.0012, pixel) * step(r, at.y);
        col = mix(col, vec3(0.020, 0.015, 0.035), max(roof, wire * 0.6));
        col += vec3(1.0, 0.58, 0.22) * (0.46 * exp(-dot(at, at) / (r * r * 5.0)) + 0.05 * exp(-length(at) / (r * 3.0))) * flick * fade;
        col = mix(col, vec3(1.25, 0.96, 0.55) * flick * fade, glass);
        // and a moth for every lamp
        {
            float way = SECONDS * (0.9 + h.z) + h.x * 30.0;
            vec2 m = at - vec2(cos(way), 0.7 * sin(way * 1.3)) * r * 2.1;
            m = turn(m, 0.6 * sin(way)) / (r * 0.95);
            m.x = abs(m.x) / (0.35 + 0.65 * abs(sin(SECONDS * 9.0 + h.y * 20.0)));
            float wing = max(m.x - 1.0, abs(m.y - 0.35 * m.x) - 0.28 - 0.35 * m.x);
            col = mix(col, vec3(0.10, 0.075, 0.11), ramp(0.08, -0.08, wing) * fade);
        }
    }
    return col;
}
#elif KIND == 2
// The Wrong Side: the sky is a broken mirror, and every piece of it shows another sky.
vec3 view(vec3 dir, float up, float angle, float pixel) {
    vec2 p = dir.xz / (0.45 + dir.y); // the whole half sphere on one round picture
    vec3 col = vec3(0.0);
    vec4 s = shards(p * 2.6);
    vec3 h = hash3(ivec3(ivec2(s.zw), 5));
    vec3 k = hash3(ivec3(ivec2(s.zw), 6));
    // a tilted horizon of its own, that slowly turns
    vec2 q = turn(p - h.xy, TURN * h.z + 0.10 * sin(SECONDS * 0.3 + k.x * TURN));
    float day = q.y * 1.5 + k.y - 0.5;
    vec3 sky_ = mix(vec3(0.72, 0.84, 0.92), vec3(0.17, 0.30, 0.46), clamp(day, 0.0, 1.0));
    vec3 ground = mix(vec3(0.12, 0.16, 0.20), vec3(0.04, 0.05, 0.08), clamp(-day * 1.4, 0.0, 1.0));
    // roofs that stand on their heads
    float roofs = 0.10 * floor(4.0 * hash3(ivec3(int(floor(q.x * 9.0)), int(k.z * 90.0), 8)).x) * 0.6;
    col = mix(ground, sky_, ramp(-0.012, 0.012, day - roofs));
    col = mix(col, k * vec3(0.7, 0.8, 0.9), 0.14);
    float shine = exp(-square(dot(q, vec2(0.6, 0.8)) * 3.0 - mod(SECONDS * 0.35 + k.x * 9.0, 9.0) + 2.0) * 3.0);
    col += vec3(0.55, 0.62, 0.66) * shine * 0.5;
    float gap = square(s.y) - square(s.x); // straight edges
    float w = pixel * 4.0;
    col = mix(col, vec3(0.015, 0.02, 0.035), line(gap, 0.030, w));
    col += vec3(0.70, 0.95, 1.0) * line(abs(gap - 0.045), 0.010, w) * (0.5 + 0.9 * h.x + 1.2 * control.b);
    return col;
}
#elif KIND == 3
// Last Service: the tracks run overhead from one end of the night to the other, and a train without a stop on them.
vec3 view(vec3 dir, float up, float angle, float pixel) {
    vec3 col = mix(vec3(0.075, 0.095, 0.22), vec3(0.012, 0.016, 0.050), ramp(0.0, 0.6, up));
    // stars, drawn long by the speed
    vec2 sky_ = vec2(dir.x, dir.z) / (0.3 + dir.y);
    vec2 cell = floor(sky_ * vec2(26.0, 5.0));
    vec3 st = hash3(ivec3(ivec2(cell), 9));
    vec2 in_ = fract(sky_ * vec2(26.0, 5.0)) - 0.5;
    col += vec3(0.65, 0.75, 1.0) * step(0.72, st.x) * exp(-square(in_.x * 14.0)) * ramp(0.45, 0.1, abs(in_.y)) * (0.25 + 0.5 * st.y);
    if (dir.y < 0.02) {
        return col;
    }
    vec2 p = turn(dir.xz / dir.y, 0.55); // a level ceiling
    float cover = pixel * (1.0 + dot(p, p)); // of it by one pixel
    for (int i = -1; i <= 1; i++) {
        float x = p.x - 2.5 * float(i);
        float sleeper = line(abs(fract(p.y * 2.2) - 0.5) / 2.2, 0.055, cover) * line(abs(x), 0.46, cover) * near(0.3, cover);
        float rail = line(abs(abs(x) - 0.30), 0.028, cover);
        float glint = 0.5 + 0.5 * softNoise(vec3(p.y * 0.7 - SECONDS * 3.0, float(i) * 9.0, 1.0));
        col = mix(col, vec3(0.13, 0.10, 0.11), sleeper * 0.85);
        col = mix(col, vec3(0.45, 0.55, 0.85) * (0.35 + 0.9 * glint), rail * near(0.6, cover));
        // the train: carriages of 5, the windows of one after the other
        float dir_ = i == 0 ? 1.0 : -1.0;
        float run = mod(p.y * dir_ + SECONDS * (i == 0 ? 7.0 : 4.5) + 23.0 * float(i), i == 0 ? 60.0 : 90.0);
        float cars = i == 0 ? 25.0 : 15.0;
        if (run < cars) {
            vec2 c = vec2(x, mod(run, 5.0) - 2.5);
            float body = ramp(cover, -cover, box(c, vec2(0.52, 2.38)));
            vec2 pane = vec2(abs(x) - 0.33, abs(fract(run) - 0.5));
            float windows = ramp(cover, -cover, box(pane, vec2(0.10, 0.34)));
            vec3 paint = mix(vec3(0.045, 0.060, 0.16), vec3(0.42, 0.10, 0.12), line(abs(abs(x) - 0.17), 0.02, cover));
            vec3 lit = vec3(1.20, 0.88, 0.42) * (hash3(ivec3(int(run), i, 2)).x > 0.12 ? 1.0 : 0.25);
            col = mix(col, mix(paint, lit, windows), body);
        }
        // its light runs along the rails before it
        float ahead = run - cars;
        col += vec3(1.0, 0.70, 0.30) * exp(-square(x * 3.0)) * exp(-max(ahead, 0.0) * 0.5) * step(0.0, ahead) * 0.8;
        // when he rings, a signal changes along the whole line
        col += vec3(0.95, 0.16, 0.12) * control.b * exp(-square(x * 2.2)) * 0.5;
    }
    return col;
}
#elif KIND == 4
// No Shore: the ice is above. Whoever looks up sees it from below, with the cuts of the skates in it.
vec3 view(vec3 dir, float up, float angle, float pixel) {
    vec2 p = dir.xz / (dir.y + 0.10) * 1.3;
    float cover = pixel * (1.0 + dot(p, p));
    float deep = rough(vec3(p * 0.8, SECONDS * 0.02));
    vec3 col = mix(vec3(0.30, 0.52, 0.68), vec3(0.74, 0.88, 0.95), ramp(0.30, 0.68, deep));
    // the light of a sun that nobody has seen here
    col += vec3(0.24, 0.26, 0.22) * exp(-1.1 * length(p - vec2(0.8, -0.6)));
    vec2 q = p + 0.25 * vec2(softNoise(vec3(p * 2.0, 1.0)), softNoise(vec3(p * 2.0, 5.0)));
    vec4 floe = shards(q * 0.75);
    vec4 crack = shards(q * 2.7 + 9.0);
    float big = square(floe.y) - square(floe.x);
    float small = square(crack.y) - square(crack.x);
    col = mix(col, vec3(0.12, 0.30, 0.46), exp(-big * 14.0) * 0.55 * near(0.5, cover));
    col = mix(col, vec3(0.95, 0.99, 1.0), line(big, 0.016, cover) * near(0.4, cover));
    col = mix(col, vec3(0.88, 0.96, 1.0), line(small, 0.018, cover * 2.7) * 0.45 * near(0.2, cover) * step(0.45, softNoise(vec3(p * 1.3, 8.0))));
    // skate cuts: arcs of large circles, one of them being drawn just now
    for (int i = 0; i < 7; i++) {
        vec3 h = hash3(ivec3(i, 3, 31));
        vec3 k = hash3(ivec3(i, 4, 31));
        vec2 c = (h.xy - 0.5) * 5.0;
        float r = 0.5 + 1.6 * h.z;
        float d = abs(length(p - c) - r - 0.05 * sin(atan(p.y - c.y, p.x - c.x) * 2.0 + k.x * 9.0));
        float turned = fract(atan(p.y - c.y, p.x - c.x) / TURN + k.y - SECONDS * (i < 2 ? 0.09 : 0.0));
        float arc = i < 2 ? turned * turned : ramp(0.0, 0.1, turned) * ramp(0.75, 0.6, turned);
        col = mix(col, vec3(1.0), line(d, 0.010, cover) * arc * near(0.25, cover) * 0.9);
        col += vec3(0.20, 0.35, 0.45) * exp(-d * 26.0) * arc * (i < 2 ? 0.5 + control.b : 0.12);
    }
    // bubbles under it
    vec2 b = p * 7.0;
    vec3 h = hash3(ivec3(ivec2(floor(b)), 77));
    float ring = abs(length(fract(b) - 0.3 - 0.4 * h.xy) - 0.10 - 0.12 * h.z);
    col += vec3(0.30) * line(ring, 0.03, cover * 7.0) * step(0.90, h.y) * near(0.12, cover);
    return col;
}
#elif KIND == 5
// The Unwritten Library: shelves without an end on every side, and torn pages that fall between them.
vec3 view(vec3 dir, float up, float angle, float pixel) {
    float level = sqrt(max(1.0 - dir.y * dir.y, 0.0001));
    float height = dir.y / level; // on an upright round wall
    float shelf = height * 6.0;
    float row = floor(shelf);
    float cover = pixel / level * 6.0;
    float bays = 20.0;
    float bay = angle * bays;
    vec2 at = vec2(fract(bay), fract(shelf));
    float books = 16.0;
    float n = floor(at.x * books);
    ivec2 bayRow = ivec2(int(mod(floor(bay), bays)), int(row));
    vec3 h = hash3(ivec3(bayRow.x * 16 + int(n), bayRow.y, 13));
    vec3 k = hash3(ivec3(bayRow, 14));
    float x = fract(at.x * books);
    vec3 col = vec3(0.030, 0.020, 0.016);
    // the spine: leather in four colours, a gold band, some are missing
    float tall = 0.55 + 0.30 * h.x;
    vec3 leather = h.y < 0.3 ? vec3(0.26, 0.10, 0.07) : h.y < 0.55 ? vec3(0.09, 0.17, 0.14) : h.y < 0.8 ? vec3(0.25, 0.18, 0.09) : vec3(0.10, 0.11, 0.20);
    float round_ = 0.45 + 0.75 * (1.0 - square(2.0 * x - 1.0));
    float gold = line(abs(at.y - 0.12 - tall * 0.74), 0.016, cover) + line(abs(at.y - 0.12 - tall * 0.2), 0.012, cover);
    vec3 book = leather * round_ * (0.75 + 0.6 * h.z) + vec3(0.42, 0.30, 0.10) * gold * round_;
    float there = step(0.10, h.z) * step(at.y, 0.12 + tall) * step(0.12, at.y) * step(0.06, x);
    float fine = near(0.5, cover * 0.7);
    col = mix(col, mix(vec3(0.13, 0.09, 0.055), book, fine), there);
    float board = max(step(at.y, 0.12), max(step(at.x, 0.035), step(0.965, at.x)));
    col = mix(col, vec3(0.20, 0.125, 0.065) * (0.7 + 0.5 * softNoise(vec3(bay * 40.0, shelf * 6.0, 2.0))), board);
    // some bays are lit by a reading lamp; higher up it is dark
    float lamp = step(0.80, k.x);
    col *= 0.55 + 1.7 * lamp * exp(-length((at - vec2(0.5, 0.75)) * vec2(2.0, 1.4)) * 1.5) + 0.55 * exp(-height * 1.1);
    col = mix(col, vec3(0.018, 0.013, 0.016), ramp(0.9, 4.5, height));
    // ink climbs over the shelves when it is written
    float ink = rough(vec3(dir * 4.0) + vec3(0.0, SECONDS * 0.05, 0.0));
    col = mix(col, vec3(0.012, 0.010, 0.030), ramp(0.60 - 0.18 * control.b, 0.66 - 0.18 * control.b, ink) * 0.9);
    // pages
    for (int i = 0; i < 3; i++) {
        float size = 0.24 - 0.05 * float(i);
        float columns = floor(TURN / size);
        float u = angle * columns;
        float column = mod(floor(u), columns);
        vec3 c = hash3(ivec3(int(column), i, 51));
        float v = asin(clamp(dir.y, -1.0, 1.0)) / size + SECONDS * (0.10 + 0.12 * c.x) + c.y * 30.0;
        vec3 g = hash3(ivec3(int(column), int(floor(v)), 52 + i));
        if (g.z > 0.22) {
            continue;
        }
        vec2 q = (vec2(fract(u), fract(v)) - 0.5) * vec2(level, 1.0) * size;
        q.x -= 0.03 * sin(SECONDS * 0.9 + g.x * TURN) * level;
        q = turn(q, 0.8 * sin(SECONDS * 0.7 + g.y * TURN));
        float tilt = 0.25 + 0.75 * abs(cos(SECONDS * 0.8 + g.x * 9.0));
        q.y /= tilt;
        float page = ramp(pixel, -pixel, box(q, vec2(0.024, 0.034)));
        float text = step(0.5, fract(q.y * 170.0)) * step(abs(q.x), 0.017) * step(abs(q.y), 0.027) * near(0.004, pixel);
        col = mix(col, vec3(0.86, 0.78, 0.60) * (0.45 + 0.55 * tilt) * (1.0 - 0.45 * text), page);
    }
    return col;
}
#else
// The Empty Throne: it stands in front of a violet light, far too large for anybody, and the names rise to it.
vec3 view(vec3 dir, float up, float angle, float pixel) {
    vec3 at = normalize(vec3(-0.45, 0.62, -0.64)); // where the bell of furnace_sky hangs as well: high over the street
    vec3 col = mix(vec3(0.105, 0.040, 0.165), vec3(0.018, 0.008, 0.035), ramp(0.0, 0.75, up));
    float smoke = rough(dir * 3.0 + vec3(0.0, SECONDS * 0.03, 0.0));
    col *= 0.6 + 0.9 * smoke;
    // columns of a hall that has lost its walls
    float pillar = abs(fract(angle * 14.0) - 0.5);
    float edge = ramp(0.14, 0.12, pillar);
    vec3 stone = vec3(0.060, 0.030, 0.095) * (0.5 + 1.2 * ramp(0.12, 0.0, pillar)) * (0.8 + 0.3 * sin(pillar * 160.0));
    col = mix(col, stone, edge * ramp(0.85, 0.35, up));
    if (dot(dir, at) > 0.35) {
        vec2 p = picture(dir, at) / 0.42;
        float w = pixel / 0.42;
        float beat = 0.75 + 0.12 * sin(SECONDS * 1.1) + 0.9 * control.b;
        float around = atan(p.y - 0.55, p.x);
        float rays = 0.65 + 0.35 * sin(around * 14.0 + SECONDS * 0.15) * sin(around * 5.0 - SECONDS * 0.1);
        col += vec3(0.72, 0.26, 1.10) * exp(-0.85 * length(p - vec2(0.0, 0.55))) * beat * rays;
        float side = abs(p.x);
        // back with a pointed top, arms, seat, steps
        float d = max(side - 0.46 + 0.05 * p.y, max(-p.y - 0.6, p.y - 1.55 + side * 0.9));
        d = min(d, box(vec2(side - 0.62, p.y + 0.25), vec2(0.13, 0.40)));
        d = min(d, box(vec2(side - 0.62, p.y - 0.20), vec2(0.17, 0.05)));
        d = min(d, box(p + vec2(0.0, 0.58), vec2(0.75, 0.16)));
        d = min(d, box(p + vec2(0.0, 0.84), vec2(1.05, 0.10)));
        d = min(d, box(p + vec2(0.0, 1.04), vec2(1.35, 0.10)));
        d = min(d, box(p + vec2(0.0, 1.24), vec2(1.65, 0.10)));
        // spikes beside the point, and the slit where a head should lean
        d = min(d, max(abs(side - 0.40) - 0.10 * ramp(1.75, 0.9, p.y), max(0.7 - p.y, p.y - 1.75)));
        float solid = ramp(w, -w, d);
        vec3 iron = vec3(0.020, 0.012, 0.034) + vec3(0.16, 0.06, 0.26) * exp(-max(-d, 0.0) * 26.0) * beat;
        float cushion = max(side - 0.27, max(-p.y - 0.28, p.y - 1.02 + side * 0.7));
        iron = mix(iron, vec3(0.085, 0.025, 0.120) * (0.8 + 0.3 * smoke), ramp(w, -w, cushion));
        iron += vec3(0.55, 0.22, 0.85) * line(abs(cushion), 0.012, w) * beat;
        col = mix(col, iron, solid);
        // the crown floats over it and waits
        vec2 c = p - vec2(0.0, 1.98 + 0.03 * sin(SECONDS * 0.8));
        float zig = abs(fract(c.x / 0.18 + 0.5) - 0.5) * 2.0;
        float crown = max(abs(c.x) - 0.36, max(-c.y - 0.12, c.y - 0.20 + 0.24 * zig));
        col = mix(col, vec3(0.90, 0.60, 1.10) * beat, ramp(w, -w, crown));
        col += vec3(0.40, 0.14, 0.62) * exp(-max(crown, 0.0) * 7.0) * beat * 0.7;
    }
    // stolen name tags
    float level = sqrt(max(1.0 - dir.y * dir.y, 0.0001));
    for (int i = 0; i < 3; i++) {
        float size = 0.20 - 0.045 * float(i);
        float columns = floor(TURN / size);
        float u = angle * columns;
        float column = mod(floor(u), columns);
        vec3 c = hash3(ivec3(int(column), i, 61));
        float v = asin(clamp(dir.y, -1.0, 1.0)) / size - SECONDS * (0.05 + 0.08 * c.x) + c.y * 30.0;
        vec3 g = hash3(ivec3(int(column), int(floor(v)), 62 + i));
        if (g.z > 0.20) {
            continue;
        }
        vec2 q = (vec2(fract(u), fract(v)) - 0.5) * vec2(level, 1.0) * size;
        q = turn(q, 0.5 * sin(SECONDS * 0.5 + g.y * TURN));
        float tag = ramp(pixel, -pixel, box(q, vec2(0.026, 0.017)));
        float head = step(0.006, q.y);
        float name_ = line(abs(q.y + 0.005 + 0.003 * sin(q.x * 900.0 * (0.5 + g.x))), 0.0012, pixel) * step(abs(q.x), 0.018);
        vec3 ink = g.x < 0.33 ? vec3(0.62, 0.20, 0.24) : g.x < 0.66 ? vec3(0.22, 0.32, 0.62) : vec3(0.24, 0.50, 0.34);
        vec3 paper = mix(vec3(0.78, 0.72, 0.84), ink, max(head, name_ * 0.7));
        col = mix(col, paper * (0.75 - 0.12 * float(i)), tag);
        col += vec3(0.24, 0.08, 0.38) * exp(-length(q) * 55.0) * 0.6;
    }
    return col;
}
#endif

vec4 sky(vec3 dir, float pixel) {
    float up = max(dir.y, 0.0);
    vec3 col = view(dir, up, atan(dir.z, dir.x) / TURN + 0.5, pixel);
    // it stands in its own haze, and what the boss does runs through it as light
    float low = exp(-up * 9.0);
    col = mix(col, HAZE, low);
    col += HAZE * control.b * (0.35 + 0.5 * low);
    return vec4(col, control.r);
}
