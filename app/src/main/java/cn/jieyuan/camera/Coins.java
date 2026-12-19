package cn.jieyuan.camera;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Stable resource keys are shared between the shutter, photo stickers and the save receipt. */
final class Coins {
    final Main m;
    static final String STANDARD="rogue_5_copper_b_01";
    static final String[] legacy={"rogue_5_copper_e_04",STANDARD,"rogue_5_copper_f_16"};
    final HashMap<String,String> poems=new HashMap<>();
    final LinkedHashMap<String,String> titles=new LinkedHashMap<>();
    String current;
    Coins(Main main){
        m=main;
        try(BufferedReader r=new BufferedReader(new InputStreamReader(m.getAssets().open("cash.tsv"),"UTF-8"))){
            String s;
            while((s=r.readLine())!=null){String[] cols=s.split("\t");titles.put(cols[0],cols[1]);}
        }catch(IOException e){throw new IllegalStateException(e);}
        try(BufferedReader r=new BufferedReader(new InputStreamReader(m.getAssets().open("poems.tsv"),"UTF-8"))){
            String s;while((s=r.readLine())!=null){String[] cols=s.split("\t");poems.put(cols[0],cols[1]);}
        }catch(IOException e){throw new IllegalStateException(e);}
        current=m.getPreferences(0).getString("shutterCoin",STANDARD);
        if(!titles.containsKey(current))current=STANDARD;
    }
    String name(String id){String n=titles.get(id);return n.contains("-")?n.substring(2):n;}
    String type(String id){String n=titles.get(id);return n.contains("-")?n.substring(0,1)+"钱":"通宝";}
    void draw(Canvas c,Paint p,String id,float x,float y,float r){
        Bitmap b=m.art.bitmap(id);
        float unit=2*r/Math.max(b.getWidth(),b.getHeight());
        float a=b.getWidth()*unit/2,d=b.getHeight()*unit/2;
        p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);p.setFilterBitmap(true);
        c.drawBitmap(b,null,new RectF(x-a,y-d,x+a,y+d),p);
    }
    Bitmap mark(String type){
        String key=type.equals("花钱")?"hua":type.equals("厉钱")?"li":"heng";
        Bitmap src=m.art.bitmap("mark_"+key);
        Bitmap b=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);
        Path path=new Path();path.moveTo(22,1);path.lineTo(50,1);path.lineTo(71,22);path.lineTo(71,50);
        path.lineTo(50,71);path.lineTo(22,71);path.lineTo(1,50);path.lineTo(1,22);path.close();
        c.clipPath(path);c.drawBitmap(src,null,new Rect(0,0,72,72),new Paint(3));return b;
    }
    String[] result(){
        List<String> pool=new ArrayList<>(titles.keySet());
        pool.remove(current);Collections.shuffle(pool);
        return new String[]{pool.get(0),current,pool.get(1)};
    }
    void show(boolean sticker){
        LinearLayout box=m.column();
        box.setPadding(m.dp(12),m.dp(8),m.dp(12),m.dp(8));
        AlertDialog dialog=m.bottom(box);
        LinearLayout head=m.row();
        TextView title=m.txt(sticker?"通宝贴纸":"快门钱面",18,Main.PAPER);title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        title.setPadding(m.dp(8),0,0,0);m.add(head,title,0,44,1);
        TextView close=m.txt("完成",14,Main.JADE);close.setOnClickListener(v->dialog.dismiss());m.add(head,close,60,44,0);m.add(box,head,-1,44,0);
        LinearLayout tabs=m.row();m.add(box,tabs,-1,46,0);
        ScrollView scroll=new ScrollView(m);scroll.setVerticalScrollBarEnabled(false);
        int rowsHeight=Math.round(m.getResources().getConfiguration().screenHeightDp*.51f);
        m.add(box,scroll,-1,rowsHeight,0);
        String[] types={"全部","花钱","衡钱","厉钱"};
        for(int i=0;i<4;i++){
            int n=i;TextView tab=m.txt(types[i],14,Main.PAPER);m.add(tabs,tab,0,44,1);
            if(i>0){
                android.graphics.drawable.BitmapDrawable icon=new android.graphics.drawable.BitmapDrawable(m.getResources(),mark(types[i]));
                icon.setBounds(0,0,m.dp(18),m.dp(18));tab.setCompoundDrawables(icon,null,null,null);
                tab.setPadding(m.dp(7),0,m.dp(5),0);
            }
            tab.setOnClickListener(v->{
                for(int j=0;j<tabs.getChildCount();j++)m.tab((TextView)tabs.getChildAt(j),j==n);
                scroll.removeAllViews();
                LinearLayout grid=m.column(),line=null;int count=0;
                List<String> order=new ArrayList<>(titles.keySet());
                if(n==0){order.remove(current);order.add(0,current);}
                for(String key:order){
                    if(n!=0&&!type(key).equals(types[n]))continue;
                    if(count++%4==0){line=m.row();m.add(grid,line,-1,92,0);}
                    LinearLayout cell=m.column();cell.setGravity(Gravity.CENTER);
                    boolean chosen=!sticker&&key.equals(current);
                    if(chosen)cell.setBackground(m.rounded(0x2556efce,12));
                    ImageView im=new ImageView(m);im.setImageBitmap(m.art.bitmap(key));im.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    m.add(cell,im,-1,55,0);
                    TextView caption=m.txt(name(key),12,chosen?Main.JADE:Main.PAPER);
                    m.add(cell,caption,-1,24,0);m.add(line,cell,0,90,1);
                    cell.setOnClickListener(t->{
                        if(sticker)m.art.add(key);
                        else{
                            current=key;m.skin=true;
                            m.getPreferences(0).edit().putString("shutterCoin",current).putBoolean("skin",true).apply();
                            m.update();m.button.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        }
                        dialog.dismiss();
                    });
                }
                while(count++%4!=0)m.add(line,new View(m),0,90,1);
                scroll.addView(grid);scroll.scrollTo(0,0);
            });
        }
        tabs.getChildAt(0).performClick();dialog.show();
    }
}
