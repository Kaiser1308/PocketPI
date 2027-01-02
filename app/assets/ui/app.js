'use strict';
let treeExport=null
function systemView(v){
 sheet('Hồ sơ và hệ thống')
 const label=(s)=>panel.append(el('p','section',s))
 label('Ghi nhớ giữa các phiên')
 const text=el('textarea','editor');text.id='memo';text.rows=4;text.maxLength=800;text.value=v.profile;text.placeholder='Tên anh, tên trợ lý và cách xưng hô…'
 panel.append(text,btn('Dùng Kaiser và Drak','user-round',()=>{text.value='Người dùng tên Kaiser, xưng anh. Trợ lý tên Drak, xưng em và gọi người dùng là anh Kaiser.'},'subtle'),el('p','','Hồ sơ này đi kèm mỗi yêu cầu AI, kể cả khi đổi máy chủ. Xóa nội dung và bấm Lưu để quên. Lịch sử các phiên vẫn riêng.'))
 function option(k,title){
  const l=el('label','switch'),c=el('input');c.type='checkbox';c.id='sys-'+k;c.checked=v[k];l.append(c,document.createTextNode(title));panel.append(l)
 }
 label('Quyền và hiệu năng')
 panel.append(btn('Quyền của Pi','shield',permView),btn('Server SSH đã lưu','server',()=>post('servers')))
 option('eco','Tiết kiệm token · Rút gọn hướng dẫn mặc định')
 option('small','Ưu tiên ít RAM · Có thể khởi động chậm hơn')
 option('fast','Tăng tốc Linux · Bản thử. Lệnh lỗi lạ thì tắt đi')
 option('keep','Giữ Pi 60 giây khi app đang mở')
 option('guide','Đọc AGENTS.md khi khởi động')
 option('skills','Nạp Skills đã cài')
 panel.append(btn('Lưu hồ sơ và tùy chọn','check',()=>{
  let values={profile:text.value};for(let k of ['fast','keep','guide','skills','eco','small'])values[k]=id('sys-'+k).checked
  post('prefs',values)
 },'primary'))
 label('Hướng dẫn và kỹ năng')
 panel.append(btn('Sửa /work/AGENTS.md','file-pen',()=>post('editGuide',{name:''})))
 for(let name of v.list)panel.append(btn(name,'book-open',()=>post('editGuide',{name})))
 const input=el('input');input.placeholder='Tên skill, ví dụ bao-cao';input.maxLength=48
 panel.append(input,btn('Tạo hoặc mở skill','plus',()=>{let name=input.value.trim();if(!/^[a-z0-9-]+$/.test(name))return toast('Dùng a–z, 0–9 và dấu gạch ngang');post('editGuide',{name})},'subtle'))
 label('Thư mục Android')
 for(let f of v.trees){
  let row=el('div','file');row.append(btn(f.name+(f.write?' · Đọc ghi':' · Đọc'),'folder',()=>post('tree',{uri:f.uri})),btn('','unlink',()=>post('tree',{uri:f.uri,forget:true})));panel.append(row)
 }
 panel.append(btn('Kết nối chỉ đọc','folder-plus',()=>post('folder',{write:false})),btn('Kết nối đọc và ghi','folder-plus',()=>post('folder',{write:true})),el('p','','Chọn từng thư mục có tệp cần dùng. Nhập tệp vào /work hoặc xuất bản sao. Chạm biểu tượng ngắt liên kết để thu hồi quyền.'))
 label('Mạng Android')
 panel.append(btn('Xem thông tin mạng','activity',()=>post('network')),el('p','','Xem IP, DNS, gateway và loại mạng do Android cung cấp. Không quét thiết bị. Chỉ chia sẻ với Pi khi anh cho phép.'))
 label('Môi trường')
 panel.append(el('p','callout', 'Pi '+(v.engine||'1.12.0 · gốc')+' · '+(v.warm?'Đang chờ':v.retiring?'Đang dừng':'Đã dừng')+'\nRAM tiến trình Android '+v.ram+' MB · Máy còn '+v.free+' MB khả dụng. Không bao gồm tiến trình con.'))
 if(v.warm)panel.append(btn('Dừng Pi ngay','square',()=>post('release')))
 panel.append(btn('Cập nhật Pi từ npm','arrow-up-circle',()=>post('update')))
 if(v.engine)panel.append(btn('Quay về Pi gốc','undo-2',()=>post('factory')))
 label('Sao lưu Debian')
 panel.append(el('p','','Bao gồm thư viện, file và hội thoại. Bản sao không mã hóa, có thể chứa thông tin riêng tư. Không gồm key trong Keystore hoặc hồ sơ app.'),btn('Tạo bản sao .pp4','download',()=>post('backup')),btn('Phục hồi từ bản sao','archive-restore',()=>post('restore')))
 if(v.old)panel.append(btn('Xóa '+v.old+' bản Debian cũ sau phục hồi','trash-2',()=>post('cleanOld')))
}
const perms={ask:['Hỏi từng lệnh','shield','Mỗi lệnh, ghi hoặc sửa tệp đều chờ anh đồng ý. Trong hộp hỏi có nút Hết lượt này.'],
 turn:['Cho phép hết lượt tới','shield-check','Lượt chat tới chạy không hỏi, trên điện thoại và mọi server đã lưu. Xong lượt thì hỏi lại.'],
 full:['Toàn quyền','shield-alert','Không hỏi nữa cho tới khi anh tắt, kể cả lệnh sửa và xóa trên server.']}
