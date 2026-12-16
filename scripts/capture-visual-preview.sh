#!/usr/bin/env bash
set -euo pipefail
package_name=com.punith.awkwardfree
# This fixture resets app data; never run it against a physical phone.
if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 && "$(adb shell getprop ro.boot.qemu | tr -d '\r')" != 1 ]]; then
    echo 'Visual preview requires an Android emulator.' >&2
    exit 1
fi
bash ./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm clear "$package_name" >/dev/null
adb shell run-as "$package_name" mkdir -p shared_prefs
printf '%s' '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><boolean name="complete" value="true" /></map>' | adb shell run-as "$package_name" tee shared_prefs/awkward_free_onboarding.xml >/dev/null
adb shell am force-stop "$package_name"
adb shell am start -n "$package_name/.MainActivity" >/dev/null
sleep 6
mkdir -p visual-preview
python3 - <<'PY'
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def run(*args):
    return subprocess.run(args, check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE).stdout

def select(description, output=None):
    run("adb", "shell", "uiautomator", "dump", "/sdcard/window.xml")
    root = ET.fromstring(run("adb", "exec-out", "cat", "/sdcard/window.xml"))
    match = None
    nodes = list(root.iter("node"))
    nodes.sort(key=lambda node: node.attrib.get("clickable") != "true")
    for node in nodes:
        if (description in re.split(r"\n|, ", node.attrib.get("text", "")) or
                description in node.attrib.get("content-desc", "").split(", ")):
            match = re.findall(r"\d+", node.attrib["bounds"])
            break
    if not match or len(match) != 4:
        raise RuntimeError("Cannot find navigation item: " + description)
    x1, y1, x2, y2 = map(int, match)
    run("adb", "shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(2)
    if output:
        with open(output, "wb") as file:
            file.write(run("adb", "exec-out", "screencap", "-p"))

for attempt in range(15):
    try:
        select("Dues", "visual-preview/dues.png")
        break
    except (RuntimeError, subprocess.CalledProcessError, ET.ParseError):
        if attempt == 14:
            raise
        time.sleep(2)

select("Friends", "visual-preview/friends.png")
select("Settings")
select("Appearance", "visual-preview/appearance-picker.png")
select("Dark", "visual-preview/settings-dark.png")
select("Appearance")
select("Light", "visual-preview/settings.png")
select("Notifications", "visual-preview/notification-preferences.png")
run("adb", "shell", "input", "keyevent", "4")
time.sleep(2)
select("Edit", "visual-preview/payment-profile.png")
run("adb", "shell", "input", "keyevent", "4")
time.sleep(2)
select("Add a due", "visual-preview/add.png")
select("I owe them", "visual-preview/add-payable.png")
select("They owe me")
select("Create tab", "visual-preview/add-validation.png")
select("Split expense", "visual-preview/split-expense.png")
def enter_field(index, value):
    run("adb", "shell", "uiautomator", "dump", "/sdcard/window.xml")
    root = ET.fromstring(run("adb", "exec-out", "cat", "/sdcard/window.xml"))
    fields = [node for node in root.iter("node") if node.attrib.get("class") == "android.widget.EditText"]
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", fields[index].attrib["bounds"]))
    run("adb", "shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    run("adb", "shell", "input", "text", value)
    run("adb", "shell", "input", "keyevent", "4")
    time.sleep(1)

enter_field(0, "600")
enter_field(1, "Dinner")
select("Continue", "visual-preview/split-people.png")
run("adb", "shell", "input", "keyevent", "4")
time.sleep(1)
run("adb", "shell", "input", "keyevent", "4")
time.sleep(2)
select("Keep editing", "visual-preview/split-draft-retained.png")
run("adb", "shell", "uiautomator", "dump", "/sdcard/window.xml")
root = ET.fromstring(run("adb", "exec-out", "cat", "/sdcard/window.xml"))
assert any("600" in node.attrib.get("text", "") for node in root.iter("node")), "Split draft should be retained"
run("adb", "shell", "input", "keyevent", "4")
time.sleep(2)
select("Discard")
enter_field(0, "500")
enter_field(1, "Ananya")
enter_field(2, "Lunch")
select("Go back", "visual-preview/add-discard-dialog.png")
select("Keep editing", "visual-preview/add-draft-retained.png")
select("Create tab", "visual-preview/home-after-create.png")
run("adb", "shell", "uiautomator", "dump", "/sdcard/window.xml")
root = ET.fromstring(run("adb", "exec-out", "cat", "/sdcard/window.xml"))
values = [value for node in root.iter("node") for value in (node.attrib.get("text", ""), node.attrib.get("content-desc", ""))]
assert any("Net balance plus ₹500." in value for value in values), f"Expected ₹500 net balance after creating tab: {values}"

def verify_balance(expected, output):
    run("adb", "shell", "uiautomator", "dump", "/sdcard/window.xml")
    root = ET.fromstring(run("adb", "exec-out", "cat", "/sdcard/window.xml"))
    descriptions = [node.attrib.get("content-desc", "") for node in root.iter("node")]
    cards = [description for description in descriptions if description.startswith("Net balance ")]
    assert len(cards) == 1 and expected in cards[0], f"Expected {expected}: {cards}"
    with open(output, "wb") as file:
        file.write(run("adb", "exec-out", "screencap", "-p"))

def create_tab(direction, amount, name, reason):
    select("Add a due")
    select(direction)
    enter_field(0, amount)
    enter_field(1, name)
    enter_field(2, reason)
    select("Create tab")

verify_balance("Net balance plus ₹500.", "visual-preview/balance-ahead.png")
create_tab("I owe them", "300", "Rahul", "Travel")
verify_balance("Net balance plus ₹200.", "visual-preview/balance-mixed.png")
create_tab("I owe them", "700", "Priya", "Dinner")
verify_balance("Net balance minus ₹500.", "visual-preview/balance-negative.png")
create_tab("They owe me", "500", "Sam", "Lunch")
verify_balance("Net balance ₹0.", "visual-preview/balance-even.png")
# Check the adaptive layout with the same real records at large system font scale.
try:
    run("adb", "shell", "settings", "put", "system", "font_scale", "1.5")
    time.sleep(4)
    verify_balance("Net balance ₹0.", "visual-preview/balance-large-text.png")
    select("Friends", "visual-preview/friends-large-text.png")
    select("Add a due", "visual-preview/add-large-text.png")
    select("Split expense", "visual-preview/split-large-text.png")
    select("Go back")
    select("Go back")
    select("Settings", "visual-preview/settings-large-text.png")
    select("Dues")
finally:
    run("adb", "shell", "settings", "put", "system", "font_scale", "1.0")

# Kill only the background process, not the task: force-stop would invalidate saved state.
time.sleep(4)
select("Dues")
select("Add a due")
enter_field(0, "321")
enter_field(1, "RecoveryDraft")
enter_field(2, "ProcessDeathTest")
package = "com.punith.awkwardfree"

def process_id():
    return subprocess.run(
        ["adb", "shell", "pidof", package],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False,
    ).stdout.decode().strip()

old_pid = process_id()
assert old_pid, "Expected a running app before process death"
run("adb", "shell", "input", "keyevent", "3")
time.sleep(3)
run("adb", "shell", "am", "kill", package)
for _ in range(20):
    if not process_id():
        break
    time.sleep(.5)
assert not process_id(), "am kill did not terminate the background process"
run("adb", "shell", "am", "start", "-W", "-a", "android.intent.action.MAIN",
    "-c", "android.intent.category.LAUNCHER", "-n", package + "/.MainActivity")
time.sleep(6)
new_pid = process_id()
assert new_pid and new_pid != old_pid, "Expected a newly created app process"
run("adb", "shell", "uiautomator", "dump", "/sdcard/window.xml")
root = ET.fromstring(run("adb", "exec-out", "cat", "/sdcard/window.xml"))
values = [node.attrib.get("text", "") for node in root.iter("node")]
assert all(any(expected in value for value in values) for expected in ("321", "RecoveryDraft", "ProcessDeathTest")), "Draft inputs not restored after process death"
with open("visual-preview/process-death-draft-restored.png", "wb") as file:
    file.write(run("adb", "exec-out", "screencap", "-p"))
select("Go back")
select("Discard")
verify_balance("Net balance ₹0.", "visual-preview/process-death-balance.png")

# Report a reproducible emulator smoke measurement, not a device performance budget.
run("adb", "shell", "am", "force-stop", package)
with open("visual-preview/cold-start.txt", "wb") as file:
    file.write(run("adb", "shell", "am", "start", "-W", "-n", package + "/.MainActivity"))
time.sleep(5)
run("adb", "shell", "dumpsys", "gfxinfo", package, "reset")
select("Friends")
select("Dues")
run("adb", "shell", "input", "swipe", "200", "600", "200", "250", "400")
time.sleep(1)
run("adb", "shell", "input", "swipe", "200", "250", "200", "600", "400")
time.sleep(1)
with open("visual-preview/frame-timing.txt", "wb") as file:
    file.write(run("adb", "shell", "dumpsys", "gfxinfo", package))

# Run the same optional-field interaction at normal speed and with animations disabled.
def visible_label(label):
    run("adb", "shell", "uiautomator", "dump", "/sdcard/window.xml")
    root = ET.fromstring(run("adb", "exec-out", "cat", "/sdcard/window.xml"))
    return any(label in node.attrib.get("text", "") or label in node.attrib.get("content-desc", "")
               for node in root.iter("node"))

def scroll_to_options():
    run("adb", "shell", "input", "swipe", "12", "465", "12", "125", "380")
    time.sleep(1)

original_scale = run("adb", "shell", "settings", "get", "global", "animator_duration_scale").decode().strip()
try:
    for scale, label in [("1", "normal"), ("0", "disabled")]:
        run("adb", "shell", "settings", "put", "global", "animator_duration_scale", scale)
        time.sleep(1)
        select("Add a due")
        scroll_to_options()
        select("More options")
        if not visible_label("Repeat monthly"):
            scroll_to_options()
        assert visible_label("Repeat monthly"), f"Options failed to expand with motion {label}"
        with open(f"visual-preview/options-{label}.png", "wb") as file:
            file.write(run("adb", "exec-out", "screencap", "-p"))
        if not visible_label("More options"):
            run("adb", "shell", "input", "swipe", "12", "160", "12", "350", "380")
            time.sleep(1)
        select("More options")
        assert not visible_label("Repeat monthly"), f"Options failed to collapse with motion {label}"
        select("Go back")
finally:
    if original_scale == "null":
        run("adb", "shell", "settings", "delete", "global", "animator_duration_scale")
    else:
        run("adb", "shell", "settings", "put", "global", "animator_duration_scale", original_scale)
PY
