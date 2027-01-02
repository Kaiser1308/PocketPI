import os,json,threading,tempfile,subprocess,pathlib
import http.server,threading,os,tempfile,json
class H(http.server.BaseHTTPRequestHandler):
 def do_POST(self):
  body=self.rfile.read(int(self.headers['Content-Length']))
  assert b'Kaiser' in body and b'Drak' in body
  if os.environ.get('REPLY')=='en':assert b'Reply concisely in English' in body
  tool=b'ARM_TEST_OK' in body and b'"tool_call_id"' in body
  self.send_response(200);self.send_header('Content-Type','text/event-stream');self.end_headers()
  first={"role":"assistant","content":"PocketPi tool OK"} if tool else {"role":"assistant","tool_calls":[{"index":0,"id":"call_1","type":"function","function":{"name":"bash","arguments":json.dumps({"command":"printf ARM_TEST_OK"})}}]}
  for d,f in [(first,None),({},"stop" if tool else "tool_calls")]:
   self.wfile.write(('data: '+json.dumps(dict(id='chatcmpl-test',object='chat.completion.chunk',created=123,model='offline-model',choices=[dict(index=0,delta=d,finish_reason=f)]))+'\n\n').encode())
  self.wfile.write(b'data: [DONE]\n\n')
s=http.server.HTTPServer(('127.0.0.1',0),H)
threading.Thread(target=s.serve_forever,daemon=True).start()
d=tempfile.mkdtemp()
os.environ['PI_CODING_AGENT_DIR']=d+'/.pocket-v2';os.makedirs(d+'/.pocket-v2')
json.dump({'providers':{'pocketcustom':{'baseUrl':f'http://127.0.0.1:{s.server_port}/v1','api':'openai-completions','apiKey':'$POCKET_KEY','models':[{'id':'offline-model'}]}}},open(d+'/.pocket-v2/models.json','w'))
base=pathlib.Path.cwd()
script=(base/'app/assets/ui/start').read_text().replace('/root/','$HOME/').replace('/opt/pocket/guard2.cjs',str(base/'app/assets/ui/guard2.cjs')).replace('/opt/pi/node_modules/',str(base/'.runtime/opt/pi/node_modules')+'/')
script=script.replace('/opt/pocket/approve.mjs',str(base/'app/assets/ui/approve.mjs'))
for name,expected in zip(['pocket','p1230000000000','pocket'],[1,1,2]):
 p=subprocess.Popen(['bash','-c',script,'bash','chat',name],text=True,stdin=-1,stdout=-1,env={**os.environ,'HOME':d,'PROFILE':'Kaiser Drak','PROVIDER':'pocketcustom','MODEL':'offline-model','PI_SKIP_VERSION_CHECK':'1'})
 print('dummy',file=p.stdin)
 print('{"type":"get_state","id":"check"}',file=p.stdin,flush=True)
 m=json.loads(p.stdout.readline());assert m['data']['model']['id']=='offline-model'
 print('{"type":"prompt","message":"Test"}',file=p.stdin,flush=True)
 ok=False;asked=False;accepted=False
 for line in p.stdout:
  e=json.loads(line)
  # App bỏ mọi sự kiện tới trước phản hồi của prompt, nên Pi phải giữ đúng thứ tự này.
  if e.get('command')=='prompt':assert e['success'] and e['data']['disposition']=='started';accepted=True
  if e['type'] in('agent_start','agent_settled','extension_ui_request') or e['type'].startswith(('message_','tool_execution_')):assert accepted,line
  if e['type']=='extension_ui_request':
   asked=True;print(json.dumps(dict(type='extension_ui_response',id=e['id'],confirmed=True)),file=p.stdin,flush=True)
  if e['type']=='message_end' and 'PocketPi tool OK' in line:ok=True
  # API giả không trả usage: Pi báo 0 chứ không bỏ trống, app phải hiểu là chưa biết.
  if e['type']=='message_end' and e['message']['role']=='assistant':assert e['message']['usage']['totalTokens']==0
  if e['type']=='agent_settled':
   print('{"type":"get_session_stats","id":"stats"}',file=p.stdin,flush=True)
  if e.get('id')=='stats':assert e['data']['userMessages']==expected and e['data']['contextUsage']['tokens']>0 and e['data']['tokens']['total']==0;break
 assert accepted
 p.stdin.close();assert p.wait(8)==0 and ok and (asked or expected==2)
 print(name,'OK')
