<p align="center">
  <img src="docs/assets/readme/banner.png" width="860" alt="Find Your Shot. You can tell there's a picture here. This camera shows you where. A drawn phone stands in a pale landscape and frames a golden tree.">
</p>

<h1 align="center">Find Your Shot</h1>

<p align="center">
  <strong>The free, open-source camera for Android that shows you where the photo is.</strong>
</p>

<p align="center">
  <a href="https://github.com/mdhaarishussain/find-your-shot/actions/workflows/android.yml"><img src="https://img.shields.io/github/actions/workflow/status/mdhaarishussain/find-your-shot/android.yml?branch=main&style=flat-square&label=tests&labelColor=1c2233" alt="Tests"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-b5d3f5?style=flat-square&labelColor=1c2233" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/android-10%20and%20later-b4e2cb?style=flat-square&labelColor=1c2233" alt="Android 10 and later">
  <img src="https://img.shields.io/badge/internet-optional-f5e198?style=flat-square&labelColor=1c2233" alt="Internet is optional">
  <img src="https://img.shields.io/badge/account-not%20needed-f9c0a4?style=flat-square&labelColor=1c2233" alt="No account needed">
</p>

<p align="center">
  <a href="https://github.com/mdhaarishussain/find-your-shot/releases"><strong>Releases</strong></a> &nbsp;·&nbsp;
  <a href="docs/how-it-picks.md"><strong>How it picks</strong></a> &nbsp;·&nbsp;
  <a href="docs/privacy.md"><strong>Privacy</strong></a> &nbsp;·&nbsp;
  <a href="https://github.com/mdhaarishussain/find-your-shot/issues/new/choose"><strong>Report a wrong pick</strong></a>
</p>

You look at a scene and you can tell there's a picture in it, but not quite where. That
feeling is why this app exists. Point your phone at the whole scene and tap once. A frame
appears around the best photo in it and stays pinned there while you turn and zoom. When it
fits, the phone buzzes and you take it.

<p align="center">
  <a href="#find-it-with-the-camera"><img src="docs/assets/readme/card-camera.webp" width="49%" alt="Point the camera and follow the frame"></a>
  <a href="#find-it-in-a-photo-you-have"><img src="docs/assets/readme/card-photo.webp" width="49%" alt="Use a photo you already have"></a>
  <a href="#ask-an-ai-that-can-see"><img src="docs/assets/readme/card-ai.webp" width="49%" alt="Ask an AI: Claude or Gemini, with your key"></a>
  <a href="#keep-it-private"><img src="docs/assets/readme/card-private.webp" width="49%" alt="Keep it private: no account, no internet needed"></a>
</p>

## Try it in a minute

