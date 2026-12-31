// DOM and Canvas test doubles for testing the bundled UI logic under Node.
// These do not replace testing rendering or importing on a device.
'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
let thorBackup;
async function tests(){
for(const variant of ['Thor','Solo','Android']) {
const native=variant==='Android',edition=native?'Thor':variant;
// Simulate legacy inputs against the one Android UI without publishing extra bundles.
const html=fs.readFileSync('android/build/ui/Mistfall.html','utf8').replace("edition='Thor'","edition='"+edition+"'");
const all={},events={},data=new Map(),downloads=[];
const dummy=()=>{};
let paths=0;
const ctx={beginPath:dummy,scale:dummy,ellipse:dummy,fillRect:dummy,stroke:dummy,fill:dummy,
 createRadialGradient:()=>({addColorStop:dummy}),createLinearGradient:()=>({addColorStop:dummy})};
function el(name){
 const classes=new Set();
 const out={name,tagName:'BUTTON',children:[],dataset:{},attrs:{},classList:{
  toggle:(n,on)=>on?classes.add(n):classes.delete(n),contains:n=>classes.has(n)},
  textContent:'',innerHTML:'',value:'',getContext:()=>ctx,hidden:false,disabled:false,open:false,
  setAttribute(k,v){this.attrs[k]=v},insertAdjacentHTML(where,raw){this.innerHTML+=raw},
  showModal(){this.open=true},close(){this.open=false},scrollTo:dummy,
  appendChild:dummy,click(){downloads.push(this.download)},remove:dummy,focus:dummy
 };return out;
}
for(const match of html.split('<script>')[0].matchAll(/\bid="([^"]+)"/g))all[match[1]]=el(match[1]);
for(const id of ['out','scope','modalmsg','exportLabel','gameName','activeVideo','videoNote','matchStatus','scanStatus','scanDetails','scanToggle','scanExport','updateMessage','updateMeter','getUpdate','captureNow','sceneNotice','hdReportButton','hdReportNote','pageTag','pickPage','galleryReturn','rimSelect','rimSlider','rimBefore','rimAfter','rimStatus','rimFrame','rimZoom',
 'recTitle','recMode','recFights','recSamples','recMarks','recImages','recOptions','recData','recPhotos','recHint','recStart','recStop','recExport','recMessage','recWarning','recClear',
 'unitStats','autoNote','autoSpace','autoSaved','autoMeter','autoDetail','autoBuilt','autoUsed','autoReused','autoFound','panelOriginal','panelHD'])all[id]=el(id);
const get=id=>{assert.ok(all[id],'Missing element '+id);return all[id]};
const tabs=['patches','mods','profiles','arts','party','visuals'].map(tab=>Object.assign(el(tab),{dataset:{tab}}));
const body=el('body');
const doc={body,getElementById:get,createElement:el,querySelector:q=>q==='#mist'?get('mist'):null,
 querySelectorAll:q=>q==='[data-tab]'?tabs:[],addEventListener:(name,handler)=>{events[name]=handler}};
const platform={console,document:doc,confirm:()=>true,window:{scrollTo:dummy},setTimeout:dummy,clearTimeout:dummy,
 localStorage:{getItem:k=>data.get(k),setItem:(k,v)=>data.set(k,v)},URL:{createObjectURL:b=>{platform.saved=b;return 'blob:local'},revokeObjectURL:dummy},Blob,Path2D:class{constructor(d){paths++;assert(d&&!d.includes('NaN'))}}};
let folder='',launches=0,links=0,unlinks=0;
const writes=[];
const bridge={
 linkedFolder(){return folder},
 linkBeta(){links++},
 unlinkBeta(){unlinks++},
 applyBeta(text){writes.push(text)},
 launchDuckStation(){launches++},
 save(name,text){downloads.push(name);platform.saved=new Blob([text])},
 copy(text){platform.copied=text;platform.window.mistfallCopied(true)},
 openLink(href){platform.href=href}
};
if(native)platform.window.MistfallAndroid=bridge;
vm.createContext(platform);
function boot(){
 for(const script of html.matchAll(/<script>([\s\S]*?)<\/script>/g))vm.runInContext(script[1],platform);
}
boot();
const click=dataset=>events.click({detail:1,preventDefault:dummy,target:{closest:()=>({dataset})}});
const action=action=>click({action});
assert(paths>500);
assert.equal(body.dataset.tab,'patches');
assert.equal(get('total').textContent,'2 selected');
if(native){
 const synced=s=>platform.window.mistfallSync(s);
 assert.equal(get('betaBar').hidden,false);
 assert.equal(get('mobileApply').hidden,true);
 action('betaSetup');assert.match(get('modalbody').innerHTML,/Folders → Cheats/);
 action('chooseFolder');action('chooseFolder');assert.equal(links,1);
 synced('cancelled');assert(get('mobileApply').hidden);
 action('chooseFolder');synced('denied');assert.match(get('modalbody').innerHTML,/access/);
 action('chooseFolder');folder='<Cheats>';synced('linked');
 assert.match(get('modalbody').innerHTML,/&lt;Cheats&gt;/);
 assert(get('mobileSave').hidden&&!get('mobileApply').hidden);
 assert.equal(writes.length,0);
 action('applyOnly');assert.equal(writes[0],platform.Mist.linkedOutput(platform.Mist.presets.Restored));
 assert(get('apply').disabled);synced('applied');assert.equal(launches,0);
 assert.match(get('modaltitle').textContent,/verified/);
 action('close');click({preset:'Explorer'});assert.match(get('betaStatus').textContent,/pending/);
 action('apply');action('apply');assert.equal(writes.length,2);assert.equal(launches,0);
 synced('applied');assert.equal(launches,1);assert.match(get('betaStatus').textContent,/verified/);
 boot();assert.equal(get('mobileApply').hidden,false);assert.equal(writes.length,2);
 click({preset:'Challenge'});action('apply');assert.equal(writes.length,2);
 assert.match(get('modalbody').innerHTML,/Experimental Spirit/);
 action('confirmLaunch');assert.equal(writes.length,3);
 synced('failed');assert.equal(launches,1);assert.match(get('modalbody').innerHTML,/could not complete/);
 action('close');click({preset:'Restored'});
 for(const status of ['occupied','edited','denied','recovery']){
   action('apply');synced(status);
   assert.match(get('modaltitle').textContent,/Check/);assert.equal(launches,1);action('close');
 }
 const before=writes.length;
 get('modtext').value='[Overlapping]\n8004F0C0 0000';action('importMods');click({toggle:'0'});
 assert(get('mobileApply').hidden);action('apply');assert.equal(writes.length,before);
 assert.match(get('modaltitle').textContent,/conflict/);action('close');click({rmmod:'0'});
 click({preset:'Original'});assert.match(get('apply').textContent,/Turn off/);action('apply');
 assert.equal(writes.at(-1),'; Mistfall managed SCUS-94254 v1\n');synced('cleared');
 assert.equal(launches,1);assert.match(get('modaltitle').textContent,/turned off/);
 action('close');action('betaSetup');action('unlinkBeta');assert.equal(unlinks,1);
 folder='';synced('unlinked');assert(get('mobileApply').hidden);
 click({preset:'Restored'});
 assert.equal(get('mobileSave').hidden,false);
 action('saveNow');action('saveNow');
 assert.deepEqual(downloads,['Mistfall-SCUS-94254.cht']);
 assert.equal(await platform.saved.text(),fs.readFileSync('dist/Mistfall-Restored.cht','utf8'));
 platform.window.mistfallSaved('cancelled');
 assert.match(get('toast').textContent,/cancelled/);
 action('saveNow');platform.window.mistfallSaved('failed');
 assert.match(get('toast').textContent,/Could not save/);
 action('saveNow');platform.window.mistfallSaved('saved');
 assert.match(get('modaltitle').textContent,/DuckStation/);
 action('savedArts');
 assert(body.classList.contains('focus'));
 assert(platform.window.mistfallBack());assert(!body.classList.contains('focus'));
 assert(platform.window.mistfallBack());assert.equal(body.dataset.tab,'patches');
 assert(!platform.window.mistfallBack());
 click({preset:'Challenge'});assert(get('mobileSave').hidden);
 click({preset:'Explorer'});boot();
 assert.equal(get('total').textContent,'3 selected');
 click({preset:'Restored'});downloads.length=0;
}else assert.equal(typeof platform.window.mistfallSync,'undefined');
action('review');assert(get('modal').open);assert.equal(get('out').value,platform.Mist.output(platform.Mist.presets.Restored));
click({format:'txt'});assert.match(get('out').value,/^#Mistfall/);
get('scope').value='gold';get('scope').onchange();assert(!get('out').value.includes('EXP'));
action('download');assert.equal(downloads[0],'Mistfall-SCUS-94254-gold.txt');
if(native){
 platform.window.mistfallSaved('saved');
 action('copy');assert.equal(platform.copied,get('out').value);
 assert.match(get('modalmsg').textContent,/Copied/);
 assert(platform.window.mistfallBack());assert(!get('modal').open);
}
action('close');
click({preset:'Explorer'});assert.equal(get('total').textContent,'3 selected');
click({opt:'enc',val:'stock'});assert.equal(get('total').textContent,'2 selected');
click({tab:'mods'});assert.equal(get('mods').hidden,false);assert.equal(get('patches').hidden,true);
get('modtext').value='[Overlapping]\n8004F0C0 0000';action('importMods');click({toggle:'0'});
assert.match(get('warning').innerHTML,/overlap/);
if(native){assert(get('mobileSave').hidden);action('saveNow');assert.equal(downloads.length,1)}
action('review');assert.match(get('modaltitle').textContent,/conflict/);action('close');
click({rmmod:'0'});assert.equal(get('warning').innerHTML,'');
get('modtext').value='[My mod]\n3007B5F8 0002';action('importMods');click({toggle:'0'});
click({tab:'profiles'});get('profileName').value='<img onerror=oops>';action('saveProfile');
assert.match(get('profilelist').innerHTML,/&lt;img/);
action('reset');assert.equal(get('review').disabled,true);
click({load:'0'});assert.equal(get('total').textContent,'3 selected');
click({tab:'arts'});action('focus');assert(body.classList.contains('focus'));
assert.match(get('seq').innerHTML,/20 matching/);
for(const dir of 'UDU')click({dir});
assert.match(get('artslist').innerHTML,/Somersault/);assert(!get('artslist').innerHTML.includes('Slash Kick'));
action('clear');click({hero:'Gala'});assert.match(get('artslist').innerHTML,/Biron Rage/);
click({star:'0'});assert.match(get('artslist').innerHTML,/aria-pressed="true"/);
events.keydown({key:'Escape'});assert(!body.classList.contains('focus'));
click({tab:'patches'});action('guide');assert.match(get('modalbody').innerHTML,/SCUS-94254/);
action('close');action('updates');
if(native){
 const href='https://github.com/whostolemymfname/mistfall-legaia-patcher/raw/refs/heads/thor-native/dist/Mistfall.apk';
 assert(get('modalbody').innerHTML.includes(href));
 events.click({isTrusted:true,target:{closest:q=>q==='a[href]'?{href}:null},preventDefault:dummy});
 assert.equal(platform.href,href);
}else assert(get('modalbody').innerHTML.includes('raw/refs/heads/thor-native/dist/Mistfall.apk'));
action('backup');assert.match(downloads.at(-1),/Mistfall-backup/);
if(native)platform.window.mistfallSaved('saved');
const backup=await platform.saved.text();
if(variant==='Thor')thorBackup=backup;
const decoded=JSON.parse(backup);
assert.equal(decoded.stars.length,1);
assert.equal(decoded.profiles.length,1);
action('reset');click({delete:'0'});assert.equal(get('review').disabled,true);
const input=get('backupFile');
input.files=[{size:30,text:async()=>JSON.stringify({...decoded,serial:'wrong'})}];
await input.onchange();assert.equal(get('review').disabled,true);
assert.match(get('modalmsg').textContent,/SCUS-94254/);
input.files=[{size:thorBackup.length,text:async()=>thorBackup}];
await input.onchange();assert.equal(get('total').textContent,'3 selected');
assert.equal(JSON.parse(data.get('mistfall-1')).profiles.length,1);
assert.equal(JSON.parse(data.get('mistfall-1')).stars.length,1);

action('close');
if(edition==='Thor'){
 action('lower');assert(body.classList.contains('focus'));action('focus');
}else{
 action('quickArts');action('pinned');assert.match(get('seq').innerHTML,/1 matching/);
 action('returnEditor');assert.equal(body.dataset.tab,'patches');
}
action('showParty');assert(body.classList.contains('focus'));assert.equal(body.dataset.tab,'party');
action('sampleParty');assert.match(get('saveLabel').textContent,/Simulated/);
assert.match(get('opponents').innerHTML,/622/);assert.match(get('partyGrid').innerHTML,/Noa/);
click({artsFor:'Noa'});assert.equal(body.dataset.tab,'arts');assert.match(get('budget').textContent,/64 AP/);
events.touchstart({touches:[{clientX:250,clientY:50}],target:{closest:()=>null}});
events.touchend({changedTouches:[{clientX:70,clientY:40}]});
assert.equal(body.dataset.tab,'visuals');
for(const [i,x] of [[0,'2'],[1,'3'],[2,'5']]){
  click({quality:String(i)});action('exportVisuals');
  get('gameName').value='../wrong';action('writeOpt');assert.match(get('modalmsg').textContent,/plain game/);
  get('gameName').value='Legend of Legaia (USA).chd';action('writeOpt');
  assert.equal(downloads.at(-1),'Legend of Legaia (USA).opt');
  const options=await platform.saved.text();
  assert(options.includes('swanstation_GPU_ResolutionScale = "'+x+'"'));
  assert(options.includes('swanstation_GPU_PGXPEnable = "'+String(i!==0)+'"'));
  assert(options.includes('swanstation_CPU_Overclock = "100"'));
  if(native)platform.window.mistfallSaved('saved');
  action('close');
}
action('editor');assert.equal(body.dataset.tab,'patches');assert(!body.classList.contains('focus'));
if(native){
 const calls=[];let polls=0;
 Object.assign(bridge,{hasCard:()=>false,partyCard:a=>calls.push(a),pollParty:()=>{polls++}});
 platform.atob=atob;boot();assert.equal(body.dataset.tab,'party');
 const {makeCard}=require('./card-test.cjs');
 action('chooseCard');assert.equal(calls.at(-1),'choose');
 platform.window.mistfallCard('size');assert.equal(calls.at(-1),'choose');
 action('chooseCard');platform.window.mistfallCard(Buffer.from(makeCard([{names:['<b>','Noa','Gala']}])).toString('base64'));
 assert.equal(calls.at(-1),'remember');platform.window.mistfallCard('remembered');
 assert.match(get('partyGrid').innerHTML,/&lt;b&gt;/);assert(!data.get('mistfall-1').includes('Rim Elm'));
 action('forgetCard');assert.equal(calls.at(-1),'clear');platform.window.mistfallCard('cleared');
 const info={ready:false,bios:false,card:false,name:'Legaia.chd'},boots=[],controls=[],preferences=[];
 const videoPrefs=[],maps=[],ra={status:'off'},accounts=[];
 const reports=[],requests=[],screens=[],previewed=[],installs=[],dimming=[],builds=[];
 const update={state:'idle',message:'Ready'};
 Object.assign(bridge,{companionDim:v=>dimming.push(v),updateInfo:()=>JSON.stringify(update),updateAction:value=>requests.push(value),
   rimElmCount:()=>builds.length,buildRimElm:mask=>builds.push(mask),previewRimElm:(...a)=>previewed.push(a),
   galleryInfo:()=>JSON.stringify(screens),exportHdReport:meta=>reports.push(JSON.parse(meta)),previewPage:(...a)=>previewed.push(a),buildPilot:id=>installs.push(id)});
 Object.assign(bridge,{controllerMap:csv=>maps.push(csv),activityReady:()=>!!info.activityReady,exportActivity:()=>calls.push('activity'),scanReady:()=>!!info.scanReady,exportScan:()=>calls.push("csv"),videoOptions:(...a)=>videoPrefs.push(a),achievementInfo:()=>JSON.stringify(ra),
   achievementAccount:action=>accounts.push(action),playerInfo:()=>JSON.stringify(info),fileForGame:n=>calls.push(n),
   launchGame:(...a)=>boots.push(a),playerControl:a=>controls.push(a),playerOptions:(...p)=>preferences.push(p)});
 boot();assert(!get('launcher').hidden);assert.deepEqual(preferences.at(-1),[false,200,true,0]);
 get('opening').onclick();assert(get('opening').hidden);assert.equal(boots.length,0);
 assert.equal(requests.length,0);action('updates');assert.deepEqual(requests,['check']);
 for(const state of ['available','downloading','ready']){
   Object.assign(update,{state,percent:66,message:'Updated status'});platform.window.mistfallUpdate();
   assert.equal(get('updateMessage').textContent,'Updated status');
   if(state==='downloading'){
     assert.equal(get('updateMeter').value,66);assert(get('getUpdate').disabled);
   }else action('updateStep');
 }
 assert.deepEqual(requests,['check','download','install']);action('close');
 assert.equal(body.dataset.companion,'false');
 action('showArts');action('gameSettings');action('tryParty');
 assert(!get('trialBar').hidden);assert.equal(get('demoMode').textContent,'Field');
 assert.equal(body.dataset.board,'battle');assert.match(get('scene').textContent,/Vahn · Command/);
 assert.equal(body.dataset.tactics,'true');assert.match(get('artSpace').textContent,/Spirit/);
 assert.match(get('turnList').innerHTML,/Hyper Elbow/);
 assert.match(get('turnList').innerHTML,/data-known="true">✓ Learned/);
 assert.match(get('turnList').innerHTML,/data-known="false">Unlearned/);
 assert.equal(get('allMoves').dataset.artsFor,'Vahn');
 action('turnCombos');assert(!get('comboView').hidden);assert(get('turnList').hidden);
 assert.equal(get('goal-power').attrs['aria-pressed'],'true');
 assert.match(get('comboNames').innerHTML,/Somersault.*PK Combo/);
 assert.equal(get('comboAP').textContent,'42 AP · 22 left');
 assert.equal(get('comboHint').textContent,'2 shared arrows');
 action('comboNext');assert.equal(get('comboIndex').textContent,'2 / 5');
 action('comboPrev');assert.equal(get('comboIndex').textContent,'1 / 5');
 click({comboMode:'learn'});assert.match(get('comboNames').innerHTML,/<strong>/);
 assert.equal(get('goal-learn').attrs['aria-pressed'],'true');
 action('comboHelp');assert.equal(get('modaltitle').textContent,'Combo Builder');action('close');
 click({comboMode:'power'});action('turnCombos');
 assert(get('comboView').hidden);assert(!get('turnList').hidden);
 action('demoWin');assert(!get('victory').hidden);assert.match(get('victory').innerHTML,/Pyro Pummel/);
 action('dismissWin');assert(get('victory').hidden);assert(!data.has('mistfall-bestiary-us-1'));
 assert.match(get('partyGrid').innerHTML,/Venom/);
 action('demoHit');assert.match(get('opponents').innerHTML,/−170/);
 assert.equal(get('allMoves').dataset.artsFor,'Noa');assert.match(get('turnList').innerHTML,/Lizard Tail/);
 click({inspect:'0'});assert.match(get('unitStats').innerHTML,/Gimard · Foe 1/);
 assert.match(get('unitStats').innerHTML,/452 \/ 1,350/);action('close');
 action('demoHeal');assert.match(get('partyGrid').innerHTML,/\+260/);
 assert.equal(get('allMoves').dataset.artsFor,'Gala');assert.match(get('turnList').innerHTML,/Flying Knee Attack/);
 assert.doesNotMatch(get('partyGrid').innerHTML,/Venom/);
 action('demoMode');assert.equal(body.dataset.tactics,'false');assert.equal(body.dataset.board,'field');assert(get('opponents').hidden);
 assert.match(get('partyGrid').innerHTML,/540 to next level/);
 click({inspect:'Noa'});assert.match(get('unitStats').innerHTML,/Total EXP/);action('close');
 action('demoReset');assert.match(get('opponents').innerHTML,/46%/);
 action('boardSettings');click({board:'text',choice:'1'});click({board:'layout',choice:'1'});
 click({board:'combat',choice:'1'});click({board:'layout',choice:'-1'});
 assert.equal(body.dataset.typeSize,'large');assert.equal(body.dataset.board,'party');
 assert.equal(JSON.parse(data.get('mistfall-companion')).layout,1);
 click({board:'combat',choice:'2'});assert.equal(body.dataset.tactics,'false');assert.equal(body.dataset.board,'battle');
 click({board:'combat',choice:'0'});action('close');
 assert(!boots.length&&!controls.length);
 assert.equal(body.dataset.tab,'party');assert.equal(body.dataset.companion,'true');assert(get('launcher').hidden);
 action('showParty');assert.equal(body.dataset.companion,'false');assert(!get('launcher').hidden);
 action('gameSettings');assert.match(get('modalbody').innerHTML,/data-aspect="0" aria-pressed="true"/);
 assert.deepEqual(videoPrefs.at(-1),[0,0,true,false,3,0,true,false,false,false]);
 click({boot:'full'});assert.deepEqual(videoPrefs.at(-1),[0,0,false,false,3,0,true,false,false,false]);
 click({account:'login'});assert.deepEqual(accounts,['login']);
 Object.assign(ra,{status:'ready',signedIn:true,user:'<test>',remembered:true});
 action('gameSettings');assert.match(get('modalbody').innerHTML,/&lt;test&gt;/);
 const defaultMap='0,1,2,3,4,5,6,7,8,9,10,11,12,13,16,17';
 assert.equal(maps.at(-1),defaultMap);
 assert.match(get('modalbody').innerHTML,/L3 · Fast-forward/);
 action('controllerSettings');click({physical:'0'});click({padAction:'8'});
 assert.equal(maps.at(-1),'8,1,2,3,4,5,6,7,0,9,10,11,12,13,16,17');
 click({physical:'15'});click({padAction:'16'});
 assert(maps.at(-1).endsWith('17,16'));
 click({padGroup:'1'});click({physical:'10'});click({padAction:'4'});
 const changedMap='8,1,2,3,10,5,6,7,0,9,4,11,12,13,17,16';
 assert.equal(maps.at(-1),changedMap);action('close');
 boot();assert.equal(maps.at(-1),changedMap);
 action('controllerSettings');action('resetController');assert.equal(maps.at(-1),defaultMap);
 action('gameSettings');click({aspect:'1'});click({rate:'300'});action('toggleMenu');action('toggleShortcut');
 assert.deepEqual(preferences.at(-1),[true,300,false,1]);action('close');
 boot();assert.deepEqual(preferences.at(-1),[true,300,false,1]);assert.deepEqual(videoPrefs.at(-1),[0,0,false,false,3,0,true,false,false,false]);
 action('playNow');assert.equal(calls.at(-1),1);
 info.ready=true;platform.window.mistfallHome('');
 action('hdPanel');action('armScan');action('close');
 click({preset:'Original'});action('playNow');action('playNow');assert.deepEqual(boots,[[3,'',true,false,true,false]]);
 const battery=get('deviceBattery');
 platform.window.mistfallBattery(73,false);
 assert(battery.hidden);
 platform.window.mistfallMode(true,false,false);
 assert(!battery.hidden);assert.equal(get('batteryPercent').textContent,'73%');
 assert.equal(battery.dataset.state,'normal');
 assert.equal(get('playbackIcon').dataset.glyph,'pause');assert.equal(body.dataset.launch,'false');
 assert.equal(body.dataset.companion,'true');assert(get('launcher').hidden);
 platform.window.mistfallMode(true,true,false);
 assert.equal(get('playbackIcon').dataset.glyph,'play');
 platform.window.mistfallBattery(20,false);
 assert.equal(battery.dataset.state,'low');
 platform.window.mistfallBattery(20,true);
 assert.equal(battery.dataset.state,'charging');
 assert.equal(battery.attrs['aria-label'],'Device battery 20%, charging');
 platform.window.mistfallMode(true,false,false);
 const video={gpu:1,scale:3,pgxp:1,rgb24:0,baseWidth:320,baseHeight:224,width:960,height:672,wide:1,outWidth:1920,outHeight:1080};
 const snap=names=>JSON.stringify({battle:false,paused:false,frames:3600,gold:500,party:names.map(hero=>({hero,level:1,hp:66,maxHp:66,mp:10,maxMp:10,ap:5})),enemies:[]});
 action('showArts');assert.equal(get('heroChoice').innerHTML,'');
 assert(!battery.hidden);
 platform.window.mistfallBattery(0,false);
 assert.equal(get('batteryPercent').textContent,'0%');assert.equal(get('batteryFill').attrs.width,'0');
 assert.equal(battery.dataset.state,'low');
 for(const unknown of [-1,101,1.5,null,undefined]){
   platform.window.mistfallBattery(unknown,false);assert(battery.hidden);
 }
 platform.window.mistfallBattery(100,false);
 assert(!battery.hidden);assert.equal(get('batteryFill').attrs.width,'17');
 assert.equal(battery.dataset.state,'normal');
 action('liveSettings');assert(!get('modalbody').innerHTML.includes('data-scale'));
 platform.window.mistfallStats(snap(['Vahn']),100,video);
 assert.match(get('modalbody').innerHTML,/data-scale="3" aria-pressed="true"/);action('close');
 assert.match(get('heroChoice').innerHTML,/Vahn/);assert.doesNotMatch(get('heroChoice').innerHTML,/Noa|Gala/);
 platform.window.mistfallStats(snap(['Vahn','Noa']),100,video);
 assert.match(get('heroChoice').innerHTML,/Noa/);click({hero:'Noa'});
 platform.window.mistfallStats(snap(['Vahn']),100,video);assert.match(get('budget').textContent,/Vahn/);
 platform.window.mistfallStats('loading',100,{...video,rgb24:1,width:320,height:224});
 assert.doesNotMatch(get('heroChoice').innerHTML,/Noa|Gala/);
 assert.match(get('gameStatus').textContent,/24-bit video/);assert.equal(get('gameStatus').dataset.size,'320×224');
 action('showParty');
 platform.window.mistfallStats('loading',100,{...video,gpu:0,scale:1,pgxp:0,width:320,height:224});
 assert.match(get('gameStatus').textContent,/software fallback/);
 action('liveSettings');assert(!get('modalbody').innerHTML.includes('data-scale'));action('close');
 platform.window.mistfallStats(JSON.stringify({battle:true,paused:false,frames:3600,gold:123,party:[{hero:'Gala',level:32,hp:111,maxHp:222,mp:30,maxMp:40,ap:40}],enemies:[{hp:222,maxHp:300}]}),99,video);
 assert.equal(get('scene').textContent,'Battle status');assert.match(get('partyGrid').innerHTML,/40 AP/);assert.match(get('partyGrid').innerHTML,/class="face"/);
 assert.match(get('gameStatus').textContent,/99% speed/);
 assert.equal(get('gameStatus').dataset.size,'960×672');
 assert.equal(body.dataset.density,'compact');assert.equal(body.dataset.typeSize,'large');
 assert.equal(body.dataset.board,'battle');assert(get('trialBar').hidden);
 assert.equal(get('textureStrip').dataset.compact,'true');assert.match(get('opponents').innerHTML,/Foe 1/);
 const fight=JSON.parse(snap(['Gala']));fight.battle=true;
 fight.enemies=[{actorId:1,hp:50,maxHp:300,name:'<test>',turn:'action',status:0x38|0x800}];
 const sendFight=()=>platform.window.mistfallStats(JSON.stringify(fight),99,video);
 sendFight();assert.match(get('scene').textContent,/· Acting/);
 assert.match(get('opponents').innerHTML,/&lt;test&gt;/);assert.match(get('opponents').innerHTML,/Rot · Sleep/);
 click({inspect:'0'});
 platform.window.mistfallStats(JSON.stringify(fight),99,{...video,scale:2});
 assert.equal(get('modaltitle').textContent,'Combatant details');
 fight.enemies[0].hp=0;fight.enemies[0].turn='';sendFight();
 assert.match(get('unitStats').innerHTML,/KO/);assert.match(get('opponents').innerHTML,/−50/);
 assert.match(get('saveLabel').textContent,/0 foes/);assert.equal(get('scene').textContent,'Battle status');
 fight.enemies[0].actorId=2;sendFight();assert(!get('modal').open);
 assert.doesNotMatch(get('opponents').innerHTML,/−50/);
 action('showArts');platform.window.mistfallStats(snap(['Gala']),99,video);sendFight();
 assert.equal(body.dataset.tab,'arts');action('showParty');
 platform.window.mistfallStats(snap(['Gala']),99,video);
 assert.equal(get('textureStrip').dataset.compact,'false');assert(get('opponents').hidden);
 assert.equal(body.dataset.board,'field');
 action('liveSettings');assert.match(get('modalbody').innerHTML,/320×224 → 960×672/);
 assert.match(get('modalbody').innerHTML,/Screen 1920×1080 · 3D wide/);
 click({scale:'1'});assert.equal(videoPrefs.at(-1)[3],true);assert(get('modal').open);
 click({scale:'4'});click({scale:'6'});click({scale:'5'});click({scale:'9'});
 assert.equal(JSON.parse(data.get('mistfall-play')).scale,5);
 assert.match(get('modalbody').innerHTML,/Applying 5×/);
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scale:5,baseWidth:318,baseHeight:220,width:1590,height:1100});
 assert.match(get('modalbody').innerHTML,/318×220 → 1590×1100/);
 click({filter:'smooth'});click({filter:'xbr'});click({output:'autoFilter'});
 assert.deepEqual(videoPrefs.at(-1),[2,1,false,false,5,0,true,false,false,false]);action('fastGame');
 platform.window.mistfallFast(true);assert.equal(get('fastToggle').attrs['aria-pressed'],'true');
 platform.window.mistfallFast(false);assert.match(get('fastLabel').textContent,/3×/);
 assert.deepEqual(controls.splice(0),['scale1','scale4','scale6','scale5','smooth','xbr','autoFilter','forward']);
 click({filter:'jinc'});click({geometry:'3'});click({movies:'0'});click({output:'edge'});
 assert.deepEqual(videoPrefs.at(-1),[3,2,false,false,5,3,false,false,false,false]);
 const savedGraphics=data.get('mistfall-play');
 click({preview:'1'});assert.equal(videoPrefs.at(-1)[9],true);
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scale:1,pgxp:0});
 assert.match(get('videoNote').textContent,/1× preview/);
 click({preview:'0'});assert.equal(videoPrefs.at(-1)[9],false);
 assert.equal(data.get('mistfall-play'),savedGraphics);
 assert.deepEqual(controls.splice(0),['jinc','effects','effects','edge','effects','effects']);
 click({output:'smart'});assert.equal(videoPrefs.at(-1)[1],3);
 assert.match(get('modalbody').innerHTML,/data-sharpen/);
 click({sharpen:'1'});assert.equal(videoPrefs.at(-1)[1],4);
 click({adaptive:'1'});assert.equal(videoPrefs.at(-1)[7],true);
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scale:4,smart:1,sharpen:1});
 assert.match(get('modalbody').innerHTML,/Smart \+ Sharpen/);
 assert.match(get('modalbody').innerHTML,/Adaptive resolution · 4× now/);
 assert.equal(JSON.parse(data.get('mistfall-play')).scale,5);
 click({adaptive:'0'});click({dim:'1'});assert.equal(dimming.at(-1),false);
 assert.equal(JSON.parse(data.get('mistfall-play')).dim,true);
 click({output:'crisp'});assert.equal(videoPrefs.at(-1)[1],0);
 click({output:'smart'});assert.equal(videoPrefs.at(-1)[1],4);
 assert.deepEqual(controls.splice(0),['smart','smart','effects','effects','crisp','smart']);
 action('hdPanel');assert(get('scanExport').disabled);
 action('toggleScan');action('toggleScan');assert.equal(controls.pop(),'scanOn');assert.equal(controls.length,0);
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scale:5,scan:1,found:23});
 assert.match(get('scanStatus').textContent,/23 texture IDs/);
 assert(get('scanExport').disabled);
 action('toggleScan');assert.equal(controls.pop(),'scanOff');
 info.scanReady=true;
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scale:5,scan:0,found:23});
 assert(!get('scanExport').disabled);
 action('exportScan');assert.equal(calls.pop(),'csv');
 platform.window.mistfallSaved('saved');assert.match(get('modalmsg').textContent,/Mistfall-textures.csv/);
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scan:1,found:0,pages:3,draws:57,copies:2});
 assert.match(get('scanDetails').textContent,/3 pages · 57 draws/);
 assert.match(get('modalmsg').textContent,/reusing/);
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scan:0,found:0,scanResult:'empty'});
 assert(get('scanExport').disabled);action('exportScan');assert.notEqual(calls.at(-1),'csv');
 info.activityReady=true;
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scan:0,found:0,pages:3,scanResult:'activity'});
 assert(!get('scanExport').disabled);assert.equal(get('scanExport').dataset.action,'exportActivity');
 action('exportActivity');assert.equal(calls.pop(),'activity');platform.window.mistfallSaved('saved');
 platform.window.mistfallStats(snap(['Vahn']),100,{...video,scan:0,found:4,scanResult:'error'});
 assert(get('scanExport').disabled);
 action('controllerSettings');click({physical:'15'});click({padAction:'16'});
 assert.equal(preferences.at(-1)[2],true);assert(maps.at(-1).endsWith('17,16'));
 action('liveSettings');assert.match(get('modalbody').innerHTML,/R3 · Fast-forward/);
 action('controllerSettings');action('resetController');assert.equal(maps.at(-1),defaultMap);
 for(const value of [2,0,1]){
   action('liveSettings');click({aspect:String(value)});assert.equal(controls.pop(),'aspect'+value);
   assert.equal(JSON.parse(data.get('mistfall-play')).aspect,value);
 }
 for(const value of [200,400,600,800,1000,100]){
   action('speedMenu');assert.match(get('modalbody').innerHTML,/data-rate="1000"/);
   click({rate:String(value)});assert.equal(controls.pop(),'speed'+value);assert(!get('modal').open);
   platform.window.mistfallFast(value>100);
   assert.equal(get('fastToggle').attrs['aria-pressed'],String(value>100));
 }
 assert.equal(JSON.parse(data.get('mistfall-play')).boost,1000);
 assert.equal(get('fastLabel').textContent,'10×');
 click({aspect:'5'});click({rate:'700'});assert.equal(controls.length,0);
 action('resumeGame');action('padGame');action('singleGame');
 platform.window.mistfallMode(false,true,true);
 assert(!battery.hidden);assert.equal(get('batteryPercent').textContent,'100%');
 for(const release of ['touchend','touchcancel','touchmove']){
   const button=get('runSettings');
   events.touchstart({touches:[{clientX:20,clientY:50}],target:{closest:()=>button}});
   assert(button.classList.contains('touchDown'));
   assert(!body.classList.contains('touchDown'));
   events[release]({changedTouches:[]});
   assert(!button.classList.contains('touchDown'));
 }
 events.touchstart({touches:[{clientX:20,clientY:50}],target:{closest:()=>null}});
 events.touchend({changedTouches:[{clientX:220,clientY:40}]});
 assert.deepEqual(controls,['toggle','touch','single','toggle']);
 platform.window.mistfallStats('loading',100,false);assert.equal(get('partyGrid').innerHTML,'');
 action('stopGame');assert.equal(controls.length,4);action('endGame');assert.equal(controls.at(-1),'stop');
 platform.window.mistfallHome('');assert(!get('launcher').hidden);
 assert(battery.hidden);
 assert.equal(body.dataset.companion,'false');assert(get('opening').hidden);
 action('showVisuals');click({aspect:'0'});assert.equal(preferences.at(-1)[3],0);
 action('hdPanel');action('chooseTextures');assert.equal(calls.pop(),5);
 info.textures=6;platform.window.mistfallHome('6 textures installed.',true);
 assert.equal(body.dataset.tab,'visuals');
 assert.match(get('modalbody').innerHTML,/6 installed/);
 assert.equal(videoPrefs.at(-1)[8],true);
 click({hd:'0'});assert.equal(videoPrefs.at(-1)[8],false);
 action('chooseTextures');platform.window.mistfallHome('Invalid pack.',false);
 assert.equal(JSON.parse(data.get('mistfall-play')).hd,false);
 action('close');
 click({quality:'3'});action('dualOff');click({preset:'Restored'});action('playNow');
 assert.equal(boots.length,1);assert.match(get('modalbody').innerHTML,/Choose Play original/);action('bootMods');assert.equal(boots.length,2);
 assert.deepEqual(boots[1],[1,platform.Mist.plan(platform.Mist.presets.Restored).entries.flatMap(e=>e.lines).join('+'),false,true,false,false]);
 assert.equal(polls,0);
 assert(!data.get('mistfall-1').includes('enemies'));
 platform.window.mistfallHome('');click({preset:'Original'});
 action('hdPanel');action('armScene');action('close');action('playNow');
 assert.deepEqual(boots.at(-1).slice(-2),[false,true]);
 platform.window.mistfallMode(false,true,false);
 action('hdPanel');
 assert.match(get('modalbody').innerHTML,/No saved previews/);
 action('exportHdReport');action('exportHdReport');action('saveScene');
 assert.equal(reports.length,1);assert.equal(reports[0].gallery.length,0);
 assert(get('hdReportButton').disabled && get('captureNow').disabled);
 platform.window.mistfallReportSaved('cancelled',0);
 assert(!get('hdReportButton').disabled && !get('captureNow').disabled);
 action('saveScene');action('saveScene');action('exportHdReport');assert.equal(reports.length,1);
 assert.equal(controls.filter(c=>c==='capture').length,1);
 platform.window.mistfallScene('No pages');assert.equal(get('sceneNotice').textContent,'No pages');
 action('saveScene');const id='10'.repeat(16);
 screens.push({id,x:768,y:0,bpp:4,draws:130});
 platform.window.mistfallScene('');assert.equal(get('modaltitle').textContent,'Texture gallery');
 click({galleryPage:'0'});action('copyPage');assert.equal(platform.copied,'vram-write-'+id+'.png');action('pageEnhanced');assert.deepEqual(previewed.at(-1).slice(0,2),[id,true]);
 get('pageTag').value='2';get('pageTag').onchange();
 action('togglePage');action('backGrid');action('buildPilot');assert(!installs.length);
 const second='ff'.repeat(16);
 screens.push({id:second,private:'SECRET'}, {id:'invalid/path'});
 action('hdPanel');action('exportHdReport');
 assert.deepEqual(reports[1].gallery,[{id,category:'Buildings',selected:true},{id:second,category:'Unsorted',selected:false}]);
 assert.equal(reports[1].serial,'SCUS-94254');
 assert.equal(reports[1].version,require('./version.json').version);
 assert.equal(reports[1].requested.scale,1);
 assert.equal(reports[1].installedPages,6);
 assert.equal(reports[1].requested.output,'Smart + Sharpen');
 assert.equal(reports[1].requested.adaptive,false);
 assert.doesNotMatch(JSON.stringify(reports[1]),/battery/i);
 assert.doesNotMatch(JSON.stringify(reports[1]),/\.chd|<test>|SECRET|invalid|enemies|party/);
 platform.window.mistfallWritingReport();assert.match(get('hdReportNote').textContent,/Writing/);
 platform.window.mistfallReportSaved('failed',0);assert.match(get('hdReportNote').textContent,/retry/);
 action('exportHdReport');platform.window.mistfallReportSaved('saved',2);
 assert.match(get('hdReportNote').textContent,/ZIP saved · 2/);assert(!get('hdReportButton').disabled);
 platform.window.mistfallHome('');action('hdPanel');action('exportHdReport');assert.equal(reports.length,4);
 assert.match(get('modalbody').innerHTML,/export during play/);
 platform.window.mistfallReportSaved('saved',2);action('gallery');action('buildPilot');
 assert.deepEqual(installs,[id]);platform.window.mistfallHome('Installed',true);
 action('buildRim');assert.equal(builds.length,0);
 screens[0].group=1;screens[1].group=4;
 action('hdPanel');assert.match(get('modalbody').innerHTML,/Build 4× · 2/);
 action('compareRim');const [pageId,ticket]=previewed.at(-1);assert.equal(pageId,id);
 platform.window.mistfallPreview(ticket-1,id,'A');platform.window.mistfallPreview(ticket,id,'B');
 assert.equal(get('rimBefore').src,'data:image/png;base64,A');assert.equal(get('rimAfter').src,'data:image/png;base64,B');
 action('rimNext');platform.window.mistfallPreview(ticket,id,'late');assert.equal(get('rimAfter').src,'data:image/png;base64,B');
 action('rimZoom');assert.equal(get('rimZoom').textContent,'Detail');
 action('hdPanel');click({rimGroup:'4'});assert.match(get('modalbody').innerHTML,/Build 4× · 1/);
 click({rimGroup:'1'});action('buildRim');assert.equal(builds.length,0);
 click({rimGroup:'1'});action('buildRim');action('buildRim');assert.deepEqual(builds,[1]);
 platform.window.mistfallProgress(45);assert.match(get('progressLabel').textContent,/Building Rim Elm 4× · 45%/);
 platform.window.mistfallHome('Installed',true);assert.match(get('modalbody').innerHTML,/1 installed/);
 assert.equal(videoPrefs.at(-1)[8],true);action('close');action('playNow');
 assert.deepEqual(boots.at(-1).slice(-2),[false,false]);

 // Alpha 11 supports automatic pages without a pack, with one texture-only switch.
 platform.window.mistfallHome('');info.textures=0;
 let clearCalls=0;
 const library={saved:29,bytes:47*1048576,limited:false};
 Object.assign(bridge,{automaticInfo:()=>JSON.stringify(library),clearAutomatic:()=>clearCalls++});
 boot();get('opening').onclick();action('showVisuals');click({quality:'1'});click({hd:'1'});
 assert.deepEqual(videoPrefs.at(-1).slice(8),[true,false,true]);
 action('hdPanel');assert.equal(get('autoSaved').textContent,'29 saved pages');
 assert.doesNotMatch(get('modalbody').innerHTML,/data-auto-mode/);
 platform.confirm=()=>false;action('clearAutomatic');assert.equal(clearCalls,0);
 platform.confirm=()=>true;action('clearAutomatic');action('clearAutomatic');assert.equal(clearCalls,1);
 library.saved=library.bytes=0;platform.window.mistfallCleared(true);
 assert.equal(get('autoSaved').textContent,'0 saved pages');
 action('close');info.textures=24;platform.window.mistfallHome('');
 click({preset:'Original'});action('playNow');platform.window.mistfallMode(true,false,false);
 action('hdPanel');assert(get('panelHD').disabled);
 const feedHD=gpu=>platform.window.mistfallStats(snap(['Vahn']),100,{...video,gpu,hd:1,automatic:{
   discovered:37,generated:24,active:12,packActive:5,reused:5,skipped:8,library:{saved:29,bytes:47*1048576}}});
 feedHD(1);assert(!get('panelHD').disabled);assert(!get('textureStrip').hidden);
 assert.deepEqual(['seenNow','madeNow','activeNow','sizeNow','autoReused'].map(id=>get(id).textContent),['37','24','17','47 MiB','5']);
 assert.match(get('autoDetail').textContent,/12 automatic .*5 pack/);
 assert.match(get('modalbody').innerHTML,/data-auto-mode/);
 action('clearAutomatic');assert.equal(clearCalls,1);
 click({autoMode:'0'});assert.deepEqual(videoPrefs.at(-1).slice(8),[true,false,false]);
 click({autoMode:'1'});action('close');
 const enhanced=videoPrefs.at(-1);
 action('foldStats');assert.equal(get('textureStrip').dataset.compact,'true');
 action('boardSettings');click({board:'textures',choice:'3'});assert(get('textureStrip').hidden);
 click({board:'textures',choice:'0'});action('close');assert(!get('textureStrip').hidden);
 assert.equal(get('textureStrip').dataset.compact,'false');
 click({hd:'0'});assert.equal(controls.at(-1),'textures');assert.equal(get('activeNow').textContent,'0');
 assert.deepEqual(videoPrefs.at(-1),[...enhanced.slice(0,8),false,false,true]);
 assert.equal(get('normalTextures').attrs['aria-pressed'],'true');
 click({hd:'1'});feedHD(1);assert.deepEqual(videoPrefs.at(-1),enhanced);
 assert.equal(get('activeNow').textContent,'17');assert.equal(get('hdTextures').attrs['aria-pressed'],'true');
 feedHD(0);assert(get('hdTextures').disabled);assert.equal(get('activeNow').textContent,'0');
 feedHD(1);click({hd:'0'});platform.window.mistfallHome('');boot();
 assert.deepEqual(videoPrefs.at(-1).slice(8),[false,false,true]);

 // Battle recording is opt-in. Exercise the native acknowledgements, including
 // late picker results, without storing any report data in the player profile.
 action('gameSettings');assert.doesNotMatch(get('modalbody').innerHTML,/data-action="battlePanel"/);
 const commands=[],views=[];
 Object.assign(bridge,{battleAction:cmd=>commands.push(cmd),battleView:(id,raw)=>views.push([id,JSON.parse(raw)])});
 const rec=(event,patch={})=>platform.window.mistfallBattle({event,running:false,pictures:false,
   size:0,battles:0,marks:0,shots:0,failures:0,dropped:0,pending:0,...patch});
 boot();get('opening').onclick();action('gameSettings');
 assert.match(get('modalbody').innerHTML,/data-action="battlePanel"/);action('battlePanel');
 assert.equal(get('recData').attrs['aria-pressed'],'true');assert(get('recExport').hidden);
 action('battleExport');action('battleMark');assert.deepEqual(commands,[]);
 action('battlePhotos');assert.equal(get('recPhotos').attrs['aria-pressed'],'true');
 action('battleStart');action('battleStart');assert.deepEqual(commands,['photos']);
 assert(get('recStart').disabled);rec('started',{running:true,pictures:true});
 assert(!get('modal').open);assert(get('battleTools').hidden);
 action('battleMark');assert.equal(commands.length,1); // Armed at home, no game yet.
 click({preset:'Original'});action('playNow');platform.window.mistfallMode(true,false,false);
 assert(!get('battleTools').hidden && !get('battlePin').hidden);
 assert.equal(get('battleOpen').textContent,'REC · Report');
 const raw=JSON.stringify({...fight,enemies:[{hp:30,maxHp:90,turn:'action',name:'Ash Ram'}]});
 platform.window.mistfallStats(raw,100,video);assert.equal(views.length,0);
 // The view must capture the displayed HP even if it differs from the native value.
 get('opponents').children.push({dataset:{health:'ok',turn:'action'},querySelectorAll:selector=>
   selector==='[data-read]'?[{dataset:{read:'current'},textContent:'29'}]:[]});
 const counts={attempts:8,empty:1,repeats:1,best:6};
 platform.window.mistfallStats(raw,100,{...video,portraitCapture:counts},42);
 assert.deepEqual(views[0][1].capture,counts);
 assert.equal(views[0][0],42);assert.equal(views[0][1].board,'battle');
 assert.equal(views[0][1].enemies[0].current,'29');assert.match(views[0][1].scene,/Ash Ram/);
 assert.doesNotMatch(JSON.stringify(views),/\.chd|battery|achievement|SECRET/i);
 get('opponents').children.length=0;
 action('battleMark');action('battleMark');assert.deepEqual(commands,['photos','mark']);
 const result={pictures:true,size:2,battles:1,shots:1,marks:1};
 rec('marked',{...result,running:true});assert(!get('battlePin').disabled);
 action('liveSettings');assert.match(get('modalbody').innerHTML,/data-action="battlePanel"/);
 action('battlePanel');assert(get('recOptions').hidden && !get('recExport').hidden);
 assert.deepEqual(['recFights','recSamples','recMarks','recImages'].map(id=>get(id).textContent),['1','2','1','1']);
 action('battleExport');action('battleExport');assert.deepEqual(commands,['photos','mark','export']);
 assert(get('recExport').disabled);rec('stopped',result);assert(get('battlePin').hidden);
 assert(!get('battleTools').hidden);assert.equal(get('battleOpen').textContent,'Battle report');
 platform.window.mistfallBattleSaved('cancelled');assert.match(get('recMessage').textContent,/cancel/i);
 assert(!get('recExport').disabled && !get('recClear').hidden);
 platform.window.mistfallHome('');action('gameSettings');action('battlePanel');
 assert.equal(get('recSamples').textContent,'2');action('battleExport');
 platform.window.mistfallBattleSaved('writing');assert(get('recClear').disabled);
 platform.window.mistfallBattleSaved('saved');assert.match(get('recMessage').textContent,/ZIP saved/);
 platform.confirm=()=>false;action('battleClear');assert.equal(commands.length,4);
 platform.confirm=()=>true;action('battleClear');assert.equal(commands.at(-1),'clear');rec('cleared');
 assert(!get('recStart').hidden && get('recExport').hidden);
 assert.equal(get('recData').attrs['aria-pressed'],'true');action('battleStart');assert.equal(commands.at(-1),'start');
 rec('started',{running:true});action('battlePanel');action('battleStop');assert.equal(commands.at(-1),'stop');
 rec('stopped',{size:1});platform.confirm=()=>false;action('battleExport');
 assert.equal(commands.at(-1),'stop'); // No encounters detected, declined diagnostics-only export.
 action('close');rec('cleared');platform.window.mistfallMode(true,false,false);
 assert(!get('battleTools').hidden);assert(get('battlePin').hidden);
 assert.equal(get('battleOpen').textContent,'Battle report');
 // Only the local bestiary should remember a foe. Neither profile nor
 // diagnostics persist party data, poses or report contents.
 assert(![...data.entries()].some(([key,value])=>key!=='mistfall-bestiary-us-1'&&value.includes('Ash Ram')));
 const entry=JSON.parse(data.get('mistfall-bestiary-us-1')).find(row=>row.name==='Ash Ram');
 assert.deepEqual(Object.keys(entry).sort(),['high','low','name','seen','wins']);
 assert.equal(entry.high,90);
 action('bestiary');assert.match(get('modalbody').innerHTML,/Ash Ram/);action('close');
 // Results persist through a loading gap. Single-screen observations should
 // feed the same counters without depending on a visible companion.
 const duel=(frames,hp,learned=[])=>({battle:true,frames,gold:10,
   party:[{hero:'Vahn',level:1,exp:100,learned,hp:100,maxHp:180,ap:70,mp:10,maxMp:20}],
   enemies:[{actorId:11,name:'Gimard',hp,maxHp:99}]});
 const prize={result:true,frames:160,gold:25,party:[{hero:'Vahn',level:2,exp:142,learned:[14]}]};
 const field14={...prize,result:false,battle:false,frames:200,enemies:[],
   party:[{...duel(200,0).party[0],...prize.party[0]}]};
 const send14=x=>platform.window.mistfallStats(JSON.stringify(x),100,video);
 platform.window.mistfallHome('');platform.window.mistfallMode(true,false,false);
 assert.equal(body.dataset.combatOpacity,'92');
 action('boardSettings');
 for(const [choice,opacity] of [['0','85'],['2','100'],['4','100'],['1','92']]){
   click({board:'opacity',choice});assert.equal(body.dataset.combatOpacity,opacity);
   assert.equal(JSON.parse(data.get('mistfall-companion')).opacity,[85,92,100].indexOf(+opacity));
 }
 click({board:'motion',choice:'1'});assert.equal(body.dataset.motion,'false');
 click({board:'motion',choice:'0'});assert.equal(body.dataset.motion,'true');action('close');
 send14(duel(10,99));assert(!get('fightClock').hidden);
 send14(duel(70,42,[14]));assert.match(get('artNotice').innerHTML,/Hyper Elbow/);
 action('battleStats');assert.match(get('modalbody').innerHTML,/>57</);action('close');
 send14(duel(130,0,[14]));send14(prize);
 assert.equal(body.dataset.board,'victory');assert(get('emptyLive').hidden);
 for(const value of ['+42','+15','Lv 1 → 2','Hyper Elbow','>99<'])assert(get('victory').innerHTML.includes(value),value);
 platform.window.mistfallStats('loading',100,video);assert(!get('victory').hidden);
 send14(field14);assert(get('victory').hidden&&!get('lastWin').hidden);
 action('lastWin');assert.match(get('modalbody').innerHTML,/Gimard/);action('close');
 const before14=data.get('mistfall-bestiary-us-1');
 platform.window.mistfallHome('');action('gameSettings');action('tryParty');action('demoWin');
 assert.equal(body.dataset.board,'victory');assert.equal(before14,data.get('mistfall-bestiary-us-1'));
 action('dismissWin');assert.equal(body.dataset.board,'battle');
 platform.window.mistfallHome('');platform.window.mistfallMode(false,false,false);
 for(const tick of [duel(10,99),duel(130,0,[14]),prize,field14])platform.window.mistfallObserve(JSON.stringify(tick));
 platform.window.mistfallMode(false,true,false);send14(field14);
 assert(!get('lastWin').hidden);action('lastWin');assert.match(get('modalbody').innerHTML,/\+42/);action('close');
 const wins14=s=>JSON.parse(s).find(e=>e.name==='Gimard').wins;
 assert.equal(wins14(data.get('mistfall-bestiary-us-1')),wins14(before14)+1);
 // Follow an alternate suggestion across dashboard refreshes and partial inputs.
 platform.window.mistfallHome('');platform.window.mistfallMode(true,false,false);
 action('boardSettings');click({board:'combat',choice:'0'});action('close');action('showParty');
 const move15=(frames,entry='',ap=70)=>{
   const x=duel(frames,99,[14]);
   Object.assign(x.party[0],{turn:'command',ap,entry,gauge:180,remaining:180-30*entry.length,
      costs:{L:30,R:30,U:30,D:30}});
   send14(x);
 };
 move15(500);action('turnCombos');click({comboMode:'longest'});action('comboNext');
 const selected=get('comboArrows').attrs['aria-label'].split(' ')[0];
 assert.match(selected,/^[LRUD]{5,6}$/);
 move15(520);assert.equal(get('comboIndex').textContent,'2 / 5');
 for(let i=1;i<=selected.length;i++){
   move15(520+10*i,selected.slice(0,i));
   assert.equal(get('comboArrows').attrs['aria-label'],selected+' · '+i+' entered');
   assert.equal(get('comboArrows').innerHTML.match(/arrow found/g).length,i);
 }
 assert.equal(get('comboHint').textContent,'Ready to confirm');
 move15(610,'',1);assert(get('comboResult').hidden);assert.match(get('comboNote').textContent,/more AP/);
 move15(650,'LR');assert(!get('comboResult').hidden);
 assert.match(get('comboArrows').attrs['aria-label'],/^LR/);
 action('turnCombos');assert(!get('turnList').hidden);


}
console.log('PASS',variant,'bundled UI logic with DOM doubles, downloads, focus filter, profiles, escaping and conflicts.');

}

}
tests().catch(err=>{console.error(err);process.exitCode=1});
