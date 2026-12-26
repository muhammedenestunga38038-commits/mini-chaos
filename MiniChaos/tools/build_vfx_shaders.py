#!/usr/bin/env python3
"""Ortak GLSL kodunu her efekt shader'ına ekleyip shaders/core altına yazar.
Proje kökünden: python3 tools/build_vfx_shaders.py"""
import json, re
from pathlib import Path
OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/mini_chaos/shaders/core"

VERTEX = """#version 150
in vec3 Position;
out vec2 uv;
void main() {
    uv = Position.xy * 0.5 + 0.5;
    gl_Position = vec4(Position.xy, 0.0, 1.0);
}
"""

COMMON = """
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
"""

HOLLOW = """
uniform vec3 BluePos;   uniform float BlueR;   uniform float BlueI;
uniform vec3 RedPos;    uniform float RedR;    uniform float RedI;
uniform vec3 PurplePos; uniform float PurpleR; uniform float PurpleI;
uniform float Converge;
uniform float Fusion;   // 0..1 during the collision, otherwise -1
uniform float Pulse;    // 0..1 during the final anticipation, otherwise -1
uniform vec3 FlightDir;
uniform vec3 LaunchPos; uniform float Trail;
uniform vec3 ImpactPos; uniform float ImpactAge;
uniform float Darkness;

// kind 0: Blue (infinity inward), 1: Red (repulsion outward), 2: Purple (hollow mass)
void orb(inout vec3 col, vec3 rd, float sceneT, vec3 c, float R, float I, int kind) {
    if (I <= 0.001 || R <= 0.01) return;
    float bound = kind == 2 ? 1.75 : 2.1;
    vec2 h = sphereHit(rd, c, R * bound);
    if (h.y < 0.0) return;
    float t0 = max(h.x, 0.0), t1 = min(h.y, sceneT);
    if (t1 <= t0) return;
    int N = int(Steps);
    float dt = (t1 - t0) / float(N);
    float t = t0 + dt * dither();
    vec3 acc = vec3(0.0);
    float tr = 1.0;
    for (int i = 0; i < N; i++) {
        vec3 p = (rd * t - c) / R;
        float r = length(p) + 0.0001;
        float ds = dt / R;
        float edge = 1.0 - smoothstep(bound * 0.72, bound, r);
        vec3 e = vec3(0.0);
        float absorb = 0.0;
        if (kind == 0) {
            vec3 q = rotY(p, 2.6 / (r + 0.35) + Time * 2.2);
            float n = ridged(q * 2.3 + p / r * (r * 2.0 + Time * 1.4));
            float shell = exp(-sq((r - 0.8) / 0.24)) * smoothstep(0.55, 0.9, n);
            float arm = pow(0.5 + 0.5 * sin(atan(q.z, q.x) * 3.0 + r * 7.0), 4.0);
            float disc = exp(-abs(p.y + 0.12 * sin(r * 5.0 - Time * 4.0)) * 12.0) * arm * smoothstep(2.0, 0.8, r);
            float core = exp(-r * r * 11.0);
            e = vec3(0.03, 0.25, 1.0) * (shell * 5.0 + disc * 4.0) + vec3(0.5, 0.9, 1.0) * (core * 6.0 + shell * shell * shell * 3.0);
            absorb = shell * 1.0 + core * 2.0;
        } else if (kind == 1) {
            float n = fbm(p * 3.1 - p / r * Time * 3.2);
            float shell = exp(-sq((r - 0.72) / 0.22)) * smoothstep(0.4, 0.7, n);
            float ring = pow(0.5 + 0.5 * sin(r * 15.0 - Time * 14.0), 10.0) * smoothstep(2.0, 1.1, r) * smoothstep(0.75, 1.0, r);
            float spikes = smoothstep(0.62, 0.9, vnoise(p / r * 5.5 + vec3(Time * 2.0))) * exp(-sq((r - 1.12) / 0.34));
            float core = exp(-r * r * 11.0);
            e = vec3(1.0, 0.06, 0.03) * (shell * 6.0 + ring * n * 3.0 + spikes * 3.5) + vec3(1.0, 0.62, 0.35) * (core * 5.5 + shell * shell * shell * 2.5);
            absorb = shell * 1.0 + core * 2.0;
        } else {
            vec3 q = rotY(rotX(p, Time * 0.7), 1.6 / (r + 0.4) + Time * 1.5);
            vec3 warp = vec3(vnoise(q * 2.4 + Time), vnoise(q * 2.4 + 3.1 - Time), vnoise(q * 2.4 + 7.7)) - 0.5;
            float bolt = pow(sat(ridged(q * 2.2 + warp * 2.2) * 1.18 - 0.08), 7.0);
            float shell = exp(-sq((r - 0.86) / 0.15));
            float corona = exp(-sq((r - 1.16) / 0.24)) * smoothstep(0.47, 0.8, fbm(q * 2.6 - p / r * Time * 1.6));
            float hollow = 1.0 - smoothstep(0.5, 0.82, r);
            e = vec3(0.34, 0.03, 1.0) * (shell * 1.7 + corona * 2.0)
              + vec3(0.95, 0.72, 1.0) * bolt * (shell * 11.0 + corona * 3.5)
              + vec3(0.3, 0.0, 0.75) * hollow * bolt * 4.0;
            if (Pulse >= 0.0) e *= 1.0 + 4.0 * exp(-sq((p.y - (Pulse * 2.6 - 1.3)) / 0.14));
            absorb = hollow * 6.0 + shell * 1.1;
        }
        acc += tr * e * edge * ds * I * 0.24;
        tr *= exp(-absorb * edge * ds * I);
        t += dt;
        if (tr < 0.02) break;
    }
    col = col * tr + acc;
}

float arc(vec3 rd, float sceneT, vec3 a, vec3 b, float seed) {
    vec3 dir = b - a, prev = a;
    float len = length(dir), g = 0.0;
    float tick = floor(Time * 18.0);
    for (int i = 1; i <= 14; i++) {
        float s = float(i) / 14.0;
        vec3 jitter = vec3(hash13(vec3(float(i), seed, tick)), hash13(vec3(seed, float(i), tick + 5.0)),
                           hash13(vec3(tick, seed + 2.0, float(i)))) - 0.5;
        vec3 p = a + dir * s + jitter * (0.16 + len * 0.22) * sin(s * PI)
               + (vec3(vnoise(vec3(s * 17.0, seed, Time * 20.0)), vnoise(vec3(seed, s * 19.0, Time * 20.0)), 0.5) - 0.5) * 0.3 * sin(s * PI);
        float d = raySegment(rd, sceneT, prev, p);
        g = max(g, exp(-d * 60.0) + 0.14 * exp(-d * 11.0));
        prev = p;
    }
    return g;
}

void main() {
    float depth = texture(DepthSampler, uv).r;
    vec3 pos = worldAt(uv, depth);
    vec3 nrm = normalize(cross(dFdx(pos), dFdy(pos)) + vec3(0.0000001));
    bool sky = depth >= 0.99999;
    float sceneT = sky ? 900.0 : length(pos);
    vec3 rd = normalize(pos);
    if (dot(nrm, rd) > 0.0) nrm = -nrm;

    // --- space distortion ---
    vec2 warp = lens(BluePos, BlueR * 2.0, 0.5 * BlueI, sceneT)
              - lens(RedPos, RedR * 2.0, 0.35 * RedI, sceneT)
              + lens(PurplePos, PurpleR * 1.7, 0.45 * PurpleI, sceneT);
    if (ImpactAge >= 0.0) {
        float Rs = 24.0 * (1.0 - exp(-ImpactAge / 11.0));
        float b = dot(rd, ImpactPos);
        float d = length(ImpactPos - rd * max(b, 0.0));
        float ring = exp(-sq((d - Rs) / (1.2 + Rs * 0.08))) * exp(-ImpactAge / 30.0) * step(0.0, b);
        vec2 sc = project(ImpactPos);
        if (sc.x > -5.0) warp += normalize(uv - sc + vec2(0.00001)) * ring * 0.035;
    }
    vec3 col = texture(SceneSampler, clamp(uv + warp, vec2(0.001), vec2(0.999))).rgb;

    // --- atmosphere: the world dims and turns violet ---
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    vec3 night = mix(vec3(lum), col, 0.45) * vec3(0.22, 0.17, 0.42);
    col = mix(col, night, Darkness);
    if (sky) col += vec3(0.05, 0.015, 0.12) * Darkness * (fbm(rd * 3.0 + vec3(0.0, Time * 0.05, 0.0)) * 1.4);

    // --- the energy lights the real terrain ---
    if (!sky) {
        vec3 light = lightAt(pos, nrm, BluePos, vec3(0.1, 0.45, 1.0), 1.6 * BlueI * sat(BlueR * 3.0), 3.0 + BlueR * 3.0)
                   + lightAt(pos, nrm, RedPos, vec3(1.0, 0.12, 0.06), 1.6 * RedI * sat(RedR * 3.0), 3.0 + RedR * 3.0)
                   + lightAt(pos, nrm, PurplePos, vec3(0.55, 0.16, 1.0), 2.4 * PurpleI, 3.0 + PurpleR * 3.5);
        col = col * (1.0 + light * 2.2) + light * 0.08;
    }
    // --- volumetric fog glow ---
    col += vec3(0.05, 0.25, 1.0) * inscatter(rd, BluePos, sceneT) * 0.05 * BlueI * BlueR;
    col += vec3(1.0, 0.1, 0.04) * inscatter(rd, RedPos, sceneT) * 0.05 * RedI * RedR;
    col += vec3(0.4, 0.08, 1.0) * inscatter(rd, PurplePos, sceneT) * 0.05 * PurpleI * PurpleR;

    // --- ionised trail ---
    if (Trail > 0.001) {
        vec3 ab = PurplePos - LaunchPos;
        float d = raySegment(rd, sceneT, LaunchPos, PurplePos);
        float e = dot(ab, ab), f = dot(rd, ab);
        float s = sat((dot(rd, LaunchPos) * f - dot(ab, LaunchPos)) / max(e - f * f, 0.001));
        vec3 wp = LaunchPos + ab * s;
        float n = ridged(wp * 0.8 + rd * d * 2.0 + vec3(Time * 3.0));
        float w = 0.45 + 1.1 * s;
        col += (vec3(0.4, 0.05, 1.0) * exp(-d / w) + vec3(0.9, 0.6, 1.0) * pow(n, 5.0) * exp(-d / (w * 1.6)) * 3.0)
               * Trail * (0.15 + 0.85 * s);
    }

    // --- bodies, far to near ---
    if (dot(BluePos, BluePos) > dot(RedPos, RedPos)) {
        orb(col, rd, sceneT, BluePos, BlueR, BlueI, 0);
        orb(col, rd, sceneT, RedPos, RedR, RedI, 1);
    } else {
        orb(col, rd, sceneT, RedPos, RedR, RedI, 1);
        orb(col, rd, sceneT, BluePos, BlueR, BlueI, 0);
    }
    orb(col, rd, sceneT, PurplePos, PurpleR, PurpleI, 2);

    if (Converge > 0.001) {
        vec3 side = BluePos - RedPos;
        float g = 0.0;
        for (int i = 0; i < 4; i++) {
            float k = float(i);
            vec3 off = vec3(sin(k * 2.1 + Time), cos(k * 1.7 - Time), sin(k * 3.3)) * 0.18;
            g += arc(rd, sceneT, BluePos + off, RedPos - off, k * 7.31) * step(0.28, hash13(vec3(k, floor(Time * 11.0), 3.0)));
        }
        col += mix(vec3(0.45, 0.2, 1.0), vec3(1.0, 0.85, 1.0), sat(g - 0.6)) * g * 1.3 * Converge * (Fusion < 0.0 ? 1.0 : 0.3);
    }

    // --- motes: drawn into blue, thrown out of red, shed behind the flying mass ---
    for (int i = 0; i < 26; i++) {
        float k = float(i);
        vec3 dir = normalize(vec3(hash13(vec3(k, 1.0, 7.0)), hash13(vec3(k, 2.0, 8.0)), hash13(vec3(k, 3.0, 9.0))) - 0.5);
        float life = fract(hash13(vec3(k, 4.0, 4.0)) + Time * 0.75);
        if (BlueI > 0.01) col += vec3(0.25, 0.6, 1.0) * spark(rd, sceneT, BluePos + rotY(dir, life * 3.5) * BlueR * (1.0 + (1.0 - life) * 4.5), 0.035) * life * BlueI * 1.6;
        if (RedI > 0.01) col += vec3(1.0, 0.25, 0.1) * spark(rd, sceneT, RedPos + dir * RedR * (1.0 + life * 4.5), 0.035) * (1.0 - life) * RedI * 1.6;
        if (Trail > 0.05) col += vec3(0.75, 0.4, 1.0) * spark(rd, sceneT, PurplePos - FlightDir * life * 11.0 + dir * PurpleR * (0.9 + life), 0.12) * (1.0 - life) * Trail * 2.0;
    }

    // --- collision: red and blue streams wind into the new core, rings burst outward ---
    if (Fusion >= 0.0) {
        vec3 toCore = normalize(PurplePos);
        vec3 e1 = normalize(cross(toCore, vec3(0.0, 1.0, 0.0)) + vec3(0.0001));
        vec3 e2 = cross(e1, toCore);
        float reach = 2.6 * (1.0 - 0.75 * Fusion);
        for (int arm = 0; arm < 2; arm++) {
            float g = 0.0;
            vec3 prev = PurplePos;
            for (int i = 1; i <= 18; i++) {
                float s = float(i) / 18.0;
                float a = s * 6.0 - Fusion * 11.0 + float(arm) * PI;
                vec3 point = PurplePos + (e1 * cos(a) + e2 * sin(a)) * s * reach;
                float d = raySegment(rd, sceneT, prev, point);
                g = max(g, (exp(-d * 22.0) + 0.3 * exp(-d * 5.0)) * (1.0 - s * 0.7));
                prev = point;
            }
            vec3 source = arm == 0 ? vec3(0.1, 0.45, 1.6) : vec3(1.6, 0.12, 0.08);
            col += mix(source, vec3(0.9, 0.5, 1.6), Fusion) * g * 0.75 * (1.0 - smoothstep(0.75, 1.0, Fusion));
        }
        for (int ring = 0; ring < 3; ring++) {
            float k = float(ring);
            float age = sat((Fusion - k * 0.14) * 1.6);
            vec3 n = normalize(vec3(sin(k * 2.0) * 0.7, 1.0 - k * 0.35, cos(k * 2.0) * 0.7));
            float facing = dot(rd, n);
            if (age > 0.0 && abs(facing) > 0.02) {
                float t = dot(PurplePos, n) / facing;
                if (t > 0.0 && t < sceneT) {
                    float r = length(rd * t - PurplePos);
                    col += vec3(0.8, 0.6, 1.2) * exp(-sq((r - age * (5.0 + k * 1.6)) / 0.07)) * sq(1.0 - age) * 1.2;
                }
            }
        }
        col += vec3(1.2, 1.0, 1.5) * inscatter(rd, PurplePos, sceneT) * exp(-sq((Fusion - 0.3) / 0.2)) * 0.09;
    }

    // --- impact: shell, ground wave, glowing fractures, dust, embers ---
    if (ImpactAge >= 0.0) {
        float A = ImpactAge;
        float Rs = 24.0 * (1.0 - exp(-A / 11.0));
        float fade = exp(-A / 24.0);
        float b = dot(rd, ImpactPos);
        float d = length(ImpactPos - rd * max(b, 0.0));
        if (b > 0.0 && b - Rs < sceneT) {
            float rim = exp(-sq((d - Rs) / (0.25 + Rs * 0.035))) + 0.18 * sat(1.0 - d / max(Rs, 0.1));
            col += vec3(0.7, 0.42, 1.0) * rim * fade * 2.2;
        }
        if (!sky) {
            float gd = length(pos - ImpactPos);
            float ring = exp(-sq((gd - Rs * 1.3) / (0.4 + Rs * 0.05)));
            col += vec3(0.62, 0.2, 1.0) * ring * fade * 3.0 * (0.4 + vnoise(pos * 2.5));
            float near = 1.0 - smoothstep(5.0, 19.0, gd);
            col *= 1.0 - 0.5 * near * sat(A / 8.0) * exp(-A / 220.0);
            float crack = smoothstep(0.82, 0.93, ridged(floor(pos * 8.0) / 8.0 * 0.42));
            col += vec3(0.65, 0.18, 1.0) * crack * near * 3.5 * exp(-A / 70.0);
        }
        col += vec3(0.95, 0.75, 1.0) * inscatter(rd, ImpactPos, sceneT) * exp(-A / 6.0) * 5.0;

        // rolling dust dome, lit from inside
        vec3 dc = ImpactPos + vec3(0.0, min(A * 0.04, 5.0), 0.0);
        float DR = 4.0 + 12.0 * (1.0 - exp(-A / 26.0));
        float density = sat(A / 5.0) * exp(-A / 95.0);
        vec2 h = sphereHit(rd, dc, DR);
        float t0 = max(h.x, 0.0), t1 = min(h.y, sceneT);
        if (density > 0.01 && h.y > 0.0 && t1 > t0) {
            int N = int(Steps);
            float dt = (t1 - t0) / float(N), t = t0 + dt * dither(), tr = 1.0;
            vec3 acc = vec3(0.0);
            for (int i = 0; i < N; i++) {
                vec3 p = rd * t - dc;
                vec3 pn = p / DR;
                float shape = 1.0 - length(vec3(pn.x, pn.y * 1.7, pn.z));
                float n = fbm(p * 0.34 - p / (length(p) + 0.1) * A * 0.035 + vec3(0.0, -A * 0.02, 0.0));
                float dens = sat((shape + (n - 0.55) * 1.7) * 2.2) * density;
                if (dens > 0.001) {
                    vec3 lit = vec3(0.055, 0.03, 0.09) + vec3(0.8, 0.25, 1.3) * exp(-length(p) / (DR * 0.3)) * exp(-A / 34.0) * 2.2
                             + vec3(0.3, 0.1, 0.55) * sq(sat(n * 1.6 - 0.6)) * exp(-A / 80.0);
                    float a = 1.0 - exp(-dens * dt * 0.42);
                    acc += tr * a * lit;
                    tr *= 1.0 - a;
                }
                t += dt;
                if (tr < 0.03) break;
            }
            col = col * tr + acc;
        }
        for (int i = 0; i < 40; i++) {
            float k = float(i);
            vec3 dir = normalize(vec3(hash13(vec3(k, 1.0, 2.0)) - 0.5, hash13(vec3(k, 3.0, 4.0)) * 0.6, hash13(vec3(k, 5.0, 6.0)) - 0.5));
            float speed = 10.0 + 16.0 * hash13(vec3(k, 7.0, 8.0));
            vec3 p = ImpactPos + dir * speed * (1.0 - exp(-A / 22.0)) - vec3(0.0, A * A * 0.0005, 0.0);
            col += mix(vec3(0.5, 0.2, 1.0), vec3(1.0, 0.8, 1.0), hash13(vec3(k))) * spark(rd, sceneT, p, 0.13) * exp(-A / 55.0) * 2.5;
        }
    }
    fragColor = vec4(col, 1.0);
}
"""

