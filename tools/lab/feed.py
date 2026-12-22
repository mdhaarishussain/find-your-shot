"""Feeds a pretend camera: a panorama, seen through a lens that turns to whatever /tmp/pose.json says (degrees right and down)."""
import fcntl, json, math, struct, sys, time
import cv2
import numpy as np

W, H, FPS, WIDEST = 640, 480, 25, 62
START = {"spruit": 300.0, "san_gi": 272.0}


def load(path):
    p = cv2.imread(path, cv2.IMREAD_UNCHANGED)
    if p.dtype != np.uint8:                                              # high dynamic range: bring it down to what a camera shows
        p = np.clip(p / np.percentile(p, 96) * .85, 0, None); p = (np.clip((p * (1 + p / 4) / (1 + p)) ** (1 / 2.2) * 1.12, 0, 1) * 255).astype(np.uint8)
    return p


class Lens:
    def __init__(s, path): s.p = load(path); s.start = next(v for k, v in START.items() if k in path)

    def view(s, right, down, zoom=1.0, w=W, h=H):
        f = max(w, h) / 2 / math.tan(math.radians(WIDEST) / 2) * zoom; x, y = np.meshgrid((np.arange(w, dtype=np.float32) - w / 2 + .5) / f, (np.arange(h, dtype=np.float32) - h / 2 + .5) / f)
        a, b = math.radians(down), math.radians(s.start + right); y2 = y * math.cos(a) + math.sin(a); z2 = math.cos(a) - y * math.sin(a); x3 = x * math.cos(b) + z2 * math.sin(b); z3 = z2 * math.cos(b) - x * math.sin(b)
        n = np.sqrt(x3 * x3 + y2 * y2 + z3 * z3); PH, PW = s.p.shape[:2]
        return cv2.remap(s.p, ((np.arctan2(x3, z3) / (2 * math.pi) + .5) * PW - .5).astype(np.float32), ((np.arcsin(y2 / n) / math.pi + .5) * PH - .5).astype(np.float32), cv2.INTER_LINEAR, borderMode=cv2.BORDER_WRAP)


if __name__ == "__main__":
    lens = Lens(sys.argv[1]); dev = open(sys.argv[2], "wb", buffering=0)
    fmt = struct.pack("I4x12I", 2, W, H, 0x56595559, 1, W * 2, W * H * 2, 8, 0, 0, 0, 0, 0).ljust(208, b"\0")        # v4l2_format, YUYV
    fcntl.ioctl(dev, 0xC0D05605, bytearray(fmt))
    rng = np.random.default_rng(1); now = {"right": 0.0, "down": 0.0}; k = 0; noise = [rng.integers(-4, 5, (H, W, 3), dtype=np.int16) for _ in range(6)]
    while True:
        t = time.time()
        try: want = json.load(open("/tmp/pose.json"))
        except Exception: want = now
        for n in now: now[n] += max(-1.5, min(1.5, want[n] - now[n]))    # a hand moves smoothly, never in one jump
        k += 1; v = lens.view(now["right"] + .1 * math.sin(k * .7), now["down"] + .1 * math.cos(k * .9)); v = np.clip(v.astype(np.int16) + noise[k % 6], 0, 255).astype(np.uint8)
        dev.write(cv2.cvtColor(v, cv2.COLOR_BGR2YUV_YUYV).tobytes())
        if k % 100 == 0: print(f"{1 / max(1e-3, time.time() - t):.0f} pictures a second possible", now, flush=True)
        time.sleep(max(0, 1 / FPS - (time.time() - t)))
