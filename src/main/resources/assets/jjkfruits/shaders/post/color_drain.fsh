#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

// The world without its colours: cold grey with pale highlights. ColorModulator.a = strength (client.fx.ColorDrain).
void main() {
    vec3 color = texture(InSampler, texCoord).rgb;
    float strength = ColorModulator.a;
    float grey = dot(color, vec3(0.299, 0.587, 0.114));
    vec3 drained = mix(vec3(grey), color, 0.08) * vec3(0.94, 0.99, 1.05);
    drained = mix(drained, vec3(0.93, 0.97, 1.0), 0.55 * smoothstep(0.45, 1.0, grey));
    // strong colours hold out the longest
    float hold = 0.35 * (max(color.r, max(color.g, color.b)) - min(color.r, min(color.g, color.b)));
    fragColor = vec4(mix(color, drained, smoothstep(hold, 0.65 + hold, strength)), 1.0);
}
