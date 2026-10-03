'use strict';
const M = ScheduleModel, KEY = 'qnu-html-redesign-v1';
const $ = s => document.querySelector(s);
const esc = s => String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
let state;
try { state=M.migrate(JSON.parse(localStorage.getItem(KEY))); } catch { state=M.initial(); }
state.prefs.palette ??= 'soda';
const TODAY='2026-10-02';
let page='today',date=TODAY,week=5,selected=null,detailId=null,showCancelled=false,lunch=false,eduType='个人课表',calendarFilter='all',toastTimer,carouselTimer,cropDraft=null,importStage=0,importSemester='2026–2027 学年 · 秋季';
let widgetEmptyPreview=false,widgetRows=3;
let testState=null,showAddReminder=false,cacheSel=new Set(),cleared=new Set(),draftStack=[];
let draft=null,draftPending=false,activityDraft=null,openSession=null,sheetCtx={},sheetSave=null;
const trails=[];
const icons={
  today:'<rect x="4" y="5" width="16" height="16" rx="3"/><path d="M8 3v4m8-4v4M4 11h16m-11 5h6"/>',
  week:'<rect x="3" y="4" width="18" height="17" rx="3"/><path d="M9 4v17m6-17v17M3 9h18"/>',
  mine:'<circle cx="12" cy="8" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/>',
  back:'<path d="m14 5-7 7 7 7"/>',fwd:'<path d="m10 5 7 7-7 7"/>',plus:'<path d="M12 5v14M5 12h14"/>',close:'<path d="M6 6l12 12M18 6 6 18"/>',
  bell:'<path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4"/>',
  map:'<path d="m3 6 6-3 6 3 6-3v15l-6 3-6-3-6 3ZM9 3v15m6-12v15"/>',
  pin:'<path d="M12 21s-7-6.2-7-12a7 7 0 0 1 14 0c0 5.8-7 12-7 12Z"/><circle cx="12" cy="9" r="2.5"/>',
  nav:'<path d="m3 11 18-8-8 18-2-8Z"/>',
  user:'<circle cx="12" cy="8" r="3.5"/><path d="M5 20a7 7 0 0 1 14 0"/>',
  clock:'<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  edit:'<path d="m15 4 5 5M4 20l5-1L21 7a2 2 0 0 0-5-5L4 15Z"/>',
  sync:'<path d="M20 8a8 8 0 0 0-14-3L3 8m0-5v5h5M4 16a8 8 0 0 0 14 3l3-3m0 5v-5h-5"/>',
  colors:'<path d="M12 3a9 9 0 1 0 0 18c4 0 2-4 4-4h2c5 0 4-14-6-14Z"/><circle cx="7.5" cy="10" r="1"/><circle cx="11" cy="7" r="1"/><circle cx="16" cy="8" r="1"/>',
  storage:'<ellipse cx="12" cy="5" rx="8" ry="3"/><path d="M4 5v14c0 1.7 3.6 3 8 3s8-1.3 8-3V5M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3"/>',
  info:'<circle cx="12" cy="12" r="9"/><path d="M12 11v6m0-10v1"/>',
  eye:'<path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/>',
  home:'<path d="m3 10 9-7 9 7M5 9v12h5v-7h4v7h5V9"/>',
  changes:'<path d="M5 7h14m-4-4 4 4-4 4M19 17H5m4-4-4 4 4 4"/>',
  check:'<path d="m5 12 4 4L19 6"/>',download:'<path d="M12 3v12m-5-5 5 5 5-5M4 16v5h16v-5"/>',
  image:'<rect x="3" y="3" width="18" height="18" rx="3"/><circle cx="8.5" cy="8.5" r="2"/><path d="m3 17 6-5 4 4 3-3 5 5"/>',
  plugin:'<path d="M9 3v4H5v4H1v4h4v6h6v-4h4v4h6V7h-6V3Z"/>',
  trash:'<path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/>',
  calendar:'<rect x="3" y="5" width="18" height="16" rx="3"/><path d="M8 3v4m8-4v4M3 10h18"/><path d="M8 14h2m4 0h2m-8 3h2"/>',
  flag:'<path d="M5 21V4m0 0h11l-2 4 2 4H5"/>',
  layers:'<path d="m12 3 9 5-9 5-9-5 9-5Z"/><path d="m3 13 9 5 9-5"/>',
  sun:'<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M4.9 4.9l1.4 1.4m11.4 11.4 1.4 1.4M2 12h2m16 0h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  text:'<path d="M4 7V5h16v2M9 19h6M12 5v14"/>',
  shield:'<path d="M12 3 4 6v6c0 5 3.5 8 8 9 4.5-1 8-4 8-9V6Z"/><path d="m9 12 2 2 4-4"/>',
  school:'<path d="m2 9 10-5 10 5-10 5Z"/><path d="M6 11v5c0 1.5 3 3 6 3s6-1.5 6-3v-5"/>',
  activity:'<path d="M12 3v3m0 12v3M3 12h3m12 0h3"/><circle cx="12" cy="12" r="5"/>',
  sparkle:'<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8Z"/><path d="M19 15v4m-2-2h4"/>',
  widget:'<rect x="3" y="3" width="8" height="8" rx="2"/><rect x="13" y="3" width="8" height="8" rx="2"/><rect x="3" y="13" width="18" height="8" rx="2"/>',
  update:'<path d="M12 3v12m-5-5 5 5 5-5"/><path d="M5 21h14"/>',
  alert:'<path d="M12 3 2 20h20L12 3Z"/><path d="M12 10v4m0 3v.5"/>',
  pause:'<circle cx="12" cy="12" r="9"/><path d="M10 9v6m4-6v6"/>',
};
const icon=(name,cls='icon')=>`<svg class="${cls}" viewBox="0 0 24 24" aria-hidden="true">${icons[name]||icons.info}</svg>`;
const chev=()=>icon('fwd','icon chev');
const btn=(text,action,id='',cls='btn',attrs='')=>`<button type="button" class="${cls}" data-action="${action}" data-id="${esc(id)}" ${attrs}>${text}</button>`;
const ib=(label,action,id='',name='plus',cls='icon-btn')=>`<button type="button" class="${cls}" aria-label="${label}" data-action="${action}" data-id="${esc(id)}">${icon(name)}</button>`;
const badge=(s,cls='')=>`<span class="badge ${cls}">${esc(s)}</span>`;
const empty=(text,name='today')=>`<div class="empty">${icon(name)}${text}</div>`;
const card=(body,cls='')=>`<section class="card ${cls}">${body}</section>`;
const head=(title,extra='',name='')=>`<div class="card-head">${name?icon(name):''}<h2>${title}</h2>${extra}</div>`;
const row=({title,sub='',value='',action='',id='',name='info',tone='',trail,cls=''})=>{
  const tag=action?'button':'div';
  return `<${tag} ${action?`type="button" data-action="${action}" data-id="${esc(id)}"`:''} class="row ${cls}">${name?`<span class="row-icon ${tone}">${icon(name)}</span>`:''}<span class="row-copy"><strong>${title}</strong>${sub?`<small>${sub}</small>`:''}</span>${value?`<span class="row-value">${value}</span>`:''}${trail??(action?chev():'')}</${tag}>`;
};
const switchRow=(title,key,sub='',name='')=>`<label class="row ${name?'':'plain'}">${name?`<span class="row-icon">${icon(name)}</span>`:''}<span class="row-copy"><strong>${title}</strong>${sub?`<small>${sub}</small>`:''}</span><input class="switch" type="checkbox" data-pref="${key}" aria-label="${title}" ${state.prefs[key]?'checked':''}></label>`;
const field=(label,name,value,{type='text',extra='',placeholder=''}={})=>`<label class="field"><span>${label}</span><input class="input" name="${name}" type="${type}" value="${esc(value)}" placeholder="${esc(placeholder)}" ${extra}></label>`;
const range=(label,key,min,max,suffix='%')=>{const v=state.prefs[key];return `<label class="range"><span class="field-label">${label}<output>${v}${suffix}</output></span><input type="range" min="${min}" max="${max}" value="${v}" data-pref="${key}" data-suffix="${suffix}" style="--p:${(v-min)/(max-min)*100}%" aria-label="${label}"></label>`;};
const seg=(items,action,current)=>`<div class="seg" role="tablist">${items.map(([v,l])=>`<button type="button" role="tab" class="${String(v)===String(current)?'active':''}" aria-selected="${String(v)===String(current)}" data-action="${action}" data-id="${esc(v)}">${l}</button>`).join('')}</div>`;
const timeOf=c=>`${M.PERIODS[c.start-1][0]}–${M.PERIODS[c.end-1][1]}`;
const dayName=n=>'一二三四五六日'[n-1];
const dateLabel=d=>`${Number(d.slice(5,7))}月${Number(d.slice(8))}日`;
const dowOf=d=>M.parse(d).getDay()||7;
const rangeLabel=(a,b)=>a===b?dateLabel(a):`${dateLabel(a)} – ${dateLabel(b)}`;
function weeksLabel(weeks){
  const w=[...weeks].sort((a,b)=>a-b);if(!w.length)return '未选择周次';
  const odd=w.every(x=>x%2),even=w.every(x=>!(x%2)),step=(odd||even)&&w.length>1&&w.every((x,i)=>!i||x-w[i-1]===2);
  if(step)return `第${w[0]}–${w.at(-1)}周 · ${odd?'单':'双'}周`;
  const parts=[];let s=w[0],p=w[0];
  for(const x of w.slice(1).concat(Infinity)){if(x===p+1){p=x;continue;}parts.push(s===p?`${s}`:`${s}–${p}`);s=p=x;}
  return `第${parts.join('、')}周`;
}
function save(){try{localStorage.setItem(KEY,JSON.stringify(state));return true;}catch{toast('浏览器存储已满，本次修改尚未保存。请删除部分背景图片后重试。');return false;}}
function toast(message){$('#toast').textContent=message;$('#toast').classList.add('show');clearTimeout(toastTimer);toastTimer=setTimeout(()=>$('#toast').classList.remove('show'),3200);}
function isDark(){const t=state.prefs.theme;return t==='dark'||(t==='system'&&matchMedia('(prefers-color-scheme: dark)').matches);}
function appearance(){
  const p=state.prefs,app=$('#app');app.dataset.palette=p.palette;document.body.dataset.palette=p.palette;
  app.classList.toggle('dark',isDark());app.classList.toggle('no-motion',!p.motion);app.dataset.glass=p.glassTier;
  const solid=p.glassTier==='solid';
  app.style.setProperty('--fa',solid?1:p.functional/100);app.style.setProperty('--ca',solid?1:p.content/100);app.style.setProperty('--blur',(solid?0:p.blur)+'px');app.style.setProperty('--card-blur',(solid?0:p.cardBlur)+'px');
  const font=p.fontMode==='custom'?p.font/100:p.fontMode==='auto'?Math.min(1.15,Math.max(.92,app.clientWidth/412)):1;
  app.style.setProperty('--font',font);
  for(const [k,v] of [['ink','--ink'],['inkMut','--mut'],['inkFaint','--faint']]){if(p[k])app.style.setProperty(v,p[k]);else app.style.removeProperty(v);}
  const scene=$('#scene'),img=p.images[p.imageIndex];scene.className='scene'+(p.background==='image'&&img?' photo':p.background==='off'?' off':'');
  scene.style.backgroundImage=p.background==='image'&&img?`url("${img.data}")`:'';scene.style.backgroundPosition=`${p.positionX}% ${p.positionY}%`;
  document.querySelector('meta[name=theme-color]').content=getComputedStyle(app).getPropertyValue('--paper').trim()||'#f1f7f9';
  renderRail();
}
function renderRail(){
  const p=state.prefs;
  $('#rail-themes').innerHTML=[['soda','海盐汽水','linear-gradient(115deg,#2579af,#0f7f83)'],['citrus','青柠晴空','linear-gradient(115deg,#d6ea98,#f3e29a)']].map(([v,l,g])=>`<button type="button" class="rail-theme ${p.palette===v?'active':''}" data-action="set-palette" data-id="${v}"><i style="background:${g}"></i>${l}</button>`).join('');
  $('#rail-modes').innerHTML=[['light','浅色'],['dark','深色'],['system','跟随系统']].map(([v,l])=>`<button type="button" class="${p.theme===v?'active':''}" data-action="set-theme" data-id="${v}">${l}</button>`).join('');
}
function scheduleCarousel(){clearInterval(carouselTimer);if(state.prefs.carousel&&state.prefs.images.length>1)carouselTimer=setInterval(()=>{state.prefs.imageIndex=(state.prefs.imageIndex+1)%state.prefs.images.length;appearance();save();},Math.max(1,state.prefs.interval)*1000);}
function nav(next){closeSheet(true);if(next!==page)trails.push({page,scroll:$('#content').scrollTop});page=next;selected=null;location.hash=next;render();$('#content').scrollTop=0;}
function back(){closeSheet(true);const last=trails.pop();page=last?.page||'mine';location.hash=page;render();$('#content').scrollTop=last?.scroll||0;}

