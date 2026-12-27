// Portable per-encounter history. Feed parsed readings, including null transitions.
// No clocks, persistence or UI callbacks here. The host owns the bestiary.
globalThis.MistLedger=(()=>{
 'use strict';
 const valid=n=>Number.isSafeInteger(n)&&n>=0;
 const living=m=>m.hp>0&&!(m.status&4);
 const health=m=>m&&valid(m.hp)&&valid(m.maxHp)&&m.maxHp>0&&m.hp<=m.maxHp;
 const unique=(rows,key)=>new Set(rows.map(m=>m[key])).size===rows.length;
 const stats=f=>({dealt:f.dealt,taken:f.taken,seconds:Math.round(f.duration/1000)});

 // These are HP losses observed between polls, not animation hit totals. Healing
 // never cancels earlier damage and a killing blow cannot remove more than HP left.
 function damage(unit,m){
   const loss=unit.maxHp===m.maxHp?Math.max(0,unit.hp-m.hp):0;
   unit.hp=m.hp;
   unit.maxHp=m.maxHp;
   return loss;
 }
 function arts(unit,m,f,events){
   const ids=m.learned;
   if(!Array.isArray(ids)||ids.length>15||new Set(ids).size!==ids.length||
      !ids.every(i=>valid(i)&&(m.hero==='Noa'?i<=16&&i!==2&&i!==3:i<=14)))return;
   // A missing list is unknown. First valid list sets the baseline and later
   // temporary omissions must not announce the same Art again.
   if(!unit.known){unit.known=new Set(ids);return}
   for(const id of ids){
     if(unit.known.has(id))continue;
     unit.known.add(id);
     events.push({hero:m.hero,id});
     f.learned.push({hero:m.hero,id});
   }
 }
 function tick(f,r,now){
   // The US clock is in sixtieths. It advances at the actual emulated rate,
   // including fast-forward. The supplied wall clock is only a fallback.
   if(valid(r.frames)&&valid(f.frames))f.elapsed+=(r.frames-f.frames)*1000/60;
   else if(!r.paused&&!f.paused&&Number.isFinite(now)&&Number.isFinite(f.now))f.elapsed+=now-f.now;
   f.frames=r.frames;f.now=now;f.paused=r.paused;
   if(!f.ko)f.duration=f.elapsed;
 }
 function encounter(f,r,now,field,learned,seen){
   for(const m of r.party){
     const hero=m.hero;
     if(!f.team.has(hero)){
       const old=field.get(hero);
       f.team.set(hero,{hero,from:m.level,level:m.level,exp:null,
         base:valid(m.exp)?m.exp:old&&old.level===m.level?old.exp:null});
     }
     const unit=f.team.get(hero);
     if(!valid(unit.base)&&valid(m.exp))unit.base=m.exp;
     f.taken+=damage(unit,m);
     arts(unit,m,f,learned);
   }
   for(const [i,m] of r.enemies.entries()){
     const key=m.actorId??'slot'+i;
     if(!f.foes.has(key))f.foes.set(key,{});
     const enemy=f.foes.get(key);
     f.dealt+=damage(enemy,m);
     const name=typeof m.name==='string'?m.name.trim():'';
     if(!enemy.name&&name&&!/^(?:Foe\s*\d+|\?+)$/i.test(name)){
       enemy.name=name;
       seen.push({name,maxHp:m.maxHp});
     }
   }
   f.survivors=r.party.some(living);
   const active=r.enemies.some(living);
   if(active)f.ko=false; // second wave or revived enemy
   tick(f,r,now);
   if(!active)f.ko=f.survivors;
 }
 // Reward writes can trail the first result packet by several seconds. Resolve
 // unchanged totals to zero only once the field returns. Never count later loot.
 function gain(before,after,previous,field){
   if(!valid(before)||!valid(after)||after<before)return previous;
   if(after===before)return previous??(field?0:null);
   return after-before;
 }
 function finish(f,r,learned){
   const field=!r.result;
   f.gold=gain(f.baseGold,r.gold,f.gold,field);
   for(const m of r.party){
     const unit=f.team.get(m.hero);
     if(!unit)continue;
     unit.exp=gain(unit.base,m.exp,unit.exp,field);
     if(valid(m.level)&&m.level>=unit.from&&m.level<=99)unit.level=m.level;
     arts(unit,m,f,learned);
   }
   const heroes=Array.from(f.team.values(),({hero,level,from,exp})=>({hero,level,from,exp}));
   // Escaping also ends battle. Without a sampled KO, only confirmed EXP
   // during the result phase can establish a win (e.g. skipped frames at 10x).
   if(!f.survivors||(!f.ko&&!(r.result&&heroes.some(h=>h.exp>0))))return null;
   f.ko=true;
   return {id:f.id,foes:Array.from(f.foes.values(),e=>e.name).filter(Boolean),
     ...stats(f),exp:heroes.find(h=>h.exp!=null)?.exp??null,gold:f.gold,heroes,
     learned:f.learned.map(a=>({...a}))};
 }
 function create(){
   let serial=0,fight=null,victory=null,frames=null,lastTime=null;
   const field=new Map();
   function reset(){
     fight=victory=frames=lastTime=null;
     field.clear();
   }
   function update(r,now){
     const learned=[],seen=[];
     const state=(live=null)=>({live,victory,learned,seen});
     if(!Array.isArray(r?.party)||!r.party.length||!r.party.every(m=>m?.hero)||
        !unique(r.party,'hero'))return state();
     if((valid(frames)&&valid(r.frames)&&r.frames<frames)||
        (Number.isFinite(lastTime)&&Number.isFinite(now)&&now<lastTime))reset();
     if(valid(r.frames))frames=r.frames;
     lastTime=now;
     if(r.battle&&!r.result){
       if(!r.party.every(health)||!Array.isArray(r.enemies)||!r.enemies.length||
          !r.enemies.every(health)||!unique(r.enemies.filter(e=>e.actorId!=null),'actorId'))return state();
       if(!fight||fight.ended){
         victory=null;
         fight={id:++serial,team:new Map(),foes:new Map(),baseGold:r.gold,gold:null,
           learned:[],dealt:0,taken:0,elapsed:0};
       }
       encounter(fight,r,now,field,learned,seen);
       return state(stats(fight));
     }
     if(!r.result&&r.battle!==false)return state();
     if(fight){
       fight.ended=true;
       victory=finish(fight,r,learned);
     }
     if(!r.result){
       fight=null;
       field.clear();
       for(const m of r.party)field.set(m.hero,{exp:m.exp,level:m.level});
     }
     return state();
   }
   return Object.freeze({update,reset});
 }
 return Object.freeze({create});
})();
if(typeof module!=='undefined'&&module.exports)module.exports=globalThis.MistLedger;
