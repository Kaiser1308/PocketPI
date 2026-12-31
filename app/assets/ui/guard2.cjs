// Nhận API key một lần qua fd 3. Gán lúc chạy nên key không có trong /proc/self/environ.
const keyVar=process.env.POCKET_KEY_VAR;
if(keyVar){
 delete process.env.POCKET_KEY_VAR;
 const fs=require('node:fs');
 process.env[keyVar]=fs.readFileSync(3,'utf8').trim();
 fs.closeSync(3);
}
// Không chuyển key cho tiến trình con.
const cp=require('node:child_process');
const spawn=cp.ChildProcess.prototype.spawn;
cp.ChildProcess.prototype.spawn=function(o){
 if(o.envPairs)o.envPairs=o.envPairs.filter(v=>!v.startsWith("DEEPSEEK_API_KEY=")&&!v.startsWith("POCKET_KEY="));
 return spawn.call(this,o);
};
