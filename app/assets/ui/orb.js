'use strict';
// Khối sáng của bảng nói, vẽ bằng WebGL (không atan, làm mượt theo thời gian).
// Không có WebGL thì giữ nền CSS của #orb. state: {level, stir, heat, press, sure} trong [0..1].
// Lúc đứng yên hoàn toàn: hạ nhịp vẽ xuống ~30 fps để đỡ tốn GPU/pin; chạm hoặc nghe thì lên đầy đủ ngay.
function orbit(canvas,calm){
 const want={level:0,stir:0,heat:0,press:0,sure:0},now={level:0,stir:0,heat:0,press:0,sure:0}
 const api={_draws:0}
 let gl=null,u=null,raf=0,last=0,time=4,env=0,lost=false,boost=false
 function schedule(){if(!gl||lost||raf||document.hidden)return;raf=requestAnimationFrame(paint)}
 for(const k of Object.keys(want))Object.defineProperty(api,k,{
  enumerable:true,
  get(){return want[k]},
  set(v){const n=+v||0;if(want[k]===n)return;want[k]=n;boost=true;schedule()}
 })
 gl=canvas.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:false,depth:false,stencil:false,preserveDrawingBuffer:false})
 if(!gl)return api
 const vs='attribute vec2 a;varying vec2 v;void main(){v=a;gl_Position=vec4(a,0.,1.);}'
 // Phải là highp: GPU Adreno tính mediump bằng số 16 bit, t vượt 16 là mỗi bước to hơn một khung nên chuyển động giật nấc.
 const fs=`precision highp float;varying vec2 v;uniform float t,level,stir,heat,press,sure;
 void main(){
  vec2 p=v*1.82;float r=length(p);
  vec2 d=p/max(r,.001);
  // Sóng viền bậc 2 và 3 tính bằng đại số từ vector đơn vị, không dùng atan().
  float c2=d.x*d.x-d.y*d.y,s2=2.*d.x*d.y;
  float c3=d.x*(4.*d.x*d.x-3.),s3=d.y*(3.-4.*d.y*d.y);
  float w1=c2*cos(t*1.2)+s2*sin(t*1.2),w2=c3*cos(t*1.7)-s3*sin(t*1.7);
  float edge=1.+(.004+.022*level)*(w1*.58+w2*.42)+.044*level+.014*press;
  float rn=min(r/edge,1.),z=sqrt(max(0.,1.-rn*rn));
  vec3 N=normalize(vec3(p/edge,z));
  // Khúc xạ mặt cầu giả 3D rồi uốn 2 lớp lụa sáng mượt, không tạo nếp gãy tối.
  vec2 q=(p/edge)*(1.18-.28*z);
  float ang=stir*2.4*(1.-rn*.6)+t*(.13+.50*stir);
  float ca=cos(ang),sa=sin(ang);q=mat2(ca,-sa,sa,ca)*q;
  q.x+=.34*sin(1.45*q.y+t*.65+.7);q.y+=.34*cos(1.38*q.x-t*.54+1.8);
  q.x+=.18*sin(2.35*q.y-t*.88+2.2+level*.7);q.y+=.18*cos(2.25*q.x+t*.78+.6-level*.5);
  float f1=.5+.5*sin(q.x*1.35+q.y*1.08),f2=.5+.5*cos(q.y*1.52-q.x*.82+1.0);
  float m=f1*f2,caustic=m*m;
  vec3 deep=vec3(.03,.23,.25),jade=vec3(.05,.52,.46),mint=vec3(.24,.90,.74),sky=vec3(.30,.80,.99),pearl=vec3(.93,1.,.98);
  vec3 c=mix(deep,jade,smoothstep(.04,.92,f1*.58+f2*.42));
  c=mix(c,mint,smoothstep(.16,.92,f1)*(.46+.24*heat+.22*level));
  c=mix(c,sky,smoothstep(.24,.94,f2)*(.28+.38*heat+.34*stir));
  c+=pearl*caustic*(.15+.28*level+.12*press);
  // Khi xác nhận thì dịu tâm xuống để mũi tên gửi nổi bật.
  c=mix(c,mix(deep,jade,.52),sure*.54*z);
  float shade=.82+.24*max(dot(N,normalize(vec3(-.32,.52,.79))),0.);
  c*=shade*(.86+.14*z);
  float fz=1.-z,fres=fz*fz*fz;
  c+=mix(mint,pearl,.6)*fres*(.54+.34*heat+.22*press+.24*level);
  float sp=max(dot(N,normalize(vec3(-.38,.62,.68))),0.);sp*=sp;sp*=sp;sp*=sp;
  c+=pearl*sp*(.20*(1.-.55*sure));
  float body=1.-smoothstep(edge-.032,edge+.012,r);
  float h=max(0.,1.-max(r-edge*.95,0.)*1.25);
  float halo=h*h*h*(.20+.22*heat+.14*press+.30*level)*(1.-body*.9);
  vec3 hcol=mix(mint,sky,.35+.35*heat);
  gl_FragColor=vec4(c*body+hcol*halo,clamp(body+halo*.95,0.,1.));
 }`
 function setup(){
  const part=(k,s)=>{const o=gl.createShader(k);gl.shaderSource(o,s);gl.compileShader(o);return o}
  const g=gl.createProgram();gl.attachShader(g,part(gl.VERTEX_SHADER,vs));gl.attachShader(g,part(gl.FRAGMENT_SHADER,fs));gl.linkProgram(g)
  if(!gl.getProgramParameter(g,gl.LINK_STATUS))return false
  gl.useProgram(g);gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());gl.bufferData(gl.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),gl.STATIC_DRAW)
  const at=gl.getAttribLocation(g,'a');gl.enableVertexAttribArray(at);gl.vertexAttribPointer(at,2,gl.FLOAT,false,0,0)
  u={};for(const k of ['t','level','stir','heat','press','sure'])u[k]=gl.getUniformLocation(g,k)
  const css=canvas.clientWidth||216,size=Math.min(432,Math.max(180,Math.round(css*Math.min(2.2,devicePixelRatio||1))))
  canvas.width=canvas.height=size;gl.viewport(0,0,size,size)
  canvas.parentNode.classList.add('gl')
  return true
 }
 if(!setup()){gl=null;return api}
 const exp=(cur,dst,rate,dt)=>cur+(dst-cur)*(1-Math.exp(-rate*dt))
 const settling=()=>Math.abs(want.level-env)>.004||Math.abs(env-now.level)>.004||Math.abs(want.stir-now.stir)>.004||Math.abs(want.heat-now.heat)>.004||Math.abs(want.press-now.press)>.004||Math.abs(want.sure-now.sure)>.004
 const active=()=>boost||want.heat>0||want.stir>0||want.press>0||want.level>0||want.sure>0||settling()
 api._now=now
 function paint(ms){
  raf=0
  if(document.hidden||lost){last=0;return}
  const calmNow=calm.matches
  // Đứng yên hoàn toàn: chỉ vẽ ~30 khung/giây thay vì 120 khung/giây; có chạm/nghe thì vẽ ngay.
  if(!calmNow&&!active()&&last&&ms-last<32){schedule();return}
  boost=false
  const dt=last?Math.min(.06,Math.max(0,(ms-last)/1000)):1/60
  last=ms
  // Bộ lọc 2 tầng theo thời gian (dt): biến nấc level ~100ms của mic thành nhịp thở liên tục.
  env=exp(env,want.level,want.level>env?16:5.5,dt)
  now.level=exp(now.level,env,14,dt)
  now.stir=exp(now.stir,want.stir,4.5,dt)
  now.heat=exp(now.heat,want.heat,6.5,dt)
  now.press=exp(now.press,want.press,11,dt)
  now.sure=exp(now.sure,want.sure,7.5,dt)
  if(!calmNow){
   time+=dt*(.45+now.heat*.65+now.stir*1.85+now.press*.25)
   if(time>628.3185)time-=628.3185
  }
  gl.uniform1f(u.t,time);gl.uniform1f(u.level,calmNow?0:now.level);gl.uniform1f(u.stir,now.stir)
  gl.uniform1f(u.heat,now.heat);gl.uniform1f(u.press,now.press);gl.uniform1f(u.sure,now.sure)
  gl.drawArrays(gl.TRIANGLES,0,3);api._draws++
  // Giảm chuyển động: vẽ tới khi các trạng thái ổn định rồi dừng vòng lặp hẳn.
  if(calmNow){
   if(settling())schedule();else last=0
   return
  }
  schedule()
 }
 schedule()
 document.addEventListener('visibilitychange',()=>{
  if(document.hidden){if(raf){cancelAnimationFrame(raf);raf=0};last=0}
  else{last=0;schedule()}
 })
 calm.addEventListener?.('change',()=>{last=0;boost=true;schedule()})
 canvas.addEventListener('webglcontextlost',e=>{e.preventDefault();lost=true;if(raf){cancelAnimationFrame(raf);raf=0};canvas.parentNode.classList.remove('gl')})
 canvas.addEventListener('webglcontextrestored',()=>{lost=false;last=0;boost=true;if(setup())schedule()})
 return api
}
