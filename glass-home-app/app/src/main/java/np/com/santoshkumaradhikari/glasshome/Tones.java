package np.com.santoshkumaradhikari.glasshome;

/** Colour themes. Each has a wallpaper that goes with it. */
final class Tones {
    static final String[] NAMES={"Nepal Red","Himal Blue","Marigold","Rhododendron","Forest","Lake","Dusk Violet","Night","My wallpaper"};
    /** The last colour is taken from the owner's own wallpaper. */
    static final int OWN=8;
    static final int[] COLOURS={0xFFC8102E,0xFF1F55BE,0xFFD98200,0xFFD6336C,0xFF1B8A5A,0xFF0E8596,0xFF7048D6,0xFF4A5578,0xFF5B6CB0};
    /** Matching entry in Scenes. */
    static final int[] SCENE={4,5,6,1,7,2,0,3,3};

    /** Moves colour a towards b: 0 is all a, 1 is all b. */
    static int mix(int a,int b,float t){
        int out=0xFF000000;
        for(int s=0;s<=16;s+=8){int x=(a>>s)&255,y=(b>>s)&255;out|=Math.round(x+(y-x)*t)<<s;}
        return out;
    }
    private static double light(int c){
        double[] v=new double[3];
        for(int i=0;i<3;i++){double x=((c>>(16-8*i))&255)/255.0;v[i]=x<=.03928?x/12.92:Math.pow((x+.055)/1.055,2.4);}
        return .2126*v[0]+.7152*v[1]+.0722*v[2];
    }
    static double contrast(int a,int b){double x=light(a),y=light(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    /** White or near-black, whichever reads better on this colour. */
    static int on(int fill){return contrast(fill,0xFFFFFFFF)>=4?0xFFFFFFFF:0xFF1B1420;}
    /** The theme colour, lightened or darkened until it is readable as text on this surface. */
    static int readable(int colour,int surface){
        int to=light(surface)<.2?0xFFFFFFFF:0xFF000000,c=colour;
        for(int i=1;i<=18&&contrast(c,surface)<4.6;i++)c=mix(colour,to,i*.05f);
        return c;
    }
    private Tones(){}
}
