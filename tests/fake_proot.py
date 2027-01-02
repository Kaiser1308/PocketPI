#!/usr/bin/python3
"""Đóng vai libproot.so: ghi lại tham số rồi trả lời như Pi ở chế độ RPC."""
import json,os,signal,sys,time
home=os.environ['PROOT_L2S_DIR'].split('/root/.l2s')[0]
log=open(home+'/../proot.log','a',buffering=1)
a=sys.argv[1:]
log.write('ARGS '+json.dumps(a,ensure_ascii=False)+'\nENV '+json.dumps({k:v for k,v in sorted(os.environ.items()) if k.startswith(('PROOT','LD_','PATH'))})+'\n')
# Như PRoot thật: bỏ qua SIGTERM, dọn tiến trình con khi nhận SIGABRT. SIGQUIT bị Java chặn sẵn.
signal.signal(signal.SIGTERM,signal.SIG_IGN)
def stop(*_):log.write('SIGABRT\n');os._exit(3)
signal.signal(signal.SIGABRT,stop)
i=a.index('/opt/pocket/start2');mode=a[i+1]
model=[x for x in a if x.startswith('MODEL=')][0][6:]
def out(**o):print(json.dumps(o,ensure_ascii=False),flush=True)
if mode=='update':
 bad=os.path.exists(home+'/../update-fails')
 print('npm chatter');print('npm warn something',file=sys.stderr)
 if not bad:print('UPDATED=9.9.9')
 sys.exit(3 if bad else 0)
print('POCKET_GATE_READY',file=sys.stderr,flush=True)
if mode=='test':
 print('12.0',flush=True);open(home+'/work/PocketPi-demo.xlsx','w').write('x')
else:log.write('KEY '+sys.stdin.readline())
def read():
 l=sys.stdin.readline()
 if not l:log.write('EOF\n');sys.exit()
 log.write('IN '+l);return json.loads(l)
def end(text,**m):
 out(type='message_end',message=dict(role='assistant',timestamp=1700000000000,content=[dict(type='thinking',thinking='nghĩ'),dict(type='thinking',thinking='giấu',redacted=True),dict(type='text',text=text)],usage=dict(totalTokens=12,cost=dict(total=.01)),**m))
while True:
 m=read()
 if m['type']=='get_state':out(type='response',id=m['id'],success=True,data=dict(model=dict(id=model)))
 elif m['type']=='get_session_stats':out(type='response',id=m['id'],success=True,data=dict(contextUsage=dict(tokens=5,contextWindow=100,percent=5)))
 elif m['type']=='prompt':
  t=m['message']
  if t=='die':print('boom KEY-1234',file=sys.stderr,flush=True);time.sleep(.2);sys.exit(1)
  if t=='hang':
   out(type='tool_execution_start',toolName='bash',toolCallId='h',args=dict(command='sleep'));time.sleep(60)
  if t=='reject':out(type='response',id='run',success=False,error='không nhận');continue
  if t=='fail':end('',stopReason='error',errorMessage='bad KEY-1234');out(type='agent_settled');continue
  if t=='retry':end('',stopReason='error',errorMessage='mất mạng');out(type='auto_retry_start',attempt=1);end('Xong',stopReason='stop');out(type='agent_settled');continue
  if t=='work':
   out(type='tool_execution_start',toolName='bash',toolCallId='c1',args=dict(command='make'))
   out(type='extension_ui_request',id='u1',method='confirm',title='Chạy lệnh',message='make '+'x'*12100)
   r=read()
   if r['confirmed']:
    os.makedirs(home+'/work/sub',exist_ok=True);open(home+'/work/sub/new.txt','w').write('kết quả')
   out(type='tool_execution_end',toolCallId='c1',isError=not r['confirmed'],result=dict(content=[dict(type='text',text='y'*7000)]))
   out(type='extension_ui_request',id='u2',method='input',title='?')
   read()
  if t.startswith('kho '):
   for n,c in json.loads(t[4:]).items():
    f=home+'/work/kho/'+n
    if c is None:os.remove(f)
    else:os.makedirs(os.path.dirname(f),exist_ok=True);open(f,'w').write(c)
  if t.startswith('ssh '):
   for i,c in enumerate(json.loads(t[4:])):
    if 'server' in c:out(type='extension_ui_request',id=f's{i}',method='input',title='pocket-ssh',placeholder=json.dumps(c))
    else:out(type='extension_ui_request',id=f's{i}',method='confirm',title='Chạy lệnh',message=c['command'])
    read()
  out(type='message_update',assistantMessageEvent=dict(type='text_delta',delta='Xin '+'z'*600))
  end('Xin chào');out(type='agent_settled')
