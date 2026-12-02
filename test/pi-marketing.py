"""Captures de l'inspecteur (anglais, 2×) pour les images de la fiche Marketplace"""
import asyncio, json, os
from playwright.async_api import async_playwright
import websockets

HERE = os.path.dirname(os.path.abspath(__file__))
PI = os.path.normpath(os.path.join(HERE, "..", "streamdeck-plugin", "com.medilase.vassal-deck.sdPlugin", "ui", "pi.html"))
OUT = os.path.join(HERE, "marketing-src")
os.makedirs(OUT, exist_ok=True)
DATA = {"turns": [{"id": "turn:Turn", "name": "Turn"}], "props": [{"id": "prop:module/VP Blue", "name": "VP Blue = 5", "group": "Module"}, {"id": "prop:module/VP Red", "name": "VP Red = 5", "group": "Module"}],
        "dice": [{"id": "dice:Combat", "name": "Combat"}], "buttons": [], "maps": [{"id": "map:Main Map", "name": "Main Map"}]}
STATES = {
    "install": {"type": "status", "connected": False, "vassal": None, "port": 3016, "listening": True, "pairCode": "ABCDE-FGHJK", "lastRejected": None,
                "extension": {"state": "missing", "dir": "~/Library/Application Support/VASSAL/plugins", "path": ""}},
    "connected": {"type": "status", "connected": True, "vassal": {"module": "Battle of the Ford", "user": "Paul"}, "port": 3016, "listening": True, "pairCode": "ABCDE-FGHJK",
                  "lastRejected": None, "extension": {"state": "same", "dir": "", "path": ""}},
}
current = {"s": None}

async def handler(ws):
    async for raw in ws:
        m = json.loads(raw)
        if m.get("event") == "sendToPlugin":
            p = m["payload"]
            if p["type"] == "getStatus":
                await ws.send(json.dumps({"event": "sendToPropertyInspector", "payload": STATES[current["s"]]}))
            elif p["type"] == "getData":
                await ws.send(json.dumps({"event": "sendToPropertyInspector", "payload": {"type": "data", "what": p["what"], "items": DATA.get(p["what"], []), "live": True}}))

CASES = [("install", "turn", {}, ["install"]), ("connected", "property", {"propId": "prop:module/VP Blue", "onPress": "add", "step": 1}, ["connection"])]

async def main():
    async with websockets.serve(handler, "127.0.0.1", 28556):
        async with async_playwright() as p:
            b = await p.chromium.launch(executable_path="/usr/bin/google-chrome", args=["--no-sandbox"])
            for state, action, settings, opened in CASES:
                current["s"] = state
                page = await b.new_page(viewport={"width": 380, "height": 700}, device_scale_factor=2)
                await page.goto("file://" + PI)
                info = json.dumps({"application": {"language": "en"}})
                ai = json.dumps({"action": f"com.medilase.vassal-deck.{action}", "payload": {"settings": settings, "controller": "Keypad"}})
                await page.evaluate(f"connectElgatoStreamDeckSocket(28556, 'PI', 'registerPropertyInspector', {json.dumps(info)}, {json.dumps(ai)})")
                await page.wait_for_timeout(500)
                await page.evaluate("ids => document.querySelectorAll('details').forEach(d => d.open = ids.includes(d.id))", opened)
                await page.wait_for_timeout(200)
                await page.screenshot(path=f"{OUT}/pi-{state}.png", full_page=True)
                await page.close()
            await b.close()

asyncio.run(main())
