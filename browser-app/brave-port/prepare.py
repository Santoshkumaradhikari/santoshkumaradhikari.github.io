"""Prepare an isolated Android development build from a pinned Brave tree."""
import argparse
import os
from pathlib import Path
import platform
import shutil
import subprocess
import xml.etree.ElementTree as ET

CORE = '4760e2af3dc2b57220bb21f70fa26e9973aa71d5'
RELEASES = '2ffae748e6be874a72acd83cc52465b574bd9dd2'
PACKAGE = 'np.com.santoshkumaradhikari.browser.chromium'
PROFILE = os.environ.get('NEPAL_PROFILE','personal')
if PROFILE not in ('personal','work'):
    raise SystemExit('Unknown NEPAL_PROFILE')
BRAND = 'Nepal Browser 2.0'
if PROFILE == 'work':
    PACKAGE += '.work'
    BRAND += ' Work'
RES = Path(__file__).resolve().parents[1] / 'app/res'


def git(folder, *args):
    return subprocess.check_output(['git', '-C', str(folder), *args], text=True).strip()


def checkout(path, project, ref):
    if not path.exists():
        path.mkdir(parents=True)
        git(path, 'init', '-q')
        git(path, 'remote', 'add', 'origin', 'https://github.com/brave/' + project + '.git')
    if not (path / '.git').is_dir():
        raise SystemExit('Expected dedicated Git checkout at ' + str(path))
    if subprocess.run(['git','-C',str(path),'rev-parse','--verify','--quiet','HEAD'],
                      stdout=subprocess.DEVNULL).returncode:
        git(path, 'fetch', '--depth=1', 'origin', ref)
        git(path, 'checkout', '--detach', ref)
    if git(path, 'rev-parse', 'HEAD') != ref:
        raise SystemExit('Unexpected revision at ' + str(path))
    return path


