#include <opencv2/opencv.hpp>
#include <iostream>
#include <iomanip>
using namespace cv;using namespace std;
int main(int argc,char**argv){
 cout<<fixed<<setprecision(2);
 for(int i=1;i<argc;i++){
  string mode(argv[i]);
  double all=0,held=0,labHeld=0;
  for(int n:{6817,6826,6830,6832,6833,6834,6835,6837,6841}){
   string path="/"+to_string(n)+".jpg";
   Mat a=imread("pairs/"+mode+path),b=imread("pairs/ref"+path); CV_Assert(!a.empty()&&a.size()==b.size());
   auto mae=norm(a,b,NORM_L1)/a.total()/3;
   all+=mae;
   for(auto p:{&a,&b}){
    GaussianBlur(*p,*p,Size(),2);p->convertTo(*p,CV_32F,1./255);cvtColor(*p,*p,COLOR_BGR2Lab);
   }
   Mat dif=a-b;Mat delta,sq=dif.mul(dif);reduce(sq.reshape(1,(int)a.total()),delta,1,REDUCE_SUM);sqrt(delta,delta);
   double de=mean(delta)[0];cout<<mode<<" "<<n<<" "<<mae<<" "<<de<<endl;
   if(n>=6835){held+=mae;labHeld+=de;}
  }
  cout<<"Mean RGB MAE "<<all/9<<" last3 MAE "<<held/3<<" last3 DE76 "<<labHeld/3<<endl;
 }}
