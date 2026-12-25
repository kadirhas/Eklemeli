"""Checks for Eklemeli's web page, its store texts and the README (package 20).

Run from the repository's top folder:

    python3 -B -m unittest tools/site/test_site.py -v

CHROME=<headless Chrome> switches on the check of the page's width on a phone.
SITE_CHECK_LINKS=1 switches on the check that every outside link answers.
"""
import json
import os
import re
import struct
import subprocess
import tempfile
import unittest
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
from html.parser import HTMLParser

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SITE = os.path.join(ROOT, 'site')
BASE = 'https://kadirhas.github.io/Eklemeli/'
DOWNLOAD = 'https://github.com/kadirhas/Eklemeli/releases/latest'
PAGES = {'tr': 'site/index.html', 'en': 'site/en/index.html'}
ADDRESS = {'tr': BASE, 'en': BASE + 'en/'}
NAME = {'tr': 'Eklemeli Klavye', 'en': 'Eklemeli Keyboard'}
LOCALE = {'tr': 'tr_TR', 'en': 'en_US'}
SECTION_IDS = ['what', 'limits', 'privacy', 'install', 'faq', 'who']
STORE = 'fastlane/metadata/android'
STORE_FILES = [f'{STORE}/{folder}/{name}.txt'
               for folder in ('en-US', 'tr-TR')
               for name in ('title', 'short_description', 'full_description')]

# A version (0.13, 0.13.1, v2), or a year. Neither may stand on the page: a release must not make it wrong.
VERSION_OR_DATE = [re.compile(r'\b0\.\d{1,2}(\.\d+)?\b'), re.compile(r'\bv\d'), re.compile(r'\b20\d\d\b')]
BANNED = [re.compile(p) for p in (r'\ben iyi', r'\ben hızlı', r'\bbest\b', r'\bfastest\b',
                                  r'-recording', r'f-droid')]


def read(path):
    with open(os.path.join(ROOT, path), encoding='utf-8') as f:
        return f.read()


def lowered(text):
    """Both ways of lower-casing: the English one and the Turkish one (İ -> i, I -> ı)."""
    return text.lower() + '\n' + text.replace('İ', 'i').replace('I', 'ı').lower()


class Page(HTMLParser):
    def __init__(self, raw):
        super().__init__(convert_charrefs=True)
        self.raw = raw
        self.lang = None
        self.title = ''
        self.metas = {}
        self.links = []          # (rel, hreflang, href) of <link>
        self.a_hrefs = []        # href of <a>
        self.srcs = []
        self.imgs = []
        self.ids = set()
        self.tags = []
        self.scripts = []        # (type, text)
        self.h1 = []
        self.section_order = []
        self.sections = {}       # id -> counts and text
        self.codes = 0
        self._stack = []
        self._section = None
        self._text = []
        self.feed(raw)
        self.text = ' '.join(self._text)
        self.jsonld = [json.loads(body) for kind, body in self.scripts if kind == 'application/ld+json']

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        self.tags.append(tag)
        if 'id' in a:
            self.ids.add(a['id'])
        if tag == 'html':
            self.lang = a.get('lang')
        elif tag == 'meta':
            key = a.get('name') or a.get('property')
            if key:
                self.metas[key] = a.get('content', '')
                if key == 'description':
                    self._text.append(a.get('content', ''))
        elif tag == 'link':
            self.links.append((a.get('rel', ''), a.get('hreflang'), a.get('href', '')))
        elif tag == 'a' and 'href' in a:
            self.a_hrefs.append(a['href'])
        elif tag == 'img':
            self.imgs.append(a)
            self._text.append(a.get('alt') or '')
            if self._section:
                self.sections[self._section]['img'] += 1
        elif tag == 'script':
            self.scripts.append((a.get('type', ''), ''))
        elif tag == 'section' and 'id' in a:
            self._section = a['id']
            self.section_order.append(a['id'])
            self.sections[a['id']] = {'li': 0, 'ol_li': 0, 'h3': 0, 'img': 0, 'text': ''}
        elif tag == 'code':
            self.codes += 1
        if 'src' in a:
            self.srcs.append(a['src'])
        if self._section and tag == 'li':
            self.sections[self._section]['li'] += 1
            if 'ol' in self._stack:
                self.sections[self._section]['ol_li'] += 1
        if self._section and tag == 'h3':
            self.sections[self._section]['h3'] += 1
        if tag not in ('meta', 'link', 'img', 'br', 'hr'):
            self._stack.append(tag)

    def handle_endtag(self, tag):
        if tag in self._stack:
            while self._stack and self._stack.pop() != tag:
                pass
        if tag == 'section':
            self._section = None

    def handle_data(self, data):
        inside = self._stack[-1] if self._stack else ''
        if inside == 'script':
            kind, body = self.scripts[-1]
            self.scripts[-1] = (kind, body + data)
            return
        if inside == 'style':
            return
        if inside == 'title':
            self.title += data
        if 'h1' in self._stack:
            self.h1.append(data)
        if self._section:
            self.sections[self._section]['text'] += data
        self._text.append(data)


