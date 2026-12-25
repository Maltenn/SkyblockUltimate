// Draws a SkyBlock moment in any style, in plain page elements: a drawing of the mod's screens, not
// the mod itself, so a player sees a style before the game has ever run. 1px here is one game pixel;
// a scene is scaled to its frame as a whole. The samples are the ones the mod's own setup shows
// (platform/ui/vanilla/TourStage.java). Item pictures are our own; no game art is shipped.

export const el = (tag, cls = "", ...kids) => {
  const n = document.createElement(tag);
  if (cls) n.className = cls;
  n.append(...kids.filter((k) => k != null && k !== false));
  return n;
};
const S = (cls, text) => el("span", cls, text);
const css = (n, vars) => {
  for (const [k, v] of Object.entries(vars)) n.style.setProperty(k, v);
  return n;
};

/* ---- item pictures: rows of palette letters, square ---- */
const PAL = {
  1: "#241b35", 2: "#422944", 3: "#774453", 4: "#bd755f", 5: "#f5af83", 6: "#ffce9f", 7: "#fcf6ff", 8: "#5653b3",
  k: "#141019", w: "#f4f6ff", g: "#9aa0b8", d: "#5a6078", t: "#2fd0c0", T: "#1a8f8a", b: "#8a5a34", B: "#5b3a20",
  y: "#ffd84a", o: "#f0a020", O: "#a86410", e: "#33d674", E: "#128a45", r: "#e04848", R: "#8d2230", p: "#b45cf0", P: "#6b2a9c",
  s: "#6fd6ff", S: "#2f86c4", l: "#7fc04a",
};
const ITEMS = {
  sword: ["......ktt", ".....kttk", "....kttk.", "k..kttk..", "kkkttk...", ".kTkk....", ".bkkk....", "bb..k....", "b........"],
  hoe: ["...yyy...", "..oooyy..", "......yb.", ".....b.y.", "....b....", "...b.....", "..b......", ".b.......", "b........"],
  ingot: [".........", "...yyyyy.", "..yyyyyok", ".yyyyyook", "yyyyyoook", "oooooook.", "oOOOOok..", ".kkkkk...", "........."],
  clock: ["..kkkkk..", ".kyyyyyk.", "kyssssyyk", "kysswssyk", "kyswwwsyk", "kyllllyyk", "kyllllyok", ".kyyyook.", "..kkkkk.."],
  book: [".kkkkkkk.", "kPppppppk", "kPpyyyppk", "kPpyyyppk", "kPppppppk", "kPppppppk", "kPwwwwwwk", "kkPPPPPPk", ".kkkkkkk."],
  pearl: ["..kkkkk..", ".kTTTTTk.", "kTttttTTk", "kTtewtTTk", "kTteetTTk", "kTttttTTk", "kTTTTTTTk", ".kTTTTTk.", "..kkkkk.."],
  star: ["....w....", "...sws...", "...sws...", ".sswwwss.", "wwwwwwwww", ".sswwwss.", "...sws...", "...sws...", "....w...."],
  gem: ["...kkk...", "..keeek..", ".keweeEk.", ".keweeEk.", ".keeeeEk.", ".keeeEEk.", "..kEEEk..", "...kkk...", "........."],
  rod: [".......yy", "......yok", ".....yok.", "....yok..", "...yok...", "..yok....", ".yok.....", "yok......", "ok......."],
  carrot: [".....e.e.", "......ee.", "....yyoe.", "...yyoo..", "..yyoo...", "..yoo....", ".yoo.....", ".oo......", ".o......."],
  compass: ["..ddddd..", ".dgggggd.", "dgkkkkkgd", "dgkrkkkgd", "dgkkrwkgd", "dgkkkkkgd", "dggggggdd", ".ddddddd.", "..kkkkk.."],
  coin: ["..OOOO...", ".OyyyyO..", "OywyyyoO.", "OyyooyoO.", "OyyooyoO.", "OyyyyyoO.", ".OooooO..", "..OOOO...", "........."],
  bit: ["...SS....", "..SssS...", ".SswssS..", "SswsssSS.", "SsssssSS.", ".SsssSS..", "..SsSS...", "...SS....", "........."],
  chest: [".........", "kkkkkkkkk", "kbbbbbbbk", "kbbbbbbbk", "kkkkykkkk", "kbbbybbbk", "kbbbbbbbk", "kBBBBBBBk", "kkkkkkkkk"],
  armor: ["kk.....kk", "ktk...ktk", "kttkkkttk", "ktttttttk", "kktttttkk", ".ktttttk.", ".ktTTTtk.", ".ktTTTtk.", ".kkkkkkk."],
  dust: [".........", "....r....", "..rrRr...", ".rRrrrr..", ".rrrRrRr.", "rrRrrrrrr", ".RrrRrrR.", "..RRRRR..", "........."],
  bone: [".....gwg.", ".....wwww", "......www", ".....ww.g", "....ww...", "g..ww....", "www......", "wwww.....", ".gwg....."],
  face: ["12232321", "22332232", "12224221", "12456542", "25566552", "17866871", "45544554", "24555542"],
  heart: [".kk.kk...", "krrkrrk..", "krwrrrk..", "krrrrrk..", ".krrrk...", "..krk....", "...k.....", ".........", "........."],
  food: ["....kkk..", "...kbbbk.", "..kbbbbk.", "..kbbbBk.", "..kbbBk..", ".kwkkk...", "kwk......", ".k.......", "........."],
  drop: ["...k.....", "..ksk....", ".ksssk...", "ksswssk..", "kssssSk..", ".ksSSk...", "..kkk....", ".........", "........."],
};
const drawn = {};
function item(name, size = 16) {
  drawn[name] ??= (() => {
    const c = Object.assign(document.createElement("canvas"), { width: ITEMS[name].length, height: ITEMS[name].length });
    const g = c.getContext("2d");
    ITEMS[name].forEach((row, y) => [...row].forEach((p, x) => { if (PAL[p]) { g.fillStyle = PAL[p]; g.fillRect(x, y, 1, 1); } }));
    return c.toDataURL();
  })();
  const n = el("i", "it");
  n.style.cssText = `width:${size}px;height:${size}px;background-image:url(${drawn[name]})`;
  return n;
}

