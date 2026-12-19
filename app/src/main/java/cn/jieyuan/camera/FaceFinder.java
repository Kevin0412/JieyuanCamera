package cn.jieyuan.camera;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.tensorflow.lite.Interpreter;

/** Short-range BlazeFace. Input and output use upright, unmirrored image coordinates. */
final class FaceFinder implements AutoCloseable {
    static final int N=128;
    final Interpreter model;
    final Bitmap input=Bitmap.createBitmap(N,N,Bitmap.Config.ARGB_8888);
    final Canvas canvas=new Canvas(input);
    final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    final int[] rgb=new int[N*N];
    final ByteBuffer tensor=ByteBuffer.allocateDirect(N*N*12).order(ByteOrder.nativeOrder());
    final float[][][] boxes=new float[1][896][16],scores=new float[1][896][1];
    final Map<Integer,Object> results=new HashMap<>();
    FaceFinder(Context context)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(InputStream stream=context.getAssets().open("face.tflite")){
            byte[] buf=new byte[8192];int len;
            while((len=stream.read(buf))!=-1)bytes.write(buf,0,len);
        }
        ByteBuffer data=ByteBuffer.allocateDirect(bytes.size()).order(ByteOrder.nativeOrder());
        data.put(bytes.toByteArray()).rewind();
        model=new Interpreter(data,new Interpreter.Options().setNumThreads(2));
        int main=model.getOutputTensor(0).shape()[2]==16?0:1;
        results.put(main,boxes);results.put(1-main,scores);
    }
    static final class Box {
        float score;
        float[] p=new float[16];
        Box(int index,float confidence,float[] offsets){
            score=confidence;
            int grid=index<512?16:8;
            int cell=grid==16?index/2:(index-512)/6;
            float x=(cell%grid+.5f)*N/grid,y=(cell/grid+.5f)*N/grid;
            for(int i=0;i<16;i+=2){
                p[i]=offsets[i]+(i==2?0:x);p[i+1]=offsets[i+1]+(i==2?0:y);
            }
        }
        boolean same(Box b){
            float dx=Math.abs(p[0]-b.p[0]),dy=Math.abs(p[1]-b.p[1]);
            float overlap=Math.max(0,Math.min(Math.min(p[2],b.p[2]),(p[2]+b.p[2])*.5f-dx))
                *Math.max(0,Math.min(Math.min(p[3],b.p[3]),(p[3]+b.p[3])*.5f-dy));
            return overlap>.30f*(p[2]*p[3]+b.p[2]*b.p[3]-overlap);
        }
    }
    ArrayList<Charm.Anchor> find(Bitmap src,int angle,boolean mirror){
        float w=angle%180==0?src.getWidth():src.getHeight(),h=angle%180==0?src.getHeight():src.getWidth();
        float scale=N/Math.max(w,h),sw=w*scale,sh=h*scale;
        canvas.drawColor(Color.BLACK);canvas.save();canvas.translate(64,64);canvas.scale(scale,scale);
        canvas.rotate(angle);canvas.drawBitmap(src,-src.getWidth()/2f,-src.getHeight()/2f,paint);canvas.restore();
        input.getPixels(rgb,0,N,0,0,N,N);tensor.clear();
        for(int p:rgb)for(int shift=16;shift>=0;shift-=8)tensor.putFloat(((p>>shift)&255)/127.5f-1);
        tensor.rewind();model.runForMultipleInputsOutputs(new Object[]{tensor},results);
        ArrayList<Box> detected=new ArrayList<>();
        for(int i=0;i<896;i++){
            float logit=scores[0][i][0];if(logit<.20f)continue;
            detected.add(new Box(i,(float)(1/(1+Math.exp(-logit))),boxes[0][i]));
        }
        detected.sort((a,b)->Float.compare(b.score,a.score));
        ArrayList<Charm.Anchor> found=new ArrayList<>();
        while(!detected.isEmpty()&&found.size()<4){
            Box top=detected.remove(0);
            float mass=top.score;float[] p=top.p.clone();
            for(int j=0;j<16;j++)p[j]*=mass;
            for(Iterator<Box> it=detected.iterator();it.hasNext();){
                Box b=it.next();if(!b.same(top))continue;
                mass+=b.score;for(int j=0;j<16;j++)p[j]+=b.p[j]*b.score;it.remove();
            }
            for(int j=0;j<16;j++)p[j]/=mass;
            float dx=p[6]-p[4],dy=p[7]-p[5],eye=(float)Math.hypot(dx,dy);
            if(eye<2||p[2]<7)continue;
            float ex=(p[4]+p[6])/2,ey=(p[5]+p[7])/2;
            float u=.5f+(p[0]-64)/sw,v=.5f+(p[1]-64)/sh;
            if(u<0||v<0||u>1||v>1)continue;
            float x=angle==90?v:angle==270?1-v:angle==180?1-u:u;
            float y=angle==90?1-u:angle==270?u:angle==180?1-v:v;
            float roll=(float)Math.toDegrees(Math.atan2(dy,dx));
            float yaw=((p[8]-ex)*dx+(p[9]-ey)*dy)/(eye*eye);
            float sign=mirror?-1:1;
            found.add(new Charm.Anchor(x,y,p[2]/Math.min(sw,sh),sign*roll,sign*Math.max(-.7f,Math.min(.7f,yaw)),
                sign*(ex-p[0])/p[2],(ey-p[1])/p[2]));
        }
        return found;
    }
    public void close(){model.close();}
}
