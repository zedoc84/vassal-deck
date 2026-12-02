// Faux plugin Stream Deck (même protocole que plugin.js) pour tester l'extension Java dans un vrai Vassal.
// Usage : node mock-plugin.mjs <dossier de sortie>
import { WebSocketServer } from "ws";
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";

const OUT = process.argv[2] || "out";
fs.mkdirSync(OUT, { recursive: true });
const CODE = "ABCDE-FGHJK";
const norm = (c) => c.toUpperCase().replace(/[^A-Z0-9]/g, "");
const hmac = (m) => crypto.createHmac("sha256", norm(CODE)).update(String(m)).digest("hex");
const log = (...a) => console.log(new Date().toISOString().slice(11, 23), ...a);

const DEV = "dev1";
const key = (context, action, col, row, settings = {}, controller = "Keypad") => ({
	context, action, device: DEV, controller, coordinates: { column: col, row }, inMultiAction: false, settings
});
const KEYS = [
	key("b1", "button", 0, 0, { mode: "auto" }),
	key("b2", "button", 1, 0, { mode: "auto" }),
	key("b3", "button", 2, 0, { mode: "auto" }),
	key("b4", "button", 3, 0, { mode: "auto" }),
	key("b5", "button", 4, 0, { mode: "auto" }),
	key("b6", "button", 5, 0, { mode: "auto" }),
	key("turn", "turn", 0, 1, {}),
	key("pv", "property", 1, 1, { propId: "prop:module/PV", step: 1, onPress: "add" }),
	key("meteo", "property", 2, 1, { propId: "prop:module/Meteo", onPress: "set", setValue: "Pluie" }),
	key("dice", "dice", 3, 1, { diceId: "dice:2d6" }),
	key("d10", "dice", 4, 1, { diceId: "dice:d10" }),
	key("log", "log", 5, 1, { filter: "all" }),
	key("undo", "game", 6, 1, { op: "undo" }),
	key("page", "game", 7, 1, { op: "pageNext" }),
	key("zoom", "map", 0, 2, { op: "zoomIn" }),
	key("zout", "map", 1, 2, { op: "zoomOut" }),
	key("cmd", "command", 2, 2, { named: "", keystroke: "", label: "Test" }),
	key("pick", "button", 3, 2, { mode: "pick", buttonId: "DiceButton:d10" }),
	key("note", "game", 4, 2, { op: "note", text: "Fin du tour 1" }),
	key("save", "game", 5, 2, { op: "save" }),
	key("dialBtn", "button", 0, 0, { mode: "auto" }, "Encoder"),
	key("dialTurn", "turn", 1, 0, {}, "Encoder"),
	key("dialMap", "map", 2, 0, {}, "Encoder")
];

const counts = {};
let client = null;
const wss = new WebSocketServer({ host: "127.0.0.1", port: 3016 });
log("mock plugin on 3016");
wss.on("connection", (ws) => {
	const nonce = crypto.randomBytes(16).toString("hex");
	let authed = false;
	ws.send(JSON.stringify({ type: "challenge", nonce, protocol: 2, version: "test" }));
	ws.on("message", (data) => {
		const msg = JSON.parse(data.toString());
		if (!authed) {
			if (msg.type !== "hello" || msg.auth !== hmac(`client:${nonce}`)) {
				log("AUTH FAILED", msg.type);
				ws.send(JSON.stringify({ type: "authFailed", reason: "badCode" }));
				return ws.close();
			}
			authed = true;
			client = ws;
			log("PAIRED", JSON.stringify(msg.vassal));
			ws.send(JSON.stringify({
				type: "hello", protocol: 2, version: "test", language: "fr", proof: hmac(`server:${msg.cnonce}`),
				devices: [{ id: DEV, name: "XL", type: 2, size: { columns: 8, rows: 4 }, connected: true }], keys: KEYS
			}));
			return;
		}
		if (msg.type === "render") {
			counts[msg.context] = (counts[msg.context] ?? 0) + 1;
			const b64 = String(msg.image).split(",")[1] ?? "";
			fs.writeFileSync(path.join(OUT, `${msg.context}.png`), Buffer.from(b64, "base64"));
			fs.writeFileSync(path.join(OUT, `${msg.context}-${String(counts[msg.context]).padStart(2, "0")}.png`), Buffer.from(b64, "base64"));
			log("render", msg.context, `#${counts[msg.context]}`, `${b64.length} b64`);
		} else if (msg.type === "dialFeedback") {
			for (const it of msg.items) log("dial", it.context, JSON.stringify({ ...it.feedback, icon: it.feedback.icon ? "<img>" : undefined }));
		} else if (msg.type === "piData") {
			log("piData", msg.what, JSON.stringify(msg.items));
		} else if (msg.type === "feedback") {
			log("feedback", msg.context, msg.ok);
		} else log("other", JSON.stringify(msg).slice(0, 200));
	});
	ws.on("close", () => log("closed"));
});

const send = (m) => client?.send(JSON.stringify(m));
const find = (c) => KEYS.find((k) => k.context === c);
const down = (c) => send({ type: "keyDown", ...find(c) });
const up = (c) => send({ type: "keyUp", ...find(c) });
const tap = async (c, hold = 80) => {
	log(">>> tap", c, hold > 400 ? "(long)" : "");
	down(c);
	await sleep(hold);
	up(c);
	await sleep(700);
};
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

// scénario
(async () => {
	while (!client) await sleep(200);
	await sleep(5000); // la partie démarre (banc d'essai) puis les touches se mettent à jour
	for (const what of ["buttons", "turns", "props", "dice", "maps"]) send({ type: "piRequest", what, context: "b1" });
	await sleep(800);
	await tap("dice");
	await tap("dice");
	await tap("d10");
	await tap("turn");
	await tap("turn");
	await tap("turn", 900); // long : phase précédente
	await tap("pv");
	await tap("pv");
	await tap("pv", 900); // long : -1
	await tap("meteo");
	await tap("zoom");
	await tap("zout");
	await tap("pick");
	await tap("note");
	await tap("undo");
	await tap("b1");
	send({ type: "dialRotate", ...find("dialBtn"), ticks: 2 });
	await sleep(500);
	send({ type: "dialRotate", ...find("dialTurn"), ticks: 1 });
	await sleep(500);
	send({ type: "dialDown", ...find("dialMap") });
	await sleep(500);
	send({ type: "dialRotate", ...find("dialMap"), ticks: 1 });
	await sleep(1500);
	log("DONE", JSON.stringify(counts));
	process.exit(0);
})();
