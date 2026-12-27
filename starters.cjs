'use strict';
const fs=require('node:fs');
require('./engine.js');
fs.mkdirSync('dist',{recursive:true});
for (const fmt of ['cht','txt']) {
  const data=Mist.output(Mist.presets.Restored,[],fmt);
  fs.writeFileSync('dist/Mistfall-Restored.'+fmt,data);
}
