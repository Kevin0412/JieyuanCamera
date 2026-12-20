package cn.jieyuan.camera;

import android.os.SystemClock;
import org.json.*;

/** Per-face photographic layers. Timing only drives the preview, never gameplay. */
final class Battle {
    static final int COUNT=32, SEAL=0, ICE=1, STARS=2, COLD=3, MUTE=4, HP=5, SP=6, READY=7,
        AMMO=8, CHARGE=9, STOP=10, ELEMENT=11, DRAGON=16, SLEEP=17;
    static final int LOWER=(1<<HP)|(1<<SP)|(1<<AMMO)|(31<<ELEMENT);
    static boolean lower(int i){return (LOWER&(1<<i))!=0;}
    static boolean above(int i){return i==STARS||i==COLD||i==MUTE||i==READY||i==CHARGE||i==STOP||i>SLEEP;}
    // Use a stable slot even when its representative layer is hidden.
    static int group(int i){return lower(i)?HP:above(i)?READY:i;}
    static final int SKILL_ICONS=(1<<READY)|(1<<CHARGE)|(1<<STOP);
    // Measured in visible HP bar widths.
    static final int MAX_AMMO=40,MAX_CHARGES=7;
    static final float CHARGE_GAP=.21f,CHARGE_DIAMETER=.33f,CHARGE_DIGIT=.15f,AMMO_HEIGHT=.055f;
    static final float GAP=.055f, INK=.052f, RING_Y=.225f, RING_IMAGE=.52f,
        FOOT_GAP=.276f, READY_IMAGE=.46f, HEAD_GAP=.317f;
    static final String[] names={"便符","冻结","晕眩","寒冷","沉默","生命条","技力条","技能就绪","弹药","充能","技能停止","神经","侵蚀","灼燃","凋亡","狂躁","龙泡泡","睡眠","恐惧","战栗","缴械","麻痹"};
    static final class Actor {
        int mask,focus;
        // Normalized screen position and width as a fraction of the short edge.
        float px,py,pw;
        boolean fixed(){return pw>0;}
        int capacity=20, rounds=15, charges=3, chargeLimit=3;
        // One interval is one filled SP gauge. The last interval holds a full stack.
        private float cycle(){return (charges+(charges==chargeLimit?0:sp)+clock/2f)%(chargeLimit+1);}
        void magazine(int max){
            capacity=Math.max(1,Math.min(MAX_AMMO,max));
            rounds=Math.min(rounds,capacity);
        }
        void limit(int max){
            chargeLimit=Math.max(1,Math.min(MAX_CHARGES,max));
            charges=Math.min(charges,chargeLimit);
        }
        boolean dynamic;
        float loss=.5f,hp=.84f,sp=.73f,clock;
        final float[] size=new float[names.length],height=new float[names.length],alpha=new float[names.length];
        Actor(){
            java.util.Arrays.fill(size,1);java.util.Arrays.fill(alpha,1);
            alpha[ICE]=.54f;
        }
        float scale(int i){return size[group(i)];}
        float offset(int i){return height[group(i)];}
        float row(int i){
            if(i>=ELEMENT&&i<DRAGON)return -RING_Y;
            return (i==SP||i==AMMO)&&has(HP)?GAP:0;
        }
        float progress(int i){
            if(i==HP)return hp;
            if(has(READY))return 1;
            if(has(STOP))return dynamic?1-(1-sp+clock/8f)%1f:sp;
            if(!has(CHARGE))return dynamic?(sp+clock/8f)%1f:sp;
            if(!dynamic)return charges==chargeLimit?1:sp;
            float phase=cycle();
            return phase>=chargeLimit?1:phase-(int)phase;
        }
        float whiteArc(){return 360f*(1f-loss);}
        int amount(int i){
            if(i==CHARGE)return dynamic?(int)cycle():charges;
            return dynamic?capacity-(capacity-rounds+(int)(clock*2))%(capacity+1):rounds;
        }
        boolean has(int i){return (mask&(1<<i))!=0;}
        void toggle(int i){
            if(i<0||i>=names.length)return;
            if(!has(i)){
                if(i==AMMO||i==SP)mask&=~((1<<AMMO)|(1<<SP));
                if((SKILL_ICONS&(1<<i))!=0)mask&=~SKILL_ICONS;
                if(i==AMMO)mask&=~((1<<READY)|(1<<CHARGE));
                if(i==READY||i==CHARGE)mask&=~(1<<AMMO);
                if(i==ICE||i==COLD)mask&=~((1<<ICE)|(1<<COLD));
                if(i>=ELEMENT&&i<DRAGON)mask&=~(31<<ELEMENT);
            }
            if(i==SP||i==AMMO||(SKILL_ICONS&(1<<i))!=0)clock=0;
            mask^=1<<i;
            focus=has(i)?i:mask!=0?Integer.numberOfTrailingZeros(mask):0;
        }
        JSONObject pack()throws JSONException{
            JSONArray layers=new JSONArray();
            for(int i=0;i<names.length;i++)if(has(i))layers.put(new JSONArray().put(i).put(scale(i)).put(offset(i)).put(alpha[i]));
            return new JSONObject().put("layers",layers)
                .put("rounds",rounds).put("capacity",capacity)
                .put("charges",charges).put("chargeLimit",chargeLimit)
                .put("dynamic",dynamic).put("loss",loss).put("hp",hp).put("sp",sp).put("focus",focus).put("clock",clock);
        }
        Actor(JSONObject p)throws JSONException{
            this();
            magazine(p.optInt("capacity",20));rounds=Math.min(capacity,Math.max(0,p.optInt("rounds",15)));
            limit(p.optInt("chargeLimit",3));charges=Math.min(chargeLimit,Math.max(0,p.optInt("charges",3)));
            loss=Math.max(0,Math.min(1,(float)p.optDouble("loss",.5)));
            if(!p.has("layers")){
                if(!p.optBoolean("on",false))return;
                if(p.optInt("hits")>0)toggle(SEAL);
                if(p.optDouble("stun",0)>0)toggle(STARS);
                if(p.optDouble("cold",0)>0)toggle(COLD);
                if(p.optDouble("frozen",0)>0)toggle(ICE);
                if(p.optDouble("silence",0)>0)toggle(MUTE);
                if(p.optDouble("loss",0)>0)toggle(ELEMENT+p.optInt("element"));
                if(p.optInt("skill")==1)toggle(CHARGE);
                if(p.optInt("skill")==2)toggle(AMMO);
                return;
            }
            JSONArray l=p.getJSONArray("layers");
            int seen=0;
            for(int j=0;j<l.length();j++){
                JSONArray r=l.getJSONArray(j);int i=r.getInt(0);
                if(i<0||i>=names.length)continue;
                toggle(i);
                // Older presets stored independent transforms. Prefer HP, then the first visible row.
                int g=group(i);
                if(i==g||(seen&(1<<g))==0){
                    size[g]=Math.max(.5f,Math.min(1.5f,(float)r.getDouble(1)));
                    height[g]=Math.max(-100,Math.min(100,(float)r.getDouble(2)));
                    seen|=1<<g;
                }
                alpha[i]=(float)r.getDouble(3);
            }
            dynamic=p.getBoolean("dynamic");hp=(float)p.getDouble("hp");sp=(float)p.getDouble("sp");clock=(float)p.optDouble("clock",0);
            int f=p.optInt("focus");if(f>=0&&f<names.length&&has(f))focus=f;
        }
    }
    Actor[] actors=new Actor[COUNT];
    int selected;
    long last;
    Battle(){clear();}
    synchronized void clear(){selected=0;last=0;for(int i=0;i<COUNT;i++)actors[i]=new Actor();}
    synchronized boolean pinned(){for(Actor a:actors)if(a.fixed())return true;return false;}
    synchronized boolean any(){for(Actor a:actors)if(a.mask!=0)return true;return false;}
    synchronized void tick(Charm.Anchor[] faces){
        long now=SystemClock.elapsedRealtime();
        float dt=Math.min(.15f,(now-last)/1000f);last=now;
        for(int i=0;i<COUNT;i++)if((faces[i]!=null||actors[i].fixed())&&actors[i].dynamic)actors[i].clock+=dt;
    }
    String pack(){return pack(true);}
    synchronized String pack(boolean positions){
        JSONArray array=new JSONArray();
        try{for(Actor a:actors){
            JSONObject item=a.pack();
            if(positions&&a.fixed())item.put("pin",new JSONArray().put(a.px).put(a.py).put(a.pw));
            array.put(item);
        }}catch(JSONException e){throw new IllegalStateException(e);}
        return array.toString();
    }
    synchronized void restore(String text){
        try{
            JSONArray array=new JSONArray(text);Actor[] next=new Actor[COUNT];
            if(array.length()!=4&&array.length()!=COUNT)throw new JSONException("slots");
            for(int i=0;i<COUNT;i++){
                if(i>=array.length()){next[i]=new Actor();continue;}
                JSONObject item=array.getJSONObject(i);
                Actor a=next[i]=new Actor(item);
                JSONArray pin=item.optJSONArray("pin");
                if(pin!=null){
                    a.px=(float)pin.getDouble(0);a.py=(float)pin.getDouble(1);a.pw=(float)pin.getDouble(2);
                }
            }
            actors=next;
        }catch(JSONException e){throw new IllegalArgumentException("预设损坏",e);}
    }
}
