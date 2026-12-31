// View adapter for Companion snapshots. Hosts provide containers and presentation
// helpers. No emulator, device, storage or polling dependencies.
globalThis.MistDashboard=(()=>{
 'use strict';
 const affinity={Vahn:'flame',Noa:'wind',Gala:'storm'};
 // US battle actor status halfword. Leave unknown flags and AI control alone.
 const flags=[[4,'Stone'],[2,'Toxic'],[1,'Venom'],[0x38,'Rot'],[0x400,'Numb'],[0x800,'Sleep'],[0x1000,'Curse']];
 const conditions=m=>flags.filter(([bit])=>m.status&bit).map(([,label])=>label);
 const format=value=>Number(value).toLocaleString('en-US');
 const width=(n,d)=>d>0?Math.max(0,Math.min(100,n/d*100)):0;
 function vitals(m,show){
   const pct=m.pct??Math.round(width(m.hp,m.maxHp));
   const delta=show?m.delta||0:0;
   return {
     turn:m.turn||'',ailment:conditions(m).join(' · '),
     health:m.hp===0?'out':m.hp*4<=m.maxHp?'low':'ok',
     change:delta>0?'heal':delta<0?'damage':'none',
     delta:delta?(delta>0?'+':'−')+format(Math.abs(delta)):'',
     percent:m.hp===0?'KO':pct+'%',
     current:format(m.hp),maximum:format(m.maxHp),
     hp:width(m.hp,m.maxHp),
   };
 }
 function hero(m,battle,show){
   const xp=!battle&&m.nextExp>m.exp;
   return {...vitals(m,show),name:m.name||m.hero,level:'Lv '+m.level,mp:width(m.mp,m.maxMp),
     magic:format(m.mp),cap:format(m.maxMp),ap:m.ap==null?'':m.ap+' AP',power:width(m.ap||0,100),
     progress:xp?format(m.nextExp-m.exp)+' to next level':!battle&&m.level===99?'Max level':'',
     experience:xp&&m.levelExp!=null?width(m.exp-m.levelExp,m.nextExp-m.levelExp):null};
 }
 // Match verified species only. Slots and max HP can be shared by different foes.
 // Match the 2-frame capture stride on the US (60 Hz) game. The battle
 // recorder and HP updates keep their separate quarter-second cadence.
 const portraitFPS=30, maxPoses=90, maxPoseChars=900000;
 let faces=Object.create(null),calibration=null,revision=0;
 const validPNG=png=>typeof png==='string'&&png.length<=100000&&/^iVBORw0KGgo[A-Za-z0-9+/]*={0,2}$/.test(png);
 const validSpan=v=>Number.isFinite(v)&&v>=6&&v<=384&&Number.isInteger(v*256);
 function setPortraits(images){
   if(!images&&!Object.keys(faces).length)return;
   faces=Object.create(null);
   calibration=null;
   if(images)for(const [slot,value] of Object.entries(images)){
     const frames=Array.isArray(value)?value:[value];
     if(!/^[0-7]$/.test(slot)||!frames.length||frames.length===2||frames.length>maxPoses)continue;
     if(frames.every(validPNG)
        &&frames.reduce((sum,png)=>sum+png.length,0)<=maxPoseChars)faces[slot]=frames;
   }
   // Never reuse calibration across enemies, even when a slot is reused.
   const slots=Object.keys(faces),spans=images?.spans;
   if(spans!==undefined){
     const frames=faces[slots[0]];
     if(slots.length===1&&frames.length>1&&Array.isArray(spans)&&spans.length===frames.length
        &&spans.every(validSpan)){
       calibration={spans:spans.slice(),report:{state:'pending'}};
     }else{
       for(const slot of slots)faces[slot]=faces[slot].slice(0,1);
       calibration={report:{state:'failed'}};
     }
   }
   revision++;
 }
 function portrait(m){
   if(faces[m.modelSlot])return 'model';
   return /^Gimard$/i.test(m.name||'')?'gimard':'';
 }
 function portraitHTML(m){
   const kind=portrait(m);
   if(!kind)return '';
   const poses=faces[m.modelSlot]||[],n=poses.length;
   const img=poses.map(png=>`<img alt="" src="data:image/png;base64,${png}">`).join('');
   const strip=n>1?`<span class="poseStrip" style="--poses:${n};--cycle:${n*1000/portraitFPS}ms">${img}</span>`:img;
   return `<span class="foePortrait ${kind}" aria-hidden="true">${strip}</span>`;
 }
 // The core normalizes each 128px PNG to 119px across its longest side.
 // Undo that zoom before finding a single frame for the complete loop.
 const side=128,fit=side-9;
 function silhouette(data){
   let area=0,sx=0,sy=0,l=side,r=0,t=side,b=0;
   for(let y=0,i=3;y<side;y++)for(let x=0;x<side;x++,i+=4){
     const a=data[i];
     if(!a)continue;
     area+=a;sx+=a*x;sy+=a*y;
     l=Math.min(l,x);r=Math.max(r,x+1);t=Math.min(t,y);b=Math.max(b,y+1);
   }
   if(!area)throw Error('Empty portrait');
   return {x:sx/area+.5,y:sy/area+.5,l,r,t,b};
 }
 function framing(poses,spans){
   // Union relative to the alpha centroid, in projected game pixels.
   // Leave room on all four sides even at the most asymmetric pose.
   let l=0,r=0,t=0,b=0;
   poses.forEach((p,i)=>{
     const u=spans[i]/fit;
     l=Math.max(l,(p.x-p.l)*u);r=Math.max(r,(p.r-p.x)*u);
     t=Math.max(t,(p.y-p.t)*u);b=Math.max(b,(p.b-p.y)*u);
   });
   const zoom=fit/Math.max(l+r,t+b,...spans);
   const x=(side+(l-r)*zoom)/2,y=(side+(t-b)*zoom)/2;
   const transforms=poses.map((p,i)=>{
     const k=zoom*spans[i]/fit;
     return {k,dx:x-p.x*k,dy:y-p.y*k};
   });
   return {zoom,transforms};
 }
 function summarize(jumps){
   // Hundredths of a tile pixel. Index zero is the last-to-first transition.
   return {mean:Math.round(100*jumps.reduce((a,b)=>a+b,0)/jumps.length),
     peak:Math.round(100*Math.max(...jumps)),join:Math.round(100*jumps[0])};
 }
 function movement(poses){
   return summarize(poses.map((p,i)=>{
     const prev=poses[(i+poses.length-1)%poses.length];
     return Math.hypot(p.x-prev.x,p.y-prev.y);
   }));
 }
 // The saved loop, live recorder and pose check use the same silhouette
 // distance. Pack 32 alpha tests per word so unchanged pixels cost no search.
 const outline=(()=>{
   const area=side*side,empty=2*area;
   const column=new Uint16Array(area),sites=new Uint8Array(side),starts=new Float64Array(side);
   function mask(){return {bits:new Uint32Array(area/32),field:null}}
   function read(data,m){
     m.ready=false;
     m.budget=area;
     let any=0;
     for(let w=0,i=3;w<m.bits.length;w++){
       let word=0;
       for(let bit=0;bit<32;bit++,i+=4)word|=(data[i]>>>7)<<bit;
       m.bits[w]=word;
       any|=word;
     }
     if(!any)throw Error('Empty outline');
   }
   // Most consecutive poses differ by a few pixels. Visit neighbors in
   // distance order so the first hit is exact. The radius limits work,
   // never the reported shift. A distant point or a busy mask switches to
   // a full distance field once, reused until this mask holds another pose.
   const offsets=[],radius=12;
   for(let dy=-radius;dy<=radius;dy++)for(let dx=-radius;dx<=radius;dx++){
     const d=dx*dx+dy*dy;
     if(d&&d<=radius*radius)offsets.push({d,dx,delta:dy*side+dx});
   }
   offsets.sort((a,b)=>a.d-b.d);
   function nearest(m,i){
     if(!m.ready){
       const x=i%side,limit=Math.min(m.budget,offsets.length);
       for(let k=0;k<limit;k++){
         const {d,dx,delta}=offsets[k],j=i+delta;
         if(x+dx>=0&&x+dx<side&&j>=0&&j<area&&(m.bits[j>>>5]&(1<<(j&31)))){
           m.budget-=k+1;
           return d;
         }
       }
       complete(m);
     }
     return m.field[i];
   }
   // Exact squared distance to the nearest pixel with at least half opacity.
   // First find vertical distances. Then take the lower envelope of the
   // parabolas (x-site)^2 + verticalSquared[site] across each row.
   function complete(m){
     const out=m.field??=new Uint16Array(area);
     for(let x=0;x<side;x++){
       let nearest=-2*side;
       for(let i=x,y=0;i<area;i+=side,y++){
         if(m.bits[i>>>5]&(1<<(i&31)))nearest=y;
         column[i]=nearest<0?empty:(y-nearest)**2;
       }
       nearest=3*side;
       for(let i=area-side+x,y=side-1;i>=0;i-=side,y--){
         if(!column[i])nearest=y;
         if(nearest<side)column[i]=Math.min(column[i],(nearest-y)**2);
       }
     }
     for(let row=0;row<area;row+=side){
       let last=-1;
       for(let x=0;x<side;x++){
         if(column[row+x]===empty)continue;
         let start=-Infinity;
         while(last>=0){
           const q=sites[last];
           start=(column[row+x]+x*x-column[row+q]-q*q)/(2*(x-q));
           if(start>starts[last])break;
           last--;
         }
         sites[++last]=x;starts[last]=start;
       }
       if(last<0)throw Error('Empty outline');
       for(let x=0,k=0;x<side;x++){
         while(k<last&&starts[k+1]<=x)k++;
         const q=sites[k];
         out[row+x]=column[row+q]+(x-q)**2;
       }
     }
     m.ready=true;
   }
   function shift(left,right){
     // Each differing bit needs a lookup in the mask missing that pixel.
     // This covers both directions, including newly exposed holes.
     let peak=0;
     for(let w=0;w<left.bits.length;w++){
       let changed=left.bits[w]^right.bits[w];
       while(changed){
         const bit=changed&-changed;
         const i=w*32+31-Math.clz32(bit);
         peak=Math.max(peak,nearest((left.bits[w]&bit)?right:left,i));
         changed^=bit;
       }
     }
     return Math.sqrt(peak);
   }
   return {mask,read,shift};
 })();
 function edgeProbe(continuous=false){
   const {mask,read,shift}=outline;
   const first=mask(),a=mask(),b=mask();
   let prev=null;
   const jumps=[0];
   return {
     add(data){
       const next=!prev?first:prev===a?b:a;
       read(data,next);
       const step=prev?shift(prev,next):null;
       if(!continuous&&prev)jumps.push(step);
       prev=next;
       return step;
     },
     finish(){
       jumps[0]=shift(prev,first);
       return summarize(jumps);
     }
   };
 }
 function tile(){
   const c=document.createElement('canvas');
   c.width=c.height=side;
   return c;
 }
 // A live frame sits over the still or saved strip. Both views use the same
 // stabilized tile. The strip can finish decoding underneath without taking
 // the portrait away from the current Begin / Run shot.
 let feed=null;
 const liveStep=1000/portraitFPS,liveLead=2*liveStep,liveLimit=9,liveTimeout=400;
 // Only the battle recorder measures the final, centered output. The
 // three-pose check below reads the incoming tiles before fitting them.
 let measuring=false,traceSerial=0;
 function recordMotion(enabled){
   measuring=!!enabled;
   if(!measuring&&feed){feed.probe=null;feed.motion=null;feed.trace=null}
 }
 function markLive(){
   // Use the draw clock here, before going through the emulator worker.
   if(measuring&&feed?.trace)feed.trace.tap=Math.round(performance.now());
 }
 function measureLive(f,ctx){
   if(!measuring)return;
   try{
     f.probe??=edgeProbe(true);
     const delta=f.probe.add(ctx.getImageData(0,0,side,side).data);
     const m=f.motion??={pairs:0,total:0,peak:0,last:0,over6:0};
     if(delta==null)return;
     m.pairs++;
     m.total+=delta;
     m.last=Math.round(100*delta);
     m.peak=Math.max(m.peak,m.last);
     if(m.last>600)m.over6++;
     return m.last;
   }catch{
     // A failed optional readback must not count as a lost draw.
     f.probe=null;
   }
 }
 function liveStats(mark=false){
   if(!feed)return;
   const m=feed.motion;
   const motion=m?{pairs:m.pairs,mean:m.pairs?Math.round(100*m.total/m.pairs):0,
     peak:m.peak,last:m.last,over6:m.over6}:undefined;
   const stats={...feed.stats,timing:{...feed.timing,ms:Math.round(feed.timing.ms)},motion,guard:{...feed.guard}};
   if(measuring&&feed.trace){
     const {stream,rows,tap}=feed.trace;
     stats.trace={stream,now:Math.round(performance.now()),rows:rows.slice()};
     if(mark&&tap!=null){stats.trace.tap=tap;delete feed.trace.tap}
   }
   return stats;
 }
 function dropLive(f,reason,n=1){
   f.previous=null;
   f.stats.dropped+=n;
   f.timing[reason]+=n;
 }
 function countDraw(f,item,started){
   const now=performance.now(),t=f.timing;
   let gap=null;
   if(f.lastDraw!=null){
     const elapsed=Math.max(0,now-f.lastDraw);
     gap=Math.round(elapsed);
     t.intervals++;t.ms+=elapsed;
     t.maxGapMs=Math.max(t.maxGapMs,gap);
     if(gap>50)t.over50++;
     if(gap>100)t.over100++;
   }
   f.lastDraw=now;
   f.stats.drawn++;
   if(measuring){
     // About 400 ms at 30 Hz. Adjacent samples overlap to cover irregular
     // callbacks. Draw IDs let the offline checker remove duplicates.
     const trace=f.trace??={stream:++traceSerial,rows:[]};
     if(trace.rows.length===12)trace.rows.shift();
     trace.rows.push([f.stats.drawn,item.tick??null,Math.round(now),trace.rows.length?gap:null,
       item.raw??null,item.output??null,item.flags|(f.waiting?2:0),f.queue.length,
       Math.max(0,Math.round((now-started)*10))]);
   }
 }
 function stopLive(){
   if(!feed?.enabled)return;
   feed.enabled=false;
   flushLive(feed);
 }
 function flushLive(f,timedOut=false){
   if(timedOut)f.timing.timeouts++;
   f.expires=0;
   clearTimeout(f.timer);
   if(f.raf)cancelAnimationFrame(f.raf);
   f.raf=f.next=0;
   f.extent=0;
   f.probe=null;
   f.trace=null;
   f.waiting=false;
   // Do not report time spent paused or replaying the loop as a slow draw.
   f.lastDraw=f.lastFrame=null;
   dropLive(f,'cleared',f.queue.length);
   f.queue.length=0;
   f.visible=false;
   document.querySelectorAll('.liveNow').forEach(el=>{
     el.classList.remove('liveNow');
     el.querySelector('.livePose')?.remove();
   });
 }
 function streamState(id,enabled,actor,slot){
   if(!Number.isSafeInteger(id)||id<=0||!Number.isInteger(actor)||actor<=0||
      !Number.isInteger(slot)||slot<0||slot>7){stopLive();feed=null;return}
   if(feed?.id!==id||feed.actor!==actor||feed.slot!==slot){
     stopLive();
     feed={id,actor,slot,enabled:false,queue:[],next:0,extent:0,lastDraw:null,expires:0,
       stats:{received:0,drawn:0,dropped:0},
       guard:{suspects:0,held:0,unconfirmed:0,scaleJumps:0,reframes:0,peakScale:0,peakFrame:0},
       timing:{intervals:0,ms:0,maxGapMs:0,over50:0,over100:0,
         late:0,overflow:0,decode:0,cleared:0,timeouts:0,starved:0}};
   }
   if(enabled)feed.enabled=true;else stopLive();
 }
 function mountLive(root){
   if(!feed?.visible)return false;
   const el=root?.querySelector?.('.foePortrait.model');
   if(!el)return false;
   let canvas=el.querySelector('.livePose');
   if(!canvas){
     canvas=tile();canvas.className='livePose';
     el.append(canvas);el.classList.add('liveNow');
   }
   const ctx=canvas.getContext('2d');
   ctx.clearRect(0,0,side,side);
   ctx.drawImage(feed.output,0,0);
   return true;
 }
 // Scan at most once per pose. A lookahead uses only the already decoded
 // queue head. Keep three reusable masks, never a history of PNGs.
 function inspectPose(f,item,reserved){
   if(item.pose)return item.pose;
   const {image,span,tick}=item;
   if(!image||image.naturalWidth!==side||image.naturalHeight!==side)return null;
   f.scan??=tile().getContext('2d',{willReadFrequently:true});
   f.scan.clearRect(0,0,side,side);
   f.scan.drawImage(image,0,0);
   const data=f.scan.getImageData(0,0,side,side).data;
   const p=silhouette(data);
   const radius=Math.max(p.x-p.l,p.r-p.x,p.y-p.t,p.b-p.y);
   let mask=null;
   if(tick!=null){
     f.maps??=Array.from({length:3},outline.mask);
     const free=f.maps.find(m=>m!==f.previous?.mask&&m!==reserved);
     try{outline.read(data,free);mask=free}catch{} // translucent-only tile
   }
   return item.pose={x:p.x,y:p.y,tick,span,mask,extent:Math.max(span,2*radius*span/fit)};
 }
 function checkPose(f,b,stats){
   const a=f.previous;
   // The native sampler runs once per two emulated frames. Never infer
   // a reversal from missing, late, unnumbered or unrelated samples.
   if(!a||a.tick==null||b.tick!==a.tick+2)return false;
   const scale=Math.abs(b.span-a.span)/a.span;
   const jump=a.mask&&b.mask?outline.shift(a.mask,b.mask):0;
   if(measuring&&a.mask&&b.mask)b.raw=Math.round(jump*100);
   const growth=b.extent>=1.10*f.extent;
   stats.peakScale=Math.max(stats.peakScale,Math.round(scale*1000));
   if(scale>=.15)stats.scaleJumps++;
   if(jump<12&&scale<.15&&!growth)return false;
   stats.suspects++;
   const next=f.queue[0];
   let c=null;
   if(next?.ready&&next.tick===b.tick+2){
     try{c=inspectPose(f,next,b.mask)}catch{} // handle a bad decode on its own tick
   }
   if(!a.mask||!b.mask||!c?.mask){stats.unconfirmed++;return false}
   // Both neighbors must agree, and B must stand apart from both in the
   // same way. A sustained turn, a growing wing or a new zoom goes through.
   if(Math.abs(a.span-c.span)>.05*a.span||Math.abs(a.extent-c.extent)>.06*a.extent||
      outline.shift(a.mask,c.mask)>5)return false;
   return (jump>=12&&outline.shift(b.mask,c.mask)>=12)||
          (scale>=.15&&Math.abs(b.span-c.span)>=.15*c.span)||
          (growth&&b.extent>=1.10*c.extent);
 }
 function paintLive(f,item){
   const p=inspectPose(f,item);
   if(!p)return false;
   // Commit counters only when the card actually accepted the draw.
   const stats={...f.guard},hold=checkPose(f,p,stats);
   let ctx;
   if(hold){
     // Repaint the trusted tile at B's scheduled time. C keeps its normal
     // slot. A rejected outlier must never shrink the rest of the shot.
     ctx=f.output.getContext('2d');
   }else{
     const extent=Math.max(f.extent,p.extent);
     const k=p.span/extent;
     f.output??=tile();
     ctx=f.output.getContext('2d',{willReadFrequently:measuring});
     ctx.clearRect(0,0,side,side);
     ctx.drawImage(item.image,side/2-p.x*k,side/2-p.y*k,side*k,side*k);
     if(f.extent>0){
       const expansion=(extent-f.extent)/f.extent;
       stats.peakFrame=Math.max(stats.peakFrame,Math.round(expansion*1000));
       if(expansion>=.10)stats.reframes++;
     }
   }
   f.visible=true;
   const shown=mountLive(document.getElementById('opponents'));
   if(document.getElementById('modal')?.open)mountLive(document.getElementById('unitStats'));
   if(shown){
     f.previous=hold?null:p;
     if(hold)stats.held++;
     else f.extent=Math.max(f.extent,p.extent);
     if(measuring){
       item.flags=(hold?1:0)|(stats.suspects>f.guard.suspects?4:0);
       item.raw=p.raw;
       item.output=measureLive(f,ctx);
     }
     f.guard=stats;
   }
   return shown;
 }
 // The console's actual frame rate and the WebView clock drift apart.
 // Keep two frames in reserve to absorb a short capture or decode gap.
 // Ignore up to ~one 120 Hz refresh of delivery jitter. Restore the lead
 // gradually when input drifts or a capture is missed.
 function paceLive(f,now){
   if(!f.next||f.queue.length>3)return;
   const due=f.next+f.queue.length*liveStep;
   const error=now+liveLead-due;
   if(Math.abs(error)>8)f.next+=Math.max(-2,Math.min(4,(error-Math.sign(error)*8)*.15));
 }
 function tickLive(now){
   const f=feed;
   if(!f?.enabled)return;
   f.raf=0;
   if(document.hidden){stopLive();return}
   if(f.expires&&performance.now()>=f.expires){flushLive(f,true);return}
   if(!f.next)f.next=now+(f.queue.length>3?0:liveLead);
   // A small phase difference shouldn't cost an entire refresh when a
   // full pose interval has already elapsed. Preserve the startup lead.
   const onBeat=f.lastFrame!=null&&now-f.lastFrame>=liveStep-1;
   if(now+1>=f.next&&!f.queue[0]?.ready)f.waiting=true;
   if(f.queue[0]?.ready&&now+(onBeat?6:1)>=f.next){
     // Give a missed refresh room to recover. Only shed poses with more
     // than one batch in reserve and at least 1.5 steps of real backlog.
     while(f.queue.length>3&&f.queue[1].ready&&now>=f.next+liveStep*1.5){
       f.queue.shift();dropLive(f,'late');f.next+=liveStep;
     }
     // Carry at most ~half a step of lateness into the next deadline.
     f.next=Math.max(f.next,now-16);
     f.lastFrame=now;
     let painted=false;
     const item=f.queue.shift(),started=measuring?performance.now():0;
     try{painted=paintLive(f,item)}catch{}
     if(painted){
       if(f.waiting)f.timing.starved++;
       countDraw(f,item,started);
     }
     else dropLive(f,'decode');
     f.waiting=false;
     f.next+=liveStep;
   }
   if(f.queue.length)f.raf=requestAnimationFrame(tickLive);
 }
 function acceptLive(packet){
   const f=feed,frames=packet?.frames,spans=packet?.spans,ticks=packet?.ticks;
   if(!f?.enabled||packet?.id!==f.id||packet.actor!==f.actor||packet.slot!==f.slot||
      !Array.isArray(frames)||!frames.length||frames.length>3||!Array.isArray(spans)||
      spans.length!==frames.length||!spans.every(validSpan)||!frames.every(validPNG))return;
   if(ticks!==undefined&&(!Array.isArray(ticks)||ticks.length!==frames.length||
      !ticks.every((t,i)=>Number.isSafeInteger(t)&&t>=0&&(!i||t>ticks[i-1]))))return;
   // A blocked UI thread can receive the next packet before its overdue
   // timeout runs. Never play stale poses or span the interruption in timing.
   const now=performance.now();
   if(f.expires&&now>=f.expires)flushLive(f,true);
   clearTimeout(f.timer);
   f.expires=now+liveTimeout;
   f.timer=setTimeout(()=>{if(feed===f&&f.enabled)flushLive(f,true)},liveTimeout);
   // We suspend animation callbacks on an empty queue. The next arrival
   // tells us whether the deadline expired while no pose was available.
   if(!f.queue.length&&f.next&&now>f.next+1)f.waiting=true;
   paceLive(f,now);
   f.stats.received+=frames.length;
   // Reserve slots in arrival order. Decoders can complete out of order.
   for(let i=0;i<frames.length;i++){
     if(f.queue.length>=liveLimit){f.queue.shift();dropLive(f,'overflow');f.next=0}
     const item={span:spans[i],tick:ticks?.[i],ready:false,image:new Image()};
     f.queue.push(item);
     item.image.src='data:image/png;base64,'+frames[i];
     item.image.decode().then(()=>item.ready=true,()=>{item.image=null;item.ready=true});
   }
   if(!f.raf)f.raf=requestAnimationFrame(tickLive);
 }
 async function calibrate(batch,images){
   await Promise.all(images.map(img=>img.decode()));
   const scan=tile().getContext('2d',{willReadFrequently:true});
   const before=[],after=[],tiles=[],rawEdges=edgeProbe(),lockedEdges=edgeProbe();
   for(let i=0;i<images.length;i++){
     if(i%6===0)await new Promise(requestAnimationFrame);
     if(batch!==calibration)return;
     const img=images[i];
     if(img.naturalWidth!==side||img.naturalHeight!==side)throw Error('Unexpected portrait size');
     scan.clearRect(0,0,side,side);
     scan.drawImage(img,0,0);
     const data=scan.getImageData(0,0,side,side).data;
     before.push(silhouette(data));rawEdges.add(data);
   }
   const {zoom,transforms}=framing(before,batch.spans);
   for(let i=0;i<images.length;i++){
     if(i%6===0)await new Promise(requestAnimationFrame);
     if(batch!==calibration)return;
     const c=tile(),ctx=c.getContext('2d',{willReadFrequently:true});
     const {k,dx,dy}=transforms[i];
     ctx.setTransform(k,0,0,k,dx,dy);
     ctx.drawImage(images[i],0,0);
     // Measure actual raster output, including resampling and rounding.
     const data=ctx.getImageData(0,0,side,side).data;
     const p=silhouette(data);
     lockedEdges.add(data);
     if(!p.l||!p.t||p.r===side||p.b===side)throw Error('Clipped portrait');
     after.push(p);tiles.push(c);
   }
   batch.report={state:'locked',steps:images.length,scaleMilli:Math.round(zoom*1000),
     before:movement(before),after:movement(after),
     edges:{before:rawEdges.finish(),after:lockedEdges.finish()}};
   return tiles;
 }
 // Cards and the expanded view share one calibration. Never start a broken
 // or superseded strip. The original first image stays visible until ready.
 async function preparePortrait(root){
   mountLive(root);
   const strip=root.querySelector?.('.poseStrip'),batch=calibration;
   if(!strip)return;
   const images=Array.from(strip.children);
   try{
     if(batch){
       if(!batch.work)batch.work=calibrate(batch,images);
       const tiles=await batch.work;
       if(!tiles||batch!==calibration||!strip.isConnected)return;
       strip.replaceChildren(...tiles.map(source=>{
         if(!source.isConnected)return source;
         const copy=tile();
         copy.getContext('2d').drawImage(source,0,0);
         return copy;
       }));
     }else await Promise.all(images.map(img=>img.decode?.()));
     if(strip.isConnected)strip.classList.add('ready');
   }catch{
     if(batch&&batch.report.state==='pending')batch.report={state:'failed'};
   }
 }
 function foe(m,i,show){
   return {...vitals(m,show),name:m.name||'Foe '+(i+1)};
 }
 function create(team,group,icon,esc){
   // Only replace nodes when the roster or enemy list changes. Value updates
   // preserve focus, gestures and the previous width for meter transitions.
   const meter=(key,v)=>`<span class="rail ${key}" aria-hidden="true" ${v[key]==null?'hidden':''}><i data-fill="${key}" style="width:${v[key]||0}%"></i></span>`;
   const label=(key,v)=>`<span data-read="${key}">${esc(v[key])}</span>`;
   const ailment=v=>`<span class="ailment" ${v.ailment?'':'hidden'}>${label('ailment',v)}</span>`;
   const change=v=>`<b class="netHP">${label('delta',v)}</b>`;
   const hp=v=>`<span class="reading"><b>HP</b>${change(v)}<strong>${label('current',v)}<small> / ${label('maximum',v)}</small></strong></span>${meter('hp',v)}`;
   function partyCard(m,v){
     const element=affinity[m.hero];
     return `<article class="fighter ${element}" data-health="${v.health}" data-change="${v.change}" data-turn="${esc(v.turn)}">
       <button class="identity" data-inspect="${esc(m.hero)}"><i class="face" aria-hidden="true"></i>
         <span class="level">${icon(element)}${label('level',v)}</span>
         <strong>${label('name',v)}</strong>
       </button>
       <div class="meters">
         <div class="life">${hp(v)}</div>
         <div class="mana"><div class="reading"><b>MP</b><strong>${label('magic',v)}<small> / ${label('cap',v)}</small></strong></div>${meter('mp',v)}</div>
       </div>
       <div class="xp" ${v.progress?'':'hidden'}><div class="reading"><b>EXP</b>${label('progress',v)}</div>${meter('experience',v)}</div>
       ${ailment(v)}
       <button class="artsLink" data-arts-for="${esc(m.hero)}" aria-label="${esc(m.hero)} Arts">
         ${icon('swords')} Arts <b>${label('ap',v)}</b><i class="point"></i>${meter('power',v)}
       </button></article>`;
   }
   function enemy(m,v,i){
     const image=portrait(m);
     return `<button class="foe" data-portrait="${image}" data-inspect="${i}" data-health="${v.health}" data-change="${v.change}" data-turn="${esc(v.turn)}">
       ${portraitHTML(m)}
       <span class="foeHead">${image?'':icon('beast')}<strong>${label('name',v)}</strong><b>${label('percent',v)}</b></span>
       ${hp(v)}${ailment(v)}</button>`;
   }
   function drawRow(root,markup){
     let key=null;
     return (shape,rows,values)=>{
       if(shape!==key||root.children.length!==rows.length){
         key=shape;
         root.dataset.count=String(rows.length);
         root.innerHTML=rows.map((m,i)=>markup(m,values[i],i)).join('');
         if(root===group)preparePortrait(root);
         return;
       }
       values.forEach((v,i)=>{
         const node=root.children[i];
         for(const k of ['health','change','turn'])if(node.dataset[k]!==v[k])node.dataset[k]=v[k];
         for(const el of node.querySelectorAll('[data-read]')){
           const text=v[el.dataset.read];
           if(el.textContent!==text)el.textContent=text;
         }
         for(const el of node.querySelectorAll('[data-fill]')){
           const n=v[el.dataset.fill],size=(n||0)+'%';
           if(el.style.width!==size)el.style.width=size;
           el.parentNode.hidden=n==null;
         }
         node.querySelector('.ailment').hidden=!v.ailment;
         const xp=node.querySelector('.xp');
         if(xp)xp.hidden=!v.progress;
       });
     };
   }
   const teamRow=drawRow(team,partyCard),enemyRow=drawRow(group,enemy);
   let lastTeam='',lastGroup='';
   return (data,showChanges)=>{
     const party=data?.party||[],enemies=data?.battle?data.enemies:[];
     const a=JSON.stringify([party,!!data?.battle,showChanges]),b=JSON.stringify([enemies,showChanges,revision]);
     if(a!==lastTeam){
       teamRow(party.map(m=>m.hero).join('/'),party,party.map(m=>hero(m,data.battle,showChanges)));
       lastTeam=a;
     }
     if(b!==lastGroup){
       enemyRow(enemies.length?JSON.stringify([revision,enemies.map(m=>[m.actorId,m.modelSlot,portrait(m)])]):'',enemies,enemies.map((m,i)=>foe(m,i,showChanges)));
       group.hidden=!enemies.length;
       lastGroup=b;
     }
   };
 }
 if(typeof module!=='undefined')module.exports={framing,movement,silhouette,edgeProbe};
 return Object.freeze({streamState,stopLive,liveStats,acceptLive,recordMotion,markLive,create,conditions,portrait,portraitHTML,setPortraits,preparePortrait,portraitFPS,portraitLock:()=>calibration?.report,poseCount:m=>faces[m.modelSlot]?.length||0});
})();
