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

uniform vec3 Start;     // where the stance was taken (feet)
uniform vec3 Pos;       // caster now (feet)
uniform vec3 Forward;
uniform float Age;      // ticks

vec3 flameColor(float heat) {
    vec3 c = mix(vec3(0.42, 0.02, 0.0), vec3(1.15, 0.22, 0.0), smoothstep(0.1, 0.5, heat));
    return mix(c, vec3(1.45, 0.82, 0.14), smoothstep(0.68, 1.0, heat));
}
// a feathered wing of flame: curved spar with trailing feathers
vec3 wing(vec3 rd, float maxT, vec3 root, vec3 side, vec3 fwd, float span, float flap, float power) {
    vec3 up = vec3(0.0, 1.0, 0.0), acc = vec3(0.0), prev = root;
    for (int i = 1; i <= 9; i++) {
        float s = float(i) / 9.0;
        vec3 p = root + side * span * s + up * span * (0.55 * sin(s * 2.4) + flap * s * s) - fwd * span * 0.55 * s * s;
        float flick = 0.7 + 0.6 * vnoise(vec3(s * 9.0, Time * 9.0, span));
        float d = raySegment(rd, maxT, prev, p);
        acc += flameColor(1.0 - s * 0.6) * exp(-d / (span * 0.022 * (1.15 - s * 0.7) * flick)) * 0.62;
        vec3 tip = p - up * span * (0.16 + 0.22 * s) - fwd * span * (0.14 + 0.26 * s);
        float f = raySegment(rd, maxT, p, tip);
        acc += flameColor(0.55 - s * 0.25) * exp(-f / (span * 0.013 * flick)) * 0.62;
        prev = p;
    }
    return acc * power;
}

