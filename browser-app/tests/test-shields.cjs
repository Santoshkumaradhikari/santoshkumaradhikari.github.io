const fs=require('node:fs'), vm=require('node:vm'),assert=require('node:assert/strict');
const html=fs.readFileSync('browser-app/app/assets/ui/panel.html','utf8');
const activity=fs.readFileSync('browser-app/src/np/com/santoshkumaradhikari/browser/BrowserActivity.java','utf8');
const controls=Object.fromEntries([...html.matchAll(/\bid="([A-Za-z0-9_-]+)"/g)].map(m=>[m[1],{classList:{toggle(){}}}]));
const script=html.split('<script>')[1].split('</script>')[0];
const S={level:6,host:'news.example',siteOn:true,blocked:3,why:'Filter rule · ads.example',set:{js:true,block_3p:true}};
let count=0;
function check(value){assert.ok(value);count++}
const ctx={S,$:k=>controls[k],document:{querySelectorAll:()=>[]}};
vm.runInNewContext(script.slice(script.indexOf('const LVNAME'),script.indexOf('function paintClosed')),ctx);
ctx.paintShields();
check(!controls.shTools.hidden && !controls.pauseHere.disabled);
check(controls.shReasons.textContent===S.why);
check(controls.tabCookies.disabled && !controls.tabScripts.disabled);
S.priv=true; S.pausedHere=true; S.scriptsOff=true; S.set.block_3p=false;
ctx.paintShields();
check(controls.editHosts.hidden);
check(controls.pauseHere.textContent==='Resume now');
check(controls.tabScripts.textContent==='Enable scripts in tab' && !controls.tabCookies.disabled);
S.host='';S.pausedHere=false;
ctx.paintShields();check(controls.shTools.hidden && controls.pauseHere.disabled);
for(const key of ['pausesite','tabscripts','tabcookies','pickbox','undobox','restorevideo','undosponsor','edithosts']){
 check(html.includes('data-act="'+key+'"') && activity.includes('"'+key+'".equals(a)'));
}
check(html.includes('NB.rollback(') && activity.includes('public void rollback('));
console.log(count+' Shields panel checks passed');
