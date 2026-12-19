#version 300 es
precision highp float;
precision highp int;
uniform highp sampler2D mosaic;
uniform vec4 black,gains;
uniform float white,exposure;
uniform mat3 correction;
uniform ivec2 red;
uniform vec2 origin;
uniform float digital;
out vec4 color;
float at(ivec2 p){
 p=clamp(p,ivec2(0),textureSize(mosaic,0)-1);
 int k=(p.x&1)+2*(p.y&1);
 float d=dot(texelFetch(mosaic,p,0).rg,vec2(255.,65280.));
 return gains[k]*max(0.,d-black[k])/max(1.,white-black[k]);
}
void main(){
 ivec2 p=ivec2(gl_FragCoord.xy/digital+origin);
 ivec2 h=ivec2(1,0),v=ivec2(0,1);
 float c=at(p),x=.5*(at(p+h)+at(p-h)),y=.5*(at(p+v)+at(p-v));
 float d=.25*(at(p+h+v)+at(p-h-v)+at(p+h-v)+at(p-h+v));
 ivec2 t=(p&1)^red;
 vec3 rgb=t.y==0?(t.x==0?vec3(c,(x+y)*.5,d):vec3(x,c,y)):
                  (t.x==0?vec3(y,c,x):vec3(d,(x+y)*.5,c));
 rgb=max(vec3(0),correction*rgb*exposure);
 color=vec4(mix(12.92*rgb,1.055*pow(rgb,vec3(1./2.4))-.055,step(.0031308,rgb)),1.);
}
