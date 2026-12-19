#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// One small blur step: four bilinear taps on the corners of a square, SPREAD source texels out.
// At SPREAD 1 into a target a quarter of the size, every source texel counts once (no shimmer).
void main() {
    vec2 off = SPREAD / vec2(textureSize(InSampler, 0));
    vec3 sum = texture(InSampler, texCoord + vec2(-off.x, -off.y)).rgb
            + texture(InSampler, texCoord + vec2(off.x, -off.y)).rgb
            + texture(InSampler, texCoord + vec2(-off.x, off.y)).rgb
            + texture(InSampler, texCoord + vec2(off.x, off.y)).rgb;
    vec3 color = sum * 0.25;
    // The last step drains part of the colour, so a blue sky does not make the glass blue.
    fragColor = vec4(mix(vec3(dot(color, vec3(0.299, 0.587, 0.114))), color, SATURATION), 1.0);
}
