# How it picks

The app turns "there's a photo in here somewhere" into a comparison: it lays about 1,700 possible
frames over the scene, scores each one, and shows the best.

## On the phone

1. **Frames.** Three shapes (4:3, 3:4 and square) in seven sizes slide over the picture in small steps.
2. **What people like.** A small model that learned from people's ratings of crops scores every
   frame. It is mostly compared with frames of the same shape and size, so that big frames don't
   win just for being big.
3. **What is there.** A second model finds people, animals and things. One of them becomes the
   subject. Living things count for more than furniture, and several of a kind standing together
   count as one group.
4. **Rules.** A frame gains when it holds the whole subject, places it on a third or in the
   middle, and lets it fill a good part of the picture. It loses when it cuts something in half,
   people above all, or squeezes the subject against an edge.
5. **Size.** A frame that is nearly the whole scene, or only a sliver of it, loses a little.
6. **Is it worth it?** A third model rates the whole scene. Below a fixed line, the app says that
   nothing stands out and shows its best try.

**Another idea** goes to the next best frame that overlaps the earlier ones by less than half.

The code is in [`Finder.java`](../core/src/main/java/com/mdhaarishussain/findyourshot/core/Finder.java) and
[`Rules.java`](../core/src/main/java/com/mdhaarishussain/findyourshot/core/Rules.java).

## With an AI that can see

If you've connected Claude or Gemini, the app sends one small picture and asks for up to three
photos, each with a short reason. It checks every answer: a frame has to lie inside the picture,
have a shape that photos have, and not be too small. The phone works out its own pick at the same
time. If the AI fails or takes longer than 25 seconds, you get that one, and the app says why.

The question it asks is in [`SceneAi.java`](../core/src/main/java/com/mdhaarishussain/findyourshot/core/SceneAi.java).

## Keeping the frame in place

After the scan, the app compares each new camera picture with the one it scanned and works out how
the phone has turned. That moves the frame on the screen, and tells it which words to show. When
the scene is out of sight, it says which way to turn back. When it can't recognise anything for
2.5 seconds, it says "I lost the spot" and keeps looking.

The code is in [`Tracker.java`](../core/src/main/java/com/mdhaarishussain/findyourshot/core/Tracker.java) and
[`Guide.java`](../core/src/main/java/com/mdhaarishussain/findyourshot/core/Guide.java).

## What it can't judge

Whether the moment is right, whether the light will be better in ten minutes, or whether you should
take three steps to the left. It only knows the picture in front of it.
