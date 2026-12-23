# Test results

All of this was measured on computers and virtual phones in December 2026. No real phone and no
human judge has had a say yet.

## Do the picks look good?

Two AI judges looked at the framed pictures without knowing how each was made. For every picture,
each said whether it was worth keeping.

| Who picked | Scenes | Worth keeping |
| --- | --- | --- |
| The phone, first round | 24 | 31 of 48 votes |
| The phone, second round, new scenes | 38 | 56 of 76 votes |
| An AI that looks at the scene | 20 others | 40 of 40 votes |

Most scenes were everyday photos from the COCO collection, which are not published here. The rounds used
different scenes, so the rows show a direction and can't be compared exactly.

## Does it know when there is nothing to see?

On 37 scenes that were not used to set it, the app was right 29 times about whether there was a
photo worth taking.

## Does the frame stay in place?

In 28 simulated turns of a camera, the frame held its place in 27.

## Does the app work?

Every change runs on five virtual phones with Android 13 and 15 before it counts. A script uses the app
like a person: it opens it, scans, follows the words until the app says "That's it", takes the
photo, looks away and comes back, opens the settings, and then taps around at random 1,200 times.
The results of the latest run are under [Actions](https://github.com/mdhaarishussain/find-your-shot/actions/workflows/android.yml).

## What hasn't been measured

- Speed, heat and battery on a real phone
- How the picks look to people, and to photographers
- Dark scenes, fast movement, and phones with unusual cameras
