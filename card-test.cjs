// Synthetic PS1 cards for parser and UI tests. No disc or player's data required.
'use strict';
const assert=require('node:assert/strict');

function makeCard(entries=[{}]){
  const bytes=Buffer.alloc(131072);
  bytes.write('MC');
  for(const {block=1,slot='05',frames=3152880,location='Rim Elm',gold=12834,count=3,
             ids=[0,1,2],names=['Vahn','Noa','Gala'],status=0x51,prefix='BASCUS-94254PRO-'} of entries){
    const dir=bytes.subarray(128*block,128*(block+1));
    dir.writeUInt32LE(status);
    dir.writeUInt32LE(8192,4);
    dir.writeUInt16LE(65535,8);
    dir.write(prefix+slot,10,20,'latin1');
    for(let i=0;i<127;i++)dir[127]^=dir[i];
    const b=bytes.subarray(block*8192,(block+1)*8192);
    b.set([0x53,0x43,0x11,1]);
    b.write(location,0x200,36,'latin1');
    b.writeUInt32LE(frames,0x224);
    b.set([count,1,Number(slot)],0x228);
    b.set(ids,0x22c);
    b.set([23,22,21],0x230);
    b.writeUInt32LE(gold,0x45c);
    for(let k=0;k<3;k++){
      b.writeUInt16LE([89,118,96][k],0x234+2*k);
      b.writeUInt16LE([1022,834,1230][k],0x23c+2*k);
      b.writeUInt16LE([58,112,20][k],0x244+2*k);
      b.writeUInt16LE([952,402,1089][k],0x24c+2*k);
      b.write(names[k],0x254+12*k,12,'latin1');
    }
    for(let i=0;i<8188;i+=4)b.writeUInt32LE((b.readUInt32LE(8188)+b.readUInt32LE(i))>>>0,8188);
  }
  return new Uint8Array(bytes);
}
module.exports={makeCard};

if(require.main===module){
  require('./card.js');
  const {read}=MistCard;
  const card=makeCard([{block:2,slot:'01',frames:100},{block:15,slot:'02',frames:101,count:1},
    {block:1,slot:'03',frames:100,ids:[1,0,2],names:['Breeze','Hero','Thunder']},
    {block:3,status:0xa1},{block:4,prefix:'BASLUS-12345PRO-'}]);
  const original=card.slice(),saves=read(card);
  assert.deepEqual(card,original);
  assert.deepEqual(saves.map(s=>s.block),[15,1,2]);
  assert.deepEqual(saves[0],{slot:'02',block:15,frames:101,gold:12834,location:'Rim Elm',
    party:[{name:'Vahn',hero:'Vahn',level:23,hp:952,maxHp:1022,mp:58,maxMp:89}]});
  assert.deepEqual(saves[1].party[0],{name:'Breeze',hero:'Noa',level:23,hp:952,maxHp:1022,mp:58,maxMp:89});
  assert.equal(saves[2].party[2].maxHp,1230);
  const padded=new Uint8Array(card.length+16);
  padded.set(card,7);
  assert.deepEqual(read(padded.subarray(7,-9)),saves);
  assert.throws(()=>read(padded),/128 KB/);
  assert.throws(()=>read(card.subarray(0,8192)),/128 KB/);
  assert.throws(()=>read(new Uint8Array(131072)),/header/);
  assert.equal(read(makeCard([{slot:'00'}]))[0].slot,'00');
  assert.equal(read(makeCard([{slot:'14'}]))[0].slot,'14');
  for(const entries of [[],[{prefix:'BISPS-12345PRO-'}],[{status:0xa1}],[{slot:'15'}]])
    assert.throws(()=>read(makeCard(entries)),/No US/);
  for(const invalid of [{count:0},{count:4},{ids:[1,0,1]},{ids:[0,1,4]}])
    assert.throws(()=>read(makeCard([invalid])),/incomplete/);
  for(const index of [132,136,8192,8192+0x230,16383]){
    const bad=makeCard();
    bad[index]^=1;
    assert.throws(()=>read(bad),/incomplete/);
  }
  card[15*8192+0x45c]^=1;
  assert.deepEqual(read(card).map(s=>s.block),[1,2]);
  console.log('Synthetic card checks passed');
}
