"""Uses the app the way a person would, on the test phone, and writes down what happened."""
import json, os, re, subprocess, sys, time
import uiautomator2 as u2

OUT = "lab-out"; PKG = os.environ.get("APP_ID", "com.mdhaarishussain.findyourshot"); ACT = PKG + "/com.mdhaarishussain.findyourshot.MainActivity"; log = []; bad = 0
def sh(*a): return subprocess.run(["adb", "shell", *a], capture_output=True, text=True).stdout
def note(ok, what):
    global bad
    bad += not ok; log.append(("PASS " if ok else "FAIL ") + what); print(log[-1], flush=True); open(f"{OUT}/results.txt", "w").write("\n".join(log) + "\n")
d = u2.connect(); n = [0]
def shot(name): n[0] += 1; d.screenshot(f"{OUT}/{n[0]:02d}-{name}.png")
def has(text, wait=5): return d(textContains=text).exists(timeout=wait)
def tap(text, wait=8):
    e = d(textContains=text)
    if e.exists(timeout=wait): e.click(); return True
    e = d(descriptionContains=text)
    if e.exists(timeout=1): e.click(); return True
    return False
def alive(): return bool(sh("pidof", PKG).strip())
def texts(): return [e.attrib.get("text", "") for e in d.xpath("//*[@text!='']").all() if e.attrib.get("text")] if False else re.findall(r'text="([^"]+)"', d.dump_hierarchy())
def saved(): return [l for l in sh("ls", "-la", "'/sdcard/Pictures/Find Your Shot/'").splitlines() if ".jpg" in l]

def part(f):
    """One part of the visit. If it stops halfway, that is written down and the next part still runs from a fresh start."""
    try: f()
    except Exception as e: note(False, f"{f.__name__} stopped: {type(e).__name__} {str(e)[:140]}"); shot(f"{f.__name__}-stopped"); restart()
def restart(): sh("am", "force-stop", PKG); sh("am", "start", "-W", "-n", ACT); d(text="Find the shot", enabled=True).exists(timeout=20); time.sleep(2)

# 1. first look, and a photo without the camera
def photos():
    sh("am", "start", "-W", "-n", ACT); note(has("Allow the camera", 20), "opens on the welcome page"); time.sleep(1); shot("welcome")
    note(welcome(), "a photo can be tried first"); shot("choose"); e = d(descriptionContains="Example: Canal"); note(e.exists(timeout=5), "examples are offered"); e.click(); t = time.time()
    note(has("Save this photo", 60), "finds a photo in the example"); note(True, f"example took {time.time() - t:.1f} s from tap to frame, the models loading included"); time.sleep(1); shot("canal")
    tap("Another idea"); time.sleep(1); shot("example-second"); tap("Save this photo"); note(has("Saved to your photos", 15), "saves the framed part"); time.sleep(.5); shot("example-saved"); note(len(saved()) == 1, f"the file is in the gallery folder: {saved()}")
    tap("Done"); time.sleep(1)
    for s in ("Meadow", "Coffee"):
        welcome(); example(s); t = time.time(); ok = has("Save this photo", 30); note(ok, f"{s}: frame after {time.time() - t:.1f} s"); time.sleep(1); shot(s.lower()); d.press("back"); time.sleep(1)

# 2. the camera
def pose(**k):
    p = json.load(open("/tmp/pose.json")); p.update(k); json.dump(p, open("/tmp/pose.json.new", "w")); os.replace("/tmp/pose.json.new", "/tmp/pose.json"); return p
steer = os.path.exists("/tmp/pose.json")
def follow(tag, most=45):
    """Does what the app says until it says that it fits."""
    if not steer: return False
    p = json.load(open("/tmp/pose.json")); seen = []
    for k in range(most):
        t = texts(); say = next((x for x in t if x in ("That's it", "Hold still", "Hold steady", "I lost the spot") or re.match(r"(Turn|Tilt|A touch) (left|right|up|down)", x)), ""); seen.append(say)
        if say == "That's it": break
        by = 2.2 if say.startswith("T") else .7; way = say.split()[-1] if say else ""
        if way in ("left", "right"): p = pose(right=p["right"] + (by if way == "right" else -by))
        if way in ("up", "down"): p = pose(down=p["down"] + (by if way == "down" else -by))
        if k in (1, 6): shot(f"{tag}-turning")
        time.sleep(.45)
    open(f"{OUT}/{tag}-said.txt", "w").write("\n".join(seen)); return seen[-1] == "That's it"
