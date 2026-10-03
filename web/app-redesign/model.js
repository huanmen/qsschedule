/* All names, courses and changes below are synthetic. No phone data is read. */
(function (root) {
  'use strict';
  const PALETTE = ['#2e8b6f','#3a7cb8','#c08a2d','#7a6bc6','#5273b8','#c96a57','#7c9a3d','#3d9e96'];
  const PERIODS = [['08:20','09:05'],['09:15','10:00'],['10:20','11:05'],['11:15','12:00'],['12:20','13:05'],['13:15','14:00'],['14:30','15:15'],['15:25','16:10'],['16:30','17:15'],['17:25','18:10'],['19:00','19:45'],['19:55','20:40'],['20:50','21:35']];
  const iso = d => `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;
  const parse = s => new Date(`${s}T12:00:00`);
  const addDays = (s,n) => { const d=parse(s); d.setDate(d.getDate()+n); return iso(d); };
  const daysBetween = (a,b) => Math.round((parse(b)-parse(a))/86400000);
  const range=(a,b)=>Array.from({length:b-a+1},(_,i)=>a+i);
  function initialActivities() {
    return [
      {id:'a1',name:'社团例会',note:'带上本周活动策划',color:PALETTE[3],added:true,sessions:[
        {id:'a1s1',mode:'period',day:3,start:11,end:12,weeks:range(1,18).filter(w=>w%2),location:'学生活动中心 302'}]},
      {id:'a2',name:'读书分享会',note:'主题：城市与记忆',color:PALETTE[5],added:true,sessions:[
        {id:'a2s1',mode:'date',date:'2026-10-09',allDay:false,from:'18:30',to:'20:00',location:'图书馆一楼'},
        {id:'a2s2',mode:'date',date:'2026-10-16',allDay:false,from:'18:30',to:'20:00',location:'图书馆一楼'}]}
    ];
  }
  function initial() {
    const courses = [
      ['c1','高等数学','林老师','理工楼 A201',1,1,2,0],
      ['c2','大学英语','陈老师','文科楼 B302',1,5,6,1],
      ['c3','程序设计基础','吴老师','计算机楼 203',2,3,4,3],
      ['c4','大学物理','许老师','理工楼 A305',3,1,2,2],
      ['c5','体育','王老师','田径场',3,7,8,6],
      ['c6','中国近现代史纲要','李老师','文科楼 B201',4,3,4,5],
      ['c7','数据结构','郑老师','计算机楼 301',5,1,2,0],
      ['c8','设计思维','赵老师','美术楼 202',5,5,6,3],
      ['c9','大学英语听说','陈老师','文科楼 B203',5,3,4,1]
    ].map(([id,name,teacher,room,day,start,end,color])=>({id,name,teacher,room,day,start,end,color:PALETTE[color],weeks:Array.from({length:18},(_,i)=>i+1),credit:2,nature:'必修',assessment:'考试',note:''}));
    return {version:2,activities:initialActivities(),semester:'2026–2027 学年 · 秋季',startDate:'2026-08-31',totalWeeks:20,courses,
      exceptions:[{id:'e1',courseId:'c9',date:'2026-10-02',type:'cancel',note:'合成停课示例'}, {id:'e2',courseId:'c3',date:'2026-10-02',type:'makeup',start:7,end:8,room:'计算机楼 205',note:'合成补课示例'}],
      events:[{id:'national',name:'国庆节',start:'2026-10-01',end:'2026-10-07',note:'',kind:'holiday',added:true,adjust:'yes',makeups:[{from:'2026-10-07',to:'2026-10-10'}]}, {id:'sports',name:'校运动会',start:'2026-11-12',end:'2026-11-13',note:'停课两天',kind:'activity',added:false}, {id:'newyear',name:'元旦',start:'2027-01-01',end:'2027-01-03',note:'放假范围为预计，待学校公布',kind:'holiday',added:false,adjust:'pending',makeups:[]}, {id:'exam',name:'期末考试周',start:'2027-01-04',end:'2027-01-15',note:'',kind:'activity',added:false}],
      prefs:{palette:'soda',fontMode:'default',glassTier:'full',inkMut:null,inkFaint:null,amap:false,presets:[...PALETTE],theme:'light',home:'today',last:'today',weekend:'all',reminders:true,minutes:15,display:'popup',background:'scene',motion:true,font:100,functional:76,content:82,blur:18,cardBlur:12,widget:20,widgetGlass:45,carousel:false,interval:60,imageIndex:0,positionX:50,positionY:50,images:[],sync:false,syncHours:2,ink:null},
      reminders:{c1:{minutes:null,message:''},c7:{minutes:10,message:'带实验报告'}},changes:[{id:'ch1',courseId:'c7',field:'room',before:'计算机楼 301',after:'计算机楼 305',status:'pending'}],snapshots:[]};
  }
  function migrate(saved) {
    if(!saved||typeof saved!=='object') return initial();
    if(saved.version===1){saved.version=2;saved.activities=initialActivities();}
    if(saved.version===2){const d=initial().prefs;for(const k of Object.keys(d))if(!(k in saved.prefs))saved.prefs[k]=d[k];}
    return saved.version===2?saved:initial();
  }
  function weekFor(state,date) {return Math.floor(daysBetween(state.startDate,date)/7)+1;}
  function occurrences(state,date,{cancelled=false}={}) {
    const day = parse(date).getDay() || 7, week=weekFor(state,date);
    const out=state.courses.filter(c=>c.day===day&&c.weeks.includes(week)).map(c=>({...c,date,status:'regular',key:`${c.id}:${date}`}));
    for (const e of state.exceptions.filter(x=>x.date===date)) {
      if (e.type==='cancel'||e.type==='moveOut') {
        const c=out.find(x=>x.id===e.courseId); if(c) c.status='cancelled';
      } else {
        const c=state.courses.find(x=>x.id===e.courseId);
        if(c) out.push({...c,...e,id:c.id,date,status:e.type,key:e.id,start:e.start??c.start,end:e.end??c.end});
      }
    }
    return out.filter(c=>cancelled||c.status!=='cancelled').sort((a,b)=>a.start-b.start);
  }
  function holiday(state,date) {return state.events.filter(e=>e.kind==='holiday'&&e.start<=date&&e.end>=date).map(e=>e.name).join(' · ');}
  function applyChange(state,id) {
    const change=state.changes.find(c=>c.id===id),course=state.courses.find(c=>c.id===change?.courseId);
    if(!course||!change) return false;
    if(course[change.field]!==change.before) return false;
    course[change.field]=change.after; change.status='applied'; return true;
  }
  function revertChange(state,id) {
    const change=state.changes.find(c=>c.id===id),course=state.courses.find(c=>c.id===change?.courseId);
    if(!course||!change||course[change.field]!==change.after) return false;
    course[change.field]=change.before; change.status='reverted'; return true;
  }
  function activitySessions(state,date) {
    const day=parse(date).getDay()||7, week=weekFor(state,date), out=[];
    for(const a of state.activities||[]) { if(a.added===false) continue;
      for(const s of a.sessions) {
        const hit=s.mode==='period'?s.day===day&&s.weeks.includes(week):s.date===date;
        if(hit) out.push({activity:a,session:s,key:`${a.id}:${s.id}:${date}`});
      }
    }
    return out.sort((x,y)=>(x.session.start||0)-(y.session.start||0));
  }
  function sessionConflicts(state,session) {
    if(session.mode!=='period') return [];
    return state.courses.filter(c=>c.day===session.day&&c.start<=session.end&&c.end>=session.start&&c.weeks.some(w=>session.weeks.includes(w)));
  }
  function conflicts(state,course) {return state.courses.filter(c=>c.id!==course.id&&c.day===course.day&&c.start<=course.end&&c.end>=course.start&&c.weeks.some(w=>course.weeks.includes(w)));}
  const api={PALETTE,PERIODS,range,initial,migrate,activitySessions,sessionConflicts,iso,parse,addDays,daysBetween,weekFor,occurrences,holiday,applyChange,revertChange,conflicts};
  if(typeof module!=='undefined') module.exports=api; else root.ScheduleModel=api;
})(typeof window!=='undefined'?window:globalThis);
