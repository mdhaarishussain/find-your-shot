#version 300 es
// Step 1: fetches every pixel of the finished photo from the photo as it was taken, as real light. Alpha holds how bright it looks.
precision highp float;
precision highp sampler2D;
in vec2 at;
out vec4 o;
uniform sampler2D photo;      // stored so that the chip hands out real light
uniform mat3 toSource;        // finished photo to source, 0 to 1
uniform vec4 tile;            // the part of the finished photo being drawn: x, y, width, height
uniform vec4 held;            // the part of the source that the texture holds: x, y, width, height
uniform float crisp;          // 1: sharp interpolation for the saved photo

vec4 cubic(vec2 uv) {
    vec2 n = vec2(textureSize(photo, 0)), p = uv * n - .5, i = floor(p), f = p - i;
    vec2 w0 = f * (-.5 + f * (1. - .5 * f)), w1 = 1. + f * f * (-2.5 + 1.5 * f), w2 = f * (.5 + f * (2. - 1.5 * f)), w3 = f * f * (-.5 + .5 * f), w12 = w1 + w2;
    vec2 a = (i - .5) / n, b = (i + .5 + w2 / w12) / n, c = (i + 2.5) / n;
    vec4 s = textureLod(photo, vec2(b.x, a.y), 0.) * w12.x * w0.y + textureLod(photo, vec2(a.x, b.y), 0.) * w0.x * w12.y + textureLod(photo, vec2(b.x, b.y), 0.) * w12.x * w12.y
           + textureLod(photo, vec2(c.x, b.y), 0.) * w3.x * w12.y + textureLod(photo, vec2(b.x, c.y), 0.) * w12.x * w3.y;
    float k = w12.x * w0.y + w0.x * w12.y + w12.x * w12.y + w3.x * w12.y + w12.x * w3.y;
    return max(s / k, 0.);
}

void main() {
    vec3 q = toSource * vec3(tile.xy + at * tile.zw, 1.);
    vec2 s = q.xy / q.z, uv = (s - held.xy) / held.zw;
    vec3 c = crisp > .5 ? cubic(uv).rgb : texture(photo, uv).rgb;
    // Outside the photo there is nothing. Only seen while a cut is being chosen.
    vec2 e = step(vec2(0.), s) * step(s, vec2(1.));
    c *= e.x * e.y;
    o = vec4(c, pow(max(dot(c, vec3(.2126, .7152, .0722)), 0.), 1. / 2.4));
}
