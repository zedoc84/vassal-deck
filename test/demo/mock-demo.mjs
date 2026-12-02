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
const KEYS = [];
for (let i = 0; i < 14; i++) KEYS.push(key(`a${i}`, "button", i % 8, Math.floor(i / 8), { mode: "auto" }));
KEYS.push(key("prev", "game", 6, 1, { op: "pagePrev" }), key("next", "game", 7, 1, { op: "pageNext" }));
KEYS.push(
	key("turn", "turn", 0, 2, {}),
	key("combat", "dice", 1, 2, { diceId: "dice:Combat" }),
	key("morale", "dice", 2, 2, { diceId: "dice:Morale" }),
	key("vpblue", "property", 3, 2, { propId: "prop:module/VP Blue", step: 1, bgColor: "#24406e" }),
	key("vpred", "property", 4, 2, { propId: "prop:module/VP Red", step: 1, bgColor: "#6e2b24" }),
	key("weather", "property", 5, 2, { propId: "prop:module/Weather", onPress: "none" }),
	key("log", "log", 6, 2, { filter: "reports" }),
	key("undo", "game", 7, 2, { op: "undo" }),
	key("zin", "map", 0, 3, { op: "zoomIn" }),
	key("zout", "map", 1, 3, { op: "zoomOut" }),
	key("d10", "dice", 2, 3, { diceId: "dice:d10" }),
	key("note", "game", 3, 3, { op: "note", text: "End of turn" }),
	key("save", "game", 4, 3, { op: "save" }),
	key("step", "game", 5, 3, { op: "step" }),
	key("cmd", "command", 6, 3, { named: "Reinforce", label: "Reinforce" }),
	key("wx", "dice", 7, 3, { diceId: "dice:Weather" }),
	key("dialBtn", "button", 0, 0, { mode: "auto" }, "Encoder"),
	key("dialTurn", "turn", 1, 0, {}, "Encoder"),
	key("dialVP", "property", 2, 0, { propId: "prop:module/VP Blue" }, "Encoder"),
	key("dialMap", "map", 3, 0, {}, "Encoder")
);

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
				type: "hello", protocol: 2, version: "test", language: "en", proof: hmac(`server:${msg.cnonce}`),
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
			for (const it of msg.items) { log("dial", it.context, JSON.stringify({ ...it.feedback, icon: it.feedback.icon ? "<img>" : undefined })); fs.writeFileSync(path.join(OUT, `${it.context}.json`), JSON.stringify(it.feedback)); }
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

// scénario de démonstration
(async () => {
	while (!client) await sleep(200);
	await sleep(6000);
	await tap("combat");
	await tap("morale");
	await tap("wx");
	await tap("turn");
	await tap("turn");
	await tap("vpblue");
	await tap("vpblue");
	await tap("combat");
	send({ type: "dialRotate", ...find("dialBtn"), ticks: 2, pressed: false }); // molette sur « Combat » (3/16)
	await sleep(2500); // le cadre doré du dernier jet disparaît
	log("READY");
	await sleep(Number(process.env.HOLD ?? 1500));
	log("DONE", JSON.stringify(counts));
	process.exit(0);
})();
