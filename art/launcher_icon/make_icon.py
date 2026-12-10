#!/usr/bin/env python3
"""Draws Eklemeli's launcher icon and writes every file the app and the stores use.

Outputs: the two SVG sources here, the adaptive icon's two vector drawables, the pictures for
Android 5 to 7 (mipmap-*/ic_launcher.png and ic_launcher_round.png) and the 512 px store icon.

The icon is "ek" in amber on a dark card, with an amber underline: the letters are the
first amber shape of docs/images/eklemeli-header.svg (drawn from Young Serif, SIL Open
Font License). Edit the values below and run this again; do not edit the written files.

Run from anywhere:
    python3 art/launcher_icon/make_icon.py --chrome <headless Chrome or Chromium> [--preview out.png]

Chrome is used to measure the letters and to draw pictures from the SVG.
"""
import argparse
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
HEADER = os.path.join(ROOT, 'docs', 'images', 'eklemeli-header.svg')
RES = os.path.join(ROOT, 'app', 'src', 'main', 'res')

AMBER = '#f5b83d'
BG_INNER, BG_OUTER = '#232842', '#11131c'
BG_CENTRE, BG_RADIUS = (54.0, 32.4), 81.0
SCALE = 0.205                  # header units to icon units (the canvas is 108 x 108)
BASELINE = 248.0               # header y of the letters' baseline
UNDER_GAP, UNDER_THICK, UNDER_ALPHA = 5.0, 1.6, 0.6
CENTRE, SAFE_RADIUS = 54.0, 33.0   # launchers never cut inside this circle

GENERATED = 'Written by art/launcher_icon/make_icon.py; edit that script, not this file.'


def num(v):
    return f'{v:.3f}'.rstrip('0').rstrip('.')


def letter_path():
    with open(HEADER, encoding='utf-8') as f:
        return re.search(r'<path fill="#f5b83d" d="([^"]+)"', f.read()).group(1)


def run_chrome(chrome, args, html):
    with tempfile.TemporaryDirectory() as tmp:
        page = os.path.join(tmp, 'page.html')
        with open(page, 'w', encoding='utf-8') as f:
            f.write(html)
        out = subprocess.run([chrome, '--no-sandbox', '--hide-scrollbars', *args, 'file://' + page],
                             capture_output=True, text=True, timeout=120)
        return out.stdout


def letter_box(chrome):
    """The letters' outline box in header units, measured by the browser."""
    html = (f'<svg xmlns="http://www.w3.org/2000/svg"><path id="p" d="{letter_path()}"/></svg>'
            '<pre id="o"></pre><script>const b=document.getElementById("p").getBBox();'
            'document.getElementById("o").textContent=[b.x,b.y,b.width,b.height].join(" ");</script>')
    dom = run_chrome(chrome, ['--dump-dom'], html)
    return tuple(float(v) for v in re.search(r'<pre id="o">([^<]+)</pre>', dom).group(1).split())


def layout(box):
    """Where the letters and the underline sit on the 108 x 108 canvas."""
    x, y, w, _ = box
    width = w * SCALE
    height = (BASELINE - y) * SCALE + UNDER_GAP + UNDER_THICK
    top = CENTRE - height / 2
    under_y = top + (BASELINE - y) * SCALE + UNDER_GAP
    return dict(tx=CENTRE - width / 2 - x * SCALE, ty=top - y * SCALE,
                ux=CENTRE - width / 2, uy=under_y, uw=width, top=top)


def underline_path(L):
    r = UNDER_THICK / 2
    x0, x1, y0, y1 = L['ux'] + r, L['ux'] + L['uw'] - r, L['uy'], L['uy'] + UNDER_THICK
    return (f'M{num(x0)},{num(y0)}H{num(x1)}A{num(r)},{num(r)} 0 0 1 {num(x1)},{num(y1)}'
            f'H{num(x0)}A{num(r)},{num(r)} 0 0 1 {num(x0)},{num(y0)}Z')


