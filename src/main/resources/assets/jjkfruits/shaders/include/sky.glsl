#version 330

// Shared by the skies over the two story bosses. A sky only answers one question: what colour and how opaque is it in
// this direction? The values come from core/blood_sky.vsh, see client.fx.BloodSkyVisual for how they are packed.

in vec3 viewRay;        // camera -> fragment
flat in vec4 control;   // r = strength, b = the bell was struck (1..0) or the threads pull tight (0..1)
flat in vec2 under;     // where the camera stands, seen from the middle, in heights of the sky

out vec4 fragColor;

const float TURN = 6.28318530718;
#define SECONDS (GameTime * 1200.0)

vec4 sky(vec3 dir, float pixel);

vec3 hash3(ivec3 cell) {
    uvec3 v = uvec3(cell) * 1664525u + 1013904223u;
    v.x += v.y * v.z;
    v.y += v.z * v.x;
    v.z += v.x * v.y;
    v ^= v >> 16u;
    v.x += v.y * v.z;
    v.y += v.z * v.x;
    v.z += v.x * v.y;
    return vec3(v >> 8u) / 16777216.0;
}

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

// The point (x to the right, y up) where this ray meets a picture hung in the sky around the direction at.
vec2 picture(vec3 dir, vec3 at) {
    vec3 right = normalize(vec3(-at.z, 0.0, at.x));
    return vec2(dot(dir, right), dot(dir, cross(right, at))) / max(dot(dir, at), 0.001);
}

// 1 on a line of this half width at distance d, with a soft edge one pixel wide.
float line(float d, float width, float pixel) {
    return 1.0 - smoothstep(width - pixel, width + pixel, d);
}

void main() {
    vec4 col = sky(normalize(viewRay), 1.4 / max(ScreenSize.y, 1.0));
    // dither, against bands in the dark gradients
    col.rgb += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
    fragColor = col;
}
