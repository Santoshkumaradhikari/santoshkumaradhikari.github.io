package np.com.santoshkumaradhikari.glasshome;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Draws one of the original mountain scenes at any size, with optional rounded corners. */
final class Scenery extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip=new Path();
    private final Path[] ridges=new Path[Scenes.RIDGES.length];
    private final int scene;
    private final float radius;
    private LinearGradient sky;
    Scenery(int scene,float radius){
        this.scene=scene;this.radius=radius;
        for(int i=0;i<ridges.length;i++)ridges[i]=new Path();
    }

    // Keep only vector geometry, never a full-size ARGB bitmap per wallpaper.
    // Android's hardware renderer can retain the display list during motion.
    // A software Canvas (including lock-screen export) paints directly too.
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
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();if(b.isEmpty()||sky==null)return;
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
