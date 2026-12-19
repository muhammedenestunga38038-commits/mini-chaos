#version 150

in vec4 vertexColor;
in vec3 effectPosition;
in vec3 viewPosition;

uniform float Time;

out vec4 fragColor;

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i);
    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
    float x00 = mix(n000, n100, f.x);
    float x10 = mix(n010, n110, f.x);
    float x01 = mix(n001, n101, f.x);
    float x11 = mix(n011, n111, f.x);
    return mix(mix(x00, x10, f.y), mix(x01, x11, f.y), f.z);
}

float fbm(vec3 p) {
    float value = 0.0;
    float amplitude = 0.52;
    for (int i = 0; i < 3; ++i) {
        value += noise3(p) * amplitude;
        p = p * 2.02 + vec3(7.1, 3.7, 5.9);
        amplitude *= 0.47;
    }
    return value;
}

float ridged(vec3 p) {
    float n = fbm(p);
    return 1.0 - abs(n * 2.0 - 1.0);
}

void main() {
    vec3 p = effectPosition;
    float t = Time;
    float radial = length(p.xz);

    // Domain-warped noise prevents the energy from looking like a smooth plastic sphere.
    vec3 warp = vec3(
        fbm(p * 1.7 + vec3(t * 0.20, -t * 0.11, t * 0.17)),
        fbm(p.yzx * 1.9 + vec3(-t * 0.13, t * 0.16, t * 0.09)),
        fbm(p.zxy * 1.6 + vec3(t * 0.12, t * 0.19, -t * 0.15))
    );
    vec3 q = p * 2.35 + (warp - 0.5) * 2.8;
    float turbulence = fbm(q + vec3(t * 0.18, -t * 0.23, t * 0.15));
    float fineNoise = fbm(p * 6.4 + vec3(-t * 0.48, t * 0.36, -t * 0.31));
    float ridges = ridged(p * 3.8 + warp * 2.4 + vec3(0.0, -t * 0.32, 0.0));

    float angle = atan(p.z, p.x);
    float spiral = 0.5 + 0.5 * sin(angle * 11.0 + p.y * 4.7 - t * 3.2 + turbulence * 8.0);
    spiral = pow(clamp(spiral, 0.0, 1.0), 7.0);
    float veins = 0.5 + 0.5 * sin((p.x + p.y * 0.77 - p.z * 0.61) * 10.2
                                  + t * 2.8 + fineNoise * 8.0);
    veins = pow(clamp(veins, 0.0, 1.0), 8.0);

    // Derivative normal gives curved surfaces a bright grazing-angle rim.
    vec3 normal = normalize(cross(dFdx(effectPosition), dFdy(effectPosition)));
    vec3 viewDir = normalize(-viewPosition);
    float facing = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);
    float fresnel = pow(1.0 - facing, 2.35);
    float pulse = 0.88 + 0.12 * sin(t * 4.2 + length(p) * 2.1);

    vec3 abyss = vec3(0.035, 0.006, 0.12);
    vec3 deepViolet = vec3(0.15, 0.018, 0.48);
    vec3 violet = vec3(0.39, 0.075, 0.96);
    vec3 electric = vec3(0.62, 0.30, 1.0);
    vec3 hotWhite = vec3(0.96, 0.91, 1.0);

    float cloudMask = smoothstep(0.18, 0.82, turbulence * 0.76 + ridges * 0.34);
    vec3 color = mix(abyss, deepViolet, cloudMask);
    color = mix(color, violet, clamp(fineNoise * 0.9 + veins * 0.55, 0.0, 0.92));
    color = mix(color, electric, clamp(spiral * 0.76 + fresnel * 0.70, 0.0, 0.95));
    color = mix(color, hotWhite, clamp(veins * 0.78 + spiral * 0.42, 0.0, 0.94));
    color += electric * (fineNoise * 0.26 + ridges * 0.18 + fresnel * 0.42);
    color *= 0.82 + 0.18 * pulse;
    color *= 0.72 + 0.28 * clamp(vertexColor.rgb.r + vertexColor.rgb.g + vertexColor.rgb.b, 0.0, 1.0);

    float filamentMask = max(spiral, veins * 0.82);
    float alpha = vertexColor.a * pulse;
    alpha *= clamp(0.48 + turbulence * 0.36 + filamentMask * 0.42 + fresnel * 0.34, 0.0, 1.0);
    alpha *= 0.90 + 0.10 * smoothstep(0.0, 1.0, radial * 0.08);

    fragColor = vec4(color, clamp(alpha, 0.0, 1.0));
}
