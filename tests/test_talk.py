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
 w=p.evaluate('id("wire-new").getAttribute("d")').replace('M','').replace('Q',' ').split();r=spot('new');assert abs(float(w[-2])-(r['x']+32-spot('pad')['x']))<2,'Dây không nối vào nút'
 swipe('new');assert names()==['listen'] and p.evaluate('kind')=='new';voice('listen');assert 'thả tay' in line()
 voice('level',n=80);assert p.evaluate('orb.style.getPropertyValue("--level")')=='0.8'
 voice('tick',n=2);assert 'thả tay' in line();voice('tick',n=40);assert line()=='Còn 5 giây';p.clock.run_for(1000);p.mouse.up();assert names()==['stopVoice']
 voice('audio',n=99);assert p.evaluate('heard')==99
 p.evaluate('on.text("xem ổ đĩa còn bao nhiêu")');assert p.inner_text('#text')=='xem ổ đĩa còn bao nhiêu' and 'Việc mới · gửi sau 3' in line()
 calls();p.clock.run_for(2900);assert names()==[];p.clock.run_for(200);assert calls()==[dict(a='send',msg='xem ổ đĩa còn bao nhiêu',fresh=True)]
 p.clock.run_for(20000);assert calls()==[]
 def spoken(k,t):
  emit('state',ok);grab();swipe(k);voice('listen');p.clock.run_for(900);p.mouse.up();voice('audio',n=9);p.evaluate('t=>on.text(t)',t)
 # Hủy lúc đếm ngược thì không bao giờ gửi, nói lại được, gửi ngay được
 spoken('keep','sai rồi');p.click('#undo');calls();p.clock.run_for(20000);assert calls()==[] and mode()=='idle'
 spoken('keep','đúng rồi');calls();p.click('#go');p.clock.run_for(9000);assert calls()==[dict(a='send',msg='đúng rồi',fresh=False)]
 # Đang nghe mà vuốt sang nút kia: đổi đích, không mở mic lại
 emit('state',ok);grab();swipe('keep');voice('listen');calls();swipe('new');assert names()==[] and p.evaluate('kind')=='new' and mode()=='listen';p.clock.run_for(900);p.mouse.up();assert names()==['stopVoice'];p.evaluate('idle()');calls()
 # Thả tay khi chưa vào nút: không nghe, hai nút ở lại để chạm, nghe rảnh tay, chạm quả cầu là xong
 emit('state',ok);grab();p.mouse.up();p.clock.run_for(600);assert names()==[] and mode()=='open' and p.locator('#keep').is_visible()
 p.click('#keep');voice('listen');assert names()==['listen'] and 'chạm quả cầu' in line();p.clock.run_for(5000);p.click('#orb');assert names()==['stopVoice']
 p.evaluate('on.text("")');assert 'Chưa nghe rõ' in line() and mode()=='idle'
 # Lướt qua nút rồi thả ngay cũng là nghe rảnh tay
 emit('state',ok);calls();grab();swipe('new');voice('listen');p.mouse.up();assert mode()=='listen' and 'chạm quả cầu' in line();p.clock.run_for(3000);assert names()==['listen'];p.click('#orb');assert names()==['stopVoice'];p.evaluate('idle()');calls()
 # Thả tay khi mic chưa kịp mở, hệ thống cướp ngón tay, lỗi mic, câu trả lời muộn của lần đã bỏ
 grab();swipe('new');p.clock.run_for(600);p.mouse.up();assert names()==['listen','cancelVoice'] and mode()=='idle';voice('listen');assert mode()=='idle'
 grab();swipe('new');voice('listen');p.evaluate('window.old=on');p.evaluate('orb.onpointercancel()');p.mouse.up();assert mode()=='idle';p.evaluate('old.text("muộn")');assert mode()=='idle'
 for e in ('denied','error','short'):grab();swipe('keep');voice(e);assert mode()=='idle' and 'Giữ quả cầu' not in line(),e;p.mouse.up();assert mode()=='idle'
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
  r=spot('go');assert r['y']>=0 and r['y']+r['height']<=size[1] and spot('text')['y']>=0 and '8 giây' in line(),size
  p.click('#undo')
 assert not bad,bad
 print('Talk panel OK')
