"""Server SSH thật (asyncssh) cho test. In cổng của từng kiểu server, rồi chạy tới khi stdin đóng."""
import asyncio,os,sys,tempfile,asyncssh
class Password(asyncssh.SSHServer):
 def password_auth_supported(self):return True
 def validate_password(self,u,p):return (u,p)==('demo','MatKhau-xyz789')
class Keyboard(asyncssh.SSHServer):
 def password_auth_supported(self):return False
 def kbdint_auth_supported(self):return True
 def get_kbdint_challenge(self,u,l,s):return '','','',[('Password: ',False)]
 def validate_kbdint_response(self,u,r):return (u,r)==('demo',['MatKhau-xyz789'])
async def handle(p):
 # Mất mạng giữa lệnh: cắt kết nối khi lệnh nhắc tới tên này.
 if (drop:=os.environ.get('SSH_DROP')) and drop in p.command:p.channel.get_connection().abort();return
 q=await asyncio.create_subprocess_shell(p.command,stdin=-1,stdout=-1,stderr=-1,cwd=os.environ.get('SSH_HOME'))
 async def feed():
  try:
   while d:=await p.stdin.read(32768):q.stdin.write(d);await q.stdin.drain()
   q.stdin.close()
  except Exception:pass
 async def out(a,b):
  while d:=await a.read(32768):b.write(d);await b.drain()
 f=asyncio.create_task(feed())
 try:await asyncio.gather(out(q.stdout,p.stdout),out(q.stderr,p.stderr));p.exit(await q.wait())
 except (asyncssh.Error,OSError):q.kill()
 finally:f.cancel()
async def main():
 d=sys.argv[1]
 host=[asyncssh.generate_private_key(t) for t in ('ssh-ed25519','ecdsa-sha2-nistp256')]
 pub=[]
 for name,t,pw in [('ed25519','ssh-ed25519',None),('rsa','ssh-rsa',None),('ecdsa','ecdsa-sha2-nistp256',None),('locked','ssh-ed25519','mo-khoa')]:
  k=asyncssh.generate_private_key(t);k.write_private_key(f'{d}/{name}',passphrase=pw);pub.append(k.export_public_key().decode())
 k=asyncssh.generate_private_key('ssh-rsa');open(f'{d}/pem','wb').write(k.export_private_key('pkcs1-pem'));pub.append(k.export_public_key().decode())
 open(f'{d}/auth','w').write(''.join(pub))
 o=dict(process_factory=handle,encoding=None)
 s=[await asyncssh.create_server(Password,'127.0.0.1',0,server_host_keys=host[:1],**o),
  await asyncssh.create_server(Keyboard,'127.0.0.1',0,server_host_keys=host[1:],**o),
  await asyncssh.create_server(asyncssh.SSHServer,'127.0.0.1',0,server_host_keys=host,authorized_client_keys=f'{d}/auth',**o)]
 print(*[x.sockets[0].getsockname()[1] for x in s],flush=True)
 await asyncio.get_running_loop().run_in_executor(None,sys.stdin.read)
asyncio.run(main())
