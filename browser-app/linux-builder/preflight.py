"""Read-only checks before initializing an ARM64 Chromium Android build."""
import argparse
import os
import platform
import re
import shutil
import subprocess
from pathlib import Path


def version(command):
    if not shutil.which(command):
        return ()
    try:
        output = subprocess.check_output([command, '--version'], text=True, timeout=10)
    except (OSError, subprocess.SubprocessError):
        return ()
    match = re.search(r'(\d+)\.(\d+)(?:\.(\d+))?', output)
    return tuple(map(int, match.groups('0'))) if match else ()


def checks(os_name, machine, user, free, memory, git, node, pnpm):
    return {
        'Linux x86-64': os_name == 'Linux' and machine == 'x86_64',
        'Non-root build account': user != 0,
        '100 GiB free on the build volume': free >= 100 * 1024**3,
        '8 GB RAM': memory >= 8_000_000_000,
        'Git 2.41 or newer': git >= (2, 41),
        'Node 26.13.1 or newer within 26.x': (26, 13, 1) <= node < (27,),
        'pnpm 11.28.11 or newer': pnpm >= (11, 28, 11)
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('volume', type=Path, help='Existing build directory or runner temporary directory')
    path = parser.parse_args().volume.resolve(strict=True)
    if not path.is_dir():
        parser.error('Expected an existing directory')
    try:
        memory = os.sysconf('SC_PHYS_PAGES') * os.sysconf('SC_PAGE_SIZE')
    except (ValueError, OSError):
        memory = 0
    results = checks(platform.system(), platform.machine(), os.geteuid(), shutil.disk_usage(path).free,
                     memory, version('git'), version('node'), version('pnpm'))
    results['Writable build directory'] = os.access(path, os.W_OK)
    for requirement, passed in results.items():
        print('OK  ' if passed else 'FAIL', requirement)
    return int(not all(results.values()))


if __name__ == '__main__':
    raise SystemExit(main())
