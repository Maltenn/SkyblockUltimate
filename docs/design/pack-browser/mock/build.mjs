// Builds the clickable mockup into one file: node docs/design/pack-browser/mock/build.mjs <out.html>
// It draws packs with the launcher's own scene (launcher/ui/style), so it shows the real looks.
import { readFileSync, writeFileSync } from "node:fs";
const here = new URL(".", import.meta.url), ui = new URL("../../../../launcher/ui/", here);
const text = (path, base = ui) => readFileSync(new URL(path, base), "utf8");
const data = (path, type) => `data:${type};base64,${readFileSync(new URL(path, ui)).toString("base64")}`;
const plain = (js) => js.replace(/^export /gm, "");
const css = text("style/look.css");
const scene = css.slice(0, css.indexOf("#look {")).replace("../fonts/oxanium.woff2", data("fonts/oxanium.woff2", "font/woff2"))
  .replace("../fonts/pixel.woff2", data("fonts/pixel.woff2", "font/woff2")) + css.slice(css.indexOf("/* ---- a scene"));
const parts = {
  SCENE_CSS: scene, WORLD: data("img/world/main.png", "image/png"), SCENE_JS: plain(text("style/style.js")) + plain(text("style/scene.js")),
  BUILDER: text("style/style-builder.json"), LOOKS: text("style/looks.json"),
};
writeFileSync(process.argv[2], text("page.html", here).replace(/\/\*([A-Z_]+)\*\//g, (all, name) => parts[name] ?? all));
