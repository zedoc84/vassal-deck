#!/usr/bin/env python3
"""Fiche Elgato, deuxième version (après le refus du 8 déc. 2026) : vignette et galerie bâties sur les vraies
photos du Stream Deck + de Paul (marketing/photos). Les photos sont seulement recadrées et mises à l'échelle :
écrans, bande tactile, molettes et logo ne sont jamais retouchés. Le détourage de la vignette suit le bord du
boîtier. Textes en anglais (exigence d'Elgato)."""
import importlib.util
import math
import os

from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("mm", os.path.join(HERE, "make-marketing.py"))
mm = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mm)

PH = os.path.join(HERE, "photos")
OUT = os.path.join(HERE, "out-photos")
os.makedirs(OUT, exist_ok=True)
W, H = mm.W, mm.H
font, GOLD, WHITE, MUTED, NAVY = mm.font, mm.GOLD, mm.WHITE, mm.MUTED, mm.NAVY


def photo(name):
    return Image.open(os.path.join(PH, name + ".jpg")).convert("RGB")


def save(img, name):
    img.convert("RGB").save(os.path.join(OUT, name))
    print("✔", name, img.size)


def card(img, pic, x, y, w=None, h=None, radius=22):
    """Pose une photo (recadrée, mise à l'échelle) en carte arrondie avec ombre"""
    if w is None:
        w = round(pic.width * h / pic.height)
    if h is None:
        h = round(pic.height * w / pic.width)
    p = pic.resize((w, h), Image.LANCZOS)
    mm.shadow(img, (x, y, x + w, y + h), corner=radius)
    r = mm.rounded(p, radius)
    img.paste(r, (x, y), r)
    return w, h


def detour_p1():
    """Stream Deck + de la photo p1 détouré : masque arrondi qui suit le bord du boîtier (coins relevés sur la photo)"""
    im = photo("p1-page1")
    tl, tr, br, bl = (457, 80), (1857, 72), (1854, 1421), (470, 1427)
    r = 74
    S = 4  # masque dessiné 4× plus grand puis réduit : bord lissé
    mask = Image.new("L", (im.width * S, im.height * S), 0)
    pts = []
    corners = [(tl, (1, 1)), (tr, (-1, 1)), (br, (-1, -1)), (bl, (1, -1))]
    starts = [180, 270, 0, 90]
    for ((cx, cy), (sx, sy)), a0 in zip(corners, starts):
        ox, oy = cx + sx * r, cy + sy * r
        for k in range(0, 91, 5):
            a = math.radians(a0 + k)
            pts.append(((ox + r * math.cos(a)) * S, (oy + r * math.sin(a)) * S))
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    mask = mask.resize(im.size, Image.LANCZOS).filter(ImageFilter.MinFilter(7))  # 3 px en retrait : aucun liseré du décor
    box = (440, 56, 1876, 1449)
    dev = im.crop(box)
    dev.putalpha(mask.crop(box))
    return dev


def paste_device(img, dev, x, y, h):
    w = round(dev.width * h / dev.height)
    d = dev.resize((w, h), Image.LANCZOS)
    sh = Image.new("RGBA", img.size, (0, 0, 0, 0))
    a = d.split()[3].point(lambda v: int(v * 0.75))
    blob = Image.new("RGBA", d.size, (0, 0, 0, 255))
    blob.putalpha(a)
    sh.paste(blob, (x, y + 22), blob)
    sh = sh.filter(ImageFilter.GaussianBlur(26))
    img.paste(sh, (0, 0), sh)
    img.paste(d, (x, y), d)
    return w


def thumbnail():
    img = mm.background()
    d = ImageDraw.Draw(img)
    lg = mm.logo(118)
    img.paste(lg, (110, 175), lg)
    d.text((110, 318), "VASSAL DECK", font=font(mm.ANTON, 140), fill=WHITE)
    d.rectangle([116, 503, 236, 511], fill=GOLD)
    mm.text(d, (110, 545), "Play VASSAL wargames\nfrom your Stream Deck", font(mm.INTER_SB, 44), spacing=14)
    x = 110
    for lab in ("Any VASSAL module", "Keys and dials", "Free"):
        x += mm.chip(d, x, 735, lab) + 16
    paste_device(img, detour_p1(), 960, 44, 872)
    save(img, "thumbnail.png")


