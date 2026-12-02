/* Vassal Deck — inspecteur de propriétés (une seule page pour toutes les actions) */
"use strict";

let ws = null;
let piUUID = null;
let actionUUID = null;
let settings = {};
/** « Keypad » (touche) ou « Encoder » (molette du Stream Deck + / + XL) */
let controller = "Keypad";
const data = {}; // what -> items
const offline = {}; // what -> bool

/* ------------------------------------------------------------------ */
/*  Langue : anglais par défaut, français si Stream Deck est en français */
/* ------------------------------------------------------------------ */
let LANG = "en";
/** Textes anglais, indexés par le texte français d'origine */
const EN = {
	"Copie VassalDeck.vmdx dans le dossier « plugins » de Vassal : il se charge alors avec tous les modules. Redémarrez Vassal ensuite. Un bouton Vassal Deck (pastille de couleur) apparaît à droite de la barre d'outils.": "Copies VassalDeck.vmdx into Vassal's \"plugins\" folder: it then loads with every module. Restart Vassal afterwards. A Vassal Deck button (coloured dot) appears at the right of the toolbar.",
	"Affiche sur ce Stream Deck le profil « Vassal Deck » fourni avec le plugin : les touches du haut se remplissent avec les boutons du module, la dernière rangée donne le tour, les dés, le journal et l'annulation.": "Shows the \"Vassal Deck\" profile bundled with the plugin on this Stream Deck: the top keys fill up with the module's buttons, the last row gives the turn, dice, log and undo.",
	"Code d'appairage : saisissez-le une fois dans Vassal (bouton Vassal Deck de la barre d'outils, ou Préférences → Vassal Deck). Seul un Vassal qui le connaît peut piloter ce Stream Deck : les sites web sont refusés.": "Pairing code: enter it once in Vassal (Vassal Deck toolbar button, or Preferences → Vassal Deck). Only a Vassal that knows it can drive this Stream Deck: websites are refused.",
	"Le port doit être identique à celui réglé dans Vassal (Préférences → Vassal Deck). Le réglage s'applique à tout le plugin.": "The port must match the one set in Vassal (Preferences → Vassal Deck). This setting applies to the whole plugin.",
	"Connexion au plugin…": "Connecting to the plugin…",
	"Extension Vassal": "Vassal extension",
	"Installer dans Vassal": "Install in Vassal",
	"Mettre à jour dans Vassal": "Update in Vassal",
	"Réinstaller": "Reinstall",
	"Profil prêt à l'emploi": "Ready-made profile",
	"Ouvrir": "Open",
	"Connexion Vassal": "Vassal connection",
	"Code": "Code",
	"Nouveau code": "New code",
	"Confirmer ?": "Confirm?",
	"Créer un nouveau code ? Vassal devra être appairé à nouveau avec ce code.": "Create a new code? Vassal will have to be paired again with this code.",
	"Appliquer": "Apply",
	"— choisir —": "— choose —",
	"hors ligne": "offline",
	"inconnu": "unknown",
	"Recharger depuis Vassal": "Reload from Vassal",
	"Vassal non connecté : liste indisponible.": "Vassal not connected: list unavailable.",
	"Couleur par défaut": "Default colour",
	"défaut": "default",
	"Action inconnue": "Unknown action",
	"Apparence": "Appearance",
	"Texte": "Text",
	"(automatique)": "(automatic)",
	"| = retour à la ligne": "| = line break",
	"Fond": "Background",
	"Connecté à Vassal": "Connected to Vassal",
	"En attente de Vassal": "Waiting for Vassal",
	"indisponible : changez-le ci-dessous.": "unavailable: change it below.",
	"Vassal attend le code d'appairage ci-dessous.": "Vassal is waiting for the pairing code below.",
	"Connexion refusée": "Connection refused",
	"code incorrect": "wrong code",
	"code manquant dans Vassal": "code missing in Vassal",
	"délai dépassé": "timed out",
	"message invalide": "invalid message",
	"page web": "web page",
	"Aide et documentation": "Help and documentation",
	"Signaler un problème": "Report a problem",
	"depuis": "from",
	"Sur une molette : appuyer (ou toucher l'écran) fait comme la touche.": "On a dial: pushing (or touching the screen) does what the key does.",
	"Extension installée : ": "Extension installed: ",
	"version ": "version ",
	"Extension absente du dossier de Vassal : ": "Extension missing from Vassal's folder: ",
	"Une autre version de l'extension est installée : ": "Another version of the extension is installed: ",
	"Extension installée. Redémarrez Vassal pour la charger.": "Extension installed. Restart Vassal to load it.",
	"Installation impossible : ": "Installation failed: ",
	"Vassal est connecté : l'extension fonctionne.": "Vassal is connected: the extension works.",
	// actions
	"Un bouton de la barre d'outils de Vassal. « Automatique » : les touches se remplissent toutes seules avec les boutons du module, dans l'ordre de la barre (une touche Partie › Page suivante montre la suite).":
		"A button of Vassal's toolbar. \"Automatic\": keys fill up by themselves with the module's buttons, in toolbar order (a Game › Next page key shows the rest).",
	"Bouton": "Button",
	"Automatique (dans l'ordre de la barre)": "Automatic (toolbar order)",
	"Bouton choisi": "Chosen button",
	"Nom": "Name",
	"ne pas écrire le nom sous l'icône": "don't write the name under the icon",
	"Molette : tourner pour choisir un bouton du module, appuyer pour le déclencher.": "Dial: turn to choose one of the module's buttons, push to press it.",
	"Affiche le tour et la phase du compteur de tour du module. Appui : phase suivante ; appui long : phase précédente.":
		"Shows the turn and phase of the module's turn counter. Press: next phase; long press: previous phase.",
	"Compteur": "Counter",
	"Premier compteur de tour": "First turn counter",
	"Appui": "On press",
	"Phase suivante": "Next phase",
	"Ouvrir/fermer la fenêtre du tour": "Open/close the turn window",
	"Molette : tourner pour changer de phase, appuyer pour ouvrir la fenêtre du tour.": "Dial: turn to change phase, push to open the turn window.",
	"Affiche une propriété globale du module (points de victoire, météo, renforts…) et la modifie. Les changements passent par le journal de Vassal, comme un clic.":
		"Shows one of the module's global properties (victory points, weather, reinforcements…) and changes it. Changes go through Vassal's log, like a click.",
	"Propriété": "Property",
	"— autre (par son nom) —": "— other (by name) —",
	"Nom exact": "Exact name",
	"ex. 2d6_result": "e.g. 2d6_result",
	"lecture seule : n'importe quelle propriété du module (ex. résultat d'un bouton de dés)": "read-only: any property of the module (e.g. a dice button's result)",
	"Ajouter (appui long : retirer)": "Add (long press: remove)",
	"Fixer une valeur": "Set a value",
	"Afficher seulement": "Display only",
	"Pas": "Step",
	"Valeur": "Value",
	"Molette : tourner pour ajouter ou retirer le pas.": "Dial: turn to add or remove the step.",
	"Lance un bouton de dés du module (dés numériques ou symboliques) et affiche le résultat ; un cadre doré signale un nouveau jet. Appui long : effacer l'affichage.":
		"Rolls one of the module's dice buttons (numeric or symbolic) and shows the result; a gold frame marks a new roll. Long press: clear the display.",
	"Dés": "Dice",
	"Premier bouton de dés": "First dice button",
	"Afficher": "Display",
	"Automatique (le total s'il y a plusieurs dés)": "Automatic (total when several dice)",
	"Le résultat de chaque dé": "Each die's result",
	"Le total": "The total",
	"Molette : tourner pour choisir les dés, appuyer pour lancer.": "Dial: turn to choose the dice, push to roll.",
	"Envoie une commande nommée (Named Command) ou un raccourci clavier aux composants du module, comme une « Global Hotkey » : boutons, commandes globales, fenêtres. Les pions ne la reçoivent pas directement : passez par une commande globale du module.":
		"Sends a Named Command or a keyboard shortcut to the module's components, like a Global Hotkey: buttons, global key commands, windows. Pieces don't receive it directly: go through one of the module's global key commands.",
	"Commande nommée": "Named command",
	"ex. NextPhase": "e.g. NextPhase",
	"Raccourci": "Shortcut",
	"ex. Ctrl+Shift+F ou F5": "e.g. Ctrl+Shift+F or F5",
	"le raccourci tel qu'il est réglé dans le module": "the shortcut as set in the module",
	"Zoom et défilement d'une carte.": "Zoom and scroll a map.",
	"Carte": "Map",
	"Carte principale (la première)": "Main map (the first one)",
	"Zoom +": "Zoom in",
	"Zoom −": "Zoom out",
	"Défiler vers le haut": "Scroll up",
	"Défiler vers le bas": "Scroll down",
	"Défiler vers la gauche": "Scroll left",
	"Défiler vers la droite": "Scroll right",
	"Molette : tourner pour zoomer ; appuyer pour passer au défilement horizontal, puis vertical.": "Dial: turn to zoom; push to switch to horizontal, then vertical scrolling.",
	"Commandes de la partie : annuler, avancer dans un journal, enregistrer, changer de page de boutons automatiques, écrire une note dans le journal.":
		"Game commands: undo, step through a log, save, change page of automatic buttons, write a note in the log.",
	"Fonction": "Function",
	"Annuler (Undo)": "Undo",
	"Avancer (relecture d'un journal)": "Step forward (log replay)",
	"Enregistrer la partie": "Save the game",
	"Page suivante de boutons": "Next page of buttons",
	"Page précédente de boutons": "Previous page of buttons",
	"Écrire une note dans le journal": "Write a note in the log",
	"Texte de la note": "Note text",
	"ex. Fin du tour 3 — renforts arrivés": "e.g. End of turn 3 — reinforcements arrived",
	"Molette : à gauche annuler, à droite avancer ; appuyer pour enregistrer.": "Dial: left to undo, right to step forward; push to save.",
	"Affiche les dernières lignes du journal de Vassal (jets, rapports, messages). Appui : remonter d'une ligne ; appui long : revenir à la fin.":
		"Shows the last lines of Vassal's log (rolls, reports, messages). Press: go back one line; long press: back to the end.",
	"Lignes": "Lines",
	"Toutes": "All",
	"Rapports seulement (lignes « * »)": "Reports only (\"*\" lines)",
	"Contenant…": "Containing…",
	"Mot": "Word",
	"ex. Tour": "e.g. Turn",
	"Molette : tourner pour faire défiler, appuyer pour revenir à la fin.": "Dial: turn to scroll, push to go back to the end."
};
const tr = (s) => (s == null || LANG === "fr" ? s : EN[s] ?? s);

