package cn.jieyuan.camera;

import org.json.JSONArray;
import static cn.jieyuan.camera.Battle.*;

/** Run with Android app_process to use the real Android JSON implementation. */
public class PortraitCheck {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Battle b=new Battle();
        JSONArray old=new JSONArray();
        for(int i=0;i<4;i++){
            Actor a=new Actor();a.toggle(HP);a.hp=.1f*i;
            old.put(a.pack());
        }
        b.restore(old.toString());
        check(b.actors[3].hp==.3f&&b.actors[4].mask==0);
        for(int i=0;i<COUNT;i++){
            Actor a=b.actors[i];
            a.px=i/32f;a.py=.45f;a.pw=.08f;a.toggle(SP);
        }
        String edit=b.pack(),preset=b.pack(false);
        check(!preset.contains("pin"));
        b.clear();check(!b.any()&&!b.pinned());
        b.restore(edit);check(b.actors[31].px==31/32f&&b.actors[31].fixed());
        b.actors[0].pw=0;check(b.actors[1].fixed());
        b.restore(preset);check(!b.pinned()&&b.actors[31].has(SP));
        System.out.println("OK legacy 4, 32 independent pins, history, reset, preset privacy");
    }
}
