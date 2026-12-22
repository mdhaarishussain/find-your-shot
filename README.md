# Find Your Shot

A camera that shows you where the photo is.

You can feel that there is a good picture somewhere in a scene, but not where. Point your phone at the whole scene and tap once. A frame appears around the best photo in it and stays pinned there while you turn and zoom. When it fits, the phone buzzes, and you take it.

This is a first test version for Android 10 and later. It is not in any app store.

## What it does

- **Finds the shot** in what the camera sees, or in a photo you already have, and offers a few clearly different ideas.
- **Keeps the frame in place** while you turn, zoom or tilt, with a short instruction such as "Turn right".
- **Takes only what is inside the frame**, cut from the full-size photo, so it works even if you don't move at all.
- **Says so** when nothing in the scene stands out, and still shows its best try.

## Two ways of picking

**On the phone.** Works without internet or an account, and nothing leaves the phone. Three small models score about 1,700 possible frames, and a set of simple rules keeps the subject whole and well placed. These picks are decent rather than great.

**With an AI that can see.** Connect Claude or Gemini in Settings with your own key. Each scan then sends one small picture to that service. The key is stored locked on the phone. There is no key in this repository or in the app.

## Build it

You need JDK 17, the Android SDK (platform 36) and Python 3.

```bash
pip install torch h5py onnx onnxruntime numpy
python tools/models/convert.py app/src/main/assets/models   # fetches the models from their makers
./gradlew :core:test :app:assembleRelease
```

- `core` is plain Java with no Android in it: the frames, the rules, the tracker that keeps the frame pinned, the guidance and the link to the AI services. Its tests run on any computer.
- `app` is the Android app, in Kotlin with Jetpack Compose, Material 3 and CameraX.
- `tools/lab` uses the app on an emulator whose camera can be turned by a script. The script does what the app says until the app says "That's it".

## What it stands on

| Part | From | Licence |
| --- | --- | --- |
| Crop ranking | [Grid Anchor based Image Cropping](https://github.com/HuiZeng/Grid-Anchor-based-Image-Cropping-Pytorch) by Hui Zeng and others, version by [lld533](https://github.com/lld533/Grid-Anchor-based-Image-Cropping-Pytorch) | MIT |
| Photo rating | [NIMA](https://github.com/idealo/image-quality-assessment) by idealo | Apache 2.0 |
| Object finder | [YOLOX](https://github.com/Megvii-BaseDetection/YOLOX) by Megvii | Apache 2.0 |
| Running the models | [ONNX Runtime](https://github.com/microsoft/onnxruntime) by Microsoft | MIT |
| Android libraries | AndroidX, CameraX, Compose | Apache 2.0 |
| Example photos | Views from "San Giuseppe Bridge" and "Spruit Sunrise" by [Poly Haven](https://polyhaven.com), and a coffee cup by Rachel Michetti (from scikit-image) | CC0 |

The model files are not in this repository. The first two models learned from photo collections (GAICD and AVA) with terms of their own. Check those before you publish the app in a store.

## Licence

GNU General Public License, version 3. See [LICENSE](LICENSE).
