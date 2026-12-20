package cn.jieyuan.camera;

import android.graphics.*;
import static cn.jieyuan.camera.Battle.*;

/** Camera decals. Coordinates use 200 units per face width, in display orientation. */
final class BattlePaint {
    static final float W=240;
    private static final int[] RING_COLORS={0xff0b7a69,0xff26517a,0xff7a2b0c,0xff2a2a2a,0xff731e64};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Bitmap[] image=new Bitmap[names.length];
    private final Bitmap[] digits=new Bitmap[MAX_CHARGES+1];
    private final Paint countPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint ammoPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap hpBack,spBack;
    BattlePaint(Main m){
        String[] keys={null,"status_ice","status_dizzy","status_cold","status_mute","hud_hpfill",
            "hud_spfill","hud_ready",null,null,"hud_stop","jyelt0","jyelt1","jyelt2",
            "jyelt3","jyelt4","dragon10","status_sleep","status_fear","status_tremble","status_disarm","status_shock"};
        image[SEAL]=paper(m.art.bitmap("talisman"));
        for(int i=1;i<keys.length;i++)if(keys[i]!=null)image[i]=m.art.bitmap(keys[i]);
        hpBack=m.art.bitmap("hud_hpbase");spBack=m.art.bitmap("hud_spbase");
        for(int i=1;i<digits.length;i++)digits[i]=m.art.bitmap("hud_solid_"+i);
        countPaint.setColorFilter(new PorterDuffColorFilter(0xffffe568,PorterDuff.Mode.SRC_IN));
        float half=W*AMMO_HEIGHT/2;
        ammoPaint.setShader(new LinearGradient(0,-half,0,half,0xffe4b24e,0xffeea32f,Shader.TileMode.CLAMP));
    }

