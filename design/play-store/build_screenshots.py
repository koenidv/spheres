"""Composes the Play Store screenshots for phones (1080x1920) and tablets (1440x2560) from the raw captures in raw/.

Run from anywhere:  python3 design/play-store/build_screenshots.py
Needs Google Chrome (override the path with CHROME). Captions live in SHOTS below.
Raw captures come from an emulator running the account written by seed_demo_account.py.
"""
import math, os, shutil, subprocess, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
FONTS = os.path.join(HERE, "..", "..", "composeApp", "src", "commonMain", "composeResources", "font")
CHROME = os.environ.get("CHROME", "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")
W, H, PX = 1080, 1920, 12          # PX: size of one "pixel" in the artwork
PHONE_W = 816
PINK, CORAL, PURPLE, BLUE, GREEN, AMBER = "#eb78b0", "#e36f73", "#9d7ce7", "#5b9cf0", "#3fbf9f", "#f0a83c"

# raw capture, color, phone bleeds off the "bottom" or "top", {locale: (headline, subline)}
SHOTS = [
    ("radar", PINK, "bottom", {
        "en-US": ("Stay close to<br>your people", "Everyone who matters, on one radar."),
        "de-DE": ("Bleib deinen<br>Leuten nah", "Alle, die dir wichtig sind, auf einem Radar.")}),
    ("due", GREEN, "bottom", {
        "en-US": ("Know who to<br>call today", "Gentle nudges before you lose touch."),
        "de-DE": ("Wen rufst du<br>heute an?", "Sanfte Erinnerungen, bevor es still wird.")}),
    ("profile", PURPLE, "bottom", {
        "en-US": ("Remember the<br>little things", "Birthdays, gift ideas, notes and more."),
        "de-DE": ("Merk dir die<br>kleinen Dinge", "Geburtstage, Geschenkideen, Notizen und mehr.")}),
    ("event", CORAL, "bottom", {
        "en-US": ("Never forget<br>who you met", "Jot down names, get a follow-up reminder."),
        "de-DE": ("Neue Leute?<br>Gleich notiert", "Namen tippen, ans Melden erinnern lassen.")}),
    ("log", AMBER, "top", {
        "en-US": ("Log a catch-up<br>in seconds", "Met, called or texted? Tap, done."),
        "de-DE": ("Treffen loggen<br>in Sekunden", "Getroffen, telefoniert, geschrieben? Tipp, fertig.")}),
    ("map", BLUE, "bottom", {
        "en-US": ("See where<br>everyone lives", "Next trip? Know who to visit."),
        "de-DE": ("Sieh, wo<br>alle wohnen", "Nächste Reise? Du weißt, wen du besuchst.")}),
    ("spheres", PINK, "bottom", {
        "en-US": ("Every circle<br>of your life", "Family, friends, clubs: grouped your way."),
        "de-DE": ("Alle Kreise<br>deines Lebens", "Familie, Freunde, Vereine: sortiert, wie du willst.")}),
]

# The screens that make use of a big display
TABLET = ("radar", "profile", "event", "log", "map")


def tint(hex_, pct):
    c = [int(hex_[i:i + 2], 16) for i in (1, 3, 5)]
    return "#%02x%02x%02x" % tuple(round(255 - (255 - v) * pct / 100) for v in c)


def arcs(color, flip, tops, W, H):
    """The radar's stepped rings, drawn on the PX grid behind the phone."""
    out = []
    for i, top in enumerate(tops):
        r, pts = 1100, []
        for x in range(0, W, PX):
            dx = x + PX / 2 - W / 2
            y = round((top + r - math.sqrt(r * r - dx * dx)) / PX) * PX
            pts += [(x, y), (x + PX, y)]
        line = " ".join(f"{x},{y}" for x, y in pts)
        out.append(f'<polygon points="0,{H} {line} {W},{H}" fill="{tint(color, 34 + i * 13)}"/>'
                   f'<polyline points="{line}" fill="none" stroke="{color}" stroke-width="5"/>')
    t = f' transform="translate(0,{H}) scale(1,-1)"' if flip else ""
    return f'<svg width="{W}" height="{H}"><g{t}>{"".join(out)}</g></svg>'