function translateStatic() {
	document.documentElement.lang = LANG;
	document.querySelectorAll("[data-t]").forEach((e) => (e.textContent = tr(e.dataset.t)));
}

/* ------------------------------------------------------------------ */
/*  Schémas des réglages par action                                    */
/* ------------------------------------------------------------------ */
const opt = (...pairs) => pairs.map(([v, l]) => ({ value: v, label: l }));

const SCHEMAS = {
	button: {
		help: "Un bouton de la barre d'outils de Vassal. « Automatique » : les touches se remplissent toutes seules avec les boutons du module, dans l'ordre de la barre (une touche Partie › Page suivante montre la suite).",
		dial: "Molette : tourner pour choisir un bouton du module, appuyer pour le déclencher.",
		fields: [
			{ key: "mode", label: "Bouton", type: "select", default: "auto", options: opt(["auto", "Automatique (dans l'ordre de la barre)"], ["pick", "Bouton choisi"]), keypadOnly: true },
			{ key: "buttonId", label: "Bouton", type: "select", source: "buttons", show: (s) => s.mode === "pick" },
			{ key: "hideName", label: "Nom", type: "checkbox", default: false, text: "ne pas écrire le nom sous l'icône" }
		]
	},
	turn: {
		help: "Affiche le tour et la phase du compteur de tour du module. Appui : phase suivante ; appui long : phase précédente.",
		dial: "Molette : tourner pour changer de phase, appuyer pour ouvrir la fenêtre du tour.",
		fields: [
			{ key: "turnId", label: "Compteur", type: "select", source: "turns", emptyLabel: "Premier compteur de tour" },
			{ key: "onPress", label: "Appui", type: "select", default: "next", options: opt(["next", "Phase suivante"], ["open", "Ouvrir/fermer la fenêtre du tour"]) }
		]
	},
	property: {
		help: "Affiche une propriété globale du module (points de victoire, météo, renforts…) et la modifie. Les changements passent par le journal de Vassal, comme un clic.",
		dial: "Molette : tourner pour ajouter ou retirer le pas.",
		fields: [
			{ key: "propId", label: "Propriété", type: "select", source: "props", emptyLabel: "— autre (par son nom) —" },
			{ key: "propName", label: "Nom exact", type: "text", placeholder: "ex. 2d6_result", show: (s) => !s.propId,
				note: "lecture seule : n'importe quelle propriété du module (ex. résultat d'un bouton de dés)" },
			{ key: "onPress", label: "Appui", type: "select", default: "add", show: (s) => !!s.propId,
				options: opt(["add", "Ajouter (appui long : retirer)"], ["set", "Fixer une valeur"], ["none", "Afficher seulement"]) },
			{ key: "step", label: "Pas", type: "number", default: 1, show: (s) => !!s.propId && (s.onPress ?? "add") === "add" },
			{ key: "setValue", label: "Valeur", type: "text", show: (s) => !!s.propId && s.onPress === "set" }
		]
	},
	dice: {
		help: "Lance un bouton de dés du module (dés numériques ou symboliques) et affiche le résultat ; un cadre doré signale un nouveau jet. Appui long : effacer l'affichage.",
		dial: "Molette : tourner pour choisir les dés, appuyer pour lancer.",
		fields: [
			{ key: "diceId", label: "Dés", type: "select", source: "dice", emptyLabel: "Premier bouton de dés" },
			{ key: "display", label: "Afficher", type: "select", default: "auto",
				options: opt(["auto", "Automatique (le total s'il y a plusieurs dés)"], ["result", "Le résultat de chaque dé"], ["total", "Le total"]) }
		]
	},
	command: {
		help: "Envoie une commande nommée (Named Command) ou un raccourci clavier aux composants du module, comme une « Global Hotkey » : boutons, commandes globales, fenêtres. Les pions ne la reçoivent pas directement : passez par une commande globale du module.",
		fields: [
			{ key: "named", label: "Commande nommée", type: "text", placeholder: "ex. NextPhase" },
			{ key: "keystroke", label: "Raccourci", type: "text", placeholder: "ex. Ctrl+Shift+F ou F5", note: "le raccourci tel qu'il est réglé dans le module" }
		]
	},
	map: {
		help: "Zoom et défilement d'une carte.",
		dial: "Molette : tourner pour zoomer ; appuyer pour passer au défilement horizontal, puis vertical.",
		fields: [
			{ key: "mapId", label: "Carte", type: "select", source: "maps", emptyLabel: "Carte principale (la première)" },
			{ key: "op", label: "Appui", type: "select", default: "zoomIn", keypadOnly: true,
				options: opt(["zoomIn", "Zoom +"], ["zoomOut", "Zoom −"], ["up", "Défiler vers le haut"], ["down", "Défiler vers le bas"], ["left", "Défiler vers la gauche"], ["right", "Défiler vers la droite"]) }
		]
	},
	game: {
		help: "Commandes de la partie : annuler, avancer dans un journal, enregistrer, changer de page de boutons automatiques, écrire une note dans le journal.",
		dial: "Molette : à gauche annuler, à droite avancer ; appuyer pour enregistrer.",
		fields: [
			{ key: "op", label: "Fonction", type: "select", default: "undo", keypadOnly: true,
				options: opt(["undo", "Annuler (Undo)"], ["step", "Avancer (relecture d'un journal)"], ["save", "Enregistrer la partie"],
					["pageNext", "Page suivante de boutons"], ["pagePrev", "Page précédente de boutons"], ["note", "Écrire une note dans le journal"]) },
			{ key: "text", label: "Texte de la note", type: "text", placeholder: "ex. Fin du tour 3 — renforts arrivés", show: (s) => s.op === "note" }
		]
	},
	log: {
		help: "Affiche les dernières lignes du journal de Vassal (jets, rapports, messages). Appui : remonter d'une ligne ; appui long : revenir à la fin.",
		dial: "Molette : tourner pour faire défiler, appuyer pour revenir à la fin.",
		noLabel: true,
		fields: [
			{ key: "filter", label: "Lignes", type: "select", default: "all", options: opt(["all", "Toutes"], ["reports", "Rapports seulement (lignes « * »)"], ["contains", "Contenant…"]) },
			{ key: "contains", label: "Mot", type: "text", placeholder: "ex. Tour", show: (s) => s.filter === "contains" }
		]
	}
};

