package cn.jieyuan.camera;

import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.Face;
import android.media.FaceDetector;
import android.os.SystemClock;
import android.util.Log;
import java.nio.*;
import java.util.concurrent.*;
import static android.opengl.GLES30.*;

/** Session-only local detection. Positions are normalized in the sensor-order GL texture.
 * Never write a frame, a face box, or a face identifier to storage. */
final class Charm {
    static final class Anchor {
        final float x,y,width,roll,yaw,eyeX,eyeY;
        final long time;
        float below,across;
        long poseTime;
        void smoothBody(Anchor old,Anchor found){
            boolean keep=old.poseTime>0&&time-old.poseTime<1050;
            float weight=found.poseTime==0?0:keep&&Math.abs(found.below-old.below)<1?.45f:1;
            if(!keep&&weight==0)return;
            below=old.below*(1-weight)+found.below*weight;
            across=old.across*(1-weight)+found.across*weight;
            poseTime=weight==0?old.poseTime:found.poseTime;
        }
        Anchor(float u,float v,float w){this(u,v,w,0,0,0,-.12f);}
        Anchor(float u,float v,float w,float tilt,float turn,float ex,float ey){roll=tilt;yaw=turn;eyeX=ex;eyeY=ey;x=u;y=v;width=w;time=SystemClock.elapsedRealtime();}
    }
    final Engine engine;
    final ExecutorService cpu=Executors.newSingleThreadExecutor();
    FaceFinder finder;
    PoseFinder pose;
    boolean poseUnavailable;
    long poseNext;
    void locate(Bitmap src,int angle,java.util.ArrayList<Anchor> found,boolean album){
        long now=SystemClock.elapsedRealtime();
        if(poseUnavailable||(!album&&now<poseNext))return;
        if(!album){
            boolean use=false;
            Battle state=engine.ui.battle;
            synchronized(state){for(Battle.Actor a:state.actors)use|=(a.mask&Battle.LOWER)!=0;}
            if(!use)return;
        }
        try{
            if(pose==null)pose=new PoseFinder(engine.ui);
            pose.locate(src,angle,found,album);
            poseNext=now+195;
        }catch(Exception|LinkageError e){poseUnavailable=true;Log.w("Garden","Pose unavailable",e);}
    }
    boolean fallback;
    int mode;
    ByteBuffer readback;
    volatile boolean on; boolean working;
    volatile int version;
    long next,hardwareTime;
    volatile Anchor[] faces=new Anchor[Battle.COUNT];
    Anchor[] shutter;
    Battle snapshot;
    final Bitmap layer=Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888);
    final Canvas canvas=new Canvas(layer);
    BattlePaint painter;
    int program,texture;
    Charm(Engine e){engine=e;}
    volatile Bitmap tapImage;
    void reset(){
        tapImage=null;
        faces=new Anchor[Battle.COUNT];shutter=null;version++;next=hardwareTime=0;
        if(engine.ui.hud!=null)engine.ui.hud.postInvalidate();
    }
    void configure(CameraCharacteristics info){
        reset();mode=0;
        int[] modes=info.get(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES);
        if(modes!=null)for(int v:modes)if(v==1||v==2)mode=Math.max(mode,v);
        if(!fallback)mode=0;
        on=engine.ui.hud.charm;
    }
    static final int HOLD=450;
    int count(){
        int n=0;for(Anchor a:faces)if(a!=null)n++;return n;
    }
    void update(java.util.ArrayList<Anchor> found){
        if(!on)return;
        found.removeIf(a->!(a.width>.044f&&a.width<1.25f&&a.x>0&&a.x<1&&a.y>0&&a.y<1));
        found.sort(java.util.Comparator.comparingDouble(a->displayX(a)));
        Anchor[] next=faces.clone();boolean[] used=new boolean[next.length];
        // Greedy nearest-neighbour assignment over all remaining pairs, independent of detector order.
        while(!found.isEmpty()){
            int i=-1,k=-1;double best=.28;
            for(int j=0;j<next.length;j++)if(!used[j]&&next[j]!=null){
                Anchor old=next[j];
                for(int l=0;l<found.size();l++){
                    Anchor a=found.get(l);
                    double d=Math.hypot(old.x-a.x,old.y-a.y)+.22*Math.abs(old.width-a.width);
                    if(d<best){best=d;i=j;k=l;}
                }
            }
            if(i<0)break;
            Anchor a=found.remove(k),old=next[i];used[i]=true;
            float f=best>.08?.86f:.55f;
            next[i]=new Anchor(old.x*(1-f)+f*a.x,old.y*(1-f)+f*a.y,old.width*(1-f)+a.width*f,
                old.roll*.38f+a.roll*.62f,old.yaw*.53f+a.yaw*.47f,
                old.eyeX*.4f+a.eyeX*.6f,old.eyeY*.4f+a.eyeY*.6f);
            next[i].smoothBody(old,a);
        }
        for(int i=0;i<next.length&&!found.isEmpty();i++)if(next[i]==null&&!engine.ui.battle.actors[i].fixed())next[i]=found.remove(0);
        int before=count();faces=next;if(count()!=before)engine.ui.hud.postInvalidate();
    }
    static float u(Anchor a,int t){return t==90?1-a.y:t==270?a.y:t==180?1-a.x:a.x;}
    static float v(Anchor a,int t){return t==90?a.x:t==270?1-a.x:t==180?1-a.y:a.y;}
    float displayY(Anchor a){return v(a,engine.rotation);}
    float displayX(Anchor a){
        float x=u(a,engine.rotation);return !engine.album&&engine.front?1-x:x;
    }
    void freeze(){
        shutter=on?faces:null;
        if(on){snapshot=new Battle();snapshot.restore(engine.ui.battle.pack());}
    }
    final CameraCaptureSession.CaptureCallback cameraFaces=new CameraCaptureSession.CaptureCallback(){
        public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest q,TotalCaptureResult r){
            if(s!=engine.session||!on||mode==0)return;
            Face[] faces=r.get(CaptureResult.STATISTICS_FACES);
            if(faces==null)return;
            java.util.ArrayList<Anchor> found=new java.util.ArrayList<>();
            Rect crop=engine.useRatio?engine.sensor:r.get(CaptureResult.SCALER_CROP_REGION);
            if(crop==null)crop=engine.sensor;
            float scale=engine.g.digital;
            float w=crop.width()/scale,h=crop.height()/scale;
            float aspect=(float)engine.live.getWidth()/engine.live.getHeight();
            w=Math.min(w,h*aspect);h=Math.min(h,w/aspect);
            for(Face f:faces)if(f.getScore()>=45){
            Rect best=f.getBounds();
            float x=.5f+(best.exactCenterX()-crop.exactCenterX())/w;
            float y=.5f+(best.exactCenterY()-crop.exactCenterY())/h;
            hardwareTime=SystemClock.elapsedRealtime();
            found.add(new Anchor(x,y,(engine.rotation%180==0?best.width():best.height())/Math.min(w,h)));
            }
            if(!found.isEmpty())update(found);
        }
    };
    // Read a small mip only if camera metadata is absent. The detector never blocks Camera2 callbacks.
    void track(Gpu g){
        try{detect(g);}catch(RuntimeException|OutOfMemoryError problem){
            on=false;Log.w("Garden","AR suspended",problem);
            engine.ui.runOnUiThread(()->{engine.ui.hud.setCharm(false);engine.ui.notice("检测暂不可用，已关闭人像特效");});
        }
    }
    void detect(Gpu g){
        if(!on)return;
        long now=SystemClock.elapsedRealtime();
        Anchor[] fresh=null;
        for(int i=0;i<faces.length;i++)if(faces[i]!=null&&now-faces[i].time>HOLD){
            if(fresh==null)fresh=faces.clone();fresh[i]=null;
        }
        if(fresh!=null){faces=fresh;engine.ui.hud.postInvalidate();}
        if(working||now<next||now-hardwareTime<450)return;
        next=now+58;
        int level=0;while((Math.max(g.width,g.height)>>(level+1))>=280)level++;
        int w=g.width>>level,h=g.height>>level,rev=version,angle=g.rotation;
        if(readback==null||readback.capacity()!=w*h*4)readback=ByteBuffer.allocateDirect(w*h*4);
        ByteBuffer pixels=readback;pixels.clear();
        glBindFramebuffer(GL_FRAMEBUFFER,g.fb);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,g.source,level);
        glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,pixels);g.verify();
        working=true;
        boolean mirror=g.mirror;
        cpu.execute(()->{
            java.util.ArrayList<Anchor> found=new java.util.ArrayList<>();
            try{
                Bitmap src=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);src.copyPixelsFromBuffer(pixels);
                if(!fallback){
                    try{if(finder==null)finder=new FaceFinder(engine.ui);
                        found.addAll(finder.find(src,angle,mirror));
                    }catch(Exception|LinkageError ex){fallback=true;Log.w("Garden","Using system face detector",ex);}
                }
                if(fallback){
                int a=angle%180==0?w:h,b=angle%180==0?h:w;
                Bitmap small=Bitmap.createBitmap(a&~1,b,Bitmap.Config.RGB_565);
                Canvas c=new Canvas(small);c.translate(a*.5f,b*.5f);c.rotate(angle);c.drawBitmap(src,-w*.5f,-h*.5f,null);
                FaceDetector.Face[] out=new FaceDetector.Face[4];
                int n=new FaceDetector(small.getWidth(),b,4).findFaces(small,out);
                PointF pt=new PointF();float largest=0;
                for(int i=0;i<n;i++){
                    FaceDetector.Face f=out[i];
                    if(f.confidence()<.42f)continue;
                    largest=f.eyesDistance();f.getMidPoint(pt);
                    float u=pt.x/a,v=(pt.y+largest*.28f)/b;
                    float x=angle==90?v:angle==270?1-v:angle==180?1-u:u;
                    float y=angle==90?1-u:angle==270?u:angle==180?1-v:v;
                    found.add(new Anchor(x,y,largest*2.36f/Math.min(a,b)));
                }
                small.recycle();}
                locate(src,angle,found,false);if(rev==version&&on)tapImage=src;else src.recycle();
            }catch(RuntimeException|LinkageError e){Log.w("Garden","Local detector unavailable",e);}

            engine.worker.post(()->{
                working=false;
                if(rev==version&&!found.isEmpty()&&SystemClock.elapsedRealtime()-hardwareTime>450)update(found);
            });
        });
    }
    void close(){cpu.execute(()->{if(finder!=null)finder.close();if(pose!=null)pose.close();});cpu.shutdown();}
    void analyzeAlbum(Bitmap image){
        if(!on||image==null)return;
        int rev=version;
        Bitmap copy=image.copy(Bitmap.Config.ARGB_8888,false);
        cpu.execute(()->{
            try{
                if(finder==null)finder=new FaceFinder(engine.ui);
                java.util.ArrayList<Anchor> matches=finder.find(copy,0,false);
                locate(copy,0,matches,true);
                engine.worker.post(()->{
                    if(rev!=version||!on||engine.closed)return;
                    update(matches);engine.refresh();
                    if(count()==0)engine.ui.notice("轻点人脸重试，或长按画面手动标记");
                });
            }catch(Exception|LinkageError e){engine.ui.notice("无法定位人脸");}
            finally{copy.recycle();}
        });
    }
    void blend(Gpu g,Anchor[] positions,Battle state){
        if(positions==null)return;
        synchronized(state){
            if(!engine.album&&state==engine.ui.battle)state.tick(positions);
            for(int i=0;i<positions.length;i++)paintTarget(g,positions[i],state.actors[i],i);
        }
    }
    boolean hasTarget(){
        Battle b=engine.ui.battle;
        for(int i=0;i<Battle.COUNT;i++)if(b.actors[i].mask!=0&&(faces[i]!=null||b.actors[i].fixed()))return true;
        return false;
    }
    void paintTarget(Gpu g,Anchor face,Battle.Actor actor,int i){
        if(actor.mask==0)return;
        if(actor.fixed()){
            float x=!engine.album&&engine.front?1-actor.px:actor.px;
            face=new Anchor(x,actor.py,actor.pw);
        }
        else face=engine.project(face);
        if(face!=null&&(!engine.album||face.x>=0&&face.x<=1&&face.y>=0&&face.y<=1))draw(g,face,actor,i);
    }
    void draw(Gpu g,Anchor a,Battle.Actor actor,int i){
        try{
            if(program==0){
                painter=engine.ui.painting;
                program=g.program(g.read("charm"));texture=g.texture(GL_TEXTURE_2D,GL_LINEAR);
                glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,640,640,0,GL_RGBA,GL_UNSIGNED_BYTE,null);
            }
            float size=a.width*Math.min(g.width,g.height);
            int t=g.rotation;
            float w=t%180==0?g.width:g.height,h=t%180==0?g.height:g.width;
            float x=(actor.fixed()?a.x:u(a,t))*w,y=(actor.fixed()?a.y:v(a,t))*h;
            float bar=Math.min(w*.8f,size*Math.max(1.36f,Math.min(2.2f,a.below*.32f)));
            float sign=!engine.album&&engine.front&&!g.mirror?-1:1;
            for(int group=0;group<2;group++){
                boolean lower=group==1;
                if((actor.mask&(lower?Battle.LOWER:~Battle.LOWER))==0)continue;
                float cx=x,cy=y,unit=size/200f;
                if(lower){
                    float below=a.poseTime!=0?a.below:1.38f;
                    // Transform the whole lower texture once, including all row gaps.
                    float width=Math.min(Math.min(w,h)/1.06f,bar*actor.scale(Battle.HP));
                    unit=width/BattlePaint.W;
                    float margin=Math.min(w/2,width*.53f);
                    cx=Math.max(margin,Math.min(w-margin,x+size*a.across));
                    float dy=actor.offset(Battle.HP)*bar/BattlePaint.W;
                    float top=(actor.mask&(31<<Battle.ELEMENT))!=0?Battle.RING_Y+Battle.RING_IMAGE/2:.03f;
                    float base=Math.min(h-.105f*width,y+size*below+Battle.FOOT_GAP*bar);
                    cy=Math.max(top*width,Math.min(h-.105f*width,base+dy));
                }
                boolean charge=actor.has(Battle.CHARGE)&&actor.amount(Battle.CHARGE)>0;
                float clearance=charge?Battle.CHARGE_GAP:Battle.HEAD_GAP;
                float head=Math.max(-.78f*size-clearance*bar,-y+.235f*bar)/unit;
                head=Math.min(-45,head);
                canvas.drawColor(0,PorterDuff.Mode.CLEAR);
                float ratio=bar*200/(size*BattlePaint.W);
                float extent=320;
                if(!lower)for(int n=0;n<Battle.names.length;n++)if(actor.has(n)&&Battle.above(n)){
                    float radius=n==Battle.READY?Battle.READY_IMAGE*BattlePaint.W*ratio*.5f:
                        n==Battle.CHARGE?Battle.CHARGE_DIAMETER*BattlePaint.W*ratio*.5f+4:60;
                    extent=Math.max(extent,Math.abs(head+actor.offset(n))+radius*actor.scale(n)+2);
                }
                float factor=extent/320;
                canvas.save();canvas.scale(1/factor,1/factor,320,320);
                try{painter.paint(canvas,actor,a,head,lower,sign,ratio);}
                finally{canvas.restore();}
                upload(g,cx/w,cy/h,unit*factor);
            }
        }catch(Exception e){
            on=false;Log.e("Garden","overlay",e);
            engine.ui.runOnUiThread(()->{engine.ui.hud.setCharm(false);engine.ui.notice("人像特效不可用，已关闭");});
        }finally{glDisable(GL_BLEND);glViewport(0,0,g.width,g.height);}
    }
    int outW,outH,outX,outY;
    void encoder(Gpu g,int w,int h,int x,int y){
        outX=x;outY=y;
        outW=w;outH=h;
        try{
            Battle state=engine.ui.battle;
            synchronized(state){
                for(int i=0;i<faces.length;i++)paintTarget(g,faces[i],state.actors[i],i);
            }
        }finally{outW=outH=0;}
    }
    void upload(Gpu g,float u,float v,float unit){
            int t=g.rotation;
            float x=t==90?v:t==270?1-v:t==180?1-u:u;
            float y=t==90?1-u:t==270?u:t==180?1-v:v;
            glBindTexture(GL_TEXTURE_2D,texture);
            android.opengl.GLUtils.texSubImage2D(GL_TEXTURE_2D,0,0,0,layer);
            glUseProgram(program);
            glUniform1i(g.loc(program,"rotation"),outW>0?0:g.rotation);
            glUniform1i(g.loc(program,"encoder"),outW>0?1:0);
            glUniform1i(g.loc(program,"mirror"),g.mirror?1:0);
            int side=Math.round(unit*640);
            if(outW>0){
                side=Math.round(unit*640*outW/(g.rotation%180==0?g.width:g.height));
                glViewport(outX+Math.round(u*outW-side*.5f),outY+Math.round((1-v)*outH-side*.5f),side,side);
            }else glViewport(Math.round(x*g.width-side*.5f),Math.round(y*g.height-side*.5f),side,side);
            glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);g.draw();g.verify();
    }
}
