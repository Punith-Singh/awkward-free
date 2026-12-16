"""Exercise a fresh optimized build on the disposable CI emulator only."""
import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=45)


def shell(*args):
    return adb("shell", *args).decode().strip()


def locate(label):
    for _ in range(8):
        try:
            shell("uiautomator", "dump", "/sdcard/screen.xml")
            root = ET.fromstring(adb("exec-out", "cat", "/sdcard/screen.xml"))
            for node in root.iter("node"):
                for attr in ("text", "content-desc"):
                    if label in re.split(r"\n|, ", node.get(attr, "")):
                        return node
        except (subprocess.CalledProcessError, ET.ParseError):
            pass
        time.sleep(1)
    raise AssertionError(f"Missing control: {label}")


def select(label):
    node = locate(label)
    x, y, end_x, end_y = map(int, re.findall(r"\d+", node.get("bounds")))
    shell("input", "tap", str((x + end_x) // 2), str((y + end_y) // 2))
    time.sleep(1)


def capture(name):
    pathlib.Path("release-preview", name + ".png").write_bytes(adb("exec-out", "screencap", "-p"))


assert shell("getprop", "ro.kernel.qemu") == "1" or shell("getprop", "ro.boot.qemu") == "1"
package = "com.punith.awkwardfree"
pathlib.Path("release-preview").mkdir(exist_ok=True)
shell("wm", "size", "1080x1920")
shell("wm", "density", "420")
adb("install", "app/build/outputs/apk/release/app-release.apk")
info = shell("dumpsys", "package", package)
assert "targetSdk=36" in info and "versionName=1.0.1" in info
shell("am", "start", "-W", "-n", package + "/.MainActivity")
locate("Skip")
time.sleep(2)
capture("welcome")
select("Skip")
locate("Add a due")
capture("dues")
select("Add a due")
locate("Create tab")
capture("new-tab")
select("Split expense")
locate("Continue")
capture("split")
select("Go back")
select("Go back")
select("Friends")
capture("friends")
select("Settings")
locate("Appearance")
capture("settings")
assert shell("pidof", package)
