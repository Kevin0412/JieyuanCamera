package cn.jieyuan.camera;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import java.io.*;
import java.nio.*;
import java.util.ArrayList;
import org.tensorflow.lite.*;

/** CPU only. A single-person crop is accepted only if its nose matches the tracked face. */
final class PoseFinder implements AutoCloseable {
    static final int N=192;
    final Interpreter model;
    final Bitmap input=Bitmap.createBitmap(N,N,Bitmap.Config.ARGB_8888);
    final Canvas canvas=new Canvas(input);
    final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    final int[] pixels=new int[N*N];
    final float[][][][] joints=new float[1][1][17][3];
    final ByteBuffer tensor;
    final boolean ints;
    int turn;
    PoseFinder(Context context)throws IOException{
        try(InputStream in=context.getAssets().open("pose.tflite")){
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] buf=new byte[8192];int len;
            while((len=in.read(buf))!=-1)bytes.write(buf,0,len);
            ByteBuffer data=ByteBuffer.allocateDirect(bytes.size()).order(ByteOrder.nativeOrder());
            data.put(bytes.toByteArray()).rewind();
            model=new Interpreter(data,new Interpreter.Options().setNumThreads(2));
        }
        ints=model.getInputTensor(0).dataType()==DataType.INT32;
        tensor=ByteBuffer.allocateDirect(model.getInputTensor(0).numBytes()).order(ByteOrder.nativeOrder());
    }
    void locate(Bitmap src,int angle,ArrayList<Charm.Anchor> faces,boolean all){
        float w=angle%180==0?src.getWidth():src.getHeight(),h=angle%180==0?src.getHeight():src.getWidth();
        int n=faces.size();
        for(int j=0;j<(all?Math.max(1,n):1);j++){
            Charm.Anchor face=n==0?null:faces.get(all?j:turn++%n);
            float fw=face==null?0:face.width*Math.min(w,h);
            float x=face==null?w/2:w*Charm.u(face,angle), y=face==null?h/2:h*Charm.v(face,angle);
            if(face!=null&&h-y<1.55f*fw)continue;
            float span=face==null?Math.max(w,h):Math.min(10*fw,Math.max(3*fw,h-y+1.1f*fw));
            float left=x-span/2,top=face==null?y-span/2:y-fw;
            canvas.drawColor(Color.BLACK);canvas.save();canvas.scale(N/span,N/span);
            canvas.translate(w/2-left,h/2-top);canvas.rotate(angle);
            canvas.drawBitmap(src,-src.getWidth()/2f,-src.getHeight()/2f,paint);canvas.restore();
            input.getPixels(pixels,0,N,0,0,N,N);tensor.clear();
            for(int p:pixels)for(int shift=16;shift>=0;shift-=8){
                int b=(p>>shift)&255;if(ints)tensor.putInt(b);else tensor.put((byte)b);
            }
            tensor.rewind();model.run(tensor,joints);
            float[][] k=joints[0][0];
            float nx=left+span*k[0][1],ny=top+span*k[0][0];
            if(k[0][2]<.32f||nx<0||nx>w||ny<0||ny>h)continue;
            if(face!=null&&Math.hypot(nx-x,ny-y)>.60*fw)continue;
            // Far subjects can be below the short-range face detector's minimum size.
            if(face==null){
                boolean full=Math.min(k[15][2],k[16][2])>.38f&&Math.min(k[11][2],k[12][2])>.4f&&Math.max(k[5][2],k[6][2])>.38f;
                if((!full&&Math.min(k[5][2],k[6][2])<.46f)||Math.max(k[1][2],k[2][2])<.34f)continue;
                fw=span*.52f*(float)Math.hypot(k[5][1]-k[6][1],k[5][0]-k[6][0]);
                if(fw<.045f*Math.min(w,h)||fw>.24f*Math.min(w,h))continue;
                x=nx;y=ny;float u=x/w,v=y/h;
                face=new Charm.Anchor(angle==90?v:angle==270?1-v:angle==180?1-u:u,
                    angle==90?1-u:angle==270?u:angle==180?1-v:v,fw/Math.min(w,h));
                faces.add(face);
            }
            for(int i:new int[]{15,11,5}){
                if(Math.min(k[i][2],k[i+1][2])<.38f)continue;
                float bx=left+span*(k[i][1]+k[i+1][1])/2;
                float by=top+span*Math.max(k[i][0],k[i+1][0]);
                if(bx<0||bx>w||by>h||by-y<(i==15?2.4f:i==11?1.45f:.4f)*fw)continue;
                face.across=(bx-x)/fw;
                face.below=(by-y)/fw+(i==15?.24f:i==11?.10f:.60f);
                face.poseTime=SystemClock.elapsedRealtime();break;
            }
        }
    }
    public void close(){model.close();input.recycle();}
}
