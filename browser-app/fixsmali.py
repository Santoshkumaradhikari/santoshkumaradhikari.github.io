import re, sys, glob
for f in glob.glob(sys.argv[1] + '/**/*.smali', recursive=True):
    s = open(f).read()
    def h16(m):
        v = int(m.group(2), 0)
        if -0x8000 <= v <= 0xFFFF and v != 0: v = ((v & 0xFFFF) << 16)
        if v >= 0x80000000: v -= 1 << 32
        return f"{m.group(1)}{hex(v) if v >= 0 else '-' + hex(-v)}"
    def w16(m):
        v = int(m.group(2), 0)
        if -0x8000 <= v <= 0xFFFF and v != 0: v = (v & 0xFFFF) << 48
        if v >= 1 << 63: v -= 1 << 64
        return f"{m.group(1)}{hex(v) if v >= 0 else '-' + hex(-v)}L"
    n = re.sub(r'(const/high16 [vp]\d+, )(-?\d+)\b(?!L)', h16, s)
    n = re.sub(r'(const-wide/high16 [vp]\d+, )(-?\d+)L?', w16, n)
    if n != s: open(f, 'w').write(n); print('fixed', f.split('/')[-1])
