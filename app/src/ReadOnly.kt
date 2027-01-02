package vn.pocketpi.lab

// Phân loại một dòng lệnh shell cho lượt khảo sát. Kotlin thuần, không chạy gì.
// READ: app biết tên lệnh, biết từng tùy chọn, biết tùy chọn nào nhận giá trị và mọi chữ còn lại đúng loại đã khai.
// DENY: thấy rõ là sẽ thay đổi gì đó. ASK: còn lại. Không có lệnh nào được nhận tham số bất kỳ: thêm lệnh vào bảng thì phải khai
// từng tham số, và chỉ khai thứ có cùng nghĩa, đều vô hại trên GNU, BusyBox lẫn macOS. Ít dùng hoặc khó phân tích thì để app hỏi.
// Thêm gì vào bảng thì thêm vào bảng khai riêng trong tests/TestReadOnly.kt, test ở đó tự sinh các ca lạ.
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
  // cd chỉ được đứng đầu. cd hỏng thì lệnh sau chạy ở chỗ cũ, nên đường dẫn tương đối bị xét theo cả hai chỗ.
  val to=if(all[0][0].text=="cd")all[0].singleOrNull{it!==all[0][0]}?:return ask("Lệnh cd không rõ nơi đến") else null
  if(to!=null){if(to.glob||to.text.startsWith("-")||".." in to.text.split('/'))return ask("Lệnh cd không rõ nơi đến");if(all.size==1)return READ}
  all.drop(if(to==null)0 else 1).forEach{simple(it,to?.text)?.let{m->return ask(m)}};READ
 }catch(e:Unclear){ask(e.message!!)}
}

// Lệnh chạy xong với mã thoát này có nghĩa là đã đọc được. Vài lệnh dùng mã khác 0 để trả lời, không phải báo lỗi.
fun answered(command:String,exit:Int):Boolean{
 if(exit==0)return true
 val one=runCatching{split(command)}.getOrNull()?.singleOrNull()?:return false
 return when(one[0].text.replace(places,"")){"grep","egrep","fgrep","pgrep","pidof","diff","cmp"->exit==1;"systemctl"->exit==3;else->false}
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
 val all=mutableListOf<List<Word>>();var words=mutableListOf<Word>();val w=StringBuilder();var open=false;var glob=false;var bare=false;var i=0 // bare: chữ đầu nằm ngoài ngoặc
 // ~+, ~-, ~tên và =lệnh được shell đổi thành đường dẫn mà app không biết.
 fun word(){if(open&&(Regex("(^|[=:])~(?!$|/)").containsMatchIn(w)||bare&&w.startsWith("=")))throw Unclear("Có đường dẫn viết tắt app không biết trỏ tới đâu");if(open)words.add(Word(w.toString(),glob));w.clear();open=false;glob=false;bare=false}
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
   x.isLetterOrDigit()&&x.code<128||x in "_-+./:,=@%~"->{if(!open)bare=true;w.append(x);open=true}
   x in "*?"->{w.append(x);open=true;glob=true}
   else->throw Unclear("Cú pháp shell app không đọc được")
  }
  i++
 }
 end();return all
}

