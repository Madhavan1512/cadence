/** Workspace templates and deterministic workspace analytics. No network or AI calls. */
import { localDateKey, isRoutineScheduledForDate, isRoutineDoneForDate, isHabitDueForDate, isHabitDoneForDate } from './planner.js';
export const WORKSPACE_SECTIONS = ['profile','routines','goals','habits','lifemix','journal','settings','modules'];

export function workspaceSectionsFromImport(data, { workspaceId, workspaceName } = {}) {
  let source = data;
  if (data?.format === 'cadence-account-export') {
    const workspaces = Array.isArray(data.workspaces)
      ? data.workspaces.filter(item => item && item.sections && typeof item.sections === 'object' && !Array.isArray(item.sections))
      : [];
    source = workspaces.find(item => item.workspaceId === workspaceId);
    if (!source && workspaceName) {
      const matchingNames = workspaces.filter(item => item.workspaceName === workspaceName);
      if (matchingNames.length === 1) source = matchingNames[0];
    }
    if (!source && workspaces.length === 1) source = workspaces[0];
    if (!source) {
      throw new Error(workspaces.length
        ? 'This account export has multiple workspaces. Switch to a workspace included in the export and try again.'
        : 'This account export contains no workspace data.');
    }
  }

  const sections = source?.sections || source;
  if (!sections || typeof sections !== 'object' || Array.isArray(sections)) {
    throw new Error('This is not a supported workspace export.');
  }
  const supportedSections = Object.fromEntries(
    Object.entries(sections).filter(([name]) => WORKSPACE_SECTIONS.includes(name))
  );
  if (!Object.keys(supportedSections).length) {
    throw new Error('This file contains no supported workspace sections.');
  }
  return supportedSections;
}

export const WORKSPACE_TEMPLATES = {
  balanced: {
    label: 'Balanced productivity', description: 'A flexible starting point for everyday planning.', persona: 'productivity',
    routines: [
      ['Morning planning','Personal','07:00','07:20','high'],
      ['Focus session','Work','09:00','10:30','high'],
      ['Movement break','Health','12:30','13:00','medium'],
      ['Daily review','Personal','18:00','18:15','low']
    ],
    goals: ['Build a consistent weekly routine'], habits: ['Plan tomorrow','Move for 20 minutes'],
    modules: ['projects','movement','family']
  },
  student: {
    label: 'Student', description: 'Study blocks, revision, assignments and healthy breaks.', persona: 'student',
    routines: [
      ['Plan study priorities','Learning','07:00','07:20','high'],
      ['Deep study session','Learning','09:00','10:30','high'],
      ['Revision / practice','Learning','11:00','12:00','high'],
      ['Movement break','Health','17:00','17:30','medium']
    ],
    goals: ['Finish a course or syllabus'], habits: ['Daily revision','Read for 20 minutes'],
    modules: ['subjects','projects','movement']
  },
  professional: {
    label: 'Professional', description: 'Focused work, meetings, growth and personal balance.', persona: 'professional',
    routines: [
      ['Plan the workday','Work','08:30','08:45','high'],
      ['Deep work block','Work','09:00','10:30','high'],
      ['Skill development','Learning','17:30','18:00','medium'],
      ['End-of-day review','Personal','18:15','18:30','low']
    ],
    goals: ['Make progress on a meaningful project'], habits: ['Review priorities','Take a movement break'],
    modules: ['projects','movement','family']
  },
  jobseeker: {
    label: 'Job seeker', description: 'Job applications, interview preparation and skill-building.', persona: 'jobseeker',
    routines: [
      ['Review job opportunities','Career','08:00','08:30','high'],
      ['Interview / coding practice','Learning','09:00','10:30','high'],
      ['Applications and follow-ups','Career','11:00','12:00','high'],
      ['Skill development','Learning','16:00','17:00','medium']
    ],
    goals: ['Prepare for target interviews','Complete a portfolio improvement'], habits: ['Practise interview skills','Review applications'],
    modules: ['subjects','projects','movement']
  }
};

const makeId = () => globalThis.crypto?.randomUUID?.() || `item-${Date.now()}-${Math.random().toString(16).slice(2)}`;

export function buildWorkspaceFromTemplate({ templateId='balanced', workspaceName='My workspace', startDate, enabledModules, existing={}, idFactory=makeId }={}) {
  const template = WORKSPACE_TEMPLATES[templateId] || WORKSPACE_TEMPLATES.balanced;
  const date = startDate || new Date().toISOString().slice(0,10);
  const modules = Array.isArray(enabledModules) ? enabledModules : template.modules;
  const preserve = (key, fallback) => Array.isArray(existing[key]) && existing[key].length ? existing[key] : fallback;
  const routineItems = template.routines.map(([title,category,startTime,endTime,priority]) => ({
    id:idFactory(), title, category, startDate:date, date, startTime, endTime,
    recurrence:'weekdays', priority, durationMinutes:60, completedDates:[], createdAt:new Date().toISOString()
  }));
  const goalItems = template.goals.map(title => ({ id:idFactory(), title, done:false, milestones:[], createdAt:new Date().toISOString() }));
  const habitItems = template.habits.map(title => ({ id:idFactory(), title, frequency:'daily', startDate:date, completedDates:[], createdAt:new Date().toISOString() }));
  const moduleData = { ...(existing.modules && typeof existing.modules==='object' ? existing.modules : {}), enabled:modules };
  for (const name of ['subjects','projects','movement','family']) if (!Array.isArray(moduleData[name])) moduleData[name]=[];
  return {
    profile:{ ...(existing.profile||{}), workspaceName:String(workspaceName||'My workspace').trim().slice(0,80), persona:template.persona, templateId, setupComplete:true, setupCompletedAt:new Date().toISOString() },
    settings:{ ...(existing.settings||{}), theme:existing.settings?.theme||'system', enabledModules:modules },
    routines:preserve('routines',routineItems), goals:preserve('goals',goalItems), habits:preserve('habits',habitItems), modules:moduleData
  };
}

