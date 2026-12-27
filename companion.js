// Renderer-independent companion snapshots. The host supplies a monotonic time
// in milliseconds, including during fast-forward. No timers or emulator calls.
globalThis.Companion = (() => {
  'use strict';
  const WINDOW=1600, MAX_READINGS=256;

  function health(a){
    return a && Number.isInteger(a.hp) && Number.isInteger(a.maxHp) &&
      a.maxHp>0 && a.hp>=0 && a.hp<=a.maxHp;
  }
  function percent(hp,max){
    // Reserve 0% and 100% for exact KO and full health.
    return hp===0?0:hp===max?100:Math.max(1,Math.min(99,Math.round(100*hp/max)));
  }
  function view(rows,base){
    return rows.map((a,i)=>({...a,pct:percent(a.hp,a.maxHp),delta:base?a.hp-base[i].hp:0}));
  }
  function reading(rows,id){
    return rows.map(a=>({id:a[id],hp:a.hp,max:a.maxHp}));
  }
  function sameSlots(prev,next){
    return prev.length===next.length && next.every((a,i)=>
      a.id===prev[i].id && a.max===prev[i].max);
  }
  function ambiguous(prev,next){
    // Older readers only expose slot and HP. With equal maxima, a changed HP
    // moving to another changed slot might be a reorder rather than two hits.
    return next.some((a,i)=>a.id==null && a.hp!==prev[i].hp &&
      prev.some((b,j)=>i!==j && b.id==null && b.max===a.max &&
        b.hp===a.hp && b.hp!==next[j].hp));
  }
  function continuous(prev,next){
    const elapsed=next.now-prev.now;
    if(elapsed<0 || elapsed>=WINDOW || next.frames<prev.frames || next.battle!==prev.battle)return false;
    return sameSlots(prev.party,next.party) && sameSlots(prev.enemies,next.enemies) &&
      !ambiguous(prev.enemies,next.enemies);
  }
  function create(){
    const history=[];
    function reset(){history.length=0}
    function update(frame,now){
      const battle=frame?.battle===true,party=frame?.party,enemies=battle?frame.enemies:[];
      if(!Array.isArray(party) || !party.length || !party.every(a=>health(a)&&a.hero) ||
         new Set(party.map(a=>a.hero)).size!==party.length ||
         !Array.isArray(enemies) || (battle&&!enemies.length) || !enemies.every(health)){
        reset();
        return null;
      }
      const current={now,frames:frame.frames,battle,
        party:reading(party,'hero'),enemies:reading(enemies,'actorId')};
      const last=history[history.length-1];
      const track=!frame.paused && Number.isFinite(now);
      if(!track || (last && !continuous(last,current)))reset();

      // Hold the last reading just before the window as the baseline. Thus
      // several hits and heals show their net HP change, never a hit count.
      if(track)history.push(current);
      while(history.length>1 && (history[1].now<=now-WINDOW || history.length>MAX_READINGS))history.shift();
      const base=history[0];
      return {...frame,battle,party:view(party,base?.party),enemies:view(enemies,base?.enemies)};
    }
    return {update,reset};
  }
  return Object.freeze({create});
})();
if(typeof module!=='undefined' && module.exports)module.exports=globalThis.Companion;