    // Atlas rectangles overlap. Extract only the connected opaque island at the seed pixel.
    static Bitmap island(Bitmap src,int x,int y,int w,int h,int seedX,int seedY){
        int[] pixels=new int[w*h],q=new int[w*h],out=new int[w*h];
        src.getPixels(pixels,0,w,x,y,w,h);
        int head=0,tail=1;
        q[0]=(seedY-y)*w+seedX-x;
        out[q[0]]=pixels[q[0]];
        int[] offsets={1,-1,w,-w};
        while(head<tail){
            int index=q[head++];
            for(int d:offsets){
                int j=index+d;
                if(j<0||j>=w*h||Math.abs(index%w-j%w)>1||out[j]!=0||(pixels[j]>>>24)==0)continue;
                q[tail++]=j;out[j]=pixels[j];
            }
        }
        return Bitmap.createBitmap(out,w,h,Bitmap.Config.ARGB_8888);
    }
    // Fixed still composition referenced to the PRTS enemy portrait, without an animation rig.
    static Bitmap paper(Bitmap s){
        Bitmap b=Bitmap.createBitmap(112,144,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);
        Paint q=new Paint(3);
        c.save();c.translate(88,108);c.rotate(90);c.drawBitmap(island(s,81,10,32,53,94,20),-16,-26,q);c.restore();
        c.save();c.rotate(4,66,65);c.drawBitmap(island(s,2,21,48,91,23,71),null,new RectF(35,12,91,124),q);c.restore();
        c.drawBitmap(island(s,44,28,58,80,68,50),null,new RectF(4,56,80,143),q);
        c.save();c.translate(37,22);c.rotate(-90);c.drawBitmap(island(s,40,4,46,28,54,12),-23,-14,q);c.restore();
        c.save();c.translate(92,65);c.rotate(180);c.drawBitmap(island(s,94,80,22,33,105,95),null,new RectF(-14,-20,14,20),q);c.restore();
        return b;
    }
    private void bitmap(Canvas c,Bitmap b,float w){
        float h=w*b.getHeight()/b.getWidth();
        c.drawBitmap(b,null,new RectF(-w/2,-h/2,w/2,h/2),p);
    }
    Bitmap thumb(int i){return thumb(i,new Actor());}
    Bitmap thumb(int i,Actor actor){
        Bitmap out=Bitmap.createBitmap(156,156,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(out);c.translate(78,78);
        float zoom=138/width(i);
        Bitmap icon=image[i];
        if(icon!=null)zoom*=Math.min(1f,(float)icon.getWidth()/icon.getHeight());
        c.scale(zoom,zoom*(i==HP||i==SP||i==AMMO?3:1));layer(c,i,actor);return out;
    }
    private float width(int i){
        switch(i){
            case SEAL:return 109;
            case DRAGON:return 108;
            case ICE:return 330;
            case SLEEP:return 244;
            case HP:case SP:return W;
            case READY:return READY_IMAGE*W;
            case ELEMENT:case ELEMENT+1:case ELEMENT+2:case ELEMENT+3:case ELEMENT+4:return RING_IMAGE*W;
            case AMMO:return W;
            case CHARGE:return CHARGE_DIAMETER*W;
            case MUTE:return 52;
            case STARS:return 95;
            default:return 76;
        }
    }
    // Reserve space for the widest visible icon in each slot.
    private float iconScale(int i,int count,float ratio){
        if(count==1)return i==READY||i==CHARGE?ratio:1;
        float natural=i==READY||i==CHARGE?Math.min(1.13f,ratio):1;
        return Math.min(natural,Math.min(97,270f/count)/(width(i)+10));
    }
    void paint(Canvas c,Actor a,Charm.Anchor face,float head,boolean lower,float sign,float barScale){
        int count=0,slot=0;
        for(int i=0;i<names.length;i++)if(a.has(i)&&above(i)&&(i!=CHARGE||a.amount(CHARGE)>0))count++;
        c.save();c.translate(320,320);
        // Large translucent masks are underneath all legible decals.
        for(int n=-2;n<names.length;n++){
            if(n==ICE||n==SLEEP)continue;
            int i=n==-2?ICE:n==-1?SLEEP:n;
            if(!a.has(i)||(i==CHARGE&&a.amount(CHARGE)==0)||lower!=((LOWER&(1<<i))!=0))continue;
            c.save();if(!lower)c.translate(0,a.offset(i));
            p.setAlpha(Math.round(255*a.alpha[i]));
            if(i==SEAL){
                c.translate(sign*200*face.eyeX,200*face.eyeY);c.rotate(sign*face.roll);
                c.translate(sign*face.yaw*40,-23);
                c.skew(-.16f*sign*face.yaw,0);c.scale(1-.42f*Math.abs(face.yaw),1);
            }else if(i==ICE||i==SLEEP)c.rotate(sign*face.roll);
            else if(lower){
                c.translate(0,W*a.row(i));
            }
            else if(i==DRAGON)c.translate(108,89);
            else{
                float step=Math.min(97,270f/count);
                c.translate((slot++-(count-1)*.5f)*step*a.scale(i),head);
                float f=iconScale(i,count,barScale);c.scale(f,f);
            }
            if(!lower)c.scale(a.scale(i),a.scale(i));
            layer(c,i,a);c.restore();
        }
        p.setAlpha(255);c.restore();
    }
    private void layer(Canvas c,int i,Actor a){
        float w=width(i);
        if(i==AMMO){magazine(c,a);return;}
        if(i==CHARGE){charge(c,a);return;}
        if(i==HP||i==SP){
            float half=w*INK/2;
            RectF dest=new RectF(-w/2,-half,w/2,half);
            Bitmap back=i==HP?hpBack:spBack;
            Rect band=new Rect(0,6,back.getWidth(),16);
            c.drawBitmap(back,band,dest,p);
            c.clipRect(-w/2,-half,(a.progress(i)-.5f)*w,half);
            if(i==SP&&a.has(STOP)){
                int alpha=p.getAlpha();
                ammoPaint.setAlpha(alpha);c.drawRect(dest,ammoPaint);ammoPaint.setAlpha(255);
                return;
            }
            band.right=image[i].getWidth();
            c.drawBitmap(image[i],band,dest,p);
            return;
        }
        if(i>=ELEMENT&&i<DRAGON){
            // Composite once at user opacity so the white source ring cannot bleed through.
            int alpha=p.getAlpha();
            if(alpha!=255)c.saveLayerAlpha(-w/2,-w/2,w/2,w/2,alpha);
            p.setAlpha(255);bitmap(c,image[i],w);
            float unit=w/54f,r=11.5f*unit;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5.2f*unit);
            p.setColor(RING_COLORS[i-ELEMENT]);c.drawCircle(0,0,r,p);
            p.setColor(Color.WHITE);c.drawArc(-r,-r,r,r,-90,a.whiteArc(),false,p);
            p.setStyle(Paint.Style.FILL);
            if(alpha!=255)c.restore();
            p.setAlpha(alpha);
            return;
        }
        bitmap(c,image[i],w);
    }
    // The in-field gauge occupies the green SP slot. Empty slots share one dark track.
    private void magazine(Canvas c,Actor a){
        float half=W*AMMO_HEIGHT/2,pitch=W/a.capacity;
        float gap=Math.min(pitch*.34f,W*.014f);
        int alpha=p.getAlpha();
        if(alpha<255)c.saveLayerAlpha(-W/2,-half,W/2,half,alpha);
        ringPaint.setStyle(Paint.Style.FILL);ringPaint.setColor(0xe553392a);
        c.drawRect(-W/2,-half,W/2,half,ringPaint);
        int remaining=a.amount(AMMO);
        for(int n=0;n<remaining;n++){
            float left=-W/2+n*pitch;
            c.drawRect(left+gap/2,-half,left+pitch-gap/2,half,ammoPaint);
        }
        if(alpha<255)c.restore();
    }
    // Static ring measured from BV16J411T7hJ at 60s. The gaps do not indicate charge count.
    private void charge(Canvas c,Actor a){
        int number=a.amount(CHARGE);
        if(number==0)return;
        float r=W*CHARGE_DIAMETER*.5f;
        int alpha=p.getAlpha();
        if(alpha<255)c.saveLayerAlpha(-r-6,-r-6,r+6,r+6,alpha);
        ringPaint.setStyle(Paint.Style.FILL);ringPaint.setColor(0x990e0b0b);
        c.drawCircle(0,0,r+3,ringPaint);
        ringPaint.setStyle(Paint.Style.STROKE);ringPaint.setStrokeWidth(W*.019f);
        ringPaint.setColor(0xffffe568);
        float mid=r-ringPaint.getStrokeWidth()/2;
        for(int turn=0;turn<360;turn+=180){
            c.drawArc(-mid,-mid,mid,mid,turn-82,40,false,ringPaint);
            c.drawArc(-mid,-mid,mid,mid,turn-35,125,false,ringPaint);
        }
        Bitmap b=digits[number];
        float h=W*CHARGE_DIGIT*.5f,w=h*b.getWidth()/b.getHeight();
        c.drawBitmap(b,null,new RectF(-w,-h,w,h),countPaint);
        if(alpha<255)c.restore();
    }
}