/* ---------- 弹层 ---------- */
function openSheet(title,html,{onClose=null,alert=false}={}){closeSheet(true);sheetSave=onClose;const d=$('#sheet');d.classList.toggle('alert',alert);placeDialog(d,alert);$('#sheet-title').textContent=title;$('#sheet-body').innerHTML=html;d.showModal();d.scrollTop=0;}
function placeDialog(d,alert){const desk=innerWidth>760,r=$('#app').getBoundingClientRect();d.style.left=desk?(alert?r.left+r.width/2-Math.min(330,innerWidth-48)/2:r.left+(r.width-Math.min(398,innerWidth))/2)+'px':'';d.style.right=desk?'auto':'';d.style.bottom=desk&&!alert?Math.max(14,innerHeight-r.bottom+7)+'px':'';}
function closeSheet(silent=false){const d=$('#sheet');if(!d.open)return;const commit=sheetSave;sheetSave=null;if(commit)commit();d.close();if(!silent)sheetCtx.onDismiss?.();}
$('#sheet').addEventListener('cancel',e=>{e.preventDefault();closeSheet();});
$('#sheet').addEventListener('click',e=>{if(e.target===$('#sheet')){const r=e.target.getBoundingClientRect();if(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom)closeSheet();}});
function confirmBox({title,text,confirm='确认',danger=false,name,list,extra=''},onConfirm){
  sheetCtx={confirm:onConfirm};
  openSheet(title,`<div class="alert-icon ${danger?'danger':''}">${icon(name||(danger?'trash':'info'))}</div><p class="alert-text">${text}</p>${list?`<div class="alert-list">${list.map(esc).join('<br>')}</div>`:''}<div class="alert-actions">${btn(confirm,'confirm-ok','',danger?'btn danger full':'btn full')}${extra}${btn('取消','close-sheet','','btn quiet full')}</div>`,{alert:true});
}
function choiceSheet(title,options,value,onPick,note=''){
  sheetCtx={pick:onPick};
  openSheet(title,`${note?`<p class="hint" style="margin:-6px 2px 12px">${note}</p>`:''}${options.map(([v,l,sub])=>`<button type="button" class="option ${String(v)===String(value)?'on':''}" data-action="choice" data-id="${esc(v)}"><span class="grow"><strong>${l}</strong>${sub?`<small>${sub}</small>`:''}</span><span class="radio"></span></button>`).join('')}`);
}
/* 日期选择：单日或起止范围，替代系统日期框 */
let cal=null;
function datePicker({title='选择日期',value,end=null,onPick,quick=true,onCancel=null}){
  cal={title,start:value,end,editing:'start',month:value.slice(0,7),onPick,quick,isRange:end!==null};
  sheetCtx={onDismiss:onCancel};renderCal();
}
function renderCal(){
  const c=cal,[y,m]=c.month.split('-').map(Number),first=`${c.month}-01`,lead=dowOf(first)-1,days=new Date(y,m,0).getDate();
  const cells=[];for(let i=0;i<42;i++){const d=M.addDays(first,i-lead);cells.push(d);}
  const trimmed=cells.slice(0,Math.ceil((lead+days)/7)*7);
  const hol=d=>state.events.find(e=>e.kind==='holiday'&&e.start<=d&&e.end>=d)?.name||'';
  const grid=trimmed.map(d=>{const out=d.slice(0,7)!==c.month,sel=d===c.start||(c.isRange&&d===c.end),inR=c.isRange&&d>c.start&&d<c.end;return `<button type="button" class="cal-day ${out?'out':''} ${d===TODAY?'today':''} ${sel?'sel':''} ${inR?'in-range':''}" data-action="cal-day" data-id="${d}" aria-label="${dateLabel(d)}">${Number(d.slice(8))}${hol(d)&&!out?`<small>${hol(d).slice(0,3)}</small>`:''}</button>`;}).join('');
  const tabs=c.isRange?`<div class="range-tabs"><button type="button" class="${c.editing==='start'?'active':''}" data-action="cal-edit" data-id="start"><small>开始</small><b>${dateLabel(c.start)}</b></button><button type="button" class="${c.editing==='end'?'active':''}" data-action="cal-edit" data-id="end"><small>结束</small><b>${dateLabel(c.end)}</b></button></div>`:'';
  const q=c.quick&&!c.isRange?`<div class="cal-quick">${[['今天',TODAY],['明天',M.addDays(TODAY,1)],['下周一',M.addDays(TODAY,8-dowOf(TODAY))],['开学日',state.startDate]].map(([l,d])=>btn(l,'cal-day',d,'chip'+(d===c.start?' on':''))).join('')}</div>`:'<div class="spacer"></div>';
  const html=`${tabs}<div class="cal-head">${ib('上个月','cal-month','-1','back')}<b>${y}年${m}月</b>${ib('下个月','cal-month','1','fwd')}</div><div class="cal-grid">${'一二三四五六日'.split('').map(d=>`<span class="dow">${d}</span>`).join('')}${grid}</div>${q}${btn(c.isRange?`确定 · ${rangeLabel(c.start,c.end)}`:`确定 · ${dateLabel(c.start)} 周${dayName(dowOf(c.start))}`,'cal-ok','','btn full')}`;
  if($('#sheet').open&&$('#sheet-title').textContent===c.title)$('#sheet-body').innerHTML=html;else openSheet(c.title,html);
}
/* 时间滚轮 */
let wheel=null;
function timePicker(title,value,onPick){
  const [h,m]=value.split(':').map(Number);wheel={h,m:Math.round(m/5)*5%60,onPick};sheetCtx={};
  const col=(n,step,cur,k)=>`<div class="wheel" data-wheel="${k}"><div class="wheel-pad"></div>${Array.from({length:n},(_,i)=>i*step).map(v=>`<button type="button" class="${v===cur?'on':''}" data-action="wheel" data-id="${k}:${v}">${String(v).padStart(2,'0')}</button>`).join('')}<div class="wheel-pad"></div></div>`;
  openSheet(title,`<div class="wheels">${col(24,1,wheel.h,'h')}<b>:</b>${col(12,5,wheel.m,'m')}</div>${btn('确定','wheel-ok','','btn full')}`);
  requestAnimationFrame(()=>document.querySelectorAll('.wheel').forEach(w=>{const on=w.querySelector('.on');if(on)w.scrollTop=on.offsetTop-80;let t;w.addEventListener('scroll',()=>{clearTimeout(t);t=setTimeout(()=>{const i=Math.round(w.scrollTop/40),b=w.querySelectorAll('button')[i];if(b){const [k,v]=b.dataset.id.split(':');wheel[k]=Number(v);w.querySelectorAll('button').forEach(x=>x.classList.toggle('on',x===b));}},80);});}));
}

/* ---------- 页面框架 ---------- */
const pageTitles={detail:'课程详情',edit:'编辑课程',activity:'活动',reminders:'上课提醒',appearance:'显示与外观',colors:'课程颜色',arrangement:'课程安排',calendar:'校历',upcoming:'停课与调课',sync:'同步',changes:'变化中心',storage:'数据与存储',snapshots:'本地快照',import:'教务导入',account:'教务账号',map:'校园地图',plugins:'插件市场',about:'隐私与关于',widgets:'桌面小部件',day:'当日课表'};
function render(){
  if(!['today','week','mine',...Object.keys(pageTitles)].includes(page))page='today';
  if(page==='edit'&&!draft)page='today';if(page==='activity'&&!activityDraft)page='today';
  const primary=['today','week','mine'].includes(page),solid=!['today','week','day','detail','widgets','map'].includes(page);
  $('#app').classList.toggle('solid-page',solid||page==='mine');$('#app').classList.toggle('detail-page',page==='detail');$('#dock').hidden=!primary;
  $('#dock').innerHTML=[['today','今日'],['week','周课表'],['mine','我的']].map(([id,title])=>btn(`${icon(id)}<span>${title}</span>`,'nav',id,page===id?'active':'')).join('');
  const directory=[['today','今日','today'],['week','周课表','week'],['mine','我的','mine'],['detail-demo','课程详情','info'],['edit-demo','编辑课程','edit'],['activity-demo','编辑活动','activity'],['create','新建入口','plus'],['arrangement','课程安排','school'],['calendar','校历','calendar'],['reminders','上课提醒','bell'],['appearance','显示与外观','colors'],['colors','课程颜色','colors'],['changes','变化中心','changes'],['storage','数据与存储','storage'],['import','教务导入','download'],['widgets','小部件','widget']];
  $('#page-directory').innerHTML=directory.map(([id,title,i])=>btn(`${icon(i)}${title}`,'directory',id,`directory-link ${page===id||(id==='detail-demo'&&page==='detail')||(id==='edit-demo'&&page==='edit')||(id==='activity-demo'&&page==='activity')?'active':''}`)).join('');
  const header=$('#header');header.hidden=page==='mine';
  if(page==='today'||page==='day')header.innerHTML=`<div class="topbar glass">${page==='day'?ib('返回','back','','back'):date===TODAY?`<small style="padding-left:10px;width:64px">2026年<br>10月</small>`:btn('回到今天','today','','link')}<button type="button" class="date-title" data-action="date">第${M.weekFor(state,date)}周 · 周${dayName(dowOf(date))}<small>${esc(M.holiday(state,date)||dateLabel(date))}</small></button>${ib(showCancelled?'隐藏停课':'显示停课','cancelled','','eye')}${ib('新建','create','','plus')}</div>`;
  else if(page==='week')header.innerHTML=`<div class="topbar glass">${ib('上一周','week-step','-1','back')}<button type="button" class="date-title" data-action="weeks">第 ${week} 周 <small>${esc(state.semester)}</small></button>${ib('下一周','week-step','1','fwd')}${ib('新建','create','','plus')}</div>`;
  else{
    const actions={detail:ib('编辑课程','edit-course',detailId,'edit','icon-btn tonal'),calendar:ib('添加活动','new-activity','','plus','icon-btn tonal'),edit:'',activity:''};
    const title=page==='edit'?(draft?.conflictOf?'改冲突课程':draft?.isNew?'添加课程':'编辑课程'):page==='activity'?(activityDraft?.isNew?'添加活动':'编辑活动'):pageTitles[page];
    header.innerHTML=`<div class="topbar glass">${ib('返回','back','','back')}<h1>${title}</h1>${actions[page]??'<span class="topbar-spacer"></span>'}</div>`;
  }
  const content=$('#content');content.className=page==='week'?'week-content':page==='map'?'map-content':'';
  const views={today:todayView,day:todayView,week:weekView,mine:mineView,detail:detailView,edit:editView,activity:activityView,arrangement:arrangementView,calendar:calendarView,upcoming:upcomingView,reminders:remindersView,appearance:appearanceView,colors:colorsView,sync:syncView,changes:changesView,storage:storageView,snapshots:snapshotsView,import:importView,account:accountView,map:mapView,plugins:pluginsView,about:aboutView,widgets:widgetsView};
  content.innerHTML=views[page]();
  const bars={edit:()=>`<div class="action-bar">${btn('取消','back','','btn quiet')}${btn(icon('check')+(draft.isNew?'添加课程':'保存修改'),'save-course','','btn')}</div>`,activity:()=>`<div class="action-bar">${btn('取消','back','','btn quiet')}${btn(icon('check')+(activityDraft.isNew?'添加活动':'保存修改'),'save-activity','','btn')}</div>`};
  $('#action-bar').innerHTML=bars[page]?.()||'';content.classList.toggle('has-bar',!!bars[page]);
  appearance();
  if(primary){state.prefs.last=page;save();}
}

/* ---------- 今日 ---------- */
function courseRow(c,widget=false){
  const body=`<span class="time">${M.PERIODS[c.start-1][0]}<small>${c.start}–${c.end}节</small></span><span class="course-copy"><strong>${esc(c.name)}</strong><p>${esc(c.room)} · ${esc(c.teacher)}</p></span>${c.status==='cancelled'?badge('停课','plain'):c.status==='makeup'?badge('补课','warm'):c.status==='moveIn'?badge('调课','warm'):''}`;
  if(widget)return `<button type="button" class="course-row ${c.status==='cancelled'?'cancelled':''}" style="--course:${c.color}" data-action="detail" data-id="${esc(c.id)}">${body}</button>`;
  return `<div class="swipe-course ${selected===c.id?'revealed':''}" data-course-swipe="${esc(c.id)}" style="--course:${c.color}"><div class="course-actions" aria-label="${esc(c.name)}操作">${btn(icon('info')+'详情','detail',c.id,'')}${btn(icon('bell')+'提醒','course-reminder',c.id,'')}${btn(icon('nav')+'导航','course-map',c.id,'')}</div><button type="button" class="course-row ${c.status==='cancelled'?'cancelled':''}" data-action="course-select" data-id="${esc(c.id)}">${body}</button></div>`;
}
function sessionTime(s){return s.mode==='period'?`${M.PERIODS[s.start-1][0]}–${M.PERIODS[s.end-1][1]}`:s.allDay?'全天':`${s.from}–${s.to}`;}
function sessionSummary(s){return s.mode==='period'?`每周${dayName(s.day)} · 第${s.start}–${s.end}节 · ${weeksLabel(s.weeks)}`:`${dateLabel(s.date)} 周${dayName(dowOf(s.date))} · ${s.allDay?'全天':`${s.from}–${s.to}`}`;}
function activityRow({activity:a,session:s}){return `<button type="button" class="course-row activity" style="--course:${a.color}" data-action="open-activity" data-id="${a.id}"><span class="time">${s.mode==='period'?M.PERIODS[s.start-1][0]:s.allDay?'全天':s.from}<small>${s.mode==='period'?`${s.start}–${s.end}节`:'活动'}</small></span><span class="course-copy"><strong>${esc(a.name)}</strong><p>${esc(s.location||'未填写地点')}${a.note?' · '+esc(a.note):''}</p></span>${badge('活动')}</button>`;}
function todayView(){
  const list=M.occurrences(state,date,{cancelled:showCancelled}),active=list.filter(c=>c.status!=='cancelled'),focus=active.find(c=>c.end>=3)||active[0],holiday=M.holiday(state,date),acts=M.activitySessions(state,date);
  const groups=[['上午',c=>c.start<=4],['下午',c=>c.start>=5&&c.start<=10],['晚上',c=>c.start>=11]];
  let schedule='';for(const [label,test] of groups){const rows=list.filter(test),ar=acts.filter(x=>x.session.mode==='period'&&test(x.session));if(!rows.length&&!ar.length)continue;schedule+=`<div class="time-divider"><span>${label}</span></div>${rows.map(c=>courseRow(c)).join('')}${ar.map(activityRow).join('')}`;}
  const dayActs=acts.filter(x=>x.session.mode==='date');
  if(dayActs.length)schedule+=`<div class="time-divider"><span>活动</span></div>${dayActs.map(activityRow).join('')}`;
  const focusCard=focus?`<div class="focus-card" style="--course:${focus.color}"><div class="split"><span class="muted">${date===TODAY?'接下来':'课程预览'}</span>${badge(focus.status==='makeup'?'补课':'第'+focus.start+'–'+focus.end+'节')}</div><div class="focus-time">${M.PERIODS[focus.start-1][0]} <small>– ${M.PERIODS[focus.end-1][1]}</small></div><h2>${esc(focus.name)}</h2><p class="muted">${esc(focus.room)} · ${esc(focus.teacher)}</p><div class="progress"><span></span></div></div>`:`<div class="focus-card"><p class="muted">${esc(holiday||'今天没有课')}</p><h2>${holiday?'假期愉快，好好休息':'安排点自己的事吧'}</h2></div>`;
  return `<div class="stack today-stack">${focusCard}<div class="timeline"><span>08:20</span><span>12:20</span><span>16:30</span><span>20:40</span></div><div class="section-head"><h2>今日课表 ${holiday?badge(holiday,'warm'):''}</h2>${btn(icon('plus')+'新建','create','','link')}</div>${schedule||`<div class="card glassy">${empty('今天没有需要上课的安排')}</div>`}<div class="day-nav">${btn(icon('back')+'前一天','day-step','-1','btn')}${btn('后一天'+icon('fwd'),'day-step','1','btn')}</div></div>`;
}

/* ---------- 周课表 ---------- */
function weekView(){
  const start=M.addDays(state.startDate,(week-1)*7),dates=Array.from({length:7},(_,i)=>M.addDays(start,i)),lists=dates.map(d=>M.occurrences(state,d)),acts=dates.map(d=>M.activitySessions(state,d));
  const emptyWeekend=!lists[5].length&&!lists[6].length&&!acts[5].length&&!acts[6].length;
  const n=state.prefs.weekend==='hide'&&emptyWeekend?5:7,cols=state.prefs.weekend==='fold'&&emptyWeekend?'30px repeat(5,minmax(0,1fr)) repeat(2,minmax(0,.52fr))':`30px repeat(${n},minmax(0,1fr))`;
  const anyLunch=lists.some(l=>l.some(c=>c.start<=5&&c.end>=5||c.start===6));
  let html=`<div class="week-head" style="grid-template-columns:${cols}">${btn(icon('changes'),'nav','changes','',`aria-label="变化中心"`)}${dates.slice(0,n).map((d,i)=>`<button type="button" class="${d===TODAY?'today':''}" data-action="day-detail" data-id="${d}">周${dayName(i+1)}<span>${d.slice(8)==='01'?Number(d.slice(5,7))+'.1':Number(d.slice(8))}</span></button>`).join('')}</div><div class="week-grid" style="grid-template-columns:${cols};grid-template-rows:repeat(4,61px) ${lunch||anyLunch?'auto':'27px'} repeat(9,61px)">`;
  const rowOf=p=>p<=4?p:p+1;
  for(let p=1;p<=13;p++){html+=`<div class="period-label" style="grid-column:1;grid-row:${rowOf(p)}"><b>${p}</b>${M.PERIODS[p-1][0]}<br>${M.PERIODS[p-1][1]}</div>`;for(let d=1;d<=n;d++)html+=`<div class="week-cell" style="grid-column:${d+1};grid-row:${rowOf(p)}"></div>`;}
  html+=`<button type="button" class="lunch" style="grid-row:5" data-action="lunch">${lunch?'12:00–14:00 午间休息 · 点击收起':'午间无课 · 点击展开'}</button>`;
  const block=(d,s,e,inner,cls,style,action,id)=>`<button type="button" class="week-course ${cls}" style="${style};grid-column:${d+2};grid-row:${rowOf(s)}/${rowOf(e)+1}" data-action="${action}" data-id="${id}">${inner}</button>`;
  lists.slice(0,n).forEach((list,d)=>list.forEach(c=>{html+=block(d,c.start,c.end,`<strong>${esc(c.name)}</strong><small>${esc(c.room)}</small>${c.status!=='regular'?'<small>补课</small>':''}`,'',`--course:${c.color}`,'detail',c.id);}));
  acts.slice(0,n).forEach((list,d)=>list.filter(x=>x.session.mode==='period').forEach(({activity:a,session:s})=>{html+=block(d,s.start,s.end,`<strong>${esc(a.name)}</strong><small>${esc(s.location)}</small>`,'activity',`--course:${a.color}`,'open-activity',a.id);}));
  const dayActs=acts.flat().filter(x=>x.session.mode==='date'),events=state.events.filter(e=>e.added&&e.start<=dates[6]&&e.end>=start);
  const extra=dayActs.map(activityRow).join('')+events.map(e=>`<button type="button" class="course-row activity" style="--course:${e.kind==='holiday'?'#c08a2d':'#7a6bc6'}" data-action="event-edit" data-id="${e.id}"><span class="time">${dateLabel(e.start)}<small>${e.kind==='holiday'?'假期':'校历'}</small></span><span class="course-copy"><strong>${esc(e.name)}</strong><p>${esc(e.note)}</p></span></button>`).join('');
  return html+'</div>'+(extra?`<div class="week-events">${extra}</div>`:'')+'<p class="week-note">点课程看详情 · 点日期看当天</p>';
}

