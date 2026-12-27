package np.com.santoshkumaradhikari.glasshome;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Draws one of the original mountain scenes at any size, with optional rounded corners. */
final class Scenery extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path(),clip=new Path();
    private final int scene;
    private final float radius;
    Scenery(int scene,float radius){this.scene=scene;this.radius=radius;}
    private Bitmap ready;
    /** Paints the scene once and keeps the picture, so a moving screen only has to show it again. */
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();
        if(b.isEmpty())return;
        if(ready==null||ready.getWidth()!=b.width()||ready.getHeight()!=b.height()){
            try{ready=Bitmap.createBitmap(b.width(),b.height(),Bitmap.Config.ARGB_8888);paint(new Canvas(ready),new Rect(0,0,b.width(),b.height()));}
            catch(OutOfMemoryError e){ready=null;paint(canvas,b);return;}
        }
        canvas.drawBitmap(ready,b.left,b.top,null);
    }
    private void paint(Canvas canvas,Rect b){
        int save=canvas.save();
        if(radius>0){clip.reset();clip.addRoundRect(new RectF(b),radius,radius,Path.Direction.CW);canvas.clipPath(clip);}
        canvas.translate(b.left,b.top);
        float w=b.width()/1000f,h=b.height()/1000f;
        paint.setShader(new LinearGradient(0,0,0,b.height()*.72f,Scenes.SKY[scene],null,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,b.width(),b.height(),paint);
        paint.setShader(null);
        for(int i=0;i<Scenes.RIDGES.length;i++){
            int[] p=Scenes.RIDGES[i];
            path.reset();path.moveTo(0,b.height());
            for(int k=0;k<p.length;k+=2)path.lineTo(p[k]*w,p[k+1]*h);
            path.lineTo(b.width(),b.height());path.close();
            paint.setColor(Scenes.HILLS[scene][i]);canvas.drawPath(path,paint);
        }
        canvas.restoreToCount(save);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @SuppressWarnings("deprecation") @Override public int getOpacity(){return radius>0?PixelFormat.TRANSLUCENT:PixelFormat.OPAQUE;}
}
