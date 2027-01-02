'use strict';
// Bảng nói. Giữ quả cầu thì hai nút bung ra, vuốt vào nút nào là nghe cho nút đó, thả tay thành chữ, đếm ngược rồi gửi.
// Thả tay khi chưa vào nút nào thì hai nút ở lại để chạm. Thả ngay khi vừa vào nút, hoặc chạm nút, thì nghe rảnh tay.
const id=x=>document.getElementById(x),post=(a,b={})=>Native.post(JSON.stringify({a,...b}))
const TAP=500,FREE='Đang nghe · chạm quả cầu để xong',HOLD='Đang nghe · nói xong thì thả tay',HINT='Giữ quả cầu rồi vuốt vào một nút'
// Cỡ chung của quả cầu, kèm vòng đếm ngược, mũi tên và vùng chạm.
const SIZE=.84
const KINDS=['keep','new'],pad=id('pad'),orb=id('orb'),calm=matchMedia('(prefers-reduced-motion: reduce)')
const elLine=id('line'),elText=id('text'),elNode={keep:id('keep'),new:id('new')},elWire={keep:id('wire-keep'),new:id('wire-new')}
const wireCanvas=id('wireCanvas'),wctx=wireCanvas?.getContext('2d')
let cfg={},mode='idle',kind='keep',held=false,chosen=false,chosenAt=0,near='',asr=null,voiceID=0,timer=0,left=0,shownAt=0
let lastLine='',hadText=false
function line(t){
 if(t===lastLine)return
 lastLine=t;elLine.textContent=t
 if(!calm.matches&&document.body.classList.contains('ready')&&elLine.animate){
  elLine.animate([{opacity:.36},{opacity:1}],{duration:160,easing:'ease-out'})
 }
}

// Hình: p là độ bung của hai nút (0..1), x y là độ lệch, z là cỡ quả cầu.
// Giải tích lò xo tắt dần theo thời gian thực (dt): 60 Hz hay 120 Hz cùng quỹ đạo, rớt khung không vọt.
const glow=orbit(orb.querySelector('canvas'),calm)
const at={p:0,x:0,y:0,z:1,vp:0,vx:0,vy:0,vz:0},to={p:0,x:0,y:0,z:1}
const SPRING={p:[22,.78,.002,.01],x:[26,.85,.12,.5],y:[26,.85,.12,.5],z:[18,.9,.002,.01]}
const box={left:0,top:0,w:0,h:0,vw:0,vh:0,dpr:1},lastD={keep:'',new:''},lastVis={keep:'',new:''}
let frame=0,lastStep=0,wireVis='',wireDirty=false

