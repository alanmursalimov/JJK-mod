#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:noise.glsl>

// Every drawn effect (util.Vfx, client.fx.VfxRenderer): one shader, so that a whole fight is a single draw call.
// The result is premultiplied: colour adds light, alpha darkens what is behind. That keeps glows visible in front of
// a bright sky or snow and lets shadow, ink and Black Flash be really black.

in vec2 uv;          // means something different for each kind; y mostly runs from -1 to 1 across a ribbon
in vec4 tint;        // a = how strong it is right now
flat in int kind;
flat in float seed;
flat in float t;     // 0..1 through its life
flat in float size;  // blocks
flat in float calm;  // 1 = the player asked for fewer flashes

out vec4 fragColor;

vec2 pixel;  // how much of uv one pixel covers
float pixelOut; // the same for the distance from uv = 0

const float TURN = 6.28318530718;
#define SECONDS (GameTime * 1200.0)

const int ARC = 0;
const int CUT = 1;
const int BEAM = 2;
const int BOLT = 3;
const int ORB = 4;
const int TAIL = 5;
const int BURST = 6;
const int WAVE = 7;
const int SPRAY = 8;
const int MARK = 9;
const int LANE = 10;
const int FENCE = 11;
const int RIM = 12;
const int FLARE = 13;
const int FLAME = 14;
const int SOLID = 15;

float noise(vec2 p) {
    return softNoise(vec3(p, seed * 0.37));
}

// core: how white-hot, edge: how much coloured glow. A dark colour turns it around: black inside, a rim of its hue.
vec4 paint(float core, float edge) {
    core = clamp(core, 0.0, 1.0);
    edge = clamp(edge, 0.0, 1.0);
    float top = max(tint.r, max(tint.g, tint.b));
    float cover = edge * (1.7 - 0.7 * edge); // more than the light, so a glow also shows in front of snow
    if (top < 0.2) {
        vec3 hue = tint.rgb / max(top, 0.004);
        float colourful = (top - min(tint.r, min(tint.g, tint.b))) / max(top, 0.004);
        return vec4(hue * mix(0.30, 1.0, colourful) * edge * (1.0 - core), max(core, cover * 0.85)) * tint.a;
    }
    return vec4(tint.rgb * edge * (1.0 - 0.6 * core) + mix(tint.rgb, vec3(1.0), 0.92) * core, max(core * 0.95, cover * 0.6)) * tint.a;
}

// How far the front of a swung blade has come.
float swing() {
    return 1.0 - square(1.0 - min(1.0, t * 3.2 + 0.12));
}

// A blade: u along the swing, v across (1 = outer edge). The front races ahead, the rest burns away behind it.
vec4 arc() {
    float head = swing();
    float behind = head - uv.x;
    if (behind < 0.0) {
        return vec4(0.0);
    }
    float thin = pow(max(0.0, sin(uv.x * TURN * 0.5)), 0.55) * ramp(1.05, 0.25, t);
    float v = (1.0 - uv.y) * 0.5 / max(thin, 0.02); // 0 at the outer edge, 1 where the crescent ends
    float streaks = 0.55 + 0.9 * (noise(vec2(uv.x * 2.5 - t * 1.5, uv.y * 13.0)) - 0.35);
    float burn = ramp(1.0, 0.15, behind * (0.4 + 1.1 * t)) * ramp(0.0, 0.05, behind);
    float line = ramp(0.0, 0.03, v) * ramp(0.24, 0.06, v);
    float body = ramp(0.0, 0.05, v) * ramp(1.0, 0.1, v) * streaks;
    return paint(line * burn * 0.6, (body * 0.95 + line) * burn);
}

// A thin cut: it runs through up to head, then closes from the ends.
vec4 cut(float head) {
    float shape = pow(max(0.0, 1.0 - square(2.0 * uv.x - 1.0)), 0.8) * ramp(1.05, 0.2, t);
    float drawn = max(shape, 4.0 * pixel.y); // thinner than a pixel: paler instead of dotted
    float v = abs(uv.y) / drawn;
    float alive = ramp(head, head - 0.12, uv.x) * min(1.0, shape / drawn);
    float core = ramp(0.34, 0.14, v);
    float edge = exp(-3.6 * v * v) * ramp(1.0, 0.6, abs(uv.y));
    return paint(core * alive, edge * alive);
}

