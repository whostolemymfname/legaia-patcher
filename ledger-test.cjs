'use strict';
const assert=require('node:assert/strict');
const {create}=require('./ledger.js');
const hero=(over={})=>({hero:'Vahn',level:3,exp:500,hp:100,maxHp:100,learned:[11],...over});
const noa=(over={})=>hero({hero:'Noa',level:5,exp:1300,learned:[16],...over});
const enemy=(actorId,hp,name='Test beast')=>({actorId,hp,maxHp:50,name});
const sample=(frames,enemies,party=[hero()],gold=320)=>({frames,battle:!!enemies.length,enemies,party,gold});
const result=(frames,exp=500,gold=320)=>({result:true,frames,gold,party:[{hero:'Vahn',exp,level:3}]});
const {update,reset}=create();

// Two identical enemies in different seats must count separately. A reorder,
// name resolution and healing must not invent damage or repeat sightings.
const frame=sample(0,[enemy(2,50),enemy(3,40,'')],[hero(),noa()]);
const start=update(frame,0);
assert.deepEqual(start.seen,[{name:'Test beast',maxHp:50}]);
assert.deepEqual(start.learned,[]);
frame.party[0].hp=1;
frame.enemies[1].hp=0;
const next=update(sample(60,[enemy(3,30),enemy(2,40)],
  [noa({hp:79,learned:[1,16]}),hero({learned:[11,14]})]),100);
assert.deepEqual(next.seen,start.seen);
assert.deepEqual(next.live,{dealt:20,taken:21,seconds:1});
assert.deepEqual(next.learned,[{hero:'Noa',id:1},{hero:'Vahn',id:14}]);
assert.deepEqual(update(null,200).learned,[]);
const healed=update(sample(120,[enemy(2,50),enemy(3,50)],[hero({learned:undefined}),noa()]),300);
assert.deepEqual(healed.live,{dealt:20,taken:21,seconds:2});
assert.deepEqual(healed.seen,[]);
const ko=sample(240,[enemy(2,0),enemy(3,0)],[hero({learned:[11,14]}),noa({hp:85,learned:[1,16]})]);
const down=update(ko,400);
assert.deepEqual(down.learned,[]);
assert.deepEqual(down.live,{dealt:120,taken:36,seconds:4});
assert.deepEqual(update({...ko,frames:420},3500).live,down.live);
assert.equal(update(null,3600).live,null);
const pending=update(result(435),3800).victory;
assert.equal(pending.exp,null);
assert.equal(pending.gold,null);
assert.deepEqual(pending.foes,['Test beast','Test beast']);
const after={result:true,party:[noa({exp:1370}),hero({level:4,exp:570})],gold:326,frames:470};
const win=update(after,4400).victory;
assert.deepEqual(win,{id:pending.id,foes:pending.foes,...down.live,exp:70,gold:6,
 heroes:[{hero:'Vahn',level:4,from:3,exp:70},{hero:'Noa',level:5,from:5,exp:70}],learned:next.learned});
assert.equal(pending.exp,null);
assert.deepEqual(update(null,4600).victory,win);
assert.deepEqual(update(sample(540,[],after.party,326),5000).victory,win);
// Loot or purchases after field return cannot change the previous result.
assert.deepEqual(update(sample(600,[],after.party,992),6000).victory,win);
assert.equal(update(sample(660,[enemy(2,50)]),6200).victory,null);
assert.equal(update(result(680),6400).victory,null); // escape
assert.equal(update(sample(690,[]),6500).victory,null);

// Earlier readers omit EXP in battle. Use the last field baseline and permit
// direct KO -> loading -> field when fast-forward skips the result phase.
reset();
update(sample(10,[]),0);
update(sample(20,[enemy(1,50)],[hero({exp:undefined})]),100);
update(sample(80,[enemy(1,0)],[hero({exp:undefined})]),200);
update(null,300);
const fallback=update(sample(120,[],[hero({exp:505})]),500).victory;
assert.equal(fallback.exp,5);
assert.equal(fallback.gold,0);
assert.notEqual(fallback.id,win.id);
assert.equal(update(sample(10,[]),700).victory,null); // earlier save
update(sample(20,[enemy(1,50)]),900);
assert.equal(update(result(50),1000).victory,null);
assert.equal(update(result(60,508),1100).victory.exp,8); // skipped killing blow
reset();
assert.equal(update(result(70,508),1200).victory,null);

// A second wave reopens the clock. A missing reward baseline stays unknown.
reset();
const bare=()=>[{hero:'Vahn',hp:1,maxHp:100}];
update(sample(40,[enemy(1,50)],bare()),0);
update(sample(100,[enemy(1,0)],bare()),1000);
const wave=update(sample(220,[enemy(2,40)],bare()),3000);
assert.deepEqual(wave.live,{dealt:50,taken:0,seconds:3});
assert.deepEqual(wave.seen,start.seen);
update(sample(280,[enemy(2,0)],bare()),4000);
const unknown=update(result(300,600,100),4400).victory;
assert.equal(unknown.exp,null);
assert.equal(unknown.gold,null);
assert.equal(unknown.dealt,90);
assert.equal(unknown.seconds,4);

// Reject a party wipe, absent actors, corrupt learned lists and unknown names.
reset();
const bad=update(sample(0,[enemy(1,50,'Foe 1'),enemy(2,50,'???')],[noa()]),0);
assert.deepEqual(bad.seen,[]);
for(const learned of [[16,2],[16,3],[16,1,1],[17],[null],undefined]){
 assert.deepEqual(update(sample(10,[enemy(1,30,'')],[noa({learned})]),200).learned,[]);
}
const lost=update(sample(70,[enemy(1,0)],[noa({hp:0,learned:[16,0]})]),300);
assert.deepEqual(lost.learned,[{hero:'Noa',id:0}]);
assert.equal(update(result(80),400).victory,null);
assert.equal(update(sample(90,[]),500).victory,null);
assert.equal(update(sample(120,[enemy(5,-1)]),600).live,null);
assert.equal(update(sample(150,[enemy(1,1),enemy(1,6)]),700).live,null);

// Pauses do not accumulate time. Clock rewinds reset encounter baselines.
reset();
const regular=sample(60,[enemy(2,30)]);
update(regular,100);
assert.equal(update({...regular,paused:true},5100).live.seconds,0);
assert.equal(update(regular,10100).live.seconds,0);
assert.deepEqual(update(sample(10,[enemy(2,20)]),11000).live,{dealt:0,taken:0,seconds:0});
assert.deepEqual(update(sample(20,[enemy(2,1)]),0).live,{dealt:0,taken:0,seconds:0});
reset();
update({...regular,frames:undefined},0);
assert.equal(update({...regular,frames:undefined},2000).live.seconds,2);
console.log('PASS damage, duration, encounters by actor, learned Arts and delayed victory rewards.');
