#!/usr/bin/env python3
"""Copy the WebView release's shared code and assets into the GeckoView preview.

The preview must behave like Nepal Browser 1.9.0-beta.28 (build 46), so Shields, the filter-list engine,
SponsorBlock, the media notification, the native player, the crash log and the helpers are the release's own
classes, unchanged except for the package name, the activity they report to and a few exact replacements below.
The release's media.js (video and YouTube tools) and block-list assets are copied too.

Run from the repository root after changing any of these release files:
    python3 browser-app/gecko-preview/tools/sync-shared.py
CI fails if the committed copies are stale.
"""
import pathlib
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
SRC = ROOT / "browser-app/src/np/com/santoshkumaradhikari/browser"
DST = ROOT / "browser-app/gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko"
ASSETS_SRC = ROOT / "browser-app/app/assets"
ASSETS_DST = ROOT / "browser-app/gecko-preview/app/src/main/assets"

CLASSES = ["PipPlayback", "Shields", "Filters", "SiteDomains", "Store", "SponsorSegments", "CrashLog", "Extras", "MediaPolicy",
           "NavigationPolicy", "AccountRoute", "Res", "TrackLabel", "VideoSize", "MediaService", "ScreenCast",
           "NativePlayback", "WebTimeline", "WatchPlayer", "StyleExtensions", "Patro", "Downloads", "DownloadBanner", "DownloadActions", "BookmarkTransfer"]

# Exact replacements per file: (old, new). Each old text must occur at least once.
PATCHES = {
    "SponsorSegments": [
        ('"Open status.sponsor.ajay.app in a browser", 0)', '"Open status.sponsor.ajay.app in a browser", android.widget.Toast.LENGTH_SHORT)'),
    ],
    "Shields": [
        ('.toLowerCase()', '.toLowerCase(java.util.Locale.ROOT)'),
    ],
    "WebTimeline": [
        ('bar=new SeekBar(owner){', 'bar=new androidx.appcompat.widget.AppCompatSeekBar(new android.view.ContextThemeWrapper(owner, androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)){'),
    ],
    "NativePlayback": [
        ('timeline=new SeekBar(this){', 'timeline=new androidx.appcompat.widget.AppCompatSeekBar(new android.view.ContextThemeWrapper(this, androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)){'),
        ('        if(downloadId>=0){',
         '        long geckoDownloadId=getIntent().getLongExtra("geckoDownloadId",-1);\n'
         '        if(geckoDownloadId>=0){\n'
         '            DownloadStore.load(this);\n'
         '            DownloadStore.Entry entry=DownloadStore.live(geckoDownloadId);\n'
         '            downloaded=entry!=null && entry.state==android.app.DownloadManager.STATUS_SUCCESSFUL\n'
         '                ? LegacyDownloads.resolve(this,entry.uri) : null;\n'
         '            if(!DownloadActions.readable(this,downloaded)){failure();return;}\n'
         '        }else if(downloadId>=0){'),
        ('getIntent().hasExtra("downloadId")?', '(getIntent().hasExtra("downloadId") || getIntent().hasExtra("geckoDownloadId"))?'),
    ],
    "StyleExtensions": [
        ("for (Tab tab : app.tabs) {\n            if (host.equals(tab.host)) apply(tab, tab.web.getUrl());",
         "for (GeckoBrowserActivity.Tab tab : app.tabs) {\n            if (host.equals(tab.host)) apply(tab, tab.url);"),
        ("void apply(Tab tab, String url) {", "void apply(GeckoBrowserActivity.Tab tab, String url) {"),
        ("tab.web.evaluateJavascript(", "app.siteStyle(tab, host, css, "),
    ],
}

ASSETS = ["patro.txt", "blocklist.txt", "public_suffix_list.dat", "brave-query-filter.json",
          "Brave-query-MPL-2.0.txt", "ExoPlayer-LICENSE.txt", "SmartTube-LICENSE.txt"]


def convert(name, text):
    text = text.replace("np.com.santoshkumaradhikari.browser.", "np.com.santoshkumaradhikari.browser.gecko.")
    text = text.replace("package np.com.santoshkumaradhikari.browser;", "package np.com.santoshkumaradhikari.browser.gecko;", 1)
    text = text.replace("BrowserActivity", "GeckoBrowserActivity")
    for old, new in PATCHES.get(name, []):
        if old not in text:
            sys.exit("sync-shared: no match in %s for: %s" % (name, old[:80]))
        text = text.replace(old, new)
    header = "// Copied from browser-app/src/.../%s.java by tools/sync-shared.py. Edit the release file, then run the tool.\n" % name
    return header + text


def main():
    DST.mkdir(parents=True, exist_ok=True)
    for name in CLASSES:
        text = (SRC / (name + ".java")).read_text(encoding="utf-8")
        (DST / (name + ".java")).write_text(convert(name, text), encoding="utf-8")
    ASSETS_DST.mkdir(parents=True, exist_ok=True)
    for a in ASSETS:
        shutil.copyfile(ASSETS_SRC / a, ASSETS_DST / a)
    shutil.copyfile(ASSETS_SRC / "media.js", ASSETS_DST / "nbext/media.js")
    print("synced", len(CLASSES), "classes and", len(ASSETS), "assets")


if __name__ == "__main__":
    main()
