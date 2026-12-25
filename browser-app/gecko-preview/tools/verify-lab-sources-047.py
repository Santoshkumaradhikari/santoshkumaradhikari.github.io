import concurrent.futures, json, pathlib, sys, urllib.parse, urllib.request
reg=json.loads(pathlib.Path(__file__).with_name("lab-list-audit-047.json").read_text())
out=pathlib.Path(sys.argv[1]);out.mkdir(parents=True,exist_ok=True)
class SameHostRedirect(urllib.request.HTTPRedirectHandler):
 def redirect_request(self, req, fp, code, msg, headers, newurl):
  a,b=urllib.parse.urlsplit(req.full_url),urllib.parse.urlsplit(newurl)
  if b.scheme!="https" or a.hostname!=b.hostname or b.username or b.password or b.port not in (None,443):
   raise ValueError("unsafe redirect")
  return super().redirect_request(req,fp,code,msg,headers,newurl)
def fetch(r):
 if r["status"]!="candidate_pass":return
 u=r["url"]; req=urllib.request.Request(u,headers={"User-Agent":"NepalBrowser validation","Accept":"text/plain,*/*;q=0.1"})
 for attempt in range(3):
  try:
   with urllib.request.build_opener(SameHostRedirect()).open(req,timeout=45) as f:
    a,b=urllib.parse.urlsplit(u),urllib.parse.urlsplit(f.url)
    if b.scheme!="https" or a.hostname!=b.hostname or b.username or b.password or b.port not in (None,443):raise ValueError("unsafe redirect")
    data=f.read(16*1024*1024+1)
   if not data or len(data)>16*1024*1024 or b"\0" in data:raise ValueError("invalid list size or binary")
   txt=data.decode("utf-8-sig")
   lines=txt.splitlines()
   if sum(len(x.encode("utf-8"))>16384 for x in lines)>128:raise ValueError("too many oversized lines")
   if any(x.strip().startswith(("<","{")) for x in lines):raise ValueError("not a filter list")
   (out/(r["id"]+".txt")).write_text(txt)
   return
  except Exception as e: err=e
 raise RuntimeError(r["id"]+": "+str(err))
with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:list(pool.map(fetch,reg))
assert sum(r["status"]=="candidate_pass" for r in reg)==40
print("40 selected sources re-downloaded with safe HTTPS and size/format limits")
