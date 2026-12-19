#version 150

in vec4 vertexColor;
in vec3 effectPosition;
in vec3 viewPosition;
uniform float Time;
out vec4 fragColor;

void main() {
    // Keep the authored stage colours (Blue, Red, violet and white) intact.
    // A low-frequency pulse adds depth without the previous high-frequency scribble/noise.
    vec3 normal = normalize(cross(dFdx(effectPosition), dFdy(effectPosition)));
    vec3 viewDir = normalize(-viewPosition);
    float fresnel = pow(1.0 - clamp(abs(dot(normal, viewDir)), 0.0, 1.0), 2.0);
    float broadFlow = 0.5 + 0.5 * sin(dot(effectPosition, vec3(1.05, 1.42, -0.92)) - Time * 1.35);
    float innerFlow = 0.5 + 0.5 * sin(dot(effectPosition, vec3(-1.70, 0.84, 1.26)) + Time * 1.05);
    float pulse = 0.965 + 0.035 * sin(Time * 2.7 + length(effectPosition) * 1.15);

    vec3 color = vertexColor.rgb;
    color *= 0.86 + broadFlow * 0.10 + fresnel * 0.12;
    color += vec3(0.16, 0.10, 0.28) * innerFlow * 0.055;
    color += vec3(0.36, 0.27, 0.52) * fresnel * 0.10;
    color *= pulse;

    float alpha = vertexColor.a * (0.88 + broadFlow * 0.06 + fresnel * 0.08);
    fragColor = vec4(color, clamp(alpha, 0.0, 0.76));
}
