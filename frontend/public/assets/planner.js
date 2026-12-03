/** Deterministic, local-only planning helpers. All dates are interpreted in the user's local timezone. */
export function localDateKey(date = new Date()) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function minutesFromTime(value) {
  if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(String(value || ''))) return null;
  const [hours, minutes] = value.split(':').map(Number);
  return hours * 60 + minutes;
}

export function isRoutineScheduledForDate(item, dateKey) {
  if (!item || typeof item !== 'object') return false;
  const recurrence = item.recurrence || 'once';
  const start = item.startDate || item.date || null;
  const end = item.endDate || null;
  if (start && dateKey < start) return false;
  if (end && dateKey > end) return false;
  if (Array.isArray(item.skippedDates) && item.skippedDates.includes(dateKey)) return false;
  if (recurrence === 'daily') return true;
  if (recurrence === 'weekdays') {
    const day = new Date(`${dateKey}T12:00:00`).getDay();
    return day >= 1 && day <= 5;
  }
  if (recurrence === 'weekly') {
    const day = new Date(`${dateKey}T12:00:00`).getDay();
    const days = Array.isArray(item.daysOfWeek) && item.daysOfWeek.length
      ? item.daysOfWeek.map(Number) : [start ? new Date(`${start}T12:00:00`).getDay() : new Date(`${dateKey}T12:00:00`).getDay()];
    return days.includes(day);
  }
  return start ? start === dateKey : dateKey === localDateKey();
}

export function isRoutineDoneForDate(item, dateKey) {
  if ((item?.recurrence || 'once') === 'once') return Boolean(item?.done);
  return Array.isArray(item?.completedDates) && item.completedDates.includes(dateKey);
}

export function setRoutineDoneForDate(item, dateKey, done) {
  const next = { ...item };
  if ((next.recurrence || 'once') === 'once') next.done = Boolean(done);
  else {
    const dates = new Set(Array.isArray(next.completedDates) ? next.completedDates : []);
    if (done) dates.add(dateKey); else dates.delete(dateKey);
    next.completedDates = [...dates].sort();
  }
  return next;
}

export function isHabitDueForDate(habit, dateKey) {
  if (!habit || typeof habit !== 'object') return false;
  const start = habit.startDate || null;
  if (start && dateKey < start) return false;
  if (habit.endDate && dateKey > habit.endDate) return false;
  const frequency = habit.frequency || 'daily';
  const day = new Date(`${dateKey}T12:00:00`).getDay();
  if (frequency === 'weekdays') return day >= 1 && day <= 5;
  if (frequency === 'weekly') {
    const days = Array.isArray(habit.daysOfWeek) && habit.daysOfWeek.length
      ? habit.daysOfWeek.map(Number) : [start ? new Date(`${start}T12:00:00`).getDay() : day];
    return days.includes(day);
  }
  return true;
}

export function isHabitDoneForDate(habit, dateKey) {
  if (Array.isArray(habit?.completedDates)) return habit.completedDates.includes(dateKey);
  // Compatibility with old boolean habit records: treat their state as a check-in for today only.
  return Boolean(habit?.done) && dateKey === localDateKey();
}

export function setHabitDoneForDate(habit, dateKey, done) {
  const next = { ...habit };
  const dates = new Set(Array.isArray(next.completedDates) ? next.completedDates : []);
  if (done) dates.add(dateKey); else dates.delete(dateKey);
  next.completedDates = [...dates].sort();
  delete next.done;
  return next;
}

export function habitStreak(habit, endDateKey) {
  let streak = 0;
  const cursor = new Date(`${endDateKey}T12:00:00`);
  for (let i = 0; i < 370; i++) {
    const key = localDateKey(cursor);
    if (isHabitDueForDate(habit, key)) {
      if (!isHabitDoneForDate(habit, key)) break;
      streak++;
    }
    cursor.setDate(cursor.getDate() - 1);
  }
  return streak;
}

export function routineInterval(item) {
  const start = minutesFromTime(item?.startTime);
  let end = minutesFromTime(item?.endTime);
  if (start === null || end === null || end === start) return null;
  const overnight = end < start;
  if (overnight) end += 1440;
  return { start, end, overnight, durationMinutes: end - start };
}

export function findRoutineConflicts(items) {
  const normalized = (items || []).map((item, index) => ({
    index, ...routineInterval(item), title: item.title || 'Untitled'
  })).filter(x => Number.isFinite(x.start) && Number.isFinite(x.end));
  const conflicts = new Map();
  for (let i = 0; i < normalized.length; i++) {
    for (let j = i + 1; j < normalized.length; j++) {
      const a = normalized[i], b = normalized[j];
      // Compare circular local-day intervals so 23:30–01:00 conflicts with 00:30–02:00.
      const overlap = [-1440, 0, 1440].some(shift => Math.max(a.start, b.start + shift) < Math.min(a.end, b.end + shift));
      if (overlap) {
        const first = Math.min(a.index, b.index), second = Math.max(a.index, b.index);
        conflicts.set(`${first}:${second}`, {
          firstIndex: first, secondIndex: second,
          firstTitle: normalized.find(x => x.index === first)?.title,
          secondTitle: normalized.find(x => x.index === second)?.title
        });
      }
    }
  }
  return [...conflicts.values()];
}

