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
uniform vec3 Caster;     // feet of the caster
uniform vec3 Forward;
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
            light = lightAt(pos, nrm, ball, hot, 2.4 * exp(-a / 150.0) * fadeOut, 26.0)
                  + lightAt(pos, nrm, Caster + vec3(0.0, 2.5, 0.0) + Forward * 6.0, vec3(0.7, 0.62, 1.0), 5.5 * exp(-a / 12.0), 34.0);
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

    // cosmic streams spiral into the raised blade while it charges
    vec3 tip = Caster + vec3(0.0, 2.7, 0.0) + Forward * 0.5;
    if (release < 0.5 && Age > 20.0 && sphereHit(rd, tip, 9.0).y > 0.0) {
        for (int r = 0; r < 5; r++) {
            float g = 0.0, k = float(r);
            vec3 prev = tip;
            for (int i = 1; i <= 10; i++) {
                float s = float(i) / 10.0;
                float ang = s * 3.6 + k * 1.2566 + Time * 2.6;
                float rad = s * 7.0 * (1.0 - 0.6 * squeeze);
                vec3 p = tip + vec3(cos(ang) * rad, sin(s * 3.0 + k * 2.0) * s * 3.2, sin(ang) * rad);
                float d = raySegment(rd, sceneT, prev, p);
                float flow = pow(fract(s * 1.6 + Time * 1.7 + k * 0.37), 3.0);
                g = max(g, (exp(-d * 34.0) + 0.2 * exp(-d * 8.0)) * (1.0 - s) * (0.35 + flow * 1.6));
                prev = p;
            }
            col += mix(vec3(0.35, 0.55, 1.4), vec3(0.95, 0.5, 1.5), k / 4.0) * g * smoothstep(20.0, 90.0, Age);
        }
    }
    // the slash itself: a vast tilted crescent tearing forward out of the swing
    if (a >= 0.0 && a < 34.0) {
        vec3 side = normalize(cross(Forward, vec3(0.0, 1.0, 0.0)));
        vec3 lift = normalize(vec3(0.0, 1.0, 0.0) * 0.78 + side * 0.62);
        vec3 n = normalize(cross(Forward, lift));
        float facing = dot(rd, n);
        if (abs(facing) > 0.015) {
            vec3 origin = Caster + vec3(0.0, 1.6, 0.0) - Forward * 3.0 + Forward * a * 0.55;
            float t = dot(origin, n) / facing;
            if (t > 0.0 && t < sceneT + 1.5) {
                vec3 q = rd * t - origin;
                float x = dot(q, Forward), y = dot(q, lift);
                float r = length(vec2(x, y)), ang = atan(y, x);
                float R = 5.0 + 22.0 * (1.0 - exp(-a / 9.0));
                float taper = sat(1.0 - abs(ang) / 1.9);
                float inner = r - R;
                float body = exp(-sq(inner / (0.22 + 2.6 * taper * step(inner, 0.0) + 0.3 * taper))) * taper;
                float life = 1.0 - smoothstep(12.0, 34.0, a);
                float stars = pow(vnoise(vec3(ang * 40.0, r * 3.0, Time * 4.0)), 7.0);
                col += (mix(vec3(0.16, 0.12, 0.9), vec3(1.5, 1.35, 2.0), sat(body * 1.3 - 0.25)) * body * 1.9
                        + vec3(1.6, 1.6, 2.0) * stars * body * 3.0) * life;
                col *= 1.0 - 0.6 * exp(-sq((inner - 0.55) / 0.3)) * taper * life;   // the dark rift ahead of the edge
            }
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
        bool sparksNear = sphereHit(rd, Center + vec3(0.0, 3.5, 0.0), 19.0).y > 0.0;
        for (int i = 0; sparksNear && i < 48; i++) {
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
