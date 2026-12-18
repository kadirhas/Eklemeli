"""Draws site/img/share.png, the picture a chat shows beside a link to Eklemeli's page.

    python3 -B tools/site/make_share_picture.py --chrome <headless Chrome or Chromium>

The picture is the README's header, 1200 wide, centred on a 1200 x 630 card in the header's
background colour. Chrome draws it; Pillow reduces the colours so the file stays small.
"""
import argparse
import os
import subprocess
import tempfile

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
HEADER = os.path.join(ROOT, 'site', 'img', 'eklemeli-header.svg')
OUT = os.path.join(ROOT, 'site', 'img', 'share.png')
WIDTH, HEIGHT = 1200, 630


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--chrome', required=True)
    chrome = parser.parse_args().chrome
    with tempfile.TemporaryDirectory() as tmp:
        page = os.path.join(tmp, 'share.html')
        shot = os.path.join(tmp, 'share.png')
        with open(page, 'w', encoding='utf-8') as f:
            f.write('<!doctype html><body style="margin:0;background:#11131c">'
                    f'<img src="file://{HEADER}" style="display:block;width:{WIDTH}px;height:600px;'
                    'margin-top:15px"></body>')
        subprocess.run([chrome, '--no-sandbox', '--hide-scrollbars', '--force-device-scale-factor=1',
                        f'--window-size={WIDTH},{HEIGHT}', '--screenshot=' + shot, 'file://' + page],
                       check=True, capture_output=True, timeout=120)
        picture = Image.open(shot).convert('RGB')
        assert picture.size == (WIDTH, HEIGHT), picture.size
        picture.quantize(colors=128, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(OUT, optimize=True)
    print(OUT, os.path.getsize(OUT), 'bytes')


if __name__ == '__main__':
    main()
