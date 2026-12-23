// The launcher's Look page and the mod must agree on every style (docs/style-builder.md section 4).
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";
import { BadCode, StyleCode, chosen, parts, settingsOf } from "../../../launcher/ui/style/style.js";

const file = (path) => readFileSync(new URL(`../../../${path}`, import.meta.url), "utf8");
const json = (path) => JSON.parse(file(path));
const PRESETS = "platform/src/main/resources/assets/skyblockultimate/presets/";
const builder = json("launcher/ui/style/style-builder.json");
const looks = json("launcher/ui/style/looks.json");
const table = new StyleCode(builder);

test("the launcher ships the mod's own list of options", () => {
  assert.equal(file("launcher/ui/style/style-builder.json"), file(PRESETS + "style-builder.json"),
    `copy ${PRESETS}style-builder.json to launcher/ui/style/`);
});

test("codes read and write as in the mod", () => {
  for (const { code, look, values } of json("platform/src/test/resources/style-codes.json")) {
    assert.deepEqual(table.read(`try this: ${code}!`), { look, values });
    assert.equal(table.write({ look, values }), code);
  }
});

test("an older code takes what it does not say from its look", () => {
  const older = new StyleCode({ ...builder, code: { ...builder.code, settings: builder.code.settings.slice(0, 5) } });
  const style = table.read(looks.lite);
  const read = table.read(older.write(style), (look) => table.read(looks[look]).values);
  assert.deepEqual(read, style);
});

test("anything not exactly right is refused", () => {
  const code = looks.overhaul;
  const bad = (text) => assert.throws(() => table.read(text), BadCode, text);
  bad("");
  bad("hello");
  bad(code.replace("SBU1", "SBU2"));
  bad("SBU1-" + "A".repeat(5000));
  for (let i = 5; i < code.length; i++) {
    bad(code.slice(0, i) + (code[i] === "A" ? "B" : "A") + code.slice(i + 1));
    bad(code.slice(0, i));
  }
});

test("a number the mod would refuse is refused here too", () => {
  const { look, values } = table.read(looks.overhaul);
  const wide = (setting, value) => table.write({ look, values: { ...values, [setting]: value } });
  for (const row of builder.code.settings.filter((r) => !r.values && r.bits > 1)) {
    const range = table.ranges.get(row.setting);
    assert.ok(range, `${row.setting} needs a slider with min and max`);
    for (const value of [range.min, range.max]) assert.equal(table.read(wide(row.setting, value)).values[row.setting], value);
    if (range.max + 1 < 2 ** row.bits) assert.throws(() => table.read(wide(row.setting, range.max + 1)), BadCode, row.setting);
    if (range.min > 0) assert.throws(() => table.read(wide(row.setting, range.min - 1)), BadCode, row.setting);
  }
});

test("each look starts with one option of every choice picked", () => {
  for (const [look, code] of Object.entries(looks)) {
    const { values } = table.read(code);
    for (const part of parts(builder)) {
      for (const control of part.controls.filter((c) => c.options)) {
        assert.equal(control.options.filter((o) => chosen(o, values)).length, 1, `${look}: ${part.id}, ${control.name}`);
      }
    }
  }
});

test("the launcher leaves the player's sounds and comfort alone", () => {
  const shown = parts(builder);
  assert.ok(!shown.some((p) => p.id === "sounds"));
  const held = new Set(builder.code.settings.map((row) => row.setting));
  for (const part of shown) for (const id of settingsOf(part)) assert.ok(held.has(id), id);
  assert.deepEqual(shown.find((p) => p.id === "motion").controls[0].options.map((o) => o.name), ["Full", "Calm"]);
});
