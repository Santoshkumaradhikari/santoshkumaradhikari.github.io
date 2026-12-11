package np.com.santoshkumaradhikari.browser;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.speech.tts.TextToSpeech;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Reader view, read aloud, home-screen icons and small helpers. All written for Nepal Browser. */
public final class Extras {

    /** Reader view: finds the main article on the page and shows it as clean, large text. Run again to close it. */
    public static final String READER_JS = "(function(){try{"
            + "var old=document.getElementById('nb-reader');if(old){old.remove();document.documentElement.style.overflow='';return 'off';}"
            + "var best=null,score=0;document.querySelectorAll('article,main,[role=main],section,div').forEach(function(el){"
            + "var s=0;el.querySelectorAll(':scope > p, :scope > div > p').forEach(function(p){var t=p.textContent.trim();if(t.length>40)s+=t.length;});"
            + "if(s>score){score=s;best=el;}});"
            + "if(!best||score<400)return 'none';"
            + "var esc=function(t){return t.replace(/[&<>\"]/g,function(c){return {'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;'}[c];});};"
            + "var h1=document.querySelector('h1');var title=(h1&&h1.textContent.trim())||document.title;"
            + "var html='';var seen=new Set();"
            + "best.querySelectorAll('h2,h3,h4,p,li,blockquote,pre,img').forEach(function(el){"
            + "if(el.closest('nav,aside,footer,form,[class*=share],[class*=related],[class*=comment],[class*=advert],[id*=comment]'))return;"
            + "if(el.tagName==='IMG'){var src=el.currentSrc||el.src;if(src&&!seen.has(src)&&(el.naturalWidth||300)>=200){seen.add(src);html+='<img src=\"'+esc(src)+'\" alt=\"\">';}return;}"
            + "if(el.tagName==='LI'&&el.querySelector('p'))return;"
            + "var t=el.textContent.replace(/\\s+/g,' ').trim();if(t.length<2||seen.has(t))return;seen.add(t);"
            + "var tag={H2:'h2',H3:'h3',H4:'h3',BLOCKQUOTE:'blockquote',PRE:'pre',LI:'li'}[el.tagName]||'p';html+='<'+tag+'>'+esc(t)+'</'+tag+'>';});"
            + "var dark=matchMedia('(prefers-color-scheme: dark)').matches;"
            + "var d=document.createElement('div');d.id='nb-reader';"
            + "d.setAttribute('style','position:fixed;inset:0;z-index:2147483647;overflow-y:auto;-webkit-overflow-scrolling:touch;background:'+(dark?'#14171d':'#faf7f0')+';color:'+(dark?'#e9e6df':'#1f1d1a'));"
            + "var size=+(localStorage.getItem('nb-rs')||19);"
            + "d.innerHTML='<style>#nb-reader .nbw{max-width:680px;margin:0 auto;padding:16px 20px 80px;font:'+size+'px/1.7 Georgia,\"Noto Serif\",\"Noto Serif Devanagari\",serif}"
            + "#nb-reader h1{font-size:1.6em;line-height:1.25;margin:.4em 0 .2em}#nb-reader h2,#nb-reader h3{line-height:1.3;margin:1.3em 0 .4em}"
            + "#nb-reader img{max-width:100%;height:auto;border-radius:10px;margin:.6em 0;display:block}#nb-reader blockquote{border-left:4px solid #c8102e;margin:1em 0;padding:.2em 1em;opacity:.9}"
            + "#nb-reader pre{white-space:pre-wrap;font-size:.8em}#nb-reader .nbb{position:sticky;top:0;display:flex;gap:8px;justify-content:flex-end;padding:8px 12px;background:inherit;font:14px system-ui,sans-serif}"
            + "#nb-reader .nbb button{border:1px solid #8884;background:transparent;color:inherit;border-radius:999px;padding:6px 12px;font:inherit}"
            + "#nb-reader .nbs{opacity:.65;font:14px system-ui,sans-serif;margin-bottom:1em}</style>"
            + "<div class=\"nbb\"><button data-r=\"-\">A−</button><button data-r=\"+\">A+</button><button data-r=\"x\">✕ Close reader</button></div>"
            + "<div class=\"nbw\"><h1>'+esc(title)+'</h1><div class=\"nbs\">'+esc(location.hostname.replace(/^www\\./,''))+' · Reader view</div>'+html+'</div>';"
            + "d.addEventListener('click',function(e){var b=e.target.closest('[data-r]');if(!b)return;var w=d.querySelector('.nbw');"
            + "if(b.dataset.r==='x'){d.remove();document.documentElement.style.overflow='';return;}"
            + "size=Math.max(14,Math.min(30,size+(b.dataset.r==='+'?2:-2)));try{localStorage.setItem('nb-rs',size);}catch(x){}w.style.fontSize=size+'px';});"
            + "document.documentElement.style.overflow='hidden';document.body.appendChild(d);return 'on';"
            + "}catch(e){return 'none';}})()";

