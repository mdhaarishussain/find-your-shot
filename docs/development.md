# Development

## Setup

You need JDK 17, the Android SDK (platform 36) and Python 3. The models are not in the repository.
A script fetches them from their makers and converts two of them:

```bash
git clone https://github.com/mdhaarishussain/find-your-shot.git
cd find-your-shot
pip install torch h5py onnx onnxruntime numpy
python tools/models/convert.py app/src/main/assets/models
./gradlew :core:test :app:assembleRelease
```

The app is then in `app/build/outputs/apk/release`. It is signed with a throwaway key, so Android
won't install it over a published version. Remove that one first, or build with `-PtestBuild`, which
makes a second app called Find Your Shot test that sits beside it.

## What is where

| Folder | What it holds |
| --- | --- |
| `core` | Plain Java without Android: the frames, the rules, the tracker, the words, the link to the AI services, and in `edit` the colour maths, the suggestions and the JPEG writer. Its tests run on any computer |
| `app` | The Android app, in Kotlin with Jetpack Compose, Material 3 and CameraX. The editor draws with the shaders in `assets/shaders` |
| `tools/models` | Fetches and converts the models |
| `tools/lab` | Uses the app on an emulator whose camera a script can turn |
| `tools/release` | Makes the signing key for a release |
| `tools/pictures` | Draws the pictures in the README |

## Tests

- `./gradlew :core:test` checks the frames, the rules, the tracker, the answers of the AI services and the
  editor's colour maths against published values.
- `tools/lab/run.sh APP CAMERA PARTS` starts an emulator, installs the app and uses it like a person. The
  script does what the app says until the app says "That's it". It is made for the
  [workflow](../.github/workflows/android.yml), which shows how to set up the emulator.

To compare picks before and after a change, use photos you may use, at least 20 of them, and look
at every scene where the pick changed. A few good examples prove nothing.

`develop.frag` and `Develop.java` do the same colour work, one on the graphics chip and one in plain
Java. Change both together. **Check this phone** in the app's settings shows how far apart they are.

## Releases

See [RELEASING.md](../.github/RELEASING.md).
