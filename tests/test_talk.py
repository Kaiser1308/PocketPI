"""Bảng nói: giữ quả cầu, vuốt vào nút, chạm, hủy, đếm ngược. Bộ nhận dạng thật được thử ở test_voice.py."""
from playwright.sync_api import sync_playwright
import pathlib,os
with sync_playwright() as w:
 b=w.chromium.launch(executable_path=os.environ.get('CHROME'),args=['--no-sandbox'])
 p=b.new_page(viewport=dict(width=360,height=720));bad=[]
 p.on('pageerror',lambda x:bad.append(str(x)))
 p.add_init_script('window.calls=[];window.Native={post(s){calls.push(JSON.parse(s))},voiceData(){return ""}}')
 p.clock.install()
 p.goto(pathlib.Path('app/assets/ui/talk.html').resolve().as_uri())
 p.evaluate('window.recognize=(v,on)=>{window.on=on;return {audio(n){window.heard=n},stop(){}}}')
 ok=dict(busy=False,has=True,installed=True,mic=True,notify=True,title='Kiểm tra server 2',auto='')
 def emit(t,v):p.evaluate('x=>receive(x)',dict(type=t,v=v))
 def voice(e,**k):emit('voice',dict(event=e,id=7,lang='vi',n=0,**k) if 'n' not in k else dict(event=e,id=7,lang='vi',**k))
 calls=lambda:p.evaluate('calls.splice(0)')
 names=lambda:[x['a'] for x in calls()]
 line=lambda:p.inner_text('#line')
 mode=lambda:p.evaluate('mode')
 assert names()==['ready']
 emit('state',dict(wait=True));assert not p.locator('#card').is_visible()
 ORB=lambda:p.evaluate("(()=>{const r=pad.getBoundingClientRect(),s=spots();return [r.left+s.ox,r.top+s.oy]})()")
 def grab():x,y=ORB();p.mouse.move(x,y);p.mouse.down();p.clock.run_for(600)
 def swipe(k):
  x,y=ORB();d=p.evaluate('k=>spots()[k]',k);p.mouse.move(x+d[0],y+d[1],steps=6);p.clock.run_for(50)
 spot=lambda k:p.locator('#'+k).bounding_box()
 emit('state',ok);p.clock.run_for(300);assert p.locator('#card').is_visible() and 'Giữ quả cầu' in line()
 assert p.evaluate('getComputedStyle(id("keep")).visibility')=='hidden' and p.get_attribute('#keep','aria-label')=='Nói tiếp: Kiểm tra server 2'
 # Giữ thì hai nút bung ra, chưa nghe gì; vuốt vào Việc mới mới nghe; thả tay rồi tự gửi sau 3 giây
 grab();assert names()==[] and mode()=='open' and p.locator('#new').is_visible() and p.locator('#keep').is_visible()
 w=p.evaluate('id("wire-new").getAttribute("d")').replace('M','').replace('Q',' ').split();r=spot('new');b0=spot('pad');gap=((float(w[-2])-(r['x']+32-b0['x']))**2+(float(w[-1])-(r['y']+32-b0['y']))**2)**.5;assert 29<gap<34,('Dây phải dừng ở mép nút',gap)
 swipe('new');assert names()==['listen'] and p.evaluate('kind')=='new';voice('listen');assert 'thả tay' in line()
 voice('level',n=80);assert p.evaluate('glow.level')==.8 and p.evaluate('glow.heat')==1
 voice('tick',n=2);assert 'thả tay' in line();voice('tick',n=40);assert line()=='Còn 5 giây';p.clock.run_for(1000);p.mouse.up();assert names()==['stopVoice']
 voice('audio',n=99);assert p.evaluate('heard')==99
 p.evaluate('on.text("xem ổ đĩa còn bao nhiêu")');assert p.inner_text('#text')=='xem ổ đĩa còn bao nhiêu' and 'Việc mới · tự gửi sau 3' in line()
 calls();p.clock.run_for(2900);assert names()==[];p.clock.run_for(200);assert calls()==[dict(a='send',msg='xem ổ đĩa còn bao nhiêu',fresh=True)]
 p.clock.run_for(20000);assert calls()==[]
 def spoken(k,t):
  emit('state',ok);grab();swipe(k);voice('listen');p.clock.run_for(900);p.mouse.up();voice('audio',n=9);p.evaluate('t=>on.text(t)',t)
 # Hủy lúc đếm ngược thì không bao giờ gửi, nói lại được, gửi ngay được
 spoken('keep','sai rồi');assert p.locator('#undo').is_visible();p.click('#undo');calls();p.clock.run_for(20000);assert calls()==[] and mode()=='idle' and p.inner_text('#text')=='' and not p.locator('#undo').is_visible()
 spoken('keep','đúng rồi');calls();p.evaluate('shownAt=performance.now();orb.click()');assert names()==[],'Chạm dính không được gửi ngay';p.clock.run_for(600);p.click('#orb');p.clock.run_for(9000);assert calls()==[dict(a='send',msg='đúng rồi',fresh=False)]
 # Nói lại: bỏ câu cũ, nghe lại cho đúng nút đã chọn
 spoken('new','nhầm');calls();p.click('#again');assert names()==['listen'] and p.evaluate('kind')=='new' and p.inner_text('#text')=='';voice('listen');p.clock.run_for(9000);p.click('#orb');p.evaluate('on.text("câu mới")');calls();p.clock.run_for(3100);assert calls()==[dict(a='send',msg='câu mới',fresh=True)]
 # Nghe hỏng: mời đổi sang Google nếu máy có và chưa bật, nói rõ âm thanh gửi đi; chưa bấm thì không đổi
 for ears,shown in ((None,0),('can',1),('google',0)):
  emit('state',dict(ok,ears=ears));p.evaluate('heardAs("")');assert 'chưa nghe ra' in line() and p.locator('#google').is_visible()==bool(shown),ears
 emit('state',dict(ok,ears='can'));p.evaluate('heardAs("")');assert 'gửi tới Google' in p.inner_text('#google');calls();p.click('#google');assert calls()==[dict(a='ears',google=True)]
 # Bộ nghe Google: chữ hiện lúc đang nói, không nạp TinyASR, kết quả của lần đã bỏ thì bỏ
 emit('state',dict(ok,ears='google'));p.evaluate('window.on=null');grab();swipe('new');voice('listen');voice('partial',text='xem ổ');voice('partial',text='xem ổ đĩa');assert p.inner_text('#text')=='xem ổ đĩa' and p.evaluate('on')==None
 p.clock.run_for(900);p.mouse.up();assert mode()=='decode' and p.inner_text('#text')=='xem ổ đĩa';voice('text',text='Xem ổ đĩa server 2');assert mode()=='confirm' and p.inner_text('#text')=='Xem ổ đĩa server 2';p.click('#undo')
 voice('text',text='muộn');assert mode()=='idle';p.click('#orb');p.mouse.up();p.evaluate('idle()');calls()
 # Đang nghe mà vuốt sang nút kia: đổi đích, không mở mic lại
 emit('state',ok);grab();swipe('keep');voice('listen');calls();swipe('new');assert names()==[] and p.evaluate('kind')=='new' and mode()=='listen';p.clock.run_for(900);p.mouse.up();assert names()==['stopVoice'];p.evaluate('idle()');calls()
 # Thả tay khi chưa vào nút: không nghe, hai nút ở lại để chạm, nghe rảnh tay, chạm quả cầu là xong
 emit('state',ok);grab();p.mouse.up();p.clock.run_for(600);assert names()==[] and mode()=='open' and p.locator('#keep').is_visible()
 p.click('#keep');voice('listen');assert names()==['listen'] and 'chạm quả cầu' in line();p.clock.run_for(5000);p.click('#orb');assert names()==['stopVoice']
 p.evaluate('on.text("")');assert 'chưa nghe ra' in line() and mode()=='idle'
 # Lướt qua nút rồi thả ngay cũng là nghe rảnh tay
 emit('state',ok);calls();grab();swipe('new');voice('listen');p.mouse.up();assert mode()=='listen' and 'chạm quả cầu' in line();p.clock.run_for(3000);assert names()==['listen'];p.click('#orb');assert names()==['stopVoice'];p.evaluate('idle()');calls()
 # Thả tay khi mic chưa kịp mở, hệ thống cướp ngón tay, lỗi mic, câu trả lời muộn của lần đã bỏ
 grab();swipe('new');p.clock.run_for(600);p.mouse.up();assert names()==['listen','cancelVoice'] and mode()=='idle';voice('listen');assert mode()=='idle'
 grab();swipe('new');voice('listen');p.evaluate('window.old=on');p.evaluate('orb.onpointercancel()');p.mouse.up();assert mode()=='idle';p.evaluate('old.text("muộn")');assert mode()=='idle'
 for e in ('denied','error','short','net','noears'):grab();swipe('keep');voice(e);assert mode()=='idle' and 'Giữ quả cầu' not in line(),e;p.mouse.up();assert mode()=='idle'
 # Trình đọc màn hình chỉ gửi click
 calls();p.evaluate('orb.click()');assert mode()=='open';p.evaluate('id("keep").click()');voice('listen');p.evaluate('orb.click()');assert names()==['listen','stopVoice'];p.evaluate('idle()');calls()
 # Lối tắt nghe luôn; bận, thiếu key, thiếu Debian, thiếu quyền thì không
 emit('state',dict(ok,auto='NEW'));assert names()==['listen'] and p.evaluate('kind')=='new';p.evaluate('idle()');calls()
 for k,v,app in (('busy',True,1),('has',False,1),('installed',False,1),('mic',False,0)):
  emit('state',{**ok,'auto':'MIC',k:v});assert 'listen' not in names() and not p.locator('#pad').is_visible() and p.locator('#app').is_visible()==bool(app),k
 emit('state',dict(ok,busy=True));p.click('#app');assert names()==['open']
 emit('state',dict(ok,notify=False));assert 'Thông báo đang tắt' in line()
 emit('state',ok);p.mouse.click(180,60);assert names()==['close']
 # Vòng lặp vẽ phải tự nghỉ khi đứng yên
 p.clock.run_for(3000);assert p.evaluate('frame')==0
 # Máy nhỏ, xoay ngang, giảm chuyển động: hai nút và nút gửi nằm trọn trong màn hình
 for size in ((320,480),(360,720),(740,360)):
  p.emulate_media(reduced_motion='reduce' if size[0]==320 else 'no-preference')
  p.set_viewport_size(dict(width=size[0],height=size[1]));p.evaluate('idle()');grab();p.mouse.up();p.clock.run_for(900)
  for k in ('keep','new','orb'):r=spot(k);assert r['x']>=0 and r['x']+r['width']<=size[0] and r['y']>=20 and r['y']+r['height']<=size[1],(size,k,r)
  p.click('#keep');voice('listen');p.click('#orb');p.evaluate('on.text("một câu rất dài ".repeat(60))');p.clock.run_for(300)
  p.clock.run_for(900)
  for k in ('undo','orb','again'):r=spot(k);assert r['x']>=0 and r['x']+r['width']<=size[0] and r['y']+r['height']<=size[1],(size,k,r)
  assert spot('line')['y']+spot('line')['height']<=spot('orb')['y']+4,size
  assert r['y']>=0 and spot('text')['y']>=0 and p.evaluate('left')>=6,size
  p.screenshot(path=f'/tmp/talk-long-{size[0]}.png');p.click('#undo')
 # Chuyển động theo thời gian: cùng khoảng thời gian thì 60 Hz, 120 Hz và đổi nhịp giữa chừng gần như nhau;
 # rớt khung không vọt; không nhân đôi rAF; đứng yên thì hạ nhịp vẽ xuống ~30 fps rồi tăng ngay khi chạm.
 def sim(schedule,reduced=False):
  q=b.new_page(viewport=dict(width=360,height=720))
  q.on('pageerror',lambda x:bad.append(str(x)))
  if reduced:q.emulate_media(reduced_motion='reduce')
  q.add_init_script("""
   window.calls=[];window.Native={post(s){calls.push(JSON.parse(s))},voiceData(){return ""}};
   let __t=1000,__nid=1,__q=new Map();
   performance.now=()=>__t;
   window.requestAnimationFrame=cb=>{const id=__nid++;__q.set(id,cb);return id};
   window.cancelAnimationFrame=id=>{__q.delete(id)};
   window.__qlen=()=>__q.size;
   window.__step=dt=>{__t+=dt;const cur=[...__q.values()];__q.clear();for(const cb of cur)cb(__t);return cur.length};
  """)
  q.goto(pathlib.Path('app/assets/ui/talk.html').resolve().as_uri())
  q.evaluate('receive({type:"state",v:{busy:false,has:true,installed:true,mic:true,notify:true,title:"",auto:""}})')
  for _ in range(4):q.evaluate('__step(16.6667)')
  # Đo nhịp vẽ khi đứng yên ở màn 120 Hz (chỉ vẽ ~30 fps)
  d0=q.evaluate('glow._draws||0')
  for _ in range(120):q.evaluate('__step(1000/120)')
  idle_draws=q.evaluate('glow._draws||0')-d0
  # Bắt đầu chuyển động: tăng nhịp ngay và chạy đúng theo thời gian
  d1=q.evaluate('glow._draws||0')
  q.evaluate('aim(1,50,-40);glow.heat=1;glow.level=1;glow.stir=1')
  hist=[]
  for dt_ms in schedule:
   ran=q.evaluate('dt=>__step(dt)',dt_ms)
   hist.append(q.evaluate('({p:at.p,x:at.x,y:at.y,lv:glow._now?glow._now.level:null,ht:glow._now?glow._now.heat:null,ran:'+str(ran)+',q:__qlen()})'))
  active_draws=q.evaluate('glow._draws||0')-d1
  # visibilitychange lặp nhiều lần không được tạo thêm vòng rAF
  q.evaluate('for(let i=0;i<5;i++)document.dispatchEvent(new Event("visibilitychange"))')
  vis_q=q.evaluate('__qlen()')
  q.close()
  return hist,vis_q,idle_draws,active_draws
 h60,v60,idle60,act60=sim([1000/60]*12)
 h120,v120,idle120,act120=sim([1000/120]*24)
 hmix,_,_,_=sim([1000/60]*6+[1000/120]*12) # đổi nhịp 60 -> 120 Hz giữa chừng, cùng 200 ms
 hdrop,_,_,_=sim([150,150])
 hcalm,_,_,_=sim([1000/60]*80,reduced=True)
 for other in (h120,hmix):
  assert abs(h60[-1]['p']-other[-1]['p'])<0.015,(h60[-1],other[-1])
  assert abs(h60[-1]['x']-other[-1]['x'])<0.6,(h60[-1],other[-1])
  assert abs(h60[-1]['y']-other[-1]['y'])<0.6,(h60[-1],other[-1])
 if h60[-1]['lv'] is not None:
  for other in (h120,hmix):
   assert abs(h60[-1]['lv']-other[-1]['lv'])<0.025,(h60[-1],other[-1])
   assert abs(h60[-1]['ht']-other[-1]['ht'])<0.025,(h60[-1],other[-1])
  assert 20<=idle120<=36,('Lúc đứng yên ở 120 Hz phải hạ nhịp vẽ ~30 fps',idle120)
  assert act120==24,('Khi chạm/nghe phải vẽ đủ mọi khung 120 Hz',act120)
  assert hcalm[-1]['q']==0,('Giảm chuyển động phải tự nghỉ',hcalm[-1])
 assert 0<=max(x['p'] for x in hdrop)<=1.08,('Rớt khung không được vọt',hdrop)
 assert v60<=2 and v120<=2,('visibilitychange nhân đôi vòng lặp rAF',v60,v120)
 assert not bad,bad
 print('Talk panel OK')
