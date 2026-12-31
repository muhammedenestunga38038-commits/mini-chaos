#version 150
uniform sampler2D SourceSampler;
uniform sampler2D BaseSampler;
uniform vec2 Texel;
in vec2 uv;
out vec4 fragColor;
vec3 tap(float x, float y) { return texture(SourceSampler, uv + Texel * vec2(x, y)).rgb; }
void main() {
    vec3 c = tap(0.0, 0.0) * 4.0
        + (tap(-1.0, 0.0) + tap(1.0, 0.0) + tap(0.0, -1.0) + tap(0.0, 1.0)) * 2.0
        + tap(-1.0, -1.0) + tap(1.0, -1.0) + tap(-1.0, 1.0) + tap(1.0, 1.0);
    fragColor = vec4(texture(BaseSampler, uv).rgb + c / 16.0, 1.0);
}
