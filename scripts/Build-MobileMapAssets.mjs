import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import {fileURLToPath} from 'node:url';

const root=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const directory=path.join(root,'android/feature/timetable/src/main/assets/offline-campus/data');
const context={window:{}};
for(const file of ['map-runtime.js','initial-edits.js'])vm.runInNewContext(fs.readFileSync(path.join(directory,file),'utf8'),context);
const {meta,places,pendingPlaces,edges}=context.window.CALIBRATED_MAP;
const catalogue={meta,places,pendingPlaces,edges:[]};
fs.writeFileSync(path.join(directory,'place-catalog.json'),JSON.stringify(catalogue));
fs.writeFileSync(path.join(directory,'mobile-catalog.js'),'window.CALIBRATED_MAP='+JSON.stringify(catalogue)+';\n');
fs.writeFileSync(path.join(directory,'initial-edits.json'),JSON.stringify(context.window.CAMPUS_INITIAL_EDITS));
fs.writeFileSync(path.join(directory,'road-network.json'),JSON.stringify({meta,edges}));
console.log(JSON.stringify({places:places.length+pendingPlaces.length,edges:edges.length,catalogueBytes:Buffer.byteLength(JSON.stringify(catalogue))}));
