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

## Would other rules pick better?

The golden ratio, lines that lead to the subject, symmetry, and contrast between two subjects were
each tried as an extra rule for the finder, on 191 photos that were not used to build them. Two AI
judges compared the first pick with and without the rule wherever it changed, 181 pairs in all,
without knowing which was which.

| Rule | Picks changed | Wins | Losses |
| --- | --- | --- | --- |
| Golden ratio instead of thirds | 115 | 85 | 87 |
| Leading lines | 10 | 12 | 5 |
| Symmetry | 22 | 17 | 22 |
| Two subjects | 18 | 17 | 14 |

Every changed pick was judged twice, and "no difference" is left out. None won clearly, so none is in the
finder. Leading lines looked promising, but they changed too few
photos to tell. The golden ratio is in the app as lines you can lay over the camera and the crop.

## Is the first finish better than the untouched photo?

160 photos that were not used to build it: 107 straight from the cameras and phones of many people,
and 53 everyday photos from COCO. Two AI judges saw each photo twice, as it was and with the first
idea at full strength, in a random order, and said which one they would keep.

| | Photos |
| --- | --- |
| Both judges kept the finish | 117 |
| Both kept the untouched photo | 19 |
| The judges disagreed, or saw no difference | 24 |

It lost most often on faces that were red already, on snow and on white skies. In a first round on
122 other photos the finish won 96 times. Purple shadows, neon leaves and dirty white skies were
fixed after that. Since the final round, guards were added for plain backgrounds, icy whites and white
pages. They change the idea for 3 of the 160 photos.

The moods behind **Another idea** are a matter of taste, and the judges kept them about as often as
the untouched photo (41 to 33). They liked lower sun and softer light most, and black and white
least. After that the moods were made a little milder, which was not tested again.

Two ideas were added later and tested the same way, with one AI judge and only on photos where the
app offers them.

| Idea | Kept the idea | Kept the untouched photo |
| --- | --- | --- |
| Light on each part, 44 photos nobody had judged before | 29 | 15 |
| Light up the night, 30 dark photos | 28 | 2 |

The first version of both lost, because it put a glow where no lamp was. Some of the dark photos were
used while the night idea was being set, so its number is kinder than it should be.

## Does it find outlines?

On 111 photos with outlines drawn by people, the app's outline of the main person or thing covered
the right part to 67% on average (overlap divided by union), against 55% for the well-known GrabCut
method and 60% for the plain box.

## Does the frame stay in place?

In 28 simulated turns of a camera, the frame held its place in 27.

## Does the app work?

Every change runs on ten virtual phones with Android 10, 13 and 15 before it counts. A script uses the app
like a person: it opens it, scans, follows the words until the app says "That's it", takes the
photo, looks away and comes back, opens the settings, and then taps around at random 1,200 times.
It also finishes photos: it opens, changes, compares, saves and opens them again, on a small screen
too. It stops the app halfway and checks that the unsaved finish is still there, and it finishes a
HEIC photo that lies on its side. A photo of 50 million pixels was saved at full size in 12 to 28
seconds there, depending on the computer behind the virtual phone, with the app never using more
than 300 MB of memory.
The newer tools were tried the same way, on Android 10 too: glow, one colour, border and date, and a
look in the camera. On the virtual phone with Android 10 the picture stood still when the first photo
was opened, and moved again after leaving the app and coming back. We don't know whether real phones
do that.
The results of the latest run are under [Actions](https://github.com/mdhaarishussain/find-your-shot/actions/workflows/android.yml).

## What hasn't been measured

- Speed, heat and battery on a real phone, and how its graphics chip draws the colours
- How the picks and the finishes look to people, and to photographers
- Dark scenes, fast movement, and phones with unusual cameras
