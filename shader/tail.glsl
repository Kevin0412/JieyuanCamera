float noise(vec2 p){
 vec3 p3=fract(vec3(p.xyx)*vec3(.1031,.1030,.0973));
 p3+=dot(p3,p3.yzx+33.33);
 return fract((p3.x+p3.y)*p3.z);
}
const vec3 l=vec3(.299,.587,.114);
void main(){
 vec3 c=textureLod(src,uv,0.).rgb;
 if(strength<=0.){color=vec4(c,1);return;}
 float y=dot(c,l);
 float lod=log2(max(dimensions.x,dimensions.y)/1200.);
 vec3 local=vec3(dot(textureLod(src,uv,lod+2.).rgb,l),dot(textureLod(src,uv,lod+4.).rgb,l),dot(textureLod(src,uv,lod+6.).rgb,l));
 vec2 s=uv*2.-1.;s*=s;
 vec2 chroma=clamp(3.*(c.rb-c.gg),vec2(-.48,-.98),vec2(1.32,.62));
 // Saturated sky and deep water lie beyond the measured gamut.
 float blue=smoothstep(.135,.29,c.b-c.r);
 chroma=mix(chroma,vec2(-.08,.15),blue);
 vec3 v=grade(vec4(y*2.-1.,chroma,s.x+s.y-.6),vec4(s.x*s.y,2.*(local-y)));
 v*=mix(.03,1.,smoothstep(.0,.08,y));
 float value=clamp(dot(v,l),0.,1.);
 float rose=smoothstep(.36,.72,value)*(1.-.68*smoothstep(.86,1.,value));
 v+=vec3(.52,-.55,.30)*(.032+tuning.x*.22)*rose;
 v+=vec3(-.75,.24,.18)*tuning.y*.21*smoothstep(.015,.25,value)*(1.-smoothstep(.28,.68,value));
 v*=exp2(tuning.z*.84-tuning.w*.92*smoothstep(.10,1.8,s.x+s.y));
 vec2 f=floor(uv*dimensions*min(1.,1800./max(dimensions.x,dimensions.y)));
 float n=noise(f)+noise(f+73.)+noise(f+37.)-1.5;
 v+=grain*n*.064;
 color=vec4(mix(c,clamp(v,0.,1.),strength),1.);
}
