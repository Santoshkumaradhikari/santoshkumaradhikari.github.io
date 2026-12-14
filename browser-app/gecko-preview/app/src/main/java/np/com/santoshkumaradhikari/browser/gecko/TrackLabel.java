// Copied from browser-app/src/.../TrackLabel.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

final class TrackLabel {
    static String describe(int w,int h,int bps,String lang,String label,int channels,int index) {
        StringBuilder b=new StringBuilder();
        if(w>0 && h>0) b.append(w).append(" × ").append(h);
        if(lang!=null && !lang.isEmpty() && !"und".equals(lang)) append(b,lang);
        if(label!=null && !label.isEmpty() && !label.equals(lang)) append(b,label);
        if(channels>0) append(b,channels+" ch");
        if(bps>=1000) append(b,(bps/1000)+" kbps");
        return b.length()==0 ? "Track "+index : b.toString();
    }
    static void append(StringBuilder b,String s){
        if(b.length()>0) b.append(" · ");
        b.append(s);
    }
}
