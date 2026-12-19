#include <opencv2/opencv.hpp>
#include <iostream>
using namespace cv;
using namespace std;
int main(int argc,char**argv){
 for(int k=1;k<argc;k++){
 double n[9]={},s[9]={};
 for(int id:{6817,6826,6830,6832,6833,6834,6835,6837,6841}){
 string name="/"+to_string(id)+".jpg";
 Mat a=imread("pairs/in"+name,0),b=imread("pairs/"+string(argv[k])+name,0),blur,range,high;
 CV_Assert(!b.empty());GaussianBlur(b,blur,Size(),1.35);absdiff(b,blur,high);
 Mat top,low;dilate(a,top,Mat(),Point(-1,-1),2);erode(a,low,Mat(),Point(-1,-1),2);range=top-low;
 for(int r=0;r<a.rows;r++)for(int c=0;c<a.cols;c++){
 float x=2.f*(c+.5f)/a.cols-1,y=2.f*(r+.5f)/a.rows-1;
 int original=a.at<uchar>(r,c),value=b.at<uchar>(r,c);
 int band=original/64;n[band]++;s[band]+=value;
 if(range.at<uchar>(r,c)<10){n[4]++;s[4]+=high.at<uchar>(r,c);}
 if(original>=96&&original<176){
 int area=x*x+y*y<.3?5:x*x+y*y>1.15?6:7;
 n[area]++;s[area]+=value-original;
 }
 }}
 cout<<argv[k];for(int j=0;j<7;j++)cout<<" "<<s[j]/n[j];cout<<endl;
 }}
