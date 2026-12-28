// The launcher's page in a real browser, against a stand-in for the commands of launcher/app/src/main.rs
// (same names, argument names, answers and error texts). Needs Playwright, which this repository does not
// ship: without it these tests are skipped. A global install is found through PLAYWRIGHT=<node_modules>.
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { createRequire } from "node:module";
import path from "node:path";
import test, { after, before } from "node:test";
import { fileURLToPath } from "node:url";

const UI = fileURLToPath(new URL("../../../launcher/ui/", import.meta.url));
const { chromium } = (() => {
  for (const from of [import.meta.url, process.env.PLAYWRIGHT, path.join(process.execPath, "../../lib/node_modules")]) {
    try {
      if (from) return createRequire(from.startsWith("file:") ? from : path.join(from, "x.js"))("playwright");
    } catch { /* not there */ }
  }
  return {};
})();
const TYPES = { ".html": "text/html", ".js": "text/javascript", ".css": "text/css", ".json": "application/json", ".png": "image/png", ".svg": "image/svg+xml" };
const NO_ROOM = "No space left on device (os error 28)";
let browser;
before(async () => { browser = chromium && await chromium.launch({ channel: process.env.PLAYWRIGHT_CHANNEL }); });
after(() => browser?.close());

/** Runs in the page before its own scripts: window.__TAURI__ with the backend's state and rules. */
function backend(given) {
  const listeners = {};
  const b = window.backend = {
    calls: [], fail: {}, hold: {}, dev: false, running: false, installed: true, account: { name: "Marc", kind: "microsoft" },
    settings: { target: "own", channel: "stable", choices: { modules: true, enabled: {} }, officialDir: null, prismDir: null, lastSerial: 1,
      memoryMb: 4096, window: "auto", onPlay: "stay", jvmArgs: "" },
    styles: { current: null, waiting: false, saved: [] },
    files: [["skyblockultimate", "mod"], ["fabric-api", "dependency"], ["sodium", "performance"], ["iris", "performance", false]],
    report: { target: "own", gameDir: "", downloaded: [], kept: 4, removed: [], conflicts: [], skipped: [], nextStep: "Ready to play." },
    emit: (event, payload = null) => (listeners[event] || []).forEach((f) => f({ event, payload })),
    listeners, ...given,
  };
  const commands = {
    overview: () => ({ version: "0.1.0", devBuild: b.dev, detected: { official: null, prism: null }, settings: b.settings,
      microsoft: b.dev ? { status: "not-approved", reason: "" } : { status: "ready" }, ownAvailable: true, installed: b.installed, running: b.running, account: b.account }),
    load_manifest: () => ({ channel: "stable", serial: 1, minecraft: "26.4", fabricLoader: "0.20.1", offline: !!b.offline,
      files: b.files.map(([id, kind, on = true]) => ({ id, kind, version: "1.0", license: "MIT", optional: kind === "performance", enabled: b.settings.choices.enabled[id] ?? on, needs: id === "iris" ? ["sodium"] : [] })) }),
    player_skin: () => null,
    set_target: ({ target }) => { b.settings.target = target; return null; },
    set_choice: ({ id, enabled }) => { b.settings.choices.enabled[id] = enabled; return null; },
    set_memory: ({ mb }) => (b.settings.memoryMb = mb),
    set_window: ({ window }) => { b.settings.window = window; return null; },
    set_on_play: ({ onPlay }) => { b.settings.onPlay = onPlay; return null; },
    set_jvm_args: ({ text }) => {
      const bad = text.split(/\s+/).find((a) => a && a[0] !== "-");
      if (bad) throw `"${bad}" is not a JVM option (they start with -).`;
      return (b.settings.jvmArgs = text.trim().split(/\s+/).join(" "));
    },
    install: () => { b.installed = true; return b.report; },
    play: () => {
      if (b.running) throw "The game is already running.";
      if (!b.account) throw "Sign in first.";
      b.running = true;
      return { pid: 42, offline: !!b.offline, notUpdated: b.notUpdated ?? null };
    },
    stop_game: () => null, open_log: () => null, open_folder: () => null,
    styles: () => structuredClone(b.styles),
    wear_style: ({ code }) => { b.styles.current = { name: "", code }; b.styles.waiting = true; return b.running; },
    sign_in_microsoft: () => (b.account = { name: "Marc", kind: "microsoft" }),
    sign_in_offline: ({ name }) => (b.account = { name, kind: "offline" }),
    sign_out: () => { b.account = null; return null; },
  };
  b.pending = 0; // calls on their way, without the held ones
  const invoke = async (name, args = {}) => {
    b.calls.push([name, args]);
    b.pending++;
    try {
      return await answer(name, args);
    } finally {
      b.pending--;
    }
  };
  const answer = async (name, args) => {
    if (!commands[name]) throw `Command ${name} not found`;
    if (b.hold[name]) await new Promise((go) => { ((b.waiting ??= {})[name] ??= []).push(go); b.pending--; }).then(() => { b.pending++; });
    await new Promise((go) => setTimeout(go));
    if (b.fail[name]) {
      if (/^set_/.test(name) && name !== "set_jvm_args") commands[name](args); // the setting changes, the file does not
      throw b.fail[name];
    }
    return structuredClone(commands[name](args));
  };
  const win = { minimize: async () => {}, toggleMaximize: async () => {}, close: async () => {}, isMaximized: async () => false };
  window.__TAURI__ = {
    core: { invoke },
    event: { listen: async (event, f) => { (listeners[event] ??= []).push(f); return () => {}; } },
    window: { getCurrentWindow: () => win },
  };
}

