# How it edits

The editor is the half after the click. It works on a photo you just took and on any photo from
the gallery, and all of it happens on the phone.

## Your photo stays as it is

An edit is a list of numbers. The app keeps that list and draws a copy with it when you save. That
is why you can undo everything, open a finish again next month and change it, or take a finish
along to another photo. The app remembers the last 60 finishes.

## The first idea

When a photo opens, the app measures a small copy of it the way a careful person would look at it:

1. Is it dark, flat, hazy or tinted? Are the bright parts close to plain white?
2. Who or what is in it, and is that part darker than the rest? This uses the same object finder
   that finds the shot.
3. Is it a night scene or an evening sky? Then the dark and the warm light stay.

It corrects only what is off, looks at its own result and corrects again, up to four times. It
never makes more of the photo plain white or plain black than a trace. The name and the sentence on
the screen come from the largest correction.

**Another idea** lights each part by itself, where the photo has a clear subject, a lamp or a
horizon: the subject gets lighter, the foreground and the sky step back, and the lamp or the horizon
keeps the light. The parts it made lie under **Spots**, where each can be changed or taken away.

After that it changes the mood: lower sun, softer light, fuller colours, a darker sky, cooler
shadows, or black and white. A dark night gets lit up. Only moods that suit the scene are offered. There is no model
in this and nothing was learned from other people's photos. It is a set of rules, and they are all
in `core/.../edit/Finishes.java`.

## The tools

| Tool | What it can do |
| --- | --- |
| Crop | Cut, turn, mirror, straighten, make walls upright, or let the finder choose the cut. Lines to help: thirds, golden ratio, golden spiral, diagonals, middle |
| Light | Exposure, contrast, highlights, shadows, whites, blacks, and a curve for all light or for red, green and blue |
| Colour | Warmth, green to pink, quiet colours, all colours, eight single colours or one colour alone, and colour wheels for the dark, middle and light parts |
| Looks | Seventeen looks made for this app, and any `.cube` file you have |
| Glow | Soft light around lamps, the sun and shining edges: how strong, how warm, how far, and which lights. Streaks at any angle |
| Spots | One part by itself: a person or thing the app found, a colour point, a circle, a straight blend or a brush |
| Repair | Covers a small blemish with picture from close by. Nothing is made up |
| Detail | Clarity, texture, haze, sharpening, noise, corners and film grain |
| Print | A thin, wide or card border in white or black, and the day the photo was taken in the corner |

The looks are in the camera too. On Android 13 and newer the camera shows the look while you aim. On
older phones it shows once the photo is taken. Either way the photo is saved twice, as it was and in
the look.

A double tap on a slider puts it back. Resting a finger on the photo shows it as it was.

## The colour work

- The photo is turned into real light first, in 16-bit numbers on the graphics chip (OpenGL ES 3).
  Brightness is judged by a simple power of light, and colour in
  [Oklab](https://bottosson.github.io/posts/oklab/).
- Brighter shadows and calmer highlights look at the surroundings of each pixel, found with a
  [guided filter](https://kaiminghe.github.io/eccv10/), so that edges get no glowing rims. Haze is
  estimated with the [dark channel](https://kaiminghe.github.io/publications/pami10dehaze.pdf).
- Glow is worked out in real light, before anything is made darker or brighter for the screen. Only
  light well above its surroundings spills, so a white sky doesn't turn into fog. The soft picture
  is made once on the processor (`Bloom.java`) and laid over the photo by the graphics chip.
- A person or thing is cut out without another model: the colours inside and around its box are
  learned as small groups, and the outline settles along the edges of the photo.
- The screen and the saved copy are drawn by the same four small programs in
  `app/src/main/assets/shaders`. `Develop.java` does the same work in plain Java, and the phone
  check in **Settings** compares the two on your phone.
- A copy is saved in strips, so a photo of 50 million pixels needs no more memory than a small one.
  The app writes the JPEG itself, at quality 95 with full colour.

## What it can't do

- It reads and writes ordinary JPEG colours (sRGB). RAW files and HDR photos are opened as ordinary
  ones.
- Repairs work for specks, spots and litter, not for a person or a power line across a pattern.
- The outline of a person or thing is a good start, not a perfect one. The brush adds and rubs out.
- For photos from the gallery, the finished copy doesn't say where the photo was taken. Android hides
  that from apps that don't ask for your places, and this app doesn't ask.
