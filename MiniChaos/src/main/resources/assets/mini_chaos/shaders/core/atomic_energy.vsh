#version 150

in vec3 Position;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 CameraPos;

out vec4 vertexColor;
out vec3 effectPosition;
out vec3 viewPosition;

void main() {
    effectPosition = Position + CameraPos;
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    viewPosition = view.xyz;
    vertexColor = Color;
    gl_Position = ProjMat * view;
}
