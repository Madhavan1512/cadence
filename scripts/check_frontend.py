from pathlib import Path
import sys
root = Path(__file__).resolve().parents[1] / 'frontend' / 'public'
required = ['index.html','login.html','register.html','verify-email.html','forgot-password.html','reset-password.html','terms.html','privacy.html','app.html','support.html','admin.html','student-verification.html','mfa-setup.html','robots.txt','assets/styles.css','assets/app.js','assets/auth.js','assets/api.js','assets/ai.js','assets/planner.js','assets/workspace.js','assets/student-verification.js']
missing = [p for p in required if not (root/p).is_file()]
if missing:
    print('Missing:', ', '.join(missing)); sys.exit(1)
for page in ['index.html','login.html','register.html','app.html','support.html','admin.html','mfa-setup.html']:
    html=(root/page).read_text()
    if '<title>' not in html or 'assets/styles.css' not in html or ('assets/app.js' not in html and 'assets/auth.js' not in html and 'assets/mfa-setup.js' not in html):
        print('Invalid shell:', page); sys.exit(1)
    if html.count('<html') != 1 or '</html>' not in html:
        print('Malformed document shell:', page); sys.exit(1)
print('Frontend structure check passed:', len(required), 'files')