def camera():
    note(has("Find the shot", 20), "opens on the camera once it is allowed"); time.sleep(5); shot("camera"); note(not has("The camera didn't start", 1), "the camera starts")
    note(has("AI not connected yet", 2), "says plainly that no AI is connected")
    for i in range(2):
        if steer: pose(right=[0, -8][i], down=[0, 2][i]); time.sleep(3)
        d(text="Find the shot").click(timeout=20); t = time.time(); time.sleep(.5); shot(f"scan{i}-looking"); ok = d(text="Another idea").exists(timeout=25); note(ok, f"scan {i + 1}: a frame after {time.time() - t:.1f} s"); time.sleep(1); shot(f"scan{i}-frame")
        if i == 1: tap("Another idea"); time.sleep(1); shot("scan1-second-idea")
        if steer: note(follow(f"scan{i}"), f"scan {i + 1}: following the words leads to \"That's it\""); shot(f"scan{i}-fits")
        before = len(saved()); d(description="Take the photo").click(); note(has("Saved to your photos", 20), f"scan {i + 1}: the photo is taken and saved"); note(True, f"scan {i + 1}: " + ("the camera lost its photo, so the live picture was kept" if has("smaller live picture", 1.5) else "it is the camera's full-size photo")); time.sleep(1); shot(f"scan{i}-taken"); note(len(saved()) == before + 1, "one new file"); tap("Take another"); time.sleep(2)

# 3. what happens when the scene disappears
def says(what, wait):
    """Reads the whole screen again and again, since a live camera picture never lets the quick look settle."""
    end = time.time() + wait
    while time.time() < end:
        if what in texts(): return True
        time.sleep(.5)
    return False
def gone():
    if not steer: return
    for k in range(8):                                                   # the button sleeps until the camera is awake
        d(text="Find the shot").click(timeout=20)
        if d(text="Cancel").exists(timeout=1.5) or d(text="Another idea").exists(timeout=.5): break
    note(d(text="Another idea").exists(timeout=25), "finds a frame right after opening"); pose(right=70, down=0); time.sleep(4)
    say = next((x for x in texts() if re.match(r"(Turn|Tilt|A touch) ", x) or x == "I lost the spot"), ""); note(say == "Turn left", f"turned far away, it points back ({say})"); shot("far-away")
    pose(right=0); time.sleep(4); say = next((x for x in texts() if re.match(r"(Turn|Tilt|A touch|That|Hold) ?", x)), ""); note(d(text="Another idea").exists() and say != "", f"turned back, the frame is there again ({say})"); shot("back-in-view")
    pose(right=150, jump=True); note(says("I lost the spot", 20), "says so when the scene is gone at once"); shot("lost"); pose(right=0, jump=True); time.sleep(1.5); shot("scene-is-back")
    note(says("Another idea", 8), "finds the scene again by itself")
    pose(jump=False); d.press("back"); time.sleep(1)

# 4. settings
def settings():
    tap("Settings"); time.sleep(1); shot("settings"); tap("Also keep the whole picture"); d.swipe_ext("up", .8); time.sleep(1); tap("Check this phone"); note(d(textContains="Finder:").exists(timeout=60), "the phone check runs"); time.sleep(.5); shot("phone-check")
    rep = [x for x in texts() if "Finder:" in x]; open(f"{OUT}/phone-check.txt", "w").write("\n".join(rep).replace("&#10;", "\n")); d.press("back"); time.sleep(1)
    d(text="Find the shot").click(); d(text="Another idea").exists(timeout=25); time.sleep(1); before = len(saved()); d(description="Take the photo").click(); has("Saved to your photos", 20); time.sleep(1); note(len(saved()) == before + 2, "with the switch on, the whole picture is kept too"); tap("Take another")

# 5. finishing a photo: the suggestion, the tools, comparing, saving, and opening it again
def bar(name, by):
    """Drags a slider by a share of its width, the way a thumb would."""
    e = d(description=name); ok = e.exists(timeout=4)
    if ok: b = e.info["bounds"]; y = (b["top"] + b["bottom"]) // 2; x = (b["left"] + b["right"]) // 2; w = b["right"] - b["left"]; d.swipe(x, y, int(x + w * by), y, .35); time.sleep(.6)
    return ok
