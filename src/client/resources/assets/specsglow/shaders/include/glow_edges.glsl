#ifndef SPECSGLOW_EDGES_GLSL
#define SPECSGLOW_EDGES_GLSL
// Finds block edges from the depth buffer.
// The depth value changes linearly across a flat surface on screen, so its second
// derivative is ~0 on flat faces and big where two faces meet or an object ends.
float glowEdge(sampler2D depthTex, vec2 uv, vec2 px) {
    float c = texture(depthTex, uv).r;
    float l = texture(depthTex, uv - vec2(px.x, 0.0)).r;
    float r = texture(depthTex, uv + vec2(px.x, 0.0)).r;
    float d = texture(depthTex, uv - vec2(0.0, px.y)).r;
    float u = texture(depthTex, uv + vec2(0.0, px.y)).r;
    if (c <= 0.0) return 0.0; // sky
    float lap = abs(l + r - 2.0 * c) + abs(u + d - 2.0 * c);
    float rel = lap / c;
    return smoothstep(0.0015, 0.012, rel);
}
#endif
