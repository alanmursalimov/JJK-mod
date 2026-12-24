#version 330

#moj_import <minecraft:globals.glsl>
#moj_import <jjkfruits:sky.glsl>

flat in vec4 cutAcross[5];

// Nui's domain: pale patches sewn over the sky with red thread, and a porcelain button for a moon.

// What the sky fades to at and below the horizon. The same colour as the fog in BloodSkyVisual.SEWN.
const vec3 HAZE = vec3(0.56, 0.45, 0.50);
const vec3 MOON = vec3(-0.42, 0.62, -0.62);
const float MOON_SIZE = 0.17;
const vec3 THREAD = vec3(0.70, 0.035, 0.085);

// The button. rgb and how much it hides.
vec4 button(vec2 q, float pixel) {
    float r = length(q);
    if (r > 1.0 + pixel) {
        return vec4(0.0);
    }
    vec2 light = normalize(vec2(-0.6, 0.8));
    vec2 out_ = q / max(r, 0.001);
    // a round edge, then a shallow dish
    float slope = r > 0.80 ? (r - 0.90) * 9.0 : r > 0.70 ? (0.70 - r) * 8.0 : r * 0.25;
    float shade = 0.86 + 0.24 * dot(out_, light) * slope;
    vec3 col = vec3(1.00, 0.95, 0.93) * shade;
    // it was broken once
    float crack = abs(q.x * 0.8 + q.y * 0.35 - 0.42 + 0.06 * sin(q.y * 13.0) + 0.03 * sin(q.y * 31.0));
    col *= 1.0 - 0.45 * line(crack, 0.006, pixel);
    vec2 hole = abs(q) - 0.25;
    float d = length(hole);
    col = mix(col, vec3(0.13, 0.05, 0.08), 1.0 - smoothstep(0.105 - pixel, 0.105 + pixel, d));
    col *= 1.0 - 0.25 * exp(-max(d - 0.105, 0.0) * 18.0);
    // two stitches cross over it
    float stitch = abs(abs(q.x) - abs(q.y)) * 0.7071;
    float reach = step(max(abs(q.x), abs(q.y)), 0.29);
    float twist = 0.80 + 0.30 * sin((q.x + q.y * sign(q.x * q.y)) * 90.0);
    col = mix(col, col * 0.55, line(abs(stitch - 0.015), 0.060, 0.03) * reach * 0.6);
    col = mix(col, THREAD * 1.25 * twist, line(stitch, 0.042, pixel) * reach);
    return vec4(col, 1.0 - smoothstep(1.0 - pixel, 1.0 + pixel, r));
}

