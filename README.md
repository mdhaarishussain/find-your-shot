<p align="center">
  <picture>
    <source media="(max-width: 600px)" srcset="docs/assets/readme/banner-phone.webp">
    <img src="docs/assets/readme/banner.webp" width="860" alt="Find Your Shot. You can feel there's a photo here. This shows you where. A wide, dimmed view of a waterfall. One part of it is lit and framed: a person with open arms under a rainbow.">
  </picture>
</p>

<h1 align="center">Find Your Shot</h1>

<p align="center">
  <strong>The free, open-source camera for Android that shows you where the photo is.</strong>
</p>

<p align="center">
  <a href="https://github.com/mdhaarishussain/find-your-shot/actions/workflows/android.yml"><img src="https://img.shields.io/github/actions/workflow/status/mdhaarishussain/find-your-shot/android.yml?branch=main&style=flat-square&label=tests&labelColor=11120f" alt="Tests"></a>
  <a href="https://github.com/mdhaarishussain/find-your-shot/releases/latest"><img src="https://img.shields.io/github/v/release/mdhaarishussain/find-your-shot?style=flat-square&label=release&labelColor=11120f&color=ffc145" alt="Newest release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-ffc145?style=flat-square&labelColor=11120f" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/android-10%20and%20later-ffc145?style=flat-square&labelColor=11120f" alt="Android 10 and later">
  <img src="https://img.shields.io/badge/internet-optional-ffc145?style=flat-square&labelColor=11120f" alt="Internet is optional">
  <img src="https://img.shields.io/badge/account-not%20needed-ffc145?style=flat-square&labelColor=11120f" alt="No account needed">
</p>

<p align="center">
  <a href="https://github.com/mdhaarishussain/find-your-shot/releases/latest"><strong>Download</strong></a> &nbsp;·&nbsp;
  <a href="docs/how-it-picks.md"><strong>How it picks</strong></a> &nbsp;·&nbsp;
  <a href="docs/privacy.md"><strong>Privacy</strong></a> &nbsp;·&nbsp;
  <a href="https://github.com/mdhaarishussain/find-your-shot/issues/new/choose"><strong>Report a wrong pick</strong></a>
</p>

You look at a scene and you can tell there's a picture in it, but not quite where. That
feeling is why this app exists. Point your phone at the whole scene and tap once. A frame
appears around the best photo in it and stays pinned there while you turn and zoom. When it
fits, the phone buzzes and you take it.

## Try it in a minute

