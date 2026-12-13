"""Check the activity declarations in source and the actual release APK."""
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

ns = "{http://schemas.android.com/apk/res/android}"
root = ET.parse("browser-app/app/AndroidManifest.xml")
dump = subprocess.check_output([sys.argv[1], "dump", "xmltree", sys.argv[2], "AndroidManifest.xml"], text=True)
bits = {"orientation": 0x80, "screenLayout": 0x100, "screenSize": 0x400, "smallestScreenSize": 0x800}
mask = sum(bits.values())
for name in (".BrowserActivity", ".NativePlayback", ".WatchPlayer"):
    activity, = [a for a in root.findall("application/activity") if a.get(ns+"name") == name]
    if activity.get(ns+"supportsPictureInPicture") != "true" or set(bits).difference(activity.get(ns+"configChanges","").split("|")):
        sys.exit("Missing source PiP flags for "+name)
    attrs, = [block.split("E: ",1)[0] for block in dump.split("E: activity (")[1:]
              if '"'+name+'"' in block.split("E: ",1)[0]]
    def value(key):
        return int(re.search(r"android:"+key+r"\(.*?\)=\(type \w+\)(0x[0-9a-fA-F]+)", attrs).group(1), 16)
    if value("supportsPictureInPicture") != 0xffffffff or value("configChanges") & mask != mask:
        sys.exit("Missing APK PiP flags for "+name)
    print(name, "PiP verified", hex(value("configChanges")))
