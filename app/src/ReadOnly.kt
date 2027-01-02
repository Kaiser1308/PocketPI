package vn.pocketpi.lab

// Phân loại một dòng lệnh shell cho lượt khảo sát. Kotlin thuần, không chạy gì.
// READ: app biết tên lệnh, biết từng tùy chọn, biết tùy chọn nào nhận giá trị và mọi chữ còn lại đúng loại đã khai.
// DENY: thấy rõ là sẽ thay đổi gì đó. ASK: còn lại. Không có lệnh nào được nhận tham số bất kỳ: thêm lệnh vào bảng thì phải khai
// từng tham số, và chỉ khai thứ vô hại trên cả Linux, BusyBox lẫn macOS.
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
private val NUM=shape("[+-]?[0-9]+[bkKmMG]?")
private val NAME=shape("[A-Za-z0-9_][A-Za-z0-9@._:+,%=-]*")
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
  x.size>1&&x.any{it.lowercase() in devices}&&!facts.matches(p)->DEVICE
  w.glob&&!plain.matches(p)->GLOB
  else->null
 }}}
// Đọc đệ quy: cần một thư mục cụ thể, không phải cả /etc, thư mục nhà hay chỗ đang đứng.
private val TREE:Kind={w,at->FILE(w,at)?:if(parts(w.text).isEmpty()||w.glob||spots(w,at).any{p->val x=parts(p);x[0].startsWith("~")&&x.size==1||p.startsWith("/")&&(x.size==1||x[0] in listOf("home","Users")&&x.size==2)})WIDE else null}