const COMMON = [
	{ sep: "Apparence" },
	{ key: "label", label: "Texte", type: "text", placeholder: "(automatique)", note: "| = retour à la ligne", hideFor: ["log"] },
	{ key: "bgColor", label: "Fond", type: "color" }
];

/* ------------------------------------------------------------------ */
/*  Rendu du formulaire                                                */
/* ------------------------------------------------------------------ */
const $ = (sel) => document.querySelector(sel);
const actionKey = () => (actionUUID ?? "").split(".").pop();
const valueOf = (f) => (settings[f.key] !== undefined ? settings[f.key] : f.default);

function el(tag, attrs = {}, children = []) {
	const e = document.createElement(tag);
	for (const [k, v] of Object.entries(attrs)) {
		if (v === undefined || v === null) continue;
		if (k === "text") e.textContent = v;
		else if (k.startsWith("on")) e.addEventListener(k.slice(2), v);
		else if (k in e && typeof v !== "string") e[k] = v;
		else e.setAttribute(k, v);
	}
	for (const c of [].concat(children)) if (c) e.append(c);
	return e;
}

function buildSelect(f, value) {
	const sel = el("select", { id: f.key });
	sel.append(el("option", { value: "", text: f.emptyLabel ? tr(f.emptyLabel) : f.options ? "—" : tr("— choisir —") }));
	let found = false;
	if (f.options) {
		for (const o of f.options) {
			const op = el("option", { value: o.value, text: tr(o.label) });
			if (o.value === value) (op.selected = true), (found = true);
			sel.append(op);
		}
	} else {
		const groups = new Map();
		for (const it of data[f.source] ?? []) {
			const g = it.group ?? "";
			if (!groups.has(g)) groups.set(g, []);
			groups.get(g).push(it);
		}
		for (const [g, list] of groups) {
			const parent = g ? el("optgroup", { label: g }) : sel;
			for (const it of list) {
				const op = el("option", { value: it.id, text: it.name });
				if (it.id === value) (op.selected = true), (found = true);
				parent.append(op);
			}
			if (g) sel.append(parent);
		}
	}
	if (value && !found) {
		const label = settings[`${f.key}Name`] ? `${settings[`${f.key}Name`]} (${tr("hors ligne")})` : `${value} (${tr("inconnu")})`;
		sel.append(el("option", { value, text: label, selected: true }));
	}
	sel.addEventListener("change", () => {
		const v = sel.value;
		set(f.key, v === "" ? undefined : v);
		if (f.source) set(`${f.key}Name`, (data[f.source] ?? []).find((x) => x.id === v)?.name);
		save();
		render();
	});
	return sel;
}

