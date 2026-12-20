package cn.jieyuan.camera;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import java.util.ArrayDeque;

public class Main extends Activity implements SurfaceHolder.Callback {
    GardenHud hud;
    final Battle battle=new Battle();
    Composition art;
    TextView picker,options,saveCopy;
    int delay,parameter;
    Coins coins;
    BattlePaint painting;
    BattlePanel effects;
    LinearLayout bar,modeRow,actions,toneTabs;
    TextView light,grid,timerButton,fx,adjust,clearFx,portraitTitle;
    boolean wide,tuning;
    ImageView logo;
    FrameLayout holder;
    boolean skin,animations;
    volatile int previewInset;
    volatile boolean softwareZoom;
    volatile float[] tune=new float[5];
    Typeface song,black;
    final String[] names={"滤镜","品红","青绿","曝光","暗角","颗粒"};
    Backdrop backdrop;
    volatile boolean selfieMirror;
    TextView undoButton,redoButton,stickers;
    LinearLayout edits;
    String cameraArt="[0]",cameraEffects;
    final ArrayDeque<String> redo=new ArrayDeque<>();
    void pickImage(int request){
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try{startActivityForResult(pick,request);}catch(ActivityNotFoundException ex){notice("未找到系统图片选择器");}
    }
    void selection(){
        if(edits==null)return;
        edits.setVisibility(art.active!=null&&!effects.shown()?View.VISIBLE:View.GONE);
        if(undoButton!=null)historyState();
        hud.invalidate();
    }
    void historyState(){
        if(undoButton==null)return;
        undoButton.setAlpha(history.isEmpty()?.32f:1f);redoButton.setAlpha(redo.isEmpty()?.32f:1f);
        undoButton.setEnabled(!history.isEmpty()&&!busy);redoButton.setEnabled(!redo.isEmpty()&&!busy);
    }
    void mirrorToggle(){
        selfieMirror=!selfieMirror;
        getPreferences(0).edit().putBoolean("selfieMirror",selfieMirror).apply();topState();
        notice(selfieMirror?"自拍镜像已开 · 与预览一致":"自拍镜像已关 · 保存真实方向");
    }
    final ArrayDeque<String> history=new ArrayDeque<>();
    String state(){return art.pack()+"|"+java.util.Arrays.toString(tune)+"|"+getPreferences(0).getInt("amount",1000)+"|"+battle.pack()+"|"+CropEditor.encode(crop);}
    void mark(){
        if(photo==null)return;
        String state=state();if(!state.equals(history.peek()))history.push(state);
        redo.clear();if(history.size()>35)history.removeLast();historyState();
    }
    void rewind(boolean forward){
        ArrayDeque<String> from=forward?redo:history,to=forward?history:redo;
        String now=state();
        while(now.equals(from.peek()))from.pop();
        if(from.isEmpty()){historyState();return;}
        to.push(now);String[] bits=from.pop().split("[|]");
        crop=bits.length>4?CropEditor.decode(bits[4]):CropEditor.full();
        art.restore(bits[0]);
        if(bits.length>3){
            hud.pick.cancel();battle.restore(bits[3]);
            boolean track=battle.any()||effects.shown();
            if(track!=hud.charm)hud.setCharm(track);
            // Restoring replaces Actor objects. Rebind the open strip before the next tap.
            if(effects.shown())effects.render();
            update();
        }
        String[] values=bits[1].replace("[","").replace("]","").split(",");
        float[] previous=new float[5];for(int k=0;k<5;k++)previous[k]=Float.parseFloat(values[k]);tune=previous;
        getPreferences(0).edit().putInt("amount",Integer.parseInt(bits[2])).apply();
        persist();setParameter(parameter);
        if(engine!=null){engine.amount=intensity();engine.refresh();}
    }
    void persist(){
        SharedPreferences.Editor e=getPreferences(0).edit();
        for(int i=0;i<5;i++)e.putFloat("color"+i,tune[i]);e.apply();
    }
    void setParameter(int i){
        parameter=i;picker.setText(names[i]);if(toneTabs!=null)for(int j=0;j<6;j++)tab((TextView)toneTabs.getChildAt(j),i==j);
        int progress=i==0?getPreferences(0).getInt("amount",1000):Math.round(500*(tune[i-1]+1));
        slider.setContentDescription(names[i]);slider.setProgress(progress);showNumber(progress);
    }
    void showNumber(int v){
        level.setText(parameter==0?Math.round(v/10f)+"%":String.format(Locale.US,"%+d",Math.round((v-500)/5f)));
    }
    LinearLayout column(){LinearLayout l=row();l.setOrientation(LinearLayout.VERTICAL);return l;}
    AlertDialog bottom(View box){
        AlertDialog d=new AlertDialog.Builder(this).setView(box).create();
        d.getWindow().setGravity(Gravity.BOTTOM);d.getWindow().setDimAmount(.32f);return d;
    }
    void tab(TextView v,boolean selected){
        v.setTextColor(selected?JADE:MUTED);v.setTypeface(selected?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        v.setBackground(selected?rounded(0x202bd3af,18):null);
    }
    void choose(){
        cancelTimer();effects.hide();tuning=!tuning;update();
    }
    void resetTone(){
        mark();tune=new float[5];persist();getPreferences(0).edit().putInt("amount",1000).apply();
        setParameter(0);if(engine!=null){engine.amount=1;engine.refresh();}
    }
    void settings(){
        if(busy||recording)return;cancelTimer();
        LinearLayout content=column();
        content.setPadding(dp(21),dp(10),dp(21),dp(12));
        ScrollView sc=new ScrollView(this);sc.addView(content);
        AlertDialog d=bottom(sc);
        LinearLayout head=row();
        TextView title=txt("相机设置",19,PAPER);title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(head,title,0,50,1);
        TextView done=txt("完成",14,JADE);done.setOnClickListener(v->d.dismiss());add(head,done,52,50,0);add(content,head,-1,50,0);
        LinearLayout money=row();money.setBackground(rounded(0x0fffffff,13));
        ImageView im=new ImageView(this);im.setImageBitmap(art.bitmap(coins.current));add(money,im,68,53,0);
        TextView select=txt("快门钱面",15,PAPER);select.setGravity(Gravity.CENTER_VERTICAL);add(money,select,0,65,1);
        add(money,txt(coins.name(coins.current)+"  ›",13,JADE),102,65,0);
        money.setOnClickListener(v->{d.dismiss();coins.show(false);});add(content,money,-1,68,0);
        LinearLayout scenery=row();
        ImageView thumb=new ImageView(this);thumb.setImageBitmap(backdrop.image());thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        add(scenery,thumb,66,36,0);add(scenery,txt("拍照页背景",15,PAPER),0,48,1);add(scenery,txt("更换  ›",13,JADE),68,48,0);
        scenery.setOnClickListener(v->{d.dismiss();backdrop.show();});add(content,scenery,-1,57,0);
        if(photo==null){
            Switch mirror=new Switch(this);mirror.setText("自拍镜像 · 照片和录像与取景一致");mirror.setChecked(selfieMirror);
            mirror.setOnCheckedChangeListener((v,b)->{if(b!=selfieMirror)mirrorToggle();});add(content,mirror,-1,48,0);
        }
        Switch skins=new Switch(this);skins.setText("界园主题与通宝快门");skins.setChecked(skin);
        skins.setOnCheckedChangeListener((v,on)->{skin=on;getPreferences(0).edit().putBoolean("skin",on).apply();update();});
        Switch anim=new Switch(this);anim.setText("相册保存时投钱");anim.setChecked(animations);
        anim.setOnCheckedChangeListener((v,on)->{animations=on;getPreferences(0).edit().putBoolean("anim",on).apply();});
        add(content,skins,-1,50,0);add(content,anim,-1,50,0);
        if(photo==null){
            Switch crop=new Switch(this);crop.setText("兼容变焦 · 仅在变焦失效时开启");crop.setChecked(softwareZoom);
            crop.setOnCheckedChangeListener((v,on)->{
                softwareZoom=on;getPreferences(0).edit().putBoolean("softwareZoom",on).apply();
                hud.apply();hud.invalidate();
            });
            add(content,crop,-1,50,0);
        }
        TextView reset=txt("恢复初始调色",14,PINK);reset.setOnClickListener(v->{resetTone();d.dismiss();});add(content,reset,-1,44,0);
        add(content,txt("双指变焦   ·   轻触测光   ·   上下滑动调曝光\n长按快门换钱面   ·   按住半圆对比原图",12,MUTED),-1,58,0);
        add(content,txt(label.getText().toString(),12,MUTED),-1,28,0);
        try{
            android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
            add(content,txt("界园相机  "+info.versionName+"  ("+info.getLongVersionCode()+")",12,MUTED),-1,28,0);
        }catch(PackageManager.NameNotFoundException ignored){}
        d.show();
    }
    void icon(TextView v,String key,int size,int color){
        v.setCompoundDrawables(null,null,null,null);
        v.setCompoundDrawables(new CameraIcon(this,key,size,color),null,null,null);
        v.setPadding((v.getLayoutParams().width-dp(size))/2,0,0,0);
    }
    TextView action(LinearLayout l,String desc,String key,int size,int space,Runnable r){
        TextView v=txt("",13,PAPER);v.setContentDescription(desc);
        add(l,v,space,46,0);icon(v,key,size,PAPER);
        v.setOnClickListener(t->{if(!busy){r.run();if(v.isShown())pulse(v);}});
        return v;
    }
    void topState(){
        if(light==null||hud==null)return;
        light.setContentDescription(front?"自拍镜像":"补光");
        if(front)icon(light,"mirror",22,selfieMirror?JADE:PAPER);
        else icon(light,hud.torch?"torch":"flashoff",21,hud.torch?PINK:hud.flash?PAPER:0xff778086);
        icon(grid,"grid",20,hud.grid?JADE:PAPER);
        timerButton.setText("");
        if(delay==0)icon(timerButton,"timer",21,PAPER);
        else{timerButton.setCompoundDrawables(null,null,null,null);timerButton.setPadding(0,0,0,0);timerButton.setTextColor(JADE);timerButton.setText(delay+"s");}
    }
    LinearLayout header,deck,tools,root,top,shortcuts,rail;
    boolean compact;
    volatile int displayDegrees;
    final Runnable tick=new Runnable(){
        public void run(){
            if(!active)return;
            if(--hud.countdown<=0){hud.countdown=0;perform();}else hud.postDelayed(this,1000);
            hud.invalidate();
        }
    };
    static final int INK=0xff0b1013,JADE=0xff98f2da,PINK=0xffffa6c5,PAPER=0xfff6faf9,MUTED=0xffa0abad;
    Engine engine;
    SurfaceView view;
    TextView label,level,picture,film,compare,importPhoto,swap,clock;
    SeekBar slider;
    Shutter button;
    Uri photo;
    volatile RectF crop=CropEditor.full();
    boolean front,video,recording,busy,active;
    int sw,sh;
    long started;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout row(){
        LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER);return l;
    }
    TextView txt(String s,int size,int color){
        TextView v=new TextView(this);v.setTypeface(size>=18?song:Typeface.create("sans-serif-medium",Typeface.NORMAL));v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER);
        return v;
    }
    void add(LinearLayout p,View child,int w,int h,float weight){
        p.addView(child,new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h),weight));
    }
    GradientDrawable rounded(int fill,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));return d;
    }
    class Shutter extends View {
        Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        Shutter(){super(Main.this);pen.setTypeface(song);}
        protected void drawableStateChanged(){super.drawableStateChanged();invalidate();}
        protected void onDraw(Canvas c){
            float x=getWidth()/2f,y=getHeight()/2f;
            if(skin&&(!video||photo!=null)){
                pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(2));pen.setColor(busy?MUTED:PAPER);
                c.drawCircle(x,y,dp(36),pen);
                pen.setStyle(Paint.Style.FILL);pen.setColor(0xff172227);c.drawCircle(x,y,dp(32),pen);
                coins.draw(c,pen,coins.current,x,y,dp(isPressed()?27:33));return;
            }
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(2));pen.setColor(busy?MUTED:PAPER);
            c.drawCircle(x,y,dp(33),pen);pen.setStyle(Paint.Style.FILL);
            pen.setColor(video&&photo==null?0xfff16767:PAPER);
            if(recording)c.drawRoundRect(x-dp(13),y-dp(13),x+dp(13),y+dp(13),dp(3),dp(3),pen);
            else c.drawCircle(x,y,dp(27),pen);
            if(photo!=null){
                pen.setColor(INK);pen.setStrokeWidth(dp(2));c.drawLine(x-dp(10),y,x-dp(3),y+dp(7),pen);
                c.drawLine(x-dp(3),y+dp(7),x+dp(11),y-dp(8),pen);
            }
        }
    }
    public void onCreate(Bundle saved){
        super.onCreate(saved);
        song=getResources().getFont(getResources().getIdentifier("song","font",getPackageName()));
        black=getResources().getFont(getResources().getIdentifier("black","font",getPackageName()));
        SharedPreferences pref=getPreferences(0);
        // Image-file HALs can acknowledge a zoom request while returning full-frame pixels.
        softwareZoom=pref.getBoolean("softwareZoom","ranchu".equals(Build.HARDWARE)||"goldfish".equals(Build.HARDWARE));
        selfieMirror=pref.getBoolean("selfieMirror",true);backdrop=new Backdrop(this);
        skin=pref.getBoolean("skin",true);animations=pref.getBoolean("anim",true);coins=new Coins(this);
        for(int i=0;i<5;i++)tune[i]=pref.getFloat("color"+i,0);
        if(saved!=null){if(saved.containsKey("crop"))crop=saved.getParcelable("crop");parameter=saved.getInt("param");delay=saved.getInt("delay");photo=saved.getParcelable("photo");front=saved.getBoolean("front");video=saved.getBoolean("video");}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(INK);getWindow().setNavigationBarColor(INK);
        root=row();root.setBackgroundColor(INK);
        root.setOnApplyWindowInsetsListener((v,i)->{if(Build.VERSION.SDK_INT>=35)v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        header=column();top=row();add(header,top,-1,48,0);
        logo=new ImageView(this);
        logo.setBackground(rounded(0xff336469,20));logo.setClipToOutline(true);logo.setOnClickListener(v->settings());logo.setContentDescription("设置");
        add(top,logo,32,32,0);
        portraitTitle=txt("界 园",18,PAPER);portraitTitle.setTypeface(black);portraitTitle.setTextScaleX(1.18f);
        portraitTitle.setOnClickListener(v->settings());add(top,portraitTitle,63,46,0);add(top,new View(this),0,1,1);
        label=txt("镜头启动中",10,MUTED);
        shortcuts=row();
        int space=48;
        light=action(shortcuts,"补光","flashoff",21,space,()->{if(front){if(!recording)mirrorToggle();}else if(hud.flash){hud.torch=!hud.torch;hud.apply();topState();}else notice("当前镜头无补光灯");});
        timerButton=action(shortcuts,"定时","timer",21,space,()->{cancelTimer();delay=delay==0?3:delay==3?10:0;topState();});
        grid=action(shortcuts,"网格","grid",20,space,()->{hud.grid=!hud.grid;pref.edit().putBoolean("grid",hud.grid).apply();hud.invalidate();topState();});
        undoButton=action(shortcuts,"撤销","undo",22,space,()->rewind(false));
        redoButton=action(shortcuts,"重做","redo",22,space,()->rewind(true));
        compare=action(shortcuts,"按住对比原图","compare",21,space,()->{});
        compare.setOnTouchListener((v,e)->{
            boolean down=e.getActionMasked()==MotionEvent.ACTION_DOWN;
            if(down||e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
                compare.setPressed(down);icon(compare,"compare",21,down?JADE:PAPER);art.invalidate();hud.invalidate();
                if(engine!=null){engine.compare=down;engine.refresh();}
            }return true;
        });
        options=action(top,"设置","settings",22,space,this::settings);
        view=new SurfaceView(this);view.getHolder().addCallback(this);
        holder=new FrameLayout(this);hud=new GardenHud(this);art=new Composition(this);
        logo.setImageBitmap(Bitmap.createBitmap(art.bitmap("yi"),88,51,290,290));
        painting=new BattlePaint(this);effects=new BattlePanel(this);
        holder.addView(view);holder.addView(art);holder.addView(hud);add(root,holder,-1,0,1);
        if(saved!=null){
            if(saved.containsKey("battle"))battle.restore(saved.getString("battle"));hud.charm=battle.any();
            art.restore(saved.getString("composition","[0]"));cameraArt=saved.getString("cameraArt","[0]");cameraEffects=saved.getString("cameraEffects");
            if(saved.containsKey("redo"))redo.addAll(saved.getStringArrayList("redo"));
            java.util.ArrayList<String> edits=saved.getStringArrayList("history");if(edits!=null)history.addAll(edits);
        }
        deck=column();
        edits=row();edits.setBackground(rounded(0xee182129,20));
        for(String label:new String[]{"翻转","复制","置底","置顶","删除","完成"}){
            TextView t=txt(label,12,label.equals("删除")?PINK:label.equals("完成")?JADE:PAPER);
            t.setOnClickListener(v->art.command(label));add(edits,t,0,42,1);
        }
        FrameLayout.LayoutParams el=new FrameLayout.LayoutParams(-1,dp(42),Gravity.TOP);
        el.setMargins(dp(9),dp(5),dp(9),0);holder.addView(edits,el);
        tools=row();
        for(String name:new String[]{"调色","特效","裁切","贴纸","相框","组合"}){
            TextView tool=txt(name,14,JADE);tool.setOnClickListener(v->{
                if(busy)return;
                if(name.equals("调色"))choose();else if(name.equals("特效"))effects.show();else{effects.hide();if(name.equals("贴纸"))art.select();
                if(name.equals("裁切"))CropEditor.open(this);
                if(name.equals("相框"))art.frame();
                if(name.equals("组合"))art.presets();
                }
            });
            add(tools,tool,0,44,1);
        }
        add(deck,tools,-1,44,0);
        toneTabs=row();
        for(int i=0;i<6;i++){
            int j=i;TextView t=txt(names[i],13,PAPER);t.setOnClickListener(v->setParameter(j));add(toneTabs,t,0,35,1);
        }
        add(deck,toneTabs,-1,40,0);
        bar=row();bar.setPadding(dp(15),0,dp(15),0);
        picker=txt("滤镜",14,PAPER);picker.setOnClickListener(v->choose());add(bar,picker,59,44,0);
        slider=new SeekBar(this);slider.setContentDescription("滤镜强度");slider.setMax(1000);
        slider.setProgress(getPreferences(0).getInt("amount",1000));
        slider.setProgressTintList(ColorStateList.valueOf(JADE));slider.setThumbTintList(ColorStateList.valueOf(PINK));
        level=txt(Math.round(intensity()*100)+"%",13,PINK);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){if(photo!=null)mark();}
            public void onStopTrackingTouch(SeekBar s){persist();}
            public void onProgressChanged(SeekBar s,int p,boolean user){
                showNumber(p);if(!user)return;
                if(parameter==0)getPreferences(0).edit().putInt("amount",p).apply();
                else {float[] values=tune.clone();values[parameter-1]=p/500f-1;tune=values;}
                if(engine!=null){engine.amount=intensity();engine.refresh();}
            }
        });
        add(bar,slider,0,48,1);add(bar,level,48,48,0);
        add(deck,bar,-1,48,0);
        LinearLayout modes=row();modeRow=modes;
        picture=txt("拍照",15,PINK);film=txt("录像",15,MUTED);clock=txt("",15,PINK);
        level.setTypeface(black);clock.setTypeface(black);
        picture.setTypeface(black);film.setTypeface(black);
        picture.setOnClickListener(v->{if(!busy&&!recording){cancelTimer();video=false;update();pulse(picture);}});
        film.setOnClickListener(v->{if(!busy&&!recording){cancelTimer();video=true;update();pulse(film);}});
        fx=txt("特效",13,PAPER);fx.setOnClickListener(v->{if(!busy)effects.show();});
        fx.setCompoundDrawables(new CameraIcon(this,"effects",18,PINK),null,null,null);fx.setCompoundDrawablePadding(dp(4));
        add(modes,fx,57,44,0);
        stickers=txt("贴纸",13,PAPER);stickers.setOnClickListener(v->{if(!busy)art.select();});
        add(modes,stickers,45,44,0);
        add(modes,new View(this),0,0,1);
        add(modes,picture,51,42,0);add(modes,film,51,42,0);add(modes,clock,-2,42,0);
        add(modes,new View(this),0,0,1);
        adjust=txt("调色",13,PAPER);adjust.setOnClickListener(v->{if(!busy)choose();});add(modes,adjust,57,44,0);
        adjust.setCompoundDrawablePadding(dp(4));
        add(deck,modes,-1,44,0);
        actions=row();
        importPhoto=txt("",12,PAPER);importPhoto.setOnClickListener(v->{
            if(busy||recording)return;
            cancelTimer();Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
            try{startActivityForResult(pick,3);}catch(ActivityNotFoundException e){startActivityForResult(new Intent(Intent.ACTION_PICK,android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI),3);}
        });
        swap=txt("",15,PAPER);swap.setOnClickListener(v->{
            if(recording||busy)return;cancelTimer();
            if(photo!=null){leavePhoto();return;}
            if(!allowed(Manifest.permission.CAMERA)){requestPermissions(new String[]{Manifest.permission.CAMERA},1);return;}
            boolean target=!front;front=target;hud.selected=null;hud.torch=false;topState();
            Engine e=engine;if(e!=null)e.post(()->{e.front=target;e.lens=null;e.open(true);});
        });
        button=new Shutter();button.setOnClickListener(v->{v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);trigger();});button.setOnLongClickListener(v->{if(!busy&&!recording)coins.show(false);return true;});
        add(actions,new View(this),0,1,1);add(actions,importPhoto,52,55,0);
        add(actions,new View(this),0,1,1);add(actions,button,82,78,0);
        add(actions,new View(this),0,1,1);add(actions,swap,52,55,0);add(actions,new View(this),0,1,1);
        add(deck,actions,-1,90,0);
        arrange(getResources().getConfiguration());
        setContentView(root);setParameter(parameter);
        update();
        if(photo==null&&!allowed(Manifest.permission.CAMERA))requestPermissions(new String[]{Manifest.permission.CAMERA},1);
    }
    static void detach(View v){
        if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);
    }
    private void width(View v,int widthDp){
        ViewGroup.LayoutParams lp=v.getLayoutParams();lp.width=dp(widthDp);v.setLayoutParams(lp);
    }
    // Keep the SurfaceView, overlay stack and editor objects attached while moving the controls.
    private void arrange(Configuration config){
        wide=config.orientation==Configuration.ORIENTATION_LANDSCAPE;
        compact=wide&&config.screenHeightDp<314;
        detach(header);detach(deck);detach(shortcuts);
        if(rail!=null){root.removeView(rail);rail=null;}
        root.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        holder.setLayoutParams(new LinearLayout.LayoutParams(wide?0:-1,wide?-1:0,1));
        int pad=dp(wide?4:10);
        header.setPadding(pad,0,pad,0);
        int space=wide?48:Math.max(32,Math.min(48,(config.screenWidthDp-116)/5));
        for(int i=0;i<shortcuts.getChildCount();i++)width(shortcuts.getChildAt(i),space);
        width(options,space);
        if(wide&&!compact)add(header,shortcuts,-1,46,0);
        else top.addView(shortcuts,top.indexOfChild(options),new LinearLayout.LayoutParams(-2,dp(46)));
        if(wide){
            rail=column();add(root,rail,260,-1,0);
            add(rail,header,-1,compact?48:94,0);
            add(rail,new View(this),-1,0,1);add(rail,deck,-1,-2,0);
        }else{
            root.addView(header,0,new LinearLayout.LayoutParams(-1,dp(48)));
            add(root,deck,-1,-2,0);
        }
        width(fx,wide?53:57);width(stickers,wide?36:45);
        width(picture,wide?40:51);width(film,wide?40:51);width(adjust,wide?52:57);
        pad=dp(wide?2:9);modeRow.setPadding(pad,0,pad,0);
        pad=dp(wide?3:15);bar.setPadding(pad,0,pad,0);
        for(int i=0;i<toneTabs.getChildCount();i++)((TextView)toneTabs.getChildAt(i)).setTextSize(wide?11:13);
        actions.getLayoutParams().height=dp(wide?79:90);
        if(saveCopy!=null)width(saveCopy,wide?94:124);
    }
    private void readDisplay(){
        displayDegrees=getWindowManager().getDefaultDisplay().getRotation()*90;
    }
    private final DisplayManager.DisplayListener displayListener=new DisplayManager.DisplayListener(){
        public void onDisplayAdded(int id){}
        public void onDisplayRemoved(int id){}
        public void onDisplayChanged(int id){readDisplay();}
    };
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        readDisplay();
        arrange(config);
        hud.marker=0;
        hud.pick.cancel();
        update();
        root.requestApplyInsets();
    }
    void pulse(View v){
        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if(!animations||!ValueAnimator.areAnimatorsEnabled())return;
        v.setAlpha(.52f);v.setTranslationY(dp(5));
        v.animate().translationY(0).alpha(1).setDuration(175).start();
    }
    void update(){
        hud.reserve();
        boolean edit=photo!=null;slider.setEnabled(!busy);picker.setEnabled(!busy);options.setEnabled(!busy);tools.setEnabled(!busy);hud.invalidate();
        art.setVisibility(View.VISIBLE);tools.setVisibility(edit?View.VISIBLE:View.GONE);
        undoButton.setVisibility(tools.getVisibility());redoButton.setVisibility(tools.getVisibility());
        selection();
        deck.setBackground(skin?new GardenPanel(backdrop.image()):null);header.setBackground(skin?new GardenPanel(null):null);
        for(int i=0;i<deck.getChildCount();i++)deck.getChildAt(i).setEnabled(!busy);
        picture.setVisibility(edit||recording?View.GONE:View.VISIBLE);film.setVisibility(picture.getVisibility());
        topState();
        portraitTitle.setText(edit?"修 图":"界 园");logo.setVisibility(skin&&!compact?View.VISIBLE:View.GONE);portraitTitle.setVisibility(compact?View.GONE:View.VISIBLE);
        light.setVisibility(edit?View.GONE:View.VISIBLE);grid.setVisibility(light.getVisibility());timerButton.setVisibility(light.getVisibility());
        for(int i=0;i<tools.getChildCount();i++){
            TextView tool=(TextView)tools.getChildAt(i);tool.setTextSize(wide?11:13);
            tool.setTextColor(i==0&&tuning||i==1&&hud.charm||i==2&&!crop.equals(CropEditor.full())?JADE:PAPER);
        }
        int vis=tuning?View.VISIBLE:View.GONE;
        bar.setVisibility(vis);toneTabs.setVisibility(vis);
        modeRow.setVisibility(edit?View.GONE:View.VISIBLE);
        film.setTextColor(video?PINK:MUTED);picture.setTextColor(video?MUTED:PINK);
        film.setTypeface(video?black:Typeface.DEFAULT);picture.setTypeface(video?Typeface.DEFAULT:black);
        clock.setTextColor(PINK);
        if(!recording)clock.setText("");
        adjust.setCompoundDrawables(new CameraIcon(this,"tune",18,JADE),null,null,null);adjust.setTextColor(tuning?JADE:PAPER);
        historyState();
        fx.setTextColor(hud.charm?PINK:PAPER);
        stickers.setTextColor(art.live==null?PAPER:JADE);
        picker.setTextColor(MUTED);level.setTextColor(PAPER);
        importPhoto.setContentDescription("相册");icon(importPhoto,"album",27,PAPER);
        swap.setContentDescription(edit?"返回相机":allowed(Manifest.permission.CAMERA)?"切换镜头":"相机授权");
        icon(swap,edit?"back":"swap",28,PAPER);
        importPhoto.setVisibility(recording?View.INVISIBLE:View.VISIBLE);swap.setVisibility(importPhoto.getVisibility());
        button.setVisibility(edit?View.GONE:View.VISIBLE);
        if(edit){
            if(saveCopy==null){
                saveCopy=txt("保存副本",15,INK);saveCopy.setBackground(rounded(JADE,23));
                saveCopy.setOnClickListener(v->trigger());actions.addView(saveCopy,4,new LinearLayout.LayoutParams(dp(wide?94:124),dp(45)));
            }
            saveCopy.setText(busy?"保存中…":"保存副本");saveCopy.setVisibility(View.VISIBLE);
        }else if(saveCopy!=null)saveCopy.setVisibility(View.GONE);
        button.setContentDescription(edit?"保存副本":recording?"停止录像":video?"开始录像":"拍照");button.invalidate();
    }
    public boolean onKeyDown(int code,KeyEvent event){
        if((code==KeyEvent.KEYCODE_VOLUME_UP||code==KeyEvent.KEYCODE_VOLUME_DOWN)&&photo==null){
            if(event.getRepeatCount()==0)trigger();return true;
        }
        return super.onKeyDown(code,event);
    }
    void cancelTimer(){hud.removeCallbacks(tick);hud.countdown=0;hud.invalidate();}
    void trigger(){
        if(hud.countdown>0){cancelTimer();return;}
        if(delay>0&&!recording&&photo==null&&!video&&!busy){hud.countdown=delay;hud.invalidate();hud.postDelayed(tick,1000);return;}
        perform();
    }
    void perform(){
        Engine e=engine;if(busy||e==null)return;effects.hide();
        if(photo!=null&&battle.any()&&!e.charm.hasTarget()){
            effects.show();notice("轻点人脸定位，或长按画面手动标记");return;
        }
        if(video&&photo==null&&!recording&&!allowed(Manifest.permission.RECORD_AUDIO)&&!getPreferences(0).getBoolean("micAsked",false)){
            getPreferences(0).edit().putBoolean("micAsked",true).apply();requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},2);return;
        }
        art.deselect();busy=true;update();
        if(video&&photo==null&&!recording)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        if(!video&&photo==null&&animations){
            view.animate().alpha(.32f).setDuration(65).withEndAction(()->view.animate().alpha(1).setDuration(160)).start();
        }
        if(video&&photo==null)e.post(e::record);
        else if(photo!=null){
            hud.roll=0;
            Composition.RunnableOverlay layers=art.snapshot();e.post(()->e.export(layers));
        }else {Composition.RunnableOverlay layers=art.live;e.post(()->e.snap(layers));}
    }
    public void onRequestPermissionsResult(int id,String[] p,int[] results){
        super.onRequestPermissionsResult(id,p,results);update();
        if(id==1&&allowed(Manifest.permission.CAMERA))restart();
        if(id==2)button.postDelayed(()->{if(active&&!recording)trigger();},800);
    }
    boolean allowed(String p){return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    void leavePhoto(){
        effects.hide();stop();battle.clear();
        if(cameraEffects!=null)battle.restore(cameraEffects);
        hud.charm=battle.any();tuning=false;hud.roll=0;photo=null;crop=CropEditor.full();
        art.restore(cameraArt);history.clear();redo.clear();update();restart();
    }
    public void onBackPressed(){if(hud.roll!=0){hud.roll=0;hud.invalidate();return;}if(art.active!=null){art.deselect();return;}if(effects.shown()){effects.hide();return;}if(tuning){choose();return;}if(hud.countdown>0){cancelTimer();return;}if(busy)return;if(recording)trigger();else if(photo!=null)leavePhoto();else super.onBackPressed();}
    public void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req==6&&result==RESULT_OK&&data!=null&&data.getData()!=null)backdrop.pick(data.getData());
        if(req==5&&result==RESULT_OK&&data!=null&&data.getData()!=null)art.importSticker(data.getData());
        if(req==3&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            if(photo==null){cameraArt=art.pack();cameraEffects=battle.pack();}
            redo.clear();crop=CropEditor.full();effects.hide();tuning=false;hud.roll=0;hud.charm=false;art.restore("[0]");battle.clear();history.clear();photo=data.getData();update();restart();
        }
    }
    float intensity(){return getPreferences(0).getInt("amount",1000)/1000f;}
    void savedCopy(){runOnUiThread(()->{if(active&&photo!=null&&animations&&ValueAnimator.areAnimatorsEnabled())hud.toss();else notice("已保存至相册 · 界园");});}
    void ready(){runOnUiThread(()->{busy=false;update();if(!recording)unlock();});}
    void unlock(){
        if(!isFinishing()&&!isDestroyed()&&getRequestedOrientation()==android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED)
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER);
    }
    void info(String text){runOnUiThread(()->label.setText(text));}
    void notice(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_SHORT).show());}
    void recording(boolean state){runOnUiThread(()->{
        recording=state;if(!state)unlock();busy=false;update();started=SystemClock.elapsedRealtime();clock.removeCallbacks(timer);if(state)timer.run();
    });}
    final Runnable timer=new Runnable(){public void run(){
        if(!recording)return;long sec=(SystemClock.elapsedRealtime()-started)/1000;
        clock.setText(String.format(Locale.US,"●   %02d:%02d",sec/60,sec%60));clock.postDelayed(this,250);
    }};
    void start(){
        if(!active||engine!=null||sw<=0||!view.getHolder().getSurface().isValid())return;
        engine=new Engine(this,view.getHolder().getSurface());engine.screenW=sw;engine.screenH=sh;
    }
    void stop(){if(engine!=null){engine.close();engine=null;}}
    void restart(){stop();view.post(this::start);}
    public void surfaceCreated(SurfaceHolder h){}
    public void surfaceChanged(SurfaceHolder h,int f,int w,int height){
        readDisplay();sw=w;sh=height;start();
        Engine current=engine;
        if(current!=null){
            current.screenW=w;current.screenH=height;
            // Some EGL drivers retire the old back buffer only on the first swap after a resize.
            current.post(()->{if(current.album&&current.gotFrame){current.display();current.display();}});
        }
    }
    public void surfaceDestroyed(SurfaceHolder h){stop();sw=0;}
    protected void onResume(){
        super.onResume();readDisplay();
        getSystemService(DisplayManager.class).registerDisplayListener(displayListener,null);
        active=true;start();
    }
    protected void onPause(){
        getSystemService(DisplayManager.class).unregisterDisplayListener(displayListener);
        hud.removeCallbacks(tick);hud.countdown=0;hud.torch=false;persist();active=false;stop();super.onPause();
    }
    protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putStringArrayList("history",new java.util.ArrayList<>(history));b.putStringArrayList("redo",new java.util.ArrayList<>(redo));b.putString("cameraArt",cameraArt);b.putString("cameraEffects",cameraEffects);b.putString("battle",battle.pack());b.putBoolean("charm",hud.charm);b.putInt("param",parameter);b.putInt("delay",delay);b.putString("composition",art.pack());b.putParcelable("photo",photo);b.putParcelable("crop",crop);b.putBoolean("front",front);b.putBoolean("video",video);}
}
