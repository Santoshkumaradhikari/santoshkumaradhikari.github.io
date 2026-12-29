package np.com.santoshkumaradhikari.glasshome;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Draws one of the original mountain scenes at any size, with optional rounded corners. */
final class Scenery extends Drawable {
    // One shared bounded raster for the opaque hardware wallpaper, not one
    // full-screen allocation per drawable. At most 2 MiB of retained pixels.
    private static final int MAX_RASTER_PIXELS=524288;
    private static Bitmap wallpaper;
    private static int cachedScene=-1,cachedWidth,cachedHeight;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rasterPaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path clip=new Path();
    private final Path[] ridges=new Path[Scenes.RIDGES.length];
    private final int scene;
    private final float radius;
    private LinearGradient sky;
    Scenery(int scene,float radius){
        this.scene=scene;this.radius=radius;
        for(int i=0;i<ridges.length;i++)ridges[i]=new Path();
    }

    // Build vector geometry only when bounds change. The software export
    // paints directly at original resolution; hardware uses the bounded raster.
    @Override protected void onBoundsChange(Rect b){
        super.onBoundsChange(b);
        clip.reset();
        for(Path path:ridges)path.reset();
        if(b.isEmpty()){sky=null;return;}
        if(radius>0)clip.addRoundRect(new RectF(b),radius,radius,Path.Direction.CW);
        sky=new LinearGradient(0,0,0,b.height()*.72f,Scenes.SKY[scene],null,Shader.TileMode.CLAMP);
        float w=b.width()/1000f,h=b.height()/1000f;
        for(int i=0;i<ridges.length;i++){
            int[] p=Scenes.RIDGES[i];Path path=ridges[i];
            path.moveTo(0,b.height());
            for(int k=0;k<p.length;k+=2)path.lineTo(p[k]*w,p[k+1]*h);
            path.lineTo(b.width(),b.height());path.close();
        }
    }
    static synchronized void trimWallpaper(){
        // No recycle: an existing renderer may still have a display-list reference.
        wallpaper=null;cachedScene=-1;cachedWidth=0;cachedHeight=0;
    }

    private synchronized static Bitmap rasterFor(Scenery s,Rect b){
        int w=b.width(),h=b.height();
        if(cachedScene==s.scene&&cachedWidth==w&&cachedHeight==h)
            return wallpaper;
        // Drop the previous cache before allocating its replacement.
        trimWallpaper();
        double factor=Math.min(1.0,Math.sqrt(MAX_RASTER_PIXELS/((double)w*h)));
        int bw=Math.max(1,(int)Math.floor(w*factor)),bh=Math.max(1,(int)Math.floor(h*factor));
        // Cover extreme aspect ratios too.
        cachedScene=s.scene;cachedWidth=w;cachedHeight=h;
        if((long)bw*bh>MAX_RASTER_PIXELS)return null;
        try{
            Bitmap image=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(image);c.scale(bw/(float)w,bh/(float)h);
            c.translate(-b.left,-b.top);
            s.drawVector(c,b);
            wallpaper=image;cachedScene=s.scene;cachedWidth=w;cachedHeight=h;
            return image;
        }catch(OutOfMemoryError unavailable){
            // Rendering without a cache is always supported; don't retry this allocation here.
            return null;
        }
    }

    @Override public void draw(Canvas canvas){
        Rect b=getBounds();if(b.isEmpty()||sky==null)return;
        if(radius==0&&canvas.isHardwareAccelerated()){
            Bitmap image=rasterFor(this,b);
            if(image!=null){canvas.drawBitmap(image,null,b,rasterPaint);return;}
        }
        drawVector(canvas,b);
    }
    private void drawVector(Canvas canvas,Rect b){
        int save=canvas.save();
        if(radius>0)canvas.clipPath(clip);
        canvas.translate(b.left,b.top);
        paint.setShader(sky);canvas.drawRect(0,0,b.width(),b.height(),paint);
        paint.setShader(null);
        for(int i=0;i<ridges.length;i++){
            paint.setColor(Scenes.HILLS[scene][i]);canvas.drawPath(ridges[i],paint);
        }
        canvas.restoreToCount(save);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @SuppressWarnings("deprecation") @Override public int getOpacity(){return radius>0?PixelFormat.TRANSLUCENT:PixelFormat.OPAQUE;}
}
