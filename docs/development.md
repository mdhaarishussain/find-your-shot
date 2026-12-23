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
won't install it over a published version. Remove that one first.

## What is where

| Folder | What it holds |
| --- | --- |
| `core` | Plain Java without Android: the frames, the rules, the tracker, the words and the link to the AI services. Its tests run on any computer |
| `app` | The Android app, in Kotlin with Jetpack Compose, Material 3 and CameraX |
| `tools/models` | Fetches and converts the models |
| `tools/lab` | Uses the app on an emulator whose camera a script can turn |
| `tools/release` | Makes the signing key for a release |
| `tools/pictures` | Draws the pictures in the README |

## Tests

- `./gradlew :core:test` checks the frames, the rules, the tracker and the answers of the AI services.
- `tools/lab/run.sh APP CAMERA PARTS` starts an emulator, installs the app and uses it like a person. The
  script does what the app says until the app says "That's it". It is made for the
  [workflow](../.github/workflows/android.yml), which shows how to set up the emulator.

To compare picks before and after a change, use photos you may use, at least 20 of them, and look
at every scene where the pick changed. A few good examples prove nothing.

## Releases

See [RELEASING.md](../.github/RELEASING.md).