export function buildRoutineScenario(items, dateKey, mode = 'balanced') {
  const selected = (items || []).map((item, index) => ({ item, index }))
    .filter(({ item }) => isRoutineScheduledForDate(item, dateKey) && !isRoutineDoneForDate(item, dateKey));
  const priorityWeight = { high: 0, medium: 1, low: 2 };
  selected.sort((a, b) => {
    if (mode === 'focus') return (priorityWeight[a.item.priority || 'medium'] ?? 1) - (priorityWeight[b.item.priority || 'medium'] ?? 1) || String(a.item.startTime || '').localeCompare(String(b.item.startTime || ''));
    if (mode === 'evening') return (priorityWeight[a.item.priority || 'medium'] ?? 1) - (priorityWeight[b.item.priority || 'medium'] ?? 1);
    if (mode === 'earlier') return String(a.item.startTime || '').localeCompare(String(b.item.startTime || ''));
    return (priorityWeight[a.item.priority || 'medium'] ?? 1) - (priorityWeight[b.item.priority || 'medium'] ?? 1) || String(a.item.title || '').localeCompare(String(b.item.title || ''));
  });
  let cursor = mode === 'earlier' ? 7 * 60 : mode === 'evening' ? 16 * 60 : 9 * 60;
  const result = [];
  for (const entry of selected) {
    const originalStart = minutesFromTime(entry.item.startTime);
    const originalEnd = minutesFromTime(entry.item.endTime);
    const duration = Math.max(15, Math.min(240, Number(entry.item.durationMinutes) || (originalStart !== null && originalEnd > originalStart ? originalEnd - originalStart : 30)));
    if (mode === 'balanced' && originalStart !== null && originalEnd > originalStart && originalStart >= cursor) cursor = originalStart;
    const start = cursor, end = start + duration;
    if (end > 23 * 60 + 45) break;
    result.push({ index: entry.index, id: entry.item.id || null, title: entry.item.title || 'Untitled', startTime: `${String(Math.floor(start / 60)).padStart(2, '0')}:${String(start % 60).padStart(2, '0')}`, endTime: `${String(Math.floor(end / 60)).padStart(2, '0')}:${String(end % 60).padStart(2, '0')}`, durationMinutes: duration, priority: entry.item.priority || 'medium' });
    cursor = end + 10;
  }
  return { date: dateKey, mode, items: result, omitted: selected.length - result.length };
}

/** Zero-download deterministic routine coach that audits today's workload, conflicts, habits, and Life Mix balance. */
export function analyzeAndRevitalizeDay({ routines = [], habits = [], goals = [], lifemix = {}, dateKey = localDateKey() } = {}) {
  const scheduled = (Array.isArray(routines) ? routines : [])
    .filter(item => isRoutineScheduledForDate(item, dateKey))
    .map(item => ({ ...item, ...(item.scheduleOverrides?.[dateKey] || {}) }));
  const completedRoutines = scheduled.filter(item => isRoutineDoneForDate(item, dateKey));
  const pendingRoutines = scheduled.filter(item => !isRoutineDoneForDate(item, dateKey));
  const conflicts = findRoutineConflicts(scheduled);
  const totalMinutes = scheduled.reduce((sum, item) => sum + (routineInterval(item)?.durationMinutes || 0), 0);
  const dueHabits = (Array.isArray(habits) ? habits : []).filter(h => isHabitDueForDate(h, dateKey));
  const pendingHabits = dueHabits.filter(h => !isHabitDoneForDate(h, dateKey));
  const activeGoals = (Array.isArray(goals) ? goals : []).filter(g => !g?.done);

  const targets = Array.isArray(lifemix?.targets) ? lifemix.targets : [];
  const logs = Array.isArray(lifemix?.logs) ? lifemix.logs : [];
  let topDeficit = null;
  for (const target of targets) {
    const targetMinutes = Math.max(0, Number(target.hours) || 0) * 60;
    if (targetMinutes <= 0) continue;
    const id = String(target.id || '');
    const title = String(target.title || '').toLowerCase();
    const logged = logs
      .filter(l => (id && l.targetId === id) || String(l.category || l.title || '').toLowerCase() === title)
      .reduce((sum, l) => sum + Math.max(0, Number(l.minutes) || 0), 0);
    const gap = Math.max(0, targetMinutes - logged);
    if (!topDeficit || gap > topDeficit.gapMinutes) {
      topDeficit = { title: String(target.title || 'Priority'), gapMinutes: gap, targetHours: Number(target.hours) || 0 };
    }
  }

  const highPriorityPending = pendingRoutines.filter(r => (r.priority || 'medium') === 'high');
  const scenario = buildRoutineScenario(routines, dateKey, 'focus');
  const highlights = [];
  if (conflicts.length) highlights.push(`Resolve ${conflicts.length} overlapping time block(s) so your calendar stays realistic.`);
  if (totalMinutes > 600) highlights.push(`Today has ${Math.round(totalMinutes / 6) / 10} h scheduled—protect recovery breaks or move low-priority tasks.`);
  if (highPriorityPending.length) highlights.push(`Lead with your top priority: "${highPriorityPending[0].title}".`);
  if (pendingHabits.length) highlights.push(`Lock in ${pendingHabits.length} remaining habit check-in(s), starting with "${pendingHabits[0].title}".`);
  if (topDeficit && topDeficit.gapMinutes > 0) highlights.push(`Life Mix needs ~${Math.round(topDeficit.gapMinutes / 6) / 10} h more in "${topDeficit.title}" to stay balanced.`);
  if (activeGoals.length && !pendingRoutines.length) highlights.push(`Schedule a 30-minute block toward your active goal: "${activeGoals[0].title}".`);
  if (!highlights.length) highlights.push('Your schedule is conflict-free and balanced. Stay consistent with your next planned block.');

  return {
    date: dateKey,
    scheduledCount: scheduled.length,
    completedCount: completedRoutines.length,
    plannedHours: Math.round(totalMinutes / 6) / 10,
    conflictCount: conflicts.length,
    pendingHabitCount: pendingHabits.length,
    topDeficit,
    suggestedSchedule: scenario,
    highlights
  };
}
