const {chromium}=require('playwright');
const svg = (full) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108">
<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#e0213f"/><stop offset="1" stop-color="#7a0819"/></linearGradient>
<linearGradient id="s" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="1" stop-color="#ffe3e8"/></linearGradient></defs>
${full ? '<rect width="108" height="108" fill="url(#g)"/>' : '<rect x="4" y="4" width="100" height="100" rx="24" fill="url(#g)"/>'}
<g transform="translate(54 55)">
 <path d="M0 -27 L22 -19 V-2 C22 13 12 23 0 28 C-12 23 -22 13 -22 -2 V-19 Z" fill="url(#s)"/>
 <path d="M-15 10 L-6 -3 L-1 3 L5 -7 L15 10 Z" fill="#c8102e"/>
 <path d="M5 -7 L8.2 -2.4 L5.6 -3.6 L3.2 -1.6 Z" fill="#ffffff"/>
 <path d="M-6 -3 L-3.6 0.4 L-5.4 -0.4 L-7.4 1 Z" fill="#ffffff"/>
</g></svg>`;
(async()=>{const b=await chromium.launch(); const p=await b.newPage();
 const out={"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192};
 for (const [d,px] of Object.entries(out)) {
   for (const [name, full, size] of [["ic_launcher", false, px], ["ic_maskable", true, Math.round(px*108/48)]]) {
     await p.setViewportSize({width:size,height:size});
     await p.setContent(`<html><body style="margin:0;background:transparent">${svg(full).replace('width="108" height="108"',`width="${size}" height="${size}"`)}</body></html>`);
     await p.screenshot({path:`../app/res/mipmap-${d}/${name}.png`, omitBackground:true, clip:{x:0,y:0,width:size,height:size}});
   }
 }
 await p.setViewportSize({width:512,height:512});
 await p.setContent(`<html><body style="margin:0">${svg(false).replace('width="108" height="108"','width="512" height="512"')}</body></html>`);
 await p.screenshot({path:'icon512.png', omitBackground:true});
 await b.close();})();
