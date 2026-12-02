#!/usr/bin/env python3
"""
Fabrique les profils Stream Deck prêts à l'emploi fournis avec le plugin Vassal Deck :
  com.medilase.vassal-deck.sdPlugin/profiles/vassal-deck-<15|xl|plus|plusxl|neo|mini|mobile|vsd>.streamDeckProfile

Même format que VTT Deck (« Version 2.0 » des profils exportés par l'application Stream Deck, archive zip) :
  <UUID>.sdProfile/manifest.json                    nom, modèle d'appareil, pages
  <UUID>.sdProfile/Profiles/<page>/manifest.json    touches de la page (« colonne,ligne »)
Les UUID sont dérivés des noms (uuid5) : relancer le script donne exactement les mêmes fichiers.

Disposition : les rangées du haut sont des touches « Bouton Vassal » automatiques (elles se remplissent
avec les boutons du module, dans l'ordre de la barre d'outils) terminées par « Page suivante » ;
la dernière rangée donne le tour, les dés, le journal, l'annulation et l'enregistrement.
Usage : python3 tools/make-profiles.py
"""
import io, json, os, uuid, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
PLUGIN = os.path.normpath(os.path.join(HERE, "..", "com.medilase.vassal-deck.sdPlugin"))
OUT = os.path.join(PLUGIN, "profiles")
NS = uuid.UUID("8c1d2f54-6a3b-4e1f-9b7d-3f2a6c5e8d10")
ALPHA = "0123456789ABCDEFGHIJKLMNOPQRSTVW"
PREFIX = "com.medilase.vassal-deck"

ACTION_NAMES = {
    "button": "Vassal button", "turn": "Turn", "property": "Property", "dice": "Dice",
    "command": "Command", "map": "Map", "game": "Game", "log": "Log",
}

# type d'appareil (manifest « DeviceType ») → modèle, colonnes, lignes, suffixe de fichier
DEVICES = {
    0: ("20GAA9902", 5, 3, "15"),
    2: ("20GAT9901", 8, 4, "xl"),
    7: ("20GBD9901", 4, 2, "plus"),  # référence 10GBD9901 (à confirmer sur un vrai Stream Deck +)
    9: ("20GBJ9901", 4, 2, "neo"),
    1: ("20GAI9901", 3, 2, "mini"),
    # Stream Deck + XL : 36 touches (9 × 4), 6 molettes. Modèle déduit de la référence 10GBX9901 :
    # à confirmer en exportant un profil depuis un vrai Stream Deck + XL.
    13: ("20GBX9901", 9, 4, "plusxl"),
    # Stream Deck Mobile (iPhone, iPad, Android) : 6 touches dans l'app gratuite, 15 ou plus avec l'abonnement.
    # Profil en 5 × 3 dont le coin 3 × 2 (en haut à gauche) reprend la disposition du Mini.
    # Modèle « VSD/WiFi » relevé dans d'anciens exports : À CONFIRMER avec un export de l'app Stream Deck 7.
    3: ("VSD/WiFi", 5, 3, "mobile"),
    # Virtual Stream Deck (Stream Deck 7.0 et plus) : grille réglable jusqu'à 8 × 8 = « écran du MJ » de 64 touches.
    # Modèle inconnu : À REMPLACER par la valeur « Device.Model » d'un profil exporté depuis un Virtual Stream Deck.
    11: (os.environ.get("VSD_MODEL", "VSD/Virtual"), 8, 8, "vsd"),
}
# modèles encore à confirmer par un export réel (le script le rappelle à chaque génération)
UNCONFIRMED = {3: "Stream Deck Mobile", 11: "Virtual Stream Deck"}
# appareils avec molettes et écran tactile
ENCODER_DEVICES = {7, 13}


def uid(*parts):
    return uuid.uuid5(NS, "/".join(map(str, parts)))


def page_dir(u):
    n = int.from_bytes(u.bytes, "big") << 2
    return "".join(ALPHA[(n >> (5 * (25 - i))) & 31] for i in range(26)) + "Z"


def state(**extra):
    s = {"FontFamily": "", "FontSize": 9, "FontStyle": "", "FontUnderline": False, "OutlineThickness": 2,
         "ShowTitle": True, "TitleAlignment": "bottom", "TitleColor": "#ffffff"}
    s.update(extra)
    return s


# --- raccourcis de touches -------------------------------------------------
def A(action, **settings):
    return ("plugin", action, settings)

def auto(): return A("button", mode="auto")
def nxt(): return A("game", op="pageNext")
def prv(): return A("game", op="pagePrev")
def turn(): return A("turn")
def dice(): return A("dice")
def log(): return A("log")
def undo(): return A("game", op="undo")
def step(): return A("game", op="step")
def save(): return A("game", op="save")
def zin(): return A("map", op="zoomIn")
def zout(): return A("map", op="zoomOut")

# molettes (de gauche à droite)
DIALS = {
    "plus": [auto(), turn(), dice(), A("map")],
    "plusxl": [auto(), turn(), dice(), A("map"), A("game"), log()],
}

LAYOUTS = {
    "15": [[auto()] * 5, [auto()] * 4 + [nxt()], [turn(), dice(), log(), undo(), save()]],
    "mobile": [[auto()] * 5, [auto()] * 4 + [nxt()], [turn(), dice(), log(), undo(), save()]],
    "xl": [[auto()] * 8, [auto()] * 8, [auto()] * 6 + [prv(), nxt()], [turn(), dice(), log(), undo(), step(), save(), zin(), zout()]],
    "plusxl": [[auto()] * 9, [auto()] * 9, [auto()] * 7 + [prv(), nxt()], [turn(), dice(), log(), undo(), step(), save(), zin(), zout(), A("game", op="note", text="Fin du tour")]],
    "plus": [[auto()] * 3 + [nxt()], [turn(), dice(), log(), undo()]],
    "neo": [[auto()] * 3 + [nxt()], [turn(), dice(), log(), undo()]],
    "mini": [[auto()] * 2 + [nxt()], [turn(), dice(), undo()]],
    "vsd": [[auto()] * 8] * 5 + [[auto()] * 6 + [prv(), nxt()], [turn(), dice(), dice(), log(), log(), undo(), step(), save()], [zin(), zout(), A("map", op="up"), A("map", op="down"), A("map", op="left"), A("map", op="right"), A("game", op="note", text="Fin du tour"), A("command", label="Commande")]],
}

