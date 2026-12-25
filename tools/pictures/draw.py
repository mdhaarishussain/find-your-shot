"""Draws the README's pictures into docs/assets/readme.

    python tools/pictures/draw.py SCENES ROBOTO.ttf FILM SCREENS

SCENES is a folder with the free photos named in docs/photos.md and, next to each, what the app's own finder said about it: a .json
file from Picks.java, which runs the app's code. Nothing here chooses a frame. FILM is a folder with the frames of a recording of the app, 0001.png and so on,
12 a second, and steps.txt: the numbers of the frames where the second and the third step begin. For the editor, SCENES also holds
NAME-finished.png, the copy the app's own code makes of NAME.png, and lines.json, the lines of Guides.java for a frame of 3 to 2.
SCREENS is the folder of pictures that tools/lab/drive.py takes of the app while it tries the editor. Roboto, the app's typeface, is
under the SIL Open Font License. The colours, the dimming and the corners are those of the app (Look.kt and FrameLayer.kt).
"""
import json, sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parents[2] / "docs/assets/readme"
NIGHT, CARD, LINE, WHITE, GREY, AMBER, INK = "#11120f", "#1e1f1b", "#3e3f38", "#edebe3", "#b9b7ac", "#ffc145", "#2a1d00"
S = 2  # Drawn at twice the size and shrunk, for smooth edges.


def scene(name, w=None):
    im = Image.open(SCENES / f"{name}.png").convert("RGB"); said = json.loads((SCENES / f"{name}.json").read_text())
    k = (w or im.width) / im.width
    im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS)
    for i in said["ideas"] + said["things"]: i["box"] = [v * k for v in i["box"]]
    said["frames"] = [[v * k for v in f[:4]] + f[4:] for f in said["frames"]]
    return im, said


def font(size, weight=400):
    f = ImageFont.truetype(ROBOTO, round(size)); f.set_variation_by_axes([weight]); return f


def words(d, x, y, text, size, weight=400, fill=WHITE, anchor="ls", tight=0.0):
    f = font(size, weight)
    if not tight: d.text((x, y), text, font=f, fill=fill, anchor=anchor); return
    for i, c in enumerate(text): d.text((x, y), c, font=f, fill=fill, anchor=anchor); x += f.getlength(text[i:i + 2]) - f.getlength(text[i + 1:i + 2]) + tight * size


def rounded(im, r):
    m = Image.new("L", (im.width * 4, im.height * 4), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, m.width - 1, m.height - 1), r * 4, fill=255)
    im = im.convert("RGBA"); im.putalpha(ImageChops.multiply(im.getchannel("A"), m.resize(im.size, Image.LANCZOS))); return im


def layer(size, draw):
    """Something drawn at S times the size, as a see-through picture."""
    o = Image.new("RGBA", (size[0] * S, size[1] * S), (0, 0, 0, 0)); draw(ImageDraw.Draw(o)); return o.resize(size, Image.LANCZOS)


def framed(im, box, unit, dim=.56, fits=False):
    """The app's frame over a picture: everything else dimmed, a thin line and amber corners. unit is one dp in pixels."""
    b = [round(v) for v in box]; out = Image.blend(im, Image.new("RGB", im.size), dim); out.paste(im.crop(b), b[:2]); out = out.convert("RGBA")
    def lines(d):
        x0, y0, x1, y1 = (v * S for v in b); m = 2 * unit * S; x0, y0, x1, y1 = max(x0, m), max(y0, m), min(x1, im.width * S - m), min(y1, im.height * S - m)
        if fits: d.rounded_rectangle((x0 - m, y0 - m, x1 + m, y1 + m), m, outline=AMBER, width=round(2 * m)); return
        d.rectangle((x0, y0, x1, y1), outline=(255, 255, 255, 140), width=round(1.2 * unit * S)); a = min(26 * unit * S, (x1 - x0) * .3, (y1 - y0) * .3)
        for x, y, i, j in ((x0, y0, 1, 1), (x1, y0, -1, 1), (x1, y1, -1, -1), (x0, y1, 1, -1)):
            for p, q in ((x + i * a, y), (x, y + j * a)):
                d.line((x, y, p, q), fill=AMBER, width=round(2 * m)); d.ellipse((p - m, q - m, p + m, q + m), fill=AMBER)
            d.ellipse((x - m, y - m, x + m, y + m), fill=AMBER)
    out.alpha_composite(layer(im.size, lines)); return out


