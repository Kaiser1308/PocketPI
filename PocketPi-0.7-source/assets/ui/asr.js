// PocketPi's local TinyASR adapter. No network or storage in the worker.
function recognitionWorker(){
 let language="vi"
 let x,model,weights,vad,bytes,position,pcm
 const alloc=n=>{const ptr=x.tinyasr_alloc(n);if(!ptr)throw Error('Thiếu bộ nhớ');return {ptr,n}}
 const view=b=>new Uint8Array(x.memory.buffer,b.ptr,b.n)
 const free=b=>x.tinyasr_dealloc(b.ptr,b.n)
 function read(p){
  let m=new Uint8Array(x.memory.buffer),to=p
  while(to<m.length&&m[to]!==0)to++
  return new TextDecoder().decode(m.subarray(p,to))
 }
 function load(){
  const error=alloc(512);view(error).fill(0)
  model=x.tinyasr_load(weights.ptr,weights.n,vad.ptr,vad.n,error.ptr,error.n)
  if(!model)throw Error(read(error.ptr)||'Lỗi model tiếng Việt')
  free(error);free(weights);free(vad)
 }
 function transcribe(){
  const lang=alloc(3);view(lang).set(language==="vi"?[118,105,0]:[101,110,0])
  const err=alloc(512);view(err).fill(0)
  const file=x.tinyasr_file_new(model,lang.ptr,4,err.ptr,512)
  if(!file)throw Error(read(err.ptr)||'Không mở được bộ nhận giọng nói')
  const audio=new Int16Array(pcm.buffer),block=alloc(320000)
  const words=[]
  function drain(){
   let p
   while((p=x.tinyasr_file_next(file))!==0)for(let w of JSON.parse(read(p)))words.push((w.join?'':' ')+w.text)
  }
  for(let pos=0;pos<audio.length;pos+=80000){
   const len=Math.min(80000,audio.length-pos)
   const segment=new Float32Array(x.memory.buffer,block.ptr,len)
   for(let j=0;j<len;j++)segment[j]=audio[pos+j]/32768
   x.tinyasr_file_push(file,block.ptr,len);drain()
  }
  x.tinyasr_file_finish(file);drain()
  x.tinyasr_file_free(file);free(err);free(lang);free(block);pcm.fill(0)
  postMessage({text:words.join('').trim()})
 }
 self.onmessage=({data:d})=>{
  try{
   if(d.init){language=d.language||"vi";
    bytes=new Uint8Array(d.sizes[0]);position=0
    postMessage({get:0});return
   }
   if(d.pcm){pcm=new Uint8Array(d.pcm);position=0;postMessage({get:3});return}
   const to=[bytes,weights,vad,pcm][d.index]
   const target=d.index===1||d.index===2?view(to):to
   let raw=atob(d.chunk)
   if(!raw.length)throw Error('Không đọc được dữ liệu TinyASR')
   for(let i=0;i<raw.length;i++)target[position+i]=raw.charCodeAt(i)
   position+=raw.length
   if(position<target.length){postMessage({get:d.index});return}
   position=0
   if(d.index===0){
    x=new WebAssembly.Instance(new WebAssembly.Module(bytes),{env:{now:()=>performance.now()/1000}}).exports
    bytes=null;weights=alloc(d.sizes[1]);vad=alloc(d.sizes[2]);postMessage({get:1})
   }else if(d.index===1)postMessage({get:2})
   else if(d.index===2){load();postMessage({ready:true})}
   else transcribe()
  }catch(e){postMessage({error:e.message})}
 }
}
