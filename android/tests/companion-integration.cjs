// node android/tests/companion-integration.cjs   (Node + JDK, no emulator or Android SDK)
'use strict';
const assert = require('node:assert/strict');
const {execFileSync} = require('node:child_process');
const {mkdtempSync,rmSync} = require('node:fs');
const {tmpdir} = require('node:os');
const {join} = require('node:path');
const Companion = require('../../companion.js');
const {fighter,plan} = require('../../combat.js');
require('../../guide-data.js');

function snapshots(classpath) {
  // The APK test run already compiled both classes. Desktop tests may run alone.
  const dir = classpath ? null : mkdtempSync(join(tmpdir(),'mistfall-party-'));
  try {
    if (dir) execFileSync('javac',['-encoding','UTF-8','-d',dir,
      join(__dirname,'../src/com/mistfall/legaia/LiveParty.java'),
      join(__dirname,'../src/com/mistfall/legaia/MonsterModel.java'),join(__dirname,'BattleFrames.java')]);
    return execFileSync('java',['-cp',classpath||dir,'com.mistfall.legaia.BattleFrames'],
      {encoding:'utf8'}).trim().split(/\r?\n/);
  } finally {
    if (dir) rmSync(dir,{recursive:true,force:true});
  }
}

const lines=snapshots(process.argv[2]), tracker=Companion.create();
let now=0;
function read() {
  const raw=lines.shift();
  assert.ok(raw,'Missing JVM sample at '+now+' ms');
  now+=250;
  return tracker.update(raw==='loading'?null:JSON.parse(raw),now);
}
function field(names,learned) {
  const frame=read();
  assert.equal(frame.battle,false);
  assert.deepEqual(frame.party.map(p=>p.hero),names);
  assert.deepEqual(frame.party.map(p=>p.learned),learned);
  assert.deepEqual(frame.enemies,[]);
  assert.ok(frame.party.every(p=>p.delta===0));
}

for (let n=1;n<=5;n++) {
  tracker.reset(); // Each encounter starts from the same fresh field stats.
  const names=n===1?['Vahn']:['Vahn','Noa','Gala'];
  const allies=n===1?[]:[[16,1],[0]];
  field(names,names.map(()=>[]));
  assert.equal(read(),null);
  const start=read();
  assert.equal(start.battle,true);
  assert.deepEqual(start.party.map(p=>p.hero),names);
  assert.deepEqual(start.party.map(p=>p.learned),[[3],...allies]);
  assert.equal(start.party[0].ap,60);
  assert.equal(start.enemies.length,n);
  assert.equal(start.enemies[0].name,'Gimard');
  const turn=fighter(start),guide=plan(turn,Arts);
  assert.equal(turn.hyper,1);
  assert.equal(turn.miracle,true);
  assert.equal(guide.boosted,true);
  assert.equal(guide.slots,5);
  assert.equal(guide.prefix,'L');
  assert.equal(turn.costs.L,42);
  assert.equal(turn.remaining,117);
  assert.equal(guide.moves[0].price,9);
  assert(guide.moves.every(a=>a.combo.startsWith('L')));
  assert.equal(guide.moves.find(a=>a.name==='Hyper Elbow').learned,false);
  const ids=start.enemies.map(e=>e.actorId);
  assert.ok(ids.every(Number.isInteger));
  assert.equal(new Set(ids).size,n);
  assert.ok(start.enemies.every(e=>e.maxHp===400 && e.pct===100 && e.delta===0));
  const damage=read();
  assert.deepEqual(damage.enemies.map(e=>e.actorId),ids);
  assert.equal(damage.party[0].delta,-40);
  assert.equal(damage.party[0].blocked,'UD');
  const next=plan(fighter(damage),Arts);
  assert.equal(next.prefix,'');
  assert.deepEqual(next.moves.map(x=>x.name),['Hyper Elbow','Tornado Flame']);
  assert.deepEqual(next.moves.map(x=>x.learned),[true,true]);
  assert.deepEqual(damage.party.map(p=>p.learned),[[3,14],...allies]);
  assert.deepEqual(turn.learned,[3]); // New readings never rewrite an earlier sample.
  assert.equal(damage.party[0].pct,70);
  assert.ok(damage.enemies.slice(0,-1).every(e=>e.delta===0));
  assert.equal(damage.enemies[n-1].delta,-100);
  assert.equal(damage.enemies[n-1].pct,75);
  let idle;
  for (let i=0;i<8;i++) idle=read();
  assert.equal(idle.party[0].delta,0);
  assert.equal(idle.enemies[n-1].delta,0);
  const healed=read();
  assert.equal(healed.party[0].delta,30);
  assert.equal(healed.enemies[n-1].delta,-300);
  assert.equal(healed.enemies[n-1].pct,0);
  if (n>1) {
    const swapped=read();
    assert.equal(swapped.enemies[0].actorId,ids[n-1]);
    assert.equal(swapped.enemies[n-1].actorId,ids[0]);
    assert.equal(swapped.enemies[0].hp,0);
    assert.ok(swapped.enemies.every(e=>e.delta===0));
  }
  assert.equal(read(),null);
  assert.equal(read().enemies[n-1].delta,0);
  assert.equal(read().paused,true);
  field(names,[[3,14],...allies]);
}
assert.equal(lines.length,0);
console.log('PASS LiveParty to Companion, learned Arts, field/battle transitions, 1–5 enemies, HP changes and loading');
