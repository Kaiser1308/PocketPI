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
 # Câu rất ngắn ("Xin chào", 0,85 giây): giải mã kỹ trả về rỗng, phải tự giải mã lại; tiếng ồn thì vẫn rỗng
 import random;random.seed(1)
 pcm=pathlib.Path('tests/fixtures/vi.pcm').read_bytes()
 short=bytes(6400)+pcm[9600:36800]+bytes(9600);hiss=b''.join(random.randint(-300,300).to_bytes(2,'little',signed=True) for _ in range(32000))
 files=[pathlib.Path('app/assets/voice/tinyasr.wasm').read_bytes()]+[gzip.decompress(pathlib.Path('app/assets/voice/'+x).read_bytes()) for x in ('vi.tzf.gz','vad.gz')]
 for i,buf in enumerate(files):
  p.evaluate('i=>{(window.keep??=[])[i]=[]}',i)
  for start in range(0,len(buf),196608*8):p.evaluate('([i,a])=>keep[i].push(...a)',[i,[base64.b64encode(buf[x:x+196608]).decode() for x in range(start,min(start+196608*8,len(buf)),196608)]])
 heard=[p.evaluate('''pcm=>new Promise((ok,no)=>{const q=[...keep.map(x=>[...x]),[pcm]];Native.voiceData=(id,i)=>q[i].shift();const r=recognize({id:1,lang:'vi'},{start(){},text:ok,error:no});r.audio(atob(pcm).length)})''',base64.b64encode(x).decode()) for x in (short,hiss)]
 print('câu ngắn',heard,flush=True);assert heard[0] and heard[1]==''
 # Bảng nói dùng cùng bộ nhận dạng, trong trang và CSP riêng của nó
 p.goto(pathlib.Path('app/assets/ui/talk.html').resolve().as_uri())
 emit('state',dict(busy=False,has=True,installed=True,mic=True,notify=True,title='',auto='NEW'))
 for i,name in enumerate(['app/assets/voice/tinyasr.wasm','app/assets/voice/vi.tzf.gz','app/assets/voice/vad.gz','tests/fixtures/vi.pcm']):
  buf=pathlib.Path(name).read_bytes()
  if name.endswith('.gz'):buf=gzip.decompress(buf)
  p.evaluate('i=>store[i]=[]',i)
  for start in range(0,len(buf),196608*8):
   p.evaluate('([i,a])=>store[i].push(...a)',[i,[base64.b64encode(buf[x:x+196608]).decode() for x in range(start,min(start+196608*8,len(buf)),196608)]])
 emit('voice',dict(event='listen',id=1,lang='vi'));p.click('#orb');emit('voice',dict(event='audio',id=1,n=len(buf)))
 p.locator('#undo').wait_for(state='visible');text=p.inner_text('#text');print('talk',text,flush=True);assert len(text)>5
 p.wait_for_timeout(9000);assert p.evaluate("calls.find(x=>x.a==='send')")==dict(a='send',msg=text,fresh=True)