// ── Loại tham số ──
private val places=Regex("^/(?:usr/)?s?bin/")
private val devices=setOf("dev","proc","sys","inet","inet6","initctl") // inet: gawk mở kết nối mạng qua /inet/tcp/... initctl: pipe ra lệnh cho init
private val facts=Regex("/proc/(?:cpuinfo|meminfo|version|uptime|loadavg|mounts|partitions|diskstats|stat|filesystems)")
// Chỉ bắt được tên quen thuộc. Tệp khác vẫn có thể chứa mật khẩu.
private val hush=Regex("(?i)shadow|(^|/)\\.(?:ssh|gnupg|aws|kube|docker|env|netrc|pgpass|git-credentials|pocket-v2|my\\.cnf|npmrc|pypirc|htpasswd|config/(?:gh|gcloud|rclone)|git/config)|id_(?:rsa|dsa|ecdsa|ed25519)|_key\\b|private|wp-config|keystore|/environment\\b|\\.(?:pem|key|p12|pfx|jks|kdbx|ppk)\\b|passw(?!d\\b)|secret|token|credential|api.?key|history\\b")
// Một tham số nằm ở vị trí đã biết. null: nhận được.
private class At(val name:String,val cwd:String?)
private typealias Kind=(Word,At)->String?
private const val GLOB="Dấu * hoặc ? có thể khớp với thứ khác"
private const val HUSH="Có thể đọc ra mật khẩu hoặc khóa"
private const val DEVICE="Mở thiết bị hoặc tệp của nhân hệ điều hành có thể gây tác động"
private const val WIDE="Phạm vi đọc quá rộng"
private const val ODD="Có tham số app không biết chắc là chỉ đọc"
// Với các lệnh này, tệp tên "-x.csv" khớp với * mà thành tùy chọn thì cũng không ghi được gì.
private val calm=setOf("cat","head","tail","wc","ls","stat","grep","egrep","fgrep")
private fun shape(re:String):Kind{val r=Regex(re);return{w,_->if(w.glob)GLOB else if(r.matches(w.text))null else ODD}}
private val TEXT:Kind={w,_->if(w.glob)GLOB else null} // chữ chỉ để so hoặc in, lệnh không mở nó
private val NEEDLE:Kind={w,_->if(w.glob)GLOB else if(hush.containsMatchIn(w.text))HUSH else null}
private val NUM=shape("[+-]?[0-9]+")
private val NAME=shape("[A-Za-z0-9_][A-Za-z0-9@._:+-]*")
private val WORD=shape("[a-z0-9][a-z0-9,.-]*")
private val CHAR=shape("[^/~-]") // dấu ngăn cột
private val TIME=shape("[A-Za-z0-9][A-Za-z0-9 :.+-]*|-[0-9][A-Za-z0-9 ]*")
private val FORMAT=shape("[A-Za-z0-9 %{}.:,_|=-]+")
private val UNIT=shape("[A-Za-z0-9_*?][A-Za-z0-9@._:*?\\\\-]*")
private fun spread(w:Word,at:At)=if(w.glob&&(w.text[0]=='-'||w.text[0] in "*?"&&at.name !in calm||w.text.substringBeforeLast('/',"").any{it in "*?"}))GLOB else null
private fun spots(w:Word,at:At)=listOfNotNull(w.text,at.cwd?.takeIf{!w.text.startsWith("/")&&!w.text.startsWith("~")}?.let{"$it/${w.text}"})
private fun parts(p:String)=p.split('/').filter{it.isNotEmpty()&&it!="."}
// Chỉ nhìn tên, cỡ, quyền; không mở. Nên /dev hay thư mục khóa cũng được.
private val LOOK:Kind={w,at->spread(w,at)}
// Mở thư mục hoặc hệ tệp chứa nó, không đọc nội dung tệp.
private val PLACE:Kind={w,at->spread(w,at)?:if(spots(w,at).any{p->parts(p).any{it.lowercase() in devices||it==".."}})DEVICE else null}
// Mở và đọc nội dung. Dấu * chỉ nhận loại tệp ít khi chứa mật khẩu, vì không biết nó khớp với tệp nào.
private val plain=Regex("(?:.*/)?(?:[^/]*\\.(?:csv|tsv|log|md|rst)|(?:README|CHANGELOG|LICENSE)[^/]*)")
private val FILE:Kind={w,at->spread(w,at)?:spots(w,at).firstNotNullOfOrNull{p->val x=parts(p)
 when{
  hush.containsMatchIn(p)->HUSH
  ".." in x||p.startsWith("/")&&(x.isEmpty()||w.glob&&x[0].any{it in "*?"})->WIDE // ".." có thể là gốc
  x.any{it.lowercase() in devices}&&!facts.matches(p)->DEVICE
  w.glob&&!plain.matches(p)->GLOB
  else->null
 }}}
