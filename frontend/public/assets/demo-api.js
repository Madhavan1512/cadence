import { localDateKey, isRoutineScheduledForDate, isRoutineDoneForDate, isHabitDueForDate, isHabitDoneForDate } from './planner.js';
import { WORKSPACE_SECTIONS, buildWorkspaceFromTemplate } from './workspace.js';

const STORAGE_KEY = 'cadence_static_demo_v1';

export function isStaticDemoMode() {
  const configured = document.querySelector('meta[name="cadence-api-base"]')?.content?.trim();
  if (configured) return false;
  if (new URLSearchParams(location.search).get('demo') === '1') return true;
  if (location.hostname.endsWith('.github.io') || location.protocol === 'file:') return true;
  return sessionStorage.getItem('cadence_demo_active') === '1';
}

function loadStore() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed && Array.isArray(parsed.workspaces) && parsed.workspaces.length) return parsed;
    }
  } catch { }

  const today = localDateKey();
  const built = buildWorkspaceFromTemplate({ templateId: 'balanced', workspaceName: 'My workspace', startDate: today });
  built.goals[0].milestones = [
    { id: 'demo-m1', title: 'Set 3 core daily blocks', done: true, createdAt: new Date().toISOString() },
    { id: 'demo-m2', title: 'Log 1 week of Life Mix balance', done: false, createdAt: new Date().toISOString() }
  ];
  const initial = {
    activeConsent: false,
    workspaces: [{
      id: '11111111-1111-4111-8111-111111111111',
      name: 'My workspace',
      default: true,
      createdAt: new Date().toISOString(),
      sections: {
        profile: built.profile,
        routines: built.routines,
        goals: built.goals,
        habits: built.habits,
        lifemix: {
          targets: [
            { id: 'mix-work', title: 'Work', hours: 25 },
            { id: 'mix-health', title: 'Health', hours: 6 },
            { id: 'mix-learning', title: 'Learning', hours: 7 }
          ],
          logs: [
            { id: 'log-1', targetId: 'mix-work', title: 'Deep work sprint', minutes: 180, createdAt: new Date().toISOString() },
            { id: 'log-2', targetId: 'mix-health', title: 'Morning walk', minutes: 45, createdAt: new Date().toISOString() }
          ]
        },
        journal: [
          { id: 'j-1', title: 'Welcome to Cadence static preview. Everything you edit here stays privately in this browser.', createdAt: new Date().toISOString() }
        ],
        settings: built.settings,
        modules: built.modules
      }
    }],
    tickets: []
  };
  saveStore(initial);
  return initial;
}

function saveStore(store) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(store));
}

export function exportDemoAccountJson() {
  const store = loadStore();
  return {
    format: 'cadence-account-export',
    schemaVersion: 1,
    exportedAt: new Date().toISOString(),
    account: { displayName: 'Preview User', email: 'browser-preview@local' },
    workspaces: store.workspaces.map(w => ({
      schemaVersion: 1,
      workspaceId: w.id,
      workspaceName: w.name,
      sections: w.sections
    }))
  };
}

const DEMO_ENTITLEMENTS = {
  planCode: 'LOCAL_PREVIEW',
  planName: 'Static Browser Preview',
  accessTier: 'PRO',
  tier: 'PRO',
  maxWorkspaces: 5,
  maxActiveDevices: 1,
  maxRoutines: 200,
  maxGoals: 100,
  maxHabits: 100,
  maxLifeMixCategories: 40,
  fullModules: true,
  routineLab: true,
  routineLabModes: ['balanced', 'focus', 'earlier', 'evening'],
  advancedInsights: true,
  crossWorkspaceInsights: true,
  insightHistoryDays: 30,
  dataExport: true,
  aiModelChoice: 'DEVICE_COMPATIBILITY',
  aiModelChoiceIndependentOfPlan: true,
  showUpgradePrompt: false
};

