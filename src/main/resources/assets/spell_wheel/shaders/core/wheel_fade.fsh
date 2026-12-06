#version 150

uniform sampler2D Previous;
uniform ivec2 Origin;
out vec4 fragColor;

void main() {
    fragColor = texelFetch(Previous, ivec2(gl_FragCoord.xy) - Origin, 0);
}
