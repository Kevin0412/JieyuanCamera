package cn.jieyuan.camera;

import android.content.*;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.*;
import android.view.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.Executors;

final class Engine {
    final Main ui;
    final Charm charm=new Charm(this);
    final HandlerThread thread=new HandlerThread("GardenGPU");
    final Handler worker;
    final CameraManager manager;
    final ContentResolver storage;
    final java.util.concurrent.ExecutorService writer=Executors.newSingleThreadExecutor();
    volatile boolean closed,compare;
    volatile float amount;
    volatile int screenW,screenH;
    Gpu g;
    CameraDevice camera;
    CameraCaptureSession session;
    CameraCharacteristics caps;
    ImageReader stills;
    Surface surface;
    Size live;
    boolean front,album,shooting,gotFrame;
    int generation,format,displayAtOpen=-1;
    volatile int rotation;
    // Only a replacement surface should inherit the previous lens controls.
    private Lenses.Lens restoreLens;
    private float restoreZoom;
    private int restoreEv;
    private boolean restoreTorch;
    long fpsStart,frames,lastStamp;
    MediaRecorder recorder;
    ParcelFileDescriptor fd;
    Uri videoUri;
    int videoW,videoH;
    Image pending;
    TotalCaptureResult metadata;
    float shotAmount,shotDigital;
    Composition.RunnableOverlay photoLayers;
    boolean flipOutput;

