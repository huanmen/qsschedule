'use strict';
// 日历网页的外壳：和 App 收发消息，并给 calendar-view.js 提供它要用的工具。
// App 注入 AcademicHost 接收消息，再调用下面挂在 window 上的函数传数据进来。
const $=selector=>document.querySelector(selector);
const host=message=>window.AcademicHost?.postMessage(JSON.stringify(message));
const esc=value=>String(value??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[c]);
const icon=name=>`<i data-lucide="${name}"></i>`;
const icons=()=>lucide.createIcons();
const portalRead=(key,fallback)=>{try{return JSON.parse(localStorage.getItem('calendar-'+key))??fallback;}catch(_){return fallback;}};
const portalSave=(key,value)=>localStorage.setItem('calendar-'+key,JSON.stringify(value));

const page='calendar',academicTab='calendar';
let calendarYear,calendarMonth,calendarMonthsExpanded=false;
let renderCalendar,agendaRows; // calendar-view.js 里赋值
let updateNav=()=>{},updateCalendarExport=()=>{};

function communityDate(value){
  const date=/^\d{4}-\d{2}-\d{2}$/.test(value)?new Date(value+'T00:00:00Z'):null;
  return date&&!Number.isNaN(date.valueOf())&&date.toISOString().startsWith(value)?value:null;
}
function sheet(title,html){
  $('.calendar-management-eye')?.remove();
  $('#sheet-title').textContent=title;$('#sheet-content').innerHTML=html;
  if(!$('#sheet').open)$('#sheet').showModal();
  icons();
}
function closeSheet(){$('#sheet').close();}

function schoolEvents(){
  const activities=window.nativeCalendarActivities||[];
  return (window.nativeSchoolEvents||[]).filter(e=>!activities.some(a=>a.title===e.title&&a.date===e.date)).flatMap(e=>{
    const rows=[],day=new Date(e.date+'T12:00:00'),end=e.endDate||e.date;
    while(calendarDate(day)<=end&&rows.length<366){const date=calendarDate(day);rows.push({...e,id:`${e.id}:${date}`,date});day.setDate(day.getDate()+1);}
    return rows;
  });
}
function allCalendarEvents(){return [...(window.nativeHomeworkEvents||[]),...schoolEvents(),...(window.nativeCalendarActivities||[])];}
function exportCalendar(){host({action:'export',events:allCalendarEvents()});}
function shiftCalendarMonth(delta){
  const date=new Date(calendarYear+(calendarMonth<9?1:0),calendarMonth-1+delta,1),content=$('#content');
  calendarMonth=date.getMonth()+1;calendarYear=date.getFullYear()-(calendarMonth<9?1:0);
  content.classList.remove('calendar-slide-next','calendar-slide-prev');void content.offsetWidth;
  content.classList.add(delta>0?'calendar-slide-next':'calendar-slide-prev');
  renderCalendar();
  setTimeout(()=>content.classList.remove('calendar-slide-next','calendar-slide-prev'),320);
}

// 以下由 App 调用。
window.nativeAcademicConfigure=(config,navigation)=>{
  const app=$('.app'),first=!$('#content').childElementCount;
  for(const [key,value] of Object.entries(config.colors))app.style.setProperty(key,value);
  document.documentElement.style.background=config.colors['--base'];
  window.nativeAcademicPluginInstalled=false;
  window.nativeActivityPresetColors=config.activityPresetColors;
  window.nativeActivityColors=config.activityColors;
  window.nativeUndatedActivities=config.undatedActivities;
  window.nativeHomeworkEvents=config.homeworkEvents;
  window.nativeSchoolEvents=config.schoolEvents;
  window.nativeCalendarActivities=config.activities;
  window.calendarPendingColors={};
  if(first&&navigation)restoreNavigation(navigation);
  else if(!$('#sheet').open){const y=scrollY;renderCalendar();requestAnimationFrame(()=>scrollTo(0,y));}
  if(first)host({action:'tab',tab:'calendar'});
  requestAnimationFrame(()=>host({action:'rendered'}));
};
window.nativeAcademicEnsureContent=navigation=>{if(!$('#content').childElementCount&&navigation)restoreNavigation(navigation);};
window.nativeOpenCalendarDate=date=>{
  calendarSelectedDate=date;calendarMonth=Number(date.slice(5,7));calendarYear=Number(date.slice(0,4))-(calendarMonth<9?1:0);
  calendarSource='all';renderCalendar();saveAcademicNavigation();
};
window.academicHandleBack=()=>{if(!$('#sheet').open)return false;closeSheet();return true;};
window.saveAcademicNavigation=()=>host({action:'position',y:scrollY,month:calendarMonth,calendarYear,monthsExpanded:calendarMonthsExpanded,
  selectedDate:calendarSelectedDate,collapsed:calendarCollapsed,calendarSource});
function restoreNavigation(data){
  calendarMonth=data.month;calendarYear=data.calendarYear;calendarMonthsExpanded=data.monthsExpanded;
  calendarSelectedDate=data.selectedDate;calendarCollapsed=data.collapsed;calendarSource=data.calendarSource;
  renderCalendar();requestAnimationFrame(()=>scrollTo(0,data.y));
}

let positionTimer;
addEventListener('scroll',()=>{clearTimeout(positionTimer);positionTimer=setTimeout(saveAcademicNavigation,80);},{passive:true});
document.addEventListener('click',event=>{
  const activity=event.target.closest('[data-native-activity]');
  if(activity){activity.blur();if($('#sheet').open)closeSheet();saveAcademicNavigation();host({action:'edit-activity',activityId:activity.dataset.nativeActivity});}
},true);
$('#close-sheet').onclick=closeSheet;
document.addEventListener('DOMContentLoaded',()=>host({action:'ready'}));
