'use strict';
// Bảng nói. Giữ quả cầu thì hai nút bung ra, vuốt vào nút nào là nghe cho nút đó, thả tay thành chữ, đếm ngược rồi gửi.
// Thả tay khi chưa vào nút nào thì hai nút ở lại để chạm. Thả ngay khi vừa vào nút, hoặc chạm nút, thì nghe rảnh tay.
const id=x=>document.getElementById(x),post=(a,b={})=>Native.post(JSON.stringify({a,...b}))
const TAP=500,FREE='Đang nghe · chạm quả cầu để xong',HOLD='Đang nghe · nói xong thì thả tay',HINT='Giữ quả cầu, vuốt vào nút rồi nói'
const KINDS=['keep','new'],pad=id('pad'),orb=id('orb'),calm=matchMedia('(prefers-reduced-motion: reduce)')
let cfg={},mode='idle',kind='keep',held=false,chosen=false,chosenAt=0,asr=null,voiceID=0,timer=0,left=0
function line(t){id('line').textContent=t}

// Hình: p là độ bung (0 đến 1), x y là độ lệch của quả cầu. Lò xo kéo về đích rồi vòng lặp tự nghỉ.
const at={p:0,x:0,y:0,vp:0,vx:0,vy:0},to={p:0,x:0,y:0}
let frame=0
function spots(){
 const w=pad.clientWidth,h=pad.clientHeight,low=h<220,dx=low?130:Math.min(110,w/2-36)
 return {ox:w/2,oy:h-58,keep:[-dx,low?-62:-126],new:[dx,low?-62:-126]}
}
function draw(){
 const s=spots(),x=s.ox+at.x,y=s.oy+at.y
 orb.style.transform=`translate(${x-48}px,${y-48}px)`
 for(const k of KINDS){
  const nx=s.ox+s[k][0]*at.p,ny=s.oy+s[k][1]*at.p,b=id(k),w=id('wire-'+k),p=Math.max(0,Math.min(1,at.p))
  b.style.transform=`translate(${nx-32}px,${ny-32}px) scale(${.3+.7*p})`
  b.style.visibility=w.style.visibility=p<.04?'hidden':''
  // Dây chùng khi gần, căng khi kéo ra xa.
  const sag=Math.max(0,34-Math.hypot(nx-x,ny-y)*.12)*p
  w.setAttribute('d',`M${x} ${y}Q${(x+nx)/2} ${(y+ny)/2+sag} ${nx} ${ny}`)
 }
}
function step(){
 let busy=false
 for(const k of ['p','x','y']){
  const v='v'+k,small=k==='p'?.002:.1
  if(calm.matches){at[k]=to[k];at[v]=0;continue}
  at[v]=(at[v]+(to[k]-at[k])*.16)*.72;at[k]+=at[v]
  if(Math.abs(to[k]-at[k])>small||Math.abs(at[v])>small)busy=true;else at[k]=to[k]
 }
 draw();frame=busy?requestAnimationFrame(step):0
}
function aim(p,x=0,y=0){to.p=p;to.x=x;to.y=y;if(!frame)frame=requestAnimationFrame(step)}

