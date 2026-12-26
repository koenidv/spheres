"""Composes the App Store screenshots: iPhone 6.9" (1320x2868) and iPad 13" (2064x2752).

Run from anywhere:  python3 design/app-store/build_screenshots.py
Design and iPhone captions are shared with ../play-store/build_screenshots.py. Needs Chrome and ImageMagick 7.
"""
import os, subprocess, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "play-store"))
from build_screenshots import SHOTS, TABLET, page, render


def shot(kind, name, i, locale, html, w, h, scale, size):
    out = os.path.join(HERE, "screenshots", locale, f"{kind}-{i}-{name}.png")
    render(html, out, w, h, scale)
    subprocess.run(["magick", out, "-crop", f"{size}+0+0", "+repage", "-alpha", "off", out], check=True)


for i, (name, color, bleed, copy) in enumerate(SHOTS, 1):
    for locale, (head, sub) in copy.items():
        shot("iphone", name, i, locale,
             page(f"{HERE}/raw/iphone/{name}.png", color, bleed, head, sub, W=1080, H=2348, PHONE_W=880, gap=470, pad=96,
                  size=108, tops=(430, 800, 1170, 1540)), 1080, 2348, 1320 / 1080, "1320x2868")
        if name in TABLET:
            shot("ipad", name, TABLET.index(name) + 1, locale,
                 page(f"{HERE}/raw/ipad/{name}.png", color, "bottom", head.replace("<br>", " "), sub, W=1032, H=1376,
                      PHONE_W=884, gap=250, pad=58, size=70, tops=(224, 510, 796, 1082), step=5), 1032, 1376, 2, "2064x2752")
