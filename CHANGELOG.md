# Changelog

## 1.0.1 — 2026-12-10

- Fix: the pairing code could not be typed when the Vassal Deck settings window opened while a VASSAL window such as "Set your username and password" or the start wizard was open. The settings window is no longer blocked by VASSAL's dialogs, opens only once they are closed, and puts the cursor in the code field.
- Requires Stream Deck 7.1 or later (Node.js 24 runtime), as the Stream Deck SDK 2 used by the plugin does.

## 1.0.0 — 2026-12

First release.

- Stream Deck plugin with 8 actions: Vassal button, Turn, Property, Dice, Command, Map, Game, Log.
- Automatic buttons: keys fill up with the module's toolbar buttons, in order, for any VASSAL module.
- Dials on Stream Deck + and + XL: browse buttons, change phase, adjust properties, zoom and scroll the map, undo/step, scroll the log.
- Ready-made profiles for Stream Deck, Mini, XL, Neo, Stream Deck +, + XL, Mobile and Virtual Stream Deck.
- VASSAL extension `VassalDeck.vmdx` bundled with the plugin, installed in one click from any key's settings.
- Local-only connection (127.0.0.1) with two-way HMAC pairing; web pages are refused.
- English and French.
