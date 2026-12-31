"""So các bản của script start trên máy tính, chạy xen kẽ để nhiễu chia đều.
Mỗi lượt: Pi thật, API giả. Đo tới get_state (ready), tới lúc API nhận yêu cầu (request), tới lúc thoát.
Dùng: python3 tests/bench/pi.py SỐ_LƯỢT [--strace] tên=đường-dẫn-start[,BIẾN=giá-trị...] ...
Đặt PROOT=/đường/dẫn/proot để chạy trong PRoot như trên điện thoại (gần thật nhất). Đặt node cùng bản với Debian (22.22.0) ở đầu PATH. PRoot chặn từng syscall, nên --strace đếm chúng."""
import atexit,collections,http.server,json,os,pathlib,re,resource,shutil,statistics as st,subprocess,sys,tempfile,threading,time
a=sys.argv[1:];n=int(a.pop(0));trace='--strace' in a;a=[x for x in a if x!='--strace']
base=pathlib.Path(__file__).resolve().parents[2];ui=base/'app/assets/ui'
hit=[]
# Cùng kiểu chạy với prootCommand(): chặn mọi syscall, giả root, dịch đường dẫn.
proot=[os.environ['PROOT'],'--kill-on-exit','-0','--rootfs=/','-b','/dev','-b','/proc','-b','/sys'] if os.environ.get('PROOT') else []
if proot:os.environ['PROOT_NO_SECCOMP']='1'
class H(http.server.BaseHTTPRequestHandler):
 def do_POST(self):
  hit.append(time.perf_counter());self.rfile.read(int(self.headers['Content-Length']))
  self.send_response(200);self.send_header('Content-Type','text/event-stream');self.end_headers()
  for d,f in [({'role':'assistant','content':'ok'},None),({},'stop')]:
   self.wfile.write(('data: '+json.dumps(dict(id='x',object='chat.completion.chunk',created=1,model='m',choices=[dict(index=0,delta=d,finish_reason=f)]))+'\n\n').encode())
  self.wfile.write(b'data: [DONE]\n\n')
 def log_message(self,*_):pass
srv=http.server.HTTPServer(('127.0.0.1',0),H);threading.Thread(target=srv.serve_forever,daemon=True).start()
class Variant:
 def __init__(s,spec):
  s.name,rest=spec.split('=',1);path,*env=rest.split(',')
  s.d=tempfile.mkdtemp(prefix='bench-');atexit.register(shutil.rmtree,s.d,True);t=(base/path).read_text().replace('/root/','$HOME/').replace('/opt/pi/node_modules',str(base/'.runtime/opt/pi/node_modules'))
  for f in ('guard2.cjs','approve.mjs','ssh.mjs'):t=t.replace('/opt/pocket/'+f,str(ui/f))
  open(s.d+'/start','w').write(t);pi=s.d+'/.pocket-v2';os.makedirs(pi)
  json.dump({'providers':{'pocketcustom':{'baseUrl':f'http://127.0.0.1:{srv.server_port}/v1','api':'openai-completions','apiKey':'$POCKET_KEY','models':[{'id':'m'}]}}},open(pi+'/models.json','w'))
  s.env=dict(HOME=s.d,PATH=os.environ['PATH'],PI_CODING_AGENT_DIR=pi,PI_SKIP_VERSION_CHECK='1',LANG='C.UTF-8',NODE_OPTIONS='--dns-result-order=ipv4first',PROVIDER='pocketcustom',MODEL='m',SMALL='0',ECONOMY='1',REPLY='vi',PROFILE='',UPDATED='0',SKILLS='0',USEGUIDE='0',NETWORK_BRIDGE='0',SERVERS='',PROOT_NO_SECCOMP='1')
  s.env.update(e.split('=',1) for e in env);s.rows=[]
 def run(s,i):
  log=s.d+'/strace';c0=resource.getrusage(resource.RUSAGE_CHILDREN);hit.clear();t=time.perf_counter()
  p=subprocess.Popen((['strace','-f','-o',log] if trace else proot)+['bash',s.d+'/start','chat',f'p{i}'],env=s.env,cwd=s.d,stdin=-1,stdout=-1,stderr=subprocess.DEVNULL)
  def send(o):p.stdin.write((json.dumps(o)+'\n').encode());p.stdin.flush()
  p.stdin.write(b'k\n');send(dict(type='get_state',id='check'));m=json.loads(p.stdout.readline());assert m['success'],m
  r=dict(ready=(time.perf_counter()-t)*1e3);send(dict(type='prompt',message='Test'))
  for l in p.stdout:
   if json.loads(l)['type']=='agent_settled':break
  r['request']=(hit[0]-t)*1e3;r['settled']=(time.perf_counter()-t)*1e3
  if not trace and not proot:r['rss']=[int(x.split()[1])/1024 for x in open(f'/proc/{p.pid}/status') if x.startswith('VmHWM')][0]
  x=time.perf_counter();p.stdin.close();p.wait();r['exit']=(time.perf_counter()-x)*1e3
  c1=resource.getrusage(resource.RUSAGE_CHILDREN);r['cpu']=(c1.ru_utime+c1.ru_stime-c0.ru_utime-c0.ru_stime)*1e3
  if trace:
   s.calls=collections.Counter(m[1] for l in open(log,errors='replace') if (m:=re.match(r'\d+ +(\w+)\(',l)));r=dict(syscalls=sum(s.calls.values()))
  return r
V=[Variant(x) for x in a]
for v in V:
 first=v.run(0);v.run(1);print(f'{v.name}: lần đầu chưa có cache',{k:round(x) for k,x in first.items() if k in('ready','request','syscalls')})
for i in range(n):
 for v in V if i%2 else V[::-1]:v.rows.append(v.run(i+2))
for v in V:
 print(f'{v.name:12}',' '.join(f'{k}={st.median(r[k] for r in v.rows):.0f}' for k in v.rows[0]),dict(v.calls.most_common(6)) if trace else '')