ATOMIC = """
uniform vec3 Center;
uniform float Age;       // ticks: 0-200 charge, 200-400 release, 400-500 fade
uniform float Darkness;

float torusGlow(vec3 p, float R, float w) {
    float d = length(vec2(length(p.xz) - R, p.y));
    return exp(-d * d / (w * w));
}

void main() {
    float depth = texture(DepthSampler, uv).r;
    vec3 pos = worldAt(uv, depth);
    vec3 nrm = normalize(cross(dFdx(pos), dFdy(pos)) + vec3(0.0000001));
    bool sky = depth >= 0.99999;
    float sceneT = sky ? 900.0 : length(pos);
    vec3 rd = normalize(pos);
    if (dot(nrm, rd) > 0.0) nrm = -nrm;

    float charge = sat(Age / 180.0);
    float squeeze = smoothstep(166.0, 197.0, Age);
    float a = Age - 200.0;
    float release = step(0.0, a);
    float fadeOut = 1.0 - smoothstep(200.0, 295.0, a);
    vec3 core = Center + vec3(0.0, 7.0, 0.0);
    float coreR = mix(0.4, 3.0, smoothstep(0.0, 165.0, Age)) * (1.0 - 0.83 * squeeze);

    float rise = sat(a / 260.0);
    float grow = 1.0 - exp(-max(a, 0.0) / 30.0);
    float ballR = 2.0 + 15.0 * grow + 4.0 * sat((a - 90.0) / 200.0);
    vec3 ball = Center + vec3(0.0, 3.0 + 6.0 * grow + 20.0 * rise, 0.0);
    float wave = a - 18.0;
    float waveR = 100.0 * (1.0 - exp(-max(wave, 0.0) / 55.0));

    vec2 warp = vec2(0.0);
    if (release < 0.5) warp = lens(core, coreR * 2.6, 0.6 * charge, sceneT);
    else if (wave > 0.0) {
        float b = dot(rd, Center);
        float d = length(Center - rd * max(b, 0.0));
        float R = min(waveR, 60.0);
        vec2 sc = project(Center + vec3(0.0, 2.0, 0.0));
        if (sc.x > -5.0) warp = normalize(uv - sc + vec2(0.00001)) * exp(-sq((d - R) / (2.0 + R * 0.06))) * exp(-wave / 45.0) * 0.04;
    }
    vec3 col = texture(SceneSampler, clamp(uv + warp, vec2(0.001), vec2(0.999))).rgb;

    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, mix(vec3(lum), col, 0.4) * vec3(0.26, 0.27, 0.48), Darkness);

    if (!sky) {
        vec3 light = vec3(0.0);
        if (release < 0.5) {
            light = lightAt(pos, nrm, core, vec3(0.35, 0.65, 1.0), 2.6 * charge * (1.0 + 2.0 * squeeze), 6.0 + 6.0 * charge);
        } else {
            vec3 hot = mix(vec3(1.0, 0.82, 0.95), vec3(0.75, 0.2, 0.85), sat(a / 110.0));
            light = lightAt(pos, nrm, ball, hot, 2.4 * exp(-a / 150.0) * fadeOut, 26.0);
        }
        col = col * (1.0 + light * 2.0) + light * 0.07;

        // ground sigil projected onto the real terrain
        vec3 g = pos - Center;
        float r = length(g.xz), ang = atan(g.z, g.x);
        float near = 1.0 - smoothstep(2.5, 6.0, abs(g.y));
        float show = smoothstep(5.0, 70.0, Age) * (1.0 - step(212.0, Age));
        float rings = exp(-sq((r - 5.0) * 5.0)) + exp(-sq((r - 10.0) * 4.0))
                    + exp(-sq((r - 15.5) * 3.0)) * step(0.35, fract(ang * 18.0 / PI + Time * 0.6))
                    + exp(-sq((r - 12.6) * 2.2)) * step(0.55, hash13(vec3(floor(ang * 26.0 / PI - Time), 2.0, 5.0)))
                    + exp(-sq(sin(ang * 4.0 + Time * 0.7) * r * 0.9)) * step(5.0, r) * (1.0 - step(10.0, r));
        float fill = smoothstep(16.5, 0.0, r) * fbm(vec3(g.x, Time * 0.8, g.z) * 0.6) * 0.35;
        col += vec3(0.3, 0.6, 1.3) * (rings * 1.3 + fill) * near * show * step(r, charge * 22.0);

        if (release > 0.5) {
            float gd = length(g);
            float ring = exp(-sq((gd - waveR) / (0.8 + waveR * 0.03))) * step(0.0, wave) * exp(-wave / 75.0);
            col += vec3(1.0, 0.65, 1.0) * ring * 3.2;
            float crack = smoothstep(0.8, 0.93, ridged(floor(pos * 8.0) / 8.0 * 0.3));
            col += vec3(1.0, 0.3, 0.65) * crack * (1.0 - smoothstep(12.0, 45.0, gd)) * 2.6 * exp(-a / 170.0) * fadeOut;
        }
    }

    if (release < 0.5) {
        col += vec3(0.25, 0.5, 1.0) * inscatter(rd, core, sceneT) * 0.045 * charge * (1.0 + 2.5 * squeeze);
        float boundR = 9.5;
        vec2 h = sphereHit(rd, core, boundR);
        float t0 = max(h.x, 0.0), t1 = min(h.y, sceneT);
        if (h.y > 0.0 && t1 > t0 && Age > 3.0) {
            int N = int(Steps);
            float dt = (t1 - t0) / float(N), t = t0 + dt * dither(), tr = 1.0;
            vec3 acc = vec3(0.0);
            float pull = 1.0 - 0.75 * squeeze;
            for (int i = 0; i < N; i++) {
                vec3 p = rd * t - core;
                float r = length(p) + 0.001;
                float rn = r / max(coreR, 0.2);
                vec3 q = rotY(p, 7.0 / (r + 1.0) + Time * 1.8);
                float n = ridged(q * 0.85 + p / r * (r * 0.8 + Time * 2.5));
                float nucleus = exp(-rn * rn * 2.4);
                float skin = exp(-sq((rn - 1.0) / 0.2)) * smoothstep(0.5, 0.9, n);
                float streams = pow(sat(n * 1.15 - 0.12), 8.0) * smoothstep(9.0, 2.0, r) * exp(-abs(p.y) * 0.55) * charge;
                float tori = torusGlow(rotX(p, 0.5 + Time * 0.9), 4.2 * pull, 0.09)
                           + torusGlow(rotX(rotY(p, Time * 0.7), -1.1), 5.8 * pull, 0.08) * step(60.0, Age)
                           + torusGlow(rotY(rotX(p, 1.57), Time * 1.1), 7.6 * pull, 0.07) * step(110.0, Age);
                float heart = exp(-rn * rn * 22.0);
                float veins = pow(sat(ridged(q * 2.6 - vec3(Time * 1.4)) * 1.2 - 0.15), 7.0) * exp(-sq((rn - 0.75) / 0.3));
                vec3 e = vec3(0.7, 0.85, 1.0) * heart * (0.7 + 3.0 * squeeze)
                       + vec3(0.55, 0.3, 1.0) * veins * (2.6 + 3.0 * squeeze)
                       + vec3(0.06, 0.24, 0.9) * skin * 1.0 + vec3(0.55, 0.3, 1.0) * streams * 3.2
                       + vec3(0.6, 0.85, 1.0) * tori * 2.6;
                acc += tr * e * dt * 0.55;
                tr *= exp(-(nucleus * 5.0 + skin * 0.8) * dt * 0.5);   // dense, dark body
                t += dt;
            }
            col = col * tr + acc;
        }
        for (int i = 0; i < 48; i++) {
            float k = float(i);
            float life = fract(hash13(vec3(k, 9.0, 1.0)) + Time * (0.22 + 0.2 * hash13(vec3(k, 2.0, 2.0))));
            float ang = hash13(vec3(k, 4.0, 4.0)) * 6.283 + life * 5.0;
            float r = (1.0 - life) * (6.0 + 10.0 * hash13(vec3(k, 6.0, 6.0)));
            vec3 p = Center + vec3(cos(ang) * r, mix(0.3, 7.0, life * life), sin(ang) * r);
            col += vec3(0.4, 0.7, 1.0) * spark(rd, sceneT, p, 0.11) * charge * sat(life * 4.0) * 1.8;
        }
    } else {
        float top = ball.y - Center.y + ballR * 1.1;
        vec3 bc = Center + vec3(0.0, top * 0.5, 0.0);
        float boundR = max(ballR * 1.75, top * 0.75);
        vec2 h = sphereHit(rd, bc, boundR);
        float t0 = max(h.x, 0.0), t1 = min(h.y, sceneT);
        col += mix(vec3(1.0, 0.7, 0.95), vec3(0.5, 0.15, 0.9), sat(a / 100.0))
               * inscatter(rd, ball, sceneT) * (0.55 * exp(-a / 40.0) + 0.1 * fadeOut);
        if (h.y > 0.0 && t1 > t0 && fadeOut > 0.001) {
            int N = int(Steps);
            float dt = (t1 - t0) / float(N), t = t0 + dt * dither(), tr = 1.0;
            vec3 acc = vec3(0.0);
            for (int i = 0; i < N; i++) {
                vec3 w = rd * t;
                vec3 q = w - ball;
                float n = fbm(q * (5.2 / ballR) - vec3(0.0, a * 0.035, 0.0) + q / (length(q) + 0.1) * (-a * 0.012));
                float cap = (length(q * vec3(0.82, 1.3, 0.82)) - ballR * 0.86) / ballR;
                float ring = (length(vec2(length(q.xz) - ballR * 0.82, q.y + ballR * 0.2)) - ballR * 0.36) / ballR;
                float y = w.y - Center.y;
                float hgt = max(ball.y - Center.y, 1.0);
                float stemR = 2.2 + 4.5 * exp(-y * 0.45) + 2.5 * smoothstep(0.55, 1.0, y / hgt);
                float stem = (length(w.xz - Center.xz) - stemR) / ballR + step(hgt, y) + step(y, -0.5);
                float sdf = min(min(cap, ring), stem) + (0.5 - n) * 1.55;
                float dens = smoothstep(0.08, -0.18, sdf);
                if (dens > 0.001) {
                    float heat = sat(n * 2.3 - 0.62 - length(q) / ballR * 0.38 - a / 560.0 + 0.55 * exp(-a / 22.0));
                    // smoke keeps soft sky light on top so it reads as volume, not a silhouette
                    float skyLit = sat(q.y / ballR * 0.75 + 0.45);
                    vec3 smoke = mix(vec3(0.075, 0.05, 0.12), vec3(0.42, 0.34, 0.52), sq(skyLit)) * (0.35 + 1.5 * smoothstep(0.34, 0.68, fbm(q * (11.0 / ballR) - vec3(0.0, a * 0.05, 0.0))));
                    vec3 e = mix(smoke, vec3(0.55, 0.09, 0.95), smoothstep(0.02, 0.28, heat));
                    e = mix(e, vec3(1.35, 0.22, 0.85), smoothstep(0.28, 0.6, heat));
                    e = mix(e, vec3(1.9, 1.35, 1.75), smoothstep(0.68, 1.0, heat));
                    float al = (1.0 - exp(-dens * dt * 0.75)) * fadeOut;
                    acc += tr * al * e;
                    tr *= 1.0 - al;
                }
                t += dt;
                if (tr < 0.025) break;
            }
            col = col * tr + acc;
        }
        float b = dot(rd, Center);
        if (wave > 0.0 && b > 0.0) {
            float R = min(waveR, 58.0);
            float d = length(Center - rd * b);
            if (b - R < sceneT) col += vec3(0.75, 0.55, 1.0) * exp(-sq((d - R) / (0.6 + R * 0.025))) * exp(-wave / 34.0) * 1.6;
        }
    }
    fragColor = vec4(col, 1.0);
}
"""