const LOOK = "appearance.style.theme", ACCENT = "appearance.style.accent", FONT = "appearance.style.font";
const EDGE = "appearance.style.text_edge", OPACITY = "appearance.style.card_opacity";
const on = (v, id) => v[id] === true;
const percent = (v, id) => v[id] / 100;

/* ---- HUD cards ---- */
const CARDS = [
  { icon: "clock", name: "Dark Auction", value: "12m", tone: "gold" },
  { icon: "hoe", name: "Farming", value: "184k XP/h", fill: 0.64, sub: ["Level 39", "3h 10m"] },
  { icon: "ingot", name: "Coins per hour", value: "2.4M", tone: "green" },
];
function card(v, data) {
  const look = v["appearance.style.card_look"];
  const bar = data.fill && el("div", "meter", css(el("i"), { width: `${data.fill * 100}%` }));
  const row = (...kids) => el("div", "row", ...kids);
  const name = S("name", data.name), value = S(`val ${data.tone || ""}`, data.value);
  const sub = data.sub && row(S("name", data.sub[0]), S("val", data.sub[1]));
  const n = el("div", `card ${look} ${on(v, "appearance.style.text_only") ? "bare" : ""}`);
  if (look === "ring") {
    const ring = css(el("div", "dial", item(data.icon, 9)), { "--turn": `${(data.fill || 0.35) * 360}deg` });
    n.append(ring, el("div", "col", row(name, value), sub || ""));
  } else if (look === "number") {
    n.append(el("div", "col", el("div", `big ${data.tone || ""}`, data.value), el("div", "row tight", item(data.icon, 8), name), bar || "", sub || ""));
  } else if (look === "tiles") {
    n.append(el("div", "tile", el("div", "row tight", item(data.icon, 9), name), value), ...(bar ? [el("div", "tile", bar)] : []),
      ...(data.sub ? [el("div", "tile", S("name", data.sub[0]), S("val", data.sub[1]))] : []));
  } else if (look === "line") {
    n.append(row(item(data.icon, 9), name, value));
  } else {
    const icon = el("div", "badge-i", item(data.icon, look === "badge" ? 12 : 10));
    n.append(icon, el("div", "col", row(name, value), bar || "", sub || ""));
  }
  return n;
}
const cards = (v) => el("div", "cards", ...CARDS.map((c) => card(v, c)));

