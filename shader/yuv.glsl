#version 300 es
precision highp float;
uniform highp sampler2D plane0,plane1,plane2;
uniform float digital;
in vec2 uv;
out vec4 color;
void main(){
 vec2 p=.5+(uv-.5)/digital;
 float y=(texture(plane0,p).r-16./255.)*1.164384;
 float u=texture(plane1,p).r-128./255.;
 float v=texture(plane2,p).r-128./255.;
 color=vec4(y+1.59603*v,y-.39176*u-.81297*v,y+2.01723*u,1.);
}
