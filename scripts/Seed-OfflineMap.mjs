import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import {fileURLToPath} from 'node:url';

const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const assets=path.join(root,'android/feature/timetable/src/main/assets/offline-campus');
const input=process.argv[2];
if(!input)throw Error('Pass an exported campus-place-edits JSON file');
const context={window:{}};
vm.runInNewContext(fs.readFileSync(path.join(assets,'data/place-store.js'),'utf8'),context);
const text=fs.readFileSync(input,'utf8').replace(/^\uFEFF/,'');
const state=context.window.CampusPlaceStore.validate(JSON.parse(text));
fs.writeFileSync(path.join(assets,'data/initial-edits.js'),'window.CAMPUS_INITIAL_EDITS = '+JSON.stringify(state)+';\n');
console.log(JSON.stringify({places:state.places.length,roads:state.roads.length,regions:state.regions.length}));
