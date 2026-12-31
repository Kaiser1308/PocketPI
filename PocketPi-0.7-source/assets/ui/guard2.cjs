const cp=require('node:child_process');
const spawn=cp.ChildProcess.prototype.spawn;
cp.ChildProcess.prototype.spawn=function(o){
 if(o.envPairs)o.envPairs=o.envPairs.filter(v=>!v.startsWith("DEEPSEEK_API_KEY=")&&!v.startsWith("POCKET_KEY="));
 return spawn.call(this,o);
};
