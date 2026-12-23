<p align="center">
  <img src="docs/readme/banner.webp" width="860" alt="Find Your Shot. You can tell there's a picture in a scene. This shows you where. A wide, dim meadow at sunrise, with a bright frame around one golden tree.">
</p>

<h1 align="center">Find Your Shot</h1>

<p align="center">
  <strong>A free, open-source camera for Android that shows you where the photo is.</strong>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-ffc145?style=flat-square&labelColor=1e1f1b" alt="Licence: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/android-10%20and%20later-d3d1c4?style=flat-square&labelColor=1e1f1b" alt="Android 10 and later">
  <img src="https://img.shields.io/badge/internet-optional-d3d1c4?style=flat-square&labelColor=1e1f1b" alt="Internet is optional">
  <img src="https://img.shields.io/badge/account-not%20needed-d3d1c4?style=flat-square&labelColor=1e1f1b" alt="No account needed">
</p>

You look at a scene and you can tell there's a picture in it, but not quite where. That feeling is why this app exists.

Point your phone at the whole scene and tap once. A frame appears around the best photo in it and stays pinned there while you turn and zoom. When it fits, the phone buzzes and you take it.

<p align="center">
  <img src="docs/readme/finding.webp" width="300" alt="The app in use. Someone taps Find the shot in front of a misty meadow. A frame appears around a golden tree on the right. The app says Turn right, then A touch up, and the frame moves to the middle until the app says That's it. The photo of the tree is taken and saved.">
</p>

<p align="center"><sub>The real app on a virtual phone, without internet. The turning is sped up.</sub></p>

## What it does

- **Finds the shot** in what the camera sees, or in a photo you already have, and offers a few clearly different ideas.
- **Keeps the frame in place** while you move, with short directions such as "Turn right" and "A touch up".
- **Takes only what is inside the frame**, cut from the full-size photo. It works even if you don't move at all.
- **Tells you why** it chose the frame, in a line you can learn from.
- **Says so** when nothing in the scene stands out, and still shows its best try.

<p align="center">
  <img src="docs/readme/screens.webp" width="860" alt="Three screens of the app. The first asks you to point at the whole scene. The second has a frame around a golden tree in a meadow. The third offers another idea for a canal in Venice.">
</p>

## Install it

The first download is being prepared, and it will appear under [Releases](https://github.com/mdhaarishussain/find-your-shot/releases). Until then you can [build it yourself](#build-it). It isn't in any app store.

It needs Android 10 or later.

## How it picks

| | On the phone | With an AI that can see |
| --- | --- | --- |
| **Internet** | Not needed | Needed for each scan |
| **Account** | None | Your own key for Claude or Gemini |
| **Cost** | Free | The AI service charges your key, or uses its free tier |
| **How good** | Decent | Much better in my tests |

**On the phone**, three small models and a set of composition rules compare about 1,700 possible frames. The rules look for one clear subject, a good place for it, and nothing cut in half.

**With an AI**, you add your own key in Settings. The app then asks Claude or Gemini where the photo is, and follows the answer.

### What leaves your phone

- **Without a key:** nothing.
- **With a key:** each scan sends one small copy of the picture, about 900 pixels on its longer side, straight to Anthropic or Google. Nothing passes through a server of mine, because there isn't one. What they do with it is up to their terms, and on Gemini's free tier Google may use it to improve its products. Read those terms before you make a key. Google's, for example, are for people of 18 and over.
- **Your key** is kept encrypted on the phone. There is no key in this repository or in the app.

There are no ads, no tracking and no sign-in.

## What it can't do yet

- **It is new.** So far it has run on five virtual phones, with Android 13 and 15, and on no real one. If it misbehaves on yours, please [open an issue](https://github.com/mdhaarishussain/find-your-shot/issues).
- **The phone's own picks are hit and miss.** In my tests, judges would have kept about 7 in 10 of them (62 scenes) and all of the AI's (20 other scenes). Those judges were AI too, not people.
- **It only turns and zooms with you.** It won't tell you to crouch, step closer or wait for the light.
- **It works on stills.** There is no video.

## Build it

You need JDK 17, the Android SDK (platform 36) and Python 3.

```bash
pip install torch h5py onnx onnxruntime numpy
python tools/models/convert.py app/src/main/assets/models   # fetches the models from their makers
./gradlew :core:test :app:assembleRelease
```

- **`core`** is plain Java with no Android in it: the frames, the rules, the tracker that keeps the frame pinned, the directions and the link to the AI services. Its tests run on any computer.
- **`app`** is the Android app, in Kotlin with Jetpack Compose, Material 3 and CameraX.
- **`tools/lab`** uses the app on an emulator whose camera can be turned by a script. The script does what the app says until the app says "That's it".

## Help out

You don't have to write code. The most useful thing right now is a scene where the pick was wrong: [open an issue](https://github.com/mdhaarishussain/find-your-shot/issues) with your phone's model, what you pointed at and what you would have framed. Add the photo only if it's yours and you're fine with it being public.

If you do write code, small pull requests are welcome. Run `./gradlew :core:test` first.

## Credits

The phone's own picks rest on three small models that other people made and gave away:

| Model | Made by | Licence | Learned from |
| --- | --- | --- | --- |
| [YOLOX-tiny](https://github.com/Megvii-BaseDetection/YOLOX), finds people, animals and things | Megvii | Apache 2.0 | COCO |
| [Grid Anchor based Image Cropping](https://github.com/HuiZeng/Grid-Anchor-based-Image-Cropping-Pytorch), ranks the frames | Hui Zeng, Lida Li, Zisheng Cao and Lei Zhang, in the [version by lld533](https://github.com/lld533/Grid-Anchor-based-Image-Cropping-Pytorch) | MIT | GAICD |
| [NIMA](https://github.com/idealo/image-quality-assessment), rates the scene | idealo | Apache 2.0 | AVA |

COCO, GAICD and AVA are collections of people's photos with terms of their own. None of those photos are in the app or in this repository.

The rest:

- **Running the models:** [ONNX Runtime](https://github.com/microsoft/onnxruntime) by Microsoft, MIT.
- **Android libraries:** AndroidX, CameraX, Compose and Material 3 by Google, and Kotlin by JetBrains, Apache 2.0.
- **Pictures on this page and the examples in the app:** views from "Spruit Sunrise" and "San Giuseppe Bridge" by [Poly Haven](https://polyhaven.com), and a coffee cup by Rachel Michetti from [scikit-image](https://scikit-image.org), all CC0.

The full licence texts are in [licences](licences).

## Licence

[GNU General Public License, version 3](LICENSE). Use it, change it and share it. If you pass on a changed version, pass on its source too.
