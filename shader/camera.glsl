#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
uniform highp samplerExternalOES camera;
uniform mat4 transform;
uniform float digital;
in vec2 uv;
out vec4 color;
void main(){
 // Camera2 can pre-rotate or reflect the SurfaceTexture matrix. Keep only
 // its crop. All streams then share sensor-order rows, with row zero at top.
 vec2 centre=(transform*vec4(.5,.5,0.,1.)).xy;
 vec2 span=abs(transform[0].xy)+abs(transform[1].xy);
 color=texture(camera,centre+span*(uv-.5)/digital);
}
