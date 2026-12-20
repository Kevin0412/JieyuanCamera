package cn.jieyuan.camera;

import android.graphics.*;
import java.util.Collections;

/** Exercise the app's Canvas painter before any lossy JPEG encoding. */
public class FrameCheck {
    public static void main(String[] args){
        Bitmap texture=Bitmap.createBitmap(17,13,Bitmap.Config.ARGB_8888);
        texture.eraseColor(Color.RED);
        int count=0;
        for(int[] size:new int[][]{{840,630},{630,840},{511,511},{1080,607},{607,1080}}){
            int w=size[0],h=size[1];
            for(int f=1;f<=5;f++){
                int dx=Math.round(w*Composition.pad(f)),dy=Math.round(h*Composition.pad(f));
                int width=w+2*dx,height=h+2*dy;
                Bitmap out=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
                out.eraseColor(Color.GREEN);
                Bitmap[] decor=new Bitmap[f==5?5:1];java.util.Arrays.fill(decor,texture);
                Composition.paint(new Canvas(out),new RectF(0,0,width,height),f,decor,Collections.emptyList(),null);
                int[] row=new int[width];
                for(int y=0;y<height;y++){
                    out.getPixels(row,0,width,0,y,width,1);
                    for(int x=0;x<width;x++){
                        boolean inside=x>=dx&&x<dx+w&&y>=dy&&y<dy+h;
                        if((row[x]==Color.GREEN)!=inside)throw new AssertionError(f+" at "+x+","+y);
                    }
                }
                out.recycle();count++;
            }
        }
        System.out.println("OK "+count+" frame layouts, all inner pixels intact");
    }
}