def shade(im, box, strength):
    """Darkens from one side, so that words stay easy to read. box gives the start and the end of the fade, across or down."""
    x0, y0, x1, y1 = box; g = Image.linear_gradient("L") if y0 != y1 else Image.linear_gradient("L").rotate(90)
    a = Image.new("L", im.size, 0); part = (max(1, abs(x1 - x0)) if y0 == y1 else im.width, max(1, abs(y1 - y0)) if y0 != y1 else im.height)
    a.paste(ImageChops.invert(g).resize(part).point(lambda v: round(v * strength)), (min(x0, x1), min(y0, y1)))
    if x0 > 0 and y0 == y1: a.paste(round(255 * strength), (0, 0, x0, im.height))
    dark = Image.new("RGBA", im.size, NIGHT); dark.putalpha(a); im.alpha_composite(dark); return im


def save(im, name, quality=86): im.save(OUT / name, quality=quality, method=6); print(name, im.size, (OUT / name).stat().st_size // 1024, "KB")


def banner():
    im, said = scene("banner", 1720); o = framed(im, said["ideas"][0]["box"], 2.4, .52)
    o = shade(o, (300, 0, 860, 0), .5); d = ImageDraw.Draw(o)
    words(d, 96, 380, "Find Your Shot", 106, 650, tight=-.02)
    words(d, 98, 456, "You can feel there's a photo here.", 40, 400, "#e4e2d8"); words(d, 98, 512, "This shows you where.", 40, 400, "#e4e2d8")
    save(rounded(o, 36), "banner.webp", 88)
    im, said = scene("banner-phone", 1080); o = shade(framed(im, said["ideas"][0]["box"], 3, .52), (0, 0, 0, 500), .7); d = ImageDraw.Draw(o)
    words(d, 72, 200, "Find Your Shot", 128, 650, tight=-.02); words(d, 76, 286, "You can feel there's a photo here.", 52, 400, "#dcdacf"); words(d, 76, 354, "This shows you where.", 52, 400, "#dcdacf")
    save(rounded(o, 44), "banner-phone.webp")


def shared():
    """What a shared link shows. Not in the repository: it goes into Settings, General, Social preview."""
    im, said = scene("shared", 1280); o = shade(framed(im, said["ideas"][0]["box"], 1.9, .52), (200, 0, 640, 0), .5); d = ImageDraw.Draw(o)
    words(d, 64, 296, "Find Your Shot", 82, 650, tight=-.02); words(d, 66, 352, "You can feel there's a photo here.", 31, 400, "#e4e2d8"); words(d, 66, 394, "This shows you where.", 31, 400, "#e4e2d8")
    o.convert("RGB").save("social-preview.jpg", quality=92)


def picks(names):
    """One picture a scene: all of it dimmed, with the app's first pick lit."""
    for n in names:
        im, said = scene(n, 1000); im = im.crop((0, 0, 1000, im.height)); save(rounded(framed(im, said["ideas"][0]["box"], 2.4), 26), f"pick-{n}.webp", 84)


def kept(name):
    """The scene as it was, and the photo that is left when only the frame's inside is kept."""
    im, said = scene(name, 1600); b = [round(v) for v in said["ideas"][0]["box"]]; h = 640; gap = 24; part = im.crop(b); r = part.width / part.height
    left = 1720 - gap - round(h * r); a = im.resize((round(im.width * h / im.height), h), Image.LANCZOS); a = a if a.width <= left else a.resize((left, round(im.height * left / im.width)), Image.LANCZOS)
    h = a.height; right = part.resize((round(h * r), h), Image.LANCZOS); k = a.width / im.width
    o = Image.new("RGBA", (a.width + gap + right.width, h), (0, 0, 0, 0)); o.alpha_composite(rounded(framed(a, [v * k for v in b], 2.4), 26)); o.alpha_composite(rounded(right, 26), (a.width + gap, 0)); save(o, "kept.webp")


def sieve(name):
    """How all the frames come down to one, in four steps, with the finder's own numbers."""
    w = 848; im, said = scene(name, w); fr = said["frames"]; h = im.height; g = 24; o = Image.new("RGBA", (w * 2 + g, h * 2 + g), (0, 0, 0, 0)); thing = max(said["things"], key=lambda t: t["sure"])
    def many(fs, alpha, width=1.0):
        out = Image.blend(im, Image.new("RGB", im.size), .5).convert("RGBA")
        for i in range(0, len(fs), 40):
            for f in fs[i:i + 40]: out.alpha_composite(layer_fast(im.size, f, alpha, width))
        return out
    def layer_fast(size, f, alpha, width):
        t = Image.new("RGBA", size, (255, 193, 69, 0)); ImageDraw.Draw(t).rectangle([max(0, f[0]), max(0, f[1]), min(size[0] - 1, f[2]), min(size[1] - 1, f[3])], outline=(255, 193, 69, alpha), width=round(width)); return t
    liked = sorted(fr, key=lambda f: -f[5])[:120]; best = sorted(fr, key=lambda f: -f[4])[:24]
    p3 = many(best, 120, 2); tb = thing["box"]
    p3.alpha_composite(layer(im.size, lambda d: d.rounded_rectangle([v * S for v in tb], 10 * S, outline="#ffffff", width=3 * S)))
    for i, p in enumerate((many(fr, 26), many(liked, 70, 2), p3, framed(im, said["ideas"][0]["box"], 2.2))):
        p.alpha_composite(layer(im.size, lambda d: (d.ellipse([v * S for v in (24, 24, 84, 84)], fill=AMBER), words(d, 54 * S, 55 * S, str(i + 1), 36 * S, 700, INK, "mm"))))
        o.alpha_composite(rounded(p, 24), ((i % 2) * (w + g), (i // 2) * (h + g)))
    save(o, "sieve.webp", 84); print("compared", said["compared"], "thing", thing["name"], thing["sure"])


def phone(screen, high):
    """A real screen of the app in a plain dark case."""
    k = high / screen.height; s = rounded(screen.resize((round(screen.width * k), high), Image.LANCZOS), 40); b = 11
    o = layer((s.width + 2 * b, high + 2 * b), lambda d: (d.rounded_rectangle((0, 0, (s.width + 2 * b) * S - 1, (high + 2 * b) * S - 1), 50 * S, fill="#050504", outline="#4a4b43", width=3 * S)))
    o.alpha_composite(s, (b, b)); return o


def film():
    fs = sorted(FILM.glob("[0-9]*.png")); two, three = (int(v) for v in (FILM / "steps.txt").read_text().split()); steps = [("Tap once", "with the whole scene in view"), ("Follow the words", "until the frame fits"), ("Take the photo", "only what's inside is kept")]
    for name, w, h, ph, pos in (("film.webp", 1290, 900, 824, (836, 27)), ("film-phone.webp", 760, 1330, 1000, None)):
        base = Image.open(SCENES / "backdrop.png").convert("RGB"); k = max(w / base.width, h / base.height); base = base.resize((round(base.width * k) + 1, round(base.height * k) + 1), Image.LANCZOS).crop((0, 0, w, h))
        base = Image.blend(base, Image.new("RGB", (w, h), NIGHT), .78).convert("RGBA"); out = []
        for i, f in enumerate(fs):
            n = i + 1; on = 0 if n < two else 1 if n < three else 2; o = base.copy()
            def text(d):
                for j, (a, b) in enumerate(steps):
                    if pos: x, y, r, t1, t2 = 88, 236 + j * 172, 32, 50, 31
                    elif j != on: continue
                    else: x, y, r, t1, t2 = 60, 92, 38, 58, 38
                    lit = j == on; c = AMBER if lit else "#5d5c53"
                    d.ellipse([v * S for v in (x, y - r, x + 2 * r, y + r)], fill=c if lit else None, outline=c, width=3 * S); words(d, (x + r) * S, (y + 1) * S, str(j + 1), r * 1.05 * S, 700, INK if lit else "#8b8a80", "mm")
                    words(d, (x + 2 * r + 28) * S, (y + 4) * S, a, t1 * S, 650, WHITE if lit else "#8b8a80", tight=-.01); words(d, (x + 2 * r + 28) * S, (y + t2 + 18) * S, b, t2 * S, 400, "#cfcdc2" if lit else "#6d6c62")
            o.alpha_composite(layer((w, h), text)); p = phone(Image.open(f), ph); o.alpha_composite(p, pos or ((w - p.width) // 2, 230)); out.append(rounded(o, 34))
        out[0].save(OUT / name, save_all=True, append_images=out[1:], duration=[84] * (len(out) - 1) + [2200], loop=0, quality=58, method=6); print(name, out[0].size, len(out), (OUT / name).stat().st_size // 1024, "KB")


def finder_views():
    """What the camera view says on the way: three real moments of the film."""
    for n, frame in (("turn", 62), ("up", 84), ("fits", 128)):
        im = Image.open(FILM / f"{frame:04d}.png").convert("RGB"); save(rounded(im.crop((0, 142, 720, 1102)), 44), f"view-{n}.webp", 84)


def finished(names):
    """A photo as it was on the left, and as the app finished it on the right."""
    for n in names:
        a, b = (Image.open(SCENES / f"{n}{k}.png").convert("RGB") for k in ("", "-finished")); w, h = 1000, round(1000 * a.height / a.width); a, b = a.resize((w, h), Image.LANCZOS), b.resize((w, h), Image.LANCZOS)
        a.paste(b.crop((w // 2, 0, w, h)), (w // 2, 0)); o = a.convert("RGBA")
        def marks(d):
            d.line((w * S // 2, 0, w * S // 2, h * S), fill=AMBER, width=5 * S)
            for x, t, on in ((26, "Before", False), (w // 2 + 26, "After", True)):
                f = font(30 * S, 600); l = f.getlength(t) / S; d.rounded_rectangle([v * S for v in (x, h - 80, x + l + 40, h - 26)], 27 * S, fill=AMBER if on else (17, 18, 15, 215)); d.text(((x + 20) * S, (h - 52) * S), t, font=f, fill=INK if on else WHITE, anchor="lm")
        o.alpha_composite(layer(o.size, marks)); save(rounded(o, 26), f"finish-{n}.webp", 84)


def guides():
    """Four of the app's lines, each over a part of a photo that follows them. The part is x, y and width, from 0 to 1."""
    said = json.loads((SCENES / "lines.json").read_text()); w, h, g = 848, 565, 24; o = Image.new("RGBA", (w * 2 + g, h * 2 + g), (0, 0, 0, 0))
    for i, (n, kind, name, x, y, part) in enumerate((("fisherman", "THIRDS0", "Thirds", 0, 0, 1), ("beach", "GOLDEN0", "Golden ratio", .055, .15, .85), ("blossom", "SPIRAL2", "Golden spiral", .074, .256, .74), ("propeller", "DIAGONALS0", "Diagonals", .03, 0, .97))):
        im = Image.open(SCENES / f"{n}.png").convert("RGB"); W, H = im.size; x0, y0, x1 = x * W, y * H, (x + part) * W; im = im.resize((w, h), Image.LANCZOS, box=(x0, y0, x1, min(H, y0 + (x1 - x0) / 1.5))).convert("RGBA")
        def draw(d, dark):
            for l in said[kind]: d.line([(l[q] * w * S, l[q + 1] * h * S) for q in range(0, len(l), 2)], fill=(0, 0, 0, 90) if dark else (255, 255, 255, 215), width=(6 if dark else 3) * S, joint="curve")
        def label(d):
            f = font(27 * S, 600); r = f.getlength(name) / S; d.rounded_rectangle([v * S for v in (22, h - 72, 22 + r + 38, h - 22)], 25 * S, fill=(17, 18, 15, 215)); d.text((41 * S, (h - 46) * S), name, font=f, fill=WHITE, anchor="lm")
        im.alpha_composite(layer((w, h), lambda d: draw(d, True))); im.alpha_composite(layer((w, h), lambda d: draw(d, False))); im.alpha_composite(layer((w, h), label)); o.alpha_composite(rounded(im, 24), ((i % 2) * (w + g), (i // 2) * (h + g)))
    save(o, "lines.webp", 84)


def screen(name): return Image.open(next(SCREENS.glob(f"[0-9][0-9]-{name}.png"))).convert("RGB")


def editor():
    """Real screens of the editor one after the other, beside three steps."""
    steps = [("See its idea", "and why it suits the photo"), ("Change what you like", "every tool is one tap away"), ("Save a copy", "your photo stays as it was")]
    shown = [(0, "finish", 2100), (0, "finish-another", 1500), (1, "tools-exposure", 1500), (1, "colour-one", 1300), (1, "colour-wheel", 1300), (1, "crop-spiral", 1600), (1, "spot-lighter", 1500), (2, "finish-saved", 2400)]
    for name, w, h, ph, pos in (("editor.webp", 1290, 900, 824, (836, 27)), ("editor-phone.webp", 760, 1330, 1000, None)):
        base = Image.open(SCENES / "backdrop.png").convert("RGB"); k = max(w / base.width, h / base.height); base = base.resize((round(base.width * k) + 1, round(base.height * k) + 1), Image.LANCZOS).crop((0, 0, w, h)); base = Image.blend(base, Image.new("RGB", (w, h), NIGHT), .78).convert("RGBA"); still = []
        for on, n, _ in shown:
            o = base.copy()
            def text(d):
                for j, (a, b) in enumerate(steps):
                    if pos: x, y, r, t1, t2 = 88, 236 + j * 172, 32, 50, 31
                    elif j != on: continue
                    else: x, y, r, t1, t2 = 60, 92, 38, 58, 38
                    lit = j == on; c = AMBER if lit else "#5d5c53"
                    d.ellipse([v * S for v in (x, y - r, x + 2 * r, y + r)], fill=c if lit else None, outline=c, width=3 * S); words(d, (x + r) * S, (y + 1) * S, str(j + 1), r * 1.05 * S, 700, INK if lit else "#8b8a80", "mm")
                    words(d, (x + 2 * r + 28) * S, (y + 4) * S, a, t1 * S, 650, WHITE if lit else "#8b8a80", tight=-.01); words(d, (x + 2 * r + 28) * S, (y + t2 + 18) * S, b, t2 * S, 400, "#cfcdc2" if lit else "#6d6c62")
            o.alpha_composite(layer((w, h), text)); p = phone(screen(n), ph); o.alpha_composite(p, pos or ((w - p.width) // 2, 230)); still.append(rounded(o, 34))
        out, ms = [], []
        for i, (_, _, hold) in enumerate(shown):
            out.append(still[i]); ms.append(hold)
            if i + 1 < len(still):
                for q in (.25, .5, .75): out.append(Image.blend(still[i], still[i + 1], q)); ms.append(70)
        out[0].save(OUT / name, save_all=True, append_images=out[1:], duration=ms, loop=0, quality=74, method=6, kmin=3, kmax=4); print(name, out[0].size, len(out), (OUT / name).stat().st_size // 1024, "KB")


def editor_views():
    """Three tools close up, as they are on the screen."""
    for n, s in (("colour", "colour-wheel"), ("crop", "crop-spiral"), ("spot", "spot-straight-dark")): save(rounded(screen(s).crop((0, 46, 720, 1600)), 44), f"edit-{n}.webp", 84)


def icons():
    """The app's own icons for its tools, in amber on a dark tile, so that they can be seen on a light and on a dark page."""
    from xml.etree import ElementTree
    (OUT / "tools").mkdir(exist_ok=True); A = "{http://schemas.android.com/apk/res/android}"
    for n in ("finish", "crop", "light", "colour", "look", "spot", "repair", "detail"):
        o = [f'<svg xmlns="http://www.w3.org/2000/svg" width="36" height="36" viewBox="-6 -6 36 36"><rect x="-6" y="-6" width="36" height="36" rx="9" fill="{CARD}"/>']
        for q in ElementTree.parse(OUT.parents[2] / f"app/src/main/res/drawable/ic_{n}.xml").getroot().iter("path"):
            fill, line = q.get(A + "fillColor"), q.get(A + "strokeColor"); o.append(f'<path d="{q.get(A + "pathData")}" fill="{AMBER if fill else "none"}"' + (f' stroke="{AMBER}" stroke-width="{q.get(A + "strokeWidth")}" stroke-linecap="round" stroke-linejoin="round"' if line else "") + "/>")
        (OUT / "tools" / f"{n}.svg").write_text("".join(o) + "</svg>\n")


if __name__ == "__main__":
    SCENES, ROBOTO, FILM, SCREENS = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[3]), Path(sys.argv[4]); OUT.mkdir(parents=True, exist_ok=True); todo = sys.argv[5:] or ["banner", "picks", "kept", "sieve", "film", "views", "finished", "guides", "editor", "tools", "icons"]
    if "banner" in todo: banner()
    if "picks" in todo: picks(["fisherman", "gull", "peak", "forest", "grass", "beach", "koala", "bottle", "window"])
    if "kept" in todo: kept("boats")
    if "sieve" in todo: sieve("waterfall")
    if "views" in todo: finder_views()
    if "film" in todo: film()
    if "finished" in todo: finished(["road", "coast", "pool", "propeller"])
    if "guides" in todo: guides()
    if "editor" in todo: editor()
    if "tools" in todo: editor_views()
    if "icons" in todo: icons()
    if "shared" in todo: shared()
