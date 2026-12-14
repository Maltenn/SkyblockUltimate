// Launcher UI. All logic is in Rust (launcher/core); this only shows state and calls commands.
const { invoke } = window.__TAURI__.core;
const { listen } = window.__TAURI__.event;

const $ = (id) => document.getElementById(id);
let state = null;
let running = false;

const kindLabel = { mod: "Core", dependency: "Required", module: "Client", performance: "Performance" };

function show(text, tone = "") {
  const el = $("result");
  el.textContent = text;
  el.className = tone;
}

async function refresh() {
  state = await invoke("overview");
  $("version").textContent = `v${state.version}`;
  $("dev").hidden = !state.devBuild;
  for (const el of document.querySelectorAll("[data-path]")) {
    const found = state.detected[el.dataset.path];
    el.textContent = found || "Not found";
    el.title = found || "";
    el.closest(".target").disabled = !found;
  }
  const own = document.querySelector('[data-target="own"]');
  own.disabled = !state.ownAvailable;
  $("own-path").textContent = state.ownAvailable ? "Built in" : "Soon";
  for (const el of document.querySelectorAll(".target")) {
    el.setAttribute("aria-checked", String(el.dataset.target === state.settings.target));
  }
  const playing = state.settings.target === "own";
  $("install").textContent = running ? "Stop" : playing ? "Play" : "Install";
  $("log").hidden = !playing;
  const approved = state.microsoft.status === "ready";
  $("mode-hint").textContent = approved ? "" : "Your launcher signs you in";
  const chip = $("account");
  chip.classList.toggle("on", !!state.account);
  $("account-name").textContent = state.account
    ? state.account.name + (state.account.kind === "offline" ? " (offline)" : "")
    : approved ? "Sign in" : state.devBuild ? "Offline account" : "Sign-in soon";
  chip.disabled = !state.account && !approved && !state.devBuild;
}

async function loadContent() {
  try {
    const m = await invoke("load_manifest");
    $("content-hint").textContent = `Minecraft ${m.minecraft}`;
    const list = $("files");
    list.replaceChildren();
    for (const f of m.files) {
      const li = document.createElement("li");
      const name = document.createElement("span");
      name.textContent = f.id;
      const ver = document.createElement("span");
      ver.className = "ver";
      ver.textContent = f.version;
      name.append(ver);
      name.title = f.license;
      let right;
      if (f.optional) {
        right = document.createElement("input");
        right.type = "checkbox";
        right.className = "switch";
        right.checked = f.enabled;
        right.setAttribute("aria-label", f.id);
        right.addEventListener("change", () => invoke("set_choice", { id: f.id, enabled: right.checked }));
      } else {
        right = document.createElement("span");
        right.className = "kind";
        right.textContent = kindLabel[f.kind] || f.kind;
      }
      li.append(name, right);
      list.append(li);
    }
  } catch (e) {
    $("content-hint").textContent = String(e);
  }
}

for (const el of document.querySelectorAll(".target")) {
  el.addEventListener("click", async () => {
    await invoke("set_target", { target: el.dataset.target });
    await refresh();
  });
}

$("log").addEventListener("click", () => invoke("open_log").catch((e) => show(String(e), "bad")));

$("install").addEventListener("click", async () => {
  if (running) {
    await invoke("stop_game").catch((e) => show(String(e), "bad"));
    return;
  }
  const button = $("install");
  button.disabled = true;
  $("progress").hidden = false;
  show("Installing…");
  try {
    if (state.settings.target === "own") {
      await invoke("play");
      running = true;
      show("Playing", "good");
      await refresh();
      return;
    }
    const r = await invoke("install");
    const lines = [r.nextStep];
    if (r.downloaded.length) lines.push(`Updated ${r.downloaded.length}`);
    if (r.conflicts.length) lines.push(`Skipped (file in the way): ${r.conflicts.join(", ")}`);
    const signIn = r.skipped.filter((s) => s.reason === "needs-sign-in").map((s) => s.id);
    if (signIn.length) lines.push(`Sign in for: ${signIn.join(", ")}`);
    const plus = r.skipped.filter((s) => s.reason === "needs-supporter").map((s) => s.id);
    if (plus.length) lines.push(`Ultimate+: ${plus.join(", ")}`);
    show(lines.join("\n"), "good");
  } catch (e) {
    show(String(e), "bad");
  } finally {
    button.disabled = false;
    $("progress").hidden = true;
  }
});

$("account").addEventListener("click", async () => {
  try {
    if (state.account) {
      await invoke("sign_out");
    } else if (state.microsoft.status === "ready") {
      show("Continue in your browser…");
      await invoke("sign_in_microsoft");
      show("Ready");
    } else if (state.devBuild) {
      $("offline-dialog").showModal();
      return;
    }
  } catch (e) {
    show(String(e), "bad");
  }
  await refresh();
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
  $("fill").style.width = payload.total ? `${(100 * payload.done) / payload.total}%` : "6%";
  if (payload.step && payload.step !== "Done") $("result").textContent = payload.step;
});

listen("game-exit", async ({ payload }) => {
  running = false;
  const d = payload.diagnosis;
  if (d) {
    const more = d.suspects.length > 1 ? `\nAlso: ${d.suspects.slice(1, 4).join(", ")}` : "";
    show(d.summary + more, "bad");
  } else {
    show("Ready");
  }
  await refresh();
});

listen("account-changed", () => refresh());

refresh().then(loadContent);
