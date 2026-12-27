// Run with Node 18+ after python build.py
'use strict';
const {readFileSync}=require('node:fs'),assert=require('node:assert/strict');
require('./engine.js');require('./guide-data.js');
const {groups,base,presets,plan,output,validateLines,readProfile,parseMods,profile,sample}=Mist;
assert.deepEqual(sample(base),{exp:300,gold:200});
assert.deepEqual(sample(presets.Restored),{exp:400,gold:400});
assert.deepEqual(sample(presets.Explorer),{exp:500,gold:400});
assert.deepEqual(sample(presets.Challenge),{exp:200,gold:200});
assert.equal(output(presets.Restored,[],'txt'),'#Mistfall - Battle EXP - Restored\n8004F0C0 0000\n\n#Mistfall - Battle gold - Restored\n8004F0E0 0000\n');
assert.throws(()=>output(base));
assert.equal(output(presets.Restored,[],'cht','gold').includes('8004F0C0'),false);
assert.throws(()=>output(presets.Restored,[],'bogus'));
assert.equal(plan({...base,enc:'off'}).entries[0].lines[0],'3007B5F8 0000');
assert.equal(plan({...base,enc:'high'}).entries[0].lines[0],'3007B5F8 0002');
assert.equal(plan({...base,enc:'low'}).entries[0].lines[0],'3007B5F8 0003');
assert.deepEqual(plan({...base,ap:'n64'}).entries[0].lines,[
 'A01E5D84 24020020','801E5D84 0040','A01E5320 24A20020','801E5320 0040',
 'A01E536C 24A20028','801E536C 0050','A01E5378 24A20023','801E5378 0046']);
assert.deepEqual(plan({...base,wallet:'n999999',casino:'n999999',fish:'n60000'}).entries.flatMap(e=>e.lines),
 ['9008459C 000F423F','900845A4 000F423F','8008444C EA60']);
assert.deepEqual(plan({...base,save:'select'}).entries[0].lines,['D007B7C0 0140','8007B6A8 0001']);
// Exercise a tiny subset of GameShark semantics on synthetic words only.
function run(lines,init) {
 const view=new DataView(new ArrayBuffer(0x200000));
 for(const [a,v] of init)view.setUint32(a,v,true);
 let skip=false;
 for(const line of lines){
    if(skip){skip=false;continue}
    const op=line.slice(0,2),addr=parseInt(line.slice(2,8),16),v=parseInt(line.slice(9),16);
    if(op==='80')view.setUint16(addr,v,true);
    else if(op==='30')view.setUint8(addr,v);
    else if(op==='90')view.setUint32(addr,v,true);
    else if(op==='D0')skip=view.getUint16(addr,true)!==v;
    else if(op==='A0')skip=view.getUint32(addr,true)!==v;
    else throw Error('Unknown operation');
 }
 return a=>view.getUint32(a,true);
}
const words=[[0x1E5D84,0x24020020],[0x1E5320,0x24a20020],[0x1E536C,0x24a20028],[0x1E5378,0x24a20023]];
for(const n of [16,48,64,100]){
 const lines=plan({...base,ap:'n'+n}).entries[0].lines;
 const changed=run(lines,words),foreign=run(lines,words.map(([a,v])=>[a,v+65536]));
 const expected=[n,n,n+Math.floor(n/4),n+Math.floor(n/10)];
 words.forEach(([a,v],i)=>{assert.equal(changed(a),v-(v&65535)+expected[i]);assert.equal(foreign(a),v+65536)});
}
const hot=plan({...base,save:'select'}).entries[0].lines;
assert.equal(run(hot,[[0x7b7c0,0x100]])(0x7b6a8),0);
assert.equal(run(hot,[[0x7b7c0,0x140]])(0x7b6a8),1);
for(const bad of [[],['9008459C 1234'],['8008459D 0000'],['3008459C 0100'],['A008459C 00000000'],['80200000 0000'],['D0000000 0001','E0000000 0001'],['B0010000 0000'],['80000000 0000\n']])assert.throws(()=>validateLines(bad));
for(const bad of ['[Empty]','x','[check]\nActivation = Manual\n8008459C 0000','[<iframe>]\n8008459C 0000','[A]\n8008459C 0000\n[a]\n8008459C 0001','[Test]\nD0000000 0001'])assert.throws(()=>parseMods(bad));
const mods=parseMods('\ufeff[Gold]\r\nType = Gameshark\r\nActivation = EndFrame\r\n8004f0e0 0000\r\n');
assert.equal(mods[0].enabled,false);mods[0].enabled=true;
assert.throws(()=>output(presets.Restored,mods),/overlap/);
assert.equal(plan(base,mods).entries.length,1);
const mixed=parseMods('[One]\n9008459C 00000100\n[Two]\n3008459F 0001');
mixed.forEach(m=>m.enabled=true);
assert.throws(()=>output(base,mixed),/overlap/);
const marker='; Mistfall managed SCUS-94254 v1\n';
assert.throws(()=>Mist.linkedOutput(base,mixed),/overlap/);
assert.throws(()=>Mist.linkedOutput(presets.Restored,mods),/overlap/);
assert.equal(Mist.linkedOutput(base,mods),Mist.linkedOutput({...base,gold:'restore'}));
assert.equal(Mist.linkedOutput(base,mods.map(m=>({...m,enabled:false}))),marker);
assert.throws(()=>Mist.linkedOutput(base,[{name:'Test',lines:['D0000000 0001'],enabled:true}]),/following write/);
const guarded=[{name:'A',lines:['D0000000 0001','80000100 0001'],enabled:true},
               {name:'B',lines:['80000200 0002'],enabled:true}];
