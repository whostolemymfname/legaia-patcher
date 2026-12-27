// Mistfall – Legaia US SCUS-94254. All numbers are PS1 virtual addresses or
// GameShark arguments. No game image, external script or save data is needed.
globalThis.Mist = (() => {
  'use strict';
  const serial='SCUS-94254';
  const hex=(n,d=4)=>n.toString(16).toUpperCase().padStart(d,'0');
  const original = ['stock','Original','No code. Start fresh with this entry disabled to play at the original setting.',[]];
  // Guard the overlay edits against a different program using the same memory.
  // Only replace the immediate of the four known addiu instructions.
  function spirit(n) {
    const word=(a,b,v)=>['A0'+a+' '+b, '80'+a+' '+hex(v)];
    return [...word('1E5D84','24020020',n), ...word('1E5320','24A20020',n),
            ...word('1E536C','24A20028',n+(n>>2)),...word('1E5378','24A20023',n+Math.floor(n/10))];
  }
  function choice(id,label,desc,lines){return [id,label,desc,lines]}
  function amount(addr,n) {return choice('n'+n,n.toLocaleString('en-US'),'Holds the balance at this amount while enabled. Switch it off after it takes effect.', ['90'+addr+' '+hex(n,8)])}
  const groups=[
    {id:'exp',name:'Battle EXP',icon:'spark',section:'Rewards',opts:[
      original,
      choice('restore','Restored','Removes the US experience cut. Expect about one-third more EXP before rounding.',['8004F0C0 0000']),
      choice('plus','Boosted','Adds a quarter to the base pool. About 67% more EXP than the US default.',['8004F0C0 3021']),
      choice('hard','Reduced','Halves the base EXP pool instead of taking a quarter. About 33% less than the US default.',['8004F0B8 1042'])]},
    {id:'gold',name:'Battle gold',icon:'coins',section:'Rewards',opts:[
      original, choice('restore','Restored','Skips the second gold reduction in the US game. Roughly doubles normal payouts.',['8004F0E0 0000'])]},
    {id:'enc',name:'Random encounters',icon:'steps',section:'Exploration',opts:[
      original,choice('low','Fewer','Uses a quarter of the normal step rate. Low-rate areas may stop rolling fights.',['3007B5F8 0003']),
      choice('high','More','Uses four times the normal step rate. The number of fights still depends on the area.',['3007B5F8 0002']),
      choice('off','Off','Disables random rolls. Scripted fights still run. Turn this off and cold boot if you need a particular monster.',['3007B5F8 0000'])]},
    {id:'ap',name:'Spirit AP',icon:'flame',section:'Combat',lab:true,opts:[
      original,...[16,48,64,100].map(n=>choice('n'+n,'+'+n,'Spirit grants '+n+' AP instead of 32 before equipment. Uses 32-bit comparisons to check the battle code.',spirit(n)))]},
    {id:'save',name:'Save anywhere',icon:'save',section:'Exploration',caution:true,opts:[
      original,choice('select','Select + Cross','Enables saving with Select + Cross. Only use in safe, walkable areas. Saving mid-event can trap a save.',['D007B7C0 0140','8007B6A8 0001'])]},
    {id:'wallet',name:'Gold balance',icon:'coins',section:'Extras',caution:true,opts:[
      original,...[10000,50000,999999].map(n=>amount('08459C',n))]},
    {id:'casino',name:'Casino coins',icon:'coin',section:'Extras',caution:true,opts:[
      original,...[10000,100000,999999].map(n=>amount('0845A4',n))]},
    {id:'fish',name:'Fishing points',icon:'fish',section:'Extras',caution:true,opts:[
      original,...[1000,5000,60000].map(n=>choice('n'+n,n.toLocaleString('en-US'),'Holds fishing points at this amount. Switch off after it takes effect.',['8008444C '+hex(n)]))]}
  ];
  const base=Object.fromEntries(groups.map(g=>[g.id,'stock']));
  const presets={
    Restored:{...base,exp:'restore',gold:'restore'},
    Explorer:{...base,exp:'plus',gold:'restore',enc:'low'},
    Challenge:{...base,exp:'hard',ap:'n16'},
    Original:{...base}
  };
  const requireOK=(ok,msg)=>{if(!ok)throw new Error(msg)};
  const labelOK=s=>typeof s==='string' && /^[a-zA-Z0-9 (.+'!&,_\-/]{1,58}$/.test(s) && s.trim().length>0;
  function validateLines(lines){
    requireOK(Array.isArray(lines)&&lines.length>0&&lines.length<=128,'Each mod must have 1 to 128 code lines.');
    let cond=false;
    const writes=new Set();
    for(const line of lines){
      requireOK(typeof line==='string' && /^([0-9A-F]{8}) ([0-9A-F]{4}|[0-9A-F]{8})$/.test(line),'Use a hexadecimal address, a space and a value.');
      const op=line.slice(0,2),addr=parseInt(line.slice(2,8),16),value=line.slice(9);
      const width=({30:1,80:2,90:4,A0:4,D0:2,E0:1})[op];
      requireOK(width,'Unsupported code type '+op+'. Use 30, 80, 90, D0, E0 or A0.');
      requireOK(addr+width<=0x200000 && addr%width===0,'Outside aligned PS1 main memory at '+line.slice(0,8)+'.');
      requireOK(value.length===(width===4?8:4)&&parseInt(value,16)<2**(width*8),'Wrong value width at '+line.slice(0,8)+'.');
      const isTest=['D0','E0','A0'].includes(op);
      requireOK(!(cond&&isTest),'Nested conditions are not supported.');
      cond=isTest;
      if(!cond) for(let i=0;i<width;i++)writes.add(addr+i);
    }
    requireOK(!cond,'A condition needs a following write.');
    return writes;
  }
  function parseMods(raw) {
    requireOK(typeof raw==='string' && raw.length<=65536,'Choose a plain text code file under 64 KB.');
    const mods=[];
    for(const row of raw.replace(/^\uFEFF/,'').split(/\r\n?|\n/)){
      const t=row.trim();
      if(!t||t.startsWith(';'))continue;
      const title=t.match(/^\[([^\[\]]+)\]$/)||t.match(/^#\s*(.+)$/);
      if(title){
        const name=title[1].replace(/\\/g,' / ').trim();
        requireOK(labelOK(name),'Use a short plain-text name for each mod.');
        mods.push({name,lines:[],enabled:false});
        continue;
      }
      const mod=mods[mods.length-1];
      requireOK(mod,'Start each code with [Name] or #Name.');
      if(/^(?:Description|Author)\s*=|^Type\s*=\s*Gameshark$|^Activation\s*=\s*EndFrame$/i.test(t))continue;
      const m=t.match(/^([\da-f]{8})\s+([\da-f]{4}|[\da-f]{8})\s*(?:;.*)?$/i);
      requireOK(m,'Only simple EndFrame GameShark codes are supported. Check line '+(mod.lines.length+1)+' of '+mod.name+'.');
      mod.lines.push((m[1]+' '+m[2]).toUpperCase());
    }
    requireOK(mods.length>0,'No named codes found.');
    validateMods(mods);
    return mods;
  }
  function validateMods(mods) {
    requireOK(Array.isArray(mods)&&mods.length<=32,'A profile can contain up to 32 imported mods.');
    const names=new Set();
    for(const m of mods){
      requireOK(m&&labelOK(m.name)&&typeof m.enabled==='boolean','Invalid custom mod.');
      const key=m.name.toLowerCase().trim();
      requireOK(!names.has(key),'Duplicate mod name: '+m.name);
      names.add(key); validateLines(m.lines);
    }
  }
  function validateSettings(s) {
    requireOK(s && typeof s==='object' && Object.keys(s).length===groups.length && groups.every(g=>g.opts.some(opt=>opt[0]===s[g.id])),'Unknown or missing patch option.');
  }
  function readProfile(raw){
    requireOK(typeof raw==='string'&&raw.length<=200000,'Invalid profile size.');
    const p=JSON.parse(raw);
    requireOK(p && p.mistfall===1 && p.serial===serial,'Expected a Mistfall profile for '+serial+'.');
    validateSettings(p.settings); validateMods(p.mods);
    return {settings:{...p.settings},mods:p.mods.map(m=>({name:m.name,enabled:m.enabled,lines:m.lines.slice()}))};
  }
  function profile(s,mods){
    validateSettings(s);validateMods(mods);
    return JSON.stringify({mistfall:1,serial,settings:s,mods},null,2);
  }
  function plan(s,mods=[]){
    validateSettings(s);validateMods(mods);
    const entries=[];
    for (const g of groups) {
      const [value,label,desc,lines]=g.opts.find(o=>o[0]===s[g.id]);
      if(value==='stock')continue;
      const name=g.name+' - '+label;
      entries.push({id:g.id,name,title:g.name,label,desc,lines});
    }
    mods.forEach((m,i)=>{if(m.enabled)entries.push({id:'mod'+i,name:'Mod - '+m.name,title:m.name,label:'Custom',desc:'User-supplied code for SCUS-94254.',lines:m.lines})});
    const occupied=new Map(),errors=new Set();
    for(const e of entries) {
      for(const addr of validateLines(e.lines)) {
        if(occupied.has(addr)) errors.add(e.title+' overlaps '+occupied.get(addr)+'. Disable one before export.');
        occupied.set(addr,e.title);
      }
    }
    if(s.gold!=='stock'&&s.wallet!=='stock')errors.add('A fixed balance hides battle gold. Choose one of these options.');
    return {entries,errors:[...errors]};
  }
  function output(s,mods=[],format='cht',only=null){
    const {entries,errors}=plan(s,mods);
    requireOK(!errors.length,errors[0]);
    const selected=entries.filter(e=>!only||e.id===only);
    requireOK(selected.length,'Pick at least one change.');
    requireOK(['cht','txt'].includes(format),'Unknown format.');
    return selected.map(e=>{
      const head=format==='cht'?['[Mistfall\\'+e.name+']','Type = Gameshark','Activation = EndFrame','Description = US SCUS-94254 only. '+e.desc]:['#Mistfall - '+e.name];
      return [...head,...e.lines].join('\n');
    }).join('\n\n')+'\n';
  }
  // One stable identifier lets DuckStation keep the same checkbox across profiles.
  // plan() rejects dangling conditions so tests cannot spill into the next entry.
  function linkedOutput(s,mods=[]){
    const {entries,errors}=plan(s,mods);
    requireOK(!errors.length,errors[0]);
    const marker='; Mistfall managed SCUS-94254 v1\n';
    if(!entries.length)return marker;
    return marker+['[Mistfall\\Active profile]','Type = Gameshark','Activation = EndFrame',
      'Description = USA SCUS-94254. Managed by Mistfall. Disable older Mistfall codes.',
      ...entries.flatMap(e=>e.lines)].join('\n')+'\n';
  }
  // Illustrative spoils for one regular battle with three eligible heroes.
  function sample(s){
    const pool=1200, g=400;
    return {exp:Math.ceil(({stock:pool-(pool>>2),restore:pool,plus:pool+(pool>>2),hard:pool-(pool>>1)})[s.exp]/3),
            gold:s.gold==='restore'?g:g-(g>>1)};
  }
  return {serial,groups,base,presets,validateLines,parseMods,validateMods,readProfile,profile,plan,output,linkedOutput,sample};
})();
