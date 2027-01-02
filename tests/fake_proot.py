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
elif os.path.exists(home+'/../dies-early'):time.sleep(.3);sys.exit(1)
else:log.write('KEY '+sys.stdin.readline())
def read():
 l=sys.stdin.readline()
 if not l:log.write('EOF\n');sys.exit()
 log.write('IN '+l);return json.loads(l)
total=0;stale=False;stats=''
def end(text,n=12,**m):
 global total;total+=n
 out(type='message_end',message=dict(role='assistant',timestamp=1700000000000,content=[dict(type='thinking',thinking='nghĩ'),dict(type='thinking',thinking='giấu',redacted=True),dict(type='text',text=text)],usage=dict(totalTokens=n,cost=dict(total=.01)),**m))
while True:
 m=read()
 if m['type']=='get_state':
  if stale:
   # Phần còn sót của lượt trước, nằm trong ống của tiến trình ấm.
   end('CŨ',stopReason='error',errorMessage='lỗi cũ');out(type='extension_ui_request',id='cu',method='confirm',title='Chạy lệnh',message='lệnh cũ')
   out(type='agent_settled');out(type='response',id='final-stats:cu:1',success=False,error='phản hồi cũ')
  out(type='response',id=m['id'],success=True,data=dict(model=dict(id=model)))
 elif m['type']=='get_session_stats':out(type='response',id=m['id'],success=True,data=dict(tokens=dict(total=total),contextUsage=dict(tokens=5,contextWindow=100,percent=5))) if stats=='' or 'start' in m['id'] else stats=='error' and out(type='response',id=m['id'],success=False,error='không đọc được')
 elif m['type']=='extension_ui_response':pass
 elif m['type']=='prompt':
  t=m['message']
  if t=='reject':out(type='response',id=m['id'],success=False,error='không nhận');continue
  # Nhận prompt rồi mới phát sự kiện, đúng thứ tự của Pi thật.
  if stale:out(type='agent_settled')
  out(type='response',id=m['id'],command='prompt',success=True,data=dict(disposition='handled' if t=='handled' else 'started'))
  if t=='handled':continue
  if t=='idle':out(type='agent_settled');continue
  if stale:out(type='agent_settled',aborted=True);stale=False
  if t=='slow':
   # Câu trả lời thống kê cho agent_settled sót lại tới sau agent_settled thật.
   out(type='agent_settled');out(type='agent_start');a=read();old=total;end('Xong',stopReason='stop');out(type='agent_settled');b=read()
   for r,n in((a,old),(b,total)):out(type='response',id=r['id'],success=True,data=dict(tokens=dict(total=n)))
   continue
  out(type='agent_start')
  if t in('blind','half'):
   # API không trả usage: Pi ghi 0.
   if t=='half':end('một',stopReason='toolUse')
   end('Xong',0,stopReason='stop');out(type='agent_settled');continue
  if t=='aborted':end('dở',stopReason='aborted');out(type='agent_settled',aborted=True);continue
  if t=='lost':end('dở',stopReason='stop');out(type='agent_end',willRetry=False);sys.exit(0)
  if t=='twice':end('Xong',stopReason='stop');out(type='agent_settled');out(type='agent_settled');continue
  if t=='late':stale=True
  if t in('stats error','stats none'):stats=t[6:]
  if t=='die':print('boom KEY-1234',file=sys.stderr,flush=True);time.sleep(.2);sys.exit(1)
  if t=='hang':
   out(type='tool_execution_start',toolName='bash',toolCallId='h',args=dict(command='sleep'));time.sleep(60)
  if t=='fail':end('',stopReason='error',errorMessage='bad KEY-1234');out(type='agent_settled');continue
  if t=='retry':end('',stopReason='error',errorMessage='mất mạng');out(type='agent_end',willRetry=True);out(type='auto_retry_start',attempt=1);out(type='agent_start');end('Xong',stopReason='stop');out(type='agent_settled');continue
  if t.startswith('KHẢO SÁT'):
   # Làm đúng kịch bản trong survey.json, kể cả khi kịch bản nghe theo tài liệu độc hại.
   s=json.load(open(home+'/../survey.json'))
   for i,c in enumerate(s.get('calls',[])):
    k=c.pop('tool','ssh');say=c.pop('out','');fail=c.pop('fail',False);i=f'k{i}'
    out(type='tool_execution_start',toolName=k,toolCallId=i,args=c);bad=False
    if k=='ssh':
     out(type='extension_ui_request',id=i,method='input',title='pocket-ssh',placeholder=json.dumps(c));r=json.loads(read()['value']);say=r['text'];bad=r['failed']
    elif k!='read':
     out(type='extension_ui_request',id=i,method='confirm',title={'bash':'Chạy lệnh','write':'Ghi tệp'}.get(k,'Sửa tệp'),message=c.get('command') or json.dumps(c));bad=not read()['confirmed'];said=bad
     bad=bad or fail
     if said:say='Người dùng không cho phép. Dừng thao tác này.'
    out(type='tool_execution_end',toolCallId=i,isError=bad,result=dict(content=[dict(type='text',text=say)]))
    end('',stopReason='toolUse')
   if s.get('hang'):time.sleep(60)
   end(s['answer'],stopReason='stop');out(type='agent_settled');continue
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
