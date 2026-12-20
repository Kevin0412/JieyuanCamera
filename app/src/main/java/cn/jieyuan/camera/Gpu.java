package cn.jieyuan.camera;

import android.graphics.*;
import android.view.Surface;
import android.opengl.*;
import android.media.Image;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.util.Log;
import java.io.*;
import java.nio.*;
import static android.opengl.EGL14.*;
import static android.opengl.GLES30.*;

final class Gpu {
    final Main ui;
    EGLDisplay display;
    EGLConfig config;
    EGLContext context;
    EGLSurface window, movie;
    int external, camera, filter, show, yuv, raw, fb, source, result, width, height;
    float digital=1; int rotation; boolean mirror, high;
    SurfaceTexture input;
    Surface preview;
    final float[] matrix=new float[16];
    Gpu(Main m, Surface s) throws Exception {
        ui=m;
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
        check(eglInitialize(display,null,0,null,0));
        int[] attrs={EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_RENDERABLE_TYPE,64,0x3142,1,EGL_NONE};
        EGLConfig[] ca=new EGLConfig[1];
        check(eglChooseConfig(display,attrs,0,ca,0,1,new int[1],0));
        config=ca[0];
        context=eglCreateContext(display,config,EGL_NO_CONTEXT,new int[]{EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},0);
        window=surface(s); bind(window);
        Log.i("Garden","GPU "+glGetString(GL_RENDERER));
        filter=program(read("head")+read("garden")+read("tail"));
        show=program(read("display")); camera=program(read("camera")); yuv=program(read("yuv"));
        int[] id=new int[1];glGenFramebuffers(1,id,0);fb=id[0];
    }
    void newInput(){
        if(input!=null){
            input.setOnFrameAvailableListener(null);preview.release();input.release();
            glDeleteTextures(1,new int[]{external},0);
        }
        external=texture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GL_LINEAR);
        input=new SurfaceTexture(external); preview=new Surface(input);
    }
    EGLSurface surface(Surface s){return eglCreateWindowSurface(display,config,s,new int[]{EGL_NONE},0);}
    void bind(EGLSurface s){check(eglMakeCurrent(display,s,s,context));}
    void check(boolean ok){if(!ok)throw new IllegalStateException("EGL "+Integer.toHexString(eglGetError()));}
    void verify(){int e=glGetError();if(e!=0)throw new IllegalStateException("GL "+Integer.toHexString(e));}
    String read(String name) throws IOException {
        try(InputStream f=ui.getAssets().open(name+".glsl");ByteArrayOutputStream buf=new ByteArrayOutputStream()){
            byte[] a=new byte[4096];int n;while((n=f.read(a))!=-1)buf.write(a,0,n);
            return buf.toString("UTF-8");
        }
    }
    int compile(int type,String text){
        int s=glCreateShader(type);glShaderSource(s,text);glCompileShader(s);
        int[] ok=new int[1];glGetShaderiv(s,GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalArgumentException(glGetShaderInfoLog(s));return s;
    }
    int program(String code)throws IOException{
        int p=glCreateProgram(),v=compile(GL_VERTEX_SHADER,read("vertex")),f=compile(GL_FRAGMENT_SHADER,code);
        glAttachShader(p,v);glAttachShader(p,f);glLinkProgram(p);glDeleteShader(v);glDeleteShader(f);
        int[] ok=new int[1];glGetProgramiv(p,GL_LINK_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalArgumentException(glGetProgramInfoLog(p));return p;
    }
    int texture(int t,int sampling){
        int[] id=new int[1];glGenTextures(1,id,0);glBindTexture(t,id[0]);
        glTexParameteri(t,GL_TEXTURE_MIN_FILTER,sampling);glTexParameteri(t,GL_TEXTURE_MAG_FILTER,sampling);
        glTexParameteri(t,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(t,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        return id[0];
    }
    void size(int w,int h,boolean hdr){
        if(w==width&&h==height&&hdr==high)return;
        glDeleteTextures(2,new int[]{source,result},0);width=w;height=h;high=hdr;
        glActiveTexture(GL_TEXTURE0);
        source=texture(GL_TEXTURE_2D,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        glTexImage2D(GL_TEXTURE_2D,0,hdr?GL_RGBA16F:GL_RGBA8,w,h,0,GL_RGBA,hdr?GL_HALF_FLOAT:GL_UNSIGNED_BYTE,null);
        result=texture(GL_TEXTURE_2D,GL_LINEAR);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,null);
        verify();
    }
    void target(int tex,int program){
        glBindFramebuffer(GL_FRAMEBUFFER,fb);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,tex,0);
        if(glCheckFramebufferStatus(GL_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("FBO");
        glViewport(0,0,width,height);glUseProgram(program);
    }
    int loc(int p,String k){return glGetUniformLocation(p,k);}
    void draw(){glDrawArrays(GL_TRIANGLES,0,3);}
    void frame(int w,int h){
        input.updateTexImage();input.getTransformMatrix(matrix);
        size(w,h,false);target(source,camera);
        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,external);
        glUniform1f(loc(camera,"digital"),digital);
        glUniformMatrix4fv(loc(camera,"transform"),1,false,matrix,0);draw();
        mip();
    }
    void mip(){
        glBindFramebuffer(GL_FRAMEBUFFER,0);glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D,source);glGenerateMipmap(GL_TEXTURE_2D);verify();
    }
    void album(Bitmap b,RectF region){
        Rect rect=CropEditor.pixels(region,b);
        rotation=0;mirror=false;size(rect.width(),rect.height(),false);
        glBindTexture(GL_TEXTURE_2D,source);
        ByteBuffer block=ByteBuffer.allocateDirect(width*4*64).order(ByteOrder.nativeOrder());
        int[] pixels=new int[width*64];
        for(int y=0;y<height;y+=64){
            int rows=Math.min(64,height-y);
            b.getPixels(pixels,0,width,rect.left,rect.top+y,width,rows);
            block.clear();
            for(int i=0;i<rows*width;i++){
                int p=pixels[i];block.putInt((p&0xff00ff00)|((p>>>16)&255)|((p&255)<<16));
            }
            block.flip();glTexSubImage2D(GL_TEXTURE_2D,0,0,y,width,rows,GL_RGBA,GL_UNSIGNED_BYTE,block);
        }
        mip();
    }
    void grade(float amount){
        target(result,filter);glBindTexture(GL_TEXTURE_2D,source);
        glUniform1f(loc(filter,"strength"),amount);float[] params=ui.tune;
        glUniform1f(loc(filter,"grain"),1+params[4]);
        glUniform4fv(loc(filter,"tuning"),1,params,0);
        glUniform2f(loc(filter,"dimensions"),width,height);draw();verify();
    }
    void display(EGLSurface output,int w,int h,boolean original,long stamp,Charm overlay){
        if(w<=0||h<=0)return;
        bind(output);glBindFramebuffer(GL_FRAMEBUFFER,0);
        glClearColor(.027f,.065f,.064f,1);glClear(GL_COLOR_BUFFER_BIT);
        int inset=output==window?Math.min(h-1,ui.previewInset):0;
        h-=inset;
        float aspect=rotation%180==0?(float)width/height:(float)height/width;
        int sw=Math.min(w,Math.round(h*aspect)),sh=Math.min(h,Math.round(w/aspect));
        int frame=original?0:ui.art.frameStyle;
        int dx=Composition.margin(sw,frame),dy=Composition.margin(sh,frame);
        glViewport((w-sw)/2+dx,inset+(h-sh)/2+dy,sw-2*dx,sh-2*dy);glUseProgram(show);
        glUniform1i(loc(show,"rotation"),rotation);
        glUniform1i(loc(show,"mirror"),mirror?1:0);
        glBindTexture(GL_TEXTURE_2D,original?source:result);draw();
        if(output==movie){
            if(overlay!=null){
                overlay.encoder(this,sw-2*dx,sh-2*dy,dx,dy);
            }
            glViewport((w-sw)/2,(h-sh)/2,sw,sh);glUseProgram(show);
            drawStickers(w,h);
            EGLExt.eglPresentationTimeANDROID(display,output,stamp);
        }
        check(eglSwapBuffers(display,output));
    }
    // Encoder-only pass in upright display coordinates. Preview uses the interactive View.
    private Composition.RunnableOverlay cached;
    private Bitmap decals;
    private int decalTex;
    private boolean reversed;
    void drawStickers(int w,int h){
        Composition.RunnableOverlay layers=ui.art.live;
        if(layers==null){cached=null;return;}
        if(decalTex==0)decalTex=texture(GL_TEXTURE_2D,GL_LINEAR);
        glBindTexture(GL_TEXTURE_2D,decalTex);
        boolean reverse=ui.front&&!mirror;
        if(reversed!=reverse||cached!=layers||decals==null||decals.getWidth()!=w||decals.getHeight()!=h){
            boolean allocate=decals==null||decals.getWidth()!=w||decals.getHeight()!=h;
            if(allocate)decals=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            else decals.eraseColor(Color.TRANSPARENT);
            layers.draw(decals,reverse);reversed=reverse;
            if(allocate)GLUtils.texImage2D(GL_TEXTURE_2D,0,decals,0);
            else GLUtils.texSubImage2D(GL_TEXTURE_2D,0,0,0,decals);
            cached=layers;
        }
        glUniform1i(loc(show,"rotation"),0);glUniform1i(loc(show,"mirror"),0);
        glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);draw();glDisable(GL_BLEND);verify();
    }
    Bitmap pixels(){
        target(result,filter);
        ByteBuffer data=ByteBuffer.allocateDirect(width*height*4);
        glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,data);verify();
        Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);b.copyPixelsFromBuffer(data);
        return b;
    }
    // Upload padded and interleaved Camera2 planes without a JPEG round trip.
    void still(Image im)throws Exception{
        int w=im.getWidth(),h=im.getHeight();
        size(w,h,false);target(source,yuv);glUniform1f(loc(yuv,"digital"),digital);
        int[] ids=new int[3];glPixelStorei(GL_UNPACK_ALIGNMENT,1);
        for(int i=0;i<3;i++){
            Image.Plane p=im.getPlanes()[i];
            int a=i==0?w:w/2,b=i==0?h:h/2,dx=p.getPixelStride(),dy=p.getRowStride();
            ByteBuffer data=p.getBuffer();
            glActiveTexture(GL_TEXTURE0+i);ids[i]=texture(GL_TEXTURE_2D,GL_LINEAR);
            glTexImage2D(GL_TEXTURE_2D,0,GL_R8,a,b,0,GL_RED,GL_UNSIGNED_BYTE,null);
            ByteBuffer block=ByteBuffer.allocateDirect(a*64);
            byte[] row=new byte[dy];
            for(int y=0;y<b;y+=64){
                int count=Math.min(64,b-y);block.clear();
                for(int j=y;j<y+count;j++){
                    int offset=j*dy;data.limit(offset+(a-1)*dx+1);data.position(offset);
                    if(dx==1)block.put(data);
                    else{
                        data.get(row,0,(a-1)*dx+1);
                        for(int x=0;x<a;x++)block.put(row[x*dx]);
                    }
                }
                block.flip();glTexSubImage2D(GL_TEXTURE_2D,0,0,y,a,count,GL_RED,GL_UNSIGNED_BYTE,block);
            }
            glUniform1i(loc(yuv,"plane"+i),i);
        }
        draw();glDeleteTextures(3,ids,0);mip();
    }
    void raw(Image im,CameraCharacteristics c,TotalCaptureResult r,float zoom)throws Exception{
        if(raw==0)raw=program(read("raw"));
        Rect a=c.get(CameraCharacteristics.SENSOR_INFO_PRE_CORRECTION_ACTIVE_ARRAY_SIZE);
        int cf=c.get(CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT);
        int white=c.get(CameraCharacteristics.SENSOR_INFO_WHITE_LEVEL);
        BlackLevelPattern bp=c.get(CameraCharacteristics.SENSOR_BLACK_LEVEL_PATTERN);
        float[] black=r.get(CaptureResult.SENSOR_DYNAMIC_BLACK_LEVEL);
        if(black==null){
            black=new float[4];for(int i=0;i<4;i++)black[i]=bp.getOffsetForIndex(i%2,i/2);
        }
        RggbChannelVector wb=r.get(CaptureResult.COLOR_CORRECTION_GAINS);
        ColorSpaceTransform cc=r.get(CaptureResult.COLOR_CORRECTION_TRANSFORM);
        if(wb==null||cc==null||cf>3)throw new IOException("RAW metadata");
        float[] gains=new float[4],mat=new float[9];
        for(int i=0;i<4;i++)gains[i]=wb.getComponent(i==cf?0:i==(3-cf)?3:1+i/2);
        for(int i=0;i<9;i++)mat[i]=cc.getElement(i/3,i%3).floatValue();
        size(a.width(),a.height(),true);target(source,raw);
        glUniformMatrix3fv(loc(raw,"correction"),1,false,mat,0);
        glUniform4fv(loc(raw,"gains"),1,gains,0);glUniform4fv(loc(raw,"black"),1,black,0);
        glUniform2i(loc(raw,"red"),cf%2,cf/2);glUniform1f(loc(raw,"digital"),zoom);
        glUniform2f(loc(raw,"origin"),a.left+a.width()*.5f*(1-1/zoom),a.top+a.height()*.5f*(1-1/zoom));
        glUniform1f(loc(raw,"white"),white);glUniform1f(loc(raw,"exposure"),1.f);
        int tex=texture(GL_TEXTURE_2D,GL_NEAREST);
        Image.Plane p=im.getPlanes()[0];
        glPixelStorei(GL_UNPACK_ALIGNMENT,1);
        int w=im.getWidth(),h=im.getHeight();
        glTexImage2D(GL_TEXTURE_2D,0,GL_RG8,w,h,0,GL_RG,GL_UNSIGNED_BYTE,null);
        ByteBuffer bytes=p.getBuffer(),block=ByteBuffer.allocateDirect(2*w*64);
        for(int y=0;y<h;y+=64){
            int rows=Math.min(64,h-y);
            block.clear();
            for(int j=0;j<rows;j++){
                int offset=(y+j)*p.getRowStride();
                bytes.limit(offset+2*w);bytes.position(offset);block.put(bytes);
            }
            block.flip();glTexSubImage2D(GL_TEXTURE_2D,0,0,y,w,rows,GL_RG,GL_UNSIGNED_BYTE,block);
        }
        verify();Log.i("Garden","raw uploaded");draw();verify();
        Log.i("Garden","raw reconstructed");glDeleteTextures(1,new int[]{tex},0);mip();
    }
    void stopMovie(){cached=null;decals=null;if(movie!=null){bind(window);eglDestroySurface(display,movie);movie=null;}}
    void close(){
        if(input!=null){preview.release();input.release();}
        eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
        eglDestroySurface(display,window);eglDestroyContext(display,context);eglReleaseThread();eglTerminate(display);
    }
}
