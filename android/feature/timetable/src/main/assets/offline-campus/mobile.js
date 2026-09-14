(function(){
  'use strict';
  const $=id=>document.getElementById(id),native=window.CampusNative;
  const map=window.campusMap;
  if(!map){
    const status=document.getElementById('app-status');
    if(status)status.textContent='校园地图初始化失败，请返回后重试';
    return;
  }
  const storage={getItem(key){return key===CampusPlaceStore.KEY&&native?native.readEdits():localStorage.getItem(key);},setItem(key,value){
    if(key===CampusPlaceStore.KEY&&native){const error=native.writeEdits(value);if(error)throw Error(error);}else localStorage.setItem(key,value);
  }};
  const data=window.CALIBRATED_MAP;
  if(!data||!Array.isArray(data.places)){document.body.dataset.mapError='missing-map-data';throw Error('校园地图数据未加载');}
  const store=CampusPlaceStore.create([...data.places,...(data.pendingPlaces||[])],storage);
  if(!storage.getItem(CampusPlaceStore.KEY)&&window.CAMPUS_INITIAL_EDITS)store.importText(JSON.stringify(CAMPUS_INITIAL_EDITS));
  const markers=new Map(),routeLayer=L.layerGroup().addTo(map);
  let mode='view',selected=null,draft=null,positioning=false,pickingNew=false,following=true,heading=null,angle=0;
  let temporary=[],places=[],byId=new Map(),filters=null,showSchedule=true,locationMarker=null,currentOrigin=null;
  let routeStart=null,routeEnd=null,routeResult=null,router=null,routerPromise=null,requestVersion=0,lastRouteFix=null,lastRouteTime=0,expiryTimer=null;
  let aliases=[];
  map.attributionControl?.remove();
  const normalize=text=>String(text||'').replace(/泉州师范学院|东海校区|主校区|\s/g,'').toLowerCase();
  function buildingKey(text){
    const value=normalize(text).replace(/(?:楼)?[a-z]?\d{2,4}(?:教室|室)?$/,'').replace(/栋$/,'');
    if(/^(黄)?朝阳(教学)?楼?$/.test(value))return '朝阳楼';
    if(/^(荣茂|荣茂综合)楼?$/.test(value))return '荣茂楼';
    if(/^(苏)?千墅(教学)?楼?$/.test(value))return '千墅楼';
    return value.endsWith('楼')?value:value+'楼';
  }
  const status=text=>{$('app-status').textContent=text;};
  function tool(element,name,label){
    element.replaceChildren();element.title=label;element.setAttribute('aria-label',label);
    const icon=document.createElement('span');icon.className='tool-icon';icon.setAttribute('aria-hidden','true');
    icon.style.setProperty('--icon',`url('./vendor/lucide/icons/${name}.svg')`);element.append(icon);
  }
  for(const [id,name,label] of [['app-locate','locate-fixed','定位'],['fit-campus','maximize','校区全览'],['new-place','plus','新增地点'],['filter-open','sliders-horizontal','筛选地点'],['settings-open','settings-2','地图编辑设置']])tool($(id),name,label);
  const actions=L.control({position:'topleft'});
  actions.onAdd=()=>{const el=document.querySelector('.map-actions');L.DomEvent.disableClickPropagation(el);L.DomEvent.disableScrollPropagation(el);return el;};actions.addTo(map);
  tool(document.querySelector('.leaflet-control-zoom-in'),'plus','放大');tool(document.querySelector('.leaflet-control-zoom-out'),'minus','缩小');
  function attempt(action){try{return action();}catch(error){status(error.message||'操作失败，原数据保留');}}
  function button(label,action){const el=document.createElement('button');el.type='button';el.textContent=label;el.addEventListener('click',()=>attempt(action));return el;}
  function close(id){$(id).close();}
  function show(id){if(!$(id).open)$(id).showModal();}
  function choice(text,checked,change){const label=document.createElement('label');label.className='choice';const box=document.createElement('input');box.type='checkbox';box.checked=checked;box.addEventListener('change',()=>change(box.checked));label.append(box,document.createTextNode(text));return label;}
  function refresh(){
    const groups=new Map();
    for(const p of temporary.filter(p=>p.expiresAt>Date.now())){
      const key=p.coordinate.lat.toFixed(7)+','+p.coordinate.lng.toFixed(7);
      if(!groups.has(key))groups.set(key,{...p,id:'schedule-'+key,names:[],details:[]});
      const group=groups.get(key);group.names.push(p.name);group.details.push(p.detail);
    }
    const events=[...groups.values()].map(p=>({...p,name:[...new Set(p.names)].join(' / '),detail:[...new Set(p.details)].join('、')}));
    places=[...store.list(),...events].filter(p=>p.status!=='unverified'&&CampusLayout.contains(p.coordinate));
    byId=new Map(places.map(p=>[p.id,p]));if(currentOrigin)byId.set(currentOrigin.id,currentOrigin);
    if(selected&&!byId.has(selected)&&!draft){selected=null;$('selected-panel').hidden=true;}
    if(routeEnd&&!byId.has(routeEnd)){routeEnd=null;clearRoute();}
    render();
  }
  function shown(place){
    if(place.id===selected||place.id===routeStart||place.id===routeEnd)return true;
    if(place.temporary)return showSchedule;
    const defaults=store.preferences();
    if(!filters&&defaults.overrides[place.id])return defaults.overrides[place.id]==='show';
    const selectedTags=filters?.tags||defaults.defaultTags,untagged=filters?.untagged??defaults.includeUntagged;
    return place.tags?.length?place.tags.some(tag=>selectedTags.includes(tag)):untagged;
  }
  function icon(place){const pin=document.createElement('span');pin.className='map-pin'+(place.temporary?' schedule-pin':'')+(place.id===selected?' selected':'');pin.style.setProperty('--pin-color',place.color||'#1682ea');return L.divIcon({className:'pin-host',html:pin.outerHTML,iconSize:[18,18],iconAnchor:[9,9]});}
  function render(){
    const visible=places.filter(shown);
    if(draft&&!positioning&&!visible.some(p=>p.id===draft.id))visible.push({...draft,name:draft.name||$('edit-name').value||'新地点'});
    const ids=new Set(visible.map(p=>p.id));
    for(const [id,marker] of markers)if(!ids.has(id)){map.removeLayer(marker);markers.delete(id);}
    const boxes=[];
    for(const p of visible.sort((a,b)=>Number(b.id===selected)-Number(a.id===selected))){
      let marker=markers.get(p.id);
      if(!marker){marker=L.marker(p.coordinate,{icon:icon(p),keyboard:true,title:p.name}).addTo(map);marker.on('click',()=>select(p.id));markers.set(p.id,marker);}
      marker.setLatLng(draft?.id===p.id?draft.coordinate:p.coordinate);marker.setIcon(icon(p));
      const point=map.latLngToContainerPoint(p.coordinate),width=Math.min(140,p.name.length*12+6),box={x:point.x-width/2,y:point.y-30,w:width,h:25};
      const permanent=(map.getZoom()>=17||p.id===selected)&&!boxes.some(b=>b.x<box.x+box.w&&box.x<b.x+b.w&&b.y<box.y+box.h&&box.y<b.y+b.h);
      if(permanent)boxes.push(box);
      marker.unbindTooltip().bindTooltip(document.createTextNode(p.name),{permanent,direction:'top',offset:[0,-8],className:'place-label'});
    }
  }
  function select(id){
    if(positioning)return;
    const p=byId.get(id);if(!p)return;selected=id;following=false;
    $('selected-name').textContent=p.name;$('selected-note').textContent=p.detail||(p.tags||[]).join(' · ');
    $('selected-panel').hidden=false;$('edit-selected').hidden=!!p.temporary||mode==='pick';
    $('pick-selected').hidden=mode!=='pick';$('set-start').hidden=$('set-end').hidden=mode==='pick';
    document.activeElement?.blur();$('campus-results').hidden=true;render();
  }
  function search(){
    const key=normalize($('campus-search').value);const container=$('campus-results');container.replaceChildren();container.hidden=!key;
    if(!key)return;
    const matches=places.filter(p=>[p.name,...(p.aliases||[]),...aliases.filter(a=>a.name===p.name).flatMap(a=>a.aliases||[])].some(n=>normalize(n).includes(key)||buildingKey(n)===buildingKey($('campus-search').value))).slice(0,12);
    for(const p of matches)container.append(button(p.name,()=>{select(p.id);map.setView(p.coordinate,Math.max(17,map.getZoom()),{animate:false});}));
    if(!matches.length){const text=document.createElement('p');text.textContent='没有匹配地点';container.append(text);}
  }
  function renderFilters(){
    const defaults=store.preferences(),tags=filters?.tags||defaults.defaultTags,untagged=filters?.untagged??defaults.includeUntagged;
    const box=$('filter-tags');box.replaceChildren();
    function edit(tag,checked){if(!filters)filters={tags:[...defaults.defaultTags],untagged:defaults.includeUntagged};if(tag===null)filters.untagged=checked;else filters.tags=checked?[...new Set([...filters.tags,tag])]:filters.tags.filter(t=>t!==tag);render();}
    box.append(choice('无标签',untagged,checked=>edit(null,checked)));
    for(const tag of store.listTags())box.append(choice(tag,tags.includes(tag),checked=>edit(tag,checked)));
  }
  function renderTags(){
    $('edit-tags').replaceChildren();if(!draft)return;
    for(const tag of store.listTags())$('edit-tags').append(choice(tag,draft.tags.includes(tag),checked=>{draft.tags=checked?[...new Set([...draft.tags,tag])]:draft.tags.filter(t=>t!==tag);}));
  }
  function openEditor(id){
    const p=byId.get(id);if(!p||p.temporary)return;
    draft=JSON.parse(JSON.stringify({...p,aliases:p.aliases||[],tags:p.tags||[],color:p.color||'#1682ea'}));
    $('edit-name').value=draft.name;$('default-visible').value=store.preferences().overrides[draft.id]||'inherit';
    $('delete-place').hidden=false;$('delete-confirm').hidden=true;renderTags();show('editor');
  }
  function previewPosition(){
    const rect=map.getContainer().getBoundingClientRect();$('center-preview').style.left=rect.left+rect.width/2+'px';$('center-preview').style.top=rect.top+rect.height/2+'px';
  }
  function position(){
    following=false;positioning=true;$('position-bar').hidden=false;$('center-preview').hidden=false;
    $('selected-panel').hidden=true;$('route-panel').hidden=true;close('editor');
    if(draft)map.panTo(draft.coordinate,{animate:false});previewPosition();
  }
  function endPosition(){positioning=false;$('position-bar').hidden=true;$('center-preview').hidden=true;}
  function cancelDraft(){close('editor');endPosition();draft=null;refresh();}
  function newPlace(){
    if(mode==='pick'){pickingNew=true;position();return;}
    mode='edit';$('new-place').hidden=false;
    draft={id:'local-'+Date.now().toString(36),name:'',label:'',aliases:[],tags:[],coordinate:{lat:map.getCenter().lat,lng:map.getCenter().lng},status:'user',color:'#1682ea'};
    $('edit-name').value='';$('default-visible').value='inherit';$('delete-place').hidden=true;$('delete-confirm').hidden=true;renderTags();position();
  }
  function save(){
    if(!draft)return;const name=$('edit-name').value.trim();if(!name){$('edit-name').focus();status('请填写地点名称');return;}
    if(draft.name&&draft.name!==name)draft.aliases=[...new Set([...draft.aliases,draft.name])];
    const preferences=store.preferences(),display=$('default-visible').value;
    if(display==='inherit')delete preferences.overrides[draft.id];else preferences.overrides[draft.id]=display;
    const next={...draft,name,label:name};store.saveWithPreferences(next,preferences);selected=next.id;draft=null;close('editor');refresh();select(selected);status('地点已保存');
  }
  function renderTagManager(){
    const list=$('tag-list');list.replaceChildren();
    for(const tag of store.listTags()){
      const row=document.createElement('div');row.className='tag-row';const input=document.createElement('input');input.value=tag;input.maxLength=40;input.setAttribute('aria-label','标签 '+tag);
      let deleting=false;const remove=button('删除',()=>{if(!deleting){deleting=true;remove.textContent='确认删除';return;}store.renameTag(tag,'');filters=null;refresh();renderTagManager();});
      row.append(input,button('改名',()=>{const name=input.value.trim();if(!name)throw Error('标签名称不能为空');store.renameTag(tag,name);filters=null;refresh();renderTagManager();}),remove);list.append(row);
    }
  }
  async function ensureRouter(){
    if(router)return router;
    if(!routerPromise)routerPromise=fetch('./data/road-network.json').then(response=>{if(!response.ok)throw Error('无法读取本地路网');return response.json();}).then(graph=>{
      const roads=[...new Map([...CAMPUS_TASK_ANNOTATIONS.roads,...store.listRoads()].map(r=>[r.id,r])).values()];
      return router=CampusEditedRouter.create({...graph,roads});
    }).catch(error=>{routerPromise=null;throw error;});
    return routerPromise;
  }
  async function route(){
    const version=++requestVersion,from=byId.get(routeStart),to=byId.get(routeEnd);
    if(!from||!to){status('请选择起点，或点击定位');return;}
    $('route-panel').hidden=false;$('route-status').textContent='正在规划路线';
    try{
      const routing=await ensureRouter();if(version!==requestVersion)return;
      const result=routing.plan(from,to);if(version!==requestVersion)return;
      if(result.error){routeLayer.clearLayers();routeResult=null;$('route-status').textContent=result.error;return;}
      routeResult=result;routeLayer.clearLayers();
      const points=result.displayPoints||result.points;
      L.polyline(points,{pane:'routes',color:'#fff',weight:7,interactive:false,smoothFactor:0}).addTo(routeLayer);
      L.polyline(points,{pane:'routes',color:'#1682ea',weight:4,interactive:false,smoothFactor:0}).addTo(routeLayer);
      $('route-status').textContent=from.name+' → '+to.name+' · '+result.meters+' 米';$('selected-panel').hidden=true;status('');
    }catch(error){if(version===requestVersion)$('route-status').textContent=error.message;}
  }
  function clearRoute(){requestVersion++;routeEnd=null;routeResult=null;routeLayer.clearLayers();$('route-panel').hidden=true;render();}
  function rotateArrow(){
    const arrow=locationMarker?.getElement()?.querySelector('.location-arrow');if(!arrow)return;
    arrow.classList.toggle('uncertain',heading===null);
    const target=(heading??0)+map.getBearing();angle+=((target-angle+540)%360+360)%360-180;arrow.style.transform='rotate('+angle+'deg)';
  }
  function setLocation(point){
    if(!Number.isFinite(point?.lat)||!Number.isFinite(point?.lng))return;
    if(point.timestamp&&Date.now()-point.timestamp>30000){status('定位已过期，请刷新');return;}
    if(!CampusLayout.contains(point)){status('当前位置在校区范围外，请手动选择起点');return;}
    if(!locationMarker)locationMarker=L.marker(point,{icon:L.divIcon({className:'location-icon',html:'<div class="location-arrow"></div>',iconSize:[23,27],iconAnchor:[11.5,13.5]}),interactive:false,zIndexOffset:1000}).addTo(map);else locationMarker.setLatLng(point);
    rotateArrow();currentOrigin={id:'current-location',name:'当前位置',coordinate:point};byId.set(currentOrigin.id,currentOrigin);
    if(!routeStart)routeStart=currentOrigin.id;
    if(following&&!positioning)map.setView(point,Math.max(map.getZoom(),17),{animate:false});
    if(routeEnd&&routeStart===currentOrigin.id&&(point.accuracy??0)<=100&&Date.now()-lastRouteTime>=2000&&(!lastRouteFix||map.distance(lastRouteFix,point)>=5)){
      lastRouteFix=point;lastRouteTime=Date.now();route();
    }
    if((point.accuracy??0)>100)status('定位精度较低，可手动选择起点');
  }
  function setDestination(value){
    if(!value)return;const input=typeof value==='string'?{name:value}:value;if(!input.name&&!input.placeId)return;
    let place=input.placeId?byId.get(input.placeId):null;
    if(!place){
      const key=normalize(input.name),building=buildingKey(input.name);
      const matches=places.filter(p=>[p.name,...(p.aliases||[]),...aliases.filter(a=>a.name===p.name).flatMap(a=>a.aliases||[])].some(n=>normalize(n)===key||buildingKey(n)===building||normalize(n)===building+'楼'));
      if(matches.length===1)place=matches[0];
    }
    // Older native catalogues can use IDs that do not exist in the calibrated map.
    // Resolve by name first, then use a supplied coordinate as a last resort.
    if(!place&&input.coordinate){
      place={id:'requested-location',name:input.name,coordinate:input.coordinate,tags:[],aliases:[],temporary:true,status:'user'};
      if(CampusLayout.contains(place.coordinate)){places.push(place);byId.set(place.id,place);}else{status('地点不在地图范围内');return;}
    }
    if(!place){status(input.placeId?'关联地点已删除，请重新选择':'没有找到对应的校园地点');return;}
    $('campus-search').value=input.name||place?.name||'';
    if(place){select(place.id);map.setView(place.coordinate,Math.max(17,map.getZoom()),{animate:false});if(mode!=='pick'){routeEnd=place.id;if(routeStart)route();}}
    else{search();status('请选择对应地点');}
  }
  function setScheduleMarkers(values){
    temporary=Array.isArray(values)?values:[];refresh();clearTimeout(expiryTimer);
    const next=Math.min(...temporary.map(p=>p.expiresAt).filter(t=>t>Date.now()));
    if(Number.isFinite(next))expiryTimer=setTimeout(()=>setScheduleMarkers(temporary.filter(p=>p.expiresAt>Date.now())),Math.min(60000,Math.max(0,next-Date.now()+10)));
  }
  $('campus-search').addEventListener('input',search);$('campus-search').addEventListener('focus',search);
  $('filter-open').onclick=()=>{renderFilters();show('filters');};$('show-schedule').onchange=()=>{showSchedule=$('show-schedule').checked;render();};
  $('filter-defaults').onclick=()=>{filters=null;renderFilters();render();};$('save-defaults').onclick=()=>attempt(()=>{const p=store.preferences();if(filters){p.defaultTags=filters.tags;p.includeUntagged=filters.untagged;}store.setPreferences(p);filters=null;status('默认显示已保存');close('filters');render();});
  $('settings-open').onclick=()=>show('settings');$('start-edit').onclick=()=>{close('settings');mode='edit';$('new-place').hidden=false;status('');};
  $('manage-defaults').onclick=()=>{close('settings');filters=null;renderFilters();show('filters');};$('manage-tags').onclick=()=>{close('settings');renderTagManager();show('tag-manager');};
  $('new-place').onclick=()=>attempt(newPlace);$('edit-selected').onclick=()=>attempt(()=>openEditor(selected));$('move-place').onclick=position;
  $('position-confirm').onclick=()=>attempt(()=>{
    const point=map.getCenter();if(!CampusLayout.contains(point))throw Error('请选择校区内的位置');
    if(pickingNew){native?.chooseLocation(JSON.stringify({name:$('campus-search').value||'临时地点',coordinate:point}));pickingNew=false;endPosition();return;}
    if(draft){draft.coordinate={lat:point.lat,lng:point.lng};endPosition();render();show('editor');}
  });
  $('position-cancel').onclick=()=>{endPosition();pickingNew=false;if(draft){if(byId.has(draft.id))show('editor');else cancelDraft();}};
  $('save-place').onclick=()=>attempt(save);$('cancel-edit').onclick=cancelDraft;$('editor').addEventListener('cancel',event=>{event.preventDefault();cancelDraft();});
  $('delete-place').onclick=()=>{$('delete-confirm').hidden=false;};$('cancel-delete').onclick=()=>{$('delete-confirm').hidden=true;};
  $('confirm-delete').onclick=()=>attempt(()=>{if(!draft)return;store.remove(draft.id);draft=null;selected=null;close('editor');$('selected-panel').hidden=true;$('undo-delete').disabled=false;refresh();status('地点已删除，可在编辑设置中撤销');});
  $('undo-delete').onclick=()=>attempt(()=>{store.undoDelete();$('undo-delete').disabled=true;refresh();status('地点已恢复');});
  $('add-tag').onclick=()=>attempt(()=>{const tag=$('tag-name').value.trim();if(!tag)return;store.addTags(tag);$('tag-name').value='';renderTagManager();});
  $('selected-close').onclick=()=>{selected=null;$('selected-panel').hidden=true;render();};
  $('set-start').onclick=()=>{routeStart=selected;if(routeEnd)route();status('起点已设置');};$('set-end').onclick=()=>{routeEnd=selected;route();render();};
  $('pick-selected').onclick=()=>{const p=byId.get(selected);if(p)native?.chooseLocation(JSON.stringify({name:p.name,placeId:p.temporary?null:p.id,coordinate:p.coordinate}));};
  $('app-locate').onclick=()=>{following=true;if(currentOrigin)map.setView(currentOrigin.coordinate,Math.max(map.getZoom(),17),{animate:false});native?.requestLocation();};
  $('fit-route').onclick=()=>{if(routeResult)map.fitBounds(routeResult.points,{padding:[30,30],maxZoom:18,animate:false});};$('campus-clear-route').onclick=clearRoute;
  $('app-external').onclick=()=>{const p=byId.get(routeEnd||selected);if(p)native?.openNavigation(p.name,p.coordinate.lat,p.coordinate.lng);};
  $('import-edits').onclick=()=>native?.importEdits();$('export-edits').onclick=()=>native?.exportEdits(store.exportText());
  let redrawFrame=null;
  function scheduleRender(){if(redrawFrame!==null)return;redrawFrame=requestAnimationFrame(()=>{redrawFrame=null;render();if(positioning)previewPosition();});}
  map.on('dragstart',()=>following=false);map.on('moveend zoomend',scheduleRender);map.on('rotate',()=>{rotateArrow();scheduleRender();routeLayer.eachLayer(layer=>{layer._reset?.();layer.redraw?.();});});map.on('resize',()=>{if(positioning)previewPosition();});
  window.CampusApp={status,setLocation,setHeading(value){heading=Number.isFinite(value)?value:null;rotateArrow();},setDestination,setScheduleMarkers,
    setMode(value){mode=value;$('new-place').hidden=mode==='view';if(mode==='pick'){tool($('new-place'),'plus','选取临时位置');$('settings-open').hidden=true;}},
    setTheme(theme){for(const key of ['accent','ink','muted','surface','on-accent'])if(/^#[a-f0-9]{6}$/i.test(theme[key]||''))document.documentElement.style.setProperty('--'+key,theme[key]);
      if(theme.surface)document.documentElement.style.setProperty('--panel',theme.surface+'ee');},
    importText(text){attempt(()=>{store.importText(text);router=null;routerPromise=null;refresh();close('settings');status('编辑数据已导入');if(routeEnd)route();});},
    setAliases(records){aliases=Array.isArray(records)?records:[];for(const legacy of aliases){const place=places.find(p=>p.name===legacy.name);if(place)place.aliases=[...new Set([...(place.aliases||[]),...legacy.aliases])];}refresh();},
    inspect(){return {visible:[...markers.keys()],route:routeResult,routerLoaded:!!router,preferences:store.preferences(),mode,positioning};}
  };
  window.__mapEditor={store,get route(){return routeResult;},setRoutePoint(kind,id){if(kind==='start')routeStart=id;else routeEnd=id;route();},destination:()=>byId.get(routeEnd||selected)};
  Object.defineProperty(window.__campusDebug,'route',{get:()=>routeResult});
  refresh();if(store.loadError)status(store.loadError);
})();
