// Launcher UI. All logic is in Rust (launcher/core); this only shows state and calls commands.
// The look follows the mod's blocky Overhaul kit (docs/design/overhaul/mocks/r8-kit.js).
const { invoke } = window.__TAURI__.core;
const { listen } = window.__TAURI__.event;

const $ = (id) => document.getElementById(id);
let state = null;
let running = false;
let skinFor = null;
let repairing = false;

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
  const key = state.account ? state.account.name : null;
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
const today = () => new Date().toLocaleDateString("en-CA");
function playTime() {
  try { return JSON.parse(localStorage.getItem("playTime")) || {}; } catch { return {}; }
}
function addPlayTime(ms) {
  const t = playTime();
  t.days = t.days || {};
  t.days[today()] = (t.days[today()] || 0) + ms;
  for (const d of Object.keys(t.days).sort().slice(0, -30)) delete t.days[d];
  t.total = (t.total || 0) + ms;
  localStorage.setItem("playTime", JSON.stringify(t));
}
const duration = (ms) => {
  const m = Math.floor(ms / 60000);
  return m < 60 ? `${m}m` : `${Math.floor(m / 60)}h ${m % 60}m`;
};
let startedAt = 0;

/* ---- state ---- */
function show(text, tone = "") {
  const el = $("result");
  el.textContent = text;
  el.hidden = !text;
  el.className = tone;
}
function progress(done, total) {
  const bar = $("progress");
  if (!bar.children.length) for (let i = 0; i < 10; i++) bar.append(document.createElement("i"));
  const f = total ? (10 * done) / total : 0.5;
  [...bar.children].forEach((b, i) => { b.className = i < Math.floor(f) ? "on" : i < f || (i === Math.floor(f) && !total) ? "part" : ""; });
}

async function refresh() {
  state = await invoke("overview");
  // The client is the only way to play now that Microsoft sign-in is approved.
  if (state.ownAvailable && state.settings.target !== "own") {
    await invoke("set_target", { target: "own" });
    state = await invoke("overview");
  }
  $("version").textContent = `v${state.version}`;
  showMemory(state.settings.memoryMb || 4096);
  showOptions();
  $("dev").hidden = !state.devBuild;
  const label = running ? "Stop" : !state.account ? "Sign in to play" : state.installed ? "Play" : "Install";
  $("play-label").textContent = label;
  $("play-key").hidden = !(state.account && !state.installed && !running);
  $("play-key").textContent = "First run";
  $("play").classList.toggle("stop", running);
  $("play").disabled = !state.ownAvailable;
  const approved = state.microsoft.status === "ready";
  document.querySelector(".hub").classList.toggle("on", !!state.account);
  $("account-name").textContent = state.account ? state.account.name : "Not signed in";
  $("account-sub").textContent = state.account
    ? state.account.kind === "offline" ? "Offline account" : "Microsoft account"
    : approved ? "Sign in with Microsoft" : "Sign-in soon";
  $("time").hidden = !state.account;
  $("sign-out").hidden = !state.account;
  if (!state.account) $("play").disabled = !approved && !state.devBuild;
  const t = playTime();
  $("today").textContent = duration((t.days || {})[today()] || 0);
  $("time").title = `${duration(t.total || 0)} in all`;
  await updateHead();
}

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
    right.addEventListener("change", () => invoke("set_choice", { id: f.id, enabled: right.checked }));
  } else {
    right = document.createElement("span");
    right.className = "kind";
    right.textContent = kindLabel[f.kind] || f.kind;
  }
  li.append(name, right);
  return li;
}

async function loadContent() {
  const list = $("files");
  try {
    const m = await invoke("load_manifest");
    $("content-hint").textContent = `Minecraft ${m.minecraft}`;
    $("mods-count").textContent = `${m.files.filter((f) => !f.optional || f.enabled).length} on`;
    list.replaceChildren();
    for (const kind of ["mod", "module", "dependency", "performance"]) {
      const files = m.files.filter((f) => f.kind === kind);
      if (!files.length) continue;
      const head = document.createElement("li");
      head.className = "group";
      head.textContent = groupLabel[kind];
      list.append(head, ...files.map(fileRow));
    }
    for (const sw of list.querySelectorAll(".switch")) {
      sw.addEventListener("change", () => { $("mods-count").textContent = `${m.files.filter((f) => !f.optional || (f.id === sw.dataset.id ? sw.checked : f.enabled)).length} on`; m.files.find((f) => f.id === sw.dataset.id).enabled = sw.checked; });
    }
  } catch (e) {
    $("content-hint").textContent = "";
    $("mods-count").textContent = "";
    const empty = document.createElement("li");
    empty.className = "empty";
    const t = document.createElement("b");
    t.textContent = "Nothing published yet";
    const why = document.createElement("span");
    why.textContent = "The first release is on its way.";
    empty.title = String(e);
    empty.append(t, why);
    list.replaceChildren(empty);
  }
}

