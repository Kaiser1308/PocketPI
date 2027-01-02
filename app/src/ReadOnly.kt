package vn.pocketpi.lab

// Phân loại một dòng lệnh shell cho lượt khảo sát. Kotlin thuần, không chạy gì.
// READ: mọi lệnh và tùy chọn đều nằm trong danh sách biết chắc là chỉ đọc. DENY: thấy rõ là sẽ thay đổi gì đó.
// ASK: còn lại. Đây là danh sách cho phép: thêm lệnh vào READ thì phải xét từng tùy chọn, không chỉ tên lệnh.
//
// Chỉ nhìn chữ nên KHÔNG biết được: alias, hàm hay chương trình trùng tên trên máy kia; liên kết hoặc pipe có tên trỏ
// tới thiết bị; shell không theo kiểu POSIX (Windows, thiết bị mạng). Đọc cũng có thể để lại dấu vết như atime và nhật ký.
enum class Access{READ,ASK,DENY}
data class Judged(val access:Access,val why:String)

private class Unclear(m:String):Exception(m)
private val READ=Judged(Access.READ,"")
private fun ask(m:String)=Judged(Access.ASK,m)
private val writes=Judged(Access.DENY,"Lệnh này thay đổi hệ thống hoặc tệp")

fun readOnly(command:String):Judged{
 if(changes(command))return writes
 return try{
  val all=split(command);if(all.isEmpty())return ask("Lệnh trống")
  all.forEach{simple(it)?.let{m->return ask(m)}};READ
 }catch(e:Unclear){ask(e.message!!)}
}

// ── Chắc chắn là ghi ──
// Số lần lặp có chặn: regex của Java đệ quy theo số lần lặp, lệnh dài sẽ tràn ngăn xếp. Nhìn thoáng ở những chỗ có thể là đầu lệnh, kể cả trong vòng lặp hay sau sudo. Lọt ở đây thì vẫn còn ASK.
private const val HEAD="(?:^|[;&|(){}\\n`]|\\b(?:do|then|else)\\s)\\s*(?:(?:sudo|doas|nohup|env|time|exec|xargs)\\s+(?:-\\S+\\s+){0,9}){0,4}(?:/usr)?(?:/local)?(?:/s?bin/)?"
private val verbs=Regex(HEAD+"(?:(?:rm|rmdir|unlink|shred|mv|cp|ln|touch|mkdir|mknod|mkfifo|chmod|chown|chgrp|truncate|dd|mkfs(?:\\.\\w+)?|fdisk|parted|tee|install|reboot|shutdown|poweroff|halt|kill|killall|pkill|useradd|userdel|usermod|groupadd|passwd|chpasswd|insmod|rmmod|modprobe)(?=[\\s;|&)]|$)"+
 "|systemctl\\s+(?:-\\S+\\s+){0,9}(?:start|stop|restart|reload|try-restart|reload-or-restart|kill|enable|disable|mask|unmask|edit|set-\\S+|daemon-\\S+|isolate|reboot|poweroff|halt|reset-failed|revert|link)\\b"+
 "|service\\s+\\S+\\s+(?:start|stop|restart|reload|force-reload)\\b"+
 "|docker\\s+(?:start|stop|restart|kill|rm|rmi|run|exec|cp|pull|push|build|update|create)\\b"+
 "|(?:apt|apt-get|dnf|yum|apk|snap)\\s+(?:-\\S+\\s+){0,9}(?:install|remove|purge|upgrade|dist-upgrade|autoremove|update|add|del|erase)\\b"+
 "|find\\s[^\\n;|&]*\\s-(?:delete|fprint\\S*|fls)\\b"+
 "|sed\\s+(?:-\\S+\\s+){0,9}(?:-[nErsz]*i|--in-place))")
