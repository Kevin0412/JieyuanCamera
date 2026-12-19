// Minimal declarations of LibRaw's public C ABI for distributions with runtime only.
#include <cstdio>
#include <cstdlib>
extern "C" {
 void* libraw_init(unsigned);
 int libraw_open_file(void*,const char*);
 int libraw_unpack(void*);
 void libraw_set_output_bps(void*,int);
 void libraw_set_no_auto_bright(void*,int);
 void libraw_set_output_tif(void*,int);
 void libraw_set_user_mul(void*,int,float);
 float libraw_get_cam_mul(void*,int);
 int libraw_dcraw_process(void*);
 int libraw_dcraw_ppm_tiff_writer(void*,const char*);
 void libraw_close(void*);
}
int main(int argc,char**argv){
 if(argc!=3)return 1;
 void* raw=libraw_init(0);
 if(libraw_open_file(raw,argv[1])||libraw_unpack(raw))return 2;
 for(int i=0;i<4;i++){
   printf("%f ",libraw_get_cam_mul(raw,i));
   libraw_set_user_mul(raw,i,i==0?2.12f:i==2?1.51f:1.f);
 }
 puts("");
 libraw_set_output_bps(raw,16);libraw_set_output_tif(raw,1);
 libraw_set_no_auto_bright(raw,1);
 if(libraw_dcraw_process(raw)||libraw_dcraw_ppm_tiff_writer(raw,argv[2]))return 3;
 libraw_close(raw);
}
