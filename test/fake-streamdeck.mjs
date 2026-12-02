// Fausse application Stream Deck : lance le VRAI plugin (bin/plugin.js) et lui envoie les événements du SDK,
// pendant que le VRAI Vassal (avec l'extension) se connecte au plugin. Test de bout en bout complet.
// Usage : node fake-streamdeck.mjs <dossier de sortie>
import { WebSocketServer, WebSocket } from "ws";
import { spawn } from "node:child_process";
import fs from "node:fs";
import path from "node:path";

const OUT = process.argv[2] || "out-e2e";
fs.mkdirSync(OUT, { recursive: true });
const PLUGIN_DIR = path.resolve("../streamdeck-plugin/com.medilase.vassal-deck.sdPlugin");
const PORT = 28196;
const UUID = "com.medilase.vassal-deck";
const DEV = "DEV-XL";
const log = (...a) => console.log(new Date().toISOString().slice(11, 23), ...a);
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const keys = {};
const K = (context, action, col, row, settings = {}, controller = "Keypad") => (keys[context] = { context, action: `${UUID}.${action}`, col, row, settings, controller });
K("b1", "button", 0, 0, { mode: "auto" });
K("b2", "button", 1, 0, { mode: "auto" });
K("b3", "button", 2, 0, { mode: "auto" });
K("b4", "button", 3, 0, { mode: "auto" });
K("next", "game", 4, 0, { op: "pageNext" });
K("turn", "turn", 0, 1, {});
K("pv", "property", 1, 1, { propId: "prop:module/PV", onPress: "add", step: 2 });
K("dice", "dice", 2, 1, {});
K("log", "log", 3, 1, { filter: "reports" });
K("undo", "game", 4, 1, { op: "undo" });
K("dial1", "button", 0, 0, {}, "Encoder");
K("dial2", "turn", 1, 0, {}, "Encoder");

let sock = null;
const send = (m) => sock?.send(JSON.stringify(m));
const counts = {};
const piMessages = [];

const wss = new WebSocketServer({ host: "127.0.0.1", port: PORT });
wss.on("connection", (ws) => {
	sock = ws;
	ws.on("message", (raw) => {
		const m = JSON.parse(raw.toString());
		switch (m.event) {
			case "registerPlugin":
				log("plugin enregistré");
				break;
			case "getGlobalSettings":
				send({ event: "didReceiveGlobalSettings", payload: { settings: { pairCode: "ABCDE-FGHJK", port: 3016 } } });
				break;
			case "setGlobalSettings":
				log("setGlobalSettings", JSON.stringify(m.payload));
				break;
			case "getSettings": {
				const k = keys[m.context];
				send({ event: "didReceiveSettings", action: k.action, context: k.context, device: DEV,
					payload: { settings: k.settings, coordinates: { column: k.col, row: k.row }, isInMultiAction: false, controller: k.controller } });
				break;
			}
			case "setImage": {
				counts[m.context] = (counts[m.context] ?? 0) + 1;
				const b64 = String(m.payload?.image ?? "").split(",")[1];
				if (b64) fs.writeFileSync(path.join(OUT, `${m.context}.png`), Buffer.from(b64, "base64"));
				log("setImage", m.context, `#${counts[m.context]}`);
				break;
			}
			case "setTitle":
				break;
			case "setFeedback":
				log("setFeedback", m.context, JSON.stringify({ ...m.payload, icon: m.payload.icon ? (String(m.payload.icon).slice(0, 30) + "…") : undefined }));
				break;
			case "sendToPropertyInspector":
				piMessages.push(m.payload);
				log("→PI", JSON.stringify(m.payload).slice(0, 400));
				break;
			case "showAlert":
			case "showOk":
				log(m.event, m.context);
				break;
			default:
				log("événement plugin", m.event, JSON.stringify(m).slice(0, 200));
		}
	});
});

