'use strict';
const assert=require('node:assert/strict');
const Companion=require('./companion.js');
const {update,reset}=Companion.create();
const hero=(hp,hero='Vahn',maxHp=100)=>({hero,hp,maxHp,level:7,mp:0,maxMp:0});
const enemy=(hp,actorId,maxHp=250)=>actorId==null?{hp,maxHp}:{hp,maxHp,actorId};
const sample=(hp,foes=[],extra={})=>({battle:foes.length>0,paused:false,frames:700,
  party:[hero(hp)],enemies:foes,...extra});
const changes=s=>[...s.party,...s.enemies].map(a=>a.delta);

// The caller can reuse the incoming or outgoing objects without poisoning history.
const first=sample(100,[enemy(240,0)],{gold:420,location:'Rim Elm'});
const copy=JSON.parse(JSON.stringify(first));
const start=update(first,0);
assert.deepEqual(first,copy);
assert.equal(start.gold,420);
assert.equal(start.location,'Rim Elm');
assert(!('ap' in start.party[0]));
assert.equal(start.enemies[0].actorId,0);
assert.deepEqual(changes(start),[0,0]);
first.party[0].hp=30;
start.enemies[0].hp=0;
const hit=update(sample(65,[enemy(177,0)]),250);
assert.deepEqual(changes(hit),[-35,-63]);
assert.equal(hit.enemies[0].pct,71);
const heal=sample(85,[enemy(177,0)]);
assert.deepEqual(changes(update(heal,500)),[-15,-63]);
assert.deepEqual(changes(update(heal,1750)),[-15,-63]);
assert.deepEqual(changes(update(heal,1850)),[20,0]);
assert.deepEqual(changes(update(heal,2100)),[0,0]);
assert.deepEqual(changes(update(sample(0,[enemy(0,0)]),2350)),[-85,-177]);
assert.deepEqual(changes(update(sample(10,[enemy(0,0)]),2600)),[-75,-177]);
assert.deepEqual(changes(hit),[-35,-63]);

// Endpoints matter on high-HP enemies. Missing AP and unfamiliar MP are unrelated.
const party=[{...hero(0),ap:0},hero(1,'Noa',1200),{...hero(100,'Gala'),mp:null}];
const foes=[0,1,32768,65534,65535].map((hp,i)=>enemy(hp,i,65535));
const big=update(sample(0,foes,{party}),2700);
assert.deepEqual(big.party.map(a=>a.pct),[0,1,100]);
assert.deepEqual(big.enemies.map(a=>a.pct),[0,1,50,99,100]);
assert.equal(big.party[0].ap,0);
assert.equal(big.party[2].mp,null);
assert.deepEqual(changes(big),Array(8).fill(0));

// Loading, play state, clock gaps, rewind and mode changes all break continuity.
for(const missing of [null,'loading',{},sample(-1),sample(101),sample(1,[enemy(2,5,0)]),
    sample(1,[],{battle:true}),{party:[]},{party:[hero(11),hero(33)]}]){
  assert.equal(update(missing,2750),null);
  assert.deepEqual(changes(update(sample(15),2800)),[0]);
}
assert.deepEqual(changes(update(sample(40),3000)),[25]);
assert.deepEqual(changes(update(sample(80,[],{paused:true}),3250)),[0]);
assert.deepEqual(changes(update(sample(95),3500)),[0]);
assert.deepEqual(changes(update(sample(90,[enemy(77)]),3750)),[0,0]);
assert.deepEqual(changes(update(sample(80),4000)),[0]);
assert.deepEqual(changes(update(sample(10),5600)),[0]);
assert.deepEqual(changes(update(sample(15),4550)),[0]);
assert.deepEqual(changes(update(sample(40,[],{frames:3}),4800)),[0]);
assert.deepEqual(changes(update({party:[hero(47,'Vahn',150)]},4900)),[0]);
reset();
assert.deepEqual(changes(update({party:[hero(51,'Vahn',150)]},5050)),[0]);
const pair=[hero(100),hero(34,'Noa')];
update({party:pair},5100);
assert.deepEqual(changes(update({party:[hero(44,'Noa'),hero(88)]},5200)),[0,0]);

// Reorders with equal max HP are distinguishable by actorId. Older frames with
// no IDs use slot continuity, suppressing movements that look like swaps.
for(const [a,b] of [[0,2],[undefined,undefined]]){
  reset();
  update(sample(100,[enemy(50,a),enemy(100,b)]),0);
  assert.deepEqual(changes(update(sample(100,[enemy(40,a),enemy(100,b)]),250)),[0,-10,0]);
  assert.deepEqual(changes(update(sample(100,[enemy(100,b),enemy(40,a)]),500)),[0,0,0]);
  assert.deepEqual(changes(update(sample(100,[enemy(25,a)]),750)),[0,0]);
  assert.deepEqual(changes(update(sample(100,[enemy(12,a)]),1000)),[0,-13]);
  assert.deepEqual(changes(update(sample(100,[enemy(15,a,180)]),1250)),[0,0]);
}
reset();
update(sample(100,[enemy(50,0),enemy(100,2)]),0);
assert.deepEqual(changes(update(sample(100,[enemy(100,0),enemy(50,2)]),250)),[0,50,-50]);
assert.deepEqual(changes(update(sample(100,[enemy(88,1),enemy(66,3)]),500)),[0,0,0]);
assert.deepEqual(changes(Companion.create().update(sample(40,[enemy(35,1),enemy(31,3)]),550)),[0,0,0]);

// A faster desktop host can sample every 8 ms. The same lifetime applies.
reset();
update(sample(100),0);
for(let ms=8;ms<=1600;ms+=8)assert.deepEqual(changes(update(sample(95),ms)),[-5]);
assert.deepEqual(changes(update(sample(95),1608)),[0]);
console.log('PASS portable companion snapshots, HP deltas, percentages, transitions, pauses and enemy identity.');
