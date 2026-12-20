"""Round trip the current static scene on a portrait-native API 30 emulator (720x1280).
Start in portrait with a fixed camera image or the crop editor. Leave the app in the
state to check. Never run this on a personal device.
"""
from pathlib import Path
import subprocess
import sys
import time
import io
from PIL import Image, ImageChops

if len(sys.argv) != 2 or not sys.argv[1].startswith("emulator-"):
    sys.exit("Usage: python3 lab/check-rotation.py emulator-PORT")
serial = sys.argv[1]
package = "cn.jieyuan.camera.release"

def adb(*args):
    return subprocess.check_output(["adb", "-s", serial, *args], timeout=15)

def shell(*args):
    return adb("shell", *args).decode().strip()

def setting(key, value=None):
    if value is None:
        return shell("settings", "get", "system", key)
    shell("settings", "put", "system", key, str(value))

def capture(name, landscape=False):
    time.sleep(1.6)
    if package not in shell("dumpsys", "window").split("mCurrentFocus=")[-1].splitlines()[0]:
        raise RuntimeError("Open the camera or editor first")
    img = Image.open(io.BytesIO(adb("exec-out", "screencap", "-p"))).convert("RGB")
    if img.size != ((1280, 720) if landscape else (720, 1280)):
        raise RuntimeError("Expected 720x1280 display and unlocked app orientation")
    img.save(out / (name + ".png"))
    return img.crop((0, 48, img.width, img.height))

if shell("getprop", "ro.kernel.qemu") != "1" or setting("user_rotation") != "0":
    sys.exit("Requires an emulator starting in portrait")
out = Path("build/rotation")
out.mkdir(parents=True, exist_ok=True)
auto = setting("accelerometer_rotation")
try:
    setting("accelerometer_rotation", 0)
    start = capture("start")
    for turn in (1, 3):
        setting("user_rotation", turn)
        capture("landscape-" + str(turn), True)
    setting("user_rotation", 0)
    end = capture("end")
    delta = ImageChops.difference(start, end).getbbox()
    if delta:
        sys.exit("Image changed in %s. Inspect build/rotation and check that the scene is static." % (delta,))
    print("OK portrait -> landscape -> reverse landscape -> portrait, identical app pixels")
finally:
    setting("user_rotation", 0)
    setting("accelerometer_rotation", auto)