function buildField(f) {
	if (f.sep) return el("div", { class: "sep", text: tr(f.sep) });
	if (f.show && !f.show(settings)) return null;
	if (f.keypadOnly && controller === "Encoder") return null;
	if (f.hideFor?.includes(actionKey())) return null;
	const value = valueOf(f);
	let input;
	const extra = [];
	switch (f.type) {
		case "select":
			input = buildSelect(f, value);
			if (f.source) extra.push(el("button", { type: "button", class: "icon", title: tr("Recharger depuis Vassal"), text: "↻", onclick: () => request(f.source) }));
			break;
		case "checkbox": {
			const cb = el("input", { id: f.key, type: "checkbox" });
			cb.checked = !!value;
			cb.addEventListener("change", () => (set(f.key, cb.checked), save(), render()));
			input = el("span", { class: "check" }, [cb, el("span", { text: tr(f.text ?? "") })]);
			break;
		}
		case "number": {
			input = el("input", { id: f.key, type: "number", value: value ?? "", min: f.min, max: f.max, step: f.step ?? "any" });
			input.addEventListener("change", () => {
				const n = Number(input.value);
				set(f.key, input.value === "" || Number.isNaN(n) ? undefined : n);
				save();
			});
			break;
		}
		case "color": {
			const c = el("input", { id: f.key, type: "color", value: value || "#1c2127" });
			c.addEventListener("change", () => (set(f.key, c.value), save()));
			input = c;
			extra.push(el("button", { type: "button", class: "icon", title: tr("Couleur par défaut"), text: "↺", onclick: () => (set(f.key, undefined), save(), render()) }));
			if (!value) extra.push(el("span", { class: "help small", text: tr("défaut") }));
			break;
		}
		default: {
			input = el("input", { id: f.key, type: "text", value: value ?? "", placeholder: tr(f.placeholder ?? "") });
			input.addEventListener("change", () => (set(f.key, input.value.trim() || undefined), save(), f.rerender && render()));
		}
	}
	const row = el("div", { class: "row" }, [el("label", { for: f.key, text: tr(f.label) }), el("div", { class: "val" }, [input, ...extra])]);
	const frag = document.createDocumentFragment();
	frag.append(row);
	if (f.note) frag.append(el("div", { class: "note", text: tr(f.note) }));
	if (f.source && offline[f.source] && !(data[f.source] ?? []).length) frag.append(el("div", { class: "note", text: tr("Vassal non connecté : liste indisponible.") }));
	return frag;
}

