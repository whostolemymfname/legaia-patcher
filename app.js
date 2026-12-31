(() => {
'use strict';
const $=id=>document.getElementById(id);
const esc=x=>String(x).replace(/[<>&"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const icon=MistIcons.svg;
document.querySelectorAll('[data-icon]').forEach(el=>{
 const mono=el.classList.contains('gold')||el.id==='pinned';
 el.insertAdjacentHTML('afterbegin',icon(el.dataset.icon,mono));
});
let s={...Mist.presets.Restored},mods=[],page='patches',format='cht',single='',hero='Vahn',seq='',stars=[],profiles=[],persist=true;
const edition='@EDITION@',version='@VERSION@';
const project='https://github.com/whostolemymfname/mistfall-legaia-patcher';
const stable=project+'/blob/@BRANCH@/';
const raw=project+'/raw/refs/heads/@BRANCH@/dist/';
const android=window.MistfallAndroid;
const integrated=!!android&&typeof android.playerInfo==='function';
if(integrated)s={...Mist.presets.Original};
const apk=raw+'Mistfall.apk';
const canUpdate=integrated&&typeof android.updateInfo==='function'&&typeof android.updateAction==='function';
function refreshUpdate(){
 if(!canUpdate||!$('modal').open||$('modaltitle').textContent!=='Updates')return;
 const info=JSON.parse(android.updateInfo());
 const {state,percent,message}=info;
 const button=$('getUpdate'),progress=$('updateMeter');
 const action=state==='available'?'download':['permission','ready'].includes(state)?'install':'check';
 const busy=['checking','downloading','installing'].includes(state);
 $('updateMessage').textContent=message;
 progress.hidden=state!=='downloading';
 if(percent)progress.value=percent;else if(!progress.hidden)progress.removeAttribute('value');
 button.disabled=busy;
 button.dataset.step=action;
 button.textContent=({current:'Check again',checking:'Checking…',downloading:percent?'Downloading · '+percent+'%':'Downloading…',
   installing:'Installing…',ready:'Install update',permission:'Open Android settings',available:'Download update',
   error:'Try again'})[state]||'Check for updates';
}
window.mistfallUpdate=refreshUpdate;
function updates(){
 modal('Updates',`<div class="between"><strong>Mistfall</strong><span class="pill">Installed v${version}</span></div>
 ${canUpdate?`<section class="updateControls">
 <p role="status" id="updateMessage"></p>
 <progress id="updateMeter" max="100" hidden></progress>
 <button class="gold wide" id="getUpdate" data-action="updateStep">Check for updates</button>
 <p class="quiet">Mistfall verifies the download. Android asks you to approve the installation.</p>
 <a href="${apk}" target="_blank" rel="noopener noreferrer">Download in browser ↗</a> · <a href="${stable}CHANGELOG.md" target="_blank" rel="noopener noreferrer">Version history</a></section>`:
 `<a class="gold wide" href="${apk}" target="_blank" rel="noopener noreferrer">${icon('download',true)} Get Mistfall for Android</a>
 <p class="quiet"><a href="${stable}CHANGELOG.md" target="_blank" rel="noopener noreferrer">Version history</a></p>`}
 <section class="updatebox"><h3>Keep your settings</h3>
 <p>Back up your patch choices, profiles, mods and starred Arts before switching devices.</p>
 <div class="inline flow"><button class="outline" data-action="backup">${icon('download')} Back up</button><button class="ghost" data-action="restore">${icon('upload')} Restore</button></div>
 <p class="quiet" id="modalmsg" role="status"></p>
 <p class="quiet">${canUpdate?'Install over Mistfall. Use Settings → Export card for a separate save backup.':'If GitHub shows a preview, tap Download raw file. Your CHD and DuckStation settings stay as they are.'}</p></section>`);
 if(canUpdate){
   refreshUpdate();
   if(!live&&!importing&&!launchPending&&['idle','current','error'].includes(JSON.parse(android.updateInfo()).state))android.updateAction('check');
 }
}
function backup(){
 const raw=JSON.stringify({mistfallBackup:1,serial:Mist.serial,version,edition,active:Mist.profile(s,mods),profiles,stars});
 download(raw,'Mistfall-backup-'+version+'.json','application/json');
 if(!android)$('modalmsg').textContent='Keep the JSON from Downloads until you have restored it in the new build.';
}
function restoreLibrary(raw){
 const x=JSON.parse(raw);
 const bad=()=>{throw Error('Choose a complete SCUS-94254 backup made in Updates.')};
 if(!x||x.mistfallBackup!==1||x.serial!==Mist.serial||!Array.isArray(x.profiles)||x.profiles.length>20||!Array.isArray(x.stars)||x.stars.length>60)bad();
 const active=Mist.readProfile(x.active);
 const seen=new Set();
 const next=x.profiles.map(p=>{
   if(!p||typeof p.name!=='string'||!p.name.trim()||p.name.length>40||seen.has(p.name.toLowerCase()))bad();
   seen.add(p.name.toLowerCase());
   const item=Mist.readProfile(p.raw);
   return {name:p.name,raw:Mist.profile(item.settings,item.mods)};
 });
 const valid=new Set(Object.entries(Arts).flatMap(([n,list])=>list.map(a=>n+':'+a[1])));
 if(!x.stars.every(star=>valid.has(star))||new Set(x.stars).size!==x.stars.length)bad();
 if(!confirm('Replace your current choices, '+profiles.length+' saved profiles and favorites with the backup ('+next.length+' profiles, '+x.stars.length+' favorites)? Only restore a backup you trust.'))return;
 profiles=next;stars=x.stars;s=active.settings;mods=active.mods;
 store();render();if(page==='arts')renderArts();
 $('modal').close();toast(persist?'Backup restored. Review enabled mods before export.':'Loaded for this session. Keep your backup.');
}
let pinnedOnly=false,returnTab='patches',returnY=0;
function quickArts(){
 returnY=window.scrollY||0;returnTab=page;switchTab('arts');window.scrollTo(0,0);
}
function returnEditor(){
 focusMode(false);switchTab(returnTab);window.scrollTo(0,returnY)
}
function pinned(){
 pinnedOnly=!pinnedOnly;
 $('pinned').setAttribute('aria-pressed',String(pinnedOnly));renderArts();
}


const notes={
 Restored:'Keep the original battles and restore the higher EXP and gold payouts.',
 Explorer:'Earn more per battle and encounter fewer enemies. You may still need to train.',
 Challenge:'Reduce battle EXP and gain only 16 AP from Spirit. Includes experimental codes.',
 Original:integrated?'No patches. Play with the original game rules.':'All built-in patches are off in the editor. Clear any linked codes, disable older entries and restart the game.',
 Custom:integrated?'Changes apply when you tap Play patched. Save a profile to reuse this set.':'Your custom combination. Save it in Profiles or export it for DuckStation.'
};
const hints={
 exp:'US default. The game removes a quarter of the base EXP pool.',
 gold:'US default. The game halves gold again before paying it out.',
 enc:'Use the normal encounter rate for each area.',
 ap:'Spirit adds 32 AP before equipment bonuses.',
 save:'Use the usual save points and world map.',
 wallet:'Earn and spend gold normally.',casino:'Win and spend coins normally.',fish:'Earn and spend points normally.'
};
const actions={}; let toastTimer;
function toast(t){clearTimeout(toastTimer);$('toast').textContent=t;$('toast').hidden=false;toastTimer=setTimeout(()=>$('toast').hidden=true,4500)}
function modal(title,html){$('modaltitle').textContent=title;$('modalbody').innerHTML=html;if(!$('modal').open)$('modal').showModal();$('modal').scrollTop=0}
function error(e){const t=e.message||String(e);if($('modal').open&&$('modalmsg'))$('modalmsg').textContent=t;else toast(t)}
let saving='',copyingPage=false;
function report(message){
 if($('modal').open&&$('modalmsg'))$('modalmsg').textContent=message;else toast(message);
}
if(android){
 document.body.dataset.platform='android';
 window.mistfallBack=()=>{
   if(job)return true;
   if(integrated&&!$('modal').open){if(page==='party'&&!example)return false;example=false;switchTab('party');return true}
   if($('modal').open)$('modal').close();
   else if(document.body.classList.contains('focus')){if(page==='party'||page==='visuals')openEditor();else focusMode(false)}
   else if(page!=='patches'){switchTab('patches');window.scrollTo(0,0)}
   else return false;
   return true;
 };
 window.mistfallSaved=result=>{
   const name=saving;saving='';
   if(result==='cancelled')return report('Save cancelled.');
   if(name==='Mistfall-textures.csv'||name==='Mistfall-activity.csv')return report(result==='saved'?'Saved '+name+'.':'Could not save the scan. Try Downloads.');
   if(result!=='saved')return report('Could not save. Try Downloads or use Copy for your codes.');
   if(name.endsWith('.opt'))return report('Saved. Check the filename and reopen the game in SwanStation.');
   if(name.endsWith('.json'))return report('Saved '+name+'. Keep this copy private.');
   if(!$('modal').open){
     modal('Ready for DuckStation',`<p class="pill">${icon('shield')} Saved</p><h3>${esc(name)}</h3>
      <p>In DuckStation open Legend of Legaia → Cheats → Import. Pick the file you saved and enable the new entries.</p>
      <p class="quiet">Disable older entries first. Restart the game and load a normal memory-card save. If you need text codes, tap Review → Text → Copy.</p>
      <div class="inline flow"><button class="gold" data-action="close">Done</button><button class="outline" data-action="savedArts">${icon('swords')} Lower screen Arts</button></div>`);
   }else report('Saved. In DuckStation, import the file and enable your entries.');
 };
 window.mistfallCopied=ok=>{
   if(copyingPage){copyingPage=false;return report(ok?'Page filename copied.':'Could not copy the page filename.')}
   report(ok?'Copied. Paste into DuckStation’s import box.':'Could not copy. Select the preview and choose Copy.');
 };
}
// The native bridge owns the folder grant. Backups and HTML exports never carry it.
const supportsBeta=!integrated&&android&&typeof android.linkedFolder==='function';
let linked=supportsBeta?android.linkedFolder():'',job=null,verified='';
const syncFile='SCUS-94254-Mistfall.cht';
const advanced=()=>s.ap!=='stock'||mods.some(m=>m.enabled)||Mist.groups.some(g=>g.caution&&s[g.id]!=='stock');
const syncWarning=`<p class="quiet betaNotice">Close the game before applying. Start from the CHD and load a normal memory-card save. Resume states can keep old codes active.</p>`;
const enableTip=`<p>In Legaia’s <b>Cheats</b>, disable old Mistfall entries, enable cheats and select <b>Mistfall → Active profile</b> once. Check it again if you switch back from Original.</p>`;
function betaSetup(){
 if(!supportsBeta||job)return;
 if(!linked){
   modal('Link DuckStation Beta',`<div class="pill">One-time setup · SCUS-94254</div>
    <ol>
     <li>Back up DuckStation with <b>Transfer Data</b> and close the game.</li>
     <li>In DuckStation’s main <b>Settings → Folders → Cheats</b>, tap <b>Choose New Location</b>. Create a local folder such as <b>Documents / Legaia Cheats</b>. Choose <b>Copy Files</b> to keep your originals.</li>
     <li>Return here, tap <b>Choose Cheats folder</b> and select that same folder. Use the Cheats folder, not Patches or your games folder.</li>
    </ol>
    <button class="gold wide" data-action="chooseFolder">${icon('folder',true)} Choose Cheats folder</button>
    <div class="betaActions"><button class="outline" data-action="launch">Open DuckStation</button><button class="ghost" data-action="close">Keep manual export</button></div>
    <p class="quiet">Folder changes are experimental in DuckStation Beta. Mistfall can’t check which folder the emulator uses. If Folders is missing, keep using Save .cht.</p>`);
   return;
 }
 const {entries,errors}=Mist.plan(s,mods);
 const ready=entries.length&&!errors.length;
 modal('DuckStation Beta',`<span class="pill">Linked Cheats folder</span>
   <h3 class="betaFile">${icon('folder')} ${esc(linked)}</h3>
   <p>Apply writes <b>${esc(syncFile)}</b> with your current choices. No import needed.</p>
   ${enableTip}${syncWarning}
   ${ready?`<div class="betaActions"><button class="gold" data-action="apply">Apply &amp; launch</button><button class="outline" data-action="applyOnly">Apply only</button></div>`
    :errors.length?'<p class="warn">Resolve conflicts before applying.</p>':'<p>Original selected. Turn off Mistfall to clear the linked codes.</p>'}
   <div class="betaActions"><button class="ghost" data-action="clearBeta">Turn off Mistfall</button><button class="ghost" data-action="launch">Open DuckStation</button></div>
   <div class="betaActions"><button class="plain" data-action="chooseFolder">Change folder</button><button class="plain" data-action="unlinkBeta">Unlink</button></div>
   <p class="quiet">Changing or unlinking folders leaves files in place. Turn off Mistfall first to clear the old codes. Use Export for a manual copy.</p>`);
}
function beginSync(kind,text='',launch=false){
 if(job||!supportsBeta||saving)return;
 job={kind,text,launch};
 renderSummary();
 try{
   if(kind==='link')android.linkBeta();
   else if(kind==='unlink')android.unlinkBeta();
   else android.applyBeta(text);
 }catch(e){window.mistfallSync('failed')}
}
function chooseFolder(){
 if(linked&&!confirm('Leave existing codes in the current folder and choose another folder?'))return;
 beginSync('link');
}
function unlinkBeta(){
 if(linked&&confirm('Release folder access? Existing codes stay in place. To clear them first, cancel and tap Turn off Mistfall.'))beginSync('unlink');
}
function clearBeta(){
 if(!linked||job)return;
 if(confirm('Clear the linked Mistfall codes and select Original? Your other cheat files and saved profiles will stay in place.')){
   beginSync('clear',Mist.linkedOutput(Mist.base));
 }
}
function applyBeta(launch,reviewed=false){
 if(!linked||job)return;
 const {entries,errors}=Mist.plan(s,mods);
 if(errors.length){review();return}
 if(!entries.length){clearBeta();return}
 if(!reviewed&&advanced()){
   modal('Review before applying',`<div class="pill">All selected changes</div>
    ${$('selection').innerHTML}
    ${s.ap!=='stock'?'<p class="warn">Experimental Spirit AP requires A0 comparisons.</p>':''}
    ${mods.some(m=>m.enabled)?'<p class="warn">Includes custom codes. Use only trusted codes for SCUS-94254.</p>':''}
    ${Mist.groups.some(g=>g.caution&&s[g.id]!=='stock')?'<p class="warn">Saving and currency changes can persist on your card. Use a spare save.</p>':''}
    ${syncWarning}
    <div class="betaActions"><button class="gold" data-action="${launch?'confirmLaunch':'confirmOnly'}">${launch?'Apply &amp; launch':'Apply only'}</button>
    <button class="ghost" data-action="close">Cancel</button></div>`);
   return;
 }
 beginSync('apply',Mist.linkedOutput(s,mods),launch);
}
function renderBeta(n,conflict){
 if(!supportsBeta)return;
 const active=Boolean(linked);
 document.body.dataset.linked=String(active);
 $('betaBar').hidden=false;
 $('betaBar').disabled=!!job;
 $('betaTitle').textContent=active?'DuckStation Beta linked':'Link DuckStation Beta';
 $('betaControl').textContent=active?'Manage':'Set up';
 const matches=verified&&!conflict&&verified===Mist.linkedOutput(s,mods);
 $('betaStatus').textContent=job?'Working…':active?(matches?(n?'File verified':'File cleared'):verified?'Changes pending':'Cheats folder')+' · '+linked:'Apply directly with a shared Cheats folder';
 for(const id of ['apply','mobileApply']){
   $(id).hidden=!active||conflict;
   $(id).disabled=!!job;
   $(id).textContent=job?'Working…':n?'Apply & launch':'Turn off Mistfall';
 }
 if(active){
   $('mobileSub').textContent=conflict?'Review your set':matches?(n?'File verified':'File cleared'):'DuckStation Beta';
   $('saveNow').hidden=$('mobileSave').hidden=true;
   for(const id of ['review','mobileReview']){
     const b=$(id);
     b.hidden=!n&&!conflict;
     b.disabled=!!job;
     b.textContent=conflict?'View conflicts':'Export';
     b.classList.toggle('gold',conflict);
     b.classList.toggle('outline',!conflict);
   }
 }else $('review').hidden=$('mobileReview').hidden=false;
}
if(supportsBeta)window.mistfallSync=result=>{
 const done=job;
 job=null;
 linked=android.linkedFolder();
 if(result==='linked'||result==='unlinked')verified='';
 if(result==='cleared')preset('Original');
 if(result==='applied'||result==='cleared')verified=done?.text||'';
 renderSummary();
 if(result==='cancelled')return;
 if(result==='linked'){betaSetup();return}
 if(result==='unlinked'){
   $('modal').close();toast('Folder unlinked. Manual export is available.');return;
 }
 if(result==='cleared'){
   modal('Mistfall turned off',`<p>There are no active codes in Mistfall’s linked file. Disable any older imports separately. Saved progress stays on your card.</p>${syncWarning}
    <div class="betaActions"><button class="gold" data-action="close">Done</button><button class="outline" data-action="launch">Open DuckStation</button></div>`);
   return;
 }
 if(result==='applied'){
   $('modal').close();
   if(done?.launch){toast('File verified. Check Active profile in DuckStation.');android.launchDuckStation()}
   else modal('Cheat file verified',`${enableTip}${syncWarning}
     <div class="betaActions"><button class="gold" data-action="launch">Open DuckStation</button><button class="outline" data-action="savedArts">Lower screen Arts</button></div>`);
   return;
 }
 verified='';renderSummary();
 const messages={
   occupied:'A different file already uses this name. Mistfall left it untouched. Back it up outside the Cheats folder before trying again.',
   edited:'The linked file differs from the last verified copy. Mistfall left it untouched. Back it up outside the folder, or reapply the exact previous profile.',
   recovery:'The write failed and the previous file could not be verified. Disable Active profile in DuckStation. Check the file and restore your backup before playing.',
   invalid:'Mistfall could not validate this profile. Review your changes and try again.',
   denied:'Read and write access is missing. Choose the same local Cheats folder again and allow access.',
   failed:'Mistfall could not complete the operation. Check your folder and available space. Try linking a local folder or use manual export.'
 };
 modal('Check the Cheats folder',`<h3 class="betaFile">${syncFile}</h3><p role="alert">${messages[result]||messages.failed}</p>
   <div class="betaActions"><button class="outline" data-action="betaSetup">Folder settings</button><button class="ghost" data-action="close">Close</button></div>`);
};
Object.assign(actions,{betaSetup,chooseFolder,unlinkBeta,clearBeta,
 launch:()=>android.launchDuckStation(),apply:()=>applyBeta(true),applyOnly:()=>applyBeta(false),
 confirmLaunch:()=>applyBeta(true,true),confirmOnly:()=>applyBeta(false,true)});

function download(text,name,type='text/plain'){
 if(android){
   if(saving)return report('A save is already in progress.');
   saving=name;
   try{android.save(name,text)}catch(e){saving='';throw e}
   return;
 }
 const url=URL.createObjectURL(new Blob([text],{type})),a=document.createElement('a');
 a.href=url;a.download=name;document.body.appendChild(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),60000);
}
function store(){
 try{localStorage.setItem('mistfall-1',JSON.stringify({stars,profiles,active:android?Mist.profile(s,mods):undefined}));persist=true}
 catch{persist=false}
 $('storage').textContent=persist?(android?'Choices and favorites save automatically on this device. Use Updates → Back up before uninstalling.':'Saved profiles live in this browser. Export JSON before moving this file or clearing browser data.'):'Local storage is unavailable. Export JSON before closing.';
}
try{
 const data=JSON.parse(localStorage.getItem('mistfall-1')||'{}');
 if(android&&data.active){
   try{const saved=Mist.readProfile(data.active);s=saved.settings;mods=saved.mods}catch{toast('The last patch set could not be read. Using defaults.')}
 }
 if(Array.isArray(data.stars))stars=data.stars.filter(x=>typeof x==='string');
 if(Array.isArray(data.profiles))profiles=data.profiles.filter(p=>{
    try{Mist.readProfile(p.raw);return typeof p.name==='string'&&p.name.length<=40}catch{return false}
 });
}catch{persist=false}
store();
const opt=(g)=>g.opts.find(t=>t[0]===s[g.id]);
const same=(a,b)=>Object.keys(Mist.base).every(id=>a[id]===b[id]);
function renderControls(){
 const active=mods.some(m=>m.enabled)?'Custom':Object.keys(Mist.presets).find(n=>same(s,Mist.presets[n]))||'Custom';
 $('presets').innerHTML=Object.keys(Mist.presets).map((n,i)=>`<button data-preset="${n}" aria-pressed="${active===n}">${icon(['leaf','compass','swords','disc'][i])}${n}</button>`).join('');
 $('presetNote').textContent=notes[active];
 const template=g=>`<div class="setting">
  <span class="symbol">${icon(g.icon)}</span><h3 id="label-${g.id}">${g.name}${g.lab?'<span class="tag">Experimental</span>':''}</h3>
  <div role="group" aria-labelledby="label-${g.id}" class="choice">${g.opts.map(([v,l])=>`<button aria-pressed="${s[g.id]===v}" data-opt="${g.id}" data-val="${v}">${l}</button>`).join('')}</div>
  <p>${s[g.id]==='stock'?hints[g.id]:opt(g)[2]}</p>
 </div>`;
 $('settings').innerHTML=Mist.groups.filter(g=>!g.caution).map(template).join('');
 $('extras').innerHTML=Mist.groups.filter(g=>g.caution).map(template).join('');
}
function renderSummary(){
 if(android)store();
 const {entries,errors}=Mist.plan(s,mods);
 const n=entries.length,t=n+' patch'+(n===1?'':'es');
 $('total').textContent=n+' selected';
 $('selection').innerHTML=entries.map(e=>`<div class="entry"><span>${esc(e.title)}</span><strong>${esc(e.label)}</strong></div>`).join('')||'<p>No changes selected.</p>';
 const {exp,gold}=Mist.sample(s);
 $('sample').innerHTML=`<div class="tiny">Example battle</div><div class="stats"><div><small>EXP per hero</small><p>300 → <b>${exp}</b></p></div><div><small>Gold earned</small><p>200 → <b>${gold}</b></p></div></div><p class="quiet">Three heroes, no bonuses. Shows built-in reward settings only.</p>`;
 $('warning').innerHTML=errors.map(t=>`<p class="warn">${esc(t)}</p>`).join('');
 $('mobileTitle').textContent=errors.length?'Conflict found':t;
 $('mobileSub').textContent=errors.length?'Review your set':'SCUS-94254 · USA';
 $('review').disabled=$('mobileReview').disabled=!n;
 if(android){
   const quick=!!n&&!errors.length&&!advanced();
   $('saveNow').hidden=$('mobileSave').hidden=!quick;
   for(const id of ['review','mobileReview']){
     const b=$(id);
     b.classList.toggle('gold',!quick);
     b.classList.toggle('outline',quick);
     b.textContent=quick?'Review':errors.length?'View conflicts':'Review & save';
   }
 }
 renderBeta(n,errors.length>0);
 if(integrated){
   $('saveNow').hidden=$('mobileSave').hidden=true;
   $('mobileSub').textContent=errors.length?'Review your set':'Applies on launch';
   for(const id of ['review','mobileReview']){
     const el=$(id);el.hidden=false;el.disabled=false;
     el.dataset.action=errors.length?'review':'showParty';
     el.classList.toggle('gold',true);el.classList.toggle('outline',false);
     el.textContent=errors.length?'View conflicts':'Back to Play';
   }
 }
 $('modcount').textContent=mods.length?'('+mods.length+')':'';
}
function renderMods(){
 $('modlist').innerHTML=mods.map((m,i)=>`<div class="panel card"><div class="between"><strong>${esc(m.name)}</strong><button class="switch ghost" data-toggle="${i}" aria-pressed="${m.enabled}">${m.enabled?'Enabled':'Disabled'}</button></div><div class="between"><details><summary>${m.lines.length} code line(s)</summary><pre>${esc(m.lines.join('\n'))}</pre></details><button aria-label="Remove ${esc(m.name)}" class="iconbtn" data-rmmod="${i}">${icon('remove')}</button></div></div>`).join('');
}
function renderProfiles(){
 $('profilelist').innerHTML=profiles.map((p,i)=>{const x=Mist.readProfile(p.raw);return `<div class="panel card"><div class="between"><div><h3>${esc(p.name)}</h3><p class="quiet">${Mist.plan(x.settings,x.mods).entries.length} selected · ${x.mods.length} imported mods</p></div><div class="inline"><button class="outline" data-load="${i}">Load</button><button class="iconbtn" aria-label="Delete ${esc(p.name)}" data-delete="${i}">${icon('remove')}</button></div></div></div>`}).join('')||'<p class="quiet">No saved profiles yet.</p>';
}
function render(){renderControls();renderSummary();renderMods();renderProfiles()}
function switchTab(tab){
 page=tab;
 if(live)syncMotion();
 document.body.dataset.tab=tab;
 document.querySelectorAll('[data-tab]').forEach(b=>{if(b.tagName==='BUTTON'){const on=b.dataset.tab===tab;b.setAttribute('aria-pressed',String(on));$(b.dataset.tab).hidden=!on}});
 $('goParty').setAttribute('aria-pressed',String(tab==='party'));
 $('goArts').setAttribute('aria-pressed',String(tab==='arts'));
 if(tab==='arts')renderArts();
 $('goVisuals').setAttribute('aria-pressed',String(tab==='visuals'));
 if(tab==='party'){focusMode(true);drawParty()}
 if(tab==='visuals'){focusMode(true);drawVisuals()}
 watchCard();
}
function focusMode(on){
 if(live)on=true;
 document.body.classList.toggle('focus',on);
 $('focus').innerHTML=icon(on?'x':'expand')+(on?'Exit':'Focus');
 window.scrollTo(0,0);
}
// Companion data never enters the editor profiles or backup JSON.
const cardBridge=!integrated&&android&&typeof android.partyCard==='function';
let linkedCard=cardBridge&&android.hasCard(),busyCard='',records=[],picked=0,example=false;
let live=false,frame=null,cardTimer;
let cardMessage='',temporary=false,waitingRecords=null;
let shownTime='',shownGold;
const tracker=Companion.create(),dashboard=MistDashboard.create($('partyGrid'),$('opponents'),icon,esc);
let demoFrame=null,deltaTimer,inspected=null;
let turnHero='',turnKey='',turnInfo=null;
const learningText=known=>known==null?'':known?'✓ Learned':'Unlearned';
let showChains=false,goal='power',suggestions=null,choice=0;
function displayChain(){
 const {choices,prefix,note,slots}=suggestions;
 const item=choices[choice];
 $('comboResult').hidden=!item;
 $('comboNote').hidden=!!item;
 $('comboNote').textContent=note;
 delete turnInfo.chain;
 for(const mode of MistCombat.goals)$('goal-'+mode).setAttribute('aria-pressed',String(mode===goal));
 if(!item)return;
 const {combo,moves,fresh,finisher,price,shared}=item;
 const count=moves.length;
 $('comboAP').textContent=price+' AP · '+(suggestions.ap-price)+' left';
 $('comboSummary').textContent=count+' Art'+(count===1?'':'s')+' · '+combo.length+' inputs';
 $('comboNames').innerHTML=moves.map(name=>fresh.includes(name)?
   '<strong>'+esc(name)+'</strong>':esc(name)).join(' <span>›</span> ');
 const ribbon=$('comboArrows');
 ribbon.innerHTML=digits(combo,prefix.length);
 ribbon.setAttribute('aria-label',combo+' · '+prefix.length+' entered');
 $('comboHint').textContent=prefix.length===combo.length?'Ready to confirm':
   finisher?'Super · '+finisher:
   goal==='learn'?fresh.length+' new · highlighted in gold':
   shared?shared+' shared '+(shared===1?'arrow':'arrows'):
   count===1&&slots<5?'Try Spirit for more room':
   goal==='value'?'Estimated power per AP':goal==='power'?'Estimated power':'Enter in order';
 $('comboIndex').textContent=(choice+1)+' / '+choices.length;
 $('comboPrev').disabled=$('comboNext').disabled=choices.length<2;
 turnInfo.chain={goal,combo,price};
}
function drawChains(m,prefix){
 // HP, portraits and the battle clock change much more often than this
 // fighter's input budget. Avoid rerunning the search on those updates.
 const key=JSON.stringify([m.hero,m.ap,m.gauge,m.baseGauge,m.costs,m.blocked,m.halfAP,
    m.hyper,m.miracle,m.learned,m.artPower,m.turn,m.entry,m.remaining,goal,stars]);
 if(suggestions?.key===key){
   if(!turnInfo.chain&&suggestions.choices.length)displayChain();
   return;
 }
 const previous=suggestions?.hero===m.hero&&suggestions.goal===goal&&prefix&&
   prefix.startsWith(suggestions.prefix)?suggestions.choices[choice]:null;
 const plan=MistCombat.chains(m,Arts,stars,goal);
 const choices=plan.choices.slice(0,5);
 // Keep a chosen route in view as the player types it. Diverging from
 // its arrows immediately chooses the best legal continuation.
 const keep=previous&&plan.choices.find(x=>x.combo===previous.combo);
 if(keep&&!choices.includes(keep))choices[choices.length-1]=keep;
 choice=keep?choices.indexOf(keep):0;
 suggestions={...plan,choices,key,goal,hero:m.hero,ap:m.ap};
 displayChain();
}
function changeChoice(delta){
 const n=suggestions?.choices.length;
 if(n){choice=(choice+delta+n)%n;displayChain()}
}
Object.assign(actions,{
 turnCombos:()=>{showChains=!showChains;turnKey='';suggestions=null;drawTurn(activeParty())},
 comboPrev:()=>changeChoice(-1),comboNext:()=>changeChoice(1),
 comboHelp:()=>modal('Combo Builder',`<p>Pick a goal, then browse suggestions with ‹ and ›. Enter the arrows once from left to right in the game. Shared directions appear once. Mint arrows are already entered. Gold Art names are unlearned.</p>
 <p><b>Power</b> estimates attack strength from strike power and typical hits. Enemy defense, misses and equipment can change the result.</p>
 <p><b>Save AP</b> favors estimated power per AP. <b>Learn</b> seeks new Arts. <b>Longest</b> prioritizes the number of Arts, then the number of inputs.</p>
 <p>AP left assumes you pay the listed costs. The planner ignores possible AP gains during the attack. Use Spirit for more room. A Super needs its component Arts learned and the right ending.</p>
 <button class="gold wide" data-action="close">Done</button>`)
});
function drawTurn(data){
 const m=MistCombat.fighter(data,turnHero);
 turnHero=m?.hero||'';
 const show=!!m&&board.combat===0;
 document.body.dataset.tactics=String(show);
 $('turnArts').hidden=!show;
 if(!show){turnKey='';turnInfo=suggestions=null;return}
 const plan=MistCombat.plan(m,Arts,stars);
 const owner=m.name||m.hero;
 const key=JSON.stringify([m.hero,owner,m.ap,plan]);
 if(turnKey===key){if(showChains)drawChains(m,plan.prefix);return}
 const reset=turnInfo?.hero!==m.hero||turnInfo?.prefix!==plan.prefix;
 turnKey=key;
 const {moves,boosted,slots,prefix,note}=plan;
 turnInfo={hero:m.hero,boosted,slots,prefix,moves:moves.map(x=>x.combo),
   learned:Array.isArray(m.learned)?moves.filter(x=>x.learned).map(x=>x.combo):null};
 $('turnArts').dataset.charged=String(boosted);
 $('artOwner').textContent=owner+' · '+moves.length+(moves.length===1?' Art':' Arts');
 $('artSpace').textContent=[m.ap==null?'':m.ap+' AP',boosted?'Spirit':'',
   slots==null?'':'Up to '+slots+(slots===1?' input':' inputs')].filter(Boolean).join(' · ');
 $('allMoves').dataset.artsFor=m.hero;
 $('comboView').hidden=!showChains;
 $('turnCombos').setAttribute('aria-pressed',String(showChains));
 $('turnCombos').textContent=showChains?'Singles':'Combos';
 $('turnArts').dataset.combos=String(showChains);
 if(showChains){
   $('turnList').hidden=$('turnNote').hidden=true;
   $('artOwner').textContent=owner+(m.ap==null?'':' · '+m.ap+' AP');
   $('artSpace').textContent=[boosted?'Spirit':'',slots==null?'Checking bar':slots+' inputs'].filter(Boolean).join(' · ');
   drawChains(m,prefix);
   return;
 }
 $('turnNote').textContent=note;
 $('turnNote').hidden=!note;
 const list=$('turnList');
 list.hidden=!moves.length;
 list.innerHTML=moves.map(x=>`<div class="turnMove" data-kind="${x.kind}">
   <div><b>${x.favorite?'<span class="favMark">★</span> ':''}${esc(x.name)}</b><strong>${x.price} AP</strong></div>
   <div class="path"><span class="turnArrows" aria-label="${x.combo}">${digits(x.combo,prefix.length)}</span>
     ${x.learned==null?'':`<span class="learning" data-known="${x.learned}">${learningText(x.learned)}</span>`}</div>
 </div>`).join('');
 if(reset)list.scrollTop=0;
}
function inspectUnit(key){
 const data=activeParty();
 if(!data)return;
 const enemy=/^[0-4]$/.test(key);
 const unit=enemy?data.enemies[+key]:data.party.find(m=>m.hero===key);
 if(!unit)return;
 inspected={key,enemy,battle:data.battle,actorId:unit.actorId};
 modal('Combatant details',`<div id="unitStats"></div><button class="gold wide" data-action="close">Done</button>`);
 updateUnit(data);
}
function updateUnit(data){
 if(!inspected||!$('modal').open||$('modaltitle').textContent!=='Combatant details')return;
 const {key,enemy,battle,actorId}=inspected;
 const unit=enemy?data?.enemies[+key]:data?.party.find(m=>m.hero===key);
 if(!unit||unit.actorId!==actorId||data.battle!==battle){inspected=null;$('modal').close();return}
 const tags=MistDashboard.conditions(unit);
 const name=unit.name||unit.hero||'Foe '+(+key+1);
 const title=unit.name&&enemy?name+' · Foe '+(+key+1):name;
 const state=unit.hp===0?'KO':unit.turn==='command'?'Choosing a command':unit.turn==='action'?'Acting':'';
 const row=(k,v)=>`<div class="between"><span>${k}</span><b>${esc(v)}</b></div>`;
 const portrait=enemy?MistDashboard.portrait(unit):'';
 const entry=live&&enemy?bestiary.lookup(unit.name):null;
 const count=enemy?MistDashboard.poseCount(unit):0;
 const lock=count>1?MistDashboard.portraitLock():null;
 const comparison=m=>(m.before.peak/100).toFixed(2)+' → '+(m.after.peak/100).toFixed(2)+' px';
 const detailKey=JSON.stringify([unit,portrait,count,entry?.seen,document.body.dataset.motion,lock]);
 if(inspected.signature===detailKey)return;
 inspected.signature=detailKey;
 const picture=portrait?`<button class="zoomPose" data-action="poseZoom" aria-label="Toggle larger portrait" aria-pressed="${!!inspected.big}">${MistDashboard.portraitHTML(unit)}${icon('expand')}</button>`:'';
 const markup=`${picture}<div class="unitDetails"><h3>${esc(title)}${unit.hero?' · Lv '+unit.level:''}</h3>
 ${row('HP',fmt(unit.hp)+' / '+fmt(unit.maxHp)+(unit.pct==null?'':' · '+unit.pct+'%'))}
 ${portrait==='model'?'<div class="between"><span>Portrait</span><b class="poseLabel"><span>In-game model</span><span>Live model</span></b></div>':portrait?row('Portrait','Illustration'):''}
 ${count>1&&document.body.dataset.motion==='true'?row('Idle loop',(count/MistDashboard.portraitFPS).toFixed(2)+' s · '+count+' steps'):''}
 ${lock?.state==='locked'?row('Peak shift',comparison(lock))+row('Edge shift',comparison(lock.edges)):''}
 ${entry?row('Seen',entry.seen)+row('Battles won',entry.wins):''}
 ${!enemy?row('MP',fmt(unit.mp)+' / '+fmt(unit.maxMp)):''}
 ${unit.ap!=null?row('AP',unit.ap):''}
 ${unit.exp!=null?row('Total EXP',fmt(unit.exp)):''}
 ${unit.nextExp>unit.exp?row('EXP to next level',fmt(unit.nextExp-unit.exp)):''}
 ${state?row('Now',state):''}
 ${tags.length?row('Status',tags.join(' · ')):''}</div>`;
 const target=$('unitStats');
 target.innerHTML=markup;
 MistDashboard.preparePortrait(target);
}
actions.poseZoom=()=>{
 if(!inspected)return;
 inspected.big=!inspected.big;
 $('unitStats').querySelector('.zoomPose')?.setAttribute('aria-pressed',String(inspected.big));
};
const reduceMotion=window.matchMedia?.('(prefers-reduced-motion: reduce)');
reduceMotion?.addEventListener?.('change',syncMotion);
function syncMotion(){
 const moving=!board.motion&&!reduceMotion?.matches;
 document.body.dataset.motion=String(moving);
 const visible=moving&&!document.hidden&&(!live||page==='party');
 if(!visible)MistDashboard.stopLive();
 if(typeof android?.portraitMotion==='function')android.portraitMotion(visible);
}
const boardChoices={
 combat:['Battle view','Live Arts','Party first','Enemy HP'],
 layout:['Party cards','Detailed','Compact'],
 text:['Text size','Normal','Large'],
 changes:['HP changes','Show','Hide'],
 opacity:['Combat opacity','85%','92%','100%'],
 motion:['Enemy portraits','Live + loop','Still'],
 textures:['Texture stats','Auto','Full','Compact','Hide']
};
const board={combat:0,layout:0,text:0,changes:0,textures:0,motion:0,opacity:1};
try{
 const pref=JSON.parse(localStorage.getItem('mistfall-companion')||'{}');
 for(const k of Object.keys(board))if(Number.isInteger(pref[k])&&pref[k]>=0&&pref[k]<boardChoices[k].length-1)board[k]=pref[k];
}catch{}
function storeBoard(){
 try{localStorage.setItem('mistfall-companion',JSON.stringify(board))}catch{toast('Companion choices will last for this session.')}
}
function boardLink(){
 return `<div class="companionActions"><button data-action="boardSettings" class="outline boardLink">${icon('party')} Companion layout</button>
 ${integrated?`<button data-action="bestiary" class="outline boardLink">${icon('book')} Bestiary</button>`:''}
 ${canRecord?`<button data-action="battlePanel" class="outline boardLink">${icon('swords')} Battle report</button>`:''}</div>`;
}
function boardSettings(){
 const rows=Object.entries(boardChoices).map(([key,[label,...list]])=>
  `<div class="liveRow"><strong>${label}</strong><div class="choice" role="group" aria-label="${label}">${list.map((name,i)=>`<button data-board="${key}" data-choice="${i}" aria-pressed="${board[key]===i}">${name}</button>`).join('')}</div></div>`).join('');
 modal('Companion layout',`<div class="sessionPanel boardOptions">${rows}
 <p class="quiet">Live Arts follows the fighter choosing a command. It checks AP and the full attack bar, including Spirit. Tap Combos to link Arts for the current fighter. Enemy HP keeps the classic layout. Party first puts your heroes on top. The full Arts guide stays open until you leave it.</p>
 <p class="quiet">For a larger view, tap the enemy. Against one enemy, stay on Begin / Run at normal speed for live motion. Give it five seconds to find a forward loop for the rest of the fight. Groups and reduced motion use a still.</p>
 <p class="quiet">Automatic texture stats show the full row in the field and a short row during battle. Tap the arrow on the row to change it.</p>
 <div class="between flow">${live||example?'':'<button class="outline" data-action="tryParty">Preview battle</button>'}
 <button class="gold" data-action="close">Done</button></div></div>`);
}
function updateBoard(key,n){
 if(!Object.prototype.hasOwnProperty.call(board,key)||!Number.isInteger(n)||n<0||n>=boardChoices[key].length-1)return;
 board[key]=n;storeBoard();
 if(key==='motion')syncMotion();
 if(page==='party')drawParty();
}
function boardState(data){
 const battle=!!data?.battle,focus=battle&&board.combat!==1;
 const state=document.body.dataset;
 state.board=focus?'battle':battle?'party':data?'field':'waiting';
 state.combatOpacity=String([85,92,100][board.opacity]);
 state.density=board.layout?'compact':'detailed';
 state.typeSize=board.text?'large':'normal';
 state.live=String(live);
 state.demo=String(example);
 state.freezePose=String(stopped||!!data?.paused||!!data?.battle&&!data.enemies.some(m=>m.hp>0));
 const compact=board.textures===2||!board.textures&&battle;
 $('textureStrip').dataset.compact=String(compact);
 $('foldStats').setAttribute('aria-expanded',String(!compact));
 $('foldStats').setAttribute('aria-label',(compact?'Expand':'Collapse')+' texture stats');
 $('trialBar').hidden=!example;
 battleTools();
 if(example){
   for(const id of ['demoMode','demoHit','demoHeal','demoWin'])$(id).hidden=!!demoVictory;
   $('demoMode').textContent=battle?'Field':'Battle';
   $('demoHit').disabled=!data.party.some(m=>m.hp>0)&&!data.enemies.some(m=>m.hp>0);
   $('demoHeal').disabled=!data.party.some(m=>m.hp<m.maxHp);
 }
}
function expireChanges(){
 clearTimeout(deltaTimer);
 const current=activeParty();
 if(!current||![...current.party,...(current.enemies||[])].some(m=>m.delta))return;
 deltaTimer=setTimeout(()=>{
   if(current!==activeParty())return;
   const clear=m=>({...m,delta:0});
   const clean={...current,party:current.party.map(clear),enemies:current.enemies.map(clear)};
   if(example)demoFrame=clean;else if(live)frame=clean;
   if(page==='party')drawParty();
 },1600);
}
const sampleGauge={costs:{L:30,U:30,D:30,R:30},baseGauge:108,gauge:108,hyper:0};
const partyDemo={
 location:'Rim Elm',frames:2602800,gold:16470,party:[
 {...sampleGauge,gauge:159,hyper:1,hero:'Vahn',learned:[3,7,9,12,14],level:24,hp:1180,maxHp:1325,mp:58,maxMp:84,ap:64,turn:"command"},
 {...sampleGauge,gauge:216,baseGauge:144,hero:'Noa',learned:[9,12,15,16],level:23,hp:436,maxHp:1092,mp:92,maxMp:115,ap:64,status:1},
 {...sampleGauge,gauge:270,baseGauge:180,hero:'Gala',learned:[11,12,14],level:22,hp:1250,maxHp:1460,mp:68,maxMp:90,ap:80}],
 enemies:[{name:"Gimard",hp:622,maxHp:1350},{name:"Mist Wisp",hp:148,maxHp:940}],battle:true};
const clock=frames=>[Math.floor(frames/216000),Math.floor(frames/3600)%60,Math.floor(frames/60)%60].map(n=>String(n).padStart(2,'0')).join(':');
const fmt=n=>n.toLocaleString('en-US');
// Session-only battle history. Bestiary totals are the only data written to disk.
const ledger=MistLedger.create(),bookKey='mistfall-bestiary-us-1';
let bestiary;
try{bestiary=MistBestiary.create(localStorage.getItem(bookKey))}catch{bestiary=MistBestiary.create()}
let battleInfo=ledger.update(null,0),onResults=false,demoVictory=null,noticeTimer,pendingArts=[];
let bookSaved=true,summaryKey='';
const duration=seconds=>Math.floor(seconds/60)+':'+String(seconds%60).padStart(2,'0');
function knownMove({hero,id}){
 return Arts[hero]?.find(a=>a[4]===id);
}
function announce(items){
 const entries=items.filter(item=>knownMove(item));
 if(!entries.length)return;
 clearTimeout(noticeTimer);
 const n=$('artNotice');
 n.innerHTML=icon('spark')+`<div><small>New Art learned</small>${entries.map(item=>{
   const [name]=knownMove(item);
   return `<strong>${esc(item.hero)} · ${esc(name)}</strong>`;
 }).join('')}</div>`;
 n.hidden=false;
 noticeTimer=setTimeout(()=>{n.hidden=true},3000);
}
function observeBattle(raw,shown){
 if(!live)return;
 battleInfo=ledger.update(raw,globalThis.performance?.now()??Date.now());
 if(bestiary.observe(battleInfo)){
   try{localStorage.setItem(bookKey,bestiary.serialize());bookSaved=true}catch{bookSaved=false}
 }
 if(raw?.result)onResults=!!battleInfo.victory;
 else if(raw?.battle!=null)onResults=false;
 if(raw?.battle&&battleInfo.learned.length)pendingArts.push(...battleInfo.learned);
 if(!battleInfo.victory&&!battleInfo.live&&!raw?.battle&&raw)pendingArts=[];
 if(shown&&pendingArts.length){
   if(!onResults)announce(pendingArts);
   pendingArts=[];
 }
 if(shown&&onResults)$('artNotice').hidden=true;
}
// On one screen the game runs while the companion is hidden. Only update
// history, with no WebView layout work until the user swipes back.
window.mistfallObserve=value=>{
 let raw=null;
 try{if(value.startsWith('{'))raw=JSON.parse(value)}catch{}
 observeBattle(raw,false);
};
function fightNumbers(info){
 return `<div class="fightNumbers">
 <div>${icon('swords')}<span>Dealt</span><b>${fmt(info.dealt)}</b></div>
 <div>${icon('shield')}<span>Taken</span><b>${fmt(info.taken)}</b></div>
 <div>${icon('clock')}<span>Time</span><b>${duration(info.seconds)}</b></div></div>`;
}
function rewardLabel(n){return n==null?'—':'+'+fmt(n)}
const directionIcon=d=>`<svg viewBox="0 0 16 16" aria-hidden="true"><path d="M8 14V2 M3 7L8 2L13 7" transform="rotate(${({U:0,R:90,D:180,L:270})[d]} 8 8)" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>`;
function victoryHTML(win){
 const count=win.heroes.length,shared=win.heroes.every(m=>m.exp===win.exp);
 const names=win.foes.length?[...new Set(win.foes)].join(' · '):'Enemies';
 const team=win.heroes.map(m=>{
   const up=m.level>m.from;
   return `<div class="wonHero" data-hero="${esc(m.hero)}"><i class="face"></i>
    <div><b>${esc(m.hero)}</b><span>Lv ${m.from}${up?' → '+m.level:''}</span></div>
    ${up?'<strong>Level up</strong>':''}
    ${!shared?`<small>${rewardLabel(m.exp)} EXP</small>`:''}</div>`;
 }).join('');
 const moves=win.learned.map(item=>{
   const a=knownMove(item);
   if(!a)return '';
   return `<div class="wonArt"><strong>${count>1?esc(item.hero)+' · ':''}${esc(a[0])}</strong>
    <span class="steps" aria-label="${a[1]}">${[...a[1]].map(directionIcon).join('')}</span></div>`;
 }).join('');
 return `<div class="spoils">
 <div class="rewardBar"><div>${icon('spark')}<b>${shared?rewardLabel(win.exp):'Per hero'}</b> EXP${shared&&count>1?' each':''}</div>
 <div>${icon('coin')}<b>${rewardLabel(win.gold)}</b> G</div></div>
 <div class="prizes"><div class="winners" data-count="${count}">${team}</div>
 <div class="wonArts"><h3>${moves?'New Arts':'Defeated'}</h3>${moves||`<strong>${esc(names)}</strong>`}</div></div>
 ${fightNumbers(win)}</div>`;
}
function statsContent(info){
 return fightNumbers(info)+`<p class="quiet">HP lost between readings. Overkill is excluded. Healing between samples can hide damage. Time follows the game clock until the last enemy falls.</p>`;
}
const bestiaryButton=()=>`<button class="outline" data-action="bestiary">${icon('book')} Bestiary</button>`;
const closeButton='<button class="ghost" data-action="close">Done</button>';
function openStats(){
 if(!battleInfo.live)return;
 modal('Battle statistics',`<div id="runningStats">${statsContent(battleInfo.live)}</div><div class="between">${bestiaryButton()}${closeButton}</div>`);
}
function showWin(){
 const win=battleInfo.victory;
 if(!win)return;
 modal('Last victory',`<div class="recapNames">${esc(win.foes.join(' · ')||'Battle won')}</div>${victoryHTML(win)}
 <div class="between">${bestiaryButton()}${closeButton}</div>`);
}
function showBestiary(){
 const entries=bestiary.list();
 const label=n=>fmt(n)+' species';
 const cards=entries.map(m=>{
   const hp=m.low===m.high?fmt(m.high):fmt(m.low)+'–'+fmt(m.high);
   return `<div class="beastRow"><div>${icon('beast')}<b>${esc(m.name)}</b></div><strong>${hp}</strong><span>${fmt(m.seen)}</span><span>${fmt(m.wins)}</span></div>`;
 }).join('');
 modal('Bestiary',`<div class="between guideHeader"><span>${icon('book')} ${label(entries.length)} recorded</span>
 ${entries.length>6?'<input id="findBeast" type="search" placeholder="Search enemies" aria-label="Search enemies">':''}</div>
 ${cards?`<div class="beastRow headers"><div>Enemy</div><span>Max HP</span><span>Seen</span><span>Wins</span></div>
 <div id="species">${cards}</div>`:''}
 <p id="noSpecies" ${cards?'hidden':''}>${cards?'No matching enemies.':'Fight a named enemy to start your bestiary.'}</p>
 <p class="quiet">Seen counts individual foes. Wins counts battles won against that species. Max HP shows the range you’ve encountered.</p>
 <div class="between"><span class="quiet">${bookSaved?'On this device · All saves':'Storage unavailable · This session only'}</span>${closeButton}</div>`);
 if(entries.length>6)$('findBeast').oninput=e=>{
   const needle=e.target.value.trim().toLowerCase();
   let found=false;
   Array.from($('species').children).forEach((node,i)=>{
     node.hidden=!entries[i].name.toLowerCase().includes(needle);
     if(!node.hidden)found=true;
   });
   $('noSpecies').hidden=found;
 };
}
function drawRecap(data){
 const current=live&&data?.battle?battleInfo.live:null;
 const win=example?demoVictory:live&&onResults?battleInfo.victory:null;
 const button=$('fightClock');
 button.hidden=!current;
 if(current&&button.textContent!==duration(current.seconds))button.textContent=duration(current.seconds);
 $('lastWin').hidden=!live||!!win||!battleInfo.victory;
 $('victory').hidden=!win;
 $('encounter').hidden=!!win;
 if(win){
    document.body.dataset.board='victory';
    $('saveLabel').textContent=example?'Simulated · Victory':'Victory';
    $('scene').textContent=win.foes.join(' · ')||'Battle won';
    $('resources').hidden=true;
    const key=JSON.stringify(win);
    if(key!==summaryKey){
      $('victory').innerHTML=victoryHTML(win)+`<div class="winActions">${example?'<button class="gold" data-action="dismissWin">Back to battle</button>':bestiaryButton()}</div>`;
      summaryKey=key;
    }
 }else summaryKey='';
 if($('modal').open&&$('modaltitle').textContent==='Battle statistics'){
   if(current){
     const html=statsContent(current);
     if($('runningStats').innerHTML!==html)$('runningStats').innerHTML=html;
   }else $('modal').close();
 }
}
function previewVictory(){
 if(!example||live)return;
 demoVictory={foes:['Gimard'],dealt:99,taken:48,seconds:72,gold:15,exp:42,
    heroes:[{hero:'Vahn',level:2,from:1,exp:42}],learned:[8,14,13].map(id=>({hero:'Vahn',id}))};
 drawParty();
}
Object.assign(actions,{bestiary:showBestiary,battleStats:openStats,lastWin:showWin,demoWin:previewVictory,
 dismissWin:()=>{demoVictory=null;drawParty()}});


const showSave=()=>records.find(s=>s.block===picked)||records[0];
const activeParty=()=>live?frame:example?demoFrame:showSave();
const visible=()=>!document.hidden&&['party','arts'].includes(page);
function openEditor(){focusMode(false);switchTab('patches');window.scrollTo(0,0)}
function drawParty(){
 const data=activeParty(),has=!!data;
 document.body.dataset.companion=String(live||has);
 $('cardIntro').textContent='Open a 128 KiB DuckStation memory card to see your saved party. Live play requires the Mistfall APK.';
 $('noCard').hidden=has||live||linkedCard;
 $('firstCard').textContent=cardBridge?'Link card':'Open card';
 const waiting=video?.scale?(video.rgb24?'Live · 24-bit video':'Waiting for party'):'SwanStation · Starting';
 boardState(data);
 const foes=data?.battle?data.enemies.filter(e=>e.hp>0&&!(e.status&4)).length:0;
 const acting=data?.battle?[...data.party,...data.enemies].find(m=>m.turn):null;
 const actor=acting&&(acting.name||acting.hero||'Foe '+(data.enemies.indexOf(acting)+1));
 const prefix=example?'Simulated':data?.paused?'Paused':'Live';
 $('saveLabel').textContent=live||example?(has?prefix+(data.battle?` · ${foes} ${foes===1?'foe':'foes'} standing`:' · Field'):waiting):has?'Memory card · Saved party':'Mistfall · SCUS-94254';
 $('scene').textContent=live||example?(has?data.battle?'Battle status':data.location||'Field party':'Live companion'):has?data.location:'Party companion';
 if(acting)$('scene').textContent=actor+(acting.turn==='command'?' · Command':' · Acting');
 $('resources').hidden=!has;
 dashboard(data,!board.changes);drawTurn(data);updateUnit(data);
 if(has){
   const time=clock(data.frames);
   if(shownTime!==time){$('playTime').innerHTML=icon('clock')+time;shownTime=time}
   $('wallet').hidden=data.gold==null;
   if(shownGold!==data.gold){
      $('wallet').innerHTML=data.gold==null?'':icon('coin')+fmt(data.gold)+' G';
      shownGold=data.gold;
   }
 }
 drawRecap(data);
 if(live){drawLaunch();return}
 $('cardTools').hidden=!has&&!linkedCard&&!live;
 $('changeCard').hidden=!!live||!!linkedCard;
 $('changeCard').textContent=cardBridge?'Link card':'Open card';
 $('refreshCard').hidden=live||!linkedCard;
 $('forgetCard').hidden=live;
 $('forgetCard').textContent=linkedCard?'Unlink':'Close';
 $('saveSlot').hidden=live||example||!records.length;
 if(!$('saveSlot').hidden){
   $('saveSlot').innerHTML='<option value="0">Most playtime</option>'+records.map(r=>`<option value="${r.block}">Block ${r.block} · ${clock(r.frames)}</option>`).join('');
   $('saveSlot').value=String(picked);
 }
 $('cardState').textContent=cardMessage||(example?'Sample only · Tap a hero’s Arts.':has?linkedCard?(temporary?'This session only · Read only':'Read only · Checks for saves every 12s'):'Read only · Reopen after saving.':'Your CHD stays in the emulator.');
 $('cardHelp').innerHTML=icon('book')+(live?'Live setup':'Card help');
 for(const id of ['firstCard','changeCard','refreshCard','forgetCard'])$(id).disabled=!!busyCard;
 drawLaunch();
}
function cardHelp(){

 modal('Read a saved party',`<p>Make a regular save in the USA version of Legaia. Choose its 128 KB memory card (.mcd), not a save state. An exported copy works too.</p>
 <p>Use DuckStation’s export or backup tools if Android hides the card. Keep the original in place. This does not need the Cheats folder.</p>
 <p>${cardBridge?'Mistfall requests read access to one file. It rechecks it while Party is visible. Re-exported copies may need to be selected again. Unlink releases access.':'Reopen the file to see changes.'} The first choice shows the longest play time. Pick a specific card block to follow a different playthrough.</p>
 <button class="gold" data-action="close">Got it</button>`);
}
function cardAction(action){
 if(busyCard||live)return;
 busyCard=action;
 if(action!=='refresh')drawParty();
 try{android.partyCard(action)}catch{window.mistfallCard('failed')}
}
function chooseCard(){
 if(cardBridge)cardAction('choose');
 else $('cardFile').click();
}
function acceptRecords(saves,reset){
 if(reset||!saves.some(s=>s.block===picked))picked=0;
 records=saves;example=false;cardMessage='';drawParty();
}
function forgetCard(){
 if(linkedCard)return cardAction('clear');
 records=[];picked=0;example=false;cardMessage='';drawParty();
}
function sampleParty(){
 if(live||busyCard||linkedCard)return;
 demoVictory=null;example=true;cardMessage='';demoFrame=Companion.create().update(partyDemo,0);
 clearTimeout(deltaTimer);drawParty();
}
function sampleChange(action){
 if(live||!example||!demoFrame)return;
 demoVictory=null;
 const d=demoFrame,t=Companion.create();
 t.update(d,0);
 const toggle=action==='mode',heal=action==='heal';
 const battle=toggle?!d.battle:d.battle;
 const party=d.party.map((m,i)=>{
   const change=toggle?0:heal?(i===1?260:70):i===1?-150:-36;
   return {...m,hp:Math.max(0,Math.min(m.hp+change,m.maxHp)),
      status:battle&&i===1&&!heal?1:0,turn:battle&&i===(toggle?0:heal?2:1)&&m.hp+change>0?'command':'',
      exp:3060+i*100,nextExp:3600+i*25,levelExp:2800+i*12};
 });
 const enemies=battle?(toggle?partyDemo.enemies:d.enemies.map((m,i)=>({...m,hp:Math.max(0,m.hp-(heal?0:i?84:170))}))):[];
 demoFrame=t.update({...d,battle,party,enemies},250);
 expireChanges();drawParty();
}
$('saveSlot').onchange=()=>{picked=Number($('saveSlot').value);drawParty()};
$('cardFile').onchange=async()=>{
 const file=$('cardFile').files[0];if(!file)return;
 try{
   if(file.size!==131072)throw Error('Choose a 128 KB DuckStation .mcd file.');
   acceptRecords(MistCard.read(new Uint8Array(await file.arrayBuffer())),true);
 }catch(e){toast(e.message)}
 finally{$('cardFile').value=''}
};
window.mistfallCard=value=>{
 const action=busyCard;busyCard='';
 try{
   if(value==='cleared'){linkedCard=false;temporary=false;records=[];picked=0;cardMessage='';example=false}
   else if(value==='remembered'||value==='temporary'){
     linkedCard=true;temporary=value==='temporary';acceptRecords(waitingRecords,true);waitingRecords=null;
   }else if(value==='failed')throw Error('Card unavailable. Unlink or choose a readable .mcd file.');
   else if(value==='size')throw Error('Choose a 128 KB DuckStation .mcd file.');
   else if(value!=='cancelled'){
     const saves=MistCard.read(Uint8Array.from(atob(value),c=>c.charCodeAt(0)));
     if(action==='choose'){waitingRecords=saves;cardAction('remember');return}
     if(!cardMessage&&JSON.stringify(records)===JSON.stringify(saves)){scheduleCard();return}
     acceptRecords(saves,false);
   }
 }catch(e){waitingRecords=null;cardMessage=e.message;if(action==='refresh')records=[];else toast(e.message)}
 drawParty();scheduleCard();
};
function scheduleCard(){
 clearTimeout(cardTimer);
 if(!document.hidden&&page==='party'&&linkedCard&&!live&&!busyCard)
   cardTimer=setTimeout(()=>cardAction('refresh'),12000);
}
function watchCard(){
 clearTimeout(cardTimer);
 if(visible()&&page==='party'&&linkedCard&&!busyCard)cardAction('refresh');
}
document.addEventListener('visibilitychange',()=>{if(live)syncMotion();watchCard()});
function updateBudget(){
 const p=activeParty()?.party.find(m=>m.hero===hero);
 $('budget').hidden=p?.ap==null;
 document.querySelectorAll('#artslist [data-cost]').forEach(el=>{
   el.classList.toggle('within',p?.ap!=null&&Number(el.dataset.cost)<=p.ap);
 });
 // Update only the badge. A new Art can be learned while the player
 // is reading the guide with a direction filter and a scroll position.
 document.querySelectorAll('#artslist [data-learn-id]').forEach(el=>{
   const known=MistCombat.learned(p,Number(el.dataset.learnId));
   if(el.dataset.known===String(known))return;
   el.dataset.known=String(known);
   el.textContent=learningText(known);
   el.hidden=known==null;
 });
 const learned=Array.isArray(p?.learned)?p.learned.length+'/15 learned · ':'';
 if(!$('budget').hidden)$('budget').textContent=(example?'Sample · ':frame?.paused?'Paused · ':'')+hero+' · '+p.ap+' AP · '+learned+Arts[hero].filter(a=>a[2]<=p.ap).length+' within AP budget.'+(learned?' Super Arts are untracked.':'');
}


// Stock PS1 clock on all profiles. Change rendering load and geometry only.
const targets=[
 ['Performance',2,false,'Lower GPU load. Use this first if audio crackles or gameplay slows.'],
 ['Balanced',3,true,'A starting point for the Thor. Smoother geometry and sharper 3D.'],
 ['Clarity',5,true,'Try this if Balanced holds full speed. Check the active resolution in town.']
];
if(integrated)targets.push(
 ['Compatibility',1,false,'Software rendering at original resolution. Try this for broken effects or startup problems.'],
 ['Detail',4,true,'A sharper step up from Balanced with less GPU work than Clarity.'],
 ['Ultra',6,true,'Maximum detail for 3D models. Try 5× or 4× if you hear crackling or see slowdowns.'],
 ['Native GPU',1,true,'Original resolution with GPU features. Use this to compare 3D detail in the same scene.']
);
const scales=[1,2,3,4,5,6],filters=['nearest','smooth','xbr','jinc'];
const textureLabels=['Sharp','Smooth','xBR','JINC2'];
const screenFilters=['crisp','autoFilter','edge','smart'];
const screenNames=['Crisp','Auto','Edge AA','Smart','Smart + Sharpen'];
let output='crisp',sharpen=false,adaptive=false,dim=false;
const outputMode=()=>output==='smart'&&sharpen?4:screenFilters.indexOf(output);
let geometry=0,movies=true,hd=false,baseView=false,autoHD=true;
const canAuto=integrated&&typeof android.automaticInfo==='function';
let clearingAuto=false;
let texture=0,fastBoot=true,scaleChangedAt=0;
let quality=1;
// Native sessions own the disc and card. The page gets display fields only.
let gameInfo={}, importing=0, launchPending=false, two=true, touch=false, split=false, stopped=false;
let selectedScale=3,gameSpeed=0,video=null,liveHeroes=[];
const rates=[150,200,300,400,600,800,1000],aspects=['4:3','16:9','Fill'];
let boost=200,boosted=false,shortcut=true,floating=false,aspect=0;
// Source order matches PlayerPad. The emulated digital pad has no stick clicks.
const padNames=['A','X','Select','Start','Up','Down','Left','Right','B','Y','L1','R1','L2','R2','L3','R3'];
const padLabels=['× Cross','□ Square','Select','Start','Up','Down','Left','Right','○ Circle','△ Triangle','L1','R1','L2','R2','','','Fast-forward','Unassigned'];
const padDefaults=[0,1,2,3,4,5,6,7,8,9,10,11,12,13,16,17];
const padGroups=[[0,8,1,9,14,15,2,3],[10,11,12,13,4,5,6,7]];
let mapping=padDefaults.slice(),padGroup=0,sourceButton=-1,armScan=false,scanPending=null;
let armScene=false,capturing=false,scenePending=false,reporting=false;
// Android may deliver the first reading before Play. Keep it only in this WebView.
let batteryAvailable=false;
window.mistfallBattery=(percent,charging)=>{
 const badge=$('deviceBattery');
 batteryAvailable=Number.isInteger(percent)&&percent>=0&&percent<=100;
 badge.hidden=!live||!batteryAvailable;
 if(!batteryAvailable)return;
 const state=charging?'charging':percent<=20?'low':'normal';
 badge.dataset.state=state;
 badge.setAttribute('aria-label',`Device battery ${percent}%`+(state==='normal'?'':', '+state));
 $('batteryFill').setAttribute('width',String(17*percent/100));
 $('batteryPercent').textContent=percent+'%';
};
function validPad(a){
 if(!Array.isArray(a)||a.length!==16||!a.every(i=>Number.isInteger(i)&&padLabels[i]))return false;
 const active=a.filter(i=>i!==17);
 return new Set(active).size===active.length;
}
function fastName(){return shortcut?padNames[mapping.indexOf(16)]||'':''}
if(integrated){
 document.body.dataset.player='true';
 // One short opening per WebView. A tap skips it without launching a game.
 $('opening').onclick=()=>{$('opening').hidden=true};
 try{
   const options=JSON.parse(localStorage.getItem('mistfall-play')||'{}');
   two=options.two!==false;touch=!!options.touch;
   if(validPad(options.mapping))mapping=options.mapping;
   shortcut=options.shortcut!==false;floating=options.floating===true;
   if(rates.includes(options.boost))boost=options.boost;
   if([0,1,2].includes(options.aspect))aspect=options.aspect;
   if(scales.includes(options.scale))selectedScale=options.scale;
   if([0,1,2,3].includes(options.texture))texture=+options.texture;
   if([0,1,2,3].includes(options.geometry))geometry=options.geometry;
   movies=options.movies!==false;hd=options.hd===true;autoHD=options.autoHD!==false;
   // Keep existing Alpha 8 choices when migrating to a single screen filter setting.
   output=screenFilters.includes(options.output)?options.output:options.edge===true?'edge':options.crisp===false?'autoFilter':'crisp';
   sharpen=options.sharpen===true;adaptive=options.adaptive===true;dim=options.dim===true;
   fastBoot=options.fastBoot!==false;
   if(options.nativeGpu&&selectedScale===1)quality=6;
 }catch{}
 if(quality!==6)quality=targets.findIndex(t=>t[1]===selectedScale);
 gameInfo=JSON.parse(android.playerInfo());
 if(!gameInfo.textures){autoHD=true;if(!canAuto)hd=false}
 $('hdShortcut').hidden=false;
 if(typeof android.companionDim==='function'&&typeof MutationObserver!=='undefined')
   new MutationObserver(syncDim).observe($('modal'),{attributes:true,attributeFilter:['open']});
 syncPlayerOptions();
 $('graphicsCaption').textContent='Built-in SwanStation';
 $('graphicsNext').textContent='Applied at the next launch';
 $('savePreset').innerHTML=icon('disc',true)+'Back to Play';
 $('playerBack').hidden=false;
 $('playerMenu').hidden=false;
 $('lowerLink').hidden=true;
 $('navParty').textContent='Play';
 $('editorCaption').textContent='Mistfall · SwanStation';
}
function keepOptions(){
 try{localStorage.setItem('mistfall-play',JSON.stringify({two,touch,scale:selectedScale,nativeGpu:quality===6,boost,shortcut,mapping,floating,aspect,texture,output,sharpen,fastBoot,geometry,movies,adaptive,dim,hd,autoHD}))}catch{}
}
function drawLaunch(){
 if(!integrated)return;
 const show=!live&&!example;
 document.body.dataset.launch=String(show);
 $('noCard').hidden=true;
 $('launcher').hidden=!show;
 // The interactive preview has its own controls. Hide legacy card actions.
 $('cardFoot').hidden=true;
 $('cardTools').hidden=true;
 $('changeCard').hidden=true;
 $('runBar').hidden=!live;
 $('textureStrip').hidden=!live||!canAuto||board.textures===3||onResults;
 if(live&&canAuto)refreshAutomatic();
 $('goEditor').hidden=live;
 $('focus').hidden=live;
 $('goVisuals').hidden=live;
 $('playerMenu').hidden=live;
 const tabMark=live?'party':'play';
 if($('partyMark').dataset.icon!==tabMark){
    $('partyMark').dataset.icon=tabMark;
    $('partyMark').innerHTML=icon(tabMark);
 }
 $('playBadge').textContent=live?'Party':'Play';
 $('playerTitle').textContent='Mistfall';
 if(live){
    $('emptyLive').hidden=!!frame||onResults;
    const pace=stopped?'Paused':gameSpeed>0?gameSpeed+'% speed':'Starting';
    $('gameStatus').textContent=pace+' · '+frameLabel();
    $('gameStatus').dataset.size=frameSize()+(video?.smart?' · Smart'+(video.sharpen?'+':''):'');
    $('gameStatus').classList.toggle('fallback',!!video?.scale&&!video.gpu&&selectedScale>1);
    $('fastLabel').textContent=speedLabel();
    const forward=$('fastToggle');
    if(forward.dataset.fast!==String(boosted)){
      forward.dataset.fast=String(boosted);
      forward.innerHTML=icon('forward',boosted);
    }
    forward.setAttribute('aria-pressed',String(boosted));
    forward.setAttribute('aria-label',boosted?'Return to normal speed':'Fast-forward at '+speedLabel());
    $('speedMenu').setAttribute('aria-label','Choose playback speed, '+speedLabel()+(boosted?' active':' preset'));
    $('speedMenu').classList.toggle('fast',boosted);
    const playback=split&&!stopped?'pause':'play';
    const glyph=$('playbackIcon');
    if(glyph.dataset.glyph!==playback){
      glyph.dataset.glyph=playback;
      glyph.innerHTML=icon(playback,true);
    }
    $('playbackLabel').textContent=split&&!stopped?'Pause':'Resume';
    if($('modal').open){
      if($('modaltitle').textContent==='HD textures'){refreshScan();return}
      const detail=$('activeVideo');
      if(detail){detail.textContent=videoSummary();$('videoNote').textContent=videoNote()}
    }
    return;
 }
 $('emptyLive').hidden=true;
 if(example)return;
 const {entries,errors}=Mist.plan(s,mods);
 $('discTitle').textContent=gameInfo.ready?gameInfo.name:'Add a US disc · SCUS-94254';
 $('discHint').textContent=gameInfo.ready?(gameInfo.bios?'Personal BIOS':'OpenBIOS')+'  ·  '+(gameInfo.card?'Card ready':'New memory card'):'Mistfall keeps a private copy.';
 $('launchButton').innerHTML=icon(gameInfo.ready?'play':'folder',true)+(gameInfo.ready?'Play':'Choose CHD');
 $('launchButton').disabled=!!importing||launchPending;
 $('playPatch').textContent=errors.length?'Resolve conflicts':entries.length?entries.length+' selected':'Original';
 $('playScale').textContent=selectedScale+'× '+targets[quality][0]+(armScene?' · Capture':armScan?' · Scan':'');
 $('playDisplay').textContent=(two?'Dual':'Single')+' · '+aspects[aspect];
 $('playMessage').textContent=gameInfo.ready?(gameInfo.card?'Save at a save point. Export your card before uninstalling.':'Bringing a save from DuckStation?'):'Open Mistfall on the Thor’s top screen.';
 $('importQuick').hidden=!!gameInfo.card;
 $('importQuick').disabled=!!importing;
 $('homeUpdate').disabled=!!importing||launchPending;
 $('playProgress').hidden=!importing&&!launchPending;
 $('progressLabel').textContent=launchPending?'Starting SwanStation…':importing===6?packProgress+'…':'Waiting for file…';
 $('loadProgress').value=0;
}
function playerTransfer(kind){
 if(reporting)return toast('Finishing the report…');
 if(importing||launchPending||live)return;
 if(kind===5&&gameInfo.textures&&!confirm('Replace the installed pack? Even one PNG replaces the entire pack.'))return;
 if(kind===1&&gameInfo.ready&&!confirm('Replace the game copy in Mistfall? The original CHD and memory card stay in place.'))return;
 if(kind===2&&gameInfo.bios&&!confirm('Replace the BIOS copy in Mistfall?'))return;
 $('modal').close();example=false;importing=kind;switchTab('party');
 android.fileForGame(kind);
}
function playNow(){
 if(!gameInfo.ready)return playerTransfer(1);
 if(reporting)return toast('Finishing the report…');
 if(importing||launchPending||live)return;
 const {entries,errors}=Mist.plan(s,mods);
 if(errors.length){openEditor();return review()}
 if(entries.length){
    modal('Play with patches?',`${achievementInfo()?.signedIn?'<p class="pill">Choose Play original for RetroAchievements.</p>':''}<p>${entries.map(x=>esc(x.name)).join('<br>')}</p>
     <p>Changes apply at boot. Keep a backup before using custom codes, experimental options or Save anywhere.</p>
     <div class="inline flow"><button class="gold" data-action="bootMods">Play patched</button>
     <button class="outline" data-action="bootOriginal">Play original</button>
     <button class="ghost" data-action="patchEdit">Edit</button></div>`);
 }else boot(false);
}
function boot(patched){
 if(!integrated||live||launchPending||importing||reporting)return;
 const plan=Mist.plan(s,mods);
 if(plan.errors.length)throw Error(plan.errors[0]);
 const codes=patched?plan.entries.flatMap(e=>e.lines).join('+'):'';
 baseView=false;$('modal').close();launchPending=true;scaleChangedAt=Date.now();syncPlayerOptions();drawLaunch();
 try{android.launchGame(selectedScale,codes,two,touch,armScan,armScene)}catch{window.mistfallHome('Could not start the player.')}
}
// The active source is measured before Android scales the picture to fit the screen.
const speedLabel=()=>boost/100+'×';
function frameLabel(){
 const v=video;
 if(!v?.scale)return 'Checking video';
 if(!v.gpu)return selectedScale>1?'1× software fallback':'1× software';
 if(v.rgb24)return '1× · 24-bit video';
 if(v.downsample)return v.scale+'× GPU · downsampled';
 return v.scale+'× GPU';
}
function frameSize(){
 const v=video;
 if(!v?.width||!v?.height)return '';
 return v.width+'×'+v.height;
}
function videoSummary(){
 const v=video;
 if(!v?.scale)return 'Waiting for SwanStation';
 const base=v.baseWidth&&v.baseHeight?v.baseWidth+'×'+v.baseHeight:'';
 const pixels=frameSize();
 const screen=v.outWidth&&v.outHeight?'\nScreen '+v.outWidth+'×'+v.outHeight+(v.wide?' · 3D wide':''):'';
 const effects=v.gpu?' · '+(textureLabels[v.smooth]||'Sharp')+(v.smart?(v.sharpen?' + Smart + Sharpen':' + Smart'):v.edge?' + Edge AA':'')+(v.hd?' · HD':''):'';
 return frameLabel()+(base&&pixels?' · '+base+(base===pixels?'':' → '+pixels):'')+' · PGXP '+(v.precise?'precise':v.pgxp?'on':'off')+screen+effects;
}
function videoNote(){
 if(!video?.scale)return 'Waiting for the first frames.';
 if(!video.gpu)return selectedScale>1?'SwanStation fell back to software. Quit and try Performance at 2×.':'Compatibility uses software rendering. Start with a GPU preset to change resolution here.';
 if(baseView){
   if(video.scale===1)return 'Original 1× preview. Tap Enhanced to restore the settings below.';
   return Date.now()-scaleChangedAt<3500?'Switching to 1×…':'Still rendering at '+video.scale+'×. Try Enhanced, then Original again.';
 }
 if(video.rgb24)return (video.chroma?'Movie smoothing on. ':'')+'24-bit video stays at native detail. Check 3D models in town or in battle to compare scales.';
 if(output==='smart'&&!video.smart)return 'Waiting for Smart. If the shader is unavailable, Crisp stays active.';
 if(adaptive&&selectedScale>=3&&video.scale<selectedScale&&video.scale>=Math.max(2,selectedScale-2))
    return `Adaptive resolution · ${video.scale}× now, up to ${selectedScale}× when speed recovers.`;
 if(video.scale!==selectedScale){
   return Date.now()-scaleChangedAt<3500?`Applying ${selectedScale}× · currently ${video.scale}×`:
     `Requested ${selectedScale}×, still rendering at ${video.scale}×. Save, quit and reopen to start at ${selectedScale}×.`;
 }
 if(output==='edge'&&!video.edge)return 'Edge AA is waiting for a frame or unavailable. The standard filter stays active if it fails.';
 if(video.smart)return 'Smart scales width and height separately. Tap Crisp to compare the same scene.';
 return 'Compare a character or roofline in town. Changing a filter returns to Enhanced.';
}
function syncDim(){
 if(typeof android.companionDim==='function')android.companionDim(dim&&!$('modal').open);
}
function syncPlayerOptions(){
 if(!integrated)return;
 syncDim();syncMotion();
 android.playerOptions(floating,boost,shortcut,aspect);
 if(typeof android.controllerMap==='function')android.controllerMap(mapping.join(','));
 if(typeof android.videoOptions==='function'){
   const settings=[texture,outputMode(),fastBoot,quality===6,selectedScale,geometry,movies,adaptive,hd,baseView];
   if(canAuto)settings.push(autoHD);
   android.videoOptions(...settings);
 }
}
function aspectControls(){
 return `<div class="liveRow"><strong>Aspect ratio</strong><div class="choice">
 ${aspects.map((label,i)=>`<button data-aspect="${i}" aria-pressed="${i===aspect}">${label}</button>`).join('')}</div></div>
 <p class="quiet">4:3 is original. 16:9 widens 3D scenes and can distort menus or expose scenery edges. Fill stretches the whole picture. Your choice is saved.</p>`;
}
function rateButtons(now){
 const active=now&&!boosted?100:boost;
 return `<div class="choice speedChoices ${now?'liveRates':'defaultRates'}">
 ${(now?[100,...rates]:rates).map(n=>`<button data-rate="${n}" aria-pressed="${n===active}">${n/100}×</button>`).join('')}</div>`;
}
function speedMenu(){
 if(!live)return;
 modal('Playback speed',`<div class="sessionPanel speedSheet">
 ${rateButtons(true)}
 <p class="quiet">Tap a speed to play now. 1× restores sound. Actual speed depends on the scene and your device.</p>
 <button class="ghost" data-action="close">Cancel</button></div>`);
}
function padLink(){
 return `<button class="outline padLink" data-action="controllerSettings">${icon('tune')} Controller mapping <span>${fastName()?fastName()+' · Fast-forward':'Shortcut off'}</span></button>`;
}
function padSettings(note=''){
 if(!integrated)return;
 sourceButton=-1;
 modal('Controller mapping',`<div class="sessionPanel padSettings">
 <div class="choice"><button data-pad-group="0" aria-pressed="${padGroup===0}">Buttons</button>
 <button data-pad-group="1" aria-pressed="${padGroup===1}">D-pad &amp; shoulders</button></div>
 <p class="quiet" role="status">${esc(note||(padGroup?'The D-pad and left stick share directions.':'Tap a physical button to change its action. Changes save immediately.'))}</p>
 <div class="padBindings">${padGroups[padGroup].map(i=>`<button class="ghost" data-physical="${i}"><b>${padNames[i]}</b>
 <span class="${mapping[i]===16&&shortcut?'ff':''}">${mapping[i]===16&&!shortcut?(i<14?padLabels[i]:'Shortcut off'):padLabels[mapping[i]]}</span></button>`).join('')}</div>
 <div class="between flow"><button class="plain" data-action="resetController">${icon('reset')} Reset defaults</button>
 <button class="gold" data-action="${live?'liveSettings':'gameSettings'}">Done</button></div></div>`);
}
function chooseAction(index){
 if(!Number.isInteger(index)||!padNames[index])return;
 sourceButton=index;
 modal('Assign '+padNames[index],`<div class="sessionPanel padSettings">
 <p class="quiet">Choose an action. If another button uses it, the two buttons swap.</p>
 <div class="padActions">${[0,8,1,9,10,11,12,13,2,3,4,5,6,7,16,17].map(id=>{
   const from=mapping.indexOf(id);
   return `<button class="ghost" data-pad-action="${id}" aria-pressed="${mapping[index]===id&&(id!==16||shortcut)}">
     ${padLabels[id]}${id!==17&&from>=0&&from!==index?`<small>${padNames[from]}</small>`:''}</button>`;
 }).join('')}</div><button class="plain wide" data-action="padCancel">Cancel</button></div>`);
}
function assignButton(id){
 if(sourceButton<0||!Number.isInteger(id)||!padLabels[id])return;
 const i=sourceButton,other=mapping.indexOf(id);
 if(other>=0&&id!==17)mapping[other]=mapping[i];
 mapping[i]=id;
 if(id===16)shortcut=true;
 keepOptions();syncPlayerOptions();
 padSettings(`${padNames[i]} → ${padLabels[id]}${id!==17&&other!==i&&other>=0?'   ·   '+padNames[other]+' → '+padLabels[mapping[other]]:''}`);
}
function speedControls(){
 return `<strong>${live?'Playback speed':'Fast-forward target'}</strong>${rateButtons(live)}
 <p class="quiet">${live?'Tap a speed to play now. 1× restores sound.':'Tap the speed number during play to change it.'} Use ≫${fastName()?' or '+fastName():''} to toggle. Fast-forward mutes sound.</p>
 <div class="inline flow playPrefs switchRow">
 <button class="ghost" data-action="toggleShortcut" aria-pressed="${!!fastName()}">Fast-forward key · ${fastName()||'Off'}</button>
 <button class="ghost" data-action="toggleMenu" aria-pressed="${floating}">Floating button ${floating?'on':'off'}</button></div>`;
}
function dimControls(){
 if(typeof android.companionDim!=='function'||(live?!split:!two))return '';
 return `<div class="liveRow"><strong>Dim lower screen</strong><div class="choice">
 <button data-dim="0" aria-pressed="${!dim}">Off</button>
 <button data-dim="1" aria-pressed="${dim}">After 1 min</button></div></div>
 <p class="quiet">Touch the companion to wake it. The game screen stays bright.</p>`;
}
function textureControls(){
 return `<div class="liveRow"><strong>Texture filter</strong><div class="choice">
 ${filters.map((f,i)=>`<button data-filter="${f}" aria-pressed="${texture===i}">${textureLabels[i]}</button>`).join('')}</div></div>
 <div class="liveRow"><strong>Screen filter</strong><div class="choice">
 ${screenFilters.map((key,i)=>`<button data-output="${key}" aria-pressed="${output===key}">${screenNames[i]}</button>`).join('')}</div></div>
 ${output==='smart'?`<div class="liveRow"><strong>Sharpen</strong><div class="choice">
 <button data-sharpen="0" aria-pressed="${!sharpen}">Off</button>
 <button data-sharpen="1" aria-pressed="${sharpen}">Mild</button></div></div>
 <p class="quiet">Smart smooths uneven pixel steps. Try Mild to bring out edges in buildings and text.</p>`:
 '<p class="quiet">Try Smart for smoother movement at 5×. Crisp keeps hard edges. Edge AA softens diagonals.</p>'}
 ${selectedScale>=3?`<div class="liveRow"><strong>3D scale</strong><div class="choice">
 <button data-adaptive="0" aria-pressed="${!adaptive}">Fixed ${selectedScale}×</button>
 <button data-adaptive="1" aria-pressed="${adaptive}">Adaptive</button></div></div>
 <p class="quiet">Adaptive can drop to ${Math.max(2,selectedScale-2)}× during slowdowns and return to ${selectedScale}×. Fast-forward holds the current scale.</p>`:''}
 <div class="liveRow"><strong>PGXP geometry</strong><div class="choice">
 ${['Auto','Off','On','Precise'].map((name,i)=>`<button data-geometry="${i}" aria-pressed="${geometry===i}">${name}</button>`).join('')}</div></div>
 <div class="liveRow"><strong>Movie colors</strong><div class="choice">
 <button data-movies="0" aria-pressed="${!movies}">Original</button>
 <button data-movies="1" aria-pressed="${movies}">Smooth</button></div></div>
 <p class="quiet">PGXP reduces wobble. Try Precise for extra stability or Off if objects break up. Smooth reduces color fringing in 24-bit video.</p>`;
}
function comparison(){
 return `<div class="liveRow compare"><button class="outline" data-action="hdPanel">${icon('spark')} HD textures</button>
 <div class="choice" role="group" aria-label="Compare graphics">
 <button data-preview="1" aria-pressed="${baseView}">Original 1×</button>
 <button data-preview="0" aria-pressed="${!baseView}">Enhanced</button></div></div>`;
}
// Gallery browsing loads just the visible previews. Only an explicit export writes a report.
const categories=['Unsorted','Terrain','Buildings','Characters','Interface','Effects'];
let gallery=[],galleryStart=0,currentPage=0,previewTicket=0,enhancedPage=false,zoomPage=false;
const marked=new Set();
let tags={};
try{
 const saved=JSON.parse(localStorage.getItem('mistfall-gallery')||'{}');
 for(const id of saved.marked||[])if(/^[0-9a-f]{32}$/.test(id)&&marked.size<16)marked.add(id);
 for(const [id,tag] of Object.entries(saved.tags||{}))if(/^[0-9a-f]{32}$/.test(id)&&Number.isInteger(tag)&&categories[tag])tags[id]=tag;
}catch{}
function rememberGallery(){
 try{localStorage.setItem('mistfall-gallery',JSON.stringify({marked:[...marked],tags}))}catch{}
}
function readGallery(){
 if(!integrated||typeof android.galleryInfo!=='function')return [];
 try{return JSON.parse(android.galleryInfo()).filter(p=>/^[0-9a-f]{32}$/.test(p.id)).slice(0,48)}catch{return []}
}
function hdReportPanel(total,installed4x){
 if(typeof android.exportHdReport!=='function')return '';
 const help=reporting?'Preparing your ZIP…':total?`${total} original + 2× preview ${total===1?'pair':'pairs'} · ${live?'live matches and settings':'export during play for live matches'}`:
    'No saved previews. Save a scene first or export just the stats.';
 return `<div class="hdReport">
 <p class="quiet" id="hdReportNote" role="status">${help}${total&&installed4x?' · includes matching 4× previews':''}</p>
 <button class="outline" id="hdReportButton" data-action="exportHdReport" ${reporting||scenePending?'disabled':''}>
 ${icon('download')} ${reporting?'Saving ZIP…':'Export HD report'}</button></div>`;
}
function exportHdReport(){
 if(!integrated||reporting||importing||launchPending||scenePending||saving||typeof android.exportHdReport!=='function')return;
 // Only fixed UI choices and valid page IDs cross this bridge. No player, file, account or mod data.
 const pages=readGallery().map(({id})=>({id,category:categories[tags[id]]||categories[0],selected:marked.has(id)}));
 if(!pages.length&&!confirm('There are no saved previews. Export an HD report with settings and counts only?'))return;
 const metadata={schema:1,version,serial:Mist.serial,
   requested:{preset:targets[quality][0],scale:selectedScale,aspect:aspects[aspect],
     filter:textureLabels[texture],output:screenNames[outputMode()],adaptive:adaptive&&selectedScale>=3,
     pgxp:['Auto','Off','On','Precise'][geometry],smoothMovies:movies,hd,automatic:canAuto&&autoHD,originalPreview:baseView},
   automaticLibrary:canAuto?libraryInfo():undefined,savedPages:pages.length,installedPages:gameInfo.textures||0,rimElm4x:android.rimElmCount?.()||0,gallery:pages};
 reporting=true;
 $('hdReportButton').disabled=true;
 $('hdReportButton').textContent='Saving ZIP…';
 $('hdReportNote').textContent='Choose a folder in Android and tap Save. Keep Mistfall open until it finishes.';
 if(live&&capturing)$('captureNow').disabled=true;
 try{android.exportHdReport(JSON.stringify(metadata))}catch{window.mistfallReportSaved('failed',0)}
}
window.mistfallWritingReport=()=>{
 if(reporting&&$('modal').open&&$('modaltitle').textContent==='HD textures')
   $('hdReportNote').textContent='Writing the ZIP. Keep Mistfall open until it finishes.';
};
window.mistfallReportSaved=(status,pairs)=>{
 reporting=false;
 const message=status==='saved'?(pairs?`ZIP saved · ${pairs} original + 2× preview ${pairs===1?'pair':'pairs'}.`:
    'ZIP saved with stats only. Save a scene to include previews.'):
    status==='cancelled'?'Export canceled.':'Couldn’t save the ZIP. Check free space and retry in Downloads.';
 if($('modal').open&&$('modaltitle').textContent==='HD textures'){
   const button=$('hdReportButton');
   button.disabled=false;
   button.innerHTML=icon('download')+' Export HD report';
   $('hdReportNote').textContent=message;
   if(live&&capturing)$('captureNow').disabled=false;
 }else toast(message);
};
// Native code verifies the exact page + palette IDs again before every build.
const rimGroups={1:'Ground',2:'Buildings',4:'Foliage',8:'Stone'};
let rimMask=15,rimPages=[],rimIndex=0,rimDetail=true,rimSplit=50,packProgress='';
const rimMatches=pages=>pages.filter(p=>[1,2,4,8].includes(p.group));
function rimPanel(pages,installed){
 if(typeof android.buildRimElm!=='function')return '';
 const matches=rimMatches(pages),n=matches.length;
 const selected=matches.filter(p=>p.group&rimMask).length;
 const counts=Object.keys(rimGroups).map(Number).map(bit=>[bit,matches.filter(p=>p.group===bit).length]);
 const hint=!n?(pages.length?'No matches in this gallery. Save a scene outside a house in Rim Elm.':
   'Save a scene outside in Rim Elm to unlock the 4× pack.'):
   live?'Preview your saved pages here. Save and quit to build a pack.':'Add grass, gravel, wood grain and stone detail to your saved pages.';
 return `<section class="rimCard">
 <div class="between flow"><strong>Rim Elm 4×</strong><span class="pill">${installed?installed+' installed':n?n+' matched':'Local pack'}</span></div>
 <p class="quiet">${hint}</p>
 ${n&&!live?`<div class="rimGroups">${counts.map(([bit,count])=>`<button class="ghost" data-rim-group="${bit}" aria-pressed="${!!(count&&rimMask&bit)}" ${count?'':'disabled'}>${rimGroups[bit]} <span>${count}</span></button>`).join('')}</div>`:''}
 ${n?`<div class="inline flow rimButtons">
 <button class="outline" data-action="compareRim">Compare</button>
 ${live?'':`<button class="gold" data-action="buildRim" ${!selected?'disabled':''}>Build 4× · ${selected}</button>`}</div>`:''}
 </section>`;
}
function buildRim(){
 if(reporting)return toast('Finishing the report…');
 if(live||launchPending||importing||!android.buildRimElm)return;
 const matches=rimMatches(readGallery()).filter(p=>p.group&rimMask);
 if(!matches.length)return;
 if(gameInfo.textures&&!confirm('Replace your installed pack with Rim Elm 4×? Keep any imported pack file to switch back.'))return;
 packProgress='Building Rim Elm 4×';
 $('modal').close();example=false;importing=6;switchTab('party');
 android.buildRimElm(matches.reduce((mask,p)=>mask|p.group,0));
}
// The two streams use different tickets so slow 4× work cannot overwrite a new page.
function compareRim(){
 rimPages=rimMatches(readGallery());
 if(!rimPages.length||!android.previewRimElm)return;
 showRim(0);
}
function showRim(i){
 const p=rimPages[i];
 if(!p)return;
 rimIndex=i;
 const ticket=previewTicket+=2;
 const group=rimGroups[p.group];
 const crop={1:[0,0],2:[64,0],4:[32,0],8:[48,128]}[p.group];
 modal('Rim Elm 4×',`<div class="sessionPanel rimCompare">
 <div class="rimFrame" id="rimFrame" style="--cut:${rimSplit}%;--cx:${-crop[0]*100/64}%;--cy:${-crop[1]*100/64}%" data-detail="${rimDetail}">
 <div class="rimLayer"><img id="rimBefore" alt="Original page"></div>
 <div class="rimLayer rimAfter"><img id="rimAfter" alt="Rim Elm 4× page"></div>
 <div class="rimHandle" aria-hidden="true"></div><span>Original</span><span>4×</span>
 <input type="range" aria-label="Original and 4× split" id="rimSlider" value="${rimSplit}" min="0" max="100"></div>
 <div class="rimControls"><select id="rimSelect" aria-label="Texture and palette">${rimPages.map((q,k)=>`<option value="${k}" ${i===k?'selected':''}>${rimGroups[q.group]} ${rimPages.slice(0,k+1).filter(a=>a.group===q.group).length}</option>`).join('')}</select>
 <div class="between"><button class="ghost" data-action="rimPrev" aria-label="Previous texture" ${i?'':'disabled'}>‹</button>
 <span>${i+1}/${rimPages.length}</span><button class="ghost" data-action="rimNext" aria-label="Next texture" ${i+1<rimPages.length?'':'disabled'}>›</button></div>
 <p class="quiet" id="rimStatus" role="status">Preparing ${group.toLowerCase()}…</p>
 <button data-action="rimZoom" class="outline wide" id="rimZoom">${rimDetail?'Full page':'Detail'}</button>
 <button class="gold wide" data-action="hdPanel">HD textures</button></div></div>`);
 $('rimFrame').dataset.page=p.id;
 $('rimSelect').onchange=()=>showRim(+$('rimSelect').value);
 $('rimSlider').oninput=()=>{
   rimSplit=+$('rimSlider').value;
   $('rimFrame').style.setProperty('--cut',rimSplit+'%');
 };
 android.previewPage(p.id,false,ticket-1);
 android.previewRimElm(p.id,ticket);
}
function scenePanel(){
 if(typeof android.galleryInfo!=='function')return '';
 const pages=readGallery(),total=pages.length,installed4x=gameInfo.textures?android.rimElmCount?.()||0:0;
 const description=live?(capturing?'Save the current view to browse its palette pages.':total?'Showing the last saved scene.':'Enable capture in Visuals before Play.'):
   armScene?'On for one launch. In Rim Elm, open Settings → HD textures → Save scene.':total?'Open Gallery for manual 2× packs. Saving a new scene replaces this gallery.':'Enable capture, then use Settings → HD textures → Save scene during play.';
 return `${rimPanel(pages,installed4x)}<section class="sceneCard">
 <div class="between flow"><strong>Scene capture</strong><span class="pill">${total?total+' saved':'4 & 8 bit'}</span></div>
 <p class="quiet">${description}</p>
 <div class="inline flow switchRow">
 ${live?(capturing?`<button class="gold" data-action="saveScene" id="captureNow" ${scenePending||reporting?'disabled':''}>${scenePending?'Saving…':'Save scene'}</button>`:''):
 `<button class="${armScene?'outline':'gold'}" data-action="armScene" aria-pressed="${armScene}">${armScene?'Capture enabled':'Capture on next Play'}</button>`}
 ${total?'<button class="ghost" data-action="gallery">Gallery</button>':''}
 </div>
 <div role="status" id="sceneNotice"></div>${hdReportPanel(total,installed4x)}</section>`;
}
function saveScene(){
 if(!live||!capturing||scenePending||reporting)return;
 if(readGallery().length&&!confirm('Replace the saved gallery with this scene? Your installed pack stays in place.'))return;
 scenePending=true;
 if(typeof android.exportHdReport==='function')$('hdReportButton').disabled=true;
 $('captureNow').disabled=true;$('captureNow').textContent='Saving…';
 control('capture');
}
window.mistfallScene=error=>{
 scenePending=false;
 const visible=$('modal').open&&$('modaltitle').textContent==='HD textures';
 if(!error){
   if(visible){
     if(android.buildRimElm&&rimMatches(readGallery()).length)hdPanel();
     else openGallery();
   }
   else toast('Scene saved. Open HD textures → Gallery.');
 }else if(visible){
   hdPanel();
   $('sceneNotice').textContent=error;
 }else toast(error);
};
function openGallery(){
 gallery=readGallery();
 if(!gallery.length)return report('Save a scene in Rim Elm first.');
 for(const id of marked)if(!gallery.some(p=>p.id===id))marked.delete(id);
 rememberGallery();
 showGrid(0);
}
window.mistfallPreview=(ticket,id,png)=>{
 if(!$('modal').open)return;
 if($('modaltitle').textContent==='Rim Elm 4×'){
   if((ticket!==previewTicket&&ticket!==previewTicket-1)||$('rimFrame').dataset.page!==id)return;
   const status=$('rimStatus'),img=$(ticket===previewTicket?'rimAfter':'rimBefore');
   const fail=()=>{status.textContent='Preview unavailable. Reopen the gallery and try again.'};
   if(!png)return fail();
   img.onerror=fail;
   const before=$('rimBefore'),after=$('rimAfter');
   img.onload=()=>{
     if(before.naturalWidth&&after.naturalWidth)status.textContent='Drag to compare';
   };
   img.src='data:image/png;base64,'+png;
   return;
 }
 if(ticket!==previewTicket)return;
 const slot=$('tex-'+id);
 if(!slot)return;
 if(!png){slot.alt='Unavailable';return}
 slot.src='data:image/png;base64,'+png;
};
function showGrid(start){
 galleryStart=Math.max(0,Math.min(start,6*Math.floor((gallery.length-1)/6)));
 const slice=gallery.slice(galleryStart,galleryStart+6),ticket=++previewTicket;
 const selected=marked.size;
 modal('Texture gallery',`<div class="sessionPanel gallery">
 <div class="between"><button class="ghost" data-action="gridPrev" aria-label="Previous six pages" ${galleryStart?'':'disabled'}>‹</button>
 <span>${galleryStart+1}–${galleryStart+slice.length} of ${gallery.length} · ${selected} selected</span>
 <button class="ghost" data-action="gridNext" aria-label="Next six pages" ${galleryStart+6>=gallery.length?'disabled':''}>›</button></div>
 <div class="sheets">${slice.map((p,i)=>`<button class="ghost" data-gallery-page="${galleryStart+i}" aria-pressed="${marked.has(p.id)}">
 <img id="tex-${p.id}" alt="Page ${galleryStart+i+1}"><span>${marked.has(p.id)?'✓ ':''}${categories[tags[p.id]]||'Page '+(galleryStart+i+1)} · ${p.bpp}-bit</span></button>`).join('')}</div>
 <p class="quiet">${live?'Tap to select pages. Save and quit to build a pack.':'Tap to compare. Choose up to 16 pages for 2× smoothing.'}</p>
 <div class="inline flow switchRow"><button class="ghost" data-action="hdPanel">HD textures</button>
 ${live?'<button class="outline" data-action="close">Done</button>':`<button class="gold" data-action="buildPilot" ${selected?'':'disabled'}>Build 2× pack${selected?' · '+selected:''}</button>`}</div></div>`);
 for(const p of slice)android.previewPage(p.id,false,ticket);
}
function showPage(index,enhanced=false,zoom=false){
 if(!Number.isInteger(index)||!gallery[index])return;
 currentPage=index;enhancedPage=enhanced;zoomPage=zoom;
 const p=gallery[index],picked=marked.has(p.id),ticket=++previewTicket;
 modal('Page '+(index+1)+' of '+gallery.length,`<div class="sessionPanel gallery">
 <div class="sheetView"><div class="sheetScroll"><button class="sheetZoom" aria-label="Toggle zoom" data-action="zoomPage" aria-pressed="${zoom}">
 <img class="${zoom?'enlarged':''}" id="tex-${p.id}" alt="Texture page preview"></button></div>
 <div class="sheetInfo"><div class="choice">
 <button data-action="pageOriginal" aria-pressed="${!enhanced}">Original</button>
 <button data-action="pageEnhanced" aria-pressed="${enhanced}">2×</button></div>
 <p class="quiet">${p.bpp}-bit · ${p.draws.toLocaleString()} draws<br>${enhanced?'512 × 512':'256 × 256'} · Tap to zoom</p>
 <label class="quiet" for="pageTag">Category</label>
 <select id="pageTag">${categories.map((label,i)=>`<option value="${i}" ${(tags[p.id]||0)===i?'selected':''}>${label}</option>`).join('')}</select>
 <button class="outline wide" id="pickPage" data-action="togglePage" aria-pressed="${picked}">${picked?'✓ Selected':'Select page'}</button>
 <button class="pageName" data-action="copyPage" title="Copy page filename" aria-label="Copy page filename">${icon('copy')}${p.id.slice(0,10)}…</button></div></div>
 <div class="between sheetNav"><button class="ghost" data-action="prevPage" aria-label="Previous page" ${index?'':'disabled'}>‹</button>
 <button class="gold" id="galleryReturn" data-action="backGrid">Gallery · ${marked.size} selected</button>
 <button class="ghost" data-action="nextPage" aria-label="Next page" ${index+1<gallery.length?'':'disabled'}>›</button></div></div>`);
 $('pageTag').onchange=()=>tagPage(+$('pageTag').value);
 android.previewPage(p.id,enhanced,ticket);
}
function tagPage(tag){
 if(!categories[tag]||!gallery[currentPage])return;
 const id=gallery[currentPage].id;
 if(tag)tags[id]=tag;else delete tags[id];
 rememberGallery();
}
function togglePage(){
 const id=gallery[currentPage].id;
 if(marked.has(id))marked.delete(id);
 else if(marked.size===16)return toast('Select up to 16 pages per pack.');
 else marked.add(id);
 rememberGallery();
 const b=$('pickPage');
 b.textContent=marked.has(id)?'✓ Selected':'Select page';b.setAttribute('aria-pressed',String(marked.has(id)));
 $('galleryReturn').textContent='Gallery · '+marked.size+' selected';
}
function buildPilot(){
 if(reporting)return toast('Finishing the report…');
 if(live||launchPending||importing||!marked.size||marked.size>16)return;
 if(gameInfo.textures&&!confirm('Replace your installed pack with the selected pages? Keep the original pack file to switch back.'))return;
 packProgress='Building 2× pilot pack';
 $('modal').close();example=false;importing=6;switchTab('party');
 android.buildPilot([...marked].join(','));
}
Object.assign(actions,{
 buildRim,compareRim,rimPrev:()=>showRim(rimIndex-1),rimNext:()=>showRim(rimIndex+1),
 rimZoom:()=>{
   rimDetail=!rimDetail;
   $('rimFrame').dataset.detail=String(rimDetail);
   $('rimZoom').textContent=rimDetail?'Full page':'Detail';
 },
 armScene:()=>{armScene=!armScene;drawLaunch();hdPanel()},saveScene,exportHdReport,gallery:openGallery,
 gridPrev:()=>showGrid(galleryStart-6),gridNext:()=>showGrid(galleryStart+6),
 prevPage:()=>showPage(currentPage-1),nextPage:()=>showPage(currentPage+1),
 copyPage:()=>{copyingPage=true;android.copy('vram-write-'+gallery[currentPage].id+'.png')},
 backGrid:()=>showGrid(6*Math.floor(currentPage/6)),togglePage,buildPilot,
 pageOriginal:()=>showPage(currentPage,false,zoomPage),pageEnhanced:()=>showPage(currentPage,true,zoomPage),
 zoomPage:()=>showPage(currentPage,enhancedPage,!zoomPage)
});

function refreshScan(){
 const on=!!video?.scan,n=video?.found||0,result=video?.scanResult||'';
 const count=$('scanStatus');
 if(!count)return;
 const reported=result==='activity',pending=scanPending!==null;
 const active=on||n||result;
 const state=on?'Scanning':result==='error'?'Save failed':result==='empty'?'No activity':active?'Stopped':'Ready to scan';
 count.textContent=active?`${state} · ${n.toLocaleString()} texture ${n===1?'ID':'IDs'}${n>=2048?' · Limit reached':''}`:state;
 const toggle=$('scanToggle');
 toggle.disabled=pending;
 toggle.textContent=pending?(scanPending?'Starting…':'Stopping…'):on?'Stop scan':n||reported?'Resume scan':'Start scan';
 toggle.setAttribute('aria-pressed',String(on));
 $('scanDetails').textContent=active?`${(video.uploads||0).toLocaleString()} uploads · ${video.pages||0} pages · ${(video.draws||0).toLocaleString()} draws · ${(video.copies||0).toLocaleString()} copies`:'';
 $('matchStatus').textContent=gameInfo.textures?
   `Pack ${video?.hd?'on':baseView?'off in preview':'off'} · ${video?.hits||0} upload matches · ${(video?.indexedHits||0).toLocaleString()} indexed draws matched`:
   canAuto?'Automatic 4× works without a pack.':'Scanning works without a pack.';
 const phase=[state,pending,reported,n>0,n>=2048,!!video?.movieWrites,!!video?.draws,!!video?.copies,!!video?.masked].join('-');
 if(count.dataset.phase===phase)return;
 count.dataset.phase=phase;
 const button=$('scanExport');
 button.disabled=on||pending||(!reported&&(!n||result==='error'||result==='empty'));
 button.dataset.action=reported?'exportActivity':'exportScan';
 button.textContent=reported?'Export activity':'Export CSV';
 let hint='Start before loading a save or walking through a door.';
 if(on){
   if(n>=2048)hint='The list is full. Stop and export the scan.';
   else if(n)hint=video.masked?'Masked uploads are labeled in the CSV. Stop to save.':'Texture IDs found. Stop to save the CSV.';
   else if(video.draws||video.copies)hint='The game is reusing graphics. Load a save, or stop and export the activity report.';
   else if(video.movieWrites)hint='Movie data detected. Continue to a 3D scene.';
   else hint='Waiting for the game to load textures. Try loading a save.';
 }else if(result==='error')hint='Could not save. Free some space, then resume and stop again.';
 else if(result==='empty')hint='No transfers or textured draws. Try Scan on next Play in Visuals.';
 else if(reported)hint='No new IDs. Export activity to check the scan. Your last texture list is safe.';
 else if(n)hint='Saved. Export this scan to share its texture IDs.';
 $('modalmsg').textContent=hint;
}
function libraryInfo(){
 if(live&&video?.automatic?.library)return video.automatic.library;
 try{return JSON.parse(android.automaticInfo())}catch{return {}}
}
function sizeText(bytes){
 const mib=(bytes||0)/1048576;
 return (mib>0&&mib<1?'<1':Math.round(mib))+' MiB';
}
function textureMode(panel=false){
 const enabled=live?!!video?.gpu:quality!==3,available=enabled&&!baseView;
 return `<div class="choice" role="group" aria-label="Game textures">
 <button ${panel?'id="panelOriginal" ':''}data-hd="0" aria-pressed="${!hd||!available}" ${available?'':'disabled'}>Original</button>
 <button ${panel?'id="panelHD" ':''}data-hd="1" aria-pressed="${hd&&available}" ${available?'':'disabled'}>HD</button></div>`;
}
function autoPanel(){
 if(!canAuto)return '';
 const lib=libraryInfo();
 const stat=(id,name)=>`<div><b id="${id}">0</b>${name}</div>`;
 return `<section class="autoPanel">
 <div class="between flow"><strong>Game textures</strong>${textureMode(true)}</div>
 <p class="quiet" id="autoNote" role="status"></p>
 ${live?`<div class="autoNumbers">${stat('autoFound','Found')}${stat('autoBuilt','Built')}${stat('autoUsed','Active')}${stat('autoReused','Reused')}</div>
 <p class="quiet" id="autoDetail"></p>`:''}
 <div class="autoStorage"><div class="between flow"><b>Automatic 4× library</b><span id="autoSpace"></span></div>
 <progress id="autoMeter" aria-label="Automatic library space used" max="536870912" value="0"></progress>
 <div class="between flow"><span id="autoSaved"></span>
 ${live?'':`<button class="plain" data-action="clearAutomatic" ${lib.saved&&!clearingAuto?'':'disabled'}>${clearingAuto?'Clearing…':'Clear library'}</button>`}</div></div>
 ${gameInfo.textures?`<div class="between flow autoPolicy"><b>Unmatched textures in HD</b>
 <div class="choice"><button data-auto-mode="0" aria-pressed="${!autoHD}" ${baseView?'disabled':''}>Keep original</button>
 <button data-auto-mode="1" aria-pressed="${autoHD}" ${baseView?'disabled':''}>Auto 4×</button></div></div>`:''}
 <p class="quiet">HD uses your installed pack first. Automatic 4× enhances eligible pages on this device.${live?' Found and Built count automatic pages this session.':''}</p>
 </section>`;
}
function refreshAutomatic(){
 const a=video?.automatic||{},lib=libraryInfo();
 const gpu=live?!!video?.gpu:quality!==3;
 const showing=hd&&gpu&&!baseView,active=showing?(a.active||0)+(a.packActive||0):0;
 const update=(id,value)=>{const node=$(id),label=String(value);if(node.textContent!==label)node.textContent=label};
 if(live){
   const strip=$('textureStrip');
   strip.dataset.busy=String(!!(showing&&a.busy));
   update('stripTitle',!gpu?(video?'Software':'Starting'):baseView?'Preview':showing&&a.busy?'Building':'Textures');
   update('seenNow',a.discovered||0);update('madeNow',a.generated||0);
   update('activeNow',active);update('sizeNow',sizeText(lib.bytes));
   $('normalTextures').setAttribute('aria-pressed',String(!showing));
   $('hdTextures').setAttribute('aria-pressed',String(showing));
   $('normalTextures').disabled=$('hdTextures').disabled=!gpu||baseView;
 }
 if(!$('modal').open||$('modaltitle').textContent!=='HD textures')return;
 $('panelOriginal').disabled=$('panelHD').disabled=!gpu||baseView;
 $('panelOriginal').setAttribute('aria-pressed',String(!showing));
 $('panelHD').setAttribute('aria-pressed',String(showing));
 let note=live&&!video?'Waiting for the renderer…':!gpu?'Choose a GPU preset to use HD textures.':baseView?'Return to Enhanced in Settings to compare textures at your saved resolution.':
   !hd?'Original game textures. Your packs, library and resolution stay in place.':
   !autoHD?'Using your installed pack only. Unmatched textures stay original.':
   !live?'Automatic HD is ready. Press Play and explore any area. No scan needed.':
   video?.rgb24?'Movies use original textures.':a.busy?'Building a 4× page in the background…':
   active?'HD textures in use. Switch to Original to compare at the same resolution.':'Waiting for stable 3D textures. Walk through the area for a few seconds.';
 if(lib.limited)note+=' Storage limited. Some pages may only last this session.';
 if(a.errors)note+=' '+a.errors+' texture processing '+(a.errors===1?'error.':'errors.');
 update('autoNote',note);
 if(live){
   update('autoFound',a.discovered||0);update('autoBuilt',a.generated||0);update('autoUsed',active);
   update('autoReused',a.reused||0);
   update('autoDetail',`Active in the last 90 frames · ${showing?a.active||0:0} automatic + ${showing?a.packActive||0:0} pack. ${a.skipped||0} skipped this session.`);
 }
 update('autoSpace',sizeText(lib.bytes)+' / 512 MiB');
 update('autoSaved',(lib.saved||0)+' saved '+(lib.saved===1?'page':'pages'));
 $('autoMeter').value=lib.bytes||0;
}
function clearAutomatic(){
 if(!canAuto||live||launchPending||importing||reporting||clearingAuto||!libraryInfo().saved)return;
 if(!confirm('Delete the automatic 4× library? It can rebuild during play. Your saved gallery, installed pack and memory card will stay in place.'))return;
 clearingAuto=true;importing=7;drawLaunch();
 $('progressLabel').textContent='Clearing texture library…';
 $('modal').close();
 try{android.clearAutomatic()}catch{window.mistfallCleared(false)}
}
window.mistfallCleared=ok=>{
 if(!clearingAuto)return;
 clearingAuto=false;importing=0;drawLaunch();hdPanel();
 toast(ok?'Automatic library cleared.':'Could not clear the library. Quit the game and try again.');
};
function switchTextures(master,automatic){
 if(!integrated||importing||launchPending||baseView||(live?!video?.gpu:quality===3))return;
 if(!canAuto&&!gameInfo.textures)return;
 const panel=$('modal').open&&$('modaltitle').textContent==='HD textures';
 const scroll=$('modal').scrollTop;
 hd=master;autoHD=gameInfo.textures?automatic:true;
 keepOptions();syncPlayerOptions();
 if(live){
   if(canAuto)refreshAutomatic();
   if(!split)return playSetting('textures');
   control('textures');
 }else drawVisuals();
 if(panel){hdPanel();$('modal').scrollTop=scroll}
 else if(live&&$('modal').open)liveSettings();
}
function hdPanel(){
 if(!integrated||importing||launchPending)return;
 const count=gameInfo.textures||0,enabled=live?video?.gpu:quality!==3;
 const ready=android.scanReady(),activity=android.activityReady?.();
 const scan=`<section><div class="between flow"><strong>Texture scan</strong>
 ${live?'':`<button class="ghost" data-action="armScan" aria-pressed="${armScan}">Scan on next Play · ${armScan?'On':'Off'}</button>`}</div>
 ${live?`<p id="scanStatus" class="liveReadout"></p><p class="quiet" id="scanDetails"></p>`:
 `<p class="quiet">${armScan?'The next session will scan from the first frame. Stop it in Settings → HD textures.':'Start a scan in Settings during play or enable it here for one launch.'}</p>`}
 <div class="inline flow switchRow">
 ${live?`<button id="scanToggle" class="gold" data-action="toggleScan">Start scan</button>`:''}
 <button id="scanExport" class="outline" data-action="exportScan" ${ready?'':'disabled'}>${icon('download')} ${live?'Export CSV':'Export last CSV'}</button>
 ${!live&&activity?'<button class="ghost" data-action="exportActivity">Export last activity</button>':''}</div>
 <p id="modalmsg" class="quiet" role="status">The scan CSV contains only IDs, coordinates and counts.</p></section>`;
 const pack=`<section><div class="between flow"><strong>${count?count.toLocaleString()+' installed':'No pack installed'}</strong>
 ${count&&!canAuto?`<div class="choice"><button data-hd="0" aria-pressed="${!hd}" ${live&&!enabled?'disabled':''}>Off</button><button data-hd="1" aria-pressed="${hd}" ${enabled?'':'disabled'}>On</button></div>`:'<span class="pill">SCUS-94254</span>'}</div>
 ${live?`<p class="liveReadout" id="matchStatus"></p>
 <p class="quiet">${count?'Indexed pages change on the next draw. Re-enter the area to reload other textures.':'Import a pack from Visuals after quitting the game.'}</p>`:
 `<p class="quiet">Use a SwanStation VRAM replacement ZIP or a single PNG named with its texture ID. Each import replaces the pack.</p>
 <button class="outline" data-action="chooseTextures">${icon('upload')} ${count?'Replace':'Import'} pack</button>`}
 ${enabled?'':'<p class="quiet">Scanning works in software mode. Use a GPU preset to display replacements.</p>'}</section>`;
 modal('HD textures',`<div class="sessionPanel packSheet">${autoPanel()}${live&&count?pack:''}${scenePanel()}${live?(count?scan:scan+pack):pack+scan}
 <button class="ghost wide" data-action="${live?'liveSettings':'close'}">${live?'Back to settings':'Done'}</button></div>`);
 if(canAuto)refreshAutomatic();
 if(live){$('scanStatus').dataset.phase='';refreshScan()}
}
function toggleScan(){
 if(!live||scanPending!==null)return;
 const start=!video?.scan;
 scanPending=start;
 try{
   control(start?'scanOn':'scanOff');
   if(!split&&start)$('modal').close();
   else refreshScan();
   setTimeout(()=>{
     if(scanPending!==start)return;
     scanPending=null;
     if($('modal').open&&$('modaltitle').textContent==='HD textures'){
       refreshScan();report('No response from the player. Resume play and try again.');
     }
   },4000);
 }catch(e){scanPending=null;throw e}
}
function exportReport(activity){
 if(saving||video?.scan||scanPending!==null)return;
 if(live&&(video?.scanResult==='error'||video?.scanResult==='empty'||(!activity&&!video?.found)))return;
 if(activity?!android.activityReady():!android.scanReady())return report('No saved report yet.');
 saving=activity?'Mistfall-activity.csv':'Mistfall-textures.csv';
 try{if(activity)android.exportActivity();else android.exportScan()}
 catch{saving='';report('Could not open the picker. Try again.')}
}
function achievementInfo(){
 if(!integrated||typeof android.achievementInfo!=='function')return null;
 try{return JSON.parse(android.achievementInfo())}catch{return null}
}
function achievementPanel(){
 const a=achievementInfo();
 if(!a||live&&!a.signedIn&&!a.remembered&&a.status!=='signing')return '<section id="achievements" hidden></section>';
 const states={
  signing:'Signing in…',ready:'Ready for unpatched play',identifying:'Checking disc and syncing progress…',
  patched:'Off for this session · Patches enabled',active:'Softcore active',pending:'Offline · Unlocks pending. Keep playing to retry.',
  error:'Server rejected an update. Check your online progress.',invalid:'Sign-in expired or rejected. Sign in again.',
  offline:'Could not connect. Check your network.',unknown:'Unrecognized disc. Achievements are off.',
  unavailable:'Client unavailable. Check the app installation.',failed:'Could not load achievements. Reopen the game to retry.',
  clearFailed:'Could not remove saved login. Try signing out again.'
 };
 const status=states[a.status]||'Optional · Softcore for unpatched games';
 const progress=a.total?` · ${a.unlocked}/${a.total} earned`:'';
 const signOut=a.signedIn||a.remembered||a.status==='signing'||a.status==='clearFailed';
 return `<section id="achievements"><h3>RetroAchievements</h3>
 <p>${a.user?`<strong>${esc(a.user)}</strong> · `:''}${esc(status)}${esc(progress)}</p>
 ${a.last?`<p class="quiet">Last unlock · ${esc(a.last)}</p>`:''}
 ${a.signedIn&&!a.remembered?'<p class="quiet">This login lasts until the app closes.</p>':''}
 <div class="inline flow">
 ${live?'':`${a.status==='offline'&&a.remembered?'<button class="outline" data-account="retry">Retry</button>':''}
 <button class="outline" data-account="${signOut?'logout':'login'}">${signOut?(a.status==='signing'?'Cancel':'Sign out'):'Sign in'}</button>`}
 <a href="https://retroachievements.org/game/11299" target="_blank" rel="noreferrer">View Legaia achievements ↗</a>
 </div></section>`;
}
window.mistfallAchievements=()=>{
 if(!$('modal').open)return;
 const panel=document.getElementById("achievements");
 if(panel)panel.outerHTML=achievementPanel();
};
// A recording is always opt-in and scoped to this app session. No status or
// image data enters localStorage, backup files, network calls or profiles.
const canRecord=integrated&&typeof android.battleAction==='function';
let reportBattle={running:false,size:0,battles:0,shots:0,marks:0};
let pictureChoice=false,battleSaving=false,battleMessage='',battleCommand='';
const inBattlePanel=()=>$('modal').open&&$('modaltitle').textContent==='Battle report';
function battleTools(){
 const state=reportBattle;
 const hidden=!canRecord||!live;
 $('battleTools').hidden=hidden;
 if(hidden)return;
 if($('battleOpen').dataset.recording!==String(state.running)){
   $('battleOpen').dataset.recording=String(state.running);
   $('battleOpen').textContent=state.running?'REC · Report':'Battle report';
 }
 $('battlePin').hidden=!state.running;
 $('battlePin').disabled=!!battleCommand||battleSaving;
}
function battlePanel(){
 if(!canRecord)return;
 const s=reportBattle;
 modal('Battle report',`<section class="battlePanel">
 <div class="between"><strong id="recTitle"></strong><span id="recMode"></span></div>
 <div class="recCounters">
 <div><b id="recFights"></b>Battles</div><div><b id="recSamples"></b>Readings</div>
 <div><b id="recMarks"></b>Marks</div><div><b id="recImages"></b>Images</div></div>
 <div id="recOptions" class="choice" role="group" aria-label="Report contents">
 <button data-action="battleData" id="recData">Data only</button>
 <button data-action="battlePhotos" id="recPhotos">Data + game images</button></div>
 <p id="recHint"></p>
 <div class="recButtons">
 <button class="gold" id="recStart" data-action="battleStart">Start recording</button>
 <button class="outline" id="recStop" data-action="battleStop">Stop</button>
 <button class="gold" id="recExport" data-action="battleExport">${icon('download',true)} Export battle report</button>
 </div>
 <div id="recMessage" role="status"></div>
 <div id="recWarning" class="quiet"></div>
 <p class="quiet">Only the latest 2,400 readings stay in memory, about 10 minutes of play. Export one ZIP before closing Mistfall. It can contain in-game names. No save, disc, account or full memory dump. Nothing uploads automatically.</p>
 <div class="between"><button class="plain" id="recClear" data-action="battleClear">Clear recording</button>
 <button class="ghost" data-action="close">Done</button></div></section>`);
 refreshBattle();
}
function refreshBattle(){
 battleTools();
 if(!inBattlePanel())return;
 const s=reportBattle,has=s.size>0,locked=s.running||has;
 const photos=locked?s.pictures:pictureChoice;
 const busy=battleSaving||!!battleCommand;
 $('recTitle').textContent=s.running?(live?'Recording':'Ready for Play'):has?'Recording stopped':'Ready to record';
 $('recMode').textContent=photos?'With game images':'Data only';
 for(const [id,n] of Object.entries({recFights:s.battles,recSamples:s.size,recMarks:s.marks,recImages:s.shots}))$(id).textContent=fmt(n);
 $('recOptions').hidden=locked;
 $('recData').setAttribute('aria-pressed',String(!photos));
 $('recPhotos').setAttribute('aria-pressed',String(photos));
 const hint=has&&!s.running?'Export the ZIP or clear this recording to start a new one.':
   (live?'Record one fight and return to the field. ':'Press Play, fight once and return to the field. ')+
   'Tap Mark on Party if you see a jump or mismatch. '+(photos?
    'Capture up to 16 game images during battle, on return to the field and at marks. Pause before Mark for a closer match.':
   'Includes game readings and live portrait timing. Tap Mark during a twitch to flag the surrounding frames. No images are taken.');
 $('recHint').textContent=hint;
 $('recStart').hidden=locked;
 $('recStop').hidden=!s.running;
 $('recClear').hidden=!has||s.running;
 $('recExport').hidden=!has;
 for(const id of ['recData','recPhotos','recStart','recStop','recClear','recExport'])$(id).disabled=busy;
 $('recMessage').textContent=battleMessage||(s.running&&has?'Export stops recording. You can retry a canceled save.':'');
 $('recWarning').textContent=[s.failures?`${fmt(s.failures)} ${s.failures===1?'image':'images'} missed. The readings are still available.`:'',
    s.dropped?`${fmt(s.dropped)} older readings rolled off.`:'',
    s.pending?'Waiting for a game image…':''].filter(Boolean).join(' ');
}
function battleSend(command){
 if(!canRecord||battleSaving||battleCommand)return;
 if(reporting||importing||launchPending||scenePending||saving){toast('Finish the current file operation first.');return}
 const s=reportBattle;
 if((command==='start'||command==='photos')&&(s.running||s.size))return;
 if(command==='mark'&&(!s.running||!live)||command==='stop'&&!s.running)return;
 if(command==='mark')MistDashboard.markLive();
 if(command==='clear'&&(s.running||!s.size||!confirm('Clear this recording from memory? Exported ZIP files will stay on your device.')))return;
 if(command==='export'){
   if(!s.size)return;
   if(!s.battles&&!confirm('No battles detected. Save the diagnostic readings anyway?'))return;
   reporting=battleSaving=true;
   battleMessage='Choose Downloads and tap Save in Android.';
 }else {battleCommand=command;battleMessage=''}
 refreshBattle();
 try{android.battleAction(command)}catch{window.mistfallBattleSaved('failed')}
}
window.mistfallBattle=s=>{
 const event=s.event;
 if(['started','stopped','cleared','marked','failed','unavailable'].includes(event))battleCommand='';
 reportBattle=s;
 MistDashboard.recordMotion(s.running);
 if(!s.running||event==='started')poseProbe=null;
 if(event==='started'){
   pictureChoice=false;
   if(inBattlePanel())$('modal').close();
   toast(live?'Recording · Tap Mark on Party to flag a moment.':'Recording will begin when you press Play.');
 }else if(event==='marked')toast('Moment marked · '+s.marks);
 else if(event==='cleared')battleMessage='Recording cleared.';
 else if(event==='failed'||event==='unavailable'){
   battleMessage=event==='failed'?'Recording stopped. Try exporting the available readings.':'Wait for the game to start.';
   if(!inBattlePanel())toast(battleMessage);
 }
 refreshBattle();
};
window.mistfallBattleSaved=result=>{
 battleCommand='';
 if(result==='writing')battleMessage='Writing the battle ZIP…';
 else{
   if(battleSaving)reporting=battleSaving=false;
   battleMessage=({saved:'Battle ZIP saved. You can send that one file.',
     cancelled:'Save canceled. Your recording is still here.',busy:'Finish the other file operation first.',
     empty:'No readings yet. Start the game and try again.'})[result]||'Couldn’t save the ZIP. Check free space and try Downloads.';
   if(!inBattlePanel())toast(battleMessage);
 }
 refreshBattle();
};
// Record a short sample of the WebView's animation timeline while a report
// is running. The 250 ms status timer cannot measure individual steps.
// No continuous polling during normal play and no image data in the report.
let poseProbe=null;
function poseStep(animation,n){
 const progress=animation?.effect?.getComputedTiming?.().progress;
 return Number.isFinite(progress)?Math.min(n-1,Math.floor(progress*n+1e-8)):null;
}
function probePlayback(strip,animation){
 if(!reportBattle.running||typeof requestAnimationFrame!=='function')return;
 if(poseProbe?.animation===animation)return poseProbe.data;
 const n=strip.children.length,seen=new Set();
 const data={target:MistDashboard.portraitFPS,ms:0,changes:0,distinct:0,maxGapMs:0,skipped:0};
 const probe=poseProbe={animation,data};
 let start,previous,lastChange;
 function sample(now){
   if(poseProbe!==probe)return;
   if(!reportBattle.running||!live||page!=='party'||document.hidden||!strip.isConnected||
      animation.playState!=='running'){poseProbe=null;return}
   if(animation.pending){requestAnimationFrame(sample);return}
   const step=poseStep(animation,n);
   if(step==null){poseProbe=null;return}
   const absolute=(animation.effect.getComputedTiming().currentIteration||0)*n+step;
   if(start===undefined)start=lastChange=now;
   data.ms=Math.round(now-start);
   data.maxGapMs=Math.max(data.maxGapMs,Math.round(now-lastChange));
   if(previous!==undefined&&absolute>previous){
     data.changes++;
     data.skipped+=absolute-previous-1;
     lastChange=now;
   }
   previous=absolute;
   data.distinct=seen.add(step).size;
   if(data.ms<Math.max(2000,n*1000/data.target))requestAnimationFrame(sample);
 }
 requestAnimationFrame(sample);
 return data;
}
// Report the dashboard's rendered text, independently of the original native
// values. Only known numeric, status and game label elements are included.
function recordView(id){
 if(!canRecord||typeof android.battleView!=='function')return;
 try{
   const row=node=>{
     const result={health:node.dataset.health,turn:node.dataset.turn};
     if(node.dataset.portrait!=null)result.portrait=node.dataset.portrait||'icon';
     // Only sample the animation timeline during an explicit recording.
     // A pose count alone cannot tell us if Android actually ran the loop.
     if(result.portrait==='model'&&!$('encounter').hidden){
       const strip=node.querySelector?.('.liveNow')?null:node.querySelector?.('.poseStrip');
       const animation=strip?.getAnimations?.().find(a=>a.animationName==='battleIdle'&&a.playState==='running');
       if(animation){
         const step=poseStep(animation,strip.children.length);
         if(step!=null){
           result.poseStep=step;
           result.playback=probePlayback(strip,animation);
         }
       }
     }
     for(const el of node.querySelectorAll('[data-read]'))result[el.dataset.read]=el.textContent;
     return result;
   };
   const view={tab:page,paused:stopped,dual:split,dialog:$('modal').open,
     viewport:{width:window.innerWidth,height:window.innerHeight,density:window.devicePixelRatio}};
   if(page==='party')Object.assign(view,{arts:turnInfo,board:document.body.dataset.board,scene:$('scene').textContent,
     label:$('saveLabel').textContent,changes:!board.changes,
     stats:battleInfo.live,victory:onResults?battleInfo.victory:null,
     capture:video?.portraitCapture?{...video.portraitCapture,live:MistDashboard.liveStats(video.portraitMark===true),lock:MistDashboard.portraitLock()}:undefined,
     poses:frame?.enemies?.map(MistDashboard.poseCount)||[],motion:document.body.dataset.motion==='true',
     gold:$('resources').hidden||$('wallet').hidden?null:$('wallet').textContent,
     party:Array.from($('partyGrid').children,row),enemies:Array.from($('opponents').children,row)});
   if(page==='arts')Object.assign(view,{hero,budget:$('budget').textContent});
   // Preserve the rest of the sample if a large party or label leaves
   // little room for the optional trace in the 4096-byte native bridge.
   let payload=JSON.stringify(view);
   const trace=view.capture?.live?.trace;
   if(trace&&new TextEncoder().encode(payload).length>4032){
     delete view.capture.live.trace;
     payload=JSON.stringify(view);
   }
   android.battleView(id,payload);
 }catch{} // Keep diagnostics independent of emulation and WebView rendering.
}
Object.assign(actions,{battlePanel,battleMark:()=>battleSend('mark'),battleStop:()=>battleSend('stop'),
 battleStart:()=>battleSend(pictureChoice?'photos':'start'),battleExport:()=>battleSend('export'),
 battleClear:()=>battleSend('clear'),battleData:()=>{pictureChoice=false;refreshBattle()},
 battlePhotos:()=>{pictureChoice=true;refreshBattle()}});

function liveSettings(){
 if(!live)return;
 const gpu=!!video?.gpu;
 modal('SwanStation settings',`<div class="sessionPanel">
 <strong class="liveReadout" id="activeVideo">${esc(videoSummary())}</strong>
 <p id="videoNote" class="quiet">${esc(videoNote())}</p>
 ${boardLink()}
 ${gpu?`${comparison()}<div class="liveRow"><strong>3D resolution</strong><div class="choice scales">
 ${scales.map(n=>`<button data-scale="${n}" aria-pressed="${selectedScale===n}">${n}×</button>`).join('')}</div></div>`:`<button class="outline wide" data-action="hdPanel">${icon('spark')} HD textures &amp; scan</button>`}
 ${padLink()}
 ${aspectControls()}
 ${gpu?`${textureControls()}<p class="quiet">Graphics are saved. ${stopped?'Changing them resumes play. ':''}Preview lasts for this session.</p>`:''}
 ${speedControls()}
 ${dimControls()}
 ${achievementPanel()}
 <div class="inline flow playPrefs switchRow">
 <button class="ghost" data-action="padGame" aria-pressed="${touch}">Touch pad ${touch?'on':'off'}</button>
 ${split?'<button class="ghost" data-action="singleGame">Single screen</button>':''}
 <button class="gold" data-action="close">Done</button></div></div>`);
}
function updatePrefs(){
 const scroll=$('modal').scrollTop;
 keepOptions();syncPlayerOptions();drawLaunch();
 if(live)liveSettings();else gameSettings();
 $('modal').scrollTop=scroll;
}
function changeGraphics(command,compare=false){
 if(!compare&&!command.startsWith('aspect')&&baseView){baseView=false;scaleChangedAt=Date.now()}
 if(!compare)keepOptions();
 syncPlayerOptions();
 if(!live){drawVisuals();return}
 if(!split){playSetting(command);return}
 // On the Thor, keep Settings visible until the core reports the actual dimensions.
 const scroll=$('modal').scrollTop;
 control(command);liveSettings();$('modal').scrollTop=scroll;
}
function playSetting(command){
 $('modal').close();
 control(command);
}
window.mistfallFast=enabled=>{
 if(!live)return;
 boosted=enabled;
 if($('modal').open)document.querySelectorAll('.liveRates [data-rate]').forEach(el=>
   el.setAttribute('aria-pressed',String(+el.dataset.rate===(boosted?boost:100))));
 drawLaunch();
};

function gameSettings(){
 if(importing||launchPending||live)return;
 modal('Game & controls',`<div class="between flow"><h3>Display</h3><button class="outline" data-action="tryParty">${icon('swords')} Preview battle</button></div>
 <div class="inline flow playPrefs"><button class="ghost" aria-pressed="${two}" data-action="dualOn">Thor · Dual</button>
 <button class="ghost" aria-pressed="${!two}" data-action="dualOff">Single screen</button>
 <button class="ghost" aria-pressed="${touch}" data-action="toggleTouch">Touch pad ${touch?'on':'off'}</button></div>
 <div class="sessionPanel">${boardLink()}${dimControls()}${padLink()}${aspectControls()}
 <div class="liveRow"><strong>Fast Boot</strong><div class="choice">
 <button data-boot="fast" aria-pressed="${fastBoot}">Skip BIOS</button>
 <button data-boot="full" aria-pressed="${!fastBoot}">Show BIOS</button></div></div>
 <p class="quiet">Skip the console intro after pressing Play. Show BIOS if the game has trouble starting.</p>
 ${achievementPanel()}
 ${speedControls()}</div>
 <p class="quiet">Start on the top screen for dual play. On one screen, swipe across the game or use Android Back for Party. Swipe right to resume.</p>
 <h3>Game files</h3><p>${gameInfo.ready?esc(gameInfo.name):'One US Legend of Legaia CHD'} · ${gameInfo.bios?'Your BIOS':'Bundled OpenBIOS'}</p>
 <div class="inline flow"><button class="outline" data-action="gameFile">${gameInfo.ready?'Replace CHD':'Add CHD'}</button>
 <button class="ghost" data-action="biosFile">${gameInfo.bios?'Replace':'Add'} BIOS</button>
 <button class="ghost" data-action="${gameInfo.card?'exportSave':'importSave'}">${gameInfo.card?'Export':'Import'} card</button></div>
 <p>OpenBIOS is included. For compatibility, you can import your own 512 KiB US PS1 BIOS. Import a 128 KiB memory card before your first in-game save. Save states are incompatible.</p>
 <h3>Mistfall · ${version}</h3>
 <p>Built with SwanStation (GPLv3) and OpenBIOS (MIT). <a href="${stable}PLAY.md" target="_blank" rel="noreferrer">Source, setup and licenses</a></p>
 <div class="inline flow"><button class="gold" data-action="close">Done</button>
 <button class="ghost" data-action="updates">Updates</button>
 </div>`);
}
function preferences(layout,newTouch){
 two=layout;touch=newTouch;keepOptions();drawLaunch();gameSettings();
}
function control(action){
 if(live)android.playerControl(action);
}
window.mistfallDialog=()=>{if(!$('modal').open)return false;$('modal').close();return true};
window.mistfallProgress=percent=>{
 $('progressLabel').textContent=(importing===6?packProgress:importing===4?'Exporting':'Copying')+' · '+percent+'%';
 $('loadProgress').value=percent;
};
window.mistfallHome=(message,newPack=false)=>{
 const packImport=importing===5||importing===6;
 poseProbe=null;
 ledger.reset();battleInfo=ledger.update(null,0);onResults=false;demoVictory=null;
 clearTimeout(noticeTimer);$('artNotice').hidden=true;pendingArts=[];
 tracker.reset();MistDashboard.streamState(0);MistDashboard.setPortraits(null);clearTimeout(deltaTimer);demoFrame=inspected=null;
 baseView=false;scanPending=null;scenePending=capturing=false;
 showChains=false;suggestions=null;turnKey='';turnHero='';live=example=launchPending=stopped=split=boosted=false;frame=video=null;liveHeroes=[];gameSpeed=importing=0;
 $('deviceBattery').hidden=true;
 gameInfo=JSON.parse(android.playerInfo());
 if($('modal').open)$('modal').close();
 if(newPack&&gameInfo.textures){hd=true;keepOptions();syncPlayerOptions()}
 switchTab(packImport?'visuals':'party');
 if(packImport){hdPanel();if(message){report(message);toast(message)}}
 else if(message)toast(message);
};
window.mistfallMode=(dual,paused,pad)=>{
 if(!live||paused!==stopped)tracker.reset();
 if(paused||!dual)MistDashboard.stopLive();
 if(launchPending){capturing=armScene;armScene=false}
 armScan=false;launchPending=false;live=true;example=false;split=dual;stopped=paused;touch=pad;
 syncMotion();
 $('deviceBattery').hidden=!batteryAvailable;
 if(page!=='arts'&&page!=='party')switchTab('party');
 else drawParty();
};
function allowLivePortrait(){
 return live&&split&&!stopped&&page==='party'&&!document.hidden&&!onResults&&
   frame?.battle&&!frame.paused&&frame.enemies.length===1&&frame.enemies[0].hp>0&&
   document.body.dataset.motion==='true'&&video?.portraitLive===true;
}
window.mistfallPortrait=packet=>{
 if(allowLivePortrait()){
   const enemy=frame.enemies[0];
   MistDashboard.streamState(video.portraitStream,true,enemy.actorId,enemy.modelSlot);
   MistDashboard.acceptLive(packet);
 }
};
window.mistfallStats=(raw,speed,info,sampleId=0,images=null)=>{
 if(!live)return;
 const graphicsChanged=!!video?.gpu!==!!info?.gpu || video?.scale!==info?.scale || video?.smooth!==info?.smooth;
 gameSpeed=speed;video=info;
 if(scanPending===!!video?.scan)scanPending=null;
 // The panel can open before the first GPU frame or while a setting is pending.
 if(graphicsChanged&&$('modal').open&&$('modaltitle').textContent==='SwanStation settings'&&$('activeVideo')){
   const scroll=$('modal').scrollTop;
   liveSettings();
   $('modal').scrollTop=scroll;
 }
 let parsed=null;
 try{if(raw.startsWith('{'))parsed=JSON.parse(raw)}catch{}
 observeBattle(parsed,true);
 frame=tracker.update(parsed?.result?null:parsed,globalThis.performance?.now()??Date.now());
 const solo=frame?.battle&&frame.enemies.length===1?frame.enemies[0]:null;
 MistDashboard.streamState(video?.portraitStream,allowLivePortrait(),solo?.actorId,solo?.modelSlot);
 if(!frame?.battle||images){
    poseProbe=null;
    MistDashboard.setPortraits(frame?.battle?images:null);
 }
 turnHero=MistCombat.fighter(frame,turnHero)?.hero||'';
 expireChanges();
 const roster=frame?.party?.map(m=>m.hero).filter(n=>Object.prototype.hasOwnProperty.call(Arts,n))||[];
 const changed=roster.length>0&&roster.join()!==liveHeroes.join();
 if(changed)liveHeroes=roster;
 if(page==='party')drawParty();else {drawLaunch();if(changed)renderArts();else updateBudget()}
 if(sampleId>0)recordView(sampleId);
};
Object.assign(actions,{
 hdPanel,clearAutomatic,chooseTextures:()=>playerTransfer(5),toggleScan,exportScan:()=>exportReport(false),
 exportActivity:()=>exportReport(true),armScan:()=>{armScan=!armScan;hdPanel()},
 gameSettings,playNow,bootMods:()=>boot(true),bootOriginal:()=>boot(false),patchEdit:()=>{$('modal').close();openEditor()},
 gameFile:()=>playerTransfer(1),biosFile:()=>playerTransfer(2),importSave:()=>playerTransfer(3),exportSave:()=>playerTransfer(4),
 dualOn:()=>preferences(true,touch),dualOff:()=>preferences(false,touch),toggleTouch:()=>preferences(two,!touch),
 boardSettings,foldStats:()=>updateBoard('textures',$('textureStrip').dataset.compact==='true'?1:2),
 demoReset:sampleParty,demoHit:()=>sampleChange('damage'),demoHeal:()=>sampleChange('heal'),demoMode:()=>sampleChange('mode'),
 tryParty:()=>{$('modal').close();switchTab('party');sampleParty()},
 liveSettings,speedMenu,fastGame:()=>control('forward'),
 toggleMenu:()=>{floating=!floating;updatePrefs()},toggleShortcut:()=>{
   if(!mapping.includes(16))return padSettings('Choose a button and assign Fast-forward.');
   shortcut=!shortcut;updatePrefs();
 },
 controllerSettings:()=>{padGroup=0;padSettings()},padCancel:()=>padSettings(),
 resetController:()=>{
   if(!confirm('Restore all controller buttons and set fast-forward to L3?'))return;
   mapping=padDefaults.slice();shortcut=true;keepOptions();syncPlayerOptions();padGroup=0;padSettings('Defaults restored. Click L3 to toggle fast-forward.');
 },
 resumeGame:()=>control('toggle'),padGame:()=>playSetting('touch'),singleGame:()=>playSetting('single'),
 stopGame:()=>modal('Close the game?',`<p>Save at an in-game save point first. Unsaved progress will be lost.</p>
 <div class="inline flow"><button class="gold" data-action="endGame">Quit game</button><button class="ghost" data-action="close">Cancel</button></div>`),
 endGame:()=>{$('modal').close();control('stop')}
});

function drawVisuals(){
 if(integrated){
   $('visualAspect').hidden=false;
   $('visualAspect').innerHTML=(canAuto?`<div class="liveRow"><strong>Game textures</strong>${textureMode()}</div>`:'')+aspectControls()+(quality===3?'':textureControls());
 }
 const order=integrated?[6,0,1,4,2,5,3]:[0,1,2];
 $('visualPresets').innerHTML=order.map(i=>`<button data-quality="${i}" aria-pressed="${quality===i}"><b>${targets[i][1]}×</b>${targets[i][0]}</button>`).join('');
 const [,x,auto,detail]=targets[quality];
 const pgxp=quality!==3&&(geometry===0?auto:geometry>=2);
 $('qualityNote').textContent=detail;
 $('features').innerHTML=`<span>Internal scale <b>${x}×</b></span><span>PGXP <b>${pgxp?'On':'Off'}</b></span><span>True color <b>${x>1||quality===6?'On':'Off'}</b></span><span>CPU clock <b>100%</b></span>`;
}
function settingsText(){
 const [,scale,pgxp]=targets[quality];
 const keys={CPU_ExecutionMode:'Recompiler',CPU_Overclock:100,GPU_Renderer:'Auto',
  GPU_ResolutionScale:scale,GPU_MSAA:1,GPU_TrueColor:true,GPU_PGXPEnable:pgxp,
  GPU_PGXPTextureCorrection:pgxp,GPU_PGXPCPU:false,GPU_PGXPDepthBuffer:false,GPU_WidescreenHack:false};
 return Object.entries(keys).map(([k,v])=>`swanstation_${k} = "${v}"\n`).join('');
}
function exportVisuals(){
 modal('Save SwanStation options',`<p>${targets[quality][0]} · ${targets[quality][1]}× for RetroArch. Close the game first. Match the exact CHD name below, leaving off the extension.</p>
 <label for="gameName">Game filename without .chd</label>
 <input id="gameName" type="text" maxlength="124" value="Legend of Legaia (USA)" autocomplete="off">
 <p>Save the <b>.opt</b> in RetroArch’s <b>config/SwanStation</b> folder. Open the game once to create the folder. If a game options file already exists, back it up first. Avoid names ending in “(1)”.</p>
 <details><summary>View the settings</summary><pre>${esc(settingsText())}</pre></details>
 <p id="modalmsg" role="status"></p><button class="gold wide" data-action="writeOpt">Save .opt file</button>`);
}
function writeOpt(){
 const name=$('gameName').value.trim().replace(/\.chd$/i,'');
 if(!/^[A-Za-z0-9][A-Za-z0-9 _.,()\[\]!-]{0,119}$/.test(name))throw Error('Use a plain game name, up to 120 characters. Leave out folders.');
 download(settingsText(),name+'.opt');
}
function visualHelp(){
 if(integrated)return modal('Rendering options',`<p>Start with 3× Balanced. Try 5× Clarity with Sharp and Smart. Compare Crisp and Smart under Screen filter while walking past a fence. If sound breaks up or speed falls below 100%, lower the scale. Choose Compatibility for software rendering.</p>
 <p>Compare <b>Original 1×</b> and <b>Enhanced</b> in Settings while walking in town. Your saved preset stays put. Check the first line for the active resolution.</p>
 <p>PGXP Auto follows the launch preset. Movies stay at native resolution. Use Game textures → Original or HD to compare without changing resolution. Automatic 4× works in the background. Re-enter the area to reload imported VRAM textures.</p>
 <button class="gold" data-action="close">Done</button>`);
 modal('Graphics and speed',`<p><b>RetroArch</b> · Use the SwanStation core with a hardware renderer. Select a preset and save the game-specific file. Reload the CHD and check Quick Menu → Core Options → Internal Resolution Scale.</p>
 <p>To undo, close the game and remove the game-specific .opt file or restore your backup. These options do not carry over DuckStation patches.</p>
 <p><b>DuckStation</b> · In Legaia’s graphics settings, choose hardware rendering and match the scale and PGXP Geometry Correction shown here. Try disabling PGXP or reducing the multiplier if a scene glitches.</p>
 <p>Higher resolution sharpens 3D edges. It cannot add missing texture detail or raise a game’s frame cap. Compare the same battle and town with each preset.</p><button class="gold" data-action="close">Got it</button>`);
}
let startTouch=null,touchedControl=null;
// Some Android WebViews delay :active until the finger lifts.
function releaseControl(){
 if(touchedControl)touchedControl.classList.toggle('touchDown',false);
 touchedControl=null;
}
const views=['party','arts','visuals'];
document.addEventListener('touchstart',e=>{
 releaseControl();
 if(e.touches.length===1){
   touchedControl=e.target.closest('button:enabled,a,summary');
   if(touchedControl)touchedControl.classList.toggle('touchDown',true);
 }
 startTouch=document.body.classList.contains('focus')&&!$('modal').open&&e.touches.length===1&&
 !e.target.closest('input,select,textarea,button,summary,pre')?e.touches[0]:null;
},{passive:true});
document.addEventListener('touchmove',releaseControl,{passive:true});
document.addEventListener('touchend',e=>{
 releaseControl();
 const start=startTouch;startTouch=null;
 if(!start||!views.includes(page)||$('modal').open||!e.changedTouches.length)return;
 const to=e.changedTouches[0],dx=to.clientX-start.clientX,dy=to.clientY-start.clientY;
 if(Math.abs(dx)<58||Math.abs(dx)<2*Math.abs(dy))return;
 if(live){
   if(!split&&page==='party'&&dx>0)control('toggle');
   else switchTab(page==='party'?'arts':'party');
   window.scrollTo(0,0);return;
 }
 switchTab(views[(views.indexOf(page)+(dx<0?1:2))%3]);window.scrollTo(0,0);
},{passive:true});
document.addEventListener('touchcancel',()=>{releaseControl();startTouch=null},{passive:true});


const arrows={U:'↑',D:'↓',L:'←',R:'→'};
const digits=(s,n=0)=>Array.from(s,(c,i)=>`<span class="arrow${i<n?' found':''}" aria-label="${arrows[c]}">${directionIcon(c)}</span>`).join('');
function renderArts(){
 const heroes=live?liveHeroes:Object.keys(Arts);
 $('artTools').hidden=$('heroChoice').hidden=$('artslist').hidden=!heroes.length;
 if(!heroes.length){
   $('heroChoice').innerHTML=$('artslist').innerHTML='';
   $('seq').textContent='Waiting for your party…';$('budget').hidden=true;return;
 }
 if(!heroes.includes(hero)){hero=heroes[0];seq=''}
 $('heroChoice').innerHTML=heroes.map(n=>`<button data-hero="${n}" aria-pressed="${n===hero}"><i class="face" aria-hidden="true"></i>${esc(n)}</button>`).join('');
 $('pad').innerHTML=Object.entries({...arrows,X:'⌫'}).map(([d,a])=>`<button class="ghost" aria-label="${({U:'Up',D:'Down',L:'Left',R:'Right',X:'Backspace'})[d]}" data-dir="${d}">${a}</button>`).join('');
 const items=Arts[hero].map(([name,combo,ap,kind,id],i)=>({name,combo,ap,kind,id,i,fav:stars.includes(hero+':'+combo)})).filter(a=>a.combo.startsWith(seq)&&(!pinnedOnly||a.fav)).sort((a,b)=>Number(b.fav)-Number(a.fav));
 $('seq').innerHTML=digits(seq,seq.length)+' '+items.length+' matching Arts';
 $('artslist').innerHTML=items.map(x=>`<div class="move"><strong>${esc(x.name)}${x.kind==="regular"?"":`<span class="tag">${esc(x.kind)}</span>`}${x.id==null?'':`<span class="learning" data-learn-id="${x.id}" hidden></span>`}</strong><div class="digits" aria-label="${x.combo}">${digits(x.combo,seq.length)}</div><span class="ap" data-cost="${x.ap}">${x.ap==null?'':esc(x.ap)+' AP'}</span><button class="iconbtn" aria-label="Favorite ${esc(x.name)}" data-star="${x.i}" aria-pressed="${x.fav}">${icon('star',!x.fav)}</button></div>`).join('')||'<div class="pad">No match. Clear your sequence or show all Arts.</div>';
 updateBudget();
}
function direction(d){seq=d==='X'?seq.slice(0,-1):(seq+d).slice(0,9);renderArts()}

const steps=`<ol>
<li>In DuckStation, verify the game serial is <b>SCUS-94254</b>. Back up your memory card. Leave your CHD where it is.</li>
<li>Export <b>DuckStation .cht</b> to Downloads. If you built the file elsewhere, transfer only the small code file to your DuckStation device.</li>
<li>Open the game’s <b>Cheats</b> or <b>Patch Codes</b> menu. Use <b>Import</b> and choose the file. Some Android versions put this under Add or ⋮.</li>
<li>If file import is unavailable, select <b>Text</b> in Mistfall. Copy and paste the entire block, including the # title, into Import Codes. Try one entry at a time on older builds.</li>
<li>Enable cheats and tick only the Mistfall entries you want. Turn off older versions and overlapping codes first. Fully restart the game, then load a normal memory-card save.</li>
</ol>`;
function guide(){
 if(integrated)return gameSettings();
 const beta=supportsBeta?`<button class="outline wide" data-action="betaSetup">${icon('link')} ${linked?'Manage linked folder':'Link DuckStation Beta'}</button>
 <p>Link the same Cheats folder in both apps to use Apply &amp; launch. Open Legaia and enable Mistfall → Active profile after the first apply.</p><h3>Manual export</h3>`:'';
 modal(edition==='Thor'?'DuckStation on the Thor':'DuckStation setup',beta+steps+`<h3>Check your first battle</h3><p>Try Restored alone first. Compare the same fight and party from the same save before and after enabling it. Expect about 33% more EXP and twice the battle gold, with small rounding differences.</p>
 <h3>Switch profiles or undo</h3><p>Disable all previous Mistfall entries, shut down the game and boot from the CHD. Avoid auto-resume and old save states. Changes already recorded on your memory card stay there. Restore your backup to undo those.</p>
 <div class="thorOnly"><h3>Using both screens</h3><p>Tap Party for your saved team or Arts → Focus for the combo guide. Put DuckStation on the upper screen using the Thor’s app controls. Mistfall works independently, with no live link to the game.</p></div><div class="soloOnly"><h3>Single-screen shortcuts</h3><p>Use Arts to look up a move, then Back to settings to return to your previous tab. Star your go-to moves and tap Starred only for a short list.</p></div>
 <p class="warn">Menu names vary by build. Hardcore achievements may block codes. The app cannot see which codes DuckStation has enabled.</p>
 <button class="gold wide" data-action="close">Got it</button>`);
}
function sources(){
 if(integrated)return modal('About Mistfall',`<p>Mistfall @VERSION@ runs SwanStation locally. Your disc, BIOS and memory card imports stay in private storage. Export your card before uninstalling.</p>
 <p>The game and original PlayStation BIOS are not included. The bundled OpenBIOS may behave differently. Test settings with a spare save.</p>
 <a href="${stable}PLAY.md" target="_blank" rel="noreferrer">Source, licenses and credits</a><button class="gold wide" data-action="close">Done</button>`);
 modal('Sources & limits',`<p>Mistfall @EDITION@ @VERSION@ is an independent offline editor for the US PlayStation release. It builds runtime codes. Android can write a single file in the Cheats folder you link. Mistfall never opens CHDs or edits emulator settings or memory cards.</p><p>Test the codes with a spare save. Device and in-game behavior still need verification. Spirit AP requires the A0 comparison instruction. If your version rejects a code, remove that entry and export again.</p>
 <h3>References</h3>
 <ul>
 <li><a href="https://github.com/Albeoris/Memoria" target="_blank" rel="noreferrer">Memoria</a> inspired the individual settings and mod profiles.</li>
 <li><a href="https://github.com/duckstation/chtdb/blob/master/cheat-format.md" target="_blank" rel="noreferrer">DuckStation code format</a> and <a href="https://github.com/duckstation/chtdb/blob/master/cheats/SCUS-94254.cht" target="_blank" rel="noreferrer">US game database</a> for save and currency locations.</li>
 <li><a href="https://www.reddit.com/r/LegendofLegaia/comments/16ltv76/" target="_blank" rel="noreferrer">CrazyMLC’s reward research and community notes</a> for US EXP and gold.</li>
 <li>AndrewAltimit and contributors’ <a href="https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/subsystems/battle-formulas.md" target="_blank" rel="noreferrer">battle formulas</a>, <a href="https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/docs/formats/encounter.md" target="_blank" rel="noreferrer">encounter setting</a> and <a href="https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/crates/patcher/src/spirit_ap.rs" target="_blank" rel="noreferrer">Spirit AP instructions</a>.</li>
 <li><a href="https://github.com/AndrewAltimit/legend-of-legaia-re/blob/main/data/gamedata/arts.toml" target="_blank" rel="noreferrer">US Arts inputs and AP table</a> from the same community project. Special Arts may have additional unlock conditions.</li>
 </ul><p class="quiet">Everything runs locally. External references only open when tapped. No game, BIOS or emulator is included.</p>`)
}
function preview(){
 $('out').value=Mist.output(s,mods,format,single||null);
 $('exportLabel').textContent=(android?'Save .':'Download .')+format;
 $('modalmsg').textContent='';
}
function review(){
 const {entries,errors}=Mist.plan(s,mods);
 if(errors.length){modal('Resolve conflicts',errors.map(e=>`<p class="warn">${esc(e)}</p>`).join('')+'<button class="ghost wide" data-action="close">Back to editor</button>');return}
 single='';
 const lines=entries.map(e=>`<option value="${e.id}">${esc(e.name)}</option>`).join('');
 modal('Export patches',`<div class="between"><span class="tiny">DuckStation · USA</span><span class="pill">SCUS-94254</span></div>
 <p class="quiet">Import this file into DuckStation, then enable the entries. Use Text if your Android version expects # titles.</p>
 <div class="choice" role="group" aria-label="Code format"><button data-format="cht" aria-pressed="${format==='cht'}">DuckStation .cht</button><button data-format="txt" aria-pressed="${format==='txt'}">Text · # codes</button></div>
 <select aria-label="Choose entries" id="scope" style="margin-top:12px"><option value="">All selected (${entries.length})</option>${lines}</select>
 <textarea readonly id="out" rows="6" aria-label="Code preview" spellcheck="false"></textarea>
 <div class="inline"><button class="gold" style="flex:1" data-action="download" id="exportLabel"></button><button class="outline" data-action="copy">${icon('copy')} Copy</button></div>
 <div role="status" class="quiet" id="modalmsg"></div>
 ${s.ap!=='stock'?'<p class="warn">Experimental Spirit AP requires A0 support. If rejected, reset Spirit to Original and export again.</p>':''}
 ${mods.some(m=>m.enabled)?'<p class="warn">Custom codes are included. Check their source and region before use.</p>':''}
 ${Mist.groups.some(g=>g.caution&&s[g.id]!=='stock')?'<p class="warn">Extra options can change a saved game permanently. Use a spare save.</p>':''}
 <details><summary>How to import into DuckStation</summary>${steps}</details>
 <p class="quiet">Back up your memory card first. Disable old codes, then cold boot when switching settings. A save state can bring old changes back.</p>`);
 $('scope').onchange=()=>{single=$('scope').value;preview()};preview()
}
async function copy(){
 const out=$('out');let ok=false;
 if(android){android.copy(out.value);return}
 try{await navigator.clipboard.writeText(out.value);ok=true}catch{
   out.focus();out.select();out.setSelectionRange(0,out.value.length);
   try{ok=document.execCommand('copy')}catch{}
 }
 if($('modalmsg'))$('modalmsg').textContent=ok?'Copied. Paste into DuckStation’s import box.':'Select the full preview above and use your device’s Copy command.';
}
function addMods(raw){const newMods=Mist.parseMods(raw);Mist.validateMods([...mods,...newMods]);mods.push(...newMods);$('modtext').value='';render();toast('Added '+newMods.length+' mod(s). Enable the ones you want.')}
function loadProfile(raw,fromFile=true){
 const p=Mist.readProfile(raw);
 if((mods.length||!same(s,Mist.presets.Restored))&&!confirm('Replace your current choices and imported mod list with this profile?'))return;
 s=p.settings;mods=p.mods;
 if(fromFile&&mods.some(m=>m.enabled)) {mods.forEach(m=>m.enabled=false);toast('Imported mods are off. Review them in Mods before enabling.')}
 else toast('Profile loaded.');
 render();switchTab('patches')
}
function saveProfile(){
 const name=$('profileName').value.trim();
 if(!name){$('profileName').focus();throw new Error('Name your profile first.')}
 const old=profiles.findIndex(p=>p.name.toLowerCase()===name.toLowerCase());
 if(old>=0&&!confirm('Replace the saved profile “'+name+'”?'))return;
 if(old<0&&profiles.length>=20)throw new Error('Export or delete an old profile before adding more.');
 const next={name,raw:Mist.profile(s,mods)};
 if(old>=0)profiles[old]=next;else profiles.unshift(next);
 $('profileName').value='';store();renderProfiles();toast(persist?'Profile saved.':'Saved for this session. Export JSON to keep it.')
}
function preset(name){
 s={...Mist.presets[name]};mods.forEach(m=>m.enabled=false);render()
}
Object.assign(actions,{
 saveNow:()=>{if(!$('saveNow').hidden)download(Mist.output(s,mods),'Mistfall-SCUS-94254.cht')},
 savedArts:()=>{$('modal').close();actions.lower()},
 visualHelp,exportVisuals:()=>integrated?switchTab('party'):exportVisuals(),writeOpt,
 showVisuals:()=>switchTab('visuals'),showParty:()=>{if(integrated)example=false;switchTab('party')},showArts:()=>actions.lower(),editor:openEditor,
 chooseCard,refreshCard:()=>cardAction('refresh'),forgetCard,sampleParty,cardHelp,
 updates,updateStep:()=>{if(canUpdate&&!live&&!importing&&!launchPending)android.updateAction($('getUpdate').dataset.step)},backup,restore:()=>$('backupFile').click(),lower:()=>{switchTab('arts');focusMode(true)},quickArts,returnEditor,pinned,guide,sources,review,copy,saveProfile,close:()=>$('modal').close(),reset:()=>preset('Original'),
 download:()=>{download($('out').value,'Mistfall-SCUS-94254'+(single?'-'+single:'')+'.'+format);if(!android)$('modalmsg').textContent='Check Downloads. If no file appears, use Copy.'},
 importMods:()=>addMods($('modtext').value),openMods:()=>$('modFile').click(),openProfile:()=>$('profileFile').click(),
 downloadProfile:()=>download(Mist.profile(s,mods),'Mistfall-profile.json','application/json'),
 focus:()=>focusMode(!document.body.classList.contains('focus')),clear:()=>{seq='';renderArts()}});
for(const [id,limit,fn] of [['backupFile',10000000,restoreLibrary],['modFile',65536,addMods],['profileFile',200000,loadProfile]])$(id).onchange=async()=>{
 const file=$(id).files[0];$(id).value='';if(!file)return;
 try{if(file.size>limit)throw new Error('That file is too large. Choose a small code file or profile.');fn(await file.text())}catch(e){error(e)}
};
document.addEventListener('click',e=>{
 if(job){e.preventDefault();return}
 if(android&&e.isTrusted){
   const a=e.target.closest('a[href]');
   if(a){e.preventDefault();android.openLink(a.href);return}
 }
 const b=e.target.closest('button');if(!b||b.disabled)return;
 const d=b.dataset;
 try{
   if(d.action){actions[d.action]();return}
   if(d.comboMode&&MistCombat.goals.includes(d.comboMode)&&showChains){
     goal=d.comboMode;drawTurn(activeParty());return;
   }
   if(d.inspect!==undefined){inspectUnit(d.inspect);return}
   if(d.board){
     const scroll=$('modal').scrollTop;
     updateBoard(d.board,Number(d.choice));boardSettings();$('modal').scrollTop=scroll;return;
   }
   if(d.tab){if(d.tab==='arts'&&edition==='Solo'&&page!=='arts')quickArts();else {switchTab(d.tab);if(edition==='Solo')window.scrollTo(0,0)}return}
   if(d.preset){preset(d.preset);if(!e.detail)document.querySelector('[data-preset="'+d.preset+'"]').focus();return}
   if(d.opt){s[d.opt]=d.val;renderControls();renderSummary();if(!e.detail)document.querySelector('[data-opt="'+d.opt+'"][data-val="'+d.val+'"]').focus();return}
   if(d.toggle){const m=mods[+d.toggle];m.enabled=!m.enabled;render();return}
   if(d.rmmod){if(confirm('Remove this mod from your current set?')){mods.splice(+d.rmmod,1);render()}return}
   if(d.load){loadProfile(profiles[+d.load].raw,false);return}
   if(d.delete){if(confirm('Delete this saved profile?')){profiles.splice(+d.delete,1);store();renderProfiles()}return}
   if(d.format){format=d.format;document.querySelectorAll('[data-format]').forEach(x=>x.setAttribute('aria-pressed',String(x.dataset.format===format)));preview();return}
   if(integrated&&d.rimGroup){rimMask^=+d.rimGroup;hdPanel();return}
   if(integrated&&d.galleryPage!==undefined){showPage(+d.galleryPage);return}
   if(integrated&&['0','1'].includes(d.padGroup)){padGroup=+d.padGroup;padSettings();return}
   if(integrated&&d.physical!==undefined){chooseAction(+d.physical);return}
   if(integrated&&d.padAction!==undefined){assignButton(+d.padAction);return}
   if(integrated&&d.aspect&&[0,1,2].includes(+d.aspect)){
     aspect=+d.aspect;keepOptions();
     if(live)changeGraphics('aspect'+aspect);
     else if($('modal').open)updatePrefs();
     else {syncPlayerOptions();drawVisuals()}
     return;
   }
   if(integrated&&d.rate&&(rates.includes(+d.rate)||(live&&+d.rate===100))){
     if(+d.rate!==100)boost=+d.rate;
     if(live){keepOptions();playSetting('speed'+Number(d.rate))}
     else updatePrefs();
     return;
   }
   if(!live&&d.account&&['login','logout','retry'].includes(d.account)){android.achievementAccount(d.account);return}
   if(integrated&&!live&&d.boot){fastBoot=d.boot==='fast';updatePrefs();return}
   if(live&&video?.gpu&&d.scale&&scales.includes(+d.scale)){
     selectedScale=+d.scale;
     quality=targets.findIndex(t=>t[1]===selectedScale&&t[0]!=='Compatibility');
     scaleChangedAt=Date.now();changeGraphics('scale'+selectedScale);return;
   }
   if(integrated&&filters.includes(d.filter)){texture=filters.indexOf(d.filter);changeGraphics(d.filter);return}
   if(integrated&&screenFilters.includes(d.output)){
     output=d.output;changeGraphics(output);return;
   }
   if(integrated&&d.sharpen&&output==='smart'){sharpen=d.sharpen==='1';changeGraphics('smart');return}
   if(integrated&&d.adaptive&&selectedScale>=3){adaptive=d.adaptive==='1';scaleChangedAt=Date.now();changeGraphics('effects');return}
   if(integrated&&d.dim){dim=d.dim==='1';updatePrefs();return}
   if(integrated&&d.geometry&&[0,1,2,3].includes(+d.geometry)){geometry=+d.geometry;changeGraphics('effects');return}
   if(integrated&&d.movies){movies=d.movies==='1';changeGraphics('effects');return}
   if(live&&video?.gpu&&d.preview){
     baseView=d.preview==='1';scaleChangedAt=Date.now();changeGraphics('effects',true);return;
   }
   if(integrated&&d.hd){switchTextures(d.hd==='1',autoHD);return}
   if(canAuto&&d.autoMode){switchTextures(hd,d.autoMode==='1');return}
   if(d.quality){quality=Number(d.quality);if(integrated){selectedScale=targets[quality][1];keepOptions();syncPlayerOptions()}drawVisuals();return}
   if(d.artsFor){hero=d.artsFor;seq='';if(pinnedOnly)pinned();actions.lower();return}
   if(d.hero){hero=d.hero;seq='';renderArts();return}
   if(d.dir){direction(d.dir);return}
   if(d.star){const key=hero+':'+Arts[hero][+d.star][1];stars=stars.includes(key)?stars.filter(x=>x!==key):[...stars,key];store();renderArts()}
 }catch(ex){error(ex)}
});
document.addEventListener('keydown',e=>{
 if($('modal').open||e.ctrlKey||e.altKey||e.metaKey)return;
 if((page==='party'||page==='visuals')&&e.key==='Escape'){if(live)control('toggle');else openEditor();return}
 if(page!=='arts')return;
 if(e.key==='Escape'){if(live)control('toggle');else focusMode(false)}
 const key=({ArrowUp:'U',ArrowDown:'D',ArrowLeft:'L',ArrowRight:'R',Backspace:'X'})[e.key];
 if(key){e.preventDefault();direction(key)}
});
render();switchTab((integrated||cardBridge)?'party':'patches');
})();