// ── Cú pháp từng lệnh ──
private typealias Rule=(List<Word>,At)->String?
// flags: chữ cái không nhận giá trị. short, long: tùy chọn nhận giá trị và loại của nó. solo: tùy chọn dài không nhận giá trị.
// maybe: giá trị có thể có hoặc không. ops: loại của các chữ còn lại, tối đa max; first: loại riêng của chữ đầu.
private class Form(val flags:String="",val short:Map<Char,Kind> =emptyMap(),val solo:String="",val long:Map<String,Kind> =emptyMap(),val ops:Kind=TEXT,val max:Int=0,val first:Kind?=null,val digits:Boolean=false,val maybe:Map<Char,Kind> =emptyMap()):Rule{
 private val solos=solo.split(" ").toSet()
 // used: các tùy chọn đã gặp. Trả về lý do phải hỏi, hoặc null và danh sách chữ còn lại.
 inner class Seen{val used=mutableMapOf<String,String>();val left=mutableListOf<Word>()}
 fun parse(a:List<Word>,at:At,seen:Seen=Seen()):String?{
  var i=0
  fun value(k:Kind,name:String,w:Word?):String?{val v=w?:a.getOrNull(++i)?:return ODD;seen.used[name]=v.text;return k(v,at)}
  while(i<a.size){
   val w=a[i];val t=w.text
   if(!t.startsWith("-")){seen.left.add(w);i++;continue}
   if(w.glob)return GLOB
   if(t.startsWith("--")){
    val n=t.drop(2).substringBefore('=')
    if('=' in t)value(long[n]?:return ODD,n,Word(t.substringAfter('='),false))?.let{return it}
    else if(n.isNotEmpty()&&n in solos)seen.used[n]="" else value(long[n]?:return ODD,n,null)?.let{return it}
   }else if(digits&&t.length>1&&t.drop(1).all{it in '0'..'9'}){}
   else{
    if(t.length<2)return ODD
    var j=1
    while(j<t.length){
     val c=t[j++];val rest=if(j<t.length)Word(t.substring(j),false) else null
     if(c in flags){seen.used["$c"]="";continue}
     val k=short[c]
     if(k!=null){value(k,"$c",rest)?.let{return it};break}
     val m=maybe[c]?:return ODD
     val v=rest?:a.getOrNull(i+1)?.takeIf{!it.text.startsWith("-")}?.also{i++}
     seen.used["$c"]=v?.text?:"";v?.let{m(it,at)}?.let{return it};break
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
private fun exact(vararg s:String):Rule={a,_->if(a.none{it.glob}&&a.joinToString(" "){it.text} in s)null else ODD}
private val none=Form()
// Lệnh con đứng đầu, mỗi lệnh con một cú pháp.
private fun verbs(vararg v:Pair<String,Form>):Rule{val m=v.flatMap{(n,f)->n.split(" ").map{it to f}}.toMap();return{a,at->val f=a.firstOrNull()?.let{m[it.text]};if(f==null)ODD else f(a.drop(1),at)}}

private val grep=Form("EFGPivwxclLnHhsoqrabI",mapOf('e' to NEEDLE,'m' to NUM,'A' to NUM,'B' to NUM,'C' to NUM),"color ignore-case line-number count",mapOf("color" to NAME,"include" to TEXT,"exclude" to TEXT,"exclude-dir" to TEXT),{_,_->null},MANY) // mẫu và tệp được xét riêng ở dưới
private val grepRule:Rule={a,at->
 val s=grep.Seen()
 grep.parse(a,at,s)?:run{
  val files=if("e" in s.used)s.left else s.left.drop(1);val deep="r" in s.used
  if("e" !in s.used&&s.left.isEmpty())ODD
  else if("e" !in s.used&&NEEDLE(s.left[0],at)!=null)NEEDLE(s.left[0],at)
  else if(deep&&files.isEmpty())WIDE
  else files.firstNotNullOfOrNull{(if(deep)TREE else FILE)(it,at)}
 }
}
private val PROP:Kind={w,at->if(w.text.contains("env",true))HUSH else NAME(w,at)}
private val units=Form("alq",mapOf('t' to NAME,'n' to NUM,'p' to PROP),"no-pager all full failed plain no-legend value user",mapOf("type" to NAME,"state" to NAME,"lines" to NUM,"property" to PROP),UNIT,MANY)
private val unitVerbs=setOf("status","show","is-active","is-enabled","is-failed","list-units","list-unit-files","list-timers","list-sockets","list-dependencies","cat","get-default")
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
private val findAlone="-print -print0 -ls -prune -not -o -a -empty -xdev -mount -readable -writable -executable".split(" ").toSet()
private val findValue=mapOf("-name" to TEXT,"-iname" to TEXT,"-path" to TEXT,"-ipath" to TEXT,"-regex" to TEXT,"-iregex" to TEXT,"-printf" to TEXT,"-type" to NAME,"-user" to NAME,"-group" to NAME,"-perm" to shape("[-/]?[0-7]+"),
 "-maxdepth" to NUM,"-mindepth" to NUM,"-mtime" to NUM,"-mmin" to NUM,"-size" to shape("[+-]?[0-9]+[bcwkMG]?"),"-newer" to LOOK)
private val findRule:Rule={a,at->
 var i=0;var bad:String?=null
 while(i<a.size&&a[i].text in listOf("-L","-H","-P"))i++
 while(i<a.size&&!a[i].text.startsWith("-")&&bad==null)bad=LOOK(a[i++],at)
 while(i<a.size&&bad==null){val x=a[i++];if(x.glob)bad=GLOB else if(x.text !in findAlone){val k=findValue[x.text];bad=if(k==null||i>=a.size)ODD else k(a[i++],at)}}
 bad
}
private val psForm=Form("AaefFljwTHLx",mapOf('o' to PROP,'p' to NAME,'u' to NAME,'C' to NAME,'t' to NAME,'U' to NAME),"no-headers forest",mapOf("sort" to shape("[-+]?[a-z%_,+-]+"),"pid" to NAME),shape("[auxfwlj]+|[0-9,]+"),2) // "e" của BSD in ra biến môi trường
private val awkPrint=Regex("\\{ ?print( ?\\$([0-9]+|NF)(, ?\\$([0-9]+|NF))*)? ?\\}")
private val awkRule:Rule={a,at->
 val n=when{a.firstOrNull()?.text=="-F"->2;a.firstOrNull()?.text?.startsWith("-F")==true->1;else->0}
 val code=a.getOrNull(n)
 if(a.take(n).any{it.glob}||n==2&&a[1].text.length>3||n==1&&a[0].text.length>5||code==null||code.glob||!awkPrint.matches(code.text))ODD
 else a.drop(n+1).firstNotNullOfOrNull{if(it.text.startsWith("-"))ODD else FILE(it,at)}
}
private val sedPrint=Regex("([0-9]+|\\$)(,([0-9]+|\\$))?p")
private val jqPath=Regex("[A-Za-z0-9_.\\[\\]|, ?:\"()-]+")

private val rules:Map<String,Rule> =buildMap{
 fun rule(names:String,r:Rule)=names.split(" ").forEach{put(it,r)}
 fun file(names:String,flags:String="",short:Map<Char,Kind> =emptyMap(),solo:String="",long:Map<String,Kind> =emptyMap(),digits:Boolean=false)=rule(names,Form(flags,short,solo,long,FILE,MANY,digits=digits))
 // Đọc nội dung tệp.
 file("cat","AbeEnstTuv");file("tac zcat cksum");file("nl",short=mapOf('b' to shape("[atn]"),'w' to NUM))
 file("head tail","qv",mapOf('n' to NUM,'c' to NUM),long=mapOf("lines" to NUM,"bytes" to NUM),digits=true)
 file("wc","lwcmL");file("md5sum sha1sum sha256sum sha512sum","bt")
 file("cut","s",mapOf('b' to shape("[0-9,-]+"),'c' to shape("[0-9,-]+"),'f' to shape("[0-9,-]+"),'d' to TEXT),"complement",mapOf("output-delimiter" to TEXT))
 file("paste","s",mapOf('d' to TEXT));file("fold","s",mapOf('w' to NUM));file("expand",short=mapOf('t' to NUM))
 file("sort","nrufhVbgdiMsz",mapOf('k' to shape("[0-9.,nrbfhVgdiM]+"),'t' to TEXT))
 rule("uniq",Form("cdui",mapOf('f' to NUM,'s' to NUM,'w' to NUM))) // chữ thứ hai là tệp ghi ra
 file("column","tx",mapOf('s' to TEXT));file("comm","123");file("cmp","sl");file("diff","qubBwiNay",mapOf('U' to NUM),"brief",mapOf("color" to NAME))
 file("od","cxbv",mapOf('A' to shape("[doxn]"),'t' to shape("[a-z0-9]+"),'N' to NUM,'j' to NUM));file("hexdump","Cvx",mapOf('n' to NUM,'s' to NUM));file("strings","a",mapOf('n' to NUM))
 file("file","bikL",solo="brief mime mime-type")
 rule("tr",Form("dscC",ops=TEXT,max=2));rule("seq",Form(ops=NUM,max=3))
 rule("grep egrep fgrep",grepRule);rule("awk gawk mawk",awkRule)
 rule("sed"){a,at->if(a.size<2||a[0].text!="-n"||!sedPrint.matches(a[1].text))ODD else a.drop(2).firstNotNullOfOrNull{if(it.text.startsWith("-"))ODD else FILE(it,at)}}
 rule("jq",Form("rceMCSsnaj",ops=FILE,max=MANY,first={w,_->if(w.glob)GLOB else if(jqPath.matches(w.text)&&!w.text.contains("env",true))null else ODD}))
 // Chỉ nhìn tên và thuộc tính.
 rule("ls",Form("1aAlhtrSRdFigGnopsuUcXkqLHmxCBb",solo="color full-time all human-readable group-directories-first",long=mapOf("color" to NAME,"time-style" to TEXT,"sort" to NAME),ops=LOOK,max=MANY))
 rule("stat",Form("Lx",mapOf('c' to TEXT),long=mapOf("format" to TEXT,"printf" to TEXT),ops=LOOK,max=MANY))
 rule("du",Form("shakcxmbS",mapOf('d' to NUM),"apparent-size human-readable summarize",mapOf("max-depth" to NUM,"exclude" to TEXT),PLACE,MANY))
 rule("df",Form("hHTaikPlm",mapOf('t' to NAME),ops=PLACE,max=MANY))
 rule("realpath readlink",Form("femn",ops=LOOK,max=MANY));rule("basename dirname",Form(ops=LOOK,max=2));rule("find",findRule)
 rule("tree",Form("adfhpsugiCD",mapOf('L' to NUM,'I' to TEXT,'P' to TEXT),ops=LOOK,max=MANY))
 rule("which",Form("a",ops=NAME,max=MANY));rule("command"){a,at->if(a.size==2&&a[0].text=="-v")NAME(a[1],at) else ODD}
 rule("pwd",Form("LP"));rule("true whoami arch lsmod lscpu iostat mount nvidia-smi",none);rule("echo"){a,at->a.firstNotNullOfOrNull{TEXT(it,at)}}
 // Hệ điều hành.
 rule("free",Form("hmgkbtw"));rule("uname",Form("asnrvmpio",solo="all"));rule("id",Form("ugnGr",ops=NAME,max=1));rule("groups",Form(ops=NAME,max=1));rule("nproc",Form(solo="all"));rule("uptime",Form("ps"))
 rule("lsblk",Form("afmplnJtdSbr",mapOf('o' to NAME),"json"));rule("who",Form("abHqru"));rule("w",Form("hsf"));rule("last",Form("aixFw",mapOf('n' to NUM),ops=NAME,max=1,digits=true))
 rule("pgrep",Form("flaxnovc",mapOf('u' to NAME),ops=TEXT,max=1));rule("pidof",Form("s",ops=NAME,max=MANY));rule("findmnt",Form("lDnr",mapOf('t' to NAME,'o' to NAME),ops=LOOK,max=1));rule("lsb_release",Form("acdirs"))
 rule("hostname",Form("fsiIdA"));rule("hostnamectl timedatectl",exact("","status"));rule("loginctl",exact("","list-sessions","list-users"))
 rule("date",Form("uR",solo="utc iso-8601",long=mapOf("date" to TEXT,"iso-8601" to NAME),maybe=mapOf('I' to NAME),ops=shape("\\+.*"),max=1)) // chữ không có + là đặt giờ
 rule("ps",psForm);rule("top"){a,at->Form("bcHi",mapOf('n' to NUM,'w' to NUM,'o' to NAME,'p' to NAME)).run{val s=Seen();parse(a,at,s)?:if("b" in s.used&&"n" in s.used)null else ODD}}
 rule("vmstat",Form(ops=NUM,max=2));rule("swapon",exact("--show"))
 rule("lspci",Form("knv"));rule("lsusb",Form("t"));rule("dmesg",Form("TkxuH",solo="ctime",long=mapOf("level" to NAME)))
 rule("sysctl"){a,at->if(a.isEmpty())ODD else Form("an",ops=shape("[A-Za-z0-9_./-]+"),max=MANY)(a,at)}
 rule("getent",Form(ops=NAME,max=2,first=shape("passwd|group|hosts|ahosts|services|protocols|networks")));rule("crontab",exact("-l"))
 // Mạng.
 rule("ss",Form("tulnpaeosimrxw46H"));rule("netstat",Form("tulnpaeosirxw46"));rule("arp",exact("","-a","-n","-an"));rule("route",exact("","-n"));rule("ifconfig",Form("a",ops=NAME,max=1))
 rule("lsof",Form("nPlt",mapOf('p' to NAME,'u' to NAME),maybe=mapOf('i' to shape("[A-Za-z0-9:@.,-]+"))))
 rule("ip"){a,at->
  val b=a.dropWhile{Regex("-([46scojd]|br|brief|stats|details|json|color)").matches(it.text)}
  if(b.isEmpty()||b[0].text !in listOf("a","addr","address","r","route","l","link","n","neigh","rule")||b.size>1&&b[1].text !in listOf("show","list","ls","get"))ODD
  else b.drop(2).firstNotNullOfOrNull{shape("[A-Za-z0-9][A-Za-z0-9.:/@_-]*")(it,at)}}
 // Dịch vụ, nhật ký, gói.
 rule("systemctl",unitRule)
 rule("journalctl",Form("xekrqab",mapOf('u' to UNIT,'p' to NAME,'o' to NAME,'S' to TEXT,'U' to TEXT,'t' to NAME,'g' to NEEDLE),"no-pager list-boots disk-usage utc reverse",
  mapOf("since" to TEXT,"until" to TEXT,"unit" to UNIT,"lines" to NUM,"output" to NAME,"priority" to NAME,"grep" to NEEDLE,"boot" to NUM,"identifier" to NAME),shape("_[A-Z_]+=[A-Za-z0-9@._-]+"),MANY,maybe=mapOf('n' to NUM)))
 rule("docker podman",verbs("ps" to Form("aqls",mapOf('n' to NUM,'f' to TEXT),"no-trunc all quiet latest size",mapOf("filter" to TEXT,"format" to TEXT,"last" to NUM)),
  "images" to Form("aq",mapOf('f' to TEXT),"no-trunc all quiet",mapOf("filter" to TEXT,"format" to TEXT),NAME,1),
  "logs" to Form("t",mapOf('n' to NUM),"timestamps",mapOf("tail" to NAME,"since" to TEXT,"until" to TEXT),NAME,1),"version info" to Form(long=mapOf("format" to TEXT))))
 rule("dpkg",verbs("-l --list -s --status -L --listfiles" to Form(ops=UNIT,max=MANY),"-S --search" to Form(ops=LOOK,max=MANY),"--print-architecture" to none))
 rule("rpm",verbs("-q -qi -ql -qR" to Form(ops=NAME,max=MANY),"-qa" to Form(ops=UNIT,max=MANY)))
 // Hỏi phiên bản. Chỉ nhận đúng một tham số này.
 rule("gcc g++ make cmake perl bash mysql psql sqlite3 redis-server mongod",exact("--version"));rule("python python3",exact("--version","-V"));rule("node ruby php",exact("--version","-v"))
 rule("nginx",exact("-v","-V"));rule("java",exact("-version","--version"));rule("go",exact("version"))
}

// null: chỉ đọc.
private fun simple(all:List<Word>,cwd:String?):String?{
 if(all[0].glob)return "Tên lệnh không rõ"
 val name=all[0].text.replace(places,"")
 return (rules[name]?:return "App không biết chắc lệnh ${name.take(40)} chỉ đọc")(all.drop(1),At(name,cwd))
}
