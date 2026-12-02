#!/usr/bin/env python3
"""Images de la fiche Elgato Marketplace (textes en anglais, exigence d'Elgato) :
  app-icon-288.png (288 × 288), thumbnail.png et gallery-1…4.png (1920 × 960), PNG opaques.
Sources : faces de touches rendues par l'extension dans un vrai Vassal (test/demo/out), capture de Vassal
(module de démonstration original), captures de l'inspecteur (test/marketing-src). Aucune image tierce,
aucun appareil Elgato dessiné."""
import base64, io, json, math, os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, ".."))
FACES = os.path.join(ROOT, "test", "demo", "out")
SHOT = os.path.join(ROOT, "test", "demo", "vassal-shot.png")
PI = os.path.join(ROOT, "test", "marketing-src")
OUT = os.path.join(HERE, "out")
os.makedirs(OUT, exist_ok=True)

ANTON = "/usr/share/fonts/truetype/google-fonts/ofl/anton/Anton-Regular.ttf"
INTER = "/usr/share/fonts/opentype/inter/Inter-Regular.otf"
INTER_M = "/usr/share/fonts/opentype/inter/Inter-Medium.otf"
INTER_SB = "/usr/share/fonts/opentype/inter/Inter-SemiBold.otf"
INTER_B = "/usr/share/fonts/opentype/inter/Inter-Bold.otf"

NAVY = (14, 20, 32)
NAVY2 = (24, 34, 52)
GOLD = (224, 180, 76)
WHITE = (241, 243, 246)
MUTED = (160, 176, 198)
W, H = 1920, 960


def font(path, size):
    return ImageFont.truetype(path, size)


def background():
    img = Image.new("RGB", (W, H), NAVY)
    d = ImageDraw.Draw(img)
    for y in range(H):  # dégradé diagonal discret
        t = y / H
        d.line([(0, y), (W, y)], fill=tuple(int(NAVY[i] + (NAVY2[i] - NAVY[i]) * t) for i in range(3)))
    # trame d'hexagones (carte de wargame), très discrète
    over = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    o = ImageDraw.Draw(over)
    r = 58
    for c in range(-1, int(W / (r * 1.5)) + 2):
        for row in range(-1, int(H / (r * math.sqrt(3))) + 2):
            x = c * r * 1.5
            y = row * r * math.sqrt(3) + (r * math.sqrt(3) / 2 if c % 2 else 0)
            pts = [(x + r * math.cos(math.pi / 3 * i), y + r * math.sin(math.pi / 3 * i)) for i in range(6)]
            o.polygon(pts, outline=GOLD + (16,))
    img.paste(over, (0, 0), over)
    return img


def logo(size):
    """Le logo du plugin (hexagone doré, 6 touches), dessiné en haute résolution"""
    U = size * 4
    im = Image.new("RGBA", (U, U), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    c = U / 2
    R = U * 0.47
    pts = [(c + R * math.cos(math.pi / 3 * i), c + R * math.sin(math.pi / 3 * i)) for i in range(6)]
    d.polygon(pts, fill=NAVY + (255,))
    d.line(pts + pts[:2], fill=GOLD + (255,), width=int(U * 0.045), joint="curve")  # pts[:2] : ferme proprement le dernier angle
    k = U * 0.15
    g = U * 0.035
    x0 = c - (3 * k + 2 * g) / 2
    y0 = c - (2 * k + g) / 2
    for r in range(2):
        for col in range(3):
            x = x0 + col * (k + g)
            y = y0 + r * (k + g)
            d.rounded_rectangle([x, y, x + k, y + k], radius=int(k * 0.2), fill=(GOLD if (r, col) == (1, 2) else WHITE) + (255,))
    return im.resize((size, size), Image.LANCZOS)


def face(name, size):
    im = Image.open(os.path.join(FACES, f"{name}.png")).convert("RGBA")
    im = im.resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * 0.13), fill=255)
    im.putalpha(mask)
    return im


