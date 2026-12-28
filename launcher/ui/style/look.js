// The Look page: the mod's first setup, before the game has ever run (docs/style-builder.md section 4).
// Pick one of three looks, or go through it part by part with a live picture; paste or copy a code.
// Pointing at an option tries it on, a click keeps it. What is kept waits for the next start.
import { BadCode, StyleCode, applies, chosen, parts, settingsOf } from "./style.js";
import { el, picture, show } from "./scene.js";

const { invoke } = window.__TAURI__.core;
const page = document.getElementById("look");
const main = document.querySelector("main");
const label = document.getElementById("look-name");
const json = (name) => fetch(`style/${name}.json`).then((r) => r.json());

const NAMES = { overhaul: "Overhaul", lite: "Lite", classic: "Vanilla" };
const LINES = {
  overhaul: "Every screen restyled.",
  lite: "Our screens in pixels, calm and flat.",
  classic: "SkyBlock as you know it, with every feature.",
};

let table, steps, starts;
let saved = [];
let current = null; // the code worn or waiting, as far as the launcher knows
let style = null;
let picked = "overhaul"; // on the first page; "" while the player's own mix stands there
let mine = null; // that mix, kept beside the three while the page is open, so a click never loses it
let mineFrom = ""; // "code" when it came from a pasted code
let step = 0; // 0 the looks, then one per part, then the last page
let typing = false;
let playing = false;
let opening = false;
let unsaved = ""; // why the last style could not be left for the game
let redraw = () => {};

const copy = (s) => ({ look: s.look, values: { ...s.values } });
const code = () => table.write(style);
const lookOf = (c) => Object.keys(starts).find((look) => table.write(starts[look]) === c);
const read = (text) => table.read(text, (look) => starts[look].values);

function button(text, cls, action) {
  const b = el("button", `bt ${cls}`, text);
  b.type = "button";
  if (typeof text === "string") b.dataset.key = text;
  b.addEventListener("click", action);
  return b;
}

/** Puts a new page up. The keyboard stays where it was, or goes to the way on when that is gone. */
function turnTo(...content) {
  const key = page.contains(document.activeElement) && (document.activeElement.dataset.key || "?");
  page.replaceChildren(...content);
  if (!key) return;
  const same = page.querySelector(`[data-key="${CSS.escape(key)}"]:not(:disabled)`);
  (same || page.querySelector(".hero")).focus();
}

/** Only the chosen one of a group of choices is a Tab stop; the arrow keys move inside it. */
function roving(group) {
  const all = [...group.querySelectorAll('[role="radio"]')];
  const on = all.find((b) => b.getAttribute("aria-checked") === "true") || all[0];
  all.forEach((b) => { b.tabIndex = b === on ? 0 : -1; });
  return group;
}

/** Arrow keys move through a group of choices, as they do in the game. */
function arrows(group) {
  group.addEventListener("keydown", (e) => {
    const by = { ArrowLeft: -1, ArrowUp: -1, ArrowRight: 1, ArrowDown: 1 }[e.key];
    const all = [...group.querySelectorAll("button")];
    const at = all.indexOf(document.activeElement);
    if (!by || at < 0) return;
    e.preventDefault();
    const next = all[(at + by + all.length) % all.length];
    next.focus();
    next.click();
  });
  return group;
}

/* ---- in and out ---- */
async function load() {
  const state = await invoke("styles").catch(() => ({ current: null, saved: [] }));
  saved = [];
  for (const one of state.saved) {
    try {
      saved.push({ name: one.name, style: read(one.code) });
    } catch { /* from a newer version of the mod */ }
  }
  try {
    current = state.current && table.write(read(state.current.code));
  } catch {
    current = null;
  }
  const mine = saved.find((s) => table.write(s.style) === current);
  label.textContent = !current ? state.current ? state.current.name || "Your mix" : "Pick one" : NAMES[lookOf(current)] || mine?.name || "Your mix";
}

async function open() {
  if (opening || !page.hidden) return;
  opening = true;
  await load();
  opening = false;
  unsaved = "";
  mine = null;
  choose(current ? read(current) : starts.overhaul);
  step = 0;
  main.hidden = true;
  page.hidden = false;
  draw(true);
  page.querySelector('.column[aria-checked="true"]').focus();
}

