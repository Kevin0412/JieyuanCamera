package cn.jieyuan.camera;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Shared local sticker catalogue. GridView recycles cells; no bitmap is part of the index. */
final class StickerShelf extends BaseAdapter {
    final Main m;
    final Composition art;
    final SharedPreferences prefs;
    final LinkedHashMap<String,String[]> index=new LinkedHashMap<>();
    final List<String> result=new ArrayList<>();
    final ArrayList<String> recent=new ArrayList<>();
    final Set<String> fav;
    String section;
    GridView grid;
    EditText query;
    LinearLayout tabs;
    AlertDialog dialog;
    TextView empty;
    StickerShelf(Composition a){
        art=a;m=a.m;prefs=m.getSharedPreferences("shelf",0);
        fav=new HashSet<>(prefs.getStringSet("stars",Collections.emptySet()));
        for(String k:prefs.getString("recent","").split(","))if(!k.isEmpty())recent.add(k);
        try(BufferedReader in=new BufferedReader(new InputStreamReader(m.getAssets().open("stickers.tsv"),"UTF-8"))){
            String line;while((line=in.readLine())!=null){String[] r=line.split("\t");index.put(r[0],r);}
        }catch(IOException ex){throw new IllegalStateException(ex);}
        int j=0;
        for(String k:m.fileList())if(k.startsWith("user_"))index.put(k,new String[]{k,"自定义 "+(++j),"我的"});
    }
    void show(){
        LinearLayout panel=m.column();panel.setPadding(m.dp(9),m.dp(4),m.dp(9),m.dp(5));
        dialog=m.bottom(panel);
        LinearLayout top=m.row();
        query=new EditText(m);query.setSingleLine(true);query.setTextSize(14);
        query.setHint("搜索贴纸 · "+index.size());query.setHintTextColor(Main.MUTED);
        query.setBackground(m.rounded(0xff242d32,12));query.setPadding(m.dp(12),0,m.dp(4),0);
        m.add(top,query,0,38,1);
        TextView add=m.txt("＋ 导入",14,Main.JADE);m.add(top,add,74,42,0);
        add.setOnClickListener(v->{dialog.dismiss();m.pickImage(5);});
        TextView close=m.txt("关闭",14,Main.PAPER);close.setOnClickListener(v->dialog.dismiss());m.add(top,close,52,42,0);
        m.add(panel,top,-1,48,0);
        HorizontalScrollView scroll=new HorizontalScrollView(m);scroll.setHorizontalScrollBarEnabled(false);tabs=m.row();scroll.addView(tabs);m.add(panel,scroll,-1,48,0);
        LinkedHashSet<String> sections=new LinkedHashSet<>(Arrays.asList("最近","收藏","龙泡泡","干员表情","敌人","通宝","藏品","干员","音律联觉","整合运动","兔兔","野趣拾光","表情","状态","我的"));
        for(String[] entry:index.values())sections.add(entry[2]);
        section=recent.isEmpty()?"龙泡泡":"最近";
        for(String s:sections){
            TextView t=m.txt(s,13,Main.PAPER);m.add(tabs,t,s.length()>2?72:56,38,0);
            t.setOnClickListener(v->{section=s;query.setText("");query.clearFocus();
                ((android.view.inputmethod.InputMethodManager)m.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(),0);filter();});
        }
        grid=new GridView(m);grid.setNumColumns(m.wide?7:4);grid.setAdapter(this);grid.setVerticalSpacing(m.dp(5));grid.setHorizontalSpacing(m.dp(5));
        FrameLayout wrapper=new FrameLayout(m);wrapper.addView(grid);
        empty=m.txt("",14,Main.MUTED);wrapper.addView(empty);grid.setEmptyView(empty);
        int height=m.getResources().getConfiguration().screenHeightDp;
        m.add(panel,wrapper,-1,Math.min(392,Math.round(height*(m.wide?.42f:.465f))),1);
        LinearLayout row=m.row();
        for(String s:new String[]{"相框","组合","清空贴纸"}){
            TextView item=m.txt(s,13,s.startsWith("清")?Main.PINK:Main.JADE);
            item.setOnClickListener(v->{dialog.dismiss();if(s.equals("相框"))art.frame();else if(s.equals("组合"))art.presets();else art.clearStickers();});
            m.add(row,item,0,44,1);
        }
        m.add(row,m.txt("长按收藏",11,Main.MUTED),0,44,1);m.add(panel,row,-1,44,0);
        grid.setOnItemClickListener((parent,view,pos,id)->{
            String key=result.get(pos);recent.remove(key);recent.add(0,key);
            if(recent.size()>32)recent.remove(32);
            prefs.edit().putString("recent",TextUtils.join(",",recent)).apply();
            dialog.dismiss();art.add(key);
        });
        grid.setOnItemLongClickListener((parent,view,pos,id)->{
            String k=result.get(pos);boolean on=fav.add(k);if(!on)fav.remove(k);
            prefs.edit().putStringSet("stars",new HashSet<>(fav)).apply();
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if(section.equals("收藏"))filter();else notifyDataSetChanged();
            m.notice(on?"已收藏":"已取消收藏");return true;
        });
        query.addTextChangedListener(new TextWatcher(){
            public void onTextChanged(CharSequence s,int start,int before,int count){filter();}
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable e){}
        });
        filter();dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
        // A floating bottom dialog can pan over the query on small keyboards.
        View root=dialog.getWindow().getDecorView();
        Rect visible=new Rect();
        root.getViewTreeObserver().addOnGlobalLayoutListener(()->{
            root.getWindowVisibleDisplayFrame(visible);
            int screen=m.getResources().getConfiguration().screenHeightDp;
            int columns=m.wide?7:4;
            if(grid.getNumColumns()!=columns)grid.setNumColumns(columns);
            int maxGrid=m.dp(Math.min(392,Math.round(screen*(m.wide?.42f:.465f))));
            boolean keyboard=visible.height()<m.dp(screen*.8f);
            row.setVisibility(keyboard?View.GONE:View.VISIBLE);
            scroll.setVisibility(keyboard?View.GONE:View.VISIBLE);
            int desired=keyboard?Math.min(maxGrid,Math.max(m.dp(54),visible.height()-m.dp(95))):maxGrid;
            ViewGroup.LayoutParams lp=wrapper.getLayoutParams();
            if(lp.height!=desired){lp.height=desired;wrapper.setLayoutParams(lp);}
        });
    }
    void filter(){
        result.clear();String q=query.getText().toString().trim().toLowerCase(Locale.ROOT);
        boolean search=!q.isEmpty();
        for(int i=0;i<tabs.getChildCount();i++){
            TextView t=(TextView)tabs.getChildAt(i);m.tab(t,!search&&section.contentEquals(t.getText()));
        }
        for(String k:!search&&section.equals("最近")?recent:index.keySet()){
            String[] a=index.get(k);if(a==null)continue;
            String extra=k.startsWith("rogue_5_copper")?m.coins.type(k):"";
            if(search? (a[1]+a[2]+extra+k).toLowerCase(Locale.ROOT).contains(q):
                section.equals("最近")||section.equals("收藏")&&fav.contains(k)||section.equals(a[2]))result.add(k);
        }
        empty.setText(search?"没有找到匹配的贴纸":section.equals("收藏")?"长按贴纸加入收藏":section.equals("我的")?"点右上角导入图片":"使用过的贴纸会出现在这里");
        notifyDataSetChanged();grid.setSelection(0);
    }
    public int getCount(){return result.size();}
    public Object getItem(int i){return result.get(i);}
    public long getItemId(int i){return i;}
    public View getView(int i,View reuse,ViewGroup parent){
        LinearLayout cell=(LinearLayout)reuse;
        if(cell==null){
            cell=m.column();cell.setGravity(Gravity.CENTER);cell.setBackground(m.rounded(0xff222b31,10));
            ImageView image=new ImageView(m);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int d=m.dp(4);image.setPadding(d,d,d,d);m.add(cell,image,-1,62,0);
            TextView label=m.txt("",11,Main.PAPER);label.setSingleLine();label.setEllipsize(TextUtils.TruncateAt.END);m.add(cell,label,-1,23,0);
        }
        String k=result.get(i);String title=index.get(k)[1];
        ((ImageView)cell.getChildAt(0)).setImageBitmap(art.bitmap(k));
        TextView caption=(TextView)cell.getChildAt(1);caption.setText((fav.contains(k)?"★ ":"")+title);
        caption.setTextColor(fav.contains(k)?Main.PINK:Main.PAPER);cell.setContentDescription(title);
        return cell;
    }
}
