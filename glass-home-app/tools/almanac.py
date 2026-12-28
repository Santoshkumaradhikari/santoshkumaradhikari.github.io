#!/usr/bin/env python3
"""Saves what the website's own Patro page works out for every day, for Glass Home's calendar.
Run from the site's main folder: python3 glass-home-app/tools/almanac.py   (needs playwright and Chrome)
Times are minutes after midnight in Nepal, for Kathmandu. Days run from 1 Baisakh 2080 to the end of 2095."""
import http.server, os, threading
from pathlib import Path
from playwright.sync_api import sync_playwright
OUT=Path("glass-home-app/app/src/main/assets")
JS=r'''([y0,y1])=>{
  TZM="np"; PLACE="ktm"; applyPlace();
  const S=[],si={},E=[],ei={},D=[];const s=x=>{x=String(x==null?"":x).replace(/[\t\n]+/g," ");if(!(x in si)){si[x]=S.length;S.push(x);}return si[x];};
  const two=v=>Array.isArray(v)?v[0]+" · "+v[1]:String(v);
  const first=bsToN(y0,1,1),end=bsToN(y1,12,len(y1,12))+1;
  const event=(a,b,c,d,k)=>{const key=[a,b,c,d,k].map(x=>String(x||"").replace(/[\t\n]+/g," ").trim()).join("\t");if(!(key in ei)){ei[key]=E.length;E.push(key);}return ei[key];};
  for(let n=first;n<end;n++){
    const p=panchang(n),d=details(n),X=extras(n,d),base=npJd(n,0),y=nToBs(n).y;
    const mj=x=>x==null?"":Math.round((x-base)*1440),m=x=>x==null?"":Math.round(x);
    const ids=[],seen=new Set();
    for(const e of eventsOf(n,true)){
      LANG="en";const a=e.f?fname(e.f):e.off[3];LANG="ne";const b=e.f?fname(e.f):e.off[4];
      if(seen.has(a))continue;seen.add(a);
      ids.push(event(a,b,e.f?e.f.desc:"",e.f?e.f.descNe:"",({hol:"h",part:"p",obs:"o",min:"m"})[kindOf(e,y)]||"o"));
    }
    for(const e of ECLD[n]||[]){LANG="en";const a=eclText(e);LANG="ne";const b=eclText(e);ids.push(event(a.title,b.title,a.sub,b.sub,"e"));}
    LANG="en";const sen=saitOf(n,true).map(k=>T("sk_"+k)),den=dashOf(n).map(dashLine);LANG="ne";const sne=saitOf(n,true).map(k=>T("sk_"+k)),dne=dashOf(n).map(dashLine);LANG="en";
    if(sen.length)ids.push(event("Saait: "+sen.join(", "),"साइत: "+sne.join(", "),"From the Nepal Panchang Nirnayak Bikas Samiti list (npns.gov.np).","","s"));
    den.forEach((x,i)=>ids.push(event("Dashain saait: "+x,"दशैं साइत: "+dne[i],"","","s")));
    const pk=X.panchak?(X.panchak.now?"n"+mj(X.panchak.until):"f"+mj(X.panchak.from)):"";
    D.push([({hol:"h",part:"p",obs:"o"})[dayKind(n)]||"-",s(p.en),s(p.np),s(p.ns),m(d.st[0]),m(d.st[1]),mj(d.moon[0]),mj(d.moon[1]),mj(d.tEnd),
      s(two(NAK[d.nk])),mj(d.nkEnd),s(two(YOG[d.yg])),mj(d.ygEnd),s(two(d.kar)),s(two(d.rashi)),m(d.rahu[0]),m(d.rahu[1]),m(d.yama[0]),m(d.yama[1]),m(d.gulika[0]),m(d.gulika[1]),m(d.abhijit[0]),m(d.abhijit[1]),
      s(two(X.sunIn)),s(two(X.ritu)),s(two(X.ayana)),s(two(X.north||X.samv)),m(X.brahma[0]),m(X.brahma[1]),X.durm.map(r=>m(r[0])+"-"+m(r[1])).join("+"),pk].join(",")+";"+ids.join(" "));
  }
  return {S,E,D,first:Math.round(nToAd(first).getTime()/864e5)};
}'''
def main():
    class Q(http.server.SimpleHTTPRequestHandler):
        def __init__(self,*a,**k): super().__init__(*a,directory=".",**k)
        def log_message(self,*a): pass
    srv=http.server.ThreadingHTTPServer(("127.0.0.1",0),Q);threading.Thread(target=srv.serve_forever,daemon=True).start()
    base=f"http://127.0.0.1:{srv.server_address[1]}"
    with sync_playwright() as p:
        b=p.chromium.launch(executable_path=os.environ.get("CHROME","/usr/bin/google-chrome"),args=["--no-sandbox"]);g=b.new_page()
        g.route("**/*",lambda r:r.continue_() if r.request.url.startswith(base) else r.abort());g.goto(base+"/patro/",wait_until="load")
        g.wait_for_function("SAIT.years&&SAIT.years[2083]")
        g.set_default_timeout(0);r=g.evaluate(JS,[2080,2095]);b.close()
    srv.shutdown();OUT.mkdir(parents=True,exist_ok=True)
    (OUT/"almanac.txt").write_text(f"{r['first']} {len(r['D'])} {len(r['S'])} {len(r['E'])}\n"+"\n".join(r["S"]+r["E"]+r["D"])+"\n",encoding="utf-8")
    print("days",len(r["D"]),"strings",len(r["S"]),"events",len(r["E"]),"bytes",(OUT/"almanac.txt").stat().st_size)
if __name__=="__main__": main()