function measure(){
 const r=pad.getBoundingClientRect()
 box.vw=innerWidth;box.vh=innerHeight
 if(r.width>0&&r.height>0){
  const changed=r.width!==box.w||r.height!==box.h
  box.left=r.left;box.top=r.top;box.w=r.width;box.h=r.height
  if(wctx&&changed){
   box.dpr=Math.min(2,devicePixelRatio||1)
   wireCanvas.width=Math.round(box.w*box.dpr);wireCanvas.height=Math.round(box.h*box.dpr)
  }
 }
}
function spots(){
 if(!box.w||!box.h||box.vw!==innerWidth||box.vh!==innerHeight)measure()
 const w=box.w||pad.clientWidth,h=box.h||pad.clientHeight,low=h<220,dx=low?130:Math.min(112,w/2-34)
 return {ox:w/2,oy:h-72,keep:[-dx,low?-50:-138],new:[dx,low?-50:-138]}
}
function spring(val,vel,dst,dt,w,z){
 const d=val-dst
 if(dt<=0)return [val,vel]
 const e=Math.exp(-z*w*dt)
 if(z<1){
  const wd=w*Math.sqrt(1-z*z),c=Math.cos(wd*dt),s=Math.sin(wd*dt),b=(vel+z*w*d)/wd
  return [dst+e*(d*c+b*s),e*((b*wd-z*w*d)*c-(d*wd+z*w*b)*s)]
 }
 const b=vel+w*d
 return [dst+(d+b*dt)*e,(b-w*(d+b*dt))*e]
}
function draw(syncSvg=false){
 const s=spots(),x=s.ox+at.x,y=s.oy+at.y
 orb.style.transform=`translate3d(${(x-60).toFixed(2)}px,${(y-60).toFixed(2)}px,0) scale(${(at.z*SIZE).toFixed(4)})`
 const p=Math.max(0,Math.min(1,at.p)),vis=p<.04?'hidden':''
 const hot=mode==='request'||mode==='listen'
 if(wireCanvas&&wireVis!==vis){wireVis=vis;wireCanvas.style.visibility=vis}
 if(wctx&&(!vis||wireDirty)){
  wctx.setTransform(1,0,0,1,0,0)
  wctx.clearRect(0,0,wireCanvas.width,wireCanvas.height)
  if(!vis){wctx.setTransform(box.dpr,0,0,box.dpr,0,0);wireDirty=true}
  else wireDirty=false
 }
 for(const k of KINDS){
  const nx=s.ox+s[k][0]*at.p,ny=s.oy+s[k][1]*at.p,b=elNode[k],w=elWire[k]
  const sc=(.3+.7*p)*(near===k&&!chosen?1.08:1)
  b.style.transform=`translate3d(${(nx-32).toFixed(2)}px,${(ny-32).toFixed(2)}px,0) scale(${sc.toFixed(4)})`
  if(lastVis[k]!==vis){lastVis[k]=vis;b.style.visibility=w.style.visibility=vis}
  if(vis)continue
  // Dây chùng khi gần, căng mượt khi kéo ra xa; dừng đúng mép nút 32px.
  const sag=Math.max(0,30-Math.hypot(nx-x,ny-y)*.11)*p
  const cx=(x+nx)/2,cy=(y+ny)/2+sag,far=Math.hypot(nx-cx,ny-cy)||1,cut=Math.min(1,32*(.3+.7*p)/far)
  const ex=nx-(nx-cx)*cut,ey=ny-(ny-cy)*cut
  // Vẽ dây trên canvas 2D trong lúc chạy để tránh SVG Layout mỗi khung hình.
  if(wctx){
   const on=hot&&kind===k,off=hot&&kind!==k,hi=near===k&&!chosen
   const alpha=(off?.18:on?.96:hi?.82:.54)*p
   wctx.lineCap='round'
   if(on||hi){
    wctx.beginPath();wctx.moveTo(x,y);wctx.quadraticCurveTo(cx,cy,ex,ey)
    wctx.strokeStyle=on?`rgba(104,244,206,${(.34*p).toFixed(3)})`:`rgba(140,242,216,${(.24*p).toFixed(3)})`
    wctx.lineWidth=on?7:5.5;wctx.stroke()
   }
   wctx.beginPath();wctx.moveTo(x,y);wctx.quadraticCurveTo(cx,cy,ex,ey)
   wctx.strokeStyle=on?`rgba(228,255,247,${alpha.toFixed(3)})`:`rgba(166,244,222,${alpha.toFixed(3)})`
   wctx.lineWidth=on?2.4:hi?2:1.5;wctx.stroke()
  }
  if(syncSvg){
   const d=`M${x.toFixed(1)} ${y.toFixed(1)}Q${cx.toFixed(1)} ${cy.toFixed(1)} ${ex.toFixed(1)} ${ey.toFixed(1)}`
   if(lastD[k]!==d){lastD[k]=d;w.setAttribute('d',d)}
  }
 }
}
function step(ts){
 const now=typeof ts==='number'?ts:performance.now()
 const dt=lastStep?Math.min(.05,Math.max(0,(now-lastStep)/1000)):1/60
 lastStep=now
 let busy=false
 for(const k of ['p','x','y','z']){
  const v='v'+k,[w,z,eps,epsV]=SPRING[k]
  if(calm.matches){at[k]=to[k];at[v]=0;continue}
  const [nv,nvel]=spring(at[k],at[v],to[k],dt,w,z)
  at[k]=nv;at[v]=nvel
  if(Math.abs(to[k]-at[k])>eps||Math.abs(at[v])>epsV)busy=true
  else{at[k]=to[k];at[v]=0}
 }
 draw(!busy)
 if(busy&&!document.hidden){frame=requestAnimationFrame(step)}else{frame=0;lastStep=0}
}
function wake(){if(!frame&&!document.hidden){lastStep=performance.now();frame=requestAnimationFrame(step)}}
function aim(p,x=0,y=0){document.body.classList.toggle('open',!!p);to.p=p;to.x=x;to.y=y;wake()}
function setNear(k){
 if(near===k)return
 near=k
 for(const n of KINDS)for(const e of [elNode[n],elWire[n]])e.classList.toggle('near',near===n)
 draw()
}

