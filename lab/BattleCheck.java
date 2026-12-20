package cn.jieyuan.camera;
import static cn.jieyuan.camera.Battle.*;
public class BattleCheck {
    public static void main(String[] args) {
        Battle b=new Battle();
        assert !b.any() && b.actors.length==4;
        Actor a=b.actors[0],other=b.actors[1];
        a.toggle(SEAL);
        assert a.mask==1 && other.mask==0;
        other.toggle(HP); other.toggle(SP); other.toggle(READY);
        assert !a.has(HP)&&!other.has(SEAL);
        a.toggle(SP);a.toggle(SEAL);
        assert a.mask==(1<<SP)&&a.focus==SP;
        a.clock=3;assert a.progress(SP)==a.sp;
        a.dynamic=true;assert Math.abs(a.progress(SP)-.105f)<.0001;
        assert a.amount(AMMO)==9;
        Actor sample=new Actor();
        sample.toggle(SP);sample.toggle(AMMO);
        assert sample.has(AMMO)&&!sample.has(SP)&&sample.amount(AMMO)==15;
        sample.magazine(4);assert sample.amount(AMMO)==4;
        sample.dynamic=true;sample.clock=2;assert sample.amount(AMMO)==0;
        sample.clock=2.5f;assert sample.amount(AMMO)==4;
        sample.toggle(SP);sample.toggle(CHARGE);assert sample.has(SP)&&!sample.has(AMMO);
        sample.dynamic=false;assert sample.amount(CHARGE)==3&&sample.progress(SP)==1;
        sample.charges=1;sample.sp=.5f;sample.dynamic=true;sample.clock=1;
        assert sample.amount(CHARGE)==2&&sample.progress(SP)==0;
        sample.clock=3;assert sample.amount(CHARGE)==3&&sample.progress(SP)==1;
        sample.clock=5;assert sample.amount(CHARGE)==0&&sample.progress(SP)==0;
        sample.limit(0);sample.magazine(100);assert sample.chargeLimit==1&&sample.capacity==40;
        assert Math.abs(CHARGE_DIAMETER*82-27)<.1&&Math.abs(CHARGE_DIGIT*82-12)<1;
        assert other.progress(SP)==1;
        Actor hud=new Actor();
        hud.toggle(SP);hud.toggle(HP);
        hud.size[group(SP)]=1.5f;hud.height[group(HP)]=-48;
        for(int i:new int[]{HP,SP,AMMO,ELEMENT,ELEMENT+4}){
            assert hud.scale(i)==1.5f&&hud.offset(i)==-48;
        }
        assert hud.row(SP)==GAP&&hud.row(HP)==0&&hud.row(ELEMENT)==-RING_Y;
        hud.toggle(HP);assert hud.row(SP)==0;
        hud.toggle(READY);hud.toggle(AMMO);
        assert !hud.has(READY)&&!hud.has(SP);
        hud.toggle(STOP);assert hud.has(AMMO)&&hud.has(STOP);
        hud.toggle(CHARGE);assert !hud.has(AMMO)&&!hud.has(STOP);
        hud.toggle(SP);hud.charges=0;hud.sp=.25f;
        assert hud.amount(CHARGE)==0&&hud.progress(SP)==.25f;
        hud.toggle(STOP);hud.dynamic=true;hud.clock=1;
        assert hud.progress(SP)==.125f;
        hud.toggle(READY);assert !hud.has(STOP)&&hud.progress(SP)==1;
        assert group(STARS)==group(READY)&&group(MUTE)==group(CHARGE);
        assert group(ICE)!=group(STARS)&&a.scale(SP)==1;
        for(int i:new int[]{SP,AMMO,READY,CHARGE,STOP})
            for(int j:new int[]{SP,AMMO,READY,CHARGE,STOP}){
                Actor pair=new Actor();pair.toggle(i);pair.toggle(j);
                assert Integer.bitCount(pair.mask&SKILL_ICONS)<=1;
                assert !pair.has(AMMO)||(!pair.has(SP)&&!pair.has(READY)&&!pair.has(CHARGE));
            }
        a.toggle(COLD);a.toggle(ICE);assert !a.has(COLD)&&a.has(ICE);
        a.toggle(MUTE);a.toggle(STARS);assert a.has(MUTE)&&a.has(STARS)&&a.has(ICE);
        for(int i=0;i<5;i++){
            a.toggle(ELEMENT+i);
            a.loss=.75f;assert a.whiteArc()==90;
            assert Math.abs(GAP*145-8)<.1&&Math.abs(INK*145-7.54)<.01;
            assert Math.abs(FOOT_GAP*145-40)<.1&&Math.abs(HEAD_GAP*145-46)<.1;
            assert Math.abs(RING_Y*124-28)<.2&&Math.abs(RING_IMAGE*28/54*124-34)<.7;
            assert Integer.bitCount((a.mask>>ELEMENT)&31)==1&&a.has(ELEMENT+i);
        }
        other.toggle(STOP);assert !other.has(READY)&&other.has(STOP);
        b.selected=2;b.clear();
        assert !b.any()&&b.selected==0;
        for(int i=0;i<names.length;i++){
            Actor solo=new Actor();solo.toggle(i);
            assert solo.mask==(1<<i);solo.toggle(i);assert solo.mask==0;
        }
        System.out.println("OK "+names.length+" camera layers, linked transforms, skill combinations, four slots, stacking, isolated timing, exclusive icons and reset");
    }
}
