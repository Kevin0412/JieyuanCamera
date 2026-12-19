#include <opencv2/opencv.hpp>
#include <iostream>
using namespace cv;using namespace std;
int main(int argc,char**argv){
 for(int i=1;i<argc;i++){
 double s[4]={};int n[4]={};
 for(int id:{6817,6826,6830,6832,6833,6834,6835,6837,6841}){
 Mat a=imread("pairs/"+string(argv[i])+"/"+to_string(id)+".jpg");GaussianBlur(a,a,Size(),2);
 for(int r=0;r<a.rows;r++)for(int c=0;c<a.cols;c++){
  Vec3b p=a.at<Vec3b>(r,c);double y=.3*p[2]+.59*p[1]+.11*p[0];
  int b=min(3,int(y/64));s[b]+=(p[2]+p[0])*.5-p[1];n[b]++;
 }}
 cout<<argv[i];for(int b=0;b<4;b++)cout<<" "<<s[b]/n[b];cout<<endl;
 }}
