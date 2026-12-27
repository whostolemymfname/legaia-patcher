// Read-only DuckStation raw PS1 cards and the US SCUS-94254 save summary.
// Field reference: github.com/AndrewAltimit/legend-of-legaia-re/tree/main/crates/save/src/card
globalThis.MistCard = (() => {
  'use strict';
  const BLOCK=8192, SIZE=16*BLOCK, heroes=['Vahn','Noa','Gala'];

  function ascii(view,start,width) {
    let value='';
    for(let i=0;i<width;i++){
      const c=view.getUint8(start+i);
      if(!c)break;
      if(c<32||c>126)return '';
      value+=String.fromCharCode(c);
    }
    return value.trim();
  }

  function summary(view,block,slot) {
    const at=block*BLOCK;
    const byte=i=>view.getUint8(at+i);
    const word=i=>view.getUint16(at+i,true);
    const number=i=>view.getUint32(at+i,true);
    if(byte(0)!==0x53||byte(1)!==0x43||byte(2)!==0x11||byte(3)!==1)return null;
    // The retail block ends with the sum of its preceding little-endian words.
    let sum=0;
    for(let i=0;i<BLOCK-4;i+=4)sum+=number(i);
    if((sum>>>0)!==number(BLOCK-4))return null;
    const count=byte(0x228),party=[];
    if(count<1||count>3)return null;
    // The menu summary stores stats by party position, not hero ID.
    for(let k=0;k<count;k++){
      const hero=heroes[byte(0x22c+k)],level=byte(0x230+k);
      const hp=word(0x24c+2*k),maxHp=word(0x23c+2*k);
      const mp=word(0x244+2*k),maxMp=word(0x234+2*k);
      if(!hero||party.some(x=>x.hero===hero)||level<1||level>99||!maxHp)return null;
      const name=ascii(view,at+0x254+12*k,12)||hero;
      party.push({hero,name,level,hp,maxHp,mp,maxMp});
    }
    return {slot,block,location:ascii(view,at+0x200,36)||'Unknown location',
      frames:number(0x224),gold:number(0x45c),party};
  }

  function read(bytes) {
    if(!ArrayBuffer.isView(bytes)||bytes.BYTES_PER_ELEMENT!==1||bytes.byteLength!==SIZE)
      throw new Error('Choose a 128 KB DuckStation memory card (.mcd). Save states and CHDs cannot be read.');
    const view=new DataView(bytes.buffer,bytes.byteOffset,SIZE);
    if(view.getUint8(0)!==0x4d||view.getUint8(1)!==0x43)
      throw new Error('This file has no PS1 memory card header. Choose a raw DuckStation .mcd file.');
    const saves=[];
    let found=false;
    for(let block=1;block<=15;block++){
      const entry=block*128;
      if(view.getUint32(entry,true)!==0x51)continue; // Active first blocks only.
      const match=/^BASCUS-94254PRO-(0\d|1[0-4])$/.exec(ascii(view,entry+10,20));
      if(!match)continue;
      found=true;
      if(view.getUint32(entry+4,true)!==BLOCK||view.getUint16(entry+8,true)!==0xffff)continue;
      const save=summary(view,block,match[1]);
      if(save)saves.push(save);
    }
    if(!saves.length)throw new Error(found
      ?'The Legaia save looks incomplete or unsupported. Finish saving in DuckStation and reopen the card.'
      :'No US Legend of Legaia save (SCUS-94254) found. Save in-game and choose that memory card.');
    // A PS1 directory has no per-save timestamp. Longest play time comes first.
    return saves.sort((a,b)=>b.frames-a.frames||a.block-b.block);
  }
  return Object.freeze({read});
})();
