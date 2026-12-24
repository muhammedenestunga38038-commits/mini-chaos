#version 150

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform mat4 InvViewProj;
uniform mat4 ViewProj;
uniform float Time;
uniform float Steps;
uniform float Aspect;
uniform float ProjY;
in vec2 uv;
out vec4 fragColor;

#define PI 3.14159265

float sq(float x) { return x * x; }
float sat(float x) { return clamp(x, 0.0, 1.0); }
float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}
float vnoise(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash13(i), hash13(i + vec3(1, 0, 0)), f.x),
                   mix(hash13(i + vec3(0, 1, 0)), hash13(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash13(i + vec3(0, 0, 1)), hash13(i + vec3(1, 0, 1)), f.x),
                   mix(hash13(i + vec3(0, 1, 1)), hash13(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
float fbm(vec3 p) {
    float a = 0.5, s = 0.0;
    for (int i = 0; i < 4; i++) { s += a * vnoise(p); p = p * 2.03 + vec3(1.7, 9.2, 3.1); a *= 0.5; }
    return s;
}
float ridged(vec3 p) {
    float a = 0.55, s = 0.0;
    for (int i = 0; i < 3; i++) { s += a * (1.0 - abs(vnoise(p) * 2.0 - 1.0)); p = p * 2.1 + vec3(4.1, 1.3, 7.7); a *= 0.5; }
    return s;
}
vec3 rotY(vec3 p, float a) { float c = cos(a), s = sin(a); return vec3(c * p.x - s * p.z, p.y, s * p.x + c * p.z); }
vec3 rotX(vec3 p, float a) { float c = cos(a), s = sin(a); return vec3(p.x, c * p.y - s * p.z, s * p.y + c * p.z); }

// Positions are camera-relative: the camera sits at the origin.
vec3 worldAt(vec2 st, float depth) {
    vec4 p = InvViewProj * vec4(st * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}
vec2 project(vec3 p) {
    vec4 c = ViewProj * vec4(p, 1.0);
    return c.w > 0.05 ? c.xy / c.w * 0.5 + 0.5 : vec2(-10.0);
}
vec2 sphereHit(vec3 rd, vec3 c, float r) {
    float b = dot(rd, c);
    float h = b * b - dot(c, c) + r * r;
    if (h < 0.0) return vec2(-1.0);
    h = sqrt(h);
    return vec2(b - h, b + h);
}
// Analytic in-scattering of a point light along the view ray, stopped by scene depth.
float inscatter(vec3 rd, vec3 c, float maxT) {
    float b = dot(rd, c);
    float h = sqrt(max(dot(c, c) - b * b, 0.35));
    return (atan((maxT - b) / h) - atan(-b / h)) / h;
}
float raySegment(vec3 rd, float maxT, vec3 a, vec3 b) {
    vec3 ab = b - a;
    float e = dot(ab, ab), f = dot(rd, ab);
    float den = e - f * f;
    float s = den > 0.00001 ? sat((dot(rd, a) * f - dot(ab, a)) / den) : 0.0;
    vec3 p = a + ab * s;
    return length(rd * clamp(dot(rd, p), 0.0, maxT) - p);
}
vec3 lightAt(vec3 pos, vec3 n, vec3 lightPos, vec3 color, float power, float range) {
    vec3 L = lightPos - pos;
    float d = length(L);
    float att = power / (1.0 + d * d / (range * range) * 6.0) * (1.0 - smoothstep(range * 1.4, range * 3.0, d));
    return color * att * (max(dot(n, L / max(d, 0.001)), 0.0) * 0.85 + 0.15);
}
// Screen-space gravitational lens / refraction offset around a sphere of radius r.
vec2 lens(vec3 c, float r, float strength, float sceneT) {
    if (r <= 0.01 || strength == 0.0 || length(c) - r > sceneT) return vec2(0.0);
    vec2 sc = project(c);
    if (sc.x < -5.0) return vec2(0.0);
    vec2 d = (uv - sc) * vec2(Aspect, 1.0);
    float R = r / max(length(c), r) * ProjY * 0.5;
    float q = length(d) / max(R, 0.0001);
    float bend = strength * R * exp(-q * q * 0.22) * smoothstep(0.15, 1.0, q);
    return normalize(d + vec2(0.00001)) * bend / vec2(Aspect, 1.0);
}
float dither() { return hash13(vec3(gl_FragCoord.xy, fract(Time) * 91.0)); }
// Glowing point, used for procedural sparks (no particle entities).
float spark(vec3 rd, float maxT, vec3 p, float size) {
    float t = dot(rd, p);
    if (t < 0.0 || t > maxT) return 0.0;
    vec3 d = rd * t - p;
    float q = dot(d, d);
    return size * size / (q + size * size * 0.25) * exp(-q / (size * size * 16.0));
}

uniform vec3 Center;
uniform float Age;   // ticks, 0..600

void main() {
    float depth = texture(DepthSampler, uv).r;
    vec3 pos = worldAt(uv, depth);
    bool sky = depth >= 0.99999;
    float sceneT = sky ? 900.0 : length(pos);
    vec3 rd = normalize(pos);
    float warm = smoothstep(10.0, 100.0, Age) * (1.0 - smoothstep(560.0, 600.0, Age));

    vec2 haze = vec2(vnoise(vec3(uv * vec2(40.0 * Aspect, 26.0), Time * 2.4)) - 0.5,
                     vnoise(vec3(uv * vec2(34.0 * Aspect, 30.0), Time * 2.1 + 9.0)) - 0.5);
    vec3 col = texture(SceneSampler, clamp(uv + haze * 0.004 * warm * sat((sceneT - 8.0) / 30.0), vec2(0.001), vec2(0.999))).rgb;

    col = mix(col, vec3(dot(col, vec3(0.299, 0.587, 0.114))) * vec3(1.3, 0.78, 0.46), warm * 0.62);
    float horizon = 1.0 - sat(abs(rd.y) * 2.6);
    if (sky) {
        float cloud = fbm(vec3(rd.x * 4.0 - Time * 0.04, rd.y * 14.0, rd.z * 4.0));
        vec3 ember = mix(vec3(0.2, 0.07, 0.06), vec3(0.86, 0.4, 0.12), sq(horizon)) * (0.6 + 0.8 * cloud);
        col = mix(col, ember, warm * 0.82);
    } else col = mix(col, vec3(0.42, 0.17, 0.07), warm * 0.34 * (1.0 - exp(-sceneT / 48.0)));

    // reality opens outward, and folds back at the end
    float opening = sat(Age / 116.0);
    float R = Age < 116.0 ? 58.0 * (1.0 - sq(1.0 - opening)) : 58.0 * (1.0 - sat((Age - 556.0) / 40.0));
    float edge = (Age < 130.0 ? 1.0 - smoothstep(104.0, 130.0, Age) : 0.0) + smoothstep(552.0, 562.0, Age) * (1.0 - smoothstep(590.0, 600.0, Age));
    if (edge > 0.001) {
        if (!sky) {
            float gd = length(pos.xz - Center.xz);
            float band = exp(-sq((gd - R) / 0.7)) + 0.35 * exp(-sq((gd - R + 2.5) / 2.2));
            col += vec3(1.6, 0.75, 0.2) * band * edge * (0.65 + 0.7 * vnoise(pos * 3.0 + vec3(Time * 4.0)));
        }
        float b = dot(rd, Center);
        float d = length(Center - rd * max(b, 0.0));
        if (b > 0.0 && b - R < sceneT) col += vec3(1.0, 0.5, 0.12) * exp(-sq((d - R) / 0.9)) * edge * 0.9;
    }
    col += vec3(1.0, 0.42, 0.08) * inscatter(rd, Center + vec3(0.0, 1.0, 0.0), sceneT) * 0.09 * warm;

    for (int i = 0; i < 70; i++) {
        float k = float(i);
        float life = fract(hash13(vec3(k, 1.0, 1.0)) + Time * (0.05 + 0.09 * hash13(vec3(k, 2.0, 2.0))));
        float ang = hash13(vec3(k, 3.0, 3.0)) * 6.283;
        float r = 2.5 + 22.0 * sqrt(hash13(vec3(k, 4.0, 4.0)));
        vec3 p = Center + vec3(cos(ang) * r + sin(Time + k) * 0.6, life * 9.0, sin(ang) * r + cos(Time * 0.8 + k) * 0.6);
        col += vec3(1.0, 0.45, 0.08) * spark(rd, sceneT, p, 0.075) * warm * sat(life * 6.0) * (1.0 - life) * 2.6;
    }
    fragColor = vec4(col, 1.0);
}