/** One browser page with the launcher open; `work` gets helpers. Any error on the page fails the test. */
function ui(name, given, work, size = { width: 1040, height: 660 }) {
  test(name, { skip: !chromium && "Playwright is not installed" }, async () => {
    const context = await browser.newContext({ viewport: size, reducedMotion: "reduce", permissions: ["clipboard-read", "clipboard-write"] });
    const page = await context.newPage();
    page.setDefaultTimeout(5000);
    const errors = [];
    page.on("pageerror", (e) => errors.push(String(e)));
    await page.route("**/*", async (route) => {
      const file = path.join(UI, new URL(route.request().url()).pathname);
      try {
        await route.fulfill({ body: await readFile(file), contentType: TYPES[path.extname(file)] || "application/octet-stream" });
      } catch {
        await route.fulfill({ status: 404 });
      }
    });
    await page.addInitScript(backend, given);
    await page.goto("http://localhost/index.html");
    await page.waitForFunction(() => document.getElementById("look-name").textContent && window.backend.calls.some(([c]) => c === "load_manifest"));
    const ask = {
      page, errors,
      text: (at) => page.locator(at).innerText(),
      off: (at) => page.locator(at).isDisabled(),
      count: (command) => page.evaluate((c) => window.backend.calls.filter(([n]) => n === c).length, command),
      set: (values) => page.evaluate((v) => { Object.assign(window.backend, v); }, values),
      go: (command) => page.evaluate((c) => { window.backend.hold[c] = false; window.backend.waiting[c].splice(0).forEach((f) => f()); }, command),
      emit: (event, payload) => page.evaluate(([e, p]) => window.backend.emit(e, p), [event, payload]),
      /** Until every answer is in and drawn, also on a busy machine. */
      settle: async () => {
        await page.waitForTimeout(60);
        await page.waitForFunction(() => !window.backend.pending);
        await page.evaluate(() => new Promise((go) => requestAnimationFrame(() => requestAnimationFrame(() => setTimeout(go)))));
      },
    };
    try {
      await ask.settle();
      await work(ask);
      await ask.settle();
      assert.deepEqual(errors, []);
    } finally {
      await context.close();
    }
  });
}

const PLAY = "#play", LABEL = "#play-label", RESULT = "#result";
const LITE = JSON.parse(await readFile(path.join(UI, "style/looks.json"), "utf8")).lite;
const EVIL = '<img src=x onerror="window.hit=1">';

