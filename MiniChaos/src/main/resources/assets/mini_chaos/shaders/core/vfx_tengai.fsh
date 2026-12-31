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

uniform vec3 Meteor;     // camera-relative centre
uniform float MeteorR;
uniform vec3 TrailDir;   // from the meteor back along its path
uniform vec3 Target;     // impact point
uniform float Age;       // ticks
uniform float Reveal;    // 0..1
uniform float ImpactAge; // ticks since impact, -1 before
uniform float Darkness;

float rockRadius(vec3 n) {
    return MeteorR * (1.0 + 0.30 * (fbm(n * 1.9 + 3.0) - 0.5) + 0.11 * (ridged(n * 4.3) - 0.55) + 0.035 * (vnoise(n * 14.0) - 0.5));
}
float rockSdf(vec3 p) {
    vec3 q = rotY(p, Age * 0.004);
    return (length(q) - rockRadius(normalize(q))) * 0.75;
}
vec3 rockShade(vec3 p, vec3 rd) {
    vec2 e = vec2(0.22, -0.22);
    vec3 n = normalize(e.xyy * rockSdf(p + e.xyy) + e.yyx * rockSdf(p + e.yyx) + e.yxy * rockSdf(p + e.yxy) + e.xxx * rockSdf(p + e.xxx));
    vec3 q = rotY(p, Age * 0.004) / MeteorR;
    float grain = fbm(q * 9.0);
    vec3 rock = mix(vec3(0.045, 0.03, 0.028), vec3(0.17, 0.11, 0.085), grain) * (0.7 + 0.6 * vnoise(q * 31.0));
    // branching fissures of internal heat
    vec3 warp = vec3(vnoise(q * 3.0), vnoise(q * 3.0 + 5.0), vnoise(q * 3.0 + 9.0));
    float wide = 1.0 - abs(vnoise(q * 3.4 + warp * 1.3) * 2.0 - 1.0);
    float fine = 1.0 - abs(vnoise(q * 9.0 + warp * 2.0) * 2.0 - 1.0);
    float crack = pow(wide, 16.0) + 0.55 * pow(fine, 22.0) * smoothstep(0.35, 0.75, grain);
    float leading = sat(dot(n, -TrailDir));
    float heat = sat((Age - 130.0) / 110.0);
    float key = max(dot(n, normalize(vec3(-0.5, 0.75, -0.35))), 0.0);
    vec3 col = rock * (0.35 + 1.1 * key) + rock * vec3(2.6, 0.9, 0.3) * leading * (0.3 + 1.6 * heat);
    float flicker = 0.8 + 0.2 * vnoise(q * 6.0 + vec3(Time * 2.0));
    col += mix(vec3(1.6, 0.18, 0.02), vec3(3.0, 1.35, 0.25), sat(crack - 0.35)) * crack * flicker * (0.9 + 0.8 * heat + leading);
    col += vec3(1.6, 0.45, 0.05) * pow(1.0 - abs(dot(n, rd)), 3.0) * (0.25 + heat);
    return col;
}

