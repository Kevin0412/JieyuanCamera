package cn.jieyuan.camera;

import android.graphics.*;
import android.view.*;
import java.util.concurrent.RejectedExecutionException;

/** Editing handles live only on the HUD. The renderer sees normalized positions. */
final class PortraitPick {
    final GardenHud hud;
    final RectF area=new RectF();
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    int generation,drag=-1;
    float startX,startY,originalX,originalY,originalWidth;
    boolean resizing,moved,pending;
    long began;
    PortraitPick(GardenHud h){hud=h;}
    void cancel(){generation++;if(pending&&hud.m.effects.shown())hud.m.effects.updateHint();pending=false;drag=-1;hud.invalidate();}
    float shortSide(){return Math.min(area.width(),area.height());}
    float clamp(float x){return Math.max(0,Math.min(1,x));}
    RectF box(int i){
        Main m=hud.m;
        Battle.Actor a=m.battle.actors[i];
        Charm c=m.engine.charm;
        Charm.Anchor p=m.engine.project(c.faces[i]);
        if(!a.fixed()&&p==null)return null;
        if(m.photo!=null){
            float u=a.fixed()?a.px:p.x,v=a.fixed()?a.py:p.y;
            if(u<0||v<0||u>1||v>1)return null;
        }
        float x=area.left+area.width()*(a.fixed()?a.px:c.displayX(p));
        float y=area.top+area.height()*(a.fixed()?a.py:c.displayY(p));
        float r=(a.fixed()?a.pw:p.width)*shortSide()/2;
        return new RectF(x-r,y-r,x+r,y+r);
    }
    float handleX(RectF b){return Math.min(b.right,hud.getWidth()-hud.d(7));}
    float handleY(RectF b){return Math.min(b.bottom,hud.getHeight()-hud.d(7));}
    void draw(Canvas canvas){
        Main m=hud.m;
        area.set(m.photo==null?hud.frame:m.art.area);
        int current=m.battle.selected;
        for(int i=0;i<Battle.COUNT;i++){
            RectF b=box(i);if(b==null)continue;
            boolean active=i==current;
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(hud.d(active?1.5f:1));
            ink.setColor(active?Main.JADE:0x88ffffff);
            canvas.drawRoundRect(b,hud.d(6),hud.d(6),ink);
            float x=b.left-hud.d(8),y=Math.max(hud.d(9),b.top);
            if(x<hud.d(9))x=b.right+hud.d(8);
            x=Math.min(hud.getWidth()-hud.d(9),x);
            ink.setStyle(Paint.Style.FILL);ink.setColor(active?Main.JADE:0xcc11161a);
            canvas.drawCircle(x,y,hud.d(8),ink);
            hud.text(canvas,""+(i+1),x,y,10,active?Main.INK:Main.PAPER);
            if(active&&m.battle.actors[i].fixed()){
                canvas.drawCircle(handleX(b),handleY(b),hud.d(5),ink);
                ink.setColor(Main.INK);canvas.drawCircle(handleX(b),handleY(b),hud.d(2),ink);
            }
        }
    }
    void reset(){
        Main m=hud.m;cancel();m.effects.mark();put(m.battle.selected,0,0,0);m.effects.render();
    }
    int nearest(float x,float y){
        int hit=-1;double best=Double.MAX_VALUE;
        for(int i=0;i<Battle.COUNT;i++){
            RectF b=box(i);if(b==null)continue;
            double distance=Math.hypot(x-b.centerX(),y-b.centerY());
            if(distance<=Math.max(hud.d(9),b.width()*.6f)&&distance<best){best=distance;hit=i;}
        }
        return hit;
    }
    void select(int i){
        Main m=hud.m;m.battle.selected=i;m.effects.render();hud.invalidate();
    }
    void put(int i,float x,float y,float width){
        Main m=hud.m;
        synchronized(m.battle){
            Battle.Actor a=m.battle.actors[i];a.px=clamp(x);a.py=clamp(y);a.pw=width;
        }
        m.effects.refresh();
    }
    boolean touch(MotionEvent e){
        Main m=hud.m;if(m.engine==null||area.isEmpty())return true;
        int k=m.battle.selected;
        float x=e.getX(),y=e.getY();
        switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN:
            cancel();startX=x;startY=y;began=e.getEventTime();moved=false;
            Battle.Actor a=m.battle.actors[k];
            RectF b=box(k);
            if(a.fixed()&&b!=null){
                resizing=Math.hypot(x-handleX(b),y-handleY(b))<Math.min(hud.d(14),b.width()*.45f);
                if(resizing||nearest(x,y)==k){
                    drag=k;originalX=a.px;originalY=a.py;originalWidth=a.pw;
                }
            }
            break;
        case MotionEvent.ACTION_POINTER_DOWN: case MotionEvent.ACTION_CANCEL:
            cancel();moved=true;break;
        case MotionEvent.ACTION_MOVE:
            float dx=x-startX,dy=y-startY;
            if(!moved&&Math.hypot(dx,dy)>hud.d(4)){
                moved=true;if(drag>=0)m.effects.mark();
            }
            if(moved&&drag>=0){
                if(resizing)put(k,originalX,originalY,Math.max(.025f,Math.min(1.2f,originalWidth+(dx+dy)/shortSide())));
                else put(k,originalX+dx/area.width(),originalY+dy/area.height(),originalWidth);
            }
            break;
        case MotionEvent.ACTION_UP:
            if(moved||drag>=0&&resizing){drag=-1;return true;}
            drag=-1;
            if(!area.contains(x,y))return true;
            boolean manual=e.getEventTime()-began>=ViewConfiguration.getLongPressTimeout();
            int hit=nearest(x,y);
            if(!manual&&hit>=0){select(hit);return true;}
            if(hit>=0&&manual)k=hit;
            else if(box(k)!=null||m.battle.actors[k].fixed()){
                k=0;while(k<Battle.COUNT&&(box(k)!=null||m.battle.actors[k].fixed()||m.battle.actors[k].mask!=0))k++;
                if(k==Battle.COUNT){m.notice("人像已满，请先释放一个标记");return true;}
            }
            float u=(x-area.left)/area.width(),v=(y-area.top)/area.height();
            if(manual){
                RectF prior=box(k);
                finish(k,u,v,prior==null?0:prior.width()/shortSide());
                m.effects.hint.setText("手动框 · 拖框移动，拖圆点缩放");
            }
            else search(k,u,v);
            break;
        }
        return true;
    }
    void finish(int slot,float x,float y,float width){
        Main m=hud.m;pending=false;
        m.effects.mark();
        put(slot,x,y,width>0?width:.18f);select(slot);
        hud.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        m.effects.hint.setText(width>0?"已识别 · 拖框移动，拖圆点缩放":"手动框 · 拖框移动，拖圆点缩放");
    }
    void search(int slot,float x,float y){
        Main m=hud.m;Engine engine=m.engine;Charm c=engine.charm;
        int ticket=++generation;pending=true;m.effects.hint.setText("正在识别人像…");hud.invalidate();
        engine.post(()->{
            Bitmap src=engine.album?engine.small:c.tapImage;
            int angle=engine.rotation;
            boolean mirror=!engine.album&&engine.front;
            Bitmap snapshot;
            if(engine.album&&src!=null){
                Rect r=CropEditor.pixels(engine.applied,src);
                snapshot=Bitmap.createBitmap(r.width(),r.height(),Bitmap.Config.ARGB_8888);
                new Canvas(snapshot).drawBitmap(src,-r.left,-r.top,null);
            }else snapshot=src==null?null:src.copy(Bitmap.Config.ARGB_8888,false);
            try{
                c.cpu.execute(()->{
                    float[] result=null;
                    try{if(snapshot!=null)result=detect(c,snapshot,angle,mirror,x,y);}
                    catch(Exception|LinkageError ex){android.util.Log.w("Garden","Local tap detection unavailable",ex);}
                    finally{if(snapshot!=null)snapshot.recycle();}
                    float[] found=result;
                    hud.post(()->{
                        if(ticket!=generation||!m.effects.shown()||engine!=m.engine)return;
                        int matched=nearest(startX,startY);
                        if(matched>=0){pending=false;select(matched);return;}
                        finish(slot,found==null?x:found[0],found==null?y:found[1],found==null?0:found[2]);
                    });
                });
            }catch(RejectedExecutionException ignored){if(snapshot!=null)snapshot.recycle();}
        });
    }
    // Re-run BlazeFace on two magnified crops, rejecting adjacent faces.
    float[] detect(Charm c,Bitmap src,int angle,boolean mirror,float x,float y)throws java.io.IOException{
        if(c.finder==null)c.finder=new FaceFinder(c.engine.ui);
        int w=angle%180==0?src.getWidth():src.getHeight(),h=angle%180==0?src.getHeight():src.getWidth();
        Bitmap patch=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
        try{
            Canvas canvas=new Canvas(patch);
            for(float fraction:new float[]{.32f,.8f}){
                float side=fraction*Math.min(w,h);
                canvas.drawColor(Color.BLACK);canvas.save();canvas.translate(128,128);
                canvas.scale(256/side,256/side);
                canvas.translate((.5f-x)*w,(.5f-y)*h);
                if(mirror)canvas.scale(-1,1);
                canvas.rotate(angle);canvas.drawBitmap(src,-src.getWidth()/2f,-src.getHeight()/2f,new Paint(Paint.FILTER_BITMAP_FLAG));canvas.restore();
                Charm.Anchor best=null;double dist=.26;
                for(Charm.Anchor face:c.finder.find(patch,0,false)){
                    double d=Math.hypot(face.x-.5,face.y-.5);
                    if(d<dist&&d<face.width*.8&&face.width<.92){best=face;dist=d;}
                }
                if(best!=null)return new float[]{x+(best.x-.5f)*side/w,y+(best.y-.5f)*side/h,best.width*fraction};
            }
            return null;
        }finally{patch.recycle();}
    }
}
