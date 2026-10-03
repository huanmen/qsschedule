const {test}=require('node:test');
const assert=require('node:assert/strict');
const M=require('./model.js');
test('cancelled classes are hidden while makeup classes remain',()=>{
  const s=M.initial(),rows=M.occurrences(s,'2026-10-02');
  assert.deepEqual(rows.map(c=>c.id),['c7','c8','c3']);
  assert.equal(rows.at(-1).room,'计算机楼 205');
  assert.equal(M.occurrences(s,'2026-10-02',{cancelled:true}).find(c=>c.id==='c9').status,'cancelled');
});
test('moved-out classes do not appear on their source day',()=>{
  const s=M.initial();s.exceptions.push({courseId:'c7',date:'2026-10-02',type:'moveOut'});
  assert.equal(M.occurrences(s,'2026-10-02').some(c=>c.id==='c7'),false);
});
test('holiday captions do not themselves cancel classes',()=>{
  const s=M.initial();assert.equal(M.holiday(s,'2026-10-02'),'国庆节');
  assert.ok(M.occurrences(s,'2026-10-02').length);assert.equal(M.holiday(s,'2026-10-08'),'');
});
test('apply and restore are reversible and protect later manual edits',()=>{
  const s=M.initial(),c=s.courses.find(c=>c.id==='c7');assert.ok(M.applyChange(s,'ch1'));
  assert.equal(c.room,'计算机楼 305');assert.ok(M.revertChange(s,'ch1'));assert.equal(c.room,'计算机楼 301');
  assert.ok(M.applyChange(s,'ch1'));c.room='手动修改';assert.equal(M.revertChange(s,'ch1'),false);assert.equal(c.room,'手动修改');
});
test('cross-month date and week calculation',()=>{
  const s=M.initial();assert.equal(M.addDays('2026-09-28',3),'2026-10-01');
  assert.equal(M.weekFor(s,'2026-10-02'),5);assert.equal(M.weekFor(s,'2026-10-05'),6);
});
test('conflicts require overlapping days, periods and teaching weeks',()=>{
  const s=M.initial(),c={...s.courses[0],id:'new'};assert.equal(M.conflicts(s,c).length,1);
  c.weeks=[20];assert.equal(M.conflicts(s,c).length,0);
});
test('activity sessions resolve by teaching week or exact date',()=>{
  const s=M.initial();
  assert.deepEqual(M.activitySessions(s,'2026-09-02').map(x=>x.activity.id),['a1']);
  assert.equal(M.activitySessions(s,'2026-09-09').length,0);
  assert.deepEqual(M.activitySessions(s,'2026-10-09').map(x=>x.session.id),['a2s1']);
  s.activities[1].added=false;assert.equal(M.activitySessions(s,'2026-10-09').length,0);
});
test('period sessions report overlapping courses; dated sessions do not',()=>{
  const s=M.initial();
  assert.deepEqual(M.sessionConflicts(s,{mode:'period',day:1,start:2,end:3,weeks:[5]}).map(c=>c.id),['c1']);
  assert.equal(M.sessionConflicts(s,{mode:'date',date:'2026-10-05'}).length,0);
});
test('version 1 saves migrate without losing courses',()=>{
  const old=M.initial();old.version=1;delete old.activities;old.courses[0].name='已改名';
  const next=M.migrate(old);assert.equal(next.version,2);assert.equal(next.courses[0].name,'已改名');assert.ok(next.activities.length);
});
