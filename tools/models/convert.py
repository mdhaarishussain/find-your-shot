"""Fetches the three published models from their makers and turns them into the files the app uses.

    pip install torch h5py onnx onnxruntime numpy
    python tools/models/convert.py app/src/main/assets/models

None of the models is kept in this repository. Each download is pinned and checked, so the build always uses the same weights.

crop.onnx    Grid Anchor based Image Cropping (Hui Zeng and others), PyTorch version by lld533, MIT licence
rating.onnx  NIMA aesthetic rating, MobileNet, by idealo internet GmbH, Apache 2.0
things.onnx  YOLOX-tiny object finder by Megvii, Apache 2.0, used as published
"""
import hashlib, pickle, re, sys, types, urllib.request, warnings
from pathlib import Path

import h5py, numpy as np, onnxruntime as ort, torch
from torch import nn
from torch.nn import functional as F

RAW = "https://raw.githubusercontent.com"
SOURCES = {
    "crop.pth": (f"{RAW}/lld533/Grid-Anchor-based-Image-Cropping-Pytorch/f6f925dadaf3c975f84c422ad575e0c92dc87320/pretrained_model/mobilenet_0.625_0.583_0.553_0.525_0.785_0.762_0.748_0.723_0.783_0.806.pth",
                 "54ef7787d9f345834259c18d4bfbd5d95b25307f795a91001669ac2806a139d2"),
    "rating.hdf5": (f"{RAW}/idealo/image-quality-assessment/dceaf7c2d218bc6e80b21d6e147e3b56a21b7f31/models/MobileNet/weights_mobilenet_aesthetic_0.07.hdf5",
                    "e563ad91b3d47410e45f7238f07ab8f6abd1bd0c4b18a4b0af9c681a21a91cb2"),
    "things.onnx": ("https://github.com/Megvii-BaseDetection/YOLOX/releases/download/0.1.1rc0/yolox_tiny.onnx",
                    "427cc366d34e27ff7a03e2899b5e3671425c262ea2291f88bb942bc1cc70b0f7"),
}


def fetch(name, folder):
    url, want = SOURCES[name]; to = folder / name
    if not to.exists(): urllib.request.urlretrieve(url, to)
    got = hashlib.sha256(to.read_bytes()).hexdigest()
    if got != want: sys.exit(f"{name} is not the file it should be ({got})")
    return to


# ---- crop ranking ----

class Block(nn.Module):
    """MobileNet v2's inverted residual block."""
    def __init__(s, i, o, stride, grow):
        super().__init__(); h = i * grow; dw = [nn.Conv2d(h, h, 3, stride, 1, groups=h, bias=False), nn.BatchNorm2d(h), nn.ReLU6(), nn.Conv2d(h, o, 1, bias=False), nn.BatchNorm2d(o)]
        s.conv = nn.Sequential(*(dw if grow == 1 else [nn.Conv2d(i, h, 1, bias=False), nn.BatchNorm2d(h), nn.ReLU6(), *dw])); s.same = stride == 1 and i == o

    def forward(s, x): return x + s.conv(x) if s.same else s.conv(x)


