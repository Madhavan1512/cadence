import test from 'node:test';
import assert from 'node:assert/strict';
import { localDateKey, minutesFromTime, isRoutineScheduledForDate, isRoutineDoneForDate, setRoutineDoneForDate, findRoutineConflicts, buildRoutineScenario, isHabitDueForDate, isHabitDoneForDate, setHabitDoneForDate, habitStreak, routineInterval, analyzeAndRevitalizeDay } from '../public/assets/planner.js';

test('localDateKey uses local calendar fields', () => { assert.equal(localDateKey(new Date(2026, 11, 2, 23, 59)), '2026-12-02'); });
test('minutesFromTime validates and converts time', () => { assert.equal(minutesFromTime('09:30'), 570); assert.equal(minutesFromTime('24:00'), null); assert.equal(minutesFromTime('x'), null); });
test('recurrence handles once, daily and weekdays', () => { assert.equal(isRoutineScheduledForDate({ recurrence:'once', date:'2026-12-02' }, '2026-12-03'), false); assert.equal(isRoutineScheduledForDate({ recurrence:'daily', startDate:'2026-12-01' }, '2026-12-03'), true); assert.equal(isRoutineScheduledForDate({ recurrence:'weekdays' }, '2026-12-05'), false); assert.equal(isRoutineScheduledForDate({ recurrence:'weekdays' }, '2026-12-04'), true); });
test('recurring completion is tracked per date', () => { const item={ recurrence:'daily', completedDates:['2026-12-01'] }; assert.equal(isRoutineDoneForDate(item,'2026-12-02'),false); const next=setRoutineDoneForDate(item,'2026-12-02',true); assert.deepEqual(next.completedDates,['2026-12-01','2026-12-02']); assert.equal(isRoutineDoneForDate(next,'2026-12-02'),true); });
test('conflict detection reports simple and nested overlapping blocks', () => { const conflicts=findRoutineConflicts([{title:'A',startTime:'09:00',endTime:'12:00'},{title:'B',startTime:'09:30',endTime:'10:00'},{title:'C',startTime:'10:30',endTime:'11:00'},{title:'D',startTime:'12:00',endTime:'12:30'}]); assert.equal(conflicts.length,2); assert.deepEqual(conflicts.map(x=>x.secondTitle),['B','C']); });
test('routine scenario schedules incomplete tasks and respects a deterministic output', () => { const items=[{id:'a',title:'Study',date:'2026-12-02',startTime:'10:00',endTime:'11:00',priority:'high'},{id:'b',title:'Walk',date:'2026-12-02',durationMinutes:30,priority:'low',done:false},{id:'c',title:'Done',date:'2026-12-02',done:true}]; const out=buildRoutineScenario(items,'2026-12-02','earlier'); assert.equal(out.items.length,2); assert.equal(out.items[0].startTime,'07:00'); assert.equal(out.items[1].startTime,'07:40'); });

test('habit check-ins are date-specific and streaks skip non-due days', () => {
  const habit = { frequency: 'weekdays', startDate: '2026-11-30', completedDates: ['2026-11-30','2026-12-01','2026-12-02'] };
  assert.equal(isHabitDueForDate(habit, '2026-12-05'), false);
  assert.equal(isHabitDoneForDate(habit, '2026-12-02'), true);
  assert.equal(isHabitDoneForDate(habit, '2026-12-03'), false);
  assert.equal(habitStreak(habit, '2026-12-02'), 3);
  const next = setHabitDoneForDate(habit, '2026-12-03', true);
  assert.equal(isHabitDoneForDate(next, '2026-12-03'), true);
});

test('legacy undated one-off routines appear today rather than every future day', () => {
  const today = localDateKey();
  const tomorrow = new Date(); tomorrow.setDate(tomorrow.getDate()+1);
  assert.equal(isRoutineScheduledForDate({ title: 'Legacy item' }, today), true);
  assert.equal(isRoutineScheduledForDate({ title: 'Legacy item' }, localDateKey(tomorrow)), false);
});


test('overnight routines have a next-day duration and detect midnight conflicts', () => {
  const interval = routineInterval({ startTime:'23:00', endTime:'01:00' });
  assert.equal(interval.overnight, true);
  assert.equal(interval.durationMinutes, 120);
  const conflicts = findRoutineConflicts([
    { title:'Night shift', startTime:'23:00', endTime:'01:00' },
    { title:'Early task', startTime:'00:30', endTime:'02:00' },
    { title:'After shift', startTime:'02:00', endTime:'03:00' }
  ]);
  assert.deepEqual(conflicts.map(x => [x.firstIndex,x.secondIndex]), [[0,1]]);
});

test('recurrence supports skipped dates and end dates', () => {
  const routine={recurrence:'daily',startDate:'2026-12-01',endDate:'2026-12-05',skippedDates:['2026-12-03']};
  assert.equal(isRoutineScheduledForDate(routine,'2026-12-02'),true);
  assert.equal(isRoutineScheduledForDate(routine,'2026-12-03'),false);
  assert.equal(isRoutineScheduledForDate(routine,'2026-12-06'),false);
  assert.equal(isHabitDueForDate({frequency:'daily',startDate:'2026-12-01',endDate:'2026-12-05'},'2026-12-06'),false);
});

test('analyzeAndRevitalizeDay detects conflicts, habit gaps, Life Mix deficits and proposes focus schedule', () => {
  const out = analyzeAndRevitalizeDay({
    dateKey: '2026-12-03',
    routines: [
      { id: 'r1', title: 'Deep Work', date: '2026-12-03', startTime: '09:00', endTime: '11:00', priority: 'high' },
      { id: 'r2', title: 'Calls', date: '2026-12-03', startTime: '10:00', endTime: '11:00', priority: 'low' }
    ],
    habits: [{ title: 'Hydrate', frequency: 'daily', completedDates: [] }],
    goals: [{ title: 'Ship v1', done: false }],
    lifemix: { targets: [{ id: 't1', title: 'Learning', hours: 5 }], logs: [{ targetId: 't1', minutes: 60 }] }
  });
  assert.equal(out.conflictCount, 1);
  assert.equal(out.pendingHabitCount, 1);
  assert.equal(out.topDeficit.title, 'Learning');
  assert.equal(out.suggestedSchedule.items.length, 2);
  assert.ok(out.highlights.length >= 3);
});
