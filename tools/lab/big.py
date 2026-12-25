"""Makes two test photos for the test phone: 12 million pixels that lie on their side, the way a phone stores an upright photo, and 50 million pixels. Both say when and where they were taken."""
import os, sys
import numpy as np
from PIL import Image

out = sys.argv[1]; os.makedirs(out, exist_ok=True); here = os.path.dirname(os.path.abspath(__file__)); src = Image.open(f"{here}/../../app/src/main/assets/samples/meadow.jpg").convert("RGB"); rnd = np.random.default_rng(3)
for name, w, h, way in (("upright-12.jpg", 4000, 3000, 6), ("wide-50.jpg", 8160, 6120, 1)):
    b = src.crop((round(src.width * .3), 0, round(src.width * .3) + round(src.height * .75), src.height)).rotate(90, expand=True) if way == 6 else src
    a = np.asarray(b.resize((w, h), Image.BICUBIC)).astype(np.int16); a = np.clip(a + rnd.integers(-6, 7, (h, w, 1), dtype=np.int16), 0, 255).astype(np.uint8); im = Image.fromarray(a)
    e = Image.Exif(); e[0x0112] = way; e[0x010F] = "Test"; e[0x0132] = "2026:11:02 07:15:00"; sub = e.get_ifd(0x8769); sub[0x9003] = "2026:11:02 07:15:00"; sub[0xA002] = w; sub[0xA003] = h
    gps = e.get_ifd(0x8825); gps[1] = "N"; gps[2] = (48.0, 51.0, 30.0); gps[3] = "E"; gps[4] = (2.0, 17.0, 40.0); gps[17] = 271.5; gps[16] = "T"
    im.save(f"{out}/{name}", quality=92, exif=e); print(name, os.path.getsize(f"{out}/{name}"))
