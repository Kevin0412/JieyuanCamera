#include <opencv2/opencv.hpp>
#include <iostream>
using namespace cv;
using namespace std;
// Conditional colour distribution in gamma-encoded RGB. Two chroma axes
// (R-G and B-G) remove luminance without assuming linear illumination.
int main(int argc,char**argv){
 vector<float> rg[16],bg[16],sat[16];
 for(int i=1;i<argc;i++){
  Mat m=imread(argv[i]);if(m.empty())return 1;
  for(int y=0;y<m.rows;y++)for(int x=0;x<m.cols;x++){
    auto p=m.at<Vec3b>(y,x); int b=p[0],g=p[1],r=p[2],k=(54*r+183*g+19*b)>>12;
    rg[k].push_back(r-g);bg[k].push_back(b-g);sat[k].push_back(max({b,g,r})-min({b,g,r}));
  }
 }
 cout<<"Y count R-G(10/25/50/75/90) B-G(10/25/50/75/90) chroma(50/90)\n";
 for(int k=0;k<16;k++){
   cout<<k*16+8<<" "<<rg[k].size();
   for(auto *v:{rg+k,bg+k,sat+k}){
     sort(v->begin(),v->end());
     for(int p:{10,25,50,75,90}) if(!v->empty()&&(v!=sat+k||p==50||p==90))cout<<" "<<(*v)[v->size()*p/100];
     cout<<"  ";
   }cout<<"\n";
 }
}
