'use strict';
// Run the dashboard's public packet and draw paths on a deterministic clock.
// Synthetic alpha tiles let the test select a specific silhouette per pose.
const assert=require('node:assert/strict');
require('./dashboard.js');
const {streamState,acceptLive,liveStats,stopLive,recordMotion,markLive}=MistDashboard;
let clock=0,raf=null,timer=null,serial=0,canvas,fail=false;
const shown=[],tiles=[],pixels=new Uint8ClampedArray(128*128*4);
for(let y=40;y<88;y++)for(let x=46;x<82;x++)pixels[(y*128+x)*4+3]=255;
const holder={
  querySelector:()=>canvas,append:c=>{canvas=c},
  classList:{add(){},remove(){}}
};
global.document={
  hidden:false,querySelectorAll:()=>[holder],
  getElementById:id=>id==='opponents'?{querySelector:()=>holder}:null,
  createElement:()=>({
    getContext(){return {
      clearRect(){},getImageData:()=>({data:tiles[this.index]||pixels}),
      drawImage:source=>{
        this.index=source.index;
        if(this===canvas)shown.push({index:this.index,clock});
      }
    }},
    remove(){canvas=null}
  })
};
global.Image=class{
  constructor(){this.index=++serial;this.naturalWidth=this.naturalHeight=128}
  decode(){return {then:(ok,bad)=>fail?bad():ok()}}
};
global.performance={now:()=>clock};
global.requestAnimationFrame=cb=>{assert.equal(raf,null);raf=cb;return 1};
global.cancelAnimationFrame=()=>{raf=null};
global.setTimeout=(cb,ms)=>{timer={cb,due:clock+ms};return 1};
global.clearTimeout=()=>{timer=null};
function time(now){
  assert(now>=clock);
  clock=now;
  if(timer&&timer.due<=now)timer.cb();
}
function tick(now){
  time(now);
  const callback=raf;raf=null;
  if(callback)callback(clock);
}
let id=0;
function start(){
  stopLive();id++;shown.length=serial=clock=tiles.length=0;
  streamState(id,true,80,2);
}
function batch(at,count=3){
  time(at);
  acceptLive({id,actor:80,slot:2,frames:Array(count).fill('iVBORw0KGgoAAAA='),spans:Array(count).fill(45),
    ticks:Array.from({length:count},(_,i)=>(serial+i+1)*2)});
}
function reconcile(){
  const {received,drawn,dropped,timing:t}=liveStats();
  assert.equal(drawn,shown.length);
  assert.equal(received,drawn+dropped);
  assert.equal(dropped,t.late+t.overflow+t.decode+t.cleared);
  assert(shown.every(({index},i)=>!i||index>shown[i-1].index));
  return t;
}
// Approximate 14.7's observed delivery drift, then add independent arrival
// jitter. Never derive expected results from the dashboard's own counters.
for(const hz of [60,120])for(const jitter of [0,8,15]){
  start();
  const arrivals=Array.from({length:531},(_,i)=>i*100.55+jitter*(1+Math.sin(2.27*i)));
  for(let n=0;n<=53.55*hz;n++){
    const now=n*1000/hz;
    while(arrivals.length&&arrivals[0]<=now)batch(arrivals.shift());
    tick(now);
  }
  const t=reconcile();
  assert.equal(shown.length,1593);
  assert.equal(t.intervals,1592);
  assert.equal(t.ms,Math.round(shown.at(-1).clock-shown[0].clock));
  assert.equal(t.maxGapMs,Math.max(...shown.slice(1).map(({clock},i)=>Math.round(clock-shown[i].clock))));
  assert(t.maxGapMs<=50);
  assert.equal(t.over50+t.over100+t.timeouts,0);
  const rate=t.intervals*1000/t.ms;
  assert(rate>29.6&&rate<30.2);
}
// Two poses of lead absorb a one-pose interruption. The bridge can send
// one or two waiting poses early when it cannot capture the next pose.
for(const hz of [60,120])for(const partial of [1,2]){
  start();
  const arrivals=[[0,3],[(partial+1)*1000/30,partial],[(partial+4)*1000/30,3]];
  for(let n=0;n<=hz/2;n++){
    const now=n*1000/hz;
    while(arrivals.length&&arrivals[0][0]<=now)batch(...arrivals.shift());
    tick(now);
  }
  const t=reconcile();
  assert.equal(shown.length,6+partial);
  assert.equal(Math.round(shown[0].clock),67);
  assert.equal(t.over50+t.starved,0);
  assert.equal(liveStats().motion,undefined);
}
// A packet arriving 7 ms off the expected cadence must not alternate
// between a long and a short frame. Preserve the initial two-pose lead.
for(const hz of [60,120]){
  start();
  const packets=[0,107,200,307,400,507];
  for(let n=0;n<=hz*.7;n++){
    const now=n*1000/hz;
    while(packets.length&&packets[0]<=now)batch(packets.shift());
    tick(now);
  }
  assert.equal(shown.length,18);
  assert.deepEqual(shown.map(x=>Math.round(x.clock)),shown.map((_,i)=>Math.round((i+2)*1000/30)));
  assert.equal(reconcile().starved,0);
}
// A single delayed callback at 135 ms can keep the next pose. A deeper
// backlog is still allowed to discard older frames (tested below).
start();batch(0);tick(0);tick(67);batch(100);tick(135);
assert.deepEqual(shown.map(x=>x.index),[1,2]);
assert.equal(liveStats().timing.late,0);
// An interrupted feed must not skip a new batch or count the saved loop,
// a pause, or a camera change as a huge live gap.
start();batch(0);tick(0);tick(34);tick(68);tick(101);tick(135);
batch(190);tick(195);tick(231);tick(264);
assert.equal(reconcile().over50,1);
assert.equal(liveStats().timing.over100,0);
batch(375);tick(380);tick(414);tick(447);
assert.equal(reconcile().over100,1);
assert.equal(liveStats().timing.maxGapMs,116);
assert.equal(liveStats().timing.starved,2);
const frozen=liveStats();
time(800);assert.equal(liveStats().timing.timeouts,1);assert.equal(canvas,null);
batch(900);tick(900);tick(934);tick(968);stopLive();
assert.equal(frozen.timing.timeouts,0);
assert.equal(liveStats().timing.cleared,2);
streamState(id,true,80,2);batch(6000);tick(6000);tick(6034);tick(6068);tick(6101);tick(6135);
assert.equal(reconcile().maxGapMs,116);
assert.equal(liveStats().timing.intervals,10);
// A busy UI may deliver the replacement batch ahead of its timer.
start();batch(0);tick(0);tick(34);tick(68);
timer=null;batch(550);tick(550);tick(584);tick(618);tick(651);tick(685);
assert.equal(reconcile().timeouts,1);
assert.equal(liveStats().timing.cleared,2);
assert.equal(liveStats().timing.intervals,2);
assert.equal(liveStats().timing.maxGapMs,34);
// A real backlog can shed stale frames. Decode errors, queue saturation and
// leaving the shot are reported separately from those late frames.
start();batch(0);tick(0);tick(34);batch(100);batch(200);tick(250);
assert(liveStats().timing.late>0);
stopLive();reconcile();
start();fail=true;batch(0,1);tick(0);tick(34);tick(68);fail=false;
assert.equal(reconcile().decode,1);
for(let i=0;i<4;i++)batch(75);
stopLive();
const t=reconcile();
assert.equal(t.overflow,3);assert.equal(t.cleared,9);
assert.equal(t.intervals+t.maxGapMs+t.ms,0);
// The synthetic output starts with a rectangle ending at x=81. Extend
// one edge by seven pixels, then hold still. No joins across a pause.
start();recordMotion(true);
batch(0);tick(0);tick(67);
const sample=liveStats();
pixels[(64*128+88)*4+3]=255;
tick(101);tick(134);
assert.equal(sample.motion.pairs,0);
assert.deepEqual(liveStats().motion,{pairs:2,mean:350,peak:700,last:0,over6:1});
stopLive();pixels[(64*128+88)*4+3]=0;
streamState(id,true,80,2);batch(300,1);tick(300);tick(367);
assert.equal(liveStats().motion.pairs,2);
recordMotion(false);
assert.equal(liveStats().motion,undefined);
// Deliberately asymmetric silhouette. Neither the output nor the framing
// envelope should change when this appears for just one tick.
const spike=pixels.slice();
for(let x=82;x<=115;x++)spike[(63*128+x)*4+3]=255;
function poses(spans,ticks){
  acceptLive({id,actor:80,slot:2,frames:spans.map(()=>'iVBORw0KGgoAAAA='),spans,ticks});
}
function three(expected,held){
  tick(0);tick(34);tick(67);tick(100);tick(134);
  assert.deepEqual(shown.map(p=>p.index),expected);
  assert.deepEqual(shown.map(p=>p.clock),[67,100,134]);
  const s=liveStats();
  assert.equal(s.drawn,3);
  assert.equal(s.dropped+s.timing.starved,0);
  assert.equal(s.guard.held,held);
  return s.guard;
}
start();tiles[2]=spike;poses([45,45,45],[2,4,6]);
assert.equal(three([1,1,3],1).peakFrame,0);
start();poses([45,70],[2,4]);poses([45],[6]);
assert.deepEqual(three([1,1,3],1),{suspects:1,held:1,unconfirmed:0,scaleJumps:1,
  reframes:0,peakScale:556,peakFrame:0});
