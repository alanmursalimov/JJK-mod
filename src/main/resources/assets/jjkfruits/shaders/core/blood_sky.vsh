#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

out vec3 viewRay;
flat out vec4 control;
flat out vec2 under;
flat out vec4 cutAlong[5];
flat out vec4 cutAcross[5];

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

// Position is relative to the camera. See client.fx.BloodSkyVisual for how the values are packed.
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    if (Color.a < 0.5) {
        gl_Position.z = gl_Position.w; // exactly the far plane: behind everything, whatever the view distance is
    }

    viewRay = Position;
    control = Color;
    under = UV0;
    // The slashes of beat number UV2.x: direction of the line (w = 1 / half its length), its normal (w = when it starts).
    for (int i = 0; i < 5; i++) {
        vec3 h = hash3(ivec3(UV2.x, i, 5));
        vec3 k = hash3(ivec3(UV2.x, i, 77));
        float around = 6.28318530718 * (float(i) + h.x) / 5.0;
        vec3 at = normalize(vec3(cos(around), 0.12 + 0.75 * h.y, sin(around)));
        vec3 side = normalize(vec3(-at.z, 0.0, at.x));
        float tilt = (h.z - 0.5) * 2.4;
        vec3 along = side * cos(tilt) + cross(at, side) * sin(tilt);
        cutAlong[i] = vec4(along, 1.0 / (0.22 + 0.30 * k.x));
        cutAcross[i] = vec4(cross(along, at), 0.35 * k.y);
    }
}
