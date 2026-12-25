// Launcher UI. All logic is in Rust (launcher/core); this only shows state and calls commands.
// The look follows the mod's blocky Overhaul kit (docs/design/overhaul/mocks/r8-kit.js).
const { invoke } = window.__TAURI__.core;
const { listen } = window.__TAURI__.event;

const $ = (id) => document.getElementById(id);
let state = null;
let running = false;
let skinFor = null;
let busy = ""; // "play" or "repair" while files are checked, written or started: one at a time
let signingIn = false;
let stopping = false; // the player pressed Stop: the exit that follows is no crash
let exits = 0;

/* ---- our own title bar (the window has no Windows frame) ---- */
const appWindow = window.__TAURI__.window ? window.__TAURI__.window.getCurrentWindow() : null;
async function showMaximized() {
  if (!appWindow) return;
  const max = await appWindow.isMaximized().catch(() => false);
  const b = $("win-max");
  b.querySelector(".ic").dataset.icon = max ? "restore" : "max";
  b.title = max ? "Restore" : "Maximize";
  b.setAttribute("aria-label", b.title);
  icons();
}
if (appWindow) {
  $("win-min").addEventListener("click", () => appWindow.minimize());
  $("win-max").addEventListener("click", () => appWindow.toggleMaximize());
  $("win-close").addEventListener("click", () => appWindow.close());
}

const kindLabel = { mod: "Core", dependency: "Required", module: "Client", performance: "Performance" };
const groupLabel = { mod: "Skyblock Ultimate", dependency: "Required", module: "Client", performance: "Performance" };
const names = {
  skyblockultimate: "Skyblock Ultimate", "fabric-api": "Fabric API", "hypixel-mod-api": "Hypixel Mod API",
  sodium: "Sodium", lithium: "Lithium", iris: "Iris Shaders", immediatelyfast: "ImmediatelyFast",
  entityculling: "Entity Culling", moreculling: "More Culling", modernfix: "ModernFix",
};
const prettyName = (id) => names[id] || id.replace(/[-_]+/g, " ").replace(/\b\w/g, (c) => c.toUpperCase());

/* ---- GUI scale: 1rem = 1 game pixel, whole screen pixels when close ---- */
function fit() {
  const exact = Math.max(1, Math.min(innerWidth / 520, innerHeight / 330));
  const d = devicePixelRatio || 1;
  const whole = Math.floor(exact * d + 0.02) / d;
  document.documentElement.style.fontSize = (whole / exact > 0.88 ? whole : exact) + "px";
}

/* ---- pixel art ---- */
const canvas = (w, h) => Object.assign(document.createElement("canvas"), { width: w, height: h });
function art(rows, pal) {
  const c = canvas(Math.max(...rows.map((r) => r.length)), rows.length);
  const g = c.getContext("2d");
  rows.forEach((r, y) => [...r].forEach((p, x) => { if (pal[p]) { g.fillStyle = pal[p]; g.fillRect(x, y, 1, 1); } }));
  return c;
}
/* Quiet pixel stone, 32 x 32 gp, seeded: light and dark texels in equal measure. */
function texture(name, power) {
  const n = 32, c = canvas(n, n), g = c.getContext("2d");
  let s = 77; const r = () => (s = (s * 16807) % 2147483647) / 2147483647;
  for (let i = 0; i < 150; i++) {
    const x = (r() * n) | 0, y = (r() * n) | 0, w = 1 + ((r() * 3) | 0), light = r() > 0.5;
    g.fillStyle = light ? `rgba(190,196,255,${(0.014 + r() * 0.024) * power})` : `rgba(2,3,16,${(0.04 + r() * 0.08) * power})`;
    g.fillRect(x, y, w, 1);
    if (x + w > n) g.fillRect(0, y, x + w - n, 1);
  }
  document.documentElement.style.setProperty(name, `url(${c.toDataURL()}) 0 0 / 32rem 32rem`);
}
/* The backdrop: the pixel-art hub from the title-screen mocks (docs/design/overhaul/mocks/r5-title.html),
   five parallax planes exported as PNGs, panning slowly from end to end. Drawn small (2 canvas pixels per
   art pixel) and blurred by CSS, so it costs little; it pauses while the game runs. */