/* ---------- 我的 ---------- */
function mineView(){
  const p=state.prefs,cw=M.weekFor(state,TODAY),ups=state.exceptions.filter(e=>e.date>=TODAY).length,acts=(state.activities||[]).length;
  const fontNote={auto:'按屏幕宽度自动铺满课表',default:'系统默认字号',custom:`${p.font}%`}[p.fontMode];
  return `<div class="stack" style="padding-top:8px">
  <div class="page-hero"><h1>我的</h1></div>
  <section class="mine-hero"><div class="top"><span class="avatar">泉</span><div style="flex:1;min-width:0"><h2>${esc(state.semester.split(' · ')[0])}</h2><small>${esc(state.semester.split(' · ')[1]||'')} · 开学 ${state.startDate.slice(5).replace('-','/')}</small></div>${btn('课程安排','nav','arrangement','btn tonal sm')}</div>
    <div class="week-progress"><div class="split"><span>本学期进度</span><b>第 ${cw} 周 / 共 ${state.totalWeeks} 周</b></div><div class="bar"><span style="width:${cw/state.totalWeeks*100}%"></span></div></div>
    <div class="hero-stats"><button type="button" class="hero-stat" data-action="nav" data-id="week"><b>${state.courses.length}</b><small>门课程</small></button><button type="button" class="hero-stat" data-action="nav" data-id="arrangement"><b>${acts}</b><small>项活动</small></button><button type="button" class="hero-stat ${ups?'warm':''}" data-action="nav" data-id="upcoming"><b>${ups}</b><small>停课 / 调课</small></button></div>
  </section>
  ${card(head('学期')+row({title:'课程安排',sub:'教务账号、学期、开学日期与校历',name:'school',action:'nav',id:'arrangement',value:esc(state.semester.split(' · ')[1]||'')})+row({title:'校园地图',sub:'本地地图、校内路线和地点编辑',name:'map',action:'nav',id:'map'}),'flush')}
  ${card(head('提醒')+row({title:'提醒设置',sub:'开关、时间、显示方式与单课提醒',name:'bell',action:'nav',id:'reminders',value:p.reminders?`提前 ${p.minutes} 分钟`:'已关闭'}),'flush')}
  ${card(head('课表显示')+row({title:'周末列显示',sub:'周六、周日无课时的显示方式',name:'week',action:'choose-pref',id:'weekend',value:{all:'始终显示',fold:'无课时收窄',hide:'无课时隐藏'}[p.weekend]}),'flush')}
  ${card(head('个性化')+row({title:'首页视图',sub:'启动时先打开的页面',name:'home',action:'choose-pref',id:'home',value:{today:'今日',week:'周课表',last:'记住上次'}[p.home]})+row({title:'显示与外观',sub:'主题色、深色模式、课程颜色、背景与玻璃',name:'colors',action:'nav',id:'appearance',value:{soda:'海盐汽水',citrus:'青柠晴空'}[p.palette]}),'flush')}
  ${card(head('字体大小',`<small>${fontNote}</small>`)+seg([['auto','自动铺满'],['default','默认'],['custom','自定义']],'font-mode',p.fontMode)+`<div class="font-sample"><span>课程示例</span><b>泉师 · 高等数学</b><small>08:20 · 理工楼 A201</small></div>`+(p.fontMode==='custom'?range('字号','font',75,160):''))}
  ${card(head('扩展工具')+row({title:'插件市场',sub:'可选校园工具入口，当前尚未开放',name:'plugin',action:'nav',id:'plugins'}),'flush')}
  ${card(head('数据')+row({title:'数据与存储',sub:'快照、导出文件与可清理缓存',name:'storage',action:'nav',id:'storage'})+row({title:'检查更新',sub:'检查并安装新版本',name:'update',action:'update',value:'v0.3.10'})+row({title:'隐私与关于',sub:'本地优先与版本信息',name:'info',action:'nav',id:'about'}),'flush')}
  <p class="mine-foot">HTML 改造预览 · 全部课程均为合成示例</p></div>`;
}
/* ---------- 课程详情 ---------- */
function detailView(){
  const c=state.courses.find(c=>c.id===detailId);if(!c)return card(empty('这门课程已删除','info'));
  const cw=M.weekFor(state,TODAY),left=c.weeks.filter(w=>w>=cw).length;
  const fact=(k,v)=>`<div class="fact ${v?'':'missing'}"><small>${k}</small><b>${esc(v||'未获取')}</b></div>`;
  return `<div class="stack" style="--course:${c.color}">
  <section class="detail-hero"><div class="kind"><span class="color-dot" style="--sw:${c.color}"></span>${esc(c.nature||'课程')}${c.credit?` · ${esc(c.credit)} 学分`:''}</div><h1>${esc(c.name)}</h1>
    <div class="when"><b>周${dayName(c.day)} ${M.PERIODS[c.start-1][0]}</b><span>– ${M.PERIODS[c.end-1][1]} · 第 ${c.start}–${c.end} 节</span></div>
    <div class="meta"><span class="meta-pill">${icon('pin')}${esc(c.room||'未填写教室')}</span><span class="meta-pill">${icon('user')}${esc(c.teacher||'未填写教师')}</span></div></section>
  <div class="quick-actions"><button type="button" class="quick" data-action="course-reminder" data-id="${c.id}"><span class="q-icon">${icon('bell')}</span>提醒设置<small>${esc(reminderSummary(c.id))}</small></button><button type="button" class="quick" data-action="course-map" data-id="${c.id}"><span class="q-icon">${icon('nav')}</span>校内导航<small>${esc((c.room||'').split(' ')[0]||'选择地点')}</small></button><button type="button" class="quick" data-action="edit-course" data-id="${c.id}"><span class="q-icon">${icon('edit')}</span>编辑课程<small>时间、周次、颜色</small></button></div>
  ${card(head('上课周次',`<small>本周起还有 ${left} 次</small>`,'calendar')+`<div class="hint">${weeksLabel(c.weeks)} · 共 ${c.weeks.length} 周</div><div class="week-strip">${Array.from({length:state.totalWeeks},(_,i)=>`<i class="${c.weeks.includes(i+1)?'on':''} ${i+1===cw?'now':''}" title="第${i+1}周"></i>`).join('')}</div><div class="week-strip-legend"><span>第 1 周</span><span>本周 · 第 ${cw} 周</span><span>${state.totalWeeks}</span></div>`)}
  ${card(head('课程信息','<small>来自教务课程表</small>','info')+`<div class="facts">${fact('学分',c.credit?String(c.credit):'')}${fact('课程性质',c.nature)}${fact('选课属性',c.selection)}${fact('考核方式',c.assessment)}</div>`)}
  </div>`;
}
/* ---------- 编辑课程 ---------- */
const PLACES=['理工楼 A201','理工楼 A305','文科楼 B201','文科楼 B302','文科楼 B203','计算机楼 203','计算机楼 205','计算机楼 301','美术楼 202','图书馆一楼','学生活动中心 302','田径场','体育馆'];
function newCourseDraft(){return {isNew:true,id:null,name:'',teacher:'',room:'',linked:false,day:dowOf(date),start:1,end:2,weeks:M.range(1,18),color:state.prefs.presets[state.courses.length%Math.max(1,state.prefs.presets.length)]||M.PALETTE[0],credit:'',nature:'',selection:'',assessment:'',note:''};}
function startEdit(id){const c=state.courses.find(c=>c.id===id);draft=c?{...structuredClone(c),isNew:false,linked:PLACES.includes(c.room)}:newCourseDraft();draftPending=false;nav('edit');}
function periodPicker(sel,day,ignoreId,action){
  const taken={};state.courses.filter(c=>c.day===day&&c.id!==ignoreId).forEach(c=>{for(let p=c.start;p<=c.end;p++)taken[p]=c.color;});
  const cell=p=>{const edge=p===sel.start||p===sel.end,inR=p>sel.start&&p<sel.end;return `<button type="button" class="period-cell ${edge?'edge':''} ${inR?'in':''} ${taken[p]?'taken':''}" style="${taken[p]?`--taken:${taken[p]}`:''}" data-action="${action}" data-id="${p}" aria-label="第${p}节 ${M.PERIODS[p-1][0]}">${p}<small>${M.PERIODS[p-1][0]}</small></button>`;};
  const band=(label,ps,cls='')=>`<div class="period-band ${cls}"><b>${label}</b><div class="period-cells">${ps.map(cell).join('')}</div></div>`;
  return `<div class="period-picker">${band('上午',[1,2,3,4])}${band('下午',[5,6,7,8])}${band('',[9,10])}${band('晚上',[11,12,13],'evening')}</div>`;
}
function editView(){
  const d=draft,conf=M.conflicts(state,{...d,id:d.id||'__new'}),presets=state.prefs.presets;
  return `<div class="stack" style="--course:${d.color}">
  ${d.conflictOf?`<div class="banner warm">${icon('alert')}<span>正在修改与「<b>${esc(d.conflictOf)}</b>」冲突的课程。保存后回到原课程继续保存。</span></div>`:''}
  <div class="editor-preview" id="course-preview">${previewInner()}</div>
  ${card(`<div class="step-title"><i>1</i>基本信息</div>${field('课程名','name',d.name,{extra:'maxlength="80" data-draft="name" autocomplete="off"',placeholder:'例如：高等数学'})}<div class="field"><span>地点</span><div class="input-wrap"><input class="input" value="${esc(d.room)}" data-draft="room" maxlength="160" placeholder="输入教室，或在地图上选择" autocomplete="off" aria-label="地点">${ib('在地图上选择地点','pick-map','','map')}</div><div id="room-suggest">${roomSuggest()}</div></div>${field('教师','teacher',d.teacher,{extra:'maxlength="40" data-draft="teacher" autocomplete="off"',placeholder:'选填'})}`)}
  ${card(`<div class="step-title"><i>2</i>上课时间<small>${draftPending?'再点一次选结束节次':`周${dayName(d.day)} · ${timeOf(d)}`}</small></div><div class="day-chips">${Array.from({length:7},(_,i)=>btn('周'+dayName(i+1),'draft-day',i+1,'chip'+(d.day===i+1?' on':''))).join('')}</div><div class="spacer"></div>${periodPicker(d,d.day,d.id,'draft-period')}<p class="hint" style="margin-top:10px">先点开始节次，再点结束节次；色条表示这天已有的课。</p>${conf.length?`<div class="spacer"></div><div class="banner warm">${icon('alert')}<span>与 <b>${conf.map(c=>esc(c.name)).join('、')}</b> 时间重叠，需要先处理冲突才能保存。</span></div>`:''}`)}
  ${card(`<div class="step-title"><i>3</i>上课周次<small>${d.weeks.length} 周</small></div>${seg([['all',d.weeks.length===state.totalWeeks?'取消全选':'全选'],['odd','单周'],['even','双周']],'draft-weeks','')}<div class="spacer"></div><div class="week-grid-picker">${Array.from({length:state.totalWeeks},(_,i)=>`<button type="button" class="${d.weeks.includes(i+1)?'on':''} ${i+1===M.weekFor(state,TODAY)?'now':''}" data-action="draft-week" data-id="${i+1}" aria-pressed="${d.weeks.includes(i+1)}">${i+1}</button>`).join('')}</div><p class="hint" style="margin-top:10px">${weeksLabel(d.weeks)} · 描边为本周</p>`)}
  ${card(`<div class="step-title"><i>4</i>颜色<small>${btn('管理调色盘','nav','appearance','link')}</small></div>${presets.length?`<div class="swatches">${presets.map(c=>`<button type="button" class="swatch-btn ${c===d.color?'on':''}" style="--sw:${c}" data-action="draft-color" data-id="${c}" aria-label="颜色 ${c}"></button>`).join('')}</div>`:`<p class="hint">暂无预选颜色，请先到“显示与外观”管理调色盘。</p>`}`)}
  <p id="course-error" class="error center" role="alert"></p>
  ${d.isNew?'':card(row({title:d.conflictOf?'删除这门冲突课程':'删除课程',sub:'从当前学期课表移除全部相关课次',name:'trash',tone:'danger',action:'delete-course',id:d.id,cls:'danger',trail:''}),'flush')}
  </div>`;
}
function previewInner(){const d=draft;return `<strong>${esc(d.name||'未命名课程')}</strong>周${dayName(d.day)} · ${timeOf(d)} · ${esc(d.room||'未填写地点')}`;}
function roomSuggest(){
  const d=draft,q=d.room.trim();
  if(d.linked)return `<div class="linked">${icon('check')}已关联校园地点：${esc(d.room)} ${btn('解除','unlink-room','','link')}</div>`;
  const hits=q?PLACES.filter(p=>p.includes(q)&&p!==q).slice(0,4):[];
  return hits.length?`<div class="suggest">${hits.map(p=>`<button type="button" data-action="pick-room" data-id="${esc(p)}">${icon('pin')}${esc(p)}</button>`).join('')}</div>`:'';
}

