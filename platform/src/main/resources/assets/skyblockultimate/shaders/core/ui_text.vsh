#version 330
#extension GL_ARB_separate_shader_objects : require

// Our own font on the HUD and in menus. Under our own name, so that a server's resource pack that replaces the
// game's text shader leaves it alone (see OwnTextPipeline).
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;

layout(location = 0) out vec4 tint;
layout(location = 1) out vec2 uv;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    tint = Color;
    uv = UV0;
}
