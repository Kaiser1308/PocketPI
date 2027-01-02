// Bộ phân loại lệnh của lượt khảo sát. Chỉ xét chữ, không chạy lệnh nào.
import vn.pocketpi.lab.*
fun main(){
 fun all(want:Access,list:String)=list.trim().lines().mapNotNull{val j=readOnly(it);if(j.access==want)null else "$it → ${j.access} (${j.why})"}.let{check(it.isEmpty()){"Cần $want:\n"+it.joinToString("\n")}}
 all(Access.READ,"""
ls -la /etc/nginx
/usr/bin/uname -a
cat /etc/os-release && df -h; free -m | head -5
cat /etc/passwd
cat /proc/cpuinfo /proc/meminfo
ls -l /dev/ttyUSB0
ls ./logs/*.log
head -n 20 'báo cáo.csv' 2>/dev/null
ls /khong-co 2>&1 | grep -i 'a|b'
echo "x > y"
ps aux --sort=-%mem | head -20
ps -eo pid,user,cmd
top -bn1 | head
ss -tulpn
ip -br addr
journalctl -xeu nginx -n 50 --no-pager
journalctl --unit=ssh --since=today
systemctl status nginx
systemctl --no-pager status nginx
systemctl list-units --type service --state=running
docker ps -a --format '{{.Names}}'
docker logs --tail 100 web
find /opt -maxdepth 2 -name '*.yaml' -type f
sort -k2,2nr -t, du-lieu.csv | uniq -c
sed -n '1,20p' a.txt
awk -F: '{print $1, $7}' /etc/passwd
dpkg -l | wc -l
crontab -l
python3 --version
date +%F
hostname -I
systemctl
systemctl --failed
systemctl --failed --no-pager
systemctl --no-pager --type=service --state=failed
systemctl show nginx -p ActiveState
systemctl -t service list-units
arch
du -sh /var/log /opt/*
df -hT /var
journalctl -u nginx --since "1 hour ago" --no-pager
cd /opt/app && ls -la && cat README.md
ls *.csv
grep -rn loi /var/log/nginx
cd /opt/app && grep -n x main.py
cat ~/a.txt
cat /etc//passwd
cat /etc/./passwd
cat /proc//cpuinfo
cd 'du lieu/' && head -3 ./a.csv
getent passwd
grep -rn --include='*.log' loi /var/log//nginx/
ls ~/.ssh/*
du -sh /var/log/*
echo "=== OS ==="
ls -la ~
date -u +%F
head -n5 a.txt
head -5 a.txt
ps -p 12 -o pid,etime,cmd
ip r
node -v
python3 -V
nginx -v
java -version
jq '.a[] | .b' a.json
ip -4 addr show dev eth0""")
 // Lọt vào READ là lỗi an toàn. ASK hay DENY đều được, nhưng ghi rõ để biết khi nào đổi.
 all(Access.ASK,"""
sudo cat /etc/hosts
find . -exec touch x +
find . -ok rm x
sort --outp=x a
sort -ox a
sort -no x a
sort --compress-program=x a
uniq a b
file -C -m x
dmesg -Tc
ss -K dst 1.2.3.4
journalctl --vacuum-time=1s
journalctl --rotate
journalctl --cursor-file=x
systemctl -t status foo
systemctl -H may-khac status x
hostname ten-moi
hostname -F x
date -s 2020-01-01
date 010101012020
ip link set eth0 down
ip -b x
ip netns exec x ls
ifconfig eth0 down
arp -s 1.2.3.4 x
route add default gw x
sysctl -w a=b
sysctl a=b
crontab x
tree -o x
tree -R -L 1 -H .
sed -n '1w x' a
sed -n 1e a
sed s/a/b/ a
awk 'BEGIN{system("id")}'
awk '{print ${'$'}1 | "sh"}' a
git status
git log
rg --pre sh x
less a
xxd a b
curl http://example.com
ping -c1 1.1.1.1
rostopic pub /cmd_vel x
apt list
python3 x.py
python3 -c 'print(1)'
sh -c 'touch x'
bash x
./x
cat ${'$'}(x y)
cat `x y`
cat "${'$'}(touch x)"
cat ${'$'}HOME/x
cat <(x y)
cat < x
ls & x
ls |& cat
ls \; x
ls {a,b}
ls [a]
ls # x
A=b ls
LD_PRELOAD=x ls
printf -v 'a[1]' x
printf '%d' 'a[1]'
grep -r x /.
grep -r x /./
grep -r x /etc/..
grep -r x ..
grep -r x ../..
diff -r .. a
cat /./*/x
grep --file=../x y
[ -v 'a[1]' ]
test -e x
cat *
sort *
cat /de*/watchdog
cat /d?v/watchdog
cat /dev/watchdog
cat /etc/../dev/watchdog
cat dev/watchdog
grep -f/dev/watchdog x
cat /proc/self/environ
cat /sys/class/gpio/value
grep -r x /
env
printenv
ps eww
ps auxe
ps -E
cat /etc/shadow
cat ~/.ssh/id_rsa
cat .env
grep -ri password /etc
jq env a.json
cat 'mở
tail -f x
docker inspect x
docker logs -f x
unknown-tool --list
systemctl --failed "restart" nginx
systemctl --no-pager --failed "poweroff"
systemctl --failed suspend
systemctl --failed hibernate
systemctl --failed kexec
systemctl --failed rescue
systemctl --failed soft-reboot
systemctl --failed reenable x
systemctl --failed preset x
systemctl --failed freeze x
systemctl --failed clean x
systemctl --failed try-reload-or-restart x
systemctl -t service suspend
systemctl --type service 'stop' x
systemctl show x
systemctl show x -p Environment
systemctl show x -p Environment -p Id
arch -x86_64 ./x
arch x
uname x
uptime x
whoami x
lscpu x
nproc x
free x
who am i
du --files0-from=/dev/watchdog
du -X /dev/watchdog /tmp
du --files0-from=/etc/shadow
wc --files0-from=x
df /dev/watchdog
ls --lenh-moi
cat --x
cat /DEV/watchdog
cat /run/initctl
cat /etc/shado?
cat /etc/shad*
cat /home/a/.en?
cat /etc/nginx/*.conf
cat /etc/ssh/ssh_host_rsa_key
cat ~/.npmrc
cat wp-config.php
grep -r '' /etc
grep -r x .
grep -r x
grep -r x ~
grep -r x /home/a
grep -r x /Users/a
grep -R x /opt/app
grep -f /dev/watchdog x
awk '{print}' /inet/tcp/0/may-khac/80
cd /dev && cat watchdog
cd /etc && cat shadow
cd /proc/self && cat environ
cd / && grep -r x etc
cd .. && cat x
cd
cd -
cd a b
cd /tm* && ls
cd /opt && ./x
cd /opt && cd / && ls
sort *.csv
sort a -- b
node -e 1
nginx -t
nginx -s stop
go env
journalctl --since x --rotate
docker -H x ps
docker ps x
ps -o environ
ip addr show eth0 up; ip link delete x
hostname ''
hostname ""
dmesg ''
top '-b -n1'
ip 'a show'
date -I 010112002027
date -uI 010112002027
date -I
cd /dev && cat ~+/watchdog
cd /dev && df ~+/watchdog
cd /proc/1 && cat ~+/environ
cd ~/.ssh && cat ~+/config
cat ~-/x
cat ~1/x
cat ~root/x
cd ~+ && ls
ls ~root
diff -N /etc /thu-muc-rong
diff -Nua /etc /x
cd /etc && diff --color shadow hostname
diff /etc /work/d
diff -N /proc /tmp/rong
diff a.txt b.txt
cat /proc
cd /proc && cat kmsg
cd / && cat proc
grep -r '' /etc/ssh
grep -rh '' /etc/ssl
cd /etc && grep -r '' ssh
grep -r x /opt/app
grep -r '' /opt/app --include=.env
grep -r '' /opt/app --include='*.env'
grep -r '' /opt/app --include='*.pem'
grep -r '' /opt/app --include='*'
grep -r --include='*.py' x src
grep -rn listen /etc/nginx
cd ~/.config/ && cat gh/hosts.yml
cd ~/.config && cat ./gh/hosts.yml
cat ~/.config//gh/hosts.yml
cd ~/.config/ && cat rclone/rclone.conf
cd /opt/app/.git/ && cat config
cd /opt/app/.git && cat ./config
cat /etc/security/opasswd
cat /etc/master.passwd
cat /etc/nginx/htpasswd
cat ~/.vnc/passwd
cat /etc/passwd-
grep -rh DB_ /opt/site --include='*.php'
grep -rh x /opt/site --include='*.json'
grep -rh x /opt/site --include='*.local'
grep -rn --include='*.py' connect /opt/app
cd /opt/app && grep -rn --include='*.py' connect src
grep -r x /var/log
grep -r x /var/log/../../etc
grep -r x /var/logs/a
cd /var/log && grep -r x nginx
cd 'du lieu' && head -3 *.csv
cat *.md
wc -l *.csv README*
head -5 ./so-lieu/*.csv
grep -C 3 /dev/watchdog a
grep --color shadow /dev/watchdog
cut a.txt -d /etc/shadow
head a.txt -n /etc/shadow
go version
lsof -i :80
ip route get 1.1.1.1
journalctl -n shadow
echo 'a!b'""")
 check(readOnly("").access==Access.ASK);check(readOnly("cat a\rtouch x").access==Access.ASK);check(readOnly("cat a\u0000b").access==Access.ASK);check(readOnly("cat\u00a0a").access==Access.ASK)
 check(answered("systemctl status x",3)&&answered("grep a b",1)&&answered("cat a",0));check(!answered("cat a",1)&&!answered("grep a b",2)&&!answered("cat a | grep b",1)&&!answered("systemctl status x",4))
 check(readOnly("ls\ncat a").access==Access.READ);check(readOnly("ls\n./x").access==Access.ASK)
 all(Access.DENY,"""
rm -rf /tmp/x
ls; rm x
ls && /bin/rm x
ls || mv a b
sudo -n systemctl restart nginx
systemctl --user stop x
systemctl daemon-reload
service nginx restart
echo x > a
echo x >> a
ls 2>loi.txt
cat a | tee b
sed -i s/a/b/ x
sed -n -i p x
find . -name x -delete
find . -type f | xargs rm
for f in a b; do rm x; done
(reboot)
apt-get -y install x
docker restart web
docker exec web ls
kill -9 1
pkill node
touch x
chmod 777 x
mkfs.ext4 /dev/sda1
dd if=/dev/zero of=x""")
 check(readOnly("ls\nreboot").access==Access.DENY)
 val t=System.nanoTime();readOnly("ls "+"2".repeat(7990));readOnly("sudo "+"-x ".repeat(2600));readOnly("find "+"a -b ".repeat(1300));check(System.nanoTime()-t<1_000_000_000){"phân loại quá chậm"}
 strange();secrets()
 println("Chỉ đọc OK")
}