BLADE = """
uniform vec3 Center;   // Marble origin at ground level, camera-relative
uniform float Age;     // ticks, 0..600

float hash21(vec2 p) { return hash13(vec3(p, 17.0)); }
float cracks(vec2 p) {
    // distance to the nearest Voronoi edge: dry, split earth
    vec2 i = floor(p), f = fract(p);
    float first = 9.0, second = 9.0;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 o = vec2(float(x), float(y));
        float d = length(o + vec2(hash21(i + o), hash21(i + o + 31.7)) - f);
        if (d < first) { second = first; first = d; } else if (d < second) second = d;
    }
    return 1.0 - smoothstep(0.0, 0.09, second - first);
}
vec3 earth(vec2 w, float footprint) {
    float big = fbm(vec3(w * 0.045, 0.0)), fine = vnoise(vec3(w * 1.7, 3.0));
    vec3 c = mix(vec3(0.17, 0.075, 0.042), vec3(0.42, 0.22, 0.11), big) * (0.82 + 0.36 * fine);
    float near = 1.0 - smoothstep(0.04, 0.3, footprint);
    c *= 1.0 - 0.42 * cracks(w * 0.95 + 0.35 * vec2(fine)) * near;
    return c;
}
vec3 sky(vec3 rd) {
    float h = sat(rd.y);
    vec3 c = mix(vec3(0.93, 0.50, 0.19), vec3(0.62, 0.17, 0.05), smoothstep(0.0, 0.22, h));
    c = mix(c, vec3(0.19, 0.035, 0.025), smoothstep(0.18, 0.75, h));
    // long dust-laden cloud banks streaming sideways
    vec2 p = rd.xz / (abs(rd.y) + 0.16);
    float bank = fbm(vec3(p * vec2(0.55, 1.5) + vec2(Time * 0.035, 0.0), 1.0));
    float wisp = fbm(vec3(p * vec2(1.6, 4.5) + vec2(Time * 0.09, 4.0), 7.0));
    float body = smoothstep(0.46, 0.72, bank * 0.75 + wisp * 0.35);
    c = mix(c, c * vec3(0.38, 0.27, 0.27), body * 0.85 * smoothstep(0.02, 0.12, h));
    c += vec3(0.30, 0.13, 0.03) * smoothstep(0.36, 0.5, bank) * (1.0 - body) * (1.0 - h);
    // low sun behind the haze (kept below white)
    vec3 sun = normalize(vec3(-0.47, 0.16, -0.87));
    float s = max(dot(rd, sun), 0.0);
    c += vec3(0.42, 0.24, 0.08) * pow(s, 28.0) + vec3(0.2, 0.08, 0.02) * pow(s, 5.0);
    return min(c, vec3(0.98, 0.78, 0.5));
}
float gearShape(vec2 q, float R, float teeth, float spin, float soft) {
    float r = length(q), a = atan(q.y, q.x) + spin;
    float tooth = smoothstep(-0.25, 0.25, cos(a * teeth));
    float ring = max(r - R * (0.93 + 0.11 * tooth), R * 0.74 - r);
    float inner = abs(r - R * 0.55) - R * 0.035;
    float spoke = max(abs(sin(a * 3.0)) * r - R * 0.05, r - R * 0.76);
    float hub = max(r - R * 0.19, R * 0.07 - r);
    float d = min(min(ring, inner), min(spoke, hub));
    return 1.0 - smoothstep(-soft, soft, d);
}
// Five colossal gears standing in the haze at real world distances (parallax and depth).
void gears(inout vec3 col, vec3 rd, float maxT, float reveal) {
    for (int i = 0; i < 5; i++) {
        float k = float(i);
        float bearing = k * 1.2566 + 0.55 + 0.2 * sin(k * 4.7);
        float dist = 150.0 + 45.0 * fract(k * 0.618);
        vec3 n = vec3(cos(bearing), 0.0, sin(bearing));
        vec3 g = Center + n * dist + vec3(0.0, 26.0 + 34.0 * fract(k * 0.77 + 0.2), 0.0);
        float facing = dot(rd, n);
        if (facing < 0.15) continue;
        float t = dot(g, n) / facing;
        if (t <= 0.0 || t >= maxT) continue;
        vec3 q = rd * t - g;
        float R = 24.0 + 22.0 * fract(k * 0.41 + 0.3);
        float u = dot(q, vec3(-n.z, 0.0, n.x));
        float lean = 0.25 * sin(k * 2.3);
        vec2 p = vec2(cos(lean) * u - sin(lean) * q.y, sin(lean) * u + cos(lean) * q.y);
        if (length(p) > R * 1.1) continue;
        float spin = Time * (mod(k, 2.0) < 1.0 ? 0.11 : -0.08) * (30.0 / R);
        float a = gearShape(p, R, floor(R * 0.55), spin, t * 0.0022) * reveal;
        float haze = sat((dist - 110.0) / 150.0);
        vec3 metal = mix(vec3(0.13, 0.05, 0.03), vec3(0.5, 0.2, 0.08), 0.25 + haze * 0.6);
        metal += vec3(0.25, 0.1, 0.02) * gearShape(p + vec2(0.7, -0.9), R, floor(R * 0.55), spin, t * 0.004) * 0.25;
        col = mix(col, metal, a * (0.93 - 0.3 * haze));
    }
}
// One planted sword seen in the plane facing the ray; returns coverage.
float swordShape(float lat, float y, float H, float w, float px) {
    float guard = H * 0.72;
    float blade = max(abs(lat) - max(w * min(1.0, 0.25 + y / (H * 0.3)), px * 0.55), max(-y, y - guard));
    float cross_ = max(abs(lat) - w * 3.6, abs(y - guard) - max(w * 0.45, px * 0.5));
    float grip = max(abs(lat) - max(w * 0.45, px * 0.4), max(guard - y, y - H));
    float pommel = length(vec2(lat, y - H)) - w * 0.95;
    float d = min(min(blade, cross_), min(grip, pommel));
    return 1.0 - smoothstep(-px * 0.6, px * 0.6, d);
}
// Endless field: a 2D grid walk along the ray, one hashed sword per cell (no geometry, no entities).
float swordField(vec3 rd, float maxT, out float hitT) {
    hitT = maxT;
    float hl = length(rd.xz);
    if (hl < 0.05) return 0.0;
    vec2 dir = rd.xz / hl + vec2(0.00001);
    float cell = 5.0;
    vec2 origin = -Center.xz;
    vec2 ic = floor(origin / cell);
    vec2 stp = sign(dir);
    vec2 delta = abs(cell / dir);
    vec2 next = ((ic + max(stp, 0.0)) * cell - origin) / dir;
    float alpha = 0.0;
    for (int i = 0; i < 64; i++) {
        vec2 sp = (ic + 0.15 + 0.7 * vec2(hash21(ic), hash21(ic + 7.3))) * cell;
        float ring = length(sp);
        if (ring > 56.0 || (ring > 30.0 && hash21(ic + 3.1) < 0.25)) {
            float s = dot(sp - origin, dir);
            if (s > 2.0) {
                float t = s / hl;
                if (t > maxT) break;
                float y = rd.y * t - Center.y;
                float H = 1.7 + 2.6 * hash21(ic + 11.0) * hash21(ic + 5.0) + step(0.97, hash21(ic + 13.0)) * 5.0;
                if (y > -0.2 && y < H + 0.3) {
                    float lean = (hash21(ic + 19.0) - 0.5) * 0.75;
                    float lat = dot(origin + dir * s - sp, vec2(-dir.y, dir.x)) - lean * y;
                    float a = swordShape(lat, y, H, 0.085 + 0.05 * hash21(ic + 23.0), t * 0.0017);
                    if (a > 0.01) {
                        if (alpha < 0.01) hitT = t;
                        alpha += (1.0 - alpha) * a;
                        if (alpha > 0.95) break;
                    }
                }
            }
        }
        if (next.x < next.y) { next.x += delta.x; ic.x += stp.x; }
        else { next.y += delta.y; ic.y += stp.y; }
    }
    return alpha;
}

void main() {
    float depth = texture(DepthSampler, uv).r;
    vec3 pos = worldAt(uv, depth);
    vec3 nrm = normalize(cross(dFdx(pos), dFdy(pos)) + vec3(0.0000001));
    bool isSky = depth >= 0.99999;
    float sceneT = isSky ? 900.0 : length(pos);
    vec3 rd = normalize(pos);
    if (dot(nrm, rd) > 0.0) nrm = -nrm;

    // The world is rewritten outward from the caster, and folds back at the end.
    float open = sat((Age - 6.0) / 110.0), shut = sat((Age - 556.0) / 40.0);
    float radius = 130.0 * open * open * (3.0 - 2.0 * open) * (1.0 - shut * shut * (3.0 - 2.0 * shut));
    float skyMix = smoothstep(0.0, 1.0, sat(radius / 85.0 * 1.35 - max(rd.y, 0.0) * 0.55));
    vec2 rel = pos.xz - Center.xz;
    float horiz = isSky ? 900.0 : length(rel);
    float inside = 1.0 - smoothstep(radius - 4.0, radius, horiz);
    bool beyond = isSky || horiz > 84.0;

    vec2 haze = vec2(vnoise(vec3(uv * vec2(40.0 * Aspect, 26.0), Time * 2.2)) - 0.5,
                     vnoise(vec3(uv * vec2(34.0 * Aspect, 30.0), Time * 1.9 + 9.0)) - 0.5);
    float heat = smoothstep(10.0, 80.0, Age) * (1.0 - shut) * sat((sceneT - 16.0) / 40.0) * (1.0 - sat(abs(rd.y) * 5.0));
    vec3 original = texture(SceneSampler, clamp(uv + haze * 0.0035 * heat, vec2(0.001), vec2(0.999))).rgb;

    vec3 world;
    float blend;
    float solidT = sceneT;
    vec3 horizonTint = vec3(0.80, 0.37, 0.13);
    if (beyond) {
        // another dimension: plain, gears and sky computed per pixel
        float groundT = rd.y < -0.0005 ? Center.y / rd.y : 900.0;
        if (groundT > 0.0 && groundT < 600.0) {
            vec2 w = rd.xz * groundT - Center.xz;
            world = earth(w, groundT * 0.0018 / max(-rd.y, 0.02));
            world = mix(world, horizonTint, 1.0 - exp(-groundT / 190.0));
            solidT = groundT;
        } else {
            world = sky(rd);
            solidT = 600.0;
        }
        gears(world, rd, solidT, smoothstep(40.0, 130.0, Age) * (1.0 - shut));
        blend = skyMix;
    } else {
        // real terrain becomes scorched, barren ground; structures are re-lit by the red sky
        float lum = dot(original, vec3(0.299, 0.587, 0.114));
        if (nrm.y > 0.7 && abs(pos.y - Center.y) < 3.5) {
            world = earth(rel, sceneT * 0.0018 / max(-rd.y, 0.08)) * (0.5 + 1.1 * lum);
        } else {
            world = vec3(lum) * vec3(1.05, 0.56, 0.32) * 0.95 + original * 0.06;
        }
        world = mix(world, horizonTint, 1.0 - exp(-sceneT / 210.0));
        blend = inside;
    }

    float bladeT;
    float sword = swordField(rd, solidT, bladeT);
    if (sword > 0.0) {
        float fog = 1.0 - exp(-bladeT / 170.0);
        float glint = pow(vnoise(vec3((rd * bladeT) * 2.3)), 8.0);
        vec3 steel = mix(vec3(0.065, 0.028, 0.022), horizonTint * 0.85, fog) + vec3(0.9, 0.55, 0.25) * glint * (1.0 - fog);
        float rise = smoothstep(50.0, 140.0, Age) * (1.0 - shut);
        world = mix(world, steel, sword * rise * (beyond ? 1.0 : inside));
    }
    vec3 col = mix(original, world, blend);

    // wind-borne dust hugging the ground
    float low = exp(-abs(rd.y) * 9.0);
    float dust = fbm(vec3(rd.x * 6.0 - Time * 0.22, rd.y * 20.0, rd.z * 6.0 - Time * 0.05));
    col = mix(col, vec3(0.72, 0.33, 0.12), low * smoothstep(0.42, 0.78, dust) * 0.38 * blend * sat((solidT - 14.0) / 50.0));

    // the edge of the transforming world
    float edge = (1.0 - smoothstep(96.0, 124.0, Age)) * step(6.0, Age) + smoothstep(554.0, 562.0, Age) * (1.0 - smoothstep(590.0, 600.0, Age));
    if (edge > 0.001 && !isSky) {
        float band = exp(-sq((horiz - radius) / 0.55)) + 0.3 * exp(-sq((horiz - radius + 2.6) / 2.0));
        col += vec3(0.85, 0.36, 0.06) * band * edge * (0.6 + 0.7 * vnoise(pos * 3.0 + vec3(Time * 4.0)));
    }

    // embers on the wind
    float alive = smoothstep(30.0, 90.0, Age) * (1.0 - shut);
    for (int i = 0; i < 80; i++) {
        float k = float(i);
        float life = fract(hash13(vec3(k, 1.0, 1.0)) + Time * (0.045 + 0.08 * hash13(vec3(k, 2.0, 2.0))));
        float ang = hash13(vec3(k, 3.0, 3.0)) * 6.283;
        float r = 3.0 + 30.0 * sqrt(hash13(vec3(k, 4.0, 4.0)));
        vec3 p = Center + vec3(cos(ang) * r + life * 7.0, life * 10.0, sin(ang) * r + sin(Time * 0.8 + k) * 0.7);
        col += vec3(1.0, 0.45, 0.08) * spark(rd, sceneT, p, 0.06) * alive * sat(life * 6.0) * (1.0 - life) * 1.8;
    }
    fragColor = vec4(min(col, vec3(1.0)), 1.0);
}
"""

