"""Validate the production artifact including nested Pages URLs and entity anchors."""
from html.parser import HTMLParser
from urllib.parse import urljoin, urlsplit, unquote
from pathlib import Path
import sys
import urllib.request

root = Path('dist')
site = 'https://takaokensei.github.io/cobblemon-beyond-battle/'
files = {}
external = set()
class Document(HTMLParser):
    def __init__(self, file):
        super().__init__()
        self.ids, self.links, self.meta = set(), set(), {}
        self.feed(file.read_text())

    def handle_starttag(self, tag, attributes):
        attrs = dict(attributes)
        if 'id' in attrs:
            self.ids.add(attrs['id'])
        if tag == 'meta':
            self.meta[attrs.get('property', attrs.get('name'))] = attrs.get('content')
        for key in ['href','src','poster','data-scene']:
            if key in attrs:
                self.links.add(attrs[key])

for file in root.rglob('*.html'):
    page = files[file] = Document(file)
    assert page.meta['og:image'] == page.meta['twitter:image'] == site+'share.jpg', file
    assert page.meta['og:image:alt']
errors = []
for file, page in files.items():
    for link in page.links:
        absolute = urljoin(site+str(file.relative_to(root)),link)
        if not absolute.startswith(site):
            if absolute.startswith('https://takaokensei.github.io/'):
                errors.append((file,link))
            elif absolute.startswith('https://'):
                external.add(absolute)
            continue
        url = urlsplit(absolute[len(site):])
        target=root/unquote(url.path)
        if target.is_dir():
            target=target/'index.html'
        if not target.is_file() or (url.fragment and target in files and unquote(url.fragment) not in files[target].ids):
            errors.append((str(file),link))
print(len(files),'documents,',sum(len(page.links) for page in files.values()),'references')
if errors:
    sys.exit(str(errors[:15]))
if '--external' in sys.argv:
    from concurrent.futures import ThreadPoolExecutor
    def check(url):
        for _ in range(2):
            try:
                with urllib.request.urlopen(url,timeout=8) as response:
                    return
            except OSError as exc:
                error=str(exc)
        print('Unconfirmed:',url,error)
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(check,external))
