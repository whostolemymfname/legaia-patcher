'use strict';
// Usage: CHROME_BIN=... node qa.cjs <bundle> <artifact directory>
// Restrict the browser to the offline bundle. Simulate the Android host, not the UI.
const {chromium}=require('playwright-core');
const fs=require('node:fs'), path=require('node:path'), {pathToFileURL}=require('node:url');
const assert=require('node:assert/strict');
const file=path.resolve(process.argv[2]||'android/build/ui/Mistfall.html');
const out=path.resolve(process.argv[3]||'android/build/qa');
const width=Number(process.env.WIDTH||538),height=Number(process.env.HEIGHT||469);
const errors=[],results=[];
fs.mkdirSync(out,{recursive:true});
function setup(){
  const noop=()=>{};
  window.MistfallAndroid={
    playerInfo:()=>JSON.stringify({ready:true,bios:false,card:true,name:'Test.chd'}),
    scanReady:()=>false,activityReady:()=>false,
    playerOptions:noop,playerControl:noop,controllerMap:noop,videoOptions:noop,
    battleAction:noop,battleView:noop,companionDim:noop,
    achievementInfo:()=>JSON.stringify({status:'off'})
  };
}
function inspect(){
  const pane=document.getElementById('turnArts');
  const box=e=>{
    const r=e.getBoundingClientRect();
    return [r.x,r.y,r.width,r.height].map(Math.round);
  };
  const visible=e=>e.getClientRects().length>0;
  const children=[...pane.querySelectorAll('*')].filter(visible);
  return {
    screen:[innerWidth,innerHeight],documentWidth:document.documentElement.scrollWidth,
    board:document.body.dataset.board, pane:box(pane),
    text:pane.innerText,controls:children.filter(e=>e.matches('button')).map(e=>[e.innerText,box(e)]),
    overflows:children.filter(e=>e.clientWidth&&e.scrollWidth>e.clientWidth+2).map(e=>[e.id||e.className||e.tagName,e.innerText?.slice(0,50),e.clientWidth,e.scrollWidth]),
    scrollers:[pane,...children].filter(e=>e.clientHeight&&e.scrollHeight>e.clientHeight+2&&['auto','scroll'].includes(getComputedStyle(e).overflowY)).map(e=>[e.id||e.className,e.clientHeight,e.scrollHeight])
  };
}
function simulate(args){
  const [hero,prefix,ap,gauge,frames]=args;
  const p={hero,learned:[12,14],level:25,hp:1180,maxHp:1325,mp:58,maxMp:84,
    ap,turn:'command',gauge,baseGauge:108,hyper:7,miracle:true,costs:{L:30,R:30,U:30,D:30},entry:prefix,remaining:gauge-prefix.length*30};
  window.mistfallStats(JSON.stringify({party:[p],enemies:[{name:'Gimard',actorId:141,hp:99,maxHp:99}],battle:true,frames,gold:539}),100,{gpu:true,scale:3});
}
async function main(){
  const browser=await chromium.launch({executablePath:process.env.CHROME_BIN||undefined,channel:process.env.CHROME_BIN?undefined:'chrome',headless:true});
  try{
    const page=await browser.newPage({viewport:{width,height},deviceScaleFactor:2.30625,hasTouch:true,isMobile:true,offline:true});
    page.setDefaultTimeout(5000);
    page.on('pageerror',e=>errors.push(e.message));
    page.on('console',m=>{if(m.type()==='error')errors.push(m.text())});
    await page.addInitScript(setup);
    await page.goto(pathToFileURL(file).href);
    const snap=async name=>{
      await page.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(()=>resolve()))));
      const state=await page.evaluate(inspect);
      results.push({name,...state});
      await page.screenshot({path:path.join(out,name+'.png'),animations:'disabled',scale:'css'});
      console.log(name,JSON.stringify({screen:state.screen,pane:state.pane,overflows:state.overflows,scrollers:state.scrollers,summary:state.text?.slice(0,150)}));
      assert.deepEqual(state.screen,[width,height]);
      assert.equal(state.board,'battle');
      assert.ok(state.pane[2]&&state.pane[3],'Battle Arts has no visible area');
      assert.ok(state.documentWidth<=width+1,'Page overflows horizontally');
    };
    try{
      await page.locator('#opening').evaluate(e=>e.click());
      await page.locator('#launcher .playFoot [data-action="gameSettings"]').click();
      await page.locator('#modal [data-action="tryParty"]').click();
      await page.locator('#turnArts').waitFor();
      await snap('01-live-arts');
      const toggle=page.locator('[data-action="turnCombos"]:visible').first();
      if(!await toggle.count()){
        assert.notEqual(process.env.REQUIRE_COMBOS,'1','Combos not visible in preview');
        return;
      }
      await toggle.click();
      await snap('02-combos');
      const modes=page.locator('[data-combo-mode]:visible');
      const count=await modes.count();
      assert.ok(count>0,'Missing combo preferences');
      for(let i=0;i<count;i++){
        const key=(await modes.nth(i).getAttribute('data-combo-mode')).replace(/[^a-z0-9-]/gi,'');
        await modes.nth(i).click();
        await snap('03-mode-'+i+'-'+key);
      }
      for(const [i,id] of ['demoHit','demoHeal','demoReset'].entries()){
        await page.locator('#trialBar [data-action="'+id+'"]').click();
        await snap('04-'+i+'-'+id);
      }
      // Use public host callbacks for a 9-direction bar, a live prefix, and low AP.
      await page.evaluate(()=>window.mistfallMode(true,false,false));
      await page.evaluate(simulate,['Vahn','',100,288,800]);
      if(!await modes.count())await toggle.click();
      await snap('05-full-bar');
      await page.evaluate(simulate,['Vahn','LR',100,288,815]);
      await snap('06-prefix');
      await page.evaluate(simulate,['Gala','',1,90,830]);
      await snap('07-low-ap');
    }catch(e){
      errors.push(String(e));
      await page.screenshot({path:path.join(out,'failure.png'),scale:'css'}).catch(()=>{});
    }finally{
      fs.writeFileSync(path.join(out,'results.json'),JSON.stringify({browser:browser.version(),errors,results},null,2));
      assert.deepEqual(errors,[]);
    }
  }finally{await browser.close()}
}
main().catch(e=>{console.error(e);process.exitCode=1});
