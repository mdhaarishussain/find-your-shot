#version 300 es
// Step 3: the colour work. The same steps, in the same order and with the same numbers, stand in core/.../edit/Develop.java, and the tests compare the two. Change both together.
precision highp float;
precision highp sampler2D;
precision highp sampler2DArray;
in vec2 at;
out vec4 o;
uniform sampler2D lens;       // real light, alpha is how bright it looks
uniform sampler2D wideMap, closeMap, tones, hues, speck;
uniform sampler2D look;       // the table of a look, its layers of blue side by side
uniform ivec2 lookGrid;       // points along each side, layers in a row
uniform sampler2DArray masks;
uniform sampler2D bloom;      // the light that spills over from bright places, a small picture
uniform float glow, glows;    // how much of it, and 1 when there is such a picture
uniform mat3 spill;           // its colour: white balance, warmth of the glow and exposure
uniform mat3 toSource;
uniform vec4 tile;
uniform vec2 corner, full;    // this tile's first pixel, and the size of the finished photo, in pixels
uniform float px;             // pixels of the photo in one pixel here
uniform float exposure, highlights, shadows, texture_, clarity, haze, sharpen, vibrance, saturation, grain, grainCells, vignette, peak, lookStrength, aspect;
uniform mat3 white;
uniform vec3 air;
uniform vec4 grade[3];
uniform vec2 gradeEnds;
uniform int spots;
uniform vec4 place[8], bend[8], pick[8], more[8], by1[8], by2[8];
uniform int show;             // -1, or the spot whose reach is painted over the photo

const vec3 LUMA = vec3(.2126, .7152, .0722);
float light(float y) { return pow(max(y, 0.), 1. / 2.4); }
float lift(float base, float s) { return s * 2.1 * (1. - smoothstep(0., .62, base)) * (s > 0. ? 1. : .75); }
float tame(float base, float h) { return h * 1.15 * smoothstep(.42, .82, base) * (h > 0. ? 1. : 1. - .75 * smoothstep(.86, 1., base)); }
vec4 shoulder(vec4 v, float top) {
    float k = .72 / (1. + .4 * (top - 1.)), s = (top - k) / (1. - k);
    vec4 u = clamp((v - k) / (top - k), 0., 1.);
    return mix(k + (1. - k) * s * u / (1. + (s - 1.) * u), v, vec4(lessThanEqual(v, vec4(k))));
}
vec3 toFile(vec3 l) { return mix(1.055 * pow(max(l, vec3(1e-9)), vec3(1. / 2.4)) - .055, l * 12.92, vec3(lessThanEqual(l, vec3(.0031308)))); }
vec3 toLinear(vec3 e) { return mix(pow((e + .055) / 1.055, vec3(2.4)), e / 12.92, vec3(lessThanEqual(e, vec3(.04045)))); }
vec3 toLab(vec3 c) {
    vec3 t = mat3(.4122214708, .2119034982, .0883024619, .5363325363, .6806995451, .2817188376, .0514459929, .1073969566, .6299787005) * c;
    t = sign(t) * pow(abs(t), vec3(1. / 3.));
    return mat3(.2104542553, 1.9779984951, .0259040371, .7936177850, -2.4285922050, .7827717662, -.0040720468, .4505937099, -.8086757660) * t;
}
vec3 fromLab(vec3 l) {
    vec3 t = mat3(1., 1., 1., .3963377774, -.1055613458, -.0894841775, .2158037573, -.0638541728, -1.2914855480) * l;
    t = t * t * t;
    return mat3(4.0767416621, -1.2684380046, -.0041960863, -3.3077115913, 2.6097574011, -.7034186147, .2309699292, -.3413193965, 1.7076147010) * t;
}
vec3 fit(vec3 c) {
    float y = clamp(dot(c, LUMA), 0., 1.);
    vec3 over = mix(vec3(1.), (1. - y) / max(c - y, vec3(1e-6)), vec3(greaterThan(c, vec3(1.)))), under = mix(vec3(1.), y / max(y - c, vec3(1e-6)), vec3(lessThan(c, vec3(0.))));
    float t = min(min(min(over.x, over.y), over.z), min(min(under.x, under.y), under.z));
    return clamp(y + t * (c - y), 0., 1.);
}
float top3(vec3 c) { return max(c.r, max(c.g, c.b)); }
float low3(vec3 c) { return min(c.r, min(c.g, c.b)); }
float steep(float v, float c) {
    if (c >= 0.) { float g = 1. + .85 * c; return v < .46 ? .46 * pow(max(v, 0.) / .46, g) : 1. - .54 * pow(max(1. - v, 0.) / .54, g); }
    return v - c * .8 * v * (1. - v) * (1. - 2. * v);
}
float curve(float v) { return texture(tones, vec2((clamp(v, 0., 1.) * 1023. + .5) / 1024., .5)).a; }
vec3 toned(vec3 c, float hi, float lo) { float a = top3(c), b = low3(c); return lo + (c - b) * ((hi - lo) / max(a - b, 1e-5)); }

