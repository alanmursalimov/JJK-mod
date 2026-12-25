#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec2 uv;
out vec4 tint;
flat out int kind;
flat out float seed;
flat out float t;
flat out float size;
flat out float calm;

// Position is relative to the camera. See client.fx.VfxRenderer for how the values are packed.
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    uv = UV0;
    tint = Color;
    kind = UV1.x;
    seed = float(UV1.y);
    t = float(UV2.x) / 32767.0;
    size = float(UV2.y) / 64.0;
    calm = step(0.5, Normal.x);
}
