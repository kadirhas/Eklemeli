"""Draws the store listing's banner, fastlane/metadata/android/en-US/images/featureGraphic.png.

    python3 -B tools/site/make_store_banner.py

The banner is the page's share picture (site/img/share.png, see make_share_picture.py) brought to
the 1024 x 500 that app stores ask for: reduced to 500 high and set on its own background colour.
"""
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SHARE = os.path.join(ROOT, 'site', 'img', 'share.png')
OUT = os.path.join(ROOT, 'fastlane', 'metadata', 'android', 'en-US', 'images', 'featureGraphic.png')
WIDTH, HEIGHT = 1024, 500


def main():
    share = Image.open(SHARE).convert('RGB')
    width = round(share.width * HEIGHT / share.height)
    small = share.resize((width, HEIGHT), Image.LANCZOS)
    banner = Image.new('RGB', (WIDTH, HEIGHT), share.getpixel((0, 0)))
    banner.paste(small, ((WIDTH - width) // 2, 0))
    banner.quantize(colors=128, method=Image.Quantize.MEDIANCUT).save(OUT, optimize=True)
    print(OUT, os.path.getsize(OUT), 'bytes')


if __name__ == '__main__':
    main()