def load(lang):
    return Page(read(PAGES[lang]))


def is_outside(address):
    return re.match(r'^([a-z][a-z0-9+.-]*:)?//', address) is not None or address.startswith(('http:', 'https:'))


def each_page(test):
    """Runs a test once per page, as a subtest named after the page's language."""
    def run(self):
        for lang in PAGES:
            with self.subTest(lang=lang):
                test(self, lang, load(lang))
    run.__name__ = test.__name__
    return run


class EachPage(unittest.TestCase):
    """Every test here runs once for the Turkish and once for the English page."""

    @each_page
    def test_pages_exist_with_language(self, lang, page):
        self.assertEqual(page.lang, lang)

    def test_charset_first(self):
        for lang in PAGES:
            with self.subTest(lang=lang):
                with open(os.path.join(ROOT, PAGES[lang]), 'rb') as f:
                    raw = f.read()
                raw.decode('utf-8')
                self.assertIn(b'<meta charset="utf-8">', raw[:1024].lower())

    @each_page
    def test_title_and_summary(self, lang, page):
        self.assertEqual(page.tags.count('title'), 1)
        self.assertIn(NAME[lang], page.title)
        self.assertTrue(30 <= len(page.title) <= 65, len(page.title))
        self.assertTrue(70 <= len(page.metas.get('description', '')) <= 160,
                        len(page.metas.get('description', '')))

    @each_page
    def test_canonical_and_languages(self, lang, page):
        canonical = [href for rel, _, href in page.links if rel == 'canonical']
        self.assertEqual(canonical, [ADDRESS[lang]])
        alternates = {hreflang: href for rel, hreflang, href in page.links if rel == 'alternate'}
        self.assertEqual(alternates, {'tr': BASE, 'en': BASE + 'en/', 'x-default': BASE + 'en/'})

    @each_page
    def test_share_tags(self, lang, page):
        m = page.metas
        self.assertTrue(m.get('og:title'))
        self.assertTrue(m.get('og:description'))
        self.assertEqual(m.get('og:url'), ADDRESS[lang])
        self.assertEqual(m.get('og:type'), 'website')
        self.assertEqual(m.get('og:locale'), LOCALE[lang])
        self.assertEqual(m.get('og:image'), BASE + 'img/share.png')
        self.assertEqual(m.get('twitter:card'), 'summary_large_image')

    @each_page
    def test_structured_data(self, lang, page):
        self.assertEqual(len(page.jsonld), 1)
        data = page.jsonld[0]
        self.assertEqual(data['@type'], 'SoftwareApplication')
        self.assertEqual(data['name'], NAME[lang])
        self.assertEqual(data['operatingSystem'], 'Android')
        self.assertEqual(data['offers']['price'], '0')
        self.assertEqual(data['downloadUrl'], DOWNLOAD)
        self.assertEqual(data['url'], ADDRESS[lang])
        self.assertEqual(data['inLanguage'], lang)
        self.assertEqual(data['description'], page.metas['description'])
        for key in ('author', 'softwareVersion', 'aggregateRating', 'review'):
            self.assertNotIn(key, data)

    def test_style_sheet_loads_nothing(self):
        css = read('site/style.css')
        self.assertNotIn('@import', css)
        for address in re.findall(r'url\(([^)]*)\)', css):
            self.assertFalse(is_outside(address.strip('\'" ')), address)

    @each_page
    def test_no_outside_resources_no_script(self, lang, page):
        for src in page.srcs:
            self.assertFalse(is_outside(src), src)
        for rel, _, href in page.links:
            if rel not in ('canonical', 'alternate'):
                self.assertFalse(is_outside(href), href)
        self.assertEqual([kind for kind, _ in page.scripts], ['application/ld+json'])
        for tag in ('iframe', 'form', 'object', 'embed'):
            self.assertNotIn(tag, page.tags)

    @each_page
    def test_links_are_relative_and_exist(self, lang, page):
        folder = os.path.dirname(os.path.join(ROOT, PAGES[lang]))
        local = [href for rel, _, href in page.links if rel not in ('canonical', 'alternate')]
        for address in page.a_hrefs + page.srcs + local:
            if is_outside(address) or address.startswith('mailto:'):
                continue
            self.assertFalse(address.startswith('/'), address)
            path, _, fragment = address.partition('#')
            if not path:
                self.assertIn(fragment, page.ids, address)
                continue
            target = os.path.normpath(os.path.join(folder, path))
            self.assertTrue(target == SITE or target.startswith(SITE + os.sep), address)
            if os.path.isdir(target):
                target = os.path.join(target, 'index.html')
            self.assertTrue(os.path.isfile(target), address)

    @each_page
    def test_download_link(self, lang, page):
        self.assertGreaterEqual(page.a_hrefs.count(DOWNLOAD), 2)
        for href in page.a_hrefs:
            self.assertNotIn('/releases/tag/', href)
            self.assertNotIn('/releases/download/', href)

    @each_page
    def test_sections(self, lang, page):
        self.assertEqual(page.section_order, SECTION_IDS)
        self.assertEqual(page.sections['what']['li'], 9)
        self.assertEqual(page.sections['limits']['li'], 4)
        self.assertGreaterEqual(page.sections['install']['ol_li'], 4)
        self.assertEqual(page.sections['faq']['h3'], 7)

    @each_page
    def test_one_h1_with_name(self, lang, page):
        self.assertEqual(page.tags.count('h1'), 1)
        self.assertEqual(''.join(page.h1).strip(), NAME[lang])

    @each_page
    def test_pictures_have_alt(self, lang, page):
        self.assertTrue(page.imgs)
        for img in page.imgs:
            self.assertTrue((img.get('alt') or '').strip(), img)
            self.assertTrue(img.get('width') and img.get('height'), img)

    @each_page
    def test_language_switch(self, lang, page):
        self.assertIn({'tr': 'en/', 'en': '../'}[lang], page.a_hrefs)

    @each_page
    def test_no_versions_or_dates(self, lang, page):
        text = page.text + ' ' + json.dumps(page.jsonld, ensure_ascii=False)
        for pattern in VERSION_OR_DATE:
            self.assertIsNone(pattern.search(text), pattern.search(text))

    def test_no_sideways_scroll_at_360(self):
        chrome = os.environ.get('CHROME')
        if not chrome:
            self.skipTest('set CHROME to a headless Chrome to run this')
        for lang in PAGES:
            with self.subTest(lang=lang):
                self.assertLessEqual(sideways_overflow(chrome, os.path.join(ROOT, PAGES[lang]), 360), 0)

    def test_outside_links_answer(self):
        if os.environ.get('SITE_CHECK_LINKS') != '1':
            self.skipTest('set SITE_CHECK_LINKS=1 to run this')
        links = sorted({href for lang in PAGES for href in load(lang).a_hrefs
                        if href.startswith('https://') and not href.startswith(BASE)})
        for href in links:
            with self.subTest(href=href):
                self.assertLess(status(href), 400)


