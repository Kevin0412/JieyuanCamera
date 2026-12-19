package cn.jieyuan.camera;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Monoline camera controls on a 24 unit grid. */
final class CameraIcon extends Drawable{
    final Paint p=new Paint(3);
    final String key;
    final int px,color;
    CameraIcon(Main m,String key,int size,int color){
        this.key=key;px=m.dp(size);this.color=color;setBounds(0,0,px,px);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    void line(Canvas c,float... xy){
        Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);
    }
    public void draw(Canvas c){
        c.save();c.translate(getBounds().left,getBounds().top);c.scale(px/24f,px/24f);
        p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.65f);
        switch(key){
            case "album":
                c.drawRoundRect(2,3,22,21,4,4,p);c.drawCircle(8,9,1.9f,p);
                line(c,3,18,8,14,11,16,16,11,22,17);break;
            case "swap":
                c.drawArc(2,2,22,22,197,129,false,p);line(c,20.7f,2,20.7f,7,15.7f,7);
                c.drawArc(2,2,22,22,17,129,false,p);line(c,3.3f,22,3.3f,17,8.3f,17);
                c.drawCircle(12,12,2.6f,p);break;
            case "grid":
                c.drawRoundRect(2.5f,2.5f,21.5f,21.5f,3,3,p);
                for(int i=9;i<=15;i+=6){c.drawLine(3,i,21,i,p);c.drawLine(i,3,i,21,p);}break;
            case "torch":case "flashoff":
                line(c,14,2,4,14,11,14,10,22,20,10,13,10,14,2);
                if(key.equals("flashoff"))c.drawLine(3,3,21,21,p);break;
            case "timer":c.drawCircle(12,13.5f,8.5f,p);line(c,12,8,12,14,16,16);line(c,10,2,14,2);line(c,19,4,21,6);break;
            case "compare":
                c.drawCircle(12,12,9,p);p.setStyle(Paint.Style.FILL);c.drawArc(3,3,21,21,90,180,true,p);break;
            case "tune":
                for(int j=0;j<3;j++){int y=5+j*7,x=j==1?16:8;c.drawLine(2,y,x-2,y,p);c.drawLine(x+2,y,22,y,p);c.drawCircle(x,y,2,p);}break;
            case "effects":
                Path star=new Path();star.moveTo(10,3);star.quadTo(11,11,19,13);star.quadTo(11,14,10,22);
                star.quadTo(9,14,1,13);star.quadTo(9,11,10,3);c.drawPath(star,p);
                c.drawLine(19,1.5f,19,8,p);c.drawLine(16,5,22,5,p);break;
            case "mirror":
                line(c,4,6,9,3,9,21,4,18,4,6);line(c,20,6,15,3,15,21,20,18,20,6);line(c,12,2,12,22);break;
            case "redo":line(c,16,4,22,10,16,16);line(c,21,10,8,10);c.drawArc(3,10,13,20,90,180,false,p);line(c,13,20,8,20);break;
            case "undo":line(c,8,4,2,10,8,16);line(c,3,10,16,10);c.drawArc(11,10,21,20,-90,180,false,p);line(c,16,20,11,20);break;
            case "back":line(c,15,4,7,12,15,20);break;
            case "close":line(c,5,5,19,19);line(c,5,19,19,5);break;
            case "settings":p.setStyle(Paint.Style.FILL);for(int i=4;i<24;i+=8)c.drawCircle(i,12,1.8f,p);break;
        }
        c.restore();
    }
    public int getIntrinsicWidth(){return px;}
    public int getIntrinsicHeight(){return px;}
    public void setAlpha(int a){p.setAlpha(a);}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
