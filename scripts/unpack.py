import gzip,os,struct,pathlib
base=pathlib.Path('.runtime')
base.mkdir(exist_ok=True)
with gzip.open('app/assets/base.gz') as r:
 while True:
  typ=r.read(1)[0]
  if not typ:break
  name=r.read(struct.unpack('>H',r.read(2))[0]).decode()
  p=base/name
  if name.startswith('/') or '..' in name.split('/') or not p.parent.resolve().is_relative_to(base.resolve()) or p.is_symlink():raise ValueError(name)
  size=struct.unpack('>I',r.read(4))[0]
  if typ==1:p.symlink_to(r.read(size).decode())
  elif typ==2:p.mkdir(exist_ok=True)
  else:
   p.write_bytes(r.read(size))
   p.chmod(0o700 if typ==3 else 0o600)
