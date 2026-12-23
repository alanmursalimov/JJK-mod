#version 330

#moj_import <minecraft:globals.glsl>

in vec3 viewRay;
flat in vec4 control;
flat in vec2 under;
flat in vec4 cutAlong[5];
flat in vec4 cutAcross[5];

out vec4 fragColor;

// The sky over Malevolent Shrine. viewRay: camera -> fragment. under: where the camera stands, seen from the shrine,
// in heights of the black sun over the camera. control: r = strength, g = age of the current slashes (1 = none),
// b = first pulse. cutAlong, cutAcross: the slashes of this beat, see blood_sky.vsh.
// GameTime runs 0..1 in 20 minutes; the clouds move by whole periods of their noise, so nothing jumps when it wraps.

const float TURN = 6.28318530718;
// What the sky fades to at and below the horizon. The same colour as BloodSkyVisual.FOG, so that far terrain melts in.
const vec3 HAZE = vec3(0.50, 0.050, 0.030);
const float SUN = 0.115;

// Value noise that repeats after wrap (powers of two) cells: once around the sky, and once per turn of GameTime.
float cloudNoise(vec2 p, ivec2 wrap) {
    vec2 cell = floor(p);
    vec2 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    ivec2 c = ivec2(cell);
    uvec2 x = uvec2(ivec2(c.x, c.x + 1) & (wrap.x - 1)) * 1597334677u;
    uvec2 y = uvec2(ivec2(c.y, c.y + 1) & (wrap.y - 1)) * 3812015801u;
    uvec4 h = x.xyxy ^ y.xxyy;
    h = (h ^ (h >> 15u)) * 2246822519u;
    vec4 v = vec4(h >> 8u) / 16777216.0;
    vec2 m = mix(v.xz, v.yw, f.x);
    return mix(m.x, m.y, f.y);
}

// Thin cuts across the sky, all of one beat. Each runs along its line, then fades.
float slashes(vec3 dir, float pixel) {
    float age = control.g;
    float sum = 0.0;
    for (int i = 0; i < 5; i++) {
        vec3 along = cutAlong[i].xyz;
        vec3 across = cutAcross[i].xyz;
        float start = cutAcross[i].w;
        float s = dot(dir, along) * cutAlong[i].w;
        float head = -1.0 + 2.0 * min((age - start) * 6.0, 1.0);
        float body = max(1.0 - s * s, 0.0) * step(s, head) * step(0.0, dot(dir, cross(across, along)));
        float d = abs(dot(dir, across));
        float width = pixel * 1.1 * body + 0.00001;
        sum += (clamp(1.5 - d / width, 0.0, 1.0) + 0.22 * exp(-d * 160.0)) * body;
    }
    return sum * (1.0 - smoothstep(0.35, 1.0, age));
}

vec3 sky(vec3 dir, float pixel) {
    float up = max(dir.y, 0.0);
    vec3 col = mix(HAZE, vec3(0.220, 0.005, 0.016), 1.0 - exp(-3.6 * up));
    // a burning strip just over the horizon, behind the hills
    col += vec3(0.36, 0.085, 0.020) * 14.0 * up * exp(1.0 - 14.0 * up);

    vec3 sun = normalize(vec3(-under.x, 1.0, -under.y));
    float off = length(dir - sun);
    // the point of the cloud layer in this direction, seen from straight over the shrine
    vec2 p = dir.xz / (up + 0.05 * exp(-12.0 * up)) + under;
    float far = 0.5 * log(dot(p, p) + 0.00001);
    float angle = atan(p.y, p.x) / TURN;

    vec2 q = vec2(angle * 8.0 + far * 0.7, far * 2.0 - GameTime * 64.0);
    float mass = cloudNoise(q, ivec2(8, 32));
    vec2 bend = vec2(mass * 1.6, mass * 0.9);
    float n = mass * 0.44;
    n += cloudNoise(q * vec2(4.0, 1.0) + bend * 2.0 + 7.0, ivec2(32, 32)) * 0.28;
    n += cloudNoise(q * vec2(8.0, 4.0) + bend * 4.0 + 3.0, ivec2(64, 128)) * 0.18;
    n += cloudNoise(q * vec2(32.0, 8.0) + bend * 9.0, ivec2(256, 256)) * 0.10;

    // black shreds with embers along their torn edges; they sink into the haze at the horizon
    float clear = smoothstep(0.01, 0.20, up);
    float cloud = smoothstep(0.47, 0.64, n);
    float edge = smoothstep(0.39, 0.49, n) * (1.0 - smoothstep(0.49, 0.64, n));
    float near = exp(-1.7 * off);
    col *= 1.0 - 0.80 * cloud * clear;
    col += vec3(0.62, 0.050, 0.020) * edge * clear * (0.22 + 0.95 * near);

    // the black sun: a hole with a thin burning rim
    float rays = cloudNoise(vec2(angle * 64.0, GameTime * 512.0), ivec2(64, 512));
    float beyond = max(off - SUN, 0.0);
    col += vec3(0.95, 0.10, 0.035) * exp(-beyond * mix(17.0, 8.0, rays)) * 0.62;
    // the first pulse: the whole sky flares while a ring runs outward from the sun
    float ring = (off - 2.0 * (1.0 - control.b)) * 7.0;
    col += vec3(0.95, 0.07, 0.03) * control.b * (0.55 + 0.9 * exp(-ring * ring));
    float disc = 1.0 - smoothstep(SUN - pixel, SUN + pixel, off);
    col *= 1.0 - disc;
    float rim = (off - SUN) / (0.0035 + 0.0045 * rays);
    col += vec3(1.60, 0.52, 0.20) * exp(-rim * rim);

    return col;
}

void main() {
    vec3 dir = normalize(viewRay);
    float pixel = 1.4 / max(ScreenSize.y, 1.0);
    vec3 col = sky(dir, pixel);
    if (control.g < 1.0) {
        col += vec3(0.70, 0.45, 0.41) * slashes(dir, pixel);
    }
    // dither, against bands in the dark gradients
    col += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
    fragColor = vec4(col, control.r);
}
