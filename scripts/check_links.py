from html.parser import HTMLParser
from pathlib import Path
import sys
root=Path(__file__).resolve().parents[1]/'frontend'/'public'
class Links(HTMLParser):
    def __init__(self): super().__init__(); self.values=[]
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        for key in ('href','src'):
            v=a.get(key,'')
            if v and not v.startswith(('http://','https://','mailto:','tel:','#','data:','javascript:')):
                self.values.append(v.split('#',1)[0].split('?',1)[0])
problems=[]
for page in root.glob('*.html'):
    parser=Links(); parser.feed(page.read_text(encoding='utf-8'))
    for value in parser.values:
        if not value: continue
        target=(root/value.lstrip('/')) if value.startswith('/') else (page.parent/value).resolve()
        if not target.exists(): problems.append(f'{page.name}: missing {value}')
if problems:
    print('\n'.join(problems));sys.exit(1)
print('Local HTML asset/link check passed.')
