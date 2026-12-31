#version 150
uniform sampler2D HdrSampler;
uniform sampler2D BloomSampler;
uniform float BloomStrength;
uniform float Saturation;
uniform float Contrast;
uniform float Vignette;
uniform float Aberration;
uniform float Flash;
uniform vec3 FlashColor;
uniform float Bars;
in vec2 uv;
out vec4 fragColor;
vec3 sample3(vec2 st) { return texture(HdrSampler, st).rgb + texture(BloomSampler, st).rgb * BloomStrength; }
void main() {
    vec2 d = uv - 0.5;
    vec2 off = d * dot(d, d) * 0.035 * Aberration;
    vec3 c = vec3(sample3(uv - off).r, sample3(uv).g, sample3(uv + off).b);
    float peak = max(c.r, max(c.g, c.b));
    c = mix(c, vec3(peak), clamp((peak - 1.1) * 0.22, 0.0, 0.8));   // hot energy turns white
    // filmic shoulder: values above 0.82 roll off instead of clipping to flat white
    c = mix(c, 0.82 + 0.18 * (1.0 - exp(-max(c - 0.82, 0.0) / 0.55)), step(0.82, c));
    float lum = dot(c, vec3(0.299, 0.587, 0.114));
    c = mix(vec3(lum), c, Saturation);
    c = (c - 0.5) * Contrast + 0.5;
    c *= 1.0 - Vignette * smoothstep(0.18, 0.62, dot(d, d));
    c = mix(c, FlashColor, clamp(Flash, 0.0, 1.0));
    if (abs(d.y) > 0.5 - Bars * 0.105) c = vec3(0.0);
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
