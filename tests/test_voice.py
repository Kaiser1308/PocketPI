from playwright.sync_api import sync_playwright
import pathlib,gzip,base64,os
with sync_playwright() as w:
 b=w.chromium.launch(executable_path=os.environ.get('CHROME'),args=['--no-sandbox'])
 p=b.new_page(viewport=dict(width=360,height=760))
 p.on('pageerror',lambda x:print('ERROR',x));p.on('console',lambda x:print(x.text[:150]))
 p.add_init_script('window.calls=[];window.store={};window.Native={post(s){calls.push(JSON.parse(s))},voiceData(id,i){return store[i].shift()}}')
 p.goto(pathlib.Path('app/assets/ui/index.html').resolve().as_uri())
 def emit(t,v):p.evaluate('x=>receive(x)',dict(type=t,v=v))
 for lang in ('vi','en'):
  emit('config',dict(speech=lang,reply='mic',model='deepseek-flash',has=True))
  p.fill('#prompt','Test')
  p.click('#mic');assert p.evaluate('calls.at(-1).a')=='listen'
  for i,name in enumerate(['tinyasr.wasm','vi.tzf.gz' if lang=='vi' else 'en-ru-uk.tzf.gz','vad.gz','vi.pcm' if lang=='vi' else 'en.pcm']):
   buf=pathlib.Path(('app/assets/voice/' if i!=3 else 'tests/fixtures/')+name).read_bytes()
   if name.endswith('.gz'):buf=gzip.decompress(buf)
   p.evaluate('i=>store[i]=[]',i)
   for start in range(0,len(buf),196608*8):
    chunks=[base64.b64encode(buf[x:x+196608]).decode() for x in range(start,min(start+196608*8,len(buf)),196608)]
    p.evaluate('([i,a])=>store[i].push(...a)',[i,chunks])
  emit('voice',dict(event='listen',id=1,lang=lang))
  p.screenshot(path='/tmp/record.png')
  p.click('#mic')
  emit('voice',dict(event='audio',id=1,n=len(buf)))
  p.locator("#voiceBar").wait_for(state="hidden")
  print(lang,p.input_value('#prompt'),p.inner_text('#toast'),flush=True)
  assert p.input_value('#prompt').startswith('Test ') and p.evaluate("calls.every(x=>x.a!=='send')")
  p.screenshot(path='/tmp/voice-'+lang+'.png')
 p.click('#profile')
 p.screenshot(path='/tmp/options.png')
 p.select_option('#spoken','vi')
 assert p.evaluate("calls.at(-1).lang")=='vi'
 p.click('#close');p.click('#mic');emit('voice',dict(event='denied'));assert p.is_enabled('#send')
 p.click('#mic');p.click('#discard');assert p.evaluate("calls.at(-1).a")=='cancelVoice'