const PLANES = [["sky", 0.06], ["far", 0.22], ["mid", 0.5], ["main", 1], ["front", 1.3]];
const ART_W = 2200, ART_H = 360, VIEW_W = 640, SWEEP_MS = 150000;
const planes = [];
let panFrom = performance.now() - SWEEP_MS * 0.37, lastDraw = 0, frozenAt = 0;
const motionOn = () => localStorage.getItem("motion") !== "off" && !matchMedia("(prefers-reduced-motion: reduce)").matches;
function drawWorld(now) {
  const c = $("world"), aspect = innerWidth / innerHeight;
  const visW = Math.min(VIEW_W, ART_H * aspect), visH = visW / aspect;
  const w = Math.round(visW * 2), h = Math.round(visH * 2);
  if (c.width !== w || c.height !== h) { c.width = w; c.height = h; }
  const g = c.getContext("2d");
  g.imageSmoothingEnabled = false;
  const t = (now - panFrom) / SWEEP_MS;
  const cam = (ART_W - visW) * (0.5 - 0.5 * Math.cos(Math.PI * t));
  const y = (ART_H - visH) * 0.6;
  g.clearRect(0, 0, w, h);
  for (const [img, f] of planes) g.drawImage(img, cam * f, y, visW, visH, 0, 0, w, h);
}
function tickWorld(now) {
  requestAnimationFrame(tickWorld);
  if (!planes.length || running || !motionOn()) {
    if (!frozenAt) frozenAt = now;
    return;
  }
  if (frozenAt) { panFrom += now - frozenAt; frozenAt = 0; }
  if (now - lastDraw < 33) return;
  lastDraw = now;
  drawWorld(now);
}
function world() {
  Promise.all(PLANES.map(([name, f]) => new Promise((ok, fail) => {
    const img = new Image();
    img.onload = () => ok([img, f]);
    img.onerror = fail;
    img.src = `img/world/${name}.png`;
  }))).then((loaded) => {
    planes.push(...loaded);
    drawWorld(performance.now());
    requestAnimationFrame(tickWorld);
  }).catch(() => {});
  addEventListener("resize", () => { if (planes.length) drawWorld(frozenAt || performance.now()); });
}
const ICONS = {
  play: ["##......", "####....", "######..", "########", "######++", "####++..", "##++...."],
  options: ["..##.....", "##++#####", "..##.....", ".........", ".....##..", "#####++##", ".....##.."],
  right: ["#..", "##.", ".##", "##.", "#.."],
  look: ["......##.", ".....#++#", "....#++#.", "...#++#..", "..##+#...", ".####....", "####.....", "###......", "#........"],
  log: ["#########", "#.......#", "#.#####.#", "#.......#", "#.####..#", "#.......#", "#.###...#", "#.......#", "#########"],
  folder: ["####.....", "#++######", "#+......#", "#+......#", "#+......#", "#+......#", "#########"],
  code: ["..#...#..", ".#.....#.", "#...#...#", "#..#....#", ".#.#...#.", "..#...#.."],
  clock: ["..#####..", ".#..#..#.", "#...#...#", "#...#...#", "#...###.#", "#.......#", "#.......#", ".#.....#.", "..#####.."],
  cube: ["....##....", "..######..", "##########", "++######::", "++++##::::", "+++++:::::", "+++++:::::", "+++++:::::", "..+++:::..", "....+:...."],
  exit: ["#####....", "#......#.", "#......##", "#..######", "#..######", "#......##", "#......#.", "#####...."],
  close: ["#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#.....#"],
  min: [".......", ".......", ".......", ".......", ".......", ".......", "#######"],
  max: ["#######", "#.....#", "#.....#", "#.....#", "#.....#", "#.....#", "#######"],
  restore: ["..#####", "..#...#", "#####.#", "#...#.#", "#...###", "#...#..", "#####.."],
  repair: [".....##..", "....#..#.", "....#.##.", "...###...", "..###....", ".###.....", "###......", "##.......", "........."],
};
const rgba = (hex, a) => hex + Math.round(a * 255).toString(16).padStart(2, "0");
function icons() {
  for (const el of document.querySelectorAll("[data-icon]")) {
    const rows = ICONS[el.dataset.icon];
    const colour = el.closest(".hero") ? "#ffffff" : el.closest(".row,.crumb") ? "#9196c8" : el.closest(".link") ? "#ff7a92" : el.closest(".win") ? "#e4e6ff" : "#c9ccf2";
    const c = art(rows, { "#": colour, "+": rgba(colour, 0.55), ":": rgba(colour, 0.28) });
    el.style.setProperty("--ic", `url(${c.toDataURL()})`);
    el.style.setProperty("--w", `${c.width}rem`);
    el.style.setProperty("--h", `${c.height}rem`);
    el.setAttribute("aria-hidden", "true");
  }
}

