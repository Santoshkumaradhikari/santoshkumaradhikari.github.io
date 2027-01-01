const fs=require('fs'),path=require('path'),assert=require('assert/strict'),{JSDOM,VirtualConsole}=require('jsdom');
const p=path.join(__dirname,'../app/src/main/assets/ui/panel.html'),html=fs.readFileSync(p,'utf8');
let errors=[],calls=[],state={priv:false,home:true,level:1,accountPilot:false,welcomeHidden:false,version:"0.5.3",set:{block_popups:true},lists:{items:[]},stats:{}};
let v=new VirtualConsole();v.on('jsdomError',e=>errors.push(e.message));let d=new JSDOM(html,{url:'https://panel.test/',runScripts:'outside-only',pretendToBeVisual:true,virtualConsole:v}),w=d.window,$=id=>w.document.getElementById(id);
w.HTMLElement.prototype.scrollIntoView=function(){};
w.NB=new Proxy({state:()=>JSON.stringify(state),action:(a)=>{calls.push(a);if(a==='welcome_dismiss')state.welcomeHidden=true;if(a==='welcome_show')state.welcomeHidden=false}}, {get:(o,k)=> k in o?o[k]:(...args)=>'[]'});
w.eval([...w.document.querySelectorAll('script')].map(s=>s.textContent).join('\n;\n'));
let n=0;function eq(a,b){assert.equal(a,b);n++}
w.UI.show('home');eq($('homeWelcome').hidden,false);eq($('welcomeAccount').textContent,'Account & privacy');eq($('welcomeCopy').textContent.includes('not yet enabled'),true);
$('welcomeAccount').click();eq(calls.includes('panel:settings'),true);eq($('publicAccountStatus').hidden,false);eq($('accountPilotEntry').hidden,true);eq(calls.includes('accountpilot'),false);
w.UI.show('home');$('welcomeContinue').click();w.UI.refresh();eq($('homeWelcome').hidden,true);
w.UI.show('settings');eq($('welcomeRestore').hidden,false);$('welcomeAgain').click();w.UI.refresh();eq($('welcomeRestore').hidden,true);
w.UI.show('home');eq($('homeWelcome').hidden,false);state.priv=true;w.UI.show('home');eq($('homeWelcome').hidden,true);eq(w.document.body.classList.contains('priv'),true);
w.UI.show('settings');eq($('publicAccountStatus').hidden,true);eq($('accountPilotEntry').hidden,true);eq($('welcomeRestore').hidden,true);
state.priv=false;state.accountPilot=true;w.UI.show('home');eq($('welcomeAccount').textContent,'Sign in / join in Settings');$('welcomeAccount').click();eq($('accountPilotEntry').hidden,false);eq($('publicAccountStatus').hidden,true);w.document.querySelector('#accountPilotEntry button').click();eq(calls.includes('accountpilot'),true);
state.account={name:'Synthetic person',email:'private@example.test',minutes:4};w.UI.show('home');eq($('welcomeAccount').textContent,'Manage account');eq($('homeWelcome').textContent.includes('private@example.test'),false);eq($('welcomeContinue').textContent,'Continue browsing');
state.priv=true;w.UI.show('home');eq($('homeWelcome').hidden,true);
eq(w.document.querySelectorAll('#homeWelcome').length,1);eq(errors.length,0);
console.log(n+' welcome/account panel assertions passed');d.window.close();
