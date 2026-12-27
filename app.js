(() => {
'use strict';
const $=id=>document.getElementById(id);
const esc=x=>String(x).replace(/[<>&"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const shapes={
  play:'M6 3v18l15-9z',
  gear:'M12 3v3m0 12v3M3 12h3m12 0h3M5.5 5.5l2 2m9 9 2 2m0-13-2 2m-9 9-2 2M18 12a6 6 0 1 1-12 0 6 6 0 1 1 12 0M14 12a2 2 0 1 1-4 0 2 2 0 1 1 4 0',
  screen:'M3 3h18v10H3zM6 16h12v5H6z',
  party:'M16 21v-3a5 5 0 0 0-5-5H7a5 5 0 0 0-5 5v3M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0M17 4a3 3 0 0 1 0 6m1 4q4 0 4 5v2',
  clock:'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M12 6v6l4 2',
  storm:'M15 2 4 14h7l-2 8L20 9h-7z',
  wind:'M2 9h11a3 3 0 1 0-3-3M4 13h15a3 3 0 1 0-3-3M2 17h9a2 2 0 1 1-2 2',
  link:'M10 13a5 5 0 0 0 7 .5l3-3a5 5 0 1 0-7-7l-2 2M14 11a5 5 0 0 0-7-.5l-3 3a5 5 0 0 0 7 7l2-2',
  tune:'M4 6h4m4 0h8M4 12h10m4 0h2M4 18h2m4 0h10 M8 4h4v4H8zM14 10h4v4h-4zM6 16h4v4H6z',
  download:'M12 3v12m-5-5 5 5 5-5M4 15v5h16v-5',upload:'M12 16V3M7 8l5-5 5 5M4 15v5h16v-5',
  book:'M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14',
  layers:'M2 7l10-5 10 5-10 5zM2 12l10 5 10-5M2 17l10 5 10-5',
  folder:'M2 6q0-2 2-2h6l2 3h8q2 0 2 2v9q0 2-2 2H4q-2 0-2-2zM2 10h20',
  disc:'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0M5 12q1-6 7-7M19 12q-1 6-7 7',
  shield:'M12 2q4 3 8 3v7q-1 6-8 10-7-4-8-10V5q4 0 8-3zM8 12l3 3 5-6',
  swords:'M3 3l5 1 11 13-2 2L4 8zM14 20l6-6M18 18l3 3M13 9l4-5 4-1-1 5-4 4M10 14l-4 5-2-2 4-4M4 14l6 6M6 18l-3 3',
  spark:'m10 3 2.2 7L19 12l-6.8 2.1L10 21l-2.2-6.9L1 12l6.8-2zM19 2v6M16 5h6M20 17v4M18 19h4',
  coin:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 7l4 5-4 5-4-5z',
  coins:'M16 9A7 7 0 1 1 2 9a7 7 0 0 1 14 0M17 9a6.5 6.5 0 1 1-8 8M9 6v6M7 7h3q2 1 0 2H8q-2 1 0 2h3',
  steps:'M8 14c-5 0-6-2-5-7s6-6 7-1-2 5-2 8zM4 17l4 1q0 4-4 2zM16 12c-3-6 0-9 3-7s4 10 1 10l-4 1zM17 19l4-1q1 4-4 4z',
  flame:'M10 2q5 2 5 9 3-2 3-5c9 16-9 20-13 12Q2 13 7 8q0 3 2 4 3-6 1-10z',
  save:'M4 3h13l4 4v14H3V3zM7 3v6h9V3M7 21v-8h10v8',
  fish:'M2 12q8-10 15-1l5-4v10l-5-4Q9 22 2 12zM8 8q3 4 0 8M6 12h.5',
  reset:'M3 10a9 9 0 1 1 2 8M3 4v6h6',plus:'M4 12h16M12 4v16',
  x:'M5 5l14 14M19 5 5 19',copy:'M9 8h12v13H9zM5 16H3V3h12v2',
  expand:'M3 9V3h6M15 3h6v6M21 15v6h-6M9 21H3v-6',star:'M12 2l3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1z',
  leaf:'M20 3C17 6 6 2 4 12q-1 7 7 7Q20 20 20 3zM3 22l12-12',
  compass:'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M16 8l-2 6-6 2 2-6z',
  remove:'M4 6h16M9 6V3h6v3M6 7l1 14h10l1-14M10 10v7M14 10v7'
};
const icon=name=>`<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${shapes[name]}"/></svg>`;
document.querySelectorAll('[data-icon]').forEach(el=>el.insertAdjacentHTML('afterbegin',icon(el.dataset.icon)));
let s={...Mist.presets.Restored},mods=[],page='patches',format='cht',single='',hero='Vahn',seq='',stars=[],profiles=[],persist=true;
const edition='@EDITION@',version='@VERSION@';
const project='https://github.com/whostolemymfname/legaia-patcher';
const stable=project+'/blob/@BRANCH@/';
const raw=project+'/raw/refs/heads/@BRANCH@/dist/';
const latest=which=>raw+'Mistfall-'+which+'.html';
const android=window.MistfallAndroid;
const integrated=!!android&&typeof android.playerInfo==='function';
if(integrated)s={...Mist.presets.Original};
const apk=raw+'Mistfall.apk';
function updates(){
 const other=edition==='Thor'?'Solo':'Thor';
 const label=integrated?'Mistfall Play':android?'Preview APK':edition+' preview';
 const link=android?apk:latest(edition);
 const help=integrated?'Open the signed APK and choose Update. Export your memory card separately before uninstalling.':android?'This preview installs separately from Mistfall. Open the preview APK and tap Update. Keep the installed app so your saved settings stay in place.':'Open the new HTML file and use Updates → Restore to transfer your settings.';
 modal('Updates',`<div class="between"><strong>${integrated?label:'Mistfall '+label}</strong><span class="pill">Installed v${version}</span></div>
 <p>${help} Sign in to the private GitHub repository in your browser if asked.</p>
 <a class="gold wide" href="${link}" target="_blank" rel="noopener noreferrer">${icon('download')} Get latest ${label}</a>
 <p class="quiet"><a href="${stable}CHANGELOG.md" target="_blank" rel="noopener noreferrer">Version history</a> · <a href="${latest(other)}" target="_blank" rel="noopener noreferrer">Get ${other} instead</a> · <a href="${android?latest('Thor'):apk}" target="_blank" rel="noopener noreferrer">${android?'Thor HTML':'Get Android app'}</a></p>
 <section class="updatebox"><h3>Keep your settings</h3>
 <p>Back up your current choices, profiles, mods and starred Arts before switching devices or editions. ${android?'Coming from the browser? Back up there first, then tap Restore here.':''}</p>
 <div class="inline flow"><button class="outline" data-action="backup">${icon('download')} Back up</button><button class="ghost" data-action="restore">${icon('upload')} Restore</button></div>
 <p class="quiet" id="modalmsg" role="status"></p>
 <p class="quiet">The button requests the latest file even if you have it already. If GitHub shows a preview, tap Download raw file. Your CHD and DuckStation settings stay as they are.</p></section>`);
}
function backup(){
 const raw=JSON.stringify({mistfallBackup:1,serial:Mist.serial,version,edition,active:Mist.profile(s,mods),profiles,stars});
 download(raw,'Mistfall-backup-'+edition+'-'+version+'.json','application/json');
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
let saving='';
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
 window.mistfallCopied=ok=>report(ok?'Copied. Paste into DuckStation’s import box.':'Could not copy. Select the preview and choose Copy.');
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
    <button class="gold wide" data-action="chooseFolder">${icon('folder')} Choose Cheats folder</button>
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
let cardMessage='',temporary=false,waitingRecords=null,shownTeam='';
const partyDemo={
 location:'Rim Elm',frames:2602800,gold:16470,party:[
 {hero:'Vahn',level:24,hp:1180,maxHp:1325,mp:58,maxMp:84,ap:64},
 {hero:'Noa',level:23,hp:436,maxHp:1092,mp:92,maxMp:115,ap:38},
 {hero:'Gala',level:22,hp:1250,maxHp:1460,mp:68,maxMp:90,ap:80}],
 enemies:[{hp:622,maxHp:1350},{hp:148,maxHp:940}],battle:true};
const clock=frames=>[Math.floor(frames/216000),Math.floor(frames/3600)%60,Math.floor(frames/60)%60].map(n=>String(n).padStart(2,'0')).join(':');
const fmt=n=>n.toLocaleString('en-US');
const showSave=()=>records.find(s=>s.block===picked)||records[0];
const activeParty=()=>live?frame:example?partyDemo:showSave();
const visible=()=>!document.hidden&&['party','arts'].includes(page);
function openEditor(){focusMode(false);switchTab('patches');window.scrollTo(0,0)}
function meter(label,value,max){
 const width=max?Math.min(100,100*value/max):0;
 return `<div class="gauge ${label.toLowerCase()} ${label==='HP'&&width<=25?'critical':''}">
 <div><b>${label}</b><strong>${value} <span>/ ${max}</span></strong></div><i><u style="width:${width.toFixed(1)}%"></u></i></div>`;
}
function member(m){
 const element=({Vahn:'flame',Noa:'wind',Gala:'storm'})[m.hero];
 return `<article class="member ${element}">
  <div class="portrait">${icon(element)}<strong>${esc(m.name||m.hero)}</strong><span>Lv ${m.level}</span></div>
  ${meter('HP',m.hp,m.maxHp)}${meter('MP',m.mp,m.maxMp)}
  <button data-arts-for="${m.hero}" aria-label="${m.hero} Arts">${icon('swords')} Arts ${m.ap==null?'':`<b>${m.ap} AP</b>`}</button></article>`;
}
function drawParty(){
 const data=activeParty(),has=!!data;
 $('cardIntro').textContent='Open a 128 KiB DuckStation memory card to see your saved party. Live play requires the Mistfall Play APK.';
 $('noCard').hidden=has||live||linkedCard;
 $('firstCard').textContent=cardBridge?'Link card':'Open card';
 const waiting=video?.scale?(video.rgb24?'Live · 24-bit video':'Waiting for party'):'SwanStation · Starting';
 $('saveLabel').textContent=live?(has?(data.paused?'Paused':data.battle?'Live · Battle':'Live · Field'):waiting):example?'Sample battle · Simulated':has?'Memory card · Saved party':'Mistfall · SCUS-94254';
 $('scene').textContent=live?(has?data.battle?'Battle status':'Field party':'Live companion'):has?data.location:'Party companion';
 $('resources').hidden=!has;
 const team=has?data.party.map(member).join(''):'';
 if(shownTeam!==team){$('partyGrid').innerHTML=team;shownTeam=team}
 $('opponents').innerHTML=has&&data.battle?data.enemies.map((e,i)=>`<div><span>Foe ${i+1}</span>${meter('HP',e.hp,e.maxHp)}</div>`).join(''):'';
 $('opponents').hidden=!has||!data.battle;
 if(has){
   $('playTime').innerHTML=icon('clock')+clock(data.frames);
   $('wallet').innerHTML=icon('coin')+fmt(data.gold)+' G';
 }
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
function sampleParty(){if(live||busyCard||linkedCard)return;example=true;cardMessage='';drawParty()}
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
document.addEventListener('visibilitychange',watchCard);
function updateBudget(){
 const p=activeParty()?.party.find(m=>m.hero===hero);
 $('budget').hidden=p?.ap==null;
 document.querySelectorAll('#artslist [data-cost]').forEach(el=>{
   el.classList.toggle('within',p?.ap!=null&&Number(el.dataset.cost)<=p.ap);
 });
 if(!$('budget').hidden)$('budget').textContent=(example?'Sample · ':frame?.paused?'Paused · ':'')+hero+' · '+p.ap+' AP · '+Arts[hero].filter(a=>a[2]<=p.ap).length+' Arts within AP budget. Check unlocks and input space.';
}


// Stock PS1 clock on all profiles. Change rendering load and geometry only.
const targets=[
 ['Performance',2,false,'Lower GPU load. Use this first if audio crackles or gameplay slows.'],
 ['Balanced',3,true,'A starting point for the Thor. Smoother geometry and sharper 3D.'],
 ['Clarity',5,true,'Highest rendering load here. Try this if Balanced holds full speed.']
];
if(integrated)targets.push(['Compatibility',1,false,'Software rendering at original resolution. Try this for broken effects or startup problems.']);
let quality=1;
// Native sessions own the disc and card. The page gets display fields only.
let gameInfo={}, importing=0, launchPending=false, two=true, touch=false, split=false, stopped=false;
let selectedScale=3,gameSpeed=0,video=null,liveHeroes=[];
let boost=200,boosted=false,shortcut=true,floating=false;
if(integrated){
 document.body.dataset.player='true';
 try{
   const options=JSON.parse(localStorage.getItem('mistfall-play')||'{}');
   two=options.two!==false;touch=!!options.touch;
   shortcut=options.shortcut!==false;floating=options.floating===true;
   if([150,200,300,400].includes(options.boost))boost=options.boost;
   if([1,2,3,5].includes(options.scale))selectedScale=options.scale;
 }catch{}
 syncPlayerOptions();
 quality=targets.findIndex(t=>t[1]===selectedScale);
 gameInfo=JSON.parse(android.playerInfo());
 $('graphicsCaption').textContent='Built-in SwanStation';
 $('graphicsNext').textContent='Applied at the next launch';
 $('savePreset').innerHTML=icon('disc')+'Back to Play';
 $('playerBack').hidden=false;
 $('playerMenu').hidden=false;
 $('lowerLink').hidden=true;
 $('navParty').textContent='Play';
 $('editorCaption').textContent='Mistfall Play · SwanStation';
}
function keepOptions(){
 try{localStorage.setItem('mistfall-play',JSON.stringify({two,touch,scale:selectedScale,boost,shortcut,floating}))}catch{}
}
function drawLaunch(){
 if(!integrated)return;
 const show=!live&&!example;
 $('noCard').hidden=true;
 $('launcher').hidden=!show;
 $('cardFoot').hidden=!example;
 $('cardTools').hidden=!example;
 $('changeCard').hidden=true;
 $('runBar').hidden=!live;
 $('goEditor').hidden=live;
 $('focus').hidden=live;
 $('goVisuals').hidden=live;
 $('playerMenu').hidden=live;
 $('playBadge').textContent=live?'Party':'Play';
 $('playerTitle').textContent='Mistfall Play';
 if(live){
    $('emptyLive').hidden=!!frame;
    const pace=stopped?'Paused':gameSpeed>0?gameSpeed+'% speed':'Starting';
    $('gameStatus').textContent=pace+' · '+frameLabel();
    $('gameStatus').dataset.size=frameSize();
    $('gameStatus').classList.toggle('fallback',!!video?.scale&&!video.gpu&&selectedScale>1);
    $('fastToggle').textContent=boosted?'≫ Normal':'≫ '+speedLabel();
    $('fastToggle').setAttribute('aria-pressed',String(boosted));
    $('returnGame').textContent=split?(stopped?'Resume':'Pause'):'Back to game';
    if($('modal').open){
      const detail=$('activeVideo');
      if(detail){detail.textContent=videoSummary();$('videoNote').textContent=videoNote()}
    }
    return;
 }
 $('emptyLive').hidden=true;
 if(example)return;
 $('saveLabel').textContent='SwanStation  ·  SCUS-94254  ·  USA';
 $('scene').textContent='Legend of Legaia';
 const {entries,errors}=Mist.plan(s,mods);
 $('discTitle').textContent=gameInfo.ready?gameInfo.name:'Add your US game disc';
 $('discHint').textContent=gameInfo.ready?(gameInfo.bios?'Personal BIOS':'OpenBIOS')+'  ·  '+(gameInfo.card?'Card ready':'New memory card'):'Choose your .chd once. Mistfall keeps a private copy.';
 $('launchButton').innerHTML=icon(gameInfo.ready?'play':'folder')+(gameInfo.ready?'Play':'Choose CHD');
 $('launchButton').disabled=!!importing||launchPending;
 $('playPatch').textContent=errors.length?'Resolve conflicts':entries.length?entries.length+' selected':'Original';
 $('playScale').textContent=selectedScale+'× '+targets[quality][0];
 $('playDisplay').textContent=two?'Dual screen':'Single screen';
 $('playMessage').textContent=gameInfo.ready?(gameInfo.card?'Save at a save point. Export your card before uninstalling.':'Have a DuckStation save? Import your card before saving here.'):'Launch Mistfall on the Thor’s top screen.';
 $('importQuick').hidden=!!gameInfo.card;
 $('importQuick').disabled=!!importing;
 $('playProgress').hidden=!importing&&!launchPending;
 $('progressLabel').textContent=launchPending?'Starting SwanStation…':'Waiting for file…';
 $('loadProgress').value=0;
}
function playerTransfer(kind){
 if(importing||launchPending||live)return;
 if(kind===1&&gameInfo.ready&&!confirm('Replace the game copy in Mistfall? The original CHD and memory card stay in place.'))return;
 if(kind===2&&gameInfo.bios&&!confirm('Replace the BIOS copy in Mistfall?'))return;
 $('modal').close();example=false;importing=kind;switchTab('party');
 android.fileForGame(kind);
}
function playNow(){
 if(!gameInfo.ready)return playerTransfer(1);
 if(importing||launchPending||live)return;
 const {entries,errors}=Mist.plan(s,mods);
 if(errors.length){openEditor();return review()}
 if(entries.length){
    modal('Play with patches?',`<p>${entries.map(x=>esc(x.name)).join('<br>')}</p>
     <p>Changes apply at boot. Keep a backup before using custom codes, experimental options or Save anywhere.</p>
     <div class="inline flow"><button class="gold" data-action="bootMods">Play patched</button>
     <button class="outline" data-action="bootOriginal">Play original</button>
     <button class="ghost" data-action="patchEdit">Edit</button></div>`);
 }else boot(false);
}
function boot(patched){
 if(!integrated||live||launchPending||importing)return;
 const plan=Mist.plan(s,mods);
 if(plan.errors.length)throw Error(plan.errors[0]);
 const codes=patched?plan.entries.flatMap(e=>e.lines).join('+'):'';
 $('modal').close();launchPending=true;drawLaunch();
 try{android.launchGame(selectedScale,codes,two,touch)}catch{window.mistfallHome('Could not start the player.')}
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
 return frameLabel()+(base&&pixels?' · '+base+(base===pixels?'':' → '+pixels):'')+' · PGXP '+(v.pgxp?'on':'off');
}
function videoNote(){
 if(!video?.scale)return 'Waiting for the first frames.';
 if(!video.gpu)return selectedScale>1?'SwanStation fell back to software. Quit and try Performance at 2×.':'Compatibility uses software rendering. Start with a GPU preset to change resolution here.';
 if(video.rgb24)return '24-bit video stays at native detail. Check 3D models in town or in battle to compare scales.';
 return 'Compare 3D edges in the same scene. Flat artwork and movies keep their original detail.';
}
function syncPlayerOptions(){
 if(integrated)android.playerOptions(floating,boost,shortcut);
}
function speedControls(){
 return `<div class="liveRow"><strong>Fast-forward</strong><div class="choice">
 ${[150,200,300,400].map(n=>`<button data-rate="${n}" aria-pressed="${n===boost}">${n/100}×</button>`).join('')}</div></div>
 <p class="quiet">Tap ≫${shortcut?' or click the right stick (R3)':''} to toggle. Sound mutes while fast-forwarding. Speed depends on the scene.</p>
 <div class="inline flow playPrefs switchRow">
 <button class="ghost" data-action="toggleR3" aria-pressed="${shortcut}">R3 shortcut ${shortcut?'on':'off'}</button>
 <button class="ghost" data-action="toggleMenu" aria-pressed="${floating}">Floating button ${floating?'on':'off'}</button></div>`;
}
function liveSettings(){
 if(!live)return;
 const gpu=!!video?.gpu;
 modal('SwanStation settings',`<div class="sessionPanel">
 <strong class="liveReadout" id="activeVideo">${esc(videoSummary())}</strong>
 <p id="videoNote" class="quiet">${esc(videoNote())}</p>
 ${gpu?`<div class="liveRow"><strong>3D resolution</strong><div class="choice">
 ${[1,2,3,5].map(n=>`<button data-scale="${n}" aria-pressed="${video.scale===n}">${n}×</button>`).join('')}</div></div>
 <div class="liveRow"><strong>Texture filter</strong><div class="choice">
 <button data-filter="nearest" aria-pressed="${!video.smooth}">Sharp</button><button data-filter="smooth" aria-pressed="${!!video.smooth}">Smooth</button></div></div>
 <p class="quiet">Changes ${stopped?'resume play and ':''}last for this session. Launch preset stays at ${selectedScale}×.</p>`:''}
 ${speedControls()}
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
function playSetting(command){
 $('modal').close();
 control(command);
}
window.mistfallFast=enabled=>{
 if(!live)return;
 boosted=enabled;
 drawLaunch();
};

function gameSettings(){
 if(importing||launchPending||live)return;
 modal('Game & controls',`<h3>Display</h3>
 <div class="inline flow playPrefs"><button class="ghost" aria-pressed="${two}" data-action="dualOn">Thor · Dual</button>
 <button class="ghost" aria-pressed="${!two}" data-action="dualOff">Single screen</button>
 <button class="ghost" aria-pressed="${touch}" data-action="toggleTouch">Touch pad ${touch?'on':'off'}</button></div>
 <p>Open Mistfall on the top screen. When a second display is available, the party view opens there. On one screen, swipe across the game to pause and open Party. Swipe right on Party to resume. Android Back also works with the floating button hidden.</p>
 <div class="sessionPanel">${speedControls()}</div>
 <h3>Game files</h3><p>${gameInfo.ready?esc(gameInfo.name):'One US Legend of Legaia CHD'} · ${gameInfo.bios?'Your BIOS':'Bundled OpenBIOS'}</p>
 <div class="inline flow"><button class="outline" data-action="gameFile">${gameInfo.ready?'Replace CHD':'Add CHD'}</button>
 <button class="ghost" data-action="biosFile">${gameInfo.bios?'Replace':'Add'} BIOS</button>
 <button class="ghost" data-action="${gameInfo.card?'exportSave':'importSave'}">${gameInfo.card?'Export':'Import'} card</button></div>
 <p>OpenBIOS is included. For compatibility, you can import your own 512 KiB US PS1 BIOS. Import a 128 KiB memory card before your first in-game save. Save states are incompatible.</p>
 <h3>Mistfall Play · ${version}</h3>
 <p>Built with SwanStation (GPLv3) and OpenBIOS (MIT). <a href="${stable}PLAY.md" target="_blank" rel="noreferrer">Source, setup and licenses</a></p>
 <div class="inline flow"><button class="gold" data-action="close">Done</button>
 <button class="ghost" data-action="updates">Updates</button>
 <button class="plain" data-action="tryParty">Sample party</button></div>`);
}
function preferences(layout,newTouch){
 two=layout;touch=newTouch;keepOptions();drawLaunch();gameSettings();
}
function control(action){
 if(live)android.playerControl(action);
}
window.mistfallDialog=()=>{if(!$('modal').open)return false;$('modal').close();return true};
window.mistfallProgress=percent=>{
 $('progressLabel').textContent=(importing===4?'Exporting':'Copying')+' · '+percent+'%';
 $('loadProgress').value=percent;
};
window.mistfallHome=message=>{
 live=example=launchPending=stopped=split=boosted=false;frame=video=null;liveHeroes=[];gameSpeed=importing=0;
 gameInfo=JSON.parse(android.playerInfo());
 if($('modal').open)$('modal').close();
 switchTab('party');
 if(message)toast(message);
};
window.mistfallMode=(dual,paused,pad)=>{
 launchPending=false;live=true;example=false;split=dual;stopped=paused;touch=pad;
 if(page!=='arts'&&page!=='party')switchTab('party');
 else drawParty();
};
window.mistfallStats=(raw,speed,info)=>{
 if(!live)return;
 const graphicsChanged=!!video?.gpu!==!!info?.gpu || video?.scale!==info?.scale || video?.smooth!==info?.smooth;
 gameSpeed=speed;video=info;
 // The panel can open before the first GPU frame or while a setting is pending.
 if(graphicsChanged&&$('modal').open&&$('activeVideo')){
   const scroll=$('modal').scrollTop;
   liveSettings();
   $('modal').scrollTop=scroll;
 }
 try{frame=raw.startsWith('{')?JSON.parse(raw):null}catch{frame=null}
 const roster=frame?.party?.map(m=>m.hero).filter(n=>Object.prototype.hasOwnProperty.call(Arts,n))||[];
 const changed=roster.length>0&&roster.join()!==liveHeroes.join();
 if(changed)liveHeroes=roster;
 if(page==='party')drawParty();else {drawLaunch();if(changed)renderArts();else updateBudget()}
};
Object.assign(actions,{
 gameSettings,playNow,bootMods:()=>boot(true),bootOriginal:()=>boot(false),patchEdit:()=>{$('modal').close();openEditor()},
 gameFile:()=>playerTransfer(1),biosFile:()=>playerTransfer(2),importSave:()=>playerTransfer(3),exportSave:()=>playerTransfer(4),
 dualOn:()=>preferences(true,touch),dualOff:()=>preferences(false,touch),toggleTouch:()=>preferences(two,!touch),
 tryParty:()=>{$('modal').close();sampleParty()},
 liveSettings,fastGame:()=>control('forward'),
 toggleMenu:()=>{floating=!floating;updatePrefs()},toggleR3:()=>{shortcut=!shortcut;updatePrefs()},
 resumeGame:()=>control('toggle'),padGame:()=>playSetting('touch'),singleGame:()=>playSetting('single'),
 stopGame:()=>modal('Close the game?',`<p>Save at an in-game save point first. Unsaved progress will be lost.</p>
 <div class="inline flow"><button class="gold" data-action="endGame">Quit game</button><button class="ghost" data-action="close">Cancel</button></div>`),
 endGame:()=>{$('modal').close();control('stop')}
});

function drawVisuals(){
 $('visualPresets').innerHTML=targets.map(([title,x],i)=>`<button data-quality="${i}" aria-pressed="${quality===i}"><b>${x}×</b>${title}</button>`).join('');
 const [title,x,pgxp,detail]=targets[quality];
 $('qualityNote').textContent=detail;
 $('features').innerHTML=`<span>Internal scale <b>${x}×</b></span><span>PGXP <b>${pgxp?'On':'Off'}</b></span><span>True color <b>${x>1?'On':'Off'}</b></span><span>CPU clock <b>100%</b></span>`;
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
 if(integrated)return modal('Rendering options',`<p>Balanced uses 3× resolution and PGXP to reduce polygon wobble. Movies and title art keep their original detail. Open Settings during play to see actual dimensions or compare 3D scales in the same scene. Switch to Performance if audio breaks up or emulation falls below 100% speed. Choose Compatibility for native-resolution software rendering.</p>
 <p>Settings are remembered and take effect at launch. Speed measures the emulator against original timing, not game frames per second.</p>
 <button class="gold" data-action="close">Done</button>`);
 modal('Graphics and speed',`<p><b>RetroArch</b> · Use the SwanStation core with a hardware renderer. Select a preset and save the game-specific file. Reload the CHD and check Quick Menu → Core Options → Internal Resolution Scale.</p>
 <p>To undo, close the game and remove the game-specific .opt file or restore your backup. These options do not carry over DuckStation patches.</p>
 <p><b>DuckStation</b> · In Legaia’s graphics settings, choose hardware rendering and match the scale and PGXP Geometry Correction shown here. Try disabling PGXP or reducing the multiplier if a scene glitches.</p>
 <p>Higher resolution sharpens 3D edges. It cannot add missing texture detail or raise a game’s frame cap. Compare the same battle and town with each preset.</p><button class="gold" data-action="close">Got it</button>`);
}
let startTouch=null;
const views=['party','arts','visuals'];
document.addEventListener('touchstart',e=>{
 startTouch=document.body.classList.contains('focus')&&!$('modal').open&&e.touches.length===1&&
 !e.target.closest('input,select,textarea,button,summary,pre')?e.touches[0]:null;
},{passive:true});
document.addEventListener('touchend',e=>{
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
document.addEventListener('touchcancel',()=>{startTouch=null},{passive:true});


const arrows={U:'↑',D:'↓',L:'←',R:'→'};
const digits=(s,n=0)=>Array.from(s,(c,i)=>`<span class="arrow${i<n?' found':''}">${arrows[c]}</span>`).join('');
function renderArts(){
 const heroes=live?liveHeroes:Object.keys(Arts);
 $('artTools').hidden=$('heroChoice').hidden=$('artslist').hidden=!heroes.length;
 if(!heroes.length){
   $('heroChoice').innerHTML=$('artslist').innerHTML='';
   $('seq').textContent='Waiting for your party…';$('budget').hidden=true;return;
 }
 if(!heroes.includes(hero)){hero=heroes[0];seq=''}
 $('heroChoice').innerHTML=heroes.map(n=>`<button data-hero="${n}" aria-pressed="${n===hero}">${esc(n)}</button>`).join('');
 $('pad').innerHTML=Object.entries({...arrows,X:'⌫'}).map(([d,a])=>`<button class="ghost" aria-label="${({U:'Up',D:'Down',L:'Left',R:'Right',X:'Backspace'})[d]}" data-dir="${d}">${a}</button>`).join('');
 const items=Arts[hero].map(([name,combo,ap,kind],i)=>({name,combo,ap,kind,i,fav:stars.includes(hero+':'+combo)})).filter(a=>a.combo.startsWith(seq)&&(!pinnedOnly||a.fav)).sort((a,b)=>Number(b.fav)-Number(a.fav));
 $('seq').innerHTML=digits(seq,seq.length)+' '+items.length+' matching Arts';
 $('artslist').innerHTML=items.map(x=>`<div class="move"><strong>${esc(x.name)}${x.kind==="regular"?"":`<span class="tag">${esc(x.kind)}</span>`}</strong><div class="digits" aria-label="${x.combo}">${digits(x.combo,seq.length)}</div><span class="ap" data-cost="${x.ap}">${x.ap==null?'':esc(x.ap)+' AP'}</span><button class="iconbtn" aria-label="Favorite ${esc(x.name)}" data-star="${x.i}" aria-pressed="${x.fav}">${icon('star')}</button></div>`).join('')||'<div class="pad">No match. Clear your sequence or show all Arts.</div>';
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
 if(integrated)return modal('About Mistfall Play',`<p>Mistfall Play @VERSION@ runs SwanStation locally. Your disc, BIOS and memory card imports stay in private storage. Export your card before uninstalling.</p>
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
 updates,backup,restore:()=>$('backupFile').click(),lower:()=>{switchTab('arts');focusMode(true)},quickArts,returnEditor,pinned,guide,sources,review,copy,saveProfile,close:()=>$('modal').close(),reset:()=>preset('Original'),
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
   if(d.tab){if(d.tab==='arts'&&edition==='Solo'&&page!=='arts')quickArts();else {switchTab(d.tab);if(edition==='Solo')window.scrollTo(0,0)}return}
   if(d.preset){preset(d.preset);if(!e.detail)document.querySelector('[data-preset="'+d.preset+'"]').focus();return}
   if(d.opt){s[d.opt]=d.val;renderControls();renderSummary();if(!e.detail)document.querySelector('[data-opt="'+d.opt+'"][data-val="'+d.val+'"]').focus();return}
   if(d.toggle){const m=mods[+d.toggle];m.enabled=!m.enabled;render();return}
   if(d.rmmod){if(confirm('Remove this mod from your current set?')){mods.splice(+d.rmmod,1);render()}return}
   if(d.load){loadProfile(profiles[+d.load].raw,false);return}
   if(d.delete){if(confirm('Delete this saved profile?')){profiles.splice(+d.delete,1);store();renderProfiles()}return}
   if(d.format){format=d.format;document.querySelectorAll('[data-format]').forEach(x=>x.setAttribute('aria-pressed',String(x.dataset.format===format)));preview();return}
   if(d.rate&&[150,200,300,400].includes(+d.rate)){boost=+d.rate;updatePrefs();return}
   if(live&&d.scale&&[1,2,3,5].includes(+d.scale)){playSetting('scale'+d.scale);return}
   if(live&&['nearest','smooth'].includes(d.filter)){playSetting(d.filter);return}
   if(d.quality){quality=Number(d.quality);if(integrated){selectedScale=targets[quality][1];keepOptions()}drawVisuals();return}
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