vec4 sky(vec3 dir, float pixel) {
    float up = max(dir.y, 0.0);
    float pull = control.b;
    float flat_ = up + 0.16;
    vec2 p = dir.xz / flat_ * 1.5 + under;
    float wide = pixel * 1.5 / flat_ / max(flat_, 0.3); // one pixel on the cloth

    // the patch this ray meets, and the nearest seam around it
    ivec2 cell = ivec2(floor(p));
    vec2 f = p - vec2(cell);
    vec2 to[9];
    float first = 9.0;
    int own = 0;
    vec3 h = vec3(0.0);
    for (int i = 0; i < 9; i++) {
        ivec2 o = ivec2(i % 3 - 1, i / 3 - 1);
        vec3 r = hash3(ivec3(cell + o + 512, 5));
        to[i] = vec2(o) + 0.12 + 0.76 * r.xy - f;
        float d = dot(to[i], to[i]);
        if (d < first) {
            first = d;
            own = i;
            h = vec3(r.z, fract(r.x * 37.0), fract(r.y * 53.0));
        }
    }
    float seam = 9.0;
    float along = 0.0;
    vec2 across = vec2(1.0, 0.0);
    for (int i = 0; i < 9; i++) {
        if (i == own) {
            continue;
        }
        vec2 n = normalize(to[i] - to[own]);
        vec2 mid = 0.5 * (to[i] + to[own]);
        float d = dot(mid, n);
        if (d < seam) {
            seam = d;
            across = n;
            along = dot(mid, vec2(-n.y, n.x));
        }
    }

    // cloth: every patch of another stuff, stuffed like a pillow, creased where the thread pulls
    vec3 col = mix(vec3(0.92, 0.85, 0.83), mix(vec3(0.84, 0.69, 0.73), vec3(0.72, 0.68, 0.80), h.y), step(0.45, h.x));
    vec2 turned = mat2(cos(h.y * TURN), sin(h.y * TURN), -sin(h.y * TURN), cos(h.y * TURN)) * p;
    float fine = 1.0 - smoothstep(0.03, 0.09, wide * 8.0);
    if (h.z > 0.72) {
        col *= 1.0 - 0.13 * fine * (1.0 - smoothstep(-0.1, 0.1, sin(turned.x * 42.0)));
    } else if (h.z > 0.50) {
        vec2 dots = fract(turned * 7.0) - 0.5;
        col = mix(col, vec3(0.97, 0.91, 0.90), 0.7 * fine * (1.0 - smoothstep(0.16, 0.22, length(dots))));
    }
    float stuff = cloudNoise(turned * vec2(3.0, 9.0), ivec2(1024)) * 0.6 + cloudNoise(turned * 26.0, ivec2(1024)) * 0.4 * fine;
    col *= 0.86 + 0.26 * stuff;
    vec2 light = normalize(MOON.xz / MOON.y - dir.xz / flat_ + 0.001);
    float bulge = max(1.0 - seam / (0.24 + 0.06 * pull), 0.0);
    bulge *= bulge;
    col *= 1.02 + 0.42 * dot(across, light) * bulge - 0.40 * bulge * bulge;
    float crease = sin(along * 46.0 + 5.0 * stuff) * exp(-seam * 12.0) * fine;
    col *= 1.0 + (0.10 + 0.16 * pull) * crease;

    // the seam and its cross stitches
    float gap = 0.009 * (1.0 - 0.6 * pull);
    col *= 1.0 - 0.80 * line(seam, gap, wide);
    float step_ = 0.105;
    float on = abs(fract(along / step_) - 0.5) * step_;
    float arm = abs(on * 1.25 - seam) * 0.62;
    float end = step(seam, 0.060);
    float seen = 1.0 - smoothstep(0.014, 0.040, wide);
    col *= 1.0 - 0.35 * line(abs(arm - 0.006), 0.012, 0.009) * end * seen;
    vec3 red = THREAD * (0.95 + 0.9 * pull);
    col = mix(col, red, line(arm, 0.0062 + 0.0012 * pull, wide) * end * seen);
    col = mix(col, vec3(0.16, 0.05, 0.08), line(length(vec2(on - 0.0485, seam - 0.061)), 0.0075, wide) * seen);
    col = mix(col, mix(col, THREAD, 0.30), (1.0 - seen) * exp(-seam * 14.0)); // too far away for single stitches

    // darker towards the top, so that the button shines
    float close = length(dir - normalize(MOON));
    col *= mix(0.92, 0.66, smoothstep(0.05, 0.85, up)) + 0.42 * exp(-close * 2.6);

    // the sky closes patch by patch, and falls apart the same way
    float strength = control.r;
    float shown = smoothstep(0.75 * h.y, 0.75 * h.y + 0.25, strength);
    float hazy = exp(-up * 9.0);
    col = mix(col, HAZE, hazy);
    shown = mix(shown, strength, hazy);

    vec2 q = picture(dir, normalize(MOON)) / MOON_SIZE;
    if (dot(dir, MOON) > 0.0) {
        col += vec3(0.20, 0.15, 0.16) * exp(-1.5 * max(length(q) - 1.0, 0.0));
        vec4 moon = button(q, pixel / MOON_SIZE);
        col = mix(col, moon.rgb, moon.a);
        shown = max(shown, moon.a * strength);
    }

    // long threads over everything: slack, until she pulls
    for (int i = 0; i < 5; i++) {
        vec3 side = cutAcross[i].xyz;
        float slack = (1.0 - pull) * 0.010 * sin(9.0 * dot(dir.xz, side.zx * vec2(1.0, -1.0)) + SECONDS * 0.7 + float(i));
        float d = abs(dot(dir, side) + slack);
        float a = line(d, 0.0016 + 0.0008 * pull, pixel) * smoothstep(0.02, 0.10, up);
        col *= 1.0 - 0.30 * exp(-d * 130.0) * smoothstep(0.02, 0.10, up) * strength;
        col = mix(col, THREAD * (1.15 + 1.1 * pull), a);
        shown = max(shown, a * strength);
    }
    return vec4(col, shown);
}