def state(name):
    m = re.search(r'content-desc="%s"[^>]*' % re.escape(name), d.dump_hierarchy()); return m.group(0) if m else ""
def ready(wait=25):
    ok = d(description="Save a copy").exists(timeout=wait); end = time.time() + wait
    while time.time() < end and (has("Looking at the photo", .2) or has("Finding a finish", .2) or d(description="Drawing the photo").exists): time.sleep(.3)
    return ok and time.time() < end
def example(name):
    """Chooses one of the app's own photos, which lie under the finishes made before."""
    for _ in range(3):
        e = d(descriptionContains=f"Example: {name}")
        if e.exists(timeout=3): e.click(); return True
        d.swipe_ext("up", .6); time.sleep(.6)
    return False
def welcome():
    """Leaves the welcome page for the page where a photo is chosen. On a small screen its last button lies further down."""
    if d(textContains="Allow the camera").exists(timeout=15) and not d(textContains="Try it on a photo first").exists: d.swipe_ext("up", .8); time.sleep(.6)
    ok = tap("Try it on a photo first", 3) or tap("Use a photo instead", 3); time.sleep(1); return ok
def finish():
    sh("am", "start", "-W", "-n", ACT); time.sleep(1); welcome(); example("Meadow"); has("Save this photo", 60); tap("Save this photo"); has("Saved to your photos", 15); note(tap("Finish it"), "a photo that was just saved can be finished"); t = time.time()
    note(ready(), "the editor opens and has a suggestion"); note(True, f"suggestion after {time.time() - t:.1f} s"); time.sleep(1); shot("finish"); first = texts(); tap("Another idea"); time.sleep(1.2); shot("finish-another"); note(first != texts(), "another idea is another one")
    before = len(saved()); tap("All tools"); time.sleep(.8); shot("tools-light"); note(bar("Exposure", .2), "a slider can be dragged"); shot("tools-exposure"); tap("Undo"); time.sleep(.5); shot("tools-undone")
    e = d(description="Hold to see the photo as it was").info["bounds"]; x, y = (e["left"] + e["right"]) // 2, (e["top"] + e["bottom"]) // 2; d.touch.down(x, y); time.sleep(.8); shot("tools-compare"); note(has("As it was", 1), "holding the button shows the photo as it was"); d.touch.up(x, y)
    for t in ("Colour", "Looks", "Detail", "Crop"): tap(t); time.sleep(1.5); shot(f"tools-{t.lower()}")
    bar("Level", .1); time.sleep(.5); shot("crop-level"); tap("Lines"); time.sleep(.5); tap("Golden spiral"); time.sleep(.5); shot("crop-spiral"); tap("Shape"); time.sleep(.5); tap("1:1"); time.sleep(.8); shot("crop-square")
    tap("Colour"); time.sleep(.6); tap("One colour"); time.sleep(.6); shot("colour-one"); tap("Dark and light"); time.sleep(.6); shot("colour-wheel"); tap("Looks"); time.sleep(1); d(descriptionContains="Look: Late sun").click(); time.sleep(1); shot("look-on")
    t = time.time(); d(text="Save").click(); note(has("Saved as a copy", 60), f"a copy is saved, {time.time() - t:.1f} s"); shot("finish-saved"); note(len(saved()) == before + 1, "one new file, the photo itself is still there")
    tap("Done"); time.sleep(1.5); welcome(); shot("finishes"); e = d(description="A finish you made"); note(e.exists(timeout=5), "the finish is remembered")
    if e.exists: e.click(); note(ready(), "it opens again"); time.sleep(1.5); shot("finish-again"); tap("All tools"); time.sleep(.8); tap("Looks"); time.sleep(1.2); shot("again-looks"); d.press("back"); time.sleep(.8); d.press("back"); time.sleep(1)

# 5b. one part of the photo by itself, and small repairs
def tool(name):
    """Opens a tool. The row under the photo holds more of them than a narrow screen can show."""
    for way in (0, 1, 1, -1, -1, -1):
        if way:
            r = next((d(text=t)[-1].info["bounds"] for t in ("Looks", "Spots", "Light", "Print") if d(text=t).exists), None)
            if not r: break
            y = (r["top"] + r["bottom"]) // 2; w = d.info["displayWidth"]; d.swipe(w * (.5 + .3 * way), y, w * (.5 - .3 * way), y, .35); time.sleep(.7)
        e = d(text=name)
        if e.exists(timeout=1.2): e[-1].click(); time.sleep(1); return True
    return False
