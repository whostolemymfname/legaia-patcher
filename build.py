"""Bundle the internal Android WebView interface. Python 3.9+, stdlib only."""
import base64
import json
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
RESOURCES = [('STYLE','style.css'), ('DASHSTYLE','dashboard.css'), ('COMBATSTYLE','combat.css'), ('VICTORYSTYLE','victory.css'), ('COMBAT','combat.js'), ('ENGINE','engine.js'), ('ARTS','guide-data.js'),
             ('ICONS','icons.js'), ('COMPANION','companion.js'), ('DASHBOARD','dashboard.js'), ('LEDGER','ledger.js'), ('BESTIARY','bestiary.js'), ('CARD','card.js'), ('LANDSCAPE','landscape.js'), ('APP','app.js')]


def build(out_dir):
    root = Path(out_dir)
    root.mkdir(parents=True, exist_ok=True)
    config = json.loads((HERE/'version.json').read_text(encoding='utf-8'))
    template = (HERE/'index.html').read_text(encoding='utf-8')
    for marker, name in RESOURCES:
        raw = (HERE/name).read_text(encoding='utf-8')
        assert '</script' not in raw.lower()
        template = template.replace(f'/* {marker} */', raw)
    # Use the original WebP bytes once per offline document. Live updates only
    # reference a class name, so static art stays off the Android bridge.
    art = {name: HERE/'art'/(name+'.webp') for name in ('banner','vahn','noa','gala','gimard','battle','genesis','orb','wordmark')}
    urls = [f'--art-{name}:url("data:image/webp;base64,{base64.b64encode(path.read_bytes()).decode()}")'
            for name, path in art.items()]
    template = template.replace('/* ARTWORK */', ':root{' + ';'.join(urls) + '}')
    html = template.replace('@EDITION@', 'Thor').replace('@VERSION@', config['version'])
    html = html.replace('@BRANCH@', config['branch'])
    assert '@EDITION@' not in html
    (root/'Mistfall.html').write_bytes(html.encode('utf-8'))


if __name__ == '__main__':
    build(sys.argv[1] if len(sys.argv)>1 else HERE/'android/build/ui')
