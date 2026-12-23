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