/* ---------- 编辑活动 ---------- */
function newSession(base){return base?{...structuredClone(base),id:'s'+Date.now()}:{id:'s'+Date.now(),mode:'period',day:dowOf(date),start:11,end:12,weeks:M.range(1,18),date,allDay:false,from:'18:30',to:'20:00',location:''};}
function startActivity(id){const a=(state.activities||[]).find(a=>a.id===id);activityDraft=a?{...structuredClone(a),isNew:false}:{isNew:true,id:'a'+Date.now(),name:'',note:'',color:state.prefs.presets[3]||M.PALETTE[3],added:true,sessions:[newSession()]};openSession=activityDraft.isNew?activityDraft.sessions[0].id:null;nav('activity');}
function sessionCard(s,i){
  const open=openSession===s.id,a=activityDraft,conf=a.added!==false?M.sessionConflicts(state,s):[];
  const head=`<button type="button" class="session-head" data-action="toggle-session" data-id="${s.id}" aria-expanded="${open}"><span class="session-no">${i+1}</span><span class="row-copy"><strong>${sessionSummary(s)}</strong><small>${esc(s.location||'未填写地点')}${conf.length?` · <span style="color:var(--warm-ink)">与 ${conf.length} 门课重叠</span>`:''}</small></span>${icon(open?'close':'edit','icon chev')}</button>`;
  if(!open)return `<div class="session">${head}</div>`;
  const body=s.mode==='period'
    ?`<div><div class="field-label" style="margin-bottom:8px">星期</div><div class="day-chips">${Array.from({length:7},(_,k)=>btn('周'+dayName(k+1),'s-day',`${s.id}:${k+1}`,'chip'+(s.day===k+1?' on':''))).join('')}</div></div>
      <div><div class="field-label" style="margin-bottom:8px">节次<small>${timeOf(s)}</small></div>${periodPicker(s,s.day,null,'s-period" data-sid="'+s.id)}</div>
      <div><div class="field-label" style="margin-bottom:8px">周次<small>${weeksLabel(s.weeks)}</small></div>${seg([['all',s.weeks.length===state.totalWeeks?'取消全选':'全选'],['odd','单周'],['even','双周']],'s-weeks-'+s.id,'')}<div class="spacer"></div><div class="week-grid-picker">${Array.from({length:state.totalWeeks},(_,k)=>`<button type="button" class="${s.weeks.includes(k+1)?'on':''}" data-action="s-week" data-id="${s.id}:${k+1}">${k+1}</button>`).join('')}</div></div>`
    :`<div class="field"><span>日期</span><button type="button" class="picker-btn" data-action="s-date" data-id="${s.id}">${icon('calendar')}<span>${dateLabel(s.date)} 周${dayName(dowOf(s.date))}</span><small>第 ${M.weekFor(state,s.date)} 周</small></button></div>
      <label class="row plain" style="padding:4px 2px;min-height:44px"><span class="row-copy"><strong>全天</strong></span><input class="switch" type="checkbox" data-sall="${s.id}" ${s.allDay?'checked':''} aria-label="全天"></label>
      ${s.allDay?'':`<div class="form-grid"><div class="field"><span>开始时间</span><button type="button" class="picker-btn" data-action="s-time" data-id="${s.id}:from">${icon('clock')}<span>${s.from}</span></button></div><div class="field"><span>结束时间</span><button type="button" class="picker-btn" data-action="s-time" data-id="${s.id}:to">${icon('clock')}<span>${s.to}</span></button></div></div>`}`;
  return `<div class="session open">${head}<div class="session-body"><div class="mode-tabs"><button type="button" class="${s.mode==='period'?'active':''}" data-action="s-mode" data-id="${s.id}:period">${icon('week')}<span><b>按课程时间</b><small>每周固定节次</small></span></button><button type="button" class="${s.mode==='date'?'active':''}" data-action="s-mode" data-id="${s.id}:date">${icon('calendar')}<span><b>按日期</b><small>指定某一天</small></span></button></div>${body}
    <div class="field"><span>地点</span><div class="input-wrap"><input class="input" value="${esc(s.location)}" data-sloc="${s.id}" maxlength="160" placeholder="选填，例如图书馆一楼" aria-label="地点">${ib('在地图上选择地点','pick-map','','map')}</div></div>
    ${conf.length?`<div class="banner warm">${icon('alert')}<span>保存后，与 <b>${conf.map(c=>esc(c.name)).join('、')}</b> 重叠的课次会暂时隐藏；删除活动即可恢复。</span></div>`:''}
    ${a.sessions.length>1?`<div>${btn(icon('trash')+`删除第 ${i+1} 场`,'s-remove',s.id,'btn danger sm')}</div>`:''}</div></div>`;
}
function activityView(){
  const a=activityDraft;
  return `<div class="stack" style="--course:${a.color}">
  <div class="editor-preview"><strong>${esc(a.name||'未命名活动')}</strong>${a.sessions.length} 场 · ${esc(sessionSummary(a.sessions[0]))}</div>
  ${card(`<div class="step-title"><i>1</i>活动内容</div>${field('活动名称','aname',a.name,{extra:'maxlength="80" data-adraft="name" autocomplete="off"',placeholder:'例如：社团例会'})}<label class="field"><span>活动备注</span><textarea data-adraft="note" maxlength="240" placeholder="选填">${esc(a.note)}</textarea></label><div class="field"><span>颜色</span><div class="swatches">${state.prefs.presets.map(c=>`<button type="button" class="swatch-btn ${c===a.color?'on':''}" style="--sw:${c}" data-action="a-color" data-id="${c}" aria-label="颜色 ${c}"></button>`).join('')}</div></div>`)}
  <div class="step-title" style="padding:6px 6px 0"><i>2</i>场次<small>点开一场修改时间与地点</small></div>
  ${a.sessions.map(sessionCard).join('')}
  ${btn(icon('plus')+'添加场次','s-add','','add-session')}
  ${a.isNew?'':card(row({title:'删除活动',sub:'删除后会恢复被活动覆盖的课程',name:'trash',tone:'danger',action:'delete-activity',id:a.id,cls:'danger',trail:''}),'flush')}
  <p id="activity-error" class="error center" role="alert"></p></div>`;
}
/* ---------- 课程安排 ---------- */
function arrangementView(){
  const cw=M.weekFor(state,TODAY),next=state.events.filter(e=>e.end>=TODAY).sort((a,b)=>a.start.localeCompare(b.start))[0];
  const db=(d,tone='')=>`<span class="date-block ${tone}"><small>${Number(d.slice(5,7))}月</small><b>${Number(d.slice(8))}</b></span>`;
  const joined=state.events.filter(e=>e.kind==='holiday'&&e.added),pending=state.events.filter(e=>!e.added&&e.end>=TODAY).sort((a,b)=>a.start.localeCompare(b.start));
  const evRow=e=>`<div class="tl-item ${e.added?'joined':''}" data-event="${e.id}"><span class="swipe-hint">${e.added?'移出课表':'加入课表'}</span><button type="button" class="list-item" data-action="event-edit" data-id="${e.id}">${db(e.start,e.kind==='holiday'?'warm':'accent')}<span class="row-copy"><strong>${esc(e.name)}</strong><small>${rangeLabel(e.start,e.end)}${makeupText(e)?' · '+makeupText(e):''}</small></span>${e.added?badge('已加入课表','ok'):badge('待加入','plain')}</button></div>`;
  return `<div class="stack">
  <section class="card term-card"><div class="term-top"><div style="flex:1"><h2>${esc(state.semester)}</h2><small>当前第 ${cw} 周 · 还有 ${state.totalWeeks-cw} 周结课</small></div>${btn('切换学期','semester-menu','','btn tonal sm')}</div>
    <div class="bar" style="margin-top:14px"><span style="width:${cw/state.totalWeeks*100}%"></span></div>
    <div class="term-facts"><button type="button" class="term-fact edit" data-action="start-date"><small>开学日期</small><b>${state.startDate.replaceAll('-','/').slice(2)}</b></button><div class="term-fact"><small>本周</small><b>第 ${cw} 周</b></div><div class="term-fact"><small>教学周</small><b>${state.totalWeeks} 周</b></div></div></section>
  ${card(`<div class="source-card" style="padding:16px 18px 12px"><span class="row-icon ok">${icon('school')}</span><span class="row-copy"><strong>教务课表</strong><small><span class="status-line"><i></i>已导入 · ${state.courses.length} 门课程</span></small></span>${btn('登录 / 导入','nav','import','btn sm')}</div>`+row({title:'停课与调课',sub:'检查教务通知，确认后加入课表',name:'pause',tone:'warm',action:'nav',id:'upcoming',value:`${state.exceptions.length} 项`})+row({title:'查看校历',sub:next?`下一项：${esc(next.name)} · ${rangeLabel(next.start,next.end)}`:'暂无后续安排',name:'calendar',action:'nav',id:'calendar'})+row({title:'重新获取校历',sub:'从学校公布的校历更新节假日',name:'sync',action:'refresh-arrangement',trail:''}),'flush')}
  ${card(head('活动安排',btn(icon('plus')+'添加','new-activity','','link'))+((state.activities||[]).map(a=>{const s=a.sessions[0];return `<button type="button" class="list-item" data-action="open-activity" data-id="${a.id}">${s.mode==='date'?db(s.date,'accent'):`<span class="date-block accent"><small>每周</small><b>${dayName(s.day)}</b></span>`}<span class="row-copy"><strong>${esc(a.name)}</strong><small>${esc(sessionSummary(s))}${a.sessions.length>1?` · 共 ${a.sessions.length} 场`:''}</small></span>${chev()}</button>`;}).join('')||empty('暂无活动安排','activity')),'flush')}
  ${card(head('节假日与校历安排')+`<p class="card-note">向左滑动加入或移出课表，点按编辑。</p>`+(joined.length?`<div class="tl-month">已加入课表</div>${joined.map(evRow).join('')}`:'')+(pending.length?`<div class="tl-month">接下来待加入</div>${pending.map(evRow).join('')}`:'')||empty('暂无接下来的停课与调课安排','calendar'),'flush')}
  </div>`;
}
/* ---------- 校历 ---------- */
function calendarView(){
  const items=state.events.filter(e=>calendarFilter==='all'||e.kind==='holiday').sort((a,b)=>a.start.localeCompare(b.start));
  let html='',month='',todayShown=false;
  for(const e of items){const m=e.start.slice(0,7);if(m!==month){month=m;html+=`<div class="tl-month">${Number(m.slice(0,4))}年${Number(m.slice(5))}月</div>`;}
    if(!todayShown&&e.end>=TODAY){todayShown=true;html+=`<div class="tl-today"><span>今天 ${TODAY.slice(5).replace('-','/')}</span></div>`;}
    html+=`<div class="tl-item ${e.added?'joined':''}" data-event="${e.id}"><span class="swipe-hint">${e.added?'移出课表':'加入课表'}</span><button type="button" class="list-item" data-action="event-edit" data-id="${e.id}"><span class="date-block ${e.kind==='holiday'?'warm':'accent'}"><small>${Number(e.start.slice(5,7))}月</small><b>${Number(e.start.slice(8))}</b></span><span class="row-copy"><strong>${esc(e.name)}</strong><small>${rangeLabel(e.start,e.end)}${makeupText(e)?' · '+esc(makeupText(e)):''}</small></span>${e.added?badge('已在课表','ok'):''}</button></div>`;}
  return `<div class="stack">${seg([['all','总时间线'],['holiday','放假与调休']],'calendar-filter',calendarFilter)}
  <div class="banner">${icon('info')}<span>点条目编辑，收起即保存。<b>向左滑动</b>加入课表，再次左滑移出，校历条目保留。</span></div>
  ${card(html||empty('当前校历没有可显示的活动安排','calendar'),'flush')}
  <p class="hint center">本地演示校历 · 未公布的放假范围会标明“预计”</p></div>`;
}
function upcomingView(){
  return `<div class="stack">${card(state.exceptions.map(e=>{const c=state.courses.find(c=>c.id===e.courseId);if(!c)return '';const cancel=e.type==='cancel'||e.type==='moveOut';return `<div class="list-item"><span class="date-block ${cancel?'':'accent'}"><small>${Number(e.date.slice(5,7))}月</small><b>${Number(e.date.slice(8))}</b></span><span class="row-copy"><strong>${esc(c.name)}</strong><small>${cancel?`原第 ${c.start}–${c.end} 节停课`:`补到第 ${e.start}–${e.end} 节 · ${esc(e.room||c.room)}`}</small></span>${badge(cancel?'停课':'补课',cancel?'plain':'warm')}</div>`;}).join('')||empty('近期没有停课或调课','check'),'flush')}
  <div class="banner">${icon('info')}<span>今日与周课表已使用调整后的安排。今日页可显示停课，小部件只显示要上的课。</span></div>${btn('查看待确认变化','nav','changes','btn tonal full')}</div>`;
}

/* ---------- 提醒 ---------- */
function remindersView(){
  const p=state.prefs,r=state.reminders,first=state.courses.find(c=>r[c.id])||state.courses[0],added=state.courses.filter(c=>r[c.id]),rest=state.courses.filter(c=>!r[c.id]);
  const test=testState==='asking'?`<div class="test-status"><span>已发送测试提醒，收到了吗？</span><div class="btn-row">${btn('没有收到','test-result','fail','btn quiet sm')}${btn('已收到','test-result','ok','btn tonal sm')}</div></div>`:testState==='fail'?`<div class="banner danger">${icon('alert')}<span>可能被系统通知设置拦截。请在系统设置中允许“泉师课表”的通知后重新测试。</span></div><div class="btn-row" style="margin-top:10px">${btn('系统通知设置','notify-settings','','btn quiet sm')}${btn('重新测试','test-reminder','','btn tonal sm')}</div>`:testState==='ok'?`<div class="banner" style="background:var(--ok);color:var(--ok-ink)">${icon('check')}<span>提醒工作正常。</span></div>`:'';
  return `<div class="stack">
  ${card(`<label class="row"><span class="row-icon">${icon('bell')}</span><span class="row-copy"><strong>上课提醒 · ${p.reminders?'已开启':'已关闭'}</strong><small>按当前实际学期的课程安排发送</small></span><input class="switch" type="checkbox" data-pref="reminders" aria-label="上课提醒" ${p.reminders?'checked':''}></label>`,'flush')}
  <div style="${p.reminders?'':'opacity:.45;pointer-events:none'}" class="stack">
  ${card(head('默认提前时间',`<small>未单独设置的课程使用</small>`)+`<div class="chips">${[5,10,15].map(v=>btn(v+' 分钟','reminder-minutes',v,'chip'+(p.minutes===v?' on':''))).join('')}${btn([5,10,15].includes(p.minutes)?'自定义':`自定义 · ${p.minutes} 分钟`,'reminder-custom','','chip'+([5,10,15].includes(p.minutes)?'':' on'))}</div>`)}
  ${card(head('显示方式','<small>点选后会发送测试提醒</small>')+`<div class="display-options"><button type="button" class="display-option ${p.display==='popup'?'active':''}" data-action="reminder-display" data-id="popup"><span class="mini-phone popup"><i></i></span><b>弹窗提醒</b></button><button type="button" class="display-option ${p.display==='notification'?'active':''}" data-action="reminder-display" data-id="notification"><span class="mini-phone bar"><i></i></span><b>仅通知栏</b></button></div><div class="spacer"></div><div class="notify-preview"><span class="app-ico">泉</span><div><b>${esc(first?.name||'示例课程')} · ${p.minutes} 分钟后上课</b><p>${first?`${M.PERIODS[first.start-1][0]} · ${esc(first.room)}${r[first.id]?.message?' · '+esc(r[first.id].message):''}`:''}</p></div></div>${test?`<div class="spacer"></div>${test}`:''}`)}
  ${card(head('已加入提醒的课程',btn(showAddReminder?'收起':icon('plus')+'添加课程','toggle-add-reminder','','link'))+(showAddReminder?`<div class="add-panel">${rest.map(c=>`<div class="list-item"><span class="color-dot" style="--sw:${c.color}"></span><span class="row-copy"><strong>${esc(c.name)}</strong><small>周${dayName(c.day)} ${M.PERIODS[c.start-1][0]}</small></span>${btn('加入提醒','reminder-add',c.id,'btn tonal sm')}</div>`).join('')||'<p class="card-note">全部课程都已加入提醒</p>'}</div>`:'')+(added.map(c=>`<button type="button" class="list-item" data-action="course-reminder" data-id="${c.id}"><span class="color-dot" style="--sw:${c.color}"></span><span class="row-copy"><strong>${esc(c.name)}</strong><small>周${dayName(c.day)} ${M.PERIODS[c.start-1][0]}${r[c.id].message?' · '+esc(r[c.id].message):''}</small></span><span class="row-value ${r[c.id].minutes!=null?'accent':''}">${r[c.id].minutes===0?'不提醒':r[c.id].minutes!=null?`${r[c.id].minutes} 分钟`:'跟随默认'}</span>${chev()}</button>`).join('')||empty('还没有课程加入提醒','bell')),'flush')}
  </div></div>`;
}
/* ---------- 显示与外观 ---------- */
function appearanceView(){
  const p=state.prefs,tier=p.glassTier,inkRow=(k,l,sub)=>row({title:l,sub:p[k]?`当前 ${p[k].toUpperCase()}`:`跟随主题 · ${sub}`,name:'',action:'ink-sheet',id:k,trail:`<span class="color-dot big" style="--sw:${p[k]||`var(${k==='ink'?'--ink':k==='inkMut'?'--mut':'--faint'})`}"></span>${chev()}`});
  return `<div class="stack">
  <div class="preview-shell" style="${p.background==='image'&&p.images[p.imageIndex]?`background-image:url('${p.images[p.imageIndex].data}');background-position:${p.positionX}% ${p.positionY}%`:p.background==='off'?'background:var(--paper)':''}"><div class="p-bar"></div><div class="p-card"><b>高等数学</b><span>08:20 · 理工楼 A201</span></div><div class="p-dock"></div></div>
  ${card(head('主题','','sun')+`<div class="palette-cards">${[['soda','海盐汽水','清透、轻快','linear-gradient(#b8e0ef,#e6f5f8 60%,#a9d9d6)','linear-gradient(115deg,#2579af,#0f7f83)'],['citrus','青柠晴空','轻松、有学生感','linear-gradient(#d7ecf3,#f6f8e4 60%,#d9e9b2)','linear-gradient(115deg,#d6ea98,#f3e29a)']].map(([v,l,s,bg,g])=>`<button type="button" class="palette-card ${p.palette===v?'active':''}" data-action="set-palette" data-id="${v}"><span class="pv" style="background:${bg}"><em></em><i style="background:${g}"></i></span><b>${l}</b><small>${s}</small></button>`).join('')}</div><div class="spacer"></div>${seg([['system','跟随系统'],['light','浅色'],['dark','深色']],'set-theme',p.theme)}`)}
  ${card(head('背景','<small>App 自有页面</small>','image')+`<div class="bg-thumbs"><button type="button" class="bg-thumb scene-thumb ${p.background==='scene'?'on':''}" data-action="set-bg" data-id="scene"><span>晨空 / 夜空</span></button><button type="button" class="bg-thumb off-thumb ${p.background==='off'?'on':''}" data-action="set-bg" data-id="off"><span>关闭背景</span></button>${p.images.slice(0,5).map((im,i)=>`<button type="button" class="bg-thumb ${p.background==='image'&&p.imageIndex===i?'on':''}" style="background-image:url('${im.data}')" data-action="image-select" data-id="${i}" aria-label="背景 ${i+1}"></button>`).join('')}<label class="bg-thumb add" aria-label="导入背景图片">${icon('plus')}<input id="background-upload" type="file" accept="image/*" hidden></label></div>`+(p.background!=='off'?`<div class="spacer"></div><div class="field-label" style="margin-bottom:8px">场景运动</div>${seg([['on','动态'],['off','静态']],'set-motion',p.motion?'on':'off')}`:'')+(p.images.length?`<div class="spacer"></div>${btn(`管理已导入图片 · ${p.images.length} 张${p.carousel&&p.images.length>1?' · 轮播中':''}`,'backgrounds','','btn quiet full')}`:''))}
  ${card(head('玻璃质感',tier==='solid'?'':btn('恢复默认','reset-glass','','link'),'layers')+seg([['full','完整'],['blur','模糊'],['solid','实色']],'glass-tier',tier)+`<p class="hint" style="margin:8px 2px 4px">${{full:'透明、模糊和高光都保留，最接近液态玻璃。',blur:'保留毛玻璃模糊，去掉高光描边，更安静。',solid:'不透明的实色表面，强光下最清楚，也最省电。'}[tier]}</p>`+(tier==='solid'?'':`<div class="sub-group"><div class="field-label">导航栏与顶栏</div>${range('不透明度','functional',20,100)}${range('模糊','blur',0,40,'px')}</div><div class="sub-group"><div class="field-label">课程卡片</div>${range('不透明度','content',30,100)}${range('模糊','cardBlur',0,30,'px')}</div>`))}
  ${card(head('文字颜色','','text')+inkRow('ink','主要文字','课程名、标题')+inkRow('inkMut','说明文字','地点、教师、副标题')+inkRow('inkFaint','辅助信息','箭头、次要标注'),'flush')}
  ${card(head('课程颜色',btn('按课程调整','nav','colors','link'),'colors')+`<p class="hint" style="margin:-4px 2px 12px">编辑课程时可以直接从这里选择，增删立即保存。</p><div class="preset-grid">${p.presets.map(c=>`<span class="preset" style="--sw:${c}"><i></i>${btn(icon('close'),'preset-remove',c,'preset-x',`aria-label="删除颜色 ${c}"`)}</span>`).join('')}${btn(icon('plus'),'preset-add','','preset add',`aria-label="添加预选颜色"`)}</div>`)}
  ${card(head('小部件透明度',btn('恢复默认','reset-widget','','link'),'widget')+`<p class="hint" style="margin:-4px 2px 6px">0% 为不透明，100% 为完全透明。</p>`+range('普通小部件','widget',0,100)+range('玻璃小部件','widgetGlass',0,100)+`<div class="spacer"></div>${btn('预览小部件','nav','widgets','btn quiet full')}`)}
  </div>`;
}
const fmtInterval=s=>[[3600,'小时'],[60,'分'],[1,'秒']].reduce((a,[u,l])=>{const n=Math.floor(s/u);s%=u;return n?a+n+' '+l+' ':a;},'').trim()||'1 秒';
function colorsView(){return `<div class="stack"><p class="hint" style="padding:0 4px">点选颜色立即保存，今日与周课表同步更新。</p>${card(state.courses.map(c=>`<div class="color-row"><span class="bar-mark" style="--sw:${c.color}"></span><span class="row-copy"><strong>${esc(c.name)}</strong><small>周${dayName(c.day)} 第 ${c.start}–${c.end} 节</small></span></div><div class="color-row" style="padding-top:0"><span style="width:6px"></span><div class="mini-swatches">${M.PALETTE.map(x=>`<button type="button" class="${x===c.color?'on':''}" style="--sw:${x}" data-action="course-color" data-id="${c.id}:${x}" aria-label="${esc(c.name)} 颜色 ${x}"></button>`).join('')}</div></div>`).join(''),'flush')}</div>`;}

