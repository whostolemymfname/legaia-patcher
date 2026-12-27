// Turn planning is separate from Android, the full Arts library and the frame tracker.
// Inputs are SCUS-94254 snapshot fields. No emulator control or game writes.
globalThis.MistCombat=(()=>{
 'use strict';
 const letters='LRUD';
 const valid=(v,cap)=>Number.isInteger(v)&&v>=0&&v<=cap;
 const able=m=>m.hp>0&&!(m.status&(0x04|0x800));
 const knownCost=n=>n===30||n===42||n===54;

 function fighter(data,previous){
   if(!data?.battle||!data.enemies.some(m=>m.hp>0&&!(m.status&4)))return null;
   const team=data.party.filter(able);
   return team.find(m=>m.turn==='command')||team.find(m=>m.turn==='action')||
     team.find(m=>m.hero===previous)||team[0]||null;
 }
 function learned(m,id){
   return Number.isInteger(id)&&Array.isArray(m?.learned)?m.learned.includes(id):null;
 }
 function apCost(cost,kind,discount){
   // The Mettle Gem halves the per-input multiplier before multiplication.
   return !discount?cost:kind==='miracle'?45:cost/2;
 }
 function plan(m,book,stars=[]){
   const moves=[];
   const result={moves,boosted:false,slots:null,prefix:'',note:''};
   const stop=note=>({...result,note});
   if(!m||!able(m))return stop('No fighter can attack.');
   const {gauge,baseGauge,costs,ap,hero,blocked=''}=m;
   if(!valid(ap,100))return stop('Waiting for AP.');
   if(!valid(gauge,288)||!costs||![...letters].every(d=>knownCost(costs[d])))
     return stop('Waiting for the attack bar. Choose Attack to check this turn.');
   result.boosted=valid(baseGauge,288)&&baseGauge>0&&gauge>baseGauge;
   const directions=[...letters].filter(d=>!blocked.includes(d));
   result.slots=directions.length?Math.floor(gauge/Math.min(...directions.map(d=>costs[d]))):0;
   if(!directions.length)return stop('All four directions are blocked.');
   const prefix=m.turn==='command'&&typeof m.entry==='string'&&/^[LRUD]{0,9}$/.test(m.entry)?m.entry:'';
   result.prefix=prefix;
   let hyperIndex=0,inRange=0,minAP=Infinity;
   for(const [name,combo,cost,kind,id] of book[hero]||[]){
     if(kind==='hyper'&&!(m.hyper&(1<<hyperIndex++)))continue;
     if(kind==='miracle'&&!m.miracle)continue;
     if(!combo.startsWith(prefix)||[...combo].some(d=>blocked.includes(d)))continue;
     const points=[...combo].reduce((total,d)=>total+costs[d],0);
     if(points>gauge)continue;
     if(prefix&&valid(m.remaining,288)&&
       [...combo.slice(prefix.length)].reduce((total,d)=>total+costs[d],0)>m.remaining)continue;
     inRange++;
     const price=apCost(cost,kind,m.halfAP);
     minAP=Math.min(minAP,price);
     if(price<=ap)moves.push({name,combo,price,kind,learned:learned(m,id),favorite:stars.includes(hero+':'+combo)});
   }
   if(!moves.length){
     if(inRange)return stop(`Need ${minAP-ap} more AP. Try Spirit next turn.`);
     if(prefix)return stop('No single Art fits this start. Clear your input in the game to try again.');
     if(blocked)return stop('No Arts fit the available directions.');
     return stop('The attack bar is too short. Try Spirit to extend it.');
   }
   moves.sort((a,b)=>Number(b.favorite)-Number(a.favorite)||a.price-b.price);
   return result;
 }
 return Object.freeze({fighter,plan,learned});
})();
if(typeof module!=='undefined'&&module.exports)module.exports=globalThis.MistCombat;
