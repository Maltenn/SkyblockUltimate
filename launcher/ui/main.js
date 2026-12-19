// Launcher UI. All logic is in Rust (launcher/core); this only shows state and calls commands.
// The look follows the mod's blocky Overhaul kit (docs/design/overhaul/mocks/r8-kit.js).
const { invoke } = window.__TAURI__.core;
const { listen } = window.__TAURI__.event;

const $ = (id) => document.getElementById(id);
let state = null;
let running = false;
let skinFor = null;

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
/* The backdrop: a small pixel island scene at dusk, blurred by CSS. */
function world() {
  const c = $("world"); c.width = 332; c.height = 192;
  const g = c.getContext("2d"), R = (x, y, w, h, f) => { g.fillStyle = f; g.fillRect(x, y, w, h); };
  ["#3b5aa8", "#4a68b4", "#6380c4", "#8a9bd0", "#c3a9cf", "#f0b8a8"].forEach((f, i) => R(0, i * 16, 332, 192, f));
  R(250, 52, 18, 18, "#fff1d6");
  for (let x = 0; x < 332; x += 6) R(x, 92 + Math.round(Math.sin(x / 23) * 4), 6, 100, "#41608a");
  R(0, 104, 332, 88, "#3f7a3c");
  for (let y = 112; y < 192; y += 6) R(0, y, 332, 3, y % 12 ? "#5a9a3e" : "#c8a64a");
  R(200, 64, 56, 44, "#b0443a"); R(196, 56, 64, 10, "#6e2a2a"); R(220, 86, 14, 22, "#5a2620");
  R(276, 74, 30, 34, "#8a6a4a"); R(272, 68, 38, 8, "#4a3a5a");
  for (const [x, y] of [[40, 60], [70, 70], [150, 66], [320, 72]]) {
    R(x + 6, y + 20, 4, 24, "#4a3424"); R(x - 4, y, 24, 24, "#2f6a32"); R(x, y - 6, 16, 8, "#3c8040");
  }
}
const ICONS = {
  play: ["##.......", "####.....", "######...", "########.", "########+", "######++.", "####++...", "##++....."],
  options: ["..##.....", "##++#####", "..##.....", ".........", ".....##..", "#####++##", ".....##.."],
  right: ["#..", "##.", ".##", "##.", "#.."],
  log: ["#########", "#.......#", "#.#####.#", "#.......#", "#.####..#", "#.......#", "#.###...#", "#.......#", "#########"],
  folder: ["####.....", "#++######", "#+......#", "#+......#", "#+......#", "#+......#", "#########"],
  code: ["..#...#..", ".#.....#.", "#...#...#", "#..#....#", ".#.#...#.", "..#...#.."],
  clock: ["..#####..", ".#..#..#.", "#...#...#", "#...#...#", "#...###.#", "#.......#", "#.......#", ".#.....#.", "..#####.."],
  cube: ["....##....", "..######..", "##########", "++######::", "++++##::::", "+++++:::::", "+++++:::::", "+++++:::::", "..+++:::..", "....+:...."],
  exit: ["#####....", "#......#.", "#......##", "#..######", "#..######", "#......##", "#......#.", "#####...."],
  close: ["#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#.....#"],
};
const rgba = (hex, a) => hex + Math.round(a * 255).toString(16).padStart(2, "0");
function icons() {
  for (const el of document.querySelectorAll("[data-icon]")) {
    const rows = ICONS[el.dataset.icon];
    const colour = el.closest(".hero") ? "#ffffff" : el.closest(".row,.crumb") ? "#9196c8" : el.closest(".link") ? "#ff7a92" : "#c9ccf2";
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
  $("dev").hidden = !state.devBuild;
  const label = running ? "Stop" : !state.account ? "Sign in to play" : state.installed ? "Play" : "Install";
  $("play-label").textContent = label;
  $("play-key").hidden = !(state.account && !state.installed && !running);
  $("play-key").textContent = "First run";
  $("play").classList.toggle("stop", running);
  $("play").disabled = !state.ownAvailable;
  const approved = state.microsoft.status === "ready";
  const card = document.querySelector(".card");
  card.classList.toggle("on", !!state.account);
  $("account-name").textContent = state.account ? state.account.name : "Not signed in";
  $("account-sub").textContent = state.account
    ? state.account.kind === "offline" ? "Offline account" : "Microsoft account"
    : approved ? "Microsoft account" : "Sign-in soon";
  $("signed-in").hidden = !state.account;
  $("signed-out").hidden = !!state.account;
  $("sign-in").disabled = !approved && !state.devBuild;
  const t = playTime();
  $("today").textContent = duration((t.days || {})[today()] || 0);
  $("total").textContent = duration(t.total || 0);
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
  $("memory-hint").textContent = `${gb} GB`;
  $("memory").style.setProperty("--fill", `${((gb - 2) / 14) * 100}%`);
}
$("memory").addEventListener("input", () => showMemory($("memory").value * 1024));
$("memory").addEventListener("change", async () => {
  const mb = await invoke("set_memory", { mb: $("memory").value * 1024 }).catch((e) => { show(String(e), "bad"); return null; });
  if (mb) showMemory(mb);
});
$("settings").addEventListener("click", () => $("settings-dialog").showModal());
$("folder").addEventListener("click", () => invoke("open_folder").catch((e) => show(String(e), "bad")));
$("mods").addEventListener("click", () => $("mods-dialog").showModal());
$("sign-in").addEventListener("click", signIn);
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
  progress(payload.done, payload.total);
  if (payload.step && payload.step !== "Done") $("result").textContent = payload.step;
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
addEventListener("resize", () => { clearTimeout(resizeTimer); resizeTimer = setTimeout(fit, 60); });
texture("--tex", 1);
texture("--tex2", 0.45);
world();
icons();
drawFace(null);
refresh().then(loadContent);