function render() {
	const schema = SCHEMAS[actionKey()];
	const form = $("#form");
	form.replaceChildren();
	if (!schema) {
		form.append(el("p", { class: "help", text: `${tr("Action inconnue")}: ${actionUUID}` }));
		return;
	}
	$("#help").textContent = tr(schema.help ?? "");
	if (controller === "Encoder") {
		form.append(el("div", { class: "note", text: schema.dial ? tr(schema.dial) : tr("Sur une molette : appuyer (ou toucher l'écran) fait comme la touche.") }));
	}
	for (const f of [...schema.fields, ...COMMON]) {
		const node = buildField(f);
		if (node) form.append(node);
	}
}

let lastStatus = null;

function renderStatus(s) {
	lastStatus = s;
	const box = $("#status");
	box.classList.toggle("on", !!s.connected);
	const txt = box.querySelector(".txt");
	if (s.connected) {
		const v = s.vassal ?? {};
		txt.textContent = `${tr("Connecté à Vassal")}${v.module ? ` — ${v.module}` : ""}${v.user ? ` (${v.user})` : ""}`;
	} else if (!s.listening) {
		txt.textContent = `Port ${s.port} ${tr("indisponible : changez-le ci-dessous.")}`;
	} else if (s.lastRejected && ["badCode", "noCode"].includes(s.lastRejected.reason) && Date.now() - s.lastRejected.at < 120000) {
		txt.textContent = tr("Vassal attend le code d'appairage ci-dessous.");
		$("#connection").open = true;
	} else {
		txt.textContent = `${tr("En attente de Vassal")} (port ${s.port})…`;
	}
	$("#port").value = s.port;
	if (s.pairCode) $("#pairCode").value = s.pairCode;
	const rej = $("#rejected");
	const r = s.lastRejected;
	const REASONS = { badCode: "code incorrect", noCode: "code manquant dans Vassal", timeout: "délai dépassé", badMessage: "message invalide", web: "page web" };
	if (r && Date.now() - r.at < 10 * 60000) {
		rej.hidden = false;
		rej.textContent = `${tr("Connexion refusée")} (${tr(REASONS[r.reason] ?? r.reason)})${r.origin ? ` ${tr("depuis")} ${r.origin}` : ""}`;
	} else rej.hidden = true;
	renderExtension(s.extension);
}

