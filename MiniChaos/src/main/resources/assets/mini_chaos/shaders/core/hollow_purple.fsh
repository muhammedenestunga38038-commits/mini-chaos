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
    float amplitude = 0.56;
    for (int octave = 0; octave < 4; ++octave) {
        value += noise3(p) * amplitude;
        p = p * 2.03 + vec3(5.7, 8.1, 3.4);
        amplitude *= 0.46;
    }
    return value;
}

void main() {
    vec3 p = effectPosition;
    float t = Time;
    vec3 warp = vec3(
        fbm(p * 1.55 + vec3(t * 0.17, -t * 0.11, t * 0.13)),
        fbm(p.yzx * 1.83 + vec3(-t * 0.12, t * 0.15, t * 0.08)),
        fbm(p.zxy * 1.67 + vec3(t * 0.10, t * 0.16, -t * 0.14))
    );
    vec3 q = p * 2.4 + (warp - 0.5) * 2.3;
    float turbulence = fbm(q + vec3(t * 0.13, -t * 0.19, t * 0.16));
    float fine = fbm(p * 6.2 + vec3(-t * 0.37, t * 0.31, -t * 0.29));
    float veins = 0.5 + 0.5 * sin((p.x + p.y * 0.73 - p.z * 0.57) * 11.5 + t * 2.9 + fine * 8.0);
    veins = pow(clamp(veins, 0.0, 1.0), 7.0);
    float spiral = 0.5 + 0.5 * sin(atan(p.z, p.x) * 9.0 + p.y * 4.1 - t * 3.0 + turbulence * 7.0);
    spiral = pow(clamp(spiral, 0.0, 1.0), 6.0);
    float shear = 0.5 + 0.5 * sin((p.x * 2.8 + p.y * 1.7 - p.z * 2.2)
                                  + fine * 5.2 + turbulence * 3.1 - t * 2.4);
    shear = pow(clamp(shear, 0.0, 1.0), 9.0);
    float microFilament = 0.5 + 0.5 * sin((p.x - p.z * 0.73) * 39.0
                                          + p.y * 17.0 + fine * 12.0 - t * 5.8);
    microFilament = pow(clamp(microFilament, 0.0, 1.0), 13.0);

    vec3 normal = normalize(cross(dFdx(effectPosition), dFdy(effectPosition)));
    vec3 viewDir = normalize(-viewPosition);
    float fresnel = pow(1.0 - clamp(abs(dot(normal, viewDir)), 0.0, 1.0), 2.1);
    float pulse = 0.91 + 0.09 * sin(t * 4.0 + length(p) * 1.7);

    vec3 abyss = vec3(0.025, 0.004, 0.095);
    vec3 deepViolet = vec3(0.13, 0.018, 0.42);
    vec3 saturatedPurple = vec3(0.39, 0.055, 0.91);
    vec3 electricLilac = vec3(0.63, 0.34, 1.0);
    vec3 coldWhite = vec3(0.94, 0.91, 1.0);

    float clouds = smoothstep(0.16, 0.86, turbulence * 0.72 + fine * 0.30);
    vec3 plasma = mix(abyss, deepViolet, clouds);
    plasma = mix(plasma, saturatedPurple, clamp(fine * 0.88 + vertexColor.b * 0.24, 0.0, 0.94));
    plasma = mix(plasma, electricLilac, clamp(spiral * 0.66 + fresnel * 0.64 + shear * 0.22, 0.0, 0.96));
    plasma = mix(plasma, coldWhite, clamp(veins * 0.68 + spiral * 0.20 + microFilament * 0.28, 0.0, 0.94));
    plasma += electricLilac * (fresnel * 0.32 + veins * 0.18 + shear * 0.24);
    plasma += coldWhite * microFilament * 0.24;

    // Keep the blue/red source energies visibly distinct during convergence; blend strongly
    // toward the purple plasma only after those high-chroma source colours have merged.
    float sourceSeparation = smoothstep(0.30, 0.78, abs(vertexColor.r - vertexColor.b));
    float plasmaWeight = mix(0.68, 0.22, sourceSeparation);
    vec3 color = mix(vertexColor.rgb, plasma, plasmaWeight);
    color *= 0.88 + 0.12 * pulse;
    float filament = max(max(spiral, veins * 0.82), max(shear, microFilament));
    float alpha = vertexColor.a * (0.62 + turbulence * 0.20 + filament * 0.31 + fresnel * 0.27);
    alpha *= pulse;
    fragColor = vec4(color, clamp(alpha, 0.0, 1.0));
}
