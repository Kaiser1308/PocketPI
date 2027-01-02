'use strict';
// Khối sáng của bảng nói, vẽ bằng WebGL. Không có WebGL thì để nguyên nền CSS của #orb.
// state: {level 0..1, stir 0..1 (đang xử lý), heat 0..1 (đang nghe)}; tự làm mượt nên bên ngoài cứ đặt thẳng giá trị.
function orbit(canvas,calm){
 const gl=canvas.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:false})
 const want={level:0,stir:0,heat:0},now={level:0,stir:0,heat:0}
 if(!gl)return want
 const vs='attribute vec2 a;varying vec2 v;void main(){v=a;gl_Position=vec4(a,0.,1.);}'
 const fs=`precision highp float;varying vec2 v;uniform float t,level,stir,heat;
 void main(){
  vec2 p=v*1.9;float r=length(p),a=atan(p.y,p.x);
  float wave=sin(a*2.+t*1.1)*.5+sin(a*3.-t*1.5)*.32+sin(a*5.+t*2.1)*.18;
  float edge=1.+(.006+.055*level)*wave+.07*level;
  // Xoáy nhẹ khi đang xử lý, rồi uốn lượn bằng sóng sin chồng nhau: mượt, không lấm tấm như nhiễu.
  float s=stir*2.2*(1.-min(r,1.));mat2 m=mat2(cos(s),-sin(s),sin(s),cos(s));vec2 q=m*p*1.05;
  for(int i=1;i<4;i++){float k=float(i);
   q.x+=.42/k*sin(k*1.5*q.y+t*.6+k*1.7);
   q.y+=.42/k*cos(k*1.4*q.x-t*.5+k*2.3);}
  float f=.5+.5*sin(q.x*1.5+q.y*1.1),g=.5+.5*sin(q.y*1.7-q.x*.6+1.3);
  vec3 deep=vec3(.02,.47,.43),mint=vec3(.33,.89,.72),sky=vec3(.52,.83,.98),pale=vec3(.95,1.,.98);
  vec3 c=mix(mint,deep,smoothstep(.45,1.,f)*.85);
  c=mix(c,sky,smoothstep(.35,1.,g)*(.55+.25*heat));
  c=mix(c,pale,smoothstep(.55,0.,f)*(.75+.25*level));
  c=mix(c,pale,smoothstep(.35,1.05,r)*.28+smoothstep(-.3,1.3,p.y)*.22);
  float body=1.-smoothstep(edge-.05,edge+.01,r);
  float glow=exp(-max(r-edge,0.)*4.2)*(.16+.26*heat*(.35+level))*(1.-body)*(1.-smoothstep(1.3,1.86,r));
  gl_FragColor=vec4(c*body+mint*glow,body+glow*.8);
 }`
 const part=(k,s)=>{const o=gl.createShader(k);gl.shaderSource(o,s);gl.compileShader(o);return o}
 const g=gl.createProgram();gl.attachShader(g,part(gl.VERTEX_SHADER,vs));gl.attachShader(g,part(gl.FRAGMENT_SHADER,fs));gl.linkProgram(g)
 if(!gl.getProgramParameter(g,gl.LINK_STATUS))return want
 canvas.parentNode.classList.add('gl')
 gl.useProgram(g);gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());gl.bufferData(gl.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),gl.STATIC_DRAW)
 gl.enableVertexAttribArray(0);gl.bindAttribLocation(g,0,'a');const at=gl.getAttribLocation(g,'a');gl.enableVertexAttribArray(at);gl.vertexAttribPointer(at,2,gl.FLOAT,false,0,0)
 const u={};for(const k of ['t','level','stir','heat'])u[k]=gl.getUniformLocation(g,k)
 const size=Math.round(canvas.clientWidth*Math.min(2,devicePixelRatio||1))||240;canvas.width=canvas.height=size;gl.viewport(0,0,size,size)
 let time=4,last=0
 function paint(ms){
  const dt=Math.min(.05,(ms-last)/1000||0);last=ms
  // Lên nhanh, xuống chậm thì mắt thấy quả cầu theo giọng chứ không giật.
  now.level+=(want.level-now.level)*(want.level>now.level?.35:.1);now.stir+=(want.stir-now.stir)*.06;now.heat+=(want.heat-now.heat)*.08
  time+=dt*(calm.matches?.15:.55+now.heat*.7+now.stir*2)
  gl.uniform1f(u.t,time);gl.uniform1f(u.level,calm.matches?0:now.level);gl.uniform1f(u.stir,now.stir);gl.uniform1f(u.heat,now.heat)
  gl.drawArrays(gl.TRIANGLES,0,3)
  if(!document.hidden)requestAnimationFrame(paint)
 }
 requestAnimationFrame(paint)
 document.addEventListener('visibilitychange',()=>{if(!document.hidden)requestAnimationFrame(paint)})
 return want
}