def shadow(img, box, radius=28, offset=(0, 14), alpha=150, corner=30):
    x0, y0, x1, y1 = box
    sh = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([x0 + offset[0], y0 + offset[1], x1 + offset[0], y1 + offset[1]], radius=corner, fill=(0, 0, 0, alpha))
    sh = sh.filter(ImageFilter.GaussianBlur(radius))
    img.paste(sh, (0, 0), sh)


def key_panel(img, names, x, y, key, gap, cols, pad=26):
    """Grille de touches posée sur un panneau sombre (pas un appareil : juste les touches)"""
    rows = math.ceil(len(names) / cols)
    pw = cols * key + (cols - 1) * gap + 2 * pad
    ph = rows * key + (rows - 1) * gap + 2 * pad
    shadow(img, (x, y, x + pw, y + ph), corner=36)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([x, y, x + pw, y + ph], radius=36, fill=(8, 10, 14), outline=(52, 60, 74), width=2)
    pos = {}
    for i, n in enumerate(names):
        if n is None:
            continue
        cx = x + pad + (i % cols) * (key + gap)
        cy = y + pad + (i // cols) * (key + gap)
        f = face(n, key)
        img.paste(f, (cx, cy), f)
        pos[n] = (cx, cy)
    return pw, ph, pos


def text(d, xy, s, f, fill=WHITE, anchor="la", spacing=10):
    d.multiline_text(xy, s, font=f, fill=fill, anchor=anchor, spacing=spacing)


def wrap(d, s, f, width):
    words, lines, cur = s.split(), [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if d.textlength(t, font=f) <= width:
            cur = t
        else:
            lines.append(cur)
            cur = w
    lines.append(cur)
    return "\n".join(lines)


def chip(d, x, y, label, f=None, fg=WHITE, bg=(36, 48, 70), border=(70, 86, 112)):
    f = f or font(INTER_SB, 26)
    tw = d.textlength(label, font=f)
    d.rounded_rectangle([x, y, x + tw + 44, y + 54], radius=27, fill=bg, outline=border, width=2)
    d.text((x + 22, y + 27), label, font=f, fill=fg, anchor="lm")
    return tw + 44


def heading(img, title, sub, x=110, y=88, width=1700):
    d = ImageDraw.Draw(img)
    d.text((x, y), title.upper(), font=font(ANTON, 76), fill=WHITE)
    d.rectangle([x, y + 112, x + 90, y + 118], fill=GOLD)
    f = font(INTER_M, 32)
    text(d, (x, y + 142), wrap(d, sub, f, width), f, fill=MUTED, spacing=12)


def rounded(im, r):
    im = im.convert("RGBA")
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.width - 1, im.height - 1], radius=r, fill=255)
    im.putalpha(mask)
    return im


def save(img, name):
    img.convert("RGB").save(os.path.join(OUT, name), optimize=True)
    print("✔", name, img.size)


