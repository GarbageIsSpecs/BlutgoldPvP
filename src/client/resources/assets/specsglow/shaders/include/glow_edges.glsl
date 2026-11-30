#ifndef SPECSGLOW_EDGES_GLSL
#define SPECSGLOW_EDGES_GLSL
// Finds edges (blocks, mobs, players) from the depth buffer.
// The depth value changes linearly across a flat surface on screen, so its second
// derivative is ~0 on flat faces and big where two faces meet or an object ends.
// uv must be the centre of a full-resolution pixel and px a whole number of pixels,
// otherwise flat ground would be detected as an edge.
float glowEdge(sampler2D depthTex, vec2 uv, vec2 px) {
    float c = texture(depthTex, uv).r;
    if (c <= 0.0) return 0.0; // sky
    float l = texture(depthTex, uv - vec2(px.x, 0.0)).r;
    float r = texture(depthTex, uv + vec2(px.x, 0.0)).r;
    float d = texture(depthTex, uv - vec2(0.0, px.y)).r;
    float u = texture(depthTex, uv + vec2(0.0, px.y)).r;
    float lap = abs(l + r - 2.0 * c) + abs(u + d - 2.0 * c);
    float e = smoothstep(0.002, 0.012, lap / c);
    // outlines against the sky glow less, so the sky does not turn white
    if (min(min(l, r), min(u, d)) <= 0.0) e *= 0.4;
    return e;
}
#endif