/* ---------- 同步 / 变化 / 数据 ---------- */
function syncView(){const pending=state.changes.filter(c=>c.status==='pending').length;return `<div class="stack">${card(`<div class="source-card" style="margin-bottom:14px"><span class="row-icon ok">${icon('check')}</span><span class="row-copy"><strong>本机课表已就绪</strong><small>${esc(state.semester)} · ${state.courses.length} 门课程</small></span></div>${btn(icon('sync')+'立即检查课表变化','sync','','btn full')}<p class="hint center" style="margin-top:8px">演示会生成一条教室变化，不连接教务系统</p>`)}
  ${card(switchRow('自动检查课表','sync','教务会话有效时在后台检查，不代替你登录','sync')+row({title:'检查间隔',name:'clock',action:'choose-pref',id:'syncHours',value:state.prefs.syncHours+' 小时'}),'flush')}
  ${card(row({title:'变化中心',sub:'确认后才会改动本机课表',name:'changes',action:'nav',id:'changes',value:pending?`<span class="count">${pending}</span>`:'无待确认'}),'flush')}</div>`;}
function changesView(){return `<div class="stack"><div class="banner">${icon('shield')}<span>确认后才会改动本机课表。恢复前会检查课程是否又被手动修改。</span></div>${state.changes.map(ch=>{const c=state.courses.find(c=>c.id===ch.courseId),st={pending:['待确认',''],applied:['已应用','ok'],ignored:['已忽略','plain'],reverted:['已恢复','plain']}[ch.status];
  const acts=ch.status==='applied'?btn(icon('back')+'恢复到变更前','change-revert',ch.id,'btn tonal full'):ch.status==='reverted'?btn('再次应用','change-apply',ch.id,'btn tonal full'):`<div class="btn-row">${ch.status==='pending'?btn('忽略','change-ignore',ch.id,'btn quiet'):''}${btn(ch.status==='ignored'?'重新应用':'应用变化','change-apply',ch.id,'btn')}</div>`;
  return card(`<div class="split"><h2 style="font-size:16px">${esc(c?.name||'课程已删除')}</h2>${badge(st[0],st[1])}</div><p class="hint">上课地点 · 合成同步示例</p><div class="diff"><div class="before"><small>变化前</small><b>${esc(ch.before)}</b></div><span>${icon('fwd')}</span><div class="after"><small>变化后</small><b>${esc(ch.after)}</b></div></div>${acts}`);}).join('')||card(empty('没有待确认的变化','check'))}</div>`;}
function storageView(){
  const imgMB=+(state.prefs.images.reduce((a,i)=>a+i.data.length*.75,0)/1048576).toFixed(1),cats=[['calendar','校历与下载',3.2,'calendar'],['images','图片与背景',imgMB,'image'],['web','教务网页',5.8,'school'],['map','地图',1.1,'map'],['other','其他临时数据',.6,'layers']].map(([k,l,mb,i])=>[k,l,cleared.has(k)?0:mb,i]);
  const cache=cats.reduce((a,c)=>a+c[2],0),app=18.4,data=+(JSON.stringify(state).length/1048576+.4).toFixed(1),total=app+data+cache,selMB=cats.filter(c=>cacheSel.has(c[0])).reduce((a,c)=>a+c[2],0);
  return `<div class="stack">
  ${card(head('本地快照',btn(icon('plus')+'保存当前','snapshot-new','','link'),'image')+(state.snapshots.slice(0,3).map(s=>`<div class="list-item"><span class="row-icon">${icon('image')}</span><span class="row-copy"><strong>${esc(s.label)}</strong><small>${s.courses.length} 门课程 · ${esc(s.semester.split(' · ')[1]||s.semester)}</small></span>${ib('下载快照','snapshot-download',s.id,'download')}${ib('删除快照','snapshot-delete',s.id,'trash')}</div>`).join('')||`<p class="card-note">还没有快照。导入新课表或删除课程时会自动保存一份。</p>`)+(state.snapshots.length?row({title:'查看全部快照',name:'',action:'nav',id:'snapshots',value:`${state.snapshots.length} 份`}):''),'flush')}
  ${card(head('清理缓存',`<small>总占用 ${total.toFixed(1)} MB</small>`,'storage')+`<div style="padding:0 18px 6px"><div class="storage-meter"><i style="width:${app/total*100}%;background:var(--faint)"></i><i style="width:${data/total*100}%;background:var(--accent)"></i><i style="width:${cache/total*100}%;background:#c08a2d"></i></div><div class="legend"><span><i style="background:var(--faint)"></i>程序 ${app} MB</span><span><i style="background:var(--accent)"></i>数据 ${data} MB</span><span><i style="background:#c08a2d"></i>缓存 ${cache.toFixed(1)} MB</span></div><p class="hint" style="margin:10px 2px 4px">课表、快照和设置不在可清理范围内。</p></div>`+cats.map(([k,l,mb,i])=>`<label class="row"><span class="row-icon">${icon(i)}</span><span class="row-copy"><strong>${l}</strong><small>${cleared.has(k)?'已清理':mb?mb+' MB':'暂无'}</small></span><input type="checkbox" class="check" data-cache="${k}" ${cacheSel.has(k)?'checked':''} ${mb?'':'disabled'} aria-label="选择${l}"></label>`).join('')+`<div style="padding:6px 16px 16px">${btn(selMB?`清除所选 · ${selMB.toFixed(1)} MB`:'选择要清除的项目','clear-cache','','btn tonal full',selMB?'':'disabled')}</div>`,'flush')}
  ${card(head('网页预览数据','','download')+row({title:'导出课表',sub:'下载合成课程 JSON',name:'',action:'export',trail:icon('download','icon chev')})+row({title:'恢复初始演示数据',sub:'清除课程修改、设置、图片与快照',name:'',action:'reset',cls:'danger',trail:''}),'flush')}
  </div>`;
}
function snapshotsView(){return `<div class="stack">${btn(icon('plus')+'保存当前快照','snapshot-new','','btn tonal full')}${state.snapshots.map(s=>card(`<div class="split"><div><h2 style="font-size:15px">${esc(s.label)}</h2><p class="hint">${s.courses.length} 门课程 · ${esc(s.semester)}</p></div>${btn('删除','snapshot-delete',s.id,'link danger')}</div><div class="snapshot-grid">${Array.from({length:7},(_,i)=>`<div><b>周${dayName(i+1)}</b>${s.courses.filter(c=>c.day===i+1).map(c=>esc(c.name)).join('<br>')}</div>`).join('')}</div><div class="btn-row">${btn(icon('download')+'下载','snapshot-download',s.id,'btn quiet sm')}${btn(icon('back')+'恢复此快照','snapshot-restore',s.id,'btn sm')}</div>`)).join('')||card(empty('暂无本地快照，保存一份当前课表吧','image'))}</div>`;}
function importView(){
  const steps=`<div class="steps">${[0,1,2].map(i=>`<span class="${i<=importStage?'on':''}"></span>`).join('')}</div>`;
  if(importStage===2)return `<div class="stack">${steps}${card(`<div class="center"><div class="alert-icon" style="background:var(--ok);color:var(--ok-ink)">${icon('check')}</div><h2 style="font-size:18px">导入完成</h2><p class="hint" style="margin:6px 0 16px">9 门合成课程已导入，原课表已自动保存为快照。</p>${btn('查看周课表','nav','week','btn full')}</div>`)}</div>`;
  if(importStage===1)return `<div class="stack">${steps}<div class="banner warm">${icon('alert')}<span>将替换当前课表 · ${esc(importSemester)}。现有课表会先自动保存为快照。</span></div>${card(head('导入预览',`<small>${M.initial().courses.length} 门</small>`)+M.initial().courses.map(c=>`<div class="kv"><span>${esc(c.name)}</span><b>周${dayName(c.day)} · ${c.start}–${c.end}节</b></div>`).join(''))}<div class="btn-row">${btn('返回','import-back','','btn quiet')}${btn('确认导入','import-confirm','','btn')}</div></div>`;
  return `<div class="stack">${steps}<div class="banner">${icon('shield')}<span>演示流程：不连接学校、不收集账号或密码。手机上登录与验证码在学校页面由你完成。</span></div>${card(`<div class="source-card" style="margin-bottom:14px"><span class="row-icon ok">${icon('school')}</span><span class="row-copy"><strong>泉州师范学院教务</strong><small><span class="status-line"><i></i>演示会话有效</span></small></span></div><div class="field-label" style="margin-bottom:8px">查看类型</div>${seg(['个人课表','班级课表','课程安排'].map(t=>[t,t]),'edu-type',eduType)}`)}${card(head('选择学期','<small>点击后预览</small>')+[state.semester,'2025–2026 学年 · 春季','2025–2026 学年 · 秋季'].map(s=>row({title:s,sub:eduType,name:'calendar',action:'import-semester',id:s})).join(''),'flush')}${btn('模拟会话失效','session-expired','','btn quiet full')}</div>`;
}
function accountView(){return `<div class="stack">${card(`<div class="source-card"><span class="row-icon ok">${icon('shield')}</span><span class="row-copy"><strong>教务会话</strong><small><span class="status-line"><i></i>演示会话有效</span></small></span></div><p class="hint" style="margin:12px 0 14px">HTML 预览使用演示会话，无需输入真实账号密码。Android 中账号由系统安全能力加密保存，登录与验证码在学校页面前台完成。</p>${btn('打开教务导入','nav','import','btn full')}`)}</div>`;}
function mapView(){return location.protocol==='file:'?card(`${head('校园地图需要本地预览服务','','map')}<p class="hint">在本目录运行 node server.mjs，再打开 http://127.0.0.1:19127。地图将加载 App 内置资源。</p>`):`<iframe class="map-frame" title="泉州师范学院校园地图" src="/campus/mobile.html" referrerpolicy="no-referrer"></iframe>`;}
function pluginsView(){return `<div class="stack">${card(`<div class="empty" style="padding:26px 12px 12px"><div class="alert-icon">${icon('plugin')}</div><b style="font-size:16px;color:var(--ink)">插件市场尚未开放</b><br>待审核的校园工具目录准备完成后，会在这里统一提供。</div>`)}${card(head('即将提供','','sparkle')+`<div class="list-item" style="padding:8px 2px"><span class="row-icon">${icon('shield')}</span><span class="row-copy"><strong>跳过广告</strong><small>易班、学习通开屏等 · 安装后默认关闭，需你授权</small></span>${badge('未开放','plain')}</div>`)}<p class="hint center">课程表、地图、校历与活动为内置功能，不需要插件</p></div>`;}
function aboutView(){return `<div class="stack"><div class="center"><div class="about-mark">泉</div><h2 style="font-size:19px">泉师课程表</h2><p class="muted">Android · v0.3.10 · HTML 改造预览</p></div>
  ${card(head('本地优先','','shield')+`<div class="about-points"><p>课表、活动和设置保存在手机本地，没有产品账号，也不建设业务后端。</p><p>教务登录和验证码只在学校页面由你完成，后台不会代替你登录。</p><p>账号、Cookie、学号和个人课表不会进入日志、截图或导出文件。</p><p>同步或解析失败时，始终保留最后一份可用课表。</p></div>`)}
  ${card(`<label class="row"><span class="row-icon">${icon('pin')}</span><span class="row-copy"><strong>高德定位</strong><small>${state.prefs.amap?'已启用，可在这里关闭':'未启用。进入校园地图，点击定位可选择启用。'}</small></span><input class="switch" type="checkbox" data-pref="amap" ${state.prefs.amap?'checked':'disabled'} aria-label="高德定位"></label>`+row({title:'高德隐私政策',name:'info',action:'amap-policy',trail:icon('fwd','icon chev')}),'flush')}
  ${card(row({title:'项目代码仓库',sub:'GitHub · huanmen/qsschedule',name:'layers',action:'open-repo',value:'打开'}),'flush')}
  <p class="mine-foot">泉师课程表 · Android</p></div>`;}
