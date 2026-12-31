import {realpathSync} from "node:fs";
import {homedir} from "node:os";
import {resolve} from "node:path";
// read không hỏi trước, nên không cho đọc bộ nhớ, môi trường và fd của tiến trình.
function hidden(path){
 const names=[String(path)];
 try{names.push(decodeURIComponent(names[0]))}catch{}
 return names.some(name=>{
  let p=resolve(name.trim().replace(/^@/,"").replace(/^file:\/\/[^/]*/i,"").replace(/^~(?=\/|$)/,homedir));
  const inside=()=>/^\/(proc|dev|sys)(\/|$)/.test(p);
  if(inside())return true;
  try{p=realpathSync(p)}catch{return false}
  return inside();
 });
}
export default function register(pi) {
 pi.on("tool_call",async (event,ctx)=>{
  if(event.toolName==="read")return hidden(event.input?.path??event.input?.file_path??"")?{block:true,reason:"Không được đọc /proc, /dev, /sys."}:undefined;
  if(event.toolName==="ssh")return; // app tự hỏi, có hiện server
  const label=event.toolName==="bash"?"Chạy lệnh":event.toolName==="write"?"Ghi tệp":"Sửa tệp";
  const detail=event.input?.command||JSON.stringify(event.input,null,2);
  if(!ctx.hasUI || !await ctx.ui.confirm(label,detail))
   return {block:true, reason:"Người dùng không cho phép. Dừng thao tác này."};
 });
 process.stderr.write("POCKET_GATE_READY\n");
}