function permView(){
 if(busy)return toast('Hãy chờ Pi hoàn tất')
 sheet('Quyền của Pi')
 const cur=cfg.perm||'ask'
 for(const [mode,[name,icon,help]] of Object.entries(perms)){
  const active=cur===mode
  const b=el('button','perm-card'+(active?' active':''))
  b.dataset.mode=mode
  b.innerHTML=ico(icon)
  const body=el('span','card-body')
  body.append(el('span','cut',name),el('small','',help))
  b.append(body)
  if(active)b.insertAdjacentHTML('beforeend',ico('check'))
  b.onclick=()=>{closePanel();post('perm',{mode})}
  panel.append(b)
 }
 panel.append(el('p','callout','Server kết nối lần đầu luôn hỏi vân tay, kể cả khi toàn quyền.'))
}
function serversView(list){
 sheet('Server SSH đã lưu')
 if(list.length){
  panel.append(el('p','callout','Nói với Pi, ví dụ: “dùng mẫu '+list[0].n+' xem log hôm nay”.'))
  for(const s of list){
   const b=el('button','server')
   b.innerHTML=ico('server')
   const body=el('span','card-body')
   body.append(el('span','cut','Mẫu '+s.n+' · '+s.label),el('small','mono',s.user+'@'+s.host+(s.port===22?'':':'+s.port)))
   if(s.note)body.append(el('small','note',s.note))
   b.append(body)
   b.onclick=()=>serverForm(s)
   panel.append(b)
  }
 }else{
  const empty=el('div','empty-card')
  empty.innerHTML=ico('server')
  empty.append(el('strong','','Chưa có server SSH'),el('p','','Lưu server một lần, sau đó bảo Pi dùng mẫu nào.'))
  panel.append(empty)
 }
 panel.append(btn('Thêm server','plus',()=>serverForm(),'primary'),el('p','callout','Pi thấy tên, địa chỉ, tài khoản và ghi chú, không thấy mật khẩu hay khóa. Lệnh và kết quả vẫn được gửi tới nhà cung cấp AI.'))
}
function serverForm(s){
 sheet(s?'Mẫu '+s.n:'Thêm server')
 const f={}
 function field(k,title,value='',type='text',hint='',parent=panel){
  const l=el('label','',title),i=el(type==='area'?'textarea':'input');if(type==='area'){i.className='editor';i.rows=4}else i.type=type
  i.id='sv-'+k;i.value=value;i.placeholder=hint;i.autocomplete='off';i.autocapitalize='off';i.spellcheck=false;l.append(i);parent.append(l);f[k]=i;return l
 }
 field('label','Tên mẫu',s?.label,'text','Server công ty')
 const row=el('div','row-host');panel.append(row)
 field('host','Địa chỉ',s?.host,'text','192.0.2.10 hoặc ten-mien.vn',row)
 field('port','Cổng',s?.port||22,'text','22',row);f.port.inputMode='numeric'
 field('user','Tài khoản',s?.user,'text','deploy')
 const kl=el('label','','Đăng nhập bằng'),kind=el('select');kind.id='sv-kind'
 for(const [v,t] of [['password','Mật khẩu'],['key','Khóa SSH riêng']]){const o=el('option','',t);o.value=v;kind.append(o)}
 kind.value=s?.kind||'password';kl.append(kind);panel.append(kl)
 const pw=field('password','Mật khẩu','','password'),keyBox=el('div','key-box');panel.append(keyBox)
 const k=field('key','Nội dung khóa','','area','',keyBox),ph=field('passphrase','Mật khẩu của khóa, nếu có','','password','',keyBox)
 k.after(btn('Chọn tệp khóa','file-plus',()=>post('keyFile'),'subtle'))
 const keep=()=>{pw.hidden=kind.value!=='password';keyBox.hidden=kind.value!=='key'
  const same=s&&s.kind===kind.value&&s.host===f.host.value.trim()&&String(s.port)===f.port.value.trim()&&s.user===f.user.value.trim()
  f.password.placeholder=f.key.placeholder=same?'Đã lưu · bỏ trống để giữ':'Nhập mới'}
 kind.onchange=f.host.oninput=f.port.oninput=f.user.oninput=keep;keep()
 field('note','Ghi chú cho Pi',s?.note,'text','Source ở /var/www/abc');f.note.maxLength=500
 let forget
 if(s?.trusted){const l=el('label','switch');forget=el('input');forget.type='checkbox';forget.id='sv-forget';l.append(forget,document.createTextNode('Quên khóa server (khi server vừa cài lại)'));panel.append(l)}
 const actions=el('div','form-actions');panel.append(actions)
 actions.append(btn('Lưu mẫu','check',()=>{
  const v={kind:kind.value,forget:!!forget?.checked};if(s)v.n=s.n
  for(const n of ['label','host','port','user','note'])v[n]=f[n].value
  if(kind.value==='password')v.password=f.password.value;else{v.key=f.key.value;v.passphrase=f.passphrase.value}
  post('serverSave',v)
 },'primary'))
 if(s)actions.append(btn('Thử đăng nhập','activity',()=>{closePanel();post('serverTest',{n:s.n})},'outline'),btn('Xóa mẫu','trash-2',()=>post('serverDelete',{n:s.n}),'danger'))
 actions.append(btn('Quay lại danh sách','corner-left-up',()=>post('servers'),'ghost'))
}
function notesView(v){
 sheet('Kho ghi chú')
 panel.append(el('p','callout',v.on?'Nói với Pi, ví dụ: “tìm hiểu giúp anh cái này rồi lưu vào kho”. App tự đưa lên GitHub khi xong lượt.':'Pi lưu tài liệu và kết quả tìm hiểu vào /work/kho, app tự đồng bộ với một repo GitHub riêng tư.'))
 if(v.on){
  panel.append(el('p',v.error?'callout warn':'',(v.at?'Đồng bộ lần cuối '+new Date(v.at).toLocaleString('vi-VN'):'Chưa đồng bộ lần nào')+(v.error?'\nLần gần nhất lỗi: '+v.error:'')))
  const now=el('div','form-actions')
  now.append(btn('Đồng bộ ngay','arrow-up',()=>{closePanel();post('notesSync')},'primary'),btn('Xem ghi chú','folder-open',()=>post('files',{path:'kho'}),'outline'))
  panel.append(now)
 }
 const field=(key,title,value,type,hint)=>{const l=el('label','',title),i=el('input');i.id=key;i.type=type;i.value=value;i.placeholder=hint;i.autocomplete='off';i.autocapitalize='off';i.spellcheck=false;l.append(i);panel.append(l);return i}
 const repo=field('nt-repo','Repo riêng tư',v.repo,'text','tên/repo'),token=field('nt-token','Token GitHub','','password',v.on?'Đã lưu · bỏ trống để giữ':'github_pat_…')
 const actions=el('div','form-actions');panel.append(actions)
 actions.append(btn(v.on?'Lưu thay đổi':'Lưu và đồng bộ','check',()=>{closePanel();post('notesSave',{repo:repo.value,token:token.value})},v.on?'outline':'primary'))
 if(v.on)actions.append(btn('Ngắt kho','unlink',()=>post('notesForget'),'danger'))
 panel.append(el('p','callout','Tạo token ở GitHub → Settings → Developer settings → Fine-grained tokens: chọn Only select repositories với đúng repo này, mục Contents đặt Read and write. Token mã hóa trên máy, Pi không thấy. Ghi chú Pi đọc vẫn được gửi tới nhà cung cấp AI.'))
}
function networkView(v){
 sheet('Thông tin mạng Android')
 const lines=[['Trạng thái',v.status],['Kết nối',v.connected?'Có':'Không'],['Loại mạng',(v.transport||[]).join(', ')||'Không rõ'],
  ['Interface',v.interface||'Không rõ'],['IP/prefix',(v.addresses||[]).map(a=>a.address+'/'+a.prefixLength).join('\n')||'Không rõ'],
  ['DNS',(v.dns||[]).join('\n')||'Không rõ'],['Gateway',(v.routes||[]).filter(r=>r.default&&r.gateway).map(r=>r.gateway).join('\n')||'Không rõ'],
  ['Internet đã xác thực',v.validated==null?'Không rõ':v.validated?'Có':'Không'],['Mạng tính phí',v.metered==null?'Không rõ':v.metered?'Có':'Không']]
 for(const [name,value] of lines)panel.append(el('p','section',name),el('p','',String(value)))
 panel.append(el('p','callout','Dữ liệu tại thời điểm '+new Date(v.capturedAtMs).toLocaleTimeString()+'. Đây không phải danh sách thiết bị LAN.'),
  btn('Làm mới','activity',()=>post('network'),'outline'),
  btn(v.shareNetwork?'Ngừng cho Pi đọc mạng':'Cho Pi đọc mạng','check',()=>post('networkAccess',{enabled:!v.shareNetwork}),v.shareNetwork?'':'primary'),
  el('p','',v.shareNetwork?'Pi có thể đọc snapshot của tác vụ tiếp theo, chỉ khi cần.':'Thông tin hiển thị cục bộ, chưa cấp cho Pi.'))
}
function folderView(v){
 sheet(v.name)
 panel.append(el('p','callout','Chạm tệp để nhập bản sao vào /work. Chỉ hiển thị tệp trực tiếp trong thư mục.'))
 for(let f of v.items)panel.append(btn(f.name,'file-plus',()=>{closePanel();post('tree',{uri:v.uri,doc:f.doc})}))
 if(!v.items.length)panel.append(el('p','','Không thấy tệp.'))

}
function editView(v){
 sheet(v.name||'AGENTS.md')
 let e=el('textarea','editor');e.rows=10;e.maxLength=29999;e.value=v.body
 panel.append(e,el('p','','Chỉ dùng hướng dẫn tin cậy. Bật tùy chọn tương ứng trong Hồ sơ và hệ thống để áp dụng.'),btn('Lưu tệp','save',()=>{closePanel();post('editGuide',{name:v.name,body:e.value})},'primary'))

}
function chooseDest(v){
 const path=treeExport;treeExport=null;sheet('Xuất bản sao')
 for(const t of v.trees)if(t.write)panel.append(btn(t.name,'folder',()=>{closePanel();post('tree',{uri:t.uri,path})}))
 panel.append(btn('Chọn vị trí khác','download',()=>{closePanel();post('export',{path})}))

}