// Đọc đệ quy: chỉ trong nhật ký và thư mục ứng dụng ghi rõ tên. Chỗ khác, kể cả /etc, có thể chứa khóa ở tên bất kỳ.
private val zones=Regex("/(?:var/log|opt|srv|work)/[A-Za-z0-9_-][A-Za-z0-9_./-]*")
private val TREE:Kind={w,at->FILE(w,at)?:if(w.glob||spots(w,at).none{it.startsWith("/")}||spots(w,at).any{it.startsWith("/")&&!zones.matches(it)})WIDE else null}

// ── Cú pháp từng lệnh ──
private typealias Rule=(List<Word>,At)->String?
// flags: chữ cái không nhận giá trị. short: chữ cái BẮT BUỘC có giá trị, nên dính liền hay tách rời đều cùng nghĩa.
// solo: tùy chọn dài không nhận giá trị. long: tùy chọn dài có giá trị, chỉ nhận dạng --tên=giá trị. apart: tên trong long bắt buộc có giá trị nên được viết tách rời.
// Tùy chọn có giá trị tùy ý (date -I, diff --color, grep -C của macOS) thì không khai dạng tách rời: chữ sau có thể là thứ khác.
// ops: loại của các chữ còn lại, tối đa max; first: loại riêng của chữ đầu. digits: nhận -20.
// mixed: lệnh chỉ có trên Linux, luôn nhận tùy chọn sau chữ thường. macOS thì coi mọi thứ sau chữ thường đầu tiên là tệp.
private class Form(val flags:String="",val short:Map<Char,Kind> =emptyMap(),val solo:String="",val long:Map<String,Kind> =emptyMap(),val apart:String="",val ops:Kind=TEXT,val max:Int=0,val first:Kind?=null,val digits:Boolean=false,val mixed:Boolean=false):Rule{
 private val solos=solo.split(" ").toSet();private val aparts=apart.split(" ").toSet()
 // used: các tùy chọn đã gặp. left: các chữ còn lại.
 inner class Seen{val used=mutableSetOf<String>();val left=mutableListOf<Word>()}
 // Trả về lý do phải hỏi, hoặc null.
 fun parse(a:List<Word>,at:At,seen:Seen=Seen()):String?{
  var i=0
  fun next(k:Kind):String?=if(seen.left.isNotEmpty()&&!mixed)ODD else a.getOrNull(++i)?.let{k(it,at)}?:if(i<a.size)null else ODD
  while(i<a.size){
   val w=a[i];val t=w.text
   if(!t.startsWith("-")){seen.left.add(w);i++;continue}
   if(w.glob)return GLOB
   if(t.startsWith("--")){
    val n=t.drop(2).substringBefore('=');seen.used.add(n)
    if('=' in t)(long[n]?:return ODD)(Word(t.substringAfter('='),false),at)?.let{return it}
    else if(n.isEmpty()||n !in solos)next(long[n]?.takeIf{n in aparts}?:return ODD)?.let{return it}
   }else if(digits&&t.length>1&&t.drop(1).all{it in '0'..'9'}){}
   else{
    if(t.length<2)return ODD
    for(j in 1 until t.length){
     val c=t[j];seen.used.add("$c")
     if(c in flags)continue
     val k=short[c]?:return ODD
     (if(j+1<t.length)k(Word(t.substring(j+1),false),at) else next(k))?.let{return it};break
    }
   }
   i++
  }
  if(seen.left.size>max)return ODD
  return seen.left.withIndex().firstNotNullOfOrNull{(n,x)->(if(n==0&&first!=null)first else ops)(x,at)}
 }
 override fun invoke(a:List<Word>,at:At)=parse(a,at)
}
private const val MANY=Int.MAX_VALUE
// So từng chữ, không so chuỗi đã nối: `hostname ''` không phải là `hostname`, nó đặt tên máy thành rỗng.
private fun exact(vararg s:String):Rule{val ok=s.map{it.split(" ").filter{w->w.isNotEmpty()}};return{a,_->if(a.none{it.glob}&&a.map{it.text} in ok)null else ODD}}
private val none=Form()
// Lệnh con đứng đầu, mỗi lệnh con một cú pháp.
private fun verbs(vararg v:Pair<String,Form>):Rule{val m=v.flatMap{(n,f)->n.split(" ").map{it to f}}.toMap();return{a,at->val f=a.firstOrNull()?.let{m[it.text]};if(f==null)ODD else f(a.drop(1),at)}}

