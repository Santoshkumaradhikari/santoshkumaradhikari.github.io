function paintSitePrivacy(st){
  const set=st.set||{};
  const put=(id,value)=>{const el=document.getElementById(id); if(el) el.textContent=value;};
  const known=!!st.host&&!st.home;
  const level = Number.isInteger(st.level) && st.level >= 0 && st.level < LVNAME.length ? LVNAME[st.level] : null;
  const strict=typeof set.strict_privacy==="boolean"?set.strict_privacy:null;
  const filtering = !known ? "No website selected"
    : st.pausedHere === true ? "Temporarily paused"
    : level === "Off" ? "Off globally"
    : st.siteOn === false ? "Off for this site"
    : st.siteOn === true && level ? level + " (on here)" : "Unknown";
  const protocol = typeof st.url === "string" ? st.url.toLowerCase() : "";
  put("nbSiteFilter",filtering);
  put("nbSiteConnection",!known ? "No website selected" :
    protocol.startsWith("https:") ? "HTTPS address" : protocol.startsWith("http:") ? "HTTP · not encrypted" : "Unknown");
  put("nbSiteCookie",!known ? "No website selected" : strict===true ? "First-party only requested (Strict)" :
    st.extraCookieBlock===true ? "Extra tab restriction requested" :
    set.block_3p===true ? "Cross-site isolation configured" :
    strict===false && set.block_3p===false ? "Default cookie policy" : "Unknown");
  put("nbSiteScripts",!known ? "No website selected" :
    set.js===false ? "Off globally" : st.scriptsOff===true ? "Off for this tab" :
    set.js===true && st.scriptsOff===false ? "Allowed by browser setting" : "Unknown");
  put("nbSiteProfile",strict===true ? (set.extreme_fingerprint===true ? "Strict + Extreme requested" : "Strict configured") :
    strict===false ? "Compatibility configured" : "Unknown");
  put("nbSiteTab",!known ? "No website selected" : st.priv===true ? "Private tab" : st.priv===false ? "Regular tab" : "Unknown");
}

function paintUpdateSummary(st){
  const put=(id,value)=>{const el=document.getElementById(id); if(el) el.textContent=value;};
  const version=typeof st.version==="string"&&st.version ? st.version : "Unknown";
  put("nbUpdateInstalled", version+(Number.isInteger(st.buildCode) && st.buildCode>0 ? " · build "+st.buildCode : ""));
  put("nbUpdateEngine", typeof st.engineVersion==="string"&&st.engineVersion ? st.engineVersion : "Unknown");
  put("nbUpdateAvailable", typeof st.updateVersion==="string"&&st.updateVersion ? st.updateVersion+" · listed on preview channel" : "No version confirmed");
  put("nbUpdateStatus", typeof st.updateStatus==="string"&&st.updateStatus ? st.updateStatus : "Not checked in this session");
  const time=Number.isFinite(st.updateCheckedAt)&&st.updateCheckedAt>0?new Date(st.updateCheckedAt):null;
  put("nbUpdateTime",time&&!isNaN(+time)?"Last checked: "+time.toLocaleString():"No completed check this session");
}