def gallery_table():
    """1 — la partie sur l'écran et sur le Stream Deck +, au même moment"""
    img = mm.background()
    mm.heading(img, "Your VASSAL game, on your Stream Deck",
               "The module's own buttons, turn and phase, dice and the log stay on your keys and update live while you play.", width=1700)
    screen = photo("p7-setup").crop((30, 100, 1449, 1285))
    deck = photo("p5-page2").crop((500, 30, 2045, 1449))
    h = 580
    ws = round(screen.width * h / screen.height)
    wd = round(deck.width * h / deck.height)
    x = (W - (ws + 44 + wd)) // 2
    card(img, screen, x, 330, h=h)
    card(img, deck, x + ws + 44, 330, h=h)
    save(img, "gallery-1-table.png")


def gallery_pages():
    """2 — les boutons du module, page par page (rangée du haut de quatre photos)"""
    img = mm.background()
    mm.heading(img, "Every toolbar button, page by page",
               "Keys fill up with the module's own buttons, in toolbar order, with no setup. The Page key shows the rest.", width=1700)
    d = ImageDraw.Draw(img)
    rows = [("p1-page1", (590, 180, 1720, 400), "Page 1"), ("p5-page2", (650, 170, 1880, 400), "Page 2"),
            ("p2-page3", (615, 185, 1890, 420), "Page 3"), ("p3-page4", (650, 175, 1835, 405), "Page 4")]
    cw, gx, ch = 800, 56, 160
    x0 = (W - (2 * cw + gx)) // 2
    for i, (n, box, lab) in enumerate(rows):
        bw = box[2] - box[0]
        cy = (box[1] + box[3]) / 2
        bh = bw * ch / cw  # même rapport que la carte : aucune déformation de la photo
        pic = photo(n).crop((box[0], round(cy - bh / 2), box[2], round(cy + bh / 2)))
        x = x0 + (i % 2) * (cw + gx)
        y = 420 + (i // 2) * (ch + 100)
        d.text((x, y - 38), lab.upper(), font=font(mm.INTER_B, 22), fill=GOLD)
        card(img, pic, x, y, w=cw, h=ch, radius=16)
    save(img, "gallery-2-pages.png")


def gallery_dials():
    """3 — molettes et bande tactile (photo p5, recadrée)"""
    img = mm.background()
    mm.heading(img, "Made for Stream Deck +",
               "The touch strip shows live values; each dial has its own job.", width=1700)
    d = ImageDraw.Draw(img)
    box = (560, 650, 1990, 1420)
    pic = photo("p5-page2").crop(box)
    x, y, h = 110, 300, 560
    w, _ = card(img, pic, x, y, h=h)
    s = w / pic.width
    dials = [776, 1102, 1434, 1766]
    for i, dx in enumerate(dials):
        cx = x + round((dx - box[0]) * s)
        d.ellipse([cx - 22, y + h + 14, cx + 22, y + h + 58], fill=GOLD)
        d.text((cx, y + h + 36), str(i + 1), font=font(mm.ANTON, 28), fill=NAVY, anchor="mm")
    items = [("Vassal button", "Turn: browse every button.\nPush: press it."),
             ("Turn", "Turn: next or previous phase.\nPush: turn window."),
             ("Dice", "Turn: choose the dice.\nPush: roll."),
             ("Map", "Turn: zoom.\nPush: switch to scrolling.")]
    tx, ty = x + w + 70, 318
    for i, (t, sub) in enumerate(items):
        yy = ty + i * 146
        d.ellipse([tx, yy, tx + 44, yy + 44], fill=GOLD)
        d.text((tx + 22, yy + 22), str(i + 1), font=font(mm.ANTON, 28), fill=NAVY, anchor="mm")
        d.text((tx + 66, yy + 2), t, font=font(mm.INTER_B, 30), fill=WHITE)
        mm.text(d, (tx + 66, yy + 46), sub, font(mm.INTER, 23), fill=MUTED, spacing=8)
    save(img, "gallery-3-dials.png")


if __name__ == "__main__":
    thumbnail()
    gallery_table()
    gallery_pages()
    gallery_dials()