void main() {
    float depth = texture(DepthSampler, uv).r;
    vec3 pos = worldAt(uv, depth);
    vec3 nrm = normalize(cross(dFdx(pos), dFdy(pos)) + vec3(0.0000001));
    bool isSky = depth >= 0.99999;
    float sceneT = isSky ? 900.0 : length(pos);
    vec3 rd = normalize(pos);
    if (dot(nrm, rd) > 0.0) nrm = -nrm;

    float fade = 1.0 - smoothstep(112.0, 140.0, Age);
    float gather = smoothstep(16.0, 56.0, Age) * (1.0 - smoothstep(60.0, 66.0, Age));
    float charge = smoothstep(58.0, 63.0, Age) * (1.0 - smoothstep(80.0, 90.0, Age));
    float a = Age - 80.0;
    vec3 up = vec3(0.0, 1.0, 0.0);
    vec3 right = normalize(cross(Forward, up));
    vec3 chest = Pos + up * 1.2;

    vec3 warp = vec3(vnoise(vec3(uv * 30.0, Time * 6.0)), vnoise(vec3(uv * 27.0 + 3.0, Time * 5.0)), 0.0) - 0.5;
    float near = exp(-sq(length(cross(rd, chest)) / (3.0 + 6.0 * step(0.0, a))));
    vec3 col = texture(SceneSampler, clamp(uv + warp.xy * 0.009 * near * fade * sat(gather + charge + step(0.0, a)),
                                           vec2(0.001), vec2(0.999))).rgb;
    float dim = 0.75 * smoothstep(10.0, 50.0, Age) * fade;
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, mix(vec3(lum), col, 0.6) * vec3(0.42, 0.28, 0.26), dim);

    if (!isSky) {
        float burst = step(0.0, a) * exp(-max(a, 0.0) / 14.0);
        vec3 light = lightAt(pos, nrm, chest, vec3(1.0, 0.42, 0.06), 0.9 * gather + 1.3 * charge + 1.8 * burst + 0.35 * step(0.0, a) * fade, 7.0 + 14.0 * burst);
        col = col * (1.0 + light * 2.0) + light * 0.06;
        // scorched path and landing ring on the real ground
        vec3 along = Pos - Start;
        float k = sat(dot(pos - Start, along) / max(dot(along, along), 0.01));
        float path = length((pos - Start - along * k).xz);
        float track = exp(-sq(path / 1.1)) * step(60.0, Age) * step(0.5, dot(along, along)) * fade;
        col += flameColor(vnoise(pos * 2.2 - vec3(0.0, Time * 2.0, 0.0))) * track * 0.55;
        if (a >= 0.0) {
            float gd = length(pos - Pos);
            float R = 13.0 * (1.0 - exp(-a / 8.0));
            col += vec3(2.0, 0.75, 0.1) * exp(-sq((gd - R) / 0.45)) * exp(-a / 18.0);
            float crack = smoothstep(0.8, 0.93, ridged(floor(pos * 8.0) / 8.0 * 0.55));
            col += vec3(1.8, 0.45, 0.02) * crack * (1.0 - smoothstep(3.0, 9.0, gd)) * fade * 1.6;
        } else {
            float gd = length(pos - Start);
            col += vec3(1.5, 0.5, 0.05) * exp(-sq((gd - 3.2) / 0.12)) * gather * (0.6 + 0.4 * sin(atan(pos.z - Start.z, pos.x - Start.x) * 9.0 + Time * 5.0));
        }
    }

    // --- stance: ribbons of fire spiral up into the blade ---
    if (gather > 0.001 && sphereHit(rd, Start + up * 1.6, 5.5).y > 0.0) {
        for (int r = 0; r < 3; r++) {
            float g = 0.0;
            vec3 prev = Start;
            for (int i = 1; i <= 16; i++) {
                float s = float(i) / 16.0;
                float ang = s * 7.5 + float(r) * 2.094 - Time * 4.5;
                float radius = 3.4 * (1.0 - s) * (1.0 - 0.45 * smoothstep(40.0, 60.0, Age)) + 0.25;
                vec3 p = Start + vec3(cos(ang) * radius, s * 2.9, sin(ang) * radius);
                float d = raySegment(rd, sceneT, prev, p);
                g = max(g, (exp(-d * 24.0) + 0.3 * exp(-d * 6.0)) * (0.35 + 0.65 * s));
                prev = p;
            }
            col += flameColor(0.45 + 0.3 * float(r) * 0.5) * g * gather * (0.55 + 0.45 * vnoise(rd * 40.0 + vec3(Time * 8.0)));
        }
        col += vec3(1.0, 0.45, 0.05) * inscatter(rd, Start + up * 2.4, sceneT) * gather * 0.05 * smoothstep(30.0, 60.0, Age);
    }

    // --- charge and landing: the phoenix ---
    float wings = max(charge, step(0.0, a) * (1.0 - smoothstep(22.0, 52.0, a)));
    if (wings > 0.001) {
        float grow = step(0.0, a) * (1.0 - exp(-max(a, 0.0) / 9.0));
        float span = 3.6 + 6.5 * grow;
        vec3 root = chest + up * (0.3 + 3.0 * grow) - Forward * 0.5;
        float flap = 0.25 * sin(Age * 0.45) + 0.35 * grow;
        if (sphereHit(rd, root, span * 1.7).y > 0.0) {
            col += wing(rd, sceneT, root, right, Forward, span, flap, wings);
            col += wing(rd, sceneT, root, -right, Forward, span, flap, wings);
            vec3 head = root + Forward * span * 0.42 + up * span * 0.16;
            float body = raySegment(rd, sceneT, root, head);
            col += flameColor(0.95) * exp(-body / (span * 0.03)) * wings * 0.5;
            col += vec3(2.2, 1.5, 0.5) * spark(rd, sceneT, head + Forward * 0.35, span * 0.055) * wings;
        }
    }
    if (charge > 0.001) {
        float d = raySegment(rd, sceneT, Start + up * 0.9, chest);
        float n = fbm(rd * 22.0 - Forward * Time * 7.0);
        col += flameColor(n * 1.3 - 0.15) * exp(-d / (0.16 + n * 0.45)) * charge * 0.6;
        col += vec3(1.0, 0.5, 0.08) * inscatter(rd, chest, sceneT) * charge * 0.08;
    }

    // --- burst: a rolling dome of fire that thins into embers ---
    if (a >= 0.0 && fade > 0.001) {
        vec3 c = Pos + up * 1.2;
        float R = 2.0 + 9.0 * (1.0 - exp(-a / 9.0));
        vec2 h = sphereHit(rd, c, R * 1.25);
        float t0 = max(h.x, 0.0), t1 = min(h.y, sceneT);
        float density = (1.0 - smoothstep(10.0, 40.0, a));
        if (h.y > 0.0 && t1 > t0 && density > 0.001) {
            int N = int(Steps);
            float dt = (t1 - t0) / float(N), t = t0 + dt * dither(), tr = 1.0;
            vec3 acc = vec3(0.0);
            for (int i = 0; i < N; i++) {
                vec3 p = rd * t - c;
                float n = fbm(p * 0.42 - p / (length(p) + 0.5) * a * 0.09 - vec3(0.0, a * 0.08, 0.0));
                float shell = 1.0 - length(vec3(p.x, p.y * 1.45, p.z)) / R;
                float d = sat((shell + (n - 0.56) * 2.1) * 2.0) * sat((R * 0.25 + a * 0.5 - length(p)) / 2.0 + 1.0 - a * 0.02) * density;
                if (d > 0.001) {
                    float al = 1.0 - exp(-d * dt * 0.55);
                    acc += tr * al * flameColor(sat(n * 2.2 - 0.55 - a / 70.0 + 0.35 * exp(-a / 8.0)));
                    tr *= 1.0 - al;
                }
                t += dt;
                if (tr < 0.04) break;
            }
            col = col * tr + acc;
        }
        col += vec3(1.0, 0.55, 0.12) * inscatter(rd, c, sceneT) * exp(-a / 6.0) * 0.35;
        if (sphereHit(rd, c, 18.0).y > 0.0) {
            for (int i = 0; i < 46; i++) {      // feathers of light drifting out
                float k = float(i);
                vec3 dir = normalize(vec3(hash13(vec3(k, 2.0, 3.0)) - 0.5, hash13(vec3(k, 4.0, 5.0)) * 0.7 - 0.1, hash13(vec3(k, 6.0, 7.0)) - 0.5));
                vec3 p = c + dir * (6.0 + 10.0 * hash13(vec3(k, 8.0, 9.0))) * (1.0 - exp(-a / 14.0)) + vec3(sin(a * 0.1 + k), -a * 0.015, cos(a * 0.1 + k)) * 0.5;
                col += flameColor(0.5 + 0.5 * hash13(vec3(k))) * spark(rd, sceneT, p, 0.09) * fade * exp(-a / 45.0) * 1.3;
            }
        }
    }
    fragColor = vec4(col, 1.0);
}