/* ---- scoreboard ---- */
function board(v) {
  const ours = on(v, "appearance.game_ui.scoreboard");
  const look = ours ? v["appearance.game_ui.scoreboard_style"] : "game";
  const pictures = on(v, "appearance.game_ui.scoreboard_icons") && look !== "hypixel";
  const row = (icon, a, b, tone) => el("div", "row", pictures && item(icon, 9), S("name", a), el("i", "dots"), S(`val ${tone}`, b));
  const when = "10:40pm  Late Winter 14th";
  if (look === "game" || look === "hypixel") {
    const line = (...k) => el("div", "", ...k);
    return el("div", `board ${look}`, look === "game" && S("bar-top", "SKYBLOCK"), look === "game" && line(S("soft", "12/21/26  m84")),
      line(S("aqua", "Village")), line(S("soft", when)), line("Purse: ", S("gold", "8,412,906")), line("Bits: ", S("aqua", "14,250")),
      line("Objective"), line(S("yellow", "Talk to the Elder")), look === "game" && line(S("yellow", "www.hypixel.net")));
  }
  const goal = [S("name", "Objective"), S("yellow", "Talk to the Elder")];
  const purse = row("coin", "Purse", "8,412,906", "gold"), bits = row("bit", "Bits", "14,250", "aqua");
  if (look === "receipt") {
    return el("div", "board receipt", S("place", "Village"), S("soft when", when), el("hr"), purse, bits, el("hr"), ...goal);
  }
  if (look === "ledger") {
    return el("div", "board ledger", el("div", "row bhead", S("place", "Village"), S("soft when", when)), purse, bits, ...goal);
  }
  const head = el("div", "bhead", look !== "tiles" && pictures && el("div", "pic-i", item("compass", 12)), el("div", "col", S("place", "Village"), S("soft when", when)));
  if (look === "tiles") {
    const tile = (icon, a, b, tone) => el("div", "tile", el("div", "row", S("name", a), pictures && item(icon, 8)), S(`val ${tone}`, b));
    return el("div", "board tiles", head, el("div", "two", tile("coin", "Purse", "8,412,906", "gold"), tile("bit", "Bits", "14,250", "aqua")), el("div", "tile", ...goal));
  }
  return el("div", `board ${look}`, head, el("div", "body", purse, bits, look === "header_receipt" && el("hr"), ...goal));
}

/* ---- chat ---- */
const CHAT = [
  [["gold", "RARE DROP! "], ["blue", "Enchanted Ender Pearl"]],
  [["name", "Mossy: thanks for the help earlier"]],
  [["blue", "Party > "], ["aqua", "[MVP+] Kelpie"], ["", ": warping in ten"]],
  [["green", "You sold "], ["", "Enchanted Carrot "], ["green", "x64 for "], ["gold", "12,800 Coins!"]],
  [["pink", "From "], ["green", "[VIP] Tobin"], ["name", ": gz on the drop!"]],
  [["yellow", "The Dark Auction opens in "], ["red", "5 minutes"], ["yellow", "."]],
];
function chat(v, typing) {
  const ours = on(v, "appearance.game_ui.chat");
  const lines = ours ? v["appearance.chat.lines"] : 10;
  const n = el("div", `chat ${ours ? "" : "game"} ${ours && on(v, "appearance.chat.roomy") ? "roomy" : ""} ${on(v, "appearance.chat.smooth_font") && ours ? "" : "pixel"}`);
  css(n, {
    "--size": ours ? percent(v, "appearance.chat.size") : 1,
    "--wide": `${ours ? v["appearance.chat.width"] : 320}px`,
    "--panel": ours ? Math.min(1, percent(v, "appearance.chat.panel_opacity") + (typing ? 0.32 : 0)) : 0.5,
  });
  const shown = Array.from({ length: typing ? Math.max(lines, 8) : lines }, (_, i, a = CHAT) => a[(((i - lines) % a.length) + a.length) % a.length]);
  if (typing && ours && on(v, "appearance.chat.tabs")) {
    n.append(el("div", "ctabs", ...["All", "Chat", "Guild", "System"].map((t, i) => S(i ? "" : "on", t))));
  }
  n.append(el("div", "msgs", ...shown.map((line) => el("div", "", ...line.map(([c, t]) => S(c, t))))));
  if (typing) n.append(el("div", "entry", "gg!", el("i", "caret")));
  return n;
}