async function close() {
  if (step > 0) await keep();
  if (page.hidden) return;
  page.hidden = true;
  main.hidden = false;
  if (step > 0 && unsaved) window.show(`Your look wasn't saved. ${unsaved}`, "bad");
  document.getElementById("look-open").focus();
}

/** Leaves the style for the game's next start. */
async function keep() {
  unsaved = "";
  if (code() === current) return;
  const now = code();
  try {
    playing = await invoke("wear_style", { code: now });
    current = now;
    label.textContent = NAMES[lookOf(now)] || "Your mix";
  } catch (e) {
    unsaved = String(e);
  }
}

function go(to) {
  step = Math.max(0, Math.min(steps.length + 1, to));
  typing = false;
  if (step === 0) choose(style);
  if (step > steps.length) keep().then(() => draw(true));
  else draw(true);
}

function draw(turned) {
  if (step === 0) looks();
  else tour(turned);
  redraw();
}

/* ---- the looks ---- */
/** Puts a style up on the first page. One that is none of the three stands beside them as the mix. */
function choose(one, from = "") {
  style = copy(one);
  picked = lookOf(code()) || "";
  if (!picked) {
    mine = copy(one);
    mineFrom = from;
  }
}

function looks() {
  const frames = [];
  const cols = arrows(el("div", "looks"));
  cols.setAttribute("role", "radiogroup");
  cols.setAttribute("aria-label", "Look");
  // A mix that is none of the three stands beside them, so it is seen before it is used.
  for (const look of [...(mine ? [""] : []), ...Object.keys(NAMES)]) {
    const frame = el("div", "frame");
    const col = el("button", "bt column", el("b", "", NAMES[look] || mixName()), frame);
    col.type = "button";
    col.dataset.key = look || "mix";
    col.setAttribute("role", "radio");
    col.setAttribute("aria-checked", String(look === picked));
    col.addEventListener("click", () => {
      choose(look ? starts[look] : mine);
      looks();
      redraw();
    });
    frames.push([frame, look ? starts[look] : mine]);
    cols.append(col);
  }
  const said = el("p", "said", picked ? LINES[picked] : "Every part as it was put together.");
  const tease = el("div", "frame tease");
  const custom = button("", "custom", () => go(1));
  custom.append(tease, el("span", "grow", el("b", "", "Customize"), el("small", "", picked ? `Start from ${NAMES[picked]}` : "Change anything you like")), icon("right"));
  turnTo(el("div", "sf sheet-page",
    head("Your look"), roving(cols), el("div", "under", said, codeBox((read) => {
      choose(read, "code");
      looks();
      redraw();
      page.querySelector(".code-in").value = "";
    })), savedRow(),
    el("div", "ways", button(picked ? `Use ${NAMES[picked]}` : "Use this one", "hero", () => go(steps.length + 1)), custom)));
  redraw = () => {
    frames.forEach(([frame, one]) => show(frame, one, { least: { w: 300, h: 250 } }));
    turnTease(tease);
  };
  window.icons();
}

const mixName = () => saved.find((one) => table.write(one.style) === table.write(mine))?.name || (mineFrom ? "From the code" : "Your mix");

/** The styles saved in the game, one key each. */
function savedRow() {
  if (!saved.length) return "";
  const row = el("div", "saved", el("span", "muted", "Saved"));
  row.addEventListener("wheel", (e) => { row.scrollLeft += e.deltaY; }, { passive: true });
  for (const one of saved) {
    const b = button(one.name, "small-key", () => {
      choose(one.style);
      looks();
      redraw();
    });
    b.setAttribute("aria-pressed", String(table.write(one.style) === code()));
    b.dataset.key = `saved/${one.name}`;
    row.append(b);
  }
  return row;
}

function codeBox(done) {
  const box = el("input", "well code-in");
  box.placeholder = "Have a code? Paste it";
  box.spellcheck = false;
  box.setAttribute("aria-label", "Paste a style code");
  let line = "";
  box.addEventListener("input", () => {
    const said = page.querySelector(".said");
    if (box.classList.contains("bad")) {
      box.classList.remove("bad");
      said.textContent = line;
    }
    if (!box.value.trim()) return;
    try {
      done(read(box.value));
    } catch (e) {
      if (!(e instanceof BadCode)) throw e;
      box.classList.add("bad");
      line = said.textContent;
      said.textContent = `${e.message}.`;
    }
  });
  return box;
}