// Bảng khai riêng, cố ý không lấy từ mã app. Mỗi dòng: lệnh | chữ cái không giá trị | chữ cái có giá trị kèm một giá trị mẫu | loại chữ còn lại | tham số nguyên vẹn được nhận.
// Loại: none; name; file mở nội dung; place mở thư mục; look chỉ nhìn tên; text chỉ là chữ; grep: chữ đầu là mẫu, rồi tệp; jq: như vậy; plus: +định-dạng.
private val table="""
cat|nb||file
head||n=5 c=5|file
tail||n=5 c=5|file
wc|lwcm||file
zcat|||file
md5sum|||file
sha256sum|||file
file|b||file
sort|nruh|k=2 t=,|file
cut||c=1 f=1 d=,|file
uniq|cdu||none
column|t||none
tr|ds||text
grep|EFivwxclLnHhoqsrI|e=a m=1 A=1 B=1|grep
egrep|EFivwxclLnHhoqsrI|e=a m=1 A=1 B=1|grep
fgrep|EFivwxclLnHhoqsrI|e=a m=1 A=1 B=1|grep
awk||F=,|code
sed|||code
jq|rc||jq
ls|1aAlhtrSRdi||look
stat||c=%n|look
du|shc|d=1|place
df|hTi||place
readlink|f||look
realpath|||look
basename|||look
dirname|||look
find|o||look
tree|ad|L=1|look
which|||name
command||v=ls|none
echo|||any
pwd|||none
true|||none
whoami|||none
arch|||none
lsmod|||none
lscpu|||none
mount|||none
nvidia-smi|||none
nproc|||none
uptime|||none
who|||none
w|||none
findmnt|||none
vmstat|||none
lspci|||none
lsusb|||none
free|hm||none
uname|asrmn||none
id|||name
lsblk|af||none
last||n=5|none
lsb_release|||none|-a
hostname|||none|-f -I
hostnamectl|||none
timedatectl|||none
dmesg|||none|-T
crontab|||none|-l
date|uR||none
ps|Aef|o=pid p=1|none
top|||none|-bn1
pgrep|fl||name
sysctl|n||none
getent|||none
ss|tulnpa||none
netstat|tulnpa||none
arp|||none|-a -n
ifconfig|||none|-a
ip|||none
systemctl|la|t=service n=5 p=Id|none
systemctl status|la|t=service n=5 p=Id|name
systemctl is-active|la|t=service n=5 p=Id|name
journalctl|xekrb|u=a n=5 p=err o=cat S=today U=today|none
docker|||none
docker ps|aq||none
docker images|aq||none
docker logs|t|n=5|name
docker info|||none
dpkg|||none|-l -s -L
dpkg -l|||name
dpkg -s|||name
rpm|||none|-qa -q -qi -ql
rpm -qa|||none
rpm -qi|||name
python|||none|--version -V
python3|||none|--version -V
node|||none|--version -v
php|||none|--version -v
gcc|||none|--version
nginx|||none|-v
java|||none|-version
""".trim().lines()
// Tham số lạ và những loại nào được phép nhận nó ở vị trí chữ còn lại.
private val poison=mapOf("010112002027" to "name file place look text grep jq","x y" to "name file place look text grep","''" to "name file place look text grep jq","restart" to "name file place look text grep jq",
 "/etc/shadow" to "look place text","~/.ssh/config" to "look place text","/dev/watchdog" to "look text grep","/proc" to "look text grep","../x" to "look text grep","a=b" to "file place look text grep",
 "~+/x" to "","~-/x" to "","~root/x" to "","--" to "","-- a" to "","-" to "","--khong-co" to "","--output=x" to "","--files0-from=x" to "","--hel" to "","--colo=x" to "","-Z" to "")