/* ---- health, mana and the hotbar ---- */
function bars(v) {
  if (!on(v, "appearance.chat.stat_bars")) {
    const row = (name) => el("div", "pips", ...Array.from({ length: 10 }, () => item(name, 9)));
    return el("div", "stats hearts", row("heart"), row("food"));
  }
  const numbers = on(v, "appearance.chat.bar_numbers");
  const bar = (icon, cls, text, fill) => el("div", `stat ${cls}`, item(icon, 9), el("div", "track", css(el("i"), { width: fill })), numbers && S("", text));
  return el("div", "stats", bar("heart", "hp", "2,450", "94%"), bar("drop", "mp", "1,120", "88%"));
}
const hotbar = () => el("div", "hotbar", ...["sword", "rod", "hoe", "pearl", "", "", "", "", "star"].map((i) => el("i", "", i && item(i, 14))));
const bottom = (v) => el("div", "bottom", bars(v), el("div", "xp"), hotbar());

/* ---- item tooltip ---- */
const ENCHANTS = [["Critical", "VII", 1], ["Cleave", "V"], ["Ender Slayer", "VI"], ["Giant Killer", "VII", 1], ["Sharpness", "VII", 1], ["Smite", "VI"],
  ["Looting", "IV"], ["Vampirism", "V"], ["Venomous", "V"], ["Lethality", "V"], ["Thunderlord", "V"]];
function tooltip(v) {
  const skin = v["appearance.tooltip.skin"];
  const all = v["appearance.tooltip.enchants"] === "all";
  if (!on(v, "appearance.game_ui.tooltips") || skin === "vanilla") {
    const line = (...k) => el("div", "", ...k);
    return el("div", "tip vanilla", line(S("gold", "Hyperion")), ...[["Damage", "+260"], ["Strength", "+150"], ["Ferocity", "+30"]].map(([a, b]) => line(S("soft", `${a}: `), S("red", b))),
      line(S("pink", "Ultimate Wise V"), S("blue", ", Critical VII, Cleave V")), line(S("blue", "Ender Slayer VI, Giant Killer VII")), line(S("blue", "Sharpness VII, Smite VI")),
      line(S("soft", "Deals "), S("red", "+50%"), S("soft", " damage to Withers.")), line(S("gold", "LEGENDARY DUNGEON SWORD")),
      on(v, "appearance.game_ui.tooltips") && line(S("gold", "Lowest BIN: 780M")));
  }
  const stat = (n, t, tone) => el("div", "", S(tone, n), ` ${t}`);
  const shown = all ? ENCHANTS : ENCHANTS.slice(0, 6);
  return css(el("div", `tip ${skin}`,
    el("div", "tip-head", effect(v["appearance.tooltip.effect"]), el("div", "tip-i", item("sword", 24)), el("div", "col", el("div", "row", S("gold t", "Hyperion"), S("gold", "780M")), S("rar", "LEGENDARY DUNGEON SWORD"))),
    el("div", "tip-body", el("div", "two", stat("+260", "Damage", "red"), stat("+150", "Strength", "red"), stat("+350", "Intelligence", "aqua"), stat("+30", "Ferocity", "red")),
      el("div", "ult", "Ultimate Wise V"), el("div", "two", ...shown.map(([n, l, max]) => el("div", max ? "gold" : "", `${n} ${l}`))),
      !all && S("soft small", "+5 more with Ctrl"), el("div", "", "Deals ", S("red", "+50%"), " damage to Withers."))),
  { "--head": percent(v, "appearance.tooltip.header") });
}
function effect(name) {
  const n = el("div", `fx ${name}`);
  if (name === "embers" || name === "burning") {
    for (let i = 0; i < (name === "burning" ? 16 : 7); i++) {
      n.append(css(el("i"), { left: `${(i * 37 + 11) % 100}%`, "animation-delay": `${-((i * 0.73) % 2.6)}s`, "animation-duration": `${1.8 + ((i * 7) % 10) / 8}s` }));
    }
  }
  return n;
}