def down():
    """Moves the sliders under the photo up, to reach the lower ones."""
    w, h = d.info["displayWidth"], d.info["displayHeight"]; r = d(text="Glow")[-1].info["bounds"] if d(text="Glow").exists else {"top": h * .92}; y = r["top"]; d.swipe(w * .3, y - h * .055, w * .3, y - h * .30, .4); time.sleep(.8)
def pick(name):
    """Taps a choice in the row under the photo, further to the right if need be."""
    for _ in range(3):
        e = d(text=name)
        if e.exists(timeout=2): e.click(); return True
        r = d(text="Colour point").info["bounds"]; y = r["top"]; w = d.info["displayWidth"]; d.swipe(w * .85, y, w * .2, y, .3); time.sleep(.6)
    return False
def view():
    """The photo as it stands on the screen, without the clock above it."""
    i = d.screenshot(); return i.crop((0, int(i.height * .12), i.width, int(i.height * .55))).tobytes()
def spots():
    sh("am", "force-stop", PKG); sh("am", "start", "-W", "-n", ACT); time.sleep(1); welcome(); note(example("Coffee"), "an example can be chosen"); has("Save this photo", 60); tap("Save this photo"); has("Saved to your photos", 15); tap("Finish it"); ready(); time.sleep(1)
    tap("All tools"); time.sleep(.6); note(tool("Spots"), "the spots are there"); time.sleep(2.5); shot("spots-choose"); say = texts(); note(True, f"it offers: {[t for t in say if t in ('Person', 'Cup', 'Bowl', 'Dining table', 'Chair', 'Colour point', 'Circle', 'Straight', 'Brush')]}")
    subject = next((t for t in ("Person", "Cup", "Bowl", "Dining table", "Chair", "Laptop", "Bottle") if t in say), "Circle"); pick(subject); time.sleep(3); shot("spot-reach"); note(bar("Light", .25), f"{subject}: its light can be changed"); time.sleep(1.5); shot("spot-lighter"); d(description="All spots").click(); time.sleep(.8)
    pick("Straight"); time.sleep(1.5); shot("spot-straight"); bar("Light", -.2); time.sleep(1); shot("spot-straight-dark"); d(description="All spots").click(); time.sleep(.8); shot("spots-two")
    pick("Brush"); time.sleep(.8); w = d.info["displayWidth"]; h = d.info["displayHeight"]; d.swipe_points([(w * .3, h * .3), (w * .45, h * .34), (w * .6, h * .3), (w * .7, h * .36)], .12); time.sleep(1.5); shot("spot-brush"); bar("Colour", -.4); time.sleep(1.2); shot("spot-brush-grey"); d(description="All spots").click(); time.sleep(.6)
    note(tool("Repair"), "the repairs are there"); d.click(int(w * .5), int(h * .33)); time.sleep(1.5); shot("repair"); note(has("Another patch", 3), "a tap covers a spot"); tap("Another patch"); time.sleep(1.2); shot("repair-other"); look = view(); d.swipe(int(w * .3), int(h * .36), int(w * .6), int(h * .36), .3); time.sleep(1); note(view() == look, "a sideways finger repairs nothing by mistake")
    before = len(saved()); d(text="Save").click(); note(has("Saved as a copy", 60) and len(saved()) == before + 1, "a copy with spots and repairs is saved"); shot("spots-saved"); tap("Done"); time.sleep(1)

# 5c. what isn't saved yet: stopped by the phone, another photo arriving; and a photo that isn't a JPEG and lies on its side
def hand_over(path, kind):
    """Puts a photo on the phone and lets "another app" open it with this one."""
    name = os.path.basename(path); subprocess.run(["adb", "push", path, "/sdcard/Pictures/"], capture_output=True); sh("content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary"); sh("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", "file:///sdcard/Pictures/" + os.path.basename(path)); time.sleep(3)
    i = re.search(r"_id=(\d+), _display_name=" + re.escape(name), sh("content", "query", "--uri", "content://media/external/images/media", "--projection", "_id:_display_name")); note(bool(i), f"{name} is on the phone")
    if i: sh("am", "start", "-a", "android.intent.action.EDIT", "-t", kind, "-d", f"content://media/external/images/media/{i.group(1)}", "--grant-read-uri-permission", "-n", ACT)
    return bool(i)
