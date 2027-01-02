"""Bảng nói: giữ, chạm, hủy, đếm ngược. Bộ nhận dạng thật được thử ở test_voice.py."""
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
 def down(x):
  r=p.locator(x).bounding_box();p.mouse.move(r['x']+r['width']/2,r['y']+r['height']/2);p.mouse.down()
 assert names()==['ready']
 emit('state',dict(wait=True));assert not p.locator('#card').is_visible()
 emit('state',ok);assert p.locator('#card').is_visible() and p.inner_text('#keepHelp')=='Kiểm tra server 2' and line()=='Giữ nút rồi nói'
 p.clock.run_for(400);p.screenshot(path='/tmp/talk-1.png')
 # Giữ Việc mới, nói, thả tay, tự gửi sau 3 giây
 down('#new');assert names()==['listen'] and p.is_disabled('#keep');voice('listen');assert 'thả tay' in line();p.clock.run_for(300);p.wait_for_timeout(200);p.screenshot(path='/tmp/talk-2.png')
 voice('tick',n=2);p.clock.run_for(2000);p.mouse.up();assert names()==['stopVoice']
 voice('audio',n=99);assert p.evaluate('heard')==99
 p.evaluate('on.text("xem ổ đĩa còn bao nhiêu")');assert p.inner_text('#text')=='xem ổ đĩa còn bao nhiêu' and 'Việc mới · gửi sau 3' in line();p.screenshot(path='/tmp/talk-3.png')
 calls();p.clock.run_for(2900);assert names()==[];p.clock.run_for(200);assert calls()==[dict(a='send',msg='xem ổ đĩa còn bao nhiêu',fresh=True)]
 p.clock.run_for(20000);assert calls()==[]
 # Hủy lúc đếm ngược thì không bao giờ gửi, nói lại được, gửi ngay được
 emit('state',ok);down('#keep');voice('listen');p.clock.run_for(900);p.mouse.up();voice('audio',n=9);p.evaluate('on.text("sai rồi")');p.click('#undo');calls()
 p.clock.run_for(20000);assert calls()==[] and mode()=='idle'
 down('#keep');voice('listen');p.clock.run_for(900);p.mouse.up();voice('audio',n=9);p.evaluate('on.text("đúng rồi")');calls();p.click('#go');p.clock.run_for(9000)
 assert calls()==[dict(a='send',msg='đúng rồi',fresh=False)]
 # Chạm nhanh: nghe rảnh tay, chạm lần nữa mới xong
 emit('state',ok);p.click('#keep');voice('listen');assert mode()=='listen' and 'chạm lần nữa' in line();p.clock.run_for(5000);calls();p.click('#keep');assert names()==['stopVoice']
 p.evaluate('on.text("")');assert 'Chưa nghe rõ' in line() and mode()=='idle'
 # Thả tay khi mic chưa kịp mở, hệ thống cướp ngón tay, lỗi mic, câu trả lời muộn của lần đã bỏ
 calls();down('#new');p.clock.run_for(500);p.mouse.up();assert names()==['listen','cancelVoice'] and mode()=='idle';voice('listen');assert mode()=='idle'
 down('#new');voice('listen');p.evaluate('window.old=on');p.evaluate('id("new").onpointercancel()');p.mouse.up();assert mode()=='idle';p.evaluate('old.text("muộn")');assert mode()=='idle'
 for e in ('denied','error','short'):p.click('#keep');voice(e);assert mode()=='idle' and line()!='Giữ nút rồi nói',e
 # Trình đọc màn hình chỉ gửi click
 calls();p.evaluate('id("keep").click()');voice('listen');p.evaluate('id("keep").click()');assert names()==['listen','stopVoice'];p.evaluate('idle()');calls()
 # Lối tắt nghe luôn; bận, thiếu key, thiếu Debian, thiếu quyền thì không
 emit('state',dict(ok,auto='NEW'));assert names()==['listen'] and p.evaluate('kind')=='new';p.evaluate('idle()');calls()
 for k,v,app in (('busy',True,1),('has',False,1),('installed',False,1),('mic',False,0)):
  emit('state',{**ok,'auto':'MIC',k:v});assert 'listen' not in names() and not p.locator('#hold').is_visible() and p.locator('#app').is_visible()==bool(app),k
 emit('state',dict(ok,busy=True));p.click('#app');assert names()==['open']
 emit('state',dict(ok,notify=False));assert 'Thông báo đang tắt' in line()
 emit('state',ok);p.mouse.click(180,60);assert names()==['close']
 # Chữ dài và máy nhỏ: nút gửi vẫn nằm trong màn hình; giao diện tối
 p.evaluate('document.documentElement.classList.add("dark")')
 for size in ((320,480),(360,720),(740,360)):
  p.set_viewport_size(dict(width=size[0],height=size[1]));p.evaluate('idle()');p.click('#keep');voice('listen');p.click('#keep');p.evaluate('on.text("một câu rất dài ".repeat(60))');p.clock.run_for(300)
  r=p.locator('#go').bounding_box();assert r['y']>=0 and r['y']+r['height']<=size[1] and '8 giây' in line(),size
  p.screenshot(path=f'/tmp/talk-long-{size[0]}.png');p.click('#undo');r=p.locator('#keep').bounding_box();assert r['y']+r['height']<=size[1],size
 assert not bad,bad
 print('Talk panel OK')