start();poses([45,70,70],[2,4,6]);
assert.equal(three([1,2,3],0).reframes,1);
start();tiles[2]=tiles[3]=spike;poses([45,45,45],[2,4,6]);
three([1,2,3],0);
start();poses([45,70,45],[2,4,8]);
assert.equal(three([1,2,3],0).unconfirmed,1);
start();poses([45,70,45],[2,6,8]);
three([1,2,3],0);
start();poses([45,70],[2,4]);tick(0);tick(67);tick(100);
assert.equal(liveStats().guard.unconfirmed,1);
assert.equal(shown[1].index,2);
// A tap and its marked sample can straddle an unrelated sample and a
// draw. The recorded input spike must remain visible even when held.
start();recordMotion(true);tiles[2]=spike;
poses([45,45,45],[2,4,6]);tick(0);tick(67);tick(100);
time(112);markLive();
const before=liveStats();
assert.equal(before.trace.tap,undefined);
tick(134);
const marked=liveStats(true).trace;
assert.equal(marked.tap,112);assert.equal(marked.now,134);
assert.equal(before.trace.rows.length,2);
assert.equal(liveStats(true).trace.tap,undefined);
assert.deepEqual(marked.rows,[
  [1,2,67,null,null,null,0,2,0],
  [2,4,100,33,3400,0,5,1,0],
  [3,6,134,34,null,0,0,0,0]
]);
for(let i=1;i<=5;i++){
  batch(100*i+42);
  for(let j=0;j<6;j++)tick(100*i+50+j*1000/60);
}
tick(650);tick(667);
const rows=liveStats().trace.rows;
assert.equal(rows.length,12);
assert.equal(rows[0][0],7);assert.equal(rows.at(-1)[0],18);
assert.equal(marked.rows.length,3);
stopLive();assert.equal(liveStats().trace,undefined);
streamState(id,true,80,2);batch(900,1);tick(900);tick(967);
assert.notEqual(liveStats().trace.stream,marked.stream);
assert.equal(liveStats().trace.rows[0][3],null);
recordMotion(false);assert.equal(liveStats().trace,undefined);
// Invalid tick lists cannot schedule frames or change the counters.
start();
for(const ticks of [[2],[2,2],[4,2],[-1,2],[1.5,3],[2,Infinity]])poses([45,45],ticks);
assert.equal(liveStats().received,0);
assert.equal(raf,null);
console.log('PASS live pose checks, sustained motion, partial packets, 60/120 Hz pacing, 1,593 ordered poses per run, stalls, restarts and drop accounting.');
