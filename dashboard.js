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
 const portraitFPS=30, maxPoses=60, maxPoseChars=900000;
 let faces=Object.create(null),offsets=null,revision=0;
 function setPortraits(images){
   if(!images&&!Object.keys(faces).length)return;
   faces=Object.create(null);
   offsets=null;
   if(images)for(const [slot,value] of Object.entries(images)){
     const frames=Array.isArray(value)?value:[value];
     if(!/^[0-7]$/.test(slot)||!frames.length||frames.length===2||frames.length>maxPoses)continue;
     if(frames.every(png=>typeof png==='string'&&png.length<=100000&&/^iVBORw0KGgo[A-Za-z0-9+/]*={0,2}$/.test(png))
        &&frames.reduce((sum,png)=>sum+png.length,0)<=maxPoseChars)faces[slot]=frames;
   }
   // Only a solo animation can have offsets, in quarter pixels. Keep
   // legacy strips and stills usable if this optional metadata is invalid.
   const values=Object.values(faces),q=images?.offsets;
   if(values.length===1&&values[0].length>1&&Array.isArray(q)&&q.length===values[0].length*2
      &&q.every(v=>Number.isInteger(v)&&Math.abs(v)<=6))offsets=q;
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
   const img=poses.map((png,i)=>{
     const x=offsets?.[2*i],y=offsets?.[2*i+1];
     const style=x||y?` style="position:relative;left:${100*x/512}%;top:${100*y/512}%"`:'';
     return `<img alt=""${style} src="data:image/png;base64,${png}">`;
   }).join('');
   const strip=n>1?`<span class="poseStrip" style="--poses:${n};--cycle:${n*1000/portraitFPS}ms">${img}</span>`:img;
   return `<span class="foePortrait ${kind}" aria-hidden="true">${strip}</span>`;
 }
 // Decode once on roster changes. Keep the first image visible while
 // preparing the rest, and never start a detached or broken strip.
 function preparePortrait(root){
   const strip=root.querySelector?.('.poseStrip');
   if(!strip)return;
   Promise.all(Array.from(strip.children,img=>img.decode?.())).then(()=>{
     if(strip.isConnected)strip.classList.add('ready');
   }).catch(()=>{}); // A failed decode leaves the still visible.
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
 return Object.freeze({create,conditions,portrait,portraitHTML,setPortraits,preparePortrait,portraitFPS,poseCount:m=>faces[m.modelSlot]?.length||0});
})();
