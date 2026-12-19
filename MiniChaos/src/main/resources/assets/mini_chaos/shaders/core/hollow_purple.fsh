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
    float a = mix(hash31(i), hash31(i + vec3(1,0,0)), f.x);
    float b = mix(hash31(i + vec3(0,1,0)), hash31(i + vec3(1,1,0)), f.x);
    float c = mix(hash31(i + vec3(0,0,1)), hash31(i + vec3(1,0,1)), f.x);
    float d = mix(hash31(i + vec3(0,1,1)), hash31(i + vec3(1,1,1)), f.x);
    return mix(mix(a,b,f.y), mix(c,d,f.y), f.z);
}

float fbm(vec3 p) {
    float value = 0.0;
    float amp = 0.58;
    for (int i = 0; i < 3; ++i) {
        value += noise3(p) * amp;
        p = p * 1.91 + vec3(4.7, 7.3, 2.9);
        amp *= 0.43;
    }
    return value;
}

void main() {
    vec3 p = effectPosition;
    float t = Time;
    float broad = fbm(p * 0.92 + vec3(t * 0.055, -t * 0.041, t * 0.048));
    float medium = fbm(p * 1.72 + vec3(-t * 0.075, t * 0.061, t * 0.052));
    float angle = atan(p.z, p.x);
    float swirl = 0.5 + 0.5 * sin(angle * 3.0 + p.y * 2.4 - t * 1.15 + broad * 2.0);
    float current = 0.5 + 0.5 * sin(dot(p, vec3(3.15, 2.65, -2.9)) + medium * 2.7 - t * 1.7);
    float veins = pow(clamp(0.5 + 0.5 * sin(dot(p, vec3(5.1, 3.8, -4.4)) + broad * 2.4 - t * 1.25), 0.0, 1.0), 5.2);

    vec3 normal = normalize(cross(dFdx(effectPosition), dFdy(effectPosition)));
    vec3 viewDir = normalize(-viewPosition);
    float fresnel = pow(1.0 - clamp(abs(dot(normal, viewDir)), 0.0, 1.0), 2.0);
    float pulse = 0.955 + 0.045 * sin(t * 3.2 + length(p) * 1.25);

    vec3 deep = vec3(0.035, 0.008, 0.105);
    vec3 violet = vec3(0.22, 0.035, 0.56);
    vec3 purple = vec3(0.48, 0.10, 0.92);
    vec3 lilac = vec3(0.70, 0.52, 1.0);
    vec3 white = vec3(0.96, 0.94, 1.0);

    float cloud = smoothstep(0.25, 0.78, broad * 0.72 + medium * 0.28);
    vec3 plasma = mix(deep, violet, cloud);
    plasma = mix(plasma, purple, smoothstep(0.22, 0.82, medium * 0.58 + swirl * 0.42));
    plasma = mix(plasma, lilac, clamp(fresnel * 0.48 + current * 0.22, 0.0, 0.62));
    plasma = mix(plasma, white, clamp(veins * 0.42 + fresnel * 0.12, 0.0, 0.48));

    // Preserve blue/red source colors during the formation stage; the material
    // naturally becomes violet after those two source fields have converged.
    float source = smoothstep(0.34, 0.78, abs(vertexColor.r - vertexColor.b));
    vec3 color = mix(vertexColor.rgb, plasma, mix(0.76, 0.26, source));
    color *= pulse * (0.94 + broad * 0.08);
    color += lilac * (fresnel * 0.10 + veins * 0.06);

    // Fewer high-frequency filaments and restrained alpha prevent the overexposed,
    // scribbled surface seen in the previous build while retaining an active core.
    float detail = max(veins, swirl * 0.52);
    float alpha = vertexColor.a * (0.58 + broad * 0.10 + detail * 0.10 + fresnel * 0.12);
    fragColor = vec4(color, clamp(alpha * pulse, 0.0, 0.72));
}