function show(m){
 mode=m
 const stuck=cfg.busy||cfg.has===false||cfg.installed===false,hot=m==='request'||m==='listen'
 pad.hidden=m==='confirm'||m==='sent'||stuck||m==='idle'&&cfg.mic===false
 id('done').hidden=m!=='confirm'
 id('text').hidden=m!=='confirm'&&m!=='sent'
 id('app').hidden=!stuck
 document.body.classList.toggle('listen',m==='listen');document.body.classList.toggle('decode',m==='decode')
 orb.disabled=m==='decode';orb.setAttribute('aria-label',hot?'Nói xong':'Chọn nói tiếp hoặc việc mới')
 orb.style.setProperty('--level',0)
 for(const k of KINDS)for(const e of [id(k),id('wire-'+k)]){e.classList.toggle('on',hot&&kind===k);e.classList.toggle('off',hot&&kind!==k)}
 if(!held)aim(hot||m==='open'?1:0)
}
function idle(t){
 clearInterval(timer);timer=0;asr?.stop();asr=null;voiceID=0;held=chosen=false
 if(mode==='request'||mode==='listen'||mode==='decode')post('cancelVoice')
 show('idle')
 line(cfg.busy?'Pi đang làm việc. Chờ xong rồi gọi lại nhé.':cfg.installed===false?'Chưa cài Debian. Mở app để cài trước.':cfg.has===false?'Chưa có API key. Mở app để nhập.':cfg.mic===false?voiceErrors.denied:t||HINT)
}
function begin(k){
 kind=k;show('request');line('Đang mở mic…');post('listen')
}
function stop(){
 if(mode==='request')return idle('Chưa kịp nghe, anh giữ lâu hơn một chút nhé')
 if(mode==='listen'){held=chosen=false;show('decode');line('Đang chuyển thành chữ…');post('stopVoice')}
}
function open(){show('open');line(held?'Vuốt vào một nút':'Chạm một nút rồi nói')}
function drag(e){
 const r=pad.getBoundingClientRect(),s=spots(),x=e.clientX-r.left-s.ox,y=e.clientY-r.top-s.oy
 const far=Math.hypot(x,y)||1,pull=Math.min(far,150)*.4/far
 aim(1,x*pull,y*pull)
 for(const k of KINDS){
  if(Math.hypot(x-s[k][0],y-s[k][1])>50||chosen&&kind===k)continue
  // Đang nghe mà vuốt sang nút kia thì đổi ý, không phải nói lại.
  if(chosen){kind=k;show(mode)}else{chosen=true;chosenAt=performance.now();begin(k)}
 }
}
orb.onpointerdown=e=>{
 if(held||!e.isPrimary)return
 if(mode==='listen'||mode==='request')return stop()
 if(mode!=='idle'&&mode!=='open')return
 held=true;chosen=false;try{orb.setPointerCapture(e.pointerId)}catch{}
 open();aim(1)
}
orb.onpointermove=e=>{if(held)drag(e)}
orb.onpointerup=()=>{
 if(!held)return
 held=false
 if(!chosen)return open()
 chosen=false
 if(performance.now()-chosenAt>=TAP)return stop()
 aim(1);if(mode==='listen')line(FREE)
}
orb.onpointercancel=()=>{if(held)idle()}
// Trình đọc màn hình và bàn phím chỉ gửi click.
orb.onclick=e=>{if(e.detail)return;if(mode==='idle')open();else stop()}
for(const k of KINDS)id(k).onclick=()=>{if(mode==='open')begin(k);else if(k===kind)stop()}
addEventListener('resize',draw)
addEventListener('contextmenu',e=>e.preventDefault())
function confirm(t){
 asr=null;post('cancelVoice')
 id('text').textContent=t;show('confirm')
 // Câu dài thì cho thêm thời gian đọc.
 left=Math.min(8,Math.max(3,Math.ceil(t.split(/\s+/).length/5)))
 const say=()=>line((kind==='new'?'Việc mới':'Nói tiếp')+' · gửi sau '+left+' giây')
 say();timer=setInterval(()=>{if(--left<1)submit();else say()},1000)
}
function submit(){
 if(mode!=='confirm')return
 clearInterval(timer);timer=0;show('sent');line('Đã gửi cho Pi')
 post('send',{msg:id('text').textContent,fresh:kind==='new'})
}
function onVoice(v){
 if(mode!=='request'&&mode!=='listen'&&mode!=='decode')return
 switch(v.event){
 case 'reset':return idle()
 case 'denied':case 'error':case 'short':return idle(voiceErrors[v.event])
 case 'level':if(mode==='listen'&&v.id===voiceID)orb.style.setProperty('--level',v.n/100);return
 case 'tick':if(mode==='listen'&&v.id===voiceID)if(v.n>=35)line('Còn '+(45-v.n)+' giây');return
 case 'audio':if(v.id===voiceID){show('decode');line('Đang chuyển thành chữ…');asr?.audio(v.n)};return
 case 'listen':{
  if(mode!=='request')return
  voiceID=v.id;show('listen');line(held?HOLD:FREE)
  const job=asr=recognize(v,{start(){},error(m){if(asr===job)idle(m)},text(t){if(asr!==job)return;if(t)confirm(t);else idle('Chưa nghe rõ, anh nói lại nhé')}})
 }}
}
function receive({type,v}){
 if(type==='voice')return onVoice(v)
 if(type!=='state')return
 id('card').hidden=!!v.wait
 if(v.wait)return
 cfg=v
 id('keep').setAttribute('aria-label','Nói tiếp'+(v.title?': '+v.title:''))
 // Pi bận đột ngột lúc đang đếm ngược: giữ chữ trên màn hình thì cũng không gửi được, nên về đầu.
 if(mode==='idle'||mode==='open'&&!held||mode==='sent'||v.busy||v.auto){
  idle(v.notify===false&&!v.auto?HINT+'. Thông báo đang tắt nên anh sẽ không biết lúc Pi làm xong.':'')
  if(v.auto&&!v.busy&&v.has&&v.installed&&v.mic)begin(v.auto==='NEW'?'new':'keep')
 }
}
id('undo').onclick=()=>idle()
id('go').onclick=submit
id('app').onclick=()=>post('open')
id('away').onclick=()=>post('close')
let dark=matchMedia('(prefers-color-scheme: dark)').matches;try{if(localStorage.dark)dark=localStorage.dark==='1'}catch{}
document.documentElement.classList.toggle('dark',dark)
post('ready')
