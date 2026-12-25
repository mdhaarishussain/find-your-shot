#version 300 es
// Puts the finished picture on the screen, right way up.
precision mediump float;
in vec2 at;
out vec4 o;
uniform sampler2D picture;
void main() { o = vec4(texture(picture, vec2(at.x, 1. - at.y)).rgb, 1.); }