function widgetsView(){const holiday=M.holiday(state,date),list=widgetEmptyPreview?[]:M.occurrences(state,date);return `<div class="stack">${seg([['courses','当天课程'],['empty','无课日']],'widget-mode',widgetEmptyPreview?'empty':'courses')}${seg([['3','三张卡片'],['2','两张卡片']],'widget-rows',widgetRows)}${['普通小部件','玻璃小部件'].map((title,i)=>`<div class="widget-stage"><span class="badge plain" style="width:fit-content">${title}</span><div class="widget ${i?'glass-widget':''}" style="--widget-alpha:${1-state.prefs[i?'widgetGlass':'widget']/100};--widget-rows:${widgetRows}"><div class="widget-header"><span>今日课表</span>${holiday?badge(holiday,'warm'):''}</div><div class="widget-scroll">${list.map(c=>courseRow(c,true)).join('')||(i?Array.from({length:widgetRows},(_,j)=>`<div class="widget-placeholder">${j===(widgetRows===3?1:0)?'今天没有课程':''}</div>`).join(''):empty('今天没有课程'))}</div></div></div>`).join('')}${card(range('普通小部件透明度','widget',0,100)+range('玻璃小部件透明度','widgetGlass',0,100))}<p class="hint center">网页内预览，不安装到手机桌面</p></div>`;}

/* ---------- 弹层内容 ---------- */
function choosePref(key){
  const sets={home:['启动首页',[['today','今日','当天课程与下一节课'],['week','周课表','一周七天对照查看'],['last','记住上次','回到上次离开的页面']]],weekend:['周末列',[['all','始终显示'],['fold','无课时收窄','周末无课时缩成窄列'],['hide','无课时隐藏','只显示周一至周五']]],syncHours:['检查间隔',[[1,'每 1 小时'],[2,'每 2 小时'],[6,'每 6 小时'],[12,'每 12 小时']]]};
  const [title,opts]=sets[key];choiceSheet(title,opts,state.prefs[key],v=>{state.prefs[key]=key==='syncHours'?Number(v):v;persistRender('已保存');});
}
function reminderSheet(id){
  const c=state.courses.find(c=>c.id===id),r=state.reminders[id];sheetCtx={rid:id,minutes:r?r.minutes??null:null};
  const chips=()=>[[null,'跟随默认'],[0,'本课不提醒'],[5,'5 分钟'],[10,'10 分钟'],[15,'15 分钟'],[30,'30 分钟']].map(([v,l])=>btn(l,'rem-pick',v??'default','chip'+(sheetCtx.minutes===v?' on':''))).join('');
  openSheet('上课提醒',`<div class="sheet-course" style="--course:${c.color}"><strong>${esc(c.name)}</strong><small>周${dayName(c.day)} ${timeOf(c)} · ${esc(c.room)} · ${state.prefs.display==='popup'?'弹窗提醒':'仅通知栏'}</small></div><div class="field-label" style="margin-bottom:8px">提前时间</div><div class="chips" id="rem-chips">${chips()}</div><div class="spacer"></div><label class="field"><span>额外提醒内容（选填）</span><textarea id="rem-message" maxlength="240" placeholder="例如：带实验报告、提前交作业">${esc(r?.message||'')}</textarea></label>${btn(r?'保存提醒设置':'加入提醒','rem-save','','btn full')}${r?`<div class="center" style="margin-top:8px">${btn('移出提醒','rem-remove',id,'link danger')}</div>`:''}`);
  sheetCtx.renderChips=()=>{$('#rem-chips').innerHTML=chips();};
}
function eventEditor(id){
  let e=state.events.find(e=>e.id===id);const fresh=!e;e=e?structuredClone(e):{id:'event'+Date.now(),name:'',start:date,end:date,note:'',kind:'activity',added:false,adjust:'pending',makeups:[]};
  const ctx={event:e};sheetCtx=ctx;
  const title=()=>fresh?'添加校历条目':e.kind==='holiday'?'编辑节假日':'编辑校历活动';
  const mk=()=>e.kind!=='holiday'?'':`<div class="field"><span>调休安排</span>${seg([['pending','待定'],['none','不调休'],['yes','有调休']],'ev-adjust',e.adjust||'pending')}</div>${e.adjust==='yes'?`<div class="makeups">${(e.makeups||[]).map((m,i)=>`<div class="makeup-row">${btn(dateLabel(m.from),'mk-date',i+':from','picker-btn compact')}<span>的课调到</span>${btn(dateLabel(m.to),'mk-date',i+':to','picker-btn compact')}${ib('删除这条调休','mk-del',i,'trash')}</div>`).join('')}${btn(icon('plus')+'添加调休','mk-add','','link')}</div>`:''}<p id="ev-error" class="error"></p>`;
  const body=()=>`${field('名称','ev-name',e.name,{extra:'maxlength="80" data-ev="name"',placeholder:'例如：运动会'})}${fresh?`<div class="field"><span>类型</span>${seg([['holiday','节假日'],['activity','校内活动']],'ev-kind',e.kind)}</div>`:''}<div class="field"><span>${e.kind==='holiday'?'放假日期':'日期'}</span><button type="button" class="picker-btn" data-action="ev-dates">${icon('calendar')}<span>${rangeLabel(e.start,e.end)}</span><small>${M.daysBetween(e.start,e.end)+1} 天</small></button></div>${mk()}<label class="field"><span>备注</span><textarea data-ev="note" maxlength="240" placeholder="选填">${esc(e.note)}</textarea></label><div class="banner" style="margin-bottom:14px">${icon('info')}<span>收起弹窗即保存。${e.added?'已在课表中，修改会同步更新。':'在校历中向左滑动可加入课表。'}</span></div>${fresh?'':btn(icon('trash')+'删除此条','event-delete',e.id,'btn danger full')}`;
  const commit=()=>{if(!e.name.trim()){if(!fresh)toast('名称为空，修改未保存');return;}
    if(e.kind==='holiday'&&e.adjust==='yes'){const bad=(e.makeups||[]).some((m,i,a)=>(m.to>=e.start&&m.to<=e.end)||a.findIndex(x=>x.to===m.to)!==i);if(bad){toast('调到的日期不能重复或落在放假期间，调休未保存');e.makeups=(state.events.find(x=>x.id===e.id)||{}).makeups||[];}}
    e.name=e.name.trim();const i=state.events.findIndex(x=>x.id===e.id);if(i<0)state.events.push(e);else state.events[i]=e;save();keepScroll(render);toast('已保存');};
  ctx.rerender=()=>{$('#sheet-title').textContent=title();$('#sheet-body').innerHTML=body();};
  ctx.reopen=()=>{sheetCtx=ctx;openSheet(title(),body(),{onClose:commit});};
  ctx.reopen();
}
function backgroundsSheet(){sheetCtx={};openSheet('已导入图片',`${state.prefs.images.length?`<div class="gallery">${state.prefs.images.map((im,i)=>`<div class="image-tile ${i===state.prefs.imageIndex&&state.prefs.background==='image'?'selected':''}"><button type="button" data-action="image-select" data-id="${i}" aria-label="选用背景 ${i+1}" style="width:100%"><img src="${im.data}" alt="背景 ${i+1}"></button><div class="tile-actions">${btn('位置','image-crop',i,'link')}${btn('删除','image-delete',i,'link danger')}</div></div>`).join('')}</div>`:empty('尚未导入背景图片','image')}<div class="spacer"></div><div class="card flush" style="box-shadow:none;background:var(--surface-2)">${switchRow('背景图片轮播','carousel',state.prefs.images.length<2?'导入两张以上图片后可用':'在已导入图片间切换')}${state.prefs.carousel&&state.prefs.images.length>1?row({title:'切换间隔',name:'',action:'interval',value:fmtInterval(state.prefs.interval)}):''}</div><div class="spacer"></div><label class="btn full">${icon('plus')}导入背景图片<input id="background-upload" type="file" accept="image/*" hidden></label>`);}
function cropSheet(d){cropDraft=d;sheetCtx={};openSheet('调整背景位置',`<div id="crop-preview" class="crop-preview" style="background-image:url('${d.data}');background-position:${state.prefs.positionX}% ${state.prefs.positionY}%"></div><div class="spacer"></div>${range('水平位置','positionX',0,100)}${range('垂直位置','positionY',0,100)}<div class="spacer"></div>${btn('应用背景','crop-apply','','btn full')}`);}
function intervalSheet(){const s=state.prefs.interval;sheetCtx={h:Math.floor(s/3600),m:Math.floor(s%3600/60),s:s%60};const st=(k,l,max)=>`<div class="row plain" style="padding:8px 2px"><span class="row-copy"><strong>${l}</strong></span><div class="stepper">${btn('−','iv-step',`${k}:-1:${max}`)}<output id="iv-${k}">${sheetCtx[k]}</output>${btn('+','iv-step',`${k}:1:${max}`)}</div></div>`;openSheet('轮播间隔',st('h','小时',24)+st('m','分钟',59)+st('s','秒',59)+`<div class="spacer"></div>${btn('保存','iv-save','','btn full')}`);}
function createSheet(){sheetCtx={};openSheet('新建',`<div class="create-grid"><button type="button" class="create-tile" data-action="new-course"><span class="q-icon">${icon('edit')}</span><b>课程</b><small>每周固定上课：选星期、节次和周次</small></button><button type="button" class="create-tile warm" data-action="new-activity"><span class="q-icon">${icon('activity')}</span><b>活动</b><small>可以有多场，每场按节次或按某一天</small></button></div><p class="hint center">节假日与校内活动请在校历中加入</p>`);}

function snapshot(){const s={id:'s'+Date.now(),label:new Date().toLocaleString('zh-CN',{month:'numeric',day:'numeric',hour:'2-digit',minute:'2-digit'}),semester:state.semester,startDate:state.startDate,courses:structuredClone(state.courses),exceptions:structuredClone(state.exceptions)};state.snapshots.unshift(s);return s;}
function download(name,data,type='application/json'){const url=URL.createObjectURL(new Blob([data],{type})),a=document.createElement('a');a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);}
function persistRender(message){save();render();if(message)toast(message);}
function keepScroll(fn){const y=$('#content').scrollTop;fn();$('#content').scrollTop=y;}

/* ---------- 保存课程 / 活动 ---------- */
function saveCourse(){
  const d=draft,err=$('#course-error');
  if(!d.name.trim()){err.textContent='请填写课程名';$('[data-draft=name]')?.focus();return;}
  if(!d.weeks.length){err.textContent='请至少选择一个上课周';return;}
  const {isNew,linked,conflictOf,...course}=d;course.id=d.id||'c'+Date.now();course.name=d.name.trim();
  const conf=M.conflicts(state,course);
  if(conf.length){if(conflictOf){err.textContent='这门课仍与 '+conf.map(c=>c.name).join('、')+' 重叠，请继续调整';return;}conflictSheet(course,conf);return;}
  const i=state.courses.findIndex(c=>c.id===course.id);if(i<0)state.courses.push(course);else state.courses[i]=course;save();
  if(conflictOf){draft=draftStack.pop();keepScroll(render);toast('冲突课程已修改');setTimeout(saveCourse,250);return;}
  detailId=course.id;draft=null;page='detail';location.hash='detail';render();$('#content').scrollTop=0;toast(isNew?'课程已添加':'课程已保存');
}
function saveActivity(){
  const a=activityDraft,err=$('#activity-error');
  if(!a.name.trim()){err.textContent='请填写活动名称';$('[data-adraft=name]')?.focus();return;}
  if(a.sessions.some(s=>s.mode==='period'&&!s.weeks.length)){err.textContent='按课程时间的场次至少需要一个周次';return;}
  if(a.sessions.some(s=>s.mode==='date'&&!s.allDay&&s.to<=s.from)){err.textContent='结束时间需要晚于开始时间';return;}
  const {isNew,...act}=a;act.name=a.name.trim();act.sessions=act.sessions.map(({_pending,...s})=>s);
  state.exceptions=state.exceptions.filter(e=>e.source!==act.id);
  const hits=act.added!==false?act.sessions.flatMap(s=>M.sessionConflicts(state,s).map(c=>({c,s}))):[];
  for(const {c,s} of hits)for(const w of s.weeks.filter(w=>c.weeks.includes(w)))state.exceptions.push({id:'x'+Math.random().toString(36).slice(2),courseId:c.id,date:M.addDays(state.startDate,(w-1)*7+c.day-1),type:'cancel',note:'被活动「'+act.name+'」暂时覆盖',source:act.id});
  const list=state.activities||(state.activities=[]),i=list.findIndex(x=>x.id===act.id);if(i<0)list.push(act);else list[i]=act;
  activityDraft=null;save();back();toast(hits.length?'活动已保存，冲突课次已暂时隐藏':'活动已同步到课表');
}
function reminderSummary(id){const r=state.reminders[id];if(!state.prefs.reminders)return '提醒已关闭';if(!r)return '未加入提醒';return r.minutes===0?'本课不提醒':r.minutes!=null?`提前 ${r.minutes} 分钟`:`跟随默认 · ${state.prefs.minutes} 分钟`;}

function makeupText(e){if(e.kind!=='holiday')return e.note||'';if(e.adjust==='pending')return '调休待定';if(e.adjust==='none')return '不调休';return (e.makeups||[]).map(m=>`${dateLabel(m.from)}的课调到${dateLabel(m.to)}`).join('，');}

function inkSheet(key){
  const label={ink:'主要文字',inkMut:'说明文字',inkFaint:'辅助信息'}[key],cur=state.prefs[key];
  const sets={ink:['#1f2a30','#243a44','#2f4a5c','#38453a','#3d4a2f','#4a3a32','#3b3150','#5a2f3a'],inkMut:['#5c6f78','#677c85','#6f7d6b','#7a6e66','#6a6380','#7d6a5e','#4f6a73','#66705a'],inkFaint:['#8a9aa2','#9fb0b7','#a6b0a0','#b0a59c','#a39dba','#9aa7a0','#8f9c86','#b4aaa0']}[key];
  sheetCtx={key,value:cur||''};
  openSheet(label,`<p class="hint" style="margin:-8px 2px 14px">浅色背景图上建议用较深的颜色，保证看得清。</p><button type="button" class="option ${!cur?'on':''}" data-action="ink-pick" data-id=""><span class="grow"><strong>跟随主题</strong><small>随浅色 / 深色自动切换</small></span><span class="radio"></span></button><div class="spacer"></div><div class="swatches">${sets.map(c=>`<button type="button" class="swatch-btn ${c===cur?'on':''}" style="--sw:${c}" data-action="ink-pick" data-id="${c}" aria-label="颜色 ${c}"></button>`).join('')}</div><div class="spacer"></div><div class="field"><span>色号</span><div class="input-wrap"><input class="input" id="ink-hex" value="${esc(cur||'')}" placeholder="#RRGGBB" maxlength="9" aria-label="色号"></div></div>${btn('应用颜色','ink-apply','','btn full')}`);
}

function presetSheet(){
  sheetCtx={h:200,s:55,l:45};
  const hex=()=>hslHex(sheetCtx.h,sheetCtx.s,sheetCtx.l);
  const body=()=>`<div class="preset-preview" style="--sw:${hex()}"><span></span><div><b>${hex().toUpperCase()}</b><small>课程卡片会使用这个颜色的浅色底</small></div></div><label class="range"><span class="field-label">色相</span><input type="range" class="hue" min="0" max="360" value="${sheetCtx.h}" data-hsl="h" aria-label="色相"></label><label class="range"><span class="field-label">饱和度<output>${sheetCtx.s}%</output></span><input type="range" min="20" max="90" value="${sheetCtx.s}" data-hsl="s" style="--p:${(sheetCtx.s-20)/70*100}%" aria-label="饱和度"></label><label class="range"><span class="field-label">明度<output>${sheetCtx.l}%</output></span><input type="range" min="25" max="65" value="${sheetCtx.l}" data-hsl="l" style="--p:${(sheetCtx.l-25)/40*100}%" aria-label="明度"></label><div class="spacer"></div>${btn('加入预选','preset-save','','btn full')}`;
  sheetCtx.hex=hex;sheetCtx.rerender=()=>{$('.preset-preview').style.setProperty('--sw',hex());$('.preset-preview b').textContent=hex().toUpperCase();};
  openSheet('添加预选颜色',body());
}