// u in blocks, v across, size = length
vec4 beam() {
    float head = size * min(1.0, t * 7.0 + 0.15);
    float open = ramp(0.0, 0.10, t) * (1.0 + 0.25 * ramp(0.30, 0.10, t)) * ramp(1.02, 0.62, t);
    float ends = ramp(0.0, 0.7, uv.x) * ramp(head, head - min(1.5, size * 0.2), uv.x);
    float wobble = noise(vec2(uv.x * 0.9 - SECONDS * 22.0, uv.y * 1.6));
    float v = abs(uv.y) / max(open * (0.45 + 0.55 * ends) * (0.86 + 0.28 * wobble), 0.01);
    float strands = noise(vec2(uv.x * 0.5 - SECONDS * 30.0, uv.y * 9.0));
    float core = ramp(0.40, 0.26, v);
    float edge = ramp(0.62, 0.34, v) * (0.75 + 0.5 * strands) + 0.55 * exp(-4.5 * v * v) * ramp(1.0, 0.7, abs(uv.y));
    return paint(core * ends, edge * ends);
}

vec4 bolt() {
    float taper = (0.40 + 0.60 * ramp(1.0, 0.4, uv.x)) * ramp(-0.02, 0.08, uv.x) * ramp(1.0, 0.96, uv.x);
    float v = abs(uv.y) / max(taper, 0.02);
    return paint(ramp(0.20, 0.08, v), 0.55 * exp(-5.0 * v * v) * ramp(1.0, 0.5, abs(uv.y)) + ramp(0.34, 0.18, v) * 0.7);
}

// uv: the ball ends at 1, its halo at 2.6
vec4 orb() {
    float r = length(uv);
    float a = atan(uv.y, uv.x);
    float time = SECONDS + seed * 0.01;
    float boil = softNoise(vec3(uv * 2.6, time * 3.0));
    float body = ramp(1.06, 0.90, r + 0.10 * (boil - 0.5));
    float rim = exp(-square((r - 0.90) / 0.13));
    float core = ramp(0.78, 0.18, r + 0.22 * (boil - 0.5));
    // arcs that wind into the ball
    float arms = 0.0;
    for (int i = 0; i < 2; i++) {
        float turn = i == 0 ? 1.0 : -1.0;
        float wave = 0.5 + 0.5 * sin(a * (2.0 + float(i)) * turn + log(max(r, 0.05)) * 4.5 + time * (9.0 - 3.0 * float(i)));
        arms += pow(wave, 9.0) * ramp(0.75, 1.1, r) * ramp(2.3 - 0.4 * float(i), 1.2, r);
    }
    arms *= 0.45 + 0.9 * noise(vec2(a * 1.5, time * 2.0));
    float halo = 0.55 * exp(-1.9 * max(0.0, r - 0.95)) * ramp(2.6, 1.5, r);
    return paint(core + 0.35 * arms * ramp(1.7, 1.0, r), body * (0.62 + 0.38 * boil) + rim * 0.5 + arms * 0.8 + halo);
}

// where a ray starts and lands
vec4 flare() {
    float r = length(uv);
    vec2 dir = uv / max(r, 0.001);
    float rays = pow(softNoise(vec3(dir * 4.0, SECONDS * 14.0)), 3.0) * 2.5;
    float fall = ramp(2.6, 0.6, r);
    return paint(ramp(0.95, 0.25, r) + rays * ramp(1.7, 0.4, r) * 0.6, (0.9 * exp(-1.1 * r) + rays * 0.8) * fall);
}

