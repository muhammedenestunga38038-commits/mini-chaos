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
    for (int octave = 0; octave < 3; ++octave) {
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
    vec3 q = p * 1.85 + (warp - 0.5) * 1.35;
    float turbulence = fbm(q + vec3(t * 0.13, -t * 0.19, t * 0.16));
    float fine = fbm(p * 3.35 + vec3(-t * 0.25, t * 0.22, -t * 0.20));
    float veins = 0.5 + 0.5 * sin((p.x + p.y * 0.73 - p.z * 0.57) * 7.1 + t * 2.1 + fine * 4.8);
    veins = pow(clamp(veins, 0.0, 1.0), 6.0);
    float spiral = 0.5 + 0.5 * sin(atan(p.z, p.x) * 6.5 + p.y * 3.2 - t * 2.2 + turbulence * 4.5);
    spiral = pow(clamp(spiral, 0.0, 1.0), 5.0);
    float shear = 0.5 + 0.5 * sin((p.x * 1.8 + p.y * 1.15 - p.z * 1.45)
                                  + fine * 3.2 + turbulence * 1.9 - t * 1.7);
    shear = pow(clamp(shear, 0.0, 1.0), 6.5);
    float microFilament = 0.5 + 0.5 * sin((p.x - p.z * 0.73) * 19.0
                                          + p.y * 8.5 + fine * 5.5 - t * 3.7);
    microFilament = pow(clamp(microFilament, 0.0, 1.0), 10.0);

    vec3 normal = normalize(cross(dFdx(effectPosition), dFdy(effectPosition)));
    vec3 viewDir = normalize(-viewPosition);
    float fresnel = pow(1.0 - clamp(abs(dot(normal, viewDir)), 0.0, 1.0), 2.1);
    float pulse = 0.91 + 0.09 * sin(t * 4.0 + length(p) * 1.7);

    vec3 abyss = vec3(0.025, 0.004, 0.095);
    vec3 deepViolet = vec3(0.13, 0.018, 0.42);
    vec3 saturatedPurple = vec3(0.39, 0.055, 0.91);
    vec3 electricLilac = vec3(0.63, 0.34, 1.0);
    vec3 coldWhite = vec3(0.94, 0.91, 1.0);

    float clouds = smoothstep(0.20, 0.82, turbulence * 0.78 + fine * 0.25);
    vec3 plasma = mix(abyss, deepViolet, clouds);
    plasma = mix(plasma, saturatedPurple, clamp(fine * 0.88 + vertexColor.b * 0.24, 0.0, 0.94));
    plasma = mix(plasma, electricLilac, clamp(spiral * 0.52 + fresnel * 0.52 + shear * 0.16, 0.0, 0.88));
    plasma = mix(plasma, coldWhite, clamp(veins * 0.43 + spiral * 0.12 + microFilament * 0.16, 0.0, 0.70));
    plasma += electricLilac * (fresnel * 0.25 + veins * 0.12 + shear * 0.14);
    plasma += coldWhite * microFilament * 0.10;

    // Keep the blue/red source energies visibly distinct during convergence; blend strongly
    // toward the purple plasma only after those high-chroma source colours have merged.
    float sourceSeparation = smoothstep(0.30, 0.78, abs(vertexColor.r - vertexColor.b));
    float plasmaWeight = mix(0.68, 0.22, sourceSeparation);
    vec3 color = mix(vertexColor.rgb, plasma, plasmaWeight);
    color *= 0.88 + 0.12 * pulse;
    float filament = max(max(spiral, veins * 0.82), max(shear, microFilament));
    float alpha = vertexColor.a * (0.54 + turbulence * 0.15 + filament * 0.17 + fresnel * 0.18);
    alpha *= pulse * 0.90;
    fragColor = vec4(color, clamp(alpha, 0.0, 0.82));
}
