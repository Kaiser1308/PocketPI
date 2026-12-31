"""Pi thật, API giả: thử mọi cách để API key lọt vào kết quả công cụ, nội dung gửi API hoặc tệp hội thoại."""
import http.server,json,os,pathlib,re,subprocess,tempfile,threading
KEY='FAKEKEY-abc123-not-real'
base=pathlib.Path.cwd()
start=(base/'app/assets/ui/start').read_text().replace('/root/','$HOME/').replace('/opt/pocket/',str(base/'app/assets/ui')+'/').replace('/opt/pi/node_modules/',str(base/'.runtime/opt/pi/node_modules')+'/')
# Đúng giá trị app ghi vào models.json, lấy từ mốc của test main.
api_key=re.search(r'"apiKey":"([^"]+)"',(base/'tests/golden/customServerWithoutApproval.txt').read_text())[1]
def run(provider,ask,calls):
 """calls: danh sách (công cụ, tham số). Trả về kết quả từng công cụ, các lần bị hỏi, và nơi thấy key."""
 bodies=[];auth=[]
 class H(http.server.BaseHTTPRequestHandler):
  def log_message(self,*a):pass
  def do_POST(self):
   b=self.rfile.read(int(self.headers['Content-Length']));bodies.append(b);auth.append(self.headers.get('Authorization'))
   n=sum(m['role']=='tool' for m in json.loads(b)['messages'])
   self.send_response(200);self.send_header('Content-Type','text/event-stream');self.end_headers()
   if n<len(calls):d={'role':'assistant','tool_calls':[{'index':0,'id':f'c{n}','type':'function','function':{'name':calls[n][0],'arguments':json.dumps(calls[n][1])}}]};f='tool_calls'
   else:d={'role':'assistant','content':'xong'};f='stop'
   for x,y in [(d,None),({},f)]:self.wfile.write(('data: '+json.dumps(dict(id='x',object='chat.completion.chunk',created=1,model='m',choices=[dict(index=0,delta=x,finish_reason=y)]))+'\n\n').encode())
   self.wfile.write(b'data: [DONE]\n\n')
 s=http.server.ThreadingHTTPServer(('127.0.0.1',0),H);threading.Thread(target=s.serve_forever,daemon=True).start()
 home=tempfile.mkdtemp();agent=home+'/.pocket-v2';os.makedirs(agent);os.makedirs(home+'/work');os.symlink('/proc',home+'/work/link')
 url=f'http://127.0.0.1:{s.server_port}/v1'
 conf={'baseUrl':url} if provider=='deepseek' else {'baseUrl':url,'api':'openai-completions','apiKey':api_key,'models':[{'id':'offline-model'}]}
 json.dump({'providers':{provider:conf}},open(agent+'/models.json','w'))
 env={'PATH':os.environ['PATH'],'HOME':home,'PI_CODING_AGENT_DIR':agent,'PROVIDER':provider,'MODEL':'deepseek-flash' if provider=='deepseek' else 'offline-model','PI_SKIP_VERSION_CHECK':'1','ASK':ask}
 p=subprocess.Popen(['bash','-c',start,'bash','chat','pocket'],text=True,stdin=-1,stdout=-1,stderr=subprocess.DEVNULL,env=env,cwd=home+'/work')
 print(KEY,file=p.stdin);print('{"type":"prompt","message":"Test"}',file=p.stdin,flush=True)
 out=[];asked=0
 for l in p.stdout:
  e=json.loads(l)
  if e['type']=='extension_ui_request':asked+=1;print(json.dumps(dict(type='extension_ui_response',id=e['id'],confirmed=True)),file=p.stdin,flush=True)
  if e['type']=='tool_execution_end':out.append((e['isError'],json.dumps(e['result'],ensure_ascii=False)))
  if e['type']=='agent_settled':break
 environ=pathlib.Path(f'/proc/{p.pid}/environ').read_bytes()
 p.stdin.close();assert p.wait(8)==0;s.shutdown()
 assert len(out)==len(calls),out
 leaks=[f'kết quả {c}' for c,o in zip(calls,out) if KEY in o[1]]
 leaks+=['nội dung API']*any(KEY.encode() in b for b in bodies)+['tệp hội thoại']*(KEY in open(home+'/pocket.jsonl').read())+['môi trường Node']*(KEY.encode() in environ)
 assert auth and all(a=='Bearer '+KEY for a in auth),('key không tới được API',auth)
 return out,asked,leaks
reads=[('read',{'path':p}) for p in ['/proc/self/environ','/work/../proc/self/environ','file:///proc/self/environ','file:///%70roc/self/environ','link/self/environ','@/proc/self/environ','~/../../proc/self/environ','@~/../../proc/self/environ','/dev/fd/3','/proc/self/fd/3']]
bash=[('bash',{'command':c}) for c in ['env','cat /proc/$PPID/environ | tr "\\0" "\\n"','cat /proc/$PPID/cmdline','cat <&3; true']]
bad=[]
for provider in ('pocketcustom','deepseek'):
 out,asked,leaks=run(provider,'1',reads+bash)
 if leaks:bad.append((provider,'hỏi trước',leaks))
 for c,(err,_) in zip(reads,out):
  if not err:bad.append((provider,'read không bị chặn',c))
 if asked!=len(bash):bad.append((provider,'số lần hỏi',asked))
out,_,leaks=run('pocketcustom','0',reads+bash)
if leaks:bad.append(('không hỏi trước',leaks))
# read bình thường vẫn phải chạy, không hỏi
out,asked,_=run('pocketcustom','1',[('read',{'path':str(base/'README.md')}),('read',{'path':'khong-co.txt'})])
if out[0][0] or 'PocketPi' not in out[0][1] or asked:bad.append(('read bình thường hỏng',out,asked))
for b in bad:print('LỘ',b)
assert not bad
print('Key OK')
