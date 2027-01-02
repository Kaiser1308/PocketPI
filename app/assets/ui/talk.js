'use strict';
// Bảng nói: giữ nút rồi nói, thả tay thành chữ, đếm ngược rồi gửi. Chạm nhanh thì nghe tới khi chạm lần nữa.
const id=x=>document.getElementById(x),post=(a,b={})=>Native.post(JSON.stringify({a,...b}))
const TAP=350,FREE='Đang nghe · chạm lần nữa để xong'
let cfg={},mode='idle',kind='keep',held=false,downAt=0,asr=null,voiceID=0,timer=0,left=0
function line(t){id('line').textContent=t}
function show(m){
 mode=m
 const stuck=cfg.busy||cfg.has===false||cfg.installed===false
 id('hold').hidden=m==='confirm'||m==='sent'||stuck||m==='idle'&&cfg.mic===false
 id('done').hidden=m!=='confirm'
 id('text').hidden=m!=='confirm'&&m!=='sent'
 id('app').hidden=!stuck
 for(const k of ['keep','new']){const b=id(k);b.classList.toggle('on',kind===k&&(m==='request'||m==='listen'));b.disabled=m==='decode'||(m==='request'||m==='listen')&&kind!==k}
}
function idle(t){
 clearInterval(timer);timer=0;asr?.stop();asr=null;voiceID=0;held=false
 if(mode==='request'||mode==='listen'||mode==='decode')post('cancelVoice')
 show('idle')
 line(cfg.busy?'Pi đang làm việc. Chờ xong rồi gọi lại nhé.':cfg.installed===false?'Chưa cài Debian. Mở app để cài trước.':cfg.has===false?'Chưa có API key. Mở app để nhập.':cfg.mic===false?voiceErrors.denied:t||'Giữ nút rồi nói')
}
function begin(k){
 kind=k;show('request');line('Đang mở mic…');post('listen')
}
function stop(){
 if(mode==='request')return idle('Giữ lâu hơn một chút rồi nói')
 if(mode==='listen'){show('decode');line('Đang chuyển thành chữ…');post('stopVoice')}
}
for(const k of ['keep','new']){
 const b=id(k)
 b.onpointerdown=e=>{
  if(held||!e.isPrimary)return
  if(mode==='listen'||mode==='request')return stop()
  if(mode!=='idle')return
  held=true;downAt=performance.now();try{b.setPointerCapture(e.pointerId)}catch{}
  begin(k)
 }
 b.onpointerup=()=>{if(!held)return;held=false;if(performance.now()-downAt>=TAP)stop();else if(mode==='listen')line(FREE)}
 b.onpointercancel=()=>{if(held)idle()}
 // Trình đọc màn hình và bàn phím chỉ gửi click.
 b.onclick=e=>{if(e.detail===0){if(mode==='idle')begin(k);else stop()}}
}
addEventListener('contextmenu',e=>e.preventDefault())
function confirm(t){
 asr=null;post('cancelVoice')
 id('text').textContent=t;show('confirm')
 // Câu dài thì cho thêm thời gian đọc.
 left=Math.min(8,Math.max(3,Math.ceil(t.split(/\s+/).length/5)))
 const say=()=>line((kind==='new'?'Việc mới':'Tiếp tục')+' · gửi sau '+left+' giây')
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
 case 'tick':if(mode==='listen'&&v.id===voiceID)line('Đang nghe · '+v.n+'/45 giây');return
 case 'audio':if(v.id===voiceID){show('decode');line('Đang chuyển thành chữ…');asr?.audio(v.n)};return
 case 'listen':{
  if(mode!=='request')return
  voiceID=v.id;show('listen');line(held?'Đang nghe · nói xong thì thả tay':FREE)
  const job=asr=recognize(v,{start(){},error(m){if(asr===job)idle(m)},text(t){if(asr!==job)return;if(t)confirm(t);else idle('Chưa nghe rõ, anh nói lại nhé')}})
 }}
}
function receive({type,v}){
 if(type==='voice')return onVoice(v)
 if(type!=='state')return
 id('card').hidden=!!v.wait
 if(v.wait)return
 cfg=v
 id('keepHelp').textContent=v.title||'Phiên đang dùng'
 // Pi bận đột ngột lúc đang đếm ngược: giữ chữ trên màn hình thì cũng không gửi được, nên về đầu.
 if(mode==='idle'||mode==='sent'||v.busy||v.auto){
  idle(v.notify===false&&!v.auto?'Giữ nút rồi nói. Thông báo đang tắt nên anh sẽ không biết lúc Pi làm xong.':'')
  if(v.auto&&!v.busy&&v.has&&v.installed&&v.mic)begin(v.auto==='NEW'?'new':'keep')
 }
}
id('undo').onclick=()=>idle()
id('go').onclick=submit
id('app').onclick=()=>post('open')
id('away').onclick=id('close').onclick=()=>post('close')
let dark=matchMedia('(prefers-color-scheme: dark)').matches;try{if(localStorage.dark)dark=localStorage.dark==='1'}catch{}
document.documentElement.classList.toggle('dark',dark)
post('ready')