private val quoted=Regex("'[^']*'|\"[^\"\\\\]*\"")
private fun changes(c:String):Boolean{
 val bare=quoted.replace(c,"q")
 return verbs.containsMatchIn(bare)||bare.replace(nothing,"").contains(Regex(">(?!&[0-9-])"))
}
// Chuyển hướng duy nhất được phép: bỏ đầu ra, hoặc gộp lỗi vào đầu ra.
private val nothing=Regex("(?<=^|\\s)(?:[12]?>{1,2} ?/dev/null|2>&1|1>&2)(?=$|[\\s;|&])")

// ── Tách lệnh ──
private class Word(val text:String,val glob:Boolean)
// Chỉ hiểu chữ thường, ngoặc kép, ngoặc đơn, và | || && ; xuống dòng. Gặp bất cứ gì khác thì coi là không chắc.
private fun split(c:String):List<List<Word>>{
 val all=mutableListOf<List<Word>>();var words=mutableListOf<Word>();val w=StringBuilder();var open=false;var glob=false;var i=0
 fun word(){if(open)words.add(Word(w.toString(),glob));w.clear();open=false;glob=false}
 fun end(){word();if(words.isNotEmpty())all.add(words);words=mutableListOf()}
 while(i<c.length){
  val x=c[i]
  if(x<' '&&x!='\n'&&x!='\t'||x=='\u007f')throw Unclear("Có ký tự điều khiển")
  val skip=if(!open&&x in "12>")nothing.find(c,i)?.range else null
  if(skip?.first==i){i=skip.last+1;continue}
  when{
   x==' '||x=='\t'->word()
   x=='\n'||x==';'->end()
   x=='|'->{end();if(c.getOrNull(i+1)=='|')i++ else if(c.getOrNull(i+1)=='&')throw Unclear("Cú pháp shell app không đọc được")}
   x=='&'&&c.getOrNull(i+1)=='&'->{end();i++}
   x=='\''||x=='"'->{
    val to=c.indexOf(x,i+1);if(to<0)throw Unclear("Thiếu dấu ngoặc đóng")
    val s=c.substring(i+1,to)
    // csh thay cả '!' trong ngoặc đơn.
    if(s.any{it<' '||it=='!'}||x=='"'&&s.any{it in "$`\\"})throw Unclear("Có phần shell sẽ tự thay khi chạy")
    w.append(s);open=true;i=to
   }
   x.isLetterOrDigit()&&x.code<128||x in "_-+./:,=@%~"->{w.append(x);open=true}
   x in "*?"->{w.append(x);open=true;glob=true}
   else->throw Unclear("Cú pháp shell app không đọc được")
  }
  i++
 }
 end();return all
}

// ── Xét một lệnh đơn ──
private val places=Regex("^/(?:usr/)?s?bin/")
// Chỉ liệt kê, không mở nội dung, nên nhìn vào /dev hay thư mục khóa cũng được.
private val looks=setOf("ls","stat","du","df","realpath","readlink","basename","dirname","echo","which","find")
private val devices=setOf("dev","proc","sys")
private val facts=Regex("/proc/(?:cpuinfo|meminfo|version|uptime|loadavg|mounts|partitions|diskstats|stat|filesystems)")
private val hush=Regex("(?i)shadow|(^|/)\\.(?:ssh|gnupg|aws|kube|docker|env|netrc|pgpass|git-credentials|pocket-v2|my\\.cnf)|id_(?:rsa|dsa|ecdsa|ed25519)|\\.(?:pem|key|p12|pfx|jks|kdbx)\\b|passw(?!d\\b)|secret|token|credential|api.?key|history\\b")