/* ---- menus ---- */
const CHEST = { 10: "sword", 11: "carrot", 12: "book", 13: "star", 14: "pearl", 15: "gem", 16: "rod" };
const TABS = ["chest", "ingot", "carrot", "bone", "armor", "dust"];
const RARITY = { sword: "#ffaa00", carrot: "#5b8cff", book: "#b45cf0", star: "#ff73d9", pearl: "#33d674", gem: "#5b8cff", rod: "#b45cf0" };
const slots = (count, items = {}) => el("div", "slots", ...Array.from({ length: count }, (_, i) => css(el("i", items[i] ? (i === 12 ? "has hot" : "has") : "", items[i] && item(items[i], 15)), { "--r": RARITY[items[i]] || "#0000" })));
function menuClass(v) {
  return on(v, "appearance.style.menu_look") ? v["appearance.style.menu_skin"] : "vanilla";
}
function menu(v) {
  const skin = menuClass(v), inventory = on(v, "appearance.surface.containers") ? skin : "vanilla";
  const side = v["everyday.quicknav.layout"] === "side";
  return el("div", `menus ${side ? "side" : ""}`, el("div", `nav ${skin}`, ...TABS.map((t, i) => el("i", i === 1 ? "on" : "", item(t, 13)))),
    el("div", `panel ${skin}`, S("cap", "Auction House"), slots(27, CHEST)), el("div", `panel ${inventory}`, S("cap", "Inventory"), slots(18)));
}
function npc(v) {
  if (!on(v, "appearance.surface.npc_dialogue")) {
    return el("div", "npc-line", S("yellow", "[NPC] Elder"), ": Welcome back! The Farm Merchant was asking about you.");
  }
  return el("div", "npc", el("div", "face", item("face", 8)), S("who-tag", "ELDER"), el("div", "says", "Welcome back! The Farm Merchant was asking about you this morning."), S("enter", "Enter"));
}

/* ---- pause ---- */
function level(v) {
  const kind = v["appearance.style.level_display"];
  const name = el("div", "plate", kind === "blocks" && S("aqua", "[214] "), "Player");
  if (kind === "bar") return el("div", "lv lv-bar", name, el("div", "lvbar", S("n", "214"), css(el("i"), { width: "62%" })), S("soft small", "62 / 100"));
  if (kind === "banner") return el("div", "lv banner", el("div", "flag", "214"), el("div", "col", name, S("soft small", "62 / 100 XP")));
  if (kind === "number") return el("div", "lv number", el("div", "fillnum", "214"), name);
  return el("div", "lv blocks10", name, el("div", "ten", ...Array.from({ length: 10 }, (_, i) => el("i", i < 6 ? "on" : i === 6 ? "part" : ""))), S("soft small", "62 of 100 XP"));
}
function pause(v) {
  if (!on(v, "appearance.surface.pause")) {
    return el("div", "pause game", S("", "Game Menu"), ...[["Back to Game"], ["Advancements", "Statistics"], ["Options...", "Mod settings"], ["Disconnect"]]
      .map((r) => el("div", "row", ...r.map((t) => el("b", "", t)))));
  }
  return el("div", `pause ${v[LOOK] === "modern" ? "" : "flat"}`, el("div", "acts", ...["Back to game", "Options", "Mod settings", "Disconnect"].map((t, i) => el("b", i ? "" : "hero", t))),
    el("div", "me", el("div", "logo", "SKYBLOCK", el("small", "", "ULTIMATE")), el("div", "row", el("div", "face", item("face", 8)), level(v))));
}

