'use strict';
const assert=require('node:assert/strict');
const {fighter,plan,chains,goals}=require('./combat.js');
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
// Combo Builder. Use the same directional weights and learned IDs as the live bridge.
{
 const search=(state={},goal)=>chains({...v,ap:100,gauge:150,...state},Arts,[],goal);
 const find=(seq,state)=>search(state).choices.find(x=>x.combo===seq);
 const elbow=find('LRLLD',{ap:36});
 assert.deepEqual(elbow.moves,['Hyper Elbow','Power Punch']);
 assert.deepEqual([elbow.used,elbow.price,elbow.shared],[150,36,1]);
 assert(!find('LRLLD',{ap:35}));
 assert(!find('LRLLD',{gauge:149}));
 assert(!find('LRLLD',{blocked:'D'}));
 assert(!find('LRLLD',{costs:{...costs,R:42}}));
 assert.equal(find('LRLLD',{costs:{...costs,R:42},gauge:162}).used,162);
 assert.equal(find('LRLLD',{ap:18,halfAP:true}).price,18);
 assert.equal(find('UDUUL').shared,2);
 assert.deepEqual(find('UDUUL').moves,['Somersault','PK Combo']);
 assert.deepEqual(find('RRLRL',{hyper:1}).moves,['Tornado Flame','Hyper Elbow']);
 assert(!find('RRLRL',{hyper:2}));
 assert(!find('RRLRL',{hyper:1,ap:47}));
 assert.deepEqual(find('UDUUDU',{gauge:180,learned:[]}).fresh,['Somersault']);
 const tri={gauge:210,learned:[4,12],ap:60};
 assert.equal(find('UDUUUDU',tri).finisher,'Tri-Somersault');
 assert(!find('UDUUUDU',{...tri,ap:59}));
 assert(!find('UDUUUDU',{...tri,learned:[12]}).finisher);
 assert(!find('UDUUUDU',{...tri,learned:null}).finisher);
 const entry={turn:'command',entry:'LR',remaining:90};
 assert(find('LRLLD',entry));
 assert(search(entry).choices.every(x=>x.combo.startsWith('LR')));
 assert.match(search({...entry,remaining:89}).note,/refresh/);
 assert.match(search({...entry,entry:'LRX'}).note,/input/);
 assert.match(search({ap:16}).note,/2 more AP/);
 assert.match(search({},'learn').note,/learned Arts/);
 assert(!search({hp:0}).choices.length);
 assert(!search({status:0x800}).choices.length);
 assert(!search({costs:null}).choices.length);
 const power=Array(22).fill(18);
 power[14]=70;
 assert.equal(search({gauge:90,artPower:power}).choices[0].combo,'LRL');
 power[14]=0;
 power[10]=64;
 assert.equal(search({gauge:90,artPower:power}).choices[0].combo,'LLD');
 for(const hero of Object.keys(Arts)){
   const learned=Arts[hero].map(row=>row[4]).filter(id=>id!=null);
   const full={hero,gauge:288,hyper:7,miracle:true,learned};
   const all=search(full).choices;
   assert.equal(new Set(all.map(x=>x.combo)).size,all.length);
   assert(all.every(x=>x.price<=100&&x.combo.length<=9&&x.used===30*x.combo.length&&!x.fresh.length));
   for(const [name,combo,cost,kind] of Arts[hero]){
     const item=all.find(x=>x.combo===combo);
     assert(item,name);
     assert.equal(item.price,cost,name);
     if(kind==='super')assert.equal(item.finisher,name);
     else assert.deepEqual(item.moves,[name]);
     if(kind==='miracle'){
       assert(!find(combo,{...full,miracle:false}));
       assert.equal(find(combo,{...full,halfAP:true,ap:45}).price,45);
     }
   }
   assert(!search(full,'learn').choices.length);
   for(const goal of goals){
     const [first,...others]=search({...full,learned:[]},goal).choices;
     assert(first);
     if(goal==='power')assert(others.every(x=>x.power<=first.power));
     if(goal==='value')assert(others.every(x=>x.power*first.price<=first.power*x.price));
     if(goal==='learn')assert(others.every(x=>x.fresh.length>0&&x.fresh.length<=first.fresh.length));
     if(goal==='longest')assert(others.every(x=>x.moves.length<=first.moves.length));
   }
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
const pose='iVBORw0KGgoAAAA=';
setPortraits({0:[pose,pose,pose]});
assert.equal(MistDashboard.poseCount(foe),3);
assert.match(portraitHTML(foe),/--cycle:100ms/);
assert.match(portraitHTML(foe),/poseStrip/);
assert.equal(portraitHTML(foe).match(/<img/g).length,3);
setPortraits({0:[pose,'bad" onload="alert()',pose]});
assert.equal(portrait(foe),'gimard');
setPortraits({0:Array(18).fill(pose)});
assert.equal(MistDashboard.poseCount(foe),18);
assert.match(portraitHTML(foe),/--poses:18;--cycle:600ms/);
assert.equal(portraitHTML(foe).match(/<img/g).length,18);
const largePose=pose.slice(0,11).padEnd(50000,'A');
setPortraits({0:Array(18).fill(largePose)});
assert.equal(MistDashboard.poseCount(foe),18);
setPortraits({0:Array(18).fill(largePose+'AAAA')});
assert.equal(portrait(foe),'gimard');
setPortraits({0:[pose,pose]});
assert.equal(portrait(foe),'gimard');
setPortraits({0:Array(60).fill(pose)});
assert.equal(MistDashboard.poseCount(foe),60);
assert.match(portraitHTML(foe),/--poses:60;--cycle:2000ms/);
assert.equal(portraitHTML(foe).match(/<img/g).length,60);
setPortraits({0:Array(12).fill(pose)});
assert.match(portraitHTML(foe),/--poses:12;--cycle:400ms/);
const shifted=Array(30).fill(pose),spans=Array(30).fill(64);
setPortraits({0:shifted,spans});
assert.deepEqual(MistDashboard.portraitLock(),{state:'pending'});
assert.equal(MistDashboard.poseCount(foe),30);
for(const invalid of [spans.slice(1),...[5,385,6.1,NaN,Infinity,'1" onload="bad'].map(x=>[x,...spans.slice(1)]),null]){
 setPortraits({0:shifted,spans:invalid});
 assert.equal(MistDashboard.poseCount(foe),1);
 assert.equal(MistDashboard.portraitLock().state,'failed');
 assert.doesNotMatch(portraitHTML(foe),/poseStrip|onload/);
}
setPortraits({0:shifted,1:pose,spans});
assert.equal(MistDashboard.poseCount(foe),1);
setPortraits({0:shifted,spans});
setPortraits({0:pose});
assert.equal(MistDashboard.portraitLock(),undefined);
// A changing arm span must not rescale the body. Check every side of
// the union, including asymmetric poses and the extreme legal spans.
const {framing,movement,silhouette,edgeProbe}=require('./dashboard.js');
const rgba=new Uint8ClampedArray(128*128*4);
assert.throws(()=>silhouette(rgba));
rgba[3]=255;rgba[4*3+3]=85;
assert.deepEqual(silhouette(rgba),{x:1.25,y:.5,l:0,r:4,t:0,b:1});
assert.deepEqual(movement([{x:3,y:0},{x:0,y:0},{x:0,y:4}]),{mean:400,peak:500,join:500});
const centers=[{x:30,y:64},{x:91,y:62},{x:66,y:89},{x:54,y:90}];
const raw=centers.map(p=>({...p,l:4,r:124,t:4,b:124}));
for(const extents of [[64,90,80,73],[6,288,384,6],[65,65,65,65]]){
 const {zoom,transforms}=framing(raw,extents);
 const locked=raw.map(({x,y,l,t,r,b},i)=>{
   const {k,dx,dy}=transforms[i];
   assert(Math.abs(k*119/extents[i]-zoom)<1e-9);
   assert(k<=1.000001 && l*k+dx>=4 && t*k+dy>=4 && r*k+dx<=124 && b*k+dy<=124);
   return {x:x*k+dx,y:y*k+dy};
 });
 assert.deepEqual(movement(locked),{mean:0,peak:0,join:0});
}
// Center and outer bounds can stay fixed while a thin feature shifts.
function edgeRun(...frames){
 const e=edgeProbe();
 for(const points of frames){
   const data=new Uint8Array(128*128*4);
   for(const [x,y,a=255] of points)data[(y*128+x)*4+3]=a;
   e.add(data);
 }
 return e.finish();
}
const fixed=[[0,0],[127,127]],x=[...fixed,[20,50],[80,50]],y=[...fixed,[23,54],[77,46]];
assert.deepEqual(edgeRun(x,y,x),{mean:333,peak:500,join:0});
assert.deepEqual(edgeRun(x,x,y),{mean:333,peak:500,join:500});
assert.deepEqual(edgeRun([[0,0]],[[127,127]]),{mean:17961,peak:17961,join:17961});
assert.deepEqual(edgeRun([[2,2],[4,2,127]],[[2,2,128]]),{mean:0,peak:0,join:0});
assert.throws(()=>edgeRun([]));
// Check both directions independently across packed word boundaries, row
// ends and the local search radius. The same masks are reused after jumps.
{
 const probe=edgeProbe(true);
 const directed=(from,to)=>Math.max(...from.map(([x,y])=>
   Math.min(...to.map(([u,v])=>(x-u)**2+(y-v)**2))));
 let prev;
 for(const points of [[[127,0]],[[0,1]],[[0,13]],[[0,26]],[[31,64],[63,65],[95,66],[127,67]],
    [[32,64],[64,65],[96,66],[125,69]],[[31,63],[63,64],[95,65],[127,66]],[[0,127]],[[0,127]]]){
   const data=new Uint8Array(128*128*4);
   for(const [x,y] of points)data[(y*128+x)*4+3]=128;
   assert.equal(probe.add(data),prev?Math.sqrt(Math.max(directed(prev,points),directed(points,prev))):null);
   prev=points;
 }
 const full=Array.from({length:128*128},(_,i)=>[i%128,i>>7]);
 const donut=full.filter(([x,y])=>Math.abs(x-64)>4||Math.abs(y-64)>4);
 assert.equal(edgeRun(full,donut).peak,500);
 const stripes=full.filter(([x])=>x%16<8),inverse=full.filter(([x])=>x%16>=8);
 assert.deepEqual(edgeRun(stripes,inverse),{mean:800,peak:800,join:800});
}
setPortraits({0:Array(90).fill(pose),spans:Array(90).fill(64.25)});
assert.equal(MistDashboard.poseCount(foe),90);
assert.equal(MistDashboard.portraitLock().state,'pending');
assert.match(portraitHTML(foe),/--poses:90;--cycle:3000ms/);
setPortraits({0:Array(91).fill(pose)});
assert.equal(MistDashboard.poseCount(foe),0);
setPortraits(null);
assert.equal(portrait(foe),'gimard');
console.log('PASS current hero, Spirit, 45 learned IDs, 15 untracked Super Arts, AP, widths, Rot, inputs and portrait fallback.');

// Reject mismatched live data before starting a decoder. A slow renderer
// retains at most nine queued poses and flushes them when the camera moves.
{
 const {streamState,liveStats,acceptLive}=MistDashboard;
 const counts=()=>{const {received,drawn,dropped}=liveStats();return {received,drawn,dropped}};
 const packet={id:7,slot:0,actor:100,frames:[pose,pose,pose],spans:[55,55.5,56]};
 streamState(7,true,100,0);
 for(const change of [{id:6},{actor:99},{slot:1},{frames:[]},{frames:[pose,pose,pose,pose]},
   {spans:[58]},{spans:[0,1,2]},{frames:[pose,'bad',pose]}])acceptLive({...packet,...change});
 assert.deepEqual(counts(),{received:0,drawn:0,dropped:0});
 const globals={document:global.document,Image:global.Image,requestAnimationFrame:global.requestAnimationFrame,
   cancelAnimationFrame:global.cancelAnimationFrame};
 try{
   global.Image=class{decode(){return Promise.resolve()}};
   global.document={querySelectorAll:()=>[]};
   global.requestAnimationFrame=()=>1;
   global.cancelAnimationFrame=()=>{};
   for(let i=0;i<5;i++)acceptLive(packet);
   assert.deepEqual(counts(),{received:15,drawn:0,dropped:6});
   assert.equal(liveStats().timing.overflow,6);
   streamState(7,false,100,0);
   acceptLive(packet);
   assert.deepEqual(counts(),{received:15,drawn:0,dropped:15});
   assert.equal(liveStats().timing.cleared,9);
   streamState(8,true,100,0);
   acceptLive(packet);
   assert.deepEqual(counts(),{received:0,drawn:0,dropped:0});
   streamState(0);
   assert.equal(liveStats(),undefined);
 }finally{Object.assign(global,globals)}
 console.log('PASS live packet bounds, ownership, camera exit and lineup reset.');
}
