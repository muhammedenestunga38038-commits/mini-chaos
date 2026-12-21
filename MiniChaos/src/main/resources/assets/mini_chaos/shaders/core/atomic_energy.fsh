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
    float n100 = hash31(i + vec3(1.0,0.0,0.0));
    float n010 = hash31(i + vec3(0.0,1.0,0.0));
    float n110 = hash31(i + vec3(1.0,1.0,0.0));
    float n001 = hash31(i + vec3(0.0,0.0,1.0));
    float n101 = hash31(i + vec3(1.0,0.0,1.0));
    float n011 = hash31(i + vec3(0.0,1.0,1.0));
    float n111 = hash31(i + vec3(1.0,1.0,1.0));
    return mix(mix(mix(n000,n100,f.x),mix(n010,n110,f.x),f.y),
               mix(mix(n001,n101,f.x),mix(n011,n111,f.x),f.y),f.z);
}

float fbm(vec3 p) {
    float value = 0.0;
    float amplitude = 0.50;
    for (int i = 0; i < 6; ++i) {
        value += noise3(p) * amplitude;
        p = p * 2.035 + vec3(7.3, 4.1, 9.7);
        amplitude *= 0.46;
    }
    return value;
}

void main() {
    vec3 dx = dFdx(effectPosition);
    vec3 dy = dFdy(effectPosition);
    vec3 normal = normalize(cross(dx, dy));
    vec3 viewDir = normalize(-viewPosition);
    float ndv = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);
    float fresnel = pow(1.0 - ndv, 2.2);
    float rim = pow(1.0 - ndv, 4.4);

    // Two crossed domain warps give the Atomic shell a slow, heavy, turbulent flow.
    vec3 p = effectPosition * 0.82;
    float warpA = fbm(p * 0.56 + vec3(0.0, Time * 0.036, -Time * 0.029));
    float warpB = fbm(p * 0.44 + vec3(Time * 0.027, -Time * 0.032, Time * 0.018));
    vec3 q = p + vec3(warpA - 0.5, warpB - 0.5, warpA + warpB - 1.0) * 1.22;
    float cloudA = fbm(q + vec3(Time * 0.018, -Time * 0.024, Time * 0.021));
    float cloudB = fbm(q * 1.78 + vec3(-Time * 0.041, Time * 0.033, Time * 0.027));
    float fine = noise3(q * 3.4 + vec3(Time * 0.074, -Time * 0.058, Time * 0.051));
    float micro = noise3(q * 6.6 + vec3(-Time * 0.14, Time * 0.12, Time * 0.10));

    float angle = atan(q.z, q.x);
    float spiralA = 0.5 + 0.5 * sin(angle * 3.4 + q.y * 2.6 - Time * 0.59 + cloudA * 2.2);
    float spiralB = 0.5 + 0.5 * sin(angle * 6.8 - q.y * 1.8 + Time * 0.47 + cloudB * 1.9);
    float filaments = pow(clamp(spiralA * 0.60 + spiralB * 0.40, 0.0, 1.0), 5.1);
    float fineFilaments = pow(max(0.0, 1.0 - abs(sin(angle * 12.5 + q.y * 4.1 - Time * 1.2 + micro * 2.0))), 9.0);
    float hotCore = smoothstep(0.80, 0.99, fine * 0.7 + micro * 0.3 + rim * 0.12);
    float shell = smoothstep(0.28, 0.80, cloudA * 0.62 + cloudB * 0.38 + fresnel * 0.13);
    float depth = smoothstep(0.08, 0.92, cloudA * 0.7 + cloudB * 0.3);

    vec3 base = vertexColor.rgb;
    vec3 deepViolet = vec3(0.075, 0.012, 0.23);
    vec3 cosmicPurple = vec3(0.31, 0.045, 0.79);
    vec3 lavender = vec3(0.69, 0.51, 1.0);
    vec3 whiteLilac = vec3(0.96, 0.91, 1.0);
    vec3 color = mix(deepViolet, base, clamp(0.42 + shell * 0.34 + depth * 0.08, 0.0, 0.88));
    color = mix(color, cosmicPurple, clamp(shell * 0.38 + filaments * 0.17, 0.0, 0.68));
    color += lavender * (rim * 0.20 + filaments * 0.22 + fineFilaments * 0.10 + fresnel * 0.09);
    color += whiteLilac * hotCore * 0.30;
    color += vec3(0.48, 0.30, 0.92) * (0.055 * spiralB + 0.045 * cloudB);
    color *= 0.975 + 0.025 * sin(Time * 1.55 + cloudA * 4.0);
    color = min(color, vec3(1.0));

    float alpha = vertexColor.a * (0.52 + shell * 0.14 + filaments * 0.08 + fresnel * 0.13);
    fragColor = vec4(color, clamp(alpha, 0.0, 0.78));
}
