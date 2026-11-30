#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform GlowBlur {
    vec2 BlurDir;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// 9-tap gaussian using bilinear filtering (5 texture reads).
void main() {
    vec2 o = BlurDir / InSize;
    vec3 sum = texture(InSampler, texCoord).rgb * 0.2270270270;
    sum += texture(InSampler, texCoord + o * 1.3846153846).rgb * 0.3162162162;
    sum += texture(InSampler, texCoord - o * 1.3846153846).rgb * 0.3162162162;
    sum += texture(InSampler, texCoord + o * 3.2307692308).rgb * 0.0702702703;
    sum += texture(InSampler, texCoord - o * 3.2307692308).rgb * 0.0702702703;
    fragColor = vec4(sum, 1.0);
}