let teaseAt = 0;
let teaseTimer;
/** What waits behind Customize: the same card in one design after another. */
function turnTease(frame) {
  clearInterval(teaseTimer);
  const designs = ["badge", "ring", "tiles", "number", "line"];
  const turn = () => {
    if (!frame.isConnected || page.hidden) return clearInterval(teaseTimer);
    picture(frame, "card", { ...style.values, "appearance.style.card_look": designs[teaseAt++ % designs.length] });
    frame.firstElementChild.classList.add("in");
  };
  turn();
  if (!matchMedia("(prefers-reduced-motion: reduce)").matches) teaseTimer = setInterval(turn, 2400);
}

/* ---- the tour ---- */
function head(title, ...more) {
  const x = button(icon("close"), "square small", close);
  x.dataset.key = "close";
  x.setAttribute("aria-label", "Close");
  return el("div", "panel-head", el("h2", "", title), ...more, x);
}
const icon = (name) => {
  const i = el("i", "ic");
  i.dataset.icon = name;
  return i;
};

function tour(turned) {
  const last = step > steps.length;
  const part = steps[step - 1];
  const frame = el("div", "frame stage");
  const wear = (values) => show(frame, { values }, { part: part?.id, typing });
  const controls = el("div", `controls ${turned ? "turned" : ""}`);
  const start = starts[style.look].values;
  const keepValues = (set) => {
    Object.assign(style.values, set);
    tour(false);
    redraw();
  };
  const pictures = [];
  if (last) controls.append(...finished());
  else part.controls.filter((c) => applies(c, style.values)).forEach((c) => controls.append(control(c, { wear, keepValues, pictures })));

  const squares = el("nav", "squares-row", ...steps.map((p, i) => {
    const b = el("button", i + 1 === step ? "on" : i + 1 < step ? "past" : "");
    b.type = "button";
    b.title = p.name;
    b.dataset.key = `part/${p.id}`;
    b.setAttribute("aria-label", p.name);
    if (i + 1 === step) b.setAttribute("aria-current", "step");
    b.addEventListener("click", () => go(i + 1));
    return b;
  }));
  const side = el("section", "sf side", head(last ? "All set" : part.name), squares, controls);
  if (!last) {
    const ids = settingsOf(part);
    const changed = ids.some((id) => style.values[id] !== start[id]);
    const before = () => wear({ ...style.values, ...Object.fromEntries(ids.map((id) => [id, start[id]])) });
    const compare = button("Hold to compare", "quiet", () => {});
    compare.addEventListener("pointerdown", before);
    compare.addEventListener("keydown", (e) => { if (e.key === " " || e.key === "Enter") before(); });
    for (const e of ["pointerup", "pointerleave", "keyup", "blur"]) compare.addEventListener(e, () => wear(style.values));
    const reset = button("Reset", "quiet", () => keepValues(Object.fromEntries(ids.map((id) => [id, start[id]]))));
    compare.disabled = reset.disabled = !changed;
    side.append(el("div", "tools", compare, reset));
  }
  side.append(el("div", "foot-row", button("Back", "", () => go(step - 1)), ...(last ? [button("Done", "hero grow", close)]
    : [button("Finish", "", () => go(steps.length + 1)), button("Next", "hero grow", () => go(step + 1))])));

  turnTo(frame, side);
  redraw = () => {
    wear(style.values);
    pictures.forEach((draw) => draw());
  };
  window.icons();
}

