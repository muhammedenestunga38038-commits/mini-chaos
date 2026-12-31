#version 150
uniform sampler2D SourceSampler;
uniform vec2 Texel;
uniform float Threshold;
in vec2 uv;
out vec4 fragColor;
vec3 tap(float x, float y) { return texture(SourceSampler, uv + Texel * vec2(x, y)).rgb; }
void main() {
    vec3 c = tap(0.0, 0.0) * 0.125
        + (tap(-2.0, -2.0) + tap(2.0, -2.0) + tap(-2.0, 2.0) + tap(2.0, 2.0)) * 0.03125
        + (tap(0.0, -2.0) + tap(-2.0, 0.0) + tap(2.0, 0.0) + tap(0.0, 2.0)) * 0.0625
        + (tap(-1.0, -1.0) + tap(1.0, -1.0) + tap(-1.0, 1.0) + tap(1.0, 1.0)) * 0.125;
    if (Threshold > 0.0) {
        // only light brighter than white blooms, so the normal world is untouched
        float peak = max(c.r, max(c.g, c.b));
        c *= max(peak - Threshold, 0.0) / max(peak, 0.0001);
    }
    fragColor = vec4(c, 1.0);
}