The first download is being prepared, and it will appear under
[Releases](https://github.com/mdhaarishussain/find-your-shot/releases). Until then you can
[build it yourself](docs/development.md). Then:

<p align="center">
  <img src="docs/assets/readme/film.webp" width="860" alt="The app in use, beside three steps. Tap once with the whole scene in view: a misty meadow with a golden tree on the right. Follow the words until the frame fits: the app says Turn right and A touch up, then That's it. Take the photo: only the framed tree is saved.">
</p>

<p align="center"><sub>The real app on a virtual phone, without internet. The turning is sped up.</sub></p>

## Find it with the camera

Tap **Find the shot**. The app compares about 1,700 possible frames and pins the best one to
the scene. Then it tells you what to do, one short thing at a time: "Turn right", "A touch
up", "That's it".

- **Don't feel like moving?** Press the shutter anyway. Only what is inside the frame is
  kept, cut from the full-size photo.
- **Don't like the frame?** Tap **Another idea** for a clearly different one.
- **Looked away?** The frame is still there when you come back, and an arrow shows the way.

**Limit:** it only turns and zooms with you. It won't tell you to crouch, step closer or wait
for the light. So far it has run on virtual phones with Android 13 and 15, and on no real one.

## Find it in a photo you have

Pick a photo from your gallery. The app frames the picture inside it and says why, in a line
you can learn from:

<p align="center">
  <img src="docs/assets/readme/photos.webp" width="860" alt="Three screens of the app. The first lets you choose a photo or an example. The second has a frame around a golden tree in a meadow and says Keep just this part. The third has a frame around a canal in Venice and says Frame the boat, right of centre, with open space beside it.">
</p>

**Limit:** it can only cut, not add. A small frame out of a small photo stays small.

## Ask an AI that can see

The phone's own picks are decent. An AI that looks at the scene does much better in our tests.
Add your own key for Claude or Gemini in **Settings**, and each scan asks it instead.

- **It costs what the service charges your key.** With Claude's default model that is roughly
  one to two US cents a scan. Gemini has a free tier with limits.
- **If the AI can't be reached,** the phone picks by itself.

**Limit:** "much better" comes from 20 scenes, and the judges were AI too, not people. See
[the test results](docs/test-results.md).

## Keep it private

Without a key, nothing leaves your phone. The app has no ads, no tracking and no sign-in.

- **With a key,** each scan sends one small copy of the picture, about 900 pixels on its
  longer side, straight to Anthropic or Google. There is no server in between.
- **Your key** is kept encrypted on the phone. There is none in the app or in this repository.

**Limit:** what Anthropic or Google does with a picture is up to their terms. On Gemini's free
tier, Google may use it to improve its products. See [Privacy](docs/privacy.md).

## What it does

| Part | What it does |
| --- | --- |
| **The finder** | Looks for one clear subject, a good place for it, and nothing cut in half. Works without internet |
| **The pinned frame** | Follows the scene while the phone turns, tilts and zooms, so the frame stays on its subject |
| **The words** | One short direction at a time, then a buzz when the frame fits |
| **Other ideas** | Offers further frames that are clearly different from the first |
| **Honest answers** | Says so when nothing in the scene stands out, and still shows its best try |
| **The saved photo** | Goes into your gallery, in the folder Find Your Shot. The whole picture too, if you ask for it |

<details>
<summary><strong>How well does it pick?</strong></summary>

<br>

Two AI judges looked at the picks without knowing where they came from. They would have kept:

| Who picked | Scenes | Worth keeping |
| --- | --- | --- |
| The phone by itself | 62 | 87 of 124 votes, about 7 in 10 |
| An AI that looks at the scene | 20 others | 40 of 40 votes |

The scenes were different and the judges were not people, so read this as a direction, not as
a score. The details are in [Test results](docs/test-results.md).

</details>

## Is it the right tool?

- **Yes** if you want to learn to see the picture in a scene, or want a second opinion before you press the shutter.
- **Your phone's own camera** suits you better if you already know what you want to frame. Its grid lines are enough.
- **A photo editor** suits colour, light and fine retouching. This app only cuts.
- **On an iPhone?** This one is for Android only. [Framed](https://shootframed.com/) has a similar idea there.

## Contributing

You don't have to write code. The most useful thing is a scene where the pick was wrong: the
[issue form](https://github.com/mdhaarishussain/find-your-shot/issues/new/choose) asks what you
pointed at and what you would have framed. For code, start with
[CONTRIBUTING.md](CONTRIBUTING.md) and the [code of conduct](CODE_OF_CONDUCT.md).

Found a security hole? Please report it privately, as the [security policy](SECURITY.md)
describes.

## Credits

The phone's own picks rest on three small models that other people made and gave away:

| Model | Made by | License | Learned from |
| --- | --- | --- | --- |
| [YOLOX-tiny](https://github.com/Megvii-BaseDetection/YOLOX), finds people, animals and things | Megvii | Apache 2.0 | COCO |
| [Grid Anchor based Image Cropping](https://github.com/HuiZeng/Grid-Anchor-based-Image-Cropping-Pytorch), ranks the frames | Hui Zeng, Lida Li, Zisheng Cao and Lei Zhang, in the [version by lld533](https://github.com/lld533/Grid-Anchor-based-Image-Cropping-Pytorch) | MIT | GAICD |
| [NIMA](https://github.com/idealo/image-quality-assessment), rates the scene | idealo | Apache 2.0 | AVA |

COCO, GAICD and AVA are collections of people's photos with terms of their own. None of those
photos are in the app or in this repository. The pictures on this page are drawn, or show views
by [Poly Haven](https://polyhaven.com) (CC0). Everything else the app is built on, with the full
license texts, is in [docs/licences](docs/licences).

<p align="center">
  Made by <a href="https://github.com/mdhaarishussain">Md Haaris Hussain</a>, under the <a href="LICENSE">GPL-3.0 license</a>.
</p>