def overlay(core, remove=False):
    # Construct expected output from Git objects rather than the working files.
    changes = {}

    def replace(path, old, new):
        original = git(core, 'show', 'HEAD:' + path)
        if old not in original:
            raise SystemExit('Unexpected upstream text in ' + path)
        changes[path] = (original.replace(old, new) + '\n').encode()

    replace('build/commands/lib/buildArgs.ts', 'com.brave.browser_default', PACKAGE)
    replace('android/java/org/chromium/chrome/browser/BraveConstants.java',
            'com.brave.browser_default', PACKAGE)
    args = 'build/commands/lib/buildArgs.ts'
    anchor = b"      args.android_channel = 'default'"
    if changes[args].count(anchor)!=1:
        raise SystemExit('Unexpected Android channel')
    changes[args] = changes[args].replace(anchor,anchor+b'\n      args.enable_extensions_core = true')
    replace('browser/brave_browser_features.cc',
            'BASE_FEATURE(kBraveAndroidExtensions, base::FEATURE_DISABLED_BY_DEFAULT);',
            'BASE_FEATURE(kBraveAndroidExtensions, base::FEATURE_ENABLED_BY_DEFAULT);')
    # The upstream trial only installs companion features for explicit opt-in.
    # With opt-in as our default, preserve explicit opt-out instead.
    replace('browser/extensions/android/brave_extension_field_trials.cc',
            '''if (!feature_list->IsFeatureOverriddenFromCommandLine(
          features::kBraveAndroidExtensions.name,
          base::FeatureList::OVERRIDE_ENABLE_FEATURE))''',
            '''if (feature_list->IsFeatureOverriddenFromCommandLine(
          features::kBraveAndroidExtensions.name,
          base::FeatureList::OVERRIDE_DISABLE_FEATURE))''')
    compiler = Path(__file__).with_name('filters.cjs')
    subprocess.run(['node',str(compiler)],check=True)
    rules = compiler.with_name('nepal-filters.txt').read_text()
    if ')NB2"' in rules:
        raise ValueError('Invalid C++ delimiter')
    replace('components/brave_shields/core/browser/ad_block_service.cc',
            'registry->RegisterStringPref(prefs::kAdBlockCustomFilters, std::string());',
            'registry->RegisterStringPref(\n      prefs::kAdBlockCustomFilters,\n      std::string(R"NB2('+rules+')NB2"));')
    theme = 'app/theme/brave/android/'
    for prefix in ('', 'res_brave_default_base/'):
        replace(theme + prefix + 'values/channel_constants.xml', '>Brave', '>'+BRAND)
    for density in ('mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi'):
        icon = (RES / ('mipmap-' + density) / 'ic_launcher.png').read_bytes()
        mask = (RES / ('mipmap-' + density) / 'ic_maskable.png').read_bytes()
        folder = 'mipmap-' + density + '/'
        for prefix in ('', 'res_brave_default_base/'):
            changes[theme + prefix + folder + 'app_icon.png'] = icon
        changes[theme + 'res_brave_default_base/' + folder + 'layered_app_icon.png'] = mask
        changes[theme + 'res_brave_default/drawable-' + density + '/fre_product_logo.png'] = icon
    for folder in ('drawable', 'drawable-night'):
        changes[theme+'res_brave_default_base/'+folder+'/themed_app_icon.xml'] = (
            RES/'drawable/ic_shield.xml').read_bytes()
    dirty = set(git(core,'diff','--name-only','HEAD').splitlines())
    if dirty.difference(changes) or git(core,'diff','--cached','--name-only'):
        raise SystemExit('Unrelated or staged edits found. Use a clean dedicated checkout.')
    for name, data in changes.items():
        target = core/name
        if not target.is_file() or target.is_symlink() or (name in dirty and target.read_bytes()!=data):
            raise SystemExit('Refusing to overwrite ' + name)
        if name.endswith('.xml'):
            ET.fromstring(data)
        if name.endswith('.png') and not data.startswith(b'\x89PNG\r\n\x1a\n'):
            raise SystemExit('Bad icon ' + name)
    if remove:
        # Only revert verified, generated bytes. Never reset unrelated work.
        if dirty:
            git(core,'restore','--worktree','--',*sorted(dirty))
        return
    for name, data in changes.items():
        if (core/name).read_bytes()!=data:
            (core/name).write_bytes(data)
    git(core,'diff','--check')
    print('Verified',len(changes),'Android overlay files for',PACKAGE)


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root',type=Path)
    parser.add_argument('action', choices=['prepare','init','build'])
    args=parser.parse_args()
    root=args.root.resolve()
    if args.action!='prepare':
        if platform.system()!='Linux' or platform.machine()!='x86_64':
            raise SystemExit('Android Chromium requires an x86-64 Linux builder')
        if not shutil.which('pnpm') or not shutil.which('node'):
            raise SystemExit('Install Node 26 and pnpm first')
        root.mkdir(parents=True, exist_ok=True)
        if args.action=='init' and shutil.disk_usage(root).free<100*1024**3:
            raise SystemExit('Need at least 100 GiB free before Chromium sync')
    checkout(root/'brave-browser','brave-browser',RELEASES)
    core=checkout(root/'src/brave','brave-core',CORE)
    flags=['--target_os=android','--target_arch=arm64']
    if args.action=='init':
        if git(core,'ls-files','--others','--exclude-standard'):
            raise SystemExit('Untracked files found. Use a dedicated checkout.')
        overlay(core, remove=True)
        try:
            subprocess.run(['pnpm','run','init',*flags],cwd=core,check=True)
        finally:
            if git(core,'rev-parse','HEAD')==CORE:
                overlay(core)
        if git(core,'rev-parse','HEAD')!=CORE:
            raise SystemExit('Revision changed during init')
        return
    overlay(core)
    if args.action=='build':
        if not (root/'src/build/install-build-deps.sh').exists():
            raise SystemExit('Initialize Chromium in a fresh workspace first')
        subprocess.run(['pnpm','run','build','Static',*flags,'--target_android_output_format=apk'],
                       cwd=core,check=True)


if __name__=='__main__':
    main()