def foreground_svg(L):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108">\n'
            f'<!-- {GENERATED} -->\n'
            f'<path fill="{AMBER}" transform="translate({num(L["tx"])} {num(L["ty"])}) scale({SCALE})" '
            f'd="{letter_path()}"/>\n'
            f'<path fill="{AMBER}" fill-opacity="{UNDER_ALPHA}" d="{underline_path(L)}"/>\n</svg>\n')


def background_svg():
    cx, cy = BG_CENTRE
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108">\n'
            f'<!-- {GENERATED} -->\n'
            f'<defs><radialGradient id="bg" gradientUnits="userSpaceOnUse" cx="{num(cx)}" cy="{num(cy)}" '
            f'r="{num(BG_RADIUS)}"><stop offset="0" stop-color="{BG_INNER}"/>'
            f'<stop offset="1" stop-color="{BG_OUTER}"/></radialGradient></defs>\n'
            f'<rect width="108" height="108" fill="url(#bg)"/>\n</svg>\n')


def foreground_vector(L):
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- {GENERATED} -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:translateX="{num(L['tx'])}"
        android:translateY="{num(L['ty'])}"
        android:scaleX="{SCALE}"
        android:scaleY="{SCALE}">
        <path
            android:fillColor="{AMBER}"
            android:pathData="{letter_path()}"/>
    </group>
    <path
        android:fillColor="{AMBER}"
        android:fillAlpha="{UNDER_ALPHA}"
        android:pathData="{underline_path(L)}"/>