/** État de l'extension VassalDeck.vmdx dans le dossier « plugins » de Vassal */
function renderExtension(x) {
	const p = $("#extState");
	const btn = $("#installExt");
	if (!x) return;
	if (lastStatus?.connected) {
		p.textContent = tr("Vassal est connecté : l'extension fonctionne.");
	} else if (x.state === "same") {
		p.textContent = `${tr("Extension installée : ")}${x.path}`;
	} else if (x.state === "other") {
		p.textContent = `${tr("Une autre version de l'extension est installée : ")}${x.path}`;
	} else {
		p.textContent = `${tr("Extension absente du dossier de Vassal : ")}${x.dir}`;
	}
	if (x.message) p.textContent += ` — ${tr(x.message)}`;
	btn.textContent = tr(x.state === "same" ? "Réinstaller" : x.state === "other" ? "Mettre à jour dans Vassal" : "Installer dans Vassal");
	if (x.state !== "same" && !lastStatus?.connected) $("#install").open = true;
}

/* ------------------------------------------------------------------ */
/*  Communication                                                      */
/* ------------------------------------------------------------------ */
function set(key, value) {
	if (value === undefined || value === null) delete settings[key];
	else settings[key] = value;
}
function save() {
	ws?.send(JSON.stringify({ event: "setSettings", context: piUUID, payload: settings }));
}
function toPlugin(payload) {
	ws?.send(JSON.stringify({ event: "sendToPlugin", action: actionUUID, context: piUUID, payload }));
}
function request(what) {
	toPlugin({ type: "getData", what });
}
function requestSources() {
	const schema = SCHEMAS[actionKey()];
	if (!schema) return;
	for (const s of new Set(schema.fields.filter((f) => f.source).map((f) => f.source))) request(s);
}

