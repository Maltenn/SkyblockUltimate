#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 tint;
layout(location = 1) in vec2 uv;

layout(location = 0) out vec4 fragColor;

void main() {
    // A letter's picture has one channel: how much of the pixel it covers.
    vec4 color = texture(Sampler0, uv).rrrr * tint * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    fragColor = color;
}
