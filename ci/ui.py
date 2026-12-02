import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def sh(*a):
    return subprocess.run(["adb", "shell", *a], capture_output=True, text=True).stdout


def dump():
    sh("uiautomator", "dump", "/sdcard/ui.xml")
    x = sh("cat", "/sdcard/ui.xml")
    i = x.find("<?xml")
    x = x[i:] if i >= 0 else x
    try:
        return ET.fromstring(x)
    except Exception:
        return ET.fromstring("<hierarchy/>")


def center(n):
    a, b, c, d = map(int, re.findall(r"\d+", n.get("bounds")))
    return (a + c) // 2, (b + d) // 2


def tap(x, y):
    sh("input", "tap", str(x), str(y))


def find_text(root, txt):
    for n in root.iter("node"):
        if txt in (n.get("text") or ""):
            return n
    return None


cmd = sys.argv[1]
if cmd == "tap":
    txt = sys.argv[2]
    scroll = "--scroll" in sys.argv
    for _ in range(8):
        n = find_text(dump(), txt)
        if n is not None:
            tap(*center(n))
            print("tapped", txt)
            sys.exit(0)
        if scroll:
            sh("input", "swipe", "500", "1500", "500", "300", "300")
        time.sleep(2)
    print("NOT FOUND", txt)
elif cmd == "type_edit":
    idx, text = int(sys.argv[2]), sys.argv[3]
    eds = [n for n in dump().iter("node") if n.get("class") == "android.widget.EditText"]
    print("edit fields:", len(eds))
    if idx < len(eds):
        tap(*center(eds[idx]))
        time.sleep(1)
        sh("input", "text", text)
