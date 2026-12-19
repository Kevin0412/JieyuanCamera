#version 300 es
precision highp float;
uniform sampler2D sticker;
uniform int rotation,mirror,encoder;
in vec2 uv;
out vec4 color;
void main(){
 vec2 p=uv;
 if(encoder==1)p.y=1.-p.y;
 if(rotation==90)p=vec2(1.-p.y,p.x);
 else if(rotation==270)p=vec2(p.y,1.-p.x);
 else if(rotation==180)p=1.-p;
 if(mirror==1)p.x=1.-p.x;
 color=texture(sticker,p);
}
