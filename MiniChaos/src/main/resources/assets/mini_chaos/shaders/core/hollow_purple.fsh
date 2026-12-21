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
    float sum = 0.0;
    float amplitude = 0.52;
    for (int i = 0; i < 6; ++i) {
        sum += noise3(p) * amplitude;
        p = p * 2.015 + vec3(13.7, 7.1, 5.9);
        amplitude *= 0.47;
    }
    return sum;
}

mat3 rotationY(float a) {
    float c = cos(a), s = sin(a);
    return mat3(c, 0.0, -s, 0.0, 1.0, 0.0, s, 0.0, c);
}

void main() {
    vec3 dx = dFdx(effectPosition);
    vec3 dy = dFdy(effectPosition);
    vec3 normal = normalize(cross(dx, dy));
    vec3 viewDir = normalize(-viewPosition);
    float ndv = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);
    float fresnel = pow(1.0 - ndv, 2.05);
    float rim = pow(1.0 - ndv, 4.2);

    // Slow, crossed domain warps create the appearance of dense plasma moving beneath
    // a coherent spherical skin. The actual volume is supplied by the layered 3D meshes.
    vec3 p = rotationY(Time * 0.12) * (effectPosition * 1.68);
    float warp0 = fbm(p * 0.50 + vec3(0.0, Time * 0.075, -Time * 0.055));
    float warp1 = fbm(p * 0.39 + vec3(Time * 0.052, -Time * 0.064, Time * 0.031));
    vec3 q = p + vec3(warp0 - 0.5, warp1 - 0.5, warp0 + warp1 - 1.0) * 1.32;
    float cloudA = fbm(q + vec3(0.0, -Time * 0.12, Time * 0.085));
    float cloudB = fbm(q * 1.72 + vec3(Time * 0.095, 0.0, -Time * 0.11));
    float fine = noise3(q * 3.1 + vec3(Time * 0.18, -Time * 0.14, Time * 0.12));
    float micro = noise3(q * 6.0 + vec3(-Time * 0.28, Time * 0.21, Time * 0.17));

    float azimuth = atan(q.y, q.x);
    float spiral0 = sin(azimuth * 4.1 + q.z * 3.4 - Time * 1.25 + cloudA * 5.0);
    float spiral1 = sin(azimuth * 7.2 - q.z * 2.2 + Time * 0.85 + cloudB * 4.0);
    float veins = pow(max(0.0, 1.0 - abs(spiral0 * 0.62 + spiral1 * 0.38)), 8.0)
                * smoothstep(0.36, 0.82, cloudB);
    float shell = smoothstep(0.25, 0.84, cloudA * 0.62 + cloudB * 0.38 + fresnel * 0.16);
    float hotCore = smoothstep(0.83, 0.99, fine * 0.78 + micro * 0.22 + rim * 0.16);
    float softDensity = smoothstep(0.06, 0.94, cloudA * 0.68 + cloudB * 0.32);

    vec3 base = vertexColor.rgb;
    vec3 deepViolet = vec3(0.12, 0.025, 0.30);
    vec3 saturatedPurple = vec3(0.39, 0.10, 0.88);
    vec3 royalViolet = vec3(0.54, 0.32, 0.98);
    vec3 lavender = vec3(0.76, 0.67, 1.0);
    vec3 whiteLilac = vec3(0.96, 0.92, 1.0);

    vec3 plasma = mix(deepViolet, saturatedPurple, clamp(0.28 + shell * 0.66, 0.0, 1.0));
    plasma = mix(plasma, royalViolet, clamp(veins * 0.62 + fresnel * 0.18, 0.0, 0.72));
    plasma = mix(plasma, base, 0.20 + 0.20 * softDensity);
    plasma += lavender * (rim * 0.25 + veins * 0.28 + fresnel * 0.13);
    plasma += whiteLilac * hotCore * 0.38;
    plasma += vec3(0.23, 0.16, 0.38) * (1.0 - softDensity) * 0.12;
    plasma = min(plasma, vec3(1.0));

    float pulse = 0.985 + 0.015 * sin(Time * 2.1 + cloudA * 4.0);
    float alpha = vertexColor.a * (0.72 + softDensity * 0.10 + fresnel * 0.14 + veins * 0.05);
    fragColor = vec4(plasma * pulse, clamp(alpha, 0.0, 0.88));
}
