"""Test only the wrapper with a mock apt-get; no real packages are installed."""
import os, pathlib, subprocess, tempfile
wrapper=pathlib.Path('app/assets/ui/pocket-install').resolve()
with tempfile.TemporaryDirectory() as temp:
 p=pathlib.Path(temp); log=p/'calls'
 apt=p/'apt-get'
 apt.write_text('#!/bin/bash\nprintf "%s\\n" "$*" >> "$LOG"\nif [[ "$1" == update && "${FAIL_UPDATE:-0}" == 1 ]];then exit 42;fi\n')
 apt.chmod(0o755)
 env=dict(os.environ,PATH=str(p)+':'+os.environ['PATH'],LOG=str(log))
 def run(*args, **changes):
  return subprocess.run(['bash',str(wrapper),*args],env=dict(env,**changes),capture_output=True,text=True)
 for bad in [(),('--allow-unauthenticated',),('../bad',),('https://example.com/a.deb',),('abc;touch',),('abc','--foo'),tuple(['abc']*13)]:
  assert run(*bad).returncode==2,bad
 assert not log.exists()
 assert run('iproute2','python3-venv').returncode==0
 assert log.read_text().splitlines()==['update','install --yes --no-install-recommends iproute2 python3-venv']
 log.unlink()
 assert run('curl',FAIL_UPDATE='1').returncode==42
 assert log.read_text().splitlines()==['update']
print('Package validation and mock apt flow OK')
