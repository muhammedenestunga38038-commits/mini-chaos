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
                if ((rd.y > 0.0 && y > 10.5) || (rd.y < 0.0 && y < -0.8)) break;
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
    float open = sat((Age - 2.0) / 28.0), shut = sat((Age - 556.0) / 40.0);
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
        gears(world, rd, solidT, smoothstep(8.0, 45.0, Age) * (1.0 - shut));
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
        float rise = smoothstep(10.0, 45.0, Age) * (1.0 - shut);
        world = mix(world, steel, sword * rise * (beyond ? 1.0 : inside));
    }
    vec3 col = mix(original, world, blend);

    // wind-borne dust hugging the ground
    float low = exp(-abs(rd.y) * 9.0);
    float dust = fbm(vec3(rd.x * 6.0 - Time * 0.22, rd.y * 20.0, rd.z * 6.0 - Time * 0.05));
    col = mix(col, vec3(0.72, 0.33, 0.12), low * smoothstep(0.42, 0.78, dust) * 0.38 * blend * sat((solidT - 14.0) / 50.0));

    // the edge of the transforming world
    float edge = (1.0 - smoothstep(32.0, 46.0, Age)) * step(2.0, Age) + smoothstep(554.0, 562.0, Age) * (1.0 - smoothstep(590.0, 600.0, Age));
    if (edge > 0.001 && !isSky) {
        float band = exp(-sq((horiz - radius) / 0.55)) + 0.3 * exp(-sq((horiz - radius + 2.6) / 2.0));
        col += vec3(0.85, 0.36, 0.06) * band * edge * (0.6 + 0.7 * vnoise(pos * 3.0 + vec3(Time * 4.0)));
    }

    // embers on the wind
    float alive = smoothstep(6.0, 30.0, Age) * (1.0 - shut);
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
