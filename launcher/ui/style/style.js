// A SkyBlock style as data: its share code, and what each option of the setup sets. No page in here.
// The mod reads and writes the same codes (core/.../setting/StyleCode.java); style-builder.json is a
// copy of the mod's own file, and looks.json holds what each look starts from. Tests in
// tools/launcher/test/style.test.mjs keep all of it the same on both sides.

export class BadCode extends Error {}

const NEWER = "Made with a newer version";
const BROKEN = "That code is not complete";

/** CRC-16/CCITT-FALSE. */
function crc(bytes) {
  let c = 0xffff;
  for (const b of bytes) {
    c ^= b << 8;
    for (let i = 0; i < 8; i++) c = (c & 0x8000 ? (c << 1) ^ 0x1021 : c << 1) & 0xffff;
  }
  return c;
}

/** Writes and reads codes by the tables in style-builder.json. A style is { look, values }. */
export class StyleCode {
  constructor({ code, parts }) {
    this.looks = code.looks;
    this.rows = code.settings;
    // How far a number may go is said by its slider, which the mod checks against the setting.
    this.ranges = new Map(parts.flatMap((part) => part.controls).filter((c) => c.max !== undefined).map((c) => [c.setting, c]));
  }

  write({ look, values }) {
    let bits = this.rows.length.toString(2).padStart(7, "0") + this.looks.indexOf(look).toString(2).padStart(3, "0");
    for (const row of this.rows) {
      const value = values[row.setting];
      if (value === undefined || value === null || (!row.values && Number.isNaN(Number(value)))) throw new Error(`No value for ${row.setting}`);
      // A value the table does not know (a setting ahead of it) is written as the table's first, as in the mod.
      const number = row.values ? Math.max(0, row.values.indexOf(value)) : Math.min(2 ** row.bits - 1, Math.max(0, Math.round(Number(value))));
      bits += number.toString(2).padStart(row.bits, "0");
    }
    bits = bits.padEnd(Math.ceil(bits.length / 8) * 8, "0");
    const bytes = bits.match(/.{8}/g).map((b) => parseInt(b, 2));
    const check = crc(bytes);
    const all = String.fromCharCode(...bytes, check >> 8, check & 0xff);
    return "SBU1-" + btoa(all).replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/, "");
  }

  /** The first code in a text. `start(look)` gives the values an older code does not have. */
  read(text, start = () => ({})) {
    const found = /SBU(\d+)-([A-Za-z0-9_-]+)/.exec(text.slice(0, 4096));
    if (!found) throw new BadCode("No style code there");
    if (found[1] !== "1") throw new BadCode(NEWER);
    let bytes;
    try {
      bytes = [...atob(found[2].slice(0, 300).replaceAll("-", "+").replaceAll("_", "/"))].map((c) => c.charCodeAt(0));
    } catch {
      throw new BadCode(BROKEN);
    }
    // The last letter can hold bits that count for nothing: only the code as it was written is right.
    const own = btoa(String.fromCharCode(...bytes)).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
    if (own !== found[2]) throw new BadCode(BROKEN);
    const [high, low] = bytes.splice(-2);
    if (bytes.length < 2 || crc(bytes) !== ((high << 8) | low)) throw new BadCode(BROKEN);
    const bits = bytes.map((b) => b.toString(2).padStart(8, "0")).join("");
    let at = 0;
    const take = (n) => {
      if (at + n > bits.length) throw new BadCode(BROKEN);
      return parseInt(bits.slice(at, (at += n)), 2);
    };
    const count = take(7);
    const look = this.looks[take(3)];
    if (count > this.rows.length || !look) throw new BadCode(NEWER);
    const values = { ...start(look) };
    for (const row of this.rows.slice(0, count)) {
      const number = take(row.bits);
      if (row.values && number >= row.values.length) throw new BadCode(NEWER);
      const range = this.ranges.get(row.setting);
      if (range && (number < range.min || number > range.max)) throw new BadCode(BROKEN);
      values[row.setting] = row.values ? row.values[number] : row.bits === 1 ? number === 1 : number;
    }
    if (bits.length - at >= 8 || bits.slice(at).includes("1")) throw new BadCode(BROKEN);
    return { look, values };
  }
}

/**
 * The parts of the setup the launcher can show: only settings a style holds. That leaves out the
 * sounds, the inventory on screen, the color-blind colors, a feature's own design, and an option that would switch on
 * something of the player's comfort (Motion: None). A control that waits for such a setting is simply shown.
 */
export function parts(builder) {
  const held = new Set(builder.code.settings.map((row) => row.setting));
  const trimmed = (option) => ({ ...option, set: Object.fromEntries(Object.entries(option.set).filter(([id]) => held.has(id))) });
  const offered = (option) => Object.entries(option.set).every(([id, value]) => held.has(id) || value === false);
  return builder.parts
    .map((part) => ({
      ...part,
      controls: part.controls
        .filter((c) => c.view || c.options || held.has(c.setting))
        .map((c) => (c.only && !held.has(c.only.setting) ? { ...c, only: undefined } : c))
        .map((c) => (c.options ? { ...c, options: c.options.filter(offered).map(trimmed).filter((o) => Object.keys(o.set).length) } : c))
        .filter((c) => !c.options || c.options.length > 1),
    }))
    .filter((part) => part.controls.some((c) => !c.view));
}

/** Whether a control has any say in this style. */
export const applies = (control, values) => !control.only || control.only.is.includes(values[control.only.setting]);

/** Whether an option is the one picked. */
export const chosen = (option, values) => Object.entries(option.set).every(([id, value]) => values[id] === value);

/** The settings a part changes. */
export const settingsOf = (part) =>
  part.controls.flatMap((c) => (c.options ? c.options.flatMap((o) => Object.keys(o.set)) : c.setting ? [c.setting] : []));