/* ---- the player head: face plus hat layer from the skin, or our own face ---- */
const OWN_FACE = ["01121210", "11221121", "01113110", "01345431", "14455441", "06755760", "34433443", "13444431"];
const OWN_PAL = Object.fromEntries(["#241b35", "#422944", "#774453", "#bd755f", "#f5af83", "#ffce9f", "#fcf6ff", "#5653b3"].map((c, i) => [i, c]));
function drawFace(skin) {
  const g = $("face").getContext("2d");
  g.imageSmoothingEnabled = false;
  g.clearRect(0, 0, 8, 8);
  if (skin) {
    g.drawImage(skin, 8, 8, 8, 8, 0, 0, 8, 8);
    g.drawImage(skin, 40, 8, 8, 8, 0, 0, 8, 8);
  } else {
    g.drawImage(art(OWN_FACE, OWN_PAL), 0, 0);
  }
}
async function updateHead() {
  const key = state.account ? `${state.account.kind} ${state.account.name}` : null;
  if (key === skinFor) return;
  skinFor = key;
  drawFace(null);
  if (!state.account || state.account.kind !== "microsoft") return;
  const url = await invoke("player_skin").catch(() => null);
  if (!url || skinFor !== key) return;
  const img = new Image();
  img.onload = () => { if (skinFor === key && img.width === 64) drawFace(img); };
  img.src = url;
}

/* ---- play time, kept on this PC by local day ---- */
const dayOf = (time) => new Date(time).toLocaleDateString("en-CA");
function playTime() {
  let t = null;
  try { t = JSON.parse(localStorage.getItem("playTime")); } catch { /* damaged: start again */ }
  return { days: { ...t?.days }, total: Number(t?.total) || 0 };
}
/** Adds a session, each part to the day it was played on. */
function addPlayTime(from, to) {
  const t = playTime();
  while (from < to) {
    const end = Math.min(new Date(from).setHours(24, 0, 0, 0), to);
    t.days[dayOf(from)] = (t.days[dayOf(from)] || 0) + end - from;
    t.total += end - from;
    from = end;
  }
  for (const d of Object.keys(t.days).sort().slice(0, -30)) delete t.days[d];
  localStorage.setItem("playTime", JSON.stringify(t));
}
const duration = (ms) => {
  const m = Math.floor(ms / 60000);
  return m < 60 ? `${m}m` : `${Math.floor(m / 60)}h ${m % 60}m`;
};
let startedAt = 0;

