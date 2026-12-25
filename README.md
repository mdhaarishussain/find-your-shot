<p align="center">
  <picture>
    <source media="(max-width: 600px)" srcset="docs/assets/readme/banner-phone.webp">
    <img src="docs/assets/readme/banner.webp" width="860" alt="Find Your Shot. You can feel there's a photo here. This shows you where. A wide, dimmed view of a waterfall. One part of it is lit and framed: a person with open arms under a rainbow.">
  </picture>
</p>

<h1 align="center">Find Your Shot</h1>

<p align="center">
  <strong>The free, open-source camera for Android that shows you where the photo is.<br>Then it helps you finish it.</strong>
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
  <a href="docs/how-it-edits.md"><strong>How it edits</strong></a> &nbsp;·&nbsp;
  <a href="docs/privacy.md"><strong>Privacy</strong></a> &nbsp;·&nbsp;
  <a href="https://github.com/mdhaarishussain/find-your-shot/issues/new/choose"><strong>Report a wrong pick</strong></a>
</p>

You look at a scene and you can tell there's a picture in it, but not quite where. That
feeling is why this app exists. Point your phone at the whole scene and tap once. A frame
appears around the best photo in it and stays pinned there while you turn and zoom. When it
fits, the phone buzzes and you take it.

Then comes the other half. The app looks at the photo you took, suggests a finish that suits it
and says why. Light, colour, crop, looks and a brush are one tap behind that, and your photo
itself is never changed.

<p align="center">
  <a href="#find-it-with-the-camera">Find it</a> &nbsp;·&nbsp;
  <a href="#finish-it">Finish it</a> &nbsp;·&nbsp;
  <a href="#every-tool-it-has">Every tool</a> &nbsp;·&nbsp;
  <a href="#lines-that-help">Golden ratio and other lines</a> &nbsp;·&nbsp;
  <a href="#when-it-gets-it-wrong">When it gets it wrong</a> &nbsp;·&nbsp;
  <a href="#keep-it-private">Privacy</a>
</p>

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

## Finish it

Tap **Finish it** under a photo you just took, or open any photo you have. The app measures it the
way a careful person would look at it: is it dark, flat, hazy or tinted, and who is in it? It
corrects only what is off, and tells you what that was.

<p align="center">
  <picture>
    <source media="(max-width: 600px)" srcset="docs/assets/readme/editor-phone.webp">
    <img src="docs/assets/readme/editor.webp" width="860" alt="The editor in use, beside three steps. See its idea, and why it suits the photo: a golden tree in a meadow, with the words More depth. Change what you like, every tool is one tap away: exposure, single colours, a colour wheel, a crop with a golden spiral, and a cup made lighter with the brush. Save a copy, your photo stays as it was.">
  </picture>
</p>

<p align="center"><sub>Real screens of the app on a virtual phone, one after the other.</sub></p>

Four photos, each finished by the app's own code. In quotes is what the app says.

<table>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/finish-road.webp" alt="A forest road. Left half as it was, dark. Right half finished: the sunbeams and the green leaves stand out."><br>
      <b>"Let in some light"</b><br>"The whole photo came out a little dark."
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/finish-coast.webp" alt="A coast seen through clouds. Left half as it was, pale and grey. Right half finished: the clouds have shape and the sea is deeper."><br>
      <b>"More depth"</b><br>"Dark and light lie close together here. This moves them apart."
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/finish-pool.webp" alt="A pool in a green valley. Left half as it was. Right half finished: the hills are a fuller green."><br>
      <b>"Wake the colours"</b><br>"The colours look a little pale."
    </td>
    <td width="50%" valign="top">
      <img src="docs/assets/readme/finish-propeller.webp" alt="The propeller of an old aeroplane. Left half as it was, in colour. Right half in black and white."><br>
      <b>"Black and white"</b>, from <b>Another idea</b><br>"The light and the shapes are strong enough without colour."
    </td>
  </tr>
</table>

- **Too much of it?** One slider, **How much**, takes the finish back a little or all the way.
- **Another mood?** Tap **Another idea**: light on each part, lower sun, softer light, fuller
  colours, a darker sky, cooler shadows, or black and white. A dark night gets lit up. It offers
  only what suits the scene.
- **Changed your mind later?** Your photo is still there, and the last 60 finishes can be opened
  and changed again.

**Limit:** red faces, snow and white skies sometimes look better untouched. Rest a finger on the
photo to see it as it was, and keep the one you like.

## Every tool it has

<p align="center">
  <img src="docs/assets/readme/edit-colour.webp" width="32%" alt="The tool Colour. Under the photo is a colour wheel for the dark, middle and light parts.">
  <img src="docs/assets/readme/edit-crop.webp" width="32%" alt="The tool Crop. The photo is a little tilted, and a golden spiral lies over the part that is kept.">
  <img src="docs/assets/readme/edit-spot.webp" width="32%" alt="The tool Spots. A straight blend makes the lower part of a photo of a cup darker.">