// --include chỉ nhận một đuôi tệp. Không khai -C, -R, -a, -P, -f.
private val EXT:Kind={w,_->if(w.glob)GLOB else if(!Regex("\\*\\.(?!env$)[A-Za-z0-9]{1,10}").matches(w.text))ODD else if(hush.containsMatchIn(w.text))HUSH else null}
private val grep=Form("EFivwxclLnHhoqsrI",mapOf('e' to NEEDLE,'m' to NUM,'A' to NUM,'B' to NUM),"color",mapOf("color" to WORD,"include" to EXT),ops={_,_->null},max=MANY) // mẫu và tệp được xét riêng ở dưới
private val grepRule:Rule={a,at->
 val s=grep.Seen()
 grep.parse(a,at,s)?:run{
  val files=if("e" in s.used)s.left else s.left.drop(1);val deep="r" in s.used
  if("e" !in s.used&&s.left.isEmpty())ODD
  else if("e" !in s.used&&NEEDLE(s.left[0],at)!=null)NEEDLE(s.left[0],at)
  // Thư mục ứng dụng hay có .env, nên phải nói rõ tìm trong loại tệp nào.
  else if(deep&&(files.isEmpty()||"include" !in s.used&&files.any{!it.text.startsWith("/var/log/")}))WIDE
  else files.firstNotNullOfOrNull{(if(deep)TREE else FILE)(it,at)}
 }
}
private val PROP:Kind={w,_->if(w.glob)GLOB else if(w.text.contains("env",true))HUSH else if(Regex("[A-Za-z,]+").matches(w.text))null else ODD}
private val units=Form("la",mapOf('t' to WORD,'n' to NUM,'p' to PROP),"no-pager all full failed",mapOf("type" to WORD,"state" to WORD,"lines" to NUM,"property" to PROP),"type state lines property",UNIT,MANY,mixed=true)
private val unitVerbs=setOf("status","show","is-active","is-enabled","is-failed","list-units","list-unit-files","list-timers","cat")
// Lệnh con là chữ đầu tiên không phải tùy chọn, dù đứng sau bao nhiêu tùy chọn.
private val unitRule:Rule={a,at->
 val s=units.Seen()
 units.parse(a,at,s)?:run{
  val verb=s.left.firstOrNull()?.text
  if(verb!=null&&verb !in unitVerbs)ODD
  // show không chọn thuộc tính thì in cả biến môi trường của dịch vụ.
  else if(verb=="show"&&"p" !in s.used&&"property" !in s.used)HUSH else null
 }
}
private val findAlone=setOf("-print","-o","-not")
private val findValue=mapOf("-name" to TEXT,"-iname" to TEXT,"-type" to shape("[fdl]"),"-maxdepth" to NUM,"-mindepth" to NUM,"-mtime" to NUM,"-mmin" to NUM,"-size" to shape("[+-]?[0-9]+[ckMG]?"))
private val findRule:Rule={a,at->
 var i=0;var bad:String?=null
 while(i<a.size&&!a[i].text.startsWith("-")&&bad==null)bad=LOOK(a[i++],at)
 while(i<a.size&&bad==null){val x=a[i++];if(x.glob)bad=GLOB else if(x.text !in findAlone){val k=findValue[x.text];bad=if(k==null||i>=a.size)ODD else k(a[i++],at)}}
 bad
}
private const val COLUMN="(?:pid|ppid|user|uid|etime|time|start|lstart|stat|state|tty|ni|pri|rss|vsz|pcpu|pmem|%cpu|%mem|comm|cmd|args|command)"
private val psForm=Form("Aef",mapOf('o' to shape("$COLUMN(?:,$COLUMN)*"),'p' to shape("[0-9]+(?:,[0-9]+)*")),long=mapOf("sort" to shape("[+-]?$COLUMN")),ops=shape("aux?w*|axw*"),max=1) // "e" của BSD in ra biến môi trường
private val awkPrint=Regex("\\{ ?print( ?\\$([0-9]+|NF)(, ?\\$([0-9]+|NF))*)? ?\\}")
private val awkRule:Rule={a,at->
 val apart=a.firstOrNull()?.text=="-F";val n=if(apart)2 else if(a.firstOrNull()?.text?.startsWith("-F")==true)1 else 0
 val by=if(n==0)null else if(apart)a.getOrNull(1) else Word(a[0].text.drop(2),a[0].glob)
 val code=a.getOrNull(n)
 if(n>0&&(by==null||CHAR(by,at)!=null)||code==null||code.glob||!awkPrint.matches(code.text))ODD
 else a.drop(n+1).firstNotNullOfOrNull{if(it.text.startsWith("-"))ODD else FILE(it,at)}
}
private val sedPrint=Regex("([0-9]+|\\$)(,([0-9]+|\\$))?p")
private const val JQ="(?:\\.[A-Za-z0-9_.\\[\\]]*|length|keys|type)"
private val jqPath=Regex("$JQ(?: ?\\| ?$JQ)*")