void main() {
    float depth = texture(DepthSampler, uv).r;
    vec3 pos = worldAt(uv, depth);
    vec3 nrm = normalize(cross(dFdx(pos), dFdy(pos)) + vec3(0.0000001));
    bool isSky = depth >= 0.99999;
    float sceneT = isSky ? 900.0 : length(pos);
    vec3 rd = normalize(pos);
    if (dot(nrm, rd) > 0.0) nrm = -nrm;

    float falling = sat((Age - 130.0) / 130.0);
    bool meteorAlive = Reveal > 0.001 && ImpactAge < 4.0;

    // heat shimmer around the falling mass
    vec2 warp = vec2(0.0);
    if (meteorAlive && falling > 0.0) {
        warp = (vec2(vnoise(vec3(uv * 34.0, Time * 5.0)), vnoise(vec3(uv * 31.0 + 7.0, Time * 4.3))) - 0.5) * 0.012
             * exp(-sq(length(cross(rd, Meteor)) / (MeteorR * 2.3))) * falling;
    }
    if (ImpactAge >= 0.0) {
        float Rs = 110.0 * (1.0 - exp(-ImpactAge / 35.0));
        float b = dot(rd, Target);
        float d = length(Target - rd * max(b, 0.0));
        vec2 sc = project(Target);
        if (sc.x > -5.0) warp += normalize(uv - sc + vec2(0.00001)) * exp(-sq((d - Rs) / (2.0 + Rs * 0.07))) * exp(-ImpactAge / 40.0) * 0.045;
    }
    vec3 col = texture(SceneSampler, clamp(uv + warp, vec2(0.001), vec2(0.999))).rgb;

    // --- 1: the sky turns on the world ---
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, mix(vec3(lum), col, 0.45) * vec3(0.40, 0.24, 0.21), Darkness);
    if (isSky) {
        vec3 eye = normalize(Target + vec3(0.0, 150.0, 0.0));
        vec2 p = rd.xz / (abs(rd.y) + 0.2) - eye.xz / (abs(eye.y) + 0.2);
        float rr = length(p);
        float a = atan(p.y, p.x) + 1.6 / (rr + 0.35) + Age * 0.006;
        float cloud = fbm(vec3(cos(a) * rr * 1.7, sin(a) * rr * 1.7, Age * 0.004));
        vec3 storm = mix(vec3(0.035, 0.018, 0.022), vec3(0.30, 0.10, 0.055), smoothstep(0.42, 0.78, cloud));
        storm += vec3(0.85, 0.30, 0.06) * exp(-sq((rr - 0.55) * 2.6)) * cloud * (0.3 + 0.7 * Reveal);
        col = mix(col, storm, Darkness);
    }

    // --- terrain lit by the approaching fire, with the shadow of what is coming ---
    if (!isSky) {
        float close = 0.35 + 0.65 * falling * falling;
        if (meteorAlive) {
            vec3 light = lightAt(pos, nrm, Meteor, vec3(1.0, 0.36, 0.08), 3.2 * Reveal * close, 75.0);
            col = col * (1.0 + light * 2.0) + light * 0.06;
        }
        vec2 g = pos.xz - Target.xz;
        float gd = length(g);
        if (ImpactAge < 0.0) {
            col *= 1.0 - 0.5 * falling * (1.0 - smoothstep(MeteorR * 0.6, MeteorR * 2.0, gd));
            col += vec3(1.0, 0.28, 0.03) * exp(-sq((gd - 34.0) / 0.45)) * smoothstep(70.0, 130.0, Age) * 0.7
                   * (0.6 + 0.4 * sin(Age * 0.35));
        }
    }

    // --- 2 and 3: the meteor, its fire envelope and smoke wake ---
    if (meteorAlive) {
        float hitT = 1e9;
        vec3 rock = vec3(0.0);
        vec2 b = sphereHit(rd, Meteor, MeteorR * 1.28);
        if (b.y > 0.0) {
            float t = max(b.x, 0.0);
            for (int i = 0; i < 56; i++) {
                float d = rockSdf(rd * t - Meteor);
                if (d < 0.0015 * t) { hitT = t; break; }
                t += max(d, 0.05);
                if (t > b.y) break;
            }
            if (hitT < sceneT) rock = rockShade(rd * hitT - Meteor, rd);
        }
        float appear = smoothstep(0.0, 1.0, Reveal * 1.5 - 0.5 * fbm(rd * 9.0));
        if (hitT < sceneT) col = mix(col, rock, appear);

        float len = MeteorR * (1.5 + 6.0 * falling);
        vec3 tail = Meteor + TrailDir * len;
        vec3 mid = Meteor + TrailDir * len * 0.45;
        vec2 h = sphereHit(rd, mid, len * 0.62 + MeteorR * 1.4);
        float t0 = max(h.x, 0.0), t1 = min(h.y, min(sceneT, hitT));
        if (h.y > 0.0 && t1 > t0) {
            int N = int(Steps);
            float dt = (t1 - t0) / float(N), t = t0 + dt * dither(), tr = 1.0;
            vec3 acc = vec3(0.0);
            for (int i = 0; i < N; i++) {
                vec3 p = rd * t - Meteor;
                float s = clamp(dot(p, TrailDir), -MeteorR * 1.35, len);
                float radial = length(p - TrailDir * s);
                float u = sat(s / len);
                float width = MeteorR * (1.22 + 0.5 * u * falling);
                if (radial < width * 1.5) {
                    float n = fbm((p - TrailDir * Age * 1.5) * 0.11);
                    float d = sat((width * (0.72 + 0.85 * n) - radial) / (MeteorR * 0.45));
                    float outside = smoothstep(MeteorR * 0.93, MeteorR * 1.2, length(p));
                    d *= outside * (1.0 - u * u) * Reveal;
                    // thin the flames on the camera side so the rock and its fissures stay readable
                    d *= 1.0 - 0.82 * sat(dot(normalize(p), -rd) * 1.6) * (1.0 - sat((s - MeteorR * 0.3) / MeteorR));
                    if (d > 0.001) {
                        float fire = sat((1.0 - u * 2.1) * (0.25 + 0.75 * falling) + (n - 0.55) * 1.8);
                        vec3 smoke = vec3(0.055, 0.035, 0.032) + vec3(0.22, 0.07, 0.02) * (1.0 - u);
                        vec3 flame = mix(vec3(1.1, 0.16, 0.01), vec3(2.6, 1.05, 0.18), sat(fire * 1.6 - 0.6));
                        vec3 e = mix(smoke, flame, smoothstep(0.08, 0.6, fire));
                        float al = (1.0 - exp(-d * dt * mix(0.10, 0.055, fire))) * appear;
                        acc += tr * al * e;
                        tr *= 1.0 - al;
                    }
                }
                t += dt;
                if (tr < 0.04) break;
            }
            col = col * tr + acc;
        }
        if (falling > 0.05 && sphereHit(rd, Meteor + TrailDir * MeteorR * 2.5, MeteorR * 4.5).y > 0.0) {
            for (int i = 0; i < 28; i++) {
                float k = float(i);
                float life = fract(hash13(vec3(k, 8.0, 1.0)) + Time * (0.35 + 0.3 * hash13(vec3(k, 8.0, 2.0))));
                vec3 dir = normalize(vec3(hash13(vec3(k, 8.0, 3.0)), hash13(vec3(k, 8.0, 4.0)), hash13(vec3(k, 8.0, 5.0))) - 0.5);
                vec3 p = Meteor + dir * MeteorR * (1.05 + life * 0.9) + TrailDir * MeteorR * life * 4.0;
                col += vec3(1.0, 0.42, 0.06) * spark(rd, min(sceneT, hitT), p, 0.45 * (1.0 - life) + 0.12) * falling * appear * 1.6;
            }
        }
        col += vec3(1.0, 0.33, 0.05) * inscatter(rd, Meteor, sceneT) * 0.55 * Reveal * (0.3 + falling);
    }

    // --- 4 and 5: impact, shockwave, fire dome, dust, debris, aftermath ---
    if (ImpactAge >= 0.0) {
        float A = ImpactAge;
        float Rs = 110.0 * (1.0 - exp(-A / 35.0));
        if (!isSky) {
            float gd = length(pos - Target);
            float ring = exp(-sq((gd - Rs) / (1.0 + Rs * 0.04)));
            col += vec3(1.5, 0.6, 0.14) * ring * exp(-A / 45.0) * (0.6 + 0.8 * vnoise(pos * 1.3));
            float near = 1.0 - smoothstep(16.0, 46.0, gd);
            col *= 1.0 - 0.6 * near * sat(A / 6.0);
            float crack = smoothstep(0.8, 0.93, ridged(floor(pos * 8.0) / 8.0 * 0.3));
            col += vec3(1.8, 0.42, 0.03) * crack * near * exp(-A / 120.0) * 1.8;   // residual heat
        }
        float b = dot(rd, Target);
        if (b > 0.0) {
            float R = min(Rs, 80.0);
            float d = length(Target - rd * b);
            if (b - R < sceneT) col += vec3(1.0, 0.62, 0.3) * exp(-sq((d - R) / (0.8 + R * 0.025))) * exp(-A / 18.0) * 0.9;
        }

        // fire that cools into a rolling dust dome and a rising column
        float grow = 1.0 - exp(-A / 16.0);
        float DR = 14.0 + 38.0 * grow + A * 0.07;
        float colH = 12.0 + 40.0 * (1.0 - exp(-A / 50.0));
        vec3 bc = Target + vec3(0.0, colH * 0.35, 0.0);
        vec2 h = sphereHit(rd, bc, max(DR, colH * 0.8) + 6.0);
        float t0 = max(h.x, 0.0), t1 = min(h.y, sceneT);
        float fade = 1.0 - smoothstep(100.0, 170.0, A);
        if (h.y > 0.0 && t1 > t0 && fade > 0.001) {
            int N = int(Steps);
            float dt = (t1 - t0) / float(N), t = t0 + dt * dither(), tr = 1.0;
            vec3 acc = vec3(0.0);
            for (int i = 0; i < N; i++) {
                vec3 p = rd * t - Target;
                float n = fbm(p * 0.11 - p / (length(p) + 1.0) * A * 0.05 - vec3(0.0, A * 0.015, 0.0));
                float fine = vnoise(p * 0.42 - vec3(0.0, A * 0.09, 0.0));
                float dome = 1.0 - length(vec3(p.x, p.y * 2.3, p.z)) / DR;
                float stem = 1.0 - length(p.xz) / (7.0 + 9.0 * smoothstep(0.55, 1.0, p.y / colH));
                stem *= step(p.y, colH) * step(-1.0, p.y);
                float shape = max(dome, stem);
                float d = sat((shape + (n - 0.52) * 1.5 + (fine - 0.5) * 0.45) * 2.4) * fade * sat(A / 3.0);
                if (d > 0.001) {
                    float heat = sat(n * 2.0 - 0.45 + 1.1 * exp(-A / 20.0) - length(p) / DR * 0.55 - A / 190.0);
                    vec3 dust = mix(vec3(0.075, 0.05, 0.04), vec3(0.36, 0.25, 0.18), sat(p.y / 22.0 + n - 0.4));
                    vec3 e = mix(dust, vec3(1.25, 0.22, 0.02), smoothstep(0.12, 0.45, heat));
                    e = mix(e, vec3(2.4, 1.1, 0.25), smoothstep(0.55, 0.9, heat));
                    float al = 1.0 - exp(-d * dt * 0.16);
                    acc += tr * al * e;
                    tr *= 1.0 - al;
                }
                t += dt;
                if (tr < 0.035) break;
            }
            col = col * tr + acc;
        }
        // thrown rock
        float bestT = sceneT, glowEdge = 0.0;
        bool struck = false;
        bool debrisNear = A < 85.0 && sphereHit(rd, Target + vec3(0.0, 15.0, 0.0), 1.45 * A + 30.0).y > 0.0;
        for (int i = 0; debrisNear && i < 56; i++) {
            float k = float(i);
            float ang = hash13(vec3(k, 1.0, 5.0)) * 6.283;
            float out_ = 0.35 + 1.05 * hash13(vec3(k, 2.0, 5.0));
            float up = 0.5 + 1.25 * hash13(vec3(k, 3.0, 5.0));
            vec3 p = Target + vec3(cos(ang) * out_ * A, up * A - 0.022 * A * A, sin(ang) * out_ * A);
            if (p.y < Target.y - 1.0) continue;
            float size = 0.35 + 1.5 * sq(hash13(vec3(k, 4.0, 5.0)));
            vec2 hit = sphereHit(rd, p, size * (0.8 + 0.4 * vnoise(rd * 90.0 + k)));
            if (hit.x > 0.0 && hit.x < bestT) {
                bestT = hit.x;
                struck = true;
                vec3 n = normalize(rd * hit.x - p);
                glowEdge = sat(-n.y) + 0.4 * pow(vnoise(n * 4.0 + k), 3.0);
            }
        }
        if (struck) col = vec3(0.06, 0.04, 0.035) + vec3(1.8, 0.5, 0.06) * glowEdge * exp(-A / 55.0);
        col += vec3(1.0, 0.55, 0.22) * inscatter(rd, Target + vec3(0.0, 8.0, 0.0), sceneT) * exp(-A / 9.0) * 1.6;
    }
    fragColor = vec4(col, 1.0);
}
