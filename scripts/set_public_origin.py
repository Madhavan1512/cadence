#!/usr/bin/env python3
"""Generate canonical SEO URLs and sitemap after the final public origin is chosen."""
from argparse import ArgumentParser
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / "frontend" / "public"

parser = ArgumentParser(description=__doc__)
parser.add_argument("--origin", required=True, help="HTTPS origin, e.g. https://example.workers.dev")
args = parser.parse_args()
origin = args.origin.rstrip("/")
parsed = urlparse(origin)
if parsed.scheme != "https" or not parsed.netloc or parsed.path or parsed.query or parsed.fragment:
    parser.error("--origin must be a bare HTTPS origin without a path, query or fragment")

index = PUBLIC / "index.html"
html = index.read_text(encoding="utf-8")
canonical = f'<link rel="canonical" href="{origin}/">'
if 'rel="canonical"' in html:
    import re
    html = re.sub(r'<link rel="canonical"[^>]*>', canonical, html, count=1)
else:
    html = html.replace('</head>', f'  {canonical}\n</head>', 1)
og_url = f'<meta property="og:url" content="{origin}/">'
if 'property="og:url"' in html:
    import re
    html = re.sub(r'<meta property="og:url"[^>]*>', og_url, html, count=1)
else:
    html = html.replace('</head>', f'  {og_url}\n</head>', 1)
index.write_text(html, encoding="utf-8")

(PUBLIC / "sitemap.xml").write_text(
    '<?xml version="1.0" encoding="UTF-8"?>\n'
    '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
    f'  <url><loc>{origin}/</loc></url>\n'
    '</urlset>\n', encoding="utf-8")

robots = PUBLIC / "robots.txt"
lines = [line for line in robots.read_text(encoding="utf-8").splitlines() if not line.lower().startswith("sitemap:") and not line.startswith("# Add a Sitemap")]
lines.append(f"Sitemap: {origin}/sitemap.xml")
robots.write_text("\n".join(lines) + "\n", encoding="utf-8")
print(f"Configured canonical URL, Open Graph URL and sitemap for {origin}")