/* ---- what the player reads: one plain sentence, the raw error under Details ---- */
/** Common failures in words, each with what the button next to it does. The first match wins. */
const FAILURES = [
  [/still running/i, "The game is still running. Close it first."],
  [/sign-in has expired|Sign in first|Invalid session/i, "Sign in again to play.", "signin"],
  [/Sign-in was cancelled/i, "Sign-in was cancelled.", "signin"],
  [/Sign-in needs port/i, "Another program blocks the sign-in. Restart the PC, then try again.", "signin"],
  [/Sign-in timed out/i, "Sign-in took too long. Try again.", "signin"],
  [/Still working on the files/i, "Still working. Wait a moment."],
  [/disk is full|no space left|StorageFull|QuotaExceeded|os error (28|39|112)\b/i, "Your disk is full. Free some space, then try again.", "retry"],
  [/arrived damaged|checksum|hash mismatch|sha-?1 /i, "A download arrived damaged. Try again.", "retry"],
  [/isn't signed by us|signature/i, "The mod list failed its safety check. Try again later.", "retry"],
  [/Java didn't start|java(\.exe)?: (No such file|not found)|os error 193\b/i, "Java didn't start. Repair the files, then play.", "repair"],
  [/Java arguments/i, "A Java argument is wrong. Check Settings.", "settings"],
  [/in use or protected|permission denied|access is denied|os error (5|13|32)\b/i, "A file is locked. Close the game or other launchers, then try again.", "retry"],
  [/timed? ?out|timeout/i, "The connection timed out. Try again.", "retry"],
  [/busy or down|\((408|429|5\d\d)\)|HTTP 5\d\d/i, "The server is busy. Try again in a few minutes.", "retry"],
  [/doesn't have this file|\((404|410)\)/i, "A file is missing on the server. Try again later.", "retry"],
  [/Can't reach|internet|dns|resolve|lookup|No such host|connection (refused|reset|closed)|network|os error 1100[14]\b/i, "No internet. Check your connection.", "retry"],
  [/Nothing (published|to install) yet/i, "Nothing to install yet. The first release is on its way."],
  [/too old for the current mods/i, "This launcher is too old. Get the newest one."],
];
/** {text, act}: the sentence for the player and the action that fits, from a raw error. */
function friendly(error) {
  const said = String(error ?? "");
  for (const [re, text, act] of FAILURES) if (re.test(said)) return { text, act: act || null };
  // Already one plain sentence (the core crate writes most so): keep it. Else say less, Details has it.
  const short = said.length <= 90 && !/[\\/]{2}|[A-Z]:\\|\n|\{|os error/.test(said);
  return { text: short ? said : "Something went wrong.", act: "retry" };
}
const ACTS = { retry: "Try again", repair: "Repair", settings: "Settings", signin: "Sign in", log: "Game log" };
let retry = null; // what "Try again" does: the last thing that failed
/** A message under the panel. `opts.act`/`opts.raw` add the action and the Details toggle. */
function show(text, tone = "", opts = {}) {
  const el = $("result");
  el.textContent = text;
  el.className = tone;
  const act = opts.act && ACTS[opts.act] ? opts.act : null;
  $("note-act").hidden = !act;
  if (act) { $("note-act").textContent = ACTS[act]; $("note-act").dataset.act = act; }
  const raw = opts.raw && opts.raw !== text ? opts.raw : "";
  $("note-more").hidden = !raw;
  $("details").textContent = raw;
  $("note-do").hidden = !act && !raw;
}
/** An error in the panel, in words, with a way on. `again` is what Try again repeats. */
function oops(error, again = null) {
  const said = String(error);
  const { text, act } = friendly(said);
  retry = again;
  show(text, "bad", { act: act === "retry" && !again ? null : act, raw: said });
}
/** An error where the player looks: in Settings while it is open, else in the panel. */
function fail(error) {
  if (!$("settings-dialog").open) return oops(error);
  $("repair-result").textContent = friendly(error).text;
  $("repair-result").title = String(error);
  $("repair-result").classList.add("bad");
}
$("note-more").addEventListener("click", () => { $("details-copy").textContent = "Copy"; openDialog($("details-dialog")); });
$("details-copy").addEventListener("click", () => {
  navigator.clipboard.writeText($("details").textContent).then(() => { $("details-copy").textContent = "Copied"; }, () => {});
});
$("note-act").addEventListener("click", () => {
  const act = $("note-act").dataset.act;
  if (act === "retry" && retry) retry();
  else if (act === "repair") { openDialog($("settings-dialog"), $("play")); $("repair").click(); }
  else if (act === "settings") $("settings").click();
  else if (act === "signin") { show(""); if (state && !state.account) signIn(); }
  else if (act === "log") invoke("open_log").catch(oops);
});

function progress(done, total) {
  const bar = $("progress");
  if (!bar.children.length) for (let i = 0; i < 10; i++) bar.append(document.createElement("i"));
  const f = total ? (10 * done) / total : 0.5;
  [...bar.children].forEach((b, i) => { b.className = i < Math.floor(f) ? "on" : i < f || (i === Math.floor(f) && !total) ? "part" : ""; });
  if (total) bar.setAttribute("aria-valuenow", String(Math.round((100 * done) / total)));
  else bar.removeAttribute("aria-valuenow");
}

/* ---- download speed and time left, from the bytes the launcher received and the step's done/total ---- */
let samples = [], sampleStep = "", rateShown = 0;
function resetRate() { samples = []; sampleStep = ""; $("rate").hidden = true; $("rate").textContent = ""; }
const mbps = (b) => (b >= 1e6 ? `${(b / 1e6).toFixed(1)} MB/s` : `${Math.max(1, Math.round(b / 1e3))} KB/s`);
const left = (s) => (s < 60 ? `${Math.max(5, Math.ceil(s / 5) * 5)} s left` : `${Math.ceil(s / 60)} min left`);
function rate({ step, done, total, bytes }) {
  const now = performance.now();
  if (step !== sampleStep) { samples = []; sampleStep = step; }
  samples.push({ now, bytes: Number(bytes) || 0, frac: total ? done / total : 0 });
  while (samples.length > 2 && now - samples[0].now > 5000) samples.shift();
  if (now - rateShown < 500) return;
  rateShown = now;
  const first = samples[0], dt = (now - first.now) / 1000;
  if (dt < 1.5 || !/^Downloading/.test(step)) return void ($("rate").hidden = true);
  const speed = (samples.at(-1).bytes - first.bytes) / dt;
  const pace = (samples.at(-1).frac - first.frac) / dt;
  const parts = [];
  if (speed > 0) parts.push(mbps(speed));
  if (pace > 0 && total) parts.push(left((1 - samples.at(-1).frac) / pace));
  $("rate").textContent = parts.join(" · ");
  $("rate").hidden = !parts.length;
}

/** What the player may press now; a refresh in the middle of an install must not unlock it. */
function lock() {
  $("play").disabled = !!busy || !state?.ownAvailable
    || (!running && !state.account && state.microsoft.status !== "ready" && !state.devBuild);
  $("play").setAttribute("aria-busy", String(!!busy));
  $("repair").disabled = !!busy || running;
  $("sign-out").disabled = !!busy || running;
  $("note-act").disabled = !!busy;
  $("play-label").textContent = playLabel();
  $("play-key").hidden = !(state?.account && !state.installed && !running && !busy);
}
/** Sign in, Install, Play, in that order; what it is doing while it works. */
function playLabel() {
  if (busy === "play") return state?.installed ? "Starting…" : "Installing…";
  if (!state) return "Play";
  return running ? "Stop" : !state.account ? "Sign in to play" : state.installed ? "Play" : "Install";
}
let asked = 0;
async function refresh() {
  const mine = ++asked;
  let now = await invoke("overview");
  // The client is the only way to play now that Microsoft sign-in is approved.
  if (now.ownAvailable && now.settings.target !== "own") {
    await invoke("set_target", { target: "own" }).catch(fail);
    now = await invoke("overview");
  }
  if (mine !== asked) return; // a newer answer is here or on its way
  // The page was reloaded while the game ran. Only the first answer: later ones may be older than its end.
  if (!state && now.running && !exits) running = true;
  state = now;
  $("version").textContent = `v${state.version}`;
  showMemory(state.settings.memoryMb || 4096);
  showOptions();
  $("dev").hidden = !state.devBuild;
  $("play-key").textContent = "First run";
  $("play").classList.toggle("stop", running);
  lock();
  const approved = state.microsoft.status === "ready";
  document.querySelector(".hub").classList.toggle("on", !!state.account);
  $("account-name").textContent = state.account ? state.account.name : "Not signed in";
  $("account-sub").textContent = state.account
    ? state.account.kind === "offline" ? "Offline account" : "Microsoft account"
    : approved ? "Sign in with Microsoft" : "Sign-in soon";
  $("time").hidden = !state.account;
  $("sign-out").hidden = !state.account;
  const t = playTime();
  $("today").textContent = duration(t.days[dayOf(Date.now())] || 0);
  $("time").title = `${duration(t.total)} in all`;
  await updateHead();
}

/** Switches a mod and what goes with it: Iris brings Sodium, without Sodium there is no Iris. */
function choose(f, on) {
  if (f.enabled !== on) {
    f.enabled = on;
    invoke("set_choice", { id: f.id, enabled: on }).catch((e) => { $("content-hint").textContent = String(e); });
  }
  for (const o of content) {
    const goes = on ? f.needs?.includes(o.id) : o.needs?.includes(f.id);
    if (goes && o.optional && o.enabled !== on) choose(o, on);
  }
  const box = [...document.querySelectorAll("#files .switch")].find((b) => b.dataset.id === f.id);
  if (box) box.checked = on;
}

let content = null; // the published files, once they could be read
const countMods = () => { $("mods-count").textContent = content ? `${content.filter((f) => !f.optional || f.enabled).length} on` : ""; };
function fileRow(f) {
  const li = document.createElement("li");
  const name = document.createElement("span");
  name.className = "name";
  const title = document.createElement("b");
  title.textContent = prettyName(f.id);
  const ver = document.createElement("span");
  ver.textContent = f.version;
  name.append(title, ver);
  name.title = `${f.id} · ${f.license}`;
  let right;
  if (f.optional) {
    right = document.createElement("input");
    right.type = "checkbox";
    right.className = "switch";
    right.checked = f.enabled;
    right.setAttribute("aria-label", prettyName(f.id));
    right.dataset.id = f.id;
    right.addEventListener("change", () => { choose(f, right.checked); countMods(); });
  } else {
    right = document.createElement("span");
    right.className = "kind";
    right.textContent = kindLabel[f.kind] || f.kind;
  }
  li.append(name, right);
  return li;
}

let loading = false;
let offline = false; // the last mod list came from the saved copy
/** Says what still works without a connection; gone again once there is one. Never over another message. */
function offlineNote() {
  const said = $("result").textContent;
  if (said && !/^Offline\b/.test(said)) return;
  if (!offline) { if (said) show(""); return; }
  if (state?.installed) return show(state.account ? "Offline: your installed version is ready." : "Offline. Connect to sign in.");
  show("Offline. Connect to install.", "", { act: "retry" });
  retry = () => { show(""); content = null; loadContent(); };
}
/** `again` after an update: the list may have changed since the launcher opened. */
async function loadContent(again = false) {
  if ((content && !again) || loading) return;
  loading = true;
  const list = $("files");
  try {
    const m = await invoke("load_manifest");
    $("content-hint").textContent = m.offline ? `Offline · Minecraft ${m.minecraft}` : `Minecraft ${m.minecraft}`;
    offline = !!m.offline;
    if (!busy && !running) offlineNote();
    if (content && JSON.stringify(content) === JSON.stringify(m.files)) return;
    content = m.files;
    countMods();
    list.replaceChildren();
    for (const kind of ["mod", "module", "dependency", "performance"]) {
      const files = m.files.filter((f) => f.kind === kind);
      if (!files.length) continue;
      const head = document.createElement("li");
      head.className = "group";
      head.textContent = groupLabel[kind];
      list.append(head, ...files.map(fileRow));
    }
  } catch (e) {
    if (content) return; // the list shown is still right
    $("content-hint").textContent = "";
    const empty = document.createElement("li");
    empty.className = "empty";
    const t = document.createElement("b");
    const why = document.createElement("span");
    const said = String(e);
    if (/^Nothing (published|to install) yet|HTTP 404$/.test(said)) {
      t.textContent = "Nothing published yet";
      why.textContent = "The first release is on its way.";
    } else {
      t.textContent = "Couldn't load the mods";
      why.textContent = friendly(said).text;
    }
    empty.title = said;
    empty.append(t, why);
    list.replaceChildren(empty);
  } finally {
    loading = false;
  }
}

/* ---- actions ---- */
async function signIn() {
  // Clicked again, mostly because the tab was closed: this opens the same page once more, and the first call answers.
  if (signingIn) return void invoke("sign_in_microsoft").catch(() => {});
  if (state.microsoft.status !== "ready") {
    $("offline-dialog").returnValue = ""; // Escape keeps the answer of the last time
    openDialog($("offline-dialog"));
    return;
  }
  signingIn = true;
  let said = "";
  show("Continue in your browser…");
  try {
    await invoke("sign_in_microsoft");
  } catch (e) {
    said = String(e);
  }
  signingIn = false;
  // The kept account may have come back and started something meanwhile.
  if (!busy && !running) said ? oops(said, signIn) : show("");
  await refresh();
}

function showMemory(mb) {
  const gb = Math.round(mb / 1024);
  $("memory").value = gb;
  $("memory-value").textContent = `${gb} GB`;
  $("memory").style.setProperty("--fill", `${((gb - 2) / 14) * 100}%`);
}
$("memory").addEventListener("input", () => showMemory($("memory").value * 1024));
$("memory").addEventListener("change", async () => {
  const mb = await invoke("set_memory", { mb: $("memory").value * 1024 }).catch(fail);
  if (mb) showMemory(mb);
});
$("settings").addEventListener("click", () => {
  if (!busy) { $("repair-result").textContent = $("repair-result").title = ""; $("repair-result").classList.remove("bad"); }
  $("jvm").classList.remove("bad");
  $("jvm-state").textContent = "";
  if (state) showOptions();
  openDialog($("settings-dialog"));
});

/* ---- the rest of Settings ---- */
const onPlayHint = {
  stay: "The launcher stays open and counts your play time.",
  minimize: "Comes back when the game closes.",
  close: "Saves memory; no play time or crash help.",
};
function showOptions() {
  const s = state.settings;
  for (const [id, value] of [["window", s.window || "auto"], ["on-play", s.onPlay || "stay"]]) {
    for (const b of $(id).children) b.setAttribute("aria-pressed", String(b.dataset.value === value));
  }
  $("on-play-hint").textContent = onPlayHint[s.onPlay || "stay"];
  if (document.activeElement !== $("jvm")) $("jvm").value = s.jvmArgs || "";
  $("motion").checked = localStorage.getItem("motion") !== "off";
}
function segmented(id, command, key) {
  $(id).addEventListener("click", async (e) => {
    const b = e.target.closest("button[data-value]");
    if (!b) return;
    try {
      await invoke(command, { [key]: b.dataset.value });
      state.settings[key] = b.dataset.value;
      showOptions();
    } catch (err) {
      fail(err);
      await refresh(); // used until the launcher closes, though not saved
    }
  });
}
segmented("window", "set_window", "window");
segmented("on-play", "set_on_play", "onPlay");
$("motion").addEventListener("change", () => {
  localStorage.setItem("motion", $("motion").checked ? "on" : "off");
});
async function saveJvm() {
  const field = $("jvm"), note = $("jvm-state");
  try {
    const tidy = await invoke("set_jvm_args", { text: field.value });
    state.settings.jvmArgs = tidy;
    field.value = tidy;
    field.classList.remove("bad");
    note.className = "muted small-text";
    note.textContent = tidy ? "Saved" : "";
  } catch (err) {
    field.classList.add("bad");
    note.className = "small-text bad";
    note.textContent = String(err);
  }
}
$("jvm").addEventListener("change", saveJvm);
$("jvm").addEventListener("keydown", (e) => { if (e.key === "Enter") { e.preventDefault(); saveJvm(); } });
const skipped = (report) => `Skipped (file in the way): ${report.conflicts.join(", ")}`;
$("repair").addEventListener("click", async () => {
  if (busy || running) return;
  const out = $("repair-result");
  busy = "repair";
  lock();
  out.classList.remove("bad");
  out.title = "";
  out.textContent = "Checking every file…";
  try {
    const r = await invoke("install");
    const fixed = r.downloaded.length && `Fixed ${r.downloaded.length} file${r.downloaded.length > 1 ? "s" : ""}.`;
    out.textContent = r.conflicts.length ? `${fixed || "Every file checked."} ${skipped(r)}`
      : fixed ? `${fixed} All good now.` : "Every file checked. All good.";
  } catch (err) {
    out.textContent = friendly(err).text;
    out.title = String(err);
    out.classList.add("bad");
  } finally {
    busy = "";
    await refresh();
    loadContent(true);
  }
});
$("folder").addEventListener("click", () => invoke("open_folder").catch(fail));
$("mods").addEventListener("click", () => { openDialog($("mods-dialog")); loadContent(); });
$("sign-out").addEventListener("click", async () => {
  if (busy || running) return;
  await invoke("sign_out").catch((e) => oops(e));
  show("");
  await refresh();
  $("play").focus(); // the button that was pressed is gone
});

/* Dialogs close with Esc (the browser does that) and give focus back to what opened them. */
function openDialog(d, from = document.activeElement) {
  if (d.open) return;
  d.opener = from;
  d.showModal();
}
for (const d of document.querySelectorAll("dialog")) {
  d.addEventListener("close", () => {
    const back = d.opener && d.opener.isConnected && !d.opener.hidden ? d.opener : $("play");
    d.opener = null;
    back.focus();
  });
}

$("play").addEventListener("click", play);
async function play() {
  if (!state || busy) return;
  if (running) {
    stopping = true;
    await invoke("stop_game").catch((e) => { stopping = false; oops(e); });
    return;
  }
  if (!state.account) return signIn();
  const first = !state.installed;
  const before = exits;
  busy = "play";
  lock();
  progress(0, 0);
  resetRate();
  $("progress").hidden = false;
  show(first ? "Installing…" : "Getting ready…");
  try {
    if (first) {
      const r = await invoke("install");
      const lines = ["Installed. Press Play."];
      if (r.conflicts.length) lines.push(skipped(r));
      show(lines.join("\n"), "good");
    } else {
      const { notUpdated, offline: away } = await invoke("play");
      if (exits === before) { // else it is gone already, and game-exit said why
        running = true;
        startedAt = Date.now();
        offline = !!away;
        if (notUpdated) show(`Playing without the update. ${friendly(notUpdated).text}`, "", { raw: notUpdated });
        else show(offline ? "Offline: playing your installed version" : "Playing", "good");
      }
    }
  } catch (e) {
    oops(e, play);
  } finally {
    busy = "";
    $("progress").hidden = true;
    resetRate();
    await refresh();
    loadContent(true);
  }
}

$("offline-cancel").addEventListener("click", () => $("offline-dialog").close());
$("offline-dialog").addEventListener("close", async () => {
  if ($("offline-dialog").returnValue !== "ok") return;
  try {
    await invoke("sign_in_offline", { name: $("offline-name").value });
  } catch (e) {
    oops(e);
  }
  await refresh();
});

listen("install-progress", ({ payload }) => {
  if (!busy) return; // events and answers travel apart: this one came after the end
  if (busy === "repair") {
    if (payload.step && payload.step !== "Done") $("repair-result").textContent = payload.total ? `${payload.step} ${payload.done}/${payload.total}` : `${payload.step}…`;
    return;
  }
  progress(payload.done, payload.total);
  rate(payload);
  // Only a new step is announced; counting files would talk all the time.
  if (payload.step && payload.step !== "Done" && $("result").textContent !== payload.step) show(payload.step);
});

listen("game-exit", async ({ payload }) => {
  exits++;
  running = false;
  if (startedAt) addPlayTime(startedAt, Date.now());
  startedAt = 0;
  const d = stopping ? null : payload.diagnosis;
  stopping = false;
  if (d) {
    // The diagnosis is the sentence; what to blame and the report are the details.
    const raw = [d.suspects.length && `Suspects: ${d.suspects.slice(0, 4).join(", ")}`, d.report && `Crash report: ${d.report}`, payload.code != null && `Exit code ${payload.code}`]
      .filter(Boolean).join("\n");
    retry = null;
    const text = d.summary.replace(/^Crashed( \(exit code -?\d+\))?\./, "The game crashed.");
    show(text, "bad", { act: /memory|Settings/i.test(d.summary) ? "settings" : "log", raw });
  } else {
    show("");
  }
  await refresh();
});

listen("account-changed", async () => {
  await refresh();
  if (offline) loadContent(true); // signed in, so there is a connection again
});

/* A reload would forget the running game and its play time, and half an install. */
addEventListener("keydown", (e) => {
  if (e.key === "F5" || ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "r")) e.preventDefault();
});
addEventListener("contextmenu", (e) => {
  if (!state?.devBuild && !e.target.closest(".well")) e.preventDefault();
});

lock();
fit();
let resizeTimer;
addEventListener("resize", () => { clearTimeout(resizeTimer); resizeTimer = setTimeout(() => { fit(); showMaximized(); }, 60); });
texture("--tex", 1);
texture("--tex2", 0.45);
world();
icons();
drawFace(null);
refresh().catch(fail).then(loadContent);
