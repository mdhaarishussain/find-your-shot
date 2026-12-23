"""Uses the app the way a person would, on the test phone, and writes down what happened."""
import json, os, re, subprocess, sys, time
import uiautomator2 as u2

OUT = "lab-out"; PKG = "com.mdhaarishussain.findyourshot"; log = []; bad = 0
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
def restart(): sh("am", "force-stop", PKG); sh("am", "start", "-W", "-n", f"{PKG}/.MainActivity"); d(text="Find the shot", enabled=True).exists(timeout=20); time.sleep(2)

# 1. first look, and a photo without the camera
def photos():
    sh("am", "start", "-W", "-n", f"{PKG}/.MainActivity"); note(has("Allow the camera", 20), "opens on the welcome page"); time.sleep(1); shot("welcome")
    tap("Try it on a photo first"); time.sleep(1.5); shot("choose"); e = d(descriptionContains="Example: Canal"); note(e.exists(timeout=5), "examples are offered"); e.click(); t = time.time()
    note(has("Save this photo", 60), "finds a photo in the example"); note(True, f"example took {time.time() - t:.1f} s from tap to frame, the models loading included"); time.sleep(1); shot("canal")
    tap("Another idea"); time.sleep(1); shot("example-second"); tap("Save this photo"); note(has("Saved to your photos", 15), "saves the framed part"); time.sleep(.5); shot("example-saved"); note(len(saved()) == 1, f"the file is in the gallery folder: {saved()}")
    tap("Done"); time.sleep(1)
    for s in ("Meadow", "Coffee"):
        tap("Try it on a photo first") or tap("Use a photo instead"); time.sleep(1); d(descriptionContains=f"Example: {s}").click(); t = time.time(); ok = has("Save this photo", 30); note(ok, f"{s}: frame after {time.time() - t:.1f} s"); time.sleep(1); shot(s.lower()); d.press("back"); time.sleep(1)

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

# 5. hiding, coming back and careless tapping
def careless():
    d.press("home"); time.sleep(2); sh("am", "start", "-n", f"{PKG}/.MainActivity"); time.sleep(3); note(alive() and has("Find the shot", 5), "comes back after going home"); shot("back-again")
    sh("monkey", "-p", PKG, "--pct-syskeys", "0", "--pct-appswitch", "0", "--throttle", "60", "-s", "7", "1200"); time.sleep(2)

which = sys.argv[1:] or ["photos", "camera", "gone", "settings", "careless"]; allowed = False
for w in which:
    began = time.time()
    if w != "photos" and not allowed: sh("pm", "grant", PKG, "android.permission.CAMERA"); allowed = True; restart()
    part(globals()[w]); print(f"     {w} took {time.time() - began:.0f} s", flush=True)
crash = subprocess.run(["grep", "-c", "FATAL EXCEPTION", f"{OUT}/logcat.txt"], capture_output=True, text=True).stdout.strip(); note(crash == "0", f"no crash in the whole visit ({crash})")
subprocess.run(["adb", "pull", "/sdcard/Pictures/Find Your Shot", f"{OUT}/photos"], capture_output=True); open(f"{OUT}/memory.txt", "w").write(sh("dumpsys", "meminfo", PKG)); sys.exit(1 if bad else 0)
