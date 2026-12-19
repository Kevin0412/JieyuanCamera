package cn.jieyuan.camera;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Keep all theme decoration outside the photographed area. */
final class GardenPanel extends Drawable {
    final Bitmap landscape;
    final Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
    GardenPanel(Bitmap art){landscape=art;}
    public void draw(Canvas c){
        Rect r=getBounds();float w=r.width(),h=r.height();if(w*h<=0)return;
        c.drawColor(Main.INK);
        if(landscape==null)return;
        float s=Math.max(w/landscape.getWidth(),h/landscape.getHeight());
        float x=(w-s*landscape.getWidth())*.5f;
        p.setAlpha(160);
        c.drawBitmap(landscape,null,new RectF(x,0,w-x,s*landscape.getHeight()),p);
        p.setAlpha(255);
        p.setShader(new LinearGradient(0,0,0,h,new int[]{0xf5091014,0x49091014,0xb9091014},
            new float[]{0,.57f,1},Shader.TileMode.CLAMP));
        c.drawRect(r,p);p.setShader(null);
    }
    public int getOpacity(){return PixelFormat.OPAQUE;}
    public void setAlpha(int a){p.setAlpha(a);}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
}