// null: chỉ đọc.
private fun simple(all:List<Word>):String?{
 val name=all[0].text.replace(places,"");val args=all.drop(1).map{it.text}
 if(all[0].glob)return "Tên lệnh không rõ"
 val rule=rules[name]?:return "App không biết chắc lệnh ${name.take(40)} chỉ đọc"
 // Tệp tên "-o..." khớp với * sẽ thành tùy chọn.
 if(all.drop(1).any{it.glob&&(it.text[0] in "*?-"||it.text.substringBeforeLast('/').any{x->x in "*?"})})return "Dấu * hoặc ? có thể khớp với thứ khác"
 if(name !in looks)for(a in args){
  if(hush.containsMatchIn(a))return "Có thể đọc ra mật khẩu hoặc khóa"
  if(!facts.matches(a)&&a.split('/','=').any{it in devices}&&'/' in a)return "Mở thiết bị hoặc tệp của nhân hệ điều hành có thể gây tác động"
  // Không biết đang đứng ở đâu nên ".." có thể là gốc: đọc đệ quy từ đó chạm tới cả /proc và tệp khóa.
  val parts=a.split('/','=').filter{it.isNotEmpty()&&it!="."}
  if(".." in parts||a.startsWith("/")&&(parts.isEmpty()||parts[0].any{it in "*?"}))return "Phạm vi đọc quá rộng"
 }
 return if(rule(args))null else "Lệnh $name có tùy chọn app không biết chắc là chỉ đọc"
}