    /** Text for read aloud: the reader view if open, otherwise the main article, otherwise the page. */
    public static final String TEXT_JS = "(function(){try{var r=document.getElementById('nb-reader');"
            + "var el=r?r.querySelector('.nbw'):null;"
            + "if(!el){var best=null,score=0;document.querySelectorAll('article,main,[role=main],section,div').forEach(function(x){var s=0;"
            + "x.querySelectorAll(':scope > p, :scope > div > p').forEach(function(p){var t=p.textContent.trim();if(t.length>40)s+=t.length;});if(s>score){score=s;best=x;}});el=best||document.body;}"
            + "var out=[];el.querySelectorAll('h1,h2,h3,p,li,blockquote').forEach(function(p){var t=p.textContent.replace(/\\s+/g,' ').trim();if(t.length>1)out.push(t);});"
            + "var t=out.join('\\n');if(t.length<50)t=document.body.innerText;return t.slice(0,60000);}catch(e){return '';}})()";

    /** evaluateJavascript gives back a JSON string; turn it into plain text. */
    public static String unjson(String s) {
        if (s == null || s.length() < 2 || s.charAt(0) != '"') return "";
        StringBuilder b = new StringBuilder();
        for (int i = 1; i < s.length() - 1; i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length() - 1) { b.append(c); continue; }
            char n = s.charAt(++i);
            switch (n) {
                case 'n': b.append('\n'); break;
                case 't': b.append('\t'); break;
                case 'r': break;
                case 'b': case 'f': break;
                case 'u':
                    if (i + 4 < s.length()) { try { b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); } catch (Exception e) { } i += 4; }
                    break;
                default: b.append(n);
            }
        }
        return b.toString();
    }

    static boolean devanagari(String t) {
        int dev = 0, lat = 0;
        for (int i = 0; i < Math.min(t.length(), 3000); i++) {
            char c = t.charAt(i);
            if (c >= 0x0900 && c <= 0x097F) dev++;
            else if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) lat++;
        }
        return dev > lat;
    }

    /** Splits long text into pieces the phone's voice can read (each under its limit). */
    public static List<String> chunks(String text, int max) {
        List<String> out = new ArrayList<String>();
        StringBuilder b = new StringBuilder();
        for (String para : text.split("\n")) {
            String[] parts = para.split("(?<=[.!?।])\\s+");
            for (String s : parts) {
                if (s.length() > max) s = s.substring(0, max);
                if (b.length() + s.length() + 1 > max) { out.add(b.toString()); b.setLength(0); }
                if (b.length() > 0) b.append(' ');
                b.append(s);
            }
            if (b.length() > max / 2) { out.add(b.toString()); b.setLength(0); }
        }
        if (b.length() > 0) out.add(b.toString());
        return out;
    }

    /** Reads text aloud with the phone's own text-to-speech voice (Nepali if the text is Nepali and a voice is installed). */
    public static void speak(TextToSpeech tts, String text) {
        if (devanagari(text)) {
            int r = tts.setLanguage(new Locale("ne", "NP"));
            if (r < 0) tts.setLanguage(new Locale("hi", "IN"));
        } else {
            tts.setLanguage(Locale.getDefault());
        }
        List<String> parts = chunks(text, 3500);
        for (int i = 0; i < parts.size(); i++) {
            tts.speak(parts.get(i), i == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, null, "nb" + i);
        }
    }

    /** A round icon with the site's first letter, for "Add to home screen". */
    public static Bitmap letterIcon(String host, String title) {
        int s = 192;
        Bitmap bm = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] colors = {0xFFC8102E, 0xFF1D4ED8, 0xFF0F766E, 0xFF7C3AED, 0xFFB45309, 0xFF15803D, 0xFFBE185D};
        String key = host == null ? "" : host;
        p.setColor(colors[Math.abs(key.hashCode()) % colors.length]);
        c.drawCircle(s / 2f, s / 2f, s / 2f, p);
        String name = Shields.site(host);
        String letter = name.length() > 0 ? name.substring(0, 1).toUpperCase() : (title != null && title.length() > 0 ? title.substring(0, 1) : "N");
        p.setColor(0xFFFFFFFF);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(s * 0.48f);
        c.drawText(letter, s / 2f, s / 2f - (p.descent() + p.ascent()) / 2f, p);
        return bm;
    }

    /** Google Translate link for a page: to English if the page is Nepali or Hindi, otherwise to Nepali. */
    public static String translateUrl(String url, String title) {
        String to = title != null && devanagari(title) ? "en" : "ne";
        try { return "https://translate.google.com/translate?sl=auto&tl=" + to + "&u=" + java.net.URLEncoder.encode(url, "UTF-8"); }
        catch (Exception e) { return null; }
    }

    public static Intent viewIntent(Context c, String url) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        i.setClass(c, BrowserActivity.class);
        return i;
    }

    /** Media helper for each page: tells the app when a video or song plays or pauses, and lets the app's
     *  buttons (picture-in-picture, notification, headphones) play, pause and seek it. In the floating window,
     *  a video that is not full screen is made to fill the window, and put back afterwards. */
    public static final String MEDIA_JS = "(function(){try{if(window.__nbm)return;window.__nbm=1;var B=window.NBMedia;if(!B)return;function all(){return Array.prototype.slice.call(document.querySelectorAll('video,audio'))}function best(){var a=all(),p=a.filter(function(m){return !m.paused&&!m.ended});var c=p.length?p:a.filter(function(m){return m.currentTime>0&&!m.ended});if(!c.length)c=a;c.sort(function(x,y){return (y.videoWidth*y.videoHeight||0)-(x.videoWidth*x.videoHeight||0)});return c[0]||null}function src(m){var u=m.currentSrc||m.src||'';if(!u){var q=m.querySelector('source[src]');if(q)u=q.src}return /^https?:\\/\\//i.test(u)&&!/\\.(m3u8|mpd)(\\?|#|$)/i.test(u)?u:''}var last='';function send(){var m=best();var s=[m?1:0,m&&!m.paused&&!m.ended?1:0,m&&m.tagName=='VIDEO'&&m.videoWidth?1:0,m?m.videoWidth||0:0,m?m.videoHeight||0:0,m&&m.ended?1:0,m&&src(m)?1:0].join(',');if(s===last)return;last=s;try{B.state(s,document.title||'')}catch(e){}}['play','playing','pause','ended','loadedmetadata','emptied','resize'].forEach(function(t){document.addEventListener(t,function(){setTimeout(send,0)},true)});var P=null;window.__nbMedia={best:best,src:function(){var m=best();return m?src(m):''},rate:function(r){var m=best();if(!m)return 0;if(r)m.playbackRate=r;return m.playbackRate},toggle:function(){var m=best();if(m){if(m.paused)m.play();else m.pause()}},play:function(){var m=best();if(m&&m.paused){var r=m.play();if(r&&r.catch)r.catch(function(){})}},pause:function(){var m=best();if(m&&!m.paused)m.pause()},seek:function(s){var m=best();if(m&&isFinite(m.duration))m.currentTime=Math.max(0,Math.min(m.duration-0.5,m.currentTime+s))},pip:function(on){var d=document.documentElement;if(on){var m=best();if(!m||m.tagName!='VIDEO')return false;if(P)return true;P={m:m,s:[]};var st=document.getElementById('__nbpipcss');if(!st){st=document.createElement('style');st.id='__nbpipcss';st.textContent='html.__nbpip,html.__nbpip body{overflow:hidden!important;background:#000!important}html.__nbpip body *{visibility:hidden!important}html.__nbpip video.__nbpipv{visibility:visible!important;position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;min-width:0!important;min-height:0!important;margin:0!important;padding:0!important;border:0!important;z-index:2147483647!important;background:#000!important;object-fit:contain!important;transform:none!important;opacity:1!important}';(document.head||d).appendChild(st)}for(var e=m.parentElement;e&&e!==d;e=e.parentElement){var y=e.style;P.s.push([e,y.transform,y.filter,y.contain,y.willChange,y.perspective,y.overflow]);y.setProperty('transform','none','important');y.setProperty('filter','none','important');y.setProperty('contain','none','important');y.setProperty('will-change','auto','important');y.setProperty('perspective','none','important');y.setProperty('overflow','visible','important')}m.classList.add('__nbpipv');d.classList.add('__nbpip');return true}d.classList.remove('__nbpip');if(P){P.m.classList.remove('__nbpipv');P.s.forEach(function(x){var y=x[0].style;y.transform=x[1];y.filter=x[2];y.contain=x[3];y.willChange=x[4];y.perspective=x[5];y.overflow=x[6]});P=null}return true},fit:function(mode){var d=document,m=best();var st=d.getElementById('__nbfitcss');if(!st){st=d.createElement('style');st.id='__nbfitcss';(d.head||d.documentElement).appendChild(st)}Array.prototype.forEach.call(d.querySelectorAll('video.__nbfit'),function(v){v.classList.remove('__nbfit')});var of={crop:'cover',stretch:'fill',zoom:'contain',zoom2:'contain'}[mode],sc={zoom:1.25,zoom2:1.5}[mode]||1;if(!of||!m||m.tagName!='VIDEO'){st.textContent='';return 'fit'}var big=!!(d.fullscreenElement||d.webkitFullscreenElement||d.documentElement.classList.contains('__nbpip'));m.classList.add('__nbfit');st.textContent='html body video.__nbfit.__nbfit{object-fit:'+of+'!important;'+(big?'width:100%!important;height:100%!important;left:0!important;top:0!important;max-width:none!important;max-height:none!important;':'')+(sc!=1?'transform:scale('+sc+')!important;transform-origin:50% 50%!important;':'')+'}';return mode}};send();}catch(e){}})()";

    /** "Keep playing in the background": the page is always told it is visible, so it does not pause by itself. */
    /** "Always allow zoom": lets you pinch-zoom pages that turn zoom off (as Chrome and Firefox allow for accessibility). */
    public static final String ZOOM_JS = "(function(){try{var m=document.querySelectorAll('meta[name=viewport]');for(var i=0;i<m.length;i++){var c=m[i].getAttribute('content')||'';"
            + "var n=c.replace(/user-scalable\\s*=\\s*(no|0)/ig,'user-scalable=yes').replace(/maximum-scale\\s*=\\s*[0-9.]+/ig,'maximum-scale=10');if(n!==c)m[i].setAttribute('content',n)}}catch(e){}})()";

    public static final String BG_JS = "(function(){if(window.__nbv)return;window.__nbv=1;try{var d=document,g=function(v){return{get:function(){return v},configurable:true}};Object.defineProperty(d,'hidden',g(false));Object.defineProperty(d,'visibilityState',g('visible'));Object.defineProperty(d,'webkitHidden',g(false));Object.defineProperty(d,'webkitVisibilityState',g('visible'));var s=function(e){e.stopImmediatePropagation()};window.addEventListener('visibilitychange',s,true);window.addEventListener('webkitvisibilitychange',s,true);try{d.hasFocus=function(){return true}}catch(e){}window.addEventListener('blur',function(e){if(e.target===window)e.stopImmediatePropagation()},true);d.addEventListener('freeze',s,true);}catch(e){}})()";
}