assert.deepEqual(parseMods(Mist.linkedOutput(presets.Challenge,guarded))[0].lines,
  plan(presets.Challenge,guarded).entries.flatMap(e=>e.lines));
const json=profile(presets.Explorer,mods);
assert.deepEqual(readProfile(json),{settings:presets.Explorer,mods});
for(const bad of [json.replace('94254','99999'),json.replace('plus','invalid'),json.replace('8004F0E0','FFFFFFFF'),'{','{}'])assert.throws(()=>readProfile(bad));
let count=0,conflicts=0;
function walk(s={},i=0){
 if(i<groups.length){for(const [v] of groups[i].opts)walk({...s,[groups[i].id]:v},i+1);return}
 count++;const {entries,errors}=plan(s);
 const expected=s.gold!=='stock'&&s.wallet!=='stock';
 assert.equal(errors.length>0,expected);
 if(expected){conflicts++;assert.throws(()=>output(s));assert.throws(()=>Mist.linkedOutput(s));return}
 const linked=Mist.linkedOutput(s);
 if(!entries.length){assert.deepEqual(s,base);assert.equal(linked,marker);return}
 assert(linked.startsWith(marker+'[Mistfall\\Active profile]\nType = Gameshark\nActivation = EndFrame\n'));
 const combined=parseMods(linked);
 assert.equal(combined.length,1);
 assert.deepEqual(combined[0].lines,entries.flatMap(e=>e.lines));
 for(const format of ['cht','txt']){
  const raw=output(s,[],format);
  const back=parseMods(raw);
  assert.deepEqual(back.map(m=>m.lines),entries.map(e=>e.lines));
  assert.equal(back.every(m=>!m.enabled),true);
  if(format==='cht'){
    assert.equal((raw.match(/^\[Mistfall\\[^]+\]$/gm)||[]).length>0,true);
    assert.equal((raw.match(/^Type = Gameshark$/gm)||[]).length,entries.length)
  }
 }
}
walk();assert.equal(count,20480);
assert.deepEqual(Object.keys(Arts),['Vahn','Noa','Gala']);
for(const entries of Object.values(Arts)){
 assert.equal(entries.length,20);
 assert.equal(new Set(entries.map(e=>e[1])).size,20);
 for(const [name,dirs,ap,type] of entries){assert(name&&/^[UDLR]{3,9}$/.test(dirs));assert(ap>0&&ap<=99);assert(['regular','hyper','super','miracle'].includes(type))}
}
require('./icons.js');
assert.equal(MistIcons.names.length,36);
for(const name of MistIcons.names){
 const icon=MistIcons.svg(name);
 assert(icon.includes('viewBox="0 0 24 24"') && !/undefined|NaN|href=|<script/.test(icon));
 assert(MistIcons.svg(name,true).includes('currentColor'));
}
const art=['art/vahn.webp','art/gimard.webp','art/noa.webp','art/gala.webp','art/banner.webp','art/battle.webp','art/genesis.webp','art/orb.webp','art/wordmark.webp','android/res/drawable-nodpi/mistfall_play.webp','android/res/drawable-nodpi/mistfall_wordmark.webp'];
const edition='Thor';
const html=readFileSync('android/build/ui/Mistfall.html','utf8');
assert(!html.includes('Mistfall Play') && !html.includes('Mistfall-Thor.html'));
const ver=require('./version.json');
for(const path of art)assert.equal(html.split(readFileSync(path).toString('base64')).length,2);
for(const [,name] of html.matchAll(/data-icon="([a-z]+)"/g))assert(MistIcons.names.includes(name));
for(const group of Mist.groups)assert(MistIcons.names.includes(group.icon));
for(const f of ['app.js','icons.js','card.js','engine.js','landscape.js','guide-data.js','companion.js','dashboard.js','combat.js','combat.css','ledger.js','bestiary.js','victory.css','style.css','dashboard.css'])assert(html.includes(readFileSync(f,'utf8').replaceAll('@EDITION@',edition).replaceAll('@VERSION@',ver.version).replaceAll('@BRANCH@',ver.branch)));
assert(!/<script [^>]*src=|<link [^>]*href=|fetch\(/.test(html));
console.log('PASS',count,'combinations,',conflicts,'incompatible sets blocked, profile and code checks, 60 Arts, offline bundle integrity.');
