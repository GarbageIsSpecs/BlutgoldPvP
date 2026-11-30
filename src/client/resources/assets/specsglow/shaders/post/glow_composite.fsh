#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D MainSampler;
uniform sampler2D DepthSampler;
uniform sampler2D BloomSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 MainSize;
    vec2 DepthSize;
    vec2 BloomSize;
    vec2 HistorySize;
};

layout(std140) uniform GlowConfig {
    float Exposure;
    float BloomStrength;
    float EdgeStrength;
    float Saturation;
    float MotionBlur;
    float Contrast;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

#include <specsglow:glow_edges.glsl>

void main() {
    vec2 px = 1.0 / MainSize;
    vec3 col = texture(MainSampler, texCoord).rgb;

    // HDR look: more contrast (darks stay dark, lights get brighter) and a bit more colour
    vec3 curved = col * col * (3.0 - 2.0 * col);
    col = mix(col, curved, Contrast);
    col *= Exposure;
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    col = mix(vec3(luma), col, Saturation);
    col = max(col, 0.0);

    // thin bright rim on block edges, only where there is light
    float edge = glowEdge(DepthSampler, texCoord, px) * smoothstep(0.1, 0.4, luma);
    col = mix(col, col * 1.3 + 0.05, edge * EdgeStrength);

    // soft glow
    vec3 bloom = texture(BloomSampler, texCoord).rgb;
    col += bloom * BloomStrength;
    col = clamp(col, 0.0, 1.0);

    // motion blur: blend with the previous frame
    if (MotionBlur > 0.0) {
        vec3 prev = texture(HistorySampler, texCoord).rgb;
        col = mix(col, prev, MotionBlur);
    }
    fragColor = vec4(col, 1.0);
}
