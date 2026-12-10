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

# --- number lists (int/short/long arrays) ---
# The old disassembler writes each element of ".array-data 2/4/8" as separate bytes ("0t 0t 0t 0t").
# The assembler would read every byte as its own element (a 3-number list became 12 numbers, which
# crashed the apps: "failed FILL_ARRAY_DATA; length=3, index=12"). Join each line's bytes back into one number.
def fix_arrays(text):
    out, width = [], 0
    for line in text.split('\n'):
        st = line.strip()
        m = re.match(r'\.array-data (\d+)$', st)
        if m: width = int(m.group(1)); out.append(line); continue
        if st == '.end array-data': width = 0; out.append(line); continue
        if width > 1:
            toks = st.split()
            if toks and all(re.fullmatch(r'-?\d+t', t) for t in toks):
                if len(toks) % width: raise SystemExit('odd array-data line: ' + st)
                vals = []
                for k in range(0, len(toks), width):
                    v = 0
                    for j, t in enumerate(toks[k:k + width]): v |= (int(t[:-1]) & 0xff) << (8 * j)   # little-endian
                    if v >= 1 << (8 * width - 1): v -= 1 << (8 * width)
                    suffix = {2: 's', 4: '', 8: 'L'}[width]
                    vals.append(('-' + hex(-v) if v < 0 else hex(v)) + suffix)
                ind = line[:len(line) - len(line.lstrip())]
                out.extend(ind + x for x in vals)
                continue
        out.append(line)
    return '\n'.join(out)

for f in glob.glob(sys.argv[1] + '/**/*.smali', recursive=True):
    s = open(f).read()
    n = fix_arrays(s)
    if n != s: open(f, 'w').write(n); print('fixed arrays', f.split('/')[-1])
