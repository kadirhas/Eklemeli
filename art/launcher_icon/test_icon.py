"""Checks that the app's icon files are Eklemeli's icon as make_icon.py draws it.

Run from the repository root: python3 -m unittest art/launcher_icon/test_icon.py
"""
import os
import re
import unittest

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RES = os.path.join(ROOT, 'app', 'src', 'main', 'res')
HEADER = os.path.join(ROOT, 'docs', 'images', 'eklemeli-header.svg')


def read(*parts):
    with open(os.path.join(*parts), encoding='utf-8') as f:
        return f.read()


class AdaptiveIconTest(unittest.TestCase):
    def test_foreground_draws_the_header_letters_in_amber(self):
        letters = re.search(r'<path fill="#f5b83d" d="([^"]+)"', read(HEADER)).group(1)
        foreground = read(RES, 'drawable', 'ic_launcher_foreground.xml')
        self.assertTrue(letters in foreground, 'the header letters are not in the foreground')
        self.assertTrue('android:fillcolor="#f5b83d"' in foreground.lower(), 'no amber fill')

    def test_foreground_has_the_underline_at_sixty_percent(self):
        foreground = read(RES, 'drawable', 'ic_launcher_foreground.xml')
        self.assertTrue('android:fillAlpha="0.6"' in foreground, 'no underline at 60%')

    def test_background_is_the_dark_radial_gradient(self):
        background = read(RES, 'drawable-v24', 'ic_launcher_background.xml').lower()
        for part in ('android:type="radial"', '#ff232842', '#ff11131c'):
            self.assertTrue(part in background, f'{part} missing from the background')

    def test_themed_icon_uses_the_foreground(self):
        for name in ('ic_launcher.xml', 'ic_launcher_round.xml'):
            self.assertIn('<monochrome android:drawable="@drawable/ic_launcher_foreground"/>',
                          read(RES, 'mipmap-anydpi-v26', name))


DENSITIES = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}
STORE_ICON = os.path.join(ROOT, 'fastlane', 'metadata', 'android', 'en-US', 'images', 'icon.png')


def is_dark_card(pixel):
    r, g, b, a = pixel
    return a == 255 and max(r, g, b) < 80


class PictureIconTest(unittest.TestCase):
    """Android 5 to 7 and the stores use pictures instead of the drawn icon."""

    def test_launcher_pictures_are_the_dark_card_with_see_through_corners(self):
        from PIL import Image
        for density, size in DENSITIES.items():
            for name in ('ic_launcher.png', 'ic_launcher_round.png'):
                with self.subTest(density=density, name=name):
                    im = Image.open(os.path.join(RES, f'mipmap-{density}', name)).convert('RGBA')
                    self.assertEqual(im.size, (size, size))
                    self.assertEqual(im.getpixel((1, 1))[3], 0, 'corner is not see-through')
                    self.assertTrue(is_dark_card(im.getpixel((size // 4, size // 5))), 'not the dark card')

    def test_store_icon_is_a_full_dark_square(self):
        from PIL import Image
        im = Image.open(STORE_ICON).convert('RGBA')
        self.assertEqual(im.size, (512, 512))
        self.assertTrue(is_dark_card(im.getpixel((1, 1))), 'corner is not the dark card')
        self.assertTrue(is_dark_card(im.getpixel((128, 102))), 'not the dark card')


if __name__ == '__main__':
    unittest.main()