</vector>
'''


def background_vector():
    cx, cy = BG_CENTRE
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- {GENERATED} -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0H108V108H0Z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="radial"
                android:centerX="{num(cx)}"
                android:centerY="{num(cy)}"
                android:gradientRadius="{num(BG_RADIUS)}">
                <item android:offset="0" android:color="#FF{BG_INNER[1:].upper()}"/>
                <item android:offset="1" android:color="#FF{BG_OUTER[1:].upper()}"/>
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''


def check_safe_zone(box, L):
    """Stops if any corner of the letters' box or of the underline lies outside the safe circle."""
    x, y, w, h = box
    corners = [(L['tx'] + px * SCALE, L['ty'] + py * SCALE) for px in (x, x + w) for py in (y, y + h)]
    corners += [(L['ux'], L['uy']), (L['ux'] + L['uw'], L['uy'] + UNDER_THICK)]
    far = max(((cx - CENTRE) ** 2 + (cy - CENTRE) ** 2) ** 0.5 for cx, cy in corners)
    print(f'safe zone: farthest corner {far:.1f} of {SAFE_RADIUS} units from the centre')
    if far > SAFE_RADIUS:
        sys.exit('the icon leaves the safe circle: a launcher may cut it')


def write(path, text):
    """Writes only when the content changes, so a second run leaves git clean."""
    if os.path.exists(path):
        with open(path, encoding='utf-8') as f:
            if f.read() == text:
                return
    with open(path, 'w', encoding='utf-8') as f:
        f.write(text)
    print('wrote', os.path.relpath(path, ROOT))


def inner(svg_text):
    return re.sub(r'<svg[^>]*>|</svg>|<!--.*?-->', '', svg_text)


def preview(chrome, L, out):
    full = inner(background_svg()) + inner(foreground_svg(L))
    themed = '<rect width="108" height="108" fill="#d6e3ff"/>' + inner(foreground_svg(L)).replace(AMBER, '#1f3a6e')
    view = '<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72">{}</svg>'
    cells = ''.join(f'<div style="border-radius:{r}">{view.format(full)}</div>' for r in ('50%', '36%', '20%'))
    cells += f'<div style="border-radius:50%">{view.format(themed)}</div>'
    small = ''.join(f'<div style="border-radius:50%;width:{p}px;height:{p}px">{view.format(full)}</div>'
                    for p in (48, 64))
    html = ('<html><body style="margin:0;padding:16px;background:#888;display:flex;gap:16px;align-items:center">'
            '<style>div{width:160px;height:160px;overflow:hidden}svg{width:100%;height:100%;display:block}</style>'
            f'{cells}{small}</body></html>')
    run_chrome(chrome, ['--window-size=900,192', '--screenshot=' + os.path.abspath(out)], html)
    print('preview', out)


DENSITIES = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}
SQUARE_INSET, ROUND_INSET = 5 / 48, 2 / 48     # as HeliBoard's pictures: the icon's edge inside the file
SQUARE_CORNER = 0.20                           # corner radius as a share of the square's side
STORE_ICON = os.path.join(ROOT, 'fastlane', 'metadata', 'android', 'en-US', 'images', 'icon.png')
MASTER = 2048


def master_picture(chrome, L):
    """The visible part of the canvas (what launchers show), drawn large by the browser."""
    from PIL import Image
    svg = ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="{0}" height="{0}">{1}</svg>'
           .format(MASTER, inner(background_svg()) + inner(foreground_svg(L))))
    with tempfile.TemporaryDirectory() as tmp:
        shot = os.path.join(tmp, 'master.png')
        run_chrome(chrome, [f'--window-size={MASTER},{MASTER}', '--force-device-scale-factor=1',
                            '--screenshot=' + shot], f'<html><body style="margin:0">{svg}</body></html>')
        return Image.open(shot).convert('RGBA')


def shaped(master, size, inset, round_shape):
    """The icon cut to a rounded square or a circle, see-through around it, drawn 4x and scaled down."""
    from PIL import Image, ImageDraw
    big = size * 4
    edge = round(inset * big)
    side = big - 2 * edge
    canvas = Image.new('RGBA', (big, big), (0, 0, 0, 0))
    canvas.paste(master.resize((side, side), Image.LANCZOS), (edge, edge))
    mask = Image.new('L', (big, big), 0)
    box = (edge, edge, edge + side - 1, edge + side - 1)
    if round_shape:
        ImageDraw.Draw(mask).ellipse(box, fill=255)
    else:
        ImageDraw.Draw(mask).rounded_rectangle(box, radius=round(SQUARE_CORNER * side), fill=255)
    canvas.putalpha(mask)
    return canvas.resize((size, size), Image.LANCZOS)


def write_png(path, image):
    """Writes only when the pixels change, so a second run leaves git clean."""
    from PIL import Image
    if os.path.exists(path):
        old = Image.open(path).convert('RGBA')
        if old.size == image.size and old.tobytes() == image.tobytes():
            return
    image.save(path, optimize=True)
    print('wrote', os.path.relpath(path, ROOT))


def write_pngs(chrome, L):
    from PIL import Image
    master = master_picture(chrome, L)
    for density, size in DENSITIES.items():
        folder = os.path.join(RES, f'mipmap-{density}')
        write_png(os.path.join(folder, 'ic_launcher.png'), shaped(master, size, SQUARE_INSET, False))
        write_png(os.path.join(folder, 'ic_launcher_round.png'), shaped(master, size, ROUND_INSET, True))
    write_png(STORE_ICON, master.resize((512, 512), Image.LANCZOS))


def main():
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--chrome', required=True, help='path to headless Chrome or Chromium')
    ap.add_argument('--preview', help='also write a preview picture to this path')
    args = ap.parse_args()
    box = letter_box(args.chrome)
    L = layout(box)
    check_safe_zone(box, L)
    write(os.path.join(HERE, 'eklemeli_icon_foreground.svg'), foreground_svg(L))
    write(os.path.join(HERE, 'eklemeli_icon_background.svg'), background_svg())
    write(os.path.join(RES, 'drawable', 'ic_launcher_foreground.xml'), foreground_vector(L))
    write(os.path.join(RES, 'drawable-v24', 'ic_launcher_background.xml'), background_vector())
    write_pngs(args.chrome, L)
    if args.preview:
        preview(args.chrome, L, args.preview)


if __name__ == '__main__':
    main()