class WholeSite(unittest.TestCase):
    def test_googles_verification_file_stays(self):
        # Google Search Console reads this file again from time to time; without it the
        # registration of the page ends. It is Google's file, kept byte for byte.
        with open(os.path.join(SITE, 'google5e90b82b523b143d.html'), 'rb') as f:
            self.assertEqual(f.read(), b'google-site-verification: google5e90b82b523b143d.html')

    def test_share_picture(self):
        path = os.path.join(SITE, 'img', 'share.png')
        with open(path, 'rb') as f:
            head = f.read(24)
        self.assertEqual(head[:8], b'\x89PNG\r\n\x1a\n')
        self.assertEqual(struct.unpack('>II', head[16:24]), (1200, 630))
        self.assertLess(os.path.getsize(path), 300_000)

    def test_pages_match(self):
        """Both pages say the same: one language must not fall behind the other."""
        tr, en = load('tr'), load('en')
        for section, count in (('what', 'li'), ('limits', 'li'), ('privacy', 'li'), ('install', 'li'), ('faq', 'h3')):
            self.assertEqual(tr.sections[section][count], en.sections[section][count], section)
        self.assertEqual(len(tr.imgs), len(en.imgs))
        self.assertEqual(tr.codes, en.codes)

    def test_sitemap(self):
        ns = '{http://www.sitemaps.org/schemas/sitemap/0.9}'
        root = ET.parse(os.path.join(SITE, 'sitemap.xml')).getroot()
        self.assertEqual(root.tag, ns + 'urlset')
        self.assertEqual(sorted(loc.text for loc in root.iter(ns + 'loc')), sorted([BASE, BASE + 'en/']))

    def test_no_text_transform(self):
        self.assertNotIn('text-transform', read('site/style.css'))

    def test_banned_words(self):
        for path in list(PAGES.values()) + ['site/style.css'] + STORE_FILES:
            with self.subTest(path=path):
                text = lowered(read(path))
                for pattern in BANNED:
                    self.assertIsNone(pattern.search(text), pattern.pattern)

    def test_owner_is_named_by_account_only(self):
        """The pages and store texts name the owner as the GitHub account, never by their own name."""
        author = subprocess.run(['git', 'log', '-1', '--format=%an'], cwd=ROOT, capture_output=True, text=True)
        words = [word for word in author.stdout.split() if len(word) > 3]
        if author.returncode != 0 or not words:
            self.skipTest('no commit author to read the name from')
        for path in list(PAGES.values()) + ['site/style.css', 'site/sitemap.xml'] + STORE_FILES:
            with self.subTest(path=path):
                text = lowered(read(path))
                for word in words:
                    for form in set(lowered(word).split('\n')):
                        self.assertIsNone(re.search(r'\b' + re.escape(form) + r'\b', text))


