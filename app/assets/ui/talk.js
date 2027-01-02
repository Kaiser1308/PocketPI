'use strict';
// Bảng nói. Giữ quả cầu thì hai nút bung ra, vuốt vào nút nào là nghe cho nút đó, thả tay thành chữ, đếm ngược rồi gửi.
// Thả tay khi chưa vào nút nào thì hai nút ở lại để chạm. Thả ngay khi vừa vào nút, hoặc chạm nút, thì nghe rảnh tay.
const id=x=>document.getElementById(x),post=(a,b={})=>Native.post(JSON.stringify({a,...b}))
const TAP=500,FREE='Đang nghe · chạm quả cầu để xong',HOLD='Đang nghe · nói xong thì thả tay',HINT='Giữ quả cầu rồi vuốt vào một nút'
const KINDS=['keep','new'],pad=id('pad'),orb=id('orb'),calm=matchMedia('(prefers-reduced-motion: reduce)')
let cfg={},mode='idle',kind='keep',held=false,chosen=false,chosenAt=0,asr=null,voiceID=0,timer=0,left=0,shownAt=0
function line(t){id('line').textContent=t}

// Hình: p là độ bung của hai nút (0 đến 1), x y là độ lệch, z là cỡ quả cầu. Lò xo kéo về đích rồi vòng lặp tự nghỉ.
const glow=orbit(orb.querySelector('canvas'),calm),at={p:0,x:0,y:0,z:1,vp:0,vx:0,vy:0,vz:0},to={p:0,x:0,y:0,z:1}
let frame=0
function spots(){
 const w=pad.clientWidth,h=pad.clientHeight,low=h<220,dx=low?130:Math.min(112,w/2-34)
 return {ox:w/2,oy:h-72,keep:[-dx,low?-50:-138],new:[dx,low?-50:-138]}
}
function draw(){
 const s=spots(),x=s.ox+at.x,y=s.oy+at.y
 orb.style.transform=`translate(${x-60}px,${y-60}px) scale(${at.z})`
 for(const k of KINDS){
  const nx=s.ox+s[k][0]*at.p,ny=s.oy+s[k][1]*at.p,b=id(k),w=id('wire-'+k),p=Math.max(0,Math.min(1,at.p))
  b.style.transform=`translate(${nx-32}px,${ny-32}px) scale(${.3+.7*p})`
  b.style.visibility=w.style.visibility=p<.04?'hidden':''
  // Dây chùng khi gần, căng khi kéo ra xa.
  const sag=Math.max(0,34-Math.hypot(nx-x,ny-y)*.12)*p
  // Dừng ở mép nút, không đâm vào biểu tượng.
  const cx=(x+nx)/2,cy=(y+ny)/2+sag,far=Math.hypot(nx-cx,ny-cy)||1,cut=Math.min(1,32*(.3+.7*p)/far)
  w.setAttribute('d',`M${x} ${y}Q${cx} ${cy} ${nx-(nx-cx)*cut} ${ny-(ny-cy)*cut}`)
 }
}
function step(){
 let busy=false
 for(const k of ['p','x','y','z']){
  const v='v'+k,small=k==='p'||k==='z'?.002:.1
  if(calm.matches){at[k]=to[k];at[v]=0;continue}
  at[v]=(at[v]+(to[k]-at[k])*.16)*.72;at[k]+=at[v]
  if(Math.abs(to[k]-at[k])>small||Math.abs(at[v])>small)busy=true;else at[k]=to[k]
 }
 draw();frame=busy?requestAnimationFrame(step):0
}
function aim(p,x=0,y=0){document.body.classList.toggle('open',!!p);to.p=p;to.x=x;to.y=y;if(!frame)frame=requestAnimationFrame(step)}

function show(m){
 mode=m
 const stuck=cfg.busy||cfg.has===false||cfg.installed===false,hot=m==='request'||m==='listen',sure=m==='confirm'
 pad.hidden=stuck||m==='idle'&&cfg.mic===false
 for(const k of ['undo','again'])id(k).hidden=!sure
 id('app').hidden=!stuck
 if(!sure&&m!=='sent'&&m!=='decode'&&m!=='listen')id('text').textContent=''
 id('google').hidden=true
 document.body.dataset.mode=m
 orb.disabled=m==='decode'||m==='sent';orb.setAttribute('aria-label',sure?'Gửi ngay':hot?'Nói xong':'Chọn nói tiếp hoặc việc mới')
 glow.heat=hot?1:0;glow.stir=m==='decode'?1:0;if(m!=='listen')glow.level=0
 for(const k of KINDS)for(const e of [id(k),id('wire-'+k)]){e.classList.toggle('on',hot&&kind===k);e.classList.toggle('off',hot&&kind!==k)}
 to.z=m==='listen'?1.16:m==='decode'||m==='request'?1:sure||m==='sent'?.74:1
 if(!held)rest()
}
// Chỗ nghỉ khi không có ngón tay: đang nghe rảnh tay thì hai nút rút đi cho thoáng.
function rest(){aim(mode==='open'?1:0)}
function idle(t,bad){
 clearInterval(timer);timer=0;asr?.stop();asr=null;voiceID=0;held=chosen=false
 if(mode==='request'||mode==='listen'||mode==='decode')post('cancelVoice')
 show('idle')
 line(cfg.busy?'Pi đang làm việc. Chờ xong rồi gọi lại nhé.':cfg.installed===false?'Chưa cài Debian. Mở app để cài trước.':cfg.has===false?'Chưa có API key. Mở app để nhập.':cfg.mic===false?voiceErrors.denied:t||HINT)
 // Nghe hỏng thì đưa luôn cách chữa, không bắt đi tìm trong Cài đặt.
 id('google').hidden=!(bad&&cfg.ears==='can'&&!pad.hidden)
}
function begin(k){
 kind=k;show('request');line('Đang mở mic…');post('listen')
}
function stop(){
 if(mode==='request')return idle('Chưa kịp nghe. Vuốt vào nút rồi giữ thêm một chút.')
 if(mode==='listen'){held=chosen=false;show('decode');line('Đang viết lại…');post('stopVoice')}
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
 if(mode==='confirm')return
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
 rest();if(mode==='listen')line(FREE)
}
orb.onpointercancel=()=>{if(held)idle()}
// Trình đọc màn hình và bàn phím chỉ gửi click.
orb.onclick=e=>{if(mode==='confirm')return submit();if(e.detail)return;if(mode==='idle')open();else stop()}
for(const k of KINDS)id(k).onclick=()=>{if(mode==='open')begin(k);else if(k===kind)stop()}
addEventListener('resize',draw)
addEventListener('contextmenu',e=>e.preventDefault())
function caption(t){const e=id('text');e.textContent=t;e.classList.toggle('long',t.length>90);e.scrollTop=e.scrollHeight}
function confirm(t){
 asr=null;post('cancelVoice')
 show('confirm');caption(t);id('text').scrollTop=0;shownAt=performance.now()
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
 post('send',{msg:id('text').textContent,fresh:kind==='new'})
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
id('again').onclick=()=>{clearInterval(timer);timer=0;begin(kind)}
id('google').onclick=()=>{post('ears',{google:true});line('Đã đổi sang bộ nghe Google. Anh nói thử lại nhé.');id('google').hidden=true}
id('app').onclick=()=>post('open')
id('away').onclick=()=>post('close')
let dark=matchMedia('(prefers-color-scheme: dark)').matches;try{if(localStorage.dark)dark=localStorage.dark==='1'}catch{}
document.documentElement.classList.toggle('dark',dark)
post('ready')