def newest(name):
    """Fetches the copy that was saved last."""
    from PIL import Image
    last = sorted(l.split(" Shot ")[-1] for l in saved())[-1]; subprocess.run(["adb", "pull", "/sdcard/Pictures/Find Your Shot/Shot " + last, f"{OUT}/{name}"], capture_output=True); return Image.open(f"{OUT}/{name}")
def unsaved():
    sh("am", "force-stop", PKG); sh("am", "start", "-W", "-n", ACT); time.sleep(1); welcome(); example("Canal"); has("Save this photo", 60); tap("Save this photo"); has("Saved to your photos", 15); tap("Finish it"); ready(); time.sleep(1)
    tap("All tools"); time.sleep(.6); bar("Exposure", .2); tap("Crop"); time.sleep(.6); tap("Shape"); time.sleep(.6)
    for r in ("As taken", "1:1", "4:5", "3:4", "2:3"): tap(r); time.sleep(.5)
    for r in ("Turn", "Mirror", "Turn"): d(text=r).click(); time.sleep(.5)
    note(alive() and d(text="Mirror").exists(timeout=2), "every shape, turning and mirroring work one after the other"); shot("unsaved-crop"); before = len(saved())
    d.press("home"); time.sleep(2.5); sh("am", "kill", PKG); time.sleep(1.5); gone = not alive(); sh("am", "start", "-W", "-n", ACT); ok = d(text="Save").exists(timeout=30); note(gone and ok, f"stopped by the phone in the background, the finish is there again (stopped: {gone})"); time.sleep(2); shot("unsaved-back"); tap("Finish"); note(has("Your own finish", 3), "with the changes that were made"); shot("unsaved-own")
    d.press("home"); time.sleep(2.5); sh("am", "kill", PKG); time.sleep(1.5)
    if hand_over("tools/lab/turned.heic", "image/heic"):
        note(has("Open the other photo?", 30), "stopped once more, a photo from another app doesn't push the unsaved one away"); shot("unsaved-asks"); tap("Save it first"); time.sleep(1); end = time.time() + 60
        while time.time() < end and len(saved()) == before: time.sleep(.5)
        note(len(saved()) == before + 1, "the first one is saved"); time.sleep(2); note(ready(40) and not has("Open the other photo?", .5), "then the other one opens"); time.sleep(1.5); shot("heic")
        d(description="Save a copy").click(); note(has("Saved as a copy", 60), "a HEIC photo can be saved"); i = newest("heic-finished.jpg"); e = i.getexif(); note(i.size == (720, 960), f"it is upright and full size {i.size}"); note(e.get(0x0132) == "2026:11:02 07:15:00" and e.get_ifd(0x8769).get(0x9003) == "2026:11:02 07:15:00", f"it keeps its date ({e.get(0x0132)})"); tap("Done"); time.sleep(1)

# 5d. glow, light on each part, one colour, paper and date
def grey(i):
    """How far a picture is from being grey, 0 for black and white."""
    from PIL import ImageStat
    r, g, b = ImageStat.Stat(i.convert("RGB").resize((64, 64))).mean; p = i.convert("RGB").resize((48, 48)); return sum(max(c) - min(c) for c in (p.getpixel((x, y)) for x in range(48) for y in range(48))) / 48 / 48
def patient():
    """Waits for the finish. The virtual phone with Android 10 gives up on a window when the computer behind it is slow, and then it has to be opened again."""
    if ready(60) and "Finding a finish" not in texts(): return True
    d.press("home"); time.sleep(2); sh("am", "start", "-n", ACT); time.sleep(3); print("     the screen stood still and was opened again"); return ready(60)
