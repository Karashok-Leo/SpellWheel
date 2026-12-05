#version 150

uniform float Cooldown;
in vec2 wheelPos;
out vec4 fragColor;

void main() {
    float rows = floor(clamp(Cooldown, 0.0, 1.0) * 16.0 + 0.5);
    if (wheelPos.y < 16.0 - rows) discard;
    fragColor = vec4(18.0, 23.0, 36.0, 170.0) / 255.0;
}
