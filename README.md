# Vassal Deck

**[English](#english) · [Français](#français)**

![Vassal Deck — play VASSAL wargames from your Stream Deck](docs/thumbnail.png)

## English

Vassal Deck drives [VASSAL](https://vassalengine.org), the free wargame and board game engine, from an Elgato Stream Deck: the module's toolbar buttons, turn and phase, dice, global properties (victory points, weather…), maps and the chat log. It works with **any VASSAL module**, without changing the module.

Vassal Deck is free and open source (MIT). It is an independent project, not affiliated with the VASSAL team or with Elgato.

| Piece | Where to get it | Where it goes |
|---|---|---|
| Stream Deck plugin **Vassal Deck** (`com.medilase.vassal-deck`) | Elgato Marketplace, or `com.medilase.vassal-deck.streamDeckPlugin` on the [Releases](https://github.com/zedoc84/vassal-deck/releases) page | on the computer the Stream Deck is plugged into |
| VASSAL extension `VassalDeck.vmdx` | bundled with the plugin (one-click install), or on the Releases page | VASSAL's `plugins` folder: it loads with every module |

Current version: **1.0.1**

### How it works

The plugin opens a small server on your own computer (`127.0.0.1:3016`). The VASSAL extension connects to it, draws the keys and runs the key presses. All the game logic lives in VASSAL; the plugin only relays. Nothing is sent over the internet.

![Your module's toolbar on your keys](docs/gallery-2-pages.png)

### Install

1. Double-click `com.medilase.vassal-deck.streamDeckPlugin` (or install Vassal Deck from the Elgato Marketplace).
2. Drop any Vassal Deck key on your Stream Deck, open its settings → **Vassal extension** → **Install in Vassal**. The plugin copies `VassalDeck.vmdx` into VASSAL's plugins folder:
   - macOS: `~/Library/Application Support/VASSAL/plugins/`
   - Windows: `%APPDATA%\VASSAL\plugins\`
   - Linux: `~/.VASSAL/plugins/`

   You can also copy the file there by hand.
3. Restart VASSAL and open any module: a Vassal Deck dot appears at the right of the toolbar.
4. Click the dot and enter the **pairing code** shown in any key's settings (**Vassal connection**). You only do this once: VASSAL keeps the code in its preferences, for every module.

Green dot = connected · orange = code missing or refused · red = Stream Deck plugin not found.

A ready-made profile is included for every model (Stream Deck, Mini, XL, Neo, Stream Deck +, + XL, Mobile, Virtual): **Ready-made profile** in any key's settings.

### Actions

| Action | Press | Long press | Dial (Stream Deck + / + XL) |
|---|---|---|---|
| **Vassal button** | Presses the toolbar button (module's own icon and name) | | Turn: browse every button · push: press it |
| **Turn** | Next phase (or open the turn window) | Previous phase | Next / previous phase · push: turn window |
| **Property** | +step, or set a value | −step | ±step |
| **Dice** | Rolls the module's dice and shows the result (gold frame = new roll) | Clear | Choose the dice · push: roll |
| **Command** | Sends a named command or a hotkey to the module (like a Global Hotkey) | | Push: send |
| **Map** | Zoom in/out, scroll | | Zoom · push: switch to horizontal, then vertical scrolling |
| **Game** | Undo, step forward (replay), save, next/previous page, note in the log | | Left: undo · right: step · push: save |
| **Log** | Shows the last lines of the chat log; press to scroll up | Back to the end | Scroll |

**Automatic buttons.** A *Vassal button* key in *Automatic* mode takes the next button of the module's toolbar, in order (top to bottom, left to right on the Stream Deck). The bundled profiles fill the Stream Deck by themselves whatever the module; a **Game › Next page** key shows the rest. Module buttons come first, VASSAL's own buttons (undo, server…) after; buttons kept in a toolbar menu are listed one by one.

![Your game at a glance](docs/gallery-1-table.png)

### Everything goes through VASSAL

Each action does exactly what a click would do: rolls, turn changes, property changes and notes go through VASSAL's log, so they are saved in the game file, replayed and sent in online games like any click. Nothing else is sent to your opponent.

### Security and privacy

- The plugin only listens on 127.0.0.1 / ::1 (port 3016 by default) and refuses any connection carrying an `Origin` header: a web page cannot even try a code.
- Two-way HMAC-SHA-256 challenge pairing: the code never travels; the extension also checks that the plugin knows it.
- The extension never writes into modules and only uses the `java.base` and `java.desktop` modules that ship with the Java bundled in VASSAL (its own small WebSocket client, no library).
- The extension is installed only when you click **Install in Vassal**, by atomic copy.
- No data is collected, no analytics, no internet connection. See [PRIVACY.md](PRIVACY.md).

### Requirements and known limits

- VASSAL 3.7 or later (tested with 3.7.24 and 3.8.4), Stream Deck app 6.9 or later, macOS 12+ or Windows 10+.
- VASSAL 4, in preparation, will change architecture: the extension will have to be rewritten.
- A few VASSAL features are reached by reflection (next turn, turn text, undo): a future VASSAL version could rename them; the key then shows an alert instead of failing silently.
- A named command reaches the module's components (buttons, global key commands, windows), not the pieces directly: use one of the module's global key commands.
- VASSAL icons are often 16 px: they are enlarged up to 64 px, not more, to stay sharp.
- One VASSAL drives the Stream Deck at a time: the last one opened takes over (click its dot to take it back).

### Support

Questions, bugs, ideas: [open an issue](https://github.com/zedoc84/vassal-deck/issues).

---

## Français

Vassal Deck pilote [VASSAL](https://vassalengine.org), le moteur gratuit de wargames et de jeux de plateau, depuis un Stream Deck Elgato : boutons de la barre d'outils du module, tour et phase, dés, propriétés globales (points de victoire, météo…), cartes et journal. Il marche avec **n'importe quel module VASSAL**, sans rien modifier au module.

Vassal Deck est gratuit et libre (MIT). C'est un projet indépendant, sans lien avec l'équipe de VASSAL ni avec Elgato.

| Élément | Où le trouver | Où il va |
|---|---|---|
| Plugin Stream Deck **Vassal Deck** (`com.medilase.vassal-deck`) | Elgato Marketplace, ou `com.medilase.vassal-deck.streamDeckPlugin` sur la page [Releases](https://github.com/zedoc84/vassal-deck/releases) | sur l'ordinateur où le Stream Deck est branché |
| Extension VASSAL `VassalDeck.vmdx` | fournie avec le plugin (installation en un clic), ou sur la page Releases | dossier `plugins` de VASSAL : elle se charge avec tous les modules |

Version actuelle : **1.0.1**

### Principe

Le plugin ouvre un petit serveur sur votre propre ordinateur (`127.0.0.1:3016`). L'extension VASSAL s'y connecte, dessine les touches et exécute les appuis. Toute la logique de jeu tourne dans VASSAL ; le plugin ne fait que relayer. Rien ne part sur Internet.

### Installation

1. Double-cliquez sur `com.medilase.vassal-deck.streamDeckPlugin` (ou installez Vassal Deck depuis l'Elgato Marketplace).
2. Posez une touche Vassal Deck, ouvrez ses réglages → **Extension Vassal** → **Installer dans Vassal**. Le plugin copie `VassalDeck.vmdx` dans le dossier des plugins de VASSAL :
   - macOS : `~/Library/Application Support/VASSAL/plugins/`
   - Windows : `%APPDATA%\VASSAL\plugins\`
   - Linux : `~/.VASSAL/plugins/`

   On peut aussi l'y copier à la main.
3. Redémarrez VASSAL et ouvrez un module : une pastille Vassal Deck apparaît à droite de la barre d'outils.
4. Cliquez dessus et saisissez le **code d'appairage** affiché dans les réglages d'une touche (**Connexion Vassal**). Une seule fois : VASSAL garde le code dans ses préférences, pour tous les modules.

Pastille verte = connecté · orange = code manquant ou refusé · rouge = plugin Stream Deck introuvable.

Un profil prêt à l'emploi est fourni pour chaque modèle (Stream Deck, Mini, XL, Neo, Stream Deck +, + XL, Mobile, Virtuel) : **Profil prêt à l'emploi** dans les réglages d'une touche.

### Les actions

| Action | Appui | Appui long | Molette (Stream Deck + / + XL) |
|---|---|---|---|
| **Bouton Vassal** | Appuie sur le bouton de la barre d'outils (icône et nom du module) | | Tourner : parcourir tous les boutons · appuyer : déclencher |
| **Tour** | Phase suivante (ou ouvrir la fenêtre du tour) | Phase précédente | Phase suivante / précédente · appuyer : fenêtre du tour |
| **Propriété** | +pas, ou fixer une valeur | −pas | ±pas |
| **Dés** | Lance les dés du module, affiche le résultat (cadre doré = nouveau jet) | Effacer | Choisir les dés · appuyer : lancer |
| **Commande** | Envoie une commande nommée ou un raccourci au module (comme une Global Hotkey) | | Appuyer : envoyer |
| **Carte** | Zoom +/−, défilement | | Zoom · appuyer : défilement horizontal puis vertical |
| **Partie** | Annuler, avancer (relecture), enregistrer, page suivante/précédente, note au journal | | À gauche : annuler · à droite : avancer · appuyer : enregistrer |
| **Journal** | Affiche les dernières lignes du journal ; appui : remonter | Revenir à la fin | Faire défiler |

**Boutons automatiques.** Une touche *Bouton Vassal* en mode *Automatique* prend le bouton suivant de la barre d'outils du module, dans l'ordre (de haut en bas, de gauche à droite sur le Stream Deck). Les profils fournis remplissent ainsi le Stream Deck tout seuls, quel que soit le module ; une touche **Partie › Page suivante** montre la suite. Les boutons du module passent d'abord, ceux de VASSAL (annuler, serveur…) ensuite ; les boutons rangés dans un menu de barre d'outils sont repris un par un.

### Tout passe par VASSAL

Chaque action fait exactement ce que ferait un clic : jets de dés, tour suivant, propriétés et notes passent par le journal de VASSAL, donc par le fichier de partie, la relecture et la partie en ligne. Rien d'autre n'est envoyé à l'adversaire.

### Sécurité et confidentialité

- Le plugin n'écoute que sur 127.0.0.1 / ::1 (port 3016 par défaut) et refuse toute connexion qui porte un en-tête `Origin` : une page web ne peut même pas tenter un code.
- Appairage par défi / réponse HMAC-SHA-256 dans les deux sens : le code ne circule jamais ; l'extension vérifie aussi que le plugin le connaît.
- L'extension n'écrit rien dans les modules et n'utilise que les modules `java.base` et `java.desktop`, toujours présents dans le Java fourni avec VASSAL (client WebSocket maison, aucune bibliothèque).
- L'extension ne s'installe que sur clic (**Installer dans Vassal**), par copie atomique.
- Aucune donnée collectée, aucune statistique, aucune connexion à Internet. Voir [PRIVACY.md](PRIVACY.md#français).

### Configuration requise et limites connues

- VASSAL 3.7 ou plus récent (testé avec 3.7.24 et 3.8.4), application Stream Deck 6.9 ou plus récente, macOS 12+ ou Windows 10+.
- VASSAL 4, en préparation, changera d'architecture : l'extension devra être réécrite.
- Quelques fonctions de VASSAL sont atteintes par réflexion (tour suivant, texte du tour, annuler) : une future version de VASSAL pourrait les renommer ; la touche montre alors une alerte au lieu d'échouer en silence.
- Une commande nommée atteint les composants du module (boutons, commandes globales, fenêtres), pas directement les pions : passez par une commande globale du module.
- Les icônes de VASSAL font souvent 16 px : elles sont agrandies jusqu'à 64 px, pas plus, pour rester nettes.
- Un seul VASSAL pilote le Stream Deck à la fois : le dernier ouvert prend la main (cliquer sur sa pastille pour la reprendre).

### Outil : module VASSAL → Compagnon de wargame

`companion/vassal-vers-compagnon.html` (à ouvrir dans un navigateur, rien n'est envoyé) lit un module `.vmod` et en tire un fichier de jeu pour le plugin [Wargame Companion](https://github.com/zedoc84/wargame-companion) : camps, pions, dés et tables.

### Aide

Questions, bogues, idées : [ouvrez un ticket](https://github.com/zedoc84/vassal-deck/issues).

---

## Development

```bash
# VASSAL extension (targets Java 11; VASSAL_LIB = VASSAL's lib folder)
cd extension && VASSAL_LIB=/Applications/VASSAL.app/Contents/Resources/Java ./build.sh   # → dist/VassalDeck.vmdx

# Stream Deck plugin
cd streamdeck-plugin && npm install
cp ../extension/dist/VassalDeck.vmdx com.medilase.vassal-deck.sdPlugin/vassal/
npm run icons && npm run profiles && npm run build && npm run pack                         # → dist/*.streamDeckPlugin

# Tests (Linux, Xvfb virtual display): real VASSAL + real plugin + fake Stream Deck app
cd test && npm install && ./run-e2e.sh      # end to end
./run-test.sh                                # extension alone, mock plugin
python3 pi-test.py                           # property inspector in Chrome
```

| Path | Role |
|---|---|
| `extension/src/vassaldeck/VassalDeck.java` | Entry point (VASSAL "Plugin" element), toolbar dot and settings dialog |
| `extension/src/vassaldeck/Bridge.java`, `Ws.java` | WebSocket client (JDK only), HMAC pairing, reconnection |
| `extension/src/vassaldeck/Deck.java` | The 8 actions: presses, dials, key faces |
| `extension/src/vassaldeck/VassalApi.java` | VASSAL access: toolbars, turn, properties, dice, maps, log |
| `extension/src/vassaldeck/Face.java` | Key faces (Java2D, 144 px) |
| `streamdeck-plugin/src/plugin.js` | Stream Deck ↔ VASSAL relay, extension install |
| `streamdeck-plugin/com.medilase.vassal-deck.sdPlugin/ui/` | Property inspector (English / French) |
| `companion/vassal-vers-compagnon.html` | Tool: VASSAL module → Wargame Companion game file |
| `test/demo/` | Demo module with original artwork ("Battle of the Ford") used for the screenshots |
| `marketing/make-marketing-photos.py` | Builds the Marketplace images from photos of a real Stream Deck + |

## License

MIT — see [LICENSE](LICENSE). VASSAL is © the VASSAL development team, released under the LGPL; Vassal Deck only uses its public classes at run time and ships no VASSAL code. Stream Deck is a trademark of Corsair Memory, Inc.