def reels():
    sh("am", "force-stop", PKG); sh("am", "start", "-W", "-n", ACT); time.sleep(2)
    for name, own in (("cat", "canal"), ("bulbs", "coffee")):                      # our own test photos when they are here, or else the app's
        if not hand_over(next(p for p in (f"tools/lab/{name}.jpg", f"app/src/main/assets/samples/{own}.jpg") if os.path.exists(p)), "image/jpeg"): continue
        if has("Open the other photo?", 2): tap("Don't save it")
        ok = patient()
        note(ok, f"{name}: open with a suggestion"); time.sleep(1); shot(f"{name}-first"); seen = []
        for k in range(6):
            t = next((x for x in texts() if x in IDEAS), "?"); seen.append(t)
            if t == "Light on each part": shot(f"{name}-parts")
            if len(seen) > 1 and t == seen[0]: break
            tap("Another idea"); time.sleep(1.2)
        note(len(set(seen)) >= 4, f"{name}: ideas {seen}")
    tap("All tools"); time.sleep(.6); note(tool("Glow"), "the glow is there"); time.sleep(.6); shot("glow-start"); look = view(); note(bar("Glow", .55), "it can be turned up"); time.sleep(2); shot("glow-on"); note(view() != look, "and the photo shows it"); look = view(); down(); note(bar("Streaks", .7), "streaks can be turned up"); time.sleep(2.5); shot("glow-streaks"); note(view() != look, "streaks show too")
    note(tool("Spots"), "the spots are there"); time.sleep(1.5); shot("spots-of-idea"); tool("Looks"); time.sleep(2); shot("looks-new")
    if tool("Colour"): tap("One colour"); time.sleep(.6); down(); note(tap("Keep only"), "one colour can stay alone"); time.sleep(1.5); shot("one-colour"); tap("Bring the other colours back"); time.sleep(.6)
    note(tool("Print"), "the paper is there"); tap("Card"); time.sleep(1); note(tap("Date in the corner", 3), "and the date"); time.sleep(1.2); shot("print-card"); tap("Black paper"); time.sleep(1); shot("print-black"); tap("White paper"); time.sleep(.6)
    before = len(saved()); d(text="Save").click(); began = time.time(); note(has("Saved as a copy", 180) and len(saved()) == before + 1, f"a copy with glow, streaks, paper and date is saved ({time.time() - began:.0f} s)"); shot("reels-saved"); i = newest("card.jpg").convert("RGB"); c = [i.getpixel(p) for p in ((3, 3), (i.width - 4, 3), (3, i.height - 4), (i.width - 4, i.height - 4))]; note(all(min(x) > 235 for x in c), f"white paper all around, {i.size}"); tap("Done"); time.sleep(1)
IDEAS = {"Keep it dark", "Let it glow", "Clear the air", "Let in some light", "Truer colours", "More depth", "Calm the bright parts", "Wake the colours", "A light touch", "Light on each part", "Light up the night", "Full colour", "Low sun", "Soft and bright", "Strong shapes", "Cool and quiet", "Black and white", "Light on the cat"}

# 5e. the camera set to a look, and to another brightness
def slider():
    """What the brightness slider looks like, since a script can't read the number on it."""
    b = d(description="Brightness").info["bounds"]; return d.screenshot().crop((b["left"] + 40, b["top"] + 10, b["right"] - 40, b["bottom"] - 10)).tobytes()
def film():
    def middle(): i = d.screenshot(); return i.crop((int(i.width * .2), int(i.height * .15), int(i.width * .8), int(i.height * .5)))
    note(d(text="Find the shot", enabled=True).exists(timeout=25), "the camera is there"); time.sleep(2)
    for _ in range(20):                                                            # the first picture can take a while to come
        was = grey(middle())
        if was > 8: break
        time.sleep(1.5)
    shot("film-none"); note(was > 8, f"the camera shows a picture in colour ({was:.0f})"); d(descriptionStartsWith="Look:").click(); time.sleep(.8); shot("film-choose"); new = int(sh("getprop", "ro.build.version.sdk").strip() or 0) >= 33
    for _ in range(8):
        if d(text="Silver").exists(timeout=1): break
        b = d(text="None").info["bounds"] if d(text="None").exists else None; y = (b["top"] + b["bottom"]) // 2 if b else y0; y0 = y; w = d.info["displayWidth"]; d.swipe(w * .8, y, w * .25, y, .3); time.sleep(.6)
    d(text="Silver").click(); time.sleep(2.5); shot("film-silver"); now = grey(middle()); note(now < 4 if new else now > 8, "the camera's picture turns black and white" if new else "the camera's picture stays as it is on this older phone")
    light = d(description="Brightness").exists(timeout=2); note(light or not new, "the brightness can be set where the camera allows it")
    if light: d(description="Brightness").click(); time.sleep(.8); was = view(); bar("Brightness", -.4); time.sleep(1.5); shot("film-light"); note(view() != was, "and the picture gets darker"); set_to = slider(); d(description="Take the photo").click(); has("Saved to your photos", 25); tap("Take another"); time.sleep(1.5); d(description="Brightness").click(); time.sleep(.8); note(slider() == set_to, "the brightness stays for the next photo"); shot("film-light-again")
    before = len(saved()); d(description="Take the photo").click(); note(has("Saved to your photos", 25), "a photo is taken"); time.sleep(1); shot("film-taken"); note(has("in the look Silver", 3) and len(saved()) == before + 2, "it is saved twice, as it was and in the look")
    c = grey(newest("film.jpg")); note(c < 6, f"the copy is in the look (colour {c:.0f})"); tap("Finish it"); note(patient(), "and it can be finished"); time.sleep(1); shot("film-finish"); note(grey(middle()) < 6, "with the look still on")
    tap("All tools"); time.sleep(.6); tool("Looks"); time.sleep(1.5); d.swipe(d.info["displayWidth"] * .2, d(text="Looks")[-1].info["bounds"]["top"] - 150, d.info["displayWidth"] * .9, d(text="Looks")[-1].info["bounds"]["top"] - 150, .2); time.sleep(1); d(description="Look: None").click(); time.sleep(1.5); d.press("back"); time.sleep(.8); d(text="Another idea").click(timeout=8); time.sleep(2); shot("film-look-off"); note(any(t in IDEAS for t in texts()) and grey(middle()) > 8, "a look that was taken off stays off with another idea")
    d.press("back"); time.sleep(.6); tap("Leave without saving", 2); time.sleep(1); tap("Take another", 3); time.sleep(1)
    d(descriptionStartsWith="Look:").click(); time.sleep(.6)
    for _ in range(8):
        if d(text="None").exists(timeout=1): break
        d.swipe(d.info["displayWidth"] * .25, y0, d.info["displayWidth"] * .8, y0, .3); time.sleep(.5)
    d(text="None").click(); time.sleep(1.5); shot("film-back")

