export default function register(pi) {
 pi.on("tool_call",async (event,ctx)=>{
  if(event.toolName==="read")return;
  const label=event.toolName==="bash"?"Chạy lệnh":event.toolName==="write"?"Ghi tệp":"Sửa tệp";
  const detail=event.input?.command||JSON.stringify(event.input,null,2);
  if(!ctx.hasUI || !await ctx.ui.confirm(label,detail))
   return {block:true, reason:"Người dùng không cho phép. Dừng thao tác này."};
 });
 process.stderr.write("POCKET_GATE_READY\n");
}
