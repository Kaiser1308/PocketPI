from playwright.sync_api import sync_playwright
import pathlib
with sync_playwright() as w:
 b=w.chromium.launch(executable_path=__import__('os').environ.get('CHROME'),args=['--no-sandbox'])
 p=b.new_page(viewport=dict(width=375,height=750))
 p.on('pageerror',lambda x:print('ERROR',x));p.on('console',lambda x:print(x.text[:150]))
 p.set_default_timeout(2000)
 p.add_init_script('window.calls=[]; window.Native={post(s){calls.push(JSON.parse(s))}}')
 p.goto(pathlib.Path('app/assets/ui/index.html').resolve().as_uri())
 def emit(t,v):p.evaluate('x=>receive(x)',dict(type=t,v=v))
 cfg=dict(sid='pocket',url='https://api.deepseek.com',model='deepseek-flash',has=True,saved=True)
 emit('config',cfg);emit('history',[])
 print(p.evaluate('calls'));p.screenshot(path='/tmp/p1.png')
 p.click('#profile');p.screenshot(path='/tmp/p3.png');p.click('#close')
 p.fill('#prompt','Tạo báo cáo bán hàng cho anh nhé');p.click('#send')
 emit('busy',True);emit('tool',dict(id='c',name='bash',args='{"command":"python3 sales.py"}'));emit('result',dict(id='c',out='OK'));emit('delta','Đã tạo')
 emit('answer',dict(text='Đã tạo **báo cáo** trong `/work`.\n\n| Tháng | Doanh thu |\n|---|---|\n| Tháng 1 | 300.000 |\n\n<img src=x onerror="alert(1)">',usage=dict(totalTokens=1540,cost=dict(total=.0034))));emit('busy',False)
 assert p.locator('td').count()==2 and p.locator('img').count()==0
 p.screenshot(path='/tmp/p2.png')
 p.click('.steps>summary');p.click('#menu');emit('sessions',[dict(id='pocket',title='Cũ')]);p.click('.active')
 emit('files',dict(path='',items=[dict(name='abc.xlsx',dir=False,size=1234)]));p.click('.file button:first-child');emit('view',dict(path='abc.xlsx',size=9,sheets=[]));p.get_by_text('Đính kèm vào tin nhắn',exact=True).click();assert p.locator('#chips button').count()==1
 p.click('#profile');p.select_option('#provider',index=2);p.fill('#url','https://test.example/v1');p.fill('#mid','custom');p.click('.primary');print(p.evaluate('calls.at(-1)'))
 emit('saved','');p.evaluate('id("toast").hidden=true')
 emit('history',[])
 p.fill('#prompt','Làm báo cáo doanh thu cho anh');p.click('#send');emit('busy',True)
 def step(i,cmd):
  import json
  emit('tool',dict(id=i,name='bash',args=json.dumps(dict(command=cmd))))
  emit('result',dict(id=i,out='OK'))
 step('1','python3 - <<EOF\nimport xlsxwriter\nEOF');step('2','ls -l')
 emit('delta','Đã tạo')
 emit('answer',dict(text='Đã tạo **báo cáo doanh thu** cho 100 đơn hàng.\n\n| Tháng | Doanh thu |\n|---|---|\n| Tháng 1 | 3.500.000 đ |\n| Tháng 2 | 4.600.000 đ |',thought='Nội dung mẫu <script>test()</script>',usage=dict(totalTokens=2345,cost=dict(total=.002))))
 run=dict(ms=14321,files=[dict(path='sales/report.xlsx',size=20000)],ctx=dict(tokens=23111,contextWindow=100000,percent=23.111))
 emit('run',run);emit('busy',False)
 assert p.locator('.steps').count()==1 and p.locator('.step').count()==2
 assert '2 bước' in p.locator('.steps>summary').inner_text()
 assert '2.345' in p.locator('.stats').inner_text()
 p.screenshot(path='/tmp/v3.png')
 p.click('.steps>summary');p.click('.step:first-of-type summary');p.click('.artifact')
 assert p.evaluate('calls.at(-1)')=={'a':'view','path':'sales/report.xlsx'}
 p.evaluate('theme(true)')
 p.set_viewport_size(dict(width=320,height=640))
 p.click('.stats summary')
 p.screenshot(path='/tmp/v3dark.png')
 emit('history',[dict(role='user',content='test'),dict(role='assistant',content=[dict(type='text',text='OK')],run=run)])
 assert p.locator('.artifact').count()==1 and p.locator('.stats').count()==1
 assert p.evaluate('document.body.scrollWidth')<=320
 opts=dict(profile='',keep=False,guide=False,skills=False,list=['bao-cao'],trees=[dict(name='Tài liệu',write=True,uri='content://provider')],ram=121,free=2000)
 emit('options',opts);assert not p.is_checked('#sys-fast') and p.get_by_text('bản Debian cũ').count()==0
 emit('options',dict(opts,fast=True,old=2));assert p.is_checked('#sys-fast');p.get_by_text('Xóa 2 bản Debian cũ').click();assert p.evaluate('calls.at(-1).a')=='cleanOld'
 emit('options',opts);p.get_by_text('Dùng Kaiser và Drak').click();p.click('#sys-keep');p.click('#panel .primary')
 assert p.evaluate('calls.at(-1).fast')==False
 assert 'Kaiser' in p.evaluate('calls.at(-1).profile') and p.evaluate('calls.at(-1).keep')
 emit('saved','');emit('editor',dict(name='bao-cao',body='hello'));p.click('#panel .primary');assert p.evaluate('calls.at(-1).body')=='hello'
 emit('tree',dict(name='Test',items=[dict(name='sample.txt',doc='sample.txt')],uri='content://provider'))
 p.get_by_text('sample.txt').click();assert p.evaluate('calls.at(-1).doc')=='sample.txt'
 emit('history',[dict(role='user',content='tin '+str(i)) for i in range(160)])
 assert p.locator('.user').count()==160 and p.locator('#feed').is_visible()
 emit('history',[]);assert p.locator('#empty').is_visible()
 emit('busy',True)
 for i in range(120):emit('delta','đ')
 assert p.evaluate('live.childNodes.length')==1
 emit('answer',dict(text='ok'))
 emit('run',dict(ms=4000,startup=372,warm=True,files=[]))
 emit('busy',False)
 assert '372' in p.locator('.stats').text_content()
 assert p.evaluate("tools.size")==0
 for installed,partial,label in [(False,False,'Cài Debian'),(False,True,'Tiếp tục cài Debian'),(True,False,'Kiểm tra tệp hệ thống')]:
  emit('config',dict(cfg,installed=installed,partial=partial))
  p.click('#profile')
  p.get_by_text(label,exact=True).click()
  assert p.evaluate("calls.at(-1).a")=='runtime'
 p.click('#profile')
 p.get_by_text('Thông tin mạng Android',exact=True).click()
 assert p.evaluate("calls.at(-1).a")=='network'
 data=dict(status='ok',connected=True,transport=['wifi'],interface='wlan0',addresses=[dict(address='192.0.2.42',prefixLength=24)],dns=['192.0.2.1'],routes=[dict(default=True,gateway='192.0.2.1')],validated=True,metered=False,capturedAtMs=1700000000000,shareNetwork=False)
 emit('network',data)
 assert '192.0.2.42/24' in p.locator('#panel').inner_text()
 p.get_by_text('Cho Pi đọc mạng',exact=True).click()
 assert p.evaluate('calls.at(-1)')=={'a':'networkAccess','enabled':True}
 emit('network',dict(data,shareNetwork=True))
 p.get_by_text('Ngừng cho Pi đọc mạng',exact=True).click()
 assert p.evaluate('calls.at(-1)')=={'a':'networkAccess','enabled':False}
 emit('network',dict(status='no_active_network',connected=False,capturedAtMs=1700000000000,shareNetwork=False))
 assert 'Không rõ' in p.locator('#panel').inner_text()
 assert '192.0.2.42' not in p.locator('#panel').inner_text()
 print('Runtime and Network UI OK')
 last=lambda:p.evaluate('calls.at(-1)')
 # Quyền
 emit('saved','');p.click('#perm')
 assert 'Hỏi từng lệnh' in p.locator('#panel .active').inner_text()
 p.screenshot(path='/tmp/perm.png');p.get_by_text('Toàn quyền',exact=True).click();assert last()=={'a':'perm','mode':'full'}
 for m in ('ask','turn','full'):
  emit('config',dict(cfg,perm=m));assert p.locator('#perm').get_attribute('data-mode')==m
 p.evaluate('theme(false)');p.screenshot(path='/tmp/full.png')
 assert p.evaluate('document.body.scrollWidth')<=320 and p.evaluate("id('send').getBoundingClientRect().right")<=320
 emit('busy',True);assert p.locator('#perm').is_disabled();emit('busy',False)
 # Server
 one=dict(n=2,label='Công ty <b>x</b>',host='192.0.2.10',port=2222,user='deploy',note='source /var/www',kind='password',trusted=True)
 emit('servers',[]);p.get_by_text('Thêm server',exact=True).click()
 p.fill('#sv-label','Nhà');p.fill('#sv-host','a.vn');p.fill('#sv-user','me');p.fill('#sv-password','bí mật');p.click('#panel .primary')
 v=last();assert v['a']=='serverSave' and v['password']=='bí mật' and v['port']=='22' and 'n' not in v and 'key' not in v
 p.select_option('#sv-kind','key');assert not p.locator('#sv-password').is_visible()
 p.get_by_text('Chọn tệp khóa').click();assert last()=={'a':'keyFile'};emit('keyFile','KHOA\nX');p.click('#panel .primary');v=last();assert v['key']=='KHOA\nX' and 'password' not in v
 p.set_viewport_size(dict(width=375,height=900))
 emit('servers',[one]);assert p.locator('#panel b').count()==0;p.screenshot(path='/tmp/servers.png')
 p.locator('.server').click();assert p.locator('#sv-password').get_attribute('placeholder').startswith('Đã lưu')
 p.screenshot(path='/tmp/server.png')
 p.fill('#sv-host','khac.vn');assert p.locator('#sv-password').get_attribute('placeholder')=='Nhập mới'
 p.check('#sv-forget');p.click('#panel .primary');v=last();assert v['n']==2 and v['forget'] and v['password']==''
 p.get_by_text('Xóa mẫu',exact=True).click();assert last()=={'a':'serverDelete','n':2}
 p.get_by_text('Thử đăng nhập',exact=True).click();assert last()=={'a':'serverTest','n':2}
 emit('saved','');emit('history',[]);emit('busy',True);emit('tool',dict(id='s',name='ssh',args='{"server":2,"command":"tail log"}'));emit('result',dict(id='s',out='ok'));emit('busy',False)
 assert 'SSH mẫu 2 · tail log' in p.locator('.steps>summary').inner_text()
 print('Servers and permissions UI OK')

 # Kho ghi chú
 emit('notes',dict(repo='',on=False,at=0,error=''));assert p.get_by_text('Đồng bộ ngay').count()==0
 p.fill('#nt-repo','u/kho');p.fill('#nt-token','github_pat_x');p.screenshot(path='/tmp/notes.png');p.get_by_text('Lưu và đồng bộ',exact=True).click();assert last()==dict(a='notesSave',repo='u/kho',token='github_pat_x')
 emit('notes',dict(repo='u/kho',on=True,at=1700000000000,error='<b>x</b>'));assert p.input_value('#nt-token')=='' and p.locator('#panel b').count()==0;p.wait_for_timeout(300);p.screenshot(path='/tmp/notes-on.png')
 p.get_by_text('Đồng bộ ngay',exact=True).click();assert last()=={'a':'notesSync'}
 print('Notes UI OK')

 # Xem tệp trong app
 def view(v):p.evaluate('p=>openFile(p,cameFrom)',v['path']);emit('view',v)
 emit('saved','');emit('history',[]);emit('busy',True);emit('run',dict(ms=1,files=[dict(path='kho/INDEX.md',size=9),dict(path='a.mp3',size=9)]));emit('busy',False)
 p.wait_for_timeout(300);p.click('.artifact >> nth=0');assert last()==dict(a='view',path='kho/INDEX.md')
 view(dict(path='kho/INDEX.md',size=9,cut=False,text='---\ntitle: ẩn\n---\n# Mục lục\n- [Hello](inbox/hello.md)\n- [Ngoài](https://a.vn/x)\n- [Xấu](javascript:calls.push(1))\n\n<img src=x onerror=calls.push(2)><script>calls.push(3)</script>'))
 v=p.locator('.viewer');assert 'ẩn' not in v.inner_text() and v.locator('h1').inner_text()=='Mục lục' and v.locator('img,script,[href]').count()==0
 p.wait_for_timeout(300);p.screenshot(path='/tmp/view.png')
 n=p.evaluate('calls.length');v.get_by_text('Xấu').click();assert p.evaluate('calls.length')==n
 v.get_by_text('Ngoài').click();assert last()==dict(a='copy',text='https://a.vn/x')
 v.get_by_text('Hello').click();assert last()==dict(a='view',path='kho/inbox/hello.md')
 view(dict(path='kho/inbox/hello.md',size=9,cut=True,text='[lên](../INDEX.md)'));p.get_by_text('Quay lại INDEX.md').click();assert last()==dict(a='view',path='kho/INDEX.md')
 view(dict(path='x.py',size=9,cut=False,text='<b>1</b>'));assert p.locator('.viewer pre').inner_text()=='<b>1</b>' and p.get_by_text('Quay lại').count()==0
 p.get_by_text('Lưu ra điện thoại',exact=True).click();assert last()==dict(a='export',path='x.py')
 view(dict(path='nhi',size=3,cut=False));assert p.locator('.viewer').count()==0
 emit('saved','');p.wait_for_timeout(300);p.click('.artifact >> nth=1');assert last()==dict(a='export',path='a.mp3')
 png='data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=='
 emit('view',dict(path='cham.txt',text='x'));assert not p.evaluate('panelOpen'),'Tệp về muộn không được tự mở'
 p.evaluate("openFile('mat.txt')");emit('toast','Tệp không còn');p.wait_for_timeout(600);assert p.locator('#toast').inner_text()=='Tệp không còn'
 view(dict(path='a.png',size=9,image=png));p.wait_for_timeout(300);assert p.evaluate("document.querySelector('.shot img').naturalWidth")==1
 p.click('.shot img');assert p.locator('.shot.big').count()==1;p.click('.shot img');assert p.locator('.shot.big').count()==0
 calls0=p.evaluate('calls.length');view(dict(path='a.pdf',size=9,pages=40,ratio=1.41));p.wait_for_timeout(300)
 asked=p.evaluate("n=>calls.slice(n).filter(c=>c.a==='page').map(c=>c.n)",calls0);assert asked and asked[0]==0 and len(asked)<8,asked
 emit('page',dict(path='khac.pdf',n=0,src=png));assert p.locator('.shot').count()==0
 emit('page',dict(path='a.pdf',n=0,src=png));assert p.locator('.pdf-page .shot').count()==1
 p.evaluate("panel.scrollTop=panel.scrollHeight");p.wait_for_timeout(200);assert 39 in p.evaluate("calls.filter(c=>c.a==='page').map(c=>c.n)")
 view(dict(path='b.xlsx',size=9,sheets=[dict(name='Doanh thu',rows=[['Tháng','Số tiền','Tỉ lệ'],['Tháng 1','3.500.000 đ','12,5%'],['<b>x</b>','=SUM(B2:B3)','']],cut=False,formulas=True),dict(name='Trống',rows=[],cut=False,formulas=False)]))
 assert p.locator('.grid .num').count()==2 and p.locator('.grid b').count()==0;p.wait_for_timeout(300);p.screenshot(path='/tmp/xlsx.png')
 p.get_by_text('Trống',exact=True).click();assert 'Trang tính trống' in p.locator('#panel').inner_text()
 view(dict(path='c.docx',size=9,blocks=[dict(t='h',s='Hợp đồng',n=1),dict(t='li',s='một',n=0),dict(t='li',s='hai',n=0),dict(t='p',s='<i>a</i>\nb',n=0),dict(t='table',rows=[['A','B'],['1','2']])]))
 assert p.locator('.viewer ul li').count()==2 and p.locator('.viewer i').count()==0;p.wait_for_timeout(300);p.screenshot(path='/tmp/docx.png')
 view(dict(path='d.zip',size=9,entries=[dict(name='thư mục/a.txt',size=3)]));assert 'thư mục/a.txt' in p.locator('#panel').inner_text()
 view(dict(path='e.docx',size=9,error='Hỏng.'));assert 'Hỏng.' in p.locator('.callout.warn').inner_text()
 view(dict(path='f.html',size=9,text='<h1>x</h1>',html=True));assert p.locator('.viewer h1').count()==0;p.get_by_text('Mở trang',exact=True).click();assert last()==dict(a='openPage',path='f.html')
 assert p.evaluate('document.body.scrollWidth<=innerWidth')
 emit('saved','');p.wait_for_timeout(300)
 # Chính sách của màn hình HTML: script trong trang chạy, đọc tệp khác và gọi mạng thì không
 import re
 policy=re.search('POLICY="(.*?)"',open('app/src/Viewer.kt').read())[1];q=b.new_page()
 q.route('**/*',lambda r:r.fulfill(status=200,content_type='text/html; charset=utf-8',headers={'Content-Security-Policy':policy},body='<h1>x</h1><script>window.ok=1;window.log=[];for(const u of ["/web/khac.txt","https://cdn.vn/x"])fetch(u).then(()=>log.push("LỘ"),()=>log.push("chặn"));try{new WebSocket("wss://cdn.vn").onopen=()=>log.push("LỘ")}catch{}</script>' if r.request.url.endswith('a.html') else 'bí mật'))
 q.goto('https://work.pocketpi.invalid/web/a.html');q.wait_for_timeout(300);assert q.evaluate('ok')==1 and q.evaluate('log')==['chặn','chặn'];q.close()
 print('File viewer OK')

 # Gọi nhanh từ widget và lối tắt
 calls=lambda:p.evaluate('calls.splice(0)')
 focus=lambda:p.evaluate('document.activeElement.id')
 emit('config',dict(cfg,sid='p1111111111111'));emit('history',[]);p.click('#profile');p.evaluate('document.activeElement.blur()');p.evaluate('box.value="nháp"');calls()
 emit('quick','chat');assert focus()=='prompt' and not p.evaluate('panelOpen') and calls()==[{'a':'keyboard'}]
 assert p.input_value('#prompt')=='nháp' and p.evaluate('box.selectionStart')==4
 emit('quick','chat');assert focus()=='prompt' and calls()==[{'a':'keyboard'}] and p.input_value('#prompt')=='nháp'
 emit('quick','files');assert calls()==[{'a':'files'}];emit('files',dict(path='',items=[]));assert p.evaluate('panelOpen')
 p.evaluate('closePanel()');p.click('#mic');calls()
 for v in ('chat','files','settings'):emit('quick',v)
 assert calls()==[] and p.locator('#voiceBar').is_visible()
 emit('voice',dict(event='denied'));assert not p.locator('#voiceBar').is_visible() and calls()==[{'a':'cancelVoice'}]
 emit('config',dict(cfg,has=False));calls();emit('quick','settings');assert p.locator('#secret').is_visible() and calls()==[]
 emit('config',cfg);p.evaluate('closePanel()')
 # Hướng dẫn giữ nút nguồn
 p.click('#profile');p.click('text=Giữ nút nguồn để gọi Pi');calls();p.click('text=Mở cài đặt trợ lý');assert calls()==[{'a':'assist'}];p.evaluate('closePanel()')
 # Mở app giữa lượt gửi từ bảng nói: lịch sử, câu hỏi, rồi phần đã chạy của lượt này, mỗi thứ một lần
 emit('history',[dict(role='user',content='việc cũ'),dict(role='assistant',content=[dict(type='text',text='xong cũ')])]);emit('user','việc mới');emit('busy',True)
 emit('tool',dict(name='bash',id='t1',args='{"command":"make"}'));emit('status','Chờ anh xác nhận…');emit('delta','Đang');emit('delta',' làm')
 assert p.locator('.user').all_inner_texts()==['việc cũ','việc mới'] and p.locator('.answer').all_inner_texts()==['xong cũ','Đang làm']
 emit('answer',dict(text='Đã làm',usage=None));emit('busy',False);assert p.locator('.answer').all_inner_texts()==['xong cũ','Đã làm'] and p.evaluate('!busy')
 # Bộ nghe Google: chọn trong Cài đặt, chữ vào ô nháp, không tự gửi
 p.click('#profile');calls();assert p.input_value('#ears')=='' and 'không gửi đi đâu' in p.inner_text('#earsHelp');p.select_option('#ears','google');assert calls()==[{'a':'ears','google':True}] and 'gửi tới Google' in p.inner_text('#earsHelp');assert p.is_checked('#cue');p.uncheck('#cue');assert calls()==[{'a':'spoken','on':False}];p.evaluate('closePanel()')
 emit('config',dict(cfg,ears='google'));p.evaluate('box.value="Nhờ em"');p.click('#mic');emit('voice',dict(event='listen',id=4,lang='vi'));emit('voice',dict(event='partial',id=4,text='xem'));assert p.inner_text('#voiceLabel')=='xem';p.click('#mic');emit('voice',dict(event='text',id=4,text='xem ổ đĩa'))
 assert p.input_value('#prompt')=='Nhờ em xem ổ đĩa' and not p.locator('#voiceBar').is_visible() and 'send' not in [x['a'] for x in calls()];p.evaluate('box.value=""');emit('config',cfg)
 print('Quick UI OK')

 # Mở/đóng/mở lại nhanh, không chặn thao tác khi đang đóng
 p.set_viewport_size(dict(width=375,height=750))
 p.wait_for_timeout(300)
 assert p.evaluate("side.hidden && id('shade').hidden")
 p.click('#profile')
 assert p.evaluate("panelOpen && side.classList.contains('open') && id('title').textContent==='Cài đặt'")
 p.click('#close')
 assert p.evaluate("!panelOpen && getComputedStyle(side).pointerEvents==='none' && getComputedStyle(id('shade')).pointerEvents==='none'")
 # Mở lại ngay lập tức khi bảng cũ đang đóng dở
 p.click('#perm')
 assert p.evaluate("panelOpen && !side.hidden && side.classList.contains('open') && id('title').textContent==='Quyền của Pi'")
 p.wait_for_timeout(320)
 assert p.evaluate("panelOpen && !side.hidden && side.classList.contains('open') && id('panel').querySelectorAll('.perm-card').length===3")
 # Chuỗi đóng/mở nhanh nhiều lần liên tiếp
 for _ in range(3):
  p.evaluate('closePanel()')
  p.wait_for_timeout(20)
  p.evaluate('permView()')
 p.wait_for_timeout(320)
 assert p.evaluate("panelOpen && !side.hidden && side.classList.contains('open') && id('title').textContent==='Quyền của Pi'")
 p.click('#close')
 p.wait_for_timeout(320)
 assert p.evaluate("side.hidden && id('shade').hidden && id('panel').childElementCount===0")
 # Nút Back của Android
 assert p.evaluate('back()') is False
 emit('sessions',[dict(id='pocket',title='Phiên 1')])
 assert p.evaluate("panelOpen && side.classList.contains('drawer')")
 assert p.evaluate('back()') is True
 assert p.evaluate('back()') is False
 p.wait_for_timeout(320)
 assert p.evaluate("side.hidden && id('shade').hidden")
 p.evaluate("setVoice('listen','Đang nghe · VI · 1/45 s')")
 assert p.evaluate("document.body.classList.contains('voice-listen')")
 assert p.evaluate('back()') is True
 assert last()=={'a':'cancelVoice'}
 assert p.evaluate("!document.body.classList.contains('listening') && id('voiceBar').hidden")
 assert p.evaluate('back()') is False
 # Reduced motion
 p.emulate_media(reduced_motion='reduce')
 assert p.evaluate("getComputedStyle(side).transitionDuration") in ('0s','0s, 0s')
 p.click('#profile')
 assert p.evaluate("panelOpen && !side.hidden && side.classList.contains('open')")
 assert p.evaluate('back()') is True
 assert p.evaluate("side.hidden && id('shade').hidden")
 p.emulate_media(reduced_motion='no-preference')
 # Lịch sử 200 tin không chạy animation từng tin và không có animation khi rảnh
 rows=[]
 for i in range(100):
  rows.append(dict(role='user',content='Tin '+str(i)))
  rows.append(dict(role='assistant',content=[dict(type='text',text='Đáp '+str(i))]))
 emit('history',rows)
 assert p.locator('#feed .enter').count()==0
 assert p.evaluate("document.getAnimations().length")==0
 # Vùng chạm tối thiểu 44 px ở 320 và 375 px
 for w in (320,375):
  p.set_viewport_size(dict(width=w,height=700))
  assert p.evaluate('document.body.scrollWidth')<=w
  small=p.evaluate("""() => {
   const ids=['menu','profile','folder','fresh','add','place','perm','language','mic','send'];
   return ids.map(k => { const r = id(k).getBoundingClientRect(); return [k, Math.round(r.width), Math.round(r.height)]; })
    .filter(([,w,h]) => w < 44 || h < 44);
  }""")
  assert small==[], f'Touch target < 44px at {w}px: {small}'
 # Tự cuộn khi stream nhanh không đều, ngừng bám khi cuộn lên, bám lại khi cuộn về cuối
 p.set_viewport_size(dict(width=375,height=750))
 emit('history',[]);emit('busy',True)
 gap=p.evaluate("""async () => {
  const s=('dòng mã nguồn ví dụ\\n').repeat(40).slice(0,250);
  for(let i=0;i<35;i++){receive({type:'delta',v:s});await new Promise(r=>setTimeout(r,3+i%23))}
  await new Promise(r=>setTimeout(r,150));
  const m=id('scroll');return m.scrollHeight-m.scrollTop-m.clientHeight;
 }""")
 assert gap<=40, f'Lost auto-scroll during fast irregular deltas: gap={gap}'
 # Người dùng cuộn lên giữa stream thì không bị kéo xuống (cả wheel và cuộn quán tính)
 p.mouse.move(180,350)
 p.mouse.wheel(0,-400)
 for _ in range(40):
  p.wait_for_timeout(80);pos_up=p.evaluate("id('scroll').scrollTop")
  if pos_up<p.evaluate("id('scroll').scrollHeight-id('scroll').clientHeight-200"):break
 assert pos_up<p.evaluate("id('scroll').scrollHeight-id('scroll').clientHeight-200")
 p.evaluate("""async () => {
  const s=('dòng mới sau khi cuộn lên\\n').repeat(12);
  for(let i=0;i<10;i++){receive({type:'delta',v:s});await new Promise(r=>setTimeout(r,12))}
  await new Promise(r=>setTimeout(r,120));
 }""")
 pos_after=p.evaluate("id('scroll').scrollTop")
 assert abs(pos_after-pos_up)<=2, f'Pulled back down after user scrolled up: {pos_up} -> {pos_after}'
 # Cuộn về cuối thì tự bám lại
 p.evaluate("""async () => {
  const m=id('scroll');
  m.scrollTop=m.scrollHeight;
  await new Promise(r=>setTimeout(r,80));
  const s=('dòng bám lại cuối trang\\n').repeat(15);
  for(let i=0;i<10;i++){receive({type:'delta',v:s});await new Promise(r=>setTimeout(r,10))}
  await new Promise(r=>setTimeout(r,120));
 }""")
 gap_reattach=p.evaluate("id('scroll').scrollHeight-id('scroll').scrollTop-id('scroll').clientHeight")
 assert gap_reattach<=40, f'Did not re-attach auto-scroll at bottom: gap={gap_reattach}'
 emit('answer',dict(text='xong'));emit('busy',False)
 # Kéo thanh nắm đầu bảng trượt để đóng (không cản cuộn nội dung, không áp dụng cho ngăn kéo)
 p.click('#profile');p.wait_for_timeout(280)
 body_box=p.locator('#panel').bounding_box()
 p.mouse.move(body_box['x']+body_box['width']/2,body_box['y']+40)
 p.mouse.down()
 p.mouse.move(body_box['x']+body_box['width']/2,body_box['y']+190,steps=6)
 p.mouse.up()
 p.wait_for_timeout(260)
 assert p.evaluate("panelOpen && !side.hidden"), 'Dragging inside panel content should not dismiss sheet'
 bar=p.locator('aside>.bar').bounding_box()
 p.mouse.move(bar['x']+bar['width']/2,bar['y']+10)
 p.mouse.down()
 p.mouse.move(bar['x']+bar['width']/2,bar['y']+150,steps=8)
 p.mouse.up()
 p.wait_for_timeout(320)
 assert p.evaluate("!panelOpen && side.hidden"), 'Sheet did not close after dragging header down'
 # Kéo trên ngăn kéo không đóng ngăn kéo
 emit('sessions',[dict(id='pocket',title='Phiên 1')]);p.wait_for_timeout(280)
 dbar=p.locator('aside>.bar').bounding_box()
 p.mouse.move(dbar['x']+dbar['width']/2,dbar['y']+10)
 p.mouse.down()
 p.mouse.move(dbar['x']+dbar['width']/2,dbar['y']+150,steps=8)
 p.mouse.up()
 p.wait_for_timeout(320)
 assert p.evaluate("panelOpen && !side.hidden"), 'Drawer should not dismiss on vertical drag'
 p.click('#close');p.wait_for_timeout(300)
 print('Animation, Back, Reduced-motion, Auto-scroll, Drag-sheet and Touch targets OK')
