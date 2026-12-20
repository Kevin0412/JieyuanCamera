package cn.jieyuan.camera;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

final class Composition extends View {
    final Main m;
    volatile int frameStyle;
    int lastFrame;
    final RectF outer=new RectF();
    float aspect=1;
    final ArrayList<Item> items=new ArrayList<>();
    final android.util.LruCache<String,Bitmap> loaded=new android.util.LruCache<String,Bitmap>(24*1024*1024){
        protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    final RectF area=new RectF();
    final SharedPreferences sets;
    Item active;
    float x0,y0,length,angle;
    boolean changed,handle,deleting;
    volatile RunnableOverlay live;
    final Paint outline=new Paint(3);
    final RectF bounds=new RectF();
    final String[] frames={"无相框","雾岭","残霞","通宝","月洞门","界园路线"};
    static class Item {
        String key; float x=.5f,y=.5f,size=.24f,rotation;
        Bitmap image;boolean flipped;
        Item(String name,Bitmap b){key=name;image=b;}
    }
    Composition(Main main){
        super(main);m=main;sets=m.getSharedPreferences("compositions",0);
    }
    void fit(){
        if(m.photo==null)aspect=m.hud.aspect;
        float w=Math.min(getWidth(),getHeight()*aspect),h=w/aspect;
        float l=(getWidth()-w)/2,t=(getHeight()-h)/2;
        outer.set(l,t,l+w,t+h);area.set(outer);inset(area,frameStyle);
    }
    Bitmap bitmap(String name){
        Bitmap b=loaded.get(name);if(b!=null)return b;
        if(name.startsWith("coin")){
            return bitmap(Coins.legacy[name.charAt(4)-48]);
        }else if(name.startsWith("user_"))b=BitmapFactory.decodeFile(new File(m.getFilesDir(),name).getPath());
        else{
            int id=getResources().getIdentifier(name,"drawable",m.getPackageName());if(id==0)return null;
            b=BitmapFactory.decodeResource(getResources(),id);
            if(name.equals("yi"))b=Bitmap.createBitmap(b,536,0,490,490);
            if(name.startsWith("dragon"))b=paper(b);
        }
        if(b!=null)loaded.put(name,b);return b;
    }
    // Remove only near-white pixels connected to the paper border.
    static Bitmap paper(Bitmap b){
        int w=b.getWidth(),h=b.getHeight();int[] pix=new int[w*h];
        b.getPixels(pix,0,w,0,0,w,h);
        ArrayDeque<Integer> q=new ArrayDeque<>();
        for(int i=0;i<w;i++){q.add(i);q.add((h-1)*w+i);}
        for(int i=0;i<h;i++){q.add(i*w);q.add(i*w+w-1);}
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            if(y<4||x<4||y>=h-4||x>=w-4)q.add(y*w+x);
        }
        while(!q.isEmpty()){
            int i=q.removeFirst(),c=pix[i];
            if(c==0)continue;
            int threshold=(i%w<4||i%w>=w-4||i/w<4||i/w>=h-4)?145:220;
            if(Math.min(Color.red(c),Math.min(Color.green(c),Color.blue(c)))<threshold)continue;
            pix[i]=0;
            if(i%w>0)q.add(i-1);if(i%w<w-1)q.add(i+1);
            if(i>=w)q.add(i-w);if(i<(h-1)*w)q.add(i+w);
        }
        return Bitmap.createBitmap(pix,w,h,Bitmap.Config.ARGB_8888);
    }
    void importSticker(Uri uri){
        try{
            Bitmap b=android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(m.getContentResolver(),uri),(d,i,s)->{
                int max=Math.max(i.getSize().getWidth(),i.getSize().getHeight());
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                if(max>1536)d.setTargetSampleSize((max+1535)/1536);
            });
            String name="user_"+System.currentTimeMillis()+".png";
            try(FileOutputStream out=m.openFileOutput(name,Context.MODE_PRIVATE)){b.compress(Bitmap.CompressFormat.PNG,100,out);}
            loaded.put(name,b);add(name);
        }catch(Exception e){m.notice("贴纸无法载入");}
    }
    void add(String key){
        Bitmap b=bitmap(key);if(b==null)return;
        m.mark();active=new Item(key,b);items.add(active);commit();
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }
    void select(){m.cancelTimer();m.effects.hide();new StickerShelf(this).show();}
    void clearStickers(){if(!items.isEmpty()){m.mark();items.clear();active=null;commit();}}
    void deselect(){active=null;invalidate();m.selection();}
    void commit(){
        if(m.engine!=null&&m.photo!=null&&(lastFrame!=frameStyle||!m.crop.equals(m.engine.applied)))m.engine.refresh();
        lastFrame=frameStyle;
        m.hud.invalidate();
        live=items.isEmpty()&&frameStyle==0?null:snapshot();
        invalidate();m.selection();
    }
    void command(String key){
        if(active==null||m.busy)return;
        if(key.equals("完成")){deselect();return;}
        m.mark();
        if(key.equals("删除")){items.remove(active);active=null;}
        else if(key.equals("翻转"))active.flipped=!active.flipped;
        else if(key.equals("复制")){
            Item b=new Item(active.key,active.image);
            b.size=active.size;b.rotation=active.rotation;b.flipped=active.flipped;
            b.x=active.x+(active.x>.8f?-.09f:.09f);b.y=active.y+(active.y>.8f?-.08f:.08f);
            active=b;items.add(b);
        }else if(key.equals("置顶")){items.remove(active);items.add(active);}
        else if(key.equals("置底")){items.remove(active);items.add(0,active);}
        commit();
    }
    interface Pick{void apply(int i);}
    void panel(String title,String[] options,String[] icons,Pick onPick){
        LinearLayout content=m.row();content.setOrientation(LinearLayout.VERTICAL);
        content.setBackground(new GardenPanel(null));
        ScrollView scroll=new ScrollView(m);scroll.addView(content);
        AlertDialog dlg=new AlertDialog.Builder(m).setTitle(title).setView(scroll).create();
        for(int row=0;row<options.length/3;row++){
            LinearLayout line=m.row();
            for(int k=0;k<3;k++){
                int i=row*3+k;
                LinearLayout cell=m.row();cell.setOrientation(LinearLayout.VERTICAL);
                boolean mark=icons==null&&i==frameStyle;
                if(i<6){
                    ImageView icon=new ImageView(m);
                    if(icons!=null)icon.setImageBitmap(bitmap(icons[i]));
                    else{
                        Bitmap src=m.photo!=null&&m.engine!=null?m.engine.small:null;
                        Rect crop=src==null?null:CropEditor.pixels(m.crop,src);
                        float ratio=crop==null?1.36f:(float)crop.width()/crop.height();
                        int w=Math.max(1,Math.min(240,Math.round(198*ratio)));
                        int h=Math.max(1,Math.min(198,Math.round(240/ratio)));
                        Bitmap miniature=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                        Canvas c=new Canvas(miniature);
                        RectF box=new RectF(0,0,w,h),inner=new RectF(box);inset(inner,i);
                        if(src!=null)c.drawBitmap(src,crop,inner,new Paint(Paint.FILTER_BITMAP_FLAG));
                        else {
                            GardenPanel panel=new GardenPanel(bitmap("bg_zone_4"));
                            panel.setBounds(0,0,w,h);panel.draw(c);
                        }
                        paint(c,box,i,frameArt(i),Collections.emptyList(),null);
                        icon.setImageBitmap(miniature);
                    }
                    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    m.add(cell,icon,-1,84,0);
                }
                TextView label=m.txt(options[i],i<6?14:12,mark?Main.JADE:i>=7?Main.PINK:Main.PAPER);
                m.add(cell,label,-1,31,0);
                cell.setOnClickListener(v->{dlg.dismiss();onPick.apply(i);});
                cell.setBackground(new Node(mark?0xff204a4a:0x87101b26,mark));
                m.add(line,cell,0,i<6?134:56,1);
            }
            m.add(content,line,-1,-2,0);
        }
        dlg.show();
    }
    void frame(){
        panel("相框",frames,null,i->{m.mark();frameStyle=i;commit();});
    }
    String pack(){
        JSONArray list=new JSONArray();list.put(frameStyle);
        for(Item i:items)list.put(new JSONArray(Arrays.asList(i.key,i.x,i.y,i.size,i.rotation,i.flipped)));
        return list.toString();
    }
    void restore(String saved){
        try{
            JSONArray list=new JSONArray(saved);frameStyle=list.getInt(0);items.clear();
            for(int j=1;j<list.length();j++){
                JSONArray a=list.getJSONArray(j);String k=a.getString(0);
                Bitmap b=bitmap(k);if(b==null)continue;
                Item i=new Item(k,b);i.x=(float)a.getDouble(1);i.y=(float)a.getDouble(2);
                i.size=(float)a.getDouble(3);i.rotation=(float)a.getDouble(4);i.flipped=a.optBoolean(5,false);items.add(i);
            }
            active=null;commit();
        }catch(Exception e){m.notice("组合无法载入");}
    }
    void presets(){
        ArrayList<String> names=new ArrayList<>(sets.getAll().keySet());Collections.sort(names);
        names.add(0,"＋ 保存当前组合");names.add("清空画面");
        new AlertDialog.Builder(m).setTitle("我的组合").setItems(names.toArray(new String[0]),(d,i)->{
            if(i==0){
                EditText text=new EditText(m);text.setHint("输入组合名称");text.setSingleLine();
                new AlertDialog.Builder(m).setView(text).setTitle("保存相框与贴纸").setPositiveButton("保存",(q,r)->{
                    String name=text.getText().toString().trim();if(name.isEmpty())name="界园 "+(names.size()-1);
                    String key=name;String value=pack();
                    Runnable save=()->{sets.edit().putString(key,value).apply();m.notice("已保存 · "+key);};
                    if(sets.contains(key))new AlertDialog.Builder(m).setMessage("覆盖已有组合？").setPositiveButton("覆盖",(a,b)->save.run()).setNegativeButton("取消",null).show();
                    else save.run();
                }).setNegativeButton("取消",null).show();
            }else if(i==names.size()-1){m.mark();restore("[0]");}
            else {
                String key=names.get(i);
                new AlertDialog.Builder(m).setTitle(key).setPositiveButton("套用",(a,b)->{m.mark();restore(sets.getString(key,"[0]"));})
                    .setNeutralButton("删除",(a,b)->new AlertDialog.Builder(m).setMessage("删除组合「"+key+"」？").setPositiveButton("删除",(x,y)->sets.edit().remove(key).apply()).setNegativeButton("取消",null).show()).setNegativeButton("取消",null).show();
            }
        }).show();
    }
    Bitmap[] frameArt(int frame){
        if(frame==5)return new Bitmap[]{bitmap("icon_zone_1"),bitmap("icon_zone_2"),bitmap("icon_zone_3"),bitmap("icon_zone_4"),bitmap("icon_zone_5")};
        if(frame==0)return null;
        return new Bitmap[]{bitmap(frame==3?Coins.STANDARD:frame==1?"bg_zone_3":frame==2?"bg_zone_1":"bg_zone_4")};
    }
    // The image occupies a centered rectangle. Only the surrounding mat receives decoration.
    static float pad(int frame){return frame==0?0:frame==3||frame==5?.082f:frame==4?.06f:.036f;}
    static int margin(int outer,int frame){return Math.round(outer*pad(frame)/(1+2*pad(frame)));}
    static void inset(RectF r,int frame){
        r.inset(margin(Math.round(r.width()),frame),margin(Math.round(r.height()),frame));
    }
    static void paint(Canvas c,RectF box,int frame,Bitmap[] art,List<Item> layers,Item selection){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        c.save();c.clipRect(box);c.translate(box.left,box.top);
        float w=box.width(),h=box.height(),u=Math.min(w,h);
        RectF photo=new RectF(0,0,w,h);inset(photo,frame);
        if(frame!=0){
            c.save();c.clipOutRect(photo);
            c.drawColor(Main.INK);
            if(frame==3||frame==5){
                float side=Math.min(photo.top*.91f,w/(art.length+1));
                for(int i=0;i<art.length;i++){
                    float x=w/2+side*(i-(art.length-1)*.5f),y=h-photo.top/2;
                    float d=side/2;
                    c.drawBitmap(art[i],null,new RectF(x-d,y-d,x+d,y+d),p);
                }
            }else{
                Bitmap landscape=art[0];
                float scale=Math.max(w/landscape.getWidth(),h/landscape.getHeight());
                float x=(w-scale*landscape.getWidth())/2;
                c.drawBitmap(landscape,null,new RectF(x,0,w-x,scale*landscape.getHeight()),p);
                if(frame==4){
                    p.setColor(0x95102125);c.drawRect(0,0,w,h,p);
                    p.setColor(0xc7f6faf9);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,u*.003f));
                    c.drawCircle(w/2,h/2,u*.493f,p);
                }
            }
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,u*.003f));
            p.setColor(0x90f6faf9);c.drawRect(photo,p);
            c.restore();
        }
        c.clipRect(photo);c.translate(photo.left,photo.top);
        w=photo.width();h=photo.height();u=Math.min(w,h);
        for(Item i:layers){
            c.save();c.translate(i.x*w,i.y*h);c.rotate(i.rotation);
            float d=i.size*u/2,half=d*i.image.getHeight()/i.image.getWidth();
            RectF r=new RectF(-d,-half,d,half);
            if(i.flipped)c.scale(-1,1);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawBitmap(i.image,null,r,p);
            if(i==selection){p.setColor(Main.JADE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawRect(r,p);}
            c.restore();
        }
        c.restore();
    }
    RunnableOverlay snapshot(){
        ArrayList<Item> copy=new ArrayList<>();
        for(Item item:items){
            Item a=new Item(item.key,item.image);a.x=item.x;a.y=item.y;a.rotation=item.rotation;a.size=item.size;a.flipped=item.flipped;copy.add(a);
        }
        int frame=frameStyle;Bitmap[] decor=frameArt(frame);
        return new RunnableOverlay(){
            public Bitmap finish(Bitmap source,boolean reverse){
                Bitmap output=source;
                if(frame!=0){
                    int dx=Math.round(source.getWidth()*pad(frame)),dy=Math.round(source.getHeight()*pad(frame));
                    output=Bitmap.createBitmap(source.getWidth()+2*dx,source.getHeight()+2*dy,Bitmap.Config.ARGB_8888);
                    new Canvas(output).drawBitmap(source,dx,dy,null);
                    source.recycle();
                }
                draw(output,reverse);return output;
            }
            public void draw(Bitmap b,boolean reverse){
                if(reverse)for(Item i:copy){i.x=1-i.x;i.rotation=-i.rotation;}
                try{paint(new Canvas(b),new RectF(0,0,b.getWidth(),b.getHeight()),frame,decor,copy,null);}
                finally{if(reverse)for(Item i:copy){i.x=1-i.x;i.rotation=-i.rotation;}}
            }
        };
    }
    interface RunnableOverlay {Bitmap finish(Bitmap source,boolean reverse);void draw(Bitmap b,boolean reverse);}
    float cx(Item i){return area.left+area.width()*i.x;}
    float cy(Item i){return area.top+area.height()*i.y;}
    float unit(){return Math.min(area.width(),area.height());}
    RectF rect(Item i){
        float r=i.size*unit()/2,h=r*i.image.getHeight()/i.image.getWidth();
        bounds.set(-r,-h,r,h);return bounds;
    }
    PointF local(Item i,float x,float y){
        double a=Math.toRadians(-i.rotation);
        x-=cx(i);y-=cy(i);
        return new PointF((float)(x*Math.cos(a)-y*Math.sin(a)),(float)(x*Math.sin(a)+y*Math.cos(a)));
    }
    int grip(float x,float y){
        if(active==null)return 0;
        PointF pt=local(active,x,y);RectF r=rect(active);
        double del=Math.hypot(pt.x-r.left,pt.y-r.top),scale=Math.hypot(pt.x-r.right,pt.y-r.bottom);
        if(Math.min(del,scale)>Math.min(m.dp(20),.64*Math.hypot(r.right,r.bottom)))return 0;
        return del<scale?1:2;
    }
    Item hit(float x,float y){
        if(!area.contains(x,y))return null;
        for(int j=items.size()-1;j>=0;j--){
            Item i=items.get(j);PointF pt=local(i,x,y);RectF r=rect(i);
            float extra=Math.max(0,m.dp(19)-Math.min(r.right,r.bottom));
            if(Math.abs(pt.x)>r.right+extra||Math.abs(pt.y)>r.bottom+extra)continue;
            if(i!=active&&extra==0){
                int ix=Math.min(i.image.getWidth()-1,(int)((.5f+(i.flipped?-1:1)*pt.x/r.width())*i.image.getWidth()));
                int iy=Math.min(i.image.getHeight()-1,(int)((.5f+pt.y/r.height())*i.image.getHeight()));
                if((i.image.getPixel(Math.max(0,ix),Math.max(0,iy))>>>24)<14)continue;
            }
            return i;
        }
        return null;
    }
    boolean wants(float x,float y){fit();return grip(x,y)!=0||hit(x,y)!=null;}
    protected void onDraw(Canvas c){
        fit();if(m.compare.isPressed()||unit()<1)return;
        paint(c,outer,frameStyle,frameArt(frameStyle),items,null);
        if(active==null)return;
        c.save();c.translate(cx(active),cy(active));c.rotate(active.rotation);
        RectF r=rect(active);Paint p=outline;p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(m.dp(1));p.setColor(Main.JADE);
        c.drawRect(r,p);
        float radius=Math.min(m.dp(12),.58f*(float)Math.hypot(r.right,r.bottom));
        for(int i=0;i<2;i++){
            c.save();c.translate(i==0?r.left:r.right,i==0?r.top:r.bottom);
            p.setStyle(Paint.Style.FILL);p.setColor(i==0?Main.PINK:Main.JADE);c.drawCircle(0,0,radius,p);
            p.setColor(Main.INK);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(m.dp(1.5f));
            float h=radius*.4f;c.drawLine(-h,-h,h,h,p);
            if(i==0)c.drawLine(h,-h,-h,h,p);
            else for(int j=0;j<2;j++){c.drawLine(0,h,h,h,p);c.drawLine(h,0,h,h,p);c.rotate(180);}
            c.restore();
        }
        c.restore();
    }
    void beginChange(){
        if(changed)return;
        m.mark();changed=true;
    }
    void move(float x,float y){
        active.x=Math.min(1,Math.max(0,(x-area.left)/area.width()));
        active.y=Math.min(1,Math.max(0,(y-area.top)/area.height()));
    }
    // Incremental similarity transform around the moving pinch midpoint.
    void transform(float dx,float dy,float x,float y,boolean apply){
        float dist=Math.max(1,(float)Math.hypot(dx,dy));
        float a=(float)Math.atan2(dy,dx);
        if(apply&&length>0){
            beginChange();
            float next=Math.max(.065f,Math.min(2,active.size*dist/length));
            float ratio=next/active.size,da=a-angle;
            float u=cx(active)-x0,v=cy(active)-y0;
            move(x+ratio*(float)(u*Math.cos(da)-v*Math.sin(da)),y+ratio*(float)(v*Math.cos(da)+u*Math.sin(da)));
            active.size=next;active.rotation=(active.rotation+(float)Math.toDegrees(da))%360;
        }
        length=dist;angle=a;x0=x;y0=y;
    }
    public boolean onTouchEvent(MotionEvent e){
        if(m.busy)return true;
        fit();float x=e.getX(),y=e.getY();int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            changed=false;length=0;x0=x;y0=y;
            int g=grip(x,y);deleting=g==1;handle=g==2;
            if(g==0)active=hit(x,y);
            if(handle)transform(x-cx(active),y-cy(active),cx(active),cy(active),false);
            m.selection();invalidate();return active!=null||m.photo!=null;
        }
        if(active==null)return true;
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
            if(deleting&&a==MotionEvent.ACTION_UP&&grip(x,y)==1)command("删除");
            else if(changed)commit();
            deleting=handle=false;return true;
        }
        if(a==MotionEvent.ACTION_POINTER_UP){
            int j=e.getActionIndex()==0?1:0;x0=e.getX(j);y0=e.getY(j);length=0;deleting=handle=false;return true;
        }
        if(e.getPointerCount()>=2){
            handle=deleting=false;
            transform(e.getX(1)-x,e.getY(1)-y,(e.getX(1)+x)/2,(e.getY(1)+y)/2,a==MotionEvent.ACTION_MOVE);
        }else if(a==MotionEvent.ACTION_MOVE){
            if(handle)transform(x-cx(active),y-cy(active),cx(active),cy(active),true);
            else if(!deleting){
                if(!changed&&Math.hypot(x-x0,y-y0)<ViewConfiguration.get(m).getScaledTouchSlop())return true;
                beginChange();move(cx(active)+x-x0,cy(active)+y-y0);x0=x;y0=y;
            }
        }
        if(changed){if(m.recording)live=snapshot();invalidate();}
        return true;
    }
}
