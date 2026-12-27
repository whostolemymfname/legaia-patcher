// DOM and Canvas test doubles for testing the bundled UI logic under Node.
// These do not replace testing rendering or importing on a device.
'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
let thorBackup;
async function tests(){
for(const variant of ['Thor','Solo','Android']) {
const native=variant==='Android',edition=native?'Thor':variant;
const html=fs.readFileSync('dist/Mistfall-'+edition+'.html','utf8');
const all={},events={},data=new Map(),downloads=[];
const dummy=()=>{};
let paths=0;
const ctx={beginPath:dummy,scale:dummy,ellipse:dummy,fillRect:dummy,stroke:dummy,fill:dummy,
 createRadialGradient:()=>({addColorStop:dummy}),createLinearGradient:()=>({addColorStop:dummy})};
function el(name){
 const classes=new Set();
 const out={name,tagName:'BUTTON',dataset:{},attrs:{},classList:{
  toggle:(n,on)=>on?classes.add(n):classes.delete(n),contains:n=>classes.has(n)},
  textContent:'',innerHTML:'',value:'',getContext:()=>ctx,hidden:false,disabled:false,open:false,
  setAttribute(k,v){this.attrs[k]=v},insertAdjacentHTML(where,raw){this.innerHTML+=raw},
  showModal(){this.open=true},close(){this.open=false},scrollTo:dummy,
  appendChild:dummy,click(){downloads.push(this.download)},remove:dummy,focus:dummy
 };return out;
}
for(const match of html.split('<script>')[0].matchAll(/\bid="([^"]+)"/g))all[match[1]]=el(match[1]);
for(const id of ['out','scope','modalmsg','exportLabel'])all[id]=el(id);
const get=id=>{assert.ok(all[id],'Missing element '+id);return all[id]};
const tabs=['patches','mods','profiles','arts'].map(tab=>Object.assign(el(tab),{dataset:{tab}}));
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
 const href='https://github.com/whostolemymfname/mistfall-legaia-patcher/blob/main/dist/Mistfall.apk?raw=true';
 assert(get('modalbody').innerHTML.includes(href));
 events.click({isTrusted:true,target:{closest:q=>q==='a[href]'?{href}:null},preventDefault:dummy});
 assert.equal(platform.href,href);
}else assert(get('modalbody').innerHTML.includes('blob/main/dist/Mistfall-'+edition+'.html?raw=true'));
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
console.log('PASS',variant,'bundled UI logic with DOM doubles, downloads, focus filter, profiles, escaping and conflicts.');

}

}
tests().catch(err=>{console.error(err);process.exitCode=1});