class Crop(nn.Module):
    """Scores many frames of one picture at once. boxes: N x 4 in input pixels."""
    def __init__(s):
        super().__init__(); layers = [nn.Sequential(nn.Conv2d(3, 32, 3, 2, 1, bias=False), nn.BatchNorm2d(32), nn.ReLU6())]; i = 32
        for grow, o, n, stride in ((1, 16, 1, 1), (6, 24, 2, 2), (6, 32, 3, 2), (6, 64, 4, 2), (6, 96, 3, 1), (6, 160, 3, 2), (6, 320, 1, 1)):
            for k in range(n): layers.append(Block(i, o, stride if k == 0 else 1, grow)); i = o
        s.Feat_ext = nn.Module(); s.Feat_ext.feature3 = nn.Sequential(*layers[:7]); s.Feat_ext.feature4 = nn.Sequential(*layers[7:14]); s.Feat_ext.feature5 = nn.Sequential(*layers[14:]); s.DimRed = nn.Conv2d(448, 8, 1)
        step = lambda i, o, k: nn.Sequential(nn.Conv2d(i, o, k), nn.BatchNorm2d(o), nn.ReLU())
        s.FC_layers = nn.Sequential(step(16, 768, 9), step(768, 128, 1), nn.Dropout(.5), nn.Conv2d(128, 1, 1)); s.down = nn.UpsamplingBilinear2d(scale_factor=.5); s.up = nn.UpsamplingBilinear2d(scale_factor=2.)

    def forward(s, x, boxes):
        a = s.Feat_ext.feature3(x); b = s.Feat_ext.feature4(a); c = s.Feat_ext.feature5(b); f = s.DimRed(torch.cat((s.down(a), b, .5 * s.up(c)), 1)); H, W = f.shape[2], f.shape[3]; n = 9; q = boxes / 16.; t = torch.arange(n).float() / (n - 1.)
        # what lies inside each frame: 9 x 9 points from edge to edge, all frames in one tall sheet so that the features are not copied
        gx = (q[:, 0:1] + (q[:, 2:3] - q[:, 0:1]) * t) / (W - 1) * 2 - 1; gy = (q[:, 1:2] + (q[:, 3:4] - q[:, 1:2]) * t) / (H - 1) * 2 - 1
        sheet = torch.stack([gx[:, None, :].expand(-1, n, -1), gy[:, :, None].expand(-1, -1, n)], -1).reshape(1, -1, n, 2); kept = F.grid_sample(f, sheet, align_corners=True).reshape(8, -1, n, n).transpose(0, 1)
        # what each frame leaves out: the whole picture with the frame blanked
        hs = t * (H - 1.001); ws = t * (W - 1.001); whole = F.grid_sample(f, torch.stack([(ws / (W - 1) * 2 - 1)[None, :].expand(n, n), (hs / (H - 1) * 2 - 1)[:, None].expand(n, n)], -1)[None], align_corners=True)
        inside = ((ws[None, :] >= q[:, 0:1]) & (ws[None, :] <= q[:, 2:3]))[:, None, :] & ((hs[None, :] >= q[:, 1:2]) & (hs[None, :] <= q[:, 3:4]))[:, :, None]
        return s.FC_layers(torch.cat((kept, whole * (1 - inside[:, None].float())), 1)).flatten()


def tensors_only(path):
    """Opens the old checkpoint with a reader that refuses anything but plain tensors."""
    fine = {("collections", "OrderedDict"), ("torch._utils", "_rebuild_tensor_v2"), ("torch._utils", "_rebuild_tensor"), ("torch", "FloatStorage"), ("torch", "LongStorage")}

    class Reader(pickle.Unpickler):
        def find_class(s, module, name):
            if (module, name) not in fine: raise pickle.UnpicklingError(f"refused {module}.{name}")
            return super().find_class(module, name)

    m = types.ModuleType("tensors_only"); m.Unpickler = Reader; m.load = lambda f, **k: Reader(f, **k).load(); m.loads = pickle.loads
    return torch.load(path, map_location="cpu", weights_only=False, pickle_module=m)


# ---- photo rating ----