// the trail of a flying ball: u 0 at the ball .. 1 at the end
vec4 tail() {
    float width = (1.0 - uv.x) * (0.75 + 0.5 * noise(vec2(uv.x * 4.0 + SECONDS * 14.0, 0.0)));
    float v = abs(uv.y) / max(width, 0.01);
    float streaks = 0.5 + noise(vec2(uv.x * 3.0 + SECONDS * 16.0, uv.y * 7.0));
    return paint(ramp(0.38, 0.10, v) * ramp(0.7, 0.1, uv.x), ramp(1.0, 0.25, v) * streaks * ramp(1.0, 0.3, uv.x) * 0.85);
}

// fire that streams backwards around a thing: u 0 in front .. 1 where it ends
vec4 flame() {
    float flow = uv.x * 3.5 - SECONDS * 9.0;
    float licks = noise(vec2(flow, uv.y * 2.2)) * 0.65 + noise(vec2(flow * 2.3 + 4.0, uv.y * 5.0)) * 0.35;
    float width = ramp(0.0, 0.16, uv.x) * (1.0 - 0.75 * uv.x);
    float v = abs(uv.y) / max(width * (0.35 + 1.1 * licks), 0.02);
    float torn = ramp(uv.x * 1.25 - 0.45, uv.x * 1.25 - 0.10, licks);
    float body = ramp(1.0, 0.25, v) * torn;
    float hot = ramp(0.55, 0.0, v) * ramp(0.9, 0.2, uv.x) * torn;
    vec3 yellow = mix(tint.rgb, vec3(1.0, 0.85, 0.35), 0.75);
    return vec4(mix(tint.rgb * 0.9, yellow, hot) * body, body * 0.55) * tint.a;
}

// uv: 1 = the full radius
vec4 burst() {
    float r = length(uv);
    vec2 dir = uv / max(r, 0.001);
    float grow = 1.0 - square(square(1.0 - t));
    float lumps = softNoise(vec3(dir * 2.2, seed + t * 1.5)) * 0.6 + softNoise(vec3(dir * 6.0, seed + 9.0)) * 0.4;
    float front = grow * (0.68 + 0.42 * lumps);
    float hollow = front * ramp(0.10, 0.85, t) * (0.75 + 0.35 * softNoise(vec3(uv * 4.0, seed)));
    float torn = softNoise(vec3(uv * 5.5, seed + t * 2.0)) * 0.65 + softNoise(vec3(uv * 13.0, seed)) * 0.35;
    float left = ramp(t * 1.15 - 0.30, t * 1.15 - 0.05, torn);
    float shell = ramp(front, front * 0.90, r) * ramp(hollow - 0.30, hollow, r) * left;
    float hot = ramp(front * 0.95, front * 0.35, r) * ramp(0.42, 0.08, t) * (1.0 - 0.75 * calm);
    // thin rays that leave the ball behind
    float rays = pow(softNoise(vec3(dir * 8.0, seed)), 5.0) * 3.0;
    float reach = min(1.0, grow * (0.75 + 0.5 * softNoise(vec3(dir * 3.0, seed + 40.0))));
    rays *= ramp(reach, reach * 0.55, r) * ramp(reach * 0.15, reach * 0.5, r) * ramp(0.75, 0.2, t);
    float glow = 0.5 * exp(-3.0 * r * r) * ramp(1.0, 0.7, r) * ramp(0.6, 0.0, t);
    float edge = exp(-square((r - front * 0.93) / 0.07)) * left;
    return paint(hot + rays * 0.45 + edge * 0.55 * ramp(0.7, 0.2, t), shell * (0.55 + 0.5 * torn) + edge * 0.6 + rays + glow);
}

// the flat part of a ground wave: u in blocks around, v outwards
vec4 wave() {
    float v = uv.y * 0.5 + 0.5;
    float streaks = noise(vec2(uv.x * 1.7, v * 0.8 - t * 2.0));
    float front = ramp(0.80, 0.92, v) * ramp(1.0, 0.95, v);
    float body = square(v) * ramp(1.0, 0.93, v) * (0.25 + 1.1 * ramp(0.35, 0.75, streaks));
    return paint(front * 0.9, body * 0.8 + front);
}

