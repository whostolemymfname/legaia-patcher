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
 // Input strings are at most 9 arrows. Build only continuations made from
 // complete Arts. A shared direction costs bar space once, even when it
 // belongs to several moves. The AP budget still covers every activation.
 const goals=['power','value','learn','longest'];
 const points=(input,costs)=>{
   let total=0;
   for(const d of input)total+=costs[d];
   return total;
 };
 // Estimated strike counts when the current fighter's power records are
 // unavailable. Regular and Hyper entries use learned IDs, including Noa's
 // unused slots. Counts vary by target and by animation.
 // https://shrines.rpgclassics.com/psx/legaia/arts.shtml
 const hits={
   Vahn:[10,4,3,2,2,2,2,2,2,2,1,1,1,1,1],
   Noa:[14,8,0,0,4,4,5,3,1,2,2,2,2,1,1,1,1],
   Gala:[10,4,3,2,3,3,3,2,2,1,1,1,1,1,1]
 };
 // Art power slots relative to 0x1B. The last regular Art is replaced
 // by a Super finisher. A Miracle has its own complete attack sequence.
 // https://andrewaltimit.github.io/legend-of-legaia-re/formats/art-data.html
 const finishers={
   Vahn:{UDUUUDU:[16,16,16],DRUDLLD:[17],LRLLDRU:[18],DRUDUDL:[19],UDRLLDUUL:[20,21]},
   Noa:{DDDUUUDU:[19,19,19],UULDRDR:[20],RRLRRLUUU:[21],RRUUDUDLR:[22],UDUUUDD:[23]},
   Gala:{UDDULRL:[16,16,16],DULUUDD:[17],LRDULUU:[18],DULUULDD:[19],LRLULLRUL:[20]}
 };
 const miracles={Vahn:[7,13,8,12,5,15],Noa:[15,11,12,16,9,17,18],Gala:[11,8,12,5,13,15]};
 function rating(powers,ids,estimate){
   let total=0;
   for(const id of ids){
     const v=powers?.[id];
     if(!valid(v,112)||!v)return 18*estimate;
     total+=v;
   }
   return total;
 }
 // Match from right to left. An ordinary Art consumes its last arrow,
 // leaving its leading arrows available for overlaps. A Hyper consumes
 // its whole run. Re-read the actual string rather than assuming that
 // joining two move names guarantees those two moves will trigger.
 function match(input,menu){
   const found=[];
   let limit=input.length;
   for(let i=limit-3;i>=0;i--){
     for(const art of menu[input[i]]){
       const end=i+art.combo.length;
       if(end>limit||!input.startsWith(art.combo,i))continue;
       found.push({art,start:i,end});
       limit=art.kind==='regular'?end-1:i;
       break;
     }
   }
   return found.reverse();
 }
 function chains(m,book,stars=[],goal='power'){
   const {prefix,slots,boosted,note}=plan(m,book,stars);
   const choices=[];
   const result=msg=>({prefix,slots,boosted,choices,note:msg});
   if(slots==null||!slots)return result(note);
   const {hero,costs,ap,gauge,artPower,blocked=''}=m;
   if(!Object.prototype.hasOwnProperty.call(hits,hero)||!Array.isArray(book[hero]))return result('Waiting for a fighter.');
   if(m.turn==='command'&&m.entry&&m.entry!==prefix)return result('Waiting for the attack input.');
   const spent=points(prefix,costs);
   if(spent>gauge||[...prefix].some(d=>blocked.includes(d))||
      (prefix&&m.remaining!=null&&(!valid(m.remaining,288)||spent+m.remaining!==gauge)))
     return result('Waiting for the attack bar to refresh.');
   if(goal==='learn'&&!Array.isArray(m.learned))return result('Waiting for the learned Arts list.');
   const menu={L:[],R:[],U:[],D:[]},supers=[],joins=new Map();
   let hyper=0;
   for(const [name,combo,cost,kind,id] of book[hero]){
     if(kind==='hyper'&&!(m.hyper&(1<<hyper++)))continue;
     if(kind==='miracle'&&!m.miracle)continue;
     if([...combo].some(d=>blocked.includes(d))||points(combo,costs)>gauge)continue;
     if(kind==='super'){
       supers.push({name,combo});
       continue;
     }
     const ids=kind==='miracle'?miracles[hero]:hero==='Noa'&&id===1?[1,2,3]:[id];
     const art={name,combo,kind,id,price:apCost(cost,kind,m.halfAP),known:learned(m,id),
       favorite:stars.includes(hero+':'+combo),power:rating(artPower,ids,hits[hero][id])};
     menu[combo[0]].push(art);
     // Index every proper prefix. This also finds continuations from
     // a partially entered move or a manually entered opening swing.
     for(let i=0;i<combo.length;i++){
       const head=combo.slice(0,i),tail=combo.slice(i);
       if(!joins.has(head))joins.set(head,[]);
       joins.get(head).push([tail,points(tail,costs)]);
     }
   }
   for(const list of Object.values(menu))list.sort((a,b)=>a.id-b.id);
   const inputs=new Map([[prefix,spent]]);
   let cheapest=Infinity;
   for(const [input,used] of inputs){
     for(let i=0;i<=input.length;i++){
       const edges=joins.get(input.slice(i));
       if(!edges)continue;
       for(const [tail,n] of edges)if(used+n<=gauge)inputs.set(input+tail,used+n);
     }
     if(input.length<3)continue;
     const path=match(input,menu);
     if(!path.length||path[path.length-1].end!==input.length)continue;
     let price=0,covered=0,shared=0,starred=0,power=0,swings=input.length;
     const fresh=new Set();
     for(const {art,start,end} of path){
       if(start>Math.max(prefix.length,covered))break;
       shared+=Math.max(0,covered-start);
       covered=end;
       price+=art.price;
       starred+=Number(art.favorite);
       if(art.known===false)fresh.add(art.name);
       power+=art.power;
       if(art.kind==='miracle')swings=4;
       else swings-=art.kind==='regular'?1:art.combo.length;
     }
     if(covered!==input.length)continue;
     cheapest=Math.min(cheapest,price);
     if(price>ap||goal==='learn'&&!fresh.size)continue;
     const last=path[path.length-1].art;
     const special=supers.find(s=>input.endsWith(s.combo));
     let finisher='';
     if(special){
       const parts=path.filter(p=>p.start>=input.length-special.combo.length);
       if(parts.length>=2&&parts.every(p=>p.art.kind==='regular'&&p.art.known)){
         finisher=special.name;
         const ids=finishers[hero][special.combo];
         power+=rating(artPower,ids,ids.length)-last.power;
       }
     }
     // Estimate ordinary swings separately, once per input not replaced
     // by an Art. Do not infer damage in HP from a power multiplier.
     power+=18*swings;
     choices.push({combo:input,price,used,shared,power,starred,finisher,
       moves:path.map(p=>p.art.name),fresh:[...fresh]});
   }
   if(!choices.length){
     if(cheapest>ap&&Number.isFinite(cheapest))return result('Need '+(cheapest-ap)+' more AP. Try Spirit.');
     if(goal==='learn'&&Number.isFinite(cheapest))return result('No new Art fits this turn. Try Spirit or another goal.');
     if(prefix)return result('No Art finishes this input. Clear a direction in the game.');
     return result(note||'Try Spirit to extend the attack bar.');
   }
   choices.sort((a,b)=>{
     const length=b.moves.length-a.moves.length;
     const score=goal==='value'?b.power*a.price-a.power*b.price||a.price-b.price:
       goal==='learn'?b.fresh.length-a.fresh.length||a.price-b.price||a.combo.length-b.combo.length:
       goal==='longest'?length||b.combo.length-a.combo.length:b.power-a.power;
     return score||b.power-a.power||length||b.starred-a.starred||a.price-b.price||a.used-b.used||
       (a.combo<b.combo?-1:a.combo>b.combo?1:0);
   });
   return result('');
 }
 return Object.freeze({fighter,plan,learned,chains,goals:Object.freeze(goals)});
})();
if(typeof module!=='undefined'&&module.exports)module.exports=globalThis.MistCombat;