function onPluginMessage(p) {
	if (!p) return;
	if (p.type === "status") {
		renderStatus(p);
		if (p.connected) requestSources();
	} else if (p.type === "data") {
		data[p.what] = p.items ?? [];
		offline[p.what] = !!p.offline;
		render();
	} else if (p.type === "extension") {
		renderExtension(p.extension);
	}
}

// Point d'entrée appelé par l'application Stream Deck
window.connectElgatoStreamDeckSocket = function (port, uuid, registerEvent, info, actionInfo) {
	piUUID = uuid;
	try {
		const lang = JSON.parse(info)?.application?.language ?? "en";
		LANG = String(lang).toLowerCase().startsWith("fr") ? "fr" : "en";
	} catch {
		LANG = "en";
	}
	translateStatic();
	try {
		const ai = JSON.parse(actionInfo);
		actionUUID = ai.action;
		settings = ai.payload?.settings ?? {};
		controller = ai.payload?.controller ?? "Keypad";
	} catch {
		settings = {};
	}
	render();
	ws = new WebSocket(`ws://127.0.0.1:${port}`);
	ws.onopen = () => {
		ws.send(JSON.stringify({ event: registerEvent, uuid }));
		toPlugin({ type: "getStatus" });
		requestSources();
	};
	ws.onmessage = (e) => {
		let m;
		try {
			m = JSON.parse(e.data);
		} catch {
			return;
		}
		if (m.event === "sendToPropertyInspector") onPluginMessage(m.payload);
		else if (m.event === "didReceiveSettings") {
			settings = m.payload?.settings ?? {};
			render();
		}
	};
};

document.addEventListener("DOMContentLoaded", () => {
	$("#applyConn").addEventListener("click", () => toPlugin({ type: "setConnection", port: Number($("#port").value) }));
	$("#pairCode").addEventListener("focus", (e) => e.target.select());
	// Deux clics pour changer de code (Vassal devra être appairé à nouveau)
	let armed = null;
	$("#newPairCode").addEventListener("click", (e) => {
		const btn = e.currentTarget;
		if (armed) {
			clearTimeout(armed);
			armed = null;
			btn.textContent = tr("Nouveau code");
			toPlugin({ type: "newPairCode" });
			return;
		}
		btn.textContent = tr("Confirmer ?");
		btn.title = tr("Créer un nouveau code ? Vassal devra être appairé à nouveau avec ce code.");
		armed = setTimeout(() => ((armed = null), (btn.textContent = tr("Nouveau code"))), 4000);
	});
	$("#installExt").addEventListener("click", () => toPlugin({ type: "installExtension" }));
	$("#profMain").addEventListener("click", () => toPlugin({ type: "switchProfile", profile: "main" }));
	const open = (url) => (e) => (e.preventDefault(), toPlugin({ type: "openUrl", url }));
	$("#helpLink").addEventListener("click", open(`https://github.com/zedoc84/vassal-deck${LANG === "fr" ? "#français" : "#english"}`));
	$("#issuesLink").addEventListener("click", open("https://github.com/zedoc84/vassal-deck/issues"));
});
