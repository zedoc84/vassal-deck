"""Teste l'inspecteur de propriétés dans un vrai navigateur : faux serveur Stream Deck (WebSocket) qui répond
comme le plugin, puis captures d'écran de chaque action, en français et en anglais."""
import asyncio, json, os, sys, threading
from playwright.async_api import async_playwright
import websockets

HERE = os.path.dirname(os.path.abspath(__file__))
PI = os.path.normpath(os.path.join(HERE, "..", "streamdeck-plugin", "com.medilase.vassal-deck.sdPlugin", "ui", "pi.html"))
OUT = os.path.join(HERE, "pi-shots")
os.makedirs(OUT, exist_ok=True)

DATA = {
    "buttons": [{"id": "PlayerRoster:", "name": "Camps", "group": "Barre d'outils"}, {"id": "DiceButton:2d6", "name": "2d6 · Dés", "group": "Barre d'outils"},
                {"id": "Carte/Zoomer:", "name": "Zoom + · Zoom", "group": "Carte principale"}],
    "turns": [{"id": "turn:Tour", "name": "Tour"}],
    "props": [{"id": "prop:module/PV", "name": "PV = 10", "group": "Module"}, {"id": "prop:module/Meteo", "name": "Meteo = Beau", "group": "Module"}],
    "dice": [{"id": "dice:2d6", "name": "2d6"}, {"id": "dice:d10", "name": "d10"}],
    "maps": [{"id": "map:Carte principale", "name": "Carte principale"}],
}
STATUS = {"type": "status", "connected": True, "vassal": {"module": "Paths of Glory", "user": "Paul"}, "port": 3016, "listening": True, "pairCode": "ABCDE-FGHJK",
          "lastRejected": None, "extension": {"state": "same", "dir": "/Users/paul/Library/Application Support/VASSAL/plugins", "path": "/Users/paul/Library/Application Support/VASSAL/plugins/VassalDeck.vmdx"}}

received = []


async def handler(ws):
    async for raw in ws:
        m = json.loads(raw)
        received.append(m)
        if m.get("event") == "sendToPlugin":
            p = m["payload"]
            if p["type"] == "getStatus":
                await ws.send(json.dumps({"event": "sendToPropertyInspector", "payload": STATUS}))
            elif p["type"] == "getData":
                await ws.send(json.dumps({"event": "sendToPropertyInspector", "payload": {"type": "data", "what": p["what"], "items": DATA.get(p["what"], []), "live": True}}))


CASES = [
    ("button", {"mode": "pick", "buttonId": "DiceButton:2d6"}, "Keypad"),
    ("turn", {}, "Keypad"),
    ("property", {"propId": "prop:module/PV", "onPress": "add", "step": 1}, "Keypad"),
    ("property", {}, "Keypad"),
    ("dice", {"diceId": "dice:2d6"}, "Keypad"),
    ("command", {"named": "NextPhase"}, "Keypad"),
    ("map", {"op": "zoomIn"}, "Keypad"),
    ("game", {"op": "note", "text": "Fin du tour"}, "Keypad"),
    ("log", {"filter": "reports"}, "Keypad"),
    ("button", {}, "Encoder"),
]


async def main():
    errors = []
    async with websockets.serve(handler, "127.0.0.1", 28555):
        async with async_playwright() as p:
            browser = await p.chromium.launch(executable_path="/usr/bin/google-chrome", args=["--no-sandbox"])
            for lang in ("fr", "en"):
                for i, (action, settings, controller) in enumerate(CASES):
                    page = await browser.new_page(viewport={"width": 360, "height": 640})
                    page.on("pageerror", lambda e: errors.append(str(e)))
                    page.on("console", lambda m: m.type == "error" and errors.append(m.text))
                    await page.goto("file://" + PI)
                    info = json.dumps({"application": {"language": lang}})
                    ai = json.dumps({"action": f"com.medilase.vassal-deck.{action}", "payload": {"settings": settings, "controller": controller}})
                    await page.evaluate(f"connectElgatoStreamDeckSocket(28555, 'PI{i}', 'registerPropertyInspector', {json.dumps(info)}, {json.dumps(ai)})")
                    await page.wait_for_timeout(500)
                    await page.evaluate("document.querySelectorAll('details').forEach(d => d.open = true)")
                    await page.screenshot(path=f"{OUT}/{lang}-{i:02d}-{action}-{controller}.png", full_page=True)
                    await page.close()
            await browser.close()
    print("erreurs JS :", errors or "aucune")
    print("messages reçus :", len(received), "dont setSettings :", sum(1 for m in received if m.get("event") == "setSettings"))


asyncio.run(main())