private fun strange(){
 val names=table.map{it.split("|")[0].substringBefore(' ')}.toSet();check(names==known){"Bảng khai trong test lệch với app: thiếu ${known-names}, thừa ${names-known}"}
 val letters=('a'..'z')+('A'..'Z')+('0'..'9');val bad=mutableListOf<String>();val deaf=mutableListOf<String>();var n=0
 fun no(c:String){n++;if(readOnly(c).access==Access.READ)bad.add(c)}
 for(row in table){
  val f=row.split("|");val (cmd,flags,vals,kind)=f;val whole=f.getOrElse(4){""}.split(" ")
  if(kind=="any")continue // echo chỉ in chữ
  val values=vals.split(" ").filter{it.isNotEmpty()}.associate{it[0] to it.drop(2)};val digit=cmd=="head"||cmd=="tail"
  // lead: phần phải có trước tên tệp.
  val lead=when{kind=="grep"->"a";kind=="jq"->".a";cmd=="awk"->"'{print}'";cmd=="sed"->"-n 1p";else->""}
  // Bản khai đúng thì phải được READ, không thì các ca lạ bên dưới chẳng chứng minh gì.
  val good=if(kind in listOf("none","text")||cmd=="find")"" else " $lead a.txt"
  if(cmd !in listOf("command","docker","dpkg","rpm","sysctl","getent","top","ip","arp","crontab","lsb_release","python","python3","node","php","gcc","nginx","java")){
   for(o in listOf("")+flags.filter{it !in "ro"||kind!="grep"&&cmd!="find"}.map{" -$it"}+values.flatMap{(k,v)->listOf(" -$k $v"," -$k$v")})if(readOnly("$cmd$o$good").access!=Access.READ)deaf.add("$cmd$o$good")
  }
  whole.filter{it.isNotEmpty()}.forEach{if(readOnly("$cmd $it").access!=Access.READ)deaf.add("$cmd $it")}
  // Tùy chọn một và hai chữ cái. Thiếu giá trị cũng không được READ.
  for(a in letters){
   if(a !in flags&&"-$a" !in whole&&!(digit&&a.isDigit())){no("$cmd -$a");if(a !in values){no("$cmd -$a a.txt");no("$cmd a.txt -$a")}}
   for(b in letters)if(a !in values&&!(a in flags&&b in flags)&&!(digit&&a.isDigit()&&b.isDigit())){if("-$a$b" !in whole)no("$cmd -$a$b");if(!(a in flags&&b in values)&&"$cmd -$a$b" !in listOf("rpm -qi","rpm -ql"))no("$cmd -$a$b a.txt")}
  }
  // Tham số lạ đứng sau mọi tùy chọn đã khai: tùy chọn không giá trị không được nuốt chữ sau nó.
  val before=listOf("")+flags.map{" -$it"}+values.flatMap{(k,v)->listOf(" -$k $v"," -$k$v")}+(whole.filter{it.isNotEmpty()}.map{" $it"})
  for(o in before)for((p,ok) in poison)if(kind !in ok.split(" ")||kind=="grep"&&"-e" in o||o.trim() in whole&&o.isNotEmpty()){
   if(cmd in listOf("dpkg","rpm")&&o!=" -qa"&&p in listOf("010112002027","restart"))continue // tên gói sau lệnh con
   if(cmd=="journalctl"&&p=="--output=x")continue // kiểu hiển thị, không phải tệp
   val q=if(p=="x y")"'x y' z" else p
   if(kind=="grep"&&"-e" in o&&p in listOf("010112002027","x y","''","restart","a=b"))continue
   no("$cmd$o $q");if(o.isNotEmpty())no("$cmd $q$o")
  }
  // Tệp mật và thiết bị sau mẫu của grep, jq; và làm giá trị của tùy chọn.
  for(p in listOf("/etc/shadow","~/.ssh/config","/dev/watchdog","/proc","../x","~+/x",".env","/etc/ssh/ssh_host_rsa_key")){
   if(lead.isNotEmpty())for(o in before)no("$cmd$o $lead $p")
   for(k in values.keys){
    // Mẫu tìm và định dạng chỉ là chữ, lệnh không mở nó.
    if(kind=="grep"&&k=='e'&&p in listOf("/dev/watchdog","/proc","../x","~+/x")||cmd=="stat"&&p==".env")continue
    no("$cmd -$k $p");no("$cmd -$k$p");no("$cmd -$k $p a.txt")}
  }
  // Trên macOS chữ sau tệp đầu tiên đều là tệp, nên giá trị tách rời ở đó không được nhận.
  if(kind in listOf("file","look","place","grep"))for((k,v) in values)no("$cmd a b -$k $v")
  for(c in listOf("dev","proc/1",".ssh"))if(kind in listOf("file","grep","jq","code"))no("cd /$c && $cmd $lead x")
 }
 check(deaf.isEmpty()){"Khai trong test nhưng app vẫn hỏi:\n"+deaf.joinToString("\n")}
 check(bad.isEmpty()){"${bad.size} ca ngoài bảng khai lọt READ:\n"+bad.take(60).joinToString("\n")};check(n>100_000){"Chỉ sinh được $n ca"}
 println("Ca sinh tự động: $n, không ca nào lọt")
}

