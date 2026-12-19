package cn.jieyuan.camera;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;

final class Bestiary {
    static final String[] tiers={"普通","精英","领袖"};
    static final int[] colors={0xff60f8d1,0xffff96ce,0xffff794b};
    static final String[][] entries={
        {"2101便符","2102皮书生","2103平剑客","2104靳天师","2122梁"},
        {"2125小八界","2105似兽","2106怪葫芦","2129怨骸","2130敛傲","2131愠怒"},
        {"2118易","2119“岁”","2120“望”","2107坎某人","2108夕娥","2109双月共主","2114玉双剑","2112枣大刀",
         "2110炭长矛","2115昭烈君","2113文衡君","2111桓君","2116师祖","2117太公","2123后兽","2124矩兽","2128身形","2126朔壳","2127妄躯"}
    };
    static void show(Main m,Composition art){
        LinearLayout box=m.row();box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(new GardenPanel(null));
        LinearLayout tabs=m.row();m.add(box,tabs,-1,52,0);
        ScrollView scroll=new ScrollView(m);m.add(box,scroll,-1,-2,0);
        AlertDialog dlg=new AlertDialog.Builder(m).setTitle("界园敌人图鉴").setView(box).create();
        int size=Math.min(m.dp(96),(m.getResources().getDisplayMetrics().widthPixels-m.dp(80))/3);
        for(int i=0;i<3;i++){
            int n=i;
            TextView tab=m.txt(tiers[n]+"  "+entries[n].length,14,colors[n]);m.add(tabs,tab,0,48,1);
            tab.setOnClickListener(view->{
                if(dlg.isShowing())m.pulse(tab);
                for(int j=0;j<3;j++)tabs.getChildAt(j).setBackground(j==n?new Node(Main.INK,true):null);
                scroll.removeAllViews();
                GridLayout grid=new GridLayout(m);grid.setColumnCount(3);
                for(String s:entries[n]){
                    String id="foe"+s.substring(0,4),title=s.substring(4);
                    LinearLayout cell=m.row();cell.setOrientation(LinearLayout.VERTICAL);
                    ImageView v=new ImageView(m);v.setImageBitmap(art.bitmap(id));v.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    cell.addView(v,size,size*3/4);
                    m.add(cell,m.txt(title,13,Main.PAPER),-1,26,0);
                    cell.setOnClickListener(t->{art.add(id);dlg.dismiss();});
                    grid.addView(cell,size,size*3/4+m.dp(40));
                }
                LinearLayout wrapper=m.row();wrapper.addView(grid);scroll.addView(wrapper);scroll.scrollTo(0,0);
            });
        }
        tabs.getChildAt(1).performClick();dlg.show();
    }
}