**[Download Find Your Shot 0.1.0](https://github.com/mdhaarishussain/find-your-shot/releases/download/v0.1.0/find-your-shot-0.1.0.apk)** (86 MB) on your
Android phone and open the file. Android asks whether your browser may install apps. Allow it for
this once. The notes are on the [release page](https://github.com/mdhaarishussain/find-your-shot/releases/tag/v0.1.0). Then:

<p align="center">
  <picture>
    <source media="(max-width: 600px)" srcset="docs/assets/readme/film-phone.webp">
    <img src="docs/assets/readme/film.webp" width="860" alt="The app in use, beside three steps. Tap once with the whole scene in view: a misty meadow with a golden tree on the right. Follow the words until the frame fits: the app says Turn right and A touch up, then That's it. Take the photo: only the framed tree is saved.">
  </picture>
</p>

<p align="center"><sub>The real app on a virtual phone, without internet. The turning is sped up.</sub></p>

## Find it with the camera

Tap **Find the shot**. The app compares about 1,700 possible frames and pins the best one to
the scene. Then it tells you what to do, one short thing at a time: "Turn right", "A touch
up", "That's it".

<p align="center">
  <img src="docs/assets/readme/view-turn.webp" width="32%" alt="The camera view says Turn right. The frame is around a golden tree at the right edge.">
  <img src="docs/assets/readme/view-up.webp" width="32%" alt="The camera view says A touch up. The tree is nearly in the middle.">
  <img src="docs/assets/readme/view-fits.webp" width="32%" alt="The camera view says That's it. The whole frame has turned amber.">
</p>

- **Don't feel like moving?** Press the shutter anyway. Only what is inside the frame is
  kept, cut from the full-size photo.
- **Don't like the frame?** Tap **Another idea** for a clearly different one.
- **Looked away?** The frame is still there when you come back, and an arrow shows the way.

**Limit:** it only turns and zooms with you. It won't tell you to crouch, step closer or wait
for the light. So far it has run on virtual phones with Android 13 and 15, and on no real one.

## Find it in a photo you have

Pick a photo from your gallery. On the left is the scene with the app's frame, on the right the
photo it keeps. It said: "Zoom in on the boat. It sits in the middle and fills the frame."

<p align="center">
  <img src="docs/assets/readme/kept.webp" width="860" alt="Left: a lake at sunset, dimmed, with a frame around two boats on the shore and the light behind them. Right: only what was inside the frame, as a photo of its own.">
</p>

**Limit:** it can only cut, not add. A small frame out of a small photo stays small.

## What it picks, and why

Six scenes, each with the first pick of the phone's own finder, without internet or an AI
service. In quotes is what the app says.

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/pick-fisherman.webp" alt="A fisherman throws a net from his boat at sunset. The frame holds him and the boat and leaves out the empty water."><br>
      <b>"Zoom in on the person"</b><br>"Right of centre, with open space beside them."
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/pick-gull.webp" alt="A gull in flight. The frame leaves room in front of it."><br>
      <b>"Frame the bird"</b><br>"Left of centre, with open space beside it."
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/pick-peak.webp" alt="A mountain ridge under heavy clouds. The frame holds the one peak that stands clear."><br>
      <b>"Zoom in on this part"</b><br>It keeps the one peak that stands clear of the clouds.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/pick-forest.webp" alt="A dark forest. An upright frame holds the path and the sunbeams on the left."><br>
      <b>"Keep just this part, phone upright"</b><br>It keeps the path and the sunbeams, and leaves the dark half out.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/pick-grass.webp" alt="A field of tall grass. The frame holds one ear of grass in the light."><br>
      <b>"Zoom in on this part"</b><br>It keeps the ears that catch the light.
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/pick-beach.webp" alt="A beach at dusk. The frame holds the rock, the surf and the last light."><br>
      <b>"Zoom in on this part"</b><br>It keeps the rock, the surf and the last of the light.
    </td>
  </tr>
</table>

When it recognises a person, an animal or a thing, it names it and says why the frame works. When
it doesn't, it goes by the picture alone and says only how many frames it compared.

## How 1,877 frames come down to one

<p align="center">
  <img src="docs/assets/readme/sieve.webp" width="860" alt="The same waterfall four times. One: covered in hundreds of thin frames. Two: fewer frames. Three: a couple of dozen frames, and a white box around the person. Four: one frame around the person and the rainbow.">
</p>

1. **Every frame it tries:** three shapes in seven sizes, moved over the picture in small steps.
2. **The 120 that people would like best,** says a small model that learned from people's ratings of crops.
3. **The 24 still on top** once it has found the person, in the white box, and applied its rules: keep
   the subject whole, give it a good place, let it fill the frame.
4. **The one that wins.** The app says: "Zoom in on the person. Right of centre, with open space beside them."

A camera view has a little fewer, about 1,700. [How it picks](docs/how-it-picks.md) explains the rest.

## When it gets it wrong

It does, and you'll notice. It knows 80 kinds of things, and at times it mistakes something else
for one of them. These three are real, too:

<table>
  <tr>
    <td width="33%" valign="top">
      <img src="docs/assets/readme/pick-koala.webp" alt="A koala asleep in a tree, well framed."><br>
      <b>"Frame the teddy bear"</b><br>A good frame around a koala.
    </td>
    <td width="33%" valign="top">
      <img src="docs/assets/readme/pick-bottle.webp" alt="A bottle with a message in it, on the shore, well framed."><br>
      <b>"Frame the banana"</b><br>A good frame around a message in a bottle.
    </td>
    <td width="33%" valign="top">
      <img src="docs/assets/readme/pick-window.webp" alt="A window in a log cabin. The frame cuts off its left side."><br>
      <b>"Frame the bird"</b><br>There is no bird, and the window is cut in two.
    </td>
  </tr>
</table>

When the frame itself is wrong, tap **Another idea**.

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
photos are in the app or in this repository. The photos on this page are free for any use (CC0),
and [Photos](docs/photos.md) names who took them. Everything else the app is built on, with the
full license texts, is in [licences](licences).

<p align="center">
  Made by <a href="https://github.com/mdhaarishussain">Md Haaris Hussain</a>, under the <a href="LICENSE">GPL-3.0 license</a>.
</p>
