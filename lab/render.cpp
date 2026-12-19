#include <opencv2/opencv.hpp>
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <fstream>
#include <iostream>
#include <chrono>
using namespace cv;
using namespace std;
string readFile(string name){ifstream f("shader/"+name+".glsl");if(!f)throw runtime_error(name);return {istreambuf_iterator<char>(f),{}};}
GLuint compile(GLenum type,string code){
 auto id=glCreateShader(type);auto p=code.c_str();glShaderSource(id,1,&p,nullptr);glCompileShader(id);
 int ok;glGetShaderiv(id,GL_COMPILE_STATUS,&ok);if(!ok){char log[4096];glGetShaderInfoLog(id,sizeof log,nullptr,log);throw runtime_error(log);}return id;
}
int main(int argc,char**argv){
 if(argc<4){cerr<<"usage: lab/render spatial input.jpg output.png [strength] [grain] [runs]\n";return 1;}
 auto d=eglGetDisplay(EGL_DEFAULT_DISPLAY);if(!eglInitialize(d,nullptr,nullptr))throw runtime_error("use EGL_PLATFORM=surfaceless");
 EGLint attrs[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES3_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_NONE};
 EGLConfig config;EGLint n;eglChooseConfig(d,attrs,&config,1,&n);
 EGLint a[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
 auto ctx=eglCreateContext(d,config,EGL_NO_CONTEXT,a);
 if(!eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,ctx))throw runtime_error("EGL context");
 GLuint prog=glCreateProgram();
 glAttachShader(prog,compile(GL_VERTEX_SHADER,readFile("vertex")));
 glAttachShader(prog,compile(GL_FRAGMENT_SHADER,readFile("head")+readFile(argv[1])+readFile("tail")));
 glLinkProgram(prog);int ok;glGetProgramiv(prog,GL_LINK_STATUS,&ok);if(!ok)throw runtime_error("link");
 glUseProgram(prog);
 Mat bgr=imread(argv[2],IMREAD_COLOR|IMREAD_ANYDEPTH),rgba;
 CV_Assert(!bgr.empty());cvtColor(bgr,rgba,COLOR_BGR2RGBA);
 const int w=rgba.cols,h=rgba.rows;
 GLuint textures[2];glGenTextures(2,textures);
 for(int i=1;i>=0;i--){
  glBindTexture(GL_TEXTURE_2D,textures[i]);
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,i?GL_LINEAR:GL_LINEAR_MIPMAP_LINEAR);
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
  for(auto flag:{GL_TEXTURE_WRAP_S,GL_TEXTURE_WRAP_T})glTexParameteri(GL_TEXTURE_2D,flag,GL_CLAMP_TO_EDGE);
  bool hi=!i&&rgba.depth()==CV_16U;if(hi)rgba.convertTo(rgba,CV_32F,1./65535);
  glTexImage2D(GL_TEXTURE_2D,0,hi?GL_RGBA16F:GL_RGBA8,w,h,0,GL_RGBA,hi?GL_FLOAT:GL_UNSIGNED_BYTE,i?nullptr:rgba.data);
 }
 GLuint fb;glGenFramebuffers(1,&fb);glBindFramebuffer(GL_FRAMEBUFFER,fb);glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,textures[1],0);
 glViewport(0,0,w,h);
 glUniform1f(glGetUniformLocation(prog,"strength"),argc>4?atof(argv[4]):1);
 glUniform1f(glGetUniformLocation(prog,"grain"),argc>5?atof(argv[5]):1);
 glUniform2f(glGetUniformLocation(prog,"dimensions"),w,h);
 glUniform4f(glGetUniformLocation(prog,"tuning"),argc>7?atof(argv[7]):0,argc>8?atof(argv[8]):0,argc>9?atof(argv[9]):0,argc>10?atof(argv[10]):0);
 int runs=argc>6?atoi(argv[6]):1;double total=0;
 for(int i=0;i<=runs;i++){
  auto start=chrono::steady_clock::now();
  glGenerateMipmap(GL_TEXTURE_2D);glDrawArrays(GL_TRIANGLES,0,3);glFinish();
  if(i)total+=chrono::duration<double,milli>(chrono::steady_clock::now()-start).count();
 }
 cout<<glGetString(GL_RENDERER)<<" "<<w<<"x"<<h<<" "<<total/runs<<" ms\n";
 Mat out(h,w,CV_8UC4);glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,out.data);
 CV_Assert(glGetError()==GL_NO_ERROR);cvtColor(out,bgr,COLOR_RGBA2BGR);
 CV_Assert(imwrite(argv[3],bgr));
}
