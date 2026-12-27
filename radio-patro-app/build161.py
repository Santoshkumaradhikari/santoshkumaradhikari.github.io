#!/usr/bin/env python3
"""Makes the unsigned 1.6.1 APK from the published 1.6.0 APK. Usage: build161.py old.apk classes.dex out.apk (run in the repository)

Changed: classes.dex, the version in the manifest, and the offline copy of the website's pages. Everything else is copied as it is.
"""
import hashlib, pathlib, struct, sys, zipfile

OLD_SHA = "b1269fb0c0807cacc99b1a9d3d3447ebf3c56deb01aa2d2ac07ab1f2ddf708d3"

def manifest(b):
    """Same-length changes only: the compiled file keeps every offset."""
    b = bytearray(b)
    old, new = "1.6.0".encode("utf-16le"), "1.6.1".encode("utf-16le")
    assert b.count(old) == 1
    i = b.index(old); b[i:i + len(old)] = new
    code = struct.pack("<HBBI", 8, 0, 0x10, 17)            # a typed value: whole number 17
    assert b.count(code) == 1
    i = b.index(code); b[i:i + len(code)] = struct.pack("<HBBI", 8, 0, 0x10, 18)
    return bytes(b)

def main(old, dex, out):
    raw = pathlib.Path(old).read_bytes()
    assert hashlib.sha256(raw).hexdigest() == OLD_SHA, "not the published 1.6.0"
    dex = pathlib.Path(dex).read_bytes()
    assert dex[:4] == b"dex\n"
    fresh = kept = 0
    with zipfile.ZipFile(old) as a, zipfile.ZipFile(out, "w") as z:
        pages = {"assets/site/" + l.strip() for l in a.read("assets/site/files.txt").decode().splitlines() if l.strip()}
        for i in a.infolist():
            if i.filename.startswith("META-INF/"): continue
            data = a.read(i.filename)
            if i.filename == "classes.dex": data = dex
            elif i.filename == "AndroidManifest.xml": data = manifest(data)
            elif i.filename in pages:
                page = pathlib.Path(i.filename[len("assets/site/"):])
                if page.is_file(): data = page.read_bytes(); fresh += 1
                else: kept += 1
            n = zipfile.ZipInfo(i.filename, (2026, 12, 27, 0, 0, 0)); n.external_attr = i.external_attr
            z.writestr(n, data, i.compress_type, 9 if i.compress_type else None)
    print("pages refreshed from the website:", fresh, "| kept from 1.6.0:", kept)

if __name__ == "__main__": main(*sys.argv[1:4])
