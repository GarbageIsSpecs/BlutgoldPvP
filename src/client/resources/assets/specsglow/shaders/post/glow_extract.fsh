#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D MainSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 MainSize;
    vec2 DepthSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

#include <specsglow:glow_edges.glsl>

// Small (low resolution) picture of everything that should glow: bright spots + block edges.
void main() {
    vec2 px = 1.0 / MainSize;
    vec2 step = 1.0 / OutSize * 0.25;
    vec3 c = texture(MainSampler, texCoord + vec2(-step.x, -step.y)).rgb
           + texture(MainSampler, texCoord + vec2( step.x, -step.y)).rgb
           + texture(MainSampler, texCoord + vec2(-step.x,  step.y)).rgb
           + texture(MainSampler, texCoord + vec2( step.x,  step.y)).rgb;
    c *= 0.25;
    float depth = texture(DepthSampler, texCoord).r;
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    float bright = smoothstep(0.5, 0.95, luma);
    if (depth <= 0.0) bright *= 0.3; // the sky should not glow too much
    float edge = max(glowEdge(DepthSampler, texCoord, px * 1.5), glowEdge(DepthSampler, texCoord + px * 1.5, px * 1.5));
    vec3 glow = c * bright + (c * 0.8 + 0.12) * edge * 0.9;
    fragColor = vec4(glow, 1.0);
}