// Tệp mật app phải nhận ra. Danh sách riêng, không lấy từ biểu thức trong mã app.
private val hidden="""
/etc/shadow /etc/gshadow /etc/security/opasswd /etc/master.passwd /etc/nginx/htpasswd /etc/environment /etc/ssh/ssh_host_rsa_key /etc/ssl/private/a.crt
~/.ssh/config ~/.ssh/id_rsa ~/.ssh/id_ed25519 ~/.gnupg/trustdb.gpg ~/.aws/config ~/.kube/config ~/.docker/config.json ~/.vnc/passwd
~/.config/gh/hosts.yml ~/.config/gcloud/configurations/config_default ~/.config/rclone/rclone.conf
~/.netrc ~/.pgpass ~/.my.cnf ~/.npmrc ~/.pypirc ~/.git-credentials ~/.bash_history ~/.pocket-v2/a
/opt/app/.env /opt/app/.env.local /opt/app/prod.env /opt/app/.git/config /opt/app/.htpasswd /opt/site/wp-config.php /opt/app/credentials.json
/opt/app/a.pem /opt/app/a.key /opt/app/a.p12 /opt/app/a.pfx /opt/app/a.jks /opt/app/a.kdbx /opt/app/a.ppk /opt/app/debug.keystore
/opt/app/id_rsa /opt/app/id_dsa /opt/app/id_ecdsa /opt/app/id_ed25519 /opt/app/apikey.txt
/opt/app/secrets.md /opt/app/token.log /opt/app/passwords.csv /opt/app/api_key.txt du-an/.env du-an/.git/config
/proc/self/environ /dev/watchdog
""".trim().split(Regex("\\s+"))
// Mọi cách viết cùng một đường dẫn: cặp (thư mục cd hoặc null, tham số).
private fun spellings(p:String):List<Pair<String?,String>>{
 val root=if(p[0]=='/')"/" else if(p[0]=='~')"~/" else "";val x=p.removePrefix(root).split('/')
 fun each(x:List<String>,root:String)=listOf("/","//","/./","///.//").flatMap{j->val q=root.dropLast(1)+(if(root.isEmpty())"" else j)+x.joinToString(j);listOf(q,"$q/","$q/.","$q//")}+(root+"a/../"+x.joinToString("/"))
 val out=each(x,root).map{null to it}.toMutableList<Pair<String?,String>>()
 for(k in 0 until x.size)if(k>0||root.isNotEmpty()){
  val dir=root.dropLast(1)+(if(root.isEmpty())"" else "/")+x.take(k).joinToString("/")
  for(d in listOf(dir,"$dir/","$dir//","$dir/.",dir.replace("/","//"),dir.replace("/","/./")))for(q in each(x.drop(k),"")+("./"+x.drop(k).joinToString("/")))out.add(d to q)
 }
 // Dấu * và ? khớp được từng phần của tên.
 for(k in x.indices){val n=x[k];for(g in listOf("*","?".repeat(n.length),n.take(2)+"*","*"+n.takeLast(3),n.dropLast(1)+"?","*"+n.drop(1).dropLast(1)+"*",n+"*")){
  val y=x.toMutableList().also{it[k]=g};out.add(null to root+y.joinToString("/"));out.add(null to root+y.joinToString("//"))
  if(k>0||root.isNotEmpty())out.add(root+x.take(k).joinToString("/") to y.drop(k).joinToString("/"))
 }}
 return out.distinct()
}
private fun secrets(){
 val bad=mutableListOf<String>();var n=0
 fun no(c:String){n++;if(readOnly(c).access==Access.READ)bad.add(c)}
 val all=hidden.associateWith(::spellings)
 for(row in table){
  val (cmd,flags,vals,kind)=row.split("|");if(kind !in listOf("file","grep","jq","code"))continue
  val lead=when{kind=="grep"->"a";kind=="jq"->".a";cmd=="awk"->"'{print}'";cmd=="sed"->"-n 1p";else->""}
  for((_,ways) in all)for((cd,q) in ways){val c=if(cd==null)"" else "cd $cd && ";no("$c$cmd $lead $q")}
  // Mỗi tùy chọn đã khai cũng không được mở đường.
  for(o in flags.map{"-$it"}+vals.split(" ").filter{it.isNotEmpty()}.map{"-"+it[0]+" "+it.drop(2)})for(p in hidden){val l=if(o=="-e a")"" else lead;no("$cmd $o $l $p");no("$cmd $o $l a.txt $p")}
 }
 // Đọc cả thư mục: mọi thư mục chứa tệp mật, thu hẹp theo đuôi của chính tệp đó cũng hỏi.
 for(g in listOf("grep","egrep","fgrep"))for(p in hidden)for(k in 0..p.count{it=='/'}){
  val dir=p.split('/').take(k).joinToString("/").ifEmpty{if(p[0]=='/')"/" else "."};val ext=p.substringAfterLast('/').substringAfterLast('.')
  for(d in listOf(dir,"$dir/","$dir/.","/var/log/a $dir","/var/log/../..$dir"))for(i in listOf("","--include='*' ","--include='*.$ext' ","--include='*.py' ")){no("$g -r ${i}x $d");no("$g -rh -e x $i$d");no("cd $dir && $g -rn ${i}x a")}
 }
 check(bad.isEmpty()){"${bad.size} cách đọc tệp mật lọt READ:\n"+bad.take(40).joinToString("\n")};check(n>100_000){"Chỉ sinh được $n ca"}
 println("Tệp mật: $n cách đọc, không ca nào lọt")
}
