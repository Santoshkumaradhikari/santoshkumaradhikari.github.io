"""Scan exact resolved Maven coordinates and Cargo.lock, report coverage and failures.
OSV is an advisory lookup, not a security certificate. Unknown/noncovered ecosystems remain unverified."""
import json,re,sys,pathlib,urllib.request,tomllib,time
root=pathlib.Path(sys.argv[1]);items=set()
for line in (root/'android-dependencies.txt').read_text().splitlines():
    m=re.search(r'(?:\+---|\\---) ([A-Za-z0-9_.-]+):([A-Za-z0-9_.-]+):([^\s]+)(?: -> ([^\s]+))?',line)
    if m:
        g,a,v,v2=m.groups();v=v2 or v
        if re.fullmatch(r'[0-9][A-Za-z0-9._+-]*',v):items.add(('Maven',g+':'+a,v))
for p in tomllib.loads((root/'Cargo.lock').read_text())['package']:
    if p.get('source','').startswith('registry+'):items.add(('crates.io',p['name'],p['version']))
items=sorted(items); lines=['# Dependency advisory inventory','',f'{len(items)} resolved Maven and Cargo coordinates extracted. OSV advisory coverage is not exhaustive. Gecko engine security is separately monitored using Mozilla advisories.','']
found=[];checked=0
for start in range(0,len(items),60):
    batch=items[start:start+60]
    q={'queries':[{'package':{'ecosystem':e,'name':n},'version':v} for e,n,v in batch]}
    try:
        req=urllib.request.Request('https://api.osv.dev/v1/querybatch',data=json.dumps(q).encode(),headers={'Content-Type':'application/json'})
        with urllib.request.urlopen(req,timeout=30) as r: data=json.load(r)['results']
        if len(data)!=len(batch):raise ValueError('response count mismatch')
        checked+=len(data)
        for i,res in enumerate(data):
            for vul in res.get('vulns',[]):found.append((*batch[i],vul['id']))
    except Exception as e: lines.append(f'Batch {start//60+1}: unavailable ({type(e).__name__}); not counted as clean.')
lines+=['',f'Checked: {checked}/{len(items)}. Matched advisory records: {len(found)}.','']
for e,n,v,i in found:lines.append(f'- {e} {n} {v}: https://osv.dev/vulnerability/{i}')
if not found:lines.append('No match in returned results; this is not proof of absence of vulnerabilities.')
if checked!=len(items):lines.append('Incomplete advisory coverage; retry/review before relying on this report.')
(root/'dependency-advisories.md').write_text('\n'.join(lines)+'\n')
print('\n'.join(lines))
