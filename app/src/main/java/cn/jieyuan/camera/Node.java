package cn.jieyuan.camera;
import android.graphics.*;
import android.graphics.drawable.Drawable;
final class Node extends Drawable {
    final Paint p=new Paint(3);
    final int color;final boolean on;
    Node(int tint,boolean selected){color=tint;on=selected;}
    public void draw(Canvas c){
        RectF r=new RectF(getBounds());float d=Math.min(r.height(),r.width())*.065f;
        r.inset(d,d);draw(c,p,r,color,on);
    }
    static void draw(Canvas c,Paint p,RectF r,int color,boolean on){
        float rad=Math.min(r.height(),r.width())*.18f;
        p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRoundRect(r,rad,rad,p);
        if(on){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(Main.JADE);c.drawRoundRect(r,rad,rad,p);p.setStyle(Paint.Style.FILL);}
    }
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    public void setAlpha(int a){p.setAlpha(a);}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
}