/* ---- the hub ---- */
ui("first run: sign in, install, play, quit", { account: null, installed: false }, async ({ page, text, emit, settle, count }) => {
  assert.equal(await text(LABEL), "Sign in to play");
  await page.click(PLAY);
  await settle();
  assert.equal(await text("#account-name"), "Marc");
  assert.equal(await text(LABEL), "Install");
  await page.click(PLAY);
  await settle();
  assert.equal(await text(RESULT), "Installed. Press Play.");
  await page.click(PLAY);
  await settle();
  assert.equal(await text(LABEL), "Stop");
  await page.evaluate(() => { window.backend.running = false; });
  await emit("game-exit", { code: 0, diagnosis: null });
  await settle();
  assert.equal(await text(LABEL), "Play");
  assert.equal(await count("play"), 1);
});

ui("nothing starts twice while files are written", { hold: { play: true, install: true } }, async ({ page, off, emit, settle, go, count }) => {
  await page.click(PLAY);
  await emit("account-changed"); // the background sign-in finished meanwhile
  await settle();
  assert.ok(await off(PLAY), "Play during a start");
  await page.click("#settings");
  assert.ok(await off("#repair"), "Repair during a start");
  await go("play");
  await settle();
  assert.ok(await off("#repair"), "Repair while the game runs");
  await page.evaluate(() => { window.backend.running = false; });
  await emit("game-exit", { code: 0, diagnosis: null });
  await settle();
  await page.click("#repair");
  await emit("account-changed");
  await settle();
  assert.ok(await off(PLAY), "Play during a repair");
  await go("install");
  await settle();
  assert.ok(!await off(PLAY) && !await off("#repair"));
  assert.equal(await count("play"), 1);
});

ui("late progress does not write over the result", { installed: false }, async ({ page, text, emit, settle }) => {
  await page.click(PLAY);
  await settle();
  await emit("install-progress", { step: "Downloading", done: 3, total: 4 });
  assert.equal(await text(RESULT), "Installed. Press Play.");
});

ui("Stop is not a crash, a crash is", {}, async ({ page, text, emit, settle }) => {
  const crash = { code: 1, diagnosis: { summary: "Crashed (exit code 1).", suspects: [], report: null } };
  const quit = async () => {
    await page.evaluate(() => { window.backend.running = false; });
    await emit("game-exit", crash);
    await settle();
  };
  await page.click(PLAY);
  await settle();
  await page.click(PLAY);
  await quit();
  assert.ok(!await page.isVisible(RESULT), await page.textContent(RESULT));
  await page.click(PLAY);
  await settle();
  await quit();
  assert.equal(await text(RESULT), "The game crashed.");
  assert.equal(await text("#note-act"), "Game log");
  assert.equal(await page.textContent("#details"), "Exit code 1");
});

ui("a game that is gone before Play answers is not running", { hold: { play: true } }, async ({ page, text, emit, go, settle }) => {
  await page.click(PLAY);
  await settle();
  await emit("game-exit", { code: 1, diagnosis: { summary: "Mods don't fit together.", suspects: ["Sodium", "Iris"], report: null } });
  await go("play");
  await settle();
  assert.equal(await text(LABEL), "Play");
  assert.equal(await text(RESULT), "Mods don't fit together.");
  assert.ok((await page.textContent("#details")).includes("Sodium, Iris"));
});

ui("an older answer does not undo a newer one", {}, async ({ page, text, emit, set, settle }) => {
  await page.evaluate(() => {
    const b = window.backend;
    b.hold.overview = true;
    b.emit("account-changed");
    b.oldAnswer = b.waiting.overview.pop();
    b.hold.overview = false;
  });
  await set({ account: null });
  await emit("account-changed");
  await settle();
  await page.evaluate(() => { window.backend.account = { name: "Old", kind: "microsoft" }; window.backend.oldAnswer(); });
  await settle();
  assert.equal(await text("#account-name"), "Not signed in");
});

