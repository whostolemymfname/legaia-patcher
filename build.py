"""Build Thor first, then the compact Solo version. Python 3.9+, stdlib only."""
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
RESOURCES = [('STYLE','style.css'), ('ENGINE','engine.js'), ('ARTS','guide-data.js'),
             ('CARD','card.js'), ('LANDSCAPE','landscape.js'), ('APP','app.js')]


def build(out_dir):
    root = Path(out_dir)
    root.mkdir(parents=True, exist_ok=True)
    config = json.loads((HERE/'version.json').read_text(encoding='utf-8'))
    template = (HERE/'index.html').read_text(encoding='utf-8')
    for marker, name in RESOURCES:
        raw = (HERE/name).read_text(encoding='utf-8')
        assert '</script' not in raw.lower()
        template = template.replace(f'/* {marker} */', raw)
    for edition in ('Thor', 'Solo'):
        html = template.replace('@EDITION@', edition).replace('@VERSION@', config['version'])
        html = html.replace('@BRANCH@', config['branch'])
        assert '@EDITION@' not in html
        (root/f'Mistfall-{edition}.html').write_bytes(html.encode('utf-8'))


if __name__ == '__main__':
    build(sys.argv[1] if len(sys.argv)>1 else HERE/'dist')
