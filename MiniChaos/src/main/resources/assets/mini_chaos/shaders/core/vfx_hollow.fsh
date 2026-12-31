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

    if (Converge > 0.001 && sphereHit(rd, (BluePos + RedPos) * 0.5, length(BluePos - RedPos) * 0.5 + 2.6).y > 0.0) {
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
    bool motes = (BlueI > 0.01 && sphereHit(rd, BluePos, BlueR * 5.7 + 1.0).y > 0.0)
              || (RedI > 0.01 && sphereHit(rd, RedPos, RedR * 5.7 + 1.0).y > 0.0)
              || (Trail > 0.05 && raySegment(rd, sceneT, PurplePos - FlightDir * 11.5, PurplePos) < PurpleR * 2.0 + 2.5);
    for (int i = 0; motes && i < 26; i++) {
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
        bool nearStreams = sphereHit(rd, PurplePos, reach + 2.0).y > 0.0;
        for (int arm = 0; nearStreams && arm < 2; arm++) {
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
        bool embersNear = sphereHit(rd, ImpactPos, 28.0).y > 0.0;
        for (int i = 0; embersNear && i < 40; i++) {
            float k = float(i);
            vec3 dir = normalize(vec3(hash13(vec3(k, 1.0, 2.0)) - 0.5, hash13(vec3(k, 3.0, 4.0)) * 0.6, hash13(vec3(k, 5.0, 6.0)) - 0.5));
            float speed = 10.0 + 16.0 * hash13(vec3(k, 7.0, 8.0));
            vec3 p = ImpactPos + dir * speed * (1.0 - exp(-A / 22.0)) - vec3(0.0, A * A * 0.0005, 0.0);
            col += mix(vec3(0.5, 0.2, 1.0), vec3(1.0, 0.8, 1.0), hash13(vec3(k))) * spark(rd, sceneT, p, 0.13) * exp(-A / 55.0) * 2.5;
        }
    }
    fragColor = vec4(col, 1.0);
}