private val rules:Map<String,Rule> =buildMap{
 fun rule(names:String,r:Rule)=names.split(" ").forEach{put(it,r)}
 fun file(names:String,flags:String="",short:Map<Char,Kind> =emptyMap(),digits:Boolean=false)=rule(names,Form(flags,short,ops=FILE,max=MANY,digits=digits))
 // Đọc nội dung tệp.
 file("cat","nb");file("head tail",short=mapOf('n' to NUM,'c' to NUM),digits=true);file("wc","lwcm");file("zcat md5sum sha256sum");file("file","b")
 file("sort","nruh",mapOf('k' to shape("[0-9.,]+[nrh]*"),'t' to CHAR))
 file("cut",short=mapOf('c' to shape("[0-9,-]+"),'f' to shape("[0-9,-]+"),'d' to CHAR))
 rule("uniq",Form("cdu")) // chữ thứ hai là tệp ghi ra
 rule("column",Form("t"));rule("tr",Form("ds",ops=TEXT,max=2))
 rule("grep egrep fgrep",grepRule);rule("awk",awkRule)
 rule("sed"){a,at->if(a.size<2||a[0].text!="-n"||!sedPrint.matches(a[1].text))ODD else a.drop(2).firstNotNullOfOrNull{if(it.text.startsWith("-"))ODD else FILE(it,at)}}
 rule("jq",Form("rc",ops=FILE,max=MANY,first={w,_->if(w.glob)GLOB else if(jqPath.matches(w.text))null else ODD}))
 // Chỉ nhìn tên và thuộc tính.
 rule("ls",Form("1aAlhtrSRdi",ops=LOOK,max=MANY));rule("stat",Form(short=mapOf('c' to FORMAT),ops=LOOK,max=MANY))
 rule("du",Form("shc",mapOf('d' to NUM),long=mapOf("max-depth" to NUM),ops=PLACE,max=MANY));rule("df",Form("hTi",ops=PLACE,max=MANY))
 rule("readlink",Form("f",ops=LOOK,max=1));rule("realpath basename dirname",Form(ops=LOOK,max=1));rule("find",findRule);rule("tree",Form("ad",mapOf('L' to NUM),ops=LOOK,max=MANY))
 rule("which",Form(ops=NAME,max=MANY));rule("command"){a,at->if(a.size==2&&a[0].text=="-v")NAME(a[1],at) else ODD}
 rule("echo"){a,at->a.firstNotNullOfOrNull{TEXT(it,at)}}
 // Hệ điều hành.
 rule("pwd true whoami arch lsmod lscpu mount nvidia-smi nproc uptime who w findmnt vmstat lspci lsusb",none)
 rule("free",Form("hm"));rule("uname",Form("asrmn"));rule("id",Form(ops=NAME,max=1));rule("lsblk",Form("af"));rule("last",Form(short=mapOf('n' to NUM)))
 rule("lsb_release",exact("-a"));rule("hostname",exact("","-f","-I"));rule("hostnamectl timedatectl",exact("","status"));rule("dmesg",exact("","-T"));rule("crontab",exact("-l"))
 rule("date",Form("uR",ops=shape("\\+.*"),max=1)) // chữ không có + là đặt giờ
 rule("ps",psForm);rule("top",exact("-bn1","-b -n1","-b -n 1"));rule("pgrep",Form("fl",ops=NAME,max=1))
 rule("sysctl"){a,at->if(a.isEmpty())ODD else Form("n",ops=shape("[a-z0-9_]+(?:\\.[A-Za-z0-9_-]+)+"),max=MANY)(a,at)}
 rule("getent",Form(ops=NAME,max=2,first=shape("passwd|group|hosts")))
 // Mạng.
 rule("ss netstat",Form("tulnpa"));rule("arp",exact("-a","-n"))
 rule("ifconfig"){a,at->if(a.singleOrNull()?.text=="-a")null else Form(ops=shape("[a-z]+[0-9]+[a-z0-9]*|lo"),max=1)(a,at)}
 rule("ip"){a,_->if(a.none{it.glob||it.text.isEmpty()||' ' in it.text}&&Regex("(?:-(?:4|6|br) )*(?:a|addr|address|r|route|l|link|neigh)(?: show(?: (?:dev )?[a-z]+[0-9][A-Za-z0-9.]*| dev lo| lo)?)?").matches(a.joinToString(" "){it.text}))null else ODD}
 // Dịch vụ, nhật ký, gói.
 rule("systemctl",unitRule)
 rule("journalctl",Form("xekrb",mapOf('u' to UNIT,'n' to NUM,'p' to WORD,'o' to WORD,'S' to TIME,'U' to TIME),"no-pager list-boots disk-usage",
  mapOf("since" to TIME,"until" to TIME,"unit" to UNIT,"lines" to NUM,"output" to WORD,"priority" to WORD),"since until unit output priority",mixed=true))
 rule("docker",verbs("ps" to Form("aq",solo="all no-trunc",long=mapOf("format" to FORMAT,"filter" to FORMAT),apart="format filter",mixed=true),"images" to Form("aq",mixed=true),
  "logs" to Form("t",mapOf('n' to NUM),long=mapOf("tail" to NUM,"since" to TIME,"until" to TIME),apart="tail since until",ops=NAME,max=1,mixed=true),"version info" to none))
 rule("dpkg",verbs("-l" to Form(ops=UNIT,max=1),"-s -L" to Form(ops=NAME,max=1)));rule("rpm",verbs("-qa" to none,"-q -qi -ql" to Form(ops=NAME,max=1)))
 // Hỏi phiên bản. Chỉ nhận đúng một tham số này.
 rule("python python3",exact("--version","-V"));rule("node php",exact("--version","-v"));rule("gcc",exact("--version"));rule("nginx",exact("-v"));rule("java",exact("-version"))
}
// Để test kiểm rằng bảng khai riêng của nó không sót lệnh nào.
internal val known:Set<String> get()=rules.keys

// null: chỉ đọc.
private fun simple(all:List<Word>,cwd:String?):String?{
 if(all[0].glob)return "Tên lệnh không rõ"
 val name=all[0].text.replace(places,"")
 return (rules[name]?:return "App không biết chắc lệnh ${name.take(40)} chỉ đọc")(all.drop(1),At(name,cwd))
}