function control(c, { wear, keepValues, pictures }) {
  if (c.view) {
    const seg = arrows(el("div", "seg"));
    c.view.forEach((name, i) => {
      const b = button(name, "", () => {
        typing = i === 1;
        [...seg.children].forEach((one, j) => one.setAttribute("aria-pressed", String(i === j)));
        wear(style.values);
      });
      b.setAttribute("aria-pressed", String(typing === (i === 1)));
      seg.append(b);
    });
    return el("div", "setting", el("span", "", c.name), seg);
  }
  if (c.options) {
    const group = arrows(el("div", c.picture ? `tiles n${c.options.length} of-${c.picture}` : "seg"));
    group.setAttribute("role", "radiogroup");
    group.setAttribute("aria-label", c.name);
    for (const option of c.options) {
      const set = { ...style.values, ...option.set };
      const b = button("", c.picture ? "tile" : "", () => keepValues(option.set));
      const on = chosen(option, style.values);
      b.dataset.key = `${c.name}/${option.name}`;
      b.setAttribute("role", "radio");
      b.setAttribute("aria-checked", String(on));
      if (c.picture) {
        const frame = el("div", "frame");
        b.append(frame, el("span", "", option.name));
        pictures.push(() => picture(frame, c.picture, set));
      } else {
        b.textContent = option.name;
        b.setAttribute("aria-pressed", String(on));
      }
      b.addEventListener("pointerenter", () => wear(set));
      b.addEventListener("pointerleave", () => wear(style.values));
      group.append(b);
    }
    return el("div", "setting", el("span", "", c.name), roving(group));
  }
  if (c.max !== undefined) {
    const slider = el("input", "slider");
    const value = el("b", "value");
    Object.assign(slider, { type: "range", min: c.min, max: c.max, step: 1 });
    slider.value = style.values[c.setting];
    slider.setAttribute("aria-label", c.name);
    slider.dataset.key = c.name;
    const say = () => {
      value.textContent = slider.value + (c.unit || "");
      slider.style.setProperty("--fill", `${((slider.value - c.min) / (c.max - c.min)) * 100}%`);
    };
    say();
    slider.addEventListener("input", () => {
      say();
      style.values[c.setting] = Number(slider.value);
      wear(style.values);
    });
    slider.addEventListener("change", () => keepValues({}));
    return el("div", "setting", el("div", "setting-head", el("span", "", c.name), value), slider);
  }
  const toggle = el("input", "switch");
  toggle.type = "checkbox";
  toggle.checked = style.values[c.setting];
  toggle.dataset.key = c.name;
  toggle.addEventListener("change", () => keepValues({ [c.setting]: toggle.checked }));
  return el("label", "setting line", el("span", "grow", c.name), toggle);
}

function finished() {
  const field = el("output", "well code-out", code());
  const share = button("Copy code", "", async () => {
    try {
      await navigator.clipboard.writeText(code());
      share.textContent = "Copied";
    } catch {
      getSelection().selectAllChildren(field);
    }
  });
  return [el("p", unsaved ? "said bad" : "said", unsaved ? `Not saved. ${unsaved}` : playing ? "Your game shows it the next time it starts." : "Your game starts like this."),
    el("div", "setting", el("span", "", "Send it to a friend"), field, share),
    el("p", "muted small-text", "In the game, /sbu style saves it by name and /sbu tour opens this again.")];
}

/* ---- start ---- */
/** The world behind the pictures: one still of the launcher's own backdrop. */
async function world() {
  const c = Object.assign(document.createElement("canvas"), { width: 640, height: 360 });
  const g = c.getContext("2d");
  g.imageSmoothingEnabled = false;
  for (const [name, speed] of [["sky", 0.06], ["far", 0.22], ["mid", 0.5], ["main", 1], ["front", 1.3]]) {
    const img = new Image();
    img.src = `img/world/${name}.png`;
    await img.decode().catch(() => {});
    if (img.width) g.drawImage(img, 780 * speed, 0, 640, 360, 0, 0, 640, 360);
  }
  document.documentElement.style.setProperty("--world", `url(${c.toDataURL()})`);
}

const [builder, codes] = await Promise.all([json("style-builder"), json("looks")]);
table = new StyleCode(builder);
steps = parts(builder);
starts = Object.fromEntries(Object.entries(codes).map(([look, c]) => [look, table.read(c)]));
document.getElementById("look-open").addEventListener("click", open);
addEventListener("keydown", (e) => {
  if (e.key === "Escape" && !page.hidden) close();
});
let resizing;
addEventListener("resize", () => {
  clearTimeout(resizing);
  resizing = setTimeout(() => page.hidden || redraw(), 90);
});
window.__TAURI__.event.listen("game-exit", load);
await Promise.all([world(), document.fonts.load("9px 'SBU Pixel'"), document.fonts.load("500 9px Oxanium"), load()]);