const info = {
	application: { font: ".AppleSystemUIFont", language: "fr", platform: "mac", platformVersion: "15.0", version: "7.1.0.21000" },
	colors: { buttonPressedBackgroundColor: "#303030FF", buttonPressedBorderColor: "#646464FF", buttonPressedTextColor: "#969696FF", disabledColor: "#F7821B59", highlightColor: "#F7821BFF", mouseDownColor: "#CF6304FF" },
	devicePixelRatio: 2,
	devices: [{ id: DEV, name: "Stream Deck XL", size: { columns: 8, rows: 4 }, type: 2 }],
	plugin: { uuid: UUID, version: "1.0.0.0" }
};
const child = spawn(process.execPath, ["bin/plugin.js", "-port", String(PORT), "-pluginUUID", UUID, "-registerEvent", "registerPlugin", "-info", JSON.stringify(info)], {
	cwd: PLUGIN_DIR,
	env: { ...process.env, HOME: path.resolve("home") },
	stdio: ["ignore", "pipe", "pipe"]
});
child.stdout.on("data", (d) => process.stdout.write(`[plugin] ${d}`));
child.stderr.on("data", (d) => process.stdout.write(`[plugin!] ${d}`));

const ev = (event, k, extra = {}) => send({
	event, action: k.action, context: k.context, device: DEV,
	payload: { settings: k.settings, coordinates: { column: k.col, row: k.row }, controller: k.controller, isInMultiAction: false, state: 0, ...extra }
});
const tap = async (c, hold = 80) => {
	log(">>> tap", c, hold > 400 ? "(long)" : "");
	ev("keyDown", keys[c]);
	await sleep(hold);
	ev("keyUp", keys[c]);
	await sleep(700);
};

(async () => {
	while (!sock) await sleep(100);
	await sleep(800);
	send({ event: "deviceDidConnect", device: DEV, deviceInfo: { name: "Stream Deck XL", type: 2, size: { columns: 8, rows: 4 } } });
	for (const k of Object.values(keys)) ev("willAppear", k);
	// une page web (en-tête Origin) doit être refusée d'emblée, sans défi
	await new Promise((resolve) => {
		const evil = new WebSocket("ws://127.0.0.1:3016", { origin: "https://evil.example" });
		evil.on("message", (d) => log("ÉCHEC SÉCURITÉ : message reçu par la page web", String(d).slice(0, 80)));
		evil.on("close", (code, reason) => (log("page web refusée :", code, String(reason)), resolve()));
		evil.on("error", () => resolve());
	});
	// Inspecteur ouvert sur b1 : état, puis installation de l'extension
	const pi = (payload) => send({ event: "sendToPlugin", action: keys.b1.action, context: keys.b1.context, payload });
	send({ event: "propertyInspectorDidAppear", action: keys.b1.action, context: keys.b1.context, device: DEV });
	pi({ type: "getStatus" });
	await sleep(500);
	pi({ type: "installExtension" });
	await sleep(500);
	// on démarre Vassal maintenant (l'extension vient d'être installée par le plugin)
	fs.writeFileSync("START_VASSAL", "1");
	// attendre l'appairage de Vassal
	for (let i = 0; i < 120 && !piMessages.some((p) => p.type === "status" && p.connected); i++) {
		pi({ type: "getStatus" });
		await sleep(500);
	}
	await sleep(4500);
	pi({ type: "getData", what: "buttons" });
	pi({ type: "getData", what: "props" });
	await sleep(800);
	await tap("dice");
	await tap("turn");
	await tap("pv");
	await tap("pv", 900);
	await tap("next");
	await sleep(600);
	await tap("b1");
	await tap("undo");
	ev("dialRotate", keys.dial1, { ticks: 3, pressed: false });
	await sleep(600);
	ev("dialRotate", keys.dial2, { ticks: -1, pressed: false });
	await sleep(600);
	ev("touchTap", keys.dial2, { tapPos: [100, 50], hold: false });
	await sleep(1500);
	if (process.env.SOAK) { log("attente (keepalive)…"); await sleep(Number(process.env.SOAK)); await tap("dice"); }
	log("FIN", JSON.stringify(counts));
	child.kill();
	process.exit(0);
})();
