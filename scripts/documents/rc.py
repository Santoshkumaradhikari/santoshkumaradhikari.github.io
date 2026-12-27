#!/usr/bin/env python3
"""Turns the checked test source of Nepal Scan or Nepal Print into the normal app. Usage: rc.py scan|print source-folder

A permanent app id and name, a normal unsigned release build, and no words about test builds. No tool of the app is changed.
"""
import pathlib, re, sys
VERSION, CODE = "1.0.0-rc1", 100

def change(path, pairs):
    s = path.read_text(encoding="utf-8")
    for a, b in pairs:
        assert s.count(a) == 1, (path.name, s.count(a), a)
        s = s.replace(a, b)
    path.write_text(s, encoding="utf-8")

app, root = sys.argv[1], pathlib.Path(sys.argv[2])
if app == "scan":
    change(root / "app/build.gradle", [
        ("versionCode 15", "versionCode %d" % CODE), ('versionName "0.13.0-document-edition-test"', 'versionName "%s"' % VERSION),
        ("buildTypes { uhdtest", "buildTypes { release { debuggable false }; uhdtest")])
    change(root / "app/src/main/res/values/name.xml", [("Nepal Scan Test", "Nepal Scan")])
    change(root / "app/src/main/java/np/com/santoshkumaradhikari/scan/MainActivity.java", [
        ("Version 0.13.0 • Document Edition Test", "Version " + VERSION), ('message("Nepal Scan 0.13.0"', 'message("Nepal Scan %s"' % VERSION)])
elif app == "print":
    change(root / "android/app/build.gradle", [
        ('applicationId "np.com.santoshkumaradhikari.print.mobiletest"', 'applicationId "np.com.santoshkumaradhikari.print"'),
        ("versionCode 9;", "versionCode %d;" % CODE), ('versionName "0.9.0-print-mobile-repair-preview"', 'versionName "%s"' % VERSION),
        ("release { signingConfig signingConfigs.debug; debuggable false }", "release { debuggable false }")])
    change(root / "android/app/src/main/AndroidManifest.xml", [('android:label="Nepal Print Document Edition Preview"', 'android:label="Nepal Print"')])
    change(root / "android/app/src/main/assets/www/index.html", [("MOBILE REPAIR STUDIO · 0.9.0", "VERSION " + VERSION)])
else: raise SystemExit("scan or print")
print(app, VERSION, CODE)
