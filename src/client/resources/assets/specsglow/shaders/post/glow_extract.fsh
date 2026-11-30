#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D MainSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 MainSize;
    vec2 DepthSize;
};

layout(std140) uniform GlowExtract {
    float GlowSaturation;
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
    float bright = smoothstep(0.8, 1.0, luma) * 0.5; // only really bright things (torches, lava)
    if (depth <= 0.0) bright = 0.0;                    // the sky does not glow
    vec2 centre = (floor(texCoord * MainSize) + 0.5) / MainSize; // snap to a real pixel
    float edge = max(glowEdge(DepthSampler, centre, px), glowEdge(DepthSampler, centre + px, px * 2.0));
    float lit = mix(0.45, 1.0, smoothstep(0.1, 0.45, luma)); // edges in shadow glow a bit less
    vec3 glow = c * bright + c * edge * lit * 1.25; // glow keeps the colour of the surface
    float gl = dot(glow, vec3(0.2126, 0.7152, 0.0722));
    glow = max(mix(vec3(gl), glow, GlowSaturation), 0.0);         // extra colourful: blue glows light blue, not white
    fragColor = vec4(glow, 1.0);
}