class Rating(nn.Module):
    """Keras MobileNet v1 with a ten-step rating on top, rebuilt so that TensorFlow isn't needed."""
    STEPS = [(32, 64, 1), (64, 128, 2), (128, 128, 1), (128, 256, 2), (256, 256, 1), (256, 512, 2)] + [(512, 512, 1)] * 5 + [(512, 1024, 2), (1024, 1024, 1)]

    def __init__(s, path):
        super().__init__(); w = {}; h5py.File(path, "r").visititems(lambda n, o: w.__setitem__(tuple(n.split("/")[-2:]), np.array(o)) if isinstance(o, h5py.Dataset) else None)
        def get(layer, part): return torch.from_numpy(next(v for (a, b), v in w.items() if a == layer and b.startswith(part)))
        def norm(n, layer): m = nn.BatchNorm2d(n, eps=1e-3); m.weight.data = get(layer, "gamma"); m.bias.data = get(layer, "beta"); m.running_mean = get(layer, "moving_mean"); m.running_var = get(layer, "moving_variance"); return m
        s.c = nn.Conv2d(3, 32, 3, 2, bias=False); s.c.weight.data = get("conv1", "kernel").permute(3, 2, 0, 1); s.n = norm(32, "conv1_bn"); s.dw, s.dn, s.pw, s.pn = (nn.ModuleList() for _ in range(4))
        for k, (i, o, stride) in enumerate(s.STEPS, 1):
            d = nn.Conv2d(i, i, 3, stride, groups=i, bias=False); d.weight.data = get(f"conv_dw_{k}", "depthwise").permute(2, 3, 0, 1); p = nn.Conv2d(i, o, 1, bias=False); p.weight.data = get(f"conv_pw_{k}", "kernel").permute(3, 2, 0, 1)
            s.dw.append(d); s.dn.append(norm(i, f"conv_dw_{k}_bn")); s.pw.append(p); s.pn.append(norm(o, f"conv_pw_{k}_bn"))
        top = next(a for a, _ in w if a.startswith("dense")); s.fc = nn.Linear(1024, 10); s.fc.weight.data = get(top, "kernel").T.contiguous(); s.fc.bias.data = get(top, "bias")

    def forward(s, x):
        x = F.relu6(s.n(s.c(F.pad(x, (0, 1, 0, 1)))))
        for d, dn, p, pn, (_, _, stride) in zip(s.dw, s.dn, s.pw, s.pn, s.STEPS): x = F.relu6(pn(p(F.relu6(dn(d(F.pad(x, (0, 1, 0, 1) if stride == 2 else (1, 1, 1, 1))))))))
        return (torch.softmax(s.fc(x.mean((2, 3))), 1) * torch.arange(1, 11).float()).sum(1)


def main():
    warnings.filterwarnings("ignore"); out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True); kept = Path(sys.argv[2] if len(sys.argv) > 2 else out.parent.parent.parent.parent / "build" / "models"); kept.mkdir(parents=True, exist_ok=True); torch.manual_seed(1)
    crop = Crop().eval(); first = {"3": 0, "4": 7, "5": 14}      # the original numbers its layers straight through
    crop.load_state_dict({re.sub(r"feature(\d)\.0\.(\d+)\.", lambda m: f"feature{m[1]}.{int(m[2]) - first[m[1]]}.", k): v for k, v in tensors_only(fetch("crop.pth", kept)).items()})
    x, b = torch.rand(1, 3, 256, 352), torch.tensor([[0., 0, 200, 200], [30, 20, 300, 200], [10, 5, 100, 130]])
    torch.onnx.export(crop, (x, b), str(out / "crop.onnx"), input_names=["image", "boxes"], output_names=["score"], dynamic_axes={"image": {2: "h", 3: "w"}, "boxes": {0: "n"}, "score": {0: "n"}}, opset_version=17, dynamo=False)
    rating = Rating(fetch("rating.hdf5", kept)).eval(); y = torch.rand(1, 3, 224, 224) * 2 - 1
    torch.onnx.export(rating, (y,), str(out / "rating.onnx"), input_names=["image"], output_names=["score"], opset_version=17, dynamo=False)
    (out / "things.onnx").write_bytes(fetch("things.onnx", kept).read_bytes())
    z = torch.rand(1, 3, 320, 256); c = torch.tensor([[5., 9, 180, 250], [0, 0, 256, 320]])
    with torch.no_grad():
        for name, want, feed in (("crop", crop(z, c), {"image": z.numpy(), "boxes": c.numpy()}), ("rating", rating(y), {"image": y.numpy()})):
            off = float(np.abs(ort.InferenceSession(str(out / f"{name}.onnx")).run(None, feed)[0] - want.numpy()).max())
            if off > 1e-3: sys.exit(f"{name}.onnx differs from the original by {off}")
            print(f"{name}.onnx matches the original (largest difference {off:.1e})")


if __name__ == "__main__": main()
