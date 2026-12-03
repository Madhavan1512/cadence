#!/usr/bin/env python3
"""Browser-level workspace smoke test with a mocked API; never contacts real services."""
from __future__ import annotations
import json, os
from pathlib import Path
from threading import Thread
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / 'frontend' / 'public'
WORKSPACE_ID = '11111111-1111-4111-8111-111111111111'
STORE = {
    'profile': {}, 'routines': [], 'goals': [], 'habits': [],
    'lifemix': {'targets': [], 'logs': []}, 'journal': [],
    'settings': {}, 'modules': {}
}
ENTITLEMENTS = {
    'planCode': 'PLUS_MONTHLY', 'accessTier': 'PLUS', 'tier': 'PLUS',
    'maxWorkspaces': 4, 'maxActiveDevices': 3, 'maxRoutines': 200,
    'maxGoals': 100, 'maxHabits': 100, 'maxLifeMixCategories': 25,
    'fullModules': True, 'routineLab': True,
    'routineLabModes': ['balanced','focus','earlier','evening'],
    'advancedInsights': True, 'crossWorkspaceInsights': False,
    'dataExport': True, 'aiModelChoice': 'DEVICE_COMPATIBILITY',
    'showUpgradePrompt': False
}

class QuietHandler(SimpleHTTPRequestHandler):
    def do_GET(self):
        # Keep mocked API requests same-origin so CI does not depend on CORS/PNA behaviour.
        if self.path.split('?',1)[0] == '/app.html':
            html=(PUBLIC/'app.html').read_text(encoding='utf-8')
            html=html.replace('<head>','<head><meta name="cadence-api-base" content="http://127.0.0.1:18080">',1)
            body=html.encode('utf-8')
            self.send_response(200); self.send_header('Content-Type','text/html; charset=utf-8')
            self.send_header('Content-Length',str(len(body))); self.end_headers(); self.wfile.write(body)
            return
        return super().do_GET()
    def log_message(self, *_args): pass

class StaticServer(ThreadingHTTPServer):
    daemon_threads = True


