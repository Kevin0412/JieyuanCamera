package cn.jieyuan.camera;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Non-modal effects filmstrip. The camera shutter stays available. */
final class BattlePanel {
    final Main m;
    final Battle battle;
    final SharedPreferences presets;
    LinearLayout panel,thumbs;
    TextView subject,settings,hint,reset;
    final Bitmap[] previews=new Bitmap[Battle.names.length];
    int section;
    final String[] sections={"人物","状态条","元素"};
    final int[][] ids={{0,16,1,3,2,4,17,18,19,20,21},{5,6,7,8,9,10},{11,12,13,14,15}};
    BattlePanel(Main main){m=main;battle=m.battle;presets=m.getSharedPreferences("battlePresets",0);for(int i=0;i<previews.length;i++)previews[i]=m.painting.thumb(i);}
    boolean shown(){return panel!=null;}
    void show(){
        if(shown()){hide();return;}
        m.cancelTimer();m.art.deselect();m.tuning=false;
        if(!m.hud.charm)m.hud.setCharm(true);
        panel=m.column();panel.setClickable(true);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xf21b2228,Main.INK});
        float r=m.dp(17);bg.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});panel.setBackground(bg);
        LinearLayout head=m.row();head.setPadding(m.dp(7),0,m.dp(7),0);
        subject=m.txt("",13,Main.JADE);subject.setOnClickListener(v->pickFace());m.add(head,subject,0,42,1);
        for(int i=0;i<sections.length;i++){
            int k=i;TextView t=m.txt(sections[i],13,Main.PAPER);
            t.setOnClickListener(v->{section=k;((HorizontalScrollView)thumbs.getParent()).scrollTo(0,0);render();});m.add(head,t,0,42,1);
        }
        TextView close=m.txt("完成",13,Main.JADE);close.setOnClickListener(v->hide());m.add(head,close,0,42,1);
        m.add(panel,head,-1,42,0);
        HorizontalScrollView row=new HorizontalScrollView(m);row.setHorizontalScrollBarEnabled(false);
        thumbs=m.row();row.addView(thumbs);m.add(panel,row,-1,82,0);
        LinearLayout foot=m.row();
        TextView clear=m.txt("全部清除",13,Main.PINK);clear.setOnClickListener(v->off());m.add(foot,clear,0,42,1);
        settings=m.txt("",13,Main.JADE);settings.setOnClickListener(v->edit());m.add(foot,settings,0,42,1);
        TextView library=m.txt("我的组合",13,Main.PAPER);library.setOnClickListener(v->library());m.add(foot,library,0,42,1);
        LinearLayout help=m.row();
        hint=m.txt("",12,Main.MUTED);m.add(help,hint,0,34,1);
        reset=m.txt("恢复自动",12,Main.JADE);
        reset.setOnClickListener(v->m.hud.pick.reset());m.add(help,reset,79,34,0);
        m.add(panel,help,-1,34,0);
        m.add(panel,foot,-1,42,0);
        m.holder.addView(panel,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        inset(200);render();m.update();
        if(m.animations&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            panel.setTranslationY(m.dp(42));panel.setAlpha(.25f);panel.animate().alpha(1).translationY(0).setDuration(180).start();
        }
    }
    // Keep the camera buffer stable. Only the preview viewport and UI make room for the drawer.
    void inset(int amount){
        m.previewInset=m.dp(amount);
        for(View v:new View[]{m.art,m.hud}){
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)v.getLayoutParams();
            lp.bottomMargin=m.previewInset;v.setLayoutParams(lp);
        }
        refresh();
    }
    void mark(){if(m.photo!=null)m.mark();}
    void hide(){
        if(!shown())return;
        m.holder.removeView(panel);panel=null;m.hud.pick.cancel();inset(0);
        if(!battle.any()&&m.hud.charm)m.hud.setCharm(false);
        m.update();
    }
    void off(){if(battle.any()||battle.pinned())mark();battle.clear();m.hud.setCharm(false);hide();m.update();}
    void refresh(){if(m.engine!=null)m.engine.refresh();m.hud.invalidate();}
    void updateHint(){
        boolean fixed=battle.actors[battle.selected].fixed();
        reset.setVisibility(fixed?View.VISIBLE:View.GONE);
        hint.setText(fixed?"已固定 · 拖框移动，拖圆点缩放":"轻点人脸选人 · 长按画面手动标记");
    }
    void render(){
        if(!shown())return;
        Battle.Actor a=battle.actors[battle.selected];
        updateHint();
        subject.setText("人像 "+(battle.selected+1)+" ▾");
        LinearLayout head=(LinearLayout)panel.getChildAt(0);
        for(int j=0;j<3;j++){
            TextView v=(TextView)head.getChildAt(j+1);v.setTextColor(j==section?Main.PAPER:Main.MUTED);v.setTypeface(j==section?m.black:Typeface.DEFAULT);
        }
        thumbs.removeAllViews();
        for(int i:ids[section]){

            LinearLayout item=m.column();
            ImageView photo=new ImageView(m);if(i==Battle.AMMO||i==Battle.CHARGE){
                Battle.Actor icon=new Battle.Actor();
                icon.magazine(a.capacity);icon.rounds=a.rounds;icon.charges=Math.max(1,a.charges);
                photo.setImageBitmap(m.painting.thumb(i,icon));
            }else photo.setImageBitmap(previews[i]);
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            photo.setPadding(m.dp(4),m.dp(4),m.dp(4),m.dp(4));
            GradientDrawable tile=m.rounded(a.has(i)?0xff21403f:0xff2a323b,13);
            if(a.has(i))tile.setStroke(m.dp(1.6f),Main.JADE);
            photo.setBackground(tile);m.add(item,photo,52,52,0);
            TextView caption=m.txt(Battle.names[i],12,a.has(i)?Main.JADE:Main.PAPER);m.add(item,caption,-1,24,0);
            item.setOnClickListener(v->{mark();synchronized(battle){a.toggle(i);}render();v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);});
            item.setOnLongClickListener(v->{synchronized(battle){if(!a.has(i)){mark();a.toggle(i);}a.focus=i;}render();edit();return true;});
            m.add(thumbs,item,68,80,0);
        }
        settings.setEnabled(a.mask!=0);
        settings.setText(a.mask==0?"可叠加":Battle.names[a.focus]+" · 调整");settings.setTextColor(a.mask==0?Main.MUTED:Main.JADE);
        refresh();
    }
    void pickFace(){
        LinearLayout box=m.column();box.setPadding(m.dp(17),m.dp(12),m.dp(17),m.dp(12));
        ScrollView scroll=new ScrollView(m);scroll.addView(box);
        AlertDialog d=m.bottom(scroll);
        m.add(box,m.txt("选择人物",18,Main.PAPER),-1,38,0);
        m.add(box,m.txt("轻点画面选人，长按手动标记",12,Main.MUTED),-1,28,0);
        Charm.Anchor[] seen=m.engine==null?new Charm.Anchor[Battle.COUNT]:m.engine.charm.faces;
        for(int i=0;i<Battle.COUNT;i++){
            int k=i;int n=Integer.bitCount(battle.actors[i].mask);
            if(i>=4&&seen[i]==null&&!battle.actors[i].fixed()&&n==0&&i!=battle.selected)continue;
            TextView v=m.txt("人像 "+(i+1)+"    "+(battle.actors[i].fixed()?"已固定":seen[i]==null?"未入镜":"已定位")+"    "+n+" 个特效",14,Main.PAPER);
            m.tab(v,i==battle.selected);m.add(box,v,-1,46,0);v.setOnClickListener(t->{m.hud.pick.cancel();battle.selected=k;d.dismiss();render();});
        }
        d.show();
    }
    void control(LinearLayout box,String title,int value,java.util.function.IntConsumer set){
        LinearLayout r=m.row();m.add(r,m.txt(title,13,Main.PAPER),65,42,0);
        SeekBar b=new SeekBar(m);b.setContentDescription(title);b.setMax(100);b.setProgress(value);m.add(r,b,0,42,1);
        b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int x,boolean user){if(user){synchronized(battle){set.accept(x);}refresh();}}
            public void onStartTrackingTouch(SeekBar s){mark();}
            public void onStopTrackingTouch(SeekBar s){}
        });m.add(box,r,-1,42,0);
    }
    // The two discrete sliders share the limit. Shrinking it clamps both values in one undo step.
    void counts(LinearLayout box,Battle.Actor a,boolean ammo){
        SeekBar[] sliders={new SeekBar(m),new SeekBar(m)};
        TextView[] values={m.txt("",14,Main.JADE),m.txt("",14,Main.JADE)};
        Runnable sync=()->{
            int total=ammo?a.capacity:a.chargeLimit,now=ammo?a.rounds:a.charges;
            sliders[0].setProgress(total-1);sliders[1].setMax(total);sliders[1].setProgress(now);
            values[0].setText(""+total);values[1].setText(""+now);
        };
        for(int n=0;n<2;n++){
            int index=n;
            LinearLayout row=m.row();
            String title=ammo?(n==0?"弹匣容量":"剩余弹药"):(n==0?"充能上限":"当前次数");
            m.add(row,m.txt(title,13,Main.PAPER),65,42,0);
            SeekBar bar=sliders[n];bar.setContentDescription(title);
            if(n==0)bar.setMax((ammo?Battle.MAX_AMMO:Battle.MAX_CHARGES)-1);
            m.add(row,bar,0,42,1);m.add(row,values[n],34,42,0);m.add(box,row,-1,42,0);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar s,int value,boolean user){
                    if(!user)return;
                    synchronized(battle){
                        if(index==0){if(ammo)a.magazine(value+1);else a.limit(value+1);}
                        else if(ammo)a.rounds=value;else a.charges=value;
                        a.clock=0;sync.run();
                    }
                    refresh();
                }
                public void onStartTrackingTouch(SeekBar s){mark();}
                public void onStopTrackingTouch(SeekBar s){}
            });
        }
        sync.run();
    }
    void edit(){
        Battle.Actor a=battle.actors[battle.selected];int k=a.focus;
        LinearLayout box=m.column();box.setPadding(m.dp(15),m.dp(6),m.dp(15),m.dp(8));
        ScrollView scroll=new ScrollView(m);scroll.addView(box);AlertDialog d=m.bottom(scroll);
        LinearLayout title=m.row();
        TextView t=m.txt("人像 "+(battle.selected+1)+"   /   "+Battle.names[k],16,Main.PAPER);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        m.add(title,t,0,44,1);TextView done=m.txt("完成",14,Main.JADE);done.setOnClickListener(v->d.dismiss());m.add(title,done,52,44,0);m.add(box,title,-1,44,0);
        if(k==Battle.AMMO||k==Battle.CHARGE)counts(box,a,k==Battle.AMMO);
        int g=Battle.group(k);
        if(Battle.lower(k)||Battle.above(k))
            m.add(box,m.txt(Battle.lower(k)?"生命、技力、弹药和损伤环一起调整":"头顶图标一起调整",12,Main.MUTED),-1,32,0);
        control(box,"大小",Math.round((a.size[g]-.5f)*100),n->a.size[g]=.5f+.01f*n);
        control(box,"上下",Math.round(a.height[g]/2+50),n->a.height[g]=2*n-100);
        control(box,"不透明度",Math.round(a.alpha[k]*100),n->a.alpha[k]=n/100f);
        if(k>=Battle.ELEMENT&&k<Battle.DRAGON)control(box,"损伤",Math.round(a.loss*100),n->a.loss=n/100f);
        if(k==Battle.SP&&a.has(Battle.READY))
            m.add(box,m.txt("技能就绪时技力已满，取消就绪可调进度",12,Main.MUTED),-1,38,0);
        else if(k==Battle.SP&&a.has(Battle.CHARGE)&&a.charges==a.chargeLimit)
            m.add(box,m.txt("已满充能，降低充能次数可调技力进度",12,Main.MUTED),-1,38,0);
        else if(k==Battle.HP||k==Battle.SP)control(box,k==Battle.SP&&a.has(Battle.STOP)?"剩余时间":"进度",Math.round((k==Battle.HP?a.hp:a.sp)*100),n->{if(k==Battle.HP)a.hp=n/100f;else{a.sp=n/100f;a.clock=0;}});
        if(m.photo==null&&((a.has(Battle.SP)&&!a.has(Battle.READY))||a.has(Battle.CHARGE)||a.has(Battle.AMMO))){
            Switch motion=new Switch(m);motion.setText("循环演示技能状态");motion.setChecked(a.dynamic);
            motion.setOnCheckedChangeListener((v,b)->{synchronized(battle){a.dynamic=b;a.clock=0;}});m.add(box,motion,-1,46,0);
        }
        d.setOnDismissListener(ignored->render());d.getWindow().setDimAmount(.04f);d.show();
    }
    void library(){
        ArrayList<String> names=new ArrayList<>(presets.getAll().keySet());Collections.sort(names);names.add(0,"＋ 保存当前特效组合");
        new AlertDialog.Builder(m).setTitle("特效组合").setItems(names.toArray(new String[0]),(d,i)->{
            if(i==0){
                EditText input=new EditText(m);input.setSingleLine();input.setHint("组合名称");
                new AlertDialog.Builder(m).setTitle("保存特效组合").setView(input).setPositiveButton("保存",(a,b)->{
                    String name=input.getText().toString().trim();String key=name.isEmpty()?"组合 "+names.size():name;
                    Runnable save=()->{presets.edit().putString(key,battle.pack(false)).apply();m.notice("已保存 · "+key);};
                    if(presets.contains(key))new AlertDialog.Builder(m).setMessage("覆盖同名组合？").setPositiveButton("覆盖",(x,y)->save.run()).setNegativeButton("取消",null).show();
                    else save.run();
                }).setNegativeButton("取消",null).show();
            }else{
                String key=names.get(i);
                new AlertDialog.Builder(m).setTitle(key).setPositiveButton("套用",(x,y)->{
                    try{mark();m.hud.pick.cancel();synchronized(battle){
                        Battle.Actor[] old=battle.actors;
                        battle.restore(presets.getString(key,""));
                        for(int j=0;j<old.length;j++){
                            Battle.Actor a=battle.actors[j];a.px=old[j].px;a.py=old[j].py;a.pw=old[j].pw;
                        }
                    }render();}catch(Exception e){m.notice("组合无法载入");}
                }).setNeutralButton("删除",(x,y)->new AlertDialog.Builder(m).setMessage("确认删除该组合？").setPositiveButton("删除",(u,v)->presets.edit().remove(key).apply()).setNegativeButton("取消",null).show()).setNegativeButton("取消",null).show();
            }
        }).show();
    }
}
