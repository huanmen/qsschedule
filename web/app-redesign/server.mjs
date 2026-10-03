import http from 'node:http';
import {readFile,stat} from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
import path from 'node:path';
const root=path.dirname(fileURLToPath(import.meta.url));
const campus=path.resolve(root,'../../android/feature/timetable/src/main/assets/offline-campus');
const mime={'.html':'text/html; charset=utf-8','.css':'text/css; charset=utf-8','.js':'text/javascript; charset=utf-8','.json':'application/json; charset=utf-8','.png':'image/png','.jpg':'image/jpeg','.webp':'image/webp','.svg':'image/svg+xml','.ico':'image/x-icon'};
const port=Number(process.env.PORT||19127);
http.createServer(async(req,res)=>{
  if(req.method!=='GET'&&req.method!=='HEAD'){res.writeHead(405);res.end();return;}
  try{
    const url=new URL(req.url,'http://localhost'),pathname=decodeURIComponent(url.pathname),map=pathname.startsWith('/campus/'),base=map?campus:root;
    const file=path.resolve(base,'.'+(map?pathname.slice(7):pathname==='/'?'/index.html':pathname));
    if(!file.startsWith(base+path.sep)){res.writeHead(403);res.end('Forbidden');return;}
    if(!(await stat(file)).isFile())throw Error('not a file');
    let content=await readFile(file);
    if(map&&pathname==='/campus/mobile.html')content=Buffer.from(content.toString().replace('<script src="./leaflet.js">','<script src="/map-bridge.js"></script><script src="./leaflet.js">'));
    res.writeHead(200,{'Content-Type':mime[path.extname(file)]||'application/octet-stream','Cache-Control':'no-cache','X-Content-Type-Options':'nosniff'});res.end(req.method==='HEAD'?undefined:content);
  }catch{res.writeHead(404,{'Content-Type':'text/plain; charset=utf-8'});res.end('资源不存在');}
}).listen(port,'127.0.0.1',()=>console.log(`泉师课表 HTML: http://127.0.0.1:${port}`));
