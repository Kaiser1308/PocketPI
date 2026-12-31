s=open("tests/test_rpc.py").read()
s=s[:s.index('for name,expected')] + """
name='warm'
for expected in (1,2):
""" + " if expected==1:\n  "+s[s.index(' p=subprocess.Popen'):].strip().replace(" print('dummy',file=p.stdin)","  print('dummy',file=p.stdin)").replace(" p.stdin.close();assert p.wait(8)==0 and ok and (asked or expected==2)"," assert ok and (asked or expected==2)").replace(" print(name,'OK')"," print(name,expected,'OK')\np.stdin.close();assert p.wait(8)==0")
exec(s)