def corner(p):
    """Stepped rounded-corner clip path, p = size of a step."""
    s = [(0, 4), (1, 4), (1, 2), (2, 2), (2, 1), (4, 1), (4, 0)]
    f = lambda v, far: f"calc(100% - {v * p}px)" if far else f"{v * p}px"
    pts = [(f(x, 0), f(y, 0)) for x, y in s] + [(f(x, 1), f(y, 0)) for x, y in reversed(s)]
    pts += [(f(x, 1), f(y, 1)) for x, y in s] + [(f(x, 0), f(y, 1)) for x, y in reversed(s)]
    return "polygon(" + ",".join(f"{x} {y}" for x, y in pts) + ")"


def page(raw, color, bleed, head, sub, W=W, H=H, PHONE_W=PHONE_W, gap=440, pad=84, size=104, tops=(400, 700, 1000, 1300), step=12):
    """raw is the absolute path of a capture; gap is the space the caption gets."""
    top = bleed == "top"
    phone = f"bottom:{gap + 30}px" if top else f"top:{gap}px"
    text = f"bottom:{pad + 8}px" if top else f"top:{pad}px"
    return f"""<!doctype html><meta charset=utf-8><style>
@font-face{{font-family:P;src:url("file://{os.path.abspath(FONTS)}/pixelify_sans_bold.ttf")}}
@font-face{{font-family:I;src:url("file://{os.path.abspath(FONTS)}/inter_medium.ttf")}}
*{{margin:0;box-sizing:border-box}} body{{width:{W}px;height:{H}px;overflow:hidden;position:relative;background:{tint(color, 16)}}}
svg{{position:absolute;inset:0}}
.t{{position:absolute;{text};left:0;right:0;text-align:center;color:#000}}
h1{{font:{size}px/1.02 P;letter-spacing:-1px}} p{{font:38px/1.3 I;margin-top:24px;color:#2b2b2b}}
.s,.f{{position:absolute;left:{(W - PHONE_W) // 2 - 18}px;width:{PHONE_W + 36}px;{phone};clip-path:{corner(step)}}}
.s{{background:{color};transform:translate(16px,16px)}} .f{{background:#000;padding:18px}}
img{{display:block;width:{PHONE_W}px;clip-path:{corner(step - 2)}}} .s img{{visibility:hidden;margin:18px}}
</style>{arcs(color, top, tops, W, H)}
<div class=s><img src="file://{raw}"></div><div class=f><img src="file://{raw}"></div>
<div class=t><h1>{head}</h1><p>{sub}</p></div>"""


def render(html, out, w=W, h=H, scale=1.0):
    with tempfile.TemporaryDirectory() as tmp:
        src = os.path.join(tmp, "p.html")
        with open(src, "w") as f:
            f.write(html)
        os.makedirs(os.path.dirname(out), exist_ok=True)
        subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files",
                        f"--user-data-dir={tmp}/chrome", f"--force-device-scale-factor={scale}", f"--window-size={w},{h}",
                        f"--screenshot={out}", "file://" + src], check=True, stderr=subprocess.DEVNULL)
        print(out)


if __name__ == "__main__":
    for i, (raw, color, bleed, copy) in enumerate(SHOTS, 1):
        for locale, (head, sub) in copy.items():
            render(page(f"{HERE}/raw/{raw}.png", color, bleed, head, sub),
                   os.path.join(HERE, "metadata", locale, "images", "phoneScreenshots", f"{i}-{raw}.png"))
            if raw in TABLET:
                n = TABLET.index(raw) + 1
                out = os.path.join(HERE, "metadata", locale, "images", "tenInchScreenshots", f"{n}-{raw}.png")
                render(page(f"{HERE}/raw/tablet/{raw}.png", color, "bottom", head, sub, PHONE_W=948, gap=420, step=8), out,
                       scale=4 / 3)
                seven = out.replace("tenInch", "sevenInch")
                os.makedirs(os.path.dirname(seven), exist_ok=True)
                shutil.copyfile(out, seven)
