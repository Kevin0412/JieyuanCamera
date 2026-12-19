#include <opencv2/opencv.hpp>
#include <iostream>
#include <fstream>
using namespace cv;
using namespace std;
int main(int argc,char** argv){
 ofstream out(getenv("DETAIL")?"lab/detail.bin":"lab/train.bin",ios::binary);
 for(int n=1;n<argc;n++){
 string id=argv[n];Mat im=imread("pairs/in/"+id+".jpg"), ref=imread("pairs/ref/"+id+".jpg");
 CV_Assert(!im.empty()&&ref.size()==im.size());
 Mat y,blur[3],smooth; cvtColor(im,y,COLOR_BGR2GRAY);y.convertTo(y,CV_32F);
 for(int i=0;i<3;i++){
  Mat s;int factor=1<<(2+i*2);
  resize(y,s,Size(y.cols/factor,y.rows/factor),0,0,INTER_AREA);
  resize(s,blur[i],im.size());
 }
 GaussianBlur(ref,smooth,Size(0,0),1.35);
 Mat flat;absdiff(smooth,ref,flat);Scalar mean0=mean(flat);cout<<id<<" mean residual "<<mean0<<endl;
 for(int j=2;j<im.rows;j+=3)for(int i=2;i<im.cols;i+=3){
 Vec3b p=im.at<Vec3b>(j,i),q=(getenv("DETAIL")?ref:smooth).at<Vec3b>(j,i);
 float row[]={float(stoi(id)),p[2]*1.f,p[1]*1.f,p[0]*1.f,(i+.5f)/im.cols,(j+.5f)/im.rows,blur[0].at<float>(j,i),blur[1].at<float>(j,i),blur[2].at<float>(j,i),q[2]*1.f,q[1]*1.f,q[0]*1.f};
 out.write((char*)row,sizeof(row));
 }
 }}
