#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightColor;
in vec2 texCoord0;
in vec3 lightNormal;
in vec3 viewNormal;
in vec3 viewPos;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) discard;
    vec3 n = normalize(lightNormal);
    // Wrapped diffuse: light bleeds around the form the way it does on pile fabric.
    float w0 = clamp((dot(normalize(Light0_Direction), n) + 0.6) / 1.6, 0.0, 1.0);
    float w1 = clamp((dot(normalize(Light1_Direction), n) + 0.6) / 1.6, 0.0, 1.0);
    float light = min(1.0, 0.42 + 0.36 * (w0 + w1));
    float ao = vertexColor.r;
    // Velvet sheen: fibres catch light at grazing angles.
    float facing = clamp(abs(dot(normalize(viewNormal), normalize(-viewPos))), 0.0, 1.0);
    float rim = pow(1.0 - facing, 2.4);
    vec3 color = tex.rgb * light * ao;
    color *= mix(vec3(0.90, 0.90, 1.07), vec3(1.0), light);
    color += (tex.rgb * 0.5 + vec3(0.035, 0.05, 0.085)) * (rim * ao * light * 0.75);
    vec4 result = vec4(color * lightColor.rgb, 1.0) * ColorModulator;
    fragColor = linear_fog(result, vertexDistance, FogStart, FogEnd, FogColor);
}