function show(m){
 mode=m
 const stuck=cfg.busy||cfg.has===false||cfg.installed===false,hot=m==='request'||m==='listen',sure=m==='confirm'
 pad.hidden=stuck||m==='idle'&&cfg.mic===false
 if(!pad.hidden&&!box.w)measure()
 for(const k of ['undo','again'])id(k).hidden=!sure
 id('app').hidden=!stuck
 if(!sure&&m!=='sent'&&m!=='decode'&&m!=='listen'){elText.textContent='';hadText=false}
 id('google').hidden=true
 document.body.dataset.mode=m
 orb.disabled=m==='decode'||m==='sent';orb.setAttribute('aria-label',sure?'Gửi ngay':hot?'Nói xong':'Chọn nói tiếp hoặc việc mới')
 glow.heat=hot?1:0;glow.stir=m==='decode'?1:0;glow.sure=sure||m==='sent'?1:0;glow.press=held?1:m==='open'?.5:0
 if(m!=='listen')glow.level=0
 if(!held)setNear('')
 for(const k of KINDS)for(const e of [elNode[k],elWire[k]]){e.classList.toggle('on',hot&&kind===k);e.classList.toggle('off',hot&&kind!==k)}
 to.z=m==='listen'?1.13:m==='decode'||m==='request'?1:sure?.76:m==='sent'?.88:held?.94:1
 if(!held)rest();else wake()
}
// Chỗ nghỉ khi không có ngón tay: đang nghe rảnh tay thì hai nút rút đi cho thoáng.
function rest(){aim(mode==='open'?1:0)}
function idle(t,bad){
 clearInterval(timer);timer=0;asr?.stop();asr=null;voiceID=0;held=chosen=false;setNear('')
 if(mode==='request'||mode==='listen'||mode==='decode')post('cancelVoice')
 show('idle')
 line(cfg.busy?'Pi đang làm việc. Chờ xong rồi gọi lại nhé.':cfg.installed===false?'Chưa cài Debian. Mở app để cài trước.':cfg.has===false?'Chưa có API key. Mở app để nhập.':cfg.mic===false?voiceErrors.denied:t||HINT)
 // Nghe hỏng thì đưa luôn cách chữa, không bắt đi tìm trong Cài đặt.
 id('google').hidden=!(bad&&cfg.ears==='can'&&!pad.hidden)
}
function begin(k){
 kind=k;setNear('');show('request');line('Đang mở mic…');post('listen')
}
function stop(){
 if(mode==='request')return idle('Chưa kịp nghe. Vuốt vào nút rồi giữ thêm một chút.')
 if(mode==='listen'){held=chosen=false;setNear('');show('decode');line('Đang viết lại…');post('stopVoice')}
}
function open(){show('open');line(held?'Vuốt vào một nút':'Chạm một nút rồi nói')}
function drag(e){
 const s=spots(),x=e.clientX-box.left-s.ox,y=e.clientY-box.top-s.oy
 const low=box.h<220,far=Math.hypot(x,y)||1,pull=Math.min(far,140)*(low?.28:.36)/far
 let tx=x*pull,ty=y*pull,closest='',best=1e9
 const hit=low?58:62
 for(const k of KINDS){
  const dist=Math.hypot(x-s[k][0],y-s[k][1])
  if(dist<best){best=dist;closest=k}
  if(dist>hit||chosen&&kind===k)continue
  // Đang nghe mà vuốt sang nút kia thì đổi ý, không phải nói lại.
  if(chosen){kind=k;show(mode)}else{chosen=true;chosenAt=performance.now();begin(k)}
 }
 // Hút nhẹ quả cầu về phía nút khi ngón tay tiến gần để cảm giác bám tay rõ hơn.
 if(!chosen&&best<115){
  const mag=(1-best/115)*.16
  tx+=(s[closest][0]-tx)*mag;ty+=(s[closest][1]-ty)*mag
  setNear(closest)
 }else setNear('')
 aim(1,tx,ty)
}
orb.onpointerdown=e=>{
 if(held||!e.isPrimary)return
 if(mode==='confirm')return
 if(mode==='listen'||mode==='request')return stop()
 if(mode!=='idle'&&mode!=='open')return
 measure()
 held=true;chosen=false;try{orb.setPointerCapture(e.pointerId)}catch{}
 open();aim(1)
}
orb.onpointermove=e=>{if(held)drag(e)}
orb.onpointerup=()=>{
 if(!held)return
 held=false;glow.press=0;setNear('')
 if(!chosen)return open()
 chosen=false
 if(performance.now()-chosenAt>=TAP)return stop()
 rest();if(mode==='listen')line(FREE)
}
orb.onpointercancel=()=>{if(held)idle()}
// Trình đọc màn hình và bàn phím chỉ gửi click.
orb.onclick=e=>{if(mode==='confirm')return submit();if(e.detail)return;if(mode==='idle')open();else stop()}
for(const k of KINDS)elNode[k].onclick=()=>{if(mode==='open')begin(k);else if(k===kind)stop()}
addEventListener('resize',()=>{measure();draw(true)})
if(typeof ResizeObserver==='function')new ResizeObserver(()=>{measure();draw(true)}).observe(pad)
document.addEventListener('visibilitychange',()=>{if(document.hidden&&frame){cancelAnimationFrame(frame);frame=0;lastStep=0}})
addEventListener('contextmenu',e=>e.preventDefault())
function caption(t){
 elText.textContent=t;elText.classList.toggle('long',t.length>90);elText.scrollTop=elText.scrollHeight
 if(t&&!hadText&&!calm.matches&&elText.animate){
  hadText=true
  elText.animate([{opacity:0},{opacity:1}],{duration:180,easing:'ease-out'})
 }
 if(!t)hadText=false
}
function confirm(t){
 asr=null;post('cancelVoice')
 show('confirm');caption(t);elText.scrollTop=0;shownAt=performance.now()
 // Câu dài thì cho thêm thời gian đọc.
 left=Math.min(8,Math.max(3,Math.ceil(t.split(/\s+/).length/5)))
 orb.style.setProperty('--wait',left+'s')
 const say=()=>line((kind==='new'?'Việc mới':'Nói tiếp')+' · tự gửi sau '+left+' giây')
 say();timer=setInterval(()=>{if(--left<1)submit();else say()},1000)
}
// Nhận chữ xong: có thì xác nhận, không thì báo và chỉ cách.
function heardAs(t){if(t)confirm(t);else idle('Em chưa nghe ra chữ nào. Anh giữ và nói lại nhé.',true)}
function submit(){
 // Ngón tay đang chạm để nói xong không được thành gửi luôn.
 if(mode!=='confirm'||left>0&&performance.now()-shownAt<400)return
 clearInterval(timer);timer=0;show('sent');line('Đã gửi cho Pi')
 post('send',{msg:elText.textContent,fresh:kind==='new'})
}
function onVoice(v){
 if(mode!=='request'&&mode!=='listen'&&mode!=='decode')return
 switch(v.event){
 case 'reset':return idle()
 case 'denied':case 'error':case 'short':case 'net':case 'noears':return idle(voiceErrors[v.event],v.event==='short')
 case 'level':if(mode==='listen'&&v.id===voiceID)glow.level=v.n/100;return
 case 'partial':if(v.id===voiceID)caption(v.text);return
 case 'text':if(v.id===voiceID)heardAs(v.text);return
 case 'tick':if(mode==='listen'&&v.id===voiceID)if(v.n>=35)line('Còn '+(45-v.n)+' giây');return
 case 'audio':if(v.id===voiceID){show('decode');line('Đang viết lại…');asr?.audio(v.n)};return
 case 'listen':{
  if(mode!=='request')return
  voiceID=v.id;show('listen');line(held?HOLD:FREE)
  if(cfg.ears==='google')return // chữ tới qua partial và text
  const job=asr=recognize(v,{start(){},error(m){if(asr===job)idle(m,true)},text(t){if(asr===job)heardAs(t)}})
 }}
}
function receive({type,v}){
 if(type==='voice')return onVoice(v)
 if(type!=='state')return
 id('card').hidden=!!v.wait
 if(v.wait){document.body.classList.remove('ready');return}
 cfg=v
 elNode.keep.setAttribute('aria-label','Nói tiếp'+(v.title?': '+v.title:''))
 // Pi bận đột ngột lúc đang đếm ngược: giữ chữ trên màn hình thì cũng không gửi được, nên về đầu.
 if(mode==='idle'||mode==='open'&&!held||mode==='sent'||v.busy||v.auto){
  idle(v.notify===false&&!v.auto?HINT+'. Thông báo đang tắt nên anh sẽ không biết lúc Pi làm xong.':'')
  if(v.auto&&!v.busy&&v.has&&v.installed&&v.mic)begin(v.auto==='NEW'?'new':'keep')
 }
 measure();draw(true)
 document.body.classList.add('ready')
}
id('undo').onclick=()=>idle()
id('again').onclick=()=>{clearInterval(timer);timer=0;begin(kind)}
id('google').onclick=()=>{post('ears',{google:true});line('Đã đổi sang bộ nghe Google. Anh nói thử lại nhé.');id('google').hidden=true}
id('app').onclick=()=>post('open')
id('away').onclick=()=>post('close')
let dark=matchMedia('(prefers-color-scheme: dark)').matches;try{if(localStorage.dark)dark=localStorage.dark==='1'}catch{}
document.documentElement.classList.toggle('dark',dark)
post('ready')
