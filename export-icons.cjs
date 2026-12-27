// Export without loading the emulator. Run "node export-icons.cjs OUTPUT_DIRECTORY".
'use strict';
const fs=require('node:fs'),path=require('node:path');
require('./icons.js');
const out=process.argv[2];
if(!out)throw Error('Choose an output directory for the SVG files.');
for(const variant of ['Jewel','Outline']){
 const dir=path.resolve(out,variant,'SVG');
 fs.mkdirSync(dir,{recursive:true});
 for(const name of MistIcons.names){
  const svg=MistIcons.svg(name,variant==='Outline',128)
    .replace(' aria-hidden="true">','><title>'+MistIcons.label(name)+'</title>');
  fs.writeFileSync(path.join(dir,name+'.svg'),svg+'\n');
 }
}
console.log('Exported',MistIcons.names.length,'icons in two SVG variants.');