ui("an update that did not arrive is told, and the game runs", { notUpdated: "sodium: Can't reach cdn.modrinth.com. Check your internet connection and try again. (dns)" }, async ({ page, text, settle }) => {
  await page.click("#play");
  await settle();
  assert.equal(await text("#play-label"), "Stop");
  assert.equal(await text("#result"), "Playing without the update. No internet. Check your connection.");
  assert.match(await page.textContent("#details"), /^sodium: Can't reach cdn\.modrinth\.com/);
});

ui("an update during Play or Repair reaches the Mods page", {}, async ({ page, text, set, settle }) => {
  assert.equal(await text("#mods-count"), "3 on");
  await set({ files: [["skyblockultimate", "mod"], ["fabric-api", "dependency"], ["sodium", "performance"], ["krypton", "performance"], ["iris", "performance", false]] });
  await page.click("#play");
  await settle();
  assert.equal(await text("#mods-count"), "4 on");
  // A server that is down afterwards does not take the list away.
  await set({ running: false, fail: { load_manifest: "Can't reach github.com." } });
  await page.evaluate(() => window.backend.emit("game-exit", { code: 0, diagnosis: null }));
  await settle();
  await page.click("#play");
  await settle();
  await page.click("#mods");
  assert.match(await text("#files"), /Krypton/);
});

ui("a second click while the browser is open asks for the same page again", { account: null, hold: { sign_in_microsoft: true } }, async ({ page, text, count, go, settle }) => {
  await page.dblclick(PLAY);
  await settle();
  assert.equal(await count("sign_in_microsoft"), 2); // main.rs opens the waiting page and gives both the same answer
  assert.equal(await text(RESULT), "Continue in your browser…");
  await go("sign_in_microsoft");
  await settle();
  assert.equal(await text(LABEL), "Play");
});

ui("a refused sign-in says why and can be tried again", { account: null, fail: { sign_in_microsoft: "Sign-in timed out." } }, async ({ page, text, settle, set }) => {
  await page.click(PLAY);
  await settle();
  assert.equal(await text(RESULT), "Sign-in took too long. Try again.");
  await set({ fail: {} });
  await page.click("#note-act");
  await settle();
  assert.equal(await text("#account-name"), "Marc");
});

ui("settings that cannot be saved still leave a working launcher", { settings: { target: null, choices: { enabled: {} }, memoryMb: 4096, window: "auto", onPlay: "stay", jvmArgs: "" }, fail: { set_target: NO_ROOM } }, async ({ text }) => {
  assert.equal(await text(LABEL), "Play");
  assert.equal(await text("#account-name"), "Marc");
  assert.equal(await text("#mods-count"), "3 on");
});

ui("a failed download is told in words", {}, async ({ page, text, set, settle }) => {
  const url = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
  for (const [error, said] of [
    [`${url}: io: failed to lookup address information`, "No internet. Check your connection."],
    ["Can't reach github.com. Check your internet connection and try again. (timed out)", "The connection timed out. Try again."],
    [`download of sodium failed: ${url}: HTTP 503`, "The server is busy. Try again in a few minutes."],
    [`${url}: checksum does not match`, "A download arrived damaged. Try again."],
    ["C:\\x\\sodium.jar: Access is denied. (os error 5)", "A file is locked. Close the game or other launchers, then try again."],
    [NO_ROOM, "Your disk is full. Free some space, then try again."],
    ["Java didn't start: program not found. Try Repair files in Settings.", "Java didn't start. Repair the files, then play."],
  ]) {
    await set({ fail: { play: error } });
    await page.click(PLAY);
    await settle();
    assert.equal(await text(RESULT), said);
    assert.equal(await text(LABEL), "Play");
    assert.equal(await page.textContent("#details"), error, "the raw error stays under Details");
  }
});

ui("Try again repeats what failed, Details shows the error and gives focus back", { fail: { play: NO_ROOM } }, async ({ page, text, set, settle, count }) => {
  await page.click(PLAY);
  await settle();
  assert.equal(await text("#note-act"), "Try again");
  await page.focus("#note-more");
  await page.keyboard.press("Enter");
  assert.ok(await page.isVisible("#details-dialog"));
  assert.equal(await text("#details"), NO_ROOM);
  await page.keyboard.press("Escape");
  assert.equal(await page.evaluate(() => document.activeElement.id), "note-more");
  await set({ fail: {} });
  await page.click("#note-act");
  await settle();
  assert.equal(await count("play"), 2);
  assert.equal(await text(LABEL), "Stop");
  assert.ok(!await page.isVisible("#note-do"));
});

ui("offline: the installed version starts and the page says so", { offline: true }, async ({ page, text, settle }) => {
  await page.click(PLAY);
  await settle();
  assert.equal(await text(RESULT), "Offline: playing your installed version");
});

ui("offline without the saved sign-in is not called ready, and it all comes back", { offline: true, account: null }, async ({ page, text, set, emit, settle }) => {
  assert.equal(await text(LABEL), "Sign in to play");
  assert.equal(await text(RESULT), "Offline. Connect to sign in.");
  assert.match(await page.textContent("#content-hint"), /^Offline/);
  await set({ offline: false, account: { name: "Marc", kind: "microsoft" } });
  await emit("account-changed");
  await settle();
  assert.equal(await page.textContent(RESULT), "");
  assert.equal(await page.textContent("#content-hint"), "Minecraft 26.4");
  assert.equal(await text(LABEL), "Play");
});

ui("a taken sign-in port is named", { account: null, fail: { sign_in_microsoft: "Sign-in needs port 28562, and another program uses it. Close that program or restart the PC, then try again." } }, async ({ page, text, settle }) => {
  await page.click(PLAY);
  await settle();
  assert.equal(await text(RESULT), "Another program blocks the sign-in. Restart the PC, then try again.");
});

ui("an install shows its speed and time left, and says what the button does", { installed: false, hold: { install: true } }, async ({ page, text, emit, settle, go }) => {
  await page.click(PLAY);
  await settle();
  assert.equal(await text(LABEL), "Installing…");
  for (let i = 0; i <= 8; i++) {
    await emit("install-progress", { step: "Downloading game", done: i * 100, total: 2000, bytes: i * 2.5e6 });
    await page.waitForTimeout(250);
  }
  assert.match(await text("#rate"), /^\d+(\.\d)? MB\/s · \d+ (s|min) left$/);
  assert.equal(await text(RESULT), "Downloading game");
  await go("install");
  await settle();
  assert.ok(!await page.isVisible("#rate"));
  assert.equal(await text(LABEL), "Play");
});

ui("a reload would lose the running game, so there is none", {}, async ({ page, text, settle }) => {
  await page.click(PLAY);
  await settle();
  await page.keyboard.press("F5");
  await page.keyboard.press("Control+r");
  await page.waitForTimeout(200);
  assert.equal(await text(LABEL), "Stop");
  const menu = (at) => page.evaluate((q) => document.querySelector(q).dispatchEvent(new MouseEvent("contextmenu", { bubbles: true, cancelable: true })), at);
  assert.equal(await menu("main"), false);
  assert.equal(await menu("#jvm"), true, "paste stays");
});

ui("a page that comes up while the game runs shows Stop", { running: true }, async ({ text, emit, set, settle }) => {
  assert.equal(await text(LABEL), "Stop");
  await set({ running: false });
  await emit("game-exit", { code: 0, diagnosis: null });
  await settle();
  assert.equal(await text(LABEL), "Play");
});

ui("Iris brings Sodium, and goes with it", {}, async ({ page, settle }) => {
  await page.click("#mods");
  const on = (id) => page.isChecked(`#files [data-id=${id}]`);
  const saved = () => page.evaluate(() => window.backend.settings.choices.enabled);
  await page.click("#files [data-id=sodium]");
  await page.click("#files [data-id=iris]");
  await settle();
  assert.deepEqual([await on("sodium"), await on("iris")], [true, true]);
  assert.deepEqual(await saved(), { sodium: true, iris: true });
  await page.click("#files [data-id=sodium]");
  await settle();
  assert.deepEqual([await on("sodium"), await on("iris")], [false, false]);
  assert.deepEqual(await saved(), { sodium: false, iris: false });
});

ui("play time goes to the day it was played", {}, async ({ page, emit, settle }) => {
  await page.evaluate(() => {
    localStorage.setItem("playTime", "5"); // damaged
    window.now = new Date(2026, 11, 22, 23, 0).getTime();
    Date.now = () => window.now;
  });
  await page.click(PLAY);
  await settle();
  await page.evaluate(() => { window.now = new Date(2026, 11, 23, 0, 10).getTime(); window.backend.running = false; });
  await emit("game-exit", { code: 0, diagnosis: null });
  await settle();
  assert.deepEqual(await page.evaluate(() => JSON.parse(localStorage.getItem("playTime"))),
    { days: { "2026-12-22": 3600000, "2026-12-23": 600000 }, total: 4200000 });
  assert.equal(await page.textContent(LABEL), "Play");
});

/* ---- mods and settings ---- */
ui("offline is not 'nothing published', and Mods tries again", { fail: { load_manifest: "https://github.com/x.json: io: failed to lookup address" } }, async ({ page, text, set, settle }) => {
  await page.click("#mods");
  await settle();
  const said = await text("#files");
  assert.ok(!said.includes("Nothing published") && said.includes("connection"), said);
  assert.ok(!said.includes("https://"), said);
  await page.keyboard.press("Escape");
  await set({ fail: {} });
  await page.click("#mods");
  await settle();
  assert.ok((await text("#files")).includes("Sodium"));
  assert.equal(await text("#mods-count"), "3 on");
});

ui("before the first release Mods says so", { fail: { load_manifest: "Nothing to install yet: the first release isn't out." } }, async ({ page, text, settle }) => {
  await page.click("#mods");
  await settle();
  assert.ok((await text("#files")).includes("Nothing published yet"));
});

ui("a mod switch that cannot be saved says so", { fail: { set_choice: NO_ROOM } }, async ({ page, text, settle }) => {
  await page.click("#mods");
  await page.click('.switch[data-id="iris"]');
  await settle();
  assert.equal(await text("#content-hint"), NO_ROOM);
  assert.equal(await page.textContent("#mods-count"), "4 on");
});

ui("an error in Settings shows in Settings", { fail: { set_window: NO_ROOM, open_folder: "No file manager", set_memory: NO_ROOM } }, async ({ page, text, settle }) => {
  await page.click("#settings");
  await page.click('#window [data-value="fullHd"]');
  await settle();
  assert.equal(await text("#repair-result"), "Your disk is full. Free some space, then try again.");
  assert.equal(await page.getAttribute("#repair-result", "title"), NO_ROOM);
  assert.equal(await page.getAttribute('#window [data-value="fullHd"]', "aria-pressed"), "true", "the backend uses it until it closes");
  await page.click("#folder");
  await settle();
  assert.equal(await text("#repair-result"), "No file manager");
});

ui("Repair names the files it had to skip", { report: { downloaded: [], conflicts: ["sodium.jar"] } }, async ({ page, text, settle }) => {
  await page.click("#settings");
  await page.click("#repair");
  await settle();
  assert.ok((await text("#repair-result")).includes("sodium.jar"));
});

ui("Java arguments: refused, then forgotten when Settings opens again", {}, async ({ page, text, settle }) => {
  await page.click("#settings");
  await page.fill("#jvm", "nonsense");
  await page.keyboard.press("Enter");
  await settle();
  assert.ok((await text("#jvm-state")).includes("not a JVM option"));
  await page.keyboard.press("Escape");
  await page.click("#settings");
  assert.equal(await page.inputValue("#jvm"), "");
  assert.equal(await page.textContent("#jvm-state"), "");
  await page.fill("#jvm", " -XX:+UseZGC  -Da=b ");
  await page.keyboard.press("Escape");
  await settle();
  assert.equal(await page.evaluate(() => window.backend.settings.jvmArgs), "-XX:+UseZGC -Da=b");
});

ui("the offline account of dev builds: Enter uses it, Cancel and Escape do not", { dev: true, account: null }, async ({ page, text, count, settle }) => {
  await page.click(PLAY);
  await page.click("#offline-dialog menu .bt:first-child");
  assert.ok(!await page.isVisible("#offline-dialog"), "Cancel with no name");
  await page.click(PLAY);
  await page.fill("#offline-name", "Steve");
  await page.keyboard.press("Enter");
  await settle();
  assert.equal(await text("#account-name"), "Steve");
  await page.click("#sign-out");
  await settle();
  await page.click(PLAY);
  await page.keyboard.press("Escape");
  await settle();
  assert.equal(await count("sign_in_offline"), 1);
});

/* ---- the Look page ---- */
ui("pick a look, share it, wear a code", {}, async ({ page, text, count, settle }) => {
  assert.equal(await text("#look-name"), "Pick one");
  await page.dblclick("#look-open");
  await page.click('.column:has-text("Lite")');
  await page.click(".ways .hero");
  await settle();
  assert.equal(await text(".code-out"), LITE);
  await page.click('button:has-text("Copy code")');
  assert.equal(await page.evaluate(() => navigator.clipboard.readText()), LITE);
  await page.click('button:has-text("Done")');
  assert.equal(await text("#look-name"), "Lite");
  assert.equal(await count("wear_style"), 1);
  await page.click("#look-open");
  await page.fill(".code-in", "try this: SBU1-UgAD4QRw4QC44N3N2Gacya0!");
  assert.equal(await page.getAttribute('.column:has-text("Overhaul")', "aria-checked"), "true");
});

ui("a damaged code says so until it is gone", {}, async ({ page, text }) => {
  await page.click("#look-open");
  const line = await text(".said");
  await page.fill(".code-in", LITE.slice(0, -1) + "A");
  assert.equal(await text(".said"), "That code is not complete.");
  await page.fill(".code-in", "");
  assert.equal(await text(".said"), line);
});

ui("a look that cannot be saved is not called saved", { fail: { wear_style: NO_ROOM } }, async ({ page, text, settle }) => {
  await page.click("#look-open");
  await page.click('.column:has-text("Lite")');
  await page.click(".ways .hero");
  await settle();
  assert.ok((await text(".side")).includes(NO_ROOM), await text(".side"));
  assert.ok(!(await text(".side")).includes("starts like this"));
  await page.click('button:has-text("Done")');
  await settle();
  assert.ok((await text(RESULT)).includes(NO_ROOM));
  assert.equal(await text("#look-name"), "Pick one");
});

ui("a style from a newer mod is still the player's", { styles: { current: { name: "", code: "SBU1-_____w" }, waiting: false, saved: [] } }, async ({ text }) => {
  assert.equal(await text("#look-name"), "Your mix");
});

ui("the keyboard alone goes through the whole tour", {}, async ({ page, text, settle }) => {
  const focus = () => page.evaluate(() => document.activeElement.innerText.trim().split("\n")[0]);
  await page.focus("#look-open");
  await page.keyboard.press("Enter");
  await settle();
  assert.equal(await focus(), "Overhaul");
  await page.keyboard.press("ArrowRight");
  assert.equal(await page.getAttribute('.column:has-text("Lite")', "aria-checked"), "true");
  await page.focus(".custom");
  for (let i = 0; i < 24 && !await page.isVisible(".code-out"); i++) {
    await page.keyboard.press("Enter");
    await settle();
  }
  assert.equal(await focus(), "Done");
  await page.keyboard.press("Enter");
  await settle();
  assert.equal(await focus(), "Look");
  assert.equal(await text("#look-name"), "Lite");
});

ui("Hold to compare lets go when Tab leaves it", {}, async ({ page, settle }) => {
  const theme = () => page.evaluate(() => document.querySelector(".stage .st").style.getPropertyValue("--ac"));
  await page.click("#look-open");
  await page.click(".custom");
  await page.click('.tile:has-text("Violet"), .seg .bt:has-text("Violet")');
  await settle();
  const mine = await theme();
  await page.focus('button:has-text("Hold to compare")');
  await page.keyboard.down("Space");
  await settle();
  assert.notEqual(await theme(), mine);
  await page.keyboard.up("Space");
  await settle();
  assert.equal(await theme(), mine);
  await page.keyboard.press("Tab");
  await settle();
  assert.equal(await theme(), mine);
});

ui("24 saved styles can all be reached with the mouse wheel", { styles: { current: null, waiting: false, saved: Array.from({ length: 24 }, (_, i) => ({ name: `Twenty letters no. ${i}`, code: LITE })) } }, async ({ page, settle }) => {
  await page.click("#look-open");
  await page.hover(".saved");
  await page.mouse.wheel(0, 9000);
  await settle();
  const last = await page.locator(".saved .bt").last().boundingBox();
  assert.ok(last.x + last.width <= 820, JSON.stringify(last));
}, { width: 820, height: 540 });

/* ---- strangers' text and small windows ---- */
ui("names, errors and codes are text, never page code", {
  account: { name: EVIL, kind: "microsoft" }, files: [[EVIL, "mod"], ["constructor", "performance"], [EVIL, "performance"]],
  styles: { current: null, waiting: false, saved: [{ name: EVIL, code: LITE }] }, fail: { play: EVIL, wear_style: EVIL, open_folder: EVIL },
}, async ({ page, settle }) => {
  await page.click(PLAY);
  await settle();
  await page.evaluate((m) => window.backend.emit("game-exit", { code: 1, diagnosis: { summary: m, suspects: [m, m], report: null } }), EVIL);
  await page.click("#mods");
  await page.keyboard.press("Escape");
  await page.click("#settings");
  await page.click("#folder");
  await page.keyboard.press("Escape");
  await page.click("#look-open");
  await page.click(".saved .bt");
  await page.click(".ways .hero");
  await settle();
  assert.equal(await page.evaluate(() => window.hit), undefined);
  assert.equal(await page.locator("img").count(), 0);
});

ui("everything fits the smallest window", {
  account: { name: "Sixteen_Letters_", kind: "microsoft" }, styles: { current: { name: "WWWWWWWWWWWWWWWWWWWW", code: LITE }, waiting: false, saved: [] },
}, async ({ page, settle }) => {
  const inside = async (at) => {
    const all = await page.locator(at).all();
    for (const one of all) {
      if (!await one.isVisible()) continue;
      const b = await one.boundingBox();
      assert.ok(b.x >= 0 && b.y >= 0 && b.x + b.width <= 821 && b.y + b.height <= 541, `${at}: ${await one.innerText()} ${JSON.stringify(b)}`);
    }
  };
  await inside(".hub *");
  await page.click("#settings");
  await page.waitForTimeout(300);
  await inside("#settings-dialog");
  await page.keyboard.press("Escape");
  await page.click("#look-open");
  await page.waitForSelector(".custom"); // the page opens a moment after the click
  await settle();
  await inside(".bt");
  await page.click(".custom");
  for (let i = 0; i < 9; i++) {
    await settle();
    await inside(".foot-row .bt, .tools .bt, .panel-head .bt");
    await page.click(".foot-row .hero");
  }
}, { width: 820, height: 540 });

ui("opening the pages again and again adds no listeners", {}, async ({ page, settle }) => {
  const before = await page.evaluate(() => Object.values(window.backend.listeners).flat().length);
  for (let i = 0; i < 5; i++) {
    await page.click("#look-open");
    await settle();
    await page.keyboard.press("Escape");
    await page.click("#mods");
    await page.keyboard.press("Escape");
    await settle();
  }
  assert.equal(await page.evaluate(() => Object.values(window.backend.listeners).flat().length), before);
});
