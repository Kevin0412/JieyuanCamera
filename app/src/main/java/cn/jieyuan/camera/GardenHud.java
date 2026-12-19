package cn.jieyuan.camera;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.FrameLayout;
import java.util.*;

final class GardenHud extends View {
    final Main m;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF frame=new RectF();
    final ArrayList<RectF> hits=new ArrayList<>();
    final ArrayList<Runnable> calls=new ArrayList<>();
    final ScaleGestureDetector pinch;
    float aspect=.75f,zoom=1,min=1,max=4,hardware=1,evStep=.5f,startY,fx,fy;
    int ev,lo,hi,firstEV,countdown;
    volatile boolean charm;

    boolean grid,torch,flash,two,drag;
    long marker,roll;
    int space;
    void reserve(){
        boolean bars=false;
        synchronized(m.battle){for(Battle.Actor a:m.battle.actors)bars|=(a.mask&Battle.LOWER)!=0;}
        space=bars&&charm&&m.photo==null&&!m.effects.shown()?d(lenses!=null&&lenses.size()>1&&!m.recording?94:55):0;
        if(!m.effects.shown()&&m.previewInset!=space){
            m.previewInset=space;
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)m.art.getLayoutParams();
            lp.bottomMargin=space;m.art.setLayoutParams(lp);
        }
    }
    ArrayList<Lenses.Lens> lenses;
    Lenses.Lens selected;
    GardenHud(Main main){
        super(main);m=main;p.setTypeface(Typeface.DEFAULT_BOLD);
        grid=m.getPreferences(0).getBoolean("grid",false);
        pinch=new ScaleGestureDetector(m,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            public boolean onScale(ScaleGestureDetector d){
                change(zoom*d.getScaleFactor());return true;
            }
        });
    }
    void setup(float a,float low,float high,int lower,int upper,float step,boolean light,ArrayList<Lenses.Lens> options,Lenses.Lens lens){
        aspect=a;min=low;hardware=high;max=Math.max(4,high);zoom=1;
        ev=0;lo=lower;hi=upper;evStep=step;flash=light;torch=false;
        lenses=options;selected=lens;reserve();m.art.invalidate();m.topState();invalidate();
    }
    void change(float z){
        zoom=Math.min(max,Math.max(min,z));apply();
    }
    void setCharm(boolean enabled){
        charm=enabled;invalidate();
        Engine e=m.engine;
        if(e!=null)e.post(()->{
            e.charm.reset();e.charm.on=enabled;
            if(e.album){e.charm.analyzeAlbum(e.small);e.refresh();}else e.repeat(false);
        });

    }
    void apply(){
        if(m.engine!=null)m.engine.controls(zoom,ev,torch);invalidate();
    }
    int d(float v){return m.dp(v);}
    void text(Canvas c,String s,float x,float y,int size,int color){
        p.setTextSize(d(size));p.setColor(color);p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
        c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);
    }
    void chip(Canvas c,String s,float x,float y,float w,boolean on,Runnable action){
        RectF rect=new RectF(x-w/2,y-d(16),x+w/2,y+d(16));
        rect.inset(0,d(2));
        p.setStyle(Paint.Style.FILL);p.setColor(on?Main.JADE:0x990b1013);c.drawRoundRect(rect,d(17),d(17),p);
        text(c,s,x,y,12,on?Main.INK:Main.PAPER);
        rect.inset(-d(2),-d(7));hits.add(rect);calls.add(action);
    }
    String[] picked;
    final Bitmap[] marks=new Bitmap[3];
    Bitmap receiptScene;
    void toss(){
        picked=m.coins.result();
        receiptScene=m.art.bitmap("bg_zone_3");
        for(int i=0;i<3;i++)marks[i]=m.coins.mark(m.coins.type(picked[i]));
        roll=SystemClock.uptimeMillis();invalidate();
    }
    void line(Canvas c,String value,float x,float y,float size,int color){
        // Shape CJK at a normal font size even though card coordinates are normalized.
        c.save();c.translate(x,y);c.scale(1f/256,1f/256);
        p.setStyle(Paint.Style.FILL);p.setTextSize(size*256);p.setColor(color);p.setTextAlign(Paint.Align.CENTER);
        c.drawText(value,0,-(p.ascent()+p.descent())/2,p);c.restore();
    }
    void animateCoins(Canvas c){
        if(roll==0)return;
        float t=(SystemClock.uptimeMillis()-roll)*.001f;
        if(t>=3.2f){roll=0;return;}
        float w=getWidth(),h=getHeight(),a=Math.min(w/3.49f,h/3.45f);
        c.saveLayerAlpha(0,0,w,h,(int)(255*Math.min(1,Math.min(t*7,(3.2f-t)*4))));
        float scale=Math.max(w/receiptScene.getWidth(),h/receiptScene.getHeight());
        float x=(w-scale*receiptScene.getWidth())/2,y=(h-scale*receiptScene.getHeight())/2;
        p.setColor(Color.WHITE);p.setFilterBitmap(true);
        c.drawBitmap(receiptScene,null,new RectF(x,y,w-x,h-y),p);
        c.drawColor(0x7805484b);c.translate(w/2,h/2);c.scale(a,a);
        p.setTypeface(m.song);
        line(c,"听 凭 天 命",0,-1.31f,.20f,Color.WHITE);
        for(int i=0;i<3;i++){
            String id=picked[i];
            float u=Math.min(1,Math.max(0,(t-.10f*i)/.28f));
            if(u<=0)continue;
            c.save();c.translate(1.08f*(i-1),.16f*(1-u)*(1-u));
            c.saveLayerAlpha(-.54f,-1.14f,.54f,1.16f,(int)(255*u));
            p.setColor(0x54052228);c.drawRect(-.48f,-.94f,.52f,1.08f,p);
            p.setColor(0xf8ffffff);c.drawRect(-.5f,-.98f,.5f,1.04f,p);
            p.setColor(Color.WHITE);
            c.drawBitmap(m.art.bitmap("copper"),null,new RectF(-.47f,-1.06f,.47f,-.12f),p);
            m.coins.draw(c,p,id,0,-.596f,.338f);
            String title=m.coins.name(id);float offset=title.length()*.066f;
            c.drawBitmap(marks[i],null,new RectF(-offset-.075f,-.145f,-offset+.041f,-.029f),p);
            p.setTypeface(m.black);line(c,title,.074f,-.086f,.131f,Main.INK);
            p.setColor(0xffa5ead6);c.drawRoundRect(-.19f,.037f,.19f,.18f,.065f,.065f,p);
            line(c,"已投出",0,.107f,.101f,0xff114741);
            p.setTypeface(m.song);
            String poem=m.coins.poems.get(id);
            if(poem!=null&&poem.length()==16){
                for(int k=0;k<4;k++)line(c,poem.substring(4*k,4*k+4),0,.335f+k*.164f,.13f,0xff33494c);
            }
            c.restore();c.restore();
        }
        p.setTypeface(Typeface.DEFAULT_BOLD);
        line(c,"照片已保存   ·   轻触收起",0,1.401f,.117f,Color.WHITE);
        c.restore();postInvalidateOnAnimation();
    }
    protected void onDraw(Canvas c){
        hits.clear();calls.clear();
        float w=getWidth(),h=getHeight(),vh=Math.max(1,h-space),a=Math.min(w,vh*aspect),b=a/aspect;
        frame.set((w-a)/2,(vh-b)/2,(w+a)/2,(vh+b)/2);
        if(m.photo==null){
            if(grid){
                p.setStrokeWidth(1);p.setColor(0x99ffffff);
                for(int i=1;i<=2;i++){
                    float x=frame.left+i*a/3,y=frame.top+i*b/3;
                    c.drawLine(x,frame.top,x,frame.bottom,p);c.drawLine(frame.left,y,frame.right,y,p);
                }
            }
            if(ev!=0)chip(c,String.format(Locale.US,"%+.1f EV",ev*evStep),w/2,d(24),d(77),true,()->{ev=0;apply();});
            if(!m.effects.shown()&&m.art.active==null){
            ArrayList<Float> list=new ArrayList<>();
            if(min<.99f)list.add(min);list.add(1f);if(m.front){if(min>=.99f)list.add(1.2f);}else{list.add(2f);list.add(max>=5?5f:4f);}
            int nearest=0;
            for(int i=1;i<list.size();i++)if(Math.abs(Math.log(zoom/list.get(i)))<Math.abs(Math.log(zoom/list.get(nearest))))nearest=i;
            float step=Math.min(w/(list.size()+1),d(46)),left=(w-step*(list.size()-1))/2;
            float yy=h-d(29);
            p.setStyle(Paint.Style.FILL);p.setColor(0x9b0c1012);
            c.drawRoundRect(left-step*.56f,yy-d(19),w-left+step*.56f,yy+d(19),d(20),d(20),p);
            for(int i=0;i<list.size();i++){
                float z=list.get(i),display=i==nearest?zoom:z;
                String value=display==(int)display?((int)display)+"×":String.format(Locale.US,"%.1f×",display);
                float cx=left+step*i;
                if(i==nearest){p.setColor(0x42ffffff);c.drawCircle(cx,yy,d(16),p);}
                text(c,value,cx,yy,12,i==nearest?Main.JADE:Main.PAPER);
                hits.add(new RectF(cx-step/2,yy-d(22),cx+step/2,yy+d(22)));calls.add(()->change(z));
            }
            if(zoom>(m.softwareZoom?1:hardware))text(c,"数码",left+step*nearest,h-d(50),10,Main.PAPER);
            if(lenses!=null&&lenses.size()>1&&!m.recording){
                float space=Math.min(d(70),w/lenses.size());
                for(int i=0;i<lenses.size();i++){
                    int n=i;Lenses.Lens item=lenses.get(i);
                    chip(c,item.title(),w/2+(i-(lenses.size()-1)*.5f)*space,h-d(70),space-d(5),item==selected,()->{
                        Engine e=m.engine;if(e!=null&&selected!=item)e.post(()->e.switchLens(n));
                    });
                }
            }
            }
            if(SystemClock.uptimeMillis()-marker<1400&&marker!=0){
                p.setColor(Main.JADE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1.5f));
                c.drawCircle(fx,fy,d(27),p);c.drawCircle(fx,fy,d(3),p);postInvalidateDelayed(1400);
            }
            if(countdown>0)text(c,""+countdown,w/2,h/2,54,Main.PAPER);
        }
        if(m.effects.shown()&&!m.compare.isPressed()&&m.engine!=null){
            Charm tracker=m.engine.charm;
            Charm.Anchor[] pts=tracker.faces;
            RectF area=m.photo==null?frame:m.art.area;
            if(pts[m.battle.selected]==null){
                text(c,m.photo==null?"等待人像入镜":"未定位此人",w/2,d(20),12,Main.PAPER);
            }
            if(tracker.count()>1)for(int j=0;j<pts.length;j++){
                Charm.Anchor pt=pts[j];if(pt==null)continue;
                float x=area.left+area.width()*tracker.displayX(pt);
                float y=area.top+area.height()*tracker.displayY(pt);
                x=Math.max(d(12),x-pt.width*Math.min(area.width(),area.height())*.74f);
                boolean current=j==m.battle.selected;
                p.setStyle(Paint.Style.FILL);p.setColor(current?Main.JADE:0x990d1218);c.drawCircle(x,y,d(10),p);
                text(c,""+(j+1),x,y,12,current?Main.INK:Main.PAPER);
            }
            if(m.photo==null)postInvalidateDelayed(90);
        }
        if(m.compare.isPressed())chip(c,"原图",w/2,d(24),d(66),false,()->{});
        else if(charm&&!m.effects.shown()&&m.art.active==null&&roll==0)chip(c,"清除特效  ×",w-d(54),d(25),d(91),false,()->m.effects.off());
        animateCoins(c);
    }
    public boolean onTouchEvent(MotionEvent e){
        if(m.photo!=null){
            if(roll!=0){roll=0;invalidate();return true;}
            if(charm&&m.art.active==null&&!m.effects.shown()&&e.getY()<d(48)&&e.getX()>getWidth()-d(108)){
                if(e.getActionMasked()==MotionEvent.ACTION_UP&&!m.busy)m.effects.off();return true;
            }
            return false;
        }if(m.busy)return true;
        float x=e.getX(),y=e.getY();
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            if(m.art.wants(x,y))return false;
            if(m.art.active!=null){m.art.deselect();return false;}
        }
        pinch.onTouchEvent(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:startY=y;firstEV=ev;two=drag=false;break;
            case MotionEvent.ACTION_POINTER_DOWN:two=true;break;
            case MotionEvent.ACTION_MOVE:
                if(!two&&Math.abs(startY-y)>d(10)){
                    drag=true;
                    int n=Math.max(lo,Math.min(hi,firstEV+Math.round((startY-y)/d(28))));
                    if(n!=ev){ev=n;apply();}
                }
                break;
            case MotionEvent.ACTION_UP:
                if(two||drag)break;
                for(int i=0;i<hits.size();i++)if(hits.get(i).contains(x,y)){performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);calls.get(i).run();invalidate();return true;}
                if(frame.contains(x,y)&&m.engine!=null){
                    fx=x;fy=y;marker=SystemClock.uptimeMillis();invalidate();
                    m.engine.focus((x-frame.left)/frame.width(),(y-frame.top)/frame.height());
                }
        }
        return true;
    }
}