class StoreTexts(unittest.TestCase):
    """The texts a store shows, in fastlane's folders. Limits are Google Play's; F-Droid's are wider."""

    def test_store_texts(self):
        for folder, title in (('en-US', 'Eklemeli Keyboard'), ('tr-TR', 'Eklemeli Klavye')):
            with self.subTest(folder=folder):
                def text(name):
                    return read(f'{STORE}/{folder}/{name}.txt').rstrip('\n')
                self.assertEqual(text('title'), title)
                short = text('short_description')
                self.assertLessEqual(len(short), 80)
                self.assertFalse(short.endswith('.'), 'F-Droid wants no full stop at the end')
                self.assertNotIn('HeliBoard', short)
                full = text('full_description')
                self.assertLessEqual(len(full), 4000)
                self.assertIn('Eklemeli', full)
                self.assertIn('HeliBoard', full)
                self.assertNotIn('<script', full.lower())
                for pattern in VERSION_OR_DATE:
                    self.assertIsNone(pattern.search(full), pattern.search(full))


    def test_store_folders_are_eklemelis_own(self):
        # A store shows what it finds: a folder left from HeliBoard would list the app as "HeliBoard" in that language.
        self.assertEqual(sorted(os.listdir(os.path.join(ROOT, STORE))), ['en-US', 'tr-TR'])

    def test_store_has_the_news_of_the_version_that_ships(self):
        # F-Droid reads changelogs/<versionCode>.txt, at most 500 characters, and nothing of another app's versions.
        gradle = read('app/build.gradle.kts')
        code = re.search(r'versionCode = (\d+)', gradle).group(1)
        for folder in ('en-US', 'tr-TR'):
            with self.subTest(folder=folder):
                names = os.listdir(os.path.join(ROOT, STORE, folder, 'changelogs'))
                self.assertIn(code + '.txt', names)
                self.assertTrue(all(int(name[:-4]) <= int(code) for name in names), 'news of a version that does not exist')
                news = read(f'{STORE}/{folder}/changelogs/{code}.txt')
                self.assertTrue(0 < len(news.strip()) <= 500, len(news))
                self.assertNotIn('HeliBoard', news)


class Readme(unittest.TestCase):
    def test_readme(self):
        readme = read('README.md')
        self.assertIn('\n## Türkçe\n', readme)
        self.assertLess(readme.index('\n## Türkçe\n'), readme.index("\n## Why I'm building this\n"))
        self.assertGreaterEqual(readme.count(BASE), 2)


