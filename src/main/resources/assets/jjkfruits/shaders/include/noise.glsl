#version 330

// Falling edges, squares and noise for every shader of the mod.

// GLSL leaves smoothstep with falling edges and pow of a negative number undefined; the effects use both.
float ramp(float from, float to, float x) {
    float t = clamp((x - from) / (to - from), 0.0, 1.0);
    return t * t * (3.0 - 2.0 * t);
}

float square(float x) {
    return x * x;
}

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

float softNoise(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    ivec3 c = ivec3(cell);
    float x00 = mix(hash3(c).x, hash3(c + ivec3(1, 0, 0)).x, f.x);
    float x10 = mix(hash3(c + ivec3(0, 1, 0)).x, hash3(c + ivec3(1, 1, 0)).x, f.x);
    float x01 = mix(hash3(c + ivec3(0, 0, 1)).x, hash3(c + ivec3(1, 0, 1)).x, f.x);
    float x11 = mix(hash3(c + ivec3(0, 1, 1)).x, hash3(c + ivec3(1, 1, 1)).x, f.x);
    return mix(mix(x00, x10, f.y), mix(x01, x11, f.y), f.z);
}

float rough(vec3 p) {
    return softNoise(p) * 0.55 + softNoise(p * 2.1 + 7.3) * 0.29 + softNoise(p * 4.3 + 3.1) * 0.16;
}