const $=s=>document.querySelector(s),id=s=>document.getElementById(s),el=(t,c='',s='')=>{let e=document.createElement(t);e.className=c;e.textContent=s;return e};
const ico=glyph,post=(a,b={})=>Native.post(JSON.stringify({a,...b}));
const reducedMotion=()=>matchMedia('(prefers-reduced-motion: reduce)').matches;
let cfg={},busy=false,attached=[],live=null,tools=new Map(),timer,hideTimer,path='',tab='',ticks=0,paid=0,lastPerm='';
let panelOpen=false,panelSeq=0,closeTimer=0,followStream=true,scrollRaf=0,lastTop=0,touchY=null;
let dragId=null,dragY0=0,dragT0=0,dragDy=0,dragH=220,dragging=false;
const feed=id('feed'),box=id('prompt'),panel=id('panel'),main=id('scroll'),side=$('aside');
function btn(text,icon,fn,c=''){let b=el('button',c);if(icon)b.innerHTML=ico(icon);b.append(el('span','cut',text));b.onclick=fn;return b}
function toast(t){
 const elToast=id('toast')
 clearTimeout(timer);clearTimeout(hideTimer)
 elToast.textContent=t
 elToast.hidden=false
 if(reducedMotion()){
  elToast.classList.add('show')
 }else{
  elToast.classList.remove('show')
  void elToast.offsetWidth
  elToast.classList.add('show')
 }
 timer=setTimeout(()=>{
  elToast.classList.remove('show')
  if(reducedMotion()){elToast.hidden=true;return}
  hideTimer=setTimeout(()=>{if(!elToast.classList.contains('show'))elToast.hidden=true},220)
 },3200)
}
let drawing=false
function bottom(){
 if(drawing||document.hidden)return
 if(scrollRaf){cancelAnimationFrame(scrollRaf);scrollRaf=0}
 main.scrollTop=main.scrollHeight
 lastTop=main.scrollTop
}
function scheduleBottom(){
 if(!followStream||drawing||document.hidden||scrollRaf)return
 scrollRaf=requestAnimationFrame(()=>{
  scrollRaf=0
  if(followStream&&!drawing&&!document.hidden){main.scrollTop=main.scrollHeight;lastTop=main.scrollTop}
 })
}
function stopFollow(){
 followStream=false
 if(scrollRaf){cancelAnimationFrame(scrollRaf);scrollRaf=0}
}
main.addEventListener('touchstart',e=>{if(e.touches.length===1)touchY=e.touches[0].clientY},{passive:true})
main.addEventListener('touchmove',e=>{
 if(touchY===null||e.touches.length!==1)return
 const y=e.touches[0].clientY,dy=y-touchY
 if(dy>4&&main.scrollTop>0){stopFollow();touchY=y}
 else if(dy<-4)touchY=y
},{passive:true})
main.addEventListener('touchend',()=>{touchY=null},{passive:true})
main.addEventListener('touchcancel',()=>{touchY=null},{passive:true})
main.addEventListener('wheel',e=>{if(e.deltaY<0&&main.scrollTop>0)stopFollow()},{passive:true})
window.addEventListener('keydown',e=>{
 if(e.target===box||/INPUT|TEXTAREA|SELECT/.test(e.target?.tagName))return
 if((e.key==='ArrowUp'||e.key==='PageUp'||e.key==='Home')&&main.scrollTop>0)stopFollow()
})
main.addEventListener('scroll',()=>{
 const top=main.scrollTop
 if(drawing){lastTop=top;return}
 const gap=main.scrollHeight-top-main.clientHeight
 if(top<lastTop-1&&gap>24)stopFollow()
 else if(!followStream&&top>=lastTop-1&&gap<80)followStream=true
 lastTop=top
},{passive:true})
function trimFeed(){
 if(feed.childElementCount<=240)return
 while(feed.childElementCount>200)feed.firstElementChild.remove()
 while(feed.firstElementChild&&!feed.firstElementChild.classList.contains('user')&&feed.childElementCount>180)feed.firstElementChild.remove()
 lastTop=main.scrollTop
}
function onceAnim(node,cls){
 if(reducedMotion())return
 node.classList.remove(cls)
 if(node.isConnected)void node.offsetWidth
 node.classList.add(cls)
 node.addEventListener('animationend',()=>node.classList.remove(cls),{once:true})
}
function append(e){
 if(drawing){feed.append(e);return e}
 id('empty').hidden=true
 onceAnim(e,'enter')
 feed.append(e)
 if(followStream)bottom()
 return e
}
function resetDrag(){
 dragId=null;dragDy=0;dragging=false
 side.classList.remove('dragging');id('shade').classList.remove('dragging')
 side.style.transform='';id('shade').style.opacity=''
}
function hidePanelNow(seq){
 if(seq!==panelSeq||panelOpen)return
 clearTimeout(closeTimer);closeTimer=0
 resetDrag()
 side.hidden=id('shade').hidden=true
 side.classList.remove('closing')
 panel.replaceChildren()
}
function closePanel(){
 wanted=''
 if(!panelOpen&&side.hidden)return
 const seq=++panelSeq
 panelOpen=false;tab=''
 clearTimeout(closeTimer);closeTimer=0
 resetDrag()
 side.classList.remove('open')
 id('shade').classList.remove('open')
 if(reducedMotion()){hidePanelNow(seq);return}
 side.classList.add('closing')
 closeTimer=setTimeout(()=>hidePanelNow(seq),260)
}
side.addEventListener('transitionend',e=>{
 if(e.target===side&&e.propertyName==='transform'&&!panelOpen)hidePanelNow(panelSeq)
})
side.addEventListener('pointerdown',e=>{
 if(!panelOpen||side.classList.contains('drawer')||e.button>0)return
 if(panel.contains(e.target)||id('close').contains(e.target))return
 dragId=e.pointerId;dragY0=e.clientY;dragT0=performance.now();dragDy=0;dragH=Math.max(220,side.offsetHeight);dragging=false
 try{side.setPointerCapture(dragId)}catch{}
})
side.addEventListener('pointermove',e=>{
 if(e.pointerId!==dragId)return
 const dy=Math.max(0,e.clientY-dragY0)
 if(!dragging&&dy<6)return
 if(!dragging){dragging=true;side.classList.add('dragging');id('shade').classList.add('dragging')}
 dragDy=dy
 side.style.transform='translate3d(0,'+dy+'px,0)'
 id('shade').style.opacity=String(Math.max(0,1-dy/dragH))
})
function finishDrag(e){
 if(e.pointerId!==dragId)return
 const was=dragging,dy=dragDy,dt=performance.now()-dragT0
 try{side.releasePointerCapture(e.pointerId)}catch{}
 dragId=null;dragDy=0;dragging=false
 if(!was)return
 const dismiss=e.type==='pointerup'&&(dy>80||(dy>36&&dt<220))
 side.classList.remove('dragging');id('shade').classList.remove('dragging')
 if(dismiss){closePanel();return}
 void side.offsetWidth
 side.style.transform='';id('shade').style.opacity=''
}
side.addEventListener('pointerup',finishDrag)
side.addEventListener('pointercancel',finishDrag)
function sheet(t,drawer=false){
 wanted=''
 const seq=++panelSeq
 clearTimeout(closeTimer);closeTimer=0
 resetDrag()
 const wasOpen=panelOpen
 const modeChanged=side.classList.contains('drawer')!==drawer
 panelOpen=true;tab=t
 id('title').textContent=t
 panel.replaceChildren();panel.scrollTop=0
 if(wasOpen&&!modeChanged){
  onceAnim(panel,'swap')
  return
 }
 side.classList.remove('closing','open')
 id('shade').classList.remove('open')
 side.classList.toggle('drawer',drawer)
 side.hidden=id('shade').hidden=false
 if(reducedMotion()){
  side.classList.add('open');id('shade').classList.add('open');return
 }
 void side.offsetWidth
 if(seq!==panelSeq)return
 side.classList.add('open')
 id('shade').classList.add('open')
}
function back(){if(voiceMode){endVoice();return true}if(panelOpen){closePanel();return true}return false}
function theme(dark){document.documentElement.classList.toggle('dark',dark);try{localStorage.dark=dark?'1':'0'}catch{}post('theme',{dark})}
function settings(){
 if(busy)return toast('Hãy chờ Pi hoàn tất')
 sheet('Cài đặt')
 panel.innerHTML='<label>Bộ nghe giọng nói<select id="ears"><option value="">TinyASR · trên máy</option><option value="google">Google · nghe chuẩn hơn</option></select></label><p id="earsHelp"></p><label>Ngôn ngữ mic<select id="spoken"><option value="vi">Tiếng Việt</option><option value="en">English</option></select></label><label>Ngôn ngữ trả lời<select id="reply"><option value="vi">Tiếng Việt</option><option value="en">English</option><option value="mic">Theo ngôn ngữ mic</option></select></label><p id="langHelp">Thay đổi ngôn ngữ được lưu ngay.</p><label class="switch"><input type="checkbox" id="cue"> Nói câu xác nhận</label><p id="cueHelp">Chỉ cho việc giao bằng bảng nói: nói một câu ngắn lúc nhận việc, lúc xong và lúc cần anh duyệt. Không đọc câu trả lời. Máy để im lặng thì không nói.</p><label>Nhà cung cấp<select id="provider"><option>DeepSeek Flash</option><option>DeepSeek V4 Pro</option><option>Tùy chỉnh · OpenAI Chat Completions</option></select></label><div id="custom"><label>Base URL · HTTPS<input id="url" placeholder="https://api.example.com/v1"></label><label>Model ID<input id="mid" placeholder="model-id"></label></div><label>API key<input type="password" id="secret" autocomplete="off"></label><label class="switch"><input type="checkbox" id="save"> Lưu key bằng Android Keystore</label><p id="warn" class="callout"></p>'
 const about=()=>id('earsHelp').textContent=id('ears').value?'Ra chữ ngay lúc đang nói. Âm thanh được gửi tới Google, thường cần mạng.':'Chạy ngay trên máy, âm thanh không gửi đi đâu. Câu ngắn tiếng Việt hay nghe sót.'
 id('ears').value=cfg.ears||'';about();id('ears').onchange=()=>{about();post('ears',{google:!!id('ears').value})}
 id('cue').checked=!cfg.mute;id('cue').onchange=()=>post('spoken',{on:id('cue').checked})
 id('spoken').value=cfg.speech||'vi';id('reply').value=cfg.reply||'vi'
 id('spoken').onchange=id('reply').onchange=()=>post('language',{lang:id('spoken').value,reply:id('reply').value})
 const provider=id('provider'),ids=['deepseek-flash','deepseek-v4-pro'],ds='https://api.deepseek.com'
 provider.selectedIndex=cfg.url===ds&&ids.includes(cfg.model)?ids.indexOf(cfg.model):2
 id('url').value=provider.selectedIndex===2?cfg.url:''
 id('mid').value=provider.selectedIndex===2?cfg.model:''
 id('save').checked=!!cfg.saved
 function toggle(){const custom=provider.selectedIndex===2;id('custom').hidden=!custom
 const change=(custom?id('url').value.trim().replace(/\/+$/,''):ds)!==cfg.url
 id('secret').placeholder=cfg.has&&!change?'Đã nhập · bỏ trống để giữ':'Nhập key mới'
 id('warn').textContent=change?'Đổi máy chủ sẽ tạo phiên mới. Key cũ không được chuyển sang.':'Pi có thể chạy lệnh và gửi nội dung tệp đến API. Chỉ dùng máy chủ và tệp tin cậy.'}
 provider.onchange=()=>{id('secret').value='';toggle()};id('url').oninput=toggle;toggle()
 panel.append(btn('Lưu cấu hình','check',()=>post('save',{url:provider.selectedIndex===2?id('url').value:ds,model:ids[provider.selectedIndex]||id('mid').value,key:id('secret').value,save:id('save').checked}),'primary'))
 if(cfg.has)panel.append(btn('Xóa key','key-round',()=>post('save',{url:cfg.url,model:cfg.model,clear:true}),'danger'))
 panel.append(btn('Hồ sơ và hệ thống','sliders-horizontal',()=>post('options')),btn('Server SSH đã lưu','server',()=>post('servers')),btn('Kho ghi chú','book-open',()=>post('notes')),btn('Thông tin mạng Android','activity',()=>post('network')),btn('Giữ nút nguồn để gọi Pi','message-square',assistView))
 panel.append(btn(cfg.installed?'Kiểm tra tệp hệ thống':cfg.partial?'Tiếp tục cài Debian':'Cài Debian', 'activity',()=>{closePanel();post('runtime')}))
 if(!cfg.installed)panel.append(el('p','',cfg.partial?'Lần cài trước bị gián đoạn. App sẽ kiểm tra lại và chỉ ghi phần thiếu hoặc sai.':'Cần 900 MB trống. Có thể tạm dừng và cài tiếp sau.'))
 panel.append(btn('Đổi sáng / tối','moon',()=>theme(!document.documentElement.classList.contains('dark'))),btn('Kiểm tra ngoại tuyến','activity',()=>{closePanel();post('test')}),el('p','callout','PocketPi 0.11.2 · Debian ARM64\n'+(cfg.installed?'Đã cài runtime':cfg.partial?'Cài đặt dở dang':'Chưa cài runtime')+' · Tác vụ tối đa 10 phút. Bài thử tạo lại PocketPi-demo.xlsx.'))

}
function assistView(){
 sheet('Giữ nút nguồn để gọi Pi')
 panel.append(el('p','callout','Chọn PocketPi làm trợ lý mặc định thì giữ nút nguồn là bảng nói hiện lên, kể cả khi đang ở app khác. PocketPi sẽ thay trợ lý đang dùng, ví dụ Gemini.'),
  el('p','','1. Bấm nút dưới đây, chọn PocketPi ở mục trợ lý kỹ thuật số.'),el('p','','2. Giữ nút nguồn mà máy vẫn hiện menu tắt máy thì vào Cài đặt Android, tìm “nút nguồn” hoặc “nút cạnh”, đặt giữ nút thành mở trợ lý.'),el('p','','Muốn bỏ thì chọn lại trợ lý cũ ở cùng chỗ.'),
  btn('Mở cài đặt trợ lý','settings-2',()=>post('assist'),'primary'))
}
function fresh(){if(!busy){closePanel();post('new')}}
function sessions(rows){
 sheet('PocketPi',true)
 panel.append(btn('Trò chuyện mới','square-pen',fresh),btn('Không gian làm việc','folder',()=>post('files')),btn('Server SSH đã lưu','server',()=>post('servers')),btn('Hồ sơ và hệ thống','sliders-horizontal',()=>post('options')),btn('Cài đặt','settings-2',settings),el('p','drawer-label','LỊCH SỬ'))
 rows.forEach(r=>panel.append(btn(r.title,'message-square',()=>{closePanel();post('select',{id:r.id})},cfg.sid===r.id?'active':'')))

}
function updateSendState(){
 id('send').classList.toggle('ready',!!(box.value.trim()||attached.length))
}
function attach(f){if(!attached.includes(f))attached.push(f);closePanel();chips()}
function chips(){id('chips').replaceChildren(...attached.map((f,i)=>btn(f.split('/').pop(),'x',()=>{attached.splice(i,1);chips()})));updateSendState()}
// Những loại app chưa xem được: thẻ kết quả lưu thẳng ra điện thoại.
const opaque=p=>/\.(xls|doc|ppt|odt|ods|odp|gz|tar|7z|rar|apk|mp[34]|m4a|wav|ogg|mov|webm|sqlite|db)$/i.test(p)
let viewing='',cameFrom='',wanted='',waiting=0
function openFile(p,from=''){
 cameFrom=from
 if(!opaque(p)){wanted=p;clearTimeout(waiting);waiting=setTimeout(()=>{if(wanted===p)toast('Đang mở…')},500);return post('view',{path:p})}
 if(panelOpen)fileView({path:p,text:null});else post('export',{path:p})
}
function noteLink(href){
 if(/^https?:/i.test(href)){post('copy',{text:href});return}
 if(/^[a-z][a-z0-9+.-]*:/i.test(href)||!href||href.startsWith('#'))return
 let raw=href.split(/[?#]/)[0];try{raw=decodeURIComponent(raw)}catch{}
 const parts=raw.startsWith('/')?[]:viewing.split('/').slice(0,-1)
 for(const s of raw.replace(/^\/work\//,'').split('/')){if(s==='..')parts.pop();else if(s&&s!=='.')parts.push(s)}
 const to=parts.join('/')
 if(!to||raw.endsWith('/'))post('files',{path:to});else openFile(to,viewing)
}
// Chạm ảnh hoặc trang PDF để phóng to, chạm lần nữa để thu lại.
function shot(src,name){
 const w=el('div','shot'),i=el('img');i.alt=name;i.src=src
 i.onclick=()=>{const x=i.offsetWidth?event.offsetX/i.offsetWidth:.5,big=w.classList.toggle('big');if(big)w.scrollLeft=x*w.scrollWidth-w.clientWidth/2}
 w.append(i);return w
}
function pdfView(v){
 if(!v.pages)return panel.append(el('p','callout','PDF không có trang nào.'))
 const seen=new IntersectionObserver(list=>{for(const e of list)if(e.isIntersecting){seen.unobserve(e.target);post('page',{path:v.path,n:+e.target.dataset.n})}},{root:panel,rootMargin:'600px 0px'})
 for(let n=0;n<Math.min(v.pages,300);n++){const d=el('div','pdf-page');d.dataset.n=n;d.style.aspectRatio='1 / '+v.ratio;d.append(el('small','','Trang '+(n+1)+'/'+v.pages));panel.append(d);seen.observe(d)}
 if(v.pages>300)panel.append(el('p','callout warn','Chỉ hiện 300 trang đầu.'))
}
function pdfPage(v){
 if(!panelOpen||viewing!==v.path)return
 const d=panel.querySelector('.pdf-page[data-n="'+Number(v.n)+'"]');if(!d)return
 d.style.aspectRatio='';d.replaceChildren(shot(v.src,'Trang '+(v.n+1)))
}
function grid(rows,head=true){
 const t=el('table','grid'),h=el('thead'),b=el('tbody')
 rows.forEach((r,n)=>{const tr=el('tr');for(const c of r){const d=el(head&&!n?'th':'td',/^-?[\d.,]+ ?[%₫đ$€]?$/.test(c)?'num':'',c);tr.append(d)};(head&&!n?h:b).append(tr)})
 t.append(h,b);return t
}
function sheetsView(list){
 const tabs=el('div','tabs'),body=el('div')
 const show=n=>{const s=list[n];[...tabs.children].forEach((b,i)=>b.classList.toggle('active',i===n));body.replaceChildren()
  if(s.formulas)body.append(el('p','callout','Ô hiện công thức vì tệp chưa lưu kết quả. Mở bằng Excel hoặc Google Trang tính để có số.'))
  if(s.cut)body.append(el('p','callout warn','Bảng lớn, chỉ hiện 500 dòng và 50 cột đầu.'))
  body.append(s.rows.length?grid(s.rows):el('p','callout','Trang tính trống.'))}
 list.forEach((s,n)=>tabs.append(btn(s.name,'',()=>show(n))))
 if(list.length>1)panel.append(tabs);panel.append(body)
 if(list.length)show(0);else body.append(el('p','callout','Không có trang tính nào.'))
}
function blocksView(list){
 const box=el('div','answer viewer');panel.append(el('p','callout','Bản xem nhanh: chỉ có chữ và bảng, không có hình và kiểu trình bày.'),box)
 for(const x of list){
  if(x.t==='table')box.append(grid(x.rows))
  else if(x.t==='cut')box.append(el('p','callout warn','Tài liệu dài, chỉ hiện phần đầu.'))
  else if(x.t==='li'){let u=box.lastElementChild;if(u?.tagName!=='UL'){u=el('ul');box.append(u)};u.append(el('li','',x.s))}
  else box.append(el(x.t==='h'?'h'+Math.min(4,x.n||1):'p','lines',x.s))
 }
 if(!list.length)box.append(el('p','','Không thấy chữ nào.'))
}
function fileView(v){
 const name=v.path.split('/').pop(),dir=v.path.split('/').slice(0,-1).join('/')
 sheet(name);viewing=v.path
 panel.append(el('p','mono','/work/'+v.path))
 if(cameFrom){const p=cameFrom;panel.append(btn('Quay lại '+p.split('/').pop(),'corner-left-up',()=>openFile(p)))}
 if(v.html)panel.append(btn('Mở trang','panel-left',()=>post('openPage',{path:v.path}),'outline'))
 if(v.error)panel.append(el('p','callout warn',v.error+' Lưu ra điện thoại rồi mở bằng app khác.'))
 else if(v.image)panel.append(shot(v.image,name))
 else if(v.pages!=null)pdfView(v)
 else if(v.sheets)sheetsView(v.sheets)
 else if(v.blocks)blocksView(v.blocks)
 else if(v.entries){panel.append(el('p','callout','Tệp nén có '+(v.entries.length>=500?'hơn 500':v.entries.length)+' tệp. Muốn mở tệp bên trong thì nhờ Pi giải nén.'));for(const f of v.entries){const r=el('div','file zip-row');r.append(el('span','',f.name),el('small','',Math.ceil(Math.max(0,f.size)/1024)+' KB'));panel.append(r)}}
 else if(v.text==null)panel.append(el('p','callout','App chưa xem được loại tệp này. Lưu ra điện thoại rồi mở bằng app khác.'))
 else if(!v.text)panel.append(el('p','callout','Tệp trống.'))
 else{
  if(v.cut)panel.append(el('p','callout warn','Tệp dài, chỉ hiện phần đầu. Lưu ra điện thoại để xem hết.'))
  const box=el('div','answer viewer')
  if(/\.(md|markdown)$/i.test(name)){
   const body=v.text.replace(/^---\r?\n[\s\S]*?\r?\n---\r?\n/,'')
   try{box.innerHTML=DOMPurify.sanitize(marked.parse(body),{ALLOWED_TAGS:['a','p','b','strong','em','del','pre','code','h1','h2','h3','h4','ol','li','ul','table','thead','tr','td','th','tbody','blockquote','hr','br'],ALLOWED_ATTR:['href']})}catch{box.append(el('pre','',v.text))}
   for(const a of box.querySelectorAll('a')){const href=a.getAttribute('href')||'';a.removeAttribute('href');a.setAttribute('role','link');a.tabIndex=0;a.onclick=()=>noteLink(href)}
  }else box.append(el('pre','',v.text))
  panel.append(box)
 }
 const actions=el('div','form-actions');panel.append(actions)
 actions.append(btn('Đính kèm vào tin nhắn','plus',()=>attach(v.path),'primary'),btn('Lưu ra điện thoại','download',()=>post('export',{path:v.path}),'outline'))
 if(v.text)actions.append(btn('Sao chép nội dung','copy',()=>post('copy',{text:v.text}),'outline'))
 actions.append(btn('Mở thư mục chứa tệp','folder-open',()=>post('files',{path:dir}),'ghost'))
}
function files(v){
 sheet('Workspace');path=v.path
 panel.append(btn('Nhập tệp từ điện thoại','plus',pick,'primary'),el('p','mono','/work/'+path))
 if(path)panel.append(btn('Thư mục cha','corner-left-up',()=>post('files',{path:path.split('/').slice(0,-1).join('/')})))
 if(!v.items.length)panel.append(el('p','callout','Thư mục trống. Tệp Pi tạo sẽ hiện ở đây.'))
 for(let f of v.items){
  let row=el('div','file'),p=(path?path+'/':'')+f.name
  row.append(btn(f.name,f.dir?'folder':'file-text',()=>f.dir?post('files',{path:p}):openFile(p)))
  if(!f.dir){let save=btn('','download',()=>post('export',{path:p}));save.title='Xuất file';save.setAttribute('aria-label','Xuất file');row.append(el('small','',Math.ceil(f.size/1024)+' KB'),btn('','folder-output',()=>{treeExport=p;post('options')}),save)}
  panel.append(row)
 }
 panel.append(el('p','callout','Chạm tên để xem hoặc đính kèm. Nút tải xuống lưu bản sao ra điện thoại. Tối đa 500 mục mỗi thư mục.'))

}
function pick(){closePanel();post('pick')}
let group=null, started=0, timerRun, statusText='',turnTokens=0,turnCost=0
function explain(v){
 let a={}
 try{a=typeof v.args==='string'?JSON.parse(v.args):v.args||{}}catch{}
 if(v.name==='ssh')return 'SSH mẫu '+(a.server??'?')+' · '+(a.command||'').trim().split('\n')[0].slice(0,60)
 const path=(a.path||a.file_path||'').split('/').pop(), cmd=(a.command||'').trim()
 if(v.name==='read')return 'Đọc '+(path||'tệp')
 if(v.name==='write')return 'Ghi '+(path||'tệp')
 if(v.name==='edit')return 'Chỉnh sửa '+(path||'tệp')
 if(v.name==='grep'||v.name==='find')return 'Tìm kiếm trong dự án'
 if(v.name!=='bash')return 'Dùng '+v.name
 if(/\bpip3?\s+install|\bnpm (install|i)\b/.test(cmd))return 'Cài thư viện'
 if(/\bpython(3(\.\d+)?)?\b/.test(cmd)){
   if(/xlsxwriter|openpyxl/.test(cmd))return 'Xử lý bảng tính bằng Python'
   const file=cmd.match(/python3?\s+([\w./-]+\.py)\b/)
   return file?'Chạy '+file[1].split('/').pop():'Chạy đoạn mã Python'
 }
 if(/^git clone\b/.test(cmd))return 'Tải kho mã Git'
 if(/^git\b/.test(cmd))return 'Kiểm tra kho Git'
 if(/^(pwd|ls|du|find|tree)\b/.test(cmd))return 'Kiểm tra thư mục'
 if(/^(curl|wget)\b/.test(cmd))return 'Lấy dữ liệu qua mạng'
 if(/^node\b/.test(cmd))return 'Chạy JavaScript'
 return 'Chạy lệnh trong Debian'
}
function refresh(g){
 let total=g.items.length, errors=g.items.filter(e=>e.dataset.state==='error').length
 let running=g.items.filter(e=>!e.dataset.state).length,stopped=g.items.some(e=>e.dataset.state==='stop')
 g.title.textContent=total===1?g.items[0].dataset.label:running?'Đang thực hiện '+total+' bước':'Đã thực hiện '+total+' bước'
 g.tag.textContent=running?'Đang chạy':errors?errors+' lỗi':stopped?'Đã dừng':'Xong'
 g.outer.classList.toggle('bad',!!errors)
 g.outer.classList.toggle('running',!!running)
 g.outer.classList.toggle('single',total===1)
}
function tool(v){
 if(!group){
  let outer=el('details','steps'),s=el('summary'),title=el('span','cut'),tag=el('small')
  s.innerHTML=ico('terminal');s.append(title,tag);s.insertAdjacentHTML('beforeend',ico('chevron-down'))
  outer.append(s);group={outer,title,tag,items:[]};append(outer)
 }
 const g=group,e=el('details','step'),s=el('summary'),title=explain(v)
 e.dataset.label=title;s.append(el('span','cut',title),el('small','','Đang chạy'));s.insertAdjacentHTML('beforeend',ico('chevron-down'))
 let args=v.args||''
 try{let a=JSON.parse(args);args=a.command||JSON.stringify(a,null,2)}catch{}
 e.append(s,el('pre','',args))
 g.outer.append(e);g.items.push(e);tools.set(v.id,{e,g})
 if(g.items.length===1)e.open=true
 if(g.items.length===2)g.items[0].open=false
 refresh(g)
 if(busy){statusText=title;updateClock()}
}
function result(v){
 const item=tools.get(v.id);if(!item)return
 const {e,g}=item;e.dataset.state=v.failed?'error':'ok'
 e.querySelector('small').textContent=v.failed?'Lỗi':'Xong'
 e.querySelector('pre').textContent+='\n\n'+(v.out||'Đã thực hiện')
 refresh(g);if(busy)statusText='Pi đang làm việc…'
}
function endSteps(){
 for(let {e,g} of tools.values())if(!e.dataset.state){e.dataset.state='stop';e.querySelector('small').textContent='Đã dừng';refresh(g)}
 group=null;tools.clear()
}
function note(t,before){
 if(!t?.trim())return
 const wrap=el('details','thought'),s=el('summary')
 s.innerHTML=ico('brain')+'<span>Thinking · Từ model</span>'+ico('chevron-down')
 wrap.append(s,el('div','reason',t));if(before)before.before(wrap);else append(wrap)
}
function elapsed(ms){const n=Math.round(ms/1000);return n<60?n+' giây':Math.floor(n/60)+' phút '+(n%60)+' giây'}
function updateClock(){if(document.hidden)return;id('progress').textContent=statusText+(started?' · '+elapsed(performance.now()-started):'')}
function resetTurn(){turnTokens=turnCost=0;group=null}
function num(n){return Number(n).toLocaleString('vi-VN')}
function finish(v){
 const near=!drawing&&followStream
 endSteps()
 for(let f of v.files||[]){
  const b=btn('',opaque(f.path)?'file-down':'file-text',()=>openFile(f.path),'artifact')
  let title=b.querySelector('span');title.textContent=f.path.split('/').pop();title.append(el('small','',(f.updated?'Đã sửa':'Tệp mới')+' · '+(f.size>=1048576?(f.size/1048576).toFixed(1)+' MB':Math.ceil(f.size/1024)+' KB')))
  b.insertAdjacentHTML('beforeend',ico(opaque(f.path)?'download':'book-open'));b.title='/work/'+f.path;append(b)
 }
 const stats=el('details','stats'),s=el('summary'),ctx=v.ctx
 let labels=[elapsed(v.ms)]
 if(turnTokens)labels.push(num(turnTokens)+' token')
 if(ctx&&Number.isFinite(ctx.percent))labels.push('Ngữ cảnh '+(ctx.percent>0&&ctx.percent<0.1?'<0,1':Number(ctx.percent.toFixed(1)).toLocaleString('vi-VN'))+'%')
 s.innerHTML=ico('clock-3');s.append(el('span','',labels.join(' · ')));s.insertAdjacentHTML('beforeend',ico('chevron-down'))
 stats.append(s)
 if(ctx&&ctx.contextWindow&&ctx.tokens!=null)stats.append(el('p','','Ngữ cảnh theo Pi: '+num(ctx.tokens)+' / '+num(ctx.contextWindow)+' token'+(v.custom?' · Giới hạn mặc định của Pi cho model tùy chỉnh.':'')))
 if(v.startup!=null)stats.append(el('p','',(v.warm?'Dùng lại Pi':'Khởi động Pi')+' · '+num(v.startup)+' ms'))
 stats.append(el('p','',turnCost?'Chi phí ước tính: $'+turnCost.toFixed(5):'Không có ước tính chi phí cho lượt này.'))
 append(stats);resetTurn();if(near)bottom()
}
function answer(text,u,thought,recorded=false){
 if(u){turnTokens+=Number(u.totalTokens||0);turnCost+=Number(u.cost?.total||0)}
 if(thought)note(thought,live)
 if(text||live)group=null
 let follow=!drawing&&followStream
 if(u){ticks+=Number(u.totalTokens||0);paid+=Number(u.cost?.total||0)}
 if(!text&&!live)return
 const e=live||append(el('div','answer'));text=text||e.textContent;live=null
 e.style.whiteSpace='';try{e.innerHTML=DOMPurify.sanitize(marked.parse(text,{breaks:true}),{ALLOWED_TAGS:['p','b','strong','em','del','pre','code','h1','h2','h3','h4','ol','li','ul','table','thead','tr','td','th','tbody','blockquote','hr','br'],ALLOWED_ATTR:[]})}catch{e.style.whiteSpace="pre-wrap";e.textContent=text}
 for(const pre of e.querySelectorAll('pre')){let code=pre.textContent;pre.after(btn('Sao chép mã','copy',()=>post('copy',{text:code}),'copy-code'))}
 const meta=el('div','meta');const cp=btn('','copy',()=>{post('copy',{text});toast('Đã sao chép')});cp.setAttribute('aria-label','Sao chép');meta.append(cp)
 if(ticks&&!recorded&&!started&&!busy)meta.append(el('span','',ticks.toLocaleString('vi')+' token'+(paid?' · ≈ $'+paid.toFixed(5):'')))
 ticks=paid=0;e.after(meta);if(follow)bottom();else lastTop=main.scrollTop
}
const textOf=m=>typeof m.content==='string'?m.content:(m.content||[]).filter(x=>x.type==='text').map(x=>x.text).join('')
function historyRows(rows){
 drawing=true;feed.hidden=true;feed.classList.add('no-anim')
 if(scrollRaf){cancelAnimationFrame(scrollRaf);scrollRaf=0}
 try{
 resetTurn();feed.replaceChildren();live=null;tools.clear();ticks=paid=0;id('empty').hidden=false
 for(let m of rows){
  let t=textOf(m)
  if(m.role==='user'){endSteps();resetTurn();append(el('div','user',t))}
  if(m.role==='assistant'){
   answer(t,m.usage,m.thought,!!m.run)
   for(let c of Array.isArray(m.content)?m.content:[])if(c.type==='toolCall')tool({name:c.name,id:c.id,args:c.arguments})
   if(m.errorMessage)append(el('div','notice',m.errorMessage));if(m.run)finish(m.run)
  }
  if(m.role==='toolResult')result({id:m.toolCallId,failed:m.isError,out:t})
 }
 endSteps()
 }finally{drawing=false;feed.hidden=false;id('empty').hidden=!!feed.childElementCount;followStream=true;bottom();feed.classList.remove('no-anim')}
}
document.addEventListener('visibilitychange',()=>{
 document.documentElement.classList.toggle('bg-paused',document.hidden)
 clearInterval(timerRun)
 if(!document.hidden&&started){updateClock();timerRun=setInterval(updateClock,1000);bottom()}
})
if(window.visualViewport){
 window.visualViewport.addEventListener('resize',()=>{
  if(!panelOpen&&followStream)bottom()
 })
}
function receive({type,v}){
 switch(type){
 case 'voice':onVoice(v);break
 case 'config':id('language').textContent=(v.speech||'vi').toUpperCase();if(cfg.sid&&cfg.sid!==v.sid){attached=[];chips();box.value='';resize()}cfg=v;id('model').textContent=({'deepseek-flash':'DeepSeek Flash','deepseek-v4-pro':'DeepSeek V4 Pro'})[v.model]||v.model;setPerm();break
 case 'options':if(treeExport)chooseDest(v);else systemView(v);break
 case 'network':networkView(v);break
 case 'tree':folderView(v);break
 case 'servers':serversView(v);break
  case 'notes':notesView(v);break
 case 'keyFile':if(id('sv-key'))id('sv-key').value=v;break
 case 'editor':editView(v);break
 case 'sessions':sessions(v);break
 case 'history':historyRows(v);break
 case 'user':followStream=true;append(el('div','user',v));bottom();break // gửi từ bảng nói, hoặc mở app giữa lượt
 case 'files':files(v);break
 case 'view':if(v.path===wanted)fileView(v);break // tệp chậm về sau thì bỏ
  case 'page':pdfPage(v);break
  case 'saved':closePanel();toast('Đã lưu cấu hình');break
 case 'attach':attach(v);break
 case 'quick':quick(v);break
 case 'toast':clearTimeout(waiting);toast(v);break
 case 'rejected':busy=false;document.body.classList.remove('busy');toast(v);break
 case 'notice':if(v.trim())append(el('div','notice',v.trim()));break
 case 'busy':{
  const changed=busy!==v
  busy=v;document.body.classList.toggle('busy',v)
  id("mic").disabled=id("language").disabled=id("perm").disabled=v
  id('progress').hidden=!v
  const sb=id('send')
  sb.classList.toggle('stop',v)
  sb.setAttribute('aria-label',v?'Dừng':'Gửi')
  sb.innerHTML=ico(v?'square':'arrow-up')
  if(changed)onceAnim(sb,'swap-ico')
  clearInterval(timerRun)
  if(v){ticks=paid=0;resetTurn();started=performance.now();statusText='Đang chuẩn bị…';updateClock();if(!document.hidden)timerRun=setInterval(updateClock,1000)}
  else{if(live)answer('');endSteps();started=0;trimFeed()}
  break
 }
 case 'run':finish(v);break
 case 'status':statusText=v;updateClock();break
 case 'tool':tool(v);break
 case 'result':result(v);break
 case 'delta':
  if(!live){
   group=null;statusText='Đang trả lời…';updateClock()
   live=append(el('div','answer'));live.style.whiteSpace='pre-wrap'
  }
  if(live.lastChild)live.lastChild.appendData(v);else live.append(document.createTextNode(v))
  scheduleBottom()
  break
 case 'answer':answer(v.text,v.usage,v.thought);break
 }
}
// Mở từ widget hoặc lối tắt. App đã chọn phiên trước khi gọi.
function quick(v){
 if(voiceMode)return
 if(v==='settings')return settings()
 if(v==='files')return post('files')
 closePanel()
 box.focus();box.setSelectionRange(box.value.length,box.value.length);post('keyboard')
}
function setPerm(){
 const mode=cfg.perm||'ask', [name,icon]=perms[mode], b=id('perm')
 b.innerHTML=ico(icon);b.dataset.mode=mode;b.setAttribute('aria-label','Quyền: '+name)
 if(lastPerm&&lastPerm!==mode)onceAnim(b,'bump')
 lastPerm=mode
}
function resize(){box.style.height='auto';box.style.height=box.scrollHeight+'px';updateSendState()}
function send(){
 if(voiceMode)return
 if(busy)return post('stop')
 if(!cfg.has)return settings()
 let msg=[box.value.trim(),...attached.map(f=>'/work/'+f)].filter(Boolean).join('\n')
 if(!msg)return box.focus()
 followStream=true
 append(el('div','user',msg));box.value='';box.blur();attached=[];chips();resize();bottom();busy=true;post('send',{msg})
}
id('menu').onclick=()=>post('list');id('profile').onclick=settings;id('folder').onclick=id('place').onclick=()=>post('files')
id('perm').onclick=permView;id('fresh').onclick=fresh;id('shade').onclick=id('close').onclick=closePanel;id('add').onclick=pick;id('send').onclick=send
box.oninput=resize
document.querySelectorAll('[data-msg]').forEach(b=>b.onclick=()=>{box.value=b.dataset.msg;resize();box.focus()})
let voiceMode='',asr=null,voiceTimer=0,voiceID=0
const mic=id('mic'),micImage=mic.innerHTML
function setVoice(mode,label=''){
 voiceMode=mode
 const bar=id('voiceBar'),wasHidden=bar.hidden
 bar.hidden=!mode
 id('voiceLabel').textContent=label
 document.body.classList.toggle('listening',!!mode)
 document.body.classList.toggle('voice-listen',mode==='listen')
 document.body.classList.toggle('voice-decode',mode==='decode')
 if(mode&&wasHidden)onceAnim(bar,'enter')
 mic.innerHTML=mode?ico('square'):micImage
 mic.disabled=busy||!!mode&&mode!=='listen'
 mic.setAttribute('aria-label',mode?'Dừng ghi âm':'Nhập giọng nói')
 for(let n of ['send','add','perm','place','language','menu','profile','folder','fresh'])id(n).disabled=!!mode
 box.readOnly=!!mode
}
function endVoice(message=''){
 clearTimeout(voiceTimer)
 asr?.stop()
 asr=null;voiceID=0
 post('cancelVoice');setVoice('')
 if(message)toast(message)
}
function onVoice(v){
 if(!voiceMode)return
 switch(v.event){
 case 'reset':return endVoice()
 case 'denied':case 'error':case 'short':case 'net':case 'noears':return endVoice(voiceErrors[v.event])
 case 'tick':if(voiceMode==='listen'&&v.id===voiceID)id('voiceLabel').textContent='Đang nghe · '+v.lang.toUpperCase()+' · '+v.n+'/45 s';return
 case 'audio':if(v.id!==voiceID)return;setVoice('decode','Đang nạp TinyASR…');asr?.audio(v.n);return
 case 'partial':if(v.id===voiceID)id('voiceLabel').textContent=v.text;return
 case 'text':if(v.id===voiceID)spoken(v.text);return
 case 'listen':break
 default:return
 }
 voiceID=v.id
 setVoice('listen','Đang nghe · '+v.lang.toUpperCase()+' · 0/45 s')
 clearTimeout(voiceTimer);voiceTimer=setTimeout(()=>endVoice('Hết thời gian nhận giọng nói'),100000)
 if(cfg.ears==='google')return // chữ tới qua partial và text
 const job=asr=recognize(v,{
  start(){setVoice('decode','Đang chuyển giọng nói thành chữ…')},
  error(m){if(asr===job)endVoice(m)},
  text(t){if(asr===job)spoken(t)}
 })
}
function spoken(t){
 endVoice()
 if(!t)return toast('Chưa nghe rõ. Anh kiểm tra VI / EN rồi nói lại nhé.')
 box.value+=(box.value&&!/\s$/.test(box.value)?' ':'')+t
 resize();box.scrollTop=box.scrollHeight;box.setSelectionRange(box.value.length,box.value.length)
 toast('Đã nhập giọng nói · Kiểm tra trước khi gửi')
}
id('language').onclick=()=>{
 if(voiceMode||busy)return
 const lang=cfg.speech==='en'?'vi':'en'
 post('language',{lang});toast('Mic · '+(lang==='vi'?'Tiếng Việt':'English'))
}
mic.onclick=()=>{
 if(busy)return
 if(voiceMode==='listen'){setVoice('decode','Đang dừng mic…');post('stopVoice');return}
 if(voiceMode)return
 box.blur();setVoice('request','Đang mở mic…')
 voiceTimer=setTimeout(()=>endVoice('Không mở được mic'),60000)
 post('listen')
}
id('discard').onclick=()=>endVoice()

let dark=matchMedia('(prefers-color-scheme: dark)').matches;try{if(localStorage.dark)dark=localStorage.dark==='1'}catch{}theme(dark);post('ready')
