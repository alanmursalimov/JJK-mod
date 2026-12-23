#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;

out vec3 viewRay;
out vec3 cameraPos;
out vec4 control;
out float seed;

// Position is relative to the camera. See client.fx.EndlessDepthVisual for how the values are packed.
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    viewRay = Position;
    cameraPos = vec3(UV0.x, float(UV2.x) / 256.0, UV0.y);
    control = Color;
    seed = float(UV2.y);
}