# 6. a full-size photo
def big():
    """A photo of 50 million pixels, handed over by another app."""
    for name in sorted(os.listdir("lab-in")):
        if not hand_over(f"lab-in/{name}", "image/jpeg"): continue
        t = time.time(); note(ready(60), f"{name}: open with a suggestion after {time.time() - t:.1f} s"); time.sleep(1); shot(f"big-{name[:-4]}")
        before = len(saved()); most = 0; t = time.time(); d(description="Save a copy").click(); done = False
        while time.time() - t < 150 and not done: most = max([most] + [int(x) for x in re.findall(r"TOTAL PSS:\s+(\d+)", sh("dumpsys", "meminfo", PKG))]); done = has("Saved as a copy", .2)
        took = time.time() - t; size = newest(f"finished-{name}").size if done else (0, 0); want = {"upright-12.jpg": (3000, 4000), "wide-50.jpg": (8160, 6120)}.get(name); os.remove(f"{OUT}/finished-{name}") if done else None
        note(done and len(saved()) == before + 1 and size == want, f"{name}: saved at full size {size} in {took:.1f} s, at most {most // 1024} MB of memory"); shot(f"big-{name[:-4]}-saved"); tap("Done"); time.sleep(1)

# 7. hiding, coming back and careless tapping
def careless():
    d.press("home"); time.sleep(2); sh("am", "start", "-n", ACT); time.sleep(3); note(alive() and has("Find the shot", 5), "comes back after going home"); shot("back-again")
    sh("monkey", "-p", PKG, "--pct-syskeys", "0", "--pct-appswitch", "0", "--throttle", "60", "-s", "7", "1200"); time.sleep(2)

which = sys.argv[1:] or ["photos", "finish", "spots", "reels", "unsaved", "camera", "gone", "settings", "careless"]; allowed = False
for w in which:
    began = time.time()
    if w not in ("photos", "finish", "spots", "reels", "unsaved") and not allowed: sh("pm", "grant", PKG, "android.permission.CAMERA"); allowed = True; restart()
    part(globals()[w]); print(f"     {w} took {time.time() - began:.0f} s", flush=True)
crash = subprocess.run(["grep", "-c", "FATAL EXCEPTION", f"{OUT}/logcat.txt"], capture_output=True, text=True).stdout.strip(); note(crash == "0", f"no crash in the whole visit ({crash})")
subprocess.run(["adb", "pull", "/sdcard/Pictures/Find Your Shot", f"{OUT}/photos"], capture_output=True); open(f"{OUT}/memory.txt", "w").write(sh("dumpsys", "meminfo", PKG)); sys.exit(1 if bad else 0)
