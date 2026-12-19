package cn.jieyuan.camera;

import android.hardware.camera2.*;
import android.graphics.ImageFormat;
import android.util.*;
import java.util.*;

final class Lenses {
    static final class Lens {
        final String device,physical;
        final CameraCharacteristics info;
        final float inverseField;
        float relative=1;
        Lens(String id,String part,CameraCharacteristics c){
            device=id;physical=part;info=c;
            float[] fs=c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
            SizeF size=c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
            inverseField=fs!=null&&fs.length>0&&size!=null&&size.getWidth()>0?fs[0]/size.getWidth():0;
        }
        String title(){
            if(relative<.85)return "广角";
            if(relative>1.16)return "长焦";
            return "主摄";
        }
    }
    static ArrayList<Lens> find(CameraManager manager,boolean front)throws CameraAccessException{
        ArrayList<Lens> available=new ArrayList<>(),out=new ArrayList<>();
        String[] ids=manager.getCameraIdList();
        for(String id:ids){
            CameraCharacteristics c=manager.getCameraCharacteristics(id);
            if(!Objects.equals(c.get(CameraCharacteristics.LENS_FACING),front?0:1))continue;
            if(!usable(c))continue;
            available.add(new Lens(id,null,c));
            if(!front)for(String p:c.getPhysicalCameraIds()){
                if(Arrays.asList(ids).contains(p))continue;
                try{
                    CameraCharacteristics other=manager.getCameraCharacteristics(p);
                    if(usable(other))available.add(new Lens(id,p,other));
                }catch(Exception ignored){Log.w("Garden","Unavailable physical lens "+p);}
            }
        }
        if(available.isEmpty())return out;
        Lens main=available.get(0);
        // Prefer a logical back camera when the first exposed entry is one of its children.
        for(Lens item:available)if(item.physical==null&&item.info.getPhysicalCameraIds().contains(main.device)){main=item;break;}
        out.add(main);
        if(!front&&main.inverseField>0)for(Lens l:available){
            if(l==main||l.inverseField<=0)continue;
            l.relative=l.inverseField/main.inverseField;
            boolean same=false;
            for(Lens a:out)if(Math.abs(Math.log(a.relative/l.relative))<.14)same=true;
            if(!same)out.add(l);
        }
        out.sort(Comparator.comparingDouble(l->l.relative));
        return out;
    }
    static boolean usable(CameraCharacteristics c){
        {
            android.hardware.camera2.params.StreamConfigurationMap map=c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if(map==null||map.getOutputSizes(ImageFormat.YUV_420_888)==null||map.getOutputSizes(android.graphics.SurfaceTexture.class)==null)return false;
        }
        int[] capabilities=c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
        if(capabilities!=null)for(int v:capabilities)
            if(v==CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MONOCHROME)return false;
        return true;
    }
}
