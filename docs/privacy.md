# Privacy

**Without a connected AI, nothing leaves your phone.** The app has no account, no ads, no tracking
and no server of its own.

## What the app may use

| Permission | Why |
| --- | --- |
| Camera | To see the scene and take the photo. You can say no and use photos from your gallery instead |
| Internet | Only to reach Claude or Gemini, and only after you've added a key |
| Vibration | The buzz when the frame fits |

It doesn't ask for your location, your contacts or your whole gallery. When you choose a photo,
Android gives the app that one photo. It saves its own photos in the folder Find Your Shot.

## If you finish a photo

That happens on the phone too, without internet. The app keeps the numbers of your last 60 finishes
and a small picture of each, so that you can open them again. If the phone stops the app while you
work, the unsaved finish is kept until you come back. For a photo that another app shared,
and for a shot whose frame can still be moved, it keeps a copy of its own. All of it is in the app's
private storage, is left out of backups and goes when you remove the app.

The finished copy keeps the date and the camera of your photo. For photos from your gallery, Android
hides the place from the app, so the copy doesn't have it. If another app shares a photo with its place
still in it, the copy keeps that too.

## If you connect Claude or Gemini

- **What is sent:** one copy of the scanned picture for each scan, about 900 pixels on its longer
  side, with a fixed question about where the photo is. When you add or check a key, a short test
  message goes too.
- **Where to:** straight to Anthropic (`api.anthropic.com`) or Google
  (`generativelanguage.googleapis.com`), with your key. Nobody in between sees it.
- **What happens there** is up to the service. On Gemini's free tier, Google may use what you send
  to improve its products, and people may look at it. Read the service's own terms before you make
  a key. Google's, for example, are for people of 18 and over.
- **Your key** is encrypted with a key that Android keeps for the app, and stays on the phone. It
  is left out of backups. **Settings** has a button that removes it.

Think about who is in the picture before you scan with a connected AI.
