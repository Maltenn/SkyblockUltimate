// Launcher UI. All logic is in Rust (launcher/core); this only shows state and calls commands.
const { invoke } = window.__TAURI__.core;
const { listen } = window.__TAURI__.event;

const $ = (id) => document.getElementById(id);
let state = null;

const kindLabel = { mod: "Skyblock Ultimate", dependency: "Required", module: "Client module", performance: "Performance" };

function setResult(text, tone = "") {
  const el = $("result");
  el.textContent = text;
  el.className = tone;
}

async function refresh() {
  state = await invoke("overview");
  $("version").textContent = state.version;
  $("dev").hidden = !state.devBuild;
  for (const el of document.querySelectorAll("[data-path]")) {
    const found = state.detected[el.dataset.path];
    el.textContent = found || "Not found on this PC";
    el.closest(".target").disabled = !found;
  }
  for (const el of document.querySelectorAll(".target")) {
    el.setAttribute("aria-checked", String(el.dataset.target === state.settings.target));
  }
  const approved = state.microsoft.status === "ready";
  $("mode-hint").textContent = approved
    ? "Sign in to play straight from here, or install into another launcher."
    : "Until Microsoft approves our sign-in, Skyblock Ultimate installs into the launcher you already use. That launcher signs you in.";
  $("account-name").textContent = state.account ? `${state.account.name}${state.account.kind === "offline" ? " (offline)" : ""}` : "Not signed in";
  $("sign-in").textContent = state.account ? "Sign out" : approved ? "Sign in with Microsoft" : state.devBuild ? "Offline test account" : "Sign-in coming soon";
  $("sign-in").disabled = !state.account && !approved && !state.devBuild;
}

async function loadContent() {
  try {
    const m = await invoke("load_manifest");
    $("content-hint").textContent = `Minecraft ${m.minecraft}, Fabric Loader ${m.fabricLoader} · ${m.channel} channel`;
    const list = $("files");
    list.replaceChildren();
    for (const f of m.files) {
      const li = document.createElement("li");
      const left = document.createElement("div");
      left.innerHTML = `<div></div><div class="meta"></div>`;
      left.children[0].textContent = `${f.id} ${f.version}`;
      left.children[1].textContent = f.license;
      const right = document.createElement("div");
      if (f.optional) {
        const box = document.createElement("input");
        box.type = "checkbox";
        box.checked = f.enabled;
        box.setAttribute("aria-label", `Install ${f.id}`);
        box.addEventListener("change", () => invoke("set_choice", { id: f.id, enabled: box.checked }));
        right.append(box);
      }
      const tag = document.createElement("span");
      tag.className = `tag ${f.kind}`;
      tag.textContent = kindLabel[f.kind] || f.kind;
      right.prepend(tag);
      right.style.display = "flex";
      right.style.gap = "8px";
      li.append(left, right);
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

$("install").addEventListener("click", async () => {
  const button = $("install");
  button.disabled = true;
  $("progress").hidden = false;
  setResult("");
  try {
    const r = await invoke("install");
    const lines = [r.nextStep];
    if (r.downloaded.length) lines.push(`Installed: ${r.downloaded.join(", ")}`);
    if (r.removed.length) lines.push(`Removed old: ${r.removed.join(", ")}`);
    if (r.conflicts.length) lines.push(`Left alone (a different file with the same name was already there): ${r.conflicts.join(", ")}`);
    const signIn = r.skipped.filter((s) => s.reason === "needs-sign-in").map((s) => s.id);
    if (signIn.length) lines.push(`Needs sign-in: ${signIn.join(", ")}`);
    setResult(lines.join("\n"), "good");
  } catch (e) {
    setResult(String(e), "bad");
  } finally {
    button.disabled = false;
    $("progress").hidden = true;
  }
});

$("sign-in").addEventListener("click", async () => {
  try {
    if (state.account) {
      await invoke("sign_out");
    } else if (state.microsoft.status === "ready") {
      setResult("Finish signing in in your browser…");
      await invoke("sign_in_microsoft");
      setResult("");
    } else if (state.devBuild) {
      $("offline-dialog").showModal();
      return;
    }
  } catch (e) {
    setResult(String(e), "bad");
  }
  await refresh();
});

$("offline-dialog").addEventListener("close", async () => {
  if ($("offline-dialog").returnValue !== "ok") return;
  try {
    await invoke("sign_in_offline", { name: $("offline-name").value });
  } catch (e) {
    setResult(String(e), "bad");
  }
  await refresh();
});

listen("install-progress", ({ payload }) => {
  $("progress-text").textContent = payload.total ? `${payload.step} ${payload.done}/${payload.total}` : payload.step;
  $("fill").style.width = payload.total ? `${(100 * payload.done) / payload.total}%` : "8%";
});

refresh().then(loadContent);