class ReviewFindings(unittest.TestCase):
    """What the independent review of 2026-12-18 found, pinned so it does not come back."""

    def test_banned_words_catch_turkish_endings(self):
        self.assertTrue(any(p.search('en iyisi') for p in BANNED))
        self.assertTrue(any(p.search('en hızlısı') for p in BANNED))

    def test_privacy_names_androids_backup(self):
        # The manifest has allowBackup="true": Android's own backup may copy what the keyboard learned.
        for lang, word in (('tr', 'yedek'), ('en', 'backup')):
            with self.subTest(lang=lang):
                page = load(lang)
                self.assertIn(word, page.sections['privacy']['text'].lower())
                self.assertIn(word, page.sections['faq']['text'].lower())
        self.assertIn('backup', read(f'{STORE}/en-US/full_description.txt').lower())
        self.assertIn('yedek', read(f'{STORE}/tr-TR/full_description.txt').lower())

    def test_long_word_number_is_the_shipped_rule(self):
        # 48.0% belongs to a space rule the keyboard no longer has; with a space after every tap it is 44.5%.
        for lang, old, new in (('tr', '48,0', '44,5'), ('en', '48.0', '44.5')):
            with self.subTest(lang=lang):
                text = load(lang).text
                self.assertNotIn(old, text)
                self.assertIn(new, text)

    def test_readme_agrees_with_the_page_on_long_words(self):
        readme = read('README.md')
        table = readme[readme.index('\n## Does it help?\n'):readme.index('\n## Try it\n')]
        self.assertNotIn('48.0%', table)
        self.assertIn('| Eklemeli | **39.5%** | **44.5%** |', table)

    def test_install_step_keeps_the_phones_language(self):
        en, tr = load('en').sections['install']['text'], load('tr').sections['install']['text']
        self.assertNotIn('add Turkish', en)
        self.assertIn("phone's language", en)
        self.assertNotIn('Türkçeyi ekle', tr)
        self.assertIn('telefonunuzun dili', tr.lower())

    def test_turkish_wording(self):
        for path in (PAGES['tr'], f'{STORE}/tr-TR/full_description.txt'):
            with self.subTest(path=path):
                text = read(path)
                self.assertNotIn('Açık kaynak ve internet izni yok', text)  # reads as "there is no open source"
                self.assertNotIn('izleyen', text)                           # "a keyboard that watches"
                self.assertNotIn('tarafından yazılıyor', text)               # written with, not by, the assistant

    def test_turkish_speaks_to_the_reader_as_siz(self):
        # The owner's choice of 2026-12-19: "siz" without going formal, never "sen".
        sen = [r'\bsen\b', r'\bsenin\b', 'dokunduğunda', 'bastığında', 'telefonunda', r'istersen\b',
               'basarsan', r'verirsen\b', r'dönebilirsin\b', r'yazdıkların\b', r'kullandığın\b', r'indirdiğin\b',
               'kişilerine', r'\byaz\.', r'\baç\b', r'\bindir\b', r'\bver\.']
        readme = read('README.md')
        texts = {PAGES['tr']: Page(read(PAGES['tr'])).text,
                 f'{STORE}/tr-TR/full_description.txt': read(f'{STORE}/tr-TR/full_description.txt'),
                 'README.md, Türkçe': readme[readme.index('## Türkçe'):readme.index("## Why I'm building this")]}
        for name, text in texts.items():
            with self.subTest(text=name):
                for form in sen:
                    self.assertIsNone(re.search(form, text), form)

    def test_no_claim_about_a_large_language_model(self):
        for path in list(PAGES.values()) + [f'{STORE}/en-US/full_description.txt', f'{STORE}/tr-TR/full_description.txt']:
            with self.subTest(path=path):
                text = read(path).lower()
                self.assertNotIn('large language model', text)
                self.assertNotIn('büyük bir dil modeli', text)


def sideways_overflow(chrome, page_path, width):
    """How many pixels the page is wider than a screen `width` wide, measured by Chrome. 0 = it fits."""
    with tempfile.TemporaryDirectory() as tmp:
        harness = os.path.join(tmp, 'harness.html')
        with open(harness, 'w', encoding='utf-8') as f:
            f.write(f'<!doctype html><body><iframe id="f" src="file://{page_path}" '
                    f'style="width:{width}px;height:800px;border:0"></iframe><script>'
                    'document.getElementById("f").onload=function(){document.body.setAttribute("data-w",'
                    'this.contentDocument.documentElement.scrollWidth-this.contentDocument.documentElement.clientWidth)}</script></body>')
        out = subprocess.run([chrome, '--no-sandbox', '--allow-file-access-from-files',
                              '--virtual-time-budget=3000', '--dump-dom', 'file://' + harness],
                             capture_output=True, text=True, timeout=120).stdout
    found = re.search(r'data-w="(-?\d+)"', out)
    if not found:
        raise AssertionError('Chrome did not report a width:\n' + out[:500])
    return int(found.group(1))


def status(address):
    request = urllib.request.Request(address, headers={'User-Agent': 'Mozilla/5.0 (link check)'})
    try:
        with urllib.request.urlopen(request, timeout=30) as answer:
            return answer.status
    except urllib.error.HTTPError as error:
        return error.code


if __name__ == '__main__':
    unittest.main()
