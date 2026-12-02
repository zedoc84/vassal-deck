#!/usr/bin/env python3
"""Icônes du plugin Vassal Deck, dans le style de VTT Deck : glyphe blanc ;
imgs/actions = fond transparent 20/40 px ; imgs/keys = carré coloré 72/144 px ;
imgs/plugin = icône de la boutique (288/576) et de la catégorie (28/56).
Usage : python3 tools/make-icons.py"""
import math, os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "com.medilase.vassal-deck.sdPlugin", "imgs")
U = 512  # dessin en haute résolution puis réduction (anticrénelage)
W = (255, 255, 255, 255)
T0 = (0, 0, 0, 0)
COLORS = {
    "button": (52, 92, 140), "turn": (150, 108, 30), "property": (36, 118, 128), "dice": (138, 38, 48),
    "command": (98, 66, 140), "map": (56, 110, 62), "game": (70, 74, 88), "log": (110, 84, 60),
}
NAVY = (24, 30, 44)
GOLD = (224, 180, 76, 255)


def hexagon(d, cx, cy, r, **kw):
    pts = [(cx + r * math.cos(math.pi / 3 * i), cy + r * math.sin(math.pi / 3 * i)) for i in range(6)]
    d.polygon(pts, **kw)
    return pts


def button(d):
    # bouton de barre d'outils enfoncé par un doigt (flèche)
    d.rounded_rectangle([70, 120, 442, 330], radius=48, outline=W, width=34)
    d.rounded_rectangle([140, 185, 372, 265], radius=20, fill=W)
    d.polygon([(330, 300), (330, 470), (372, 425), (410, 495), (440, 480), (402, 410), (462, 410)], fill=W)


def turn(d):
    # sablier
    d.polygon([(120, 60), (392, 60), (256, 256)], outline=W, width=34)
    d.polygon([(120, 452), (392, 452), (256, 256)], outline=W, width=34)
    d.polygon([(170, 410), (342, 410), (256, 300)], fill=W)
    d.rectangle([90, 40, 422, 76], fill=W)
    d.rectangle([90, 436, 422, 472], fill=W)


def prop(d):
    # jauge + / −
    d.rounded_rectangle([60, 180, 452, 332], radius=40, outline=W, width=30)
    d.rounded_rectangle([90, 210, 300, 302], radius=20, fill=W)
    d.rectangle([380, 60, 410, 160], fill=W)
    d.rectangle([345, 95, 445, 125], fill=W)
    d.rectangle([345, 385, 445, 415], fill=W)


def dice(d):
    d.rounded_rectangle([70, 70, 442, 442], radius=70, outline=W, width=34)
    for (x, y) in [(170, 170), (342, 170), (256, 256), (170, 342), (342, 342)]:
        d.ellipse([x - 34, y - 34, x + 34, y + 34], fill=W)


def command(d):
    d.rounded_rectangle([50, 140, 462, 372], radius=50, outline=W, width=32)
    # « ⌘ » simplifié : quatre boucles
    for (x, y) in [(200, 210), (312, 210), (200, 302), (312, 302)]:
        d.ellipse([x - 34, y - 34, x + 34, y + 34], outline=W, width=20)
    d.rectangle([200, 236, 312, 276], fill=W)
    d.rectangle([236, 210, 276, 302], fill=W)


def mapg(d):
    pts = [(50, 120), (190, 70), (322, 120), (462, 70), (462, 392), (322, 442), (190, 392), (50, 442)]
    d.polygon(pts, outline=W, width=32)
    d.line([(190, 70), (190, 392)], fill=W, width=26)
    d.line([(322, 120), (322, 442)], fill=W, width=26)


def game(d):
    # flèche d'annulation
    d.arc([96, 120, 416, 440], start=200, end=500, fill=W, width=44)
    d.polygon([(70, 120), (210, 120), (100, 250)], fill=W)


def log(d):
    for k, w in enumerate([340, 300, 340, 220]):
        y = 110 + k * 90
        d.rounded_rectangle([86, y, 86 + w, y + 40], radius=20, fill=W)


GLYPHS = {"button": button, "turn": turn, "property": prop, "dice": dice, "command": command, "map": mapg, "game": game, "log": log}


def glyph_image(fn, scale=1.0):
    im = Image.new("RGBA", (U, U), T0)
    fn(ImageDraw.Draw(im))
    if scale != 1.0:
        s = int(U * scale)
        small = im.resize((s, s), Image.LANCZOS)
        im = Image.new("RGBA", (U, U), T0)
        im.paste(small, ((U - s) // 2, (U - s) // 2), small)
    return im


def save(im, path, size):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.resize((size, size), Image.LANCZOS).save(path)


def key_image(name):
    c = COLORS[name]
    bg = Image.new("RGBA", (U, U), c + (255,))
    # léger dégradé vers le bas
    grad = Image.new("RGBA", (U, U), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    for y in range(U):
        gd.line([(0, y), (U, y)], fill=(0, 0, 0, int(70 * y / U)))
    bg = Image.alpha_composite(bg, grad)
    return Image.alpha_composite(bg, glyph_image(GLYPHS[name], 0.62))


def plugin_icon():
    im = Image.new("RGBA", (U, U), NAVY + (255,))
    d = ImageDraw.Draw(im)
    # hexagone de wargame
    hexagon(d, 256, 256, 210, outline=GOLD, width=22)
    # touches de Stream Deck (3 × 2) dans l'hexagone
    for r in range(2):
        for col in range(3):
            x = 136 + col * 84
            y = 190 + r * 84
            fill = (255, 255, 255, 255) if (r, col) != (1, 2) else GOLD
            d.rounded_rectangle([x, y, x + 66, y + 66], radius=14, fill=fill)
    return im


def category_icon():
    im = Image.new("RGBA", (U, U), T0)
    d = ImageDraw.Draw(im)
    hexagon(d, 256, 256, 230, outline=W, width=40)
    for r in range(2):
        for col in range(3):
            x = 130 + col * 92
            y = 170 + r * 92
            d.rounded_rectangle([x, y, x + 70, y + 70], radius=14, fill=W)
    return im


def main():
    for name, fn in GLYPHS.items():
        g = glyph_image(fn)
        save(g, f"{ROOT}/actions/{name}.png", 20)
        save(g, f"{ROOT}/actions/{name}@2x.png", 40)
        k = key_image(name)
        save(k, f"{ROOT}/keys/{name}.png", 72)
        save(k, f"{ROOT}/keys/{name}@2x.png", 144)
    p = plugin_icon()
    save(p, f"{ROOT}/plugin/marketplace.png", 288)
    save(p, f"{ROOT}/plugin/marketplace@2x.png", 576)
    c = category_icon()
    save(c, f"{ROOT}/plugin/category.png", 28)
    save(c, f"{ROOT}/plugin/category@2x.png", 56)
    print("icônes écrites dans", os.path.normpath(ROOT))


if __name__ == "__main__":
    main()
