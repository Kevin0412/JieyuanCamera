package cn.jieyuan.camera;

import android.app.Dialog;
import android.content.res.Configuration;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** Coordinates in the upright, untrimmed source. Never resample an earlier edit. */
final class CropEditor extends View {
    static RectF full(){return new RectF(0,0,1,1);}
    static Rect pixels(RectF box,Bitmap source){
        int w=source.getWidth(),h=source.getHeight();
        int width=Math.max(1,Math.round(box.width()*w)),height=Math.max(1,Math.round(box.height()*h));
        int l=Math.min(w-width,Math.max(0,Math.round(box.left*w)));
        int t=Math.min(h-height,Math.max(0,Math.round(box.top*h)));
        return new Rect(l,t,l+width,t+height);
    }
    static float factor(RectF region,float aspect){
        return Math.min(region.width()*aspect,region.height());
    }
    static String encode(RectF r){return r.left+","+r.top+","+r.right+","+r.bottom;}
    static RectF decode(String s){
        String[] v=s.split(",");
        return new RectF(Float.parseFloat(v[0]),Float.parseFloat(v[1]),Float.parseFloat(v[2]),Float.parseFloat(v[3]));
    }
    final Main m;
    final Bitmap image;
    final RectF bounds=new RectF(),box=new RectF(),initial=new RectF(),region;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final TextView status;
    final TextView[] choices=new TextView[7];
    LinearLayout head;
    TextView reset;
    float ratio,x0,y0;
    int handle;
    static void open(Main m){
        Engine e=m.engine;
        if(e==null||e.small==null||!e.album){m.notice("正在读取原图");return;}
        m.art.deselect();m.tuning=false;m.update();
        new CropEditor(m,e.small.copy(Bitmap.Config.ARGB_8888,false)).showSheet();
    }
    CropEditor(Main m,Bitmap image){
        super(m);this.m=m;this.image=image;region=new RectF(m.crop);
        status=m.txt("",12,Main.MUTED);
    }
    void showSheet(){
        Dialog d=new Dialog(m,android.R.style.Theme_Material_NoActionBar);
        LinearLayout root=new LinearLayout(m){
            protected void onConfigurationChanged(Configuration config){
                super.onConfigurationChanged(config);
                post(()->{if(d.isShowing())arrangeCrop(this);});
            }
        };
        root.setBackgroundColor(Main.INK);
        head=m.row();
        reset=m.txt("还原",14,Main.PINK);
        TextView cancel=m.txt("取消",15,Main.PAPER),done=m.txt("完成",15,Main.JADE);
        cancel.setOnClickListener(v->d.dismiss());
        done.setOnClickListener(v->{apply();d.dismiss();});
        m.add(head,cancel,72,48,0);m.add(head,m.txt("裁切",17,Main.PAPER),0,48,1);m.add(head,done,72,48,0);
        String[] labels={"自由","原比例","1:1","4:3","3:4","16:9","9:16"};
        float[] ratios={0,(float)image.getWidth()/image.getHeight(),1,4f/3,3f/4,16f/9,9f/16};
        for(int i=0;i<labels.length;i++){
            int index=i;TextView t=m.txt(labels[i],12,Main.PAPER);
            choices[i]=t;
            m.tab(t,i==0);
            t.setOnClickListener(v->{
                for(TextView choice:choices)m.tab(choice,choice==t);
                ratio=ratios[index];
                if(ratio>0&&bounds.width()>0){
                    float w=Math.min(bounds.width(),bounds.height()*ratio),h=w/ratio;
                    box.set(0,0,w,h);box.offset(boxCenter(true,w),boxCenter(false,h));sync();
                }
            });
        }
        reset.setOnClickListener(v->{choices[0].performClick();box.set(bounds);sync();});
        arrangeCrop(root);
        d.setContentView(root);d.setOnDismissListener(ignored->image.recycle());d.show();
    }
    // Preserve the normalized selection and the active ratio when changing layout.
    private void arrangeCrop(LinearLayout root){
        boolean wide=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        root.removeAllViews();
        Main.detach(head);Main.detach(status);Main.detach(reset);
        for(TextView t:choices)Main.detach(t);
        root.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        LinearLayout controls=root;
        if(wide){
            m.add(root,this,0,-1,1);
            controls=m.column();m.add(root,controls,242,-1,0);
        }
        m.add(controls,head,-1,48,0);
        if(wide)m.add(controls,new View(m),-1,0,1);
        else m.add(root,this,-1,0,1);
        m.add(controls,status,-1,wide?42:30,0);
        LinearLayout row=m.row();m.add(controls,row,-1,46,0);
        for(int i=0;i<choices.length;i++){
            if(wide&&i==3){row=m.row();m.add(controls,row,-1,46,0);}
            m.add(row,choices[i],0,44,1);
        }
        m.add(controls,reset,-1,44,0);
    }
    float boxCenter(boolean horizontal,float span){
        float start=horizontal?bounds.left:bounds.top,len=horizontal?bounds.width():bounds.height();
        float center=horizontal?region.centerX():region.centerY();
        return start+Math.max(0,Math.min(len-span,len*center-span/2));
    }
    void apply(){
        if(region.equals(m.crop))return;
        m.mark();
        RectF old=m.crop;
        float aspect=(float)image.getWidth()/image.getHeight();
        float scale=factor(old,aspect)/factor(region,aspect);
        for(Composition.Item i:m.art.items){
            i.x=(old.left+i.x*old.width()-region.left)/region.width();
            i.y=(old.top+i.y*old.height()-region.top)/region.height();
            i.size*=scale;
        }
        synchronized(m.battle){
            for(Battle.Actor a:m.battle.actors)if(a.fixed()){
                a.px=(old.left+a.px*old.width()-region.left)/region.width();
                a.py=(old.top+a.py*old.height()-region.top)/region.height();
                a.pw*=scale;
            }
        }
        m.crop=new RectF(region);m.art.commit();m.update();
        if(m.engine!=null)m.engine.refresh();
    }
    protected void onSizeChanged(int w,int h,int ow,int oh){
        int pad=Math.min(m.dp(18),Math.min(w,h)/4);
        float scale=Math.min((w-2f*pad)/image.getWidth(),(h-2f*pad)/image.getHeight());
        float dx=image.getWidth()*scale/2,dy=image.getHeight()*scale/2;
        bounds.set(w/2f-dx,h/2f-dy,w/2f+dx,h/2f+dy);
        box.set(bounds.left+region.left*2*dx,bounds.top+region.top*2*dy,
            bounds.left+region.right*2*dx,bounds.top+region.bottom*2*dy);
        label();
    }
    void label(){
        status.setText(String.format(Locale.ROOT,"拖动四角或移动选区   ·   %.0f%% × %.0f%%",100*region.width(),100*region.height()));
    }
    float norm(float a){return Math.max(0,Math.min(1,a));}
    void sync(){
        region.set(norm((box.left-bounds.left)/bounds.width()),norm((box.top-bounds.top)/bounds.height()),
                   norm((box.right-bounds.left)/bounds.width()),norm((box.bottom-bounds.top)/bounds.height()));
        label();invalidate();
    }
    protected void onDraw(Canvas c){
        if(image.isRecycled())return;
        p.setColor(Color.WHITE);c.drawBitmap(image,null,bounds,p);
        c.save();c.clipOutRect(box);c.drawColor(0x9905090c);c.restore();
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(0xaaffffff);
        for(int i=1;i<3;i++){
            float x=box.left+box.width()*i/3,y=box.top+box.height()*i/3;
            c.drawLine(x,box.top,x,box.bottom,p);c.drawLine(box.left,y,box.right,y,p);
        }
        p.setColor(Color.WHITE);p.setStrokeWidth(m.dp(1));c.drawRect(box,p);
        p.setColor(Main.JADE);p.setStrokeWidth(m.dp(3));
        float len=Math.min(m.dp(19),Math.min(box.width(),box.height())*.3f);
        for(int i=0;i<4;i++){
            float x=i%2==0?box.left:box.right,y=i<2?box.top:box.bottom;
            c.drawLine(x,y,x+(i%2==0?len:-len),y,p);c.drawLine(x,y,x,y+(i<2?len:-len),p);
        }
    }
    public boolean onTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY(),r=m.dp(24);
        switch(e.getActionMasked()){
        case MotionEvent.ACTION_DOWN:
            initial.set(box);x0=x;y0=y;
            boolean left=x<box.centerX(),top=y<box.centerY();
            handle=Math.abs(x-(left?box.left:box.right))<Math.min(r,box.width()*.38f)?(left?1:2):0;
            if(Math.abs(y-(top?box.top:box.bottom))<Math.min(r,box.height()*.38f))handle|=top?4:8;
            if(x<box.left-r||x>box.right+r||y<box.top-r||y>box.bottom+r)return false;
            break;
        case MotionEvent.ACTION_CANCEL:box.set(initial);sync();break;
        case MotionEvent.ACTION_MOVE:
            float dx=x-x0,dy=y-y0;
            if(handle==0){
                box.set(initial);
                box.offset(Math.max(bounds.left-box.left,Math.min(bounds.right-box.right,dx)),
                           Math.max(bounds.top-box.top,Math.min(bounds.bottom-box.bottom,dy)));
            }else{
                boolean l=(handle&1)!=0,t=(handle&4)!=0;
                float ax=l?initial.right:initial.left,ay=t?initial.bottom:initial.top;
                float mw=l?ax-bounds.left:bounds.right-ax,mh=t?ay-bounds.top:bounds.bottom-ay;
                float min=Math.min(m.dp(44),Math.min(bounds.width(),bounds.height())*.35f);
                float w=(handle&3)==0?initial.width():initial.width()+(l?-dx:dx);
                float h=(handle&12)==0?initial.height():initial.height()+(t?-dy:dy);
                if(ratio>0){
                    if((handle&3)==0||((handle&12)!=0&&Math.abs(dy*ratio)>Math.abs(dx)))w=h*ratio;
                    w=Math.min(Math.min(mw,mh*ratio),Math.max(w,min*Math.max(1,ratio)));h=w/ratio;
                }else{w=Math.min(mw,Math.max(min,w));h=Math.min(mh,Math.max(min,h));}
                box.set(l?ax-w:ax,t?ay-h:ay,l?ax:ax+w,t?ay:ay+h);
            }
            sync();break;
        }
        return true;
    }
}
