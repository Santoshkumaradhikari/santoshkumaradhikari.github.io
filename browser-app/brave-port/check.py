"""Offline source checks. No APK or network required."""
import subprocess
import sys
from pathlib import Path
from xml.etree import ElementTree
from prepare import CORE, RELEASES, PACKAGE, BRAND, git

root = Path(sys.argv[1]).resolve()
core = root / 'src/brave'
assert git(core,'rev-parse','HEAD') == CORE
assert git(root/'brave-browser','rev-parse','HEAD') == RELEASES
assert len(git(core,'ls-tree','-r','--name-only','HEAD').splitlines()) == 64230
assert len(git(root/'brave-browser','ls-files').splitlines()) == 27
assert not git(root/'brave-browser','status','--porcelain')
for name in ('browser/brave_shields', 'browser/media'):
    assert not git(core,'diff','--name-only','HEAD','--',name)
    assert (core/name).is_dir()
diff = git(core,'diff','--binary','HEAD')
assert diff
subprocess.run([sys.executable,str(Path(__file__).with_name('prepare.py')),str(root),'prepare'],check=True)
assert git(core,'diff','--binary','HEAD') == diff
assert PACKAGE != ElementTree.parse(Path(__file__).resolve().parents[1]/'app/AndroidManifest.xml').getroot().get('package')
args=(core/'build/commands/lib/buildArgs.ts').read_text()
assert "args.chrome_public_manifest_package = '"+PACKAGE+"'" in args
assert "args.chrome_public_manifest_package = 'com.brave.browser'" in args
for path in ('values','res_brave_default_base/values'):
    doc=ElementTree.parse(core/'app/theme/brave/android'/path/'channel_constants.xml')
    assert doc.find("string[@name='app_name']").text==BRAND+' - Debug'
assert 'args.enable_extensions_core = true' in args
service = 'components/brave_shields/core/browser/ad_block_service.cc'
assert git(core,'diff','--name-only','HEAD','--','components/brave_shields')==service
assert Path(__file__).with_name('nepal-filters.txt').read_text() in (core/service).read_text()
features=(core/'browser/android/youtube_script_injector/features.cc').read_text()
for name in ('BackgroundVideoPlayback','PictureInPictureForYouTubeVideos','YoutubeFullscreenVideoFitWorkaround'):
    assert 'base::FEATURE_ENABLED_BY_DEFAULT' in features.split('BASE_FEATURE(kBrave'+name+',')[1].split(');')[0]
assert 'kBraveAndroidExtensions, base::FEATURE_ENABLED_BY_DEFAULT' in (core/'browser/brave_browser_features.cc').read_text()
print('Source, repeatability, package, labels, Shields rules and playback flags passed.')