DOWN = """#version 150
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
"""

UP = """#version 150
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
"""

FINAL = """#version 150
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
"""


def write(name, source):
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{name}.fsh").write_text(source)
    samplers, uniforms = [], []
    for kind, uname in re.findall(r"^\s*uniform (\w+) (\w+);", source.replace("; ", ";\n"), re.M):
        if kind == "sampler2D":
            samplers.append({"name": uname})
        else:
            n = {"float": 1, "vec2": 2, "vec3": 3, "vec4": 4, "mat4": 16}[kind]
            values = [1.0 if i % 5 == 0 else 0.0 for i in range(16)] if n == 16 else [0.0] * n
            uniforms.append({"name": uname, "type": "matrix4x4" if n == 16 else "float", "count": n, "values": values})
    (OUT / f"{name}.json").write_text(json.dumps({"vertex": "mini_chaos:vfx_fullscreen", "fragment": f"mini_chaos:{name}",
        "attributes": ["Position"], "samplers": samplers, "uniforms": uniforms}, indent=2) + "\n")


(OUT / "vfx_fullscreen.vsh").write_text(VERTEX)
for name, body in (("vfx_hollow", HOLLOW), ("vfx_atomic", ATOMIC), ("vfx_blade", BLADE)):
    write(name, "#version 150\n" + COMMON + body)
write("vfx_down", DOWN)
write("vfx_up", UP)
write("vfx_final", FINAL)
print("ok", sorted(p.name for p in OUT.glob("vfx_*")))