// the part of it that stands up: u in blocks around, v upwards
vec4 spray() {
    float teeth = noise(vec2(uv.x * 1.3, t * 3.0)) * 0.7 + noise(vec2(uv.x * 4.1, 5.0)) * 0.45;
    float v = (uv.y * 0.5 + 0.5) / max(teeth, 0.05);
    return paint(ramp(0.30, 0.0, v) * 0.8, ramp(1.0, 0.1, v) * 0.8);
}

// Both warnings: tint over a darkened ground, so it can be read on snow and on black stone.
// inside: signed distance to the border (blocks, positive inside), full: distance behind the filling front
vec4 warning(float inside, float full, float pattern, float px) {
    float wide = max(0.07, px * 0.9);
    float line = ramp(wide + px, wide, abs(inside - 0.10));
    float shadow = ramp(0.30 + px, 0.10, abs(inside - 0.08));
    float within = ramp(-px, px, inside);
    float filled = within * ramp(-px, px, full);
    float front = within * ramp(0.55, 0.0, full) * step(0.0, full);
    float last = ramp(0.80, 1.0, t) * (1.0 - 0.7 * calm);
    float light = within * 0.16 + filled * (0.30 + 0.35 * last) + front * 0.45 + pattern * within * 0.30;
    vec3 col = tint.rgb * light + mix(tint.rgb, vec3(1.0), 0.35 + 0.65 * last) * line * 0.95 + vec3(0.5) * last * filled;
    float cover = max(max(within * 0.34, filled * 0.58), max(line * 0.95, shadow * 0.65));
    return vec4(col, cover) * tint.a;
}

// uv: blocks from the middle, size = radius
vec4 mark() {
    float r = length(uv);
    float a = atan(uv.y, uv.x);
    float inside = size - r;
    float spokes = floor(max(6.0, size * 3.0));
    float dash = ramp(0.30, 0.22, abs(fract((a / TURN + t * 0.12) * spokes) - 0.5));
    float ring = ramp(0.10, 0.04, abs(inside - 0.45)) * dash;
    return warning(inside, size * t - r, ring * 2.2, pixelOut);
}

// uv: blocks along and across, size = half the width, seed = length * 64
vec4 lane() {
    float len = seed / 64.0;
    float beside = size - abs(uv.y);
    float ends = min(uv.x, len - uv.x);
    float inside = min(beside, ends);
    float step3 = max(1.2, size * 1.2);
    float way = fract((uv.x + abs(uv.y) * 0.8) / step3 - t * 3.0);
    float arrow = ramp(0.0, 0.08, way) * ramp(0.34, 0.24, way) * ramp(0.12, 0.3, inside);
    return warning(inside, len * t - uv.x, arrow, max(beside < ends ? pixel.y : pixel.x, 0.0001));
}

// low light around a warning, for uneven ground and tall grass: v upwards
vec4 fence() {
    float edge = square(0.5 - uv.y * 0.5) * (0.30 + 0.45 * t);
    return vec4(tint.rgb * edge, edge * 0.45) * tint.a;
}

void main() {
    pixel = fwidth(uv);
    pixelOut = max(fwidth(length(uv)), 0.0001);
    vec4 c;
    switch (kind) {
        case ARC: c = arc(); break;
        case CUT: c = cut(min(1.0, t * 6.0 + 0.2)); break;
        case RIM: c = cut(swing()); break;
        case BEAM: c = beam(); break;
        case BOLT: c = bolt(); break;
        case ORB: c = orb(); break;
        case FLARE: c = flare(); break;
        case TAIL: c = tail(); break;
        case BURST: c = burst(); break;
        case FLAME: c = flame(); break;
        case SOLID: c = vec4(tint.rgb, 1.0) * tint.a; break;
        case WAVE: c = wave(); break;
        case SPRAY: c = spray(); break;
        case MARK: c = mark(); break;
        case LANE: c = lane(); break;
        default: c = fence();
    }
    if (c.a < 0.004 && max(c.r, max(c.g, c.b)) < 0.004) {
        discard;
    }
    fragColor = c;
}