    Engine(Main main,Surface s){
        ui=main;manager=ui.getSystemService(CameraManager.class);storage=ui.getContentResolver();
        thread.start();worker=new Handler(thread.getLooper());surface=s;
        amount=main.intensity();front=main.front;
        restoreLens=main.hud.selected;
        restoreZoom=main.hud.zoom;restoreEv=main.hud.ev;restoreTorch=main.hud.torch;
        post(()->{
            g=new Gpu(ui,s);
            if(main.photo!=null){
                try{load(main.photo);}catch(Exception|OutOfMemoryError ex){
                    ui.runOnUiThread(()->{if(!closed){ui.notice("无法打开这张照片，请选择其他文件");ui.leavePhoto();}});
                }
            }else open(true);
        });
    }
    interface Task{void run()throws Exception;}
    void post(Task t){worker.post(()->{if(closed)return;try{t.run();}catch(Exception|OutOfMemoryError e){error(e);}});}
    void error(Throwable t){
        Log.e("Garden","operation failed",t);
        ui.notice("操作失败 · "+t.getMessage());ui.ready();
    }
    float zoom=1,hardwareMax=1,shotZoom,minimum=1;
    ArrayList<Lenses.Lens> lenses;
    Lenses.Lens lens;
    boolean useRatio;
    void switchLens(int selected){
        if(recorder!=null||shooting||lenses==null||selected>=lenses.size())return;
        lens=lenses.get(selected);try{open(true);}catch(Exception e){fallback(e);}
    }
    void fallback(Exception e){
        Log.w("Garden","Lens configuration",e);
        if(lens!=null&&lens.relative!=1){
            lens=null;ui.notice("系统拒绝此镜头的输出组合，已返回主摄");post(()->open(true));
        }else if(format==ImageFormat.RAW_SENSOR)post(()->open(false));else error(e);
    }
    int ev,focusVersion,shotSerial;
    boolean torch,canTorch,autoFocus;
    MeteringRectangle[] point;
    Rect sensor;
    float deviceZoom(){return Math.min(ui.softwareZoom?1f:hardwareMax,zoom);}
    void configure(CaptureRequest.Builder b){
        float ratio=deviceZoom();
        int dx=(int)(sensor.width()*(1-1/ratio)/2)&~1;
        int dy=(int)(sensor.height()*(1-1/ratio)/2)&~1;
        Rect crop=new Rect(sensor);crop.inset(dx,dy);
        if(useRatio&&Build.VERSION.SDK_INT>=30)b.set(CaptureRequest.CONTROL_ZOOM_RATIO,ratio);
        else b.set(CaptureRequest.SCALER_CROP_REGION,crop);
        b.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,ev);
        if(canTorch)b.set(CaptureRequest.FLASH_MODE,torch?CaptureRequest.FLASH_MODE_TORCH:CaptureRequest.FLASH_MODE_OFF);
        if(autoFocus)b.set(CaptureRequest.CONTROL_AF_MODE,point==null?CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE:CaptureRequest.CONTROL_AF_MODE_AUTO);
        if(point!=null){
            if(caps.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF)>0)b.set(CaptureRequest.CONTROL_AF_REGIONS,point);
            if(caps.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE)>0)b.set(CaptureRequest.CONTROL_AE_REGIONS,point);
        }
    }
    void repeat(boolean trigger)throws CameraAccessException{
        if(session==null)return;
        g.digital=zoom/deviceZoom();
        CaptureRequest.Builder b=camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
        b.addTarget(g.preview);configure(b);
        if(charm.on&&charm.mode>0)b.set(CaptureRequest.STATISTICS_FACE_DETECT_MODE,charm.mode);
        if(trigger&&autoFocus){
            b.set(CaptureRequest.CONTROL_AF_TRIGGER,CaptureRequest.CONTROL_AF_TRIGGER_START);
            session.capture(b.build(),null,worker);
            b.set(CaptureRequest.CONTROL_AF_TRIGGER,CaptureRequest.CONTROL_AF_TRIGGER_IDLE);
        }
        try{session.setRepeatingRequest(b.build(),charm.on&&charm.mode>0?charm.cameraFaces:null,worker);}
        catch(IllegalArgumentException error){
            if(!charm.on||charm.mode==0)throw error;
            charm.mode=0;b.set(CaptureRequest.STATISTICS_FACE_DETECT_MODE,0);
            session.setRepeatingRequest(b.build(),null,worker);
        }
    }
    void controls(float factor,int delta,boolean light){
        post(()->{
            if(session==null)return;
            if(zoom!=factor){point=null;focusVersion++;}
            zoom=factor;ev=delta;torch=light;repeat(false);
        });
    }
    void focus(float x,float y){
        post(()->{
            if(session==null)return;
            float u=front?1-x:x,v=y;
            float px=rotation==90?v:rotation==270?1-v:rotation==180?1-u:u;
            float py=rotation==90?1-u:rotation==270?u:rotation==180?1-v:v;
            float regionScale=useRatio?g.digital:zoom;
            int radius=Math.max(8,(int)(sensor.width()*.055/regionScale));
            int cx=(int)(sensor.centerX()+(px-.5f)*sensor.width()/regionScale);
            int cy=(int)(sensor.centerY()+(py-.5f)*sensor.height()/regionScale);
            cx=Math.max(sensor.left+radius,Math.min(cx,sensor.right-radius));
            cy=Math.max(sensor.top+radius,Math.min(cy,sensor.bottom-radius));
            point=new MeteringRectangle[]{new MeteringRectangle(cx-radius,cy-radius,2*radius,2*radius,950)};
            repeat(true);
            int key=++focusVersion;
            worker.postDelayed(()->{if(!closed&&key==focusVersion)post(()->{point=null;repeat(false);});},3500);
        });
    }
    private int cameraRotation(int display){
        return (caps.get(CameraCharacteristics.SENSOR_ORIENTATION)+(front?display:-display)+360)%360;
    }
    private float previewAspect(){
        return rotation%180==0?(float)live.getWidth()/live.getHeight():(float)live.getHeight()/live.getWidth();
    }
    // Called on the GL thread at a frame boundary. The sensor stream stays in its original orientation.
    private void rotatePreview(){
        int display=ui.displayDegrees;
        if(display==displayAtOpen||shooting||recorder!=null)return;
        displayAtOpen=display;
        rotation=g.rotation=cameraRotation(display);
        charm.version++;charm.next=0;
        float aspect=previewAspect();
        ui.runOnUiThread(()->{
            if(closed||ui.photo!=null)return;
            ui.hud.aspect=aspect;ui.hud.marker=0;
            ui.hud.invalidate();ui.art.invalidate();
        });
    }
    void open(boolean tryRaw)throws Exception{
        releaseCamera();
        album=false;
        if(!ui.allowed(android.Manifest.permission.CAMERA)){ui.notice("请允许使用相机，也可直接导入照片");return;}
        if(lens==null){
            lenses=Lenses.find(manager,front);
            for(Lenses.Lens option:lenses)if(option.relative==1){lens=option;break;}
            if(restoreLens!=null)for(Lenses.Lens option:lenses){
                if(option.device.equals(restoreLens.device)&&Objects.equals(option.physical,restoreLens.physical)){
                    lens=option;break;
                }
            }
        }
        if(lens==null){if(front){ui.front=front=false;open(true);return;}throw new IOException("无可用镜头");}
        String id=lens.device;
        caps=lens.info;charm.configure(caps);
        Log.i("Garden","routes="+lenses.size()+" camera="+id+" physical="+lens.physical);
        displayAtOpen=ui.displayDegrees;
        rotation=cameraRotation(displayAtOpen);
        g.rotation=rotation;g.mirror=front;
        StreamConfigurationMap map=caps.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
        format=ImageFormat.YUV_420_888;
        for(int key:caps.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES))
            if(tryRaw&&lens.physical==null&&key==CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW&&map.getOutputSizes(ImageFormat.RAW_SENSOR)!=null
                    &&caps.get(CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT)<=3)format=ImageFormat.RAW_SENSOR;
        Size big=largest(map.getOutputSizes(format));
        double aspect=(double)big.getWidth()/big.getHeight(),best=1e6;
        for(Size s:map.getOutputSizes(SurfaceTexture.class)){
            double cost=Math.abs((double)s.getWidth()/s.getHeight()-aspect)*4000+Math.abs(s.getWidth()-1280);
            if(cost<best){best=cost;live=s;}
        }
        String label=(format==ImageFormat.RAW_SENSOR?"RAW":"YUV")+"  ·  "+big;
        Log.i("Garden","lens="+id+" live="+live+" rotation="+rotation+" photo="+label);
        ui.info(label);
        zoom=g.digital=1;ev=0;torch=false;point=null;focusVersion++;
        sensor=caps.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
        hardwareMax=caps.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
        minimum=1;useRatio=false;
        if(Build.VERSION.SDK_INT>=30&&lens.physical==null&&format!=ImageFormat.RAW_SENSOR){
            Range<Float> ratios=caps.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
            if(ratios!=null){minimum=ratios.getLower();hardwareMax=ratios.getUpper();useRatio=true;}
        }
        canTorch=Boolean.TRUE.equals(caps.get(CameraCharacteristics.FLASH_INFO_AVAILABLE));
        autoFocus=false;
        for(int m:caps.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES))if(m==4)autoFocus=true;
        Range<Integer> range=caps.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);
        float step=caps.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP).floatValue();
        if(restoreLens!=null&&lens.device.equals(restoreLens.device)&&Objects.equals(lens.physical,restoreLens.physical)){
            zoom=Math.max(minimum,Math.min(Math.max(4,hardwareMax),restoreZoom));
            ev=range.clamp(restoreEv);torch=canTorch&&restoreTorch;
        }
        restoreLens=null;
        float aspectShown=previewAspect();
        int token=generation;
        ui.runOnUiThread(()->{
            if(closed||generation!=token)return;
            ui.hud.setup(this,aspectShown,range.getLower(),range.getUpper(),step);
        });
        g.newInput();
        g.input.setOnFrameAvailableListener(t->{if(t==g.input)frame();},worker);
        g.input.setDefaultBufferSize(live.getWidth(),live.getHeight());
        stills=ImageReader.newInstance(big.getWidth(),big.getHeight(),format,2);
        stills.setOnImageAvailableListener(reader->{
            if(token!=generation||closed)return;
            Image im=reader.acquireLatestImage();if(im==null)return;
            if(!shooting){im.close();return;}
            pending=im;process();
        },worker);
        manager.openCamera(id,new CameraDevice.StateCallback(){
            public void onOpened(CameraDevice d){
                if(closed||generation!=token){d.close();return;}
                camera=d;
                try{
                    CameraCaptureSession.StateCallback callback=new CameraCaptureSession.StateCallback(){
                        public void onConfigured(CameraCaptureSession cs){
                            if(closed||generation!=token){cs.close();return;}
                            try{
                                session=cs;
                                repeat(false);
                            }catch(Exception e){error(e);}
                        }
                        public void onConfigureFailed(CameraCaptureSession cs){
                            if(closed||token!=generation)return;
                            fallback(new IOException("相机流组合不可用"));
                        }
                    };
                    if(lens.physical==null)camera.createCaptureSession(Arrays.asList(g.preview,stills.getSurface()),callback,worker);
                    else {
                        OutputConfiguration a=new OutputConfiguration(g.preview),b=new OutputConfiguration(stills.getSurface());
                        a.setPhysicalCameraId(lens.physical);b.setPhysicalCameraId(lens.physical);
                        camera.createCaptureSession(new SessionConfiguration(SessionConfiguration.SESSION_REGULAR,Arrays.asList(a,b),worker::post,callback));
                    }
                }catch(Exception e){fallback(e);}
            }
            public void onDisconnected(CameraDevice d){d.close();if(token==generation)ui.notice("镜头已断开");}
            public void onError(CameraDevice d,int e){d.close();if(token==generation)error(new IOException("镜头 "+e));}
        },worker);
    }
    Size largest(Size[] sizes){
        return Collections.max(Arrays.asList(sizes),Comparator.comparingLong(s->(long)s.getWidth()*s.getHeight()));
    }
    void frame(){
        if(closed||camera==null||album)return;
        try{
            rotatePreview();
            g.frame(live.getWidth(),live.getHeight());
            gotFrame=true;
            if(charm.on)charm.track(g);
            g.grade(amount);
            if(charm.on&&(g.movie==null||!front||ui.selfieMirror))charm.blend(g,charm.faces,ui.battle);
            if(g.movie!=null){
                boolean reverse=front&&!ui.selfieMirror;
                long stamp=Math.max(System.nanoTime(),lastStamp+1);
                try{
                    if(reverse)g.mirror=false;
                    g.display(g.movie,videoW,videoH,false,stamp,reverse&&charm.on?charm:null);
                    lastStamp=stamp;
                }finally{g.mirror=front;}
                if(reverse&&charm.on){
                    g.target(g.result,g.filter);
                    charm.blend(g,charm.faces,ui.battle);
                }
            }
            display();
            long now=SystemClock.elapsedRealtime();
            if(fpsStart==0)fpsStart=now;
            if(++frames>=60){
                Log.i("Garden","fps="+(frames-1)*1000f/(now-fpsStart)+" recording="+(recorder!=null));
                frames=0;fpsStart=0;
            }
        }catch(Exception e){if(!closed){error(e);releaseCamera();}}
    }
    void display(){g.display(g.window,screenW,screenH,compare,0,null);}
    final java.util.concurrent.atomic.AtomicBoolean refreshQueued=new java.util.concurrent.atomic.AtomicBoolean();
    void gradeAlbum(){
        g.grade(amount);
        if(charm.on)charm.blend(g,charm.faces,ui.battle);
    }
    void refresh(){if(refreshQueued.compareAndSet(false,true))post(()->{refreshQueued.set(false);if(album&&gotFrame){if(!applied.equals(ui.crop))uploadAlbum(small);gradeAlbum();display();}});}
    volatile Bitmap small;
    volatile RectF applied=CropEditor.full();
    void uploadAlbum(Bitmap image){
        applied=ui.crop;
        g.album(image,applied);
        if(image==small){
            float ratio=(float)g.width/g.height;
            ui.runOnUiThread(()->{if(!closed){ui.art.aspect=ratio;ui.art.invalidate();ui.hud.invalidate();}});
        }
    }
    Charm.Anchor project(Charm.Anchor face){
        if(!album||face==null||small==null)return face;
        RectF r=applied;
        float aspect=(float)small.getWidth()/small.getHeight();
        float width=face.width*Math.min(1,aspect)/CropEditor.factor(r,aspect);
        Charm.Anchor result=new Charm.Anchor((face.x-r.left)/r.width(),(face.y-r.top)/r.height(),
            width,face.roll,face.yaw,face.eyeX,face.eyeY);
        result.poseTime=face.poseTime;result.below=face.below;result.across=face.across;
        return result;
    }
    Uri imported;
    Bitmap decode(Uri uri,boolean preview)throws IOException{
        Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(storage,uri),(decoder,info,source)->{
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
            Size s=info.getSize();double scale=Math.min(1,(preview?1280.:6000.)/Math.max(s.getWidth(),s.getHeight()));
            scale=Math.min(scale,Math.sqrt(24000000./s.getWidth()/s.getHeight()));
            int outW=Math.max(1,(int)Math.round(s.getWidth()*scale)),outH=Math.max(1,(int)Math.round(s.getHeight()*scale));
            if(scale<1)decoder.setTargetSize(outW,outH);
            if(preview)ui.info("相册 · "+s.getWidth()+"×"+s.getHeight());
        });
        if(b.getConfig()!=Bitmap.Config.ARGB_8888)b=b.copy(Bitmap.Config.ARGB_8888,false);
        return b;
    }
    void load(Uri uri)throws Exception{
        small=decode(uri,true);imported=uri;
        releaseCamera();album=true;rotation=0;charm.on=ui.hud.charm;uploadAlbum(small);charm.analyzeAlbum(small);gotFrame=true;

        gradeAlbum();display();
    }
    void export(Composition.RunnableOverlay layers)throws Exception{
        if(!album||!gotFrame){ui.ready();return;}
        try{
            Bitmap full=decode(imported,false);
            uploadAlbum(full);full.recycle();
            gradeAlbum();
            Bitmap output=layers.finish(g.pixels(),false);save(output,0,false,null);
        }finally{
            if(!closed){uploadAlbum(small);gradeAlbum();display();}
        }
    }
    void saveFrame(){
        g.mirror=flipOutput;
        try{
            g.grade(shotAmount);
            charm.blend(g,charm.shutter,charm.snapshot);
            save(g.pixels(),rotation,flipOutput,photoLayers);
        }finally{g.mirror=front;photoLayers=null;}
    }
    void snap(Composition.RunnableOverlay layers)throws Exception{
        if(album){ui.ready();return;}
        if(session==null||!gotFrame){ui.ready();ui.notice("镜头启动中");return;}
        if(shooting)return;
        metadata=null;shotAmount=amount;photoLayers=layers;flipOutput=front&&ui.selfieMirror;charm.freeze();
        CaptureRequest.Builder b=camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
        configure(b);shotZoom=zoom;shotDigital=g.digital;b.addTarget(stills.getSurface());
        int token=generation;
        session.capture(b.build(),new CameraCaptureSession.CaptureCallback(){
            public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest q,TotalCaptureResult r){
                if(token!=generation||!shooting)return;metadata=r;
                Long timestamp=r.get(CaptureResult.SENSOR_TIMESTAMP);
                if(timestamp!=null&&timestamp<0&&pending==null&&format==ImageFormat.YUV_420_888
                        &&stills.getWidth()==g.width&&stills.getHeight()==g.height){
                    // Camera3 rejects negative timestamps before ImageReader delivery (emulator imagefile).
                    // Only accept a substitute when it is already at full still resolution.
                    Log.w("Garden","Negative timestamp, using equal-size "+g.width+"x"+g.height+" surface");
                    shooting=false;metadata=null;
                    try{saveFrame();}catch(Exception|OutOfMemoryError e){error(e);}
                }else process();
            }
            public void onCaptureFailed(CameraCaptureSession s,CaptureRequest q,CaptureFailure f){
                if(token==generation){if(pending!=null)pending.close();pending=null;shooting=false;error(new IOException("拍照失败"));}
            }
        },worker);
        shooting=true;int serial=++shotSerial;
        worker.postDelayed(()->{if(token==generation&&serial==shotSerial&&shooting){releaseCamera();error(new IOException("拍照超时"));post(()->open(false));}},6500);
    }
    void process(){
        if(pending==null||metadata==null)return;
        long start=SystemClock.elapsedRealtime();
        try(Image im=pending){
            if(format==ImageFormat.RAW_SENSOR)g.raw(im,caps,metadata,shotZoom);else {
                float previous=g.digital;
                g.digital=shotDigital;
                try{g.still(im);}finally{g.digital=previous;}
            }
            saveFrame();
            Log.i("Garden","photo render/read "+(SystemClock.elapsedRealtime()-start)+" ms");
        }catch(Exception|OutOfMemoryError e){
            if(format==ImageFormat.RAW_SENSOR){
                Log.w("Garden","RAW unavailable",e);ui.notice("RAW 不可用，已切至 YUV，请重新拍摄");post(()->open(false));ui.ready();
            }else error(e);
        }finally{pending=null;metadata=null;shooting=false;}
    }
    Uri create(boolean video)throws IOException{
        ContentValues values=new ContentValues();
        values.put("_display_name","JY_"+System.currentTimeMillis()+(video?".mp4":".jpg"));
        values.put("mime_type",video?"video/mp4":"image/jpeg");
        values.put("relative_path",(video?"Movies":"Pictures")+"/Jieyuan");
        values.put("is_pending",1);
        Uri u=storage.insert(video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
        if(u==null)throw new IOException("无法创建文件");return u;
    }
    void finish(Uri uri){
        ContentValues values=new ContentValues();values.put("is_pending",0);
        storage.update(uri,values,null,null);
    }
    void save(Bitmap b,int angle,boolean flip,Composition.RunnableOverlay layers){
        boolean reverse=front&&!flip;
        writer.execute(()->{
            Uri u=null;
            try{
                Matrix m=new Matrix();m.postRotate(angle);if(flip)m.postScale(-1,1);
                Bitmap image=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,false);
                if(layers!=null){
                    if(!image.isMutable())image=image.copy(Bitmap.Config.ARGB_8888,true);
                    image=layers.finish(image,reverse);
                }
                u=create(false);
                try(OutputStream out=storage.openOutputStream(u)){
                    if(!image.compress(Bitmap.CompressFormat.JPEG,97,out))throw new IOException("编码错误");
                }
                finish(u);Log.i("Garden","saved "+image.getWidth()+"x"+image.getHeight()+" "+u);
                image.recycle();if(album&&!closed)ui.savedCopy();else ui.notice("已保存至相册 · 界园");
            }catch(Exception|OutOfMemoryError e){if(u!=null)storage.delete(u,null,null);error(e);}
            finally{b.recycle();ui.ready();}
        });
    }
    void record()throws Exception{
        if(recorder!=null){stopRecord();return;}
        if(!gotFrame||session==null){ui.ready();ui.notice("镜头启动中");return;}
        boolean audio=ui.allowed(android.Manifest.permission.RECORD_AUDIO);
        videoW=rotation%180==0?live.getWidth():live.getHeight();
        videoH=rotation%180==0?live.getHeight():live.getWidth();
        try{
            videoUri=create(true);fd=storage.openFileDescriptor(videoUri,"rw");
            recorder=new MediaRecorder();
            if(audio)recorder.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(videoW,videoH);recorder.setVideoFrameRate(30);recorder.setVideoEncodingBitRate(14000000);
            if(audio){recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioSamplingRate(48000);recorder.setAudioEncodingBitRate(128000);}
            recorder.setOutputFile(fd.getFileDescriptor());recorder.prepare();
            g.movie=g.surface(recorder.getSurface());g.check(g.movie!=android.opengl.EGL14.EGL_NO_SURFACE);
            recorder.start();lastStamp=0;frames=0;fpsStart=0;ui.recording(true);
            if(!audio)ui.notice("未授权麦克风，本次录像无声");
        }catch(Exception e){cleanup(false);throw e;}
    }
    void cleanup(boolean ok){
        if(g!=null)g.stopMovie();
        if(recorder!=null)recorder.release();recorder=null;
        try{if(fd!=null)fd.close();}catch(IOException ignored){}fd=null;
        if(videoUri!=null){if(ok)finish(videoUri);else storage.delete(videoUri,null,null);}videoUri=null;
        ui.recording(false);
    }
    void stopRecord(){
        boolean ok=false;
        try{recorder.stop();ok=true;ui.notice("录像已保存");}
        catch(RuntimeException e){error(e);}
        finally{cleanup(ok);}
    }
    void releaseCamera(){
        generation++;focusVersion++;gotFrame=false;frames=0;fpsStart=0;
        if(recorder!=null)stopRecord();
        if(session!=null)session.close();session=null;
        if(camera!=null)camera.close();camera=null;
        if(pending!=null)pending.close();pending=null;shooting=false;
        if(stills!=null)stills.close();stills=null;
    }
    void close(){
        closed=true;
        worker.post(()->{releaseCamera();if(g!=null)g.close();if(small!=null)small.recycle();charm.close();writer.shutdown();thread.quitSafely();});
        // A replacement EGL context must not attach while the old surface is still bound.
        try{thread.join(600);}catch(InterruptedException e){Thread.currentThread().interrupt();}
    }
}