def main():
    os.chdir(PUBLIC)
    server = StaticServer(('127.0.0.1', 18080), QuietHandler)
    Thread(target=server.serve_forever, daemon=True).start()
    try:
        with sync_playwright() as p:
            launch_options={'headless':True,'args':['--no-sandbox']}
            if Path('/usr/bin/chromium').exists(): launch_options['executable_path']='/usr/bin/chromium'
            browser = p.chromium.launch(**launch_options)
            page = browser.new_page(viewport={'width':1440,'height':1000})
            errors=[]
            page.on('pageerror', lambda error: errors.append(str(error)))

            def handle(route):
                req=route.request; url=req.url; path=url.split('/api/',1)[-1].split('?',1)[0]
                method=req.method
                status=200; data={}; headers={'Cache-Control':'no-store'}
                if method=='OPTIONS':
                    route.fulfill(status=204,headers=headers,body=''); return
                if path=='auth/me': data={'id':'test-user','name':'Test User','email':'test@example.invalid','role':'CUSTOMER'}
                elif path=='auth/csrf': data={'token':'test-csrf'}
                elif path=='auth/devices': data=[]
                elif path=='workspaces' and method=='GET': data={'items':[{'id':WORKSPACE_ID,'name':'My workspace','default':True}],'entitlements':ENTITLEMENTS}
                elif path.startswith('workspaces/advanced-insights'):
                    from datetime import date, timedelta
                    end=date.today(); days=[]
                    for offset in range(6,-1,-1):
                        day=end-timedelta(days=offset)
                        days.append({'date':day.isoformat(),'routineDue':2,'routineDone':1,'habitDue':2,'habitDone':1,'routinePercent':50,'habitPercent':50})
                    data={'workspaceId':WORKSPACE_ID,'endDate':end.isoformat(),'days':days,'routineCompletionPercent':50,'habitCompletionPercent':50}
                elif path.startswith('workspaces/cross-workspace-insights'):
                    data={'date':'2026-12-02','workspaces':[]}
                elif path.startswith('workspaces/'):
                    bits=path.split('/')
                    # /workspaces/{id}/{section}
                    if len(bits)==2 and method=='PATCH': data={'message':'Workspace renamed.'}
                    elif len(bits)>=3:
                        section=bits[2]
                        if section=='import' and method=='POST': data={'message':'Imported'}
                        elif section=='export' and method=='GET': data={'schemaVersion':1,'sections':STORE}
                        elif method=='GET': data={'workspaceId':WORKSPACE_ID,'section':section,'data':STORE.get(section,[])}
                        elif method=='PUT':
                            payload=req.post_data_json or {}; STORE[section]=payload.get('data',payload); data={'workspaceId':WORKSPACE_ID,'section':section,'data':STORE[section]}
                    else: data={'message':'Workspace route'}
                elif path=='billing/subscription': data={'plan':'PLUS_MONTHLY','planName':'Plus Monthly','status':'ACTIVE','trialAlreadyUsed':True,'pricePaise':39900,'currency':'INR','billingMonths':1}
                elif path=='billing/entitlements': data=ENTITLEMENTS
                elif path=='billing/upgrade-prompt-seen' and method=='POST': data={'message':'Preference saved.'}
                elif path=='workspace/export' and method=='GET': data={'schemaVersion':1,'sections':STORE}
                elif path.startswith('tickets') and method=='GET': data=[]
                elif path.startswith('tickets') and method=='POST': status=201; data={'id':'ticket-1','subject':'test'}
                else: data={'message':'Mock endpoint not configured for test: '+method+' '+path}
                body='' if status==204 else json.dumps(data)
                route.fulfill(status=status,headers={**headers,'Content-Type':'application/json'},body=body)

            page.route('**/api/**', handle)
            page.goto('http://127.0.0.1:18080/app.html', wait_until='domcontentloaded')
            page.wait_for_selector('#workspace-composer')
            page.locator('input[name="templateId"][value="student"]').check()
            page.locator('#workspace-composer input[name="workspaceName"]').fill('Student test space')
            page.locator('#workspace-composer select[name="theme"]').select_option('dark')
            page.locator('#workspace-composer button[type="submit"]').click()
            page.wait_for_selector('#view-title:text("Overview")')
            page.wait_for_selector('.workspace-shortcuts')
            assert page.locator('.workspace-shortcuts a[data-view-link]').count() >= 4
            assert STORE['profile']['persona']=='student'
            assert STORE['profile']['setupComplete'] is True
            assert STORE['settings']['theme']=='dark'
            assert page.locator('html').get_attribute('data-theme')=='dark'

            page.locator('[data-view="routines"]').click()
            page.locator('form[data-add-section="routines"] input[name="title"]').fill('Overnight study')
            page.locator('form[data-add-section="routines"] input[name="startTime"]').fill('23:00')
            page.locator('form[data-add-section="routines"] input[name="endTime"]').fill('01:00')
            page.locator('form[data-add-section="routines"] select[name="recurrence"]').select_option('daily')
            page.locator('form[data-add-section="routines"] button[type="submit"]').click()
            page.wait_for_selector('.planner-row')
            assert any(x['title']=='Overnight study' for x in STORE['routines'])
            row=page.locator('.planner-row').filter(has_text='Overnight study')
            assert '(+1 day)' in row.inner_text()
            row.locator('[data-edit-routine]').click()
            page.locator('form[data-add-section="routines"] input[name="title"]').fill('Overnight study updated')
            page.locator('#routine-submit').click()
            assert any(x['title']=='Overnight study updated' for x in STORE['routines'])

            page.locator('[data-view="goals"]').click()
            page.locator('#goal-add input[name="title"]').fill('Launch project')
            page.locator('#goal-add button[type="submit"]').click()
            page.wait_for_selector('.goal-card')
            page.locator('.milestone-form input[name="title"]').fill('Complete backend tests')
            page.locator('.milestone-form button[type="submit"]').click()
            page.wait_for_selector('.milestone-row')
            page.locator('.milestone-row input[type="checkbox"]').check()
            page.wait_for_selector('.goal-meta b:text("100%")')

            page.locator('[data-view="habits"]').click()
            page.locator('form[data-add-section="habits"] input[name="title"]').fill('Daily reading check')
            page.locator('form[data-add-section="habits"] button[type="submit"]').click()
            page.locator('[data-toggle-habit]').last.check()
            assert any('Daily reading check'==x['title'] and x['completedDates'] for x in STORE['habits'])

            page.locator('[data-view="lifemix"]').click()
            page.locator('form[data-add-section="lifemix"] input[name="title"]').fill('Learning')
            page.locator('form[data-add-section="lifemix"] input[name="hours"]').fill('10')
            page.locator('form[data-add-section="lifemix"] button').click()
            page.wait_for_selector('.mix-chart-row')
            page.locator('form[data-add-section="lifemix-log"] select[name="targetId"]').select_option(label='Learning')
            page.locator('form[data-add-section="lifemix-log"] input[name="minutes"]').fill('90')
            page.locator('form[data-add-section="lifemix-log"] button').click()
            page.wait_for_selector('.mix-chart-row')
            assert STORE['lifemix']['logs'][0]['minutes']==90

            page.locator('[data-view="insights"]').click()
            page.wait_for_selector('.weekly-progress-chart .weekly-progress-row')

            page.locator('[data-view="settings"]').click()
            page.locator('#theme-setting').select_option('light')
            page.wait_for_function("document.documentElement.dataset.theme === 'light'")
            assert STORE['settings']['theme']=='light'
            page.reload(wait_until='domcontentloaded')
            page.wait_for_selector('#view-title:text("Overview")')
            assert page.locator('html').get_attribute('data-theme')=='light'

            if errors:
                raise AssertionError('Browser console errors: '+ '; '.join(errors))
            print('BROWSER E2E PASSED: account-backed workspace route mocks, workspace onboarding, theme persistence across reload, overnight routine, goal milestones, habit check-in, paid seven-day insights and Life Mix logging.')
            print('Mock API calls only. No live auth, billing, email or customer data was used.')
            browser.close()
    finally:
        server.shutdown(); server.server_close()

if __name__=='__main__': main()
