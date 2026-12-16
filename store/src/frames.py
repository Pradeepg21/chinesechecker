# Builds captioned Play Store screenshots from the raw emulator captures (renders HTML with headless Edge).
import os, subprocess, sys
from PIL import Image
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
SHOTS = {
  'phone': (1080, 1920, [
    ('01-game',   'raw-02-game.png',   'Hop, chain &amp; race home',  'Every legal move is highlighted'),
    ('02-online', 'raw-05-online.png', 'Play with friends on Wi-Fi', '2, 3, 4 or 6 players, no internet needed'),
    ('03-setup',  'raw-03-setup.png',  'Play vs computer',          'Easy, Medium &amp; Hard opponents'),
    ('04-guide',  'raw-04-guide.png',  'Learn in two minutes',      'Illustrated rules, open any time'),
    ('05-menu',   'raw-01-menu.png',   'Classic Chinese Checkers',  'Pass &amp; play, offline or online'),
    ('06-board',  'raw-06-board.png',  'Full 121-hole star board',  'Six colours, glossy marbles'),
  ]),
  'tablet': (2560, 1600, [
    ('01-game',  'raw-02-game.png',  'Hop, chain &amp; race home', 'Every legal move is highlighted'),
    ('02-setup', 'raw-03-setup.png', 'Play vs computer or friends', 'Mix humans and computer players'),
    ('03-guide', 'raw-04-guide.png', 'Learn in two minutes',     'Illustrated rules, open any time'),
    ('04-menu',  'raw-01-menu.png',  'Classic Chinese Checkers', 'Offline, pass &amp; play and Wi-Fi multiplayer'),
  ]),
}
CSS = """html,body{margin:0;width:%(W)dpx;height:%(H)dpx;overflow:hidden}
body{background:radial-gradient(ellipse 90%% 70%% at 50%% 20%%,#2B3A6B 0%%,#151D3A 60%%,#080B17 100%%);font-family:"Segoe UI",Roboto,sans-serif;
display:flex;flex-direction:column;align-items:center}
h1{margin:%(top)dpx 0 0;font-family:Georgia,serif;font-weight:700;font-size:%(h1)dpx;color:#F0CD7A;text-shadow:0 4px 12px rgba(0,0,0,.5);text-align:center}
p{margin:%(gap)dpx 0 0;font-size:%(p)dpx;color:#D8DEEE;text-align:center}
img{margin-top:%(imgtop)dpx;height:%(imgh)dpx;border-radius:%(r)dpx;border:%(b)dpx solid rgba(240,205,122,.55);box-shadow:0 30px 60px rgba(0,0,0,.6)}"""
for kind, (W, H, items) in SHOTS.items():
    raw = os.path.join(ROOT, 'screenshots', kind)
    if kind == 'phone':
        v = dict(W=W, H=H, top=90, h1=76, gap=18, p=40, imgtop=60, imgh=1520, r=44, b=4)
    else:
        v = dict(W=W, H=H, top=70, h1=84, gap=14, p=44, imgtop=50, imgh=1170, r=36, b=4)
    for name, src, title, sub in items:
        html = os.path.join(os.path.dirname(__file__), f'_{kind}_{name}.html')
        imgurl = 'file:///' + os.path.join(raw, 'raw', src).replace('\\', '/')
        open(html, 'w', encoding='utf-8').write(
            f'<!DOCTYPE html><html><head><meta charset="utf-8"><style>{CSS % v}</style></head>'
            f'<body><h1>{title}</h1><p>{sub}</p><img src="{imgurl}"></body></html>')
        out = os.path.join(raw, f'{name}.png')
        subprocess.run([EDGE, '--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1',
                        '--allow-file-access-from-files', f'--window-size={W},{H}', f'--screenshot={out}',
                        'file:///' + html.replace('\\', '/')], capture_output=True, timeout=180)
        im = Image.open(out).convert('RGB'); assert im.size == (W, H), im.size; im.save(out)
        os.remove(html); print('ok', kind, name, im.size, flush=True)