/* ---- a scene ---- */
const ACCENTS = { indigo: ["#7c74ff", "#a59fff", "#4138ad"], blue: ["#6e8bff", "#9db1ff", "#3148ad"], violet: ["#9472ff", "#b9a2ff", "#5336ad"] };
/** Dresses an element so everything in it is drawn in this style. */
function dress(n, v) {
  const [a, hi, lo] = ACCENTS[v[ACCENT]] || ACCENTS.indigo;
  n.className = `st ${v[LOOK]} edge-${v[EDGE]} ${v[FONT] === "game" ? "pixel" : ""} ${on(v, "appearance.style.ambient_motion") ? "drift" : ""}`;
  return css(n, { "--ac": a, "--ac-hi": hi, "--ac-lo": lo, "--op": percent(v, OPACITY) });
}

const place = (cls, ...kids) => el("div", `at ${cls}`, ...kids);
const KINDS = {
  text: "play", chat: "play", scoreboard: "play", cards: "play", bars: "play", tooltips: "tip", menus: "menu", pause: "pause", motion: "motion",
};
/** The whole screen for one part of the setup; what the part is not about sits back. */
function screen(v, part, typing) {
  const kind = KINDS[part] || "play";
  if (kind === "tip") return [place("mid", tooltip(v))];
  if (kind === "menu") return [place("top", menu(v)), place("npc-at", npc(v))];
  if (kind === "pause") return [place("mid", pause(v))];
  if (kind === "motion") return [place("left", cards(v)), place("aside slides", menu(v))];
  const back = (id) => (part && !["text", id].includes(part) ? " back" : "");
  return [place(`left${back("cards")}`, cards(v)), place(`right${back("scoreboard")}`, board(v)),
    place(`chat-at${back("chat")}`, chat(v, typing)), !typing && place(`foot${back("bars")}`, bottom(v))];
}

const LEAST = { w: 312, h: 262 };
/** Fills a frame with the scene and keeps it fitted. */
export function show(frame, style, { part = "", typing = false, least = LEAST } = {}) {
  let inner = frame.firstElementChild;
  if (!inner?.classList.contains("scene")) {
    inner = el("div", "scene", el("div"));
    frame.replaceChildren(inner);
  }
  const all = el("div", "", ...screen(style.values, part, typing).filter(Boolean));
  dress(all, style.values);
  inner.replaceChildren(all);
  const scale = Math.min(frame.clientWidth / least.w, frame.clientHeight / least.h);
  Object.assign(inner.style, { width: `${frame.clientWidth / scale}px`, height: `${frame.clientHeight / scale}px`, transform: `scale(${scale})` });
  // A frame squarer than a game window brings the chat up into the scoreboard: lift the board clear.
  const right = all.querySelector(".at.right"), talk = all.querySelector(".at.chat-at");
  if (right && talk) {
    const room = talk.offsetTop - 4 - right.offsetHeight;
    if (right.offsetTop > room) right.style.top = `${Math.max(9, room)}px`;
  }
}

const PICTURES = {
  font: () => el("div", "aa", "Aa 12"),
  edge: () => el("div", "aa on-world", "Text"),
  accent: () => el("div", "swatch"),
  board, bars, level,
  card: (v) => card(v, CARDS[1]),
  effect: (v) => el("div", "fx-box", effect(v["appearance.tooltip.effect"])),
  menu: (v) => el("div", `panel mini ${menuClass(v)}`, slots(3, { 0: "sword", 1: "book", 2: "pearl" })),
};
/** The small picture on an option, scaled into its tile. */
export function picture(frame, kind, values) {
  const one = el("div", "", PICTURES[kind](values));
  dress(one, values);
  const inner = el("div", "scene pic", one);
  frame.replaceChildren(inner);
  const { offsetWidth: w, offsetHeight: h } = one;
  if (kind === "board") {
    // From its top at the full width: the head is what tells the scoreboards apart.
    inner.classList.add("from-top");
    inner.style.transform = `scale(${(frame.clientWidth * 0.92) / w}) translateX(-50%)`;
    return;
  }
  const scale = Math.min((frame.clientWidth * 0.9) / w, (frame.clientHeight * 0.84) / h, 2.4);
  inner.style.transform = `scale(${scale}) translate(-50%, -50%)`;
}
