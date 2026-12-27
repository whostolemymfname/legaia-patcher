// Local field guide, shared across saves. Persist only names and aggregate
// observations. Actor addresses, roster names and model pixels stay out.
globalThis.MistBestiary=(()=>{
 'use strict';
 const limit=512, maximum=999999999;
 const count=n=>Number.isSafeInteger(n)&&n>0&&n<=maximum;
 function nameOf(value){
   if(typeof value!=='string'||value.length>48||/[\x00-\x1f<>]/.test(value))return '';
   const name=value.trim().replace(/\s+/g,' ');
   return !name||/^(Foe\s*\d+|\?+)$/i.test(name)?'':name;
 }
 function create(serialized){
   let lastWin=null;
   const rows=new Map();
   try{
     const decoded=JSON.parse(serialized||'[]');
     if(Array.isArray(decoded))for(const r of decoded.slice(0,limit)){
       const name=nameOf(r?.name);
       if(name&&count(r.low)&&count(r.high)&&r.high>=r.low&&count(r.seen)&&
          (r.wins===0||count(r.wins))&&r.wins<=r.seen)
         rows.set(name.toLowerCase(),{name,low:r.low,high:r.high,seen:r.seen,wins:r.wins});
     }
   }catch{}
   function observe({seen,victory}){
     let changed=false;
     for(const foe of seen){
       const name=nameOf(foe.name),hp=foe.maxHp,key=name.toLowerCase();
       if(!name||!count(hp))continue;
       if(!rows.has(key)){
         if(rows.size>=limit)continue;
         rows.set(key,{name,low:hp,high:hp,seen:0,wins:0});
       }
       const r=rows.get(key);
       r.low=Math.min(r.low,hp);
       r.high=Math.max(r.high,hp);
       r.seen=Math.min(r.seen+1,maximum);
       changed=true;
     }
     // Count a won encounter once per species, even for a duplicate formation.
     if(victory&&lastWin!==victory.id){
       lastWin=victory.id;
       for(const key of new Set(victory.foes.map(n=>nameOf(n).toLowerCase()))){
         const r=rows.get(key);
         if(r){r.wins=Math.min(r.seen,r.wins+1);changed=true}
       }
     }
     return changed;
   }
   return Object.freeze({observe,serialize:()=>JSON.stringify([...rows.values()]),
     list:()=>[...rows.values()].map(r=>({...r})).sort((a,b)=>a.name.localeCompare(b.name)),
     lookup:name=>rows.get(nameOf(name).toLowerCase())});
 }
 return Object.freeze({create});
})();
if(typeof module!=='undefined'&&module.exports)module.exports=globalThis.MistBestiary;
