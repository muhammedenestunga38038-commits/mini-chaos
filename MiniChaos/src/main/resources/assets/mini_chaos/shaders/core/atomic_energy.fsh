#version 150

in vec4 vertexColor;
in vec3 effectPosition;
in vec3 viewPosition;
uniform float Time;
out vec4 fragColor;

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}
float noise3(vec3 p) {
    vec3 i=floor(p), f=fract(p); f=f*f*(3.0-2.0*f);
    float a=mix(hash31(i),hash31(i+vec3(1,0,0)),f.x);
    float b=mix(hash31(i+vec3(0,1,0)),hash31(i+vec3(1,1,0)),f.x);
    float c=mix(hash31(i+vec3(0,0,1)),hash31(i+vec3(1,0,1)),f.x);
    float d=mix(hash31(i+vec3(0,1,1)),hash31(i+vec3(1,1,1)),f.x);
    return mix(mix(a,b,f.y),mix(c,d,f.y),f.z);
}
float fbm(vec3 p) {
    float v=0.0, a=0.56;
    for(int i=0;i<3;i++){v+=noise3(p)*a;p=p*1.94+vec3(6.1,3.4,8.2);a*=0.44;}
    return v;
}
void main(){
    vec3 p=effectPosition; float t=Time;
    float cloud=fbm(p*.76+vec3(t*.035,-t*.028,t*.031));
    float flow=fbm(p*1.48+vec3(-t*.052,t*.044,t*.037));
    float angle=atan(p.z,p.x);
    float spiral=.5+.5*sin(angle*4.4+p.y*2.1-t*1.25+cloud*1.8);
    float fil=.5+.5*sin(dot(p,vec3(2.8,3.9,-3.2))+flow*2.5-t*1.4);
    fil=pow(clamp(fil,0.0,1.0),4.5);
    float ridged=1.0-abs(flow*2.0-1.0);
    vec3 n=normalize(cross(dFdx(effectPosition),dFdy(effectPosition)));
    vec3 v=normalize(-viewPosition);
    float rim=pow(1.0-clamp(abs(dot(n,v)),0.0,1.0),2.1);
    float pulse=.94+.06*sin(t*3.6+length(p)*1.6);
    vec3 abyss=vec3(.025,.004,.09);
    vec3 dark=vec3(.13,.018,.43);
    vec3 purple=vec3(.43,.075,.91);
    vec3 lilac=vec3(.67,.42,1.0);
    vec3 white=vec3(.94,.91,1.0);
    vec3 color=mix(abyss,dark,smoothstep(.22,.78,cloud*.68+ridged*.32));
    color=mix(color,purple,smoothstep(.25,.80,flow*.58+spiral*.42));
    color=mix(color,lilac,clamp(rim*.38+spiral*.20,0.0,.60));
    color=mix(color,white,clamp(fil*.34+rim*.10,0.0,.42));
    color+=lilac*(rim*.075+fil*.045);
    color*=pulse*(.92+cloud*.10);
    float alpha=vertexColor.a*(.52+cloud*.12+max(fil,spiral*.42)*.10+rim*.12);
    fragColor=vec4(color,clamp(alpha*pulse,0.0,.68));
}