export function goalProgress(goal) {
  if (!goal || typeof goal !== 'object') return 0;
  const milestones = Array.isArray(goal.milestones) ? goal.milestones : [];
  if (!milestones.length) return goal.done ? 100 : Math.max(0, Math.min(100, Number(goal.progress)||0));
  return Math.round(milestones.filter(x=>x.done).length / milestones.length * 100);
}

export function lifeMixSummary(lifeMix={}) {
  const targets=Array.isArray(lifeMix.targets)?lifeMix.targets:[];
  const logs=Array.isArray(lifeMix.logs)?lifeMix.logs:[];
  const now=new Date();
  const day=new Date(now.getFullYear(),now.getMonth(),now.getDate());
  const weekStart=new Date(day); weekStart.setDate(day.getDate()-((day.getDay()+6)%7));
  const weekEnd=new Date(weekStart); weekEnd.setDate(weekStart.getDate()+7);
  const categories=targets.map(t=>({
    id:t.id||null, title:String(t.title||'Other'),
    targetMinutes:Math.max(0,Number(t.hours)||0)*60,
    loggedMinutes:loggedNumber(logs,t,weekStart,weekEnd)
  }));
  const weekStartKey=`${weekStart.getFullYear()}-${String(weekStart.getMonth()+1).padStart(2,'0')}-${String(weekStart.getDate()).padStart(2,'0')}`;
  return { weekStart:weekStartKey, totalTargetMinutes:categories.reduce((n,x)=>n+x.targetMinutes,0), totalLoggedMinutes:categories.reduce((n,x)=>n+x.loggedMinutes,0), categories };
}

function loggedNumber(logs,target,start,end){
  const id=String(target.id||''); const title=String(target.title||'').toLowerCase();
  return logs.filter(x=>{
    const d=new Date(x.createdAt||0);
    return d>=start&&d<end && ((id&&x.targetId===id)||String(x.category||x.title||'').toLowerCase()===title);
  }).reduce((sum,x)=>sum+Math.max(0,Number(x.minutes)||0),0);
}


/** Seven local calendar days ending on referenceDate (inclusive). */
export function weeklyProgressSummary(routines=[], habits=[], referenceDate=new Date()) {
  const end = new Date(referenceDate.getFullYear(), referenceDate.getMonth(), referenceDate.getDate(), 12);
  const days = [];
  for (let offset=6; offset>=0; offset--) {
    const date = new Date(end);
    date.setDate(end.getDate()-offset);
    const key = localDateKey(date);
    const dueRoutines = (Array.isArray(routines)?routines:[]).filter(item=>isRoutineScheduledForDate(item,key));
    const doneRoutines = dueRoutines.filter(item=>isRoutineDoneForDate(item,key));
    const dueHabits = (Array.isArray(habits)?habits:[]).filter(item=>isHabitDueForDate(item,key));
    const doneHabits = dueHabits.filter(item=>isHabitDoneForDate(item,key));
    days.push({
      date:key,
      routineDue:dueRoutines.length,
      routineDone:doneRoutines.length,
      habitDue:dueHabits.length,
      habitDone:doneHabits.length,
      routinePercent:dueRoutines.length?Math.round(doneRoutines.length/dueRoutines.length*100):0,
      habitPercent:dueHabits.length?Math.round(doneHabits.length/dueHabits.length*100):0
    });
  }
  const totalDue=days.reduce((n,x)=>n+x.habitDue,0);
  const totalDone=days.reduce((n,x)=>n+x.habitDone,0);
  return { days, habitCompletionPercent:totalDue?Math.round(totalDone/totalDue*100):0 };
}


/** Keep long plan history readable by grouping daily aggregates into weighted seven-day buckets. */
export function groupInsightHistory(days=[], groupSize=7) {
  const rows=Array.isArray(days)?days:[];
  const size=Math.max(2,Math.min(14,Number(groupSize)||7));
  if(rows.length<=14) return rows.map(row=>({...row,label:String(row.date||'').slice(5)}));
  const groups=[];
  for(let index=0;index<rows.length;index+=size){
    const chunk=rows.slice(index,index+size);
    const routineDue=chunk.reduce((n,row)=>n+Math.max(0,Number(row.routineDue)||0),0);
    const routineDone=chunk.reduce((n,row)=>n+Math.max(0,Number(row.routineDone)||0),0);
    const habitDue=chunk.reduce((n,row)=>n+Math.max(0,Number(row.habitDue)||0),0);
    const habitDone=chunk.reduce((n,row)=>n+Math.max(0,Number(row.habitDone)||0),0);
    const first=String(chunk[0]?.date||'').slice(5),last=String(chunk.at(-1)?.date||'').slice(5);
    groups.push({date:chunk[0]?.date||'',label:first===last?first:`${first}–${last}`,routineDue,routineDone,habitDue,habitDone,
      routinePercent:routineDue?Math.round(100*routineDone/routineDue):0,
      habitPercent:habitDue?Math.round(100*habitDone/habitDue):0});
  }
  return groups;
}
