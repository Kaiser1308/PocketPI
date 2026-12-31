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
 emit('files',dict(path='',items=[dict(name='abc.xlsx',dir=False,size=1234)]));p.click('.file button:first-child');assert p.locator('#chips button').count()==1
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
 assert p.evaluate('calls.at(-1)')=={'a':'export','path':'sales/report.xlsx'}
 p.evaluate('theme(true)')
 p.set_viewport_size(dict(width=320,height=640))
 p.click('.stats summary')
 p.screenshot(path='/tmp/v3dark.png')
 emit('history',[dict(role='user',content='test'),dict(role='assistant',content=[dict(type='text',text='OK')],run=run)])
 assert p.locator('.artifact').count()==1 and p.locator('.stats').count()==1
 assert p.evaluate('document.body.scrollWidth')<=320
 opts=dict(profile='',ask=True,keep=False,guide=False,skills=False,list=['bao-cao'],trees=[dict(name='Tài liệu',write=True,uri='content://provider')],ram=121,free=2000)
 emit('options',opts);p.get_by_text('Dùng Kaiser và Drak').click();p.click('#sys-keep');p.click('#panel .primary')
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