export async function demoApi(path, options = {}) {
  sessionStorage.setItem('cadence_demo_active', '1');
  const method = (options.method || 'GET').toUpperCase();
  const [cleanPath, queryStr = ''] = path.split('?');
  const params = new URLSearchParams(queryStr);
  const body = options.body ? JSON.parse(options.body) : {};
  const store = loadStore();

  if (cleanPath === '/api/auth/csrf') return { token: 'static-demo-csrf' };
  if (cleanPath === '/api/auth/me') {
    return { id: 'demo-user', name: 'Preview User', email: 'browser-preview@local', role: 'CUSTOMER', mfaEnabled: false, mfaSetupRequired: false, demoMode: true };
  }
  if (cleanPath === '/api/auth/logout') {
    sessionStorage.removeItem('cadence_demo_active');
    return { message: 'Left static preview.' };
  }
  if (cleanPath === '/api/auth/devices') {
    return [{ id: 'demo-device', label: navigator.userAgent.slice(0, 80) || 'This browser', lastSeenAt: new Date().toISOString(), current: true }];
  }
  if (cleanPath === '/api/auth/passkeys') return [];
  if (cleanPath === '/api/auth/privacy-summary') {
    return { termsAcceptedAt: new Date().toISOString(), accountCreatedAt: new Date().toISOString(), marketingConsentGranted: Boolean(store.activeConsent) };
  }
  if (cleanPath === '/api/auth/marketing-consent' && method === 'PUT') {
    store.activeConsent = Boolean(body.marketingConsent);
    saveStore(store);
    return { marketingConsentGranted: store.activeConsent, message: 'Preference saved in this browser preview.' };
  }
  if (cleanPath === '/api/auth/account' && method === 'DELETE') {
    localStorage.removeItem(STORAGE_KEY);
    sessionStorage.removeItem('cadence_demo_active');
    return null;
  }

  if (cleanPath === '/api/billing/subscription') {
    return { plan: 'LOCAL_PREVIEW', planName: 'Static Browser Preview', status: 'DEMO', pricePaise: 0, currency: 'INR', billingMonths: 0, canUsePaidFeatures: true };
  }
  if (cleanPath === '/api/billing/entitlements') return DEMO_ENTITLEMENTS;
  if (cleanPath === '/api/billing/checkout' || cleanPath === '/api/billing/sync' || cleanPath === '/api/billing/cancel') {
    throw new Error('Payments are disabled on the free static GitHub Pages preview.');
  }

  if (cleanPath === '/api/workspaces' && method === 'GET') {
    return { items: store.workspaces.map(w => ({ id: w.id, name: w.name, default: Boolean(w.default), createdAt: w.createdAt })), entitlements: DEMO_ENTITLEMENTS };
  }
  if (cleanPath === '/api/workspaces' && method === 'POST') {
    const name = String(body.name || '').trim() || 'New workspace';
    const built = buildWorkspaceFromTemplate({ templateId: 'balanced', workspaceName: name, startDate: localDateKey() });
    const created = {
      id: globalThis.crypto?.randomUUID?.() || `ws-${Date.now()}`,
      name,
      default: false,
      createdAt: new Date().toISOString(),
      sections: { profile: built.profile, routines: built.routines, goals: built.goals, habits: built.habits, lifemix: { targets: [], logs: [] }, journal: [], settings: built.settings, modules: built.modules }
    };
    store.workspaces.push(created);
    saveStore(store);
    return { id: created.id, name: created.name, default: false };
  }
  if (cleanPath === '/api/workspaces/advanced-insights') {
    const ws = store.workspaces.find(w => w.id === params.get('workspaceId')) || store.workspaces[0];
    const routines = ws.sections.routines || [];
    const habits = ws.sections.habits || [];
    const endStr = params.get('endDate') || localDateKey();
    const end = new Date(`${endStr}T12:00:00`);
    const days = [];
    let rDueTotal = 0, rDoneTotal = 0, hDueTotal = 0, hDoneTotal = 0;
    for (let offset = 29; offset >= 0; offset--) {
      const d = new Date(end); d.setDate(end.getDate() - offset);
      const key = localDateKey(d);
      const rDue = routines.filter(x => isRoutineScheduledForDate(x, key));
      const rDone = rDue.filter(x => isRoutineDoneForDate(x, key)).length;
      const hDue = habits.filter(x => isHabitDueForDate(x, key));
      const hDone = hDue.filter(x => isHabitDoneForDate(x, key)).length;
      rDueTotal += rDue.length; rDoneTotal += rDone; hDueTotal += hDue.length; hDoneTotal += hDone;
      days.push({
        date: key, routineDue: rDue.length, routineDone: rDone, habitDue: hDue.length, habitDone: hDone,
        routinePercent: rDue.length ? Math.round(100 * rDone / rDue.length) : 0,
        habitPercent: hDue.length ? Math.round(100 * hDone / hDue.length) : 0
      });
    }
    return {
      workspaceId: ws.id, endDate: endStr, historyDays: 30, days,
      routineCompletionPercent: rDueTotal ? Math.round(100 * rDoneTotal / rDueTotal) : 0,
      habitCompletionPercent: hDueTotal ? Math.round(100 * hDoneTotal / hDueTotal) : 0
    };
  }
  if (cleanPath === '/api/workspaces/cross-workspace-insights') {
    const dateKey = params.get('date') || localDateKey();
    return {
      date: dateKey,
      workspaces: store.workspaces.map(ws => {
        const r = (ws.sections.routines || []).filter(x => isRoutineScheduledForDate(x, dateKey));
        const h = (ws.sections.habits || []).filter(x => isHabitDueForDate(x, dateKey));
        const g = ws.sections.goals || [];
        return {
          workspaceId: ws.id, name: ws.name,
          routinesDue: r.length, routinesDone: r.filter(x => isRoutineDoneForDate(x, dateKey)).length,
          goals: g.length, goalsDone: g.filter(x => x.done).length,
          habitsDue: h.length, habitsDone: h.filter(x => isHabitDoneForDate(x, dateKey)).length
        };
      })
    };
  }

  if (cleanPath.startsWith('/api/workspaces/')) {
    const parts = cleanPath.split('/').slice(3);
    const ws = store.workspaces.find(w => w.id === parts[0]) || store.workspaces[0];
    if (parts.length === 1 && method === 'PATCH') {
      ws.name = String(body.name || ws.name).trim().slice(0, 80);
      saveStore(store);
      return { message: 'Workspace renamed.' };
    }
    if (parts.length === 2) {
      const target = parts[1];
      if (target === 'import' && method === 'POST') {
        const sections = body.sections || {};
        for (const key of Object.keys(sections)) {
          if (WORKSPACE_SECTIONS.includes(key)) ws.sections[key] = sections[key];
        }
        saveStore(store);
        return { message: 'Workspace imported locally.' };
      }
      if (WORKSPACE_SECTIONS.includes(target)) {
        if (method === 'GET') return { workspaceId: ws.id, section: target, data: ws.sections[target] ?? (target === 'lifemix' ? { targets: [], logs: [] } : []) };
        if (method === 'PUT') {
          ws.sections[target] = body.data ?? body;
          saveStore(store);
          return { workspaceId: ws.id, section: target, data: ws.sections[target] };
        }
      }
    }
  }

  if (cleanPath === '/api/tickets') {
    if (method === 'GET') return store.tickets || [];
    if (method === 'POST') {
      const t = { id: `demo-t-${Date.now()}`, subject: body.subject || 'Feedback', status: 'OPEN', created_at: new Date().toISOString() };
      store.tickets = [t, ...(store.tickets || [])];
      saveStore(store);
      return { id: t.id, status: 'OPEN', message: 'Saved in browser preview (no live support backend attached).' };
    }
  }

  return {};
}