float covers(int i, vec2 s, vec3 lab) {
    vec2 d = (s - place[i].xy) * vec2(min(1., aspect), min(1., 1. / aspect));
    float k; int kind = int(bend[i].w + .5);
    if (kind == 3) k = texture(masks, vec3(s, float(i))).r;
    else if (kind == 2) k = 1. - smoothstep(0., 1., dot(d, place[i].zw));
    else {
        vec2 u = vec2(d.x * bend[i].x + d.y * bend[i].y, -d.x * bend[i].y + d.y * bend[i].x) * place[i].zw;
        k = 1. - smoothstep(1. - bend[i].z, 1., length(u));
        if (kind == 1) { vec3 e = (lab - pick[i].xyz) * vec3(.7, 1., 1.); k *= exp(-dot(e, e) * pick[i].w); }
    }
    return more[i].w > .5 ? 1. - k : k;
}

vec2 layer(int k, vec2 at) { return (at + .5 + float(lookGrid.x) * vec2(k % lookGrid.y, k / lookGrid.y)) / vec2(textureSize(look, 0)); }
vec3 looked(vec3 c) { vec3 q = clamp(c, 0., 1.) * float(lookGrid.x - 1); int k = min(int(q.b), lookGrid.x - 2); return mix(texture(look, layer(k, q.rg)).rgb, texture(look, layer(k + 1, q.rg)).rgb, q.b - float(k)); }

// Read with a cubic spline, in four steps instead of sixteen, because the small picture is much coarser than the photo.
vec3 spilled(vec2 s) {
    vec2 n = vec2(textureSize(bloom, 0)), p = s * n - .5, i = floor(p), f = p - i, g = 1. - f;
    vec2 w0 = g * g * g / 6., w1 = (4. - 6. * f * f + 3. * f * f * f) / 6., w3 = f * f * f / 6., w2 = 1. - w0 - w1 - w3, a = w0 + w1, b = w2 + w3;
    vec2 lo = (i - .5 + w1 / a) / n, hi = (i + 1.5 + w3 / b) / n;
    return (textureLod(bloom, lo, 0.).rgb * a.x + textureLod(bloom, vec2(hi.x, lo.y), 0.).rgb * b.x) * a.y + (textureLod(bloom, vec2(lo.x, hi.y), 0.).rgb * a.x + textureLod(bloom, hi, 0.).rgb * b.x) * b.y;
}