function hslHex(h,s,l){s/=100;l/=100;const f=n=>{const k=(n+h/30)%12,a=s*Math.min(l,1-l),c=l-a*Math.max(-1,Math.min(k-3,9-k,1));return Math.round(c*255).toString(16).padStart(2,'0');};return `#${f(0)}${f(8)}${f(4)}`;}

function conflictSheet(course,conf){
  sheetCtx={};
  openSheet('时间冲突',`<p class="hint" style="margin:-8px 2px 14px">当前要保存的是「${esc(course.name)}」· 周${dayName(course.day)} · 第 ${course.start}–${course.end} 节。改完这些课、确认没有重叠后才能保存；停课或已调走的位置可以直接占用。</p>${conf.map(c=>`<div class="conflict-item" style="--course:${c.color}"><span class="row-copy"><strong>${esc(c.name)}</strong><small>周${dayName(c.day)} · 第 ${c.start}–${c.end} 节 · ${weeksLabel(c.weeks)}</small></span>${btn('修改这门课','fix-conflict',c.id,'btn tonal sm')}</div>`).join('')}<div class="spacer"></div>${btn('返回修改当前课程','close-sheet','','btn quiet full')}`);
}

/* ---------- 交互 ---------- */
document.addEventListener('click',e=>{
  const b=e.target.closest('[data-action]');if(!b)return;e.preventDefault();if(Date.now()-suppressClick<350)return;const a=b.dataset.action,id=b.dataset.id;
  if(a.startsWith('s-weeks-')){const sid=a.slice(8),s=activityDraft.sessions.find(x=>x.id===sid),all=M.range(1,state.totalWeeks);s.weeks=id==='all'?(s.weeks.length===all.length?[]:all):id==='odd'?all.filter(w=>w%2):all.filter(w=>!(w%2));keepScroll(render);return;}
  switch(a){
    case 'nav':nav(id);break;case 'back':if(page==='edit'&&draftStack.length){draft=draftStack.pop();render();toast('已返回原课程');}else back();break;case 'close-sheet':closeSheet();break;
    case 'directory':closeSheet(true);if(id==='detail-demo'){detailId=state.courses[0]?.id;nav('detail');}else if(id==='edit-demo'){startEdit(state.courses[0]?.id);}else if(id==='activity-demo'){startActivity(state.activities?.[0]?.id);}else if(id==='create'){if(!['today','week'].includes(page))nav('week');createSheet();}else nav(id);break;
    case 'set-palette':state.prefs.palette=id;save();appearance();if(page==='appearance')keepScroll(render);toast(id==='soda'?'已切换为海盐汽水':'已切换为青柠晴空');break;
    case 'set-theme':state.prefs.theme=id;save();appearance();if(page==='appearance')keepScroll(render);break;
    case 'set-bg':state.prefs.background=id;save();keepScroll(render);break;
    case 'set-motion':state.prefs.motion=id==='on';save();keepScroll(render);break;
    case 'glass-tier':state.prefs.glassTier=id;save();keepScroll(render);break;
    case 'font-mode':state.prefs.fontMode=id;save();keepScroll(render);break;
    case 'reset-widget':Object.assign(state.prefs,{widget:20,widgetGlass:45});save();keepScroll(render);toast('已恢复小部件默认');break;
    case 'ink-sheet':inkSheet(id);break;
    case 'ink-pick':sheetCtx.value=id;$('#ink-hex').value=id;document.querySelectorAll('#sheet .swatch-btn,#sheet .option').forEach(x=>x.classList.toggle('on',x.dataset.id===id));break;
    case 'ink-apply':{const v=$('#ink-hex').value.trim();if(v&&!/^#([0-9a-f]{6}|[0-9a-f]{8})$/i.test(v)){toast('请输入 #RRGGBB 或 #AARRGGBB');break;}state.prefs[sheetCtx.key]=v||null;closeSheet(true);save();keepScroll(render);toast(v?'文字颜色已应用':'已跟随主题');break;}
    case 'preset-remove':state.prefs.presets=state.prefs.presets.filter(c=>c!==id);save();keepScroll(render);break;
    case 'preset-add':presetSheet();break;
    case 'preset-save':{const c=sheetCtx.hex();if(!state.prefs.presets.includes(c))state.prefs.presets.push(c);closeSheet(true);save();keepScroll(render);toast('已加入预选颜色');break;}
    case 'widget-mode':widgetEmptyPreview=id==='empty';render();break;
    case 'widget-rows':widgetRows=Number(id);render();break;
    case 'today':date=TODAY;render();break;
    case 'date':datePicker({title:'查看日期',value:date,onPick:d=>{date=d;render();}});break;
    case 'cal-day':{if(!cal.isRange){cal.start=id;cal.month=id.slice(0,7);renderCal();break;}if(cal.editing==='start'){cal.start=id;if(cal.end<id)cal.end=id;cal.editing='end';}else{if(id<cal.start){cal.start=id;}else cal.end=id;}cal.month=id.slice(0,7);renderCal();break;}
    case 'cal-edit':cal.editing=id;cal.month=cal[id].slice(0,7);renderCal();break;
    case 'cal-month':{const [y,m]=cal.month.split('-').map(Number),d=new Date(y,m-1+Number(id),1);cal.month=`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}`;renderCal();break;}
    case 'cal-ok':{const c=cal;closeSheet(true);c.onPick(c.start,c.end);break;}
    case 'wheel':{const [k,v]=id.split(':');wheel[k]=Number(v);const w=b.closest('.wheel');w.scrollTo({top:b.offsetTop-80,behavior:'smooth'});break;}
    case 'wheel-ok':{const w=wheel;closeSheet(true);w.onPick(`${String(w.h).padStart(2,'0')}:${String(w.m).padStart(2,'0')}`);break;}
    case 'choice':{const f=sheetCtx.pick;closeSheet(true);f(id);break;}
    case 'confirm-ok':{const f=sheetCtx.confirm;closeSheet(true);f();break;}
    case 'confirm-remove':{const f=sheetCtx.remove;closeSheet(true);f();break;}
    case 'day-step':date=M.addDays(date,Number(id));selected=null;render();break;
    case 'day-detail':date=id;nav('day');break;case 'cancelled':showCancelled=!showCancelled;render();break;
    case 'weeks':sheetCtx={};openSheet('选择教学周',`<div class="week-grid-picker" style="grid-template-columns:repeat(5,1fr)">${Array.from({length:state.totalWeeks},(_,i)=>`<button type="button" class="${week===i+1?'on':''} ${i+1===M.weekFor(state,TODAY)?'now':''}" data-action="set-week" data-id="${i+1}" style="height:44px">${i+1}</button>`).join('')}</div><p class="hint center" style="margin-top:12px">描边为本周</p>`);break;
    case 'set-week':week=Number(id);closeSheet(true);render();break;
    case 'week-step':week=Math.max(1,Math.min(state.totalWeeks,week+Number(id)));render();break;
    case 'lunch':lunch=!lunch;render();break;
    case 'course-select':if(e.detail===0||true){selected=selected===id?null:id;render();}break;
    case 'detail':detailId=id;nav('detail');break;
    case 'create':createSheet();break;
    case 'new-course':closeSheet(true);startEdit(null);break;
    case 'edit-course':startEdit(id);break;
    case 'new-activity':closeSheet(true);startActivity(null);break;
    case 'open-activity':startActivity(id);break;
    case 'delete-course':{const c=state.courses.find(c=>c.id===id);confirmBox({title:`删除「${c.name}」？`,text:'将从当前学期移除这门课程及相关的停课、补课记录。删除前会自动保存一份快照，可在数据与存储中恢复。',danger:true,confirm:'删除课程'},()=>{snapshot();state.courses=state.courses.filter(c=>c.id!==id);state.exceptions=state.exceptions.filter(x=>x.courseId!==id);save();if(draft?.conflictOf&&draftStack.length){draft=draftStack.pop();render();toast('冲突课程已删除');setTimeout(saveCourse,250);return;}draft=null;trails.length=0;page='week';location.hash='week';render();toast('课程已删除，已保存快照');});break;}
    case 'delete-activity':confirmBox({title:'删除这个活动？',text:'被活动替换掉的课程会恢复显示。',danger:true,confirm:'删除活动'},()=>{state.activities=state.activities.filter(x=>x.id!==id);state.exceptions=state.exceptions.filter(x=>x.source!==id);activityDraft=null;save();back();toast('活动已删除');});break;
    case 'course-reminder':reminderSheet(id);break;
    case 'rem-pick':sheetCtx.minutes=id==='default'?null:Number(id);sheetCtx.renderChips();break;
    case 'rem-save':{const m=$('#rem-message').value.trim(),rid=sheetCtx.rid;state.reminders[rid]={minutes:sheetCtx.minutes,message:m};closeSheet(true);save();keepScroll(render);toast('提醒设置已保存');break;}
    case 'rem-remove':delete state.reminders[id];closeSheet(true);save();keepScroll(render);toast('已移出提醒');break;
    case 'toggle-add-reminder':showAddReminder=!showAddReminder;keepScroll(render);break;
    case 'reminder-add':state.reminders[id]={minutes:null,message:''};save();keepScroll(render);toast('已加入提醒，跟随默认时间');break;
    case 'test-result':testState=id;keepScroll(render);break;
    case 'notify-settings':toast('手机上会打开系统通知设置');break;
    case 'course-map':nav('map');toast('请在地图中选择实际地点，示例教室不对应真实建筑。');break;
    case 'pick-map':toast('手机 App 会打开校园地图选点；网页预览请从下方建议中选择。');break;
    case 'pick-room':draft.room=id;draft.linked=true;keepScroll(render);break;
    case 'unlink-room':draft.linked=false;keepScroll(render);break;
    case 'draft-day':draft.day=Number(id);draftPending=false;keepScroll(render);break;
    case 'draft-period':{const p=Number(id);if(!draftPending){draft.start=draft.end=p;draftPending=true;}else{if(p>=draft.start)draft.end=p;else{draft.start=p;}draftPending=p<draft.start;}keepScroll(render);break;}
    case 'draft-weeks':{const all=M.range(1,state.totalWeeks);draft.weeks=id==='all'?(draft.weeks.length===all.length?[]:all):id==='odd'?all.filter(w=>w%2):all.filter(w=>!(w%2));keepScroll(render);break;}
    case 'draft-week':{const w=Number(id);draft.weeks=draft.weeks.includes(w)?draft.weeks.filter(x=>x!==w):[...draft.weeks,w].sort((a,b)=>a-b);keepScroll(render);break;}
    case 'draft-color':draft.color=id;keepScroll(render);break;
    case 'draft-set':{const [k,v]=id.split(':');draft[k]=draft[k]===v?'':v;keepScroll(render);break;}
    case 'save-course':saveCourse();break;
    case 'fix-conflict':{const c=state.courses.find(x=>x.id===id);closeSheet(true);draftStack.push(draft);draft={...structuredClone(c),isNew:false,linked:PLACES.includes(c.room),conflictOf:draft.name||'新课程'};draftPending=false;render();$('#content').scrollTop=0;break;}
    case 'save-activity':saveActivity();break;
    case 'a-color':activityDraft.color=id;keepScroll(render);break;
    case 'toggle-session':openSession=openSession===id?null:id;keepScroll(render);break;
    case 's-add':{const s=newSession(activityDraft.sessions.at(-1));if(s.mode==='date')s.date=M.addDays(s.date,7);activityDraft.sessions.push(s);openSession=s.id;keepScroll(render);break;}
    case 's-remove':activityDraft.sessions=activityDraft.sessions.filter(s=>s.id!==id);openSession=null;keepScroll(render);break;
    case 's-mode':{const [sid,m]=id.split(':'),s=activityDraft.sessions.find(s=>s.id===sid),base=newSession();for(const k of Object.keys(base))if(s[k]==null)s[k]=base[k];s.mode=m;keepScroll(render);break;}
    case 's-day':{const [sid,d]=id.split(':');activityDraft.sessions.find(s=>s.id===sid).day=Number(d);keepScroll(render);break;}
    case 's-period':{const s=activityDraft.sessions.find(s=>s.id===b.dataset.sid),p=Number(id);if(!s._pending){s.start=s.end=p;s._pending=true;}else{if(p>=s.start){s.end=p;delete s._pending;}else s.start=p;}keepScroll(render);break;}
    case 's-week':{const [sid,w]=id.split(':').map((x,i)=>i?Number(x):x),s=activityDraft.sessions.find(s=>s.id===sid);s.weeks=s.weeks.includes(w)?s.weeks.filter(x=>x!==w):[...s.weeks,w].sort((a,b)=>a-b);keepScroll(render);break;}
    case 's-date':{const s=activityDraft.sessions.find(s=>s.id===id);datePicker({title:'活动日期',value:s.date,onPick:d=>{s.date=d;keepScroll(render);}});break;}
    case 's-time':{const [sid,k]=id.split(':'),s=activityDraft.sessions.find(s=>s.id===sid);timePicker(k==='from'?'开始时间':'结束时间',s[k],v=>{s[k]=v;if(k==='from'&&s.to<=v){const [h,m]=v.split(':').map(Number);s.to=`${String(Math.min(23,h+1)).padStart(2,'0')}:${String(m).padStart(2,'0')}`;}keepScroll(render);});break;}
    case 'choose-pref':choosePref(id);break;
    case 'font-step':state.prefs.font=Math.max(85,Math.min(135,state.prefs.font+Number(id)));persistRender();break;
    case 'calendar-filter':calendarFilter=id;render();break;
    case 'event-edit':eventEditor(id);break;
    case 'ev-kind':sheetCtx.event.kind=id;sheetCtx.rerender();break;
    case 'ev-adjust':sheetCtx.event.adjust=id;if(id==='yes'&&!sheetCtx.event.makeups?.length)sheetCtx.event.makeups=[{from:sheetCtx.event.end,to:M.addDays(sheetCtx.event.end,3)}];sheetCtx.rerender();break;
    case 'mk-add':{const ev=sheetCtx.event,last=ev.makeups.at(-1);ev.makeups.push({from:last?M.addDays(last.from,-1):ev.end,to:last?M.addDays(last.to,1):M.addDays(ev.end,3)});sheetCtx.rerender();break;}
    case 'mk-del':sheetCtx.event.makeups.splice(Number(id),1);sheetCtx.rerender();break;
    case 'mk-date':{const [i,k]=id.split(':'),ctx=sheetCtx,ev=ctx.event;sheetSave=null;datePicker({title:k==='from'?'哪天的课':'调到哪天',value:ev.makeups[i][k],quick:false,onCancel:()=>ctx.reopen(),onPick:d=>{ev.makeups[i][k]=d;ctx.reopen();}});break;}
    case 'ev-dates':{const ctx=sheetCtx,ev=ctx.event;sheetSave=null;datePicker({title:ev.kind==='holiday'?'放假日期':'选择日期范围',value:ev.start,end:ev.end,onCancel:()=>ctx.reopen(),onPick:(s,en)=>{ev.start=s;ev.end=en;ctx.reopen();}});break;}
    case 'event-delete':{sheetSave=null;sheetCtx={};const eid=id;confirmBox({title:'删除这一条？',text:'删除后会同步从课表移除。',danger:true,confirm:'删除'},()=>{state.events=state.events.filter(x=>x.id!==eid);persistRender('已删除');});break;}
    case 'edu-type':eduType=id;render();break;
    case 'semester-menu':choiceSheet('选择学期',[[state.semester,state.semester,'本学期'],['2026–2027 学年 · 春季','2026–2027 学年 · 春季','下学期'],['2025–2026 学年 · 春季','2025–2026 学年 · 春季','已结束']],state.semester,v=>{state.semester=v;persistRender('已切换学期');});break;
    case 'start-date':datePicker({title:'开学日期',value:state.startDate,quick:false,onPick:d=>{state.startDate=d;persistRender('开学日期已保存');}});break;
    case 'total-weeks':choiceSheet('教学周数',[16,17,18,19,20,21,22].map(n=>[n,`${n} 周`]),state.totalWeeks,v=>{state.totalWeeks=Number(v);week=Math.min(week,state.totalWeeks);persistRender('已保存');});break;
    case 'periods':sheetCtx={};openSheet('作息时间',[['上午',1,4],['下午',5,10],['晚上',11,13]].map(([l,a,z])=>`<div class="field-label" style="margin:6px 2px">${l}</div><div class="card flush" style="box-shadow:none;background:var(--surface-2);margin-bottom:10px">${M.range(a,z).map(i=>`<div class="kv" style="padding:9px 16px"><span>第 ${i} 节</span><b>${M.PERIODS[i-1].join(' – ')}</b></div>`).join('')}</div>`).join(''));break;
    case 'refresh-arrangement':toast('已重新获取合成校历与调课数据');break;
    case 'reminder-minutes':state.prefs.minutes=Number(id);persistRender('默认提前时间已保存');break;
    case 'reminder-custom':sheetCtx={m:state.prefs.minutes};openSheet('自定义提前时间',`<p class="hint" style="margin:-8px 2px 16px">可设置 1–60 分钟。</p><div class="big-stepper">${btn('−5','cm-step','-5','btn quiet')}${btn('−','cm-step','-1','btn quiet')}<output id="cm-val">${sheetCtx.m}<small>分钟</small></output>${btn('+','cm-step','1','btn quiet')}${btn('+5','cm-step','5','btn quiet')}</div><div class="spacer"></div>${btn('保存','cm-save','','btn full')}`);break;
    case 'cm-step':sheetCtx.m=Math.max(1,Math.min(60,sheetCtx.m+Number(id)));$('#cm-val').innerHTML=`${sheetCtx.m}<small>分钟</small>`;break;
    case 'cm-save':state.prefs.minutes=sheetCtx.m;closeSheet(true);save();keepScroll(render);toast('默认提前时间已保存');break;
    case 'reminder-display':state.prefs.display=id;testState='asking';save();keepScroll(render);toast('已发送测试提醒');break;
    case 'test-reminder':testState='asking';keepScroll(render);{const c=state.courses[0];sheetCtx={};const msg=state.reminders[c?.id]?.message||'带好课本，准备上课';openSheet('测试提醒',state.prefs.display==='popup'?`<div class="popup-preview"><div class="alert-icon">${icon('bell')}</div><h2 style="font-size:17px">${esc(c?.name)}</h2><p class="hint">${state.prefs.minutes} 分钟后 · ${esc(c?.room)}</p><p class="muted" style="margin:8px 0 14px">${esc(msg)}</p>${btn('知道了','close-sheet','','btn full')}</div>`:`<div class="notify-preview"><span class="app-ico">泉</span><div><b>${esc(c?.name)} · ${state.prefs.minutes} 分钟后上课</b><p>${esc(c?.room)} · ${esc(msg)}</p></div></div><div class="spacer"></div>${btn('知道了','close-sheet','','btn full')}`);break;}
    case 'reset-glass':Object.assign(state.prefs,{functional:76,content:82,blur:18,cardBlur:12});save();keepScroll(render);toast('已恢复默认');break;
    case 'interval':intervalSheet();break;
    case 'iv-step':{const [k,d,max]=id.split(':');sheetCtx[k]=(sheetCtx[k]+Number(d)+Number(max)+1)%(Number(max)+1);$('#iv-'+k).textContent=sheetCtx[k];break;}
    case 'iv-save':state.prefs.interval=Math.max(1,sheetCtx.h*3600+sheetCtx.m*60+sheetCtx.s);closeSheet(true);save();scheduleCarousel();keepScroll(render);toast('轮播间隔已保存');break;
    case 'backgrounds':backgroundsSheet();break;
    case 'image-select':state.prefs.imageIndex=Number(id);state.prefs.background='image';closeSheet(true);save();keepScroll(render);toast('已应用背景');break;
    case 'image-crop':cropSheet({...state.prefs.images[Number(id)],index:Number(id)});break;
    case 'crop-apply':if(cropDraft.index===undefined){state.prefs.images.push({name:cropDraft.name,data:cropDraft.data});state.prefs.imageIndex=state.prefs.images.length-1;}else state.prefs.imageIndex=cropDraft.index;state.prefs.background='image';cropDraft=null;closeSheet(true);save();keepScroll(render);scheduleCarousel();toast('已应用背景');break;
    case 'image-delete':if(!b.dataset.confirmed){b.dataset.confirmed='1';b.textContent='确认删除';break;}state.prefs.images.splice(Number(id),1);state.prefs.imageIndex=Math.min(state.prefs.imageIndex,Math.max(0,state.prefs.images.length-1));if(!state.prefs.images.length)state.prefs.background='scene';save();appearance();scheduleCarousel();backgroundsSheet();if(page==='appearance')keepScroll(render);break;
    case 'clear-cache':{const n=[...cacheSel];confirmBox({title:'清除所选文件？',text:'只清理可以重新获取的缓存，课表、快照和设置不受影响。',confirm:'清除',name:'storage'},()=>{n.forEach(k=>cleared.add(k));if(n.includes('images')){state.prefs.images=[];state.prefs.imageIndex=0;state.prefs.background='scene';scheduleCarousel();}cacheSel.clear();save();keepScroll(render);setTimeout(()=>confirmBox({title:'清理完成',text:'已释放所选缓存。',name:'check',confirm:'知道了'},()=>{}),60);});break;}
    case 'amap-policy':toast('手机上会打开高德隐私政策页面');break;
    case 'open-repo':toast('手机上会用浏览器打开项目仓库');break;
    case 'clear-backgrounds':confirmBox({title:'清除全部导入背景？',text:'只清理此浏览器内的背景图片，背景会回到内置场景。',danger:true,confirm:'清除'},()=>{state.prefs.images=[];state.prefs.imageIndex=0;state.prefs.background='scene';persistRender('已清理背景图片');scheduleCarousel();});break;
    case 'course-color':{const [cid,c]=id.split(':');state.courses.find(x=>x.id===cid).color=c;save();keepScroll(render);break;}
    case 'snapshot-new':snapshot();persistRender('已保存快照');break;
    case 'snapshot-restore':confirmBox({title:'恢复这份快照？',text:'当前课表会先自动保存为一份新快照，之后可以再恢复回来。',confirm:'恢复',name:'back'},()=>{const s=state.snapshots.find(x=>x.id===id);snapshot();state.courses=structuredClone(s.courses);state.exceptions=structuredClone(s.exceptions);state.semester=s.semester;state.startDate=s.startDate;persistRender('课表已恢复');});break;
    case 'snapshot-delete':confirmBox({title:'删除这份快照？',text:'只删除所选的本地快照，不影响当前课表。',danger:true,confirm:'删除'},()=>{state.snapshots=state.snapshots.filter(x=>x.id!==id);persistRender('快照已删除');});break;
    case 'snapshot-download':download('泉师课表-合成快照.json',JSON.stringify(state.snapshots.find(x=>x.id===id),null,2));break;
    case 'export':download('泉师课表-合成课程.json',JSON.stringify({semester:state.semester,startDate:state.startDate,courses:state.courses,exceptions:state.exceptions,events:state.events,activities:state.activities},null,2));toast('已导出本地课表');break;
    case 'reset':confirmBox({title:'恢复初始演示数据？',text:'当前浏览器中的课程修改、设置、图片及快照将被清除，无法撤销。',danger:true,confirm:'全部恢复'},()=>{const pal=state.prefs.palette;state=M.initial();state.prefs.palette=pal;date=TODAY;week=5;save();scheduleCarousel();trails.length=0;nav('today');toast('已恢复初始演示数据');});break;
    case 'import-semester':importSemester=id;importStage=1;render();break;
    case 'import-back':importStage=0;render();break;
    case 'import-confirm':snapshot();state.courses=M.initial().courses;state.exceptions=importSemester===M.initial().semester?M.initial().exceptions:[];state.semester=importSemester;state.startDate=importSemester.includes('春季')?'2026-03-02':importSemester.startsWith('2025')?'2025-09-01':'2026-08-31';week=5;importStage=2;persistRender('已导入合成课表，旧课表已保存快照');break;
    case 'session-expired':confirmBox({title:'教务会话已失效',text:'本机课表保持不变。手机 App 中需要回到学校页面，由你完成登录和验证码。',name:'shield',confirm:'重新进入演示会话'},()=>toast('已重新进入演示会话'));break;
    case 'sync':{if(!state.changes.some(x=>x.status==='pending')){const c=state.courses[0];if(c)state.changes.push({id:'ch'+Date.now(),courseId:c.id,field:'room',before:c.room,after:c.room+'（调整）',status:'pending'});}save();nav('changes');toast('发现示例变化，请查看后决定是否应用');break;}
    case 'change-apply':confirmBox({title:'应用这项变化？',text:'将更新本机课表的上课地点，之后可以恢复。',confirm:'应用',name:'changes'},()=>persistRender(M.applyChange(state,id)?'变化已应用':'课程已被修改或删除，未覆盖现有内容'));break;
    case 'change-ignore':state.changes.find(x=>x.id===id).status='ignored';persistRender('已忽略，课表未改动');break;
    case 'change-revert':confirmBox({title:'恢复到变更前？',text:'将恢复这项变化之前的地点。',confirm:'恢复',name:'back'},()=>persistRender(M.revertChange(state,id)?'已恢复到变更前':'课程后来已有修改，未覆盖现有内容'));break;
    case 'update':sheetCtx={};openSheet('检查更新',`<div class="alert-icon">${icon('sync')}</div><p class="alert-text">正在检查最新版本…</p><div class="bar"><span class="indeterminate"></span></div>`,{alert:true});setTimeout(()=>{if($('#sheet').open&&$('#sheet-title').textContent==='检查更新')confirmBox({title:'已经是最新版本',text:'当前 v0.3.10。网页预览不下载或安装 APK。',name:'check',confirm:'知道了'},()=>{});},900);break;
    case 'plugin-demo':toast('网页预览不安装插件，安装与无障碍授权在手机 App 中完成');break;
  }
});
document.addEventListener('input',e=>{
  const t=e.target;
  if(t.dataset.draft&&draft){draft[t.dataset.draft]=t.value;if(t.dataset.draft==='room'){draft.linked=false;$('#room-suggest').innerHTML=roomSuggest();}if(['name','room'].includes(t.dataset.draft))$('#course-preview').innerHTML=previewInner();$('#course-error').textContent='';}
  if(t.dataset.adraft&&activityDraft){activityDraft[t.dataset.adraft]=t.value;$('#activity-error').textContent='';}
  if(t.dataset.sloc&&activityDraft)activityDraft.sessions.find(s=>s.id===t.dataset.sloc).location=t.value;
  if(t.dataset.ev&&sheetCtx.event)sheetCtx.event[t.dataset.ev]=t.value;
  if(t.dataset.hsl){sheetCtx[t.dataset.hsl]=Number(t.value);if(t.dataset.hsl!=='h'){t.style.setProperty('--p',(t.value-t.min)/(t.max-t.min)*100+'%');t.closest('.range').querySelector('output').textContent=t.value+'%';}sheetCtx.rerender();}
  if(t.dataset.pref&&t.type==='range'){const k=t.dataset.pref;state.prefs[k]=Number(t.value);t.style.setProperty('--p',(t.value-t.min)/(t.max-t.min)*100+'%');const out=t.closest('.range')?.querySelector('output');if(out)out.textContent=t.value+(t.dataset.suffix||'');appearance();if($('#crop-preview'))$('#crop-preview').style.backgroundPosition=`${state.prefs.positionX}% ${state.prefs.positionY}%`;}
});
document.addEventListener('change',async e=>{
  const t=e.target;
  if(t.dataset.pref){const k=t.dataset.pref;if(t.type==='checkbox')state.prefs[k]=t.checked;save();scheduleCarousel();appearance();if(['reminders','motion','carousel','sync','amap'].includes(k))keepScroll(render);if(t.type==='range'&&page==='mine')keepScroll(render);}
  if(t.dataset.cache){t.checked?cacheSel.add(t.dataset.cache):cacheSel.delete(t.dataset.cache);keepScroll(render);}
  if(t.dataset.pref==='carousel'&&$('#sheet').open)backgroundsSheet();
  if(t.dataset.eventToggle){const ev=state.events.find(x=>x.id===t.dataset.eventToggle);ev.added=t.checked;save();toast(ev.added?'已加入课表':'已移出课表，校历条目保留');}
  if(t.dataset.sall&&activityDraft){activityDraft.sessions.find(s=>s.id===t.dataset.sall).allDay=t.checked;keepScroll(render);}
  if(t.hasAttribute('data-aadded')&&activityDraft)activityDraft.added=t.checked;
  if(t.id==='background-upload'&&t.files[0]){
    const file=t.files[0];if(!file.type.startsWith('image/')){toast('请选择图片文件');return;}
    if(file.size>15*1024*1024){toast('请选择小于 15 MB 的图片');return;}
    try{const bitmap=await createImageBitmap(file),scale=Math.min(1,1200/Math.max(bitmap.width,bitmap.height)),canvas=document.createElement('canvas');canvas.width=Math.round(bitmap.width*scale);canvas.height=Math.round(bitmap.height*scale);canvas.getContext('2d').drawImage(bitmap,0,0,canvas.width,canvas.height);bitmap.close();cropSheet({name:file.name,data:canvas.toDataURL('image/jpeg',.82)});}catch{toast('无法读取这张图片，请换一张 JPG 或 PNG 图片');}
  }
});
let swipeStart=null,suppressClick=0;
$('#content').addEventListener('pointerdown',e=>{const course=e.target.closest('[data-course-swipe]'),event=e.target.closest('[data-event]');if(course){swipeStart={type:'course',x:e.clientX,y:e.clientY,id:course.dataset.courseSwipe,row:course};return;}swipeStart=event?{type:'event',x:e.clientX,y:e.clientY,id:event.dataset.event}:null;});
$('#content').addEventListener('pointermove',e=>{if(swipeStart?.type==='event'){const dx=e.clientX-swipeStart.x;if(dx<-8&&Math.abs(dx)>Math.abs(e.clientY-swipeStart.y)){const el=document.querySelector(`[data-event="${swipeStart.id}"]`);el?.classList.add('dragging');el?.style.setProperty('--sx',Math.max(-120,dx)+'px');swipeStart.moved=true;e.preventDefault();}return;}if(!swipeStart||swipeStart.type!=='course')return;const dx=e.clientX-swipeStart.x,dy=e.clientY-swipeStart.y;if(Math.abs(dx)<8||Math.abs(dx)<=Math.abs(dy))return;swipeStart.row.classList.add('dragging');swipeStart.row.style.setProperty('--swipe-x',`${Math.max(-180,Math.min(0,dx))}px`);e.preventDefault();});
$('#content').addEventListener('pointerup',e=>{if(!swipeStart)return;const s=swipeStart;swipeStart=null;if(s.type==='course'){s.row.classList.remove('dragging');s.row.style.removeProperty('--swipe-x');const dx=e.clientX-s.x,dy=e.clientY-s.y;if(Math.abs(dx)>65&&Math.abs(dy)<45){selected=dx<0?s.id:(selected===s.id?null:selected);render();}return;}const el=document.querySelector(`[data-event="${s.id}"]`);el?.classList.remove('dragging');el?.style.removeProperty('--sx');if(s.moved)suppressClick=Date.now();if(s.x-e.clientX>65&&Math.abs(s.y-e.clientY)<35){const ev=state.events.find(x=>x.id===s.id);ev.added=!ev.added;save();keepScroll(render);toast(ev.added?'已加入课表':'已移出课表，校历条目保留');}});
$('#content').addEventListener('pointercancel',()=>{if(swipeStart?.type==='course'){swipeStart.row.classList.remove('dragging');swipeStart.row.style.removeProperty('--swipe-x');}swipeStart=null;});
window.addEventListener('hashchange',()=>{const next=location.hash.slice(1);if(next&&next!==page){closeSheet(true);page=next;render();$('#content').scrollTop=0;}});
matchMedia('(prefers-color-scheme: dark)').addEventListener('change',()=>{if(state.prefs.theme==='system')appearance();});
page=location.hash.slice(1)||(state.prefs.home==='last'?state.prefs.last:state.prefs.home);if(page==='edit'||page==='activity')page='today';appearance();render();scheduleCarousel();$('#app').style.visibility='visible';$('#app').removeAttribute('aria-busy');