private typealias Rule=(List<String>)->Boolean
private val any:Rule={true}
// Mọi chữ bắt đầu bằng "-" phải khớp; tối đa max chữ còn lại.
private fun opts(re:String,max:Int=Int.MAX_VALUE):Rule{val r=Regex(re);return{a->a.all{!it.startsWith("-")||r.matches(it)}&&a.count{!it.startsWith("-")}<=max}}
private fun exact(vararg s:String):Rule={a->a.joinToString(" ") in s}
// Lệnh con phải đứng ngay đầu: trước nó mà có tùy chọn nhận giá trị thì không biết chữ nào là lệnh con.
private fun sub(names:String,re:String,bare:Boolean=false):Rule{val o=opts(re);val n=names.split(" ");return{a->if(a.isEmpty())bare else a[0] in n&&o(a.drop(1))}}
private val rules:Map<String,Rule> =buildMap{
 fun rule(names:String,r:Rule)=names.split(" ").forEach{put(it,r)}
 rule("cat tac nl ls stat wc head df du free uname id whoami groups nproc arch basename dirname realpath readlink pwd echo true md5sum sha1sum sha256sum sha512sum cksum cut tr paste fold expand comm cmp diff od hexdump strings lsmod lscpu lsblk who w last pgrep pidof findmnt lsb_release which seq uptime grep egrep fgrep",any)
 rule("tail",opts("-[0-9]+|-[nc][0-9+]*|-[qv]|--(lines|bytes)=[0-9+]+"))
 rule("file",opts("-[bikLz]+|--(brief|mime|mime-type)"))
 rule("sort",opts("-[nrufhVbgdiMsz]+|-k[0-9.,nrbfhV]*|-t.?"))
 rule("uniq",opts("-[cdui]+",0)) // chữ thứ hai là tệp ghi ra
 rule("column",opts("-[tnx]+|-s.?"))
 rule("tree",opts("-[adfhpsugiCDL]+"))
 rule("jq",{a->a.none{"env" in it.lowercase()}})
 rule("zcat",opts("(?!)"))
 rule("sed",{a->a.size>=2&&a[0]=="-n"&&Regex("([0-9]+|\\$)(,([0-9]+|\\$))?p").matches(a[1])&&a.drop(2).none{it.startsWith("-")}})
 rule("awk gawk mawk",{a->
  val b=if(a.firstOrNull()?.let{Regex("-F.{1,3}").matches(it)}==true)a.drop(1) else a
  val col="\\$([0-9]+|NF)";b.isNotEmpty()&&Regex("\\{ ?print( ?$col(, ?$col)*)? ?\\}").matches(b[0])&&b.drop(1).none{it.startsWith("-")}})
 rule("find",opts("-(name|iname|path|ipath|type|maxdepth|mindepth|size|mtime|mmin|newer|user|group|perm|print|print0|printf|ls|prune|not|o|a|empty|xdev|mount|regex|iregex|readable|writable|executable|[LHP])|-[0-9]+"))
 rule("date",{a->a.all{it.startsWith("+")||Regex("-u|-R|-I[a-z]*|--iso-8601(=[a-z]+)?|--utc|--date=.*").matches(it)}})
 rule("hostname",opts("-[fsiIdA]",0))
 rule("hostnamectl timedatectl",exact("","status"))
 rule("ps",{a->a.indices.all{i->val x=a[i];x.startsWith("-")&&"E" !in x||i>0&&Regex("-([A-Za-z]*[oCpuUtg]|-sort)").matches(a[i-1])||Regex("[auxfwlj]+|[0-9,]+").matches(x)}}) // "e" của BSD in ra biến môi trường
 rule("top",{a->a.any{Regex("-b.*").matches(it)}&&a.all{Regex("-b|-n ?[0-9]*|-bn ?[0-9]*|-c|-H|-w?[0-9]*|[0-9]+").matches(it)}&&a.any{"n" in it}})
 rule("vmstat iostat mount swapon nvidia-smi",exact("","--show"))
 rule("ss",opts("-[tulnpaeosimrxw46H]+"))
 rule("netstat",opts("-[tulnpaeosirxw46]+"))
 rule("lsof",opts("-[nPlt]*(i[A-Za-z0-9:@.,-]*|p|u)?"))
 rule("lspci",opts("-[knv]+",0));rule("lsusb",opts("-t",0))
 rule("arp",exact("","-a","-n","-an"));rule("route",exact("","-n"))
 rule("ifconfig",opts("-a",1))
 rule("ip",{a->
  val b=a.dropWhile{Regex("-([46scojd]|br|brief|stats|details|json|color)").matches(it)}
  b.isNotEmpty()&&b[0] in listOf("a","addr","address","r","route","l","link","n","neigh","rule")&&(b.size==1||b[1] in listOf("show","list","ls","get"))&&b.none{it.startsWith("-")}})
 rule("journalctl",opts("-[xekrbq]*(u|n[0-9]*|p|o|S|U|t|g)?|--no-pager|--list-boots|--disk-usage|--(since|until|unit|lines|output|priority|grep|boot|identifier)=.*"))
 rule("dmesg",opts("-[TkxuH]+|--level=[a-z,]+|--ctime"))
 val units=sub("status show is-active is-enabled is-failed list-units list-unit-files list-timers list-sockets list-dependencies cat get-default --failed","--(no-pager|all|full|failed|plain|no-legend|value|user)|--(type|state|lines|property)(=.*)?|-[alnpt]")
 rule("systemctl",{a->units(a.dropWhile{it=="--no-pager"})})
 rule("loginctl",exact("","list-sessions","list-users"))
 rule("docker podman",sub("ps images logs version info","-[aqn]+|--(no-trunc|all|quiet|timestamps)|--(tail|since|until|filter|format)(=.*)?"))
 rule("dpkg",{a->a.isNotEmpty()&&a[0] in listOf("-l","-L","-s","-S","--list","--listfiles","--status","--search","--print-architecture")&&a.drop(1).none{it.startsWith("-")}})
 rule("rpm",{a->a.isNotEmpty()&&Regex("-q[ailR]*").matches(a[0])&&a.drop(1).none{it.startsWith("-")}})
 rule("crontab",exact("-l"))
 rule("sysctl",{a->a.isNotEmpty()&&a.all{it=="-a"||it=="-n"||!it.startsWith("-")&&'=' !in it}})
 rule("getent",opts("(?!)"))
 rule("command",{a->a.size==2&&a[0]=="-v"})
 rule("python python3 node java gcc g++ make cmake php ruby perl go bash mysql psql sqlite3 nginx redis-server mongod",exact("--version"))
}