</p>

<p align="center">
  <img src="docs/assets/readme/edit-parts.webp" width="32%" alt="The idea Light on each part. A cat on its back is lighter than the blanket around it.">
  <img src="docs/assets/readme/edit-glow.webp" width="32%" alt="The tool Glow. Light bulbs spill soft light and long streaks into a dark room.">
  <img src="docs/assets/readme/edit-print.webp" width="32%" alt="The tool Print. The same photo has a white border like an instant picture, and the date in orange in its corner.">
</p>

| | Tool | What it can do |
| :---: | --- | --- |
| <img src="docs/assets/readme/tools/finish.svg" width="32" alt=""> | **Finish** | The app's own ideas, with one slider for how much |
| <img src="docs/assets/readme/tools/crop.svg" width="32" alt=""> | **Crop** | Cut, turn, mirror, straighten and make walls upright, or let the finder choose the cut |
| <img src="docs/assets/readme/tools/light.svg" width="32" alt=""> | **Light** | Exposure, contrast, highlights, shadows, whites and blacks, and a curve for all light or for red, green and blue |
| <img src="docs/assets/readme/tools/colour.svg" width="32" alt=""> | **Colour** | Warmth, tint and strength, eight single colours or one colour alone, and colour wheels for the dark, middle and light parts |
| <img src="docs/assets/readme/tools/look.svg" width="32" alt=""> | **Looks** | Seventeen looks made for this app, and any `.cube` file you have |
| <img src="docs/assets/readme/tools/glow.svg" width="32" alt=""> | **Glow** | Soft light around lamps, the sun and shining edges, with streaks if you like |
| <img src="docs/assets/readme/tools/spot.svg" width="32" alt=""> | **Spots** | One part by itself: a person or thing it found, one colour, a circle, a straight blend or a brush |
| <img src="docs/assets/readme/tools/repair.svg" width="32" alt=""> | **Repair** | Covers a speck or a bit of litter with picture from close by. Nothing is made up |
| <img src="docs/assets/readme/tools/detail.svg" width="32" alt=""> | **Detail** | Clarity, texture, haze, sharpening, noise, corners and film grain |
| <img src="docs/assets/readme/tools/print.svg" width="32" alt=""> | **Print** | A paper border and the orange date of a film camera |

A copy is saved at full size, up to 50 million pixels in our tests. [How it edits](docs/how-it-edits.md)
explains the colour work.

**Limit:** RAW files and HDR photos are opened as ordinary ones, and Repair can't take a person or a
power line out of a photo.

## Lines that help

Thirds, the golden ratio, the golden spiral, diagonals or just the middle. Switch them on in the
camera while you look for the shot, or in **Crop** afterwards.

<p align="center">
  <img src="docs/assets/readme/lines.webp" width="860" alt="Four photos with the app's lines over them. Thirds: a fisherman stands on the left line, the sun on the right one. Golden ratio: the horizon lies on the upper line. Golden spiral: it winds into the middle of a white rose. Diagonals: a propeller lies along one of them.">
</p>

A line is a help, not a rule. Tap **Golden spiral** again to turn it into another corner.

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

- **Editing** happens on the phone alone, with or without a key.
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
| **A look in the camera** | Choose a look and a brightness before the shot. The photo is saved as it was and in the look |
| **The saved photo** | Goes into your gallery, in the folder Find Your Shot. The whole picture too, if you ask for it |
| **The finish** | Suggests light and colour that suit the photo, says why, and works without internet |
| **The tools** | Light, curves, colour, looks, glow, crop, one part by itself, small repairs, detail, and a border with the date |
| **The lines** | Thirds, golden ratio, golden spiral, diagonals and middle, in the camera and in the crop |
| **Other apps** | Takes a photo that another app shares or sends for editing |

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

<details>
<summary><strong>How well does it finish?</strong></summary>

<br>

Two AI judges saw 160 photos that the app had not been tuned on, each once untouched and once with
the app's first finish, without knowing which was which:

| What the two judges kept | Photos |
| --- | --- |
| Both kept the finish | 117 of 160, about 7 in 10 |
| Both kept the untouched photo | 19 of 160, about 1 in 8 |
| They disagreed, or saw no difference | 24 of 160 |

The judges were not people, and a few rules were made more careful after the test. The details are
in [Test results](docs/test-results.md).

</details>

## Is it the right tool?

- **Yes** if you want to learn to see the picture in a scene, or want a second opinion before you press the shutter.
- **Yes** if you want one free app from the first look to the finished photo, without an account.
- **Your phone's own camera** suits you better if you already know what you want to frame. Its grid lines are enough.
- **Lightroom or Snapseed** suits you better if you work with RAW files or take large things out of a photo.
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
