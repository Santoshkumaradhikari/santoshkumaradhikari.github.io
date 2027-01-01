(function () {
  if (window.__nbMedia || !window.NBMedia) return;
  var pinned = null, last = '', pending = false, fit = 'fit';
  // Preserve site-defined properties and restore them when background play is disabled.
  var saved = null, enabledByUser = false, pipRequested = false, lastInput = 0, deliberate = false;
  var preparing = false;
  var report = typeof nbReport === 'function' ? nbReport : window.NBMedia.state.bind(window.NBMedia);
  function background(enabled) {
    enabledByUser = enabled;
    var m = best();
    applyBackground(!!(m && !m.ended && !m.error && ((enabled && active(m)) ||
      ((pipRequested || preparing) && !deliberate))));
  }
  function suppress(event) { event.stopImmediatePropagation(); }
  function blur(event) { if (event.target === window) suppress(event); }
  function applyBackground(enabled) {
    if (!!saved === enabled) return;
    var values = {hidden:false, visibilityState:'visible', webkitHidden:false,
      webkitVisibilityState:'visible', hasFocus:function () { return true; }};
    if (enabled) saved = {};
    Object.keys(values).forEach(function (key) {
      try {
        if (enabled) {
          saved[key] = Object.getOwnPropertyDescriptor(document,key);
          Object.defineProperty(document,key,{configurable:true,value:values[key]});
        } else if (saved[key]) Object.defineProperty(document,key,saved[key]);
        else delete document[key];
      } catch (ignored) { /* Some WebViews expose read-only properties. */ }
    });
    var method = enabled ? 'addEventListener' : 'removeEventListener';
    window[method]('visibilitychange',suppress,true);
    window[method]('webkitvisibilitychange',suppress,true);
    window[method]('blur',blur,true);
    document[method]('freeze',suppress,true);
    if (!enabled) saved = null;
  }
  var events = ['play','playing','loadeddata','canplay','pause','ended','error','loadedmetadata','emptied','resize','ratechange'];
  function active(m) { return !m.paused && !m.ended; }
  function video(m) { return m && m.tagName === 'VIDEO' && m.videoWidth > 0; }
  function youtube() {
    return !!window.location && /^((m\.|www\.|music\.)?youtube\.com|(www\.)?youtube-nocookie\.com)$/i.test(window.location.hostname);
  }
  function netflix() {
    return !!window.location && /^(www\.)?netflix\.com$/i.test(window.location.hostname);
  }
  // Opt out when the player, badge or running countdown is ambiguous.
  function netflixBreak(m) {
    var box=m.closest('.watch-video,.watch-video--player-view,[data-uia="player"]');
    if (!box || !box.querySelector || !box.querySelectorAll || box.querySelectorAll('video').length!==1) return null;
    var badge=box.querySelector('[data-uia="ad-countdown"],[data-uia="ads-countdown"],[data-uia="ad-break-countdown"]');
    if (!badge || !badge.getClientRects().length || badge.closest('[hidden],[aria-hidden="true"]')) return null;
    var css=window.getComputedStyle(badge);
    return css.visibility==='visible' && Number(css.opacity)>0 && /\d/.test(badge.textContent || '') ? box : null;
  }
  function mainPlayer(m) {
    return video(m) && m.closest && m.closest('#movie_player, #player-container-id, ytm-player') &&
      !m.closest('ytm-video-preview, ytm-inline-preview, #video-preview');
  }
  function candidates() {
    var items = Array.prototype.slice.call(document.querySelectorAll('video,audio'));
    var root = document.fullscreenElement || document.webkitFullscreenElement;
    if (root && root.contains) {
      var inside = items.filter(function(m) { return video(m) && root.contains(m); });
      if (inside.length) items = inside;
    }
    if (youtube() && /^\/shorts\//.test(window.location.pathname)) {
      var shorts=items.filter(function(m) {
        return video(m) && m.closest && m.closest('ytd-reel-video-renderer[is-active],ytm-reel-item-renderer[is-active],[is-active] #shorts-player');
      });
      if(shorts.length) return shorts;
    }
    if (youtube() && (window.location.pathname === '/watch' || /^\/live\//.test(window.location.pathname))) {
      var primary = items.filter(mainPlayer);
      if (primary.length) {
        var visible = primary.filter(function(m) {
          if (m === pinned || !m.getBoundingClientRect) return true;
          var box = m.getBoundingClientRect();
          return box.width > 1 && box.height > 1;
        });
        return visible.length ? visible : primary;
      }
    }
    return items;
  }
  function successor() {
    var videos = candidates();
    var found = null;
    for (var i = 0; i < videos.length; i++) {
      var v = videos[i];
      if (!video(v) || !active(v) || v === pinned || (v.muted && pinned && !pinned.muted)) continue;
      if (found) return null;
      found = v;
    }
    return found;
  }
  function best() {
    var items = candidates();
    if (pinned && items.indexOf(pinned) !== -1) {
      return active(pinned) || deliberate ? pinned : successor() || pinned;
    }
    function rank(m) { return active(m) ? 3 : m.ended ? 0 : m.currentTime > 0 ? 2 : 1; }
    items.sort(function (a,b) {
      return rank(b)-rank(a) || (b.videoWidth*b.videoHeight || 0)-(a.videoWidth*a.videoHeight || 0);
    });
    return items[0] || null;
  }
  var trackSnapshot=null;
  function webTracks() {
    trackSnapshot=null;
    var m=best();
    if(!video(m) || m.error || m.ended || m.closest && m.closest(adSelector)) return '';
    var list=[], refs=[];
    for(var i=0;m.textTracks && i<m.textTracks.length && list.length<40;i++){
      var t=m.textTracks[i];
      if(t.kind!=='subtitles' && t.kind!=='captions') continue;
      refs.push(t);
      list.push((t.mode==='showing'?'✓ ':'')+String(t.label || t.language || 'Track '+(i+1)).slice(0,70));
    }
    trackSnapshot={m:m,url:m.currentSrc,tracks:refs};
    return JSON.stringify([m.videoWidth,m.videoHeight,list,!!m.mediaKeys,
      /^blob:/.test(m.currentSrc||''),isFinite(m.duration)]);
  }
  function webCaption(index) {
    var x=trackSnapshot;trackSnapshot=null;
    if(!x || best()!==x.m || x.m.currentSrc!==x.url || !document.contains(x.m) ||
        x.m.ended || x.m.error || x.m.closest && x.m.closest(adSelector) ||
        index< -1 || index>=x.tracks.length) return false;
    var activeTracks=Array.prototype.slice.call(x.m.textTracks);
    if(x.tracks.some(function(t){return activeTracks.indexOf(t)<0;})) return false;
    x.tracks.forEach(function(t,i){t.mode=i===index?'showing':'disabled';});
    return true;
  }
  function playerInfo(){
    var m=best();
    if(!mainPlayer(m) || m.ended || m.error || !document.contains(m)) return 'none,0';
    if(m.closest(adSelector) || adMedia===m) return 'ad,0';
    var kind=m.mediaKeys?'protected':m.srcObject || /^blob:/.test(m.currentSrc||'')?'browser':
        !isFinite(m.duration)?'live':m.paused?'paused':'active';
    var ms=isFinite(m.currentTime) && m.currentTime>0 && isFinite(m.duration)?Math.floor(m.currentTime*1000):0;
    return kind+','+ms;
  }
  var transfer=null;
  function youtubeTransfer() {
    transfer=null;
    var m=best();
    if (!youtube() || window.location.pathname!=='/watch' || !mainPlayer(m) || !active(m) ||
        m.mediaKeys || m.srcObject || m.error || m.seeking || !isFinite(m.duration) || !(m.duration>0) ||
        m.closest(adSelector) || adMedia===m || !/^https:\/\/[a-z0-9-]+\.googlevideo\.com\/videoplayback\?/.test(m.currentSrc)) return '';
    var root=m.closest('#movie_player, #player-container-id, ytm-player');
    if(!root.querySelectorAll || root.querySelectorAll('video').length!==1) return '';
    transfer={media:m,src:m.currentSrc};
    return JSON.stringify([m.currentSrc,Math.floor(m.currentTime*1000)]);
  }
  function returnTransfer(ms,resume) {
    var old=transfer; transfer=null;
    if(!old || old.media!==best() || old.src!==old.media.currentSrc || !document.contains(old.media) ||
       old.media.ended || old.media.error || old.media.closest(adSelector) || !old.media.paused) return;
    if(ms>=0 && ms<old.media.duration*1000) old.media.currentTime=ms/1000;
    if(resume) play();
  }
  // For the Cast button: seven lines (address, built-in-page, protected, position ms, kind, live, title).
  // Only the player's own address goes to the app; nothing is fetched here.
  function castInfo() {
    var m = best();
    if (!m || m.error || (m.closest && m.closest(adSelector)) || adMedia === m) return '';
    var u = String(m.currentSrc || m.src || '');
    var built = !!m.srcObject || /^(blob|data|mediasource):/i.test(u);
    if (built || u.length > 8192 || /[\r\n]/.test(u)) u = '';
    var ms = isFinite(m.currentTime) && m.currentTime > 0 ? Math.floor(m.currentTime * 1000) : 0;
    var title = String(document.title || '').replace(/\s+/g, ' ').trim().slice(0, 200);
    return [u, built ? 1 : 0, m.mediaKeys ? 1 : 0, ms, m.tagName === 'AUDIO' ? 'audio' : 'video',
      isFinite(m.duration) ? 0 : 1, title].join('\n');
  }
  function direct() {
    var m=best(), u=video(m) && (m.currentSrc || m.src);
    return u && !m.mediaKeys && /^https:\/\/[^?#]+\.(mp4|webm|m4v|m3u8|mpd)(\?[^#]*)?$/i.test(u) ? u : '';
  }
  function source(m) {
    var u = video(m) && (m.currentSrc || m.src);
    return u && /^https?:\/\/[^?#]+\.(mp4|webm|m4v|ogv|mov)([?#]|$)/i.test(u) ? u : '';
  }
  function style(id, css) {
    var el = document.getElementById(id);
    if (!el && !css) return;
    if (!el) {
      el = document.createElement('style');
      el.id = id;
      (document.head || document.documentElement).appendChild(el);
    }
    if (el.textContent !== css) el.textContent = css;
  }
  var cleanHeader = false, headerObserver;
  function markPrompts() {
    var buttons = document.querySelectorAll('ytm-mobile-topbar-renderer button, ytm-mobile-topbar-renderer a, header button, header a');
    Array.prototype.forEach.call(buttons,function (el) {
      var label = (el.getAttribute('aria-label') || el.textContent || '').trim();
      el.classList.toggle('__nbAppPrompt',cleanHeader && /^open (in )?(youtube )?app$/i.test(label));
    });
  }
  // Brave-style YouTube page clean-up. Bits: 1 Shorts, 2 recommended videos, 4 comments and chat, 8 thumbnails.
  function youtubeHide(mask) {
    if (!youtube()) return;
    mask = mask | 0;
    var css = '';
    if (mask & 1) css += 'ytm-reel-shelf-renderer,ytm-shorts-lockup-view-model,ytm-shorts-lockup-view-model-v2,ytm-reel-item-renderer,grid-shelf-view-model:has(ytm-shorts-lockup-view-model),ytm-rich-section-renderer:has(ytm-shorts-lockup-view-model),ytm-rich-section-renderer:has(ytm-reel-shelf-renderer),ytm-rich-item-renderer:has(a[href^="/shorts/"]),ytm-video-with-context-renderer:has(a[href^="/shorts/"]),ytm-compact-video-renderer:has(a[href^="/shorts/"]),ytm-pivot-bar-item-renderer:has(.pivot-shorts){display:none!important}';
    if (mask & 2) css += 'ytm-item-section-renderer[section-identifier="related-items"],ytm-watch-next-secondary-results-renderer,.related-chips-slot-wrapper,.ytp-ce-element,.ytp-endscreen-content,.ytp-autonav-endscreen-upnext-container,.ytp-videowall-still,.videowall-endscreen{display:none!important}';
    if (mask & 4) css += 'ytm-comments-entry-point-header-renderer,ytm-comment-section-renderer,ytm-item-section-renderer[section-identifier="comment-item-section"],ytm-engagement-panel-section-list-renderer[target-id*="comment"],ytm-live-chat-renderer,ytm-merch-shelf-renderer,ytm-watch-metadata-app-promo-renderer{display:none!important}';
    if (mask & 8) css += 'ytm-thumbnail-cover img,yt-thumbnail-view-model img,.media-item-thumbnail-container img,.video-thumbnail-img,.video-thumbnail-container-large img,ytm-shorts-lockup-view-model img{visibility:hidden!important}ytm-thumbnail-cover,yt-thumbnail-view-model,.media-item-thumbnail-container,.video-thumbnail-container-large{background:rgba(128,128,128,.25)!important}';
    style('__nbYTHide', css);
  }
  function youtubeHeader(enable) {
    if (!youtube() || cleanHeader === enable) return;
    cleanHeader = enable;
    if (headerObserver) headerObserver.disconnect();
    style('__nbYTHeader',enable ?
      'ytm-mobile-topbar-renderer ytm-open-app-button-renderer,ytm-mobile-topbar-renderer .mobile-topbar-header-open-in-app-button,.__nbAppPrompt{display:none!important}' : '');
    markPrompts();
    if (enable) {
      headerObserver = new MutationObserver(function (changes) {
        for (var i=0; i<changes.length; i++) {
          var t = changes[i].target;
          if ((t.closest && t.closest('header,ytm-mobile-topbar-renderer')) ||
            Array.prototype.some.call(changes[i].addedNodes,function (n) {
              return n.matches && (n.matches('header,ytm-mobile-topbar-renderer') || n.querySelector('header,ytm-mobile-topbar-renderer'));
            })) { markPrompts(); break; }
        }
      });
      headerObserver.observe(document,{childList:true,subtree:true});
    }
  }
  var skipAvailable = false, lastButton = null, lastClick = 0;
  // Only the site's own visible, enabled Skip control. Never touch an ad link or seek the ad.
  function skipAvailableAd(event) {
    if (!skipAvailable || !youtube() || document.hidden || !video(event.target) || !active(event.target)) return;
    var player = event.target.closest && event.target.closest(adSelector);
    if (!player || !player.querySelector || (player.getAttribute && player.getAttribute('is-ad')==='false')) { lastButton = null; return; }
    if (event.target!==best()) return;
    var selector = 'button.ytp-ad-skip-button,button.ytp-skip-ad-button,button.ytp-ad-skip-button-modern,button.ytp-ad-skip-button-slot,button.ytp-skip-ad-button-modern,button.ytp-ad-skip-button-v2,.ytp-ad-skip-button-container button.ytp-button,button.ytp-skip-ad-button-v2';
    var buttons = player.querySelectorAll ? player.querySelectorAll(selector) : [player.querySelector(selector)];
    for (var i=0; i<buttons.length; i++) {
      if (clickSkip(buttons[i])) break;
    }
  }
  function clickSkip(button) {
    if (!button || button.form || button.disabled || button.hidden || button.getAttribute('aria-disabled')==='true' ||
        button.closest('a,[hidden],[aria-hidden="true"]')) return;
    var now = Date.now();
    var b=button.getBoundingClientRect();
    if (!(b.width>0 && b.height>0)) return;
    var top=document.elementFromPoint(b.left+b.width/2,b.top+b.height/2);
    if (!top || !button.contains(top)) return;
    var css=window.getComputedStyle(button);
    if (css.visibility!=='visible' || Number(css.opacity)<0.5 || css.pointerEvents==='none') return;
    if (now-lastClick < 500 || (button === lastButton && now-lastClick < 3000)) return true;
    lastButton=button;
    lastClick=now;
    button.click();
    return true;
  }
  document.addEventListener('timeupdate',function(e){
    if (muteAds && netflix() && e.target && e.target.tagName==='VIDEO') syncAd(best());
    else if (muteAds && e.target && e.target.tagName==='VIDEO' &&
        (e.target===adMedia || !adMedia || !document.contains(adMedia)) &&
        (adMedia || !adObserver || (e.target.closest && e.target.closest(adSelector)))) syncAd(e.target===adMedia ? e.target : best());
    if (skipAvailable) skipAvailableAd(e);
    if (markers.length) skipSponsor(e);
  },true);
  var muteAds=false, adMedia=null, mutedByBrowser=false;
  var adTimer=null, expiredMedia=null;
  var observedPlayer=null, adObserver=null, adLabel=null;
  var adSelector='#movie_player.ad-showing,.html5-video-player.ad-showing,'+
    '#movie_player.ad-interrupting,.html5-video-player.ad-interrupting,'+
    '#player-container-id.ad-showing,#player-container-id.ad-interrupting,ytm-player.ad-showing,ytm-player.ad-interrupting,'+
    '#movie_player[is-ad="true"],ytm-player[is-ad="true"],#player-container-id[is-ad="true"],'+
    '#shorts-player.ad-showing,#shorts-player.ad-interrupting,ytm-reel-item-renderer[is-active][is-ad]:not([is-ad="false"]),ytd-reel-video-renderer[is-active][is-ad]:not([is-ad="false"])';
  // Keep controls and the real timeline intact. The CSS stops matching immediately
  // when the player drops its ad marker, even if timeupdate has stopped.
  function adStyle(on) {
    var css=on && netflix() ? 'html body video.__nbAdVideo.__nbAdVideo{filter:brightness(0)!important;transition:none!important}' : '';
    if (on) adSelector.split(',').forEach(function(selector) {
      css+='html body '+selector+' video.__nbAdVideo{filter:brightness(0)!important;transition:none!important}'+
        'html body '+selector+' > .__nbBreak{display:block!important;visibility:visible!important;'+
        'position:absolute!important;top:22%!important;left:50%!important;transform:translateX(-50%)!important;'+
        'background:#1c2332!important;color:#f1f5ff!important;font:500 13px/1.4 sans-serif!important;'+
        'padding:6px 12px!important;border-radius:16px!important;white-space:nowrap!important;'+
        'pointer-events:none!important;z-index:2147483647!important}';
    });
    style('__nbBreakCSS',css);
  }
  function releaseAd() {
    var old=adMedia, restore=mutedByBrowser;
    if (adTimer!==null) { window.clearTimeout(adTimer); adTimer=null; }
    if (old && old.classList) old.classList.remove('__nbAdVideo');
    adMedia=null;
    mutedByBrowser=false;
    if (adLabel && adLabel.parentNode) adLabel.parentNode.removeChild(adLabel);
    adLabel=null;
    if (old && restore && old.muted) old.muted=false;
    if(old && pipRequested) schedule();
  }
  function restoreVideo() {
    if(!adMedia) return false;
    expiredMedia=adMedia;
    releaseAd();
    return true;
  }
  var observedVideo=null;
  function watchPlayer(player,media) {
    observedVideo=player ? media : null;
    if (observedPlayer===player) return;
    if (adObserver) adObserver.disconnect();
    observedPlayer=player;
    adObserver=null;
    if (!player || !player.classList || !window.MutationObserver) return;
    adObserver=new window.MutationObserver(function(changes){
      if (changes && !changes.some(function(change) {
        return change.target===player || (change.target.contains && observedVideo && change.target.contains(observedVideo));
      })) return;
      if (muteAds && observedPlayer===player) syncAd(best());
    });
    adObserver.observe(player,{attributes:true,attributeFilter:['class','is-ad','is-active'],subtree:true});
  }
  // A class alone may be stale. Extend only for a changing, visible ad timer
  // belonging to the same playing video. Never extend indefinitely.
  function countdown(m) {
    if (!youtube() || !document.contains(m) || !active(m) || m.error || m.seeking) return '';
    var box=m.closest(adSelector);
    if (!box || !box.querySelectorAll || box.querySelectorAll('video').length!==1 ||
        (box.getAttribute && box.getAttribute('is-ad')==='false')) return '';
    var badge=box.querySelector('.ytp-ad-duration-remaining,.ytp-ad-preview-text,.ytp-ad-text.ytp-ad-preview-text-modern');
    if (!badge || !badge.getClientRects().length || badge.closest('[hidden],[aria-hidden="true"]')) return '';
    var css=window.getComputedStyle(badge);
    if (css.visibility!=='visible' || Number(css.opacity)<0.5) return '';
    var match=(badge.textContent || '').match(/(?:[0-9]+:)?[0-9]+/g);
    return match ? match.join('/') : '';
  }
  function guardBreak(m, renewals) {
    var initial=countdown(m), position=m.currentTime;
    adTimer=window.setTimeout(function(){
      if (adMedia!==m) return;
      var fresh=countdown(m);
      if (renewals<2 && initial && fresh && fresh!==initial && m.currentTime!==position) {
        guardBreak(m, renewals+1);
        return;
      }
      expiredMedia=m;
      releaseAd();
    },45000);
  }
  function syncAd(m) {
    if (!muteAds || !(youtube() || netflix())) {expiredMedia=null;watchPlayer(null);releaseAd();return;}
    var valid=m && m.tagName==='VIDEO' && m.readyState!==0 && !m.ended && !m.error && m.closest && document.contains(m);
    var showing=valid && (netflix() ? netflixBreak(m) : m.closest(adSelector));
    if(showing && showing.getAttribute && showing.getAttribute('is-ad')==='false') showing=null;
    if (!showing || expiredMedia!==m) expiredMedia=null;
    if (expiredMedia && expiredMedia===m) return;
    var player=valid && youtube() && (m.closest('ytm-player,#player-container-id,ytm-reel-item-renderer,ytd-reel-video-renderer') ||
      m.closest('#movie_player,.html5-video-player,#shorts-player')) || showing || null;
    if (adMedia && (adMedia!==m || !showing || (!netflix() && observedPlayer!==player))) releaseAd();
    watchPlayer(netflix() ? null : player,m);
    if (!showing || adMedia===m) return;
    adMedia=m;
    if(pipRequested) schedule();
    if(m.classList) m.classList.add('__nbAdVideo');
    if (window.setTimeout && window.clearTimeout) guardBreak(m,0);
    mutedByBrowser=!m.muted;
    if(mutedByBrowser) m.muted=true;
    if (showing.appendChild && !netflix()) {
      adLabel=document.createElement('span');
      adLabel.className='__nbBreak';
      adLabel.textContent='Ad break · waiting for video';
      adLabel.style.display='none';
      showing.appendChild(adLabel);
    }
  }
  document.addEventListener('volumechange',function(e) {
    if(e.target===adMedia && !adMedia.muted) mutedByBrowser=false;
  },true);
  document.addEventListener('pagehide',function(){watchPlayer(null); releaseAd();},true);
  document.addEventListener('pageshow',function(){if(muteAds) syncAd(best());},true);
  function onReady(type,e) {
    if (!e || !e.target || e.target.tagName!=='VIDEO' || !youtube() || (!muteAds && !skipAvailable)) return;
    if (muteAds && (adMedia || (e.target.closest && e.target.closest(adSelector)))) syncAd(best());
    if (skipAvailable && (type==='playing' || type==='canplay')) skipAvailableAd(e);
  }
  function cards(enabled, useSkip, useMute, shieldLevel) {
    muteAds=!!useMute && (youtube() || netflix());
    adStyle(muteAds);
    syncAd(muteAds ? best() : null);
    skipAvailable = !!useSkip && youtube();
    if(skipAvailable) {var current=best();if(current) skipAvailableAd({target:current});}
    if (!youtube()) return;
    // At higher Gecko Shields levels collapse only dedicated ad wrappers.
    // Never hide a generic video, Shorts reel, content shelf or playback control.
    var extraAdGroups = '';
    if (enabled && typeof shieldLevel === 'number' && shieldLevel >= 3 && shieldLevel <= 6) {
      extraAdGroups = 'ytd-rich-item-renderer:has(> #content > ad-slot-renderer-view-model:only-child),'+
        'ytm-rich-item-renderer:has(> ytm-ad-slot-renderer-view-model:only-child)';
      if (shieldLevel >= 4) extraAdGroups += ',ytm-item-section-renderer:has(> ytm-in-feed-ad-layout-renderer:only-child),'+
        'ytd-item-section-renderer:has(> #contents > ytd-search-ad-renderer:only-child)';
      if (shieldLevel >= 5) extraAdGroups += ',ytd-rich-item-renderer:has(> #content > ytd-in-feed-ad-layout-renderer:only-child),'+
        'ytm-item-section-renderer:has(> ytm-companion-slot-renderer:only-child)';
    }
    style('__nbShieldAdGroups',extraAdGroups ?
      '@supports selector(:has(*)){' + extraAdGroups + '{display:none!important}}' : '');
    style('__nbAdGroups',enabled ?
      '@supports selector(:has(*)){ytd-rich-item-renderer:has(> #content > ytd-ad-slot-renderer),ytm-rich-item-renderer:has(> ytm-ad-slot-renderer),ytm-item-section-renderer:has(> ytm-ad-slot-renderer:only-child){display:none!important}}':'');
    style('__nbAdCards',enabled ?
      'ytm-ad-slot-renderer-view-model,ytm-promoted-sparkles-text-search-renderer-view-model,ytd-promoted-video-renderer,ytm-in-feed-ad-layout-renderer-view-model,ytd-in-feed-ad-layout-renderer-view-model,'+
      'ytm-promoted-video-renderer,ytm-search-pyv-renderer,ytm-display-ad-renderer,ytm-companion-slot-renderer,'+
      'ytd-promoted-sparkles-renderer,ytm-banner-promo-renderer,ytm-video-masthead-ad-v3-renderer,'+
      'ytm-in-feed-ad-layout-renderer,ytm-promoted-sparkles-web-renderer,ytm-action-companion-ad-renderer,'+
      'ytm-search-ad-renderer,ytd-search-ad-renderer,ytm-companion-ad-renderer,ytm-ad-slot-renderer-view-model,'+
      'ytm-promoted-sparkles-text-search-renderer,ytd-ad-slot-renderer,ytm-ad-slot-renderer,ytd-promoted-sparkles-web-renderer,'+
      'ytd-in-feed-ad-layout-renderer,ytd-ad-slot-renderer-view-model,'+
      'ytm-promoted-video-renderer-view-model,ytm-promoted-sparkles-web-renderer-view-model,'+
      'ytd-player-legacy-desktop-watch-ads-renderer,#player-ads,#panels ytd-engagement-panel-section-list-renderer[target-id="engagement-panel-ads"],ytd-statement-banner-ad-renderer,ytm-statement-banner-ad-renderer,'+
      'ytd-display-ad-renderer,ytm-display-ad-renderer,ytd-companion-slot-renderer,'+
      'ytm-companion-ad-renderer,ytd-banner-promo-renderer,#masthead-ad,'+
      'ytd-promoted-video-renderer,ytm-promoted-video-renderer,ytd-promoted-sparkles-text-search-renderer,'+
      'ytm-promoted-sparkles-text-search-renderer,ytd-search-pyv-renderer,ytd-video-masthead-ad-v3-renderer,'+
      'ytm-promoted-sparkles-renderer,ytd-action-companion-ad-renderer,'+
      'ytm-ad-slot-renderer-view-model,ad-slot-renderer-view-model,yt-ad-slot-renderer-view-model,'+
      '.ytp-ad-image-overlay,.ytp-ad-text-overlay{display:none!important}' : '');
  }

  // Adapted from SmartTube's SponsorBlockController (MIT, assets/SmartTube-LICENSE.txt).
  // Use media events instead of a timer. One skip per range allows replay by rewinding.
  var sponsorId = '', markers = [], replay=null;
  function undoSponsor() {
    if(!replay || replay.id!==watchId() || replay.m!==best() || replay.m.ended) return false;
    try {replay.m.currentTime=replay.start; replay=null; return true;} catch(e){return false;}
  }
  function watchId() {
    if (!youtube() || window.location.protocol !== 'https:' || window.location.pathname !== '/watch') return '';
    var matches = (window.location.search || '').match(/[?&]v=[^&]*/g);
    return matches && matches.length === 1 ? matches[0].slice(3) : '';
  }
  var sponsorLayer=null, sponsorTrack=null, sponsorRenderKey='';
  var sponsorColors=['#22d363','#28e6ed','#8098ff','#ec65f7','#f1d347','#ffab4f','#55addb','#ff5895','#ac78fa'];
  function clearSponsorTrack() {
    if (sponsorLayer && sponsorLayer.parentNode) sponsorLayer.parentNode.removeChild(sponsorLayer);
    sponsorLayer=null; sponsorTrack=null; sponsorRenderKey='';
  }
  function paintSponsorTrack(m) {
    if (!isFinite(m.duration) || m.duration<=0 || sponsorId!==watchId() || !markers.length ||
        m.closest(adSelector) || m.closest('.ad-showing, .ad-interrupting')) { clearSponsorTrack(); return; }
    var track=document.querySelector('.ytp-progress-bar-container .ytp-progress-bar, .ytm-progress-bar, ytm-progress-bar .progress-bar-line');
    // Never change the player's layout or cover controls. Unsupported player layouts have no overlay.
    if (!track || !track.getBoundingClientRect().width || window.getComputedStyle(track).position==='static') {
      clearSponsorTrack(); return;
    }
    var stamp=sponsorId+'/'+m.duration;
    if (track===sponsorTrack && sponsorLayer && sponsorLayer.parentNode===track && stamp===sponsorRenderKey) return;
    clearSponsorTrack();
    var layer=document.createElement('span');
    layer.setAttribute('aria-hidden','true');
    layer.style.cssText='position:absolute;left:0;right:0;top:0;height:4px;pointer-events:none;z-index:4;';
    markers.forEach(function(r){
      if (Math.abs(r.duration-m.duration)>2 || r.start>m.duration || r.end>m.duration+.25) return;
      var mark=document.createElement('span');
      mark.style.cssText='position:absolute;top:0;height:100%;min-width:2px;pointer-events:none;background:'+sponsorColors[r.category]+';';
      mark.style.left=(100*r.start/m.duration)+'%';
      mark.style.width=(100*(r.end-r.start)/m.duration)+'%';
      layer.appendChild(mark);
    });
    if (!layer.firstChild) return;
    track.appendChild(layer); sponsorLayer=layer; sponsorTrack=track; sponsorRenderKey=stamp;
  }
  function sponsors(id, ranges) {
    markers = [];
    replay=null;
    sponsorId = '';
    clearSponsorTrack();
    if (!id || id !== watchId() || !Array.isArray(ranges)) return;
    sponsorId = id;
    ranges.slice(0,60).forEach(function (r) {
      if (!Array.isArray(r) || r.length!==5 ||
          !r.slice(0,4).every(function(n){return typeof n==='number' && isFinite(n);}) ||
          typeof r[4]!=='boolean' || r[3]%1!==0 || r[3]<0 || r[3]>=sponsorColors.length) return;
      var point=r[3]===7, len=r[1]-r[0];
      if (r[0]>=0 && r[2]>0 && r[2]<=86400 && r[1]<=r[2]+1 &&
          (point ? len===0 : len>=.5 && len<=600 && len<.8*r[2]))
        markers.push({start:r[0],end:r[1],duration:r[2],category:r[3],auto:!point && r[4],done:false});
    });
    markers.sort(function (a,b) {return a.start-b.start;});
    var m=best();
    if (m && mainPlayer(m)) paintSponsorTrack(m);
  }
  function skipSponsor(event) {
    if (!markers.length || sponsorId !== watchId()) { clearSponsorTrack(); return; }
    var m = event.target;
    if (!mainPlayer(m) || m !== best()) return;
    paintSponsorTrack(m);
    if (!active(m) || m.seeking || m.error || !isFinite(m.duration) || !(m.duration > 0) ||
        m.closest(adSelector) || m.closest('.ad-showing, .ad-interrupting')) return;
    var t = m.currentTime;
    for (var i=0;i<markers.length;i++) {
      var r = markers[i];
      if (!r.auto || r.done || Math.abs(r.duration-m.duration)>2 || t<r.start || t>=r.end ||
          t-r.start>2*Math.max(1,m.playbackRate) || r.end>m.duration) continue;
      var end = r.end, joined=[r];
      for (var j=i+1;j<markers.length && markers[j].start<=end;j++) {
        var next=markers[j];
        if (next.auto && !next.done && next.duration===r.duration && next.end<=m.duration &&
            next.end-r.start<.8*m.duration && next.end-r.start<=600) {
          end=Math.max(end,next.end); joined.push(next);
        }
      }
      var seekable=m.seekable, ok=false;
      if (seekable) for (var k=0;k<seekable.length;k++)
        if (end>=seekable.start(k) && end<=seekable.end(k)) { ok=true; break; }
      if (!ok) return;
      try {
        m.currentTime=end;
        replay={id:sponsorId,m:m,start:r.start};
        joined.forEach(function(part){part.done=true;});
      } catch (unavailable) { /* Playback continues without a skip. */ }
      return;
    }
  }

  function axisScale(mode,m,width,height,boxWidth,boxHeight) {
    if (!video(m) || !m.videoHeight || !(boxWidth>0 && boxHeight>0)) return 1;
    var contained=Math.min(boxWidth/m.videoWidth,boxHeight/m.videoHeight);
    var target=mode==='width' ? width/m.videoWidth : height/m.videoHeight;
    return Math.max(0.25,Math.min(4,target/contained));
  }
  var nativeFull = false, sized = null, zoom = 1, sizeRequested = false;
  var cinema = null;
  function fullscreenVideo(m) {
    var target = nativeFull && !pinned && youtube() && mainPlayer(m) ? m : null;
    if (cinema && cinema !== target) cinema.classList.remove('__nbCinema');
    cinema = target;
    if (!target) { style('__nbCinemaStyle',''); return; }
    target.classList.add('__nbCinema');
    // Suppress only the decorative ambient layer. Keep the player and its controls intact.
    var css = '#cinematics,ytm-cinematic-container-renderer,.ytp-ambient-mode{display:none!important}' +
      'video.__nbCinema{visibility:visible!important;opacity:1!important;filter:none!important;background:#000!important}';
    if (target.getBoundingClientRect && window.innerWidth && window.innerHeight) {
      var rect = target.getBoundingClientRect();
      if (rect.width <= 1 || rect.height <= 1 || rect.right <= 0 || rect.bottom <= 0 ||
          rect.left >= window.innerWidth || rect.top >= window.innerHeight)
        css += 'video.__nbCinema{position:fixed!important;inset:0!important;width:100vw!important;height:100vh!important;object-fit:contain}';
    }
    style('__nbCinemaStyle',css);
  }
  function setFit(mode, factor, full) {
    sizeRequested = true;
    fit = mode;
    if (typeof full === 'boolean') nativeFull = full;
    zoom = mode === 'custom' && isFinite(factor) ? Math.max(0.5,Math.min(4,factor)) :
      mode === 'zoom' ? 1.25 : mode === 'zoom2' ? 1.5 : 1;
    var m = best();
    fullscreenVideo(m);
    // Fit hands the original box and transform back to the site, even on a zero-height wrapper.
    var target = !pinned && mode !== 'fit' && video(m) ? m : null;
    if (sized && sized !== target) sized.classList.remove('__nbfit');
    sized = target;
    var type = mode === 'crop' ? 'cover' : mode === 'stretch' ? 'fill' : 'contain';
    if (pinned) {
      style('__nbfitcss','');
      layout();
    } else if (sized) {
      sized.classList.add('__nbfit');
      // Keep positioning and CSS transforms owned by the player. Independent scale
      // composes with translate/rotate. Old engines can still use object-fit.
      var geometry = '';
      var axis = mode === 'width' || mode === 'height';
      if (axis || mode === 'crop' || mode === 'stretch') style('__nbfitcss','');
      if (nativeFull && (axis || mode === 'crop' || mode === 'stretch') &&
          window.innerWidth > 1 && window.innerHeight > 1 && m.getBoundingClientRect) {
        var box = m.getBoundingClientRect();
        if (box.width>1 && box.height>1 && Math.abs(box.left+box.width/2-window.innerWidth/2)<4 &&
            Math.abs(box.top+box.height/2-window.innerHeight/2)<4) {
          var sx = window.innerWidth/box.width, sy = window.innerHeight/box.height;
          if (axis) sx = sy = axisScale(mode,m,window.innerWidth,window.innerHeight,box.width,box.height);
          if (mode === 'crop') sx = sy = Math.max(sx,sy);
          if (sx>0 && sy>0 && sx<=4 && sy<=4) geometry='scale:'+sx+' '+sy+'!important;';
        }
      }
      if (zoom !== 1) geometry = 'scale:'+zoom+'!important;';
      style('__nbfitcss','html body video.__nbfit.__nbfit{object-fit:'+type+'!important;'+geometry+'}');
    } else style('__nbfitcss','');
    return mode;
  }
  function resetSize() {
    nativeFull = false;
    setFit('fit',1,false);
    sizeRequested = false;
  }
  function refreshSize() { if (sizeRequested) setFit(fit,zoom); }
  document.addEventListener('fullscreenchange',refreshSize,true);
  document.addEventListener('webkitfullscreenchange',refreshSize,true);
  // Android can move or resize PiP while the page retains its desktop layout viewport.
  // Keep the original media element attached, and size it to the visible rectangle.
  var parents = [], watching = false, pipTransition = false, pipPrepareTimer = 0;
  function layout() {
    if (!pinned) return;
    var viewport = window.visualViewport;
    var width = viewport && isFinite(viewport.width) && viewport.width > 0 ? viewport.width : window.innerWidth;
    var height = viewport && isFinite(viewport.height) && viewport.height > 0 ? viewport.height : window.innerHeight;
    var x = viewport && isFinite(viewport.offsetLeft) ? viewport.offsetLeft : 0;
    var y = viewport && isFinite(viewport.offsetTop) ? viewport.offsetTop : 0;
    var box = width > 0 && height > 0 ?
      'left:'+x+'px!important;top:'+y+'px!important;width:'+width+'px!important;height:'+height+'px!important;' :
      'left:0!important;top:0!important;width:100vw!important;height:100vh!important;';
    var type = fit === 'crop' ? 'cover' : fit === 'stretch' ? 'fill' : 'contain';
    var scale = (fit==='width'||fit==='height') && width>0 && height>0 ?
      axisScale(fit,pinned,width,height,width,height) : zoom;
    style('__nbpipcss','html.__nbpip,html.__nbpip body{overflow:hidden!important;background:#000!important}'+
      'html.__nbpip body *:not(.__nbparent):not(.__nbpipv){visibility:hidden!important}'+
      'html.__nbpip .__nbparent{visibility:visible!important;transform:none!important;filter:none!important;contain:none!important;'+
      'will-change:auto!important;perspective:none!important;overflow:visible!important;clip-path:none!important;'+
       'scale:none!important;translate:none!important;rotate:none!important;zoom:1!important;container-type:normal!important;'+
       'backdrop-filter:none!important;animation:none!important;'+
      'clip:auto!important;opacity:1!important;content-visibility:visible!important;transition:none!important}'+
      'html.__nbpip body video.__nbpipv.__nbpipv{visibility:visible!important;display:block!important;'+
      'position:fixed!important;right:auto!important;bottom:auto!important;'+box+
      'max-width:none!important;max-height:none!important;min-width:0!important;min-height:0!important;'+
      'margin:0!important;padding:0!important;border:0!important;opacity:1!important;z-index:2147483647!important;'+
      'object-fit:'+type+'!important;object-position:center!important;background:black!important;'+
      'transform:scale('+scale+')!important;transform-origin:center!important;transition:none!important;'+
       'clip:auto!important;clip-path:none!important;translate:none!important;rotate:none!important;scale:none!important;'+
       'zoom:1!important;animation:none!important;aspect-ratio:auto!important;box-sizing:border-box!important}');
  }
  // ---- the page's own player size, kept safe while the video floats ----
  // Players such as YouTube Shorts work out their size from script. While the video is pinned to the small window (or
  // in the moment the window grows back) those sums come out wrong, and the video returned with half of it cut off.
  // So: the page is not told about the small sizes, it is asked to measure again once the video is back in place, and
  // if it still ends up with another size than it had in the same window before, that size is put back.
  var sizes = [], settleRun = 0, keepTimer = 0;
  var sizeProps = ['width','height','min-height','max-height'], placeProps = ['left','top'];
  // Preserve CSS inset longhands individually. Removing an empty shorthand
  // (inset) after restoring left/top also erases those restored longhands.
  var shortsGeometry = ['max-width','min-width','aspect-ratio','transform','scale','rotate','translate',
    'transform-origin','clip','clip-path','zoom','object-fit','object-position','left','top','right','bottom'];
  function shortsPage() { return youtube() && /^\/shorts\//.test(window.location.pathname); }
  function mediaIdentity(m) { return (window.location && window.location.pathname || '')+'\n'+(m.currentSrc || m.src || ''); }
  function windowKey() { return window.innerWidth+'x'+window.innerHeight; }
  function chain(m) {
    var list = [m];
    for (var e=m.parentElement; e && e!==document.body && e!==document.documentElement && list.length<8; e=e.parentElement) list.push(e);
    return list;
  }
  function keepSize() {
    if (pinned || pipRequested || pipTransition || settleRun || document.fullscreenElement || !document.body) return;
    var m = best();
    if (!video(m) || !m.isConnected || !m.style || !m.getBoundingClientRect) return;
    var box = m.getBoundingClientRect();
    if (box.width < 40 || box.height < 40) return;
    var key = windowKey();
    sizes = sizes.filter(function (s) { return s.key !== key && s.m.isConnected; });
    sizes.push({key:key,m:m,w:m.videoWidth,h:m.videoHeight,identity:mediaIdentity(m),shorts:shortsPage(),parts:chain(m).map(function (e) {
      var r = e.getBoundingClientRect(), css = {};
      var props = e===m ? sizeProps.concat(placeProps) : sizeProps;
      // A portrait site's independent transforms and object-fit can crop the returned
      // player without changing its outer width or height. Keep only same-player styles.
      if (shortsPage()) props = props.concat(shortsGeometry);
      props.forEach(function (k) {
        css[k] = [e.style.getPropertyValue(k),e.style.getPropertyPriority(k)];
      });
      return {e:e,w:r.width,h:r.height,css:css};
    })});
    if (sizes.length > 4) sizes.shift();
  }
  function keepSoon() {
    if (!window.setTimeout || pinned || pipRequested || pipTransition || settleRun) return;
    window.clearTimeout(keepTimer);
    keepTimer = window.setTimeout(function () { if (!settleRun) { try { keepSize(); } catch (ignored) {} } },350);
  }
  function putSizeBack() {
    var key = windowKey(), old = sizes.filter(function (s) { return s.key === key; })[0];
    if (!old || document.fullscreenElement || !old.m.isConnected || best() !== old.m ||
        old.m.videoWidth !== old.w || old.m.videoHeight !== old.h || mediaIdentity(old.m) !== old.identity) return;
    var now = chain(old.m);
    if (now.length !== old.parts.length || !old.parts.every(function (p,i) { return p.e === now[i]; })) return;
    var same = old.parts.every(function (p) {
      var r = p.e.getBoundingClientRect();
      return Math.abs(r.width-p.w) <= 2 && Math.abs(r.height-p.h) <= 2 &&
        (!old.shorts || Object.keys(p.css).every(function (k) {
          return p.e.style.getPropertyValue(k) === p.css[k][0] && p.e.style.getPropertyPriority(k) === p.css[k][1];
        }));
    });
    if (same) return;
    old.parts.forEach(function (p) {
      Object.keys(p.css).forEach(function (k) {
        if (p.css[k][0]) p.e.style.setProperty(k,p.css[k][0],p.css[k][1]); else p.e.style.removeProperty(k);
      });
    });
  }
  function settle() {
    if (!window.setTimeout || !window.dispatchEvent || typeof Event !== 'function') return;
    var run = ++settleSeq;
    settleRun = run;
    var told = '';
    [0,120,350,800,1400].forEach(function (ms,i,all) {
      window.setTimeout(function () {
        if (settleRun !== run) return;
        if (pinned || pipRequested) { settleRun = 0; return; }
        try {
          if (told !== windowKey() || i === all.length-1) { told = windowKey(); window.dispatchEvent(new Event('resize')); }
          if (i) putSizeBack();
        } catch (ignored) { /* the page keeps its own size */ }
        if (i === all.length-1) window.setTimeout(function () {
          if (settleRun !== run) return;
          settleRun = 0;
          try { if (!pinned && !pipRequested) { putSizeBack(); keepSize(); } } catch (ignored) {}
        },150);
      },ms);
    });
  }
  var settleSeq = 0;
  if (window.addEventListener) window.addEventListener('resize',function (event) {
    if (pinned || pipTransition) { event.stopImmediatePropagation(); if (pinned) layout(); }
    else if (!settleRun) keepSoon();
  },true);
  function watch(enable) {
    if (enable === watching || !window.addEventListener) return;
    watching = enable;
    var method = enable ? 'addEventListener' : 'removeEventListener';
    if (window.visualViewport) {
      window.visualViewport[method]('resize',layout);
      window.visualViewport[method]('scroll',layout);
    }
  }
  function intact() {
    var i = 0;
    for (var e = pinned.parentElement; e && e !== document.documentElement; e = e.parentElement) {
      if (parents[i++] !== e) return false;
    }
    return i === parents.length;
  }
  function pip(on) {
    if (on && !pipRequested) lastInput = 0;
    var transitioning = pipTransition;
    endPreparation();
    preparing = false;
    if (!on) triedPlayer = null;
    pipRequested = on;
    var m = on && best();
    if (pinned && m === pinned && intact()) {
      layout();
      return true;
    }
    var wasPinned = !!pinned;
    if (pinned) pinned.classList.remove('__nbpipv');
    pinned = null;
    parents.forEach(function (e) { e.classList.remove('__nbparent'); });
    parents = [];
    document.documentElement.classList.remove('__nbpip');
    if (video(m)) {
      pinned = m;
      for (var e = m.parentElement; e && e !== document.documentElement; e = e.parentElement) {
        parents.push(e);
        e.classList.add('__nbparent');
      }
      m.classList.add('__nbpipv');
      document.documentElement.classList.add('__nbpip');
    }
    watch(!!pinned);
    if (!on) background(enabledByUser);
    if (!on && (wasPinned || transitioning)) { style('__nbpipcss',''); settle(); }
    setFit(fit,zoom);
    return !on || !!pinned;
  }
  function preparePip() {
    // A touch on the page before switching windows is not a PiP pause command.
    lastInput = 0;
    try { if (!settleRun && !pipTransition) keepSize(); } catch (ignored) { /* sizes are only a safety net */ }
    pipTransition = true;
    // If Android rejects an entry or the bridge loses its cancellation, normal page
    // resize events must resume. The native transition normally settles within 3.1 s.
    if (window.setTimeout && window.clearTimeout) {
      window.clearTimeout(pipPrepareTimer);
      pipPrepareTimer = window.setTimeout(cancelPrepare, 4500);
    }
    preparing = !deliberate;
    background(enabledByUser);
  }
  function endPreparation() {
    pipTransition = false;
    if (window.clearTimeout) window.clearTimeout(pipPrepareTimer);
    pipPrepareTimer = 0;
  }
  function cancelPrepare() {
    var transitioning = pipTransition;
    endPreparation();
    preparing = false;
    background(enabledByUser);
    if (transitioning && !pipRequested) settle();
  }
  function enterPip() {
    pip(true);
    last = '';
    send();
  }
  function probePip() {
    if (!pipRequested) return;
    // The steady-state probe should not scan every video in the feed.
    if (pinned && document.contains(pinned) && active(pinned) && video(pinned)
        && !pinned.error && last.indexOf('1,1,1,')===0 && intact()) return;
    send();
  }
  function youtubeController(m) {
    var roots = ['#movie_player','#player-container-id','ytm-player'];
    for (var i=0; i<roots.length; i++) {
      var box=m.closest(roots[i]);
      if (!box || typeof box.playVideo!=='function' || !box.querySelectorAll) continue;
      var videos=box.querySelectorAll('video');
      if (videos.length===1 && videos[0]===m) return box;
    }
    return null;
  }
  function resumePip() {
    if (deliberate || !pipRequested || !pinned || best() !== pinned) return;
    // Use the same muted-preview policy as successor(). Audible competitors win.
    if (candidates().some(function(m) {
      return m!==pinned && active(m) && !(video(m) && m.muted && !pinned.muted);
    })) return;
    if (!pinned || !document.contains(pinned) || pinned.ended || pinned.error || pinned.seeking || !pinned.paused) return;
    // Let YouTube update its own playback state on single-video watch players.
    // Fall back to HTML media on subsequent attempts or unsupported players.
    if (youtube() && mainPlayer(pinned) && !pinned.closest(adSelector) && triedPlayer !== pinned) {
      var player = youtubeController(pinned);
      if (player) {
        try {
          if (typeof player.getPlayerState==='function' && player.getPlayerState()===0) return;
          triedPlayer = pinned;
          var result=player.playVideo();
          if (result && result.catch) result.catch(schedule);
          return;
        } catch (ignored) {}
      }
    }
    play();
  }
  var triedPlayer = null;
  function send() {
    pending = false;
    keepSoon();
    if (pipRequested && (!pinned || best() !== pinned || !intact())) pip(true);
    var m = best();
    if (muteAds) syncAd(m);
    if (nativeFull && !pinned && youtube() && cinema !== m) fullscreenVideo(m);
    if (!pinned && sizeRequested && fit !== 'fit' && video(m) && (m !== sized || !m.classList.contains('__nbfit'))) refreshSize();
    // A transient playing event followed by another pause must not keep
    // sending every retry to the same unresponsive site API.
    if (m && active(m)) deliberate = false;
    background(enabledByUser);
    var state = [m?1:0,m && active(m)?1:0,video(m)?1:0,m && m.videoWidth || 0,m && m.videoHeight || 0,
      m && m.ended?1:0,source(m)?1:0,m && m.playbackRate || 1].join(',') + (m && adMedia===m ? (deliberate ? ',1,1' : ',0,1') : deliberate ? ',1' : '');
    if (m && m.tagName==='VIDEO' && !video(m) && !m.ended && !m.error)
      state += (deliberate ? ',0,1' : ',0,0,1');
    if (state !== last) {
      last = state;
      report(state,(document.title || '').slice(0,256));
    }
  }
  function schedule() {
    if (!pending) { pending = true; setTimeout(send,0); }
  }
  ['pointerdown','keydown','touchstart'].forEach(function (type) {
    document.addEventListener(type,function (e) { if (e.isTrusted) lastInput = Date.now(); },true);
  });
  events.forEach(function (event) {
    document.addEventListener(event,function (e) {
      if (event==='error' && (!e || !e.target || e.target.tagName!=='VIDEO')) return;
      if ((event==='emptied' || event==='error' || event==='ended') && e && e.target===adMedia)
        releaseAd();
      if (event==='playing' || event==='loadeddata' || event==='canplay') onReady(event,e);
      if (event==='playing' && e && e.target===pinned) triedPlayer=null;
      if (event === 'pause' && e && e.target === (pinned || best()) && Date.now()-lastInput < 750)
        deliberate = true;
      schedule();
    },true);
  });
  function mediaNode(node) {
    return node.nodeType === 1 && (node.tagName === 'VIDEO' || node.tagName === 'AUDIO' ||
      node.querySelector('video,audio'));
  }
  new MutationObserver(function (changes) {
    for (var i=0; i<changes.length; i++) {
      if (Array.prototype.some.call(changes[i].removedNodes,mediaNode) ||
          Array.prototype.some.call(changes[i].addedNodes,mediaNode)) { schedule(); break; }
    }
  }).observe(document,{childList:true,subtree:true});
  function play() {
    deliberate = false;
    var m = best();
    if (m && (m.paused || m.ended)) {
      if (m.ended && isFinite(m.duration)) m.currentTime = 0;
      try {
        var promise = m.play();
        if (promise && promise.catch) promise.catch(schedule);
      } catch (ignored) { schedule(); }
    }
  }
  function pause() { var m = best(); deliberate = true; if (m && !m.paused) m.pause(); }
  function seek(delta) {
    var m = best();
    if (!m) return;
    var t = m.currentTime, ranges = m.seekable;
    if (ranges && ranges.length) {
      var target = t + delta;
      for (var i=0; i<ranges.length; i++) {
        var a = ranges.start(i), b = ranges.end(i);
        if (target < a) {
          if (!i) m.currentTime = a;
          else {
            var prev = ranges.end(i-1);
            if (t < prev) m.currentTime = prev;
            else if (t > a) m.currentTime = a;
            else m.currentTime = delta > 0 ? a : prev;
          }
          return;
        }
        if (target <= b) { m.currentTime = target; return; }
      }
      m.currentTime = ranges.end(ranges.length-1);
    } else if (isFinite(m.duration) && m.duration>0) {
      m.currentTime = Math.max(0,Math.min(m.duration,t+delta));
    }
  }
  // A user-opened browser timeline, without taking over the site's playback UI.
  var webSeekState = null, webSeekSequence = 0;
  function webSeek(operation, token, value) {
    if (operation === 0) webSeekState = null;
    var m = best();
    if (!video(m) || !document.contains(m) || m.error || m.mediaKeys || m.srcObject ||
        !m.currentSrc || !isFinite(m.duration) || m.duration <= 0 || m.duration > 2147483 ||
        !m.seekable || !m.seekable.length || adMedia === m || (m.closest && m.closest(adSelector))) return '';
    var ranges = m.seekable;
    if (operation === 0) webSeekState = { m:m, source:m.currentSrc, id:++webSeekSequence };
    var lock=webSeekState;
    if (!lock || lock.m!==m || lock.source!==m.currentSrc || (operation!==0 && lock.id!==token)) return '';
    if (operation === 2 || operation === 3) {
      if (typeof value!=='number' || !isFinite(value)) return '';
      if (operation===3 && value!==10 && value!==-10) return '';
      var target=operation===2 ? m.duration*Math.max(0,Math.min(10000,value))/10000 : m.currentTime+value;
      if (!isFinite(target)) return '';
      var nearest = ranges.start(0);
      for (var i=0;i<ranges.length;i++) {
        var lo=ranges.start(i), hi=ranges.end(i);
        if (target>=lo && target<=hi) { nearest=target;break; }
        if (Math.abs(target-lo)<Math.abs(target-nearest)) nearest=lo;
        if (Math.abs(target-hi)<Math.abs(target-nearest)) nearest=hi;
      }
      try { m.currentTime=nearest; } catch (ignored) { return ''; }
    } else if (operation!==0 && operation!==1) return '';
    return JSON.stringify([lock.id, Math.round(Math.max(0,m.currentTime)*1000), Math.round(m.duration*1000)]);
  }
  // Session-only visual picker. An overlay receives the tap so the underlying link never opens.
  var picks=[],cancelPick=null;
  function pickBox() {
    if(cancelPick) cancelPick();
    if(!document.body || !document.elementFromPoint || !window.setTimeout) return false;
    var shield=document.createElement('div');
    shield.style.cssText='position:fixed!important;inset:0!important;z-index:2147483647!important;background:rgba(18,92,152,.12)!important;touch-action:none!important;cursor:crosshair!important';
    document.body.appendChild(shield);
    var wait=window.setTimeout(cancel,15000);
    function cancel(){
      window.clearTimeout(wait);
      if(shield.parentNode) shield.parentNode.removeChild(shield);
      cancelPick=null;
    }
    cancelPick=cancel;
    shield.addEventListener('click',function(e) {
      e.preventDefault();e.stopImmediatePropagation();cancel();
      var el=document.elementFromPoint(e.clientX,e.clientY);
      if(!el || !el.style || el===document.body || el===document.documentElement ||
          el.closest('form,input,textarea,select,video,audio,[contenteditable]') ||
          el.querySelector('video,audio,input,textarea,select')) return;
      picks.push([el,el.style.getPropertyValue('display'),el.style.getPropertyPriority('display')]);
      if(picks.length>20) picks.shift();
      el.style.setProperty('display','none','important');
    },true);
    return true;
  }
  function undoBox(){
    if(cancelPick){cancelPick();return true;}
    while(picks.length) {
      var item=picks.pop();
      if(!document.contains(item[0])) continue;
      item[0].style.setProperty('display',item[1],item[2]);return true;
    }
    return false;
  }
  window.__nbMedia = {
    restoreVideo:restoreVideo,undoSponsor:undoSponsor,pickBox:pickBox,undoBox:undoBox,
    webTracks:webTracks, webCaption:webCaption, playerInfo:playerInfo, youtubeTransfer:youtubeTransfer, returnTransfer:returnTransfer, direct:direct, castInfo:castInfo, cards:cards, sponsors:sponsors, youtubeHeader:youtubeHeader, youtubeHide:youtubeHide, background:background, preparePip:preparePip, cancelPrepare:cancelPrepare, enterPip:enterPip, probePip:probePip, resumePip:resumePip, best:best, src:function () { return source(best()); }, pip:pip, fit:setFit, resetSize:resetSize, seek:seek, webSeek:webSeek,
    play:play, pause:pause, toggle:function () { var m=best(); if (m && active(m)) pause(); else play(); },
    rate:function (r) {
      var m = best();
      if (!m) return 0;
      if (r) m.playbackRate = r;
      return m.playbackRate;
    }
  };
  send();
})();
