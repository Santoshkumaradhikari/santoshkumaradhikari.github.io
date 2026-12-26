export const MM = 72 / 25.4;
export const PAPER = Object.freeze({ A4:[210,297], Letter:[215.9,279.4], Legal:[215.9,355.6], A3:[297,420], A5:[148,210], A6:[105,148], Tabloid:[279.4,431.8], B5:[176,250] });
export const MAX_SHEETS = 32;

export function selectedPages({range,current,expression,subset,reverse}, count) {
  let pages;
  if(range === 'current') pages=[current];
  else if(range === 'all') pages=Array.from({length:count},(_,i)=>1+i);
  else {
    const values = expression.trim().split(','), found=new Set();
    for(const item of values) {
      const m = item.trim().match(/^(\d+)(?:\s*[-–]\s*(\d+))?$/);
      if(!m) throw Error('Enter page numbers like 1–3, 5.');
      const a=Number(m[1]), b=Number(m[2]??a);
      if(a<1||b<a||b>count) throw Error(`Use ascending page ranges between 1 and ${count}.`);
      for(let n=a;n<=b;n++) found.add(n);
    }
    pages=[...found].sort((a,b)=>a-b);
  }
  if(subset!=='all') pages=pages.filter(n=>n%2===(subset==='odd'?1:0));
  if(reverse) pages.reverse();
  if(!pages.length) throw Error('No pages match these settings.');
  return pages;
}

export function makePlan(o, pages, sizes) {
  const first=sizes.get(pages[0]);
  if(!first||!(PAPER[o.paper]||o.paper==='Custom')||!Number.isFinite(o.margin)||o.margin<0||o.margin>30)throw Error("Invalid paper or margin.");
  const landscape=o.mode==='booklet'||o.orientation==='landscape'||(o.orientation==='auto'&&first.w>first.h);
  let dimensions=PAPER[o.paper];
  if(o.paper==='Custom'){if(![o.paperW,o.paperH].every(v=>Number.isFinite(v)&&v>=40&&v<=600))throw Error('Custom paper dimensions must be 40–600 mm.');dimensions=[Math.min(o.paperW,o.paperH),Math.max(o.paperW,o.paperH)];}
  const [wMm,hMm]=landscape?[...dimensions].reverse():dimensions;
  const w=wMm*MM,h=hMm*MM,m=o.margin*MM,iw=w-2*m,ih=h-2*m;
  if(iw<=0||ih<=0)throw Error("Margins exceed printable area.");
  const sheets=[];
  const fit=(n,x,y,cw,ch,scaling='fit')=>{
    const box={x,y,w:cw,h:ch}; if(!n) return {n:null,box};
    const {w:pw,h:ph}=sizes.get(n);
    const ratio=Math.min(cw/pw,ch/ph);
    const s=scaling==='actual'?1:scaling==='custom'?o.scale/100:scaling==='shrink'?Math.min(1,ratio):ratio;
    return {n,box,x:x+(cw-pw*s)/2,y:y+(ch-ph*s)/2,w:pw*s,h:ph*s,border:o.mode==='multiple'&&o.borders};
  };
  if(o.mode==='poster'){
    const bleed=o.overlap*MM,dx=iw-bleed,dy=ih-bleed;
    if(dx<=0||dy<=0)throw Error("Reduce poster overlap or margins.");
    for(const n of pages) {
      const {w:pw,h:ph}=sizes.get(n);
      const s=o.tileScale/100,vw=pw*s,vh=ph*s;
      const cols=Math.max(1,Math.ceil((vw-bleed)/dx)), rows=Math.max(1,Math.ceil((vh-bleed)/dy));
      if(sheets.length+cols*rows>MAX_SHEETS) throw Error(`Too many poster tiles. Use fewer pages or a smaller tile scale (limit ${MAX_SHEETS} sheets).`);
      for(let r=0;r<rows;r++) for(let c=0;c<cols;c++) sheets.push([{n,box:{x:m,y:m,w:iw,h:ih},x:m-c*dx,y:m-r*dy,w:vw,h:vh}]);
    }
  } else if (o.mode==='booklet') {
    const p=pages.slice(); while(p.length%4) p.push(null);
    for(let k=0;k<p.length/4;k++){
      const a=k*2,b=p.length-1-a;
      for(const [left,right] of [[p[b],p[a]],[p[a+1],p[b-1]]])
        sheets.push([fit(left,m,m,iw/2,ih),fit(right,m+iw/2,m,iw/2,ih)]);
    }
  } else if (o.mode==='multiple') {
    const [cols,rows]=o.nup===2?(landscape?[2,1]:[1,2]):o.nup===4?[2,2]:o.nup===6?(landscape?[3,2]:[2,3]):[3,3];
    const cw=iw/cols,ch=ih/rows;
    for(let i=0;i<pages.length;i+=o.nup) sheets.push(pages.slice(i,i+o.nup).map((n,j)=>fit(n,m+(j%cols)*cw+3,m+Math.floor(j/cols)*ch+3,cw-6,ch-6)));
  } else {
    for(const n of pages) sheets.push([fit(n,m,m,iw,ih,o.scaling)]);
  }
  if(!sheets.length||sheets.length>MAX_SHEETS) throw Error(`Choose a smaller batch (up to ${MAX_SHEETS} sheets per job).`);
  return {w,h,wMm,hMm,sheets};
}