void main() {
    vec2 out01 = tile.xy + at * tile.zw;
    vec3 q3 = toSource * vec3(out01, 1.); vec2 s = q3.xy / q3.z;
    ivec2 n = textureSize(lens, 0), here = ivec2(at * vec2(n));
    vec4 c4 = texelFetch(lens, here, 0); vec3 c = c4.rgb; float l = c4.a;
    vec4 a = texture(wideMap, s), b = texture(closeMap, s);
    float wide = a.x * l + a.y, mid = a.z * l + a.w, close = b.x * l + b.y, clear = clamp(b.z * l + b.w, .1, 1.);

    // The spots add up
    float stops = 0., contrast = 0., hi = highlights, sh = shadows, colour = 0., clar = clarity, shine = glow, fog = haze; vec3 gel = vec3(1.); float shown = 0.;
    if (spots > 0) {
        vec3 lab = toLab(c);
        for (int i = 0; i < spots; i++) {
            float k = covers(i, s, lab);
            stops += k * by1[i].x; contrast += k * by1[i].y; hi += k * by1[i].z; sh += k * by1[i].w; colour += k * by2[i].x; clar += k * by2[i].y; shine += k * by2[i].z; fog += k * by2[i].w;
            gel *= 1. + k * (more[i].rgb - 1.);
            if (i == show) shown = k;
        }
    }

    hi = max(-1.25, hi); sh = min(1.9, sh); fog = clamp(fog, -1., 1.);

    // Detail
    if (clar != 0. || texture_ != 0. || sharpen > 0.) {
        float near = 0., low = 9., high = -9.; int step_ = int(max(1., floor(1. / px + .5)));
        for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { float v = texelFetch(lens, clamp(here + ivec2(x, y) * step_, ivec2(0), n - 1), 0).a; near += v * float((2 - abs(x)) * (2 - abs(y))); low = min(low, v); high = max(high, v); }
        near /= 16.;
        float d = clar * .9 * (l - mid) * (1. - smoothstep(.75, 1., l)) + texture_ * 1.4 * (near - close), rough = high - low;
        if (clar <= 0. && texture_ <= 0.) d = l > mid ? max(d, mid - l) : min(d, mid - l);
        if (sharpen > 0.) { float w = smoothstep(.006, .03, rough) / max(1., px * px), v = l + sharpen * 1.8 * w * (l - near), over = .012 + .25 * rough; d += clamp(v, low - over, high + over) - l; }
        float was = pow(l, 2.4), is = pow(max(l + d, l * .3), 2.4), k = min(6., is / max(was, 1e-7));
        c = c * k + max(0., is - was * k);
    }

    // Haze
    if (fog != 0.) {
        float w = pow(max(wide, 0.), 2.4), ya = dot(air, LUMA);
        if (fog > 0.) { float k = max(.18, 1. - fog * .9 * (1. - clear)); c = max((c - air * (1. - k)) / k, 0.); w = max((w - ya * (1. - k)) / k, 0.); }
        else { float k = -fog * (.25 + .6 * (1. - clear)); c += ((air * .4 + ya * .6) * .85 - c) * k; w += (ya * .85 - w) * k; }
        wide = light(w);
    }

    // Light
    c = max(white * c, 0.) * gel;
    float r = length(out01 * 2. - 1.) / 1.41421, rim = vignette * (vignette < 0. ? 2.2 : 1.3) * smoothstep(.28, 1.05, r), e = exposure + stops, base = wide * exp2(e / 2.4);
    c *= exp2(e + rim + lift(base, sh) + tame(base, hi));
    float up = peak * top3(gel) * exp2(max(0., e + rim + max(0., tame(1., hi)))), most = top3(c);
    if (up > 1.0001 && most > 0.) { vec4 v = shoulder(vec4(c, most), up); c = .5 * c * (v.w / most) + .5 * v.rgb; }

    // Glow
    if (glows > 0. && shine > 0.) { vec3 g = 1. - exp(-min(2., shine) * max(spill * spilled(s), 0.)); c += g * max(1. - c, 0.); }

    // Tone
    c = toFile(clamp(c, 0., 1.));
    if (contrast != 0.) { float k = clamp(contrast, -1., 1.); c = toned(c, steep(top3(c), k), steep(low3(c), k)); }
    c = clamp(toned(c, curve(top3(c)), curve(low3(c))), 0., 1.);
    vec3 at3 = (c * 1023. + .5) / 1024.;
    c = toLinear(vec3(texture(tones, vec2(at3.r, .5)).r, texture(tones, vec2(at3.g, .5)).g, texture(tones, vec2(at3.b, .5)).b));

    // Colour
    vec3 lab = toLab(c); float C = length(lab.yz);
    if (C > 1e-5) {
        float hue = atan(lab.z, lab.y), w = smoothstep(.012, .06, C); vec3 t = texture(hues, vec2(hue / 6.2831853, .5)).rgb;
        float f = (degrees(hue) - 52.) / 20., skin = exp(-f * f * .5), v = vibrance > 0. ? vibrance * .9 * smoothstep(.004, .045, C) * (1. - smoothstep(.06, .26, C)) * (1. - .75 * skin) : vibrance * .75 * (1. - .5 * smoothstep(.05, .25, C));
        float to = hue + w * t.x; lab.x *= 1. + t.z * min(1., C / .16);
        C *= max(0., (1. + v) * (1. + saturation) * (1. + max(-1., colour)) * (1. + w * (t.y - 1.)));
        lab.yz = C * vec2(cos(to), sin(to));
    }
    float L = clamp(lab.x, 0., 1.), wl = 1. - smoothstep(0., gradeEnds.x, L), wh = smoothstep(gradeEnds.y, 1., L), wm = max(0., 1. - wl - wh);
    vec4 g = wl * grade[0] + wm * grade[1] + wh * grade[2];
    lab.yz += g.xy; lab.x = max(0., lab.x + g.z);
    c = toFile(fit(fromLab(lab)));

    if (lookStrength > 0.) c = mix(c, looked(c), lookStrength);

    vec2 dot_ = corner + gl_FragCoord.xy;
    if (grain > 0.) {
        float v = texture(speck, out01 * full / max(full.x, full.y) * grainCells / 256.).r * 2. - 1., y = dot(c, LUMA);
        c += v * grain * .30 * (.35 + 2.6 * y * (1. - y));
    }
    if (show >= 0) c = mix(c, mix(vec3(dot(c, LUMA)) * .7, vec3(1., .64, .08), .62), shown * .78);
    // A hair of noise under one step of the file, so that a clear sky doesn't fall into bands.
    c += (fract(52.9829189 * fract(dot(dot_, vec2(.06711056, .00583715)))) - .5) / 255.;
    o = vec4(clamp(c, 0., 1.), 1.);
}
