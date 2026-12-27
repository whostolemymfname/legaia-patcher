// Mistfall UI. Each mark is drawn on a 24 unit grid. No filters, fonts, or shared paint IDs.
// gem() takes a silhouette, a lit facet, a shadow facet, and an optional polished edge.
globalThis.MistIcons=(()=>{
 'use strict';
 const gold=['#efb34c','#fff1a1','#ad601e','#ffe692'];
 const sea=['#35c7ae','#abffdf','#147877','#a8f8d5'];
 const ice=['#88cde3','#f5fffb','#43759e','#d0f4ff'];
 const dusk=['#a588f7','#e9d4ff','#663d9d','#e2caff'];
 const ember=['#ff8030','#ffdf69','#c33317','#ffe297'];
 const ink='#102235', edge=gold[3];
 const fill=(color,d)=>d?`<path fill="${color}" d="${d}"/>`:'';
 const line=(color,width,d)=>d?`<path stroke="${color}" stroke-width="${width}" d="${d}"/>`:'';
 const gem=([base,high,low,rim],shape,light,shade,glint='',border=rim)=>
   fill(base,shape)+fill(high,light)+fill(low,shade)+line(border,.95,shape)+line('#fffce5',.72,glint);
 const ring=(x,y,r,color,w)=>`<circle cx="${x}" cy="${y}" r="${r}" stroke="${color}" stroke-width="${w}"/>`;
 const dot=(x,y,r,color)=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${color}"/>`;
 const diamond=(x,y,r,p=sea)=>`<g transform="translate(${x} ${y}) scale(${r/4})">`+
   gem(p,'M0-4 3.6 0 0 4-3.6 0Z','M0-4 0 0-3.6 0Z','M0 4 0 0 3.6 0Z','','#ffdf84')+'</g>';
 const rot=(a,body,x=12,y=12)=>`<g transform="rotate(${a} ${x} ${y})">${body}</g>`;
 const records=Object.create(null);
 function mark(name,label,mono,art){records[name]={label,mono,art}}
 const sword=gem(ice,'M12 1 14.2 5 13.6 15.5H10.4L9.8 5Z','M12 1V15.5H10.4L9.8 5Z','M12 15.5 14.2 5 13.6 15.5Z')+
    line(ink,4.4,'M12 16V22M8.5 16.5 12 15.5 15.5 16.5')+
    line(gold[0],2.1,'M12 16V22M8.5 16.5 12 15.5 15.5 16.5')+
    line(edge,.9,'M8.5 16 12 15 15.5 16')+diamond(12,16,1.75)+dot(12,22,1.5,edge);
 const bust=gem(gold,'M2 20V18Q2.5 13 9 12Q15.5 13 16 18V20Z','M2 20Q2 13 9 12L6 17Z','M6 20 13 16 16 20Z')+
   dot(9,7,4,gold[0])+fill(gold[1],'M5 7A4 4 0 0 1 12 4L9 6 7 10Z')+ring(9,7,4,edge,.95);
 mark('party','Party','M2 20V18Q2 13 9 13T16 18V20M13 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0M16 4a3.5 3.5 0 0 1 0 7M17.5 13Q22 14 22 18V20',
   dot(17,8,3.35,sea[0])+ring(17,8,3.35,sea[3],1)+fill(sea[1],'M14 8Q15 4 19 5L16 8Z')+
   gem(sea,'M14 13Q21 12 22 18V20H18Q18 16 14 13Z','M14 13Q20 12 22 18L18 15Z')+bust);
 mark('swords','Arts','M3 3 8 4 19 16 16 19 4 8ZM14 20 20 14M18 18 21 21M14 8 17 4 21 3 20 8 16 12M10 15 6 19 4 17 8 13M4 14 10 20M6 18 3 21',
  rot(45,sword)+line(ink,6,'M7 7 15 15')+rot(-45,sword));
 mark('flame','Vahn · Flame','M11 2Q13 8 8 11Q7 9 8 7C1 12 3 19 11 22C8 19 10 16 13 14Q12 18 14 19L13 22Q23 18 19 11L16 14C19 8 15 4 11 2Z',
  gem(ember,'M9 1.5Q13 8 7.7 11.5L8 7C1.4 12 2.1 18.5 11 22C7.7 18.4 10.9 15.3 13.6 13.5Q12.4 16.5 14 18.5L13 22Q23 18.3 19.3 10.5L16.2 14C18.8 8.7 14 4 9 1.5Z',
    'M9 1.5 15 9 8 16 7.7 11.5Q13 8 9 1.5M4.1 14 8 7 7.7 11.5ZM14 18.5 16.2 14 19.3 10.5 17.5 16Z',
    'M4 14 8 16 11 22Q5 20 4 14M13 22 17.5 16 20 15Q19 20 13 22M15 9 16.2 14 13.6 13.5Z','M6 12 7.7 9M11 4 13 7',edge));
 mark('wind','Noa · Wind','M2 17C3 8 14 13 14 7Q14 4 10 5Q7 6 9 8M11 2C22 7 16 13 10 14Q4.5 15 2 17M20 10C20 18 10 12 9 19Q10 23 14 21M21.5 13Q23 20 15 18',
  gem(sea,'M2 19C2 8 13 13 13 7.6Q12 5.3 9.6 6.8Q8.5 7.7 10 9C4 9.3 6 2.5 12.9 4.8L11 1.8C19 4 20.4 12 10 14.2Q5.3 15.2 2 19Z',
   'M2 19Q4 11 11 11L7 14ZM11 1.8 16 7.9 12.9 4.8ZM7.3 6.7Q8 3.5 13 5L9.6 6.8Z',
   'M6.8 14.8 13 10 16.4 8.7Q15.5 13 6.8 14.8Z','',edge)+
  gem(sea,'M19 9C25 13 21.8 20.8 15.7 18.7C11.6 17.2 10 20.1 14 21C10 24 6.4 20 9.7 17C13 13.5 20 19 19 9Z',
   'M9.7 17 15.6 16.1 13 18 9 19ZM19 9 21 14 17 16Z','M14 21Q10.5 23 9 20L11 19ZM14 17.8 21.5 15Q20 21 14 17.8Z','',edge));
 mark('storm','Gala · Storm','M10 3 21 2 14 10 21 9 5 22 10 13 3 14Z',
   gem(dusk,'M10 3 21 2 14 10 21 9 5 22 10 13 3 14Z','M10 3 18 2.6 11 8 3 14ZM14 10 21 9 13 13 10 13Z','M21 2 14 10 3 14 11 8ZM5 22 13 13 21 9Z','M10 3 17 2.4',edge));
 mark('play','Play','M6 3 21 12 6 21Z',gem(sea,'M5.5 2.8 21 12 5.5 21.2Z','M5.5 2.8 21 12 10.5 12Z','M5.5 21.2 10.5 12 21 12Z','M6 4 11 7',edge));
 const bar=gem(sea,'M5 4 10 3V20L5 21Z','M5 4 10 3 5 10Z','M10 20 5 21 10 14Z','',edge);
 mark('pause','Pause','M5 4H10V20H5ZM14 4H19V20H14Z',bar+`<g transform="translate(9 0)">${bar}</g>`);
 const arrow=gem(sea,'M2 4 11.5 12 2 20 4.7 12Z','M2 4 11.5 12H4.7Z','M2 20 8.3 12H11.5Z','',edge);
 mark('forward','Fast-forward','M3 5 11 12 3 19M13 5 21 12 13 19',arrow+`<g transform="translate(10.5 0)">${arrow}</g>`);
 const shine=gem(sea,'M10 2 12.4 9.5 19 12 12.4 14.5 10 22 7.6 14.5 1 12 7.6 9.5Z','M10 2V12H1L7.6 9.5ZM10 22V12H19L12.4 14.5Z','M10 2 12.4 9.5 10 12ZM1 12H10L7.6 14.5Z','',edge);
 mark('spark','Visuals','M10 2 12.4 9.5 19 12 12.4 14.5 10 22 7.6 14.5 1 12 7.6 9.5ZM19 2V8M16 5H22M19 17V21M17 19H21',shine+diamond(19,5,3.8,gold)+diamond(19,19,2.6,gold));
 const star='M12 1.9 15.1 8.5 22.2 9.4 17 14.5 18.5 21.6 12 18.2 5.5 21.6 7 14.5 1.8 9.4 8.9 8.5Z';
 mark('star','Favorite',star,gem(gold,star,'M12 1.9V12L8.9 8.5ZM1.8 9.4 12 12 7 14.5ZM12 12 22.2 9.4 15.1 8.5Z','M12 12 18.5 21.6 12 18.2ZM12 12 7 14.5 5.5 21.6Z'));
 mark('screen','Dual screen','M2 3H22V13H2ZM5 16H19V22H5Z',
   gem(sea,'M2 3H22V13H2Z','M2 3H14L5 12H2Z','M22 4V13H9Z','',edge)+
   gem(ice,'M5 16H19V21.5H5Z','M5 16H13L7.5 21.5H5Z','M19 16V21.5H11Z','',edge));
 const cog='M10 2H14L14.8 5.1 17.6 3.9 20.1 6.4 18.9 9.2 22 10V14L18.9 14.8 20.1 17.6 17.6 20.1 14.8 18.9 14 22H10L9.2 18.9 6.4 20.1 3.9 17.6 5.1 14.8 2 14V10L5.1 9.2 3.9 6.4 6.4 3.9 9.2 5.1Z';
 mark('gear','Settings',cog+'M16 12a4 4 0 1 1-8 0 4 4 0 1 1 8 0',gem(gold,cog,'M2 10 5.1 9.2 3.9 6.4 6.4 3.9 9.2 5.1 10 2H14L12 9 5 12 2 14Z','M6 17 12 12 22 10V14L18.9 14.8 20.1 17.6 17.6 20.1 14.8 18.9 14 22H10L9.2 18.9Z')+dot(12,12,5.5,ink)+diamond(12,12,3.8));
 mark('tune','Patches','M2 5H5M11 5H22M2 12H13M19 12H22M2 19H5M11 19H22M8 2 11 5 8 8 5 5ZM16 9 19 12 16 15 13 12ZM8 16 11 19 8 22 5 19Z',
  line(gold[0],2,'M2 5H22M2 12H22M2 19H22')+line(edge,.8,'M2 4.4H22M2 11.4H22M2 18.4H22')+diamond(8,5,3.5)+diamond(16,12,3.5)+diamond(8,19,3.5));
 mark('layers','Layers','M2 7 12 2 22 7 12 12ZM2 12 12 17 22 12M2 17 12 22 22 17',
  line(gold[0],2.4,'M2 16.8 12 21.8 22 16.8')+line(edge,.85,'M2 16.3 12 21.3 22 16.3')+line(sea[0],2.5,'M2 12 12 17 22 12')+gem(sea,'M2 7 12 2 22 7 12 12Z','M2 7 12 2 12 7Z','M22 7 12 12 12 7Z','',edge));
 mark('folder','Folder','M2 5H9L12 8H21V11M2 5V20H20L22 10H5L2 20',
  gem(gold,'M2 5H9L12 7.5H21V19H2Z','M2 5H9L11.5 7.5H2Z','M2 9H20V19H2Z')+gem(sea,'M5 10H22L19.5 20H2Z','M5 10H18L4 13.3Z','M19.5 20H2L18.5 16 22 10Z','',edge)+diamond(12,14,2.2,gold));
 mark('book','Guide','M12 6Q7 3 2 4V19Q7 18 12 21Q17 18 22 19V4Q17 3 12 6V21',
   gem(gold,'M2 5 12 7 22 5V20L12 21 2 20Z')+gem(ice,'M12 6Q7.5 3 3.3 3.5V17Q7.5 16.5 12 20Z','M4 4 9 6 9 14 4 16Z','M12 6 9.5 9 12 20Z')+
   gem(ice,'M12 6Q16.5 3 20.7 3.5V17Q16.5 16.5 12 20Z','M12 6 20 4 16 8Z','M12 20 15 15 20 14 20 17Z')+line(gold[2],1.2,'M12 6V20')+fill('#af492e','M15 4 18 3V12L16.5 10.3 15 12.4Z'));
 const round='M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0';
 const coin=dot(12,12,9.6,gold[0])+fill(gold[1],'M3 15Q0 4 12 2L19 5Z')+fill(gold[2],'M21 9 6 20Q21 25 21 9Z')+ring(12,12,9.9,edge,1.15)+ring(12,12,7.1,'#9c5819',1.25)+diamond(12,12,5);
 mark('coin','Gold',round+'M12 7 16 12 12 17 8 12Z',coin);
 mark('coins','Rewards','M16 9A7 7 0 1 1 2 9a7 7 0 0 1 14 0ZM8 18A7 7 0 1 0 18 8M9 6 11.5 9 9 12 6.5 9Z',
   `<g transform="translate(6.6 6.6) scale(.7)">${coin}</g>`+dot(9,9,8.5,ink)+`<g transform="translate(.6 .6) scale(.7)">${coin}</g>`);
 mark('disc','Game disc',round+'M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0M5 12Q6 6 12 5M19 12Q18 18 12 19',
  dot(12,12,10,ice[0])+fill(ice[1],'M2 12 12 12 8 3Q2 6 2 12M12 12H22Q21 18 16 21Z')+fill(ice[2],'M12 12 8 3Q13 1 16 3ZM12 12 16 21Q10 23 8 21Z')+fill(sea[0],'M12 12 20 6 22 9ZM12 12 4 18 2.5 15Z')+ring(12,12,10,edge,1.1)+dot(12,12,4.2,ink)+ring(12,12,3.2,edge,1.3));
 const bezel=ring(12,12,9.5,gold[0],2)+line(edge,1.25,'M2 12A10 10 0 0 1 20 6')+dot(12,12,8.25,'#183b4a');
 mark('clock','Play time',round+'M12 6V12L16 15',bezel+line(sea[1],1.9,'M12 5.75V12L16.5 14.8')+diamond(12,12,2.2,gold));
 mark('compass','Compass',round+'M17 6 14 14 7 18 10 10Z',bezel+
   gem(sea,'M17.3 5.6 14 14 6.7 18.4 10 10Z','M17.3 5.6 12 12 10 10Z','M12 12 14 14 6.7 18.4Z','',edge)+fill(gold[0],'M6.7 18.4 10 10 14 14Z')+dot(12,12,1.4,ink));
 mark('shield','Protection','M12 2Q16 5 21 5V10Q21 17 12 22Q3 17 3 10V5Q8 5 12 2ZM8 11 11 14 16 9',
   gem(gold,'M12 2Q16 5 21 5V10Q21 17 12 22Q3 17 3 10V5Q8 5 12 2Z','M12 2 5 11 3 5Z','M12 22V10L20.5 11Q19 18 12 22Z')+
   fill(sea[2],'M12 5 18.5 7Q19 15 12 18.9Q5 15 5.5 7Z')+fill(sea[0],'M12 5V18.9Q5 15 5.5 7Z')+line('#fffadd',2,'M8 11 11 14 16 9'));
 mark('leaf','Leaf','M5 18Q0 7 11 6Q18 5 21 2Q21 22 5 18ZM3 21 15 10',
   gem(sea,'M5 18C-1 4 14 8 21 2Q22 23 5 18Z','M5 18Q4 9 10 9L21 2Z','M5 18 18 13 21 2Q22 23 5 18Z','',edge)+line(edge,1.75,'M3 21Q9 13 16 10'));
 mark('steps','Encounters','M5 13C1 8 2 3 6 3S10 8 9 12ZM6 16 10 15Q12 20 8 20ZM15 14C13 8 16 4 19 5Q24 7 19 15ZM14 17 18 18Q17 23 14 21Z',
   gem(gold,'M5 13C1 8 2 3 6 3S10 8 9 12ZM6 16 10 15Q12 20 8 20Z','M3 8Q3 3 7 3L5 11Z','M5 13 9 8 9 12Z')+
   gem(sea,'M15 14C13 8 16 4 19 5Q24 7 19 15ZM14 17 18 18Q17 23 14 21Z','M15 13Q14 6 19 5Z','M15 14 21 8 19 15Z','',edge));
 const fish='M2 12Q8 3 17 10L22 6.5 20 12 22 17.5 17 14Q8 21 2 12Z';
 mark('fish','Fishing',fish+'M8 8Q12 12 8 16M6.5 12H6.7',
   gem(sea,fish,'M2 12Q7 4 17 10L10 12Z','M4 14H17Q9 20 4 14Z','',edge)+fill(gold[0],'M17 10 22 6.5 20 12 22 17.5 17 14Z')+line(edge,1.15,'M9 8.5Q12 12 9 15.5')+dot(6.3,11.8,1.15,ink));
 const shaft='M12 2V15M7 10 12 15 17 10';
 const down=gem(sea,'M10 2H14V9H18L12 16 6 9H10Z','M10 2H12V16L6 9H10Z','M12 16 18 9H14Z','',edge);
 const tray=line(gold[0],2.3,'M3.5 16V20.5H20.5V16')+line(edge,.9,'M4 16V20H20V16');
 mark('download','Download',shaft+'M3 16V21H21V16',tray+down);
 mark('upload','Upload','M12 16V2M7 7 12 2 17 7M3 16V21H21V16',tray+rot(180,down,12,9));
 const save='M3 3H17L21 7V21H3Z';
 mark('save','Save',save+'M7 3V9H16V3M7 21V13H17V21',
   gem(sea,save,'M3 3H7L3 12Z','M21 10V21H4L13 17Z','',edge)+fill(ink,'M7 3.5H16V9H7Z')+line(edge,1.8,'M13.5 4.3V7.5')+fill(gold[1],'M7 21V13H17V21Z')+line(gold[2],1.1,'M9 16H15M9 18.5H13'));
 mark('copy','Copy','M8 8H21V21H8ZM5 16H3V3H16V5',
   line(edge,1.95,'M5 16H3V3H16V5')+gem(ice,'M8 8H17L21 12V21H8Z','M8 8H17L8 18Z','M21 12V21H8L16 18Z','',edge)+fill(gold[0],'M17 8V12H21Z')+line('#284c65',1.4,'M11 14H17M11 17H15'));
 mark('link','Link','M10 8 14 4Q21 0 21 8Q21 10 16 14M14 16 10 20Q3 24 3 16Q3 14 8 10M8 16 16 8',
   line(gold[0],3,'M10 8 14 4C19-1 25 6 20 11L16.8 14')+line(edge,1,'M9.6 7.6 13.6 3.6Q18.4-.6 21.2 5')+rot(180,line(sea[0],3,'M10 8 14 4C19-1 25 6 20 11L16.8 14')+line(sea[1],1,'M10.6 8.6 14.6 4.6Q18 1.5 20.3 6'))+line(ice[1],2.3,'M8.7 15.3 15.3 8.7'));
 mark('reset','Reset','M3 10A9 9 0 1 1 5 18M3 4V10H9',line(sea[0],2.7,'M4 8A9 9 0 1 1 5 18')+line(sea[1],1.05,'M8 4.5Q18 0 21 11')+gem(gold,'M2 3V11H10Z','M2 3V11L4.5 8Z'));
 const cross=gem(sea,'M10 3H14V10H21V14H14V21H10V14H3V10H10Z','M10 3H14L10 10ZM3 10H10L12 12H3Z','M14 10H21V14H14Z M10 21 14 14V21Z','',edge);
 mark('plus','Add','M3 12H21M12 3V21',cross);
 mark('x','Close','M5 5 19 19M19 5 5 19',rot(45,cross));
 const corners='M3 9V3H9M15 3H21V9M21 15V21H15M9 21H3V15';
 mark('expand','Full screen',corners,line(edge,2.1,corners)+diamond(12,12,4.2));
 mark('remove','Delete','M4 6H20M9 6V3H15V6M6 9 7 21H17L18 9M10 10V17M14 10V17',
   gem(ice,'M5 8H19L17.5 21H6.5Z','M5 8H9L6 16Z','M19 8 17.5 21H10Z','',edge)+line(ink,1.5,'M10 11V18M14 11V18')+line(edge,2.2,'M4 5H20M9 5V2.5H15V5'));
 // Horns, cheek plates and a dark central face stay legible on the smallest enemy row.
 const beast='M2 3 8 7 12 4 16 7 22 3 20 12 17 17 12 22 7 17 4 12Z';
 const ruby=['#dd6258','#ffb782','#892e46','#ffc19b'];
 mark('beast','Enemy',beast+'M7 11 10 13M17 11 14 13M10 17H14',
    gem(ruby,beast,'M2 3 8 7 4 12ZM22 3 16 7 20 12Z','M4 12 12 20 20 12 17 17 12 22 7 17Z')+
    fill('#331b32','M5 9 10 10 12 8 14 10 19 9 17 14 14 15 12 19 10 15 7 14Z')+
    line('#ffedb8',1.6,'M7.5 11.5 10 13M16.5 11.5 14 13')+diamond(12,7,2.6,gold));
 function svg(name,mono=false,size=24){
   const item=records[name];
   if(!item)throw Error('Unknown Mistfall icon '+name);
   const drawing=mono?line('currentColor',1.65,item.mono):item.art;
   return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="${size}" height="${size}" class="ic" fill="none" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${drawing}</svg>`;
 }
 return {names:Object.keys(records),label:name=>records[name].label,svg};
})();
