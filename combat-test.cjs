'use strict';
const assert=require('node:assert/strict');
const {fighter,plan}=require('./combat.js');
require('./guide-data.js');
require('./dashboard.js');
const costs={L:30,R:30,U:30,D:30};
const v={hero:'Vahn',hp:100,gauge:90,baseGauge:90,ap:18,costs};
const noa={...v,hero:'Noa'},gala={...v,hero:'Gala'};
const fight={battle:true,enemies:[{hp:80}],party:[v,noa,gala]};
assert.equal(fighter(fight).hero,'Vahn');
assert.equal(fighter(fight,'Gala').hero,'Gala');
noa.turn='command';
assert.equal(fighter(fight,'Gala').hero,'Noa');
noa.hp=0;
assert.equal(fighter(fight,'Noa').hero,'Vahn');
assert.equal(fighter({...fight,battle:false}),null);
assert.equal(fighter({...fight,enemies:[{hp:0}]}),null);
const result=(p={},stars=[])=>plan({...v,...p},Arts,stars);
const names=p=>result(p).moves.map(m=>m.name);
assert.equal(names({}).length,5);
assert.deepEqual(names({gauge:89}),[]);
assert.match(result({ap:17}).note,/1 more AP/);
assert.deepEqual(names({status:4}),[]);
assert.deepEqual(names({costs:null}),[]);
assert.deepEqual(names({hero:'Gala',blocked:'L'}),['Ironhead']);
assert.deepEqual(names({hero:'Noa',costs:{...costs,R:54}}),['Lizard Tail','Acrobatic Blitz']);
assert.deepEqual(names({costs:{...costs,L:42}}),['Charging Scorch','Somersault']);
assert.equal(result({ap:9,halfAP:true}).moves[0].price,9);
assert.equal(result({gauge:134,ap:24}).boosted,true);
assert.equal(result({gauge:134,ap:24}).slots,4);
assert.equal(result({gauge:134,ap:24},['Vahn:UUDD']).moves[0].name,'Hurricane');
assert.deepEqual(names({entry:'LR',remaining:30,turn:'command'}),['Hyper Elbow']);
assert.deepEqual(names({entry:'LR',remaining:29,turn:'command'}),[]);
assert.equal(names({entry:'LR',remaining:29,turn:'action'}).length,5);
assert(!names({ap:100}).includes('Tornado Flame'));
assert(names({ap:30,hyper:1}).includes('Tornado Flame'));
assert(!names({ap:30,hyper:2}).includes('Tornado Flame'));
assert(!names({ap:100,gauge:288}).includes("Vahn's Craze"));
assert(names({ap:45,gauge:288,halfAP:true,miracle:true}).includes("Vahn's Craze"));
// A selectable move and a learned move answer different questions.
assert.equal(result({}).moves[0].learned,null);
assert.equal(result({learned:[]}).moves[0].learned,false);
assert.deepEqual(names({learned:[14],ap:17}),[]);
assert.equal(result({learned:[14]}).moves[0].learned,true);
assert.equal(result({hero:'Noa',learned:[14]}).moves[0].learned,false);
assert.equal(result({hero:'Noa',learned:[16]}).moves[0].learned,true);
for (const hero of Object.keys(Arts)) {
 const all={hero,ap:100,hyper:7,miracle:true,gauge:288};
 assert.equal(names(all).length,20);
 const ids=Arts[hero].map(a=>a[4]).filter(id=>id!=null);
 const expected=Array.from({length:15},(_,i)=>hero==='Noa'&&i<13?16-i:14-i);
 assert.deepEqual(ids,expected);
 const unlocked=result({...all,learned:ids}).moves;
 assert.equal(unlocked.filter(m=>m.learned).length,15);
 for (const m of unlocked)assert.equal(m.learned,m.kind==='super'?null:true);
 for (const id of ids){
   const known=result({...all,learned:[id]}).moves.filter(m=>m.learned);
   assert.deepEqual(known.map(m=>m.name),[Arts[hero].find(a=>a[4]===id)[0]]);
 }
 for (const m of result(all).moves) {
   assert(!names({...all,ap:m.price-1}).includes(m.name));
   assert(!names({...all,gauge:30*m.combo.length-1}).includes(m.name));
   assert(!names({...all,blocked:m.combo[0]}).includes(m.name));
 }
}
const {setPortraits,portrait,portraitHTML}=MistDashboard;
const foe={name:'Gimard',modelSlot:0};
assert.equal(portrait(foe),'gimard');
assert.equal(portrait({name:'Gimard Lv 2'}),'');
setPortraits({0:'" onload="oops'});
assert.equal(portrait(foe),'gimard');
setPortraits({0:'iVBORw0KGgoAAAA='});
assert.equal(portrait(foe),'model');
assert.match(portraitHTML(foe),/data:image\/png;base64/);
assert.equal(portrait({name:'Another',modelSlot:1}),'');
setPortraits(null);
assert.equal(portrait(foe),'gimard');
console.log('PASS current hero, Spirit, 45 learned IDs, 15 untracked Super Arts, AP, widths, Rot, inputs and portrait fallback.');
