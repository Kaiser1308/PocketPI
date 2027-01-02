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
lsof -nPi:80
ip -br addr
ip route get 1.1.1.1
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
cd 'du lieu' && head -3 *.csv
cat *.md
wc -l *.csv README*
ls *.csv
head -5 ./so-lieu/*.csv
grep -rn loi /var/log/nginx
grep -rn --include='*.py' connect /opt/app
cd /opt/app && grep -n x main.py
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
 println("Chỉ đọc OK")
}