/* ---- actions ---- */
async function signIn() {
  try {
    if (state.microsoft.status === "ready") {
      show("Continue in your browser…");
      await invoke("sign_in_microsoft");
      show("");
    } else if (state.devBuild) {
      $("offline-dialog").showModal();
      return;
    }
  } catch (e) {
    show(String(e), "bad");
  }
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
  const mb = await invoke("set_memory", { mb: $("memory").value * 1024 }).catch((e) => { show(String(e), "bad"); return null; });
  if (mb) showMemory(mb);
});
$("settings").addEventListener("click", () => { $("repair-result").textContent = ""; $("settings-dialog").showModal(); });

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
      show(String(err), "bad");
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
$("repair").addEventListener("click", async () => {
  const button = $("repair"), out = $("repair-result");
  button.disabled = true;
  out.textContent = "Checking every file…";
  repairing = true;
  try {
    const r = await invoke("install");
    out.textContent = r.downloaded.length ? `Fixed ${r.downloaded.length} file${r.downloaded.length > 1 ? "s" : ""}. All good now.` : "Every file checked. All good.";
  } catch (err) {
    out.textContent = String(err);
  } finally {
    repairing = false;
    button.disabled = false;
    await refresh();
  }
});
$("folder").addEventListener("click", () => invoke("open_folder").catch((e) => show(String(e), "bad")));
$("mods").addEventListener("click", () => $("mods-dialog").showModal());
$("sign-out").addEventListener("click", async () => {
  await invoke("sign_out").catch((e) => show(String(e), "bad"));
  await refresh();
});

$("play").addEventListener("click", async () => {
  if (running) {
    await invoke("stop_game").catch((e) => show(String(e), "bad"));
    return;
  }
  if (!state.account) return signIn();
  const button = $("play");
  const first = !state.installed;
  button.disabled = true;
  progress(0, 0);
  $("progress").hidden = false;
  show(first ? "Installing…" : "Getting ready…");
  try {
    if (first) {
      const r = await invoke("install");
      const lines = ["Installed. Press Play."];
      if (r.conflicts.length) lines.push(`Skipped (file in the way): ${r.conflicts.join(", ")}`);
      show(lines.join("\n"), "good");
    } else {
      await invoke("play");
      running = true;
      startedAt = Date.now();
      show("Playing", "good");
    }
  } catch (e) {
    show(String(e), "bad");
  } finally {
    button.disabled = false;
    $("progress").hidden = true;
    await refresh();
  }
});

$("offline-dialog").addEventListener("close", async () => {
  if ($("offline-dialog").returnValue !== "ok") return;
  try {
    await invoke("sign_in_offline", { name: $("offline-name").value });
  } catch (e) {
    show(String(e), "bad");
  }
  await refresh();
});

listen("install-progress", ({ payload }) => {
  if (repairing) {
    if (payload.step && payload.step !== "Done") $("repair-result").textContent = payload.total ? `${payload.step} ${payload.done}/${payload.total}` : `${payload.step}…`;
    return;
  }
  progress(payload.done, payload.total);
  if (payload.step && payload.step !== "Done") show(payload.step);
});

listen("game-exit", async ({ payload }) => {
  running = false;
  if (startedAt) addPlayTime(Date.now() - startedAt);
  startedAt = 0;
  const d = payload.diagnosis;
  if (d) {
    const more = d.suspects.length > 1 ? `\nAlso: ${d.suspects.slice(1, 4).join(", ")}` : "";
    show(d.summary + more, "bad");
  } else {
    show("");
  }
  await refresh();
});

listen("account-changed", () => refresh());

fit();
let resizeTimer;
addEventListener("resize", () => { clearTimeout(resizeTimer); resizeTimer = setTimeout(() => { fit(); showMaximized(); }, 60); });
texture("--tex", 1);
texture("--tex2", 0.45);
world();
icons();
drawFace(null);
refresh().then(loadContent);
