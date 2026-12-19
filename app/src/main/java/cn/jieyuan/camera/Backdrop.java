package cn.jieyuan.camera;

import android.app.AlertDialog;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;

final class Backdrop {
    final Main m;
    static final String[] keys={"4","1","2","3","5","6","7","8","sky_1","sky_2"};
    static final String[] titles={"汝吾门","洪陆楼","山水阁","云瓦亭","见字祠","始末陵","明灭顶","来去处","是非境","今昔境"};
    String key;
    Bitmap selected;
    Backdrop(Main m){this.m=m;key=m.getPreferences(0).getString("backdrop","4");}
    Bitmap image(){
        if(selected==null&&key.equals("custom"))selected=BitmapFactory.decodeFile(new File(m.getFilesDir(),"panel.jpg").getPath());
        if(selected==null)selected=m.art.bitmap("bg_zone_"+(key.equals("custom")?"4":key));
        return selected;
    }
    void set(String id){
        key=id;selected=null;m.skin=true;
        m.getPreferences(0).edit().putString("backdrop",key).putBoolean("skin",true).apply();m.update();
    }
    void pick(Uri uri){
        android.util.AtomicFile file=new android.util.AtomicFile(new File(m.getFilesDir(),"panel.jpg"));
        FileOutputStream out=null;
        try{
            Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(m.getContentResolver(),uri),(d,i,s)->{
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int n=Math.max(i.getSize().getWidth(),i.getSize().getHeight());d.setTargetSampleSize(Math.max(1,(n+1599)/1600));
            });
            out=file.startWrite();if(!b.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException();
            file.finishWrite(out);out=null;set("custom");
        }catch(Exception|OutOfMemoryError ex){if(out!=null)file.failWrite(out);m.notice("背景未能载入");}
    }
    void show(){
        LinearLayout col=m.column();col.setPadding(m.dp(13),m.dp(6),m.dp(13),m.dp(8));
        AlertDialog d=m.bottom(col);
        LinearLayout h=m.row();m.add(h,m.txt("拍照页背景",17,Main.PAPER),0,48,1);
        TextView add=m.txt("从相册选择",13,Main.JADE);add.setOnClickListener(v->{d.dismiss();m.pickImage(6);});m.add(h,add,110,48,0);m.add(col,h,-1,48,0);
        ScrollView scroll=new ScrollView(m);LinearLayout list=m.column();scroll.addView(list);LinearLayout row=null;
        int total=keys.length+(new File(m.getFilesDir(),"panel.jpg").isFile()?1:0);
        for(int i=0;i<total;i++){
            if(i%2==0){row=m.row();m.add(list,row,-1,104,0);}
            boolean custom=i==keys.length;
            String id=custom?"custom":keys[i];
            LinearLayout item=m.column();int pad=m.dp(5);item.setPadding(pad,pad,pad,pad);
            ImageView v=new ImageView(m);v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if(custom)v.setImageBitmap(BitmapFactory.decodeFile(new File(m.getFilesDir(),"panel.jpg").getPath()));
            else {BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=4;
                v.setImageBitmap(BitmapFactory.decodeResource(m.getResources(),m.getResources().getIdentifier("bg_zone_"+id,"drawable",m.getPackageName()),opts));}
            m.add(item,v,-1,68,0);
            m.add(item,m.txt((key.equals(id)?"✓  ":"")+(custom?"我的背景":titles[i]),13,key.equals(id)?Main.JADE:Main.PAPER),-1,25,0);
            item.setOnClickListener(t->{set(id);d.dismiss();});m.add(row,item,0,104,1);
        }
        m.add(col,scroll,-1,Math.round(m.getResources().getConfiguration().screenHeightDp*.52f),0);
        m.add(col,m.txt("仅显示在操作区，不写入照片和录像",12,Main.MUTED),-1,38,0);d.show();
    }
}
