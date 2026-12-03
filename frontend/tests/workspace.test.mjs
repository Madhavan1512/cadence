import test from 'node:test';
import assert from 'node:assert/strict';
import { WORKSPACE_TEMPLATES, WORKSPACE_SECTIONS, buildWorkspaceFromTemplate, goalProgress, lifeMixSummary, weeklyProgressSummary, groupInsightHistory, workspaceSectionsFromImport } from '../public/assets/workspace.js';

test('workspace catalogue covers the target user profiles',()=>{
  assert.deepEqual(Object.keys(WORKSPACE_TEMPLATES).sort(),['balanced','jobseeker','professional','student']);
});

test('account export import selects the active workspace sections',()=>{
  const selected={profile:{workspaceName:'My workspace'},routines:[]};
  const other={profile:{workspaceName:'Other'},routines:[{title:'Other routine'}]};
  const result=workspaceSectionsFromImport({format:'cadence-account-export',workspaces:[
    {workspaceId:'active',workspaceName:'My workspace',sections:selected},
    {workspaceId:'other',workspaceName:'Other',sections:other}
  ]},{workspaceId:'active',workspaceName:'My workspace'});
  assert.deepEqual(result,selected);
});

test('account export import uses the sole workspace and rejects ambiguous workspaces',()=>{
  const sole={profile:{workspaceName:'Imported'},routines:[]};
  assert.deepEqual(workspaceSectionsFromImport({format:'cadence-account-export',workspaces:[
    {workspaceId:'source',workspaceName:'Imported',sections:sole}
  ]},{workspaceId:'destination'}),sole);
  assert.throws(()=>workspaceSectionsFromImport({format:'cadence-account-export',workspaces:[
    {workspaceId:'one',workspaceName:'One',sections:sole},
    {workspaceId:'two',workspaceName:'Two',sections:sole}
  ]},{workspaceId:'destination',workspaceName:'Destination'}),/multiple workspaces/);
});

test('workspace import rejects exports with no supported sections',()=>{
  assert.throws(()=>workspaceSectionsFromImport({format:'cadence-account-export',workspaces:[]}),/no workspace data/);
  assert.throws(()=>workspaceSectionsFromImport({schemaVersion:1,account:{email:'test@example.test'}}),/no supported workspace sections/);
  assert.deepEqual(workspaceSectionsFromImport({profile:{workspaceName:'My workspace'},unknown:true}),{profile:{workspaceName:'My workspace'}});
});

test('template creates profile, routines, goals, habits and selected modules',()=>{
  let id=0;
  const result=buildWorkspaceFromTemplate({templateId:'jobseeker',workspaceName:'Career workspace',startDate:'2026-12-02',enabledModules:['projects'],idFactory:()=>`id-${++id}`});
  assert.equal(result.profile.persona,'jobseeker');
  assert.equal(result.profile.setupComplete,true);
  assert.ok(result.routines.some(x=>x.title==='Interview / coding practice'));
  assert.ok(result.goals.length>0 && result.habits.length>0);
  assert.deepEqual(result.settings.enabledModules,['projects']);
  assert.deepEqual(result.modules.enabled,['projects']);
});

test('applying template preserves already populated user records',()=>{
  const existing={routines:[{id:'kept',title:'My routine'}],goals:[{id:'g',title:'My goal'}],habits:[{id:'h',title:'My habit'}],profile:{workspaceName:'Old name'}};
  const result=buildWorkspaceFromTemplate({templateId:'student',workspaceName:'New name',existing,idFactory:()=> 'new'});
  assert.equal(result.routines[0].id,'kept');
  assert.equal(result.goals[0].id,'g');
  assert.equal(result.habits[0].id,'h');
  assert.equal(result.profile.workspaceName,'New name');
});

test('goal progress uses milestone completion when milestones exist',()=>{
  assert.equal(goalProgress({done:false,milestones:[{done:true},{done:false},{done:true}]}),67);
  assert.equal(goalProgress({done:true,milestones:[]}),100);
});

test('Life Mix analytics totals only this local week',()=>{
  const now=new Date();
  const start=new Date(now.getFullYear(),now.getMonth(),now.getDate());
  start.setDate(start.getDate()-((start.getDay()+6)%7));
  const recent=new Date(start);recent.setDate(recent.getDate()+1);recent.setHours(12,0,0,0);
  const old=new Date(start);old.setDate(old.getDate()-1);
  const summary=lifeMixSummary({targets:[{id:'work',title:'Work',hours:10}],logs:[{targetId:'work',minutes:120,createdAt:recent.toISOString()},{targetId:'work',minutes:500,createdAt:old.toISOString()}]});
  assert.equal(summary.categories[0].loggedMinutes,120);
  assert.equal(summary.totalTargetMinutes,600);
});


test('weekly progress includes recurring routines and due habit check-ins across seven local days',()=>{
  const end=new Date(2026,11,2,12);
  const routines=[{recurrence:'daily',startDate:'2026-11-30',completedDates:['2026-11-30','2026-12-02']}];
  const habits=[{frequency:'weekdays',startDate:'2026-11-30',completedDates:['2026-11-30','2026-12-01','2026-12-02']}];
  const result=weeklyProgressSummary(routines,habits,end);
  assert.equal(result.days.length,7);
  assert.deepEqual(result.days.map(x=>x.date),['2026-11-26','2026-11-27','2026-11-28','2026-11-29','2026-11-30','2026-12-01','2026-12-02']);
  assert.equal(result.days.at(-1).routinePercent,100);
  assert.equal(result.days.at(-1).habitPercent,100);
  assert.equal(result.habitCompletionPercent,100);
});


test('7-day insight history remains daily while longer windows group into weighted weeks',()=>{
  const makeDays=(count)=>Array.from({length:count},(_,i)=>({date:`2026-10-${String(i+1).padStart(2,'0')}`,routineDue:2,routineDone:i%2?1:2,habitDue:4,habitDone:2,routinePercent:i%2?50:100,habitPercent:50}));
  assert.equal(groupInsightHistory(makeDays(7)).length,7);
  const thirty=groupInsightHistory(makeDays(30));
  assert.equal(thirty.length,5);
  assert.equal(thirty[0].routineDue,14);
  assert.equal(thirty[0].routineDone,11);
  assert.equal(thirty[0].routinePercent,79);
  assert.equal(groupInsightHistory(makeDays(90)).length,13);
});
