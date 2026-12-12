"""Offline source checks. No APK or network required."""
import subprocess
import sys
from pathlib import Path
from xml.etree import ElementTree
from prepare import CORE, RELEASES, PACKAGE, git

root = Path(sys.argv[1]).resolve()
core = root / 'src/brave'
assert git(core,'rev-parse','HEAD') == CORE
assert git(root/'brave-browser','rev-parse','HEAD') == RELEASES
assert len(git(core,'ls-tree','-r','--name-only','HEAD').splitlines()) == 64230
assert len(git(root/'brave-browser','ls-files').splitlines()) == 27
assert not git(root/'brave-browser','status','--porcelain')
for name in ('components/brave_shields', 'browser/brave_shields', 'browser/media'):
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
    assert doc.find("string[@name='app_name']").text=='Nepal Browser - Debug'
print('Source revisions, overlay repeatability, package, labels and unchanged Shields/media trees passed.')