def plugin_action(key_prefix, pos, k):
    _, action, settings = k
    return {"ActionID": str(uid(key_prefix, pos)), "LinkedTitle": True, "Name": ACTION_NAMES[action],
            "Settings": dict(settings), "State": 0, "States": [state()],
            "UUID": f"{PREFIX}.{action}"}


def build_page(key_prefix, rows, pages, device_type, is_folder=False, dials=None):
    """Retourne l'UUID de la page ; ajoute la page (et ses sous-dossiers) dans « pages »."""
    page_uuid = uid(key_prefix, "page")
    actions = {}
    images = {}
    if is_folder:
        actions["0,0"] = {"ActionID": str(uid(key_prefix, "back")), "LinkedTitle": False, "Name": "Open Folder",
                          "Settings": None, "State": 0, "States": [state()],
                          "UUID": "com.elgato.streamdeck.profile.backtoparent"}
    for r, row in enumerate(rows):
        for c, k in enumerate(row):
            if k is None:
                continue
            pos = f"{c},{r}"
            aid = str(uid(key_prefix, pos))
            if k[0] == "folder":
                child = build_page(f"{key_prefix}/{pos}", k[1], pages, device_type, is_folder=True)
                img_name = page_dir(uid(key_prefix, pos, "img")) + ".png"
                images[img_name] = open(os.path.join(PLUGIN, "imgs", "keys", "button@2x.png"), "rb").read()
                actions[pos] = {"ActionID": aid, "LinkedTitle": True, "Name": "Create Folder",
                                "Settings": {"ProfileUUID": str(child)}, "State": 0,
                                "States": [state(Image=f"Images/{img_name}", Title="", TitleAlignment="middle")],
                                "UUID": "com.elgato.streamdeck.profile.openchild"}
            else:
                actions[pos] = plugin_action(key_prefix, pos, k)
    controllers = [{"Actions": actions, "Type": "Keypad"}]
    if device_type in ENCODER_DEVICES:  # Stream Deck + et + XL : molettes
        enc = {f"{c},0": plugin_action(f"{key_prefix}/enc", f"{c},0", k) for c, k in enumerate(dials or [])}
        controllers.append({"Actions": enc, "Type": "Encoder"})
    pages[page_uuid] = ({"Controllers": controllers, "Icon": "", "Name": ""}, images)
    return page_uuid


def write_profile(device_type):
    model, cols, rows_n, suffix = DEVICES[device_type]
    rows = LAYOUTS[suffix]
    assert len(rows) <= rows_n and all(len(r) <= cols for r in rows), suffix
    prefix = f"vassal-deck/{suffix}"
    pages = {}
    main = build_page(prefix, rows, pages, device_type, dials=DIALS.get(suffix))
    default = uid(prefix, "default")
    pages[default] = ({"Controllers": [{"Actions": {}, "Type": "Keypad"}] + ([{"Actions": {}, "Type": "Encoder"}] if device_type in ENCODER_DEVICES else []),
                       "Icon": "", "Name": ""}, {})
    root = str(uid(prefix, "profile")).upper() + ".sdProfile"
    manifest = {"Device": {"Model": model, "UUID": ""},
                "Name": "Vassal Deck",
                "Pages": {"Current": str(main), "Default": str(default), "Pages": [str(main)]},
                "Version": "2.0"}

    buf = io.BytesIO()
    fixed = (2026, 1, 1, 0, 0, 0)

    def add_dir(z, name):
        z.writestr(zipfile.ZipInfo(name, fixed), b"")

    def add_file(z, name, data, compress=True):
        info = zipfile.ZipInfo(name, fixed)
        info.compress_type = zipfile.ZIP_DEFLATED if compress else zipfile.ZIP_STORED
        z.writestr(info, data)

    with zipfile.ZipFile(buf, "w") as z:
        add_dir(z, f"{root}/")
        add_dir(z, f"{root}/Images/")
        add_file(z, f"{root}/manifest.json", json.dumps(manifest, ensure_ascii=False, separators=(",", ":")))
        add_dir(z, f"{root}/Profiles/")
        for pu in sorted(pages, key=page_dir):
            content, images = pages[pu]
            d = f"{root}/Profiles/{page_dir(pu)}"
            add_dir(z, f"{d}/")
            add_dir(z, f"{d}/Images/")
            for name, data in sorted(images.items()):
                add_file(z, f"{d}/Images/{name}", data, compress=False)
            add_file(z, f"{d}/manifest.json", json.dumps(content, ensure_ascii=False, separators=(",", ":")))
    path = os.path.join(OUT, f"vassal-deck-{suffix}.streamDeckProfile")
    with open(path, "wb") as f:
        f.write(buf.getvalue())
    return path


def main():
    os.makedirs(OUT, exist_ok=True)
    for device_type, name in UNCONFIRMED.items():
        print(f"⚠ {name} : modèle « {DEVICES[device_type][0]} » à confirmer par un profil exporté depuis cet appareil")
    for device_type in DEVICES:
        print("✔", os.path.relpath(write_profile(device_type), PLUGIN))


if __name__ == "__main__":
    main()