# --------------------------------------------------------------------------
def app_icon():
    S = 288
    img = Image.new("RGB", (S, S), NAVY)
    d = ImageDraw.Draw(img)
    for y in range(S):
        t = y / S
        d.line([(0, y), (S, y)], fill=tuple(int(NAVY[i] + (NAVY2[i] - NAVY[i]) * t) for i in range(3)))
    lg = logo(190)
    img.paste(lg, ((S - 190) // 2, 18), lg)
    d.text((S / 2, 240), "VASSAL DECK", font=font(ANTON, 46), fill=WHITE, anchor="mm")
    save(img, "app-icon-288.png")


def thumbnail():
    img = background()
    d = ImageDraw.Draw(img)
    lg = logo(150)
    img.paste(lg, (110, 150), lg)
    d.text((110, 330), "VASSAL DECK", font=font(ANTON, 150), fill=WHITE)
    d.rectangle([116, 525, 236, 533], fill=GOLD)
    f = font(INTER_SB, 44)
    text(d, (110, 565), "Play VASSAL wargames\nfrom your Stream Deck", f, spacing=14)
    x = 110
    for lab in ("Any module", "Turn · Dice · VP · Log", "Free"):
        x += chip(d, x, 735, lab) + 16
    names = ["combat-03", "morale", "wx", "turn", "vpblue-03", "vpred", "log", "undo", "a2", "a5", "a6", "a7"]
    key_panel(img, names, 1000, 170, 178, 22, 4)
    save(img, "thumbnail.png")


def gallery_toolbar():
    """1 — la barre d'outils du module devient des touches"""
    img = background()
    heading(img, "Your module's toolbar, on your keys",
            "Vassal button keys fill up by themselves with the module's own buttons, in toolbar order. No per-game setup: it works with any VASSAL module.")
    d = ImageDraw.Draw(img)
    shot = Image.open(SHOT).convert("RGB")
    bar = shot.crop((0, 20, 1000, 75))  # barre d'outils de Vassal (capture réelle)
    bar = bar.resize((int(bar.width * 1.7), int(bar.height * 1.7)), Image.LANCZOS)
    bx, by = (W - bar.width) // 2, 400
    shadow(img, (bx, by, bx + bar.width, by + bar.height), corner=14)
    img.paste(rounded(bar, 14), (bx, by), rounded(bar, 14))
    d.rounded_rectangle([bx - 6, by - 6, bx + bar.width + 6, by + bar.height + 6], radius=18, outline=GOLD, width=4)
    d.text((bx, by - 44), "VASSAL TOOLBAR", font=font(INTER_B, 22), fill=GOLD)
    # flèche
    ax = W // 2
    d.polygon([(ax - 26, 528), (ax + 26, 528), (ax, 560)], fill=GOLD)
    d.rectangle([ax - 5, 500, ax + 5, 530], fill=GOLD)
    names = ["a0", "a1", "a2", "a3", "a4", "a5", "a6", "a7"]
    key = 168
    pw = 8 * key + 7 * 18 + 52
    key_panel(img, names, (W - pw) // 2, 590, key, 18, 8)
    save(img, "gallery-1-toolbar.png")


def gallery_glance():
    """2 — la partie d'un coup d'œil"""
    img = background()
    heading(img, "Your game at a glance",
            "Turn and phase, dice results, victory points, weather and the last log lines stay on your keys and update live.", width=860)
    d = ImageDraw.Draw(img)
    shot = Image.open(SHOT).convert("RGB").crop((0, 0, 1810, 1080))
    sw = 860
    sh_ = int(shot.height * sw / shot.width)
    shot = shot.resize((sw, sh_), Image.LANCZOS)
    sx, sy = 110, 330
    shadow(img, (sx, sy, sx + sw, sy + sh_), corner=16)
    img.paste(rounded(shot, 16), (sx, sy), rounded(shot, 16))
    d.text((sx, sy + sh_ + 22), "VASSAL · demo module with original artwork", font=font(INTER_M, 22), fill=MUTED)
    items = [("turn", "Turn & phase", "Press: next phase\nHold: previous"),
             ("combat-03", "Dice", "Rolls the module's\ndice, shows the result"),
             ("vpblue-03", "Victory points", "Press: +1\nHold: −1"),
             ("wx", "Random tables", "Weather, events…"),
             ("log", "Log", "Last reports from\nthe chat log"),
             ("vpred", "Any property", "Read or change any\nglobal property")]
    key = 140
    x0, y0 = 1050, 130
    for i, (n, t, s) in enumerate(items):
        cx = x0 + (i % 2) * 420
        cy = y0 + (i // 2) * 260
        shadow(img, (cx, cy, cx + key, cy + key), corner=20, radius=16, offset=(0, 8), alpha=120)
        f = face(n, key)
        img.paste(f, (cx, cy), f)
        d.text((cx + key + 20, cy + 22), t, font=font(INTER_B, 27), fill=WHITE)
        text(d, (cx + key + 20, cy + 62), s, font(INTER, 21), fill=MUTED, spacing=8)
    save(img, "gallery-2-glance.png")


def dial_strip(fb, w=400, h=200):
    """Écran tactile d'une molette, disposition « $A1 » du SDK (titre, icône, valeur) : approximation fidèle"""
    im = Image.new("RGB", (w, h), (18, 18, 20))
    d = ImageDraw.Draw(im)
    d.text((24, 22), fb.get("title", ""), font=font(INTER_SB, 30), fill=(210, 214, 220))
    if fb.get("icon"):
        ic = Image.open(io.BytesIO(base64.b64decode(fb["icon"].split(",", 1)[1]))).convert("RGBA").resize((116, 116), Image.LANCZOS)
        im.paste(ic, (24, 70), ic)
    val = fb.get("value", "")
    f = font(INTER_B, 40)
    while d.textlength(val, font=f) > w - 170 and f.size > 20:
        f = font(INTER_B, f.size - 2)
    d.text((w - 24, 128), val, font=f, fill=WHITE, anchor="rm")
    return im


def gallery_dials():
    """3 — molettes du Stream Deck + et + XL"""
    img = background()
    heading(img, "Made for dials too",
            "On Stream Deck + and + XL, turn a dial to browse every button of the module, change phase, adjust victory points or zoom and scroll the map.")
    d = ImageDraw.Draw(img)
    cards = [("dialBtn", "Browse buttons", "Turn to choose · push to press"),
             ("dialTurn", "Turn & phase", "Turn to change phase"),
             ("dialVP", "Victory points", "Turn to add or remove"),
             ("dialMap", "Map", "Zoom · push to scroll")]
    cw, gap = 400, 40
    x = (W - (4 * cw + 3 * gap)) // 2
    for n, t, s in cards:
        fb = json.load(open(os.path.join(FACES, f"{n}.json")))
        strip = dial_strip(fb)
        shadow(img, (x, 420, x + cw, 420 + 200), corner=18)
        img.paste(rounded(strip, 18), (x, 420), rounded(strip, 18))
        # molette
        cx, cy, r = x + cw // 2, 760, 62
        d.ellipse([cx - r - 10, cy - r - 10, cx + r + 10, cy + r + 10], fill=(8, 10, 14), outline=(52, 60, 74), width=2)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(40, 44, 52), outline=(90, 96, 108), width=3)
        for k in range(24):
            a = 2 * math.pi * k / 24
            d.line([(cx + (r - 10) * math.cos(a), cy + (r - 10) * math.sin(a)), (cx + (r - 2) * math.cos(a), cy + (r - 2) * math.sin(a))], fill=(110, 116, 128), width=3)
        d.arc([cx - r - 30, cy - r - 30, cx + r + 30, cy + r + 30], start=200, end=250, fill=GOLD, width=6)
        d.arc([cx - r - 30, cy - r - 30, cx + r + 30, cy + r + 30], start=290, end=340, fill=GOLD, width=6)
        d.text((x + cw // 2, 655), t, font=font(INTER_B, 30), fill=WHITE, anchor="mm")
        d.text((x + cw // 2, 868), s, font=font(INTER_M, 24), fill=MUTED, anchor="mm")
        x += cw + gap
    save(img, "gallery-3-dials.png")


def stack(parts, width, gap=18):
    """Empile des captures à la même largeur (fond transparent)"""
    rs = [pp.resize((width, int(pp.height * width / pp.width)), Image.LANCZOS) for pp in parts]
    out = Image.new("RGBA", (width, sum(r.height for r in rs) + gap * (len(rs) - 1)), (0, 0, 0, 0))
    y = 0
    for r in rs:
        rr = rounded(r, 10)
        out.paste(rr, (0, y), rr)
        y += r.height + gap
    return out


def gallery_setup():
    """4 — installation en trois étapes (captures réelles de l'inspecteur et de Vassal)"""
    img = background()
    heading(img, "Set up once, then just play",
            "The plugin installs its free VASSAL extension for you. Pair once with a code: only your VASSAL can drive your Stream Deck.")
    d = ImageDraw.Draw(img)
    pw = 464
    pi1 = Image.open(os.path.join(PI, "pi-install.png")).convert("RGB")
    pic1 = stack([pi1.crop((0, 515, 760, 690))], pw)
    shot = Image.open(SHOT).convert("RGB")
    bar = shot.crop((900, 18, 1130, 82)).resize((230 * 4, 64 * 4), Image.LANCZOS)
    bd = ImageDraw.Draw(bar)
    bd.rounded_rectangle([(986 - 900) * 4, (31 - 18) * 4, (1030 - 900) * 4, (72 - 18) * 4], radius=28, outline=GOLD, width=12)
    chat = shot.crop((0, 99, 330, 120))
    pic2 = stack([bar, chat], pw)
    pi2 = Image.open(os.path.join(PI, "pi-connected.png")).convert("RGB")
    pic3 = stack([pi2.crop((0, 12, 760, 70)), pi2.crop((0, 770, 760, 955))], pw)
    steps = [("1", "Install the extension", "One click in any key's settings", pic1),
             ("2", "Open any module", "A Vassal Deck dot appears in the toolbar", pic2),
             ("3", "Pair once", "Enter the code in VASSAL — done", pic3)]
    cw, gap = 520, 50
    x = (W - (3 * cw + 2 * gap)) // 2
    for num, t, sub, pic in steps:
        y = 360
        shadow(img, (x, y, x + cw, y + 460), corner=26)
        d.rounded_rectangle([x, y, x + cw, y + 460], radius=26, fill=(22, 30, 46), outline=(56, 70, 94), width=2)
        d.ellipse([x + 28, y + 28, x + 88, y + 88], fill=GOLD)
        d.text((x + 58, y + 58), num, font=font(ANTON, 36), fill=NAVY, anchor="mm")
        d.text((x + 108, y + 36), t, font=font(INTER_B, 30), fill=WHITE)
        d.text((x + 108, y + 76), sub, font=font(INTER_M, 20), fill=MUTED)
        if pic.height > 300:
            pic = pic.resize((int(pic.width * 300 / pic.height), 300), Image.LANCZOS)
        img.paste(pic, (x + (cw - pic.width) // 2, y + 125 + (310 - pic.height) // 2), pic)
        x += cw + gap
    x = 110
    for lab in ("Local only (127.0.0.1)", "Two-way pairing", "VASSAL 3.7+", "macOS & Windows", "English & French"):
        x += chip(d, x, 862, lab, f=font(INTER_SB, 22)) + 14
    save(img, "gallery-4-setup.png")


def gallery_profile():
    """5 — profil prêt à l'emploi (32 touches)"""
    img = background()
    heading(img, "Ready-made profiles",
            "Install a profile in one click: module buttons on top, then turn, dice, victory points, log, undo and map controls.", x=110, width=560)
    grid = ["a0", "a1", "a2", "a3", "a4", "a5", "a6", "a7",
            "a8", "a9", "a10", "a11", "a12", "a13", "prev", "next",
            "turn", "combat", "morale", "vpblue", "vpred", "weather", "log", "undo",
            "zin", "zout", "d10", "note", "save", "step", "cmd", "wx"]
    key_panel(img, grid, 770, 215, 120, 12, 8, pad=24)
    d = ImageDraw.Draw(img)
    d.text((110, 560), "PROFILES INCLUDED FOR", font=font(INTER_B, 22), fill=GOLD)
    x = 110
    y = 600
    for lab in ("Stream Deck", "Mini", "XL", "Neo", "Stream Deck +", "+ XL", "Mobile", "Virtual"):
        w = chip(d, x, y, lab, f=font(INTER_SB, 24))
        x += w + 12
        if x > 520:
            x, y = 110, y + 70
    save(img, "gallery-5-profile.png")


if __name__ == "__main__":
    app_icon()
    thumbnail()
    gallery_toolbar()
    gallery_glance()
    gallery_dials()
    gallery_setup()
    gallery_profile()
