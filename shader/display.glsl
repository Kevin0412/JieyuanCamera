#version 300 es
precision highp float;
uniform highp sampler2D src;
uniform int rotation,mirror;
in vec2 uv;
out vec4 color;
void main(){
 vec2 p=vec2(mirror==1?1.-uv.x:uv.x,1.-uv.y);
 if(rotation==90)p=vec2(p.y,1.-p.x);
 else if(rotation==270)p=vec2(1.-p.y,p.x);
 else if(rotation==180)p=1.-p;
 color=texture(src,p);
}
