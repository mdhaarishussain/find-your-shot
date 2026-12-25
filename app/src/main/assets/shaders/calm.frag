#version 300 es
// Step 2, only when asked for: takes noise out by averaging neighbours that look alike. Colour speckle is blurred wider than brightness.
precision highp float;
precision highp sampler2D;
in vec2 at;
out vec4 o;
uniform sampler2D lens;
uniform float noise, colourNoise;
uniform float px;             // pixels of the photo in one pixel here

void main() {
    ivec2 n = textureSize(lens, 0), i = ivec2(at * vec2(n));
    vec4 c = texelFetch(lens, i, 0);
    // The middle is judged by its small average, so that a single bright speck doesn't count as detail.
    float mid = 0.;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) mid += texelFetch(lens, clamp(i + ivec2(x, y), ivec2(0), n - 1), 0).a * float((2 - abs(x)) * (2 - abs(y)));
    mid /= 16.;
    float weak = 1. / max(1., px), a = noise * weak, s = .012 + .075 * a, k = 1. / (2. * s * s), sum = 0., w;
    float bright = 0.;
    if (a > 0.) {
        for (int y = -3; y <= 3; y++) for (int x = -3; x <= 3; x++) {
            float l = texelFetch(lens, clamp(i + ivec2(x, y), ivec2(0), n - 1), 0).a;
            w = exp(-(l - mid) * (l - mid) * k - float(x * x + y * y) / 9.);
            bright += l * w; sum += w;
        }
        bright = mix(c.a, bright / sum, min(1., a * 1.6));
    } else bright = c.a;
    vec3 tint = c.rgb - dot(c.rgb, vec3(.2126, .7152, .0722));
    if (colourNoise * weak > 0.) {
        vec3 t = vec3(0.); sum = 0.; float r = 1. + 7. * colourNoise * weak, sl = .05 + .08 * colourNoise;
        for (int j = 0; j < 24; j++) {
            float f = sqrt((float(j) + .5) / 24.) * r, g = float(j) * 2.39996;
            vec4 v = texelFetch(lens, clamp(i + ivec2(round(vec2(cos(g), sin(g)) * f)), ivec2(0), n - 1), 0);
            w = exp(-(v.a - mid) * (v.a - mid) / (2. * sl * sl));
            t += (v.rgb - dot(v.rgb, vec3(.2126, .7152, .0722))) * w; sum += w;
        }
        tint = mix(tint, (t + tint * .2) / (sum + .2), min(1., colourNoise * 1.5));
    }
    o = vec4(max(vec3(pow(bright, 2.4)) + tint, 0.), bright);
}
